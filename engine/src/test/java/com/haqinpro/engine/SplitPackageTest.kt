package com.haqinpro.engine

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Severity
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val unlimited = StorageProbe { Long.MAX_VALUE }

/** The fixture container holds a real base APK plus one aapt2 density split. */
class SplitPackageTest {

    private val splits: File by lazy { File(System.getProperty("splitsFixturePath")) }
    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    @Test
    fun `unpack resolves the base and lists the config splits`() {
        val work = createTempDir("split-unpack")
        val unpacked = ApkAnalyzer().unpack(splits, work)
        assertEquals("APKS", unpacked.container)
        assertEquals(listOf("config.xxhdpi.apk"), unpacked.splitNames)
        assertEquals("com.haqinpro.fixture", unpacked.manifest.packageName)
    }

    @Test
    fun `a container renamed to apk is still recognised as a container`() {
        val renamed = File(createTempDir("split-renamed"), "package.apk")
        splits.copyTo(renamed)
        val unpacked = ApkAnalyzer().unpack(renamed, createTempDir("split-renamed-work"))
        assertEquals("APKS", unpacked.container)
        assertEquals(listOf("config.xxhdpi.apk"), unpacked.splitNames)
    }

    @Test
    fun `a plain apk named as a container is accepted as an apk`() {
        val misnamed = File(createTempDir("split-misnamed"), "bundle.apks")
        fixture.copyTo(misnamed)
        val unpacked = ApkAnalyzer().unpack(misnamed, createTempDir("split-misnamed-work"))
        assertEquals("APK", unpacked.container)
        assertTrue(unpacked.splitNames.isEmpty())
    }

    @Test
    fun `analysis flags the split package as a blocker with the merge command`() {
        val work = createTempDir("split-analyze")
        val unpacked = ApkAnalyzer().unpack(splits, work)
        val report = ApkAnalyzer().analyze(unpacked) { }
        val finding = report.findings.first { it.id == "split-package" }
        assertEquals(Severity.BLOCKER, finding.severity)
        assertTrue("suggestion must name the tool", finding.suggestionAr.contains("bundletool"))
        assertTrue(report.blockers.any { it.id == "split-package" })
    }

    @Test
    fun `pipeline refuses a split package instead of shipping a base-only apk`() {
        val workRoot = createTempDir("split-pipeline")
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "مقسّم",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = false),
        )
        val error = runCatching {
            Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimited).execute(
                PipelineRequest(
                    projectId = "split",
                    inputApk = splits,
                    spec = spec,
                    workRoot = workRoot,
                    outputFile = File(workRoot, "split-out.apk"),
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

        val engineError = error as? EngineException
        assertTrue("a split input must fail loudly, got $error", engineError != null)
        assertEquals(ErrorCode.SPLIT_APK, engineError!!.code)
        assertTrue(
            "the message must name the parts: ${engineError.message}",
            engineError.message!!.contains("config.xxhdpi.apk"),
        )
        assertTrue(
            "the message must give the universal command",
            engineError.message!!.contains("--mode=universal"),
        )
        assertTrue("no output may be produced", !File(workRoot, "split/split-out.apk").exists())
    }
}
