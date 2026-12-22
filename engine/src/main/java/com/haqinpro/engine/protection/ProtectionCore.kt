package com.haqinpro.engine.protection

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.ProtectionLevel
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Turns a protection level into concrete artifacts, and audits them afterwards.
 *
 * What each level really changes is listed in [ProtectionLevel]; this class is the only place that
 * knows how the runtime reads the result, so the writer and the payload stay in step.
 */
class ProtectionCore {

    /** Value written to `<payload package>.CONFIG`. */
    fun encodeConfig(json: String, level: ProtectionLevel, payloadPackage: String): String {
        if (level.level < ProtectionLevel.STANDARD.level) return json
        val plain = json.toByteArray(Charsets.UTF_8)
        val nonce = ByteArray(NONCE_SIZE).also { random.nextBytes(it) }
        val body = ByteArray(nonce.size + plain.size)
        nonce.copyInto(body)
        plain.copyInto(body, nonce.size)
        stream(body, payloadPackage, nonce)
        // `~2` marks the nonce + counter stream format; a bare `~` is the legacy XOR format.
        return STREAM_PREFIX + Base64.getEncoder().encodeToString(body)
    }

    /** Inverse of [encodeConfig], used by tests and by the audit. */
    fun decodeConfig(raw: String, payloadPackage: String): String {
        if (raw.isEmpty() || raw[0] != '~') return raw
        return try {
            if (raw.startsWith(STREAM_PREFIX)) {
                val body = Base64.getDecoder().decode(raw.substring(STREAM_PREFIX.length))
                if (body.size <= NONCE_SIZE) {
                    throw EngineException(ErrorCode.PAYLOAD_MISSING, "إعدادات الحمولة المشفّرة تالفة")
                }
                val nonce = body.copyOfRange(0, NONCE_SIZE)
                stream(body, payloadPackage, nonce)
                String(body, NONCE_SIZE, body.size - NONCE_SIZE, Charsets.UTF_8)
            } else {
                String(xor(Base64.getDecoder().decode(raw.substring(1)), key(payloadPackage)), Charsets.UTF_8)
            }
        } catch (error: EngineException) {
            throw error
        } catch (error: Throwable) {
            throw EngineException(ErrorCode.PAYLOAD_MISSING, "إعدادات الحمولة المشفّرة تالفة")
        }
    }

    /** Value written to `<payload package>.SIG`, or null when the level does not check. */
    fun signatureDigest(level: ProtectionLevel, signerSha256: String): String? =
        if (level.level >= ProtectionLevel.HARDENED.level) signerSha256.lowercase() else null

    fun configKey(payloadPackage: String): String = "$payloadPackage.CONFIG"

    fun signatureKey(payloadPackage: String): String = "$payloadPackage.SIG"

    /**
     * Confirms the manifest carries exactly what the level promises. Returns the problems found,
     * empty when the artifacts are consistent.
     */
    fun audit(
        level: ProtectionLevel,
        payloadPackage: String,
        meta: Map<String, String>,
        signerSha256: String?,
    ): List<String> {
        val problems = mutableListOf<String>()
        val config = meta[configKey(payloadPackage)]
        if (config == null) {
            problems.add("لا توجد إعدادات محقونة (${configKey(payloadPackage)}).")
            return problems
        }
        if (level.level >= ProtectionLevel.STANDARD.level && !config.startsWith("~")) {
            problems.add("المستوى ${level.titleAr} يتطلب إعدادات مشفّرة، لكن القيمة مكتوبة صريحة.")
        }
        if (level.level < ProtectionLevel.STANDARD.level && config.startsWith("~")) {
            problems.add("الإعدادات مشفّرة بينما المستوى المختار لا يشفّر.")
        }
        if (config.startsWith("~")) {
            runCatching { decodeConfig(config, payloadPackage) }.onFailure {
                problems.add("تعذر فك الإعدادات المشفّرة: ${it.message}")
            }
        }
        val signature = meta[signatureKey(payloadPackage)]
        when {
            level.level >= ProtectionLevel.HARDENED.level && signature.isNullOrBlank() ->
                problems.add("المستوى ${level.titleAr} يتطلب بصمة توقيع مدمجة، وهي غائبة.")
            level.level < ProtectionLevel.HARDENED.level && !signature.isNullOrBlank() ->
                problems.add("توجد بصمة توقيع مدمجة بينما المستوى المختار لا يتحقق منها.")
            !signature.isNullOrBlank() && signerSha256 != null &&
                !signature.equals(signerSha256, ignoreCase = true) ->
                problems.add("بصمة التوقيع المدمجة لا تطابق مفتاح التوقيع المستخدم.")
        }
        return problems
    }

    /** What the user gets at each level, in one line per level, for the UI. */
    fun summary(level: ProtectionLevel): String = buildString {
        append(level.titleAr).append(": ")
        append(level.operationsAr.first())
        if (level.operationsAr.size > 1) append(" (+${level.operationsAr.size - 1} إجراء)")
    }

    /**
     * XORs everything after the nonce in [body] with a SHA-256 counter stream keyed by the payload
     * package and [nonce]. A plain repeating XOR key leaks plaintext whenever two packages share a
     * prefix, so the stream is derived instead. `Hook.decodeConfig` in the payload mirrors this
     * routine byte for byte; both sides must change together.
     */
    private fun stream(body: ByteArray, payloadPackage: String, nonce: ByteArray) {
        require(body.size >= NONCE_SIZE) { "buffer must start with the nonce" }
        val digest = MessageDigest.getInstance("SHA-256")
        val prefix = payloadPackage.toByteArray(Charsets.UTF_8)
        var block = 0
        var position = NONCE_SIZE
        while (position < body.size) {
            digest.reset()
            digest.update(prefix)
            digest.update(nonce)
            digest.update(
                byteArrayOf(
                    (block ushr 24).toByte(),
                    (block ushr 16).toByte(),
                    (block ushr 8).toByte(),
                    block.toByte(),
                ),
            )
            val blockBytes = digest.digest()
            for (index in blockBytes.indices) {
                if (position >= body.size) break
                body[position] = (body[position].toInt() xor blockBytes[index].toInt()).toByte()
                position++
            }
            block++
        }
    }

    private fun key(payloadPackage: String): ByteArray = payloadPackage.toByteArray(Charsets.UTF_8)

    private val random = SecureRandom()

    companion object {
        /** Nonce length in bytes; the stream is keyed by package name plus this nonce. */
        const val NONCE_SIZE = 8

        /** Marks the nonce + SHA-256 counter stream format. */
        const val STREAM_PREFIX = "~2:"
    }

    private fun xor(data: ByteArray, key: ByteArray): ByteArray {
        if (key.isEmpty()) return data.copyOf()
        val out = ByteArray(data.size)
        for (index in data.indices) {
            out[index] = (data[index].toInt() xor key[index % key.size].toInt()).toByte()
        }
        return out
    }
}
