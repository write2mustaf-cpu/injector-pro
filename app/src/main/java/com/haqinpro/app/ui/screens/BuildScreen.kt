package com.haqinpro.app.ui.screens

import com.haqinpro.app.R
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.haqinpro.app.engine.BuildState
import com.haqinpro.app.ui.BuildViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.ProblemReportButton
import com.haqinpro.app.ui.locale.stageLabel
import com.haqinpro.app.ui.studio.StyleChip
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.theme.haqinPalette
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus

/** What the user is told about one pipeline step. */
enum class StepState { WAITING, RUNNING, DONE, FAILED, SKIPPED }

data class StepRow(val stage: Stage, val state: StepState)

/**
 * Maps the pipeline state onto the visible steps.
 *
 * A step is DONE only when the pipeline moved past it; a failure marks the failing step FAILED
 * and everything after it SKIPPED, so "تم التحقق" can never appear on a failed run.
 */
fun stepRows(state: BuildState): List<StepRow> {
    val stages = listOf(
        Stage.SELECTED, Stage.UNPACKED, Stage.ANALYZED, Stage.CONFIGURED, Stage.INJECTED,
        Stage.BUILT, Stage.ALIGNED, Stage.SIGNED, Stage.VERIFIED,
    )
    // Stage.FAILED carries order -1 and matches no row, so it is treated as "unknown progress".
    val failedAt = if (state.error != null && state.stage.order >= 0) state.stage else null
    val unknownFailure = state.error != null && state.stage.order < 0
    val succeeded = state.error == null && (
        state.result != null ||
            (state.finished && state.status == StageStatus.SUCCEEDED && state.stage == Stage.VERIFIED)
        )
    if (unknownFailure) return stages.map { StepRow(it, StepState.WAITING) }
    return stages.map { stage ->
        val value = when {
            succeeded -> StepState.DONE
            failedAt != null && stage.order == failedAt.order -> StepState.FAILED
            failedAt != null && stage.order > failedAt.order -> StepState.SKIPPED
            failedAt != null -> StepState.DONE
            stage.order < state.stage.order -> StepState.DONE
            stage.order == state.stage.order -> when (state.status) {
                StageStatus.SUCCEEDED -> StepState.DONE
                StageStatus.FAILED -> StepState.FAILED
                StageStatus.SKIPPED -> StepState.SKIPPED
                StageStatus.STARTED, null ->
                    if (state.running) StepState.RUNNING else StepState.WAITING
            }
            else -> StepState.WAITING
        }
        StepRow(stage, value)
    }
}

fun StepState.labelRes(): Int = when (this) {
    StepState.WAITING -> R.string.build_state_pending
    StepState.RUNNING -> R.string.build_state_running
    StepState.DONE -> R.string.build_state_done
    StepState.FAILED -> R.string.build_state_failed
    StepState.SKIPPED -> R.string.build_state_skipped
}

@Composable
fun StepState.label(): String = stringResource(labelRes())

@Composable
private fun Stage.plainLabel(): String = stageLabel(this)

