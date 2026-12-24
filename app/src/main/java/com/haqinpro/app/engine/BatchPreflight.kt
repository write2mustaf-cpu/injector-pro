package com.haqinpro.app.engine

import java.io.File

/** One queued batch item, reduced to what can be judged before any work starts. */
data class PreflightItem(
    val projectId: String,
    val label: String,
    val input: File,
    val output: File,
    val hasInjection: Boolean,
)

data class PreflightIssue(
    val projectId: String,
    val message: String,
    val blocking: Boolean,
)

/**
 * Judges the whole queue before the first byte is written.
 *
 * A batch can take many minutes; discovering on item seven that its input is gone, or that the
 * device ran out of space at item three, wastes the user's time and leaves half a queue behind.
 * Everything here is checkable in milliseconds, so nothing that can be known up front is left to
 * fail in the middle.
 */
object BatchPreflight {

    /** Workspace overhead per item: unpacked tree, patched dex, unsigned and signed copies. */
    private const val OVERHEAD_BYTES = 64L * 1024 * 1024
    private const val INPUT_MULTIPLIER = 3

    fun check(items: List<PreflightItem>, usableBytes: Long = Long.MAX_VALUE): List<PreflightIssue> {
        val issues = mutableListOf<PreflightIssue>()
        if (items.isEmpty()) return issues

        val duplicatedProjects = items.groupBy { it.projectId }.filterValues { it.size > 1 }.keys
        val duplicatedOutputs = items.groupBy { it.output.absolutePath }.filterValues { it.size > 1 }.keys

        for (item in items) {
            if (item.projectId in duplicatedProjects) {
                issues += PreflightIssue(item.projectId, "المشروع مكرر في الدفعة", blocking = true)
            }
            if (item.input.absolutePath == item.output.absolutePath) {
                issues += PreflightIssue(
                    item.projectId,
                    "مسار الإخراج هو نفسه مسار الإدخال — سيُفقد الأصل",
                    blocking = true,
                )
            } else if (item.output.absolutePath in duplicatedOutputs) {
                issues += PreflightIssue(
                    item.projectId,
                    "مشروعان يكتبان إلى نفس الملف: ${item.output.name}",
                    blocking = true,
                )
            }
            when {
                !item.input.exists() -> issues += PreflightIssue(
                    item.projectId,
                    "ملف الإدخال غير موجود: ${item.input.name}",
                    blocking = true,
                )
                !item.input.canRead() -> issues += PreflightIssue(
                    item.projectId,
                    "ملف الإدخال غير قابل للقراءة: ${item.input.name}",
                    blocking = true,
                )
                item.input.length() == 0L -> issues += PreflightIssue(
                    item.projectId,
                    "ملف الإدخال فارغ: ${item.input.name}",
                    blocking = true,
                )
            }
            val parent = item.output.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
                issues += PreflightIssue(
                    item.projectId,
                    "لا يمكن إنشاء مجلد الإخراج: ${parent.absolutePath}",
                    blocking = true,
                )
            }
            if (!item.hasInjection) {
                issues += PreflightIssue(
                    item.projectId,
                    "لا يوجد أي تعديل مُفعّل — سيُعاد بناء الحزمة بلا تغيير",
                    blocking = false,
                )
            }
        }

        if (usableBytes != Long.MAX_VALUE) {
            val needed = items.sumOf { item ->
                runCatching { item.input.length() }.getOrDefault(0L) * INPUT_MULTIPLIER + OVERHEAD_BYTES
            }
            if (needed > usableBytes) {
                val short = (needed - usableBytes) / (1024 * 1024)
                issues += PreflightIssue(
                    projectId = items.first().projectId,
                    message = "المساحة الحرة لا تكفي الدفعة: يحتاج ${needed / (1024 * 1024)}MB " +
                        "والمتاح ${usableBytes / (1024 * 1024)}MB — ينقص ${short}MB",
                    blocking = true,
                )
            }
        }
        return issues
    }

    fun hasBlocking(issues: List<PreflightIssue>): Boolean = issues.any { it.blocking }
}
