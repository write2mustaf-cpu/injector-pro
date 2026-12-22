package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ultimate.ProtectionLevel

/** Explains the four real protection levels and audits what a built package carries. */
@Composable
fun ProtectionScreen(
    onBack: () -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()
    val context = LocalContext.current
    val audit = state.audit
    val levels = ProtectionLevel.entries

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.protection_title),
                subtitle = stringResource(R.string.protection_subtitle),
                collapsed = true,
                onBack = onBack,
            )
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                ApkSourceCard(
                    file = state.file,
                    busy = state.busy,
                    onPick = { viewModel.load(it) },
                    onUseLastOutput = lastOutput(context)?.let { file -> { viewModel.loadFile(file) } },
                )
                Spacer(Modifier.height(Space.sm))
                HaqinPrimaryButton(
                    text = stringResource(R.string.protection_audit),
                    onClick = { viewModel.auditProtection() },
                    enabled = state.file != null && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                BusyStrip(state.busy, state.status)
                Spacer(Modifier.height(Space.sm))
                FailureCard(state.error, state.errorDetail, onDismiss = { viewModel.clearError() })
            }
        }
        if (audit != null) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.protection_audit_result))
                    HaqinCard {
                        Text(
                            stringResource(R.string.protection_read_level, audit.level.label()),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            audit.payloadPackages.joinToString().ifBlank { stringResource(R.string.protection_no_payload) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (audit.problems.isEmpty()) {
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                stringResource(R.string.protection_consistent),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                    if (audit.problems.isNotEmpty()) {
                        Spacer(Modifier.height(Space.xs))
                        NotesCard(stringResource(R.string.protection_problems), audit.problems)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.protection_next_level))
                HaqinCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        levels.forEach { level ->
                            com.haqinpro.app.ui.components.HaqinChip(
                                text = level.label(),
                                selected = state.protectionLevel == level.level,
                                onClick = { viewModel.setProtectionLevel(level.level) },
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        stringResource(R.string.protection_applies_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.message?.let {
                        Spacer(Modifier.height(Space.xxs))
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.protection_levels), Modifier.padding(horizontal = Space.screen)) }
        items(levels) { level ->
            Column(Modifier.padding(horizontal = Space.screen)) {
                HaqinCard {
                    Text(level.label(), style = MaterialTheme.typography.titleMedium)
                    val operations = level.operations().map { stringResource(it) }
                    Text(
                        operations.first(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.xs))
                    operations.drop(1).forEach { operation ->
                        Text("• $operation", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                HaqinCard {
                    Text(stringResource(R.string.protection_limits), style = MaterialTheme.typography.titleSmall)
                    listOf(
                        R.string.protection_limits_1,
                        R.string.protection_limits_2,
                        R.string.protection_limits_3,
                    ).map { stringResource(it) }.forEach { limit ->
                        Text(
                            "• $limit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
