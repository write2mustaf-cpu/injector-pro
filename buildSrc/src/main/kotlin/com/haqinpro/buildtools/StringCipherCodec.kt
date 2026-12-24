package com.haqinpro.buildtools

import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Build-time half of the string protection. The runtime half lives in
 * `com.haqinpro.strings.StringCipher` and must stay byte-for-byte compatible with this: a literal
 * is XORed with a keystream derived from the build key and then Base64-encoded.
 */
object StringCipherCodec {

    fun keystreamByte(key: ByteArray, index: Int): Int =
        (key[index % key.size].toInt() and 0xFF) xor ((index * 71 + 23) and 0xFF)

    fun encode(plain: String, key: ByteArray): String {
        val bytes = plain.toByteArray(StandardCharsets.UTF_8)
        val cipher = ByteArray(bytes.size) { index ->
            ((bytes[index].toInt() and 0xFF) xor keystreamByte(key, index)).toByte()
        }
        return Base64.getEncoder().encodeToString(cipher)
    }

    fun decodeHex(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "key must be an even number of hex digits" }
        return ByteArray(hex.length / 2) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
