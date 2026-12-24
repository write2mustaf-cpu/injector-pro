package com.haqinpro.engine

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.PipelineResult
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A failure in signing must not cost the whole build: the aligned package is kept and the next
 * attempt starts from signing. A different spec, however, must never reuse the old bytes.
 */
class PipelineResumeTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private fun spec(title: String) = InjectionSpec(
        name = "استئناف",
        target = TargetSpec(TargetMode.LAUNCHER),
        dialog = DialogSpec(title = title, message = "رسالة"),
    )

    private fun run(
        workRoot: File,
        spec: InjectionSpec,
        projectId: String = "resume",
        keepWorkspace: Boolean = true,
        stages: MutableList<Stage> = mutableListOf(),
    ): PipelineResult {
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        return Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), StorageProbe { Long.MAX_VALUE })
            .execute(
                PipelineRequest(
                    projectId = projectId,
                    inputApk = fixture,
                    spec = spec,
                    workRoot = workRoot,
                    outputFile = File(workRoot, "$projectId-out.apk"),
                    signingKey = key,
                    keepWorkspace = keepWorkspace,
                ),
                object : StageListener {
                    override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                        if (status == StageStatus.SUCCEEDED) stages.add(stage)
                    }
                },
            )
    }

    @Test
    fun a_second_attempt_starts_at_signing_and_still_delivers_a_valid_package() {
        val workRoot = createTempDir("haqin-resume")
        val first = run(workRoot, spec("أول بناء"))
        assertNull("the first run builds everything", first.resumedFrom)

        val skipped = mutableListOf<Stage>()
        val second = run(workRoot, spec("أول بناء"), stages = skipped)

        assertEquals(Stage.SIGNED, second.resumedFrom)
        assertEquals(listOf(Stage.SIGNED, Stage.VERIFIED), skipped)
        assertTrue(second.verification.valid)
        assertTrue("the audit must still read the delivered file", second.audit?.ok == true)
        assertEquals(first.injectedTargets, second.injectedTargets)
        assertEquals(first.verification.schemes, second.verification.schemes)
        assertTrue(second.output.length() > 0)
    }

    @Test
    fun a_changed_spec_rebuilds_instead_of_reusing_stale_bytes() {
        val workRoot = createTempDir("haqin-resume-spec")
        run(workRoot, spec("نص أول"))
        val rebuilt = run(workRoot, spec("نص مختلف"))
        assertNull("different settings must not resume", rebuilt.resumedFrom)
        assertTrue(rebuilt.verification.valid)
    }

    @Test
    fun a_successful_run_cleans_the_resume_cache() {
        val workRoot = createTempDir("haqin-resume-clean")
        run(workRoot, spec("تنظيف"), keepWorkspace = false)
        val workspace = File(workRoot, "resume")
        assertTrue(
            "no cached package may survive a delivered build: ${workspace.list()?.toList()}",
            File(workspace, "resume-unsigned.apk").exists().not(),
        )
        assertTrue(File(workspace, "resume.json").exists().not())
    }
}
