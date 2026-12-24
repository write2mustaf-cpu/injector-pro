package com.haqinpro.security.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection

/** What the backend needs to check a Play Integrity token on its own. */
data class AttestationRequest(
    val token: String,
    val nonce: String,
    val packageName: String,
    val versionCode: Long,
    val requestedAt: Long,
)

enum class AttestationVerdict { PASS, FAIL, UNKNOWN }

/**
 * The verdict comes from a server that decrypts the Play Integrity token with the Google Cloud
 * credentials; the app can never decide it alone. When no backend is configured the engine
 * reports "token obtained, verdict pending" instead of pretending the device is verified.
 */
interface AttestationGateway {
    suspend fun verify(request: AttestationRequest): AttestationVerdict

    /**
     * Nonce the verdict server issued for this attempt. It has to be set on the integrity token
     * request, so a stolen token cannot be replayed: the server consumes the nonce once. A backend
     * that does not issue nonces returns null and the caller falls back to a local one.
     */
    suspend fun challenge(): String? = null
}

class HttpsAttestationGateway(
    private val endpoint: String,
    private val pins: Map<String, Set<String>> = emptyMap(),
    private val challengeEndpoint: String? = challengeFor(endpoint),
    private val connectionFactory: (String) -> HttpURLConnection = { TlsPinning.open(it, pins) },
) : AttestationGateway {

    override suspend fun challenge(): String? = withContext(Dispatchers.IO) {
        val url = challengeEndpoint ?: return@withContext null
        runCatching {
            val connection = connectionFactory(url)
            try {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write("{}".toByteArray()) }
                if (connection.responseCode != 200) return@runCatching null
                val payload = connection.inputStream.bufferedReader().use { it.readText() }
                JSONObject(payload).optString("nonce").takeIf { NONCE.matches(it) }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    override suspend fun verify(request: AttestationRequest): AttestationVerdict =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject()
                    .put("token", request.token)
                    .put("nonce", request.nonce)
                    .put("package", request.packageName)
                    .put("version_code", request.versionCode)
                    .put("requested_at", request.requestedAt)
                    .toString()
                val connection = connectionFactory(endpoint)
                try {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(body.toByteArray()) }
                    val code = connection.responseCode
                    if (code != 200) return@runCatching AttestationVerdict.UNKNOWN
                    val payload = connection.inputStream.bufferedReader().use { it.readText() }
                    when (JSONObject(payload).optString("verdict").uppercase()) {
                        "PASS" -> AttestationVerdict.PASS
                        "FAIL" -> AttestationVerdict.FAIL
                        else -> AttestationVerdict.UNKNOWN
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(AttestationVerdict.UNKNOWN)
        }

    companion object {
        private val NONCE = Regex("[0-9a-f]{16,128}")

        /**
         * The nonce lives next to the verdict of the same base URL (`…/verify` → `…/challenge`),
         * which keeps one build flag for both. A URL without a path segment gets no challenge
         * endpoint, and the app then falls back to a locally generated nonce.
         */
        fun challengeFor(endpoint: String): String? {
            val trimmed = endpoint.trimEnd('/')
            val cut = trimmed.lastIndexOf('/')
            if (cut <= "https://".length - 1 || cut == trimmed.length - 1) return null
            val tail = trimmed.substring(cut + 1)
            if (tail.isEmpty() || tail.contains('?')) return null
            return trimmed.substring(0, cut + 1) + "challenge"
        }
    }
}
