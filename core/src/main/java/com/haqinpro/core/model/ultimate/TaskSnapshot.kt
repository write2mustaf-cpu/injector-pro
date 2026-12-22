package com.haqinpro.core.model.ultimate

/** Live view of one engine task; every field is measured, never estimated. */
data class TaskSnapshot(
    val id: String,
    val engine: String,
    val projectId: String?,
    val title: String,
    val stage: String,
    val progress: Float,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val status: Status,
    val outputBytes: Long = 0,
    val inputBytes: Long = 0,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
) {
    enum class Status { RUNNING, DONE, FAILED, CANCELLED }

    val isFinished: Boolean get() = status != Status.RUNNING
    val elapsedMs: Long get() = (finishedAt ?: System.currentTimeMillis()) - startedAt
}
