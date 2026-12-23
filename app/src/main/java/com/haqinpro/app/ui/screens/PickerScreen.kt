package com.haqinpro.app.ui.screens

import com.haqinpro.app.R
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.haqinpro.app.data.AppCatalog
import com.haqinpro.app.ui.components.EmptyState
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SearchField
import com.haqinpro.app.ui.components.Skeleton
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.PickerViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.errors.ErrorText

@Composable
fun PickerScreen(
    viewModel: PickerViewModel,
    onBack: () -> Unit,
    onReady: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateSafe()
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current

    LaunchedEffect(Unit) { if (state.apps.isEmpty()) viewModel.load() }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.createFromUri(uri, onReady)
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(R.string.picker_title),
            subtitle = stringResource(R.string.picker_subtitle),
            collapsed = true,
            onBack = onBack,
        )
        TabRow(
            selectedTabIndex = tab,
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            divider = {},
        ) {
            listOf(
                stringResource(R.string.picker_tab_installed),
                stringResource(R.string.picker_tab_file),
            ).forEachIndexed { index, label ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(label, style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
        Spacer(Modifier.height(Space.sm))
        if (tab == 0) {
            Box(Modifier.padding(horizontal = Space.screen)) {
                SearchField(query, { query = it }, stringResource(R.string.picker_search_hint))
            }
            Spacer(Modifier.height(Space.sm))
            when {
                state.loading -> Column(Modifier.padding(Space.screen)) {
                    repeat(6) {
                        Skeleton(Modifier.padding(vertical = 6.dp), height = 56)
                    }
                }
                state.error != null -> Box(Modifier.padding(Space.screen)) {
                    ErrorPanel(
                        title = ErrorText.title(context, state.error!!),
                        message = ErrorText.message(context, state.error!!),
                        solution = ErrorText.solution(context, state.error!!),
                    code = state.error!!.code,
                        onRetry = { viewModel.clearError(); viewModel.load() },
                    )
                }
                else -> {
                    val filtered = state.apps.filter {
                        query.isBlank() ||
                            it.label.contains(query, true) ||
                            it.packageName.contains(query, true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyState(
                            Icons.Rounded.Android,
                            stringResource(R.string.picker_empty_title),
                            stringResource(R.string.picker_empty_body),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = 120.dp),
                        ) {
                            items(filtered, key = { it.packageName }) { app ->
                                Box(Modifier.padding(horizontal = Space.screen, vertical = 4.dp)) {
                                    AppRow(
                                        app = app,
                                        enabled = !state.busy,
                                        onClick = { viewModel.createFromInstalled(app, onReady) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(Space.screen),
            ) {
                HaqinCard {
                    Icon(
                        Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(Modifier.height(Space.sm))
                    Text(stringResource(R.string.picker_choose_file), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        stringResource(R.string.picker_file_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.md))
                    HaqinPrimaryButton(
                        text = stringResource(R.string.picker_open_manager),
                        onClick = {
                            fileLauncher.launch(
                                arrayOf(
                                    "application/vnd.android.package-archive",
                                    "application/octet-stream",
                                    "application/zip",
                                    "*/*",
                                )
                            )
                        },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(Space.md))
                HaqinSecondaryButton(
                    text = stringResource(R.string.picker_open_settings),
                    onClick = {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (state.busy) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(Space.sm),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(Space.xs))
                Text(state.status ?: stringResource(R.string.picker_preparing), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun AppRow(app: AppCatalog.InstalledApp, enabled: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val icon = remember(app.packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(app.packageName)
                .toBitmap(96, 96)
                .asImageBitmap()
        }.getOrNull()
    }
    HaqinCard(onClick = if (enabled) onClick else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(48.dp),
            ) {
                if (icon != null) {
                    Image(icon, contentDescription = null, modifier = Modifier.padding(8.dp))
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Android, contentDescription = null)
                    }
                }
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    app.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${app.packageName} · ${app.versionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
fun ErrorPanel(
    title: String,
    message: String,
    solution: String,
    code: String = "",
    onRetry: (() -> Unit)? = null,
    retryLabel: String? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(Space.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            if (code.isNotBlank()) {
                Text(
                    code,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                )
            }
        }
        Spacer(Modifier.height(Space.xxs))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            stringResource(R.string.picker_solution, solution),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
        )
        if (onRetry != null) {
            Spacer(Modifier.height(Space.sm))
            HaqinSecondaryButton(retryLabel ?: stringResource(R.string.action_retry), onRetry)
        }
    }
}
