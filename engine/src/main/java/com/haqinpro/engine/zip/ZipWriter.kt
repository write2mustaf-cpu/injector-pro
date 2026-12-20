package com.haqinpro.engine.zip

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.util.Bytes
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Streaming ZIP writer that keeps the original entry order, compression method and
 * (for native libraries and resources.arsc) page alignment.
 *
 * Unchanged entries are copied as raw compressed bytes, so a 500MB package is never
 * decompressed and recompressed just to add two files.
 */
class ZipWriter(private val output: File) : Closeable {

    private class Record(
        val name: ByteArray,
        val method: Int,
        val crc: Long,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val time: Int,
        val date: Int,
        val localOffset: Long,
        val extra: ByteArray,
        val needsZip64: Boolean,
    )

    private val raf = RandomAccessFile(output, "rw").apply { setLength(0) }
    private val records = ArrayList<Record>()
    private var finished = false

    init {
        output.parentFile?.mkdirs()
    }

    fun copy(archive: ZipArchive, entry: ZipEntryInfo, alignment: Int = 1) {
        writeEntry(
            name = entry.name,
            method = entry.method,
            crc = entry.crc32,
            compressedSize = entry.compressedSize,
            uncompressedSize = entry.uncompressedSize,
            time = entry.time,
            date = entry.date,
            alignment = alignment,
            dataSource = { archive.openRaw(entry) },
        )
    }

    fun addBytes(name: String, data: ByteArray, compress: Boolean, alignment: Int = 1, time: Int = 0, date: Int = 0) {
        val crc = CRC32().apply { update(data) }.value
        if (compress && data.size > 64) {
            val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
            deflater.setInput(data)
            deflater.finish()
            val buffer = ByteArray(data.size + 64)
            val size = deflater.deflate(buffer)
            deflater.end()
            if (size > 0 && size < data.size) {
                val compressed = buffer.copyOf(size)
                writeEntry(
                    name = name,
                    method = 8,
                    crc = crc,
                    compressedSize = compressed.size.toLong(),
                    uncompressedSize = data.size.toLong(),
                    time = time,
                    date = date,
                    alignment = 1,
                    dataSource = { compressed.inputStream() },
                )
                return
            }
        }
        writeEntry(
            name = name,
            method = 0,
            crc = crc,
            compressedSize = data.size.toLong(),
            uncompressedSize = data.size.toLong(),
            time = time,
            date = date,
            alignment = alignment,
            dataSource = { data.inputStream() },
        )
    }

    private fun writeEntry(
        name: String,
        method: Int,
        crc: Long,
        compressedSize: Long,
        uncompressedSize: Long,
        time: Int,
        date: Int,
        alignment: Int,
        dataSource: () -> InputStream,
    ) {
        check(!finished) { "writer already finished" }
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val localOffset = raf.filePointer
        val needsZip64 = compressedSize > 0xFFFFFFFFL || uncompressedSize > 0xFFFFFFFFL || localOffset > 0xFFFFFFFFL

        var extra = ByteArray(0)
        if (needsZip64) {
            extra = zip64Extra(uncompressedSize, compressedSize, localOffset)
        }
        if (alignment > 1) {
            val base = localOffset + 30 + nameBytes.size + extra.size + 6
            val pad = ((alignment - (base % alignment)) % alignment).toInt()
            extra = extra + paddingField(alignment, pad)
        }

        val header = ByteArray(30 + nameBytes.size + extra.size)
        Bytes.writeU32LE(header, 0, 0x04034b50L)
        Bytes.writeU16LE(header, 4, if (needsZip64) 45 else 20)
        Bytes.writeU16LE(header, 6, 0x0800)
        Bytes.writeU16LE(header, 8, method)
        Bytes.writeU16LE(header, 10, time)
        Bytes.writeU16LE(header, 12, date)
        Bytes.writeU32LE(header, 14, crc)
        Bytes.writeU32LE(header, 18, if (needsZip64) 0xFFFFFFFFL else compressedSize)
        Bytes.writeU32LE(header, 22, if (needsZip64) 0xFFFFFFFFL else uncompressedSize)
        Bytes.writeU16LE(header, 26, nameBytes.size)
        Bytes.writeU16LE(header, 28, extra.size)
        System.arraycopy(nameBytes, 0, header, 30, nameBytes.size)
        System.arraycopy(extra, 0, header, 30 + nameBytes.size, extra.size)
        raf.write(header)

        val dataStart = raf.filePointer
        dataSource().use { input ->
            val buffer = ByteArray(64 * 1024)
            var written = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                raf.write(buffer, 0, read)
                written += read
            }
            if (written != compressedSize) {
                throw EngineException(
                    ErrorCode.BUILD_FAILED,
                    "حجم غير مطابق للمدخل $name (متوقع $compressedSize، كُتب $written)"
                )
            }
        }
        if (alignment > 1 && dataStart % alignment != 0L) {
            throw EngineException(ErrorCode.ALIGN_FAILED, "تعذر محاذاة $name على $alignment بايت")
        }

