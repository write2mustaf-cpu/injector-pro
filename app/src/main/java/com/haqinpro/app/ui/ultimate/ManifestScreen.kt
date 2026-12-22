package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ultimate.ManifestEdit

/** Manifest switches: every change is previewed before it is written and signed. */
@Composable
fun ManifestScreen(
    onBack: () -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()
    val context = LocalContext.current
    var debuggable by remember { mutableStateOf<Boolean?>(null) }
    var allowBackup by remember { mutableStateOf<Boolean?>(null) }
    var cleartext by remember { mutableStateOf<Boolean?>(null) }
    var largeHeap by remember { mutableStateOf<Boolean?>(null) }
    var legacyStorage by remember { mutableStateOf<Boolean?>(null) }
    var extractNative by remember { mutableStateOf<Boolean?>(null) }

    val edit = ManifestEdit(
        debuggable = debuggable,
        allowBackup = allowBackup,
        usesCleartextTraffic = cleartext,
        largeHeap = largeHeap,
        requestLegacyExternalStorage = legacyStorage,
        extractNativeLibs = extractNative,
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.manifest_title),
                subtitle = stringResource(R.string.manifest_subtitle),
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
                SectionTitle(stringResource(R.string.inspector_properties))
                HaqinCard {
                    TriSwitch("debuggable", debuggable) { debuggable = it }
                    TriSwitch("allowBackup", allowBackup) { allowBackup = it }
                    TriSwitch("usesCleartextTraffic", cleartext) { cleartext = it }
                    TriSwitch("largeHeap", largeHeap) { largeHeap = it }
                    TriSwitch("requestLegacyExternalStorage", legacyStorage) { legacyStorage = it }
                    TriSwitch("extractNativeLibs", extractNative) { extractNative = it }
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        stringResource(R.string.manifest_default_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    HaqinSecondaryButton(
                        text = stringResource(R.string.controls_preview),
                        onClick = { viewModel.previewManifest(edit) },
                        enabled = state.file != null && !state.busy && !edit.isEmpty,
                        modifier = Modifier.weight(1f),
                    )
                    HaqinPrimaryButton(
                        text = stringResource(R.string.manifest_apply),
                        onClick = { viewModel.applyManifest(edit) },
                        enabled = state.file != null && !state.busy && !edit.isEmpty,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.sm))
                HaqinSecondaryButton(
                    text = stringResource(R.string.manifest_read),
                    onClick = { viewModel.manifestText() },
                    enabled = state.file != null && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                NotesCard(stringResource(R.string.manifest_changes_log, state.manifestChanges.size), state.manifestChanges)
                NotesCard(stringResource(R.string.manifest_read_short), state.notes.take(200))
            }
        }
    }
}

/**
 * A three-state switch: keep the original value, force true, or force false. A plain Switch cannot
 * express "leave it alone", which is the safe default for a manifest edit.
 */
@Composable
private fun TriSwitch(label: String, value: Boolean?, onChange: (Boolean?) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xxs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                when (value) {
                    null -> stringResource(R.string.manifest_default)
                    true -> stringResource(R.string.manifest_enabled)
                    false -> stringResource(R.string.studio_state_off)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HaqinSecondaryButton(
            text = stringResource(R.string.manifest_default),
            onClick = { onChange(null) },
            enabled = value != null,
        )
        Spacer(Modifier.width(Space.xs))
        Switch(
            checked = value == true,
            onCheckedChange = { onChange(it) },
        )
    }
}
