package com.haqinpro.engine.arsc

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode

/**
 * Minimal resources.arsc reader: enough to resolve a resource id to the files that carry it.
 *
 * The clone engine needs exactly that to replace a launcher icon: Android requires
 * `android:icon` to be a resource reference, so the honest way to change an icon is to overwrite
 * the bitmap files the existing id points at, not to invent a new id (that would need aapt2).
 */
class ArscReader private constructor(private val bytes: ByteArray) {

    private val strings: List<String>
    private val packages: List<Package>

    private class Package(val id: Int, val name: String, val types: List<TypeChunk>)

    private class TypeChunk(
        val typeId: Int,
        val typeName: String,
        val configKey: String,
        val entries: Map<Int, String>,
    )

    data class ResolvedFile(val path: String, val configKey: String)

    init {
        if (bytes.size < 12) {
            throw EngineException(ErrorCode.RESOURCE_PARSE_FAILED, "resources.arsc أصغر من ترويسة")
        }
        val type = readU16(0)
        if (type != 0x0002) {
            throw EngineException(ErrorCode.RESOURCE_PARSE_FAILED, "resources.arsc ليس جدول موارد")
        }
        val headerSize = readU16(2)
        var offset = headerSize
        var pool: List<String> = emptyList()
        val packageList = mutableListOf<Package>()
        while (offset + 8 <= bytes.size) {
            val chunkType = readU16(offset)
            val chunkHeader = readU16(offset + 2)
            val chunkSize = readU32(offset + 4).toInt()
            if (chunkSize < 8 || offset + chunkSize > bytes.size) break
            when (chunkType) {
                0x0001 -> if (pool.isEmpty()) pool = readStringPool(offset)
                0x0200 -> packageList.add(readPackage(offset, chunkHeader, chunkSize, pool))
            }
            offset += chunkSize
        }
        strings = pool
        packages = packageList
    }

    /** Every file path the id resolves to, one per configuration (density/locale/…). */
    fun filesFor(resourceId: Long): List<ResolvedFile> {
        val packageId = ((resourceId ushr 24) and 0xFF).toInt()
        val typeId = ((resourceId ushr 16) and 0xFF).toInt()
        val entryIndex = (resourceId and 0xFFFF).toInt()
        val result = mutableListOf<ResolvedFile>()
        packages.filter { it.id == packageId }.forEach { pkg ->
            pkg.types.filter { it.typeId == typeId }.forEach { type ->
                type.entries[entryIndex]?.let { value ->
                    result.add(ResolvedFile(value, type.configKey))
                }
            }
        }
        return result.distinctBy { it.path to it.configKey }
    }

    /** Entry names of one type, used to list resources in the inspector. */
    fun namesOf(typeName: String): List<String> = packages.flatMap { pkg ->
        pkg.types.filter { it.typeName == typeName }.flatMap { it.entries.values }
    }.distinct()

    private fun readPackage(offset: Int, headerSize: Int, chunkSize: Int, pool: List<String>): Package {
        val id = readU32(offset + 8).toInt()
        val name = if (pool.isEmpty()) "" else stringAt(pool, readU32(offset + 12).toInt())
        val typeStringsOffset = readU32(offset + 268).toInt()
        val keyStringsOffset = readU32(offset + 276).toInt()
        val typeStrings = if (typeStringsOffset > 0 && offset + typeStringsOffset < offset + chunkSize) {
            readStringPool(offset + typeStringsOffset)
        } else {
            emptyList()
        }
        val keyStrings = if (keyStringsOffset > 0 && offset + keyStringsOffset < offset + chunkSize) {
            readStringPool(offset + keyStringsOffset)
        } else {
            emptyList()
        }
        val types = mutableListOf<TypeChunk>()
        var cursor = offset + headerSize
        val end = offset + chunkSize
        while (cursor + 8 <= end) {
            val chunkType = readU16(cursor)
            val innerHeader = readU16(cursor + 2)
            val innerSize = readU32(cursor + 4).toInt()
            if (innerSize < 8 || cursor + innerSize > end) break
            if (chunkType == 0x0201) {
                types.add(readType(cursor, innerHeader, innerSize, typeStrings, keyStrings, pool))
            }
            cursor += innerSize
        }
        return Package(id, name, types)
    }

