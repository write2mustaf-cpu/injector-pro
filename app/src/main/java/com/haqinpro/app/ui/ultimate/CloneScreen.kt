package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinChip
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ultimate.CloneSpec
import com.haqinpro.app.ui.locale.installLocationLabel

/** Produces an independent installable copy with a new identity. */
@Composable
fun CloneScreen(
    onBack: () -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()
    val context = LocalContext.current
    val report = state.report
    var packageName by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var versionCode by remember { mutableStateOf("") }
    var versionName by remember { mutableStateOf("") }
    var installLocation by remember { mutableStateOf(CloneSpec.InstallLocation.AUTO) }
    var icon by remember { mutableStateOf<ByteArray?>(null) }
    var iconProblem by remember { mutableStateOf<String?>(null) }
    val imageError = stringResource(R.string.clone_image_error)
    val imageInvalid = stringResource(R.string.clone_image_invalid)

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        iconProblem = null
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null) {
            iconProblem = imageError
        } else if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) == null) {
            iconProblem = imageInvalid
        } else {
            icon = bytes
        }
    }

    val spec = CloneSpec(
        packageName = packageName.trim(),
        appLabel = label.trim().ifBlank { null },
        versionCode = versionCode.trim().toLongOrNull(),
        versionName = versionName.trim().ifBlank { null },
        installLocation = installLocation,
        iconPng = icon,
    )
    val issues = if (packageName.isBlank()) emptyList() else spec.issues(report?.packageName ?: "")

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.clone_title),
                subtitle = stringResource(R.string.clone_subtitle),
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
                Spacer(Modifier.height(Space.xs))
                HaqinSecondaryButton(
                    text = stringResource(R.string.clone_read_identity),
                    onClick = { viewModel.inspect() },
                    enabled = state.file != null && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                BusyStrip(state.busy, state.status)
                Spacer(Modifier.height(Space.sm))
                FailureCard(state.error, state.errorDetail, onDismiss = { viewModel.clearError() })
                OutputCard(state.output, state.message)
            }
        }
        if (report != null) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.clone_current_identity))
                    HaqinCard {
                        Text(report.packageName, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${report.versionName} (${report.versionCode}) · ${report.applicationClass ?: stringResource(R.string.clone_no_application)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.clone_new_identity))
                HaqinCard {
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        label = { Text(stringResource(R.string.clone_field_package)) },
                        placeholder = { Text("com.owner.appcopy") },
                        singleLine = true,
                        isError = issues.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(stringResource(R.string.clone_field_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        OutlinedTextField(
                            value = versionCode,
                            onValueChange = { versionCode = it.filter(Char::isDigit) },
                            label = { Text("versionCode") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = versionName,
                            onValueChange = { versionName = it },
                            label = { Text("versionName") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Space.sm))
                    Text(stringResource(R.string.clone_field_location), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        CloneSpec.InstallLocation.entries.forEach { location ->
                            HaqinChip(
                                text = installLocationLabel(location),
                                selected = installLocation == location,
                                onClick = { installLocation = location },
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        HaqinSecondaryButton(
                            text = if (icon == null) stringResource(R.string.clone_choose_icon) else stringResource(R.string.clone_change_icon),
                            onClick = { iconPicker.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        )
                        if (icon != null) {
                            HaqinSecondaryButton(
                                text = stringResource(R.string.clone_remove_icon, icon!!.size / 1024),
                                onClick = { icon = null },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    iconProblem?.let {
                        Spacer(Modifier.height(Space.xs))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (issues.isNotEmpty()) {
                    Spacer(Modifier.height(Space.xs))
                    NotesCard(stringResource(R.string.clone_problems), issues)
                }
                Spacer(Modifier.height(Space.sm))
                HaqinPrimaryButton(
                    text = stringResource(R.string.clone_create),
                    onClick = { viewModel.clone(spec) },
                    enabled = state.file != null && !state.busy && packageName.isNotBlank() &&
                        issues.isEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (state.cloneResult != null) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.clone_result))
                    NotesCard(stringResource(R.string.clone_what_changed), state.notes)
                }
            }
        }
    }
}
