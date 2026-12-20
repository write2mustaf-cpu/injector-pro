package com.haqinpro.engine

import com.haqinpro.engine.analysis.ApkAnalyzer
import com.haqinpro.engine.dex.DexAnalyzer
import com.haqinpro.engine.dex.DexInjector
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
