package com.prantiux.pixelgallery.ui.screens.edit.editor.components.markup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.SupportiveLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import android.graphics.Color as AndroidColor

@Composable
fun AlphaBar(
    modifier: Modifier = Modifier,
    currentColor: Color,
    isSupportingPanel: Boolean,
    supportingBarSize: Dp = 48.dp,
    nonSupportingBarSize: Dp = 32.dp,
    enabled: Boolean = true,
    setColor: (Float) -> Unit,
) {
    val initialAlpha = remember(currentColor, enabled) {
        currentColor.alpha * if (enabled) 1f else 0.2f
    }
    val gradientColors = remember(currentColor) {
        listOf(
            currentColor.copy(alpha = 0f),
            currentColor.copy(alpha = 1f)
        )
    }
    GradientColorBar(
        modifier = modifier,
        gradientColors = gradientColors,
        normalizedValue = initialAlpha,
        isSupportingPanel = isSupportingPanel,
        supportingBarSize = supportingBarSize,
        nonSupportingBarSize = nonSupportingBarSize,
        enabled = enabled,
        onFractionChange = setColor
    )
}

@Composable
fun VibrancyBar(
    modifier: Modifier = Modifier,
    currentColor: Color,
    isSupportingPanel: Boolean,
    supportingBarSize: Dp = 48.dp,
    nonSupportingBarSize: Dp = 32.dp,
    enabled: Boolean = true,
    setColor: (Float) -> Unit,
) {
    val hsv = remember(currentColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(currentColor.toArgb(), it) }
    }
    val currentHue = hsv[0]
    val currentSaturation = hsv[1]
    val initialVibrancy = hsv[2]
    val currentAlpha = remember(currentColor, enabled) {
        currentColor.alpha * if (enabled) 1f else 0.2f
    }
    val gradientColors = remember(currentHue, currentSaturation, currentAlpha) {
        listOf(
            Color.hsv(currentHue, currentSaturation, 0f, currentAlpha),
            Color.hsv(currentHue, currentSaturation, 1f, currentAlpha)
        )
    }
    GradientColorBar(
        modifier = modifier,
        gradientColors = gradientColors,
        normalizedValue = initialVibrancy,
        isSupportingPanel = isSupportingPanel,
        supportingBarSize = supportingBarSize,
        nonSupportingBarSize = nonSupportingBarSize,
        enabled = enabled,
        onFractionChange = setColor
    )
}

@Composable
fun SaturationBar(
    modifier: Modifier = Modifier,
    currentColor: Color,
    isSupportingPanel: Boolean,
    supportingBarSize: Dp = 48.dp,
    nonSupportingBarSize: Dp = 32.dp,
    enabled: Boolean = true,
    setColor: (Float) -> Unit,
) {
    val hsv = remember(currentColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(currentColor.toArgb(), it) }
    }
    val currentHue = hsv[0]
    val initialSaturation = hsv[1]
    val currentAlpha = remember(currentColor, enabled) {
        currentColor.alpha * if (enabled) 1f else 0.2f
    }
    val gradientColors = remember(currentHue, currentAlpha) {
        listOf(
            Color.hsv(currentHue, 0f, 1f, currentAlpha),
            Color.hsv(currentHue, 1f, 1f, currentAlpha)
        )
    }
    GradientColorBar(
        modifier = modifier,
        gradientColors = gradientColors,
        normalizedValue = initialSaturation,
        isSupportingPanel = isSupportingPanel,
        supportingBarSize = supportingBarSize,
        nonSupportingBarSize = nonSupportingBarSize,
        enabled = enabled,
        onFractionChange = setColor
    )
}

@Composable
fun HSVColorBars(
    modifier: Modifier = Modifier,
    currentColor: Color,
    isSupportingPanel: Boolean,
    enabled: Boolean = true,
    onHueChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onVibrancyChange: (Float) -> Unit,
) {
    SupportiveLayout(
        modifier = modifier,
        isSupportingPanel = isSupportingPanel
    ) {
        HueBar(
            currentColor = currentColor,
            isSupportingPanel = isSupportingPanel,
            enabled = enabled,
            setColor = onHueChange
        )
        SaturationBar(
            currentColor = currentColor,
            isSupportingPanel = isSupportingPanel,
            enabled = enabled,
            setColor = onSaturationChange
        )
        VibrancyBar(
            currentColor = currentColor,
            isSupportingPanel = isSupportingPanel,
            enabled = enabled,
            setColor = onVibrancyChange
        )
    }
}

