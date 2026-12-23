package com.yifeng.tangerines.essential

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface EssentialRecordingState {
    data object Idle : EssentialRecordingState
    data class Recording(val startedAtMs: Long, val filePath: String) : EssentialRecordingState
    data class Processing(val filePath: String, val durationMs: Long) : EssentialRecordingState
    data class Done(val summary: String) : EssentialRecordingState
    data class Error(val message: String) : EssentialRecordingState
}

enum class ShizukuStatus {
    NOT_INSTALLED,
    STOPPED,
    PERMISSION_REQUIRED,
    CONNECTING,
    CONNECTED,
    ERROR
}

/**
 * Stato condiviso leggero fra EssentialKeyAccessibilityService, EssentialShizukuBridge,
 * EssentialVoiceRecorderService e UI.
 */
object EssentialKeyBus {

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(ShizukuStatus.STOPPED)
    val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

    private val _shizukuDeviceInfo = MutableStateFlow<String?>(null)
    val shizukuDeviceInfo: StateFlow<String?> = _shizukuDeviceInfo.asStateFlow()

    private val _shizukuDetail = MutableStateFlow<String?>(null)
    val shizukuDetail: StateFlow<String?> = _shizukuDetail.asStateFlow()

    private val _isLearningKey = MutableStateFlow(false)
    val isLearningKey: StateFlow<Boolean> = _isLearningKey.asStateFlow()

    private val _lastLearnedEventInfo = MutableStateFlow<String?>(null)
    val lastLearnedEventInfo: StateFlow<String?> = _lastLearnedEventInfo.asStateFlow()

    private val _recordingState = MutableStateFlow<EssentialRecordingState>(EssentialRecordingState.Idle)
    val recordingState: StateFlow<EssentialRecordingState> = _recordingState.asStateFlow()

    fun setServiceConnected(connected: Boolean) {
        _isServiceConnected.value = connected
    }

    fun updateShizukuState(
        status: ShizukuStatus,
        deviceInfo: String? = _shizukuDeviceInfo.value,
        detail: String? = _shizukuDetail.value
    ) {
        _shizukuStatus.value = status
        _shizukuDeviceInfo.value = deviceInfo
        _shizukuDetail.value = detail
    }

    fun startLearningKey() {
        _lastLearnedEventInfo.value = null
        _isLearningKey.value = true
    }

    fun cancelLearningKey() {
        _isLearningKey.value = false
    }

    fun onKeyLearned(scanCode: Int, keyCode: Int) {
        _isLearningKey.value = false
        _lastLearnedEventInfo.value = "Tasto salvato: scanCode=$scanCode (0x${scanCode.toString(16)}, keyCode=$keyCode)"
    }

    fun clearLearnedInfo() {
        _lastLearnedEventInfo.value = null
    }

    fun updateRecordingState(state: EssentialRecordingState) {
        _recordingState.value = state
    }
}
