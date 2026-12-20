package com.haqinpro.app.engine

import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchRunnerTest {

    private fun labels(vararg names: String) =
        names.mapIndexed { index, name -> "project-$index" to name }

    @Test
    fun runs_every_item_and_records_the_output() = runBlocking {
        val runner = BatchRunner()
        val visited = mutableListOf<Int>()

        val state = runner.run(labels("A", "B", "C")) { index ->
            visited += index
            BatchStep.Done(java.io.File("out-$index.apk"))
        }

        assertEquals(listOf(0, 1, 2), visited)
        assertEquals(3, state.succeeded)
        assertEquals(3, state.completed)
        assertTrue(state.finished)
        assertFalse(state.running)
        assertEquals("out-1.apk", state.items[1].output?.name)
    }

    @Test
    fun one_failure_does_not_stop_the_queue() = runBlocking {
        val runner = BatchRunner()
        val visited = mutableListOf<Int>()

        val state = runner.run(labels("A", "B", "C")) { index ->
            visited += index
            if (index == 1) {
                BatchStep.Failed(ErrorCatalog.of(ErrorCode.PROTECTED_APP, "packed"))
            } else {
                BatchStep.Done(null)
            }
        }

        assertEquals(listOf(0, 1, 2), visited)
        assertEquals(BatchStatus.FAILED, state.items[1].status)
        assertEquals(2, state.succeeded)
        assertEquals(3, state.completed)
        assertEquals(ErrorCode.PROTECTED_APP.code, state.items[1].error?.code)
        assertEquals(BatchStatus.DONE, state.items[2].status)
    }

    @Test
    fun a_thrown_exception_is_reported_as_an_item_error() = runBlocking {
        val runner = BatchRunner()

        val state = runner.run(labels("A", "B")) { index ->
            if (index == 0) error("boom") else BatchStep.Done(null)
        }

        assertEquals(BatchStatus.FAILED, state.items[0].status)
        assertNotNull(state.items[0].error)
        assertEquals(BatchStatus.DONE, state.items[1].status)
    }

    @Test
    fun cancelling_stops_before_the_next_item() = runBlocking {
        val runner = BatchRunner()
        val visited = mutableListOf<Int>()

        val state = runner.run(labels("A", "B", "C")) { index ->
            visited += index
            runner.cancel()
            BatchStep.Done(null)
        }

        assertEquals(listOf(0), visited)
        assertTrue(state.cancelled)
        assertTrue(state.finished)
        assertEquals(BatchStatus.DONE, state.items[0].status)
        assertEquals(BatchStatus.QUEUED, state.items[1].status)
        assertNull(state.items[1].error)
    }

    @Test
    fun reset_clears_the_previous_queue() = runBlocking {
        val runner = BatchRunner()
        runner.run(labels("A", "B")) { BatchStep.Done(null) }

        runner.reset()

        assertTrue(runner.state.value.items.isEmpty())
        assertFalse(runner.state.value.finished)
        assertEquals(-1, runner.state.value.currentIndex)
    }

    @Test
    fun an_empty_queue_leaves_the_state_untouched() = runBlocking {
        val runner = BatchRunner()

        val state = runner.run(emptyList()) { BatchStep.Done(null) }

        assertTrue(state.items.isEmpty())
        assertFalse(state.running)
    }
}