@Composable
fun HueBar(
    modifier: Modifier = Modifier,
    currentColor: Color,
    isSupportingPanel: Boolean,
    supportingBarSize: Dp = 48.dp,
    nonSupportingBarSize: Dp = 32.dp,
    enabled: Boolean = true,
    setColor: (Float) -> Unit
) {
    val hsv = remember(currentColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(currentColor.toArgb(), it) }
    }
    val initialHue = hsv[0]
    val currentSaturation = hsv[1]
    val vibrancy = hsv[2]
    val currentAlpha = remember(currentColor, enabled) {
        currentColor.alpha * if (enabled) 1f else 0.2f
    }
    val gradientColors = remember(currentSaturation, vibrancy, currentAlpha) {
        listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { hue ->
            Color.hsv(hue, currentSaturation, vibrancy, currentAlpha)
        }
    }
    GradientColorBar(
        modifier = modifier,
        gradientColors = gradientColors,
        normalizedValue = (initialHue / 360f).coerceIn(0f, 1f),
        isSupportingPanel = isSupportingPanel,
        supportingBarSize = supportingBarSize,
        nonSupportingBarSize = nonSupportingBarSize,
        enabled = enabled,
        onFractionChange = { fraction -> setColor(fraction * 360f) }
    )
}

@Composable
private fun GradientColorBar(
    modifier: Modifier = Modifier,
    gradientColors: List<Color>,
    normalizedValue: Float,
    isSupportingPanel: Boolean,
    supportingBarSize: Dp,
    nonSupportingBarSize: Dp,
    enabled: Boolean,
    onFractionChange: (Float) -> Unit
) {
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val pressOffset = remember { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier = modifier
            .then(
                if (isSupportingPanel) {
                    Modifier
                        .width(supportingBarSize)
                        .fillMaxHeight()
                } else {
                    Modifier
                        .height(nonSupportingBarSize)
                        .fillMaxWidth()
                }
            )
            .clip(RoundedCornerShape(20))
            .emitDragGesture(interactionSource)
    ) {
        val drawScopeSize = size
        if (drawScopeSize.width <= 0f || drawScopeSize.height <= 0f) return@Canvas

        val brush = if (isSupportingPanel) {
            Brush.verticalGradient(colors = gradientColors)
        } else {
            Brush.horizontalGradient(colors = gradientColors)
        }

        drawRoundRect(
            brush = brush,
            topLeft = Offset.Zero,
            size = drawScopeSize,
            cornerRadius = CornerRadius(20f, 20f)
        )

        val clampedValue = normalizedValue.coerceIn(0f, 1f)
        val initialOffset = if (isSupportingPanel) {
            clampedValue * drawScopeSize.height
        } else {
            clampedValue * drawScopeSize.width
        }
        pressOffset.value = if (isSupportingPanel) {
            Offset(0f, initialOffset)
        } else {
            Offset(initialOffset, 0f)
        }

        val axisLength = if (isSupportingPanel) drawScopeSize.height else drawScopeSize.width
        scope.collectForPress(interactionSource) { pressPosition ->
            val pressPos = (if (isSupportingPanel) pressPosition.y else pressPosition.x).coerceIn(0f, axisLength)
            pressOffset.value = if (isSupportingPanel) {
                Offset(0f, pressPos)
            } else {
                Offset(pressPos, 0f)
            }
            if (enabled && axisLength > 0f) {
                onFractionChange(pressPos / axisLength)
            }
        }

        if (enabled) {
            drawRoundRect(
                color = Color.White,
                topLeft = if (isSupportingPanel) {
                    Offset(0f, pressOffset.value.y - 8.dp.toPx())
                } else {
                    Offset(pressOffset.value.x - 8.dp.toPx(), 0f)
                },
                size = if (isSupportingPanel) {
                    Size(size.width, size.width / 3)
                } else {
                    Size(size.height / 3, size.height)
                },
                cornerRadius = CornerRadius(20f, 20f),
                style = Stroke(width = 3.dp.toPx())
            )
        }
    }
}

fun CoroutineScope.collectForPress(
    interactionSource: InteractionSource,
    setOffset: (Offset) -> Unit
) {
    launch {
        interactionSource.interactions.collect { interaction ->
            (interaction as? PressInteraction.Press)
                ?.pressPosition
                ?.let(setOffset)
        }
    }
}

private fun Modifier.emitDragGesture(
    interactionSource: MutableInteractionSource
): Modifier = composed {
    val scope = rememberCoroutineScope()
    pointerInput(Unit) {
        detectDragGestures { input, _ ->
            scope.launch {
                interactionSource.emit(PressInteraction.Press(input.position))
            }
        }
    }.clickable(interactionSource, null) {}
}
