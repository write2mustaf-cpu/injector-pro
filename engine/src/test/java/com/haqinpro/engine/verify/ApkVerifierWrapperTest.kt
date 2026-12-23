package com.haqinpro.engine.verify

import com.haqinpro.engine.axml.AndroidManifest
import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipWriter
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gate is the last thing between a build and the user's device, so every rule Android applies
 * when it opens an archive is exercised here on hand-built packages.
 */
class ApkVerifierWrapperTest {

    private val verifier = ApkVerifierWrapper()

    private fun apk(
        manifest: Boolean = true,
        dex: Boolean = true,
        arscCompressed: Boolean = false,
        arsc: Boolean = true,
        extra: Map<String, Pair<ByteArray, Boolean>> = emptyMap(),
    ): File {
        val file = File.createTempFile("gate", ".apk").also { it.deleteOnExit() }
        ZipWriter(file).use { writer ->
            if (manifest) writer.addBytes("AndroidManifest.xml", ByteArray(64) { it.toByte() }, compress = true)
            if (dex) writer.addBytes("classes.dex", ByteArray(128) { (it * 3).toByte() }, compress = true)
            if (arsc) {
                // >64 bytes of highly compressible data so `compress = true` really deflates it.
                writer.addBytes(
                    "resources.arsc",
                    ByteArray(512) { (it % 5).toByte() },
                    compress = arscCompressed,
                    alignment = 4,
                )
            }
            extra.forEach { (name, value) -> writer.addBytes(name, value.first, compress = value.second) }
            writer.finish()
        }
        return file
    }

    private fun fatal(file: File, targetSdk: Int? = null): List<String> =
        verifier.inspectStructure(file, targetSdk).filter { it.fatal }.map { it.message }

    @Test
    fun a_well_formed_package_has_no_issues() {
        assertEquals(emptyList<String>(), verifier.inspectStructure(apk()))
    }

    @Test
    fun a_missing_manifest_is_fatal() {
        val issues = fatal(apk(manifest = false))
        assertTrue(issues.toString(), issues.any { it.contains("AndroidManifest.xml") })
    }

    @Test
    fun a_package_without_dex_is_fatal() {
        val issues = fatal(apk(dex = false))
        assertTrue(issues.toString(), issues.any { it.contains("dex") })
    }

    @Test
    fun a_config_split_without_code_is_acceptable() {
        // Density/ABI splits are legitimate packages with a manifest and no classes.dex.
        val fixture = File(System.getProperty("fixtureApkPath"))
        val base = ZipArchive.open(fixture).use { it.readAll("AndroidManifest.xml")!! }
        val splitManifest = AndroidManifest.parse(base)
            .also { it.root.setPlain("split", "config.arm64_v8a") }
            .toBytes()
        val file = File.createTempFile("gate-split", ".apk").also { it.deleteOnExit() }
        ZipWriter(file).use { writer ->
            writer.addBytes("AndroidManifest.xml", splitManifest, compress = true)
            writer.finish()
        }
        assertEquals(emptyList<String>(), fatal(file))
    }

    @Test
    fun a_compressed_resource_table_is_fatal() {
        val issues = fatal(apk(arscCompressed = true))
        assertTrue(issues.toString(), issues.any { it.contains("resources.arsc") })
    }

    @Test
    fun a_missing_resource_table_is_only_advice() {
        val issues = verifier.inspectStructure(apk(arsc = false))
        assertTrue(issues.none { it.fatal })
        assertTrue(issues.any { it.message.contains("resources.arsc") })
    }

    @Test
    fun path_traversal_inside_the_archive_is_fatal() {
        val file = apk(extra = mapOf("../escape.so" to (ByteArray(8) to false)))
        val issues = fatal(file)
        assertTrue(issues.toString(), issues.any { it.contains("غير آمن") })
    }

    @Test
    fun an_absolute_entry_name_is_fatal() {
        val file = apk(extra = mapOf("/system/leak.txt" to (ByteArray(8) to false)))
        assertTrue(fatal(file).any { it.contains("غير آمن") })
    }

    @Test
    fun a_misaligned_native_library_blocks_delivery_only_for_new_targets() {
        val file = apk(extra = mapOf("lib/arm64-v8a/libx.so" to (ByteArray(1000) to false)))
        val advice = verifier.inspectStructure(file, targetSdk = 30).filter { it.fatal }
        assertTrue("misalignment must not block an old target: $advice", advice.isEmpty())

        val blocking = verifier.inspectStructure(file, targetSdk = 35).filter { it.fatal }.map { it.message }
        assertTrue(blocking.toString(), blocking.any { it.contains("محاذاة") })
    }

    @Test
    fun a_corrupt_archive_is_reported_not_thrown() {
        val file = File.createTempFile("gate-broken", ".apk").also { it.deleteOnExit() }
        file.writeBytes(ByteArray(512) { 0x5A })
        val issues = verifier.inspectStructure(file)
        assertEquals(1, issues.size)
        assertTrue(issues.single().fatal)
    }

    @Test
    fun an_empty_file_is_fatal() {
        val file = File.createTempFile("gate-empty", ".apk").also { it.deleteOnExit() }
        assertEquals(1, verifier.inspectStructure(file).size)
    }

    @Test
    fun verify_merges_structure_errors_and_still_reports_the_signature_gap() {
        val report = verifier.verify(apk(arscCompressed = true))
        assertTrue("unsigned package must not pass", !report.valid)
        assertTrue(report.errors.toString(), report.errors.any { it.contains("resources.arsc") })
    }
}
