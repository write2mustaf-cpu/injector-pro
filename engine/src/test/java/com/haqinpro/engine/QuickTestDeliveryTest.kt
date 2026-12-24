package com.haqinpro.engine

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.Hashing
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quick test must hand the user an installable trial, checked on disk, never a weaker build. */
class QuickTestDeliveryTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private fun run(workRoot: File, quickTest: Boolean): PipelineResult {
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        return Pipeline(
            PayloadBuilder { payloadDex.readBytes() },
            EngineLogger(),
            StorageProbe { Long.MAX_VALUE },
        ).execute(
            PipelineRequest(
                projectId = "quick",
                inputApk = fixture,
                spec = InjectionSpec(
                    name = "اختبار سريع",
                    target = TargetSpec(TargetMode.LAUNCHER),
                    dialog = DialogSpec(title = "تجربة", message = "رسالة"),
                ),
                workRoot = workRoot,
                outputFile = File(workRoot, "out/quick.apk"),
                signingKey = key,
                quickTest = quickTest,
            ),
            object : StageListener {
                override fun onStage(stage: com.haqinpro.core.model.Stage, status: com.haqinpro.core.model.StageStatus, message: String, detail: String?) = Unit
            },
        )
    }

    @Test
    fun a_quick_test_leaves_a_trial_copy_identical_to_the_delivered_package() {
        val workRoot = createTempDir("haqin-quick")
        val result = run(workRoot, quickTest = true)

        val trial = result.trial
        assertNotNull("quick test must produce a trial file", trial)
        assertTrue("the trial must exist on disk", trial!!.exists())
        assertEquals(
            Hashing.sha256Hex(result.output.readBytes()),
            Hashing.sha256Hex(trial.readBytes()),
        )
        assertTrue(result.verification.valid)
        assertTrue("the trial itself must pass the injection audit", result.audit?.ok == true)
        assertTrue("the trial name must be recognisable", trial.name.endsWith("-trial.apk"))
    }

    @Test
    fun a_normal_run_writes_no_trial() {
        val workRoot = createTempDir("haqin-quick-off")
        val result = run(workRoot, quickTest = false)
        assertNull(result.trial)
        assertTrue(result.verification.valid)
    }
}
