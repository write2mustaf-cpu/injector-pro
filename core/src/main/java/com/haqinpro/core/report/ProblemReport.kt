package com.haqinpro.core.report

/**
 * Facts about the app and the device that help diagnose a failure without identifying
 * the person using it: no paths, no account names, no identifiers.
 */
data class ReportHeader(
    val appVersion: String,
    val androidRelease: String,
    val sdk: Int,
    val abis: List<String>,
    val locale: String,
)

/** A failure as the user saw it, plus the guidance the catalog gave. */
data class ReportError(
    val code: String,
    val titleAr: String,
    val messageAr: String,
    val solutionAr: String,
    val detail: String? = null,
)

/**
 * Builds the text of a problem report. Everything that leaves the device goes through
 * [sanitize] first, so a log line that mentions a project path or a mailbox never lands in
 * the exported file. The report is only ever written to a file the user picks: nothing is sent.
 */
object ProblemReport {

    const val MAX_LOG_CHARS = 200_000

    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val ipv4 = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
    private val hexToken = Regex("""\b[0-9a-fA-F]{32,}\b""")
    private val contentUri = Regex("""(?:content|file)://\S+""")

    fun sanitize(text: String): String {
        val withoutUris = contentUri.replace(text) { match -> uriReplacement(match.value) }
        val withoutPaths = withoutUris.lines().joinToString("\n") { redactPaths(it) }
        return withoutPaths
            .replace(email, "<بريد>")
            .replace(ipv4, "<عنوان-شبكة>")
            .replace(hexToken, "<بصمة>")
    }

    fun build(
        header: ReportHeader,
        generatedAt: String,
        stages: List<String>,
        error: ReportError?,
        log: String,
    ): String = buildString {
        appendLine("حاقن برو — تقرير مشكلة")
        appendLine("أُنشئ: $generatedAt")
        appendLine("إصدار التطبيق: ${header.appVersion}")
        appendLine(
            "الجهاز: أندرويد ${header.androidRelease} (SDK ${header.sdk}) · " +
                "${header.abis.joinToString(", ").ifBlank { "غير معروف" }} · ${header.locale}"
        )
        appendLine("المراحل المكتملة: ${stages.joinToString(" → ").ifBlank { "لا شيء" }}")
        if (error != null) {
            appendLine()
            appendLine("الخطأ: ${error.code} — ${error.titleAr}")
            appendLine("الرسالة: ${error.messageAr}")
            appendLine("الحل المقترح: ${error.solutionAr}")
            if (!error.detail.isNullOrBlank()) appendLine("تفصيل: ${sanitize(error.detail)}")
        }
        appendLine()
        appendLine("— السجل (منقّح من المسارات والبيانات الشخصية) —")
        val safeLog = sanitize(log)
        appendLine(
            if (safeLog.length > MAX_LOG_CHARS) {
                "… تم اختصار السجل، آخر $MAX_LOG_CHARS حرف\n" + safeLog.takeLast(MAX_LOG_CHARS)
            } else {
                safeLog
            }
        )
        appendLine()
        appendLine("لا يُرسَل هذا الملف تلقائياً؛ يُحفظ فقط في الموضع الذي تختاره.")
    }

    private fun uriReplacement(uri: String): String {
        val tail = uri.substringAfterLast('/').takeIf { it.isNotBlank() && !it.contains('?') }
        return if (tail != null) "<رابط>/" + tail else "<رابط>"
    }

    /**
     * Keeps the file name (it explains what failed) and drops every directory, because those
     * carry the user's package name, account directory and storage layout.
     */
    private fun redactPaths(line: String): String = line.split(' ').joinToString(" ") { token ->
        val trailing = token.takeLastWhile { it in ",.:;)]}" }
        val core = token.dropLast(trailing.length)
        if (core.startsWith("/") && core.count { it == '/' } >= 2) {
            "<مسار>/" + core.substringAfterLast('/') + trailing
        } else {
            token
        }
    }
}
