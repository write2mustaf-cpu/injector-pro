package com.haqinpro.app.engine

import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.error.ErrorInfo
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BatchStatus { QUEUED, RUNNING, DONE, FAILED }

data class BatchItem(
    val projectId: String,
    val name: String,
    val status: BatchStatus = BatchStatus.QUEUED,
    val error: ErrorInfo? = null,
    val output: File? = null,
)

data class BatchState(
    val running: Boolean = false,
    val finished: Boolean = false,
    val cancelled: Boolean = false,
    val currentIndex: Int = -1,
    val items: List<BatchItem> = emptyList(),
) {
    val completed: Int
        get() = items.count { it.status == BatchStatus.DONE || it.status == BatchStatus.FAILED }
    val succeeded: Int get() = items.count { it.status == BatchStatus.DONE }
}

/** Outcome of one queued item; the queue never inspects exceptions to decide. */
sealed interface BatchStep {
    data class Done(val output: File?) : BatchStep
    data class Failed(val info: ErrorInfo) : BatchStep
}

/**
 * Sequential queue behind the batch mode. One item failing is recorded on that item only,
 * so a broken package never blocks the rest; cancelling stops before the next item starts.
 */
class BatchRunner {

    private val _state = MutableStateFlow(BatchState())
    val state: StateFlow<BatchState> = _state.asStateFlow()

    private val cancelled = AtomicBoolean(false)

    suspend fun run(
        labels: List<Pair<String, String>>,
        execute: suspend (index: Int) -> BatchStep,
    ): BatchState {
        if (labels.isEmpty()) return _state.value
        cancelled.set(false)
        _state.value = BatchState(
            running = true,
            items = labels.map { BatchItem(it.first, it.second) },
        )

        for (index in labels.indices) {
            if (cancelled.get()) {
                _state.value = _state.value.copy(
                    running = false,
                    finished = true,
                    cancelled = true,
                    currentIndex = -1,
                )
                return _state.value
            }
            update(index) { it.copy(status = BatchStatus.RUNNING) }
            _state.value = _state.value.copy(currentIndex = index)
            val outcome = runCatching { execute(index) }.getOrElse { failure ->
                BatchStep.Failed(failure.toInfo())
            }
            update(index) {
                when (outcome) {
                    is BatchStep.Done -> it.copy(status = BatchStatus.DONE, output = outcome.output)
                    is BatchStep.Failed -> it.copy(status = BatchStatus.FAILED, error = outcome.info)
                }
            }
        }

        _state.value = _state.value.copy(running = false, finished = true, currentIndex = -1)
        return _state.value
    }

    fun cancel() {
        cancelled.set(true)
    }

    fun reset() {
        cancelled.set(false)
        _state.value = BatchState()
    }

    private fun update(index: Int, transform: (BatchItem) -> BatchItem) {
        _state.value = _state.value.copy(
            items = _state.value.items.mapIndexed { i, item ->
                if (i == index) transform(item) else item
            },
        )
    }

    private fun Throwable.toInfo(): ErrorInfo =
        (this as? com.haqinpro.core.error.EngineException)?.info
            ?: ErrorCatalog.of(ErrorCode.BUILD_FAILED, message)
}
