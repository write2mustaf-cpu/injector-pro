package com.haqinpro.engine

import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.model.TriggerWhen
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.axml.AndroidManifest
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
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

/** Covers the resume / background triggers end to end, including hosts with no Application class. */
class TriggerInjectionTest {

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private val unlimitedStorage = StorageProbe { Long.MAX_VALUE }

    private fun run(workRoot: File, spec: InjectionSpec, id: String): File {
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val result = Pipeline(
            PayloadBuilder { payloadDex.readBytes() },
            EngineLogger(),
            unlimitedStorage,
        ).execute(
            PipelineRequest(
                projectId = id,
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "$id.apk"),
                signingKey = key,
            ),
            object : StageListener {
                override fun onStage(stage: Stage, status: StageStatus, message: String, detail: String?) {
                    if (status == StageStatus.FAILED) println("STAGE FAILED $stage: $message / $detail")
                }
            },
        )
        assertTrue("verification: ${result.verification.errors}", result.verification.valid)
        return result.output
    }

    private fun manifestOf(apk: File): AndroidManifest {
        val archive = ZipArchive.open(apk)
        val entry = archive.entries.first { it.name == "AndroidManifest.xml" }
        return AndroidManifest.parse(archive.read(entry))
    }

    private fun configOf(apk: File, manifest: AndroidManifest): Pair<String, String> {
        val metaKey = manifest.metaDataNames().firstOrNull { it.startsWith("x.h") && it.endsWith(".CONFIG") }
        assertNotNull("payload meta-data missing", metaKey)
        val raw = manifest.document.root.child("application")!!
            .childrenNamed("meta-data")
            .first { it.androidText("name") == metaKey }
            .androidText("value")!!
        return Regex("""x\.h([0-9a-f]{16})\.inj\.CONFIG""").find(metaKey!!)!!.groupValues[1] to raw
    }

    private fun dexBytes(apk: File): List<ByteArray> {
        val archive = ZipArchive.open(apk)
        return archive.entries
            .filter { it.name.matches(Regex("classes\\d*\\.dex")) }
            .map { archive.read(it) }
    }

    @Test
    fun `resume trigger rewrites onResume and marks the config`() {
        val workRoot = createTempDir("trigger-resume")
        val spec = InjectionSpec(
            name = "عودة",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "مرحباً بعودتك", message = "نص", whenTrigger = TriggerWhen.RESUME),
        )
        val output = run(workRoot, spec, "resume")
        val manifest = manifestOf(output)
        val (token, raw) = configOf(output, manifest)
        assertTrue("onResume flag missing in $raw", raw.contains("\"onResume\":true"))
        assertTrue("trigger name missing in $raw", raw.contains("\"RESUME\""))

        val hook = "Lx/h$token/inj/Hook;"
        val dex = com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile.fromInputStream(
            com.android.tools.smali.dexlib2.Opcodes.getDefault(),
            ByteArrayInputStream(dexBytes(output).first()),
        )
        val activity = dex.classes.first { it.type == "Lcom/haqinpro/fixture/MainActivity;" }
        val onResume = activity.methods.firstOrNull { it.name == "onResume" }
        assertNotNull("onResume must be created when the host has none", onResume)
        val calls = onResume!!.implementation!!.instructions
            .filterIsInstance<com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction>()
            .mapNotNull { it.reference as? com.android.tools.smali.dexlib2.iface.reference.MethodReference }
            .map { it.definingClass + "->" + it.name }
        assertTrue("payload call missing, found $calls", calls.contains("$hook->runResume"))
        assertTrue("super call missing, found $calls", calls.any { it.endsWith("->onResume") && !it.contains("x/h") })
    }

    @Test
    fun `background trigger registers the payload application when the host declares none`() {
        val workRoot = createTempDir("trigger-background")
        val spec = InjectionSpec(
            name = "عودة",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "اشتقنا لك", message = "نص", whenTrigger = TriggerWhen.BACKGROUND),
        )
        val output = run(workRoot, spec, "background")
        val manifest = manifestOf(output)
        val (token, raw) = configOf(output, manifest)
        assertTrue("onBackground flag missing in $raw", raw.contains("\"onBackground\":true"))
        assertEquals(
            "the payload application must be registered in the manifest",
            "x.h$token.inj.App",
            manifest.application.androidText("name"),
        )
        val payload = dexBytes(output).firstOrNull { bytes ->
            String(bytes, Charsets.ISO_8859_1).contains("Lx/h$token/inj/App;")
        }
        assertNotNull("the payload dex must carry the application class", payload)
    }
}
