package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/**
 * Where the package came from. A sideload is not an attack — this app is distributed outside
 * Play — so it only becomes a finding when the reported installer contradicts the initiator,
 * which is what a fake "installed from Play" claim looks like.
 */
class InstallerCheck(
    private val knownStores: Set<String> = DEFAULT_STORES,
) : SecurityCheck {
    override val layer = SecurityLayer.INSTALLER

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> {
        val installer = environment.installerPackage
        val initiator = environment.installerInitiator
        return when {
            environment.installerIsPlay == true && installer != null && installer !in knownStores ->
                listOf(Finding(ThreatId.INSTALLER_SPOOFED, Severity.HIGH, evidence = "play-claim"))

            installer == null ->
                listOf(Finding(ThreatId.INSTALLER_SIDELOADED, evidence = initiator?.let { "initiator" }))

            installer in knownStores -> emptyList()

            // Our own package name is what PackageInstaller records when the app installs through
            // its own session, which is the normal path for the built APKs.
            installer == environment.packageName -> emptyList()

            else -> listOf(Finding(ThreatId.INSTALLER_UNKNOWN, evidence = installer.take(40)))
        }
    }

    companion object {
        val DEFAULT_STORES = setOf(
            "com.android.vending", // Google Play
            "com.tomclaw.appsend", // Appteka
            "org.fdroid.fdroid",
            "com.aurora.store",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
        )
    }
}
