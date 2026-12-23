package com.yifeng.tangerines.essential

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.yifeng.tangerines.MainActivity
import com.yifeng.tangerines.R
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.util.VoiceNoteAudioPlayer
import com.yifeng.tangerines.util.VoiceNoteHelper
import com.yifeng.tangerines.widget.TangerinesWidgetUpdater
import com.yifeng.tangerines.widget.WidgetVoiceStateStore
import com.yifeng.tangerines.widget.WidgetVoiceStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * ForegroundService dedicato alla registrazione audio AAC/M4A attivata dall'Essential Key.
 * Salva il file audio in modo persistente dentro Tangerines (filesDir/voice_notes/)
 * e lo accoda a TrackerRepository per la trascrizione ed elaborazione multimodale con Gemini.
 */
class EssentialVoiceRecorderService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var mediaRecorder: MediaRecorder? = null
    private var currentOutputFile: File? = null
    private var recordingStartedAtMs: Long = 0L
    private var isRecording: Boolean = false
    private var maxDurationRunnable: Runnable? = null
    private var recordingWakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!EssentialDeviceSupport.isNothingDevice()) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_START -> handleStartRecording()
            ACTION_STOP_AND_PROCESS -> handleStopAndProcess()
            ACTION_CANCEL -> handleCancelRecording()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun handleStartRecording() {
        if (isRecording) return

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            reportFailureAndStop("Permesso microfono mancante: abilitalo nelle Impostazioni di Tangerines.")
            return
        }

        if (!enterForeground("Registrazione vocale in corso...")) {
            reportFailureAndStop("Impossibile avviare il microfono in background.")
            return
        }

        // Ferma eventuale riproduzione vocale per non registrare il proprio altoparlante
        VoiceNoteAudioPlayer.stop()
        acquireRecordingWakeLock()

        val outFile = VoiceNoteHelper.createVoiceNoteFile(this)
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val started = runCatching {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioChannels(1)
            recorder.setAudioSamplingRate(24_000)
            recorder.setAudioEncodingBitRate(48_000)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            true
        }.getOrElse {
            runCatching { recorder.release() }
            runCatching { outFile.delete() }
            false
        }

        if (!started) {
            reportFailureAndStop("Errore avvio microfono.")
            return
        }

        mediaRecorder = recorder
        currentOutputFile = outFile
        recordingStartedAtMs = System.currentTimeMillis()
        isRecording = true

        EssentialKeyBus.updateRecordingState(
            EssentialRecordingState.Recording(
                startedAtMs = recordingStartedAtMs,
                filePath = outFile.absolutePath
            )
        )
        pushWidgetStatus(WidgetVoiceStatus.Recording("Essential Key..."))

        // Limite di sicurezza 3 minuti
        val timeout = Runnable {
            if (isRecording) {
                handleStopAndProcess()
            }
        }
        maxDurationRunnable = timeout
        mainHandler.postDelayed(timeout, MAX_RECORDING_MS)
    }

    private fun handleStopAndProcess() {
        cancelTimeout()
        if (!isRecording) {
            stopSelf()
            return
        }
        isRecording = false

        val outFile = currentOutputFile
        val durationMs = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L)
        releaseRecorderSafely()
        releaseRecordingWakeLock()
        currentOutputFile = null

        if (outFile == null || !outFile.exists() || outFile.length() <= 0L || durationMs < MIN_VALID_DURATION_MS) {
            runCatching { outFile?.delete() }
            EssentialKeyBus.updateRecordingState(EssentialRecordingState.Idle)
            pushWidgetStatus(WidgetVoiceStatus.Idle)
            stopSelf()
            return
        }

        val path = outFile.absolutePath
        EssentialKeyBus.updateRecordingState(EssentialRecordingState.Processing(path, durationMs))
        pushWidgetStatus(WidgetVoiceStatus.Processing("Nota vocale (${VoiceNoteHelper.formatDuration(durationMs)})"))

        // Accoda subito l'audio nel worker persistente di TangerinesApplication (così possiamo rilasciare subito il microfono!)
        val app = applicationContext as? TangerinesApplication
        if (app != null) {
            app.trackerRepository.enqueueAudioInput(
                dateIso = DateUtils.todayIso(),
                audioPath = path,
                audioDurationMs = durationMs
            )
            postCompletionNotification(
                title = "Nota vocale salvata (${VoiceNoteHelper.formatDuration(durationMs)})",
                body = "Tangerines sta elaborando l'audio con Gemini."
            )
            EssentialKeyBus.updateRecordingState(
                EssentialRecordingState.Done("Nota vocale salvata (${VoiceNoteHelper.formatDuration(durationMs)})")
            )
            serviceScope.launch {
                delay(2_200L)
                if (EssentialKeyBus.recordingState.value is EssentialRecordingState.Done) {
                    EssentialKeyBus.updateRecordingState(EssentialRecordingState.Idle)
                }
                if (WidgetVoiceStateStore.status.value is WidgetVoiceStatus.Processing) {
                    WidgetVoiceStateStore.update(WidgetVoiceStatus.Idle)
                    TangerinesWidgetUpdater.refreshAll(applicationContext)
                }
            }
        } else {
            EssentialKeyBus.updateRecordingState(EssentialRecordingState.Error("App non pronta."))
        }

        stopSelf()
    }

    private fun handleCancelRecording() {
        cancelTimeout()
        isRecording = false
        releaseRecorderSafely()
        releaseRecordingWakeLock()
        runCatching { currentOutputFile?.delete() }
        currentOutputFile = null
        EssentialKeyBus.updateRecordingState(EssentialRecordingState.Idle)
        pushWidgetStatus(WidgetVoiceStatus.Idle)
        stopSelf()
    }

    private fun releaseRecorderSafely() {
        val recorder = mediaRecorder
        mediaRecorder = null
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
    }

    private fun cancelTimeout() {
        maxDurationRunnable?.let { mainHandler.removeCallbacks(it) }
        maxDurationRunnable = null
    }

    private fun acquireRecordingWakeLock() {
        runCatching {
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (recordingWakeLock == null) {
                recordingWakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "tangerines:essential_voice_record"
                ).apply {
                    setReferenceCounted(false)
                }
            }
            recordingWakeLock?.acquire(MAX_RECORDING_MS + 15_000L)
        }
    }

    private fun releaseRecordingWakeLock() {
        runCatching {
            recordingWakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        }
    }

    private fun reportFailureAndStop(message: String) {
        releaseRecordingWakeLock()
        EssentialKeyBus.updateRecordingState(EssentialRecordingState.Error(message))
        pushWidgetStatus(WidgetVoiceStatus.Error("Errore mic"))
        postCompletionNotification("Essential Key", message)
        serviceScope.launch {
            delay(2_500L)
            if (EssentialKeyBus.recordingState.value is EssentialRecordingState.Error) {
                EssentialKeyBus.updateRecordingState(EssentialRecordingState.Idle)
            }
            if (WidgetVoiceStateStore.status.value is WidgetVoiceStatus.Error) {
                WidgetVoiceStateStore.update(WidgetVoiceStatus.Idle)
                TangerinesWidgetUpdater.refreshAll(applicationContext)
            }
        }
        stopSelf()
    }

    private fun pushWidgetStatus(status: WidgetVoiceStatus) {
        WidgetVoiceStateStore.update(status)
        serviceScope.launch {
            TangerinesWidgetUpdater.refreshAll(applicationContext)
        }
    }

    private fun enterForeground(statusText: String): Boolean {
        val notification = buildRecordingNotification(statusText)
        return runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, RECORDING_NOTIFICATION_ID, notification, fgsType)
            true
        }.getOrDefault(false)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val recordingChannel = NotificationChannel(
            CHANNEL_RECORDING_ID,
            "Essential Key · Registrazione",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notifica attiva durante la registrazione vocale da Essential Key"
            setShowBadge(false)
        }
        val statusChannel = NotificationChannel(
            CHANNEL_STATUS_ID,
            "Essential Key · Note vocali",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Conferma salvataggio ed elaborazione delle note vocali"
        }
        manager.createNotificationChannel(recordingChannel)
        manager.createNotificationChannel(statusChannel)
    }

    private fun buildRecordingNotification(text: String): Notification {
        val stopPending = PendingIntent.getService(
            this,
            10,
            Intent(this, EssentialVoiceRecorderService::class.java).apply { action = ACTION_STOP_AND_PROCESS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPending = PendingIntent.getService(
            this,
            11,
            Intent(this, EssentialVoiceRecorderService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openAppPending = PendingIntent.getActivity(
            this,
            12,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_RECORDING_ID)
            .setSmallIcon(R.drawable.ic_mic_shortcut)
            .setContentTitle("Tangerines · Essential Key")
            .setContentText(text)
            .setContentIntent(openAppPending)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "Salva", stopPending)
            .addAction(0, "Annulla", cancelPending)
            .build()
    }

    private fun postCompletionNotification(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            13,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_STATUS_ID)
            .setSmallIcon(R.drawable.ic_mic_shortcut)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .build()
        runCatching {
            getSystemService(NotificationManager::class.java)?.notify(STATUS_NOTIFICATION_ID, notif)
        }
    }

    override fun onDestroy() {
        cancelTimeout()
        if (isRecording) {
            releaseRecorderSafely()
            isRecording = false
        }
        releaseRecordingWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.yifeng.tangerines.ESSENTIAL_VOICE_START"
        const val ACTION_STOP_AND_PROCESS = "com.yifeng.tangerines.ESSENTIAL_VOICE_STOP"
        const val ACTION_CANCEL = "com.yifeng.tangerines.ESSENTIAL_VOICE_CANCEL"

        private const val CHANNEL_RECORDING_ID = "tangerines_essential_recording"
        private const val CHANNEL_STATUS_ID = "tangerines_essential_status"
        private const val RECORDING_NOTIFICATION_ID = 4201
        private const val STATUS_NOTIFICATION_ID = 4202

        private const val MIN_VALID_DURATION_MS = 400L
        private const val MAX_RECORDING_MS = 180_000L

        fun startRecording(context: Context) {
            val intent = Intent(context, EssentialVoiceRecorderService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stopAndProcess(context: Context) {
            val intent = Intent(context, EssentialVoiceRecorderService::class.java).apply {
                action = ACTION_STOP_AND_PROCESS
            }
            runCatching {
                context.startService(intent)
            }
        }

        fun cancelRecording(context: Context) {
            val intent = Intent(context, EssentialVoiceRecorderService::class.java).apply {
                action = ACTION_CANCEL
            }
            runCatching {
                context.startService(intent)
            }
        }
    }
}
