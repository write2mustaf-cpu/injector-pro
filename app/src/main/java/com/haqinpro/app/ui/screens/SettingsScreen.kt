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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.ThemeMode
import com.haqinpro.app.ui.SettingsViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.HaqinSegmentedRow
import androidx.compose.runtime.LaunchedEffect

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.state.collectAsStateSafe()
    val message by viewModel.message.collectAsStateSafe()
    var showCreateKey by remember { mutableStateOf(false) }
    var alias by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importKey(uri, "haqinpro", null)
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title = "الإعدادات", collapsed = true, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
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

            Spacer(Modifier.height(Space.lg))
            SectionTitle("اللغة")
            Spacer(Modifier.height(Space.xs))
            HaqinSegmentedRow(
                options = listOf("ar" to "العربية", "en" to "English"),
                selected = settings?.language,
                onSelect = { viewModel.setLanguage(it) },
            )

            Spacer(Modifier.height(Space.lg))
            SectionTitle("مفاتيح التوقيع")
            Spacer(Modifier.height(Space.xs))
            HaqinCard {
                Text(
                    settings?.defaultKeyAlias?.let { "المفتاح الحالي: $it" } ?: "المفتاح الافتراضي (يُنشأ تلقائياً)",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Space.xxs))
                Text(
                    settings?.defaultKeyPath ?: "لا يوجد ملف مخصص — يُستخدم مفتاح التطبيق الداخلي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    HaqinSecondaryButton("إنشاء مفتاح", { showCreateKey = true }, Modifier.weight(1f))
                    HaqinSecondaryButton(
                        "استيراد JKS/P12",
                        { importLauncher.launch(arrayOf("*/*")) },
                        Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.xs))
                HaqinSecondaryButton(
                    "العودة للمفتاح الافتراضي",
                    {
                        viewModel.ensureDefaultKey()
                    },
                    Modifier.fillMaxWidth(),
                )
            }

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
                    "يثبّت الناتج بلا نافذة تأكيد عبر Shizuku أو الجذر. يعود للتثبيت العادي تلقائياً إن تعذّر.",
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

            Spacer(Modifier.height(Space.lg))
            SectionTitle("الخصوصية")
            Spacer(Modifier.height(Space.xs))
            HaqinCard {
                Text(
                    "لا يتصل التطبيق بالإنترنت، ولا يجمع تحليلات أو معرّفات. جميع الملفات تبقى داخل مساحة التطبيق وتُحذف عند حذف المشروع.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (message != null) {
                Spacer(Modifier.height(Space.md))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(Space.sm),
                ) {
                    Text(message!!, style = MaterialTheme.typography.bodySmall)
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
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("كلمة المرور (6 أحرف على الأقل)") },
                        singleLine = true,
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
