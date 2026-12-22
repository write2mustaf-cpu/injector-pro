package com.haqinpro.app.ui.studio

import com.haqinpro.app.R

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.decodeBase64Image
import com.haqinpro.app.ui.components.encodeImageForPayload
import com.haqinpro.app.ui.components.parseHexColor
import com.haqinpro.app.ui.theme.Space

private val HEX_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")

/** Rewrites user input as #RRGGBB, keeping at most six digits. */
fun normalizeHex(raw: String): String {
    val digits = raw.trim().removePrefix("#").filter { it.isLetterOrDigit() }.take(6)
    return if (digits.isEmpty()) "#" else "#" + digits.uppercase()
}

fun isHexColor(value: String): Boolean = HEX_PATTERN.matches(value)

/**
 * Colour editor: presets, an explicit LTR hex field (RTL used to render "D9733B#") and an RGB
 * picker. Every path writes back #RRGGBB.
 */
@Composable
fun ColorField(
    label: String,
    value: String,
    presets: List<String>,
    modifier: Modifier = Modifier,
    error: String? = null,
    onChange: (String) -> Unit,
) {
    var pickerOpen by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(value, Color.Gray))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape),
            )
            Spacer(Modifier.width(Space.xs))
            Text(value.uppercase(), style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(Space.xxs))
        FlowChipRow {
            presets.forEach { hex ->
                val selected = hex.equals(value, ignoreCase = true)
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(hex, Color.Gray))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            shape = CircleShape,
                        )
                        .clickable { onChange(hex) }
                        .testTag("color_$label$hex"),
                )
            }
            StyleChip(
                text = if (pickerOpen) stringResource(R.string.controls_hide_picker) else stringResource(R.string.controls_color_picker),
                selected = pickerOpen,
            ) { pickerOpen = !pickerOpen }
        }
        if (pickerOpen) {
            Spacer(Modifier.height(Space.xs))
            RgbPicker(value, onChange)
        }
        OutlinedTextField(
            value = value,
            onValueChange = { raw -> onChange(normalizeHex(raw)) },
            label = { Text(stringResource(R.string.controls_hex_value)) },
            singleLine = true,
            isError = error != null || !isHexColor(value),
            supportingText = {
                Text(
                    error ?: if (isHexColor(value)) stringResource(R.string.controls_hex_hint)
                    else stringResource(R.string.controls_hex_example),
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            // Hex is a left-to-right token: inside an RTL layout it rendered as "D9733B#".
            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Start),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hex_$label"),
        )
    }
}

@Composable
private fun RgbPicker(value: String, onChange: (String) -> Unit) {
    val base = parseHexColor(value, Color(0xFFD9733B))
    var red by remember(value) { mutableStateOf((base.red * 255).toInt()) }
    var green by remember(value) { mutableStateOf((base.green * 255).toInt()) }
    var blue by remember(value) { mutableStateOf((base.blue * 255).toInt()) }

    fun emit() = onChange(
        "#%02X%02X%02X".format(red.coerceIn(0, 255), green.coerceIn(0, 255), blue.coerceIn(0, 255)),
    )

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.xxs),
    ) {
        RgbSlider(stringResource(R.string.controls_red), red, Color(0xFFB3261E)) { red = it; emit() }
        RgbSlider(stringResource(R.string.controls_green), green, Color(0xFF4F6B2A)) { green = it; emit() }
        RgbSlider(stringResource(R.string.controls_blue), blue, Color(0xFF2A5F8A)) { blue = it; emit() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.controls_preview), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .width(72.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(red, green, blue)),
            )
        }
    }
}

@Composable
private fun RgbSlider(label: String, value: Int, tint: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint.copy(alpha = 0.6f),
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            value.toString(),
            style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
            modifier = Modifier.width(36.dp),
            textAlign = TextAlign.End,
        )
    }
}

