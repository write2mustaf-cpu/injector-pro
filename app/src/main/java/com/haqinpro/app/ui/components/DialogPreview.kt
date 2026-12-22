package com.haqinpro.app.ui.components

import com.haqinpro.app.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.haqinpro.app.ui.theme.ArabicFontFamily
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.FabPlacement
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.InjectionSpec

fun parseHexColor(value: String, fallback: Color): Color = try {
    Color(value.toColorInt())
} catch (_: Throwable) {
    fallback
}

/** Renders the exact dialog + floating button the payload will show, inside a phone frame. */
@Composable
fun DialogPreview(
    spec: InjectionSpec,
    modifier: Modifier = Modifier,
    showChrome: Boolean = true,
) {
    val dialog = spec.dialog
    val fab = spec.fab
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(36.dp))
            .background(Color(0xFF17130F))
            .padding(if (showChrome) 8.dp else 0.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFF4EFE6), Color(0xFFE8DFD1))
                    )
                ),
        ) {
            // Faux app content so the overlay has context.
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD9CDBB))
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .height(9.dp)
                            .width(70.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD9CDBB))
                    )
                }
                Spacer(Modifier.height(16.dp))
                repeat(3) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (it == 0) 64.dp else 12.dp)
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33A99B87))
                    )
                }
            }

            if (dialog != null) {
                val bg = parseHexColor(dialog.backgroundColor, Color(0xFFFFFDF8))
                val fg = parseHexColor(dialog.textColor, Color(0xFF2B2118))
                val accent = parseHexColor(dialog.accentColor, Color(0xFFD9733B))
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 18.dp)
                        .shadow(dialog.elevationDp.dp, RoundedCornerShape(dialog.cornerRadiusDp.dp))
                        .clip(RoundedCornerShape(dialog.cornerRadiusDp.dp))
                        .background(bg)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val previewImage = remember(dialog.imageBase64) { decodeBase64Image(dialog.imageBase64) }
                    if (previewImage != null) {
                        Image(
                            bitmap = previewImage,
                            contentDescription = stringResource(R.string.dialog_preview_image),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (dialog.iconEmoji.isNotBlank()) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(dialog.iconEmoji, fontSize = 22.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (dialog.title.isNotBlank()) {
                        Text(
                            text = dialog.title,
                            color = fg,
                            fontFamily = ArabicFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (dialog.textSizeSp + 3).sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    if (dialog.message.isNotBlank()) {
                        Text(
                            text = dialog.message,
                            color = fg.copy(alpha = 0.82f),
                            fontFamily = ArabicFontFamily,
                            fontSize = dialog.textSizeSp.sp,
                            lineHeight = (dialog.textSizeSp + 7).sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    dialog.buttons.take(3).forEachIndexed { index, button ->
                        val primary = button.style == ButtonStyle.PRIMARY
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(if (primary) accent else accent.copy(alpha = 0.12f))
                                .clickable(enabled = false) {},
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = button.label.ifBlank { stringResource(R.string.dialog_preview_button) },
                                color = if (primary) Color.White else accent,
                                fontFamily = ArabicFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                        if (index != dialog.buttons.take(3).lastIndex) Spacer(Modifier.height(7.dp))
                    }
                    if (dialog.showDontShowAgain) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .border(1.5.dp, fg.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.dialog_dont_show_again),
                                color = fg.copy(alpha = 0.65f),
                                fontFamily = ArabicFontFamily,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }

            if (fab.enabled && fab.placement == FabPlacement.INLINE) {
                val color = parseHexColor(fab.color, Color(0xFFD9733B))
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(color.copy(alpha = fab.alpha / 100f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        listOf(fab.iconEmoji, fab.label).filter { it.isNotBlank() }.joinToString("  ")
                            .ifBlank { "★" },
                        fontSize = 13.sp,
                        color = Color.White,
                    )
                }
            }

            if (fab.enabled && fab.placement == FabPlacement.MENU) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("\u22EE", fontSize = 16.sp, color = Color(0xFF2B2118))
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .shadow(6.dp, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            fab.label.ifBlank { stringResource(R.string.dialog_preview_menu_item) },
                            fontSize = 12.sp,
                            color = Color(0xFF2B2118),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (fab.enabled && fab.placement == FabPlacement.OVERLAY) {
                val color = parseHexColor(fab.color, Color(0xFFD9733B))
                val shape = when (fab.shape) {
                    FabShape.CIRCLE -> CircleShape
                    FabShape.ROUNDED -> RoundedCornerShape(18.dp)
                    FabShape.SQUARE -> RoundedCornerShape(6.dp)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            start = (spec.fab.positionX.coerceIn(0.02f, 0.9f) * 240).dp,
                            top = (spec.fab.positionY.coerceIn(0.02f, 0.9f) * 380).dp,
                        )
                        .size(44.dp)
                        .shadow(8.dp, shape)
                        .clip(shape)
                        .background(color.copy(alpha = fab.alpha / 100f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(fab.iconEmoji.ifBlank { "★" }, fontSize = 18.sp, color = Color.White)
                }
            }

            if (showChrome) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .size(width = 54.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(Color(0x55000000))
                )
            }
        }
    }
}

@Composable
fun ColorChoiceRow(
    label: String,
    value: String,
    palette: List<String>,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEach { hex ->
                val color = parseHexColor(hex, Color.Gray)
                val selected = hex.equals(value, ignoreCase = true)
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary
                            else Color(0x33000000),
                            shape = CircleShape,
                        )
                        .clickable { onPick(hex) }
                )
            }
        }
    }
}
