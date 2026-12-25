package com.haqinpro.engine

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import com.haqinpro.core.util.StorageProbe
import org.junit.Test
import java.io.File


private val unlimitedStorage = StorageProbe { Long.MAX_VALUE }

class PipelineEndToEndTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private fun pipeline(workRoot: File): Pipeline =
        Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimitedStorage)

    private fun runPipeline(workRoot: File, spec: InjectionSpec, projectId: String): Pair<com.haqinpro.engine.pipeline.PipelineResult, List<Stage>> {
        val stages = mutableListOf<Stage>()
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val logger = EngineLogger()
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, logger, unlimitedStorage).execute(
            PipelineRequest(
                projectId = projectId,
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "$projectId-out.apk"),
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
        return result to stages
    }

    @Test
    fun `full pipeline injects into the launcher activity and signs the result`() {
        val workRoot = createTempDir("haqin-e2e")
        val spec = InjectionSpec(
            name = "اختبار",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "أهلاً بك", message = "هذه رسالة محقونة"),
            fab = FabSpec(enabled = true, iconEmoji = "★"),
        )
        val (result, stages) = runPipeline(workRoot, spec, "e2e-launcher")

        assertEquals(
            listOf(
                Stage.SELECTED, Stage.UNPACKED, Stage.ANALYZED, Stage.CONFIGURED,
                Stage.INJECTED, Stage.BUILT, Stage.ALIGNED, Stage.SIGNED, Stage.VERIFIED,
            ),
            stages,
        )
        val artifacts = File("build/artifacts").apply { mkdirs() }
        result.output.copyTo(File(artifacts, "e2e-out.apk"), overwrite = true)
        assertTrue("verification must pass: ${result.verification.errors}", result.verification.valid)
        assertTrue(result.verification.schemes.contains("v2"))
        assertTrue(result.output.exists() && result.output.length() > 0)
        assertEquals(listOf("com.haqinpro.fixture.MainActivity"), result.injectedTargets)
        val audit = result.audit ?: error("the pipeline must audit the delivered package")
        assertTrue(audit.summaryAr(), audit.ok)
        assertEquals(1, audit.entries.size)
        assertEquals(
            "com.haqinpro.fixture.MainActivity",
            com.haqinpro.engine.dex.DexAnalyzer.classNameOf(audit.entries.single().target),
        )
        assertNotNull("the payload dex must be in the final package", audit.payloadDex)

        ZipArchive.open(result.output).use { archive ->
            val names = archive.entries.map { it.name }
            assertTrue("payload dex must be added", names.contains("classes2.dex"))
            assertFalse("old v1 signature files must be stripped", names.any { it == "META-INF/CERT.RSA" || it == "META-INF/CERT.SF" })

            val manifest = AndroidManifest.parse(archive.readAll("AndroidManifest.xml")!!)
            val meta = manifest.application.childrenNamed("meta-data")
                .firstOrNull { it.androidText("name") == "${result.payloadPackage}.CONFIG" }
            assertNotNull("config meta-data must be present", meta)
            val config = com.haqinpro.core.model.PayloadConfig.decode(meta!!.androidText("value")!!)
            assertNotNull(config)
            assertEquals("أهلاً بك", config!!.dlg?.t)
            assertNotNull(config.btn)

            val payload = archive.readAll("classes2.dex")!!
            val payloadFile = File(workRoot, "payload-check.dex").apply { writeBytes(payload) }
            assertTrue(
                "payload dex must contain the renamed hook",
                String(payload, Charsets.ISO_8859_1).contains(result.payloadPackage.replace('.', '/') + "/Hook")
            )

            val classes = archive.readAll("classes.dex")!!
            DexInjector.verify(
                classes,
                listOf("Lcom/haqinpro/fixture/MainActivity;"),
                "L" + result.payloadPackage.replace('.', '/') + "/Hook;",
            )
        }
    }

    @Test
    fun `activity without onCreate gets a generated one`() {
        val workRoot = createTempDir("haqin-e2e-second")
        val spec = InjectionSpec(
            name = "ثانية",
            target = TargetSpec(TargetMode.SPECIFIC, listOf("com.haqinpro.fixture.SecondActivity")),
            dialog = DialogSpec(title = "مرحباً", message = "شاشة ثانية"),
            fab = FabSpec(enabled = false),
        )
        val (result, _) = runPipeline(workRoot, spec, "e2e-second")
        assertTrue(result.verification.valid)
        assertEquals(listOf("com.haqinpro.fixture.SecondActivity"), result.injectedTargets)
        assertTrue(result.audit?.summaryAr() ?: "no audit", result.audit?.ok == true)
        ZipArchive.open(result.output).use { archive ->
            val classes = archive.readAll("classes.dex")!!
            DexInjector.verify(
                classes,
                listOf("Lcom/haqinpro/fixture/SecondActivity;"),
                "L" + result.payloadPackage.replace('.', '/') + "/Hook;",
            )
        }
    }

    @Test
    fun `menu placement wires the payload into the host options menu`() {
        val workRoot = createTempDir("haqin-e2e-menu")
        val target = "com.haqinpro.fixture.MenuActivity"
        val spec = InjectionSpec(
            name = "قائمة",
            target = TargetSpec(TargetMode.SPECIFIC, listOf(target)),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(
                enabled = true,
                placement = com.haqinpro.core.model.FabPlacement.MENU,
                label = "قناتنا",
                action = com.haqinpro.core.model.ButtonAction.URL,
                value = "https://example.com",
            ),
        )
        val (result, _) = runPipeline(workRoot, spec, "e2e-menu")
        assertTrue("verification must pass: ${result.verification.errors}", result.verification.valid)
        assertEquals(listOf(target), result.injectedTargets)

        ZipArchive.open(result.output).use { archive ->
            val hook = "L" + result.payloadPackage.replace('.', '/') + "/Hook;"
            val classes = archive.readAll("classes.dex")!!
            val descriptor = "L" + target.replace('.', '/') + ";"
            DexInjector.verify(classes, listOf(descriptor), hook, setOf(descriptor))

            val payload = String(archive.readAll("classes2.dex")!!, Charsets.ISO_8859_1)
            assertTrue(
                "payload must ship the menu controller",
                payload.contains(result.payloadPackage.replace('.', '/') + "/MenuController"),
            )

            val manifest = AndroidManifest.parse(archive.readAll("AndroidManifest.xml")!!)
            val meta = manifest.application.childrenNamed("meta-data")
                .firstOrNull { it.androidText("name") == "${result.payloadPackage}.CONFIG" }
            val config = com.haqinpro.core.model.PayloadConfig.decode(meta!!.androidText("value")!!)
            assertEquals("MENU", config!!.btn?.md)
            assertEquals("قناتنا", config.btn?.lb)
        }
    }

    @Test
    fun `menu placement rejects the application target with a clear code`() {
        val workRoot = createTempDir("haqin-e2e-menu-app")
        val spec = InjectionSpec(
            name = "قائمة",
            target = TargetSpec(TargetMode.APPLICATION),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = true, placement = com.haqinpro.core.model.FabPlacement.MENU),
        )
        val error = runCatching { runPipeline(workRoot, spec, "e2e-menu-app") }.exceptionOrNull()
        assertNotNull(error)
        assertEquals(
            com.haqinpro.core.error.ErrorCode.CONFIG_INVALID,
            (error as com.haqinpro.core.error.EngineException).code,
        )
    }

    @Test
    fun `application mode works on a host without an application class`() {
        val workRoot = createTempDir("haqin-e2e-app")
        // The fixture declares no Application class: the payload's own App is registered instead
        // of failing the build.
        val spec = InjectionSpec(
            name = "تطبيق",
            target = TargetSpec(TargetMode.APPLICATION),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = false),
        )
        val (result, _) = runPipeline(workRoot, spec, "e2e-app")
        assertTrue("verification: ${result.verification.errors}", result.verification.valid)

        val archive = ZipArchive.open(result.output)
        val entry = archive.entries.first { it.name == "AndroidManifest.xml" }
        val manifest = AndroidManifest.parse(archive.read(entry))
        val name = manifest.application.androidText("name")
        assertNotNull("the payload application must be registered", name)
        assertTrue("unexpected application: $name", Regex("""x\.h[0-9a-f]{16}\.inj\.App""").matches(name!!))
    }
}
