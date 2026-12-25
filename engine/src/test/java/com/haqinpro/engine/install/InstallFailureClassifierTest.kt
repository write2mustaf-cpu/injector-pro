package com.haqinpro.engine.install

import android.content.pm.PackageInstaller
import com.haqinpro.core.error.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `pm install` prints the same INSTALL_FAILED_* strings the session API reports, wrapped in
 * `Failure [...]`. Both paths must reach the same code, or a silent install explains the failure
 * differently from a normal one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InstallFailureClassifierTest {

    private fun classify(text: String) = InstallFailureClassifier.classify(text)

    @Test
    fun `shell wrapped messages map like session messages`() {
        assertEquals(
            ErrorCode.INSTALL_VERSION_DOWNGRADE,
            classify("Failure [INSTALL_FAILED_VERSION_DOWNGRADE: Downgrade detected]"),
        )
        assertEquals(
            ErrorCode.INSTALL_TARGET_SDK_TOO_LOW,
            classify("Failure [INSTALL_FAILED_DEPRECATED_SDK_VERSION: must target at least SDK 23]"),
        )
        assertEquals(
            ErrorCode.INSTALL_CONFLICT,
            classify("Failure [INSTALL_FAILED_DUPLICATE_PERMISSION: com.example.permission]"),
        )
        assertEquals(
            ErrorCode.INSTALL_SIGNATURE_MISMATCH,
            classify("Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Package signatures do not match]"),
        )
        assertEquals(
            ErrorCode.INSTALL_BLOCKED,
            classify("Failure [INSTALL_FAILED_USER_RESTRICTED: Install canceled by user]"),
        )
        assertEquals(ErrorCode.INSTALL_CORRUPT, classify("Failure [INSTALL_PARSE_FAILED_NOT_APK]"))
    }

    @Test
    fun `a deprecated target sdk never becomes a device that is too old`() {
        assertEquals(
            ErrorCode.INSTALL_TARGET_SDK_TOO_LOW,
            classify("INSTALL_FAILED_DEPRECATED_SDK_VERSION"),
        )
        assertEquals(ErrorCode.INSTALL_SDK_TOO_LOW, classify("INSTALL_FAILED_OLDER_SDK"))
        assertNotEquals(
            classify("INSTALL_FAILED_DEPRECATED_SDK_VERSION"),
            classify("INSTALL_FAILED_OLDER_SDK"),
        )
    }

    @Test
    fun `status alone still classifies when the platform sends no message`() {
        val cases = mapOf(
            PackageInstaller.STATUS_FAILURE_ABORTED to ErrorCode.INSTALL_USER_CANCELED,
            PackageInstaller.STATUS_FAILURE_BLOCKED to ErrorCode.INSTALL_BLOCKED,
            PackageInstaller.STATUS_FAILURE_CONFLICT to ErrorCode.INSTALL_SIGNATURE_MISMATCH,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE to ErrorCode.INSTALL_ABI_MISMATCH,
            PackageInstaller.STATUS_FAILURE_INVALID to ErrorCode.INSTALL_CORRUPT,
            PackageInstaller.STATUS_FAILURE_STORAGE to ErrorCode.INSTALL_INSUFFICIENT_STORAGE,
        )
        for ((status, expected) in cases) {
            assertEquals("status $status", expected, InstallFailureClassifier.classify("", status))
        }
    }

    @Test
    fun `an unknown message keeps the generic code so the raw text is still shown`() {
        assertEquals(ErrorCode.INSTALL_UNKNOWN, classify("something new happened"))
        assertEquals(ErrorCode.INSTALL_UNKNOWN, classify(""))
    }
}
