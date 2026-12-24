package com.haqinpro.security.storage

import java.io.File
import java.security.MessageDigest

fun ByteArray.sha256Hex(): String = MessageDigest.getInstance("SHA-256").digest(this).toHex()

fun File.sha256Hex(bufferSize: Int = 1 shl 16): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(bufferSize)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().toHex()
}

fun ByteArray.toHex(): String {
    val out = CharArray(size * 2)
    for (index in indices) {
        val value = this[index].toInt() and 0xFF
        out[index * 2] = HEX[value ushr 4]
        out[index * 2 + 1] = HEX[value and 0x0F]
    }
    return String(out)
}

private val HEX = "0123456789abcdef".toCharArray()
