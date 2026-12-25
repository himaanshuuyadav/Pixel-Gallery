@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.prantiux.pixelgallery.ui.screens.edit.video

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prantiux.pixelgallery.ui.components.AlbumTabAnimation
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.icons.MaterialSymbolsRounded
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.adjustment.SelectableItem
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.HorizontalScrubber
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.ExternalEditor
import com.prantiux.pixelgallery.ui.utils.bounceClick
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Active detail scrubber target inside the video editor, matching Photo Editor's
 * AdjustDetail flow (HorizontalScrubber + Close / Title / Done pills).
 */
sealed class VideoScrubberTarget(
    val title: String,
    val icon: String,
    val minValue: Float,
    val maxValue: Float,
    val defaultValue: Float,
    val allowNegative: Boolean
) {
    data class Adjust(val param: VideoAdjustParam) : VideoScrubberTarget(
        title = param.label,
        icon = param.iconUnicode(),
        minValue = param.min * 100f,
        maxValue = param.max * 100f,
        defaultValue = param.defaultValue * 100f,
        allowNegative = param.min < 0f
    )

    data object VideoVolume : VideoScrubberTarget(
        title = "Volume",
        icon = FontIcons.VolumeUp,
        minValue = 0f,
        maxValue = 200f,
        defaultValue = 100f,
        allowNegative = false
    )

    data object FadeIn : VideoScrubberTarget(
        title = "Fade In",
        icon = FontIcons.Waves,
        minValue = 0f,
        maxValue = 3000f,
        defaultValue = 0f,
        allowNegative = false
    )

    data object FadeOut : VideoScrubberTarget(
        title = "Fade Out",
        icon = FontIcons.Waves,
        minValue = 0f,
        maxValue = 3000f,
        defaultValue = 0f,
        allowNegative = false
    )

    data class Effect(val type: VideoEffectSliderType) : VideoScrubberTarget(
        title = type.label,
        icon = type.icon,
        minValue = 0f,
        maxValue = 100f,
        defaultValue = 0f,
        allowNegative = false
    )

    data class TextSize(val textId: Long) : VideoScrubberTarget(
        title = "Text Size",
        icon = FontIcons.TextFields,
        minValue = 16f,
        maxValue = 54f,
        defaultValue = 28f,
        allowNegative = false
    )
}

enum class VideoEffectSliderType(val label: String, val icon: String) {
    VIGNETTE("Vignette", FontIcons.Vignette),
    BLUR("Blur", FontIcons.BlurOn),
    GRAIN("Grain", FontIcons.Texture),
    GLITCH("Glitch", FontIcons.AutoAwesome)
}

private fun VideoAdjustParam.iconUnicode(): String = when (this) {
    VideoAdjustParam.BRIGHTNESS -> FontIcons.Brightness5
    VideoAdjustParam.CONTRAST -> FontIcons.Contrast
    VideoAdjustParam.SATURATION -> FontIcons.InvertColors
    VideoAdjustParam.EXPOSURE -> FontIcons.WbSunny
    VideoAdjustParam.WARMTH -> FontIcons.Thermostat
    VideoAdjustParam.TINT -> FontIcons.ColorLens
    VideoAdjustParam.HIGHLIGHTS -> FontIcons.BrightnessHigh
    VideoAdjustParam.SHADOWS -> FontIcons.BrightnessLow
    VideoAdjustParam.SHARPNESS -> FontIcons.Details
}

/**
 * Exact Photo Editor tab bar replica using [AlbumTabAnimation] with text-only pills,
 * haptic feedback, and auto-scroll.
 */
@Composable
fun VideoEditorTabSelector(
    selectedTab: VideoEditorTab,
    onTabSelected: (VideoEditorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = VideoEditorTab.entries
    val scrollState = rememberScrollState()
    val view = LocalView.current

    LaunchedEffect(selectedTab) {
        val index = tabs.indexOf(selectedTab)
        if (index >= 0) {
            val targetPx = (index * 84 * 2.3f).toInt()
            scrollState.animateScrollTo(targetPx.coerceAtMost(scrollState.maxValue))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = tab == selectedTab
            val textColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "videoTabText"
            )
            AlbumTabAnimation(
                index = index,
                selectedIndex = tabs.indexOf(selectedTab),
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedColor = Color.Transparent,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onTabSelected(tab)
                }
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor
                )
            }
        }
    }
}

/**
 * Reuses the Photo Editor's exact [HorizontalScrubber] + bottom Cancel/Title/Done row.
 */
