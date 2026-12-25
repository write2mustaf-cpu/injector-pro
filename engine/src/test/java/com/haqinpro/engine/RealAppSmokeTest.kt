package com.haqinpro.engine

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.PayloadConfig
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.dex.DexInjector
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import com.haqinpro.engine.zip.ZipArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Injects into the app's own real debug APK: hundreds of classes across several dex files, a
 * Compose-heavy resource table and a manifest that already carries many components.
 *
 * Fixtures are small on purpose, so this is the only test that exercises the pipeline against a
 * build produced by the real Android toolchain. It skips (with a printed reason) when the APK has
 * not been assembled yet, which keeps `:engine:test` runnable before `assembleDebug`.
 */
class RealAppSmokeTest {

    private val payloadDex = File(System.getProperty("payloadDexPath"))

    private fun hostApk(): File {
        val explicit = System.getProperty("haqinSmokeApk")?.let(::File)
        if (explicit != null && explicit.isFile) return explicit
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, "app/build/outputs/apk/debug/app-debug.apk")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        return File("app/build/outputs/apk/debug/app-debug.apk")
    }

    @Test
    fun `a real app bundle survives unpack inject build align sign and verify`() {
        val host = hostApk()
        // A skipped test is invisible in a green build, so on CI a missing APK is a failure: the
        // workflow assembles the debug APK for exactly this test.
        if (System.getenv("CI") != null) {
            assertTrue(
                "CI يجب أن يبني app-debug.apk قبل الاختبارات — ${host.absolutePath}",
                host.isFile,
            )
            assertTrue("CI يجب أن يبني dex الحمولة — ${payloadDex.absolutePath}", payloadDex.isFile)
        } else {
            assumeTrue(
                "تخطٍّ: لا يوجد app-debug.apk (نفّذ assembleDebug أولاً) — ${host.absolutePath}",
                host.isFile,
            )
            assumeTrue("تخطٍّ: لا يوجد dex للحمولة", payloadDex.isFile)
        }

        val workRoot = createTempDir("haqin-real")
        val stages = mutableListOf<Stage>()
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val logger = EngineLogger()
        val spec = InjectionSpec(
            name = "اختبار حقيقي",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "حاقن برو", message = "اختبار على حزمة حقيقية"),
            fab = FabSpec(enabled = true, iconEmoji = "★"),
        )

        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, logger, StorageProbe { Long.MAX_VALUE }).execute(
            PipelineRequest(
                projectId = "real-smoke",
                inputApk = host,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "real-out.apk"),
                signingKey = key,
            ),
            object : StageListener {
                override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    if (status == StageStatus.SUCCEEDED) stages.add(stage)
                    if (status == StageStatus.FAILED) println("STAGE FAILED $stage: $message / $detail")
                }
            },
        )
        println(logger.toText())

        assertEquals(
            "كل المراحل يجب أن تنجح بترتيبها",
            listOf(
                Stage.SELECTED, Stage.UNPACKED, Stage.ANALYZED, Stage.CONFIGURED,
                Stage.INJECTED, Stage.BUILT, Stage.ALIGNED, Stage.SIGNED, Stage.VERIFIED,
            ),
            stages,
        )
        assertTrue("التحقق فشل: ${result.verification.errors}", result.verification.valid)
        assertTrue("يجب أن يبقى الحجم معقولاً", result.output.length() > host.length() / 2)

        ZipArchive.open(result.output).use { archive ->
            val names = archive.entries.map { it.name }
            val dexes = names.filter { DEX_NAME.matches(it) }.sortedBy(::dexIndex)
            val payloadName = dexes.lastOrNull()
            assertNotNull("لا يوجد dex للحمولة", payloadName)
            val payload = archive.readAll(payloadName!!)!!
            assertTrue(
                "الحمولة ليست داخل الحزمة الناتجة",
                String(payload, Charsets.ISO_8859_1).contains(result.payloadPackage.replace('.', '/') + "/Hook"),
            )

            val manifest = AndroidManifest.parse(archive.readAll("AndroidManifest.xml")!!)
            val meta = manifest.application.childrenNamed("meta-data")
                .firstOrNull { it.androidText("name") == "${result.payloadPackage}.CONFIG" }
            assertNotNull("إعدادات الحمولة مفقودة من manifest", meta)
            val config = PayloadConfig.decode(meta!!.androidText("value")!!)
            assertNotNull("الإعدادات المكتوبة غير قابلة للفك", config)
            assertEquals("حاقن برو", config!!.dlg?.t)
            assertEquals(1, result.injectedTargets.size)

            // In a multi-dex app the target class is not in classes.dex, and several files only
            // reference it. Verify each dex and require exactly one to own the rewritten class.
            val hook = "L" + result.payloadPackage.replace('.', '/') + "/Hook;"
            val targets = result.injectedTargets.map { "L" + it.replace('.', '/') + ";" }
            val verified = dexes.count { name ->
                runCatching { DexInjector.verify(archive.readAll(name)!!, targets, hook) }.isSuccess
            }
            assertEquals("يجب أن يحمل dex واحد فقط الفئة المحقونة مع مرجع الحمولة", 1, verified)
            assertTrue("الترتيب الرقمي للـ dex مطلوب", dexes.size >= 2)
        }
    }

    private companion object {
        val DEX_NAME = Regex("classes(\\d*)\\.dex")

        fun dexIndex(name: String): Int =
            DEX_NAME.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull() ?: 1
    }
}
