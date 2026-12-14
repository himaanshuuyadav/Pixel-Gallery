package com.prantiux.pixelgallery.ui.utils

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import com.prantiux.pixelgallery.viewmodel.GridType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress

/**
 * Adds a bouncy scale animation when the user presses down on the composable.
 */
fun Modifier.bounceClick(
    scaleDown: Float = 0.92f,
    onClick: (() -> Unit)? = null
) = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "BounceClickScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
            } else {
                Modifier
            }
        )
}

/**
 * Adds a shimmering effect to the composable for use in skeletal loading screens.
 */
fun Modifier.shimmerEffect(): Modifier = composed {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1350,
                easing = androidx.compose.animation.core.LinearEasing
            )
        ),
        label = "shimmer_progress"
    )

    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest

    this
        .background(baseColor)
        .onGloballyPositioned { size = it.size }
        .drawWithContent {
            drawContent()
            val widthPx = size.width.toFloat().coerceAtLeast(1f)
            val heightPx = size.height.toFloat().coerceAtLeast(1f)
            val travel = widthPx * 3f
            val startX = -widthPx + (travel * progress)
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    highlightColor.copy(alpha = 0.85f),
                    Color.Transparent
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + widthPx, heightPx)
            )
            drawRect(brush = brush)
        }
}

/**
 * Standardized drag-to-select modifier for grid items.
 *
 * @param T The type of the item ID (e.g. Long, String)
 * @param gridState The LazyGridState of the grid
 * @param isSelectionMode Whether selection mode is currently active
 * @param selectedItems The set of currently selected item IDs
 * @param onEnterSelectionMode Callback invoked when selection mode starts from a long press
 * @param onSelectionChange Callback invoked when the selection changes during drag
 * @param getItemIdAtLayoutIndex Function to map a grid layout index to the item's unique ID
 * @param haptic Optional haptic feedback controller
 * @param autoScrollSpeed A MutableFloatState to control grid auto-scrolling speed during drag
 */
