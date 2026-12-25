package com.haqinpro.engine.install

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.haqinpro.core.error.ErrorCode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.io.File

data class InstallResult(
    val success: Boolean,
    val code: ErrorCode? = null,
    val detail: String? = null,
    val needsUserAction: Boolean = false,
)

/** Broadcast bridge between the system installer and the UI. */
object InstallResultBus {
    private val results = MutableSharedFlow<InstallResult>(extraBufferCapacity = 8)
    val stream: SharedFlow<InstallResult> = results
    fun publish(result: InstallResult) {
        results.tryEmit(result)
    }
}

/**
 * Installs the produced APK through a PackageInstaller session, and translates every
 * platform failure into a code the UI can explain with a concrete fix.
 */
class ApkInstaller(private val context: Context) {

    fun canRequestInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun unknownSourcesSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun uninstallIntent(packageName: String): Intent =
        Intent(Intent.ACTION_DELETE, "package:$packageName".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun launchIntent(packageName: String): Intent? =
        context.packageManager.getLaunchIntentForPackage(packageName)

    fun isInstalled(packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (_: Throwable) {
        false
    }

    fun installedVersion(packageName: String): Long = try {
        val info = context.packageManager.getPackageInfo(packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    } catch (_: Throwable) {
        -1L
    }

    /** Starts a session; the outcome arrives through [InstallResultBus]. */
    fun startInstall(apk: File, packageName: String, receiverClass: Class<*>): InstallResult {
        if (!apk.exists()) {
            return InstallResult(false, ErrorCode.INSTALL_CORRUPT, "ملف الحزمة غير موجود")
        }
        if (!canRequestInstalls()) {
            return InstallResult(false, ErrorCode.INSTALL_UNKNOWN_SOURCES, null, needsUserAction = true)
        }
        val installer = context.packageManager.packageInstaller
        return try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(packageName)
            params.setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output, 256 * 1024)
                        session.fsync(output)
                    }
                }
                val intent = Intent(context, receiverClass)
                    .putExtra(EXTRA_SESSION_ID, sessionId)
                    .putExtra(EXTRA_PACKAGE, packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
                session.commit(pending.intentSender)
            }
            InstallResult(true)
        } catch (error: SecurityException) {
            InstallResult(false, ErrorCode.INSTALL_UNKNOWN_SOURCES, error.message, needsUserAction = true)
        } catch (error: Throwable) {
            InstallResult(false, ErrorCode.INSTALL_UNKNOWN, error.message)
        }
    }

    /** Maps the raw installer status/message to a user facing error code. */
    fun mapFailure(status: Int, message: String?): InstallResult {
        val text = message.orEmpty()
        val code = when {
            status == PackageInstaller.STATUS_SUCCESS -> return InstallResult(true)
            text.contains("VERSION_DOWNGRADE") -> ErrorCode.INSTALL_VERSION_DOWNGRADE
            // Must precede the SDK_VERSION rule below: DEPRECATED_SDK_VERSION means the app targets
            // an SDK too old for this Android, the opposite of OLDER_SDK (device too old).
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
        return InstallResult(false, code, text.ifBlank { null })
    }

    companion object {
        const val EXTRA_SESSION_ID = "haqin.session_id"
        const val EXTRA_PACKAGE = "haqin.package"
    }
}
