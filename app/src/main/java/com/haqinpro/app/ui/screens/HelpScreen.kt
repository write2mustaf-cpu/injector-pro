package com.haqinpro.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.app.ui.components.AccordionItem
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import androidx.compose.material3.AlertDialog
import com.haqinpro.app.ui.components.Sharing
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.ProblemReportButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.report.ReportFactory
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.util.IoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun HelpScreen(
    facade: EngineFacade,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var diagnosis by remember { mutableStateOf<AnalysisReport?>(null) }
    var diagnosisError by remember { mutableStateOf<com.haqinpro.core.error.ErrorInfo?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmClearLog by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            busy = true
            diagnosisError = null
            diagnosis = null
            scope.launch {
                // The copy lives in a unique cache file that is deleted no matter how the run ends.
                val copy = File(context.cacheDir, "diag-" + java.util.UUID.randomUUID() + ".apk")
                try {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                copy.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                            } ?: throw EngineException(
                                ErrorCode.INPUT_UNREADABLE,
                                "لم يُعد النظام مسار قراءة للملف المختار",
                            )
                            facade.diagnose(copy)
                        }
                    }
                    result.onSuccess { diagnosis = it }
                        .onFailure { diagnosisError = (it as? EngineException)?.info }
                    if (diagnosisError == null && diagnosis == null) {
                        diagnosisError = ErrorCatalog.of(
                            ErrorCode.INPUT_NOT_APK,
                            result.exceptionOrNull()?.message,
                        )
                    }
                } finally {
                    withContext(Dispatchers.IO) { IoUtils.deleteRecursively(copy) }
                    busy = false
                }
            }
        }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val report = diagnosis
        if (uri != null && report != null) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(ReportFactory.diagnosis(report).toByteArray())
                        }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title = "المساعدة والتشخيص", collapsed = true, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            SectionTitle("الأسئلة الشائعة")
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                "ما الذي يحدث بالضبط عند البناء؟",
                "يُفك ضغط الحزمة، يُقرأ البيان وملفات dex، يُضاف dex صغير للحمولة، يُعدّل onCreate في الشاشات المختارة باستدعاء واحد، ثم يُعاد التغليف والمحاذاة والتوقيع والتحقق.",
                initiallyExpanded = true,
            )
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                "لماذا فشل التثبيت بخطأ توقيع؟",
                "توقيع النسخة المعدّلة يختلف عن الأصلية. احذف الأصلية أولاً (سيتم فقدان بياناتها) ثم ثبّت المعدّلة، أو استخدم مفتاح التوقيع الأصلي إن كان متاحاً.",
            )
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                "الدايلوك لا يظهر — ماذا أفعل؟",
                "تأكد أن الشاشة المستهدفة هي التي تفتحها فعلاً. بعض التطبيقات تستخدم شاشات وسيطة أو حماية. جرّب «كل الشاشات» أو «التطبيق كامل».",
            )
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                "هل يمكن تعديل تطبيق مقسّم (splits)؟",
                "نعم للجزء الأساسي، لكن يجب تثبيت الحزمة كاملة بعد الدمج. المحلل ينبّهك عند اكتشاف أجزاء.",
            )

            Spacer(Modifier.height(Space.lg))
            SectionTitle("تشخيص ملف")
            Spacer(Modifier.height(Space.xs))
            HaqinCard {
                Text(
                    "افحص أي حزمة قبل تعديلها لمعرفة العوائق المحتملة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.sm))
                HaqinPrimaryButton(
                    text = if (busy) "جارٍ الفحص…" else "اختر ملفاً للفحص",
                    onClick = { launcher.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    Spacer(Modifier.height(Space.sm))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.height(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(Space.xs))
                        Text("يُحلّل الآن…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val failure = diagnosisError
                if (failure != null) {
                    Spacer(Modifier.height(Space.sm))
                    ErrorPanel(
                        title = failure.titleAr,
                        message = failure.messageAr,
                        solution = failure.solutionAr,
                        code = failure.code,
                    )
                }
                val report = diagnosis
                if (report != null) {
                    Spacer(Modifier.height(Space.sm))
                    Text("${report.packageName} · ${report.versionName}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${report.dexFiles.size} dex · ${report.totalMethods} دالة · ${report.activities.size} شاشة · ${report.abis.size} معمارية",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (report.findings.isEmpty()) {
                        Text(
                            "لا عوائق معروفة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        report.findings.forEach { finding ->
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                "• ${finding.titleAr}: ${finding.detailAr}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                "   الحل: ${finding.suggestionAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        "الحِزمة المفحوصة حُذفت من مساحة التطبيق بعد التحليل؛ لا تُخزَّن أي نسخة.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                    HaqinSecondaryButton(
                        text = "حفظ التقرير",
                        onClick = { saver.launch(ReportFactory.diagnosisFileName()) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(Space.lg))
            SectionTitle("السجل")
            Spacer(Modifier.height(Space.xs))
            val log = facade.logger.toText().ifBlank { "لا توجد أحداث بعد." }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.inverseSurface)
                    .padding(Space.sm),
            ) {
                Text(
                    log.takeLast(4000),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()),
                )
            }
            Spacer(Modifier.height(Space.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                HaqinSecondaryButton(
                    "مشاركة السجل",
                    {
                        notice = Sharing.message(
                            Sharing.shareText(
                                context,
                                "تقرير حاقن برو",
                                facade.logger.toText(),
                                "مشاركة السجل",
                            ),
                        )
                    },
                    Modifier.weight(1f),
                )
                HaqinSecondaryButton(
                    "مسح السجل",
                    { confirmClearLog = true },
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(Space.xs))
            ProblemReportButton(
                buildReport = {
                    val state = facade.state.value
                    ReportFactory.build(
                        logger = facade.logger,
                        stages = listOf(state.stage.name),
                        code = state.error?.code?.let(ErrorCatalog::byCode),
                        detail = state.errorDetail,
                    )
                },
            )
            if (notice != null) {
                Spacer(Modifier.height(Space.md))
                ErrorPanel(
                    title = "لم تُفتح المشاركة",
                    message = notice!!,
                    solution = "السجل موجود على الشاشة ويمكن نسخه يدوياً؛ ملف التقرير يمكن حفظه بزر «حفظ التقرير».",
                    onRetry = { notice = null },
                    retryLabel = "إخفاء",
                )
            }
            Spacer(Modifier.height(Space.xxl))
        }
    }

    if (confirmClearLog) {
        AlertDialog(
            onDismissRequest = { confirmClearLog = false },
            title = { Text("مسح السجل؟") },
            text = {
                Text(
                    "السجل هو ما يشرح سبب أي فشل؛ مسحه لا يمكن التراجع عنه. " +
                        "إن كنت تشارك مشكلة، احفظ التقرير أولاً.",
                )
            },
            confirmButton = {
                HaqinTextButton(onClick = {
                    facade.logger.clear()
                    confirmClearLog = false
                    notice = null
                }) { Text("امسح") }
            },
            dismissButton = {
                HaqinTextButton(onClick = { confirmClearLog = false }) { Text("إلغاء") }
            },
        )
    }
}
