package com.haqinpro.engine

import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.verify.ApkVerifierWrapper
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import com.haqinpro.core.util.StorageProbe
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/**
 * Runs the whole pipeline against a real, large, multi-dex APK (for example this
 * project's own debug build). Enabled with -DlargeApkPath=/path/to/app.apk.
 */

private val unlimitedStorage = StorageProbe { Long.MAX_VALUE }

class LargeApkInjectionTest {

    private val largeApk: File? = System.getProperty("largeApkPath")?.let(::File)
    private val payloadDex: File? = System.getProperty("payloadDexPath")?.let(::File)

    @Test
    fun `injects into a multi-dex application package`() {
        val input = largeApk
        val payload = payloadDex
        assumeTrue("no -DlargeApkPath given", input != null && input.exists())
        assumeTrue("no -DpayloadDexPath given", payload != null && payload.exists())

        // The input may be another module's build output that a parallel task is rewriting;
        // snapshot it first and skip when the snapshot is not a readable archive.
        val snapshot = File(createTempDir("haqin-large-input"), "large.apk")
        val readable = runCatching {
            input!!.copyTo(snapshot, overwrite = true)
            ZipArchive.open(snapshot).use { it.entries.size }
        }.getOrDefault(0)
        assumeTrue("the large apk is missing or being rebuilt", readable > 0)

        val workRoot = createTempDir("haqin-large")
        val logger = EngineLogger()
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "اختبار كبير",
            target = TargetSpec(mode = TargetMode.LAUNCHER),
            dialog = DialogSpec(
                title = "اختبار",
                message = "حمولة تجريبية",
                buttons = listOf(
                    DialogButtonSpec("حسناً", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
                ),
            ),
            fab = FabSpec(enabled = true),
        )
        val output = File(workRoot, "large-out.apk")
        val stages = mutableListOf<String>()
        val inputFile = snapshot
        val payloadFile = payload!!
        val result = Pipeline(PayloadBuilder { payloadFile.readBytes() }, logger, unlimitedStorage).execute(
            PipelineRequest(
                projectId = "large",
                inputApk = inputFile,
                spec = spec,
                workRoot = workRoot,
                outputFile = output,
                signingKey = key,
            ),
            object : StageListener {
                override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    if (status == StageStatus.SUCCEEDED) stages += stage.name
                    if (status == StageStatus.FAILED) println("FAILED $stage: $message / $detail")
                }
            },
        )

        println("stages: $stages")
        println("dex files: ${result.analysis.dexFiles.map { it.name }}")
        assertTrue("output exists", output.exists())
        assertEquals(
            listOf("UNPACKED", "ANALYZED", "CONFIGURED", "INJECTED", "BUILT", "ALIGNED", "SIGNED", "VERIFIED"),
            stages.filter { it != "SELECTED" },
        )

        val verification = ApkVerifierWrapper().verify(output, minSdk = 24)
        assertTrue("signature verifies: ${verification.errors}", verification.valid)
        assertNotNull(verification.signerSha256)

        ZipFile(output).use { zip ->
            val dexNames = zip.entries().toList().map { it.name }.filter { it.matches(Regex("classes\\d*\\.dex")) }
            assertTrue("input had ${result.analysis.dexFiles.size} dex, output has $dexNames", dexNames.size > result.analysis.dexFiles.size)
            val payloadPath = result.payloadPackage.replace('.', '/')
            val hasPayload = dexNames.any { name ->
                String(zip.getInputStream(zip.getEntry(name)!!).readBytes(), Charsets.ISO_8859_1)
                    .contains(payloadPath)
            }
            assertTrue("payload dex present in $dexNames", hasPayload)
        }

        ZipArchive.open(output).use { archive ->
            val manifest = archive.readAll("AndroidManifest.xml")
            assertNotNull(manifest)
            assertTrue("manifest is present", manifest!!.isNotEmpty())
        }
        val artifact = File("build/artifacts/large-out.apk")
        artifact.parentFile?.mkdirs()
        output.copyTo(artifact, overwrite = true)
        println("large apk result: ${artifact.absolutePath} (${artifact.length()} bytes)")
    }
}
