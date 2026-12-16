package com.yifeng.tangerines.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.yifeng.tangerines.R
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.data.repository.SendInputOutcome
import com.yifeng.tangerines.domain.model.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WidgetVoiceCaptureService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var speechRecognizer: SpeechRecognizer? = null
    private var lastPartialText: String = ""
    private var lastWidgetPartialPushAt: Long = 0L
    private var isFinalizing: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                mainHandler.post { handleManualStop() }
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                if (!enterForeground()) {
                    reportErrorAndStop("Permesso mic negato")
                    return START_NOT_STICKY
                }
                mainHandler.post { startRecognition() }
                return START_NOT_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun enterForeground(): Boolean {
        val notification = buildNotification("In ascolto dal widget...")
        return runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            true
        }.getOrDefault(false)
    }

    private fun startRecognition() {
        destroyRecognizer()
        isFinalizing = false
        lastPartialText = ""

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            reportErrorAndStop("Voce non disponibile")
            return
        }

        pushWidgetStatus(WidgetVoiceStatus.Recording(""))

        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                pushWidgetStatus(WidgetVoiceStatus.Recording(""))
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (!isFinalizing && lastPartialText.isNotBlank()) {
                    pushWidgetStatus(WidgetVoiceStatus.Processing(lastPartialText))
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    lastPartialText = partial
                    val now = System.currentTimeMillis()
                    if (now - lastWidgetPartialPushAt >= 350L) {
                        lastWidgetPartialPushAt = now
                        pushWidgetStatus(WidgetVoiceStatus.Recording(partial))
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val finalText = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                    .ifBlank { lastPartialText }

                destroyRecognizer()
                if (finalText.isBlank()) {
                    reportErrorAndStop("Nessuna voce rilevata")
                } else {
                    commitTranscript(finalText)
                }
            }

            override fun onError(error: Int) {
                val fallbackText = lastPartialText.trim()
                destroyRecognizer()
                if (fallbackText.isNotBlank() &&
                    (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)
                ) {
                    commitTranscript(fallbackText)
                    return
                }
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nessuna voce rilevata"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo scaduto"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permesso mic mancante"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Errore rete voce"
                    else -> "Registrazione interrotta"
                }
                reportErrorAndStop(msg)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(recognizerIntent)
    }

    private fun handleManualStop() {
        if (isFinalizing) return
        val recognizer = speechRecognizer
        if (recognizer != null && lastPartialText.isNotBlank()) {
            pushWidgetStatus(WidgetVoiceStatus.Processing(lastPartialText))
            runCatching { recognizer.stopListening() }
            // Safety fallback nel caso SpeechRecognizer non invii onResults dopo stopListening
            mainHandler.postDelayed({
                if (!isFinalizing && lastPartialText.isNotBlank()) {
                    val captured = lastPartialText
                    destroyRecognizer()
                    commitTranscript(captured)
                }
            }, 1_500L)
        } else {
            destroyRecognizer()
            serviceScope.launch {
                WidgetVoiceStateStore.update(WidgetVoiceStatus.Idle)
                TangerinesWidgetUpdater.refreshAll(applicationContext)
                stopSelf()
            }
        }
    }

    private fun commitTranscript(transcript: String) {
        if (isFinalizing) return
        isFinalizing = true
        serviceScope.launch {
            WidgetVoiceStateStore.update(WidgetVoiceStatus.Processing(transcript))
            TangerinesWidgetUpdater.refreshAll(applicationContext)

            val app = applicationContext as? TangerinesApplication
            val outcome = if (app != null) {
                runCatching {
                    app.trackerRepository.sendUserInput(
                        dateIso = DateUtils.todayIso(),
                        rawText = transcript
                    )
                }.getOrElse { SendInputOutcome.Failure(it.message ?: "Errore") }
            } else {
                SendInputOutcome.Failure("App non pronta")
            }

            when (outcome) {
                is SendInputOutcome.Success -> {
                    WidgetVoiceStateStore.update(WidgetVoiceStatus.Done("Registrato!"))
                }
                is SendInputOutcome.NoOp -> {
                    WidgetVoiceStateStore.update(WidgetVoiceStatus.Done("Ricevuto"))
                }
                is SendInputOutcome.Failure -> {
                    WidgetVoiceStateStore.update(WidgetVoiceStatus.Error("Non riconosciuto"))
                }
            }
            TangerinesWidgetUpdater.refreshAll(applicationContext)
            delay(2_400L)

            val current = WidgetVoiceStateStore.status.value
            if (current is WidgetVoiceStatus.Done || current is WidgetVoiceStatus.Error) {
                WidgetVoiceStateStore.update(WidgetVoiceStatus.Idle)
                TangerinesWidgetUpdater.refreshAll(applicationContext)
            }
            stopSelf()
        }
    }

    private fun reportErrorAndStop(message: String) {
        if (isFinalizing) return
        isFinalizing = true
        serviceScope.launch {
            WidgetVoiceStateStore.update(WidgetVoiceStatus.Error(message))
            TangerinesWidgetUpdater.refreshAll(applicationContext)
            delay(2_400L)
            if (WidgetVoiceStateStore.status.value is WidgetVoiceStatus.Error) {
                WidgetVoiceStateStore.update(WidgetVoiceStatus.Idle)
                TangerinesWidgetUpdater.refreshAll(applicationContext)
            }
            stopSelf()
        }
    }

    private fun pushWidgetStatus(status: WidgetVoiceStatus) {
        WidgetVoiceStateStore.update(status)
        serviceScope.launch {
            TangerinesWidgetUpdater.refreshAll(applicationContext)
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Registrazione vocale widget",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mostrata durante la registrazione rapida dal widget 2×1"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, WidgetVoiceCaptureService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic_shortcut)
            .setContentTitle("Tangerines")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post { destroyRecognizer() }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.yifeng.tangerines.WIDGET_VOICE_START"
        const val ACTION_STOP = "com.yifeng.tangerines.WIDGET_VOICE_STOP"
        private const val CHANNEL_ID = "tangerines_widget_voice"
        private const val NOTIFICATION_ID = 4102

        fun stopIfRunning(context: Context) {
            val intent = Intent(context, WidgetVoiceCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
