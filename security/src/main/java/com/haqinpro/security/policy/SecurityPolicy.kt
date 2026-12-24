package com.haqinpro.security.policy

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.Verdict

/**
 * - [strict] is for builds where a hooked process must not be allowed to sign or install
 *   anything. Off by default: many users run tools that trip the hook detectors on purpose.
 */
data class SecurityPolicyConfig(
    val strict: Boolean = false,
)

data class SecurityDecision(
    val verdict: Verdict,
    val score: Int,
    val sensitiveWorkAllowed: Boolean,
)

object SecurityPolicy {

    /** 100 for a clean run; each threat subtracts by severity and the result never goes below 0. */
    fun score(findings: List<Finding>): Int {
        var score = 100
        for (finding in findings) {
            if (finding.informational) continue
            score -= when (finding.severity) {
                Severity.CRITICAL -> 70
                Severity.HIGH -> 25
                Severity.MEDIUM -> 10
                Severity.LOW -> 3
                Severity.INFO -> 0
            }
        }
        return score.coerceIn(0, 100)
    }

    fun decide(findings: List<Finding>, config: SecurityPolicyConfig = SecurityPolicyConfig()): SecurityDecision {
        val threats = findings.filterNot { it.informational }
        val score = score(findings)
        val highest = threats.maxOfOrNull { it.severity }

        if (highest == null) return SecurityDecision(Verdict.SECURE, score, sensitiveWorkAllowed = true)

        if (highest == Severity.CRITICAL) {
            // The running binary is not ours: nothing in this process can be trusted.
            return SecurityDecision(Verdict.BLOCKED, score, sensitiveWorkAllowed = false)
        }

        if (highest == Severity.HIGH) {
            return if (config.strict) {
                SecurityDecision(Verdict.TAMPERED, score, sensitiveWorkAllowed = false)
            } else {
                SecurityDecision(Verdict.GUARDED, score, sensitiveWorkAllowed = true)
            }
        }

        return SecurityDecision(Verdict.GUARDED, score, sensitiveWorkAllowed = true)
    }
}
