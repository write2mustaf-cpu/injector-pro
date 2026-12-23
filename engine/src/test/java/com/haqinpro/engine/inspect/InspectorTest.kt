package com.haqinpro.engine.inspect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipWriter
import java.io.File

/** The inspector must report what is in the archive, measured, not guessed. */
class InspectorTest {

    private val fixture: File by lazy {
        File(System.getProperty("fixtureApkPath") ?: "src/test/resources/fixtures/fixture.apk")
    }

    @Test
    fun `a healthy package carries no blocking structure note`() {
        val notes = Inspector().inspect(fixture).compatibility.filter { it.severity == "ERROR" }
        assertEquals("unexpected blocking notes: ${notes.map { it.detail }}", emptyList<Any>(), notes)
    }

    @Test
    fun `a compressed resource table is reported before any work starts`() {
        val broken = File.createTempFile("inspector-arsc", ".apk").also { it.deleteOnExit() }
        ZipArchive.open(fixture).use { archive ->
            ZipWriter(broken).use { writer ->
                archive.entries.forEach { entry ->
                    when {
                        // Big and highly compressible, so the writer really deflates it.
                        entry.name == "resources.arsc" ->
                            writer.addBytes(entry.name, ByteArray(4096) { (it % 7).toByte() }, compress = true)
                        entry.name.endsWith(".so") -> writer.copy(archive, entry, alignment = 4096)
                        else -> writer.copy(archive, entry)
                    }
                }
                writer.finish()
            }
        }
        val report = Inspector().inspect(broken)
        val blocking = report.compatibility.filter { it.severity == "ERROR" }
        assertTrue(blocking.toString(), blocking.any { it.detail.contains("resources.arsc") })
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
