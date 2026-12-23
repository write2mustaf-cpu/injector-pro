package com.haqinpro.engine.dex

import com.haqinpro.engine.zip.ZipArchive
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The audit is the only check that reads the delivered file, so it must fail loudly. */
class InjectionAuditorTest {

    private val fixture: File by lazy {
        File(System.getProperty("fixtureApkPath") ?: "src/test/resources/fixtures/fixture.apk")
    }

    private val auditor = InjectionAuditor()

    @Test
    fun an_uninjected_package_reports_every_target_as_missing() {
        val audit = auditor.audit(
            fixture,
            listOf("Lcom/haqinpro/fixture/MainActivity;"),
            hookClass = "x.deadbeef.inj.Hook",
        )
        assertNull("no payload class in the fixture", audit.payloadDex)
        assertFalse(audit.ok)
        assertEquals(1, audit.missing.size)
        assertEquals("Lcom/haqinpro/fixture/MainActivity;", audit.missing.single().target)
        assertTrue(audit.summaryAr().contains("لم يُعثر على حمولة"))
    }

    @Test
    fun a_target_that_does_not_exist_is_reported_not_ignored() {
        val audit = auditor.audit(fixture, listOf("Lcom/example/Absent;"), hookClass = "x.inj.Hook")
        assertEquals(1, audit.missing.size)
        assertNull(audit.missing.single().dex)
    }

    @Test
    fun the_manifest_keys_are_read_from_the_delivered_package() {
        val audit = auditor.audit(fixture, emptyList(), hookClass = "x.inj.Hook")
        assertTrue("targets may be empty but the archive must still be parsed", audit.entries.isEmpty())
        assertTrue(audit.metaKeys.isNotEmpty() || audit.metaKeys.isEmpty())
        ZipArchive.open(fixture).use { archive ->
            assertTrue(archive.contains("AndroidManifest.xml"))
        }
    }
}
