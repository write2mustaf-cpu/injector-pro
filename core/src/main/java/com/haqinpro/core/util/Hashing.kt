package com.haqinpro.core.util

import java.security.MessageDigest
import java.util.zip.Adler32

object Hashing {

    private val HEX = "0123456789abcdef".toCharArray()

    fun hex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX[v ushr 4]
            out[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(out)
    }

    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
    fun sha1(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-1").digest(bytes)
    fun sha256Hex(bytes: ByteArray): String = hex(sha256(bytes))
    fun sha1Hex(bytes: ByteArray): String = hex(sha1(bytes))

    fun adler32(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): Int {
        val a = Adler32()
        a.update(bytes, offset, length)
        return a.value.toInt()
    }

    /** Short, stable, filesystem-safe token used to namespace the injected payload. */
    fun shortToken(input: String, length: Int = 16): String =
        sha256Hex(input.toByteArray()).take(length)
}
