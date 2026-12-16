package com.yifeng.tangerines.widget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Trampoline trasparente senza UI: porta brevemente il contesto in foreground per
 * rispettare le regole Android 14+ su FOREGROUND_SERVICE_TYPE_MICROPHONE senza aprire
 * l'app principale, lasciando l'utente direttamente sulla Home accanto al widget 2x1.
 */
class WidgetVoiceTrampolineActivity : ComponentActivity() {

    private val requestMicLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCaptureService()
        } else {
            showWidgetError("Abilita microfono")
        }
        finishSilently()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableTransitions()

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            startVoiceCaptureService()
            finishSilently()
        } else {
            requestMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceCaptureService() {
        val serviceIntent = Intent(this, WidgetVoiceCaptureService::class.java).apply {
            action = WidgetVoiceCaptureService.ACTION_START
        }
        runCatching {
            ContextCompat.startForegroundService(this, serviceIntent)
        }.onFailure {
            showWidgetError("Avvio mic fallito")
        }
    }

    private fun showWidgetError(message: String) {
        val appCtx = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            WidgetVoiceStateStore.update(WidgetVoiceStatus.Error(message))
            TangerinesWidgetUpdater.refreshAll(appCtx)
            delay(2_500)
            if (WidgetVoiceStateStore.status.value is WidgetVoiceStatus.Error) {
                WidgetVoiceStateStore.update(WidgetVoiceStatus.Idle)
                TangerinesWidgetUpdater.refreshAll(appCtx)
            }
        }
    }

    private fun disableTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun finishSilently() {
        finish()
        disableTransitions()
    }
}
