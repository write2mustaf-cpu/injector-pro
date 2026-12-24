package com.haqinpro.security.storage

/** Minimal Base64 (no padding on encode, padding tolerated on decode) so the module works on API 24. */
internal object Base64Codec {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encode(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var index = 0
        while (index < bytes.size) {
            val b0 = bytes[index].toInt() and 0xFF
            val b1 = if (index + 1 < bytes.size) bytes[index + 1].toInt() and 0xFF else 0
            val b2 = if (index + 2 < bytes.size) bytes[index + 2].toInt() and 0xFF else 0
            out.append(ALPHABET[b0 ushr 2])
            out.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (index + 1 < bytes.size) out.append(ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            if (index + 2 < bytes.size) out.append(ALPHABET[b2 and 0x3F])
            index += 3
        }
        return out.toString()
    }

    fun decode(text: String): ByteArray {
        val clean = text.filter { it in ALPHABET }
        val out = java.io.ByteArrayOutputStream(clean.length * 3 / 4)
        var index = 0
        while (index + 3 < clean.length) {
            val c0 = ALPHABET.indexOf(clean[index])
            val c1 = ALPHABET.indexOf(clean[index + 1])
            val c2 = ALPHABET.indexOf(clean[index + 2])
            val c3 = ALPHABET.indexOf(clean[index + 3])
            out.write((c0 shl 2) or (c1 ushr 4))
            out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
            out.write(((c2 and 0x03) shl 6) or c3)
            index += 4
        }
        val rest = clean.length - index
        if (rest == 2) {
            val c0 = ALPHABET.indexOf(clean[index])
            val c1 = ALPHABET.indexOf(clean[index + 1])
            out.write((c0 shl 2) or (c1 ushr 4))
        } else if (rest == 3) {
            val c0 = ALPHABET.indexOf(clean[index])
            val c1 = ALPHABET.indexOf(clean[index + 1])
            val c2 = ALPHABET.indexOf(clean[index + 2])
            out.write((c0 shl 2) or (c1 ushr 4))
            out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
        }
        return out.toByteArray()
    }
}
