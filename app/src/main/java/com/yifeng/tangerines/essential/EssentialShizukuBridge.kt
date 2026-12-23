package com.yifeng.tangerines.essential

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.IBinder
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.data.prefs.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/**
 * Gestisce il ciclo di vita di Shizuku e del UserService privilegiato (UID shell)
 * per l'intercettazione dell'Essential Key a schermo spento sui dispositivi Nothing.
 */
object EssentialShizukuBridge {

    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val SHIZUKU_PERMISSION_REQUEST_CODE = 4207

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var latestSettings: AppSettings = AppSettings()

    @Volatile
    private var monitorService: IEssentialKeyMonitor? = null

    @Volatile
    private var isBinding = false

    private var userServiceArgs: Shizuku.UserServiceArgs? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshAndSync()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        monitorService = null
        isBinding = false
        EssentialKeyBus.updateShizukuState(
            status = ShizukuStatus.STOPPED,
            deviceInfo = null,
            detail = "Servizio Shizuku arrestato."
        )
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                refreshAndSync()
            } else {
                EssentialKeyBus.updateShizukuState(
                    status = ShizukuStatus.PERMISSION_REQUIRED,
                    deviceInfo = null,
                    detail = "Permesso Shizuku negato."
                )
            }
        }
    }

    private val keyCallback = object : IEssentialKeyCallback.Stub() {
        override fun onHardwareKeyEvent(scanCode: Int, isDown: Boolean, eventTimeMs: Long) {
            val ctx = appContext ?: return
            EssentialKeyController.handleKeyEvent(
                context = ctx,
                scanCode = scanCode,
                keyCode = 0,
                isDown = isDown,
                repeatCount = 0,
                source = KeyEventSource.SHIZUKU
            )
        }

        override fun onListenerStateChanged(listening: Boolean, devicePath: String?, detail: String?) {
            val cleanPath = devicePath?.takeIf { it.isNotBlank() }
            if (listening) {
                EssentialKeyBus.updateShizukuState(
                    status = ShizukuStatus.CONNECTED,
                    deviceInfo = cleanPath,
                    detail = detail
                )
            } else if (monitorService != null) {
                EssentialKeyBus.updateShizukuState(
                    status = ShizukuStatus.ERROR,
                    deviceInfo = cleanPath,
                    detail = detail
                )
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBinding = false
            val monitor = IEssentialKeyMonitor.Stub.asInterface(service)
            monitorService = monitor
            if (monitor == null) {
                EssentialKeyBus.updateShizukuState(
                    status = ShizukuStatus.ERROR,
                    deviceInfo = null,
                    detail = "Binder UserService nullo."
                )
                return
            }

            runCatching {
                monitor.startMonitoring(
                    latestSettings.essentialKeyScanCode,
                    EssentialKeyBus.isLearningKey.value,
                    keyCallback
                )
                val info = monitor.activeDeviceInfo?.takeIf { it.isNotBlank() }
                if (info != null) {
                    EssentialKeyBus.updateShizukuState(
                        status = ShizukuStatus.CONNECTED,
                        deviceInfo = info,
                        detail = "Attivo anche a schermo spento"
                    )
                }
            }.onFailure { err ->
                EssentialKeyBus.updateShizukuState(
                    status = ShizukuStatus.ERROR,
                    deviceInfo = null,
                    detail = "Errore avvio listener: ${err.message}"
                )
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            monitorService = null
            isBinding = false
            refreshStatusOnly()
        }
    }

    fun init(context: Context) {
        if (!EssentialDeviceSupport.isNothingDevice()) return
        if (initialized) {
            refreshAndSync()
            return
        }
        synchronized(this) {
            if (initialized) return
            initialized = true
            appContext = context.applicationContext
        }

        val ctx = context.applicationContext
        EssentialKeyController.ensureObservingSettings(ctx)

        val isDebuggable = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        userServiceArgs = Shizuku.UserServiceArgs(
            ComponentName(ctx.packageName, EssentialShizukuUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("essential_input")
            .debuggable(isDebuggable)
            .version(1)

        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }

        val app = ctx as? TangerinesApplication ?: return
        scope.launch {
            combine(
                app.settingsRepository.settingsFlow
                    .map { s ->
                        Triple(
                            s.essentialKeyEnabled,
                            s.essentialKeyShizukuEnabled,
                            s.essentialKeyScanCode
                        )
                    }
                    .distinctUntilChanged(),
                EssentialKeyBus.isLearningKey
            ) { (enabled, shizukuEnabled, scanCode), learning ->
                Triple(enabled, shizukuEnabled, scanCode) to learning
            }.collect { (triple, learning) ->
                val updated = latestSettings.copy(
                    essentialKeyEnabled = triple.first,
                    essentialKeyShizukuEnabled = triple.second,
                    essentialKeyScanCode = triple.third
                )
                latestSettings = updated
                syncWithState(updated, learning)
            }
        }
    }

    fun refreshAndSync() {
        if (!EssentialDeviceSupport.isNothingDevice()) return
        syncWithState(latestSettings, EssentialKeyBus.isLearningKey.value)
    }

    fun requestPermission(): Boolean {
        if (!EssentialDeviceSupport.isNothingDevice()) return false
        return runCatching {
            if (!Shizuku.pingBinder()) {
                refreshStatusOnly()
                return false
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshAndSync()
                return true
            }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                // Shizuku gestisce comunque la richiesta o l'utente può abilitarla dall'app Shizuku
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            } else {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
            true
        }.getOrDefault(false)
    }

    fun openShizukuApp(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun reconnect() {
        if (!EssentialDeviceSupport.isNothingDevice()) return
        unbindServiceSafely()
        refreshAndSync()
    }

    private fun isShizukuInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    private fun refreshStatusOnly(): ShizukuStatus {
        val ctx = appContext ?: return ShizukuStatus.STOPPED
        if (!isShizukuInstalled(ctx)) {
            EssentialKeyBus.updateShizukuState(
                status = ShizukuStatus.NOT_INSTALLED,
                deviceInfo = null,
                detail = "Installa l'app Shizuku per abilitare il tasto a schermo spento."
            )
            return ShizukuStatus.NOT_INSTALLED
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            EssentialKeyBus.updateShizukuState(
                status = ShizukuStatus.STOPPED,
                deviceInfo = null,
                detail = "Apri Shizuku e premi Avvia (Debug wireless)."
            )
            return ShizukuStatus.STOPPED
        }

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            EssentialKeyBus.updateShizukuState(
                status = ShizukuStatus.PERMISSION_REQUIRED,
                deviceInfo = null,
                detail = "Shizuku è attivo: premi \"Autorizza Shizuku\" qui sotto."
            )
            return ShizukuStatus.PERMISSION_REQUIRED
        }

        if (monitorService != null) {
            return ShizukuStatus.CONNECTED
        }

        return if (isBinding) ShizukuStatus.CONNECTING else ShizukuStatus.STOPPED
    }

    private fun syncWithState(settings: AppSettings, isLearningKey: Boolean) {
        if (!EssentialDeviceSupport.isNothingDevice()) return

        val shouldRun = settings.essentialKeyEnabled && settings.essentialKeyShizukuEnabled
        if (!shouldRun) {
            unbindServiceSafely()
            val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
            val ctx = appContext
            val status = when {
                ctx != null && !isShizukuInstalled(ctx) -> ShizukuStatus.NOT_INSTALLED
                !binderAlive -> ShizukuStatus.STOPPED
                else -> ShizukuStatus.STOPPED
            }
            EssentialKeyBus.updateShizukuState(
                status = status,
                deviceInfo = null,
                detail = "Modalità schermo spento disattivata."
            )
            return
        }

        val currentStatus = refreshStatusOnly()
        if (currentStatus == ShizukuStatus.NOT_INSTALLED ||
            currentStatus == ShizukuStatus.PERMISSION_REQUIRED
        ) {
            unbindServiceSafely()
            return
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            unbindServiceSafely()
            return
        }

        val existing = monitorService
        if (existing != null) {
            runCatching {
                existing.updateConfig(settings.essentialKeyScanCode, isLearningKey)
            }.onFailure {
                monitorService = null
                bindServiceSafely()
            }
            return
        }

        bindServiceSafely()
    }

    private fun bindServiceSafely() {
        val args = userServiceArgs ?: return
        if (isBinding || monitorService != null) return
        isBinding = true
        EssentialKeyBus.updateShizukuState(
            status = ShizukuStatus.CONNECTING,
            deviceInfo = null,
            detail = "Connessione al listener hardware..."
        )
        runCatching {
            Shizuku.bindUserService(args, serviceConnection)
        }.onFailure { err ->
            isBinding = false
            EssentialKeyBus.updateShizukuState(
                status = ShizukuStatus.ERROR,
                deviceInfo = null,
                detail = "Errore bind Shizuku: ${err.message}"
            )
        }
    }

    private fun unbindServiceSafely() {
        val args = userServiceArgs
        val existing = monitorService
        monitorService = null
        isBinding = false
        runCatching { existing?.stopMonitoring() }
        if (args != null) {
            runCatching { Shizuku.unbindUserService(args, serviceConnection, true) }
        }
    }
}
