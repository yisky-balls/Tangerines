package com.yifeng.tangerines.essential

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yifeng.tangerines.MainActivity
import com.yifeng.tangerines.R
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.EssentialKeyMode
import com.yifeng.tangerines.data.repository.QuickCounterResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class KeyEventSource {
    ACCESSIBILITY,
    SHIZUKU
}

/**
 * Macchina a stati unificata per l'Essential Key (condivisa tra AccessibilityService a schermo acceso
 * e Shizuku evdev reader a schermo spento).
 * - Pressione singola breve (<280ms): attiva il Quick Counter (+1 alimento rapido dei widget)
 * - Pressione lunga (>=280ms): registra nota vocale con elaborazione Gemini
 */
object EssentialKeyController {

    private const val LONG_PRESS_THRESHOLD_MS = 280L
    private const val SINGLE_PRESS_DEBOUNCE_MS = 350L
    private const val KEY_PRESS_WAKELOCK_TIMEOUT_MS = 10_000L
    private const val QUICK_ADD_WAKELOCK_TIMEOUT_MS = 6_000L
    private const val CHANNEL_STATUS_ID = "tangerines_essential_status"
    private const val QUICK_ADD_NOTIFICATION_ID = 4203

    // Codici evdev Linux standard da ignorare in modalità "Impara tasto"
    private val IGNORED_LINUX_SCAN_CODES = setOf(
        114, // KEY_VOLUMEDOWN
        115, // KEY_VOLUMEUP
        116, // KEY_POWER
        158, // KEY_BACK
        172  // KEY_HOMEPAGE
    )

    private val IGNORED_ANDROID_KEY_CODES = setOf(
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_APP_SWITCH,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedSettings: AppSettings = AppSettings()

    @Volatile
    private var isSettingsObserving = false

    private val stateLock = Any()
    private var isKeyHeldDown = false
    private var startedRecordingOnThisPress = false
    private var stoppedRecordingOnThisPress = false
    private var lastSinglePressTriggeredAtMs = 0L
    private var activePressSource: KeyEventSource? = null
    private var longPressRunnable: Runnable? = null
    private var pressWakeLock: PowerManager.WakeLock? = null

    fun ensureObservingSettings(context: Context) {
        if (!EssentialDeviceSupport.isNothingDevice()) return
        if (isSettingsObserving) return
        val app = context.applicationContext as? TangerinesApplication ?: return
        synchronized(stateLock) {
            if (isSettingsObserving) return
            isSettingsObserving = true
        }
        scope.launch {
            app.settingsRepository.settingsFlow
                .map { s ->
                    AppSettings(
                        essentialKeyEnabled = s.essentialKeyEnabled,
                        essentialKeyScanCode = s.essentialKeyScanCode,
                        essentialKeyMode = s.essentialKeyMode,
                        essentialKeyShizukuEnabled = s.essentialKeyShizukuEnabled,
                        essentialKeySinglePressQuickAdd = s.essentialKeySinglePressQuickAdd
                    )
                }
                .distinctUntilChanged()
                .collect { settings ->
                    cachedSettings = settings
                }
        }
    }

    /**
     * Gestisce un evento hardware DOWN/UP proveniente da AccessibilityService o Shizuku.
     * Ritorna `true` se l'evento appartiene all'Essential Key e va consumato.
     */
    fun handleKeyEvent(
        context: Context,
        scanCode: Int,
        keyCode: Int,
        isDown: Boolean,
        repeatCount: Int,
        source: KeyEventSource
    ): Boolean {
        if (!EssentialDeviceSupport.isNothingDevice()) return false
        ensureObservingSettings(context)
        val appContext = context.applicationContext

        // 1. Modalità "Impara tasto" attiva nelle Impostazioni
        if (EssentialKeyBus.isLearningKey.value) {
            if (isDown && repeatCount == 0) {
                val isIgnored = scanCode <= 0 ||
                    scanCode in IGNORED_LINUX_SCAN_CODES ||
                    (keyCode > 0 && keyCode in IGNORED_ANDROID_KEY_CODES)
                if (!isIgnored) {
                    triggerHaptic(appContext, HapticKind.CONFIRM)
                    EssentialKeyBus.onKeyLearned(scanCode, keyCode)
                    val app = appContext as? TangerinesApplication
                    if (app != null) {
                        scope.launch {
                            app.settingsRepository.setEssentialKeyScanCode(scanCode)
                        }
                    }
                    return true
                }
            } else if (!isDown && scanCode == cachedSettings.essentialKeyScanCode) {
                return true
            }
            return false
        }

        val settings = cachedSettings
        if (!settings.essentialKeyEnabled) return false
        if (source == KeyEventSource.SHIZUKU && !settings.essentialKeyShizukuEnabled) return false
        if (scanCode != settings.essentialKeyScanCode) return false

        // 2. Deduplicazione quando sia Accessibility che Shizuku sono attivi:
        //    - A schermo acceso con AccessibilityService connesso, lascia guidare Accessibility
        //      (tranne se la pressione corrente era iniziata a schermo spento via Shizuku).
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val screenInteractive = powerManager?.isInteractive ?: true

        synchronized(stateLock) {
            if (source == KeyEventSource.SHIZUKU &&
                screenInteractive &&
                EssentialKeyBus.isServiceConnected.value &&
                activePressSource != KeyEventSource.SHIZUKU
            ) {
                return true
            }

            if (isDown) {
                if (repeatCount > 0) return true
                if (isKeyHeldDown) return true

                isKeyHeldDown = true
                startedRecordingOnThisPress = false
                stoppedRecordingOnThisPress = false
                activePressSource = source

                // A schermo spento (o via Shizuku), tieni sveglia la CPU durante i 280ms di long-press
                if (source == KeyEventSource.SHIZUKU || !screenInteractive) {
                    acquireShortWakeLock(appContext)
                }

                // In modalità Toggle, una pressione mentre sta già registrando ferma subito (e non fa quick add)
                if (settings.essentialKeyMode == EssentialKeyMode.LONG_PRESS_TOGGLE &&
                    EssentialKeyBus.recordingState.value is EssentialRecordingState.Recording
                ) {
                    stoppedRecordingOnThisPress = true
                    cancelPendingLongPressLocked()
                    triggerHaptic(appContext, HapticKind.STOP)
                    EssentialVoiceRecorderService.stopAndProcess(appContext)
                    releaseShortWakeLockLocked()
                    return true
                }

                cancelPendingLongPressLocked()
                val trigger = Runnable {
                    var shouldStart = false
                    synchronized(stateLock) {
                        if (isKeyHeldDown) {
                            startedRecordingOnThisPress = true
                            shouldStart = true
                        }
                    }
                    if (shouldStart) {
                        triggerHaptic(appContext, HapticKind.START)
                        EssentialVoiceRecorderService.startRecording(appContext)
                    }
                }
                longPressRunnable = trigger
                mainHandler.postDelayed(trigger, LONG_PRESS_THRESHOLD_MS)
                return true
            } else {
                // ACTION_UP
                if (!isKeyHeldDown) {
                    releaseShortWakeLockLocked()
                    return true
                }

                val shouldStopRecording = settings.essentialKeyMode == EssentialKeyMode.HOLD_TO_TALK &&
                    startedRecordingOnThisPress
                val now = System.currentTimeMillis()
                val shouldTriggerSinglePressQuickAdd = !startedRecordingOnThisPress &&
                    !stoppedRecordingOnThisPress &&
                    settings.essentialKeySinglePressQuickAdd &&
                    (now - lastSinglePressTriggeredAtMs) >= SINGLE_PRESS_DEBOUNCE_MS
                if (shouldTriggerSinglePressQuickAdd) {
                    lastSinglePressTriggeredAtMs = now
                }

                isKeyHeldDown = false
                startedRecordingOnThisPress = false
                stoppedRecordingOnThisPress = false
                activePressSource = null
                cancelPendingLongPressLocked()

                if (shouldStopRecording) {
                    triggerHaptic(appContext, HapticKind.STOP)
                    EssentialVoiceRecorderService.stopAndProcess(appContext)
                } else if (shouldTriggerSinglePressQuickAdd) {
                    triggerHaptic(appContext, HapticKind.CONFIRM)
                    triggerQuickCounterAsync(appContext)
                }
                releaseShortWakeLockLocked()
                return true
            }
        }
    }

    fun onInterrupt() {
        synchronized(stateLock) {
            cancelPendingLongPressLocked()
            isKeyHeldDown = false
            startedRecordingOnThisPress = false
            stoppedRecordingOnThisPress = false
            activePressSource = null
            releaseShortWakeLockLocked()
        }
    }

    private fun triggerQuickCounterAsync(appContext: Context) {
        val app = appContext as? TangerinesApplication ?: return
        val wl = runCatching {
            appContext.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tangerines:essential_quick_add")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(QUICK_ADD_WAKELOCK_TIMEOUT_MS)
                }
        }.getOrNull()

        scope.launch {
            try {
                val result = app.trackerRepository.incrementQuickCounter()
                if (result != null) {
                    postQuickAddNotification(appContext, result)
                }
            } finally {
                runCatching {
                    if (wl != null && wl.isHeld) wl.release()
                }
            }
        }
    }

