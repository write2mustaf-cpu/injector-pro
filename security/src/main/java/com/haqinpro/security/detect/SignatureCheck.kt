package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/**
 * Compares the certificate that signed the installed package with the fingerprints compiled
 * into the app. A repackaged APK can keep every string and asset and still fail here: the
 * attacker cannot produce our private key.
 */
class SignatureCheck : SecurityCheck {
    override val layer = SecurityLayer.SIGNATURE

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> {
        val installed = environment.signingSha256.map { it.lowercase() }.filter { it.isNotBlank() }
        val expected = environment.expectedSigningSha256.map { it.lowercase() }.filter { it.isNotBlank() }
        return when {
            installed.isEmpty() ->
                listOf(Finding(ThreatId.SIGNATURE_UNREADABLE, evidence = "no-signer-info"))

            expected.isEmpty() ->
                // No pinned certificate: truthful downgrade instead of a silent pass.
                listOf(Finding(ThreatId.SIGNATURE_UNKNOWN, evidence = installed.first().take(16)))

            expected.all { it in installed } -> emptyList()

            else -> listOf(
                Finding(
                    id = ThreatId.SIGNATURE_MISMATCH,
                    severity = Severity.CRITICAL,
                    evidence = "cert=${installed.first().take(16)}",
                ),
            )
        }
    }
}
