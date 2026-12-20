package com.haqinpro.app.report

import com.haqinpro.app.BuildConfig
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.engine.log.EngineLogger
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReportFactoryTest {

    @Test
    fun `header describes the app and the device without identifying the user`() {
        val header = ReportFactory.header()
        assertTrue(header.appVersion == BuildConfig.VERSION_NAME)
        assertTrue("the SDK must be reported", header.sdk >= 24)
        assertTrue("at least one ABI must be reported", header.abis.isNotEmpty())
        assertTrue("the locale must be reported", header.locale.isNotBlank())
    }

    @Test
    fun `report includes the catalog guidance for the failing code`() {
        val logger = EngineLogger()
        logger.info("BUILT", "أُعيد بناء الحزمة: 12 مدخل")
        val report = ReportFactory.build(
            logger = logger,
            stages = listOf("SELECTED", "BUILT"),
            code = ErrorCode.BUILD_FAILED,
            detail = "تعذر قراءة /data/user/0/com.x/files/p1/unsigned.apk",
        )
        assertTrue(report.contains(BuildConfig.VERSION_NAME))
        assertTrue(report.contains("HAP-3001"))
        assertTrue(report.contains("SELECTED → BUILT"))
        assertTrue(report.contains("أُعيد بناء الحزمة"))
        assertTrue("the detail keeps the file name", report.contains("unsigned.apk"))
        assertFalse("the detail must lose the path", report.contains("/data/user/0"))
        assertTrue(report.contains("لا يُرسَل"))
    }

    @Test
    fun `a report without a failure still lists the log`() {
        val logger = EngineLogger()
        logger.info("ANALYZED", "اكتمل التحليل")
        val report = ReportFactory.build(logger = logger, stages = listOf("ANALYZED"))
        assertTrue(report.contains("اكتمل التحليل"))
        assertFalse("no error block when nothing failed", report.contains("الخطأ:"))
    }

    @Test
    fun `the file name is a safe text file name`() {
        val name = ReportFactory.fileName()
        assertTrue(name, name.startsWith("haqinpro-report-"))
        assertTrue(name, name.endsWith(".txt"))
        assertFalse(name, name.contains('/'))
    }
}
