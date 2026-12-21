package com.haqinpro.app.ui

import com.haqinpro.app.engine.BuildState
import com.haqinpro.app.ui.screens.StepState
import com.haqinpro.app.ui.screens.stepRows
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The build screen must never claim a step ran when the pipeline failed before it. */
class BuildStepStateTest {

    private fun failedAt(stage: Stage) = BuildState(
        running = false,
        stage = stage,
        status = StageStatus.FAILED,
        error = ErrorCatalog.of(ErrorCode.CONFIG_INVALID),
        finished = true,
    )

    @Test
    fun `a failure at configure leaves every later step skipped`() {
        val rows = stepRows(failedAt(Stage.CONFIGURED))
        val byStage = rows.associate { it.stage to it.state }

        assertEquals(StepState.FAILED, byStage[Stage.CONFIGURED])
        assertTrue(
            "steps after the failure must never look done",
            listOf(Stage.INJECTED, Stage.BUILT, Stage.ALIGNED, Stage.SIGNED, Stage.VERIFIED)
                .all { byStage[it] == StepState.SKIPPED },
        )
        assertEquals(StepState.DONE, byStage[Stage.ANALYZED])
    }

    @Test
    fun `verified is never done on a failed run`() {
        val rows = stepRows(failedAt(Stage.VERIFIED))
        assertEquals(StepState.FAILED, rows.first { it.stage == Stage.VERIFIED }.state)
    }

    @Test
    fun `a running step is reported as running not done`() {
        val rows = stepRows(BuildState(running = true, stage = Stage.INJECTED, status = StageStatus.STARTED))
        val byStage = rows.associate { it.stage to it.state }
        assertEquals(StepState.RUNNING, byStage[Stage.INJECTED])
        assertEquals(StepState.WAITING, byStage[Stage.BUILT])
        assertEquals(StepState.DONE, byStage[Stage.CONFIGURED])
    }

    @Test
    fun `an unknown failure stage claims no step was done`() {
        val rows = stepRows(
            BuildState(
                stage = Stage.FAILED,
                status = StageStatus.FAILED,
                error = ErrorCatalog.of(ErrorCode.CANCELLED),
                finished = true,
            ),
        )
        assertTrue(rows.all { it.state == StepState.WAITING })
    }

    @Test
    fun `a finished build marks every step done`() {
        val rows = stepRows(
            BuildState(
                running = false,
                stage = Stage.VERIFIED,
                status = StageStatus.SUCCEEDED,
                finished = true,
            ),
        )
        assertTrue(rows.all { it.state == StepState.DONE })
    }
}
