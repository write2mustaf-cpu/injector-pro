package com.haqinpro.app.ui.screens

import com.haqinpro.app.R
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.haqinpro.app.install.InstallResultReceiver
import com.haqinpro.app.ui.ResultViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.DividerSoft
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.Sharing
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.formatBytes
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.theme.haqinPalette
import com.haqinpro.engine.install.InstallResult
import com.haqinpro.engine.install.InstallResultBus
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.haqinpro.app.ui.errors.ErrorText

@Composable
fun ResultScreen(
    projectId: String,
    viewModel: ResultViewModel,
    onBack: () -> Unit,
    onOpenProjects: () -> Unit,
) {
    val state by viewModel.state.collectAsStateSafe()
    val context = LocalContext.current
    // Hoisted so the install handlers, which are plain lambdas, can reuse them.
    val installedText = stringResource(R.string.result_installed)
    val installingText = stringResource(R.string.result_installing)
    val installedSilentlyText = stringResource(R.string.result_installed_silently)
    val sharePackageText = stringResource(R.string.result_share_package)
    val uninstallNoteText = stringResource(R.string.result_uninstall_install_note)
    val uninstallFailedText = stringResource(R.string.result_uninstall_failed)
    val restoringText = stringResource(R.string.result_restoring)
    val palette = haqinPalette()
    val scope = rememberCoroutineScope()
    var installMessage by remember { mutableStateOf<String?>(null) }
    var installError by remember { mutableStateOf<InstallResult?>(null) }
    var openUnavailable by remember { mutableStateOf(false) }
    var shareProblem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(projectId) { viewModel.load(projectId) }
    LaunchedEffect(Unit) {
        InstallResultBus.stream.collectLatest { result ->
            if (result.success) {
                installMessage = installedText
                installError = null
                viewModel.markInstalled(projectId)
            } else {
                installError = result
                installMessage = null
            }
        }
    }

    val project = state.project
    val output = state.output

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title = stringResource(R.string.result_title), subtitle = project?.name, collapsed = true, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(Space.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(palette.successContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Spacer(Modifier.height(Space.md))
                Text(stringResource(R.string.result_ready), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(Space.xxs))
                Text(
                    stringResource(R.string.result_ready_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (output != null) {
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        "${output.name} · ${formatBytes(output.length())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(Space.md))
            HaqinCard {
                InfoRow(stringResource(R.string.result_package_name), project?.packageName ?: "—")
                DividerSoft(Modifier.padding(vertical = Space.xs))
                InfoRow(stringResource(R.string.result_version), "${project?.versionName ?: "—"} (${project?.versionCode ?: 0})")
                DividerSoft(Modifier.padding(vertical = Space.xs))
                InfoRow(stringResource(R.string.result_signature), project?.signatureSha256?.take(16)?.plus("…") ?: stringResource(R.string.result_signature_default))
                DividerSoft(Modifier.padding(vertical = Space.xs))
                InfoRow(stringResource(R.string.result_path), output?.parent ?: "—")
                state.audit?.let { audit ->
                    DividerSoft(Modifier.padding(vertical = Space.xs))
                    InfoRow(
                        stringResource(R.string.result_audit),
                        if (audit.ok) {
                            stringResource(R.string.result_audit_ok) + " · ${audit.entries.size}"
                        } else {
                            stringResource(R.string.result_audit_bad)
                        },
                    )
                }
            }

            Spacer(Modifier.height(Space.lg))
            val install: () -> Unit = {
                val apk = output
                val target = project
                if (apk != null && target != null) {
                    installMessage = installingText
                    installError = null
                    scope.launch {
                        if (viewModel.silentInstallReady()) {
                            val silent = viewModel.installSilently(apk, target.packageName)
                            if (silent.success) {
                                installMessage = installedSilentlyText
                                installError = null
                                viewModel.markInstalled(projectId)
                            } else {
                                installMessage = null
                                installError = silent
                            }
                            return@launch
                        }
                        installMessage = null
                        val result = viewModel.facade.installer.startInstall(
                            apk,
                            target.packageName,
                            InstallResultReceiver::class.java,
                        )
                        if (!result.success) {
                            installError = result
                            if (result.needsUserAction) {
                                runCatching {
                                    context.startActivity(viewModel.facade.installer.unknownSourcesSettingsIntent())
                                }
                            }
                        }
                    }
                }
            }
            HaqinPrimaryButton(
                text = stringResource(R.string.result_install_now),
                onClick = install,
                enabled = output != null,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                HaqinSecondaryButton(
                    stringResource(R.string.result_share),
                    onClick = {
                        val apk = output ?: return@HaqinSecondaryButton
                        shareProblem = Sharing.message(
                            context,
                            Sharing.shareFile(
                                context,
                                apk,
                                "application/vnd.android.package-archive",
                                sharePackageText,
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                HaqinSecondaryButton(
                    stringResource(R.string.result_open_app),
                    onClick = {
                        val target = project ?: return@HaqinSecondaryButton
                        if (!viewModel.facade.installer.isInstalled(target.packageName)) {
                            installMessage = null
                            installError = null
                            openUnavailable = true
                            return@HaqinSecondaryButton
                        }
                        val intent = viewModel.facade.installer.launchIntent(target.packageName)
                        val launched = intent != null && runCatching { context.startActivity(intent) }.isSuccess
                        if (!launched) openUnavailable = true
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (installMessage != null) {
                Spacer(Modifier.height(Space.md))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.successContainer)
                        .padding(Space.sm),
                ) {
                    Text(installMessage!!, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (shareProblem != null) {
                Spacer(Modifier.height(Space.md))
                ErrorPanel(
                    title = stringResource(R.string.result_share_failed),
                    message = shareProblem!!,
                    solution = stringResource(R.string.result_share_failed_note),
                    code = "",
                    onRetry = { shareProblem = null },
                    retryLabel = stringResource(R.string.action_hide),
                )
            }
            if (openUnavailable) {
                Spacer(Modifier.height(Space.md))
                ErrorPanel(
                    title = stringResource(R.string.result_not_installed),
                    message = stringResource(R.string.result_not_installed_body),
                    solution = stringResource(R.string.result_install_first),
                    code = "",
                    onRetry = install,
                )
            }
            if (installError != null) {
                Spacer(Modifier.height(Space.md))
                val failure = installError!!
                val catalogEntry = failure.code?.let { com.haqinpro.core.error.ErrorCatalog.of(it) }
                ErrorPanel(
                    title = catalogEntry?.let { ErrorText.title(context, it) }
                        ?: stringResource(R.string.result_install_failed),
                    message = catalogEntry?.let { ErrorText.message(context, it) }
                        ?: (failure.detail ?: stringResource(R.string.result_no_reason)),
                    solution = catalogEntry?.let { ErrorText.solution(context, it) }
                        ?: stringResource(R.string.result_install_failed_hint),
                    code = failure.code?.code ?: "",
                    onRetry = install,
                )
                if (installError!!.code == com.haqinpro.core.error.ErrorCode.INSTALL_SIGNATURE_MISMATCH) {
                    Spacer(Modifier.height(Space.sm))
                    HaqinSecondaryButton(
                        stringResource(R.string.result_uninstall_install),
                        onClick = {
                            project?.let {
                                val opened = runCatching {
                                    context.startActivity(viewModel.facade.installer.uninstallIntent(it.packageName))
                                }.isSuccess
                                installError = null
                                installMessage = if (opened) {
                                    uninstallNoteText
                                } else {
                                    uninstallFailedText
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(Space.lg))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(Space.xs))
                Text(
                    stringResource(R.string.result_after_install),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.md))
            // Re-read the backup inside the handler: it can appear after a rebuild finishes.
            fun installOriginalBackup() {
                val target = project ?: return
                val backup = viewModel.facade.originalApk(target.id) ?: return
                val result = viewModel.facade.installer.startInstall(
                    backup,
                    target.packageName,
                    InstallResultReceiver::class.java,
                )
                if (result.success) {
                    installError = null
                    installMessage = restoringText
                } else {
                    installError = result
                }
            }
            val original = project?.let { viewModel.facade.originalApk(it.id) }
            HaqinSecondaryButton(
                text = if (original != null) stringResource(R.string.result_restore) else stringResource(R.string.result_no_backup),
                onClick = { installOriginalBackup() },
                enabled = original != null,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(Space.md))
            HaqinSecondaryButton(stringResource(R.string.result_all_projects), onOpenProjects, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(90.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
}
