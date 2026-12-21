package com.haqinpro.app.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.haqinpro.app.ui.components.HaqinIconButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.PageSpec
import com.haqinpro.core.validation.SpecField
import com.haqinpro.core.validation.SpecIssue

private val PAGE_SURFACES = listOf("#FBF6EC", "#FFFFFF", "#FDF1E7", "#1F1A15")
private val PAGE_ACCENTS = listOf("#D9733B", "#6B7F4E", "#B3402F", "#3B6EA5")

@Composable
fun PageTab(
    spec: InjectionSpec,
    update: ((InjectionSpec) -> InjectionSpec) -> Unit,
    issues: List<SpecIssue> = emptyList(),
    onEnable: (Boolean) -> Unit = {},
) {
    val page = spec.page
    var addOpen by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }

    fun write(transform: (PageSpec) -> PageSpec) {
        update { current -> current.copy(page = transform(current.page)) }
    }

    fun errorFor(field: SpecField): String? =
        issues.firstOrNull { it.field == field && it.blocking }?.let { "${it.messageAr} — ${it.hintAr}" }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "صفحة كاملة تُسجّل في manifest التطبيق الهدف وتُفتح عند التشغيل.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = page.enabled,
                onCheckedChange = { value ->
                    onEnable(value)
                    write { it.copy(enabled = value) }
                },
                modifier = Modifier.testTag("page_switch"),
            )
        }

        if (!page.enabled) {
            DisabledNote(
                "الصفحة معطّلة. فعّلها من المفتاح أعلى القسم لإضافة شاشة ترحيب/تحديث كاملة " +
                    "بدل الدايلوك. لا تُضاف أي Activity إلى التطبيق وهي معطّلة.",
            )
            return@Column
        }

        OutlinedTextField(
            value = page.title,
            onValueChange = { value -> write { it.copy(title = value) } },
            label = { Text("عنوان الصفحة") },
            singleLine = true,
            isError = errorFor(SpecField.PAGE_TEXT) != null,
            supportingText = { errorFor(SpecField.PAGE_TEXT)?.let { Text(it) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("page_title"),
        )
        OutlinedTextField(
            value = page.message,
            onValueChange = { value -> write { it.copy(message = value) } },
            label = { Text("نص الصفحة") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        ImageField(
            label = "صورة الصفحة",
            value = page.imageBase64,
            error = errorFor(SpecField.PAGE_IMAGE),
        ) { encoded -> write { it.copy(imageBase64 = encoded) } }
        ColorField(
            label = "خلفية الصفحة",
            value = page.backgroundColor,
            presets = PAGE_SURFACES,
        ) { hex -> write { it.copy(backgroundColor = hex) } }
        ColorField(
            label = "لون الصفحة الأساسي",
            value = page.accentColor,
            presets = PAGE_ACCENTS,
        ) { hex -> write { it.copy(accentColor = hex) } }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("فتح الصفحة تلقائياً عند التشغيل", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "إن أُوقف، تبقى الصفحة مضافة لكن لا تُفتح — استخدم حدث «فتح شاشة داخلية» للوصول إليها.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = page.openOnLaunch,
                onCheckedChange = { value -> write { it.copy(openOnLaunch = value) } },
            )
        }

        Spacer(Modifier.height(Space.xs))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "أزرار الصفحة (${page.buttons.size})",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.foundation.layout.Box {
                HaqinTextButton(
                    onClick = { addOpen = true },
                    modifier = Modifier.testTag("page_add_button"),
                ) {
                    Text("+ إضافة زر")
                }
                DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                    ButtonPreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text(preset.label) },
                            onClick = {
                                addOpen = false
                                write { it.copy(buttons = it.buttons + preset.create()) }
                            },
                        )
                    }
                }
            }
        }
        val buttonError = errorFor(SpecField.PAGE_BUTTONS)
        if (buttonError != null) {
            Text(buttonError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        page.buttons.forEachIndexed { index, button ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                OutlinedTextField(
                    value = button.label,
                    onValueChange = { value ->
                        write { current ->
                            val list = current.buttons.toMutableList()
                            list[index] = button.copy(label = value)
                            current.copy(buttons = list)
                        }
                    },
                    label = { Text("نص الزر ${index + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                StyleChip("أساسي", button.style == ButtonStyle.PRIMARY) {
                    write { current ->
                        val list = current.buttons.toMutableList()
                        list[index] = button.copy(style = ButtonStyle.PRIMARY)
                        current.copy(buttons = list)
                    }
                }
                HaqinIconButton(onClick = {
                    write { current ->
                        current.copy(buttons = current.buttons.filterIndexed { i, _ -> i != index })
                    }
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "حذف الزر")
                }
            }
            EventChainEditor(
                title = "أحداث الزر ${index + 1}",
                events = button.chain(),
                onChange = { events ->
                    write { current ->
                        val list = current.buttons.toMutableList()
                        list[index] = button.copy(events = events)
                        current.copy(buttons = list)
                    }
                },
                dialogCount = spec.dialogChain().size,
                scope = EventScope.PAGE,
            )
        }

        Spacer(Modifier.height(Space.xs))
        AdvancedBlock(expanded = advanced, onToggle = { advanced = !advanced }) {
            Text("قوالب صفحات جاهزة", style = MaterialTheme.typography.titleSmall)
            FlowChipRow {
                PageTemplateChip("ترحيب") {
                    write { it.copy(title = "مرحباً بك 👋", message = "نتمنى لك تجربة ممتعة. اضغط متابعة للبدء.") }
                }
                PageTemplateChip("تحديث") {
                    write {
                        it.copy(
                            title = "تحديث جديد",
                            message = "أضفنا تحسينات مهمة وإصلاحات للأخطاء. حدّث الآن للاستفادة منها.",
                        )
                    }
                }
                PageTemplateChip("إعلان") {
                    write { it.copy(title = "عرض خاص", message = "خصم 30% على الاشتراك السنوي لفترة محدودة.") }
                }
                PageTemplateChip("دعم") {
                    write { it.copy(title = "نحتاج مساعدتك", message = "قيّم التطبيق أو راسلنا لتحسين التجربة.") }
                }
            }
            OutlinedTextField(
                value = page.textColor,
                onValueChange = { value -> write { it.copy(textColor = normalizeHex(value)) } },
                label = { Text("لون النص (#RRGGBB)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PageTemplateChip(text: String, onClick: () -> Unit) {
    StyleChip(text = text, selected = false, onClick = onClick)
}

/** Default page used by the template chips. */
fun defaultPage(): PageSpec = PageSpec(
    enabled = true,
    title = "مرحباً بك",
    message = "",
    buttons = listOf(DialogButtonSpec("متابعة", style = ButtonStyle.PRIMARY)),
)
