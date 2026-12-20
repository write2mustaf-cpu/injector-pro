package com.haqinpro.core.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProblemReportTest {

    private val header = ReportHeader(
        appVersion = "1.5.0",
        androidRelease = "14",
        sdk = 34,
        abis = listOf("arm64-v8a"),
        locale = "ar",
    )

    @Test
    fun `absolute paths keep only the file name`() {
        val line = "BUILT /data/user/0/com.haqinpro.app/files/workspace/p1/unsigned.apk: 120 بايت"
        val safe = ProblemReport.sanitize(line)
        assertFalse("the directory must be gone: $safe", safe.contains("/data/user/0"))
        assertFalse("the package directory must be gone", safe.contains("com.haqinpro.app/files"))
        assertTrue("the file name must stay: $safe", safe.contains("<مسار>/unsigned.apk"))
        assertTrue("the rest of the line must stay", safe.contains("120 بايت"))
    }

    @Test
    fun `storage and uri paths are redacted`() {
        val safe = ProblemReport.sanitize(
            "picked content://com.android.providers.downloads/document/42 from /storage/emulated/0/Download/app.apk"
        )
        assertFalse(safe, safe.contains("com.android.providers.downloads"))
        assertFalse(safe, safe.contains("/storage/emulated/0"))
        assertTrue(safe, safe.contains("app.apk"))
    }

    @Test
    fun `emails addresses and fingerprints never survive`() {
        val safe = ProblemReport.sanitize(
            "contact someone@example.com from 192.168.1.24 key 9f86d081884c7d659a2feaa0c55ad015"
        )
        assertFalse(safe, safe.contains("someone@example.com"))
        assertFalse(safe, safe.contains("192.168.1.24"))
        assertFalse(safe, safe.contains("9f86d081884c7d659a2feaa0c55ad015"))
        assertTrue(safe, safe.contains("<بريد>"))
        assertTrue(safe, safe.contains("<عنوان-شبكة>"))
        assertTrue(safe, safe.contains("<بصمة>"))
    }

    @Test
    fun `plain words numbers and arabic text are untouched`() {
        val line = "SIGNED: v1+v2+v3 · 3.4 م.ب · توقيع ناجح 1234"
        assertEquals(line, ProblemReport.sanitize(line))
    }

    @Test
    fun `report carries the header the error and the sanitized log`() {
        val report = ProblemReport.build(
            header = header,
            generatedAt = "2026-12-20 16:30:00",
            stages = listOf("SELECTED", "UNPACKED"),
            error = ReportError("HAP-3001", "فشل البناء", "تعذر إعادة التجميع", "راجع السجل", "/tmp/x/out.apk"),
            log = "UNPACKED ok\nBUILT /data/user/0/com.x/files/a/b.apk done",
        )
        assertTrue(report.contains("1.5.0"))
        assertTrue(report.contains("SDK 34"))
        assertTrue(report.contains("arm64-v8a"))
        assertTrue(report.contains("SELECTED → UNPACKED"))
        assertTrue(report.contains("HAP-3001"))
        assertTrue(report.contains("راجع السجل"))
        assertTrue(report.contains("<مسار>/b.apk"))
        assertTrue(report.contains("<مسار>/out.apk"))
        assertFalse("no raw path may leak: $report", report.contains("/data/user/0"))
        assertFalse(report.contains("/tmp/x"))
        assertTrue("the file must state it is not sent", report.contains("لا يُرسَل"))
    }

    @Test
    fun `a long log is capped from the end`() {
        val log = "start\n" + "x".repeat(ProblemReport.MAX_LOG_CHARS + 500) + "\nend-marker"
        val report = ProblemReport.build(header, "now", emptyList(), null, log)
        assertTrue("the tail must survive", report.contains("end-marker"))
        assertTrue("the report must stay bounded", report.length < ProblemReport.MAX_LOG_CHARS + 2000)
        assertTrue(report.contains("تم اختصار السجل"))
    }

    @Test
    fun `an empty log still produces a readable report`() {
        val report = ProblemReport.build(header, "now", emptyList(), null, "")
        assertTrue(report.contains("لا شيء"))
        assertTrue(report.contains("السجل"))
        assertFalse(report.contains("null"))
    }
}
