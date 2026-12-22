package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinChip
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SearchField
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space

/** Reads and edits dex: browse classes, dump smali, strip or add logging, remove calls. */
@Composable
fun DexScreen(
    onBack: () -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var callee by remember { mutableStateOf("") }
    var targetClass by remember { mutableStateOf("") }
    var targetMethod by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("D") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.dex_title),
                subtitle = stringResource(R.string.dex_subtitle),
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
                BusyStrip(state.busy, state.status)
                Spacer(Modifier.height(Space.sm))
                FailureCard(state.error, state.errorDetail, onDismiss = { viewModel.clearError() })
                OutputCard(state.output, state.message)
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.dex_tab_classes))
                SearchField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.length >= 2) viewModel.loadClasses(it) else if (it.isEmpty()) {
                            viewModel.loadClasses(null)
                        }
                    },
                    placeholder = stringResource(R.string.dex_search_class),
                )
                Spacer(Modifier.height(Space.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    HaqinSecondaryButton(
                        text = stringResource(R.string.dex_all_classes),
                        onClick = { viewModel.loadClasses(null) },
                        enabled = state.file != null && !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                    HaqinSecondaryButton(
                        text = stringResource(R.string.dex_remove_log),
                        onClick = { viewModel.stripLogging() },
                        enabled = state.file != null && !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (state.classes.isNotEmpty()) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    HaqinCard {
                        Text(
                            stringResource(R.string.dex_classes_count, state.classes.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(state.classes.take(300)) { row ->
                Box(Modifier.padding(horizontal = Space.screen)) {
                    HaqinCard(onClick = { viewModel.openSmali(row.className) }) {
                        Text(row.className, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            buildList {
                                add(stringResource(R.string.dex_method_count, row.methodCount))
                                add(stringResource(R.string.dex_field_count, row.fieldCount))
                                row.superClass?.let { add(stringResource(R.string.dex_extends, it.substringAfterLast('.'))) }
                                if (row.isActivity) add("Activity")
                            }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.dex_tab_strings))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    OutlinedTextField(
                        value = callee,
                        onValueChange = { callee = it },
                        label = { Text(stringResource(R.string.dex_search_text_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    HaqinSecondaryButton(
                        text = stringResource(R.string.dex_search_text),
                        onClick = { viewModel.searchStrings(callee) },
                        enabled = state.file != null && callee.isNotBlank() && !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                    HaqinSecondaryButton(
                        text = stringResource(R.string.dex_tab_calls),
                        onClick = { viewModel.findCalls(callee) },
                        enabled = state.file != null && callee.isNotBlank() && !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.strings.isNotEmpty()) {
                    Spacer(Modifier.height(Space.xs))
                    NotesCard(
                        stringResource(R.string.dex_matching_strings, state.strings.size),
                        state.strings.take(40).map { stringResource(R.string.dex_string_usage, it.value, it.usedByClasses) },
                    )
                }
                if (state.calls.isNotEmpty()) {
                    Spacer(Modifier.height(Space.xs))
                    NotesCard(
                        stringResource(R.string.dex_calls_count, state.calls.size),
                        state.calls.take(40).map { "${it.className}#${it.methodName} · ${it.instructionText}" },
                    )
                    Spacer(Modifier.height(Space.xs))
                    HaqinPrimaryButton(
                        text = stringResource(R.string.dex_remove_calls),
                        onClick = { viewModel.removeCalls(callee) },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.dex_tab_log))
                HaqinCard {
                    OutlinedTextField(
                        value = targetClass,
                        onValueChange = { targetClass = it },
                        label = { Text(stringResource(R.string.dex_field_class)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    OutlinedTextField(
                        value = targetMethod,
                        onValueChange = { targetMethod = it },
                        label = { Text(stringResource(R.string.dex_field_method)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        listOf("V", "D", "I", "W", "E").forEach { candidate ->
                            HaqinChip(
                                text = candidate,
                                selected = level == candidate,
                                onClick = { level = candidate },
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.xs))
                    HaqinPrimaryButton(
                        text = stringResource(R.string.dex_add_log),
                        onClick = { viewModel.injectLogging(targetClass, targetMethod, level) },
                        enabled = state.file != null && targetClass.isNotBlank() &&
                            targetMethod.isNotBlank() && !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        val smali = state.smali
        if (smali != null) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle("smali — ${state.smaliClass}")
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        HaqinSecondaryButton(text = stringResource(R.string.action_dismiss), onClick = { viewModel.closeSmali() })
                    }
                    Spacer(Modifier.height(Space.xs))
                    HaqinCard {
                        Text(
                            smali,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .horizontalScroll(rememberScrollState()),
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                NotesCard(stringResource(R.string.dex_operation_result), state.notes)
            }
        }
    }
}
