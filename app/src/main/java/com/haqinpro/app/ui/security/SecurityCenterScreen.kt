package com.haqinpro.app.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.R
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.components.Sharing
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.security.log.SecurityEvent
import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.SecurityReport
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.Verdict
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The live state of every defence layer, plus the history of what was seen. */
@Composable
fun SecurityCenterScreen(
    onBack: () -> Unit,
    viewModel: SecurityCenterViewModel = hiltViewModel(),
) {
    val report by viewModel.report.collectAsStateSafe()
    val events by viewModel.events.collectAsStateSafe()
    val scanning by viewModel.scanning.collectAsStateSafe()
    val message by viewModel.message.collectAsStateSafe()
    val current = report ?: return
    val context = androidx.compose.ui.platform.LocalContext.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = Space.xxl),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            item {
                GlassTopBar(
                    title = stringResource(R.string.security_title),
                    subtitle = stringResource(R.string.security_subtitle),
                    collapsed = true,
                    onBack = onBack,
                )
            }
            item {
                Box(Modifier.padding(horizontal = Space.screen)) {
                    VerdictCard(report = current, scanning = scanning, onRescan = viewModel::rescan)
                }
            }
            item { SectionTitle(stringResource(R.string.security_layers), Modifier.padding(horizontal = Space.screen)) }
            items(SecurityLayer.entries) { layer ->
                Box(Modifier.padding(horizontal = Space.screen)) {
                    LayerCard(layer = layer, findings = current.findingsFor(layer))
                }
            }
            item { SectionTitle(stringResource(R.string.security_events), Modifier.padding(horizontal = Space.screen)) }
            if (events.isEmpty()) {
                item {
                    Box(Modifier.padding(horizontal = Space.screen)) {
                        HaqinCard {
                            Text(
                                stringResource(R.string.security_events_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(events) { event ->
                    Box(Modifier.padding(horizontal = Space.screen)) { EventRow(event) }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen, vertical = Space.sm)) {
                    HaqinPrimaryButton(
                        text = stringResource(R.string.security_share_report),
                        onClick = {
                            val outcome = Sharing.shareFile(
                                context = context,
                                file = viewModel.buildReportFile(),
                                mime = "text/plain",
                                title = context.getString(R.string.security_share_report),
                            )
                            viewModel.notify(
                                when (outcome) {
                                    Sharing.Outcome.Shared -> context.getString(R.string.security_report_shared)
                                    Sharing.Outcome.NoReceiver -> context.getString(R.string.security_no_share_app)
                                    is Sharing.Outcome.NotShareable -> outcome.reason
                                    is Sharing.Outcome.Failed -> outcome.reason
                                },
                            )
                        },
                    )
                    HaqinTextButton(onClick = viewModel::clearLog) {
                        Text(stringResource(R.string.security_clear_log), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        stringResource(R.string.security_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        message?.let { text ->
            LaunchedEffect(text) {
                delay(4_000)
                viewModel.consumeMessage()
            }
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Space.screen),
                shape = RoundedCornerShape(18.dp),
            ) { Text(text) }
        }
    }
}

@Composable
private fun VerdictCard(report: SecurityReport, scanning: Boolean, onRescan: () -> Unit) {
    val accent = verdictColor(report.verdict)
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                    .padding(horizontal = Space.md, vertical = Space.xs),
            ) {
                Text(
                    text = stringResource(report.verdict.labelRes()),
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(Space.sm))
            Text(
                text = "${report.score}/100",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(Space.sm))
        Text(
            text = stringResource(R.string.security_last_scan, formatTimestamp(report.scannedAt), report.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.security_engine_version, report.engineVersion),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!report.sensitiveWorkAllowed) {
            Spacer(Modifier.height(Space.xs))
            Text(
                text = stringResource(R.string.security_sensitive_paused),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(Space.sm))
        HaqinPrimaryButton(
            text = if (scanning) stringResource(R.string.security_scanning) else stringResource(R.string.security_rescan),
            onClick = onRescan,
        )
    }
}

@Composable
private fun LayerCard(layer: SecurityLayer, findings: List<Finding>) {
    val worst = findings.maxByOrNull { it.severity }
    val accent = worst?.severity?.let { severityColor(it) } ?: MaterialTheme.colorScheme.secondary
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(6.dp)
                    .height(36.dp)
                    .background(accent, RoundedCornerShape(3.dp)),
            )
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(layer.titleRes()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = worst?.let { stringResource(it.severity.labelRes()) }
                        ?: stringResource(R.string.security_layer_clear),
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                )
            }
        }
        findings.forEach { finding ->
            Spacer(Modifier.height(Space.xs))
            Text(
                text = stringResource(finding.id.titleRes()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            finding.evidence?.let { evidence ->
                Text(
                    text = evidence,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EventRow(event: SecurityEvent) {
    val accent = severityColor(event.severity)
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(6.dp)
                    .height(28.dp)
                    .background(accent, RoundedCornerShape(3.dp)),
            )
            Spacer(Modifier.width(Space.sm))
            Column {
                Text(
                    text = stringResource(event.threatId.titleRes()),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "${formatTimestamp(event.at)} · ${event.layer.name.lowercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Verdict.labelRes(): Int = when (this) {
    Verdict.SECURE -> R.string.security_verdict_secure
    Verdict.GUARDED -> R.string.security_verdict_guarded
    Verdict.TAMPERED -> R.string.security_verdict_tampered
    Verdict.BLOCKED -> R.string.security_verdict_blocked
}

@Composable
private fun verdictColor(verdict: Verdict): Color = when (verdict) {
    Verdict.SECURE -> MaterialTheme.colorScheme.secondary
    Verdict.GUARDED -> MaterialTheme.colorScheme.primary
    Verdict.TAMPERED -> MaterialTheme.colorScheme.error
    Verdict.BLOCKED -> MaterialTheme.colorScheme.error
}

@Composable
private fun severityColor(severity: Severity): Color = when (severity) {
    Severity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    Severity.LOW -> MaterialTheme.colorScheme.primary
    Severity.MEDIUM -> MaterialTheme.colorScheme.primary
    Severity.HIGH -> MaterialTheme.colorScheme.error
    Severity.CRITICAL -> MaterialTheme.colorScheme.error
}

private fun formatTimestamp(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
