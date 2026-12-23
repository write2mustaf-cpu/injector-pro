package com.haqinpro.engine.verify

import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipWriter
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A package the gate refuses should be rebuilt, not thrown away — but only when the rewrite really
 * produces something the platform accepts.
 */
class PackageRepairTest {

    private val gate = ApkVerifierWrapper()
    private val repair = PackageRepair()

    private fun packageWith(
        arscCompressed: Boolean = false,
        native: Pair<String, Boolean>? = null,
        extra: Map<String, ByteArray> = emptyMap(),
    ): File {
        val file = File.createTempFile("repair-in", ".apk").also { it.deleteOnExit() }
        ZipWriter(file).use { writer ->
            writer.addBytes("AndroidManifest.xml", ByteArray(64) { it.toByte() }, compress = true)
            writer.addBytes("classes.dex", ByteArray(256) { (it * 3).toByte() }, compress = true)
            writer.addBytes(
                "resources.arsc",
                ByteArray(4096) { (it % 7).toByte() },
                compress = arscCompressed,
                alignment = 4,
            )
            native?.let { (name, compressed) ->
                writer.addBytes(
                    name,
                    ByteArray(5000) { (it % 11).toByte() },
                    compress = compressed,
                    alignment = if (compressed) 1 else 4096,
                )
            }
            extra.forEach { (name, data) -> writer.addBytes(name, data, compress = true) }
            writer.finish()
        }
        return file
    }

    private fun out(): File = File.createTempFile("repair-out", ".apk").also { it.deleteOnExit() }

    @Test
    fun a_compressed_resource_table_is_rebuilt_stored_and_aligned() {
        val input = packageWith(arscCompressed = true)
        val issues = gate.inspectStructure(input).filter { it.fatal }
        assertTrue(issues.toString(), issues.isNotEmpty())
        assertTrue(repair.canRepair(issues))

        val report = repair.repair(input, out())
        assertTrue(report.repaired.toString(), report.success)
        assertTrue(report.repaired.any { it.contains("resources.arsc") })

        val entry = ZipArchive.open(report.output).use { it.entry("resources.arsc")!! }
        assertTrue("must be STORED", entry.isStored)
        assertEquals(0L, entry.dataOffset % 4L)
        assertEquals(4096L, entry.uncompressedSize)
    }

    @Test
    fun a_deflated_native_library_becomes_stored_and_page_aligned() {
        val input = packageWith(native = "lib/arm64-v8a/libx.so" to true)
        val issues = gate.inspectStructure(input, targetSdk = 35).filter { it.fatal }
        assertTrue(issues.toString(), issues.isNotEmpty())

        val report = repair.repair(input, out(), targetSdk = 35)
        assertTrue(report.remaining.toString(), report.success)

        val entry = ZipArchive.open(report.output).use { it.entry("lib/arm64-v8a/libx.so")!! }
        assertTrue(entry.isStored)
        assertEquals(0L, entry.dataOffset % 16_384L)
        assertEquals(5000L, entry.uncompressedSize)
    }

    @Test
    fun a_misaligned_stored_library_is_repadded_without_recompressing() {
        val input = packageWith(native = "lib/armeabi-v7a/liby.so" to false)
        val before = ZipArchive.open(input).use { it.entry("lib/armeabi-v7a/liby.so")!! }
        // A stored entry written with alignment 1 lands wherever the previous entry ended.
        val report = repair.repair(input, out(), targetSdk = 35)
        val after = ZipArchive.open(report.output).use { it.entry("lib/armeabi-v7a/liby.so")!! }
        assertEquals(before.uncompressedSize, after.uncompressedSize)
        assertEquals(report.remaining.toString(), 0L, after.dataOffset % 16_384L)
        assertTrue(report.remaining.toString(), report.success)
    }

    @Test
    fun unrelated_entries_are_copied_untouched() {
        val input = packageWith(arscCompressed = true, extra = mapOf("assets/note.txt" to "مرحباً".toByteArray()))
        val report = repair.repair(input, out())

        ZipArchive.open(report.output).use { repaired ->
            ZipArchive.open(input).use { original ->
                assertEquals(original.entries.size, repaired.entries.size)
                val note = repaired.readAll("assets/note.txt")!!
                assertEquals("مرحباً", String(note))
                assertTrue(repaired.readAll("classes.dex")!!.contentEquals(original.readAll("classes.dex")))
            }
        }
    }

    @Test
    fun a_package_that_cannot_be_fixed_is_reported_not_silently_shipped() {
        val input = packageWith(extra = mapOf("../escape.txt" to ByteArray(8)))
        val issues = gate.inspectStructure(input).filter { it.fatal }
        assertFalse("unsafe paths must not be called repairable", repair.canRepair(issues))

        val report = repair.repair(input, out())
        assertFalse(report.success)
        assertTrue(report.remaining.toString(), report.remaining.any { it.message.contains("غير آمن") })
    }

    @Test
    fun a_healthy_package_is_reported_with_nothing_to_fix() {
        val input = packageWith()
        val report = repair.repair(input, out())
        assertTrue(report.remaining.toString(), report.success)
        assertEquals(emptyList<String>(), report.repaired)
    }
}
