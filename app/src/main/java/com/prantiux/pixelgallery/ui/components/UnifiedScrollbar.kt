package com.prantiux.pixelgallery.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.*

/**
 * Scrollbar behavior mode
 */
enum class ScrollbarMode {
    /**
     * Jumps between date groups (e.g., "Today", "Yesterday", "12 Dec")
     * Shows "Month Year" in center overlay
     */
    DATE_JUMPING,
    
    /**
     * Jumps between day-left groups (e.g., "30 days left", "1 day left")
     * Shows day-left text in center overlay
     */
    DAY_LEFT_JUMPING,
    
    /**
     * Smooth scrolling without jumping to specific groups
     * No center overlay
     */
    SMOOTH_SCROLLING
}

/**
 * Data class for date-based groups (Photos/Gallery screen)
 */
data class DateGroupInfo(
    val date: String,
    val displayDate: String,
    val itemCount: Int
)

/**
 * Data class for day-left groups (RecycleBin screen)
 */
data class DayLeftGroupInfo(
    val daysLeft: Int,
    val displayText: String,
    val itemCount: Int
)

/**
 * Unified Scrollbar Component
 * 
 * A consistent, reusable scrollbar that supports three modes:
 * 1. Date jumping for photo galleries
 * 2. Day-left jumping for recycle bin
 * 3. Smooth scrolling for albums
 * 
 * @param modifier Modifier for positioning the scrollbar
 * @param gridState The LazyGridState to control
 * @param mode The scrollbar behavior mode
 * @param topPadding Padding from top of screen (to avoid header)
 * @param dateGroups List of date groups (for DATE_JUMPING mode)
 * @param dayLeftGroups List of day-left groups (for DAY_LEFT_JUMPING mode)
 * @param totalItems Total number of items in the grid (for SMOOTH_SCROLLING mode)
 * @param coroutineScope Coroutine scope for launching scroll operations
 * @param isDarkTheme Whether dark theme is active
 * @param onScrollbarVisibilityChanged Callback when scrollbar visibility changes
 * @param onOverlayTextChanged Callback when overlay text changes (for center display)
 */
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
    // State management
    var scrollbarVisible by remember { mutableStateOf(false) }
    var isDraggingScrollbar by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableStateOf(0f) }
    var lastSnappedKey by remember { mutableStateOf("") }
    var activeOverlayText by remember { mutableStateOf("") }
    val smoothDragChannel = remember { Channel<Float>(Channel.CONFLATED) }
    val headerHeightCache = remember(contentOffsetIndex) { mutableStateMapOf<Int, Int>() }
    var lastMediaTileHeight by remember { mutableIntStateOf(360) }
    
    val view = LocalView.current
    val updateOverlayText: (String) -> Unit = { text ->
        activeOverlayText = text
        onOverlayTextChanged(text)
    }

    val isScrollable by remember(gridState) {
        derivedStateOf { gridState.canScrollForward || gridState.canScrollBackward }
    }
    
    // Auto-hide scrollbar when not scrolling or dragging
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
    
    // Scrollbar container (full width so thumb-tracked date bubble isn't clipped; only thumb captures touch)
    Box(
        modifier = modifier
            .padding(top = topPadding)
            .fillMaxWidth()
            .fillMaxHeight()
    ) {
        // Record observed header and tile pixel sizes cleanly via snapshotFlow
        val layoutInfo = gridState.layoutInfo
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

        // Calculate scrollbar position
        val firstVisibleItemIndex = gridState.firstVisibleItemIndex
        val layoutMediaTotal = (layoutInfo.totalItemsCount - contentOffsetIndex).coerceAtLeast(0)
        val effectiveTotalItems = if (totalItems > 0) totalItems else layoutMediaTotal
        val latestTotalItems by rememberUpdatedState(effectiveTotalItems)
        val effectiveColumns = columns.coerceAtLeast(1)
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

        // Single serialized collector driving smooth pixel scrolling without coroutine thrashing
        LaunchedEffect(gridState, contentOffsetIndex, effectiveColumns) {
            for (percentage in smoothDragChannel) {
                val itemCountNow = latestTotalItems
                val infoNow = gridState.layoutInfo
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

        val scrollPercentage = when (mode) {
            ScrollbarMode.DATE_JUMPING -> {
                val total = dateGroups.sumOf { it.itemCount + 1 }
                if (total > 0) firstVisibleItemIndex.toFloat() / total.toFloat() else 0f
            }
            ScrollbarMode.DAY_LEFT_JUMPING -> {
                val total = dayLeftGroups.sumOf { it.itemCount + 1 }
                if (total > 0) firstVisibleItemIndex.toFloat() / total.toFloat() else 0f
            }
            ScrollbarMode.SMOOTH_SCROLLING -> {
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
        
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val thumbHeight = 60.dp
            val thumbHeightPx = with(density) { thumbHeight.toPx() }
            // Consistent travel range so grabbing or releasing never jumps the thumb position
            val scrollHeight = (with(density) { maxHeight.toPx() } * 0.85f).coerceAtLeast(1f)
            
            val displayOffset = if (isDraggingScrollbar) {
                dragOffset.coerceIn(0f, scrollHeight)
            } else {
                (scrollHeight * scrollPercentage).coerceIn(0f, scrollHeight)
            }

            // Fresh state references for the stationary pointerInput track
            val currentScrollbarVisible by rememberUpdatedState(scrollbarVisible)
            val currentIsDragging by rememberUpdatedState(isDraggingScrollbar)
            val currentDisplayOffset by rememberUpdatedState(displayOffset)
            val currentScrollHeight by rememberUpdatedState(scrollHeight)
            val currentMode by rememberUpdatedState(mode)
            val currentDateGroups by rememberUpdatedState(dateGroups)
            val currentDayLeftGroups by rememberUpdatedState(dayLeftGroups)
            val currentTotalItems by rememberUpdatedState(effectiveTotalItems)
            val currentTargetScrollOffset by rememberUpdatedState(targetScrollOffset)
            val currentContentOffsetIndex by rememberUpdatedState(contentOffsetIndex)
            val currentGridState by rememberUpdatedState(gridState)
            
            // Animated pill width and visibility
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
            
            // Animated corner radius for smooth transition
            val animatedCornerRadius by animateDpAsState(
                targetValue = if (isDraggingScrollbar) 30.dp else 12.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "cornerRadius"
            )

            // Reserve full 48dp-wide systemGestureExclusion BEFORE touch down so Android back swipe never steals a held finger
            val isInteractive = scrollbarVisible || isDraggingScrollbar || animatedPillAlpha > 0.05f
            if (isInteractive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (with(density) { displayOffset.toDp() } - 24.dp).coerceAtLeast(0.dp))
                        .width(48.dp)
                        .height(thumbHeight + 48.dp)
                        .systemGestureExclusion()
                )
            }

            // Stationary full-height edge track so thumb offset/size animations never skew pointer coordinates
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

                                // Claim touch in Initial pass immediately so grid/edge handlers cannot steal or cancel hold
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
                                            handleDateJumping(
                                                newPercentage = percentage,
                                                dateGroups = currentDateGroups,
                                                contentOffsetIndex = currentContentOffsetIndex,
                                                lastSnappedKey = lastSnappedKey,
                                                onKeyChanged = { lastSnappedKey = it },
                                                onHaptic = {
                                                    view.performHapticFeedback(
                                                        HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                                                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                                                    )
                                                },
                                                onScroll = { index ->
                                                    coroutineScope.launch {
                                                        currentGridState.scrollToItem(index, currentTargetScrollOffset)
                                                    }
                                                },
                                                onOverlayTextChanged = updateOverlayText
                                            )
                                        }
                                        ScrollbarMode.DAY_LEFT_JUMPING -> {
                                            handleDayLeftJumping(
                                                newPercentage = percentage,
                                                dayLeftGroups = currentDayLeftGroups,
                                                contentOffsetIndex = currentContentOffsetIndex,
                                                lastSnappedKey = lastSnappedKey,
                                                onKeyChanged = { lastSnappedKey = it },
                                                onHaptic = {
                                                    view.performHapticFeedback(
                                                        HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                                                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                                                    )
                                                },
                                                onScroll = { index ->
                                                    coroutineScope.launch {
                                                        currentGridState.scrollToItem(index, currentTargetScrollOffset)
                                                    }
                                                },
                                                onOverlayTextChanged = updateOverlayText
                                            )
                                        }
                                        ScrollbarMode.SMOOTH_SCROLLING -> {
                                            smoothDragChannel.trySend(percentage)
                                        }
                                    }
                                }

                                try {
                                    dispatchAtOffset(dragOffset)
                                    val downY = down.position.y

                                    // Stay active as long as the pointer remains pressed, even when held stationary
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
                                    // Leave scrollbarVisible true so LaunchedEffect runs normal 1500ms fade-out
                                    scrollbarVisible = true
                                    onScrollbarVisibilityChanged(true)
                                    updateOverlayText("")
                                }
                            }
                        }
                )
            }
            
            // Visual scrollbar thumb
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = with(density) { displayOffset.toDp() })
                    .width(animatedPillWidth)
                    .height(thumbHeight)
                    .alpha(animatedPillAlpha)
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

            // Thumb-tracked split date pill (fully rounded outer left corners, subtle inner split right corners)
            AnimatedVisibility(
                visible = isDraggingScrollbar && activeOverlayText.isNotEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = with(density) { displayOffset.toDp() })
                    .padding(end = 42.dp)
                    .height(thumbHeight)
            ) {
                Box(
                    modifier = Modifier.fillMaxHeight(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 24.dp,
                            bottomStart = 24.dp,
                            topEnd = 6.dp,
                            bottomEnd = 6.dp
                        ),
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
}

/**
 * Handle date jumping logic (for Photos/Gallery screen)
 */
private fun handleDateJumping(
    newPercentage: Float,
    dateGroups: List<DateGroupInfo>,
    contentOffsetIndex: Int,
    lastSnappedKey: String?,
    onKeyChanged: (String) -> Unit,
    onHaptic: () -> Unit,
    onScroll: (Int) -> Unit,
    onOverlayTextChanged: (String) -> Unit
) {
    if (dateGroups.isEmpty()) return
    
    val targetGroupIndex = (newPercentage * (dateGroups.size - 1)).toInt()
        .coerceIn(0, dateGroups.size - 1)
        
    val targetGroup = dateGroups[targetGroupIndex]
    val targetDate = targetGroup.date
    if (lastSnappedKey != targetDate) {
        onKeyChanged(targetDate)
        onHaptic()
        onOverlayTextChanged(targetGroup.displayDate ?: targetDate)
        
        var headerIndex = contentOffsetIndex
        for (i in 0 until targetGroupIndex) {
            headerIndex += dateGroups[i].itemCount + 1
        }
        
        onScroll(headerIndex)
    }
}

/**
 * Handle day-left jumping logic (for RecycleBin screen)
 */
private fun handleDayLeftJumping(
    newPercentage: Float,
    dayLeftGroups: List<DayLeftGroupInfo>,
    contentOffsetIndex: Int,
    lastSnappedKey: String?,
    onKeyChanged: (String) -> Unit,
    onHaptic: () -> Unit,
    onScroll: (Int) -> Unit,
    onOverlayTextChanged: (String) -> Unit
) {
    if (dayLeftGroups.isEmpty()) return
    
    val targetGroupIndex = (newPercentage * (dayLeftGroups.size - 1)).toInt()
        .coerceIn(0, dayLeftGroups.size - 1)
        
    val targetGroup = dayLeftGroups[targetGroupIndex]
    val targetKey = targetGroup.daysLeft.toString()
    
    if (targetKey != lastSnappedKey) {
        onKeyChanged(targetKey)
        onHaptic()
        onOverlayTextChanged(targetGroup.displayText)
        
        var headerIndex = contentOffsetIndex
        for (i in 0 until targetGroupIndex) {
            headerIndex += dayLeftGroups[i].itemCount + 1
        }
        
        onScroll(headerIndex)
    }
}

/**
 * Handle smooth scrolling logic (for Album screen)
 */
private fun handleSmoothScrolling(
    newPercentage: Float,
    totalItems: Int,
    targetScrollOffset: Int,
    contentOffsetIndex: Int,
    coroutineScope: CoroutineScope,
    gridState: LazyGridState
) {
    if (totalItems <= 0) return
    
    // Convert percentage directly to an item index with offset
    val targetItemIndex = contentOffsetIndex + (newPercentage * (totalItems - 1)).toInt()
        .coerceIn(0, totalItems - 1)
        
    coroutineScope.launch {
        gridState.scrollToItem(targetItemIndex, targetScrollOffset)
    }
}

/**
 * Composable for displaying the center overlay text
 * Should be placed in the parent Box with Alignment.Center
 */
@Composable
fun ScrollbarOverlayText(
    text: String,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    // Smooth fade animation for the overlay text
    val alpha by animateFloatAsState(
        targetValue = if (isVisible && text.isNotEmpty()) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "overlayAlpha"
    )

    if (alpha > 0f) {
        Text(
            text = text,
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = com.prantiux.pixelgallery.ui.theme.expressiveTimeFont
            ),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = modifier.alpha(alpha)
        )
    }
}
