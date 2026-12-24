package com.haqinpro.security.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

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
}

class HttpsAttestationGateway(
    private val endpoint: String,
    private val pins: Map<String, Set<String>> = emptyMap(),
) : AttestationGateway {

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
                val connection = TlsPinning.open(endpoint, pins)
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
}
