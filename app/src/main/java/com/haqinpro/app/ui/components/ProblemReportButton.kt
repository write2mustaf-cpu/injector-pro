package com.haqinpro.app.ui.components

import com.haqinpro.app.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.haqinpro.app.report.ReportFactory
import com.haqinpro.app.ui.theme.Space

/**
 * Saves a sanitized problem report to a file the user picks. Nothing is transmitted: the
 * report only exists where the user puts it.
 */
@Composable
fun ProblemReportButton(
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.report_label),
    buildReport: () -> String,
) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val text = pending
        pending = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        message = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                ?: error(context.getString(R.string.report_open_failed))
            context.getString(R.string.report_saved)
        }.getOrElse {
            context.getString(R.string.report_save_failed, it.message ?: it.javaClass.simpleName)
        }
    }

    Column(modifier) {
        HaqinSecondaryButton(
            label,
            onClick = {
                pending = buildReport()
                createDocument.launch(ReportFactory.fileName())
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.xxs))
        Text(
            message ?: stringResource(R.string.report_file_note),
            style = MaterialTheme.typography.labelSmall,
            color = if (message != null) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
