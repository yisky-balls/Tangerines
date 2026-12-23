package com.yifeng.tangerines.domain.model

enum class QueuedInputStatus {
    QUEUED,
    PROCESSING
}

data class QueuedUserInput(
    val id: String,
    val dateIso: String,
    val text: String,
    val imagePath: String? = null,
    val audioPath: String? = null,
    val audioDurationMs: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val status: QueuedInputStatus = QueuedInputStatus.QUEUED
)
