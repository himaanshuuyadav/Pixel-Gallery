package com.prantiux.pixelgallery.ui.icons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * Procedural Menu (Hamburger) to Close (X) icon that smoothly morphs
 * between three horizontal lines and a symmetrical cross with an organic 180-degree spin.
 */
@Composable
fun MenuToCloseIcon(
    isClose: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp),
    strokeWidth: Dp = 2.2.dp
) {
    val progress by animateFloatAsState(
        targetValue = if (isClose) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = 420f
        ),
        label = "menuToCloseMorph"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokePx = strokeWidth.toPx()

        // 180 degree rotation during morphing
        rotate(degrees = progress * 180f, pivot = Offset(cx, cy)) {
            val halfLenHamburger = w * 0.32f
            val halfLenCross = w * 0.28f
            val halfLen = lerp(halfLenHamburger, halfLenCross, progress)

            // Top bar: y from 0.27h to cy, angle from 0 to 45 deg
            val topY = lerp(h * 0.27f, cy, progress)
            val topAngle = progress * 45f
            rotate(degrees = topAngle, pivot = Offset(cx, topY)) {
                drawLine(
                    color = tint,
                    start = Offset(cx - halfLen, topY),
                    end = Offset(cx + halfLen, topY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            // Middle bar: shrinks in width and fades out
            val middleAlpha = (1f - progress * 1.8f).coerceIn(0f, 1f)
            if (middleAlpha > 0.01f) {
                val middleHalfLen = halfLenHamburger * (1f - progress).coerceIn(0f, 1f)
                drawLine(
                    color = tint.copy(alpha = tint.alpha * middleAlpha),
                    start = Offset(cx - middleHalfLen, cy),
                    end = Offset(cx + middleHalfLen, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            // Bottom bar: y from 0.73h to cy, angle from 0 to -45 deg
            val bottomY = lerp(h * 0.73f, cy, progress)
            val bottomAngle = progress * -45f
            rotate(degrees = bottomAngle, pivot = Offset(cx, bottomY)) {
                drawLine(
                    color = tint,
                    start = Offset(cx - halfLen, bottomY),
                    end = Offset(cx + halfLen, bottomY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
