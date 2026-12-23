package com.yifeng.tangerines.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

object VoiceNoteHelper {

    private const val VOICE_DIR_NAME = "voice_notes"
    // Max 12 MB safety guard for inline Gemini audio payload (~40+ min at 48kbps)
    private const val MAX_AUDIO_BYTES = 12 * 1024 * 1024L

    fun createVoiceNoteFile(context: Context): File {
        val dir = File(context.filesDir, VOICE_DIR_NAME).apply { mkdirs() }
        val shortId = UUID.randomUUID().toString().take(8)
        return File(dir, "voice_${System.currentTimeMillis()}_$shortId.m4a")
    }

    suspend fun encodeAudioToBase64(path: String): String? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists() || file.length() <= 0L || file.length() > MAX_AUDIO_BYTES) {
            return@withContext null
        }
        runCatching {
            val bytes = file.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun pruneEmptyVoiceFiles(context: Context) {
        runCatching {
            val dir = File(context.filesDir, VOICE_DIR_NAME)
            if (!dir.exists()) return
            val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.length() == 0L && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    fun formatDuration(durationMs: Long?): String {
        val totalSec = ((durationMs ?: 0L).coerceAtLeast(0L) / 1_000L).toInt()
        val mins = totalSec / 60
        val secs = totalSec % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

data class VoicePlaybackState(
    val activePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

/**
 * Lettore audio singolo condiviso per riprodurre le note vocali salvate
 * direttamente nelle bolle Chat e nelle schede Note.
 * Prepara il MediaPlayer su Dispatchers.IO per mantenere la UI a 120 FPS senza jank.
 */
object VoiceNoteAudioPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val playToken = AtomicLong(0L)
    private var mediaPlayer: MediaPlayer? = null
    private var prepareJob: Job? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun togglePlay(path: String) {
        val current = _state.value
        if (current.activePath == path && mediaPlayer != null) {
            val mp = mediaPlayer ?: return
            if (mp.isPlaying) {
                runCatching { mp.pause() }
                progressJob?.cancel()
                _state.value = current.copy(
                    isPlaying = false,
                    positionMs = runCatching { mp.currentPosition }.getOrDefault(current.positionMs)
                )
            } else {
                runCatching { mp.start() }
                _state.value = current.copy(isPlaying = true)
                startProgressTicker()
            }
            return
        }

        stop()
        val token = playToken.incrementAndGet()

        prepareJob = scope.launch {
            val preparedPlayer = withContext(Dispatchers.IO) {
                val file = File(path)
                if (!file.exists() || file.length() <= 0L) return@withContext null
                val player = MediaPlayer()
                val ok = runCatching {
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    player.setDataSource(path)
                    player.prepare()
                    true
                }.getOrDefault(false)
                if (ok) player else {
                    runCatching { player.release() }
                    null
                }
            }

            if (preparedPlayer == null) return@launch

            if (playToken.get() != token) {
                runCatching { preparedPlayer.release() }
                return@launch
            }

            mediaPlayer = preparedPlayer
            val duration = runCatching { preparedPlayer.duration }.getOrDefault(0).coerceAtLeast(0)
            preparedPlayer.setOnCompletionListener {
                if (playToken.get() == token) stop()
            }
            preparedPlayer.setOnErrorListener { _, _, _ ->
                if (playToken.get() == token) stop()
                true
            }
            runCatching { preparedPlayer.start() }
            _state.value = VoicePlaybackState(
                activePath = path,
                isPlaying = true,
                positionMs = 0,
                durationMs = duration
            )
            startProgressTicker()
        }
    }

    fun stop() {
        playToken.incrementAndGet()
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            runCatching { old.stop() }
            runCatching { old.release() }
        }
        _state.value = VoicePlaybackState()
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(_state.value.durationMs)
                _state.value = _state.value.copy(
                    isPlaying = playing,
                    positionMs = pos,
                    durationMs = dur
                )
                if (!playing) break
                delay(120L)
            }
        }
    }
}
