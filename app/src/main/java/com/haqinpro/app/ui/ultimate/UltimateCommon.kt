package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.Sharing
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.screens.ErrorPanel
import com.haqinpro.core.error.ErrorInfo
import java.io.File
import com.haqinpro.app.ui.errors.ErrorText

/** File chooser plus the name of what is currently loaded. */
@Composable
fun ApkSourceCard(
    file: File?,
    busy: Boolean,
    onPick: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier,
    onUseLastOutput: (() -> Unit)? = null,
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPick(uri)
    }
    HaqinCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    file?.name ?: stringResource(R.string.ultimate_no_file),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (file != null) stringResource(R.string.ultimate_size_kb, file.length() / 1024) else stringResource(R.string.ultimate_choose_file),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Space.sm))
        val shareLabel = stringResource(R.string.ultimate_share_apk)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            HaqinPrimaryButton(
                text = stringResource(R.string.ultimate_pick_apk),
                onClick = { launcher.launch(arrayOf("*/*")) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
            if (onUseLastOutput != null) {
                HaqinTextButton(onClick = onUseLastOutput, enabled = !busy) {
                    Text(stringResource(R.string.ultimate_last_output))
                }
            }
        }
    }
}

@Composable
fun BusyStrip(busy: Boolean, status: String, modifier: Modifier = Modifier) {
    if (!busy) return
    Column(modifier.fillMaxWidth()) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(
            status.ifBlank { stringResource(R.string.ultimate_busy) },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = Space.xxs),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun FailureCard(
    error: ErrorInfo?,
    detail: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (error == null) return
    val context = LocalContext.current
    Column(modifier.fillMaxWidth()) {
        ErrorPanel(
            title = ErrorText.title(context, error),
            message = ErrorText.message(context, error),
            solution = ErrorText.solution(context, error),
            code = error.code,
        )
        if (!detail.isNullOrBlank()) {
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs),
            )
        }
        HaqinTextButton(onClick = onDismiss) { Text(stringResource(R.string.action_hide)) }
    }
}

@Composable
fun NotesCard(title: String, lines: List<String>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    HaqinCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(Space.xs))
        lines.forEach { line ->
            Text(
                "• $line",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 1.dp),
            )
        }
    }
}

/** Output file card: path, size, share and a confirmation of what was verified. */
@Composable
fun OutputCard(
    file: File?,
    message: String?,
    modifier: Modifier = Modifier,
) {
    if (file == null) return
    val context = LocalContext.current
    var shareProblem by remember(file) { mutableStateOf<String?>(null) }
    HaqinCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ultimate_output_ready), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.ultimate_output_line, file.name, file.length() / 1024),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(Space.xs))
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(Space.sm))
        val shareLabel = stringResource(R.string.ultimate_share_apk)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            HaqinPrimaryButton(
                text = stringResource(R.string.button_text_share),
                icon = Icons.Rounded.Share,
                onClick = {
                    shareProblem = Sharing.message(
                        context,
                        Sharing.shareFile(context, file, "application/vnd.android.package-archive", shareLabel),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            HaqinTextButton(onClick = {
                shareProblem = saveCopy(context, file)?.let {
                    context.getString(R.string.ultimate_save_failed, it)
                }
            }) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(Modifier.width(Space.xxs))
                Text(stringResource(R.string.ultimate_save_copy))
            }
        }
        shareProblem?.let {
            Spacer(Modifier.height(Space.xs))
            ErrorPanel(
                title = stringResource(R.string.ultimate_share_failed),
                message = it,
                solution = stringResource(R.string.ultimate_share_failed_note),
            )
        }
    }
}

private fun saveCopy(context: Context, file: File): String? = runCatching {
    val target = File(context.getExternalFilesDir(null) ?: context.filesDir, "outputs/${file.name}")
    target.parentFile?.mkdirs()
    file.copyTo(target, overwrite = true)
    null
}.getOrElse { it.message ?: context.getString(R.string.ultimate_unknown_error) }
