package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SearchField
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ultimate.ComponentInfo
import com.haqinpro.core.model.ultimate.InspectorReport
import java.io.File

/** Full structural report of one package, with search and a text export. */
@Composable
fun InspectorScreen(
    onBack: () -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.inspector_title),
                subtitle = stringResource(R.string.inspector_subtitle),
                collapsed = true,
                onBack = onBack,
            )
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                ApkSourceCard(
                    file = state.file,
                    busy = state.busy,
                    onPick = { uri -> viewModel.load(uri) },
                    onUseLastOutput = lastOutput(context)?.let { file ->
                        { viewModel.loadFile(file) }
                    },
                )
                Spacer(Modifier.height(Space.sm))
                BusyStrip(state.busy, state.status)
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    HaqinPrimaryButton(
                        text = stringResource(R.string.inspector_run),
                        onClick = { viewModel.inspect() },
                        enabled = state.file != null && !state.busy,
                        modifier = Modifier.weight(1f),
                    )
                    HaqinSecondaryButton(
                        text = stringResource(R.string.inspector_export),
                        onClick = { viewModel.exportReport() },
                        enabled = state.report != null && !state.busy,
                    )
                }
                Spacer(Modifier.height(Space.sm))
                FailureCard(state.error, state.errorDetail, onDismiss = { viewModel.clearError() })
                OutputCard(state.output, state.message)
            }
        }
        val report = state.report
        if (report != null) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_identity))
                    HaqinCard {
                        KeyValue(stringResource(R.string.inspector_package), report.packageName)
                        KeyValue(stringResource(R.string.inspector_version), "${report.versionName} (${report.versionCode})")
                        KeyValue("SDK", "min ${report.minSdk} · target ${report.targetSdk}")
                        KeyValue(stringResource(R.string.inspector_size), stringResource(R.string.inspector_size_kb, report.sizeBytes / 1024))
                        KeyValue("SHA-256", report.sha256.take(24) + "…")
                        KeyValue("Application", report.applicationClass ?: stringResource(R.string.inspector_undefined))
                        KeyValue(
                            stringResource(R.string.inspector_properties),
                            buildList {
                                if (report.debuggable) add("debuggable")
                                if (!report.allowBackup) add("allowBackup=false")
                                report.usesCleartextTraffic?.let { add("cleartext=$it") }
                                add("extractNativeLibs=${report.extractNativeLibs}")
                            }.joinToString(" · "),
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle("dex (${report.dexFiles.size})")
                    HaqinCard {
                        report.dexFiles.forEach { dex ->
                            KeyValue(
                                dex.name,
                                stringResource(
                                R.string.inspector_dex_row,
                                dex.classCount,
                                dex.methodCount,
                                dex.sizeBytes / 1024,
                            ) +
                                    if (dex.checksumOk) "" else stringResource(R.string.inspector_checksum_bad),
                            )
                        }
                        Text(
                            stringResource(R.string.inspector_dex_total, report.totalDexClasses, report.totalDexMethods),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_components, report.components.size))
                    HaqinCard {
                        report.components.take(40).forEach { component -> ComponentRow(component) }
                        if (report.components.size > 40) {
                            Text(
                                stringResource(R.string.inspector_more_components, report.components.size - 40),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_permissions, report.permissions.size))
                    HaqinCard {
                        if (report.permissions.isEmpty()) {
                            Text(stringResource(R.string.inspector_no_permissions), style = MaterialTheme.typography.bodySmall)
                        }
                        report.permissions.forEach { permission ->
                            Text(
                                "• ${permission.removePrefix("android.permission.")}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_libs_resources))
                    HaqinCard {
                        KeyValue("ABIs", report.abis.joinToString().ifBlank { stringResource(R.string.inspector_no_native) })
                        KeyValue("res", stringResource(R.string.inspector_resources_count, report.resourceFiles, report.resourceBytes / 1024))
                        KeyValue("assets", stringResource(R.string.inspector_assets_count, report.assetFiles, report.assetBytes / 1024))
                        KeyValue(stringResource(R.string.inspector_other_entries), report.otherEntries.toString())
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_signature))
                    HaqinCard {
                        KeyValue(stringResource(R.string.inspector_schemes), report.signatures.schemeSummary)
                        report.signatures.certificates.forEach { certificate ->
                            KeyValue(stringResource(R.string.inspector_certificate), certificate.subject)
                            Text(
                                certificate.sha256,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            if (report.compatibility.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = Space.screen)) {
                        SectionTitle(stringResource(R.string.inspector_compatibility, report.compatibility.size))
                        HaqinCard {
                            report.compatibility.forEach { note ->
                                Text(
                                    "[${note.severity}] ${note.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    note.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(Space.xs))
                            }
                        }
                    }
                }
            }
            if (report.protections.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = Space.screen)) {
                        SectionTitle(stringResource(R.string.inspector_protection_signals, report.protections.size))
                        HaqinCard {
                            report.protections.forEach { signal ->
                                Text(signal.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    signal.evidence,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    signal.impact,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(Space.xs))
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_search))
                    SearchField(
                        value = query,
                        onValueChange = {
                            query = it
                            viewModel.search(it)
                        },
                        placeholder = stringResource(R.string.inspector_search_hint),
                    )
                    Spacer(Modifier.height(Space.xs))
                    NotesCard(stringResource(R.string.inspector_results, state.notes.size), state.notes.take(60))
                }
            }
        }
    }
}

@Composable
private fun ComponentRow(component: ComponentInfo) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(
            when (component.kind) {
                "activity" -> if (component.isLauncher) "★" else "A"
                "service" -> "S"
                "receiver" -> "R"
                else -> "P"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            component.name.substringAfterLast('.'),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(start = Space.xs),
        )
        Text(
            buildList {
                if (component.exported) add("exported")
                if (!component.enabled) add(stringResource(R.string.studio_state_off))
            }.joinToString(" "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KeyValue(label: String, value: String) {
    Row(Modifier.padding(vertical = 1.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.58f))
    }
}

internal fun lastOutput(context: android.content.Context): File? {
    val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "outputs")
    return dir.listFiles()?.filter { it.isFile && it.extension == "apk" }
        ?.maxByOrNull { it.lastModified() }
}
