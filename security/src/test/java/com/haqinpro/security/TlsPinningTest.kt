package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.net.TlsPinning
import org.junit.Test
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

class TlsPinningTest {

    private val certificate: X509Certificate = javaClass.classLoader!!
        .getResourceAsStream("pin-cert.pem")!!
        .use { CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate }

    @Test
    fun `the spki digest of a certificate is stable`() {
        assertThat(TlsPinning.spkiSha256(certificate))
            .isEqualTo("36ac7f3022171b3e3db9ea90410d43eff3aaf3801ca7b8181ea29f5762517618")
    }

    @Test
    fun `a matching pin accepts the chain`() {
        val trustManager = TlsPinning.PinningTrustManager(
            delegate = TlsPinning.systemTrustManager(),
            pins = setOf(TlsPinning.spkiSha256(certificate)),
        )
        // Only the pin logic is exercised: the delegate is a real system store, which rejects
        // a self-signed test certificate, so the call must fail at the delegate step.
        val outcome = runCatching { trustManager.checkServerTrusted(arrayOf(certificate), "RSA") }
        assertThat(outcome.isFailure).isTrue()
        assertThat(outcome.exceptionOrNull()?.message).doesNotContain("pin mismatch")
    }

    @Test
    fun `a wrong pin is rejected after the chain validates`() {
        val permissive = object : javax.net.ssl.X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val trustManager = TlsPinning.PinningTrustManager(permissive, pins = setOf("00".repeat(32)))
        val outcome = runCatching { trustManager.checkServerTrusted(arrayOf(certificate), "RSA") }
        assertThat(outcome.isFailure).isTrue()
        assertThat(outcome.exceptionOrNull()).isInstanceOf(java.security.cert.CertificateException::class.java)
        assertThat(outcome.exceptionOrNull()?.message).contains("pin mismatch")
    }

    @Test
    fun `a matching pin passes when the chain itself is trusted`() {
        val permissive = object : javax.net.ssl.X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val trustManager = TlsPinning.PinningTrustManager(permissive, setOf(TlsPinning.spkiSha256(certificate)))
        trustManager.checkServerTrusted(arrayOf(certificate), "RSA")
    }
}
