package com.haqinpro.core.security

import java.io.ByteArrayOutputStream

/**
 * Standard Base64 (RFC 4648, padded). `java.util.Base64` needs API 26 and `android.util.Base64`
 * does not exist in unit tests, so both `:core` and `:engine` use this instead — it behaves the
 * same on API 24 and on the JVM.
 */
object Base64Codec {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val REVERSE = IntArray(128) { -1 }.also { table ->
        ALPHABET.forEachIndexed { index, char -> table[char.code] = index }
    }

    fun encode(bytes: ByteArray): String {
        val text = StringBuilder((bytes.size + 2) / 3 * 4)
        var index = 0
        while (index + 3 <= bytes.size) {
            val chunk = ((bytes[index].toInt() and 0xFF) shl 16) or
                ((bytes[index + 1].toInt() and 0xFF) shl 8) or
                (bytes[index + 2].toInt() and 0xFF)
            text.append(ALPHABET[(chunk ushr 18) and 63])
                .append(ALPHABET[(chunk ushr 12) and 63])
                .append(ALPHABET[(chunk ushr 6) and 63])
                .append(ALPHABET[chunk and 63])
            index += 3
        }
        when (bytes.size - index) {
            1 -> {
                val chunk = (bytes[index].toInt() and 0xFF) shl 16
                text.append(ALPHABET[(chunk ushr 18) and 63])
                    .append(ALPHABET[(chunk ushr 12) and 63])
                    .append("==")
            }
            2 -> {
                val chunk = ((bytes[index].toInt() and 0xFF) shl 16) or
                    ((bytes[index + 1].toInt() and 0xFF) shl 8)
                text.append(ALPHABET[(chunk ushr 18) and 63])
                    .append(ALPHABET[(chunk ushr 12) and 63])
                    .append(ALPHABET[(chunk ushr 6) and 63])
                    .append('=')
            }
        }
        return text.toString()
    }

    fun decode(text: String): ByteArray {
        val bytes = ByteArrayOutputStream(text.length * 3 / 4 + 3)
        var buffer = 0
        var bits = 0
        for (char in text) {
            if (char == '=' || char == '\n' || char == '\r' || char == ' ' || char == '\t') continue
            val value = if (char.code < REVERSE.size) REVERSE[char.code] else -1
            require(value >= 0) { "Illegal base64 character: $char" }
            buffer = (buffer shl 6) or value
            bits += 6
            if (bits >= 8) {
                bits -= 8
                bytes.write((buffer ushr bits) and 0xFF)
            }
        }
        return bytes.toByteArray()
    }
}
