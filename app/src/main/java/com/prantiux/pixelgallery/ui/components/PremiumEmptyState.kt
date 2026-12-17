package com.prantiux.pixelgallery.ui.components

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.overlay.MorphPolygonShape
import com.prantiux.pixelgallery.ui.theme.expressiveHeadingFont
import kotlinx.coroutines.delay

enum class EmptyStateVariant {
    DEFAULT,
    PHOTOS,
    ALBUMS,
    ALBUM_DETAIL,
    SEARCH_NO_RESULTS,
    FAVORITES,
    RECYCLE_BIN,
    SECURE_VAULT,
    HIDDEN_ALBUMS
}

@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

internal data class ExpressiveMotionValues(
    val morphProgress: Float,
    val orbitAngle: Float,
    val bobOffset: Float,
    val sparklePulse: Float
)

@Composable
internal fun rememberExpressiveMotionValues(
    reducedMotion: Boolean,
    morphDurationMs: Int = 4200
): ExpressiveMotionValues {
    if (reducedMotion) {
        return ExpressiveMotionValues(
            morphProgress = 0.35f,
            orbitAngle = 0f,
            bobOffset = 0f,
            sparklePulse = 1f
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "expressive_vector_motion")
    val morphProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = morphDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shape_morph"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shape_orbit"
    )
    val bobOffset by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vector_bob"
    )
    val sparklePulse by infiniteTransition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_pulse"
    )

    return ExpressiveMotionValues(
        morphProgress = morphProgress,
        orbitAngle = orbitAngle,
        bobOffset = bobOffset,
        sparklePulse = sparklePulse
    )
}

