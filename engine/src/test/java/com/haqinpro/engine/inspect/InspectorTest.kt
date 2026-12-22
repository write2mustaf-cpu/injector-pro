package com.haqinpro.engine.inspect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The inspector must report what is in the archive, measured, not guessed. */
class InspectorTest {

    private val fixture: File by lazy {
        File(System.getProperty("fixtureApkPath") ?: "src/test/resources/fixtures/fixture.apk")
    }

    @Test
    fun `inspects the fixture package end to end`() {
        val report = Inspector().inspect(fixture)

        assertTrue(report.packageName.contains('.'))
        assertTrue("must find dex files", report.dexFiles.isNotEmpty())
        assertTrue("dex must expose classes", report.totalDexClasses > 0)
        assertTrue("dex must expose methods", report.totalDexMethods > 0)
        assertTrue("must find the launcher", report.components.any { it.isLauncher })
        assertTrue("manifest permissions are read", report.permissions.isNotEmpty())
        assertTrue("zip structure is read", report.entries.isNotEmpty())
        assertEquals(64, report.sha256.length)
        assertTrue(report.dexFiles.all { it.checksumOk })
        assertNotNull(report.signatures.schemeSummary)
    }

    @Test
    fun `the same file always hashes the same`() {
        val inspector = Inspector()
        val first = inspector.inspect(fixture)
        val second = inspector.inspect(fixture)

        assertEquals(first.sha256, second.sha256)
        assertEquals(first.packageName, second.packageName)
        assertEquals(first.entries.size, second.entries.size)
    }

    @Test
    fun `text report carries every section`() {
        val inspector = Inspector()
        val text = inspector.exportText(inspector.inspect(fixture))

        listOf("## الحزمة", "## المكونات", "## الصلاحيات", "## DEX", "## الموارد والأصول", "## التوقيع")
            .forEach { section ->
                assertTrue("missing section $section", text.contains(section))
            }
        assertTrue(text.contains("SHA-256:"))
    }

    @Test
    fun `search finds package and components, and nothing for nonsense`() {
        val inspector = Inspector()
        val report = inspector.inspect(fixture)

        val packageHits = inspector.search(report, report.packageName)
        assertTrue("package name must be findable", packageHits.any { it.startsWith("الحزمة") })

        val launcher = report.components.first { it.isLauncher }
        val componentHits = inspector.search(report, launcher.name.substringAfterLast('.'))
        assertTrue(componentHits.isNotEmpty())

        assertTrue(inspector.search(report, "zzz-not-present-zzz").isEmpty())
    }

    @Test
    fun `split flag and split names agree`() {
        val report = Inspector().inspect(fixture)
        assertEquals(report.splitNames.isNotEmpty(), report.isSplit)
    }
}