fun <T> Modifier.dragToSelect(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    isSelectionMode: Boolean,
    selectedItems: Set<T>,
    onEnterSelectionMode: (T) -> Unit,
    onSelectionChange: (Set<T>) -> Unit,
    getItemIdAtLayoutIndex: (Int) -> T?,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback? = null,
    autoScrollSpeed: androidx.compose.runtime.MutableFloatState
): Modifier = composed {
    val currentIsSelectionMode by androidx.compose.runtime.rememberUpdatedState(isSelectionMode)
    val currentSelectedItems by androidx.compose.runtime.rememberUpdatedState(selectedItems)
    val currentOnEnterSelectionMode by androidx.compose.runtime.rememberUpdatedState(onEnterSelectionMode)
    val currentOnSelectionChange by androidx.compose.runtime.rememberUpdatedState(onSelectionChange)
    val currentGetItemIdAtLayoutIndex by androidx.compose.runtime.rememberUpdatedState(getItemIdAtLayoutIndex)

    this.pointerInput(Unit) {
        var initialDragIndex: Int? = null
        var currentDragIndex: Int? = null
        var dragSelectState = true
        var initialSelectedIds = setOf<T>()

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val dragStart = awaitLongPressOrCancellation(down.id)
            if (dragStart != null) {
                // onDragStart
                val offset = dragStart.position
                android.util.Log.e("DragToSelect", "onDragStart: offset=$offset")
                val item = gridState.layoutInfo.visibleItemsInfo.firstOrNull {
                    offset.y >= it.offset.y && offset.y <= it.offset.y + it.size.height &&
                    offset.x >= it.offset.x && offset.x <= it.offset.x + it.size.width
                }
                android.util.Log.e("DragToSelect", "onDragStart item found: ${item != null}, index=${item?.index}")
                if (item != null) {
                    val id = currentGetItemIdAtLayoutIndex(item.index)
                    android.util.Log.e("DragToSelect", "onDragStart id=$id")
                    if (id != null) {
                        if (!currentIsSelectionMode) {
                            currentOnEnterSelectionMode(id)
                            dragSelectState = true
                            initialSelectedIds = emptySet()
                        } else {
                            initialSelectedIds = currentSelectedItems.toSet()
                            dragSelectState = !initialSelectedIds.contains(id)
                        }
                        initialDragIndex = item.index
                        currentDragIndex = item.index
                        haptic?.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    }
                }

                // Do not hijack drag events if long press landed on a non-media header/spacer
                if (initialDragIndex == null) {
                    return@awaitEachGesture
                }

                // Custom Drag Loop
                while (true) {
                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) {
                        // onDragCancel
                        initialDragIndex = null
                        currentDragIndex = null
                        autoScrollSpeed.floatValue = 0f
                        break
                    }
                        if (change.changedToUpIgnoreConsumed()) {
                            // onDragEnd
                            initialDragIndex = null
                            currentDragIndex = null
                            autoScrollSpeed.floatValue = 0f
                            break
                        }

                        // onDrag - process it even if change.isConsumed is true to avoid race conditions!
                        val raw = change.position
                        change.consume()
                    
                    android.util.Log.e("DragToSelect", "onDrag: raw=$raw, initialDragIndex=$initialDragIndex")
                    if (initialDragIndex != null) {
                        val distB = gridState.layoutInfo.viewportSize.height - raw.y
                        val distT = raw.y
                        autoScrollSpeed.floatValue = when {
                            distB < 150f -> (150f - distB) * 0.2f
                            distT < 150f -> -(150f - distT) * 0.2f
                            else -> 0f
                        }

                        val dragItem = gridState.layoutInfo.visibleItemsInfo.firstOrNull {
                            val insetX = it.size.width * 0.10f
                            val insetY = it.size.height * 0.10f
                            raw.y >= it.offset.y + insetY && raw.y <= it.offset.y + it.size.height - insetY &&
                            raw.x >= it.offset.x + insetX && raw.x <= it.offset.x + it.size.width - insetX
                        }
                        android.util.Log.e("DragToSelect", "onDrag item found: ${dragItem != null}, index=${dragItem?.index}")
                        
                        val newIdx = if (dragItem != null) {
                            dragItem.index
                        } else {
                            // Fallback for dragging into padding or fast swiping
                            val visibleItems = gridState.layoutInfo.visibleItemsInfo
                            if (visibleItems.isNotEmpty()) {
                                val firstItem = visibleItems.first()
                                val lastItem = visibleItems.last()
                                if (raw.y < firstItem.offset.y) {
                                    firstItem.index
                                } else if (raw.y > lastItem.offset.y + lastItem.size.height) {
                                    lastItem.index
                                } else {
                                    currentDragIndex
                                }
                            } else {
                                currentDragIndex
                            }
                        }

                        android.util.Log.e("DragToSelect", "onDrag newIdx=$newIdx, currentDragIndex=$currentDragIndex")
                        if (newIdx != null && newIdx != currentDragIndex) {
                            val start = initialDragIndex!!
                            val activeRange = if (newIdx >= start) start..newIdx else newIdx..start

                            val activeIds = activeRange.mapNotNull { i ->
                                val iId = currentGetItemIdAtLayoutIndex(i)
                                android.util.Log.e("DragToSelect", "activeRange map: layoutIndex=$i, id=$iId")
                                iId
                            }.toSet()

                            val newSelection = initialSelectedIds.toMutableSet()
                            if (dragSelectState) {
                                newSelection.addAll(activeIds)
                            } else {
                                newSelection.removeAll(activeIds)
                            }

                                currentOnSelectionChange(newSelection)
                                currentDragIndex = newIdx
                                haptic?.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
            }
        }
    }
}

/**
 * Intercepts two-finger pinch gestures at [PointerEventPass.Initial] so pinch-to-resize works
 * seamlessly even when fingers touch clickable/long-clickable media thumbnails.
 */
fun Modifier.pinchToResizeGrid(
    enabled: Boolean,
    currentGridType: GridType,
    onGridTypeChange: (GridType) -> Unit
): Modifier = composed {
    val currentEnabled by rememberUpdatedState(enabled)
    val latestGridType by rememberUpdatedState(currentGridType)
    val latestOnGridTypeChange by rememberUpdatedState(onGridTypeChange)
    val haptic = LocalHapticFeedback.current
    var targetVisualScale by remember { mutableFloatStateOf(1f) }
    val animatedScale by animateFloatAsState(
        targetValue = targetVisualScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "GridPinchScale"
    )

    this
        .pointerInput(Unit) {
            awaitEachGesture {
                var baseSpan = 0f
                var pinchActivated = false
                var stepTriggeredThisGesture = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }

                    if (!currentEnabled) {
                        if (pinchActivated) {
                            targetVisualScale = 1f
                            pinchActivated = false
                            stepTriggeredThisGesture = false
                            baseSpan = 0f
                        }
                        if (pressed.isEmpty()) break
                        continue
                    }

                    if (pressed.size >= 2) {
                        pinchActivated = true
                        val span = (pressed[0].position - pressed[1].position).getDistance()
                        if (baseSpan <= 0f) {
                            if (span > 24f) {
                                baseSpan = span
                            }
                        } else if (!stepTriggeredThisGesture && span > 24f) {
                            val ratio = span / baseSpan
                            val grid = latestGridType
                            val canPinchOutMoreCols = grid != GridType.MONTH_9
                            val canPinchInFewerCols = grid != GridType.DAY_3

                            targetVisualScale = when {
                                ratio < 1f && !canPinchOutMoreCols -> ratio.coerceIn(0.95f, 1f)
                                ratio > 1f && !canPinchInFewerCols -> ratio.coerceIn(1f, 1.05f)
                                else -> ratio.coerceIn(0.86f, 1.14f)
                            }

                            if (ratio < 0.80f && canPinchOutMoreCols) {
                                val next = when (grid) {
                                    GridType.DAY_3 -> GridType.DAY_4
                                    GridType.DAY_4 -> GridType.MONTH_6
                                    GridType.MONTH_6 -> GridType.MONTH_9
                                    GridType.MONTH_9 -> null
                                }
                                if (next != null) {
                                    latestOnGridTypeChange(next)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    stepTriggeredThisGesture = true
                                    targetVisualScale = 1f
                                }
                            } else if (ratio > 1.24f && canPinchInFewerCols) {
                                val prev = when (grid) {
                                    GridType.MONTH_9 -> GridType.MONTH_6
                                    GridType.MONTH_6 -> GridType.DAY_4
                                    GridType.DAY_4 -> GridType.DAY_3
                                    GridType.DAY_3 -> null
                                }
                                if (prev != null) {
                                    latestOnGridTypeChange(prev)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    stepTriggeredThisGesture = true
                                    targetVisualScale = 1f
                                }
                            }
                        }
                        event.changes.forEach { it.consume() }
                    } else if (pinchActivated) {
                        event.changes.forEach { it.consume() }
                        if (pressed.isEmpty()) {
                            targetVisualScale = 1f
                            stepTriggeredThisGesture = false
                            break
                        }
                    } else if (pressed.isEmpty()) {
                        targetVisualScale = 1f
                        stepTriggeredThisGesture = false
                        break
                    }
                }
            }
        }
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
        }
}
