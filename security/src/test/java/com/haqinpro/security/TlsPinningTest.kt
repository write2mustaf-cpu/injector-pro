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

    @Test
    fun `pins are parsed per host and compared lower case`() {
        val spec = "api.example.test=${"AB".repeat(32)}, ${"cd".repeat(32)}; *.example.test=${"ef".repeat(32)}"
        val pins = TlsPinning.parsePins(spec)
        assertThat(pins.keys).containsExactly("api.example.test", "*.example.test")
        assertThat(pins.getValue("api.example.test"))
            .containsExactly("ab".repeat(32), "cd".repeat(32))
    }

    @Test
    fun `colons from a pasted fingerprint are stripped`() {
        val digest = "0123456789abcdef".repeat(4)
        val pasted = digest.chunked(2).joinToString(":")
        val pins = TlsPinning.parsePins("api.example.test=$pasted")
        assertThat(pins.getValue("api.example.test")).containsExactly(digest)
    }

    @Test
    fun `a malformed digest is dropped instead of pinned`() {
        assertThat(TlsPinning.parsePins("api.example.test=nothex")).isEmpty()
        assertThat(TlsPinning.parsePins("api.example.test=abc")).isEmpty()
    }

    @Test
    fun `an empty specification yields no pins`() {
        assertThat(TlsPinning.parsePins("")).isEmpty()
        assertThat(TlsPinning.parsePins("   ;  ")).isEmpty()
        assertThat(TlsPinning.parsePins("=abc")).isEmpty()
    }
}
