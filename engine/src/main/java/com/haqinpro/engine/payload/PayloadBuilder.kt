package com.haqinpro.engine.payload

import android.content.Context
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.util.Hashing
import java.io.File

/**
 * Prepares the injected runtime.
 *
 * The runtime is compiled once at build time into a dex asset. At injection time its
 * package is renamed to a per-project unique name (`x.h<16 hex>.inj`). The placeholder
 * and the token have the same length, so the dex string table can be patched in place
 * and only the header signature/checksum need to be recomputed.
 */
class PayloadBuilder(private val provider: () -> ByteArray) {

    constructor(context: Context) : this({
        context.assets.open(ASSET_PATH).use { it.readBytes() }
    })

    fun payloadPackage(token: String): String {
        require(token.length == TOKEN_LENGTH) { "token must be $TOKEN_LENGTH chars" }
        return "x.h$token.inj"
    }

    fun hookClass(token: String): String = "L" + payloadPackage(token).replace('.', '/') + "/Hook;"

    fun readPayloadDex(): ByteArray {
        val asset = try {
            provider()
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.PAYLOAD_MISSING, error, ASSET_PATH)
        }
        if (asset.size < 112) {
            throw EngineException(ErrorCode.PAYLOAD_MISSING, "الحمولة المدمجة تالفة")
        }
        return asset
    }

    /** Renames the payload package and repairs the dex header. */
    fun buildDex(token: String): ByteArray {
        val dex = readPayloadDex()
        val replacement = ("h" + token).toByteArray(Charsets.US_ASCII)
        val placeholder = PLACEHOLDER.toByteArray(Charsets.US_ASCII)
        require(replacement.size == placeholder.size) { "token length mismatch" }

        var patched = 0
        var index = indexOf(dex, placeholder, 0)
        while (index >= 0) {
            System.arraycopy(replacement, 0, dex, index, replacement.size)
            patched++
            index = indexOf(dex, placeholder, index + placeholder.size)
        }
        if (patched == 0) {
            throw EngineException(ErrorCode.PAYLOAD_MISSING, "لم يتم العثور على حزمة الحمولة في dex")
        }
        repairHeader(dex)
        return dex
    }

    fun writeDex(token: String, target: File) {
        target.parentFile?.mkdirs()
        target.writeBytes(buildDex(token))
    }

    private fun repairHeader(dex: ByteArray) {
        val signature = Hashing.sha1(dex.copyOfRange(32, dex.size))
        System.arraycopy(signature, 0, dex, 12, 20)
        val checksum = Hashing.adler32(dex, 12, dex.size - 12)
        dex[8] = (checksum and 0xFF).toByte()
        dex[9] = ((checksum ushr 8) and 0xFF).toByte()
        dex[10] = ((checksum ushr 16) and 0xFF).toByte()
        dex[11] = ((checksum ushr 24) and 0xFF).toByte()
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray, from: Int): Int {
        if (needle.isEmpty()) return -1
        var i = from
        val last = haystack.size - needle.size
        while (i <= last) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
            i++
        }
        return -1
    }

    companion object {
        const val ASSET_PATH = "payload.dex"
        const val PLACEHOLDER = "h0000000000000000"
        const val TOKEN_LENGTH = 16

        fun tokenFor(packageName: String, versionCode: Long, salt: String = "haqin"): String =
            Hashing.shortToken("$packageName|$versionCode|$salt", TOKEN_LENGTH)
    }
}
