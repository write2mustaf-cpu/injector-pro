package com.haqinpro.engine.sign

import com.haqinpro.core.model.ultimate.SignatureInspection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Signature reading decides whether an update installs or collides; it must be exact. */
class SignatureInspectorTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val fixture: File by lazy {
        File(System.getProperty("fixtureApkPath") ?: "src/test/resources/fixtures/fixture.apk")
    }

    @Test
    fun `reads the schemes and certificate of a signed package`() {
        val inspection = SignatureInspector().inspect(fixture)

        assertTrue(inspection.signed)
        assertTrue("fixture is signed with v1 and v2", inspection.v1 || inspection.v2)
        assertNotNull(inspection.primary)
        assertEquals(64, inspection.primary!!.sha256.length)
        assertTrue(inspection.primary!!.subject.isNotEmpty())
    }

    @Test
    fun `an unsigned copy is reported as unsigned instead of silently passing`() {
        val unsigned = File(temp.root, "unsigned.apk")
        com.haqinpro.engine.pipeline.ApkBuilder().build(
            com.haqinpro.engine.pipeline.RepackRequest(input = fixture, output = unsigned),
        )

        val inspection = SignatureInspector().inspect(unsigned)

        assertFalse(inspection.signed)
        assertTrue(inspection.problems.any { it.contains("غير موقّعة") })
    }

    @Test
    fun `comparing the same signer is compatible`() {
        val inspector = SignatureInspector()
        val first = inspector.inspect(fixture)
        val second = inspector.inspect(fixture)

        val comparison = inspector.compare(first, second)

        assertTrue(comparison.compatible)
        assertTrue(comparison.summaryAr.contains("نفس الموقّع"))
    }

    @Test
    fun `comparing different signers explains the failure and the fix`() {
        val inspector = SignatureInspector()
        val installed = inspector.inspect(fixture)
        val other = installed.copy(
            certificates = installed.certificates.map { it.copy(sha256 = "f".repeat(64)) },
        )

        val comparison = inspector.compare(installed, other)

        assertFalse(comparison.compatible)
        assertTrue(comparison.summaryAr.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE"))
        assertTrue(comparison.summaryAr.contains("احذف"))
    }

    @Test
    fun `an unsigned candidate can never be an update`() {
        val inspector = SignatureInspector()
        val installed = inspector.inspect(fixture)
        val candidate = SignatureInspection(
            path = "x.apk",
            signed = false,
            v1 = false,
            v2 = false,
            v3 = false,
            certificates = emptyList(),
            problems = emptyList(),
        )

        assertFalse(inspector.compare(installed, candidate).compatible)
    }

    @Test
    fun `signer digest is stable`() {
        val inspector = SignatureInspector()
        assertEquals(inspector.signerDigest(fixture), inspector.signerDigest(fixture))
    }

    @Test
    fun `a missing file is refused`() {
        val error = runCatching { SignatureInspector().inspect(File(temp.root, "nope.apk")) }
            .exceptionOrNull()
        assertTrue(error != null)
    }
}
