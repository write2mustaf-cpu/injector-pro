package com.haqinpro.app.report

import com.haqinpro.core.model.ActivityInfo
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.DexInfo
import com.haqinpro.core.model.Finding
import com.haqinpro.core.model.Severity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DiagnosisReportTest {

    private fun report(findings: List<Finding> = emptyList()) = AnalysisReport(
        packageName = "com.example.musaidi",
        versionName = "3.2.1",
        versionCode = 321,
        appLabel = "مساعدي",
        minSdk = 24,
        targetSdk = 34,
        dexFiles = listOf(DexInfo(name = "classes.dex", classCount = 4_000, methodCount = 51_000, sizeBytes = 3_000_000)),
        totalMethods = 51_000,
        activities = listOf(ActivityInfo(name = "com.example.musaidi.Main", isLauncher = true)),
        inputSizeBytes = 12L * 1024 * 1024,
        requiredSpaceBytes = 40L * 1024 * 1024,
        findings = findings,
    )

    @Test
    fun `the report states the package facts a support engineer needs`() {
        val text = ReportFactory.diagnosis(report())
        assertTrue(text.contains("com.example.musaidi"))
        assertTrue(text.contains("مساعدي"))
        assertTrue(text.contains("3.2.1 (321)"))
        assertTrue(text.contains("24/34"))
        assertTrue(text.contains("classes.dex: 51000"))
        assertTrue(text.contains("com.example.musaidi.Main"))
        assertTrue(text.contains("12.0 م.ب"))
        assertTrue(text.contains("40.0 م.ب"))
    }

    @Test
    fun `every finding carries its fix, not just its complaint`() {
        val text = ReportFactory.diagnosis(
            report(
                listOf(
                    Finding(
                        id = "SIGNATURE_CHECK",
                        titleAr = "تحقّق من التوقيع",
                        detailAr = "الكود يقرأ توقيع الحزمة",
                        suggestionAr = "جرّب مفتاح التوقيع الأصلي",
                        severity = Severity.BLOCKER,
                    ),
                ),
            ),
        )
        assertTrue(text.contains("تحقّق من التوقيع"))
        assertTrue(text.contains("جرّب مفتاح التوقيع الأصلي"))
        assertTrue(text.contains("[BLOCKER]"))
    }

    @Test
    fun `a clean package says so instead of printing an empty section`() {
        val text = ReportFactory.diagnosis(report())
        assertTrue(text.contains("لا يوجد عائق معروف"))
    }

    @Test
    fun `the report promises no data leaves the device`() {
        val text = ReportFactory.diagnosis(report())
        assertTrue(text.contains("لا يحوي هذا التقرير أي بيانات شخصية"))
        assertFalse("no user device identifiers", text.contains("androidId"))
    }

    @Test
    fun `the file name is stable and timestamped`() {
        val name = ReportFactory.diagnosisFileName()
        assertTrue(name.startsWith("haqinpro-diagnosis-"))
        assertTrue(name.endsWith(".txt"))
    }
}
