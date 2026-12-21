package com.prantiux.pixelgallery.ui.screens.edit.video

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.bounceClick
import kotlin.math.roundToInt

/**
 * Full-screen direct-on-canvas text composer matching the Photo Editor's TextMarkupOverlay.
 * Replaces the old modal AlertDialog so users type and style live right over the video frame.
 */
@Composable
fun VideoTextComposerOverlay(
    initialItem: VideoTextOverlayItem?,
    durationMs: Long,
    onCancel: () -> Unit,
    onConfirm: (VideoTextOverlayItem) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val view = LocalView.current
    val focusRequester = remember { FocusRequester() }

    var text by remember(initialItem) { mutableStateOf(initialItem?.text ?: "") }
    var fontStyle by remember(initialItem) { mutableStateOf(initialItem?.fontStyle ?: VideoTextFontStyle.SANS_BOLD) }
    var colorArgb by remember(initialItem) { mutableIntStateOf(initialItem?.colorArgb ?: 0xFFFFFFFF.toInt()) }
    var sizeSp by remember(initialItem) { mutableFloatStateOf(initialItem?.sizeSp ?: 28f) }
    var bgStyle by remember(initialItem) {
        mutableStateOf(
            initialItem?.backgroundStyle ?: VideoTextBackgroundStyle.PILL
        )
    }
    var alignment by remember(initialItem) {
        mutableStateOf(initialItem?.alignment ?: VideoTextAlignment.CENTER)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BackHandler(onBack = onCancel)

    val textColor = Color(colorArgb)
    val isDarkText = isColorDark(colorArgb)
    val fontFamily = videoTextFontFamily(fontStyle)
    val fontWeight = videoTextFontWeight(fontStyle)
    val textAlign = when (alignment) {
        VideoTextAlignment.START -> TextAlign.Start
        VideoTextAlignment.CENTER -> TextAlign.Center
        VideoTextAlignment.END -> TextAlign.End
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Action Bar: Cancel | BG Style + Align + Delete | Done
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(40.dp)
                    .bounceClick { onCancel() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FontIcon(FontIcons.Close, "Cancel", size = 20.sp, tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (bgStyle != VideoTextBackgroundStyle.NONE) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .height(38.dp)
                        .bounceClick {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            bgStyle = bgStyle.next()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        FontIcon(
                            unicode = FontIcons.TextFields,
                            contentDescription = "Background style",
                            size = 17.sp,
                            tint = if (bgStyle != VideoTextBackgroundStyle.NONE) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Text(
                            text = bgStyle.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (bgStyle != VideoTextBackgroundStyle.NONE) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }

                if (text.contains('\n')) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(38.dp)
                            .bounceClick {
                                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                alignment = alignment.next()
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (alignment) {
                                    VideoTextAlignment.START -> "L"
                                    VideoTextAlignment.CENTER -> "C"
                                    VideoTextAlignment.END -> "R"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (initialItem != null && onDelete != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .size(38.dp)
                            .bounceClick { onDelete(initialItem.id) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FontIcon(
                                unicode = FontIcons.Delete,
                                contentDescription = "Delete caption",
                                size = 18.sp,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = if (text.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .height(40.dp)
                    .then(
                        if (text.isNotBlank()) {
                            Modifier.bounceClick {
                                val trimmed = text.trim()
                                val result = (initialItem ?: VideoTextOverlayItem(
                                    id = System.currentTimeMillis(),
                                    text = trimmed,
                                    startMs = 0L,
                                    endMs = durationMs.coerceAtLeast(1000L)
                                )).copy(
                                    text = trimmed,
                                    fontStyle = fontStyle,
                                    colorArgb = colorArgb,
                                    sizeSp = sizeSp,
                                    hasBackgroundPill = bgStyle == VideoTextBackgroundStyle.PILL || bgStyle == VideoTextBackgroundStyle.SOLID,
                                    backgroundStyle = bgStyle,
                                    alignment = alignment
                                )
                                onConfirm(result)
                            }
                        } else Modifier
                    )
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (text.isNotBlank()) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        }
                    )
                }
            }
        }

        // Direct on-canvas borderless typing area (always centered to match live stage 1:1)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val containerModifier = when (bgStyle) {
                VideoTextBackgroundStyle.NONE -> Modifier.padding(8.dp)
                VideoTextBackgroundStyle.PILL -> Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDarkText) Color.White.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                VideoTextBackgroundStyle.SOLID -> Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDarkText) Color.White else Color(0xFF14161B))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                VideoTextBackgroundStyle.OUTLINE -> Modifier
                    .border(2.dp, if (isDarkText) Color.White else Color.Black, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            }

            Box(modifier = containerModifier) {
                if (text.isEmpty()) {
                    Text(
                        text = "Type something…",
                        style = TextStyle(
                            color = textColor.copy(alpha = 0.45f),
                            fontSize = sizeSp.sp,
                            fontFamily = fontFamily,
                            fontWeight = fontWeight,
                            textAlign = textAlign
                        )
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(
                        color = textColor,
                        fontSize = sizeSp.sp,
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        textAlign = textAlign
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.focusRequester(focusRequester)
                )
            }
        }

        // Bottom Keyboard-Docked Controls: Font styles + Color palette + Size slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Font styles row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoTextFontStyle.entries.forEach { style ->
                    val isSelected = style == fontStyle
                    Surface(
                        modifier = Modifier.bounceClick {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            fontStyle = style
                        },
                        shape = CircleShape,
                        color = if (isSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = style.label,
                            fontFamily = videoTextFontFamily(style),
                            fontWeight = videoTextFontWeight(style),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Color palette dots + compact Size slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TEXT_OVERLAY_PALETTE.forEach { c ->
                        val isSelected = c.toArgb() == colorArgb
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .then(
                                    if (isSelected) Modifier.border(2.dp, Color.White, CircleShape)
                                    else Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    colorArgb = c.toArgb()
                                }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${sizeSp.roundToInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Slider(
                        value = sizeSp,
                        onValueChange = { sizeSp = it },
                        valueRange = 16f..54f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.width(92.dp)
                    )
                }
            }
        }
    }
}

internal fun videoTextFontFamily(style: VideoTextFontStyle): FontFamily = when (style) {
    VideoTextFontStyle.SERIF -> FontFamily.Serif
    VideoTextFontStyle.MONO -> FontFamily.Monospace
    else -> FontFamily.SansSerif
}

internal fun videoTextFontWeight(style: VideoTextFontStyle): FontWeight = when (style) {
    VideoTextFontStyle.SANS_BOLD, VideoTextFontStyle.CONDENSED -> FontWeight.Bold
    else -> FontWeight.Normal
}

internal fun isColorDark(argb: Int): Boolean {
    val r = android.graphics.Color.red(argb)
    val g = android.graphics.Color.green(argb)
    val b = android.graphics.Color.blue(argb)
    return (0.299f * r + 0.587f * g + 0.114f * b) < 95f
}
