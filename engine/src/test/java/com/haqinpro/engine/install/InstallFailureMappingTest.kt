package com.haqinpro.engine.install

import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The platform reports install failures as free-form messages plus a coarse status. Every message
 * the platform is known to send must land on a code with its own Arabic wording; falling through to
 * INSTALL_UNKNOWN tells the user nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InstallFailureMappingTest {

    private val installer = ApkInstaller(ApplicationProvider.getApplicationContext())

    private fun codeFor(message: String, status: Int = PackageInstaller.STATUS_FAILURE) =
        installer.mapFailure(status, message).code

    @Test
    fun `a newer installed copy is a downgrade not an unknown failure`() {
        assertEquals(
            ErrorCode.INSTALL_VERSION_DOWNGRADE,
            codeFor("INSTALL_FAILED_VERSION_DOWNGRADE: Downgrade detected"),
        )
    }

    @Test
    fun `a deprecated target sdk is the opposite of a device that is too old`() {
        assertEquals(
            ErrorCode.INSTALL_TARGET_SDK_TOO_LOW,
            codeFor("INSTALL_FAILED_DEPRECATED_SDK_VERSION: App package must target at least SDK 23"),
        )
        assertEquals(
            ErrorCode.INSTALL_SDK_TOO_LOW,
            codeFor("INSTALL_FAILED_OLDER_SDK: Requires newer sdk version"),
        )
    }

    @Test
    fun `duplicate permissions and providers are conflicts with an installed app`() {
        assertEquals(
            ErrorCode.INSTALL_CONFLICT,
            codeFor("INSTALL_FAILED_DUPLICATE_PERMISSION: com.example.permission"),
        )
        assertEquals(
            ErrorCode.INSTALL_CONFLICT,
            codeFor("INSTALL_FAILED_CONFLICTING_PROVIDER: com.example.provider"),
        )
    }

    @Test
    fun `signature storage abi and protection messages keep their own codes`() {
        assertEquals(
            ErrorCode.INSTALL_SIGNATURE_MISMATCH,
            codeFor("INSTALL_FAILED_UPDATE_INCOMPATIBLE: signatures do not match"),
        )
        assertEquals(
            ErrorCode.INSTALL_INSUFFICIENT_STORAGE,
            codeFor("INSTALL_FAILED_INSUFFICIENT_STORAGE"),
        )
        assertEquals(
            ErrorCode.INSTALL_ABI_MISMATCH,
            codeFor("INSTALL_FAILED_NO_MATCHING_ABIS"),
        )
        assertEquals(
            ErrorCode.INSTALL_BLOCKED,
            codeFor("INSTALL_FAILED_VERIFICATION_FAILURE: Play Protect blocked"),
        )
    }

    @Test
    fun `status codes without a message still map to a meaningful code`() {
        assertEquals(
            ErrorCode.INSTALL_USER_CANCELED,
            codeFor("", PackageInstaller.STATUS_FAILURE_ABORTED),
        )
        assertEquals(
            ErrorCode.INSTALL_BLOCKED,
            codeFor("", PackageInstaller.STATUS_FAILURE_BLOCKED),
        )
        assertEquals(
            ErrorCode.INSTALL_INSUFFICIENT_STORAGE,
            codeFor("", PackageInstaller.STATUS_FAILURE_STORAGE),
        )
        assertEquals(
            ErrorCode.INSTALL_CORRUPT,
            codeFor("", PackageInstaller.STATUS_FAILURE_INVALID),
        )
    }

    @Test
    fun `success never becomes an error`() {
        val result = installer.mapFailure(PackageInstaller.STATUS_SUCCESS, null)
        assertTrue(result.success)
        assertEquals(null, result.code)
    }

    @Test
    fun `an unrecognised message still reports the raw text`() {
        val result = installer.mapFailure(PackageInstaller.STATUS_FAILURE, "something new")
        assertEquals(ErrorCode.INSTALL_UNKNOWN, result.code)
        assertEquals("something new", result.detail)
    }

    @Test
    fun `every code this mapping can produce has Arabic wording and a fix`() {
        val messages = listOf(
            "INSTALL_FAILED_VERSION_DOWNGRADE",
            "INSTALL_FAILED_DEPRECATED_SDK_VERSION",
            "INSTALL_FAILED_DUPLICATE_PERMISSION",
            "INSTALL_FAILED_UPDATE_INCOMPATIBLE",
            "INSTALL_FAILED_INSUFFICIENT_STORAGE",
            "INSTALL_FAILED_NO_MATCHING_ABIS",
            "INSTALL_FAILED_OLDER_SDK",
            "INSTALL_FAILED_INVALID_APK",
            "INSTALL_FAILED_VERIFICATION_FAILURE",
            "INSTALL_FAILED_USER_RESTRICTED",
            "",
            "something new",
        )
        val codes = messages.mapNotNull { codeFor(it) }.toSet()
        assertTrue("the mapping should exercise several codes", codes.size >= 6)
        for (code in codes) {
            val info = ErrorCatalog.of(code)
            assertTrue("${code.name} has no title", info.titleAr.isNotBlank())
            assertTrue("${code.name} has no message", info.messageAr.isNotBlank())
            assertTrue("${code.name} has no solution", info.solutionAr.isNotBlank())
            assertEquals(code.code, info.code)
        }
    }
}
