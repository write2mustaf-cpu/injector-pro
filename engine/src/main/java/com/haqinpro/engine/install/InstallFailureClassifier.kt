package com.haqinpro.engine.install

import android.content.pm.PackageInstaller
import com.haqinpro.core.error.ErrorCode

/**
 * One place that turns a platform install failure into a code. The PackageInstaller session and the
 * silent `pm install` shell report the same `INSTALL_FAILED_*` strings, so the two must agree; keeping
 * separate copies once let them drift, and a deprecated target SDK was reported as a device that is
 * too old — the opposite of the actual problem.
 */
object InstallFailureClassifier {

    fun classify(text: String, status: Int = PackageInstaller.STATUS_FAILURE): ErrorCode = when {
        text.contains("VERSION_DOWNGRADE") -> ErrorCode.INSTALL_VERSION_DOWNGRADE
        // Before the broad SDK_VERSION rule: DEPRECATED_SDK_VERSION means the app targets an SDK too
        // old for this Android, while OLDER_SDK means this Android is too old for the app.
        text.contains("DEPRECATED_SDK") || text.contains("DEPRECATED_TARGET_SDK") ->
            ErrorCode.INSTALL_TARGET_SDK_TOO_LOW
        text.contains("DUPLICATE_PERMISSION") || text.contains("CONFLICTING_PROVIDER") ||
            text.contains("DUPLICATE_PROVIDER") -> ErrorCode.INSTALL_CONFLICT
        text.contains("UPDATE_INCOMPATIBLE") || text.contains("ALREADY_EXISTS") ||
            text.contains("signatures do not match") -> ErrorCode.INSTALL_SIGNATURE_MISMATCH
        text.contains("INSUFFICIENT_STORAGE") -> ErrorCode.INSTALL_INSUFFICIENT_STORAGE
        text.contains("NO_MATCHING_ABIS") -> ErrorCode.INSTALL_ABI_MISMATCH
        text.contains("OLDER_SDK") || text.contains("SDK_VERSION") -> ErrorCode.INSTALL_SDK_TOO_LOW
        text.contains("PARSE_FAILED") || text.contains("INVALID_APK") -> ErrorCode.INSTALL_CORRUPT
        text.contains("VERIFICATION") || text.contains("BLOCKED") ||
            text.contains("USER_RESTRICTED") -> ErrorCode.INSTALL_BLOCKED
        status == PackageInstaller.STATUS_FAILURE_ABORTED -> ErrorCode.INSTALL_USER_CANCELED
        status == PackageInstaller.STATUS_FAILURE_BLOCKED -> ErrorCode.INSTALL_BLOCKED
        status == PackageInstaller.STATUS_FAILURE_CONFLICT -> ErrorCode.INSTALL_SIGNATURE_MISMATCH
        status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> ErrorCode.INSTALL_ABI_MISMATCH
        status == PackageInstaller.STATUS_FAILURE_INVALID -> ErrorCode.INSTALL_CORRUPT
        status == PackageInstaller.STATUS_FAILURE_STORAGE -> ErrorCode.INSTALL_INSUFFICIENT_STORAGE
        else -> ErrorCode.INSTALL_UNKNOWN
    }
}
