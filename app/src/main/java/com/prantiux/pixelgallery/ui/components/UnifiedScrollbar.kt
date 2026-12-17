package com.prantiux.pixelgallery.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class ScrollbarMode {
    DATE_JUMPING,
    DAY_LEFT_JUMPING,
    SMOOTH_SCROLLING
}

data class DateGroupInfo(
    val date: String,
    val displayDate: String,
    val itemCount: Int
)

data class DayLeftGroupInfo(
    val daysLeft: Int,
    val displayText: String,
    val itemCount: Int
)

private val SplitDatePillShape = RoundedCornerShape(
    topStart = 24.dp,
    bottomStart = 24.dp,
    topEnd = 6.dp,
    bottomEnd = 6.dp
)

private fun binarySearchGroupBySlot(headerIndices: IntArray, targetSlot: Int): Int {
    if (headerIndices.isEmpty()) return 0
    var low = 0
    var high = headerIndices.size - 1
    var best = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (headerIndices[mid] <= targetSlot) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return best
}

@Composable
fun UnifiedScrollbar(
    modifier: Modifier = Modifier,
    gridState: LazyGridState,
    mode: ScrollbarMode,
    topPadding: Dp = 120.dp,
    dateGroups: List<DateGroupInfo> = emptyList(),
    dayLeftGroups: List<DayLeftGroupInfo> = emptyList(),
    totalItems: Int = 0,
    targetScrollOffset: Int = 0,
    contentOffsetIndex: Int = 0,
    columns: Int = 3,
    coroutineScope: CoroutineScope,
    isDarkTheme: Boolean = false,
    onScrollbarVisibilityChanged: (Boolean) -> Unit = {},
    onOverlayTextChanged: (String) -> Unit = {}
) {
    var scrollbarVisible by remember { mutableStateOf(false) }
    var isDraggingScrollbar by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var lastSnappedKey by remember { mutableStateOf("") }
    var activeOverlayText by remember { mutableStateOf("") }
    val smoothDragChannel = remember { Channel<Float>(Channel.CONFLATED) }
    val jumpDragChannel = remember { Channel<Int>(Channel.CONFLATED) }
    val headerHeightCache = remember(contentOffsetIndex) { mutableStateMapOf<Int, Int>() }
    var lastMediaTileHeight by remember { mutableIntStateOf(360) }
    var trackHeightPx by remember { mutableIntStateOf(0) }

    val view = LocalView.current
    val density = LocalDensity.current
    val updateOverlayText: (String) -> Unit = remember(onOverlayTextChanged) {
        { text ->
            activeOverlayText = text
            onOverlayTextChanged(text)
        }
    }

    val isScrollable by remember(gridState) {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }

    LaunchedEffect(gridState.isScrollInProgress, isDraggingScrollbar, isScrollable) {
        if (!isScrollable && !isDraggingScrollbar) {
            scrollbarVisible = false
            onScrollbarVisibilityChanged(false)
        } else if (isDraggingScrollbar || gridState.isScrollInProgress) {
            scrollbarVisible = true
            onScrollbarVisibilityChanged(true)
        } else {
            delay(1500)
            scrollbarVisible = false
            onScrollbarVisibilityChanged(false)
        }
    }

    // Precompute prefix-sum header indices for O(1) total slots & O(log G) group lookup
    val (datePrefixHeaders, dateTotalSlots) = remember(dateGroups, contentOffsetIndex) {
        val arr = IntArray(dateGroups.size)
        var acc = contentOffsetIndex
        for (i in dateGroups.indices) {
            arr[i] = acc
            acc += dateGroups[i].itemCount + 1
        }
        arr to acc
    }

    val (dayLeftPrefixHeaders, dayLeftTotalSlots) = remember(dayLeftGroups, contentOffsetIndex) {
        val arr = IntArray(dayLeftGroups.size)
        var acc = contentOffsetIndex
        for (i in dayLeftGroups.indices) {
            arr[i] = acc
            acc += dayLeftGroups[i].itemCount + 1
        }
        arr to acc
    }

    LaunchedEffect(gridState, contentOffsetIndex) {
        snapshotFlow {
            gridState.layoutInfo.visibleItemsInfo.map { it.index to it.size.height }
        }.collect { sizes ->
            sizes.forEach { (idx, h) ->
                if (idx < contentOffsetIndex) {
                    headerHeightCache[idx] = h
                } else if (h > 0) {
                    lastMediaTileHeight = h
                }
            }
        }
    }

    val latestTotalItems by rememberUpdatedState(totalItems)
    val latestTargetScrollOffset by rememberUpdatedState(targetScrollOffset)
    val effectiveColumns = columns.coerceAtLeast(1)

    LaunchedEffect(gridState) {
        for (targetIndex in jumpDragChannel) {
            val loadedCount = gridState.layoutInfo.totalItemsCount
            val clampedIndex = if (loadedCount > 0) {
                targetIndex.coerceIn(0, loadedCount - 1)
            } else {
                0
            }
            gridState.scrollToItem(clampedIndex, latestTargetScrollOffset)
        }
    }

    LaunchedEffect(gridState, contentOffsetIndex, effectiveColumns) {
        for (percentage in smoothDragChannel) {
            val infoNow = gridState.layoutInfo
            val layoutMediaTotal = (infoNow.totalItemsCount - contentOffsetIndex).coerceAtLeast(0)
            val itemCountNow = if (latestTotalItems > 0) latestTotalItems else layoutMediaTotal
            val spacingNow = infoNow.mainAxisItemSpacing
            val tileNow = infoNow.visibleItemsInfo.firstOrNull { it.index >= contentOffsetIndex }?.size?.height
                ?: lastMediaTileHeight
            val strideNow = (tileNow + spacingNow).coerceAtLeast(1)
            val headersPxNow = (0 until contentOffsetIndex).sumOf { idx ->
                (headerHeightCache[idx] ?: 0) + spacingNow
            }
            val rowsNow = if (itemCountNow > 0) {
                (itemCountNow + effectiveColumns - 1) / effectiveColumns
            } else 0
            val mediaHeightNow = if (rowsNow > 0) rowsNow * strideNow - spacingNow else 0
            val viewportNow = (infoNow.viewportEndOffset - infoNow.viewportStartOffset).coerceAtLeast(1)
            val maxScrollNow = (infoNow.beforeContentPadding + headersPxNow + mediaHeightNow + infoNow.afterContentPadding - viewportNow)
                .coerceAtLeast(0)

            if (maxScrollNow <= 0) continue

            val targetPx = (percentage.coerceIn(0f, 1f) * maxScrollNow).roundToInt()
            var acc = 0
            var handled = false
            for (i in 0 until contentOffsetIndex) {
                val h = (headerHeightCache[i] ?: 0) + spacingNow
                if (targetPx < acc + h || (i == contentOffsetIndex - 1 && targetPx < headersPxNow)) {
                    gridState.scrollToItem(i, (targetPx - acc).coerceAtLeast(0))
                    handled = true
                    break
                }
                acc += h
            }
            if (!handled && itemCountNow > 0) {
                val mediaOffsetPx = (targetPx - headersPxNow).coerceAtLeast(0)
                val targetRow = (mediaOffsetPx / strideNow).coerceIn(0, (rowsNow - 1).coerceAtLeast(0))
                val offsetInRow = (mediaOffsetPx - targetRow * strideNow).coerceAtLeast(0)
                val targetItem = (contentOffsetIndex + targetRow * effectiveColumns)
                    .coerceAtMost((contentOffsetIndex + itemCountNow - 1).coerceAtLeast(0))
                gridState.scrollToItem(targetItem, offsetInRow)
            }
        }
    }

    val scrollPercentage by remember(
        gridState,
        mode,
        dateTotalSlots,
        dayLeftTotalSlots,
        totalItems,
        contentOffsetIndex,
        effectiveColumns
    ) {
        derivedStateOf {
            val firstVisibleItemIndex = gridState.firstVisibleItemIndex
            val layoutInfo = gridState.layoutInfo
            when (mode) {
                ScrollbarMode.DATE_JUMPING -> {
                    val lastSlot = (dateTotalSlots - 1).coerceAtLeast(0)
                    if (lastSlot > 0) (firstVisibleItemIndex.toFloat() / lastSlot.toFloat()).coerceIn(0f, 1f) else 0f
                }
                ScrollbarMode.DAY_LEFT_JUMPING -> {
                    val lastSlot = (dayLeftTotalSlots - 1).coerceAtLeast(0)
                    if (lastSlot > 0) (firstVisibleItemIndex.toFloat() / lastSlot.toFloat()).coerceIn(0f, 1f) else 0f
                }
                ScrollbarMode.SMOOTH_SCROLLING -> {
                    val layoutMediaTotal = (layoutInfo.totalItemsCount - contentOffsetIndex).coerceAtLeast(0)
                    val effectiveTotalItems = if (totalItems > 0) totalItems else layoutMediaTotal
                    val mainAxisSpacing = layoutInfo.mainAxisItemSpacing
                    val rowStride = (lastMediaTileHeight + mainAxisSpacing).coerceAtLeast(1)
                    val headerTotalPx = (0 until contentOffsetIndex).sumOf { idx ->
                        (headerHeightCache[idx] ?: 0) + mainAxisSpacing
                    }
                    val totalMediaRows = if (effectiveTotalItems > 0) {
                        (effectiveTotalItems + effectiveColumns - 1) / effectiveColumns
                    } else 0
                    val mediaSectionHeightPx = if (totalMediaRows > 0) {
                        totalMediaRows * rowStride - mainAxisSpacing
                    } else 0
                    val viewportHeightPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
                    val totalContentHeightPx = layoutInfo.beforeContentPadding +
                        headerTotalPx +
                        mediaSectionHeightPx +
                        layoutInfo.afterContentPadding
                    val maxSmoothScrollPx = (totalContentHeightPx - viewportHeightPx).coerceAtLeast(0)

                    if (maxSmoothScrollPx <= 0) {
                        0f
                    } else if (!gridState.canScrollForward && gridState.canScrollBackward) {
                        1f
                    } else {
                        val scrollOffset = gridState.firstVisibleItemScrollOffset
                        val currentPx = if (firstVisibleItemIndex < contentOffsetIndex) {
                            val preceding = (0 until firstVisibleItemIndex).sumOf { idx ->
                                (headerHeightCache[idx] ?: 0) + mainAxisSpacing
                            }
                            preceding + scrollOffset
                        } else {
                            val mediaRow = (firstVisibleItemIndex - contentOffsetIndex) / effectiveColumns
                            headerTotalPx + mediaRow * rowStride + scrollOffset
                        }
                        (currentPx.toFloat() / maxSmoothScrollPx.toFloat()).coerceIn(0f, 1f)
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .padding(top = topPadding)
            .fillMaxWidth()
            .fillMaxHeight()
            .onSizeChanged { trackHeightPx = it.height }
    ) {
        val thumbHeight = 60.dp
        val thumbHeightPx = with(density) { thumbHeight.toPx() }
        val scrollHeight = (trackHeightPx.toFloat() * 0.85f).coerceAtLeast(1f)

        val displayOffset by remember(scrollHeight) {
            derivedStateOf {
                if (isDraggingScrollbar) {
                    dragOffset.coerceIn(0f, scrollHeight)
                } else {
                    (scrollHeight * scrollPercentage).coerceIn(0f, scrollHeight)
                }
            }
        }

        val currentScrollbarVisible by rememberUpdatedState(scrollbarVisible)
        val currentIsDragging by rememberUpdatedState(isDraggingScrollbar)
        val currentDisplayOffset by rememberUpdatedState(displayOffset)
        val currentScrollHeight by rememberUpdatedState(scrollHeight)
        val currentMode by rememberUpdatedState(mode)
        val currentDateGroups by rememberUpdatedState(dateGroups)
        val currentDatePrefixHeaders by rememberUpdatedState(datePrefixHeaders)
        val currentDateTotalSlots by rememberUpdatedState(dateTotalSlots)
        val currentDayLeftGroups by rememberUpdatedState(dayLeftGroups)
        val currentDayLeftPrefixHeaders by rememberUpdatedState(dayLeftPrefixHeaders)
        val currentDayLeftTotalSlots by rememberUpdatedState(dayLeftTotalSlots)

        val animatedPillWidth by animateDpAsState(
            targetValue = if (isDraggingScrollbar) 36.dp else 6.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "pillWidth"
        )

        val animatedPillAlpha by animateFloatAsState(
            targetValue = if (scrollbarVisible || isDraggingScrollbar) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "pillAlpha"
        )
        val currentPillAlpha by rememberUpdatedState(animatedPillAlpha)

        val animatedCornerRadius by animateDpAsState(
            targetValue = if (isDraggingScrollbar) 30.dp else 12.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "cornerRadius"
        )

        val isInteractive = scrollbarVisible || isDraggingScrollbar || animatedPillAlpha > 0.05f
        if (isInteractive) {
            val exclusionPadPx = with(density) { 24.dp.roundToPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (displayOffset.roundToInt() - exclusionPadPx).coerceAtLeast(0)) }
                    .width(48.dp)
                    .height(thumbHeight + 48.dp)
                    .systemGestureExclusion()
            )
        }

        if (isInteractive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(48.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        val touchSlopPadPx = with(density) { 24.dp.toPx() }
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            if (!currentScrollbarVisible && !currentIsDragging && currentPillAlpha <= 0.05f) {
                                return@awaitEachGesture
                            }

                            val thumbTop = currentDisplayOffset - touchSlopPadPx
                            val thumbBottom = currentDisplayOffset + thumbHeightPx + touchSlopPadPx
                            if (down.position.y !in thumbTop..thumbBottom) {
                                return@awaitEachGesture
                            }

                            down.consume()

                            isDraggingScrollbar = true
                            scrollbarVisible = true
                            onScrollbarVisibilityChanged(true)

                            val startVisualOffset = currentDisplayOffset.coerceIn(0f, currentScrollHeight)
                            dragOffset = startVisualOffset
                            lastSnappedKey = ""

                            val dispatchAtOffset: (Float) -> Unit = { offsetPx ->
                                val trackPx = currentScrollHeight.coerceAtLeast(1f)
                                val percentage = (offsetPx / trackPx).coerceIn(0f, 1f)
                                when (currentMode) {
                                    ScrollbarMode.DATE_JUMPING -> {
                                        val groups = currentDateGroups
                                        val prefix = currentDatePrefixHeaders
                                        val slots = currentDateTotalSlots
                                        if (groups.isNotEmpty() && prefix.isNotEmpty() && slots > 0) {
                                            val targetSlot = (percentage * (slots - 1)).roundToInt()
                                            val groupIdx = binarySearchGroupBySlot(prefix, targetSlot)
                                            val targetGroup = groups[groupIdx]
                                            if (lastSnappedKey != targetGroup.date) {
                                                lastSnappedKey = targetGroup.date
                                                view.performHapticFeedback(
                                                    HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                                                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                                                )
                                                updateOverlayText(targetGroup.displayDate.ifBlank { targetGroup.date })
                                                jumpDragChannel.trySend(prefix[groupIdx])
                                            }
                                        }
                                    }
                                    ScrollbarMode.DAY_LEFT_JUMPING -> {
                                        val groups = currentDayLeftGroups
                                        val prefix = currentDayLeftPrefixHeaders
                                        val slots = currentDayLeftTotalSlots
                                        if (groups.isNotEmpty() && prefix.isNotEmpty() && slots > 0) {
                                            val targetSlot = (percentage * (slots - 1)).roundToInt()
                                            val groupIdx = binarySearchGroupBySlot(prefix, targetSlot)
                                            val targetGroup = groups[groupIdx]
                                            val key = targetGroup.daysLeft.toString()
                                            if (lastSnappedKey != key) {
                                                lastSnappedKey = key
                                                view.performHapticFeedback(
                                                    HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                                                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                                                )
                                                updateOverlayText(targetGroup.displayText)
                                                jumpDragChannel.trySend(prefix[groupIdx])
                                            }
                                        }
                                    }
                                    ScrollbarMode.SMOOTH_SCROLLING -> {
                                        smoothDragChannel.trySend(percentage)
                                    }
                                }
                            }

                            try {
                                dispatchAtOffset(dragOffset)
                                val downY = down.position.y

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        if (event.changes.none { it.pressed }) break
                                        continue
                                    }
                                    if (!change.pressed || change.changedToUpIgnoreConsumed()) {
                                        break
                                    }
                                    val deltaFromStart = change.position.y - downY
                                    val updatedOffset = (startVisualOffset + deltaFromStart).coerceIn(0f, currentScrollHeight)
                                    val moved = change.positionChange() != androidx.compose.ui.geometry.Offset.Zero
                                    change.consume()
                                    if (moved) {
                                        dragOffset = updatedOffset
                                        dispatchAtOffset(updatedOffset)
                                    }
                                }
                            } finally {
                                isDraggingScrollbar = false
                                scrollbarVisible = true
                                onScrollbarVisibilityChanged(true)
                                updateOverlayText("")
                            }
                        }
                    }
            )
        }

        // Visual scrollbar thumb positioned purely via graphicsLayer (zero measure/layout pass on scroll)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .graphicsLayer {
                    translationY = displayOffset
                    alpha = animatedPillAlpha
                }
                .width(animatedPillWidth)
                .height(thumbHeight)
                .background(
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(
                        topStart = animatedCornerRadius,
                        bottomStart = animatedCornerRadius,
                        topEnd = 0.dp,
                        bottomEnd = 0.dp
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isDraggingScrollbar) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    com.prantiux.pixelgallery.ui.icons.FontIcon(
                        unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.ArrowDropUp,
                        contentDescription = "Scroll up",
                        size = 28.sp,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                    com.prantiux.pixelgallery.ui.icons.FontIcon(
                        unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.ArrowDropDown,
                        contentDescription = "Scroll down",
                        size = 28.sp,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Thumb-tracked split date pill positioned via graphicsLayer
        AnimatedVisibility(
            visible = isDraggingScrollbar && activeOverlayText.isNotEmpty(),
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .graphicsLayer { translationY = displayOffset }
                .padding(end = 42.dp)
                .height(thumbHeight)
        ) {
            Box(
                modifier = Modifier.fillMaxHeight(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Surface(
                    shape = SplitDatePillShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = activeOverlayText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ScrollbarOverlay(
    text: String,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    // Center overlay no longer shown; date indicator tracks the scrollbar thumb directly.
}
