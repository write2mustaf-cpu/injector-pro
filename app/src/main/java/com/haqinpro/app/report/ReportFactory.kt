package com.haqinpro.app.report

import android.os.Build
import com.haqinpro.app.BuildConfig
import com.haqinpro.core.error.ErrorCatalog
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

    fun fileName(): String =
        "haqinpro-report-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
