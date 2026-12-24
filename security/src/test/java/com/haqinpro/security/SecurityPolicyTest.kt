package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.ThreatId
import com.haqinpro.security.model.Verdict
import com.haqinpro.security.policy.SecurityPolicy
import com.haqinpro.security.policy.SecurityPolicyConfig
import org.junit.Test

class SecurityPolicyTest {

    @Test
    fun `a clean scan is secure with full marks`() {
        val decision = SecurityPolicy.decide(listOf(Finding(ThreatId.EMULATOR_SIGNALS)))
        assertThat(decision.verdict).isEqualTo(Verdict.SECURE)
        assertThat(decision.score).isEqualTo(100)
        assertThat(decision.sensitiveWorkAllowed).isTrue()
    }

    @Test
    fun `a different certificate blocks everything`() {
        val decision = SecurityPolicy.decide(listOf(Finding(ThreatId.SIGNATURE_MISMATCH)))
        assertThat(decision.verdict).isEqualTo(Verdict.BLOCKED)
        assertThat(decision.sensitiveWorkAllowed).isFalse()
        assertThat(decision.score).isLessThan(40)
    }

    @Test
    fun `a hook guards by default and blocks in strict mode`() {
        val findings = listOf(Finding(ThreatId.HOOK_LIBRARY_MAPPED))
        assertThat(SecurityPolicy.decide(findings).verdict).isEqualTo(Verdict.GUARDED)
        assertThat(SecurityPolicy.decide(findings).sensitiveWorkAllowed).isTrue()

        val strict = SecurityPolicy.decide(findings, SecurityPolicyConfig(strict = true))
        assertThat(strict.verdict).isEqualTo(Verdict.TAMPERED)
        assertThat(strict.sensitiveWorkAllowed).isFalse()
    }

    @Test
    fun `score drops with each threat and never goes below zero`() {
        val one = SecurityPolicy.score(listOf(Finding(ThreatId.ROOT_MANAGER_PRESENT)))
        val two = SecurityPolicy.score(
            listOf(Finding(ThreatId.ROOT_MANAGER_PRESENT), Finding(ThreatId.HOOK_FRAMEWORK_CLASS)),
        )
        assertThat(one).isEqualTo(90)
        assertThat(two).isEqualTo(65)
        assertThat(
            SecurityPolicy.score(
                List(6) { Finding(ThreatId.SIGNATURE_MISMATCH) },
            ),
        ).isEqualTo(0)
    }

    @Test
    fun `medium findings alone keep the verdict guarded`() {
        val decision = SecurityPolicy.decide(listOf(Finding(ThreatId.ROOT_BINARY_PRESENT)))
        assertThat(decision.verdict).isEqualTo(Verdict.GUARDED)
        assertThat(decision.sensitiveWorkAllowed).isTrue()
    }
}
