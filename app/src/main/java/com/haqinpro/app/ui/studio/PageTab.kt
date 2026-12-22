package com.haqinpro.app.ui.studio

import com.haqinpro.app.R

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
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val page = spec.page
    var addOpen by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }

    fun write(transform: (PageSpec) -> PageSpec) {
        update { current -> current.copy(page = transform(current.page)) }
    }

    fun errorFor(field: SpecField): String? =
        issues.firstOrNull { it.field == field && it.blocking }?.let { it.titleAndHint(context) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.page_intro),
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
                stringResource(R.string.page_off_note_1) + " " +
                    stringResource(R.string.page_off_note_2),
            )
            return@Column
        }

        OutlinedTextField(
            value = page.title,
            onValueChange = { value -> write { it.copy(title = value) } },
            label = { Text(stringResource(R.string.page_field_title)) },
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
            label = { Text(stringResource(R.string.page_field_text)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        ImageField(
            label = stringResource(R.string.page_field_image),
            value = page.imageBase64,
            error = errorFor(SpecField.PAGE_IMAGE),
        ) { encoded -> write { it.copy(imageBase64 = encoded) } }
        ColorField(
            label = stringResource(R.string.page_field_background),
            value = page.backgroundColor,
            presets = PAGE_SURFACES,
        ) { hex -> write { it.copy(backgroundColor = hex) } }
        ColorField(
            label = stringResource(R.string.page_field_accent),
            value = page.accentColor,
            presets = PAGE_ACCENTS,
        ) { hex -> write { it.copy(accentColor = hex) } }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.page_auto_open), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.page_auto_open_note),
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
                stringResource(R.string.page_buttons_count, page.buttons.size),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.foundation.layout.Box {
                HaqinTextButton(
                    onClick = { addOpen = true },
                    modifier = Modifier.testTag("page_add_button"),
                ) {
                    Text(stringResource(R.string.page_add_button))
                }
                DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                    ButtonPreset.entries.forEach { preset ->
                        val created = preset.create()
                        DropdownMenuItem(
                            text = { Text(preset.label()) },
                            onClick = {
                                addOpen = false
                                write { it.copy(buttons = it.buttons + created) }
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
                    label = { Text(stringResource(R.string.page_button_text_n, index + 1)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                StyleChip(stringResource(R.string.button_style_primary), button.style == ButtonStyle.PRIMARY) {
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
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.button_delete))
                }
            }
            EventChainEditor(
                title = stringResource(R.string.page_button_events, index + 1),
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
            Text(stringResource(R.string.page_templates), style = MaterialTheme.typography.titleSmall)
            FlowChipRow {
                val welcome = stringResource(R.string.page_tpl_welcome_title) to
                    stringResource(R.string.page_tpl_welcome_body)
                val update = stringResource(R.string.page_tpl_update_title) to
                    stringResource(R.string.page_tpl_update_body)
                val offer = stringResource(R.string.page_tpl_offer_title) to
                    stringResource(R.string.page_tpl_offer_body)
                val support = stringResource(R.string.page_tpl_support_title) to
                    stringResource(R.string.page_tpl_support_body)
                PageTemplateChip(stringResource(R.string.page_tpl_welcome)) {
                    write { it.copy(title = welcome.first, message = welcome.second) }
                }
                PageTemplateChip(stringResource(R.string.page_tpl_update)) {
                    write { it.copy(title = update.first, message = update.second) }
                }
                PageTemplateChip(stringResource(R.string.page_tpl_announce)) {
                    write { it.copy(title = offer.first, message = offer.second) }
                }
                PageTemplateChip(stringResource(R.string.page_tpl_support)) {
                    write { it.copy(title = support.first, message = support.second) }
                }
            }
            OutlinedTextField(
                value = page.textColor,
                onValueChange = { value -> write { it.copy(textColor = normalizeHex(value)) } },
                label = { Text(stringResource(R.string.page_field_text_color)) },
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
