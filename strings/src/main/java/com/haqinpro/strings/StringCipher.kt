package com.haqinpro.strings

import java.util.concurrent.ConcurrentHashMap

/**
 * Runtime half of the literal protection applied at build time by
 * `com.haqinpro.buildtools.StringEncryptingClassVisitor`. It must stay compatible with
 * `StringCipherCodec` on the build side: XOR against a keystream derived from the per-build key,
 * then Base64.
 *
 * This hides literals from `strings` and from plain static analysis. It is deliberately not
 * presented as cryptography: the key ships inside the APK, as it must to decode anything.
 */
object StringCipher {

    private val key: ByteArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
        hexToBytes(BuildConfig.STRING_KEY)
    }

    private val cache = ConcurrentHashMap<String, String>()

    /** Called from every instrumented literal load; a failure must never break the caller. */
    @JvmStatic
    fun d(value: String): String = cache[value] ?: decode(value, key).also { plain ->
        if (cache.size < CACHE_LIMIT) cache[value] = plain
    }

    internal fun decode(value: String, key: ByteArray): String {
        if (key.isEmpty()) return value
        val raw = decodeBase64(value)
        if (raw.isEmpty()) return value
        val plain = ByteArray(raw.size) { index ->
            ((raw[index].toInt() and 0xFF) xor keystreamByte(key, index)).toByte()
        }
        return String(plain, Charsets.UTF_8)
    }

    /**
     * Standard Base64 with padding, decoded here rather than with `android.util.Base64`, whose
     * null-on-error contract differs between devices and the test runtime.
     */
    internal fun decodeBase64(text: String): ByteArray {
        val output = ByteArray(text.length / 4 * 3)
        var accumulator = 0
        var bits = 0
        var written = 0
        for (character in text) {
            if (character == '=' ) break
            val value = when (character) {
                in 'A'..'Z' -> character - 'A'
                in 'a'..'z' -> character - 'a' + 26
                in '0'..'9' -> character - '0' + 52
                '+' -> 62
                '/' -> 63
                '\n', '\r' -> continue
                else -> return ByteArray(0)
            }
            accumulator = (accumulator shl 6) or value
            bits += 6
            if (bits >= 8) {
                bits -= 8
                if (written < output.size) output[written++] = ((accumulator shr bits) and 0xFF).toByte()
            }
        }
        return if (written == output.size) output else output.copyOf(written)
    }

    internal fun keystreamByte(key: ByteArray, index: Int): Int =
        (key[index % key.size].toInt() and 0xFF) xor ((index * 71 + 23) and 0xFF)

    internal fun hexToBytes(hex: String): ByteArray {
        if (hex.length % 2 != 0) return ByteArray(0)
        return ByteArray(hex.length / 2) { index ->
            hex.substring(index * 2, index * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
        }
    }

    private const val CACHE_LIMIT = 4_096
}
