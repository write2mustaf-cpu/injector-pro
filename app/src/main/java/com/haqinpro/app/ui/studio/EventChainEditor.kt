package com.haqinpro.app.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.EventSpec
import com.haqinpro.core.model.EventType
import com.haqinpro.app.ui.components.HaqinIconButton
import com.haqinpro.app.ui.components.HaqinTextButton

private val ROW_HEIGHT = 64.dp

/** Which surface holds the chain, so "close" reads "إغلاق الصفحة" inside a page. */
enum class EventScope { DIALOG, PAGE, FAB }

/** Full, never-truncated name of an event in its context. */
fun EventType.labelIn(scope: EventScope): String = when {
    this != EventType.CLOSE -> labelAr
    scope == EventScope.PAGE -> "إغلاق الصفحة"
    scope == EventScope.FAB -> "إغلاق الدايلوك المفتوح"
    else -> "إغلاق الدايلوك"
}

/** One useful line under the name: what the step does with its value, never a bare dash. */
fun EventSpec.descriptionIn(scope: EventScope): String = when (type) {
    EventType.CLOSE -> when (scope) {
        EventScope.PAGE -> "تُغلق الصفحة ويعود المستخدم إلى التطبيق"
        EventScope.FAB -> "يُغلق أي دايلوك مفتوح؛ إن لم يوجد فلا شيء"
        EventScope.DIALOG -> "تُغلق نافذة الحوار الحالية"
    }
    EventType.URL -> if (value.isBlank()) "بلا رابط — لن يُفتح شيء" else value
    EventType.PACKAGE -> if (value.isBlank()) "بلا حزمة — لن يُفتح شيء" else "فتح $value"
    EventType.CALL -> if (value.isBlank()) "بلا رقم" else "اتصال بـ $value"
    EventType.COPY -> if (value.isBlank()) "بلا نص" else "نسخ: $value"
    EventType.SHARE -> if (value.isBlank()) "يشارك نص الدايلوك" else value
    EventType.RATE -> "يفتح صفحة التقييم في المتجر"
    EventType.ACTIVITY -> if (value.isBlank()) "بلا شاشة محددة" else "فتح ${value.substringAfterLast('.')}"
    EventType.BROADCAST -> if (value.isBlank()) "بلا أكشن" else value
    EventType.DELAY -> if (value.isBlank()) "بلا مدة" else "انتظار ${value} مللي ثانية"
    EventType.SAVE -> "يحفظ «$value» بالمفتاح «${key.ifBlank { "—" }}»".replace("—", "بلا مفتاح")
    EventType.DIALOG -> "يفتح الدايلوك رقم ${value.ifBlank { "0" }}"
    EventType.CONDITION -> "إن وُجد «${key.ifBlank { "?" }}» ينفّذ ${then.size} خطوة، وإلا ${otherwise.size}"
    EventType.TOAST -> if (value.isBlank()) "بلا نص" else value
    EventType.EXIT -> "يُغلق التطبيق بالكامل"
    EventType.SNOOZE -> if (value.isBlank()) "بلا مدة" else "يؤجّل ${value} ثانية"
}

/**
 * Ordered action chain editor.
 *
 * Rows can be dragged by their handle (long press) or moved with the arrow buttons, which
 * keeps the editor usable with TalkBack and on small screens.
 */
