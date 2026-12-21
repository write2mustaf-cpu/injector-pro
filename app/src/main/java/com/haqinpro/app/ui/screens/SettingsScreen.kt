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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.ThemeMode
import com.haqinpro.app.ui.SettingsViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.HaqinSegmentedRow
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.SectionTitle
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
    "theme" to listOf("المظهر", "الوضع", "داكن", "فاتح", "theme", "dark", "light"),
    "language" to listOf("اللغة", "عربي", "إنجليزي", "language", "english", "arabic"),
    "signing" to listOf("التوقيع", "المفتاح", "مفاتيح", "sign", "key", "jks", "p12", "v1", "v2", "v3"),
    "engine" to listOf("المحرك", "متقدم", "اختبار سريع", "محاذاة", "crc", "silent", "engine"),
    "backup" to listOf("النسخ", "الاحتياطي", "تصدير", "استيراد", "backup", "export", "import"),
    "privacy" to listOf("الخصوصية", "بيانات", "إنترنت", "privacy", "data"),
)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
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
        GlassTopBar(title = "الإعدادات", collapsed = true, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ابحث في الإعدادات…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search"),
            )
            if (visible.isEmpty()) {
                Spacer(Modifier.height(Space.md))
                DisabledNote("لا إعداد يطابق «$query». جرّب كلمة أقصر مثل «توقيع» أو «مظهر».")
            }

            if (shown("theme")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle("المظهر")
                Spacer(Modifier.height(Space.xs))
                HaqinSegmentedRow(
                    options = listOf(
                        ThemeMode.LIGHT to "فاتح",
                        ThemeMode.DARK to "داكن",
                        ThemeMode.SYSTEM to "النظام",
                    ),
                    selected = settings?.theme,
                    onSelect = { viewModel.setTheme(it) },
                )
            }

            if (shown("language")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle("اللغة")
                Spacer(Modifier.height(Space.xs))
                HaqinSegmentedRow(
                    options = listOf("ar" to "العربية", "en" to "English"),
                    selected = settings?.language,
                    onSelect = { viewModel.setLanguage(it) },
                )
                if (settings?.language == "en") {
                    Spacer(Modifier.height(Space.xs))
                    DisabledNote(
                        "الشاشات معرّبة بالكامل اليوم؛ اختيار الإنجليزية يغيّر تنسيق الأرقام والتواريخ " +
                            "فقط حتى تُترجم النصوص. لن تظهر نصوص إنجليزية ناقصة.",
                    )
                }
            }

            if (shown("signing")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle("مفاتيح التوقيع")
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        settings?.defaultKeyAlias?.let { "المفتاح الحالي: $it" }
                            ?: "المفتاح الافتراضي (يُنشأ تلقائياً)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        settings?.defaultKeyPath
                            ?: "لا يوجد ملف مخصص — يُستخدم مفتاح التطبيق الداخلي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        HaqinSecondaryButton("إنشاء مفتاح", { showCreateKey = true }, Modifier.weight(1f))
                        HaqinSecondaryButton(
                            "استيراد JKS/P12",
                            { keyPicker.launch(arrayOf("*/*")) },
                            Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Space.xs))
                    HaqinSecondaryButton(
                        "العودة للمفتاح الافتراضي",
                        { viewModel.ensureDefaultKey() },
                        Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(Space.xs))
                Text("مخططات التوقيع", style = MaterialTheme.typography.labelLarge)
                HaqinCard {
                    val v1 = settings?.signV1 == true
                    val v2 = settings?.signV2 != false
                    val v3 = settings?.signV3 != false
                    ToggleRow(
                        "v1 (JAR)",
                        "لأندرويد 6 وأقدم؛ لا يُستخدم فعلياً عند minSdk 24 وما فوق.",
                        v1,
                    ) { value -> viewModel.setSignSchemes(value, v2, v3) }
                    ToggleRow(
                        "v2 (APK Signature Scheme)",
                        "الأساس على أندرويد 7+؛ يبقى مفعّلاً كحد أدنى ولا يمكن إيقافه.",
                        v2,
                    ) { value -> viewModel.setSignSchemes(v1, value, v3) }
                    ToggleRow(
                        "v3 (تدوير المفاتيح)",
                        "يسمح بتغيير المفتاح مستقبلاً بلا فقدان التحديثات.",
                        v3,
                    ) { value -> viewModel.setSignSchemes(v1, v2, value) }
                    if (!v2 || (settings?.signV2 == false)) {
                        DisabledNote(
                            "أوقفت v2 ثم أُعيد تشغيله تلقائياً: الحزمة بلا v2 لا تُثبَّت على أندرويد 7+.",
                        )
                    }
                }
            }

            if (shown("engine")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle("المحرك المتقدم")
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    ToggleRow(
                        "اختبار سريع",
                        "يتخطى فحص CRC الكامل لتسريع التحقق.",
                        settings?.quickTest == true,
                    ) { viewModel.setQuickTest(it) }
                    ToggleRow(
                        "الاحتفاظ بمجلد العمل",
                        "يبقي الملفات الوسيطة لتشخيص المشاكل.",
                        settings?.keepWorkspace == true,
                    ) { viewModel.setKeepWorkspace(it) }
                    ToggleRow(
                        "محاذاة 16KB للمكتبات",
                        "مطلوبة لأجهزة Android الحديثة ذات الصفحات 16KB.",
                        settings?.pageAlignment16k == true,
                    ) { viewModel.setAlign16k(it) }
                    ToggleRow(
                        "فحص CRC عند التحقق",
                        "يفحص سلامة كل مدخل قبل التسليم.",
                        settings?.verifyCrc == true,
                    ) { viewModel.setVerifyCrc(it) }
                    ToggleRow(
                        "تثبيت صامت",
                        "يثبّت الناتج بلا نافذة تأكيد عبر Shizuku أو الجذر، ويعود للتثبيت العادي إن تعذّر.",
                        settings?.silentInstall == true,
                    ) { viewModel.setSilentInstall(it) }
                    if (settings?.silentInstall == true) {
                        val status by viewModel.silentStatus.collectAsStateSafe()
                        LaunchedEffect(Unit) { viewModel.refreshSilentStatus() }
                        Text(
                            status.ifBlank { "جارٍ الفحص…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Space.xs))
                        HaqinSecondaryButton(
                            "طلب إذن Shizuku",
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
                SectionTitle("النسخ الاحتياطي للإعدادات")
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        "ملف JSON يحوي اختياراتك (المظهر، اللغة، التوقيع، المحرك) دون مفاتيح خاصة أو " +
                            "معرّفات — يمكن نقله بين أجهزتك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                    FlowChipRow {
                        StyleChip("تصدير JSON", selected = false) {
                            viewModel.exportBackup { ready ->
                                pendingExport = ready
                                exportLauncher.launch("haqin-settings.json")
                            }
                        }
                        StyleChip("استيراد JSON", selected = false) {
                            importLauncher.launch("application/json")
                        }
                    }
                    DisabledNote(
                        "الاستيراد جزئي: يُغيّر الحقول الموجودة في الملف فقط، ولا يمسّ مسار المفتاح " +
                            "ولا موافقة الاستخدام.",
                    )
                }
            }

            if (shown("privacy")) {
                Spacer(Modifier.height(Space.lg))
                SectionTitle("الخصوصية")
                Spacer(Modifier.height(Space.xs))
                HaqinCard {
                    Text(
                        "لا يتصل التطبيق بالإنترنت، ولا يجمع تحليلات أو معرّفات. جميع الملفات تبقى داخل " +
                            "مساحة التطبيق وتُحذف عند حذف المشروع.",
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
                            currentMessage,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        HaqinTextButton(onClick = { viewModel.consumeMessage() }) { Text("إخفاء") }
                    }
                }
            }
            Spacer(Modifier.height(Space.xxl))
        }
    }

    if (showCreateKey) {
        AlertDialog(
            onDismissRequest = { showCreateKey = false },
            title = { Text("إنشاء مفتاح توقيع") },
            text = {
                Column {
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text("اسم المفتاح (alias)") },
                        singleLine = true,
                    )
                    Spacer(Modifier.height(Space.xs))
                    PasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = "كلمة المرور (6 أحرف على الأقل)",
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
                }) { Text("إنشاء") }
            },
            dismissButton = {
                HaqinTextButton(onClick = { showCreateKey = false }) { Text("إلغاء") }
            },
        )
    }

    val pendingUri = pendingKeyUri
    if (pendingUri != null) {
        AlertDialog(
            onDismissRequest = { pendingKeyUri = null },
            title = { Text("كلمة مرور المفتاح") },
            text = {
                Column {
                    Text(
                        "يُقرأ المفتاح بكلمة المرور الخاصة به؛ لا تُخزَّن ولا تُرسَل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.xs))
                    PasswordField(
                        value = keyPassword,
                        onValueChange = { keyPassword = it },
                        label = "كلمة مرور keystore",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    OutlinedTextField(
                        value = keyAlias,
                        onValueChange = { keyAlias = it },
                        label = { Text("alias (اتركه فارغاً لاختيار الأول)") },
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
                }) { Text("استيراد") }
            },
            dismissButton = {
                HaqinTextButton(onClick = { pendingKeyUri = null }) { Text("إلغاء") }
            },
        )
    }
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
                    contentDescription = if (revealed) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                )
            }
        },
    )
}
