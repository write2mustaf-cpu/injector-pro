package com.haqinpro.engine.zip

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * A crafted archive must be rejected, never trusted. These tests build archives whose headers lie
 * about their sizes — the exact shape of a zip bomb — and assert that the reader refuses them with a
 * typed error instead of allocating gigabytes or returning truncated data.
 */
class ZipHardeningTest {

    private fun zip(vararg content: Pair<String, ByteArray>): File {
        val file = File.createTempFile("haqin-zip", ".zip")
        ZipOutputStream(file.outputStream()).use { out ->
            content.forEach { (name, bytes) ->
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
                out.closeEntry()
            }
        }
        return file
    }

    /** Overwrites the 32-bit uncompressed size in both the local header and the central record. */
    private fun patchDeclaredSize(file: File, entryName: String, declared: Long) {
        val bytes = file.readBytes()
        var patched = 0
        for (i in 0..bytes.size - 46) {
            val local = bytes[i] == 0x50.toByte() && bytes[i + 1] == 0x4b.toByte() &&
                bytes[i + 2] == 0x03.toByte() && bytes[i + 3] == 0x04.toByte()
            val central = bytes[i] == 0x50.toByte() && bytes[i + 1] == 0x4b.toByte() &&
                bytes[i + 2] == 0x01.toByte() && bytes[i + 3] == 0x02.toByte()
            if (!local && !central) continue
            val lengthOffset = if (local) 26 else 28
            val nameLength = (bytes[i + lengthOffset].toInt() and 0xFF) or
                ((bytes[i + lengthOffset + 1].toInt() and 0xFF) shl 8)
            val nameStart = i + (if (local) 30 else 46)
            if (nameStart + nameLength > bytes.size) continue
            if (String(bytes, nameStart, nameLength) != entryName) continue
            // Uncompressed size sits at +22 in the local header and +24 in the central record.
            val offset = i + (if (local) 22 else 24)
            for (b in 0 until 4) {
                bytes[offset + b] = ((declared shr (8 * b)) and 0xFF).toByte()
            }
            patched++
        }
        assertTrue("لم يتم العثور على ترويسات المدخل $entryName", patched >= 2)
        file.writeBytes(bytes)
    }

    @Test
    fun `entry declaring two gigabytes is refused before allocating`() {
        val file = zip("classes.dex" to ByteArray(64 * 1024))
        patchDeclaredSize(file, "classes.dex", 2L * 1024 * 1024 * 1024)
        ZipArchive.open(file).use { archive ->
            val entry = archive.entry("classes.dex")!!
            try {
                archive.read(entry)
                fail("قرأ مدخلاً يعلن 2GB دون رفض")
            } catch (error: EngineException) {
                assertEquals(ErrorCode.ZIP_CORRUPT, error.code)
                assertTrue(error.message!!.contains("ميغابايت"))
            }
        }
    }

    @Test
    fun `entry inflating past its declared size is refused instead of truncated`() {
        val file = zip("AndroidManifest.xml" to ByteArray(32 * 1024) { (it % 251).toByte() })
        patchDeclaredSize(file, "AndroidManifest.xml", 100)
        ZipArchive.open(file).use { archive ->
            val entry = archive.entry("AndroidManifest.xml")!!
            try {
                archive.read(entry)
                fail("قبل مدخلاً يتجاوز حجمه المعلن")
            } catch (error: EngineException) {
                assertEquals(ErrorCode.ZIP_CORRUPT, error.code)
            }
        }
    }

    @Test
    fun `entry shorter than declared is reported as corrupt`() {
        val file = zip("resources.arsc" to ByteArray(1024))
        patchDeclaredSize(file, "resources.arsc", 4096)
        ZipArchive.open(file).use { archive ->
            val entry = archive.entry("resources.arsc")!!
            try {
                archive.read(entry)
                fail("قبل مدخلاً أصغر من حجمه المعلن")
            } catch (error: EngineException) {
                assertEquals(ErrorCode.ZIP_CORRUPT, error.code)
                assertTrue(error.message!!.contains("حجم غير متوقع"))
            }
        }
    }

    @Test
    fun `truncated archive is reported as corrupt`() {
        val file = zip("classes.dex" to ByteArray(8192))
        val bytes = file.readBytes()
        file.writeBytes(bytes.copyOf(bytes.size / 2))
        try {
            ZipArchive.open(file).close()
            fail("قبل أرشيفاً مقطوعاً")
        } catch (error: EngineException) {
            assertEquals(ErrorCode.ZIP_CORRUPT, error.code)
        }
    }

    @Test
    fun `a file that is not an archive is reported as corrupt`() {
        val file = File.createTempFile("haqin-junk", ".apk")
        file.writeBytes(ByteArray(4096) { (it * 7).toByte() })
        try {
            ZipArchive.open(file).close()
            fail("قبل ملفاً ليس أرشيفاً")
        } catch (error: EngineException) {
            assertEquals(ErrorCode.ZIP_CORRUPT, error.code)
        }
    }

    @Test
    fun `central directory claiming more entries than exist is reported`() {
        val file = zip("classes.dex" to ByteArray(256))
        RandomAccessFile(file, "rw").use { raf ->
            val length = raf.length()
            val tail = ByteArray(22)
            raf.seek(length - 22)
            raf.readFully(tail)
            assertEquals(0x50, tail[0].toInt() and 0xFF)
            // Total entries lives at +10 inside the end-of-central-directory record.
            raf.seek(length - 22 + 10)
            raf.write(byteArrayOf(0xFF.toByte(), 0xFF.toByte()))
        }
        try {
            ZipArchive.open(file).close()
            fail("قبل أرشيفاً يعلن مدخلات غير موجودة")
        } catch (error: EngineException) {
            assertEquals(ErrorCode.ZIP_CORRUPT, error.code)
        }
    }

    @Test
    fun `healthy archive still reads byte exact`() {
        val payload = ByteArray(300_000) { (it % 253).toByte() }
        val file = zip("classes.dex" to payload)
        ZipArchive.open(file).use { archive ->
            val entry = archive.entry("classes.dex")!!
            assertTrue(archive.read(entry).contentEquals(payload))
            assertEquals(payload.size.toLong(), entry.uncompressedSize)
        }
    }
}
