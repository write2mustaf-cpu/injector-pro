package com.haqinpro.engine.tasks

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.TaskSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * One place that knows what the engine is doing right now.
 *
 * Every long engine operation is wrapped in [run], which publishes progress, records the measured
 * input/output sizes and turns an exception into a failed snapshot with the same Arabic message the
 * UI shows. Nothing is estimated: byte counts and durations come from the operation itself.
 */
class TaskRegistry(private val limit: Int = 50) {

    private val lock = Any()
    private val snapshots = MutableStateFlow<List<TaskSnapshot>>(emptyList())

    val tasks: StateFlow<List<TaskSnapshot>> = snapshots.asStateFlow()

    val running: List<TaskSnapshot> get() = snapshots.value.filter { !it.isFinished }

    fun latest(projectId: String? = null): TaskSnapshot? =
        snapshots.value.firstOrNull { projectId == null || it.projectId == projectId }

    fun <T> run(
        engine: String,
        title: String,
        projectId: String? = null,
        inputBytes: () -> Long = { 0 },
        block: (Progress) -> T,
    ): T {
        val id = UUID.randomUUID().toString()
        val started = System.currentTimeMillis()
        publish(
            TaskSnapshot(
                id = id,
                engine = engine,
                projectId = projectId,
                title = title,
                stage = "",
                progress = 0f,
                startedAt = started,
                status = TaskSnapshot.Status.RUNNING,
                inputBytes = runCatching(inputBytes).getOrDefault(0),
            ),
        )
        val progress = Progress { stage, fraction ->
            update(id) { it.copy(stage = stage, progress = fraction.coerceIn(0f, 1f)) }
        }
        return try {
            val value = block(progress)
            val bytes = when (value) {
                is java.io.File -> value.length()
                is ByteArray -> value.size.toLong()
                else -> 0L
            }
            finish(
                id,
                TaskSnapshot.Status.DONE,
                outputBytes = bytes,
            )
            value
        } catch (error: Throwable) {
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "فشل غير معروف أثناء $title"
            finish(id, TaskSnapshot.Status.FAILED, error = message)
            if (error is EngineException) throw error
            throw EngineException.wrap(ErrorCode.ANALYSIS_FAILED, error, message)
        }
    }

    fun cancel(id: String) {
        update(id) {
            if (it.isFinished) it else it.copy(
                status = TaskSnapshot.Status.CANCELLED,
                finishedAt = System.currentTimeMillis(),
                stage = "أُلغي",
            )
        }
    }

    fun clearFinished() {
        snapshots.value = snapshots.value.filter { !it.isFinished }
    }

    fun addWarning(id: String, warning: String) {
        update(id) { it.copy(warnings = it.warnings + warning) }
    }

    class Progress internal constructor(private val sink: (String, Float) -> Unit) {
        fun stage(name: String, fraction: Float) = sink(name, fraction)
    }

    private fun publish(snapshot: TaskSnapshot) {
        synchronized(lock) {
            snapshots.value = (listOf(snapshot) + snapshots.value).take(limit)
        }
    }

    private fun update(id: String, transform: (TaskSnapshot) -> TaskSnapshot) {
        synchronized(lock) {
            snapshots.value = snapshots.value.map { if (it.id == id) transform(it) else it }
        }
    }

    private fun finish(
        id: String,
        status: TaskSnapshot.Status,
        outputBytes: Long = 0,
        error: String? = null,
    ) {
        update(id) {
            if (it.isFinished) return@update it
            it.copy(
                status = status,
                finishedAt = System.currentTimeMillis(),
                progress = if (status == TaskSnapshot.Status.DONE) 1f else it.progress,
                outputBytes = outputBytes,
                error = error,
            )
        }
    }
}
