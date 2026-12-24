package com.haqinpro.engine.pipeline

import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.ultimate.ProtectionLevel
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The resume cache is the only place where a previous run's bytes are trusted. It has to be
 * strict about what it hands back — a truncated package must rebuild, never reach signing.
 */
class ResumeCacheTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun cache(): ResumeCache = ResumeCache(tmp.newFolder())

    private fun zipFile(name: String, entries: Int, fill: String): File {
        val file = File(tmp.root, name)
        ZipOutputStream(file.outputStream()).use { out ->
            repeat(entries) { index ->
                out.putNextEntry(ZipEntry("entry-$index.txt"))
                out.write("$fill-$index".toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    private fun record(fingerprint: String, entries: Int): ResumeRecord = ResumeRecord(
        fingerprint = fingerprint,
        analysis = AnalysisReport(packageName = "com.example.app", versionCode = 7),
        repack = RepackSnapshot(entryCount = entries, bytes = 0),
        payloadPackage = "x.deadbeef.inj",
        hookClass = "Lx/deadbeef/inj/Hook;",
        targets = listOf("com.example.app.MainActivity"),
    )

    @Test
    fun fingerprintTracksContentEvenWhenLengthAndTimestampMatch() {
        val cache = cache()
        val first = zipFile("first.apk", entries = 2, fill = "aaaa")
        val second = zipFile("second.apk", entries = 2, fill = "bbbb")
        second.setLastModified(first.lastModified())
        assertEquals(first.length(), second.length())

        val spec = InjectionSpec()
        assertNotEquals(
            cache.fingerprint(spec, first, ProtectionLevel.NONE),
            cache.fingerprint(spec, second, ProtectionLevel.NONE),
        )
        assertEquals(
            cache.fingerprint(spec, first, ProtectionLevel.NONE),
            cache.fingerprint(spec, first, ProtectionLevel.NONE),
        )
    }

    @Test
    fun fingerprintChangesWithTheSpec() {
        val cache = cache()
        val apk = zipFile("app.apk", entries = 1, fill = "x")
        val baseline = cache.fingerprint(InjectionSpec(), apk, ProtectionLevel.NONE)
        assertNotEquals(baseline, cache.fingerprint(InjectionSpec(name = "آخر"), apk, ProtectionLevel.NONE))
    }

    @Test
    fun savedPackageIsReturnedWithItsRecord() {
        val cache = cache()
        val apk = zipFile("built.apk", entries = 3, fill = "y")
        val fingerprint = cache.fingerprint(InjectionSpec(), apk, ProtectionLevel.NONE)
        cache.save(record(fingerprint, entries = 3), apk)

        val loaded = cache.load(fingerprint)
        assertNotNull(loaded)
        assertEquals("com.example.app", loaded!!.analysis.packageName)
        assertEquals(3, loaded.repack.entryCount)
        assertTrue(cache.artifactFile.exists())
        assertEquals(apk.length(), cache.artifactFile.length())
        assertNull(cache.discardReason)
    }

    @Test
    fun truncatedPackageIsDiscardedAndDeleted() {
        val cache = cache()
        val apk = zipFile("built.apk", entries = 2, fill = "z")
        val fingerprint = cache.fingerprint(InjectionSpec(), apk, ProtectionLevel.NONE)
        cache.save(record(fingerprint, entries = 2), apk)

        RandomAccessFile(cache.artifactFile, "rw").use { it.setLength(it.length() / 2) }

        assertNull(cache.load(fingerprint))
        assertNotNull(cache.discardReason)
        assertTrue(cache.discardReason!!.contains("تالفة"))
        assertFalse(cache.artifactFile.exists())
    }

    @Test
    fun packageThatDoesNotMatchTheRecordIsDiscarded() {
        val cache = cache()
        val apk = zipFile("built.apk", entries = 2, fill = "q")
        val fingerprint = cache.fingerprint(InjectionSpec(), apk, ProtectionLevel.NONE)
        cache.save(record(fingerprint, entries = 5), apk)

        assertNull(cache.load(fingerprint))
        assertTrue(cache.discardReason!!.contains("مدخلاً"))
        assertFalse(cache.artifactFile.exists())
    }

    @Test
    fun differentFingerprintLeavesTheCacheAvailableForThePreviousSpec() {
        val cache = cache()
        val apk = zipFile("built.apk", entries = 1, fill = "w")
        val fingerprint = cache.fingerprint(InjectionSpec(), apk, ProtectionLevel.NONE)
        cache.save(record(fingerprint, entries = 1), apk)

        assertNull(cache.load("some-other-fingerprint"))
        assertNull(cache.discardReason)
        assertTrue(cache.artifactFile.exists())
        assertNotNull(cache.load(fingerprint))
    }

    @Test
    fun missingRecordIsDiscarded() {
        val cache = cache()
        val apk = zipFile("built.apk", entries = 1, fill = "v")
        val fingerprint = cache.fingerprint(InjectionSpec(), apk, ProtectionLevel.NONE)
        cache.save(record(fingerprint, entries = 1), apk)
        File(cache.artifactFile.parentFile, "resume.json").delete()

        assertNull(cache.load(fingerprint))
        assertTrue(cache.discardReason!!.contains("غير قابل للقراءة"))
        assertFalse(cache.artifactFile.exists())
    }
}
