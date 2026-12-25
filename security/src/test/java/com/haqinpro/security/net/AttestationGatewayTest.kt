package com.haqinpro.security.net

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.Collections
import kotlin.concurrent.thread

/**
 * Talks to a real local HTTP server instead of stubbing the client: the challenge/verify handshake
 * and the JSON it depends on are exactly what breaks in production.
 * `com.sun.net.httpserver` is not on the Android unit-test compile classpath, so the test server is
 * twenty lines over a plain ServerSocket.
 */
class AttestationGatewayTest {

    private val issuedNonce = "ab".repeat(16)
    private val verifyBodies: MutableList<String> = Collections.synchronizedList(mutableListOf())
    @Volatile private var challengeStatus = 200
    @Volatile private var challengeBody = """{"nonce":"$issuedNonce","expires_in":300}"""
    @Volatile private var verifyStatus = 200
    @Volatile private var verifyBody = """{"verdict":"PASS"}"""

    private val server = StubServer { path, body ->
        when (path) {
            "/challenge" -> challengeStatus to challengeBody
            "/verify" -> {
                verifyBodies += body
                verifyStatus to verifyBody
            }
            else -> 404 to """{"error":"not found"}"""
        }
    }

    @After
    fun stop() = server.close()

    private fun gateway(): HttpsAttestationGateway = HttpsAttestationGateway(
        endpoint = "http://127.0.0.1:${server.port}/verify",
        pins = emptyMap(),
        connectionFactory = { url -> URL(url).openConnection() as HttpURLConnection },
    )

    private fun request(nonce: String) = AttestationRequest(
        token = "token",
        nonce = nonce,
        packageName = "com.haqinpro.app",
        versionCode = 28,
        requestedAt = 1_700_000_000_000,
    )

    @Test
    fun `the issued nonce is used for the verdict request`() = runBlocking {
        val gateway = gateway()
        val nonce = gateway.challenge()
        assertThat(nonce).isEqualTo(issuedNonce)

        assertThat(gateway.verify(request(nonce!!)).verdict).isEqualTo(AttestationVerdict.PASS)
        assertThat(verifyBodies).hasSize(1)
        assertThat(verifyBodies.single()).contains("\"nonce\":\"$issuedNonce\"")
        assertThat(verifyBodies.single()).contains("\"package\":\"com.haqinpro.app\"")
    }

    @Test
    fun `a server without a challenge endpoint leaves the nonce to the caller`() = runBlocking {
        challengeStatus = 404
        assertThat(gateway().challenge()).isNull()
    }

    @Test
    fun `a failed verdict request is unknown rather than a pass`() = runBlocking {
        verifyStatus = 500
        val result = gateway().verify(request(issuedNonce))
        assertThat(result.verdict).isEqualTo(AttestationVerdict.UNKNOWN)
        assertThat(result.reason).isEqualTo("http-500")
    }

    @Test
    fun `a malformed verdict body is unknown`() = runBlocking {
        verifyBody = "not json"
        val result = gateway().verify(request(issuedNonce))
        assertThat(result.verdict).isEqualTo(AttestationVerdict.UNKNOWN)
        assertThat(result.reason).isEqualTo("unreachable")
    }

    @Test
    fun `a nonce that is not hex is refused`() = runBlocking {
        challengeBody = """{"nonce":"short"}"""
        assertThat(gateway().challenge()).isNull()
    }

    @Test
    fun `a fail verdict carries the server reason`() = runBlocking {
        verifyBody = """{"verdict":"FAIL","reason":"certificate"}"""
        val result = gateway().verify(request(issuedNonce))
        assertThat(result.verdict).isEqualTo(AttestationVerdict.FAIL)
        assertThat(result.reason).isEqualTo("certificate")
        assertThat(AttestationReason.describe(result.reason)).contains("الشهادة")
    }

    @Test
    fun `every documented reason has a wording`() {
        val reasons = listOf(
            "ok", "nonce", "nonce-echo", "certificate", "certificate-missing", "app-recognition",
            "device-integrity", "package", "expected-package", "request-hash", "version",
        )
        for (reason in reasons) {
            assertThat(AttestationReason.describe(reason)).doesNotContain("غير معروف")
        }
        assertThat(AttestationReason.describe("something-new")).contains("غير معروف")
        assertThat(AttestationReason.describe(null)).contains("غير معروف")
    }

    @Test
    fun `the challenge url sits next to the verdict url`() {
        assertThat(HttpsAttestationGateway.challengeFor("https://attest.example.com/api/v1/verify"))
            .isEqualTo("https://attest.example.com/api/v1/challenge")
        assertThat(HttpsAttestationGateway.challengeFor("https://attest.example.com/verify/"))
            .isEqualTo("https://attest.example.com/challenge")
        assertThat(HttpsAttestationGateway.challengeFor("https://attest.example.com")).isNull()
        assertThat(HttpsAttestationGateway.challengeFor("https://attest.example.com/verify?v=2")).isNull()
    }

    /** Minimal HTTP/1.1 server: one request per connection, body length from Content-Length. */
    private class StubServer(private val handler: (String, String) -> Pair<Int, String>) : Closeable {
        private val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val port: Int get() = socket.localPort
        private val worker = thread(isDaemon = true, name = "stub-http") { accept() }

        private fun accept() {
            while (!socket.isClosed) {
                runCatching { serve(socket.accept()) }
            }
        }

        private fun serve(client: Socket) {
            client.use {
                serveOne(it)
            }
        }

        private fun serveOne(it: Socket) {
            val reader = BufferedReader(InputStreamReader(it.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val path = requestLine.split(' ').getOrNull(1) ?: "/"
            var contentLength = 0
            while (true) {
                val header = reader.readLine() ?: break
                if (header.isEmpty()) break
                if (header.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = header.substringAfter(':').trim().toInt()
                }
            }
            val body = CharArray(contentLength).also { chars ->
                var read = 0
                while (read < contentLength) {
                    val count = reader.read(chars, read, contentLength - read)
                    if (count < 0) break
                    read += count
                }
            }.concatToString()
            val (status, payload) = handler(path, body)
            val bytes = payload.toByteArray()
            val reason = if (status == 200) "OK" else "Error"
            val head = "HTTP/1.1 $status $reason\r\nContent-Type: application/json\r\n" +
                "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
            it.getOutputStream().apply {
                write(head.toByteArray())
                write(bytes)
                flush()
            }
        }

        override fun close() {
            socket.close()
            worker.join(500)
        }
    }
}
