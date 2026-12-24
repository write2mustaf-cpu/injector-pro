package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.detect.SignatureCheck
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.ThreatId
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SignatureCheckTest {

    private val check = SignatureCheck()

    @Test
    fun `our own certificate passes`() = runTest {
        assertThat(check.inspect(cleanEnvironment())).isEmpty()
    }

    @Test
    fun `a repackaged apk signed with another key is critical`() = runTest {
        val findings = check.inspect(cleanEnvironment(signingSha256 = listOf("aa".repeat(32))))
        assertThat(findings).hasSize(1)
        assertThat(findings.single().id).isEqualTo(ThreatId.SIGNATURE_MISMATCH)
        assertThat(findings.single().severity).isEqualTo(Severity.CRITICAL)
        assertThat(findings.single().evidence).doesNotContain("aa".repeat(32))
    }

    @Test
    fun `a rotated certificate history still passes when the current one is pinned`() = runTest {
        val findings = check.inspect(
            cleanEnvironment(signingSha256 = listOf("bb".repeat(32), CERT)),
        )
        assertThat(findings).isEmpty()
    }

    @Test
    fun `missing pin is reported instead of silently passing`() = runTest {
        val findings = check.inspect(cleanEnvironment(expectedSigningSha256 = emptyList()))
        assertThat(findings.single().id).isEqualTo(ThreatId.SIGNATURE_UNKNOWN)
    }

    @Test
    fun `an unreadable signer is reported`() = runTest {
        val findings = check.inspect(cleanEnvironment(signingSha256 = emptyList()))
        assertThat(findings.single().id).isEqualTo(ThreatId.SIGNATURE_UNREADABLE)
    }
}
