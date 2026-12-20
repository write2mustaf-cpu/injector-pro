package com.haqinpro.engine

import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.dex.DexAnalyzer
import com.haqinpro.engine.dex.DexInjector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DexInjectionUnitTest {

    private val fixture: File get() = File(System.getProperty("fixtureApkPath"))

    @Test
    fun `unpack finds the dex and the target class`() {
        val work = createTempDir("dex-unit")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        assertTrue(unpacked.dexFiles.isNotEmpty())
        val dex = unpacked.dexFiles.first().second
        assertTrue(dex.exists() && dex.length() > 0)
        val descriptor = "Lcom/haqinpro/fixture/MainActivity;"
        assertTrue(
            "class must be found in ${dex.absolutePath} (${dex.length()} bytes)",
            DexAnalyzer.containsClass(dex, descriptor),
        )
    }

    @Test
    fun `injector rewrites onCreate and keeps the dex valid`() {
        val work = createTempDir("dex-unit-2")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val dex = unpacked.dexFiles.first().second
        val bytes = dex.readBytes()
        val result = DexInjector.inject(
            dexBytes = bytes,
            hookClass = "Lx/h0123456789abcdef/inj/Hook;",
            targets = setOf("Lcom/haqinpro/fixture/MainActivity;"),
        )
        assertTrue("must report injected class, got ${result.injectedClasses}", result.injectedClasses.isNotEmpty())
        DexInjector.verify(result.dex, result.injectedClasses, "Lx/h0123456789abcdef/inj/Hook;")
    }

    @Test
    fun `injector adds the menu hook and keeps the dex verifiable`() {
        val work = createTempDir("dex-unit-menu")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val dex = unpacked.dexFiles.first().second
        val hook = "Lx/h0123456789abcdef/inj/Hook;"
        val result = DexInjector.inject(
            dexBytes = dex.readBytes(),
            hookClass = hook,
            targets = setOf("Lcom/haqinpro/fixture/MainActivity;"),
            menuTargets = setOf("Lcom/haqinpro/fixture/MainActivity;"),
        )
        DexInjector.verify(result.dex, result.injectedClasses, hook, setOf("Lcom/haqinpro/fixture/MainActivity;"))

        val patched = com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile.fromInputStream(
            com.android.tools.smali.dexlib2.Opcodes.getDefault(),
            java.io.ByteArrayInputStream(result.dex),
        )
        val target = patched.classes.first { it.type == "Lcom/haqinpro/fixture/MainActivity;" }
        val menu = target.methods.firstOrNull {
            it.name == "onCreateOptionsMenu" && it.parameterTypes.size == 1
        }
        assertNotNull("onCreateOptionsMenu must exist after injection", menu)
        assertTrue("it must return boolean", menu!!.returnType == "Z")
        val references = menu.implementation!!.instructions
            .filterIsInstance<com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction>()
            .mapNotNull { it.reference as? com.android.tools.smali.dexlib2.iface.reference.MethodReference }
            .map { it.definingClass + "->" + it.name }
        assertTrue(
            "menu hook must be called, found $references",
            references.any { it == "Lx/h0123456789abcdef/inj/MenuController;->inject" },
        )
        assertTrue(
            "the host super call must stay, found $references",
            references.any { it.endsWith("->onCreateOptionsMenu") },
        )
    }

    @Test
    fun `menu hook is inserted into a host that already owns the menu`() {
        val work = createTempDir("dex-unit-menu-2")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val dex = unpacked.dexFiles.first().second
        val hook = "Lx/h0123456789abcdef/inj/Hook;"
        val target = "Lcom/haqinpro/fixture/MenuActivity;"
        val result = DexInjector.inject(
            dexBytes = dex.readBytes(),
            hookClass = hook,
            targets = setOf(target),
            menuTargets = setOf(target),
        )
        DexInjector.verify(result.dex, result.injectedClasses, hook, setOf(target))
        assertTrue(
            "an existing onCreateOptionsMenu must not be reported as created",
            result.createdMethods.none { it == target },
        )

        val patched = com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile.fromInputStream(
            com.android.tools.smali.dexlib2.Opcodes.getDefault(),
            java.io.ByteArrayInputStream(result.dex),
        )
        val menu = patched.classes.first { it.type == target }.methods.first {
            it.name == "onCreateOptionsMenu"
        }
        val opcodes = menu.implementation!!.instructions.map { it.opcode.name }
        val superIndex = opcodes.indexOfFirst { it.startsWith("invoke-super") }
        assertTrue("super call must survive, got $opcodes", superIndex >= 0)
        assertTrue(
            "the host move-result must stay glued to invoke-super, got $opcodes",
            opcodes.getOrNull(superIndex + 1)?.startsWith("move-result") == true,
        )
        assertEquals(
            "the hook must follow the host move-result, got $opcodes",
            "invoke-static",
            opcodes.getOrNull(superIndex + 2),
        )
        assertEquals(
            "the hook result must be consumed, got $opcodes",
            "move-result",
            opcodes.getOrNull(superIndex + 3),
        )
        val stillAdds = menu.implementation!!.instructions
            .filterIsInstance<com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction>()
            .mapNotNull { it.reference as? com.android.tools.smali.dexlib2.iface.reference.MethodReference }
            .any { it.name == "add" }
        assertTrue("the host's own menu.add must survive", stillAdds)
    }

    @Test
    fun `injector creates a missing onCreate`() {
        val work = createTempDir("dex-unit-3")
        val unpacked = ApkAnalyzer().unpack(fixture, work)
        val dex = unpacked.dexFiles.first().second
        val result = DexInjector.inject(
            dexBytes = dex.readBytes(),
            hookClass = "Lx/h0123456789abcdef/inj/Hook;",
            targets = setOf("Lcom/haqinpro/fixture/SecondActivity;"),
        )
        assertTrue(result.createdMethods.contains("Lcom/haqinpro/fixture/SecondActivity;"))
        assertNotNull(result.dex)
    }
}
