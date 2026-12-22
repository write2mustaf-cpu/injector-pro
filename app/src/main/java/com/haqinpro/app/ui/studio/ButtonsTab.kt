package com.haqinpro.app.ui.studio

import com.haqinpro.app.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.EventSpec
import com.haqinpro.core.model.EventType
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.HaqinIconButton

/**
 * One visual contract for every button in the studio: same height, same radius, same font
 * size, single line. Long labels are ellipsised instead of growing the control.
 */
@Composable
fun HaqinActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        color = when {
            !enabled -> colors.surfaceVariant.copy(alpha = 0.5f)
            primary -> colors.primary
            else -> colors.surface
        },
        contentColor = when {
            !enabled -> colors.onSurfaceVariant.copy(alpha = 0.6f)
            primary -> colors.onPrimary
            else -> colors.onSurface
        },
        border = if (primary || !enabled) null else BorderStroke(1.dp, colors.outline.copy(alpha = 0.35f)),
        modifier = modifier.height(Space.buttonHeight),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (trailing != null) {
                Spacer(Modifier.width(Space.xs))
                trailing()
            }
        }
    }
}

/** Every button type offered by the single "add button" menu. */
enum class ButtonPreset(val labelRes: Int) {
    CLOSE(R.string.button_preset_close),
    LINK(R.string.button_preset_link),
    CALL(R.string.button_preset_call),
    COPY(R.string.button_preset_copy),
    PACKAGE(R.string.button_preset_package),
    SNOOZE(R.string.button_preset_snooze),
    ACTIVITY(R.string.button_preset_activity),
    BROADCAST(R.string.button_preset_broadcast),
    SHARE(R.string.button_preset_share),
    RATE(R.string.button_preset_rate),
    EXIT(R.string.button_preset_exit),
    SAVED(R.string.button_preset_saved),
    ;

    @Composable
    fun label(): String = stringResource(labelRes)

    @Composable
    fun create(): DialogButtonSpec = when (this) {
        CLOSE -> DialogButtonSpec(stringResource(R.string.action_dismiss), ButtonAction.DISMISS, "", ButtonStyle.PRIMARY,
            events = listOf(EventSpec(EventType.CLOSE)))
        LINK -> DialogButtonSpec(stringResource(R.string.button_text_visit), ButtonAction.URL, "https://example.com", ButtonStyle.PRIMARY,
            events = listOf(EventSpec(EventType.URL, "https://example.com"), EventSpec(EventType.CLOSE)))
        CALL -> DialogButtonSpec(stringResource(R.string.button_text_call), ButtonAction.DISMISS, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.CALL, "+966500000000"), EventSpec(EventType.CLOSE)))
        COPY -> DialogButtonSpec(stringResource(R.string.button_text_copy), ButtonAction.DISMISS, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.COPY, "HAQIN-PRO"), EventSpec(EventType.CLOSE)))
        PACKAGE -> DialogButtonSpec(stringResource(R.string.button_text_open_app), ButtonAction.DISMISS, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.PACKAGE, "com.android.vending", "")))
        SNOOZE -> DialogButtonSpec(stringResource(R.string.button_text_later), ButtonAction.DISMISS, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.SNOOZE, "3600", "2")))
        ACTIVITY -> DialogButtonSpec(stringResource(R.string.action_continue), ButtonAction.ACTIVITY, "", ButtonStyle.PRIMARY,
            events = listOf(EventSpec(EventType.ACTIVITY, ""), EventSpec(EventType.CLOSE)))
        BROADCAST -> DialogButtonSpec(stringResource(R.string.button_text_broadcast), ButtonAction.DISMISS, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.BROADCAST, "com.example.EVENT"), EventSpec(EventType.CLOSE)))
        SHARE -> DialogButtonSpec(stringResource(R.string.button_text_share), ButtonAction.SHARE, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.SHARE, "")))
        RATE -> DialogButtonSpec(stringResource(R.string.button_text_rate), ButtonAction.RATE, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.RATE), EventSpec(EventType.CLOSE)))
        EXIT -> DialogButtonSpec(stringResource(R.string.button_text_exit), ButtonAction.EXIT, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.EXIT)))
        SAVED -> DialogButtonSpec(stringResource(R.string.button_text_saved), ButtonAction.DISMISS, "", ButtonStyle.SECONDARY,
            events = listOf(EventSpec(EventType.SAVE, "done", "", key = "never_again"), EventSpec(EventType.CLOSE)))
    }
}

