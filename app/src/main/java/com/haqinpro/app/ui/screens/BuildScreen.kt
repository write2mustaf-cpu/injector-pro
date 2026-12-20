package com.haqinpro.app.ui.screens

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
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.haqinpro.app.engine.BuildState
import com.haqinpro.app.ui.BuildViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.report.ReportFactory
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.ProblemReportButton
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.theme.haqinPalette
import com.haqinpro.core.model.Stage
import com.haqinpro.core.model.StageStatus

@Composable
fun BuildScreen(
    viewModel: BuildViewModel,
    onFinished: () -> Unit,
    onCancel: () -> Unit,
) {
    val state by viewModel.state.collectAsStateSafe()

    LaunchedEffect(state.finished, state.projectId) {
        if (state.finished && state.projectId != null) {
            kotlinx.coroutines.delay(900)
            onFinished()
        }
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title = "البناء", subtitle = state.message, collapsed = true)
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
                ErrorPanel(
                    title = state.error!!.titleAr,
                    message = state.error!!.messageAr,
                    solution = state.error!!.solutionAr,
                    code = state.error!!.code,
                )
                Spacer(Modifier.height(Space.sm))
                ProblemReportButton(
                    buildReport = {
                        ReportFactory.build(
                            logger = viewModel.facade.logger,
                            stages = listOf(state.stage.name),
                            code = state.error?.code?.let(ErrorCatalog::byCode),
                            detail = state.errorDetail,
                        )
                    },
                )
            }
            Spacer(Modifier.height(Space.lg))
            if (state.running) {
                HaqinSecondaryButton(
                    "إلغاء",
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
                    state.finished -> palette.success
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
                state.error != null -> state.error!!.titleAr
                state.finished -> "اكتمل البناء"
                else -> state.stage.labelAr
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(Space.xxs))
        Text(
            text = state.detail ?: state.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StageList(state: BuildState) {
    val palette = haqinPalette()
    val stages = listOf(
        Stage.SELECTED, Stage.UNPACKED, Stage.ANALYZED, Stage.CONFIGURED, Stage.INJECTED,
        Stage.BUILT, Stage.ALIGNED, Stage.SIGNED, Stage.VERIFIED,
    )
    Column {
        stages.forEach { stage ->
            val current = state.stage == stage
            val done = state.stage.order > stage.order || (state.finished && stage == Stage.VERIFIED)
            val failed = current && state.status == StageStatus.FAILED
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
                            when {
                                failed -> MaterialTheme.colorScheme.errorContainer
                                done -> palette.successContainer
                                current -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        failed -> Icon(
                            Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        done -> Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.success,
                            modifier = Modifier.size(16.dp),
                        )
                        current -> if (state.running) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.HourglassEmpty,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        else -> Icon(
                            Icons.Rounded.HourglassEmpty,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.width(Space.sm))
                Text(
                    stage.labelAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (current || done) MaterialTheme.colorScheme.onBackground
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (current && state.detail != null && state.status == StageStatus.SUCCEEDED) {
                    Text(
                        state.detail!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (state.error != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(Space.xs))
                Text(
                    state.errorDetail ?: state.error!!.messageAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