@Composable
fun EventChainEditor(
    title: String,
    events: List<EventSpec>,
    onChange: (List<EventSpec>) -> Unit,
    modifier: Modifier = Modifier,
    addLabel: String = "إضافة حدث",
    dialogCount: Int = 1,
    scope: EventScope = EventScope.DIALOG,
) {
    var expanded by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    fun move(from: Int, to: Int) {
        if (to < 0 || to >= events.size || from == to) return
        val list = events.toMutableList()
        val item = list.removeAt(from)
        list.add(to, item)
        onChange(list)
    }

    fun replace(index: Int, event: EventSpec) {
        val list = events.toMutableList()
        list[index] = event
        onChange(list)
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$title (${events.size})",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            AddEventMenu(
                label = addLabel,
                dialogCount = dialogCount,
                scope = scope,
                testTag = "add_event_${title.hashCode()}",
            ) { event -> onChange(events + event) }
        }
        if (events.isEmpty()) {
            Text(
                "لا أحداث بعد — النقرة لا تفعل شيئاً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Space.xs),
            )
        }
        events.forEachIndexed { index, event ->
            val isDragged = dragging && index == draggedIndex
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = Space.xxs)
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragged) dragOffset else 0f
                        alpha = if (isDragged) 0.85f else 1f
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .height(ROW_HEIGHT),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.DragIndicator,
                    contentDescription = "مقبض سحب الحدث ${index + 1}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = Space.xs)
                        .size(22.dp)
                        .pointerInput(index, events.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggedIndex = index
                                    dragging = true
                                    dragOffset = 0f
                                },
                                onDragEnd = {
                                    val steps = (dragOffset / ROW_HEIGHT.toPx()).toInt()
                                    move(index, index + steps)
                                    dragging = false
                                    draggedIndex = -1
                                    dragOffset = 0f
                                },
                                onDragCancel = {
                                    dragging = false
                                    draggedIndex = -1
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                },
                            )
                        },
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = Space.xs),
                ) {
                    Text(
                        "${index + 1}. ${event.type.labelIn(scope)}",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                    )
                    Text(
                        event.descriptionIn(scope),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                HaqinIconButton(onClick = { expanded = if (expanded == "e$index") null else "e$index" }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "تحرير الحدث")
                }
                HaqinIconButton(onClick = { move(index, index - 1) }, enabled = index > 0) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "تحريك لأعلى")
                }
                HaqinIconButton(onClick = { move(index, index + 1) }, enabled = index < events.lastIndex) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "تحريك لأسفل")
                }
                HaqinIconButton(onClick = { onChange(events.filterIndexed { i, _ -> i != index }) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "حذف الحدث")
                }
            }
            if (expanded == "e$index") {
                EventFields(event = event, dialogCount = dialogCount) { updated ->
                    replace(index, updated)
                }
            }
        }
    }
}

@Composable
private fun EventFields(
    event: EventSpec,
    dialogCount: Int,
    onChange: (EventSpec) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = Space.lg, bottom = Space.xs),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        val hint = event.type.hintAr
        if (hint.isNotBlank()) {
            OutlinedTextField(
                value = if (event.type == EventType.CONDITION) event.key else event.value,
                onValueChange = { raw ->
                    onChange(
                        if (event.type == EventType.CONDITION) event.copy(key = raw)
                        else event.copy(value = raw)
                    )
                },
                label = { Text(hint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_value_${event.type.name}"),
            )
        }
        val second = event.type.secondHintAr
        if (second != null) {
            OutlinedTextField(
                value = event.value2,
                onValueChange = { onChange(event.copy(value2 = it)) },
                label = { Text(second) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (event.type == EventType.DIALOG && dialogCount <= 1) {
            Text(
                "أضف دايلوكاً ثانياً من تبويب «الدايلوك» لتفعيل هذا الحدث.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (event.type == EventType.CONDITION) {
            EventChainEditor(
                title = "إن تحقق الشرط",
                events = event.then,
                onChange = { onChange(event.copy(then = it)) },
                dialogCount = dialogCount,
                addLabel = "حدث في فرع «نعم»",
            )
            EventChainEditor(
                title = "وإلا",
                events = event.otherwise,
                onChange = { onChange(event.copy(otherwise = it)) },
                dialogCount = dialogCount,
                addLabel = "حدث في فرع «لا»",
            )
        }
    }
}

@Composable
private fun AddEventMenu(
    label: String,
    dialogCount: Int,
    scope: EventScope,
    testTag: String,
    onAdd: (EventSpec) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        HaqinTextButton(
            onClick = { open = true },
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Space.xxs))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            EventType.entries
                .filter { it != EventType.DIALOG || dialogCount > 0 }
                .forEach { type ->
                    DropdownMenuItem(
                        text = { Text(type.labelIn(scope)) },
                        onClick = {
                            open = false
                            onAdd(defaultEvent(type))
                        },
                        modifier = Modifier.testTag("event_type_${type.name}"),
                    )
                }
        }
    }
}

fun defaultEvent(type: EventType): EventSpec = when (type) {
    EventType.DELAY -> EventSpec(type, "500")
    EventType.SNOOZE -> EventSpec(type, "60", "2")
    EventType.DIALOG -> EventSpec(type, "1")
    EventType.SAVE -> EventSpec(type, "", "", key = "clicked")
    EventType.CONDITION -> EventSpec(type, key = "clicked")
    else -> EventSpec(type)
}
