package com.yifeng.tangerines.widget

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface WidgetVoiceStatus {
    data object Idle : WidgetVoiceStatus
    data class Recording(val partialText: String = "") : WidgetVoiceStatus
    data class Processing(val transcript: String = "") : WidgetVoiceStatus
    data class Done(val summary: String = "Registrato!") : WidgetVoiceStatus
    data class Error(val message: String) : WidgetVoiceStatus
}

object WidgetVoiceStateStore {
    private val _status = MutableStateFlow<WidgetVoiceStatus>(WidgetVoiceStatus.Idle)
    val status: StateFlow<WidgetVoiceStatus> = _status.asStateFlow()

    fun update(newStatus: WidgetVoiceStatus) {
        _status.value = newStatus
    }
}
