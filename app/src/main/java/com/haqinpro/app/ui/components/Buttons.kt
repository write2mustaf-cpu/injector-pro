package com.haqinpro.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haqinpro.app.ui.theme.Space

/**
 * The single source of truth for every tappable surface in the app: one height, one radius,
 * one label style, one press animation. Screens must not build their own buttons.
 */
enum class HaqinButtonVariant { Primary, Secondary, Tonal, Ghost, Danger }

private val ButtonHeight = Space.buttonHeight
private val IconSize = 18.dp
private val IconButtonSize = 48.dp
private val ChipHeight = 38.dp

@Composable
private fun variantContainer(
    variant: HaqinButtonVariant,
    enabled: Boolean,
): Brush {
    val colors = MaterialTheme.colorScheme
    if (!enabled) {
        return Brush.horizontalGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
    }
    return when (variant) {
        HaqinButtonVariant.Primary ->
            Brush.horizontalGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.84f)))
        HaqinButtonVariant.Tonal ->
            Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.secondaryContainer))
        HaqinButtonVariant.Danger ->
            Brush.horizontalGradient(listOf(colors.error, colors.error.copy(alpha = 0.88f)))
        HaqinButtonVariant.Secondary, HaqinButtonVariant.Ghost ->
            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }
}

@Composable
private fun variantContentColor(variant: HaqinButtonVariant, enabled: Boolean): Color {
    val colors = MaterialTheme.colorScheme
    if (!enabled) return colors.onSurfaceVariant.copy(alpha = 0.65f)
    return when (variant) {
        HaqinButtonVariant.Primary -> colors.onPrimary
        HaqinButtonVariant.Tonal -> colors.onSecondaryContainer
        HaqinButtonVariant.Danger -> colors.onError
        HaqinButtonVariant.Secondary, HaqinButtonVariant.Ghost -> colors.primary
    }
}

/** Primary action button: 52dp tall, fully rounded, single line, gradient fill. */
@Composable
fun HaqinButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HaqinButtonVariant = HaqinButtonVariant.Primary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.97f else 1f, label = "haqin-button-scale")
    val contentColor = variantContentColor(variant, enabled)
    val border = if (enabled && variant == HaqinButtonVariant.Secondary) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    } else {
        null
    }
    Row(
        modifier = modifier
            .height(ButtonHeight)
            .scale(scale)
            .clip(CircleShape)
            .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
            .background(variantContainer(variant, enabled))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Space.lg),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(IconSize))
            Spacer(Modifier.width(Space.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** Lays out buttons side by side with equal width so a row never looks ragged. */
@Composable
fun HaqinButtonRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Filled button with an arbitrary label slot; used where the text needs an inline icon. */
@Composable
fun HaqinFilledButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = HaqinContentButton(HaqinButtonVariant.Primary, onClick, modifier, enabled, content)

@Composable
fun HaqinTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = HaqinContentButton(HaqinButtonVariant.Ghost, onClick, modifier, enabled, content)

@Composable
fun HaqinOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = HaqinContentButton(HaqinButtonVariant.Secondary, onClick, modifier, enabled, content)

@Composable
private fun HaqinContentButton(
    variant: HaqinButtonVariant,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.97f else 1f, label = "haqin-content-button-scale")
    val contentColor = variantContentColor(variant, enabled)
    val border = if (enabled && variant == HaqinButtonVariant.Secondary) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    } else {
        null
    }
    Row(
        modifier = modifier
            .height(ButtonHeight)
            .scale(scale)
            .clip(CircleShape)
            .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
            .background(variantContainer(variant, enabled))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Space.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalTextStyle provides MaterialTheme.typography.labelLarge,
                content = { content() },
            )
        },
    )
}

/** Square icon action: 48dp touch target, circular ripple, uniform icon size. */
@Composable
fun HaqinIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(IconButtonSize)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            },
            content = content,
        )
    }
}

/** Pill chip for filters and quick options: same radius family as buttons, one height. */
@Composable
fun HaqinChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    val container = if (selected) colors.primary else Color.Transparent
    val content = if (selected) colors.onPrimary else colors.onSurfaceVariant
    val border = if (selected) null else BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f))
    Row(
        modifier = modifier
            .height(ChipHeight)
            .clip(CircleShape)
            .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
            .background(container)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(Space.xxs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) content else content.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Single-choice segmented row: replaces ad-hoc chip rows so options line up everywhere. */
@Composable
fun <T> HaqinSegmentedRow(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        options.forEach { (value, label) ->
            HaqinChip(
                text = label,
                selected = value == selected,
                onClick = { onSelect(value) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Grid of equal-width choices. Two columns keep long language names on two lines instead of
 * ellipsising them, and the fixed minimum height keeps rows aligned across translations.
 */
@Composable
fun <T> HaqinChoiceGrid(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        options.chunked(columns).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                row.forEach { (value, label) ->
                    val active = value == selected
                    Surface(
                        onClick = { onSelect(value) },
                        shape = CircleShape,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (active) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        border = if (active) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("choice_$value"),
                    ) {
                        Box(
                            Modifier.padding(horizontal = Space.sm, vertical = Space.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Horizontally scrolling tab strip built from the same chips, so labels never wrap. */
@Composable
fun HaqinTabStrip(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.screen),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        labels.forEachIndexed { index, label ->
            HaqinChip(
                text = label,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                modifier = Modifier.testTag("tab_$index"),
            )
        }
    }
}