@Composable
fun DialogButtonsTab(
    spec: InjectionSpec,
    update: ((InjectionSpec) -> InjectionSpec) -> Unit,
    onOpenEvents: () -> Unit = {},
) {
    val dialog = spec.dialog ?: return
    var addOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.studio_section_buttons), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.button_chain_note, dialog.buttons.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                HaqinTextButton(
                    onClick = { addOpen = true },
                    enabled = dialog.buttons.size < 3,
                    modifier = Modifier.testTag("add_button_menu"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Space.xxs))
                    Text(stringResource(R.string.button_add))
                }
                DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                    ButtonPreset.entries.forEach { preset ->
                        val created = preset.create()
                        DropdownMenuItem(
                            text = { Text(preset.label()) },
                            onClick = {
                                addOpen = false
                                update { current ->
                                    val d = current.dialog ?: return@update current
                                    current.copy(dialog = d.copy(buttons = d.buttons + created))
                                }
                            },
                            modifier = Modifier.testTag("preset_${preset.name}"),
                        )
                    }
                }
            }
        }

        if (dialog.buttons.isEmpty()) {
            Text(
                stringResource(R.string.button_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        dialog.buttons.forEachIndexed { index, button ->
            ButtonCard(
                index = index,
                lastIndex = dialog.buttons.lastIndex,
                button = button,
                onChange = { updated ->
                    update { current ->
                        val d = current.dialog ?: return@update current
                        val list = d.buttons.toMutableList()
                        list[index] = updated
                        current.copy(dialog = d.copy(buttons = list))
                    }
                },
                onMove = { delta ->
                    update { current ->
                        val d = current.dialog ?: return@update current
                        val list = d.buttons.toMutableList()
                        val target = (index + delta).coerceIn(0, list.lastIndex)
                        if (target != index) {
                            val moved = list.removeAt(index)
                            list.add(target, moved)
                        }
                        current.copy(dialog = d.copy(buttons = list))
                    }
                },
                onRemove = {
                    update { current ->
                        val d = current.dialog ?: return@update current
                        current.copy(dialog = d.copy(buttons = d.buttons.filterIndexed { i, _ -> i != index }))
                    }
                },
                onEditEvents = onOpenEvents,
            )
        }
    }
}

@Composable
private fun ButtonCard(
    index: Int,
    lastIndex: Int,
    button: DialogButtonSpec,
    onChange: (DialogButtonSpec) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onEditEvents: () -> Unit = {},
) {
    var expanded by remember { mutableStateOf(index == 0) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${index + 1}. ${button.label.ifBlank { stringResource(R.string.studio_button_no_text) }}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                HaqinIconButton(onClick = { onMove(-1) }, enabled = index > 0) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.button_move_up))
                }
                HaqinIconButton(onClick = { onMove(1) }, enabled = index < lastIndex) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.button_move_down))
                }
                HaqinTextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("toggle_button_$index"),
                ) {
                    Text(if (expanded) stringResource(R.string.action_hide) else stringResource(R.string.action_edit))
                }
                HaqinIconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_button_$index"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.button_delete))
                }
            }
            if (expanded) {
                OutlinedTextField(
                    value = button.label,
                    onValueChange = { onChange(button.copy(label = it)) },
                    label = { Text(stringResource(R.string.studio_field_button_text)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("button_label_$index"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    StyleChip(stringResource(R.string.button_style_primary), button.style == ButtonStyle.PRIMARY) {
                        onChange(button.copy(style = ButtonStyle.PRIMARY))
                    }
                    StyleChip(stringResource(R.string.button_style_secondary), button.style == ButtonStyle.SECONDARY) {
                        onChange(button.copy(style = ButtonStyle.SECONDARY))
                    }
                }
                Text(
                    stringResource(R.string.button_chain_summary, button.chain().size, button.longEvents.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HaqinTextButton(onClick = { onEditEvents() }, modifier = Modifier.testTag("edit_events_$index")) {
                    Text(stringResource(R.string.button_edit_events_hint))
                }
            }
        }
    }
}

@Composable
fun StyleChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.padding(horizontal = Space.md), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
