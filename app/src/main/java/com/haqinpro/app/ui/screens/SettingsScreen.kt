package com.haqinpro.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.ThemeMode
import com.haqinpro.app.ui.SettingsViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.R
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.HaqinChoiceGrid
import com.haqinpro.app.ui.components.HaqinSegmentedRow
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.locale.AppLanguage
import com.haqinpro.app.ui.studio.DisabledNote
import com.haqinpro.app.ui.studio.FlowChipRow
import com.haqinpro.app.ui.studio.StyleChip
import com.haqinpro.app.ui.theme.Space
import kotlinx.coroutines.launch

/**
 * Filters setting blocks by a free-text query. Matching covers the block id plus Arabic and
 * English keywords, so "توقيع" and "sign" both find the signing card; a blank query keeps all.
 */
fun matchingSettingsBlocks(query: String, catalogue: List<Pair<String, List<String>>>): List<String> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return catalogue.map { it.first }
    return catalogue.filter { (_, keywords) -> keywords.any { it.lowercase().contains(needle) } }
        .map { it.first }
}

private val SETTINGS_CATALOGUE = listOf(
    "theme" to listOf(
        "المظهر", "الوضع", "داكن", "فاتح", "theme", "appearance", "dark", "light",
        "тема", "оформление", "тёмная", "светлая", "tema", "görünüm", "koyu", "açık",
    ),
    "language" to listOf(
        "اللغة", "عربي", "إنجليزي", "language", "english", "arabic", "russian", "turkish",
        "язык", "русский", "dil", "türkçe",
    ),
    "signing" to listOf(
        "التوقيع", "المفتاح", "مفاتيح", "sign", "key", "jks", "p12", "v1", "v2", "v3",
        "подпись", "ключ", "imza", "anahtar",
    ),
    "engine" to listOf(
        "المحرك", "متقدم", "اختبار سريع", "محاذاة", "crc", "silent", "engine",
        "движок", "проверка", "motor", "hızlı",
    ),
    "backup" to listOf(
        "النسخ", "الاحتياطي", "تصدير", "استيراد", "backup", "export", "import",
        "резервная", "экспорт", "импорт", "yedek", "dışa", "içe",
    ),
    "security" to listOf(
        "الأمان", "الحماية", "سلامة", "security", "integrity", "tamper",
        "безопасность", "защита", "güvenlik", "koruma",
    ),
    "privacy" to listOf(
        "الخصوصية", "بيانات", "إنترنت", "privacy", "data",
        "приватность", "данные", "gizlilik", "veri",
    ),
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenSecurity: () -> Unit = {},
) {
    val settings by viewModel.state.collectAsStateSafe()
    val message by viewModel.message.collectAsStateSafe()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var showCreateKey by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pendingKeyUri by remember { mutableStateOf<Uri?>(null) }
    var keyPassword by remember { mutableStateOf("") }
    var keyAlias by remember { mutableStateOf("") }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingKeyUri = uri
            keyPassword = ""
            keyAlias = ""
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = pendingExport
        if (uri != null && text != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                }
            }
        }
        pendingExport = null
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                viewModel.importBackup(raw ?: "")
            }
        }
    }

    val visible = matchingSettingsBlocks(query, SETTINGS_CATALOGUE).toSet()
    fun shown(id: String): Boolean = id in visible

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title = stringResource(R.string.settings_title), collapsed = true, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search"),
            )
            if (visible.isEmpty()) {
                Spacer(Modifier.height(Space.md))
                DisabledNote(stringResource(R.string.settings_no_match, query))
            }

            if (shown("security")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.security_title))
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        stringResource(R.string.security_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.xs))
                    HaqinTextButton(onClick = onOpenSecurity) {
                        Text(stringResource(R.string.security_open), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (shown("theme")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.settings_theme))
                Spacer(Modifier.height(Space.xs))
                HaqinSegmentedRow(
                    options = listOf(
                        ThemeMode.LIGHT to stringResource(R.string.theme_light),
                        ThemeMode.DARK to stringResource(R.string.theme_dark),
                        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                    ),
                    selected = settings?.theme,
                    onSelect = { viewModel.setTheme(it) },
                )
            }

            if (shown("language")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.settings_language))
                Spacer(Modifier.height(Space.xs))
                HaqinChoiceGrid(
                    options = AppLanguage.entries.map { it.tag to stringResource(it.labelRes) },
                    selected = settings?.language,
                    onSelect = { viewModel.setLanguage(it) },
                )
                Spacer(Modifier.height(Space.xs))
                DisabledNote(stringResource(R.string.settings_language_applies))
            }

            if (shown("signing")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.settings_signing_keys))
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        settings?.defaultKeyAlias?.let {
                            stringResource(R.string.settings_current_key, it)
                        } ?: stringResource(R.string.settings_default_key),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        settings?.defaultKeyPath
                            ?: stringResource(R.string.settings_no_custom_key),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                    HaqinSecondaryButton(
                        stringResource(R.string.settings_create_key),
                        { showCreateKey = true },
                        Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    HaqinSecondaryButton(
                        stringResource(R.string.settings_import_key),
                        { keyPicker.launch(arrayOf("*/*")) },
                        Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    HaqinSecondaryButton(
                        stringResource(R.string.settings_reset_key),
                        { viewModel.ensureDefaultKey() },
                        Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(Space.xs))
                Text(stringResource(R.string.settings_sign_schemes), style = MaterialTheme.typography.labelLarge)
                HaqinCard {
                    val v1 = settings?.signV1 == true
                    val v2 = settings?.signV2 != false
                    val v3 = settings?.signV3 != false
                    ToggleRow(
                        "v1 (JAR)",
                        stringResource(R.string.sign_v1_note),
                        v1,
                    ) { value -> viewModel.setSignSchemes(value, v2, v3) }
                    ToggleRow(
                        "v2 (APK Signature Scheme)",
                        stringResource(R.string.sign_v2_note),
                        v2,
                    ) { value -> viewModel.setSignSchemes(v1, value, v3) }
                    ToggleRow(
                        stringResource(R.string.sign_v3_label),
                        stringResource(R.string.sign_v3_note),
                        v3,
                    ) { value -> viewModel.setSignSchemes(v1, v2, value) }
                    if (!v2 || (settings?.signV2 == false)) {
                        DisabledNote(stringResource(R.string.sign_v2_forced))
                    }
                }
            }

            if (shown("engine")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.settings_engine))
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    ToggleRow(
                        stringResource(R.string.settings_quick_test),
                        stringResource(R.string.settings_quick_test_note),
                        settings?.quickTest == true,
                    ) { viewModel.setQuickTest(it) }
                    ToggleRow(
                        stringResource(R.string.settings_keep_workspace),
                        stringResource(R.string.settings_keep_workspace_note),
                        settings?.keepWorkspace == true,
                    ) { viewModel.setKeepWorkspace(it) }
                    ToggleRow(
                        stringResource(R.string.settings_align16),
                        stringResource(R.string.settings_align16_note),
                        settings?.pageAlignment16k == true,
                    ) { viewModel.setAlign16k(it) }
                    ToggleRow(
                        stringResource(R.string.settings_verify_crc),
                        stringResource(R.string.settings_verify_crc_note),
                        settings?.verifyCrc == true,
                    ) { viewModel.setVerifyCrc(it) }
                    ToggleRow(
                        stringResource(R.string.settings_silent_install),
                        stringResource(R.string.settings_silent_install_note),
                        settings?.silentInstall == true,
                    ) { viewModel.setSilentInstall(it) }
                    if (settings?.silentInstall == true) {
                        val status by viewModel.silentStatus.collectAsStateSafe()
                        LaunchedEffect(Unit) { viewModel.refreshSilentStatus() }
                        Text(
                            silentStatusText(status),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Space.xs))
                        HaqinSecondaryButton(
                            stringResource(R.string.settings_request_shizuku),
                            {
                                viewModel.requestShizukuPermission()
                                viewModel.refreshSilentStatus()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (shown("backup")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.settings_backup))
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        stringResource(R.string.settings_backup_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                    FlowChipRow {
                        StyleChip(stringResource(R.string.settings_export_json), selected = false) {
                            viewModel.exportBackup { ready ->
                                pendingExport = ready
                                exportLauncher.launch("haqin-settings.json")
                            }
                        }
                        StyleChip(stringResource(R.string.settings_import_json), selected = false) {
                            importLauncher.launch("application/json")
                        }
                    }
                    DisabledNote(stringResource(R.string.settings_import_note))
                }
            }

            if (shown("privacy")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle(stringResource(R.string.settings_privacy))
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        stringResource(R.string.settings_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val currentMessage = message
            if (currentMessage != null) {
                Spacer(Modifier.height(Space.md))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(Space.sm),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (currentMessage == "need_scheme") stringResource(R.string.settings_need_scheme)
                            else currentMessage,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        HaqinTextButton(onClick = { viewModel.consumeMessage() }) {
                            Text(stringResource(R.string.action_hide))
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.xxl))
        }
    }

    if (showCreateKey) {
        AlertDialog(
            onDismissRequest = { showCreateKey = false },
            title = { Text(stringResource(R.string.settings_create_key)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text(stringResource(R.string.settings_key_alias)) },
                        singleLine = true,
                    )
                    Spacer(Modifier.height(Space.xs))
                    PasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = stringResource(R.string.settings_key_password_rule),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                HaqinTextButton(onClick = {
                    viewModel.createKey(alias, password)
                    alias = ""
                    password = ""
                    showCreateKey = false
                }) { Text(stringResource(R.string.settings_create)) }
            },
            dismissButton = {
                HaqinTextButton(onClick = { showCreateKey = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    val pendingUri = pendingKeyUri
    if (pendingUri != null) {
        AlertDialog(
            onDismissRequest = { pendingKeyUri = null },
            title = { Text(stringResource(R.string.settings_key_password)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.settings_key_password_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.xs))
                    PasswordField(
                        value = keyPassword,
                        onValueChange = { keyPassword = it },
                        label = stringResource(R.string.settings_keystore_password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    OutlinedTextField(
                        value = keyAlias,
                        onValueChange = { keyAlias = it },
                        label = { Text(stringResource(R.string.settings_alias_optional)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                HaqinTextButton(onClick = {
                    if (keyPassword.isNotBlank()) {
                        viewModel.importKey(pendingUri, keyPassword, keyAlias.ifBlank { null })
                        pendingKeyUri = null
                        keyPassword = ""
                        keyAlias = ""
                    }
                }) { Text(stringResource(R.string.settings_import)) }
            },
            dismissButton = {
                HaqinTextButton(onClick = { pendingKeyUri = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/** Maps the installer status code to the current language. */
@Composable
private fun silentStatusText(code: String): String = when (code) {
    "shizuku_ready" -> stringResource(R.string.settings_silent_ready_shizuku)
    "shizuku_permission" -> stringResource(R.string.settings_silent_permission)
    "root_ready" -> stringResource(R.string.settings_silent_ready_root)
    "shizuku_missing" -> stringResource(R.string.settings_silent_missing)
    "unavailable" -> stringResource(R.string.settings_silent_unavailable)
    else -> stringResource(R.string.settings_silent_checking)
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Signing-key passwords are masked by default; revealing them is an explicit, visible choice. */
@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    var revealed by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        visualTransformation = if (revealed) VisualTransformation.None
        else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { revealed = !revealed }) {
                Icon(
                    imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (revealed) stringResource(R.string.settings_hide_password)
                    else stringResource(R.string.settings_show_password),
                )
            }
        },
    )
}
