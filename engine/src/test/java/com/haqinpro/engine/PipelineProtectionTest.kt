package com.haqinpro.engine

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.model.ultimate.ProtectionLevel
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.PipelineResult
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.protection.ProtectionCore
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val unlimitedStorage = StorageProbe { Long.MAX_VALUE }

/**
 * Proves that the protection levels survive the whole pipeline: the value written into the manifest
 * of a real, signed APK must be the exact string the payload can decode at runtime, and the audit
 * performed by the pipeline must agree with what is physically inside the package.
 */
class PipelineProtectionTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }
    private val protection = ProtectionCore()

    private fun run(workRoot: File, level: ProtectionLevel, id: String): PipelineResult {
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        return Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimitedStorage).execute(
            PipelineRequest(
                projectId = id,
                inputApk = fixture,
                spec = InjectionSpec(
                    name = "حماية",
                    target = TargetSpec(TargetMode.LAUNCHER),
                    dialog = DialogSpec(title = "عنوان سري", message = "نص محقون للاختبار"),
                ),
                workRoot = workRoot,
                outputFile = File(workRoot, "$id-out.apk"),
                signingKey = key,
                protection = level,
            ),
            object : StageListener {
                override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    if (status == StageStatus.FAILED) println("STAGE FAILED $stage: $message / $detail")
                }
            },
        )
    }

    private fun metaData(output: File): Map<String, String> = ZipArchive.open(output).use { archive ->
        val entry = archive.entry("AndroidManifest.xml")!!
        AndroidManifest.parse(archive.read(entry)).metaData()
    }

    private fun payloadDexNames(output: File): List<String> = ZipArchive.open(output).use { archive ->
        archive.entries.map { it.name }.filter { it.endsWith(".dex") && !it.contains('/') }
    }

    @Test
    fun `standard level encrypts the injected config and the payload can decode it`() {
        val workRoot = createTempDir("haqin-prot-standard")
        val result = run(workRoot, ProtectionLevel.STANDARD, "standard")

        assertEquals(ProtectionLevel.STANDARD, result.protection)
        assertTrue("التدقيق يجب أن يمر بلا مشاكل: ${result.protectionNotes}", result.protectionNotes.isEmpty())

        val meta = metaData(result.output)
        val configKey = protection.configKey(result.payloadPackage)
        val stored = meta[configKey]
        assertNotNull("لا توجد إعدادات محقونة", stored)
        assertTrue("الإعدادات يجب أن تكون مشفّرة ببادئة ~", stored!!.startsWith("~"))
        assertFalse("نص الدايلوك يجب ألا يظهر صريحاً", stored.contains("عنوان سري"))
        assertTrue("بصمة التوقيع لا تُكتب في المستوى المتوسط", meta[protection.signatureKey(result.payloadPackage)] == null)

        val decoded = protection.decodeConfig(stored, result.payloadPackage)
        assertTrue("الإعدادات المفكوكة يجب أن تحمل عنوان الدايلوك", decoded.contains("عنوان سري"))
        assertTrue(decoded.trimStart().startsWith("{"))
    }

    @Test
    fun `hardened level embeds the signer digest and it matches the real certificate`() {
        val workRoot = createTempDir("haqin-prot-hardened")
        val result = run(workRoot, ProtectionLevel.HARDENED, "hardened")

        assertEquals(ProtectionLevel.HARDENED, result.protection)
        assertTrue(result.protectionNotes.isEmpty())
        assertTrue("يجب أن يكون هناك dex مستقل للحمولة", payloadDexNames(result.output).size >= 2)

        val meta = metaData(result.output)
        val digest = meta[protection.signatureKey(result.payloadPackage)]
        assertNotNull("بصمة التوقيع غائبة", digest)
        assertEquals(64, digest!!.length)
        assertTrue(digest.all { it in "0123456789abcdefABCDEF" })
        assertEquals(
            "البصمة المدمجة يجب أن تساوي شهادة الحزمة النهائية",
            result.verification.signerSha256!!.lowercase(),
            digest!!.lowercase(),
        )
        assertTrue(protection.decodeConfig(meta[protection.configKey(result.payloadPackage)]!!, result.payloadPackage)
            .contains("عنوان سري"))
    }

    @Test
    fun `no protection leaves the config readable and writes no digest`() {
        val workRoot = createTempDir("haqin-prot-none")
        val result = run(workRoot, ProtectionLevel.NONE, "none")
        val meta = metaData(result.output)
        val stored = meta[protection.configKey(result.payloadPackage)]!!
        assertFalse(stored.startsWith("~"))
        assertTrue(stored.contains("عنوان سري"))
        assertTrue(meta[protection.signatureKey(result.payloadPackage)] == null)
    }

    @Test
    fun `a tampered digest is caught by the audit`() {
        val workRoot = createTempDir("haqin-prot-tamper")
        val result = run(workRoot, ProtectionLevel.HARDENED, "tamper")
        val meta = metaData(result.output).toMutableMap()
        val key = protection.signatureKey(result.payloadPackage)
        meta[key] = "0".repeat(64)
        val problems = protection.audit(ProtectionLevel.HARDENED, result.payloadPackage, meta, result.verification.signerSha256)
        assertTrue("التدقيق يجب أن يكشف البصمة المعدّلة: $problems", problems.any { it.contains("لا تطابق") })
    }

    @Test
    fun `config from a different payload package cannot be decoded`() {
        val encoded = protection.encodeConfig("""{"t":"secret"}""", ProtectionLevel.STANDARD, "x.aaaa.inj")
        assertTrue(encoded.startsWith("~"))
        val wrong = runCatching { protection.decodeConfig(encoded, "x.bbbb.inj") }
        // A wrong key must never yield the original text: either garbage or a decode failure.
        assertTrue(wrong.isFailure || !wrong.getOrNull().orEmpty().contains("secret"))
    }

    @Test
    fun `corrupt encrypted config is reported instead of crashing`() {
        try {
            protection.decodeConfig("~@@@not-base64@@@", "x.aaaa.inj")
            throw AssertionError("قبل إعدادات تالفة")
        } catch (error: EngineException) {
            assertTrue(error.message!!.contains("تالفة"))
        }
    }
}
