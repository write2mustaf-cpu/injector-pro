package com.haqinpro.app.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.PageSpec
import com.haqinpro.app.ui.components.HaqinOutlineButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.HaqinIconButton
import com.haqinpro.app.ui.components.HaqinChip

@Composable
fun PageTab(
    spec: InjectionSpec,
    update: ((InjectionSpec) -> InjectionSpec) -> Unit,
) {
    val page = spec.page
    var addOpen by remember { mutableStateOf(false) }


    fun write(transform: (PageSpec) -> PageSpec) {
        update { current -> current.copy(page = transform(current.page)) }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("حقن صفحة كاملة", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Activity حقيقية تُسجّل في manifest التطبيق الهدف وتُفتح عند التشغيل.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = page.enabled,
                onCheckedChange = { value -> write { it.copy(enabled = value) } },
                modifier = Modifier.testTag("page_switch"),
            )
        }

        if (!page.enabled) {
            Text(
                "الصفحة معطّلة. فعّلها لإضافة شاشة ترحيب/تحديث كاملة بدل الدايلوك.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        OutlinedTextField(
            value = page.title,
            onValueChange = { value -> write { it.copy(title = value) } },
            label = { Text("عنوان الصفحة") },
            singleLine = true,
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
        OutlinedTextField(
            value = page.imageBase64,
            onValueChange = { value -> write { it.copy(imageBase64 = value) } },
            label = { Text("صورة (Base64، اختياري)") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            OutlinedTextField(
                value = page.backgroundColor,
                onValueChange = { value -> write { it.copy(backgroundColor = value) } },
                label = { Text("الخلفية") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = page.accentColor,
                onValueChange = { value -> write { it.copy(accentColor = value) } },
                label = { Text("اللون") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("فتح الصفحة تلقائياً عند التشغيل", modifier = Modifier.weight(1f))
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
                androidx.compose.material3.DropdownMenu(
                    expanded = addOpen,
                    onDismissRequest = { addOpen = false },
                ) {
                    ButtonPreset.entries.forEach { preset ->
                        androidx.compose.material3.DropdownMenuItem(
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
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.Delete,
                        contentDescription = "حذف الزر",
                    )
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
            )
        }

        Spacer(Modifier.height(Space.sm))
        Text("قوالب صفحات جاهزة", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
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
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            PageTemplateChip("إعلان") {
                write {
                    it.copy(
                        title = "عرض خاص",
                        message = "خصم 30% على الاشتراك السنوي لفترة محدودة.",
                    )
                }
            }
            PageTemplateChip("دعم") {
                write {
                    it.copy(
                        title = "نحتاج مساعدتك",
                        message = "قيّم التطبيق أو راسلنا لتحسين التجربة.",
                    )
                }
            }
        }
    }
}

@Composable
private fun PageTemplateChip(text: String, onClick: () -> Unit) {
    HaqinChip(text = text, selected = false, onClick = onClick)
}

/** Default page used by the template chips. */
fun defaultPage(): PageSpec = PageSpec(
    enabled = true,
    title = "مرحباً بك",
    message = "",
    buttons = listOf(DialogButtonSpec("متابعة", style = ButtonStyle.PRIMARY)),
)
