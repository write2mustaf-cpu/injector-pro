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
import com.haqinpro.engine.pipeline.ApkBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.RepackRequest
import com.haqinpro.engine.pipeline.RepackStats
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val unlimited = StorageProbe { Long.MAX_VALUE }

/** The normalizing strategy and the automatic retry that uses it. */
class RepackFallbackTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private class RecordingBuilder(
        private val failFirst: Boolean,
    ) : ApkBuilder() {
        val seen = mutableListOf<Boolean>()

        override fun build(request: RepackRequest): RepackStats {
            seen += request.normalize
            if (failFirst && seen.size == 1) {
                throw EngineException(ErrorCode.BUILD_FAILED, "مدخل غير قابل للنسخ المباشر")
            }
            return super.build(request)
        }
    }

    @Test
    fun `normalizing re-encodes every entry and still stores resources and libraries`() {
        val work = createTempDir("normalize")
        val output = File(work, "normalized.apk")
        ApkBuilder().build(
            RepackRequest(input = fixture, output = output, normalize = true, pageAlignment = 4096)
        )
        ZipArchive.open(output).use { archive ->
            val entries = archive.entries.filter { !it.isDirectory && !it.name.startsWith("META-INF/") }
            assertTrue("entries must survive", entries.size >= 5)
            val arsc = entries.firstOrNull { it.name == "resources.arsc" }
            if (arsc != null) assertTrue("resources.arsc must be stored", arsc.isStored)
            entries.filter { it.name.endsWith(".so") }.forEach {
                assertTrue("${it.name} must be stored", it.isStored)
                assertEquals("${it.name} must be aligned", 0L, it.dataOffset % 4096)
            }
            val dex = entries.first { it.name == "classes.dex" }
            assertTrue("small text entries may stay deflated or stored", dex.uncompressedSize > 0)
            assertEquals(
                "the manifest must be readable after re-encoding",
                "com.haqinpro.fixture",
                com.haqinpro.engine.axml.AndroidManifest.parse(archive.readAll("AndroidManifest.xml")!!).packageName,
            )
        }
    }

    @Test
    fun `a failed direct repack is retried with the normalizing strategy`() {
        val workRoot = createTempDir("fallback")
        val builder = RecordingBuilder(failFirst = true)
        val logger = EngineLogger()
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "بديل",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = false),
        )
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, logger, unlimited, builder = builder).execute(
            PipelineRequest(
                projectId = "fallback",
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "fallback-out.apk"),
                signingKey = key,
            ),
            object : StageListener {
                override fun onStage(
                    stage: com.haqinpro.core.model.Stage,
                    status: com.haqinpro.core.model.StageStatus,
                    message: String,
                    detail: String?,
                ) = Unit
            },
        )
        assertEquals("the direct attempt then the normalizing one", listOf(false, true), builder.seen)
        assertTrue("the retry must produce a signed apk: ${result.verification.errors}", result.verification.valid)
        assertTrue(
            "the retry must be visible in the log",
            logger.toText().contains("إعادة الترميز الكامل"),
        )
    }

    @Test
    fun `a failure that re-encoding cannot cure is not retried`() {
        val workRoot = createTempDir("no-retry")
        val builder = object : ApkBuilder() {
            var calls = 0
            override fun build(request: RepackRequest): RepackStats {
                calls++
                throw EngineException(ErrorCode.LOW_STORAGE, "لا مساحة")
            }
        }
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "لا",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "م", message = "ن"),
            fab = FabSpec(enabled = false),
        )
        val error = runCatching {
            Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimited, builder = builder).execute(
                PipelineRequest(
                    projectId = "no-retry",
                    inputApk = fixture,
                    spec = spec,
                    workRoot = workRoot,
                    outputFile = File(workRoot, "no-retry.apk"),
                    signingKey = key,
                ),
                object : StageListener {
                    override fun onStage(
                        stage: com.haqinpro.core.model.Stage,
                        status: com.haqinpro.core.model.StageStatus,
                        message: String,
                        detail: String?,
                    ) = Unit
                },
            )
        }.exceptionOrNull()

        assertEquals(ErrorCode.LOW_STORAGE, (error as EngineException).code)
        assertEquals("a storage failure must not be retried", 1, builder.calls)
    }
}