@Composable
internal fun ExpressiveShapeStage(
    backdropStart: RoundedPolygon,
    backdropEnd: RoundedPolygon,
    accentStart: RoundedPolygon,
    accentEnd: RoundedPolygon,
    motion: ExpressiveMotionValues,
    stageSize: Dp = 212.dp,
    backdropColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f),
    accentColor: Color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
    content: @Composable BoxScope.() -> Unit
) {
    val backdropMorph = remember(backdropStart, backdropEnd) { Morph(backdropStart, backdropEnd) }
    val accentMorph = remember(accentStart, accentEnd) { Morph(accentStart, accentEnd) }

    Box(
        modifier = Modifier.size(stageSize),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(stageSize * 0.81f)
                .graphicsLayer {
                    rotationZ = motion.orbitAngle
                    val breathe = 0.96f + 0.04f * motion.morphProgress
                    scaleX = breathe
                    scaleY = breathe
                }
                .background(
                    color = backdropColor,
                    shape = MorphPolygonShape(backdropMorph, { motion.morphProgress })
                )
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 16.dp)
                .size(52.dp)
                .graphicsLayer {
                    rotationZ = -motion.orbitAngle * 0.6f
                    translationY = motion.bobOffset * 4.dp.toPx()
                }
                .background(
                    color = accentColor,
                    shape = MorphPolygonShape(accentMorph, { 1f - motion.morphProgress })
                )
        )

        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PremiumEmptyState(
    icon: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    variant: EmptyStateVariant = EmptyStateVariant.DEFAULT,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    var isVisible by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            delay(80)
            isVisible = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 480, easing = LinearOutSlowInEasing),
        label = "emptyStateAlpha"
    )

    val offsetY by animateDpAsState(
        targetValue = if (isVisible) 0.dp else 20.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "emptyStateOffsetY"
    )

    val motion = rememberExpressiveMotionValues(reducedMotion = reducedMotion)

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val (backdropStart, backdropEnd, accentStart, accentEnd) = remember(variant) {
        when (variant) {
            EmptyStateVariant.PHOTOS -> ShapePair(MaterialShapes.Cookie9Sided, MaterialShapes.Clover8Leaf, MaterialShapes.SoftBurst, MaterialShapes.Gem)
            EmptyStateVariant.ALBUMS -> ShapePair(MaterialShapes.SoftBurst, MaterialShapes.Pill, MaterialShapes.Clover8Leaf, MaterialShapes.Cookie6Sided)
            EmptyStateVariant.ALBUM_DETAIL -> ShapePair(MaterialShapes.Cookie9Sided, MaterialShapes.Pill, MaterialShapes.Gem, MaterialShapes.SoftBurst)
            EmptyStateVariant.SEARCH_NO_RESULTS -> ShapePair(MaterialShapes.Gem, MaterialShapes.Cookie6Sided, MaterialShapes.SoftBurst, MaterialShapes.Cookie4Sided)
            EmptyStateVariant.FAVORITES -> ShapePair(MaterialShapes.Cookie7Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Heart, MaterialShapes.SoftBurst)
            EmptyStateVariant.RECYCLE_BIN -> ShapePair(MaterialShapes.Pill, MaterialShapes.Cookie9Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Gem)
            EmptyStateVariant.SECURE_VAULT -> ShapePair(MaterialShapes.Cookie9Sided, MaterialShapes.Cookie4Sided, MaterialShapes.Gem, MaterialShapes.Cookie6Sided)
            EmptyStateVariant.HIDDEN_ALBUMS -> ShapePair(MaterialShapes.Cookie6Sided, MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst, MaterialShapes.Pill)
            EmptyStateVariant.DEFAULT -> ShapePair(MaterialShapes.Cookie9Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Gem, MaterialShapes.SoftBurst)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha
                this.translationY = offsetY.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp)
        ) {
            ExpressiveShapeStage(
                backdropStart = backdropStart,
                backdropEnd = backdropEnd,
                accentStart = accentStart,
                accentEnd = accentEnd,
                motion = motion
            ) {
                if (variant == EmptyStateVariant.DEFAULT) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawFourPointSparkle(
                            center = Offset(cx - 60.dp.toPx(), cy - 46.dp.toPx()),
                            radius = 10.dp.toPx() * motion.sparklePulse,
                            color = primary.copy(alpha = 0.8f)
                        )
                        drawFourPointSparkle(
                            center = Offset(cx + 58.dp.toPx(), cy + 44.dp.toPx()),
                            radius = 8.dp.toPx() * (1.8f - motion.sparklePulse),
                            color = tertiary.copy(alpha = 0.8f)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(84.dp)
                            .graphicsLayer { translationY = motion.bobOffset * 3.dp.toPx() },
                        shape = MaterialShapes.Cookie6Sided.toShape(),
                        color = secondaryContainer,
                        tonalElevation = 2.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FontIcon(
                                unicode = icon,
                                contentDescription = null,
                                size = 36.sp,
                                tint = primary
                            )
                        }
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val bobPx = motion.bobOffset * 5.dp.toPx()

                        when (variant) {
                            EmptyStateVariant.PHOTOS -> {
                                drawPhotoDeckVectors(
                                    centerX = cx,
                                    centerY = cy,
                                    bobPx = bobPx,
                                    primary = primary,
                                    primaryContainer = primaryContainer,
                                    secondaryContainer = secondaryContainer,
                                    tertiary = tertiary,
                                    surfaceHigh = surfaceHigh,
                                    surfaceHighest = surfaceHighest,
                                    outlineVariant = outlineVariant
                                )
                            }
                            EmptyStateVariant.ALBUMS -> {
                                // Back stacked folder card
                                rotate(degrees = -9f - motion.bobOffset * 2f, pivot = Offset(cx - 12.dp.toPx(), cy)) {
                                    val w = 94.dp.toPx()
                                    val h = 74.dp.toPx()
                                    drawRoundRect(
                                        color = surfaceHighest,
                                        topLeft = Offset(cx - w / 2f - 12.dp.toPx(), cy - h / 2f - 6.dp.toPx()),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                                    )
                                }
                                // Front folder deck card with folder tab notch
                                rotate(degrees = 4f + motion.bobOffset * 1.5f, pivot = Offset(cx, cy + bobPx * 0.5f)) {
                                    val w = 104.dp.toPx()
                                    val h = 78.dp.toPx()
                                    val left = cx - w / 2f + 6.dp.toPx()
                                    val top = cy - h / 2f + 6.dp.toPx() + bobPx * 0.5f
                                    drawRoundRect(
                                        color = primaryContainer.copy(alpha = 0.9f),
                                        topLeft = Offset(left + 8.dp.toPx(), top - 10.dp.toPx()),
                                        size = Size(38.dp.toPx(), 18.dp.toPx()),
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = surfaceHigh,
                                        topLeft = Offset(left, top),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = primary.copy(alpha = 0.3f),
                                        topLeft = Offset(left, top),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                                        style = Stroke(width = 1.75.dp.toPx())
                                    )
                                    // Two mini album preview tiles inside folder
                                    drawRoundRect(
                                        color = secondaryContainer,
                                        topLeft = Offset(left + 12.dp.toPx(), top + 14.dp.toPx()),
                                        size = Size(36.dp.toPx(), 46.dp.toPx()),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = tertiaryContainer,
                                        topLeft = Offset(left + 54.dp.toPx(), top + 14.dp.toPx()),
                                        size = Size(36.dp.toPx(), 21.dp.toPx()),
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = primaryContainer,
                                        topLeft = Offset(left + 54.dp.toPx(), top + 39.dp.toPx()),
                                        size = Size(36.dp.toPx(), 21.dp.toPx()),
                                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                    )
                                }
                            }
                            EmptyStateVariant.ALBUM_DETAIL -> {
                                // Outer album card with dashed empty placeholder slot
                                val w = 104.dp.toPx()
                                val h = 92.dp.toPx()
                                val left = cx - w / 2f
                                val top = cy - h / 2f + bobPx * 0.45f
                                drawRoundRect(
                                    color = surfaceHigh,
                                    topLeft = Offset(left, top),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                                )
                                val innerPad = 14.dp.toPx()
                                drawRoundRect(
                                    color = primary.copy(alpha = 0.55f),
                                    topLeft = Offset(left + innerPad, top + innerPad),
                                    size = Size(w - innerPad * 2f, h - innerPad * 2f),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    style = Stroke(
                                        width = 2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                    )
                                )
                                // Plus sign inside empty slot
                                val plusR = 11.dp.toPx()
                                val slotCy = top + h / 2f
                                drawLine(
                                    color = primary,
                                    start = Offset(cx - plusR, slotCy),
                                    end = Offset(cx + plusR, slotCy),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = primary,
                                    start = Offset(cx, slotCy - plusR),
                                    end = Offset(cx, slotCy + plusR),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            EmptyStateVariant.SEARCH_NO_RESULTS -> {
                                // Floating faint result card behind magnifying lens
                                rotate(degrees = -7f, pivot = Offset(cx, cy)) {
                                    val w = 96.dp.toPx()
                                    val h = 78.dp.toPx()
                                    drawRoundRect(
                                        color = surfaceHighest,
                                        topLeft = Offset(cx - w / 2f, cy - h / 2f + bobPx * 0.4f),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                                    )
                                }
                                // Gently tilting search lens with muted cross lines inside
                                rotate(degrees = motion.bobOffset * 5f, pivot = Offset(cx, cy)) {
                                    val lensCenter = Offset(cx - 4.dp.toPx(), cy - 4.dp.toPx())
                                    val r = 24.dp.toPx()
                                    drawCircle(
                                        color = surfaceHigh,
                                        radius = r,
                                        center = lensCenter
                                    )
                                    drawCircle(
                                        color = primary,
                                        radius = r,
                                        center = lensCenter,
                                        style = Stroke(width = 4.dp.toPx())
                                    )
                                    val crossR = 8.dp.toPx()
                                    drawLine(
                                        color = tertiary,
                                        start = Offset(lensCenter.x - crossR, lensCenter.y - crossR),
                                        end = Offset(lensCenter.x + crossR, lensCenter.y + crossR),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = tertiary,
                                        start = Offset(lensCenter.x + crossR, lensCenter.y - crossR),
                                        end = Offset(lensCenter.x - crossR, lensCenter.y + crossR),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    val handleStart = Offset(lensCenter.x + r * 0.71f, lensCenter.y + r * 0.71f)
                                    drawLine(
                                        color = primary,
                                        start = handleStart,
                                        end = Offset(handleStart.x + 16.dp.toPx(), handleStart.y + 16.dp.toPx()),
                                        strokeWidth = 5.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                            EmptyStateVariant.FAVORITES -> {
                                // Tilted photo card
                                rotate(degrees = -6f, pivot = Offset(cx, cy)) {
                                    val w = 94.dp.toPx()
                                    val h = 84.dp.toPx()
                                    drawRoundRect(
                                        color = surfaceHigh,
                                        topLeft = Offset(cx - w / 2f, cy - h / 2f + bobPx * 0.4f),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = primary.copy(alpha = 0.25f),
                                        topLeft = Offset(cx - w / 2f, cy - h / 2f + bobPx * 0.4f),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                                        style = Stroke(width = 1.75.dp.toPx())
                                    )
                                }
                                // Pulsing vector heart center
                                val heartScale = 0.94f + 0.08f * (motion.sparklePulse - 0.68f)
                                val hw = 42.dp.toPx() * heartScale
                                val hh = 38.dp.toPx() * heartScale
                                val hy = cy - hh * 0.42f + bobPx * 0.35f
                                val heartPath = Path().apply {
                                    moveTo(cx, hy + hh * 0.92f)
                                    cubicTo(cx - hw * 0.55f, hy + hh * 0.58f, cx - hw * 0.55f, hy, cx, hy + hh * 0.26f)
                                    cubicTo(cx + hw * 0.55f, hy, cx + hw * 0.55f, hy + hh * 0.58f, cx, hy + hh * 0.92f)
                                    close()
                                }
                                drawPath(path = heartPath, color = primaryContainer)
                                drawPath(
                                    path = heartPath,
                                    color = primary,
                                    style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
                                )
                            }
                            EmptyStateVariant.RECYCLE_BIN -> {
                                val binW = 54.dp.toPx()
                                val binH = 60.dp.toPx()
                                val binTop = cy - 14.dp.toPx() + bobPx * 0.3f
                                val binLeft = cx - binW / 2f
                                // Bin body
                                drawRoundRect(
                                    color = surfaceHigh,
                                    topLeft = Offset(binLeft, binTop),
                                    size = Size(binW, binH),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                                )
                                drawRoundRect(
                                    color = primary.copy(alpha = 0.7f),
                                    topLeft = Offset(binLeft, binTop),
                                    size = Size(binW, binH),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                                // Slats inside bin
                                val slatTop = binTop + 16.dp.toPx()
                                val slatBottom = binTop + binH - 14.dp.toPx()
                                listOf(-10.dp.toPx(), 0f, 10.dp.toPx()).forEach { dx ->
                                    drawLine(
                                        color = primary.copy(alpha = 0.65f),
                                        start = Offset(cx + dx, slatTop),
                                        end = Offset(cx + dx, slatBottom),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                                // Tilting lid
                                rotate(degrees = -5f + motion.bobOffset * 4f, pivot = Offset(binLeft, binTop - 8.dp.toPx())) {
                                    drawLine(
                                        color = primary,
                                        start = Offset(cx - 32.dp.toPx(), binTop - 8.dp.toPx()),
                                        end = Offset(cx + 32.dp.toPx(), binTop - 8.dp.toPx()),
                                        strokeWidth = 4.5.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    drawRoundRect(
                                        color = primary,
                                        topLeft = Offset(cx - 10.dp.toPx(), binTop - 16.dp.toPx()),
                                        size = Size(20.dp.toPx(), 8.dp.toPx()),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    )
                                }
                            }
                            EmptyStateVariant.SECURE_VAULT -> {
                                val vaultY = cy + bobPx * 0.4f
                                // Shield outline
                                val sw = 74.dp.toPx()
                                val sh = 86.dp.toPx()
                                val shieldTop = vaultY - sh / 2f
                                val shieldPath = Path().apply {
                                    moveTo(cx, shieldTop)
                                    lineTo(cx + sw * 0.48f, shieldTop + sh * 0.16f)
                                    quadraticTo(cx + sw * 0.50f, shieldTop + sh * 0.68f, cx, shieldTop + sh)
                                    quadraticTo(cx - sw * 0.50f, shieldTop + sh * 0.68f, cx - sw * 0.48f, shieldTop + sh * 0.16f)
                                    close()
                                }
                                drawPath(path = shieldPath, color = surfaceHigh)
                                drawPath(
                                    path = shieldPath,
                                    color = primary.copy(alpha = 0.75f),
                                    style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
                                )
                                // Padlock inside shield
                                val lockW = 28.dp.toPx()
                                val lockH = 22.dp.toPx()
                                val lockLeft = cx - lockW / 2f
                                val lockTop = vaultY - 4.dp.toPx()
                                drawArc(
                                    color = primary,
                                    startAngle = 180f,
                                    sweepAngle = 180f,
                                    useCenter = false,
                                    topLeft = Offset(cx - 9.dp.toPx(), lockTop - 14.dp.toPx()),
                                    size = Size(18.dp.toPx(), 20.dp.toPx()),
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawRoundRect(
                                    color = primaryContainer,
                                    topLeft = Offset(lockLeft, lockTop),
                                    size = Size(lockW, lockH),
                                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                                )
                                drawCircle(color = primary, radius = 3.dp.toPx(), center = Offset(cx, lockTop + lockH / 2f))
                            }
                            EmptyStateVariant.HIDDEN_ALBUMS -> {
                                // Privacy card + slashed eye vector motif
                                val cardW = 98.dp.toPx()
                                val cardH = 74.dp.toPx()
                                val top = cy - cardH / 2f + bobPx * 0.4f
                                drawRoundRect(
                                    color = surfaceHigh,
                                    topLeft = Offset(cx - cardW / 2f, top),
                                    size = Size(cardW, cardH),
                                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                                )
                                drawRoundRect(
                                    color = primary.copy(alpha = 0.25f),
                                    topLeft = Offset(cx - cardW / 2f, top),
                                    size = Size(cardW, cardH),
                                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                                    style = Stroke(width = 1.75.dp.toPx())
                                )
                                val eyeW = 48.dp.toPx()
                                val eyeY = cy + bobPx * 0.4f
                                val eyePath = Path().apply {
                                    moveTo(cx - eyeW / 2f, eyeY)
                                    quadraticTo(cx, eyeY - 22.dp.toPx(), cx + eyeW / 2f, eyeY)
                                    quadraticTo(cx, eyeY + 22.dp.toPx(), cx - eyeW / 2f, eyeY)
                                }
                                drawPath(path = eyePath, color = primary, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
                                drawCircle(color = primaryContainer, radius = 7.dp.toPx(), center = Offset(cx, eyeY))
                                drawLine(
                                    color = tertiary,
                                    start = Offset(cx - 20.dp.toPx(), eyeY + 18.dp.toPx()),
                                    end = Offset(cx + 20.dp.toPx(), eyeY - 18.dp.toPx()),
                                    strokeWidth = 3.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            EmptyStateVariant.DEFAULT -> Unit
                        }

                        // Consistent 4-point sparkles across tailored variants
                        drawFourPointSparkle(
                            center = Offset(cx - 64.dp.toPx(), cy - 46.dp.toPx()),
                            radius = 11.dp.toPx() * motion.sparklePulse,
                            color = primary.copy(alpha = 0.85f)
                        )
                        drawFourPointSparkle(
                            center = Offset(cx + 62.dp.toPx(), cy - 38.dp.toPx()),
                            radius = 8.5.dp.toPx() * (1.8f - motion.sparklePulse),
                            color = tertiary.copy(alpha = 0.85f)
                        )
                        drawFourPointSparkle(
                            center = Offset(cx - 52.dp.toPx(), cy + 52.dp.toPx()),
                            radius = 7.dp.toPx() * motion.sparklePulse,
                            color = onPrimaryContainer.copy(alpha = 0.55f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = expressiveHeadingFont,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 310.dp)
            )

            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onActionClick),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class ShapePair(
    val backdropStart: RoundedPolygon,
    val backdropEnd: RoundedPolygon,
    val accentStart: RoundedPolygon,
    val accentEnd: RoundedPolygon
)

internal fun DrawScope.drawPhotoDeckVectors(
    centerX: Float,
    centerY: Float,
    bobPx: Float,
    primary: Color,
    primaryContainer: Color,
    secondaryContainer: Color,
    tertiary: Color,
    surfaceHigh: Color,
    surfaceHighest: Color,
    outlineVariant: Color
) {
    rotate(degrees = -10f, pivot = Offset(centerX - 24.dp.toPx(), centerY - bobPx * 0.6f)) {
        val cardW = 76.dp.toPx()
        val cardH = 92.dp.toPx()
        val left = centerX - 58.dp.toPx()
        val top = centerY - cardH / 2f - 4.dp.toPx() - bobPx * 0.6f
        drawRoundRect(
            color = surfaceHighest,
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        )
        drawRoundRect(
            color = outlineVariant.copy(alpha = 0.55f),
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawCircle(
            color = tertiary.copy(alpha = 0.75f),
            radius = 7.dp.toPx(),
            center = Offset(left + 24.dp.toPx(), top + 28.dp.toPx())
        )
        val hillPath = Path().apply {
            moveTo(left + 10.dp.toPx(), top + cardH - 16.dp.toPx())
            lineTo(left + 32.dp.toPx(), top + 46.dp.toPx())
            lineTo(left + 48.dp.toPx(), top + 64.dp.toPx())
            lineTo(left + 58.dp.toPx(), top + 52.dp.toPx())
            lineTo(left + cardW - 10.dp.toPx(), top + cardH - 16.dp.toPx())
            close()
        }
        drawPath(hillPath, color = secondaryContainer)
    }

    rotate(degrees = 7f, pivot = Offset(centerX + 18.dp.toPx(), centerY + bobPx)) {
        val cardW = 92.dp.toPx()
        val cardH = 78.dp.toPx()
        val left = centerX - 18.dp.toPx()
        val top = centerY - cardH / 2f + 10.dp.toPx() + bobPx
        drawRoundRect(
            color = surfaceHigh,
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        )
        drawRoundRect(
            color = primary.copy(alpha = 0.25f),
            topLeft = Offset(left, top),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
            style = Stroke(width = 1.75.dp.toPx())
        )
        drawCircle(
            color = primary.copy(alpha = 0.7f),
            radius = 6.5.dp.toPx(),
            center = Offset(left + cardW - 22.dp.toPx(), top + 22.dp.toPx())
        )
        val mountainPath = Path().apply {
            moveTo(left + 10.dp.toPx(), top + cardH - 14.dp.toPx())
            lineTo(left + 36.dp.toPx(), top + 34.dp.toPx())
            lineTo(left + 56.dp.toPx(), top + 56.dp.toPx())
            lineTo(left + 68.dp.toPx(), top + 42.dp.toPx())
            lineTo(left + cardW - 10.dp.toPx(), top + cardH - 14.dp.toPx())
            close()
        }
        drawPath(mountainPath, color = primaryContainer)
    }
}

internal fun DrawScope.drawFourPointSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0f) return
    val inner = radius * 0.24f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
        quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
        quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
        quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}