@Composable
fun BuildScreen(
    viewModel: BuildViewModel,
    onFinished: () -> Unit,
    onCancel: () -> Unit,
    onFix: () -> Unit = onCancel,
) {
    val state by viewModel.state.collectAsStateSafe()
    val clipboard = LocalClipboardManager.current

    // Only a successful run leaves the screen by itself; a failure waits for the user.
    LaunchedEffect(state.finished, state.projectId, state.error) {
        if (state.finished && state.error == null && state.projectId != null) {
            kotlinx.coroutines.delay(900)
            onFinished()
        }
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title = stringResource(R.string.build_title), subtitle = state.message, collapsed = true)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            ProgressCard(state)
            Spacer(Modifier.height(Space.lg))
            StageList(state)
            if (state.error != null) {
                Spacer(Modifier.height(Space.lg))
                ErrorCard(
                    state = state,
                    onFix = onFix,
                    onRetry = viewModel::retry,
                    onCopyLog = { clipboard.setText(AnnotatedString(viewModel.logDump())) },
                    onBack = onCancel,
                    reportText = viewModel::problemReport,
                )
            }
            Spacer(Modifier.height(Space.lg))
            if (state.running) {
                HaqinSecondaryButton(
                    stringResource(R.string.action_cancel),
                    onClick = {
                        viewModel.cancel()
                        onCancel()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProgressCard(state: BuildState) {
    val palette = haqinPalette()
    val animated by animateFloatAsState(state.progress, tween(500), label = "progress")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(Space.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { animated },
                modifier = Modifier.size(120.dp),
                strokeWidth = 10.dp,
                color = when {
                    state.error != null -> MaterialTheme.colorScheme.error
                    state.result != null -> palette.success
                    else -> MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                text = "${(animated * 100).toInt()}%",
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        Spacer(Modifier.height(Space.md))
        Text(
            text = when {
                state.error != null -> stringResource(R.string.build_stopping)
                state.result != null -> stringResource(R.string.build_completed)
                state.running -> state.stage.plainLabel()
                else -> stringResource(R.string.build_not_started)
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(Space.xxs))
        Text(
            text = state.detail ?: state.message.ifBlank { stringResource(R.string.build_not_started_hint) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StageList(state: BuildState) {
    val palette = haqinPalette()
    Column(Modifier.testTag("stage_list")) {
        stepRows(state).forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            when (row.state) {
                                StepState.FAILED -> MaterialTheme.colorScheme.errorContainer
                                StepState.DONE -> palette.successContainer
                                StepState.RUNNING -> MaterialTheme.colorScheme.primaryContainer
                                StepState.SKIPPED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                StepState.WAITING -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when (row.state) {
                        StepState.FAILED -> Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.build_state_failed),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        StepState.DONE -> Icon(
                            Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.build_state_done),
                            tint = palette.success,
                            modifier = Modifier.size(16.dp),
                        )
                        StepState.RUNNING -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        StepState.SKIPPED -> Icon(
                            Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.build_state_skipped),
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp),
                        )
                        StepState.WAITING -> Icon(
                            Icons.Rounded.HourglassEmpty,
                            contentDescription = stringResource(R.string.build_state_pending),
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.width(Space.sm))
                Text(
                    // A step that has not run never claims it did: "تم الضبط" -> "الضبط".
                    if (row.state == StepState.DONE) row.stage.labelAr else row.stage.plainLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (row.state) {
                        StepState.DONE, StepState.RUNNING -> MaterialTheme.colorScheme.onBackground
                        StepState.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    row.state.label(),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (row.state) {
                        StepState.DONE -> palette.success
                        StepState.FAILED -> MaterialTheme.colorScheme.error
                        StepState.RUNNING -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("step_${row.stage.name}"),
                )
            }
        }
    }
}

/** One error, one place, four actions. */
@Composable
private fun ErrorCard(
    state: BuildState,
    onFix: () -> Unit,
    onRetry: () -> Unit,
    onCopyLog: () -> Unit,
    onBack: () -> Unit,
    reportText: () -> String,
) {
    val error = state.error ?: return
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            error.titleAr,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Text(
            error.messageAr,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        if (error.solutionAr.isNotBlank()) {
            Text(
                error.solutionAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.build_error_detail, error.code, state.stage.plainLabel()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            StyleChip(stringResource(R.string.build_fix_now), selected = true, onClick = onFix)
            StyleChip(stringResource(R.string.action_retry), selected = false, onClick = onRetry)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StyleChip(stringResource(R.string.build_copy_log), selected = false, onClick = onCopyLog)
            Box(Modifier.weight(1f))
            HaqinSecondaryButton(stringResource(R.string.action_back), onBack)
        }
        Text(
            stringResource(R.string.build_copy_log_note) + " " + stringResource(R.string.build_retry_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(Space.xxs))
            Text(
                stringResource(R.string.build_report_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
        ProblemReportButton(buildReport = reportText)
    }
}
