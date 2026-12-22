package com.haqinpro.app.ui.screens

import com.haqinpro.app.R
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
import androidx.compose.ui.res.stringResource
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
                                context.getString(R.string.vm2_no_read_path),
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
        GlassTopBar(title = stringResource(R.string.help_title), collapsed = true, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            SectionTitle(stringResource(R.string.help_faq_title))
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                stringResource(R.string.help_q1),
                stringResource(R.string.help_a1),
                initiallyExpanded = true,
            )
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                stringResource(R.string.help_q2),
                stringResource(R.string.help_a2),
            )
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                stringResource(R.string.help_q3),
                stringResource(R.string.help_a3),
            )
            Spacer(Modifier.height(Space.xs))
            AccordionItem(
                stringResource(R.string.help_q4),
                stringResource(R.string.help_a4),
            )

            Spacer(Modifier.height(Space.lg))
            SectionTitle(stringResource(R.string.help_diagnose_title))
            Spacer(Modifier.height(Space.xs))
            HaqinCard {
                Text(
                    stringResource(R.string.help_diagnose_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.sm))
                HaqinPrimaryButton(
                    text = if (busy) stringResource(R.string.help_scanning)
                    else stringResource(R.string.help_choose_file),
                    onClick = { launcher.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    Spacer(Modifier.height(Space.sm))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.height(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.height(Space.xs))
                        Text(stringResource(R.string.help_analyzing), style = MaterialTheme.typography.bodySmall)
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
                        stringResource(
                            R.string.help_summary,
                            report.dexFiles.size,
                            report.totalMethods,
                            report.activities.size,
                            report.abis.size,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (report.findings.isEmpty()) {
                        Text(
                            stringResource(R.string.help_no_obstacles),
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
                                stringResource(R.string.help_solution, finding.suggestionAr),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.help_file_deleted_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                    HaqinSecondaryButton(
                        text = stringResource(R.string.help_save_report),
                        onClick = { saver.launch(ReportFactory.diagnosisFileName()) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(Space.lg))
            SectionTitle(stringResource(R.string.help_log))
            Spacer(Modifier.height(Space.xs))
            val log = facade.logger.toText().ifBlank { stringResource(R.string.help_log_empty) }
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
            val reportTitle = stringResource(R.string.help_report_title)
            val shareLabel = stringResource(R.string.help_share_log)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                HaqinSecondaryButton(
                    shareLabel,
                    {
                        notice = Sharing.message(
                            context,
                            Sharing.shareText(context, reportTitle, facade.logger.toText(), shareLabel),
                        )
                    },
                    Modifier.weight(1f),
                )
                HaqinSecondaryButton(
                    stringResource(R.string.help_clear_log),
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
                    title = stringResource(R.string.help_share_failed),
                    message = notice!!,
                    solution = stringResource(R.string.help_share_failed_note),
                    onRetry = { notice = null },
                    retryLabel = stringResource(R.string.action_hide),
                )
            }
            Spacer(Modifier.height(Space.xxl))
        }
    }

    if (confirmClearLog) {
        AlertDialog(
            onDismissRequest = { confirmClearLog = false },
            title = { Text(stringResource(R.string.help_clear_confirm_title)) },
            text = {
                Text(
                    stringResource(R.string.help_clear_confirm_body) + " " +
                        stringResource(R.string.help_clear_note),
                )
            },
            confirmButton = {
                HaqinTextButton(onClick = {
                    facade.logger.clear()
                    confirmClearLog = false
                    notice = null
                }) { Text(stringResource(R.string.help_clear)) }
            },
            dismissButton = {
                HaqinTextButton(onClick = { confirmClearLog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
