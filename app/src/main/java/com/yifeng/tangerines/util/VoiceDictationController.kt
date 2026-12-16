package com.yifeng.tangerines.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceDictationState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val rmsNormalized: Float = 0f,
    val error: String? = null
)

class VoiceDictationController(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(VoiceDictationState())
    val state: StateFlow<VoiceDictationState> = _state.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening() {
        cancelListening()
        if (!isAvailable()) {
            _state.value = VoiceDictationState(
                isListening = false,
                error = "Riconoscimento vocale non disponibile su questo dispositivo."
            )
            return
        }

        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = VoiceDictationState(isListening = true, partialText = "", rmsNormalized = 0.1f, error = null)
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val norm = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                if (_state.value.isListening) {
                    _state.value = _state.value.copy(rmsNormalized = norm)
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nessuna voce rilevata. Riprova."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo scaduto per la dettatura."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permesso microfono mancante."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Errore di rete nel riconoscimento vocale."
                    SpeechRecognizer.ERROR_AUDIO -> "Errore registrazione audio."
                    else -> null
                }
                _state.value = VoiceDictationState(isListening = false, partialText = "", rmsNormalized = 0f, error = msg)
                destroyRecognizer()
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                val fallback = _state.value.partialText.trim()
                _state.value = VoiceDictationState(isListening = false, partialText = "", rmsNormalized = 0f, error = null)
                destroyRecognizer()
                val finalText = text.ifBlank { fallback }
                if (finalText.isNotBlank()) {
                    onFinalTranscript(finalText)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _state.value = _state.value.copy(partialText = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        _state.value = VoiceDictationState(isListening = true, partialText = "", rmsNormalized = 0.1f, error = null)
        sr.startListening(intent)
    }

    /**
     * Ferma l'ascolto e invia subito il testo rilevato (o lascia concludere onResults).
     */
    fun stopListening() {
        val partial = _state.value.partialText.trim()
        val sr = recognizer
        if (sr != null && partial.isBlank()) {
            runCatching { sr.stopListening() }
            destroyRecognizer()
            _state.value = _state.value.copy(isListening = false, rmsNormalized = 0f)
        } else {
            runCatching { sr?.stopListening() }
            destroyRecognizer()
            _state.value = VoiceDictationState(isListening = false, partialText = "", rmsNormalized = 0f, error = null)
            if (partial.isNotBlank()) {
                onFinalTranscript(partial)
            }
        }
    }

    /**
     * Annulla la dettatura senza inviare alcun testo.
     */
    fun cancelListening() {
        destroyRecognizer()
        _state.value = VoiceDictationState(isListening = false, partialText = "", rmsNormalized = 0f, error = null)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun release() {
        destroyRecognizer()
    }

    private fun destroyRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
