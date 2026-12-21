package com.haqinpro.engine

import com.haqinpro.core.error.EngineException
import com.haqinpro.engine.analysis.ApkAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Diagnosis is a read-only inspection: it must never leave the unpacked tree behind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DiagnoseCleanupTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val fixture: File by lazy { File(System.getProperty("fixtureApkPath")) }

    private fun scratchRoot(): File = temp.newFolder("scratch")

    private fun leftovers(root: File): List<String> =
        root.listFiles()?.map { it.name }.orEmpty()

    @Test
    fun `diagnose reports the package and removes its scratch tree`() {
        val root = scratchRoot()
        val report = ApkAnalyzer().diagnose(fixture, root)

        assertTrue("the fixture package name must be read", report.packageName.isNotBlank())
        assertTrue("the fixture has at least one dex", report.dexFiles.isNotEmpty())
        assertTrue("scratch must be empty, found ${leftovers(root)}", leftovers(root).isEmpty())
    }

    @Test
    fun `a broken package fails and still leaves nothing behind`() {
        val root = scratchRoot()
        val broken = temp.newFile("broken.apk").apply { writeText("not a zip") }

        assertThrows(EngineException::class.java) { ApkAnalyzer().diagnose(broken, root) }
        assertEquals(emptyList<String>(), leftovers(root))
    }

    @Test
    fun `the scratch root is created on demand`() {
        val root = File(temp.root, "not-created-yet")
        val report = ApkAnalyzer().diagnose(fixture, root)
        assertTrue(report.packageName.isNotBlank())
        assertTrue(leftovers(root).isEmpty())
    }
}
