package com.haqinpro.security.net

import android.annotation.SuppressLint
import java.net.URL
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * TLS with certificate pinning. The system trust manager still runs first — a pin never
 * replaces chain validation, it only narrows it — and then the leaf certificate's
 * SubjectPublicKeyInfo must match one of the pinned SHA-256 digests.
 */
object TlsPinning {

    private val PIN_PATTERN = Regex("[0-9a-f]{64}")

    /**
     * Parses the `host=pin[,pin][;host=pin]` form used by the build's `haqin.tlsPins` property.
     * Entries with a malformed digest are dropped rather than pinned with a guess, so a typo
     * leaves the host unpinned instead of pretending to be protected.
     */
    fun parsePins(spec: String): Map<String, Set<String>> = spec
        .split(';')
        .mapNotNull { entry ->
            val separator = entry.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            val host = entry.substring(0, separator).trim().lowercase()
            val pins = entry.substring(separator + 1)
                .split(',')
                .map { it.trim().replace(":", "").lowercase() }
                .filter { PIN_PATTERN.matches(it) }
                .toSet()
            if (host.isEmpty() || pins.isEmpty()) null else host to pins
        }
        .toMap()

    /** SHA-256 over the DER SubjectPublicKeyInfo, which survives certificate renewal. */
    fun spkiSha256(certificate: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(certificate.publicKey.encoded).toHex()

    fun systemTrustManager(): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as java.security.KeyStore?)
        return factory.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
            ?: throw IllegalStateException("no system X509TrustManager")
    }

    /**
     * Opened connection with pinning applied when [pins] has an entry for the URL host.
     * Cleartext is never accepted, redirects are not followed and nothing is cached.
     */
    fun open(url: String, pins: Map<String, Set<String>> = emptyMap(), timeoutMs: Int = 15_000): HttpsURLConnection {
        val parsed = URL(url)
        require(parsed.protocol == "https") { "only https is allowed" }
        val host = parsed.host
        val connection = parsed.openConnection() as HttpsURLConnection
        val pinSet = pins.entries.firstOrNull { (pattern, _) ->
            host == pattern || (pattern.startsWith("*.") && host.endsWith(pattern.removePrefix("*")))
        }?.value?.map { it.lowercase() }?.toSet()
        if (!pinSet.isNullOrEmpty()) {
            connection.sslSocketFactory = socketFactory(systemTrustManager(), pinSet)
        }
        connection.hostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        return connection
    }

    fun socketFactory(delegate: X509TrustManager, pins: Set<String>): SSLSocketFactory {
        val context = SSLContext.getInstance("TLS")
        context.init(null, arrayOf<javax.net.ssl.TrustManager>(PinningTrustManager(delegate, pins)), null)
        return context.socketFactory
    }

    // The lint warning is about trust managers that replace validation. This one runs the system
    // delegate first and only narrows the result, so a pin can never make an untrusted chain pass.
    @SuppressLint("CustomX509TrustManager")
    class PinningTrustManager(
        private val delegate: X509TrustManager,
        private val pins: Set<String>,
    ) : X509TrustManager {

        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
            delegate.checkClientTrusted(chain, authType)

        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            delegate.checkServerTrusted(chain, authType)
            val leaf = chain.firstOrNull() ?: throw CertificateException("empty chain")
            if (pins.none { it == spkiSha256(leaf) }) {
                throw CertificateException("certificate pin mismatch")
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = delegate.acceptedIssuers
    }

    private fun ByteArray.toHex(): String = joinToString("") { byte ->
        val value = byte.toInt() and 0xFF
        "0123456789abcdef"[value ushr 4].toString() + "0123456789abcdef"[value and 0x0F]
    }
}