    private fun readType(
        offset: Int,
        headerSize: Int,
        chunkSize: Int,
        typeStrings: List<String>,
        keyStrings: List<String>,
        globalPool: List<String>,
    ): TypeChunk {
        val typeId = bytes[offset + 8].toInt() and 0xFF
        val flags = bytes[offset + 9].toInt() and 0xFF
        val entryCount = readU32(offset + 12).toInt()
        val entriesStart = readU32(offset + 16).toInt()
        val configSize = readU32(offset + 20).toInt()
        val configKey = configKey(offset + 20, configSize)
        val offsetsStart = offset + 20 + configSize
        val entries = mutableMapOf<Int, String>()
        val sparse = flags and 0x01 != 0
        for (index in 0 until entryCount) {
            val entryOffset: Int
            val realIndex: Int
            if (sparse) {
                val pairOffset = offsetsStart + index * 4
                if (pairOffset + 4 > bytes.size) break
                realIndex = readU16(pairOffset)
                val delta = readU16(pairOffset + 2)
                entryOffset = delta * 4
            } else {
                val offsetPos = offsetsStart + index * 4
                if (offsetPos + 4 > bytes.size) break
                realIndex = index
                val raw = readU32(offsetPos).toInt()
                if (raw == -1) continue
                entryOffset = raw
            }
            val entryPos = offset + entriesStart + entryOffset
            if (entryPos + 8 > bytes.size) continue
            val entrySize = readU16(entryPos)
            val entryFlags = readU16(entryPos + 2)
            val keyIndex = readU32(entryPos + 4).toInt()
            val key = keyStrings.getOrNull(keyIndex) ?: "entry_$realIndex"
            if (entryFlags and 0x0001 != 0) {
                // Complex (bag) entry: not a file path, but keep the key visible.
                entries[realIndex] = "$key (bag)"
                continue
            }
            val valuePos = entryPos + entrySize
            if (valuePos + 8 > bytes.size) continue
            val dataType = bytes[valuePos + 3].toInt() and 0xFF
            val data = readU32(valuePos + 4)
            when (dataType) {
                0x03 -> {
                    val value = stringAt(globalPool, data.toInt())
                    if (value.isNotEmpty()) entries[realIndex] = value
                }
                0x01 -> entries[realIndex] = "@0x" + java.lang.Long.toHexString(data)
            }
        }
        val typeName = typeStrings.getOrNull(typeId - 1) ?: "type$typeId"
        return TypeChunk(typeId, typeName, configKey, entries)
    }

    private fun configKey(offset: Int, size: Int): String {
        if (size < 28) return "default"
        val density = readU16(offset + 14)
        val locale = StringBuilder()
        val language = readFixedString(offset + 8, 2)
        val region = readFixedString(offset + 10, 2)
        if (language.isNotEmpty() && language != "\u0000\u0000") locale.append(language)
        if (region.isNotEmpty() && region != "\u0000\u0000") locale.append('-').append(region)
        val densityLabel = when (density) {
            0 -> ""
            120 -> "ldpi"
            160 -> "mdpi"
            213 -> "tvdpi"
            240 -> "hdpi"
            320 -> "xhdpi"
            480 -> "xxhdpi"
            640 -> "xxxhdpi"
            0xFFFE -> "anydpi"
            0xFFFF -> "nodpi"
            else -> "${density}dpi"
        }
        return listOf(locale.toString(), densityLabel).filter { it.isNotEmpty() }
            .joinToString("-").ifEmpty { "default" }
    }

    private fun readFixedString(offset: Int, length: Int): String {
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = (bytes[offset + i].toInt() and 0xFF).toChar()
        }
        return String(chars)
    }

    private fun readStringPool(offset: Int): List<String> {
        val headerSize = readU16(offset + 2)
        val chunkSize = readU32(offset + 4).toInt()
        if (chunkSize < headerSize || offset + chunkSize > bytes.size) return emptyList()
        val stringCount = readU32(offset + 8).toInt()
        val flags = readU32(offset + 16).toInt()
        val stringsStart = readU32(offset + 20).toInt()
        val utf8 = flags and 0x100 != 0
        val out = ArrayList<String>(stringCount)
        for (index in 0 until stringCount) {
            val entryPos = offset + headerSize + index * 4
            if (entryPos + 4 > offset + chunkSize) break
            val stringOffset = offset + stringsStart + readU32(entryPos).toInt()
            out.add(if (utf8) readUtf8(stringOffset) else readUtf16(stringOffset))
        }
        return out
    }

    private fun readUtf8(offset: Int): String {
        var cursor = offset
        var length = bytes[cursor].toInt() and 0xFF
        if (length and 0x80 != 0) {
            length = ((length and 0x7F) shl 8) or (bytes[cursor + 1].toInt() and 0xFF)
            cursor += 2
        } else {
            cursor += 1
        }
        var byteLength = bytes[cursor].toInt() and 0xFF
        if (byteLength and 0x80 != 0) {
            byteLength = ((byteLength and 0x7F) shl 8) or (bytes[cursor + 1].toInt() and 0xFF)
            cursor += 2
        } else {
            cursor += 1
        }
        return String(bytes, cursor, byteLength, Charsets.UTF_8)
    }

    private fun readUtf16(offset: Int): String {
        var cursor = offset
        var length = readU16(cursor)
        if (length and 0x8000 != 0) {
            length = ((length and 0x7FFF) shl 16) or readU16(cursor + 2)
            cursor += 4
        } else {
            cursor += 2
        }
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = readU16(cursor + i * 2).toChar()
        }
        return String(chars)
    }

    private fun stringAt(pool: List<String>, index: Int): String =
        if (index in pool.indices) pool[index] else ""

    private fun readU16(offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun readU32(offset: Int): Long =
        (bytes[offset].toLong() and 0xFF) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFF) shl 24)

    companion object {
        fun parse(bytes: ByteArray): ArscReader = ArscReader(bytes)
    }
}
