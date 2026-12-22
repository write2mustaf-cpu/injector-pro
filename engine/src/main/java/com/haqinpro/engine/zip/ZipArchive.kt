package com.haqinpro.engine.zip

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.util.Bytes
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

data class ZipEntryInfo(
    val name: String,
    val method: Int,
    val crc32: Long,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long,
    val dataOffset: Long,
    val flags: Int,
    val time: Int,
    val date: Int,
    val isDirectory: Boolean,
) {
    val isEncrypted: Boolean get() = flags and 0x1 != 0
    val isStored: Boolean get() = method == 0
}

/**
 * Minimal, defensive ZIP reader.
 *
 * It never trusts the archive: every offset is range checked, ZIP64 is supported,
 * encrypted and duplicated entries are reported instead of silently ignored, and
 * entry data is streamed so 500MB+ packages do not have to fit in memory.
 */
class ZipArchive private constructor(private val file: File) : Closeable {

    private val raf = RandomAccessFile(file, "r")
    private var closed = false

    val entries: List<ZipEntryInfo> = readCentralDirectory()

    val duplicateNames: List<String>
        get() = entries.groupBy { it.name }.filterValues { it.size > 1 }.keys.toList()

    fun contains(name: String): Boolean = entries.any { it.name == name }

    fun entry(name: String): ZipEntryInfo? = entries.firstOrNull { it.name == name }

    fun readAll(name: String): ByteArray? = entry(name)?.let { read(it) }

