package com.haqinpro.engine

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The disk-space guard runs before anything else, so it must be the most predictable failure of
 * the whole line: a coded error, the two numbers the user needs, a log entry, and no leftovers.
 */
class StorageGuardTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private fun spec() = InjectionSpec(
        name = "مساحة",
        target = TargetSpec(TargetMode.LAUNCHER),
        dialog = DialogSpec(title = "عنوان", message = "نص"),
        fab = FabSpec(enabled = false),
    )

    private fun run(workRoot: File, usable: Long, logger: EngineLogger = EngineLogger()) =
        Pipeline(PayloadBuilder { payloadDex.readBytes() }, logger, StorageProbe { usable }).execute(
            PipelineRequest(
                projectId = "space",
                inputApk = fixture,
                spec = spec(),
                workRoot = workRoot,
                outputFile = File(workRoot, "out.apk"),
                signingKey = KeyStoreManager(File(workRoot, "keys")).defaultKey(),
            ),
            object : StageListener {
                override fun onStage(stage: com.haqinpro.core.model.Stage, status: com.haqinpro.core.model.StageStatus, message: String, detail: String?) = Unit
            },
        )

    /** Mirrors the pipeline estimate: three copies of the input plus a fixed headroom. */
    private fun neededFor(input: File) = input.length() * 3 + 96L * 1024 * 1024

    @Test
    fun a_full_volume_is_refused_before_any_copy() {
        val workRoot = createTempDir("haqin-space-zero")
        val logger = EngineLogger()
        val error = runCatching { run(workRoot, 0, logger) }.exceptionOrNull()

        assertTrue("يجب أن يُرفض الطلب بخطأ محرّك، لا استثناء عام: $error", error is EngineException)
        assertEquals(ErrorCode.LOW_STORAGE, (error as EngineException).code)
        assertFalse("لا يجب نسخ أي ملف", File(workRoot, "space/input.apk").exists())
        assertFalse("لا يجب ترك مجلد مشروع فارغ", File(workRoot, "space").exists())
        assertTrue(
            "السجل يجب أن يشرح سبب الرفض: ${logger.toText()}",
            logger.toText().contains("مساحة غير كافية"),
        )
        assertTrue("السجل يجب أن يذكر المطلوب والمتاح", logger.toText().contains("المتاح"))
    }

    @Test
    fun one_byte_short_is_still_refused() {
        val workRoot = createTempDir("haqin-space-short")
        val error = runCatching { run(workRoot, neededFor(fixture) - 1) }.exceptionOrNull()
        assertEquals(ErrorCode.LOW_STORAGE, (error as? EngineException)?.code)
    }

    @Test
    fun exactly_enough_space_lets_the_build_finish() {
        val workRoot = createTempDir("haqin-space-exact")
        val result = run(workRoot, neededFor(fixture))
        assertTrue("البناء يجب أن ينجح عند الحد الأدنى تماماً", result.verification.valid)
        assertTrue(result.output.isFile)
    }
}