@Composable
fun VideoDetailScrubberBar(
    target: VideoScrubberTarget,
    currentScrubbedValue: Float,
    displayValue: (Float) -> String,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalScrubber(
            modifier = Modifier,
            sharedTransitionKey = target.title,
            icon = target.icon,
            minValue = target.minValue,
            maxValue = target.maxValue,
            defaultValue = target.defaultValue,
            allowNegative = target.allowNegative,
            currentValue = currentScrubbedValue,
            displayValue = displayValue,
            onReset = onReset,
            onValueChanged = { _, newValue -> onValueChange(newValue) }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 10.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onCancel,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(width = 64.dp, height = 48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = FontIcons.Close,
                        fontFamily = MaterialSymbolsRounded,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = target.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                onClick = onDone,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(width = 64.dp, height = 48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = FontIcons.Check,
                        fontFamily = MaterialSymbolsRounded,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

private enum class TrimmerDragMode { NONE, LEFT_HANDLE, RIGHT_HANDLE, PLAYHEAD }

/**
 * Google Photos Material 3 Expressive trimmer:
 * - Idle top bar: Play/Pause (left), [Camera + Current / Total] pill (center), Mute (right)
 * - Dragging top bar: Dotted ruler with start/mid/end times + floating primary time bubble
 * - Filmstrip capsule: Dimmed outside regions, rounded primary handles with grip bar & chevron,
 *   and an unclipped tall white playhead line extending smoothly above & below the filmstrip.
 */
@Composable
fun VideoMiniTrimmer(
    thumbnails: List<ImageBitmap>,
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    currentPositionMs: Long,
    isPlaying: Boolean,
    isMuted: Boolean,
    musicTitle: String?,
    onTogglePlay: () -> Unit,
    onToggleMute: () -> Unit,
    onGrabStillFrame: () -> Unit,
    onResetTrim: () -> Unit = {},
    onDragStart: () -> Unit = {},
    onScrub: (Long, Boolean) -> Unit,
    onTrimPreview: (Long, Long, Long) -> Unit,
    onTrimCommit: (Long, Long, Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(500L)
    val minClipMs = 500L.coerceAtMost(safeDuration)
    val haptic = LocalHapticFeedback.current
    val isTrimmed = trimStartMs > 20L || trimEndMs < (safeDuration - 20L)
    var lastHitBoundary by remember { mutableStateOf(false) }
    var lastSnappedToPlayhead by remember { mutableStateOf(false) }
    var anchorPlayheadMs by remember { mutableStateOf(0L) }

    var dragMode by remember { mutableStateOf(TrimmerDragMode.NONE) }
    var dragActiveMs by remember { mutableStateOf(0L) }
    var dragStartInitialMs by remember { mutableStateOf(0L) }
    var dragEndInitialMs by remember { mutableStateOf(safeDuration) }
    var localStartMs by remember { mutableStateOf(trimStartMs) }
    var localEndMs by remember { mutableStateOf(trimEndMs) }

    val displayStartMs = if (dragMode == TrimmerDragMode.LEFT_HANDLE) localStartMs else trimStartMs
    val displayEndMs = if (dragMode == TrimmerDragMode.RIGHT_HANDLE) localEndMs else trimEndMs
    val displayPlayMs = when (dragMode) {
        TrimmerDragMode.LEFT_HANDLE -> localStartMs
        TrimmerDragMode.RIGHT_HANDLE -> localEndMs
        TrimmerDragMode.PLAYHEAD -> dragActiveMs
        TrimmerDragMode.NONE -> currentPositionMs
    }.coerceIn(0L, safeDuration)

    val startFrac = (displayStartMs.toFloat() / safeDuration).coerceIn(0f, 1f)
    val endFrac = (displayEndMs.toFloat() / safeDuration).coerceIn(startFrac, 1f)
    val playFrac = (displayPlayMs.toFloat() / safeDuration).coerceIn(startFrac, endFrac)

    val currentStartState by rememberUpdatedState(trimStartMs)
    val currentEndState by rememberUpdatedState(trimEndMs)
    val currentPlayheadState by rememberUpdatedState(currentPositionMs)
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val scrimColor = Color.Black.copy(alpha = 0.62f)
    val handleWidth = 20.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top row: crossfades cleanly between Idle controls and Dragging time ruler
        AnimatedContent(
            targetState = dragMode != TrimmerDragMode.NONE,
            transitionSpec = { fadeIn(tween(130)) togetherWith fadeOut(tween(100)) },
            label = "TrimmerTopBar"
        ) { isDragging ->
            if (isDragging) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val widthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
                    val handlePx = with(LocalDensity.current) { handleWidth.toPx() }
                    val usablePx = (widthPx - handlePx * 2f).coerceAtLeast(1f)
                    val bubbleWidthDp = 58.dp
                    val bubbleWidthPx = with(LocalDensity.current) { bubbleWidthDp.toPx() }
                    val activeFrac = (dragActiveMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                    val anchorCenterX = handlePx + activeFrac * usablePx
                    val bubbleOffsetX = (anchorCenterX - bubbleWidthPx / 2f)
                        .coerceIn(0f, (widthPx - bubbleWidthPx).coerceAtLeast(0f))

                    // Ruler ticks + start/mid/end labels
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTimeCompact(0L),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                        Text(
                            text = formatTimeCompact(safeDuration / 2L),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                        Text(
                            text = formatTimeCompact(safeDuration),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }

                    // Floating primary time pill following the active handle / playhead
                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(bubbleOffsetX.roundToInt(), 0) }
                            .width(bubbleWidthDp)
                            .height(32.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = primaryColor
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = formatTimeCompact(dragActiveMs),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = onPrimaryColor
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick { onTogglePlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        FontIcon(
                            unicode = if (isPlaying) FontIcons.Pause else FontIcons.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            size = 26.sp,
                            filled = true,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Center Google Photos-style [Camera Icon | 00:19 / 00:19] pill
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .bounceClick { onGrabStillFrame() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FontIcon(
                                unicode = FontIcons.PhotoCamera,
                                contentDescription = "Save still frame",
                                size = 18.sp,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatTimePadded(displayPlayMs),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "/ ${formatTimePadded(displayEndMs - displayStartMs)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isTrimmed) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .bounceClick { onResetTrim() },
                                contentAlignment = Alignment.Center
                            ) {
                                FontIcon(
                                    unicode = FontIcons.Refresh,
                                    contentDescription = "Reset trim",
                                    size = 19.sp,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .bounceClick { onToggleMute() },
                            contentAlignment = Alignment.Center
                        ) {
                            FontIcon(
                                unicode = if (isMuted) FontIcons.VolumeOff else FontIcons.VolumeUp,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                size = 23.sp,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Filmstrip Capsule + Unclipped Playhead + Rounded Handles
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(60.dp),
            contentAlignment = Alignment.Center
        ) {
            val widthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
            val handlePx = with(LocalDensity.current) { handleWidth.toPx() }
            val snapThresholdPx = with(LocalDensity.current) { 10.dp.toPx() }
            val barHeight = 46.dp
            val innerUsableWidthPx = (widthPx - handlePx * 2f).coerceAtLeast(1f)

            // Inner clipped filmstrip capsule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .pointerInput(safeDuration) {
                        detectTapGestures { offset ->
                            val rawFrac = ((offset.x - handlePx) / innerUsableWidthPx).coerceIn(0f, 1f)
                            val targetMs = (rawFrac * safeDuration).toLong().coerceIn(currentStartState, currentEndState)
                            onScrub(targetMs, false)
                        }
                    }
                    .pointerInput(safeDuration) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val rawFrac = ((startOffset.x - handlePx) / innerUsableWidthPx).coerceIn(0f, 1f)
                                val touchMs = (rawFrac * safeDuration).toLong()
                                val startCenterPx = handlePx + (currentStartState.toFloat() / safeDuration) * usableLeftRightPx(innerUsableWidthPx) - handlePx / 2f
                                val endCenterPx = handlePx + (currentEndState.toFloat() / safeDuration) * usableLeftRightPx(innerUsableWidthPx) + handlePx / 2f
                                val hitRadiusPx = handlePx * 1.85f
                                val distStart = kotlin.math.abs(startOffset.x - startCenterPx)
                                val distEnd = kotlin.math.abs(startOffset.x - endCenterPx)
                                lastHitBoundary = false
                                lastSnappedToPlayhead = false
                                anchorPlayheadMs = currentPlayheadState.coerceIn(0L, safeDuration)
                                onDragStart()
                                dragMode = when {
                                    distStart <= hitRadiusPx && distEnd <= hitRadiusPx -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (distStart <= distEnd) {
                                            dragStartInitialMs = currentStartState
                                            localStartMs = currentStartState
                                            dragActiveMs = currentStartState
                                            TrimmerDragMode.LEFT_HANDLE
                                        } else {
                                            dragEndInitialMs = currentEndState
                                            localEndMs = currentEndState
                                            dragActiveMs = currentEndState
                                            TrimmerDragMode.RIGHT_HANDLE
                                        }
                                    }
                                    distStart <= hitRadiusPx -> {
                                        dragStartInitialMs = currentStartState
                                        localStartMs = currentStartState
                                        dragActiveMs = currentStartState
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        TrimmerDragMode.LEFT_HANDLE
                                    }
                                    distEnd <= hitRadiusPx -> {
                                        dragEndInitialMs = currentEndState
                                        localEndMs = currentEndState
                                        dragActiveMs = currentEndState
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        TrimmerDragMode.RIGHT_HANDLE
                                    }
                                    else -> {
                                        dragActiveMs = touchMs.coerceIn(currentStartState, currentEndState)
                                        onScrub(dragActiveMs, true)
                                        TrimmerDragMode.PLAYHEAD
                                    }
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val rawFrac = ((change.position.x - handlePx) / innerUsableWidthPx).coerceIn(0f, 1f)
                                val targetMs = (rawFrac * safeDuration).toLong()
                                val snapWindowMs = ((snapThresholdPx / innerUsableWidthPx) * safeDuration).toLong().coerceAtLeast(80L)
                                when (dragMode) {
                                    TrimmerDragMode.LEFT_HANDLE -> {
                                        val maxStart = currentEndState - minClipMs
                                        val rawClamped = targetMs.coerceIn(0L, maxStart)
                                        val canSnap = anchorPlayheadMs in 1L until maxStart
                                        val snapPlayhead = canSnap && kotlin.math.abs(rawClamped - anchorPlayheadMs) <= snapWindowMs
                                        val clamped = if (snapPlayhead) anchorPlayheadMs else rawClamped
                                        val atBoundary = clamped == 0L || clamped == maxStart
                                        if ((snapPlayhead && !lastSnappedToPlayhead) || (atBoundary && !lastHitBoundary)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastSnappedToPlayhead = snapPlayhead
                                        lastHitBoundary = atBoundary
                                        localStartMs = clamped
                                        dragActiveMs = localStartMs
                                        onTrimPreview(localStartMs, currentEndState, localStartMs)
                                    }
                                    TrimmerDragMode.RIGHT_HANDLE -> {
                                        val minEnd = currentStartState + minClipMs
                                        val rawClamped = targetMs.coerceIn(minEnd, safeDuration)
                                        val canSnap = anchorPlayheadMs in (minEnd + 1L) until safeDuration
                                        val snapPlayhead = canSnap && kotlin.math.abs(rawClamped - anchorPlayheadMs) <= snapWindowMs
                                        val clamped = if (snapPlayhead) anchorPlayheadMs else rawClamped
                                        val atBoundary = clamped == minEnd || clamped == safeDuration
                                        if ((snapPlayhead && !lastSnappedToPlayhead) || (atBoundary && !lastHitBoundary)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastSnappedToPlayhead = snapPlayhead
                                        lastHitBoundary = atBoundary
                                        localEndMs = clamped
                                        dragActiveMs = localEndMs
                                        onTrimPreview(currentStartState, localEndMs, localEndMs)
                                    }
                                    TrimmerDragMode.PLAYHEAD -> {
                                        dragActiveMs = targetMs.coerceIn(currentStartState, currentEndState)
                                        onScrub(dragActiveMs, true)
                                    }
                                    TrimmerDragMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                when (dragMode) {
                                    TrimmerDragMode.LEFT_HANDLE -> {
                                        onTrimCommit(dragStartInitialMs, currentEndState, localStartMs, currentEndState)
                                    }
                                    TrimmerDragMode.RIGHT_HANDLE -> {
                                        onTrimCommit(currentStartState, dragEndInitialMs, currentStartState, localEndMs)
                                    }
                                    TrimmerDragMode.PLAYHEAD -> {
                                        onScrub(dragActiveMs, false)
                                    }
                                    TrimmerDragMode.NONE -> Unit
                                }
                                dragMode = TrimmerDragMode.NONE
                            },
                            onDragCancel = {
                                when (dragMode) {
                                    TrimmerDragMode.LEFT_HANDLE -> onTrimPreview(dragStartInitialMs, currentEndState, dragStartInitialMs)
                                    TrimmerDragMode.RIGHT_HANDLE -> onTrimPreview(currentStartState, dragEndInitialMs, dragEndInitialMs)
                                    TrimmerDragMode.PLAYHEAD -> onScrub(dragActiveMs, false)
                                    TrimmerDragMode.NONE -> Unit
                                }
                                dragMode = TrimmerDragMode.NONE
                            }
                        )
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = handleWidth)
                ) {
                    if (thumbnails.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                    } else {
                        thumbnails.forEach { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // Dimmed trimmed-out areas + Google Photos rounded primary bracket & handles
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val leftInnerX = handlePx + startFrac * innerUsableWidthPx
                    val rightInnerX = handlePx + endFrac * innerUsableWidthPx
                    val outerLeftX = (leftInnerX - handlePx).coerceAtLeast(0f)
                    val outerRightX = (rightInnerX + handlePx).coerceAtMost(size.width)
                    val strokeThick = 3.dp.toPx()

                    // Dimmed regions outside active selection (extend under rounded handles so curved outer corners have zero untinted gaps)
                    if (leftInnerX > 0f) {
                        drawRect(color = scrimColor, topLeft = Offset.Zero, size = Size(leftInnerX, size.height))
                    }
                    if (rightInnerX < size.width) {
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(rightInnerX, 0f),
                            size = Size(size.width - rightInnerX, size.height)
                        )
                    }

                    // Top & bottom connecting bracket bars
                    drawRect(
                        color = primaryColor,
                        topLeft = Offset(leftInnerX - 2f, 0f),
                        size = Size((rightInnerX - leftInnerX + 4f).coerceAtLeast(0f), strokeThick)
                    )
                    drawRect(
                        color = primaryColor,
                        topLeft = Offset(leftInnerX - 2f, size.height - strokeThick),
                        size = Size((rightInnerX - leftInnerX + 4f).coerceAtLeast(0f), strokeThick)
                    )

                    // Left rounded primary pill handle
                    val cornerRad = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    val leftHandlePath = Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = outerLeftX,
                                top = 0f,
                                right = leftInnerX + 2f,
                                bottom = size.height,
                                topLeftCornerRadius = cornerRad,
                                bottomLeftCornerRadius = cornerRad,
                                topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                                bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero
                            )
                        )
                    }
                    drawPath(leftHandlePath, color = primaryColor)

                    // Grip vertical bar inside left handle
                    val lgx = outerLeftX + (handlePx * 0.48f)
                    drawLine(
                        color = onPrimaryColor.copy(alpha = 0.85f),
                        start = Offset(lgx, size.height * 0.28f),
                        end = Offset(lgx, size.height * 0.72f),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Right rounded primary pill handle
                    val rightHandlePath = Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = rightInnerX - 2f,
                                top = 0f,
                                right = outerRightX,
                                bottom = size.height,
                                topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                                bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                                topRightCornerRadius = cornerRad,
                                bottomRightCornerRadius = cornerRad
                            )
                        )
                    }
                    drawPath(rightHandlePath, color = primaryColor)

                    // Crisp right chevron '>' inside right handle (matches Google Photos!)
                    val rcx = rightInnerX + (handlePx * 0.52f)
                    val chevronW = 4.dp.toPx()
                    val chevronH = 7.dp.toPx()
                    val chevronPath = Path().apply {
                        moveTo(rcx - chevronW * 0.55f, size.height * 0.5f - chevronH)
                        lineTo(rcx + chevronW * 0.55f, size.height * 0.5f)
                        lineTo(rcx - chevronW * 0.55f, size.height * 0.5f + chevronH)
                    }
                    drawPath(
                        path = chevronPath,
                        color = onPrimaryColor.copy(alpha = 0.9f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            // Unclipped tall white playhead line extending cleanly above & below the filmstrip
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Subtle ghost anchor marker at the playhead position while dragging a trim handle
                if (dragMode == TrimmerDragMode.LEFT_HANDLE || dragMode == TrimmerDragMode.RIGHT_HANDLE) {
                    val anchorFrac = (anchorPlayheadMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                    val anchorX = (handlePx + anchorFrac * innerUsableWidthPx).coerceIn(handlePx, size.width - handlePx)
                    drawLine(
                        color = if (lastSnappedToPlayhead) primaryColor else Color.White.copy(alpha = 0.42f),
                        start = Offset(anchorX, 2.dp.toPx()),
                        end = Offset(anchorX, size.height - 2.dp.toPx()),
                        strokeWidth = if (lastSnappedToPlayhead) 2.5.dp.toPx() else 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val playX = (handlePx + playFrac * innerUsableWidthPx).coerceIn(handlePx, size.width - handlePx)
                drawLine(
                    color = Color.Black.copy(alpha = 0.35f),
                    start = Offset(playX, 1.dp.toPx()),
                    end = Offset(playX, size.height - 1.dp.toPx()),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(playX, 1.dp.toPx()),
                    end = Offset(playX, size.height - 1.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        if (musicTitle != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FontIcon(
                    unicode = FontIcons.MusicNote,
                    contentDescription = null,
                    size = 12.sp,
                    tint = primaryColor
                )
                Text(
                    text = musicTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun usableLeftRightPx(innerWidthPx: Float): Float = innerWidthPx

/**
 * Minimal, transparent playback bar shown above the tool row on non-Trim tabs:
 * no background pill and a sleek thin slider with a compact circular thumb.
 */
@Composable
fun VideoPreviewOverlayControls(
    isPlaying: Boolean,
    currentPositionMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    onTogglePlay: () -> Unit,
    onScrub: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeStart = trimStartMs.coerceAtLeast(0L)
    val safeEnd = trimEndMs.coerceAtLeast(safeStart + 100L)
    val clipDuration = (safeEnd - safeStart).coerceAtLeast(100L)
    val relPos = (currentPositionMs - safeStart).coerceIn(0L, clipDuration)
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val displayFrac = if (isDraggingSlider) dragFraction else (relPos.toFloat() / clipDuration.toFloat()).coerceIn(0f, 1f)
    val displayMs = (safeStart + (displayFrac * clipDuration).toLong()).coerceIn(safeStart, safeEnd)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .bounceClick { onTogglePlay() },
            contentAlignment = Alignment.Center
        ) {
            FontIcon(
                unicode = if (isPlaying) FontIcons.Pause else FontIcons.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                size = 20.sp,
                filled = true,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        // Thin custom seek bar (3dp track, 10dp thumb) with comfortable touch target
        Box(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .pointerInput(safeStart, safeEnd) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onScrub((safeStart + (frac * clipDuration).toLong()).coerceIn(safeStart, safeEnd), false)
                    }
                }
                .pointerInput(safeStart, safeEnd) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDraggingSlider = true
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            dragFraction = frac
                            onScrub((safeStart + (frac * clipDuration).toLong()).coerceIn(safeStart, safeEnd), true)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            dragFraction = frac
                            onScrub((safeStart + (frac * clipDuration).toLong()).coerceIn(safeStart, safeEnd), true)
                        },
                        onDragEnd = {
                            val target = (safeStart + (dragFraction * clipDuration).toLong()).coerceIn(safeStart, safeEnd)
                            isDraggingSlider = false
                            onScrub(target, false)
                        },
                        onDragCancel = {
                            isDraggingSlider = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val trackH = 3.dp.toPx()
                val cy = size.height * 0.5f
                val thumbR = (if (isDraggingSlider) 6.dp else 5.dp).toPx()
                val trackStart = thumbR
                val trackEnd = (size.width - thumbR).coerceAtLeast(trackStart)
                val thumbX = trackStart + (trackEnd - trackStart) * displayFrac

                drawLine(
                    color = inactiveColor,
                    start = Offset(trackStart, cy),
                    end = Offset(trackEnd, cy),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = activeColor,
                    start = Offset(trackStart, cy),
                    end = Offset(thumbX, cy),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = activeColor,
                    radius = thumbR,
                    center = Offset(thumbX, cy)
                )
            }
        }

        Text(
            text = "${formatTimeCompact((displayMs - safeStart).coerceAtLeast(0L))} / ${formatTimeCompact(clipDuration)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 4.dp)
        )
    }
}

private fun formatTimeCompact(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun formatTimePrecise(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (safe % 1000L) / 100L
    return String.format(Locale.US, "%d:%02d.%d", mins, secs, tenths)
}

private fun formatTimePadded(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private enum class CropDragHandle { NONE, LT, RT, LB, RB, LEFT, RIGHT, TOP, BOTTOM, MOVE }

/**
 * Unified-gesture crop overlay styled after the Photo Editor's ImageCropper:
 * - Single [awaitEachGesture] owns ALL touches: corners/edges ALWAYS consume & drag
 *   without ever accidentally triggering video play/pause.
 * - Clean middle taps invoke [onVideoTap] (play/pause).
 * - Uses Photo Editor's tertiary L-bracket handles, edge bars, grid, and #D9000000 scrim.
 */
@Composable
fun VideoCropOverlay(
    cropSpec: VideoCropSpec,
    sourceWidth: Int,
    sourceHeight: Int,
    showGrid: Boolean = true,
    isActivelyCropping: Boolean = false,
    onCropInteractionStart: () -> Unit = {},
    onCropPreview: (VideoCropSpec) -> Unit,
    onCropCommit: (VideoCropSpec, VideoCropSpec) -> Unit,
    onVideoTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latestSpec by rememberUpdatedState(cropSpec)
    val latestOnStart by rememberUpdatedState(onCropInteractionStart)
    val latestOnPreview by rememberUpdatedState(onCropPreview)
    val latestOnCommit by rememberUpdatedState(onCropCommit)
    val latestOnVideoTap by rememberUpdatedState(onVideoTap)

    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val scrimAlpha = if (isActivelyCropping) 0.55f else 0.30f
    val baseAspect = (sourceWidth.toFloat() / sourceHeight.coerceAtLeast(1)).coerceIn(0.2f, 5f)

    BoxWithConstraints(modifier = modifier) {
        val wPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
        val hPx = with(LocalDensity.current) { maxHeight.toPx().coerceAtLeast(1f) }
        val cornerHitPx = with(LocalDensity.current) { 46.dp.toPx() }
        val edgeHitPx = with(LocalDensity.current) { 28.dp.toPx() }
        val touchSlop = with(LocalDensity.current) { 8.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(wPx, hPx, baseAspect) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val cur = latestSpec
                        val l = cur.left * wPx
                        val t = cur.top * hPx
                        val r = cur.right * wPx
                        val b = cur.bottom * hPx
                        val px = down.position.x
                        val py = down.position.y

                        fun dist(ax: Float, ay: Float): Float = kotlin.math.hypot(px - ax, py - ay)

                        val handle = when {
                            dist(l, t) <= cornerHitPx -> CropDragHandle.LT
                            dist(r, t) <= cornerHitPx -> CropDragHandle.RT
                            dist(l, b) <= cornerHitPx -> CropDragHandle.LB
                            dist(r, b) <= cornerHitPx -> CropDragHandle.RB
                            py in t..b && abs(px - l) <= edgeHitPx -> CropDragHandle.LEFT
                            py in t..b && abs(px - r) <= edgeHitPx -> CropDragHandle.RIGHT
                            px in l..r && abs(py - t) <= edgeHitPx -> CropDragHandle.TOP
                            px in l..r && abs(py - b) <= edgeHitPx -> CropDragHandle.BOTTOM
                            px in l..r && py in t..b && (cur.left > 0.002f || cur.top > 0.002f || cur.right < 0.998f || cur.bottom < 0.998f) -> CropDragHandle.MOVE
                            else -> CropDragHandle.NONE
                        }

                        if (handle == CropDragHandle.NONE) {
                            // Wait for release; treat clean short tap in center as play/pause
                            var dragged = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (kotlin.math.hypot(ch.position.x - px, ch.position.y - py) > touchSlop) {
                                    dragged = true
                                }
                                if (!ch.pressed) {
                                    if (!dragged) latestOnVideoTap()
                                    break
                                }
                            }
                            return@awaitEachGesture
                        }

                        // For MOVE inside the crop rect, distinguish short tap (play/pause) from actual pan
                        val dragBefore = latestSpec
                        var startedMove = handle != CropDragHandle.MOVE
                        if (startedMove) {
                            down.consume()
                            latestOnStart()
                        }

                        var lastPos = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                if (startedMove) {
                                    latestOnCommit(dragBefore, latestSpec)
                                } else {
                                    latestOnVideoTap()
                                }
                                break
                            }
                            if (!startedMove) {
                                if (kotlin.math.hypot(ch.position.x - px, ch.position.y - py) > touchSlop) {
                                    startedMove = true
                                    lastPos = ch.position
                                    latestOnStart()
                                }
                                continue
                            }
                            val dx = (ch.position.x - lastPos.x) / wPx
                            val dy = (ch.position.y - lastPos.y) / hPx
                            lastPos = ch.position
                            ch.consume()

                            if (dx == 0f && dy == 0f) continue
                            val minSpan = 0.16f
                            val s = latestSpec
                            if (handle == CropDragHandle.MOVE) {
                                val cw = s.right - s.left
                                val chSpan = s.bottom - s.top
                                val newL = (s.left + dx).coerceIn(0f, (1f - cw).coerceAtLeast(0f))
                                val newT = (s.top + dy).coerceIn(0f, (1f - chSpan).coerceAtLeast(0f))
                                latestOnPreview(s.copy(left = newL, top = newT, right = newL + cw, bottom = newT + chSpan))
                                continue
                            }
                            val lockedRatio = s.aspectPreset.ratio
                            val next = if (lockedRatio == null) {
                                when (handle) {
                                    CropDragHandle.LT -> s.copy(
                                        left = (s.left + dx).coerceIn(0f, s.right - minSpan),
                                        top = (s.top + dy).coerceIn(0f, s.bottom - minSpan)
                                    )
                                    CropDragHandle.RT -> s.copy(
                                        right = (s.right + dx).coerceIn(s.left + minSpan, 1f),
                                        top = (s.top + dy).coerceIn(0f, s.bottom - minSpan)
                                    )
                                    CropDragHandle.LB -> s.copy(
                                        left = (s.left + dx).coerceIn(0f, s.right - minSpan),
                                        bottom = (s.bottom + dy).coerceIn(s.top + minSpan, 1f)
                                    )
                                    CropDragHandle.RB -> s.copy(
                                        right = (s.right + dx).coerceIn(s.left + minSpan, 1f),
                                        bottom = (s.bottom + dy).coerceIn(s.top + minSpan, 1f)
                                    )
                                    CropDragHandle.LEFT -> s.copy(left = (s.left + dx).coerceIn(0f, s.right - minSpan))
                                    CropDragHandle.RIGHT -> s.copy(right = (s.right + dx).coerceIn(s.left + minSpan, 1f))
                                    CropDragHandle.TOP -> s.copy(top = (s.top + dy).coerceIn(0f, s.bottom - minSpan))
                                    CropDragHandle.BOTTOM -> s.copy(bottom = (s.bottom + dy).coerceIn(s.top + minSpan, 1f))
                                    else -> s
                                }
                            } else {
                                val normFactor = lockedRatio / baseAspect
                                val maxW = when (handle) {
                                    CropDragHandle.LT, CropDragHandle.LB, CropDragHandle.LEFT -> s.right
                                    else -> 1f - s.left
                                }
                                val maxH = when (handle) {
                                    CropDragHandle.LT, CropDragHandle.RT, CropDragHandle.TOP -> s.bottom
                                    else -> 1f - s.top
                                }
                                val rawW = when (handle) {
                                    CropDragHandle.LT, CropDragHandle.LB, CropDragHandle.LEFT -> s.right - (s.left + dx)
                                    CropDragHandle.TOP -> (s.bottom - (s.top + dy)) * normFactor
                                    CropDragHandle.BOTTOM -> ((s.bottom + dy) - s.top) * normFactor
                                    else -> (s.right + dx) - s.left
                                }
                                val clampedW = rawW.coerceIn(minSpan, maxW).coerceAtMost(maxH * normFactor)
                                val clampedH = (clampedW / normFactor).coerceIn(minSpan, maxH)
                                when (handle) {
                                    CropDragHandle.LT, CropDragHandle.LEFT -> s.copy(left = s.right - clampedW, top = s.bottom - clampedH)
                                    CropDragHandle.RT, CropDragHandle.TOP -> s.copy(right = s.left + clampedW, top = s.bottom - clampedH)
                                    CropDragHandle.LB -> s.copy(left = s.right - clampedW, bottom = s.top + clampedH)
                                    else -> s.copy(right = s.left + clampedW, bottom = s.top + clampedH)
                                }
                            }
                            latestOnPreview(next)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val l = latestSpec.left * size.width
                val t = latestSpec.top * size.height
                val r = latestSpec.right * size.width
                val b = latestSpec.bottom * size.height
                val dim = Color.Black.copy(alpha = scrimAlpha)
                drawRect(dim, Offset.Zero, Size(size.width, t))
                drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                drawRect(dim, Offset(0f, t), Size(l, b - t))
                drawRect(dim, Offset(r, t), Size(size.width - r, b - t))

                val baseStroke = 2.dp.toPx()
                val frameColor = Color.DarkGray
                val shadowColor = Color(0x66000000)
                val cw = (r - l).coerceAtLeast(1f)
                val ch = (b - t).coerceAtLeast(1f)

                // Rule-of-thirds grid (matches Photo Editor ImageViewer.kt + Overlay.kt)
                if (showGrid) {
                    for (i in 1..2) {
                        val x = l + cw * (i / 3f)
                        val y = t + ch * (i / 3f)
                        drawLine(frameColor, Offset(x, t), Offset(x, b), strokeWidth = baseStroke)
                        drawLine(frameColor, Offset(l, y), Offset(r, y), strokeWidth = baseStroke)
                    }
                }

                // Frame border with shadow (matches Photo Editor ImageViewer.kt strokeWidth = 2.dp -> * 2f)
                drawRect(
                    color = shadowColor,
                    topLeft = Offset(l, t),
                    size = Size(cw, ch),
                    style = Stroke(width = baseStroke * 2f + 4f)
                )
                drawRect(
                    color = frameColor,
                    topLeft = Offset(l, t),
                    size = Size(cw, ch),
                    style = Stroke(width = baseStroke * 2f)
                )

                // Unified corner + edge handles path with shadow (matches Photo Editor handleSize = 40f, strokeWidth * 3f)
                val handleArm = kotlin.math.min(40f, kotlin.math.min(cw, ch) * 0.25f)
                val midX = (l + r) * 0.5f
                val midY = (t + b) * 0.5f
                val handleColor = tertiaryColor
                val handlesPath = Path().apply {
                    // Top-left
                    moveTo(l, t + handleArm); lineTo(l, t); lineTo(l + handleArm, t)
                    // Top-right
                    moveTo(r - handleArm, t); lineTo(r, t); lineTo(r, t + handleArm)
                    // Bottom-right
                    moveTo(r, b - handleArm); lineTo(r, b); lineTo(r - handleArm, b)
                    // Bottom-left
                    moveTo(l + handleArm, b); lineTo(l, b); lineTo(l, b - handleArm)
                    // Edge midpoint bars
                    moveTo(midX - handleArm, t); lineTo(midX + handleArm, t)
                    moveTo(midX - handleArm, b); lineTo(midX + handleArm, b)
                    moveTo(l, midY - handleArm); lineTo(l, midY + handleArm)
                    moveTo(r, midY - handleArm); lineTo(r, midY + handleArm)
                }
                drawPath(
                    path = handlesPath,
                    color = shadowColor,
                    style = Stroke(width = baseStroke * 3f + 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = handlesPath,
                    color = handleColor,
                    style = Stroke(width = baseStroke * 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

/**
 * Photo Editor-matching tool row using [SelectableItem] (label on top, Circle -> Cookie9Sided
 * icon pill below) and [FilterItem]-style thumbnail cookies for Filters.
 */
@Composable
fun VideoEditorToolRow(
    activeTab: VideoEditorTab,
    snapshot: VideoEditSnapshot,
    sourceMeta: VideoSourceMetadata,
    previewThumbnail: Bitmap?,
    selectedTextId: Long?,
    onSelectTextId: (Long?) -> Unit,
    onOpenScrubber: (VideoScrubberTarget) -> Unit,
    onPreviewChange: ((VideoEditSnapshot) -> VideoEditSnapshot) -> Unit,
    onCommitChange: ((VideoEditSnapshot) -> VideoEditSnapshot) -> Unit,
    onCommitBeforeDrag: (VideoEditSnapshot) -> Unit = {},
    onFilterIntensityLive: (Float) -> Unit,
    onEffectLive: (VideoEffectsValues) -> Unit = {},
    onAddNewText: () -> Unit,
    onEditTextContent: (VideoTextOverlayItem) -> Unit,
    onSeekToMs: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val contentPad = remember { PaddingValues(horizontal = 12.dp) }

    when (activeTab) {
        VideoEditorTab.TRIM -> Unit

        VideoEditorTab.ADJUST -> {
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                contentPadding = contentPad,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(VideoAdjustParam.entries, key = { it.name }) { param ->
                    val edited = abs(snapshot.adjustments.get(param)) > 0.005f
                    SelectableItem(
                        icon = param.iconUnicode(),
                        title = param.label,
                        selected = edited,
                        onItemClick = { onOpenScrubber(VideoScrubberTarget.Adjust(param)) },
                        onLongItemClick = {
                            if (edited) {
                                onCommitChange { it.copy(adjustments = it.adjustments.set(param, param.defaultValue)) }
                            }
                        }
                    )
                }
            }
        }

        VideoEditorTab.FILTERS -> {
            val thumbImage = remember(previewThumbnail) { previewThumbnail?.asImageBitmap() }
            val showIntensitySlider = snapshot.filter != VideoFilterPreset.NONE
            Column(modifier = modifier.fillMaxWidth()) {
                AnimatedVisibility(visible = showIntensitySlider) {
                    HorizontalScrubber(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        allowNegative = false,
                        minValue = 0f,
                        maxValue = 100f,
                        defaultValue = 100f,
                        currentValue = snapshot.filterIntensity * 100f,
                        displayValue = { "${it.roundToInt()}%" },
                        onReset = {
                            onFilterIntensityLive(1f)
                            onCommitChange { it.copy(filterIntensity = 1f) }
                        },
                        onValueChanged = { isScrolling, newValue ->
                            val frac = (newValue / 100f).coerceIn(0f, 1f)
                            onFilterIntensityLive(frac)
                            if (isScrolling) {
                                onPreviewChange { it.copy(filterIntensity = frac) }
                            } else {
                                onCommitChange { it.copy(filterIntensity = frac) }
                            }
                        }
                    )
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(VideoFilterPreset.entries, key = { it.name }) { preset ->
                        VideoFilterCookieItem(
                            preset = preset,
                            thumbnail = thumbImage,
                            selected = snapshot.filter == preset,
                            onClick = { onCommitChange { it.copy(filter = preset) } }
                        )
                    }
                }
            }
        }

        VideoEditorTab.AUDIO -> {
            val audio = snapshot.audio
            val isMuted = audio.videoVolume <= 0.01f
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                contentPadding = contentPad,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    SelectableItem(
                        icon = FontIcons.VolumeUp,
                        title = "Volume",
                        selected = abs(audio.videoVolume - 1f) > 0.02f,
                        onItemClick = { onOpenScrubber(VideoScrubberTarget.VideoVolume) }
                    )
                }
                item {
                    SelectableItem(
                        icon = if (isMuted) FontIcons.VolumeOff else FontIcons.VolumeUp,
                        title = if (isMuted) "Unmute" else "Mute",
                        selected = isMuted,
                        onItemClick = {
                            onCommitChange {
                                it.copy(audio = it.audio.copy(videoVolume = if (isMuted) 1f else 0f))
                            }
                        }
                    )
                }
                item {
                    SelectableItem(
                        icon = FontIcons.Waves,
                        title = "Fade In",
                        selected = audio.fadeInMs > 0L,
                        onItemClick = { onOpenScrubber(VideoScrubberTarget.FadeIn) }
                    )
                }
                item {
                    SelectableItem(
                        icon = FontIcons.Waves,
                        title = "Fade Out",
                        selected = audio.fadeOutMs > 0L,
                        onItemClick = { onOpenScrubber(VideoScrubberTarget.FadeOut) }
                    )
                }
            }
        }

        VideoEditorTab.TEXT -> {
            val view = LocalView.current
            val overlays = snapshot.textOverlays
            val selectedItem = overlays.firstOrNull { it.id == selectedTextId }
            val safeDur = sourceMeta.durationMs.coerceAtLeast(1000L)
            var activeTextSubPanel by remember(selectedTextId) { mutableStateOf<String?>(null) }
            var lastTextSubPanel by remember { mutableStateOf("color") }
            var lastSelectedItem by remember { mutableStateOf<VideoTextOverlayItem?>(null) }
            LaunchedEffect(activeTextSubPanel) {
                if (activeTextSubPanel != null) lastTextSubPanel = activeTextSubPanel!!
            }
            LaunchedEffect(selectedItem) {
                if (selectedItem != null) lastSelectedItem = selectedItem
            }
            val fontScrollState = rememberScrollState()
            val colorScrollState = rememberScrollState()

            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Contextual inline sub-bar (Font / Color / Timing) with fixed height so switching never shifts layout
                AnimatedVisibility(
                    visible = selectedItem != null && activeTextSubPanel != null,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160)),
                    exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(110))
                ) {
                    val item = selectedItem ?: lastSelectedItem ?: return@AnimatedVisibility
                    AnimatedContent(
                        targetState = activeTextSubPanel ?: lastTextSubPanel,
                        transitionSpec = {
                            fadeIn(tween(140)) togetherWith fadeOut(tween(90))
                        },
                        label = "TextSubPanelSwitch"
                    ) { panel ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when (panel) {
                                "font" -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(fontScrollState)
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        VideoTextFontStyle.entries.forEach { style ->
                                            val isCur = item.fontStyle == style
                                            Surface(
                                                modifier = Modifier.bounceClick {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                                    onCommitChange { s ->
                                                        s.copy(textOverlays = s.textOverlays.map { if (it.id == item.id) it.copy(fontStyle = style) else it })
                                                    }
                                                },
                                                shape = CircleShape,
                                                color = if (isCur) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = style.label,
                                                    fontFamily = videoTextFontFamily(style),
                                                    fontWeight = videoTextFontWeight(style),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isCur) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                "color" -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(colorScrollState)
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TEXT_OVERLAY_PALETTE.forEach { c ->
                                            val isCur = c.toArgb() == item.colorArgb
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .then(
                                                        if (isCur) Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
                                                        else Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                                    )
                                                    .padding(3.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                                    .clickable {
                                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                                        onCommitChange { s ->
                                                            s.copy(textOverlays = s.textOverlays.map { if (it.id == item.id) it.copy(colorArgb = c.toArgb()) else it })
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                }
                                "timing" -> {
                                    val clampedStart = item.startMs.coerceIn(0L, safeDur).toFloat()
                                    val clampedEnd = (if (item.endMs >= Long.MAX_VALUE / 2) safeDur else item.endMs)
                                        .coerceIn(clampedStart.toLong() + 100L, safeDur)
                                        .toFloat()
                                    var beforeDrag by remember(item.id) { mutableStateOf<VideoEditSnapshot?>(null) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formatTimeCompact(clampedStart.toLong()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        RangeSlider(
                                            modifier = Modifier.weight(1f),
                                            value = clampedStart..clampedEnd,
                                            onValueChange = { range ->
                                                if (beforeDrag == null) beforeDrag = snapshot
                                                val sMs = range.start.toLong().coerceIn(0L, safeDur - 200L)
                                                val eMs = range.endInclusive.toLong().coerceIn(sMs + 200L, safeDur)
                                                // Seek preview to whichever timing handle the user moved
                                                if (kotlin.math.abs(sMs - clampedStart.toLong()) > kotlin.math.abs(eMs - clampedEnd.toLong())) {
                                                    onSeekToMs(sMs)
                                                } else {
                                                    onSeekToMs(eMs)
                                                }
                                                onPreviewChange { snap ->
                                                    snap.copy(textOverlays = snap.textOverlays.map {
                                                        if (it.id == item.id) it.copy(startMs = sMs, endMs = eMs) else it
                                                    })
                                                }
                                            },
                                            onValueChangeFinished = {
                                                beforeDrag?.let { onCommitBeforeDrag(it) }
                                                beforeDrag = null
                                            },
                                            valueRange = 0f..safeDur.toFloat()
                                        )
                                        Text(
                                            text = formatTimeCompact(clampedEnd.toLong()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Consistent SelectableItem bottom row (matches Adjust & Effects!)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = contentPad,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (selectedItem == null) {
                        item {
                            SelectableItem(
                                icon = FontIcons.Add,
                                title = "Add Text",
                                selected = false,
                                onItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    onAddNewText()
                                }
                            )
                        }
                        items(overlays, key = { it.id }) { item ->
                            SelectableItem(
                                icon = FontIcons.TextFields,
                                title = item.text.take(10),
                                selected = false,
                                onItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    onSelectTextId(item.id)
                                },
                                onLongItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    onCommitChange { s -> s.copy(textOverlays = s.textOverlays.filterNot { it.id == item.id }) }
                                }
                            )
                        }
                    } else {
                        item {
                            SelectableItem(
                                icon = FontIcons.ArrowBack,
                                title = "Layers",
                                onItemClick = {
                                    activeTextSubPanel = null
                                    onSelectTextId(null)
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.Edit,
                                title = "Edit",
                                onItemClick = { onEditTextContent(selectedItem) }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.Palette,
                                title = "Color",
                                selected = activeTextSubPanel == "color",
                                onItemClick = {
                                    activeTextSubPanel = if (activeTextSubPanel == "color") null else "color"
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.TextFields,
                                title = "Font",
                                selected = activeTextSubPanel == "font",
                                onItemClick = {
                                    activeTextSubPanel = if (activeTextSubPanel == "font") null else "font"
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.Layers,
                                title = selectedItem.backgroundStyle.label,
                                selected = selectedItem.backgroundStyle != VideoTextBackgroundStyle.NONE,
                                onItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    val nextBg = selectedItem.backgroundStyle.next()
                                    onCommitChange { s ->
                                        s.copy(textOverlays = s.textOverlays.map {
                                            if (it.id == selectedItem.id) {
                                                it.copy(
                                                    backgroundStyle = nextBg,
                                                    hasBackgroundPill = nextBg == VideoTextBackgroundStyle.PILL || nextBg == VideoTextBackgroundStyle.SOLID
                                                )
                                            } else it
                                        })
                                    }
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.ZoomIn,
                                title = "Size",
                                onItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    onOpenScrubber(VideoScrubberTarget.TextSize(selectedItem.id))
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.Timer,
                                title = "Timing",
                                selected = activeTextSubPanel == "timing",
                                onItemClick = {
                                    activeTextSubPanel = if (activeTextSubPanel == "timing") null else "timing"
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.Copy,
                                title = "Duplicate",
                                onItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    val copyId = System.currentTimeMillis()
                                    val dup = selectedItem.copy(
                                        id = copyId,
                                        normalizedX = (selectedItem.normalizedX + 0.04f).coerceIn(0.1f, 0.9f),
                                        normalizedY = (selectedItem.normalizedY + 0.06f).coerceIn(0.1f, 0.9f)
                                    )
                                    onCommitChange { s -> s.copy(textOverlays = s.textOverlays + dup) }
                                    onSelectTextId(copyId)
                                }
                            )
                        }
                        item {
                            SelectableItem(
                                icon = FontIcons.Delete,
                                title = "Delete",
                                onItemClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    activeTextSubPanel = null
                                    onCommitChange { s -> s.copy(textOverlays = s.textOverlays.filterNot { it.id == selectedItem.id }) }
                                    onSelectTextId(null)
                                }
                            )
                        }
                    }
                }
            }
        }

        VideoEditorTab.SPEED -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalScrubber(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    icon = FontIcons.Speed,
                    allowNegative = false,
                    minValue = 25f,
                    maxValue = 400f,
                    defaultValue = 100f,
                    currentValue = snapshot.speed * 100f,
                    displayValue = { String.format(Locale.US, "%.2f×", it / 100f) },
                    onReset = { onCommitChange { it.copy(speed = 1f) } },
                    onValueChanged = { isScrolling, newValue ->
                        val nextSpeed = (newValue / 100f).coerceIn(0.25f, 4f)
                        if (isScrolling) onPreviewChange { it.copy(speed = nextSpeed) }
                        else onCommitChange { it.copy(speed = nextSpeed) }
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preserve audio pitch",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = snapshot.preserveAudioPitch,
                        onCheckedChange = { keep -> onCommitChange { it.copy(preserveAudioPitch = keep) } }
                    )
                }
            }
        }

        VideoEditorTab.EFFECTS -> {
            val view = LocalView.current
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                contentPadding = contentPad,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(VideoEffectSliderType.entries, key = { it.name }) { effectType ->
                    val current = when (effectType) {
                        VideoEffectSliderType.VIGNETTE -> snapshot.effects.vignette
                        VideoEffectSliderType.BLUR -> snapshot.effects.blur
                        VideoEffectSliderType.GRAIN -> snapshot.effects.filmGrain
                        VideoEffectSliderType.GLITCH -> snapshot.effects.glitch
                    }
                    SelectableItem(
                        icon = effectType.icon,
                        title = effectType.label,
                        selected = current > 0.005f,
                        onItemClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            onOpenScrubber(VideoScrubberTarget.Effect(effectType))
                        },
                        onLongItemClick = {
                            if (current > 0.005f) {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onCommitChange { s ->
                                    val next = when (effectType) {
                                        VideoEffectSliderType.VIGNETTE -> s.effects.copy(vignette = 0f)
                                        VideoEffectSliderType.BLUR -> s.effects.copy(blur = 0f)
                                        VideoEffectSliderType.GRAIN -> s.effects.copy(filmGrain = 0f)
                                        VideoEffectSliderType.GLITCH -> s.effects.copy(glitch = 0f)
                                    }
                                    onEffectLive(next)
                                    s.copy(effects = next)
                                }
                            }
                        }
                    )
                }
            }
        }

        VideoEditorTab.MORE -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(92.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                ExternalEditor(
                    currentUri = sourceMeta.uri,
                    isVideo = true,
                    isSupportingPanel = false
                )
            }
        }
    }
}

/**
 * Matches Photo Editor's [FiltersSelector] FilterItem exactly:
 * CircleShape -> MaterialShapes.Cookie9Sided morph with tertiary stroke & real filtered frame preview.
 */
@Composable
private fun VideoFilterCookieItem(
    preset: VideoFilterPreset,
    thumbnail: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val strokeSize by animateDpAsState(
        targetValue = if (selected) 3.dp else 0.dp,
        label = "videoFilterStroke_${preset.name}"
    )
    val strokeAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        label = "videoFilterStrokeAlpha_${preset.name}"
    )
    val shape = if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape
    val colorFilter = remember(preset) { buildFilterPreviewColorFilter(preset) }

    Column(
        modifier = Modifier
            .width(76.dp)
            .padding(horizontal = 2.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = strokeSize,
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = strokeAlpha),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = preset.label,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                FontIcon(
                    unicode = FontIcons.AutoAwesome,
                    contentDescription = preset.label,
                    size = 24.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = preset.label,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun buildFilterPreviewColorFilter(preset: VideoFilterPreset): ColorFilter? {
    if (preset == VideoFilterPreset.NONE) return null
    val matrix = ColorMatrix()
    val sat = if (preset.grayscale) 0f else (1f + preset.saturation).coerceIn(0f, 2f)
    matrix.setToSaturation(sat)

    val contrast = (1f + preset.contrast).coerceIn(0.4f, 2.2f)
    val brightnessOffset = preset.brightness * 120f + (1f - contrast) * 127.5f
    val rBoost = preset.warmth * 26f
    val bBoost = -preset.warmth * 26f
    val toneMatrix = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, brightnessOffset + rBoost,
            0f, contrast, 0f, 0f, brightnessOffset,
            0f, 0f, contrast, 0f, brightnessOffset + bBoost,
            0f, 0f, 0f, 1f, 0f
        )
    )
    matrix.timesAssign(toneMatrix)
    return ColorFilter.colorMatrix(matrix)
}

internal fun applyAspectPreset(
    current: VideoCropSpec,
    preset: VideoAspectPreset,
    srcWidth: Int,
    srcHeight: Int
): VideoCropSpec {
    val ratio = preset.ratio ?: return current.copy(aspectPreset = preset, left = 0f, top = 0f, right = 1f, bottom = 1f)
    val baseAspect = (srcWidth.toFloat() / srcHeight.coerceAtLeast(1)).coerceIn(0.2f, 5f)
    val normW: Float
    val normH: Float
    if (ratio < baseAspect) {
        normH = 1f
        normW = (ratio / baseAspect).coerceIn(0.2f, 1f)
    } else {
        normW = 1f
        normH = (baseAspect / ratio).coerceIn(0.2f, 1f)
    }
    val l = (1f - normW) / 2f
    val t = (1f - normH) / 2f
    return current.copy(aspectPreset = preset, left = l, top = t, right = l + normW, bottom = t + normH)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoExportSettingsSheet(
    config: VideoExportConfig,
    estimatedSizeBytes: Long,
    onUpdate: ((VideoExportConfig) -> VideoExportConfig) -> Unit,
    onExport: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Export Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "Est. ~${formatBytes(estimatedSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Text("Resolution", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoExportResolution.entries.forEach { res ->
                    val selected = config.resolution == res
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .bounceClick { onUpdate { it.copy(resolution = res) } },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = res.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text("Video Codec", style = MaterialTheme.typography.labelLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoExportCodec.entries.forEach { codec ->
                    val selected = config.codec == codec
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick { onUpdate { it.copy(codec = codec) } },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(codec.label, style = MaterialTheme.typography.bodyMedium)
                            if (selected) FontIcon(FontIcons.Check, null, size = 18.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Remove all audio", style = MaterialTheme.typography.bodyLarge)
                    Text("Export silent video without soundtrack", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = config.muteExport, onCheckedChange = { mute -> onUpdate { it.copy(muteExport = mute) } })
            }

            if (onExport != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onExport()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = CircleShape
                ) {
                    Text("Export copy", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoExportProgressOverlay(
    progress: Float,
    onCancel: () -> Unit
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden }
    )
    ModalBottomSheet(
        onDismissRequest = {},
        sheetState = sheetState,
        dragHandle = null,
        properties = androidx.compose.material3.ModalBottomSheetProperties(
            shouldDismissOnBackPress = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 24.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Exporting Video",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${(progress * 100).roundToInt().coerceIn(0, 100)}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape
            ) {
                Text("Cancel Export")
            }
        }
    }
}

fun formatTimeShort(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (safe % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", (bytes / 1024.0).coerceAtLeast(1.0))
}
