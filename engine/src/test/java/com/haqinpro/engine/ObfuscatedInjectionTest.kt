package com.haqinpro.engine

import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.dex.DexAnalyzer
import com.haqinpro.engine.dex.DexInjector
import com.haqinpro.engine.log.EngineLogger
import com.haqinpro.engine.payload.PayloadBuilder
import com.haqinpro.engine.pipeline.Pipeline
import com.haqinpro.engine.pipeline.PipelineRequest
import com.haqinpro.engine.pipeline.StageListener
import com.haqinpro.engine.sign.KeyStoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val unlimited = StorageProbe { Long.MAX_VALUE }

/**
 * The fixture is minified by R8: `BaseActivity` becomes `La;`, the helper disappears and debug
 * info is stripped. Injection must still land because the injector follows the real superclass
 * chain instead of trusting class names.
 */
class ObfuscatedInjectionTest {

    private val fixture: File by lazy { File(System.getProperty("obfuscatedFixturePath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private val obf = "Lcom/haqinpro/fixture/ObfActivity;"

    private fun classes(dex: ByteArray): Map<String, String?> =
        DexBackedDexFile.fromInputStream(Opcodes.getDefault(), dex.inputStream())
            .classes
            .associate { it.type to it.superclass }

    @Test
    fun `the fixture really is obfuscated and stripped`() {
        val work = createTempDir("obf-inspect")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val dex = unpacked.dexFiles.first().second.readBytes()
        val map = classes(dex)
        assertFalse("the helper must be stripped by R8", map.containsKey("Lcom/haqinpro/fixture/Helper;"))
        assertFalse("BaseActivity must be renamed", map.containsKey("Lcom/haqinpro/fixture/BaseActivity;"))
        assertEquals("ObfActivity must inherit from the renamed base", "La;", map[obf])
        assertTrue("the renamed base must exist", map.containsKey("La;"))
        assertEquals("Landroid/app/Activity;", map["La;"])
    }

    @Test
    fun `injection creates onCreate that calls the renamed parent`() {
        val work = createTempDir("obf-inject")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val hook = "Lx/h0123456789abcdef/inj/Hook;"
        val result = DexInjector.inject(
            dexBytes = unpacked.dexFiles.first().second.readBytes(),
            hookClass = hook,
            targets = setOf(obf),
        )
        assertTrue("must patch the obfuscated activity: ${result.injectedClasses}", obf in result.injectedClasses)
        DexInjector.verify(result.dex, result.injectedClasses, hook)

        val injected = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), result.dex.inputStream())
            .classes.first { it.type == obf }
        val onCreate = injected.methods.first { it.name == "onCreate" }
        val body = onCreate.implementation!!
        val superCall = body.instructions
            .filterIsInstance<com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction>()
            .first { (it.reference as? com.android.tools.smali.dexlib2.iface.reference.MethodReference)?.name == "onCreate" }
        val superRef = superCall.reference as com.android.tools.smali.dexlib2.iface.reference.MethodReference
        assertEquals("the super call must target the renamed base", "La;", superRef.definingClass)
        assertNotEquals("and never the activity itself", obf, superRef.definingClass)
        assertTrue(
            "the hook must be invoked after the super call",
            body.instructions.any {
                val ref = (it as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)?.reference
                ref is com.android.tools.smali.dexlib2.iface.reference.MethodReference && ref.definingClass == hook
            },
        )
    }

    @Test
    fun `the whole pipeline signs an obfuscated app`() {
        val workRoot = createTempDir("obf-pipeline")
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "مموّه",
            target = TargetSpec(TargetMode.ALL),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = false),
        )
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimited).execute(
            PipelineRequest(
                projectId = "obf",
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "obf-out.apk"),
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
        assertTrue("the obfuscated activity must be patched: ${result.injectedTargets}", result.injectedTargets.contains("com.haqinpro.fixture.ObfActivity"))
        val payloadDexInOutput = com.haqinpro.engine.zip.ZipArchive.open(result.output).use { archive ->
            archive.readAll("classes2.dex")
        }
        assertTrue("the payload dex must be added", payloadDexInOutput != null)
        val extracted = File(createTempDir("obf-out"), "classes2.dex").apply { writeBytes(payloadDexInOutput!!) }
        val hookDescriptor = "L" + result.payloadPackage.replace('.', '/') + "/Hook;"
        assertTrue(
            "the payload entry point must be present: $hookDescriptor",
            DexAnalyzer.containsClass(extracted, hookDescriptor),
        )
    }
}
