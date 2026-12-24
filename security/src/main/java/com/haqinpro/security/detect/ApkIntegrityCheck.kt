package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId
import com.haqinpro.security.storage.ApkBaseline
import com.haqinpro.security.storage.ApkBaselineStore
import com.haqinpro.security.storage.sha256Hex
import java.io.File

/**
 * Two measurements of the installed archive:
 *
 * 1. the code we are executing must come from the APK the package manager reports, so a payload
 *    dropped in a writable directory and loaded through a custom class loader is visible;
 * 2. the APK file itself is hashed on first run of a version and compared afterwards, because a
 *    rooted process can rewrite the file without invalidating the (already verified) signature
 *    until the next install-time check.
 */
class ApkIntegrityCheck(
    private val baselineStore: ApkBaselineStore,
    private val digestOf: (File) -> String = { it.sha256Hex() },
    private val now: () -> Long = System::currentTimeMillis,
) : SecurityCheck {
    override val layer = SecurityLayer.APK_INTEGRITY

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> = buildList {
        val apkPath = environment.apkPath
        val codeSource = environment.codeSourcePath
        if (apkPath == null) {
            add(Finding(ThreatId.APK_UNREADABLE, evidence = "no-source-dir"))
            return@buildList
        }

        if (codeSource != null && codeSource != apkPath) {
            add(Finding(ThreatId.APK_CODE_SOURCE_MISMATCH, evidence = "loaded-from=$codeSource"))
        }

        val apk = File(apkPath)
        if (!apk.isFile || !apk.canRead()) {
            add(Finding(ThreatId.APK_UNREADABLE, evidence = "missing"))
            return@buildList
        }

        val digest = runCatching { digestOf(apk) }.getOrNull()
        if (digest == null) {
            add(Finding(ThreatId.APK_UNREADABLE, evidence = "hash-failed"))
            return@buildList
        }

        val baseline = baselineStore.read()
        when {
            baseline == null || baseline.versionCode != environment.versionCode -> {
                baselineStore.write(ApkBaseline(environment.versionCode, digest, now()))
                add(Finding(ThreatId.APK_BASELINE_RECORDED, evidence = "v${environment.versionCode}"))
            }

            baseline.digest == digest -> Unit

            else -> add(Finding(ThreatId.APK_MODIFIED_ON_DISK, evidence = "apk-digest"))
        }
    }
}
