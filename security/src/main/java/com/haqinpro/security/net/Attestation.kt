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
 * The verdict plus the field that produced it. The server always answers with a reason
 * (`nonce`, `certificate`, `device-integrity`, …); carrying it here is what turns "failed" into
 * "the signing certificate does not match" on the security screen.
 */
data class AttestationResult(val verdict: AttestationVerdict, val reason: String? = null) {
    companion object {
        fun unknown(reason: String? = null) = AttestationResult(AttestationVerdict.UNKNOWN, reason)
    }
}

/** Arabic wording for the reasons the reference server returns. */
object AttestationReason {
    fun describe(reason: String?): String = when (reason) {
        "ok" -> "اجتاز كل فحوص الخادم (ok)"
        "nonce" -> "nonce لم يصدره الخادم أو استُخدم سابقاً (nonce)"
        "nonce-echo" -> "nonce الذي أعاده Google لا يطابق المُرسل (nonce-echo)"
        "certificate" -> "شهادة توقيع التطبيق لا تطابق الشهادة المعروفة (certificate)"
        "certificate-missing" -> "الرمز لا يحمل بصمة الشهادة، فلا يمكن التحقق منها (certificate-missing)"
        "app-recognition" -> "Google لا يعرف التطبيق كنسخة منشورة (app-recognition)"
        "device-integrity" -> "الجهاز لم يجتز فحص سلامة الأجهزة (device-integrity)"
        "package" -> "اسم الحزمة لا يطابق الرمز (package)"
        "expected-package" -> "الحزمة ليست المتوقعة على هذا الخادم (expected-package)"
        "request-hash" -> "بصمة الطلب لا تطابق الـ nonce (request-hash)"
        "version" -> "رقم إصدار التطبيق لا يطابق الرمز (version)"
        else -> "رفض الخادم لسبب غير معروف (${reason ?: "unknown"})"
    }
}

/**
 * The verdict comes from a server that decrypts the Play Integrity token with the Google Cloud
 * credentials; the app can never decide it alone. When no backend is configured the engine
 * reports "token obtained, verdict pending" instead of pretending the device is verified.
 */
interface AttestationGateway {
    suspend fun verify(request: AttestationRequest): AttestationResult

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

    override suspend fun verify(request: AttestationRequest): AttestationResult =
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
                    if (code != 200) return@runCatching AttestationResult.unknown("http-$code")
                    val payload = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val reason = payload.optString("reason").takeIf { it.isNotEmpty() }
                    when (payload.optString("verdict").uppercase()) {
                        "PASS" -> AttestationResult(AttestationVerdict.PASS, reason)
                        "FAIL" -> AttestationResult(AttestationVerdict.FAIL, reason)
                        else -> AttestationResult.unknown(reason ?: "no-verdict")
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(AttestationResult.unknown("unreachable"))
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
