package com.haqinpro.app.report

import android.os.Build
import com.haqinpro.app.BuildConfig
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.util.Formatters
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.report.ProblemReport
import com.haqinpro.core.report.ReportError
import com.haqinpro.core.report.ReportHeader
import com.haqinpro.engine.log.EngineLogger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Turns the live engine state into the text of a problem report. Nothing is sent anywhere:
 * the caller writes the returned text into a file the user chose.
 */
object ReportFactory {

    fun header(): ReportHeader = ReportHeader(
        appVersion = BuildConfig.VERSION_NAME,
        androidRelease = Build.VERSION.RELEASE ?: "?",
        sdk = Build.VERSION.SDK_INT,
        abis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
        locale = Locale.getDefault().toLanguageTag(),
    )

    fun build(
        logger: EngineLogger,
        stages: List<String> = emptyList(),
        code: ErrorCode? = null,
        detail: String? = null,
    ): String {
        val error = code?.let {
            val info = ErrorCatalog.of(it)
            ReportError(
                code = info.code.ifBlank { it.code },
                titleAr = info.titleAr,
                messageAr = info.messageAr,
                solutionAr = info.solutionAr,
                detail = detail,
            )
        }
        return ProblemReport.build(
            header = header(),
            generatedAt = timestamp(),
            stages = stages,
            error = error,
            log = logger.toText(),
        )
    }

    /** Human-readable diagnosis of a package the user inspected, ready to be saved or shared. */
    fun diagnosis(report: AnalysisReport): String {
        val header = header()
        val lines = mutableListOf<String>()
        lines += "تقرير تشخيص حاقن برو"
        lines += "التطبيق: ${header.appVersion} · أندرويد ${header.androidRelease} (SDK ${header.sdk})"
        lines += "المعماريات: ${header.abis.joinToString(", ")}"
        lines += "التاريخ: ${timestamp()}"
        lines += ""
        lines += "الحزمة: ${report.packageName}"
        lines += "الاسم: ${report.appLabel}"
        lines += "الإصدار: ${report.versionName} (${report.versionCode})"
        lines += "min/target SDK: ${report.minSdk}/${report.targetSdk}"
        lines += "حجم المدخل: ${Formatters.bytes(report.inputSizeBytes)}"
        lines += "المساحة المطلوبة: ${Formatters.bytes(report.requiredSpaceBytes)}"
        lines += "dex: ${report.dexFiles.size} · دوال: ${report.totalMethods}"
        report.dexFiles.forEach { lines += "  - ${it.name}: ${it.methodCount} دالة" }
        lines += "ABIs: ${report.abis.ifEmpty { listOf("لا مكتبات أصلية") }.joinToString(", ")}"
        lines += "الشاشات: ${report.activities.size} (الافتراضية: ${report.launcherActivity?.name ?: "غير محددة"})"
        lines += "الصلاحيات: ${report.permissions.size}"
        if (report.isSplit) lines += "حزمة مقسّمة: ${report.splitNames.joinToString(", ")}"
        if (report.signedSchemes.isNotEmpty()) {
            lines += "مخططات التوقيع: ${report.signedSchemes.joinToString(", ")}"
        }
        lines += ""
        if (report.findings.isEmpty()) {
            lines += "العوائق: لا يوجد عائق معروف."
        } else {
            lines += "العوائق والتحذيرات (${report.findings.size}):"
            report.findings.forEach { finding ->
                lines += "- [${finding.severity}] ${finding.titleAr}"
                lines += "  التفصيل: ${finding.detailAr}"
                lines += "  الحل: ${finding.suggestionAr}"
            }
        }
        lines += ""
        lines += "لا يحوي هذا التقرير أي بيانات شخصية، ولم يُرسل إلى أي جهة."
        return lines.joinToString("\n")
    }

    fun diagnosisFileName(): String =
        "haqinpro-diagnosis-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"

    fun fileName(): String =
        "haqinpro-report-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