/** Chips that wrap onto new lines instead of being clipped at the screen edge. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowChipRow(content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalArrangement = Arrangement.spacedBy(Space.xxs),
        content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceGroup(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalArrangement = Arrangement.spacedBy(Space.xxs),
    ) {
        options.forEach { (value, label) ->
            StyleChip(text = label, selected = value == selected) { onSelect(value) }
        }
    }
}

/** An integer value with a slider and the number written out, so "3" is never ambiguous. */
@Composable
fun SecondsField(
    label: String,
    value: Int,
    range: IntRange,
    suffix: String = stringResource(R.string.studio_unit_seconds),
    onChange: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.height(30.dp),
            ) {
                Box(Modifier.padding(horizontal = Space.sm), contentAlignment = Alignment.Center) {
                    Text("$value $suffix", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Slider(
            value = value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
            onValueChange = { onChange(it.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            modifier = Modifier.testTag("slider_$label"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StyleChip("−1", selected = false) { onChange((value - 1).coerceIn(range.first, range.last)) }
            StyleChip("+1", selected = false) { onChange((value + 1).coerceIn(range.first, range.last)) }
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.controls_range, range.first, range.last),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Image slot used by the dialog and the page: pick, preview, remove. The bitmap is compressed
 * before it reaches the spec, so the dex never carries a multi-megabyte PNG.
 */
@Composable
fun ImageField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    onChange: (String) -> Unit,
) {
    val context = LocalContext.current
    val readFailure = stringResource(R.string.controls_image_error)
    var failure by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val encoded = encodeImageForPayload(context, uri)
        if (encoded == null) {
            failure = readFailure
        } else {
            failure = null
            onChange(encoded)
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(
                    if (value.isBlank()) stringResource(R.string.controls_image_optional)
                    else stringResource(R.string.controls_image_added, value.length / 1024),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HaqinSecondaryButton(stringResource(R.string.controls_choose_image), { pick.launch("image/*") })
            if (value.isNotBlank()) {
                Spacer(Modifier.width(Space.xs))
                HaqinSecondaryButton(stringResource(R.string.action_remove), { onChange("") })
            }
        }
        val message = error ?: failure
        if (message != null) {
            Spacer(Modifier.height(Space.xxs))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        decodeBase64Image(value)?.let { bitmap ->
            Spacer(Modifier.height(Space.xs))
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.controls_image_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
        }
    }
}

/** Explanation shown whenever a control is disabled, so nothing is silently unavailable. */
@Composable
fun DisabledNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One accordion section of the studio: icon, title, live summary, error badge and the switch
 * that turns the feature on. A section with errors opens itself and shows them.
 */
@Composable
fun StudioSection(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    errors: List<String> = emptyList(),
    switch: (@Composable () -> Unit)? = null,
    testTag: String? = null,
    content: @Composable () -> Unit,
) {
    val hasError = errors.isNotEmpty()
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "chevron")
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (hasError) Modifier.border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(24.dp),
                ) else Modifier
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onExpandedChange(!expanded) }
                .padding(Space.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (hasError) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (hasError) errors.first() else summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            if (hasError && errors.size > 1) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            errors.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onError,
                        )
                    }
                }
                Spacer(Modifier.width(Space.xs))
            }
            if (switch != null) {
                switch()
                Spacer(Modifier.width(Space.xxs))
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) stringResource(R.string.controls_collapse) else stringResource(R.string.controls_expand),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(rotation),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = Space.md, end = Space.md, bottom = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                content()
                if (hasError) {
                    Spacer(Modifier.height(Space.xxs))
                    errors.forEach { message ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(Space.xxs))
                            Text(
                                message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Collapsible block inside a section: rarely used options stay out of the way. */
@Composable
fun AdvancedBlock(
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        HaqinTextButton(onClick = onToggle) {
            Text(if (expanded) stringResource(R.string.controls_hide_advanced) else stringResource(R.string.controls_advanced))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) { content() }
        }
    }
}