    /**
     * Reads an entry fully into memory.
     *
     * The declared size is never trusted for allocation: a crafted archive can claim 2GB while
     * carrying a few compressed kilobytes, and allocating that would kill the process. Data is
     * inflated incrementally, capped at [MAX_IN_MEMORY_ENTRY], and any mismatch between the
     * declared and the real size is reported instead of silently truncated.
     */
    fun read(entry: ZipEntryInfo): ByteArray {
        val declared = entry.uncompressedSize
        if (declared > MAX_IN_MEMORY_ENTRY) {
            throw EngineException(
                ErrorCode.ZIP_CORRUPT,
                "المدخل ${entry.name} يعلن ${declared / (1024 * 1024)} ميغابايت — أكبر من حد القراءة في الذاكرة",
            )
        }
        if (declared < 0) {
            throw EngineException(ErrorCode.ZIP_CORRUPT, "حجم معلن غير صالح في ${entry.name}")
        }
        val out = java.io.ByteArrayOutputStream(minOf(declared, 1L shl 20).toInt())
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        openEntry(entry).use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > declared) {
                    throw EngineException(
                        ErrorCode.ZIP_CORRUPT,
                        "بيانات ${entry.name} تتجاوز الحجم المعلن — الأرشيف تالف أو معدّل",
                    )
                }
                out.write(buffer, 0, n)
            }
        }
        if (total != declared) {
            throw EngineException(
                ErrorCode.ZIP_CORRUPT,
                "حجم غير متوقع في ${entry.name}: ${total} بدل ${declared}",
            )
        }
        return out.toByteArray()
    }

    /** Raw (still compressed) bytes of an entry, used for byte-exact repackaging. */
    fun openRaw(entry: ZipEntryInfo): InputStream = BoundedStream(entry.dataOffset, entry.compressedSize)

    fun openEntry(entry: ZipEntryInfo): InputStream {
        if (entry.isEncrypted) {
            throw EngineException(ErrorCode.ZIP_ENCRYPTED, entry.name)
        }
        val raw = openRaw(entry)
        return when (entry.method) {
            0 -> raw
            8 -> InflaterInputStream(raw, Inflater(true), 64 * 1024)
            else -> throw EngineException(ErrorCode.ZIP_CORRUPT, "طريقة ضغط غير مدعومة (${entry.method}): ${entry.name}")
        }
    }

    override fun close() {
        if (!closed) {
            closed = true
            runCatching { raf.close() }
        }
    }

    private fun readCentralDirectory(): List<ZipEntryInfo> {
        val length = raf.length()
        if (length < 22) {
            throw EngineException(ErrorCode.ZIP_CORRUPT, "الملف أصغر من ترويسة ZIP")
        }
        val scanLength = minOf(length, 66 * 1024L).toInt()
        val tail = ByteArray(scanLength)
        raf.seek(length - scanLength)
        raf.readFully(tail)
        var eocd = -1
        var i = tail.size - 22
        while (i >= 0) {
            if (Bytes.readU32LE(tail, i) == 0x06054b50L) {
                eocd = i
                break
            }
            i--
        }
        if (eocd < 0) {
            throw EngineException(ErrorCode.ZIP_CORRUPT, "لم يتم العثور على نهاية الفهرس المركزي")
        }
        var totalEntries = Bytes.readU16LE(tail, eocd + 10).toLong()
        var cdSize = Bytes.readU32LE(tail, eocd + 12)
        var cdOffset = Bytes.readU32LE(tail, eocd + 16)

        if (totalEntries == 0xFFFFL || cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) {
            val zip64 = readZip64Eocd(tail, eocd)
            if (zip64 != null) {
                totalEntries = zip64.first
                cdSize = zip64.second
                cdOffset = zip64.third
            }
        }
        if (cdOffset + cdSize > length) {
            throw EngineException(ErrorCode.ZIP_CORRUPT, "فهرس مركزي خارج حدود الملف")
        }
        if (totalEntries > MAX_ENTRIES) {
            throw EngineException(ErrorCode.ZIP_CORRUPT, "عدد مدخلات غير معقول: $totalEntries")
        }

        if (cdSize > MAX_CENTRAL_DIRECTORY) {
            throw EngineException(
                ErrorCode.ZIP_CORRUPT,
                "فهرس مركزي بحجم ${cdSize / (1024 * 1024)} ميغابايت — مرفوض",
            )
        }
        val cd = ByteArray(cdSize.toInt())
        raf.seek(cdOffset)
        raf.readFully(cd)

        val result = ArrayList<ZipEntryInfo>(totalEntries.toInt())
        var pos = 0
        var index = 0
        while (index < totalEntries && pos + 46 <= cd.size) {
            if (Bytes.readU32LE(cd, pos) != 0x02014b50L) {
                throw EngineException(ErrorCode.ZIP_CORRUPT, "توقيع فهرس غير صالح عند $pos")
            }
            val flags = Bytes.readU16LE(cd, pos + 8)
            val method = Bytes.readU16LE(cd, pos + 10)
            val time = Bytes.readU16LE(cd, pos + 12)
            val date = Bytes.readU16LE(cd, pos + 14)
            val crc = Bytes.readU32LE(cd, pos + 16)
            var compressed = Bytes.readU32LE(cd, pos + 20)
            var uncompressed = Bytes.readU32LE(cd, pos + 24)
            val nameLength = Bytes.readU16LE(cd, pos + 28)
            val extraLength = Bytes.readU16LE(cd, pos + 30)
            val commentLength = Bytes.readU16LE(cd, pos + 32)
            var localOffset = Bytes.readU32LE(cd, pos + 42)

            val nameBytes = cd.copyOfRange(pos + 46, pos + 46 + nameLength)
            val name = String(nameBytes, Charsets.UTF_8)
            val extraStart = pos + 46 + nameLength
            val extra = cd.copyOfRange(extraStart, extraStart + extraLength)

            if (compressed == 0xFFFFFFFFL || uncompressed == 0xFFFFFFFFL || localOffset == 0xFFFFFFFFL) {
                val z64 = parseZip64Extra(extra, uncompressed, compressed, localOffset)
                uncompressed = z64[0]
                compressed = z64[1]
                localOffset = z64[2]
            }

            if (localOffset + 30 > length) {
                throw EngineException(ErrorCode.ZIP_CORRUPT, "إزاحة محلية خارج الملف: $name")
            }
            val localHeader = ByteArray(30)
            raf.seek(localOffset)
            raf.readFully(localHeader)
            if (Bytes.readU32LE(localHeader, 0) != 0x04034b50L) {
                throw EngineException(ErrorCode.ZIP_CORRUPT, "توقيع ترويسة محلي غير صالح: $name")
            }
            val localNameLength = Bytes.readU16LE(localHeader, 26)
            val localExtraLength = Bytes.readU16LE(localHeader, 28)
            val dataOffset = localOffset + 30 + localNameLength + localExtraLength
            if (dataOffset + compressed > length) {
                throw EngineException(ErrorCode.ZIP_CORRUPT, "بيانات خارج الملف: $name")
            }

            result.add(
                ZipEntryInfo(
                    name = name,
                    method = method,
                    crc32 = crc,
                    compressedSize = compressed,
                    uncompressedSize = uncompressed,
                    localHeaderOffset = localOffset,
                    dataOffset = dataOffset,
                    flags = flags,
                    time = time,
                    date = date,
                    isDirectory = name.endsWith("/"),
                )
            )
            pos = extraStart + extraLength + commentLength
            index++
        }
        if (result.isEmpty()) {
            throw EngineException(ErrorCode.ZIP_CORRUPT, "لا توجد مدخلات في الحزمة")
        }
        if (index.toLong() != totalEntries) {
            // A directory that promises more entries than it holds hides content; never accept it.
            throw EngineException(
                ErrorCode.ZIP_CORRUPT,
                "الفهرس يعلن $totalEntries مدخلاً لكنه يحوي $index فقط",
            )
        }
        return result
    }

    private fun readZip64Eocd(tail: ByteArray, eocd: Int): Triple<Long, Long, Long>? {
        if (eocd < 20) return null
        if (Bytes.readU32LE(tail, eocd - 20) != 0x07064b50L) return null
        val zip64Offset = Bytes.readU32LE(tail, eocd - 12)
        val buffer = ByteArray(56)
        raf.seek(zip64Offset)
        raf.readFully(buffer)
        if (Bytes.readU32LE(buffer, 0) != 0x06064b50L) return null
        val total = Bytes.readU32LE(buffer, 32)
        val size = Bytes.readU32LE(buffer, 40)
        val offset = Bytes.readU32LE(buffer, 48)
        return Triple(total, size, offset)
    }

    private fun parseZip64Extra(extra: ByteArray, u: Long, c: Long, offset: Long): LongArray {
        var pos = 0
        while (pos + 4 <= extra.size) {
            val id = Bytes.readU16LE(extra, pos)
            val size = Bytes.readU16LE(extra, pos + 2)
            if (id == 0x0001) {
                var cursor = pos + 4
                var uncompressed = u
                var compressed = c
                var localOffset = offset
                if (u == 0xFFFFFFFFL && cursor + 8 <= pos + 4 + size) {
                    uncompressed = Bytes.readU32LE(extra, cursor) or (Bytes.readU32LE(extra, cursor + 4) shl 32)
                    cursor += 8
                }
                if (c == 0xFFFFFFFFL && cursor + 8 <= pos + 4 + size) {
                    compressed = Bytes.readU32LE(extra, cursor) or (Bytes.readU32LE(extra, cursor + 4) shl 32)
                    cursor += 8
                }
                if (offset == 0xFFFFFFFFL && cursor + 8 <= pos + 4 + size) {
                    localOffset = Bytes.readU32LE(extra, cursor) or (Bytes.readU32LE(extra, cursor + 4) shl 32)
                }
                return longArrayOf(uncompressed, compressed, localOffset)
            }
            pos += 4 + size
        }
        return longArrayOf(u, c, offset)
    }

    private inner class BoundedStream(private val start: Long, private val length: Long) : InputStream() {
        private var position = 0L

        override fun read(): Int {
            val single = ByteArray(1)
            return if (read(single, 0, 1) == 1) single[0].toInt() and 0xFF else -1
        }

        override fun read(buffer: ByteArray, offset: Int, count: Int): Int {
            if (position >= length) return -1
            val toRead = minOf(count.toLong(), length - position).toInt()
            if (toRead <= 0) return -1
            raf.seek(start + position)
            val read = raf.read(buffer, offset, toRead)
            if (read <= 0) return -1
            position += read
            return read
        }

        override fun available(): Int = (length - position).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    companion object {
        /** Entries above this size must be streamed by the caller, never buffered. */
        const val MAX_IN_MEMORY_ENTRY: Long = 96L * 1024 * 1024

        /** A real APK has a few thousand entries; half a million already means a crafted file. */
        const val MAX_ENTRIES: Long = 500_000L

        const val MAX_CENTRAL_DIRECTORY: Long = 96L * 1024 * 1024

        fun open(file: File): ZipArchive {
            if (!file.exists() || !file.canRead()) {
                throw EngineException(ErrorCode.INPUT_UNREADABLE, file.name)
            }
            return try {
                ZipArchive(file)
            } catch (error: EngineException) {
                throw error
            } catch (error: IOException) {
                throw EngineException.wrap(ErrorCode.ZIP_CORRUPT, error, error.message)
            }
        }
    }
}
