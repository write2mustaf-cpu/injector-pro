package com.haqinpro.engine

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.ApkBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The fixture ships two real ARM libraries with extractNativeLibs=false. */
private val unlimited = StorageProbe { Long.MAX_VALUE }

class NativeLibraryRepackTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    @Test
    fun `analysis reports the ABIs and the unaligned-native notice`() {
        val work = createTempDir("native-analyze")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        assertEquals(listOf("arm64-v8a", "armeabi-v7a"), unpacked.abis)
        assertFalse("extractNativeLibs must stay false", unpacked.manifest.extractNativeLibs)

        val report = ApkAnalyzer().analyze(unpacked) { }
        assertNotNull(report.findings.firstOrNull { it.id == "unaligned-native" })
        assertEquals(emptyList<String>(), report.blockers.map { it.id })
    }

    @Test
    fun `repack keeps native libraries stored and page aligned`() {
        val workRoot = createTempDir("native-repack")
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "مكتبات",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = false),
        )
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimited).execute(
            PipelineRequest(
                projectId = "native",
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "native-out.apk"),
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
        assertTrue("signature must verify: ${result.verification.errors}", result.verification.valid)
        assertTrue("page alignment must hold", ApkBuilder.misalignedEntries(result.output).isEmpty())

        ZipArchive.open(result.output).use { archive ->
            val libs = archive.entries.filter { it.name.startsWith("lib/") && it.name.endsWith(".so") }
            assertEquals(2, libs.size)
            libs.forEach { entry ->
                assertTrue("${entry.name} must stay stored", entry.isStored)
                assertEquals("${entry.name} must be 4KB aligned", 0L, entry.dataOffset % 4096)
                assertTrue("${entry.name} must keep its bytes", archive.read(entry).size > 1024)
            }
            val manifest = AndroidManifest.parse(archive.readAll("AndroidManifest.xml")!!)
            assertFalse("extractNativeLibs must be preserved", manifest.extractNativeLibs)
            assertTrue("payload dex must still be added", archive.contains("classes2.dex"))
        }
    }
}