    private fun postQuickAddNotification(context: Context, result: QuickCounterResult) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_STATUS_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_STATUS_ID,
                "Essential Key · Note vocali",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Conferma salvataggio note vocali e aggiunte rapide Essential Key"
            }
            manager.createNotificationChannel(channel)
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            14,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_STATUS_ID)
            .setSmallIcon(R.drawable.ic_mic_shortcut)
            .setContentTitle("+1 ${result.foodName} (${result.kcal.roundToInt()} kcal)")
            .setContentText("${result.grams.roundToInt()}g registrato · Oggi ×${result.todayCount}")
            .setContentIntent(openAppPending)
            .setSilent(true)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(QUICK_ADD_NOTIFICATION_ID, notif) }
    }

    private fun cancelPendingLongPressLocked() {
        longPressRunnable?.let { mainHandler.removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun acquireShortWakeLock(context: Context) {
        runCatching {
            val pm = context.getSystemService(PowerManager::class.java) ?: return
            val existing = pressWakeLock
            if (existing == null) {
                pressWakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "tangerines:essential_key_press"
                ).apply {
                    setReferenceCounted(false)
                }
            }
            pressWakeLock?.acquire(KEY_PRESS_WAKELOCK_TIMEOUT_MS)
        }
    }

    private fun releaseShortWakeLockLocked() {
        runCatching {
            pressWakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        }
    }

    private enum class HapticKind { START, STOP, CONFIRM }

    private fun triggerHaptic(context: Context, kind: HapticKind) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            val effect = when (kind) {
                HapticKind.START -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                    } else {
                        VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                    }
                }
                HapticKind.STOP -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, 28L, 45L, 28L), -1)
                    }
                }
                HapticKind.CONFIRM -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                    } else {
                        VibrationEffect.createOneShot(30L, VibrationEffect.DEFAULT_AMPLITUDE)
                    }
                }
            }
            vibrator.vibrate(effect)
        }
    }
}
