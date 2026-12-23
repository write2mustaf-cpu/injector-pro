package com.haqinpro.app.ui.screens

import com.haqinpro.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haqinpro.app.ui.AnalysisViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.DividerSoft
import com.haqinpro.app.ui.components.EmptyState
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.locale.stageLabel
import com.haqinpro.app.ui.components.Skeleton
import com.haqinpro.app.ui.components.StatPill
import com.haqinpro.app.ui.formatBytes
import com.haqinpro.app.ui.shortName
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ActivityInfo
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.Confidence
import com.haqinpro.core.model.Finding
import com.haqinpro.core.model.Severity
import com.haqinpro.app.ui.locale.activityKindLabel
import com.haqinpro.app.ui.locale.confidenceLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    projectId: String,
    viewModel: AnalysisViewModel,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val state by viewModel.state.collectAsStateSafe()
    LaunchedEffect(projectId) { viewModel.load(projectId) }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = state.project?.name ?: stringResource(R.string.analysis_title),
            subtitle = state.report?.packageName,
            collapsed = true,
            onBack = onBack,
        )
        when {
            state.loading -> Column(Modifier.padding(Space.screen)) {
                Skeleton(height = 90)
                Spacer(Modifier.height(Space.sm))
                Skeleton(height = 140)
                Spacer(Modifier.height(Space.sm))
                Skeleton(height = 200)
            }
            state.error != null -> Box(Modifier.padding(Space.screen)) {
                ErrorPanel(
                    title = state.error!!.titleAr,
                    message = state.error!!.messageAr,
                    solution = state.error!!.solutionAr,
                    code = state.error!!.code,
                    onRetry = { viewModel.load(projectId, force = true) },
                )
            }
            state.report != null -> {
                val report = state.report!!
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(Space.screen, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    item { OverviewCard(report) }
                    if (report.findings.isNotEmpty()) {
                        item {
                            SectionTitle(stringResource(R.string.analysis_obstacles))
                            Spacer(Modifier.height(Space.xs))
                        }
                        items(report.findings.size) { index ->
                            FindingCard(report.findings[index])
                        }
                    }
                    item {
                        SectionTitle(stringResource(R.string.analysis_dex_files))
                        Spacer(Modifier.height(Space.xs))
                        HaqinCard {
                            report.dexFiles.forEachIndexed { index, dex ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.Memory,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(Space.xs))
                                    Column(Modifier.weight(1f)) {
                                        Text(dex.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            stringResource(R.string.analysis_dex_summary, dex.methodCount, dex.classCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        formatBytes(dex.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (index != report.dexFiles.lastIndex) DividerSoft()
                            }
                        }
                    }
                    item {
                        SectionTitle(stringResource(R.string.analysis_arch_perms))
                        Spacer(Modifier.height(Space.xs))
                        HaqinCard {
                            Text("ABIs", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(Space.xxs))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xxs)) {
                                if (report.abis.isEmpty()) {
                                    StatPill("universal", stringResource(R.string.analysis_general))
                                } else {
                                    report.abis.forEach { StatPill(it, stringResource(R.string.analysis_support)) }
                                }
                            }
                            Spacer(Modifier.height(Space.sm))
                            Text(
                                stringResource(R.string.analysis_permissions, report.permissions.size),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Spacer(Modifier.height(Space.xxs))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xxs)) {
                                report.permissions.take(8).forEach {
                                    StatPill(it.substringAfterLast('.'), "")
                                }
                                if (report.permissions.size > 8) {
                                    StatPill("+${report.permissions.size - 8}", stringResource(R.string.analysis_other))
                                }
                            }
                        }
                    }
                    item {
                        SectionTitle(stringResource(R.string.analysis_screens, report.activities.size))
                        Spacer(Modifier.height(Space.xs))
                    }
                    items(report.activities.size) { index ->
                        ActivityRow(report.activities[index])
                    }
                }
            }
        }
        if (state.report != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(Space.screen),
            ) {
                HaqinPrimaryButton(
                    text = stringResource(R.string.analysis_continue),
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewCard(report: AnalysisReport) {
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    report.packageName.take(2).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    report.packageName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.analysis_version, report.versionName, report.versionCode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Space.sm))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xxs)) {
            StatPill("minSdk", report.minSdk.toString())
            StatPill("targetSdk", report.targetSdk.toString())
            StatPill(stringResource(R.string.analysis_methods), report.totalMethods.toString())
            StatPill(stringResource(R.string.analysis_size), formatBytes(report.inputSizeBytes))
            if (report.isSplit) {
                StatPill(stringResource(R.string.analysis_split), stringResource(R.string.action_yes))
            }
        }
        val applicationClass = report.applicationClass
        if (applicationClass != null) {
            Spacer(Modifier.height(Space.sm))
            Text(
                "Application: ${shortName(applicationClass)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            stringResource(R.string.analysis_space_needed, formatBytes(report.requiredSpaceBytes)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FindingCard(finding: Finding) {
    val palette = com.haqinpro.app.ui.theme.haqinPalette()
    val (container, content, icon) = when (finding.severity) {
        Severity.BLOCKER -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.BugReport,
        )
        Severity.WARNING -> Triple(palette.warningContainer, palette.onWarningContainer, Icons.Rounded.Warning)
        Severity.INFO -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Info,
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .padding(Space.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Space.xs))
            Text(finding.titleAr, style = MaterialTheme.typography.titleSmall, color = content)
        }
        Spacer(Modifier.height(Space.xxs))
        Text(finding.detailAr, style = MaterialTheme.typography.bodySmall, color = content)
        Spacer(Modifier.height(Space.xxs))
        Text(
            finding.suggestionAr,
            style = MaterialTheme.typography.bodySmall,
            color = content.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun ActivityRow(activity: ActivityInfo) {
    val palette = com.haqinpro.app.ui.theme.haqinPalette()
    val (badgeColor, badgeText) = when (activity.confidence) {
        Confidence.HIGH -> palette.successContainer to confidenceLabel(Confidence.HIGH)
        Confidence.MEDIUM -> palette.warningContainer to confidenceLabel(Confidence.MEDIUM)
        Confidence.LOW -> MaterialTheme.colorScheme.errorContainer to confidenceLabel(Confidence.LOW)
    }
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    shortName(activity.name),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    activity.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (activity.isLauncher) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = Space.xs, vertical = 2.dp),
                ) {
                    Text(
                        stringResource(R.string.analysis_launcher),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(Space.xxs))
            }
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(badgeColor)
                    .padding(horizontal = Space.xs, vertical = 2.dp),
            ) {
                Text(badgeText, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(Space.xxs))
        Text(
            "${activityKindLabel(activity.kind)}${
                                if (activity.hasOnCreate) stringResource(R.string.analysis_oncreate_exists)
                                else stringResource(R.string.analysis_oncreate_will_create)
                            }",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