        records.add(
            Record(
                name = nameBytes,
                method = method,
                crc = crc,
                compressedSize = compressedSize,
                uncompressedSize = uncompressedSize,
                time = time,
                date = date,
                localOffset = localOffset,
                extra = extra,
                needsZip64 = needsZip64,
            )
        )
    }

    fun finish() {
        check(!finished) { "writer already finished" }
        finished = true
        val cdStart = raf.filePointer
        for (record in records) {
            val header = ByteArray(46 + record.name.size + record.extra.size)
            Bytes.writeU32LE(header, 0, 0x02014b50L)
            Bytes.writeU16LE(header, 4, 20)
            Bytes.writeU16LE(header, 6, if (record.needsZip64) 45 else 20)
            Bytes.writeU16LE(header, 8, 0x0800)
            Bytes.writeU16LE(header, 10, record.method)
            Bytes.writeU16LE(header, 12, record.time)
            Bytes.writeU16LE(header, 14, record.date)
            Bytes.writeU32LE(header, 16, record.crc)
            Bytes.writeU32LE(header, 20, if (record.needsZip64) 0xFFFFFFFFL else record.compressedSize)
            Bytes.writeU32LE(header, 24, if (record.needsZip64) 0xFFFFFFFFL else record.uncompressedSize)
            Bytes.writeU16LE(header, 28, record.name.size)
            Bytes.writeU16LE(header, 30, record.extra.size)
            Bytes.writeU16LE(header, 32, 0)
            Bytes.writeU16LE(header, 34, 0)
            Bytes.writeU16LE(header, 36, 0)
            Bytes.writeU32LE(header, 38, 0)
            Bytes.writeU32LE(header, 42, if (record.needsZip64) 0xFFFFFFFFL else record.localOffset)
            System.arraycopy(record.name, 0, header, 46, record.name.size)
            System.arraycopy(record.extra, 0, header, 46 + record.name.size, record.extra.size)
            raf.write(header)
        }
        val cdSize = raf.filePointer - cdStart
        val count = records.size
        val needsZip64 = count > 0xFFFF || cdStart > 0xFFFFFFFFL || cdSize > 0xFFFFFFFFL

        if (needsZip64) {
            val zip64Offset = raf.filePointer
            val zip64 = ByteArray(56)
            Bytes.writeU32LE(zip64, 0, 0x06064b50L)
            Bytes.writeU32LE(zip64, 4, 44)
            Bytes.writeU16LE(zip64, 12, 45)
            Bytes.writeU16LE(zip64, 14, 45)
            Bytes.writeU32LE(zip64, 16, 0)
            Bytes.writeU32LE(zip64, 20, 0)
            Bytes.writeU32LE(zip64, 24, count.toLong())
            Bytes.writeU32LE(zip64, 28, count.toLong())
            Bytes.writeU32LE(zip64, 32, cdSize)
            Bytes.writeU32LE(zip64, 40, cdStart)
            raf.write(zip64)
            val locator = ByteArray(20)
            Bytes.writeU32LE(locator, 0, 0x07064b50L)
            Bytes.writeU32LE(locator, 4, 0)
            Bytes.writeU32LE(locator, 8, zip64Offset)
            Bytes.writeU32LE(locator, 16, 1)
            raf.write(locator)
        }

        val eocd = ByteArray(22)
        Bytes.writeU32LE(eocd, 0, 0x06054b50L)
        Bytes.writeU16LE(eocd, 4, 0)
        Bytes.writeU16LE(eocd, 6, 0)
        Bytes.writeU16LE(eocd, 8, if (needsZip64) 0xFFFF else count)
        Bytes.writeU16LE(eocd, 10, if (needsZip64) 0xFFFF else count)
        Bytes.writeU32LE(eocd, 12, if (needsZip64) 0xFFFFFFFFL else cdSize)
        Bytes.writeU32LE(eocd, 16, if (needsZip64) 0xFFFFFFFFL else cdStart)
        Bytes.writeU16LE(eocd, 20, 0)
        raf.write(eocd)
        raf.fd.sync()
        raf.close()
    }

    override fun close() {
        if (!finished) {
            runCatching { raf.close() }
        }
    }

    private fun paddingField(alignment: Int, pad: Int): ByteArray {
        val size = 2 + pad
        val field = ByteArray(4 + size)
        Bytes.writeU16LE(field, 0, 0xD935)
        Bytes.writeU16LE(field, 2, size)
        Bytes.writeU16LE(field, 4, alignment)
        return field
    }

    private fun zip64Extra(uncompressed: Long, compressed: Long, offset: Long): ByteArray {
        val field = ByteArray(4 + 24)
        Bytes.writeU16LE(field, 0, 0x0001)
        Bytes.writeU16LE(field, 2, 24)
        Bytes.writeU32LE(field, 4, uncompressed)
        Bytes.writeU32LE(field, 8, uncompressed ushr 32)
        Bytes.writeU32LE(field, 12, compressed)
        Bytes.writeU32LE(field, 16, compressed ushr 32)
        Bytes.writeU32LE(field, 20, offset)
        Bytes.writeU32LE(field, 24, offset ushr 32)
        return field
    }
}
