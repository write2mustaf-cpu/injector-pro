package com.haqinpro.engine

import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.util.StorageProbe
import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.dex.DexInjector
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

/**
 * The fixture is a Kotlin activity compiled by kotlinc and minified by R8: lazy delegate,
 * lambda field, data class, companion object and compiler-inserted calls. Patching onCreate
 * must keep every one of those instructions.
 */
class KotlinFixtureInjectionTest {

    private val fixture: File by lazy { File(System.getProperty("kotlinFixturePath")) }
    private val payloadDex: File by lazy { File(System.getProperty("payloadDexPath")) }

    private val target = "Lcom/haqinpro/fixturekt/KtActivity;"

    private fun dex(bytes: ByteArray) = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), bytes.inputStream())

    @Test
    fun `the fixture is a real Kotlin build`() {
        val work = createTempDir("kt-inspect")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val bytes = unpacked.dexFiles.first().second.readBytes()
        val classes = dex(bytes).classes.associateBy { it.type }
        assertTrue("the activity must exist", classes.containsKey(target))
        val report = classes["Lcom/haqinpro/fixturekt/KtActivity\$Report;"]
        assertTrue("the data class must survive shrinking", report != null)
        assertTrue(
            "the generated copy method is kotlinc-only",
            report!!.methods.any { it.name == "copy\$default" },
        )
        assertEquals("Landroid/app/Activity;", classes[target]!!.superclass)
    }

    @Test
    fun `injection preserves every original instruction of the Kotlin onCreate`() {
        val work = createTempDir("kt-inject")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val original = unpacked.dexFiles.first().second.readBytes()
        val hook = "Lx/h0123456789abcdef/inj/Hook;"

        fun onCreateOf(bytes: ByteArray) = dex(bytes).classes.first { it.type == target }
            .methods.first { it.name == "onCreate" }.implementation!!

        val before = onCreateOf(original).instructions.toList()
        val result = DexInjector.inject(dexBytes = original, hookClass = hook, targets = setOf(target))
        DexInjector.verify(result.dex, result.injectedClasses, hook)
        val after = onCreateOf(result.dex).instructions.toList()

        fun isHook(instruction: Any?): Boolean {
            val ref = (instruction as? ReferenceInstruction)?.reference
            return ref is MethodReference && ref.definingClass == hook
        }

        assertEquals("exactly one instruction is added", before.size + 1, after.size)
        val hookIndex = after.indexOfFirst(::isHook)
        assertTrue("the hook must be called exactly once", hookIndex >= 0 && after.count(::isHook) == 1)
        assertEquals(
            "every original instruction must survive in order, with only the hook inserted",
            before.map { it.opcode },
            after.filterIndexed { index, _ -> index != hookIndex }.map { it.opcode },
        )
        val superIndex = after.indexOfFirst {
            val ref = (it as? ReferenceInstruction)?.reference
            ref is MethodReference && ref.name == "onCreate" && ref.definingClass == "Landroid/app/Activity;"
        }
        assertTrue("the hook must run after super.onCreate", hookIndex > superIndex)
    }

    @Test
    fun `the pipeline signs a Kotlin app`() {
        val workRoot = createTempDir("kt-pipeline")
        val key = KeyStoreManager(File(workRoot, "keys")).defaultKey()
        val spec = InjectionSpec(
            name = "كوتلن",
            target = TargetSpec(TargetMode.LAUNCHER),
            dialog = DialogSpec(title = "مرحباً", message = "نص"),
            fab = FabSpec(enabled = false),
        )
        val result = Pipeline(PayloadBuilder { payloadDex.readBytes() }, EngineLogger(), unlimited).execute(
            PipelineRequest(
                projectId = "kotlin",
                inputApk = fixture,
                spec = spec,
                workRoot = workRoot,
                outputFile = File(workRoot, "kotlin-out.apk"),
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
        assertEquals(listOf("com.haqinpro.fixturekt.KtActivity"), result.injectedTargets)
        assertTrue("the payload dex must be added", result.output.length() > fixture.length())
    }
}
