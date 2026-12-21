@file:OptIn(
    ExperimentalAnimationApi::class,
    ExperimentalFoundationApi::class,
    ExperimentalSharedTransitionApi::class
)

package com.prantiux.pixelgallery.ui.overlay

import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.Coil
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.size.Size
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.components.SecureThumbnailMemoryKeyRegistry
import com.prantiux.pixelgallery.ui.components.ThumbnailMemoryKeyRegistry
import com.prantiux.pixelgallery.ui.components.util.swipe
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.PhotoGridBoundsTransform
import com.prantiux.pixelgallery.ui.utils.gridHeroSharedKey
import com.prantiux.pixelgallery.ui.utils.isGridHeroOverlay
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.toggleScale
import net.engawapg.lib.zoomable.zoomable
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.OverlayMediaPager(
    state: OverlaySessionState,
    pagerState: PagerState,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    isDetailsOpen: Boolean,
    swipeDownToClose: Boolean,
    swipeUpToDetails: Boolean,
    latestDoubleTapToZoom: Boolean,
    latestDoubleTapZoomLevel: String,
    muteByDefault: Boolean,
    screenWidth: Float,
    screenHeight: Float,
    targetDecodeSize: Size,
    initialLaunchVideoId: Long?,
    leftMorphShape: Shape,
    rightMorphShape: Shape,
    overlayAudioAttributes: AudioAttributes,
    context: Context,
    haptic: HapticFeedback,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    var isDraggingSheetFromPager by remember { mutableStateOf(false) }

    HorizontalPager(
        state = pagerState,
        key = { index -> mediaItems.getOrNull(index)?.id ?: index },
        userScrollEnabled = !state.showDeleteConfirmation && !state.isZoomed && (!isDetailsOpen || isDraggingSheetFromPager),
        modifier = Modifier
            .fillMaxSize()
            .swipe(
                enabled = !state.isZoomed && !state.showDeleteConfirmation && (!isDetailsOpen || isDraggingSheetFromPager) && !state.isVideoFullscreen,
                onDragStart = {
                    val activeEpoch = ++state.sheetDragEpoch
                    isDraggingSheetFromPager = !isDetailsOpen
                    scope.launch {
                        if (activeEpoch == state.sheetDragEpoch) {
                            state.detailsPanelProgress.stop()
                            state.verticalOffset.stop()
                            state.predictiveBackAnim.stop()
                        }
                    }
                    state.wasPlayingBeforeDrag = state.exoPlayer?.isPlaying == true
                    state.exoPlayer?.pause()
                },
                onDrag = { dragAmount ->
                    val capturedEpoch = state.sheetDragEpoch
                    scope.launch {
                        if (capturedEpoch != state.sheetDragEpoch) return@launch
                        if (state.detailsPanelProgress.value > 0f || isDraggingSheetFromPager) {
                            if (dragAmount < 0f || state.detailsPanelProgress.value > 0f) {
                                val deltaProgress = dragAmount / (screenHeight * 0.5f)
                                val nextProgress = (state.detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f)
                                state.detailsPanelProgress.snapTo(nextProgress)
                                state.showControls = nextProgress < 0.1f
                            }
                        } else if (state.verticalOffset.value > 0f) {
                            state.gestureMode = GestureMode.VERTICAL_DOWN
                            val newOffset = (state.verticalOffset.value + dragAmount).coerceAtLeast(0f)
                            state.verticalOffset.snapTo(newOffset)
                        } else if (dragAmount < 0 && swipeUpToDetails) {
                            isDraggingSheetFromPager = true
                            val deltaProgress = dragAmount / (screenHeight * 0.5f)
                            val nextProgress = (state.detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f)
                            state.detailsPanelProgress.snapTo(nextProgress)
                            state.showControls = nextProgress < 0.1f
                        } else if (dragAmount > 0 && swipeDownToClose) {
                            state.gestureMode = GestureMode.VERTICAL_DOWN
                            val newOffset = (state.verticalOffset.value + dragAmount).coerceAtLeast(0f)
                            state.verticalOffset.snapTo(newOffset)
                        }
                    }
                },
                onDragEnd = { velocity ->
                    val settleEpoch = ++state.sheetDragEpoch
                    val wasSheetDrag = isDraggingSheetFromPager || state.detailsPanelProgress.value > 0f
                    isDraggingSheetFromPager = false
                    scope.launch {
                        var keepPaused = false
                        if (wasSheetDrag && state.detailsPanelProgress.value > 0f) {
                            val shouldOpen = if (velocity < -600f) true
                                else if (velocity > 600f) false
                                else state.detailsPanelProgress.value > 0.35f
                            keepPaused = shouldOpen

                            if (settleEpoch == state.sheetDragEpoch) {
                                state.detailsPanelProgress.animateTo(
                                    targetValue = if (shouldOpen) 1f else 0f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                                )
                                state.showControls = !shouldOpen
                            }
                        }

                        if (state.verticalOffset.value > 0f) {
                            if (velocity > 800f || state.verticalOffset.value > OverlayConstants.VERTICAL_CLOSE_THRESHOLD_PX) {
                                keepPaused = true
                                state.exoPlayer?.pause()
                                state.isDismissing = true
                                onDismiss()
                            } else {
                                launch {
                                    state.verticalOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                    state.gestureMode = GestureMode.NONE
                                }
                                if (state.wasPlayingBeforeDrag) state.exoPlayer?.play()
                            }
                        } else {
                            state.gestureMode = GestureMode.NONE
                            if (!keepPaused && state.wasPlayingBeforeDrag) state.exoPlayer?.play()
                        }
                    }
                }
            ),
        pageSpacing = 16.dp,
        beyondViewportPageCount = 1
    ) { page ->
        val pageItem = mediaItems.getOrNull(page) ?: return@HorizontalPager

        val deleteScale by animateFloatAsState(
            targetValue = if (pageItem.id == state.deletingItemId) 0f else 1f,
            animationSpec = tween(300, easing = FastOutSlowInEasing)
        )
        val deleteAlpha by animateFloatAsState(
            targetValue = if (pageItem.id == state.deletingItemId) 0f else 1f,
            animationSpec = tween(200, easing = FastOutLinearInEasing)
        )

        if (pageItem.isVideo) {
            OverlayVideoPageContent(
                state = state,
                page = page,
                pagerState = pagerState,
                pageItem = pageItem,
                overlayState = overlayState,
                isDetailsOpen = isDetailsOpen,
                latestDoubleTapToZoom = latestDoubleTapToZoom,
                latestDoubleTapZoomLevel = latestDoubleTapZoomLevel,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                initialLaunchVideoId = initialLaunchVideoId,
                deleteScale = deleteScale,
                deleteAlpha = deleteAlpha,
                leftMorphShape = leftMorphShape,
                rightMorphShape = rightMorphShape,
                context = context,
                haptic = haptic,
                scope = scope,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        } else {
            OverlayImagePageContent(
                state = state,
                page = page,
                pagerState = pagerState,
                pageItem = pageItem,
                overlayState = overlayState,
                isDetailsOpen = isDetailsOpen,
                latestDoubleTapToZoom = latestDoubleTapToZoom,
                latestDoubleTapZoomLevel = latestDoubleTapZoomLevel,
                muteByDefault = muteByDefault,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                targetDecodeSize = targetDecodeSize,
                deleteScale = deleteScale,
                deleteAlpha = deleteAlpha,
                overlayAudioAttributes = overlayAudioAttributes,
                context = context,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }
}

@Composable
private fun OverlayVideoPageContent(
    state: OverlaySessionState,
    page: Int,
    pagerState: PagerState,
    pageItem: MediaItem,
    overlayState: MediaViewModel.MediaOverlayState,
    isDetailsOpen: Boolean,
    latestDoubleTapToZoom: Boolean,
    latestDoubleTapZoomLevel: String,
    screenWidth: Float,
    screenHeight: Float,
    initialLaunchVideoId: Long?,
    deleteScale: Float,
    deleteAlpha: Float,
    leftMorphShape: Shape,
    rightMorphShape: Shape,
    context: Context,
    haptic: HapticFeedback,
    scope: CoroutineScope,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    val isCurrentPage = page == pagerState.currentPage
    val player = if (isCurrentPage) state.exoPlayer else null
    val videoZoomState = rememberZoomState()
    var thumbIntrinsicSize by remember(pageItem.id) { mutableStateOf(ComposeSize.Zero) }
    val cachedThumbSize = remember(pageItem.id, pageItem.uri, pageItem.size) {
        val thumbKey = if (pageItem.uri.scheme == "secure") {
            SecureThumbnailMemoryKeyRegistry.get(pageItem.id)
        } else {
            ThumbnailMemoryKeyRegistry.get(pageItem.id)
                ?: "${pageItem.uri}_${pageItem.size}_thumb_v4"
        }
        val bmp = thumbKey?.let { key ->
            Coil.imageLoader(context).memoryCache
                ?.get(MemoryCache.Key(key))
                ?.bitmap
        }
        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
            ComposeSize(bmp.width.toFloat(), bmp.height.toFloat())
        } else {
            ComposeSize.Zero
        }
    }
    var textureSizePx by remember(pageItem.id) { mutableStateOf(IntSize.Zero) }
    val activeVideoSize = player?.videoSize
    val activeFormat = player?.videoFormat
    val hasResolvedPlayerSize = isCurrentPage &&
        player != null &&
        state.isOpeningTransitionSettled &&
        state.videoIntrinsicSize.width > 0f &&
        state.videoIntrinsicSize.height > 0f
    val (resolvedVideoWidth, resolvedVideoHeight) = when {
        hasResolvedPlayerSize -> {
            state.videoIntrinsicSize.width to state.videoIntrinsicSize.height
        }
        isCurrentPage && state.isOpeningTransitionSettled && activeVideoSize != null && activeVideoSize.width > 0 && activeVideoSize.height > 0 -> {
            (activeVideoSize.width * activeVideoSize.pixelWidthHeightRatio) to activeVideoSize.height.toFloat()
        }
        isCurrentPage && state.isOpeningTransitionSettled && activeFormat != null && activeFormat.width > 0 && activeFormat.height > 0 -> {
            val swap = (activeFormat.rotationDegrees % 180) != 0
            val w = (if (swap) activeFormat.height else activeFormat.width).toFloat()
            val h = (if (swap) activeFormat.width else activeFormat.height).toFloat()
            w to h
        }
        thumbIntrinsicSize.width > 0f && thumbIntrinsicSize.height > 0f -> {
            thumbIntrinsicSize.width to thumbIntrinsicSize.height
        }
        cachedThumbSize.width > 0f && cachedThumbSize.height > 0f -> {
            cachedThumbSize.width to cachedThumbSize.height
        }
        pageItem.width > 0 && pageItem.height > 0 -> {
            pageItem.width.toFloat() to pageItem.height.toFloat()
        }
        else -> 0f to 0f
    }
    val hasKnownVideoBounds = resolvedVideoWidth > 0f && resolvedVideoHeight > 0f
    val safeVideoWidth = if (hasKnownVideoBounds) resolvedVideoWidth else screenWidth
    val safeVideoHeight = if (hasKnownVideoBounds) resolvedVideoHeight else screenHeight
    val textureMatchesVideoAspect = hasResolvedPlayerSize &&
        textureSizePx.width > 0 && textureSizePx.height > 0 &&
        abs(
            (textureSizePx.width.toFloat() / textureSizePx.height.toFloat()) -
                (state.videoIntrinsicSize.width / state.videoIntrinsicSize.height)
        ) < 0.03f

    LaunchedEffect(isCurrentPage, safeVideoWidth, safeVideoHeight) {
        if (isCurrentPage && safeVideoWidth > 0f && safeVideoHeight > 0f) {
            videoZoomState.setContentSize(ComposeSize(safeVideoWidth, safeVideoHeight))
        }
    }

    LaunchedEffect(pagerState.currentPage, videoZoomState.scale) {
        if (page == pagerState.currentPage) {
            state.isZoomed = videoZoomState.scale > 1.0f
        }
    }
    LaunchedEffect(state.resetZoomTrigger) {
        if (state.resetZoomTrigger > 0 && page == pagerState.currentPage && videoZoomState.scale > 1.0f) {
            videoZoomState.reset()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val rawVideoWidth = safeVideoWidth
        val rawVideoHeight = safeVideoHeight
        val fitScale = minOf(screenWidth / rawVideoWidth, screenHeight / rawVideoHeight)
        val fittedWidthPx = rawVideoWidth * fitScale
        val fittedHeightPx = rawVideoHeight * fitScale
        val density = LocalDensity.current
        val fittedWidthDp = with(density) { fittedWidthPx.toDp() }
        val fittedHeightDp = with(density) { fittedHeightPx.toDp() }

        val detailsProgress = state.detailsPanelProgress.value.coerceIn(0f, 1f)
        val isDetailsTransforming = isCurrentPage && detailsProgress > 0.01f

        val dragCloseProgress = if (isCurrentPage && !isDetailsTransforming && state.verticalOffset.value > 0f) {
            (state.verticalOffset.value / 400f).coerceIn(0f, 1f)
        } else 0f
        val dragScale = 1f - 0.25f * dragCloseProgress
        val predScale = if (isCurrentPage && !isDetailsTransforming && state.predictiveBackProgress > 0f) {
            1f - (state.predictiveBackProgress * 0.12f)
        } else 1f
        val combinedGestureScale = (dragScale * predScale).coerceIn(0.5f, 1f)

        val gestureWidthDp = fittedWidthDp * combinedGestureScale
        val gestureHeightDp = fittedHeightDp * combinedGestureScale
        val gestureOffsetX = if (isCurrentPage && !isDetailsTransforming && state.predictiveBackProgress > 0f) {
            val edgeSign = if (state.predictiveBackSwipeEdge == 0) 1f else -1f
            edgeSign * with(density) { 18.dp.toPx() } * state.predictiveBackProgress
        } else 0f
        val gestureOffsetY = if (isCurrentPage && !isDetailsTransforming) {
            state.verticalOffset.value
        } else 0f
        val gestureCornerDp = if (isCurrentPage && !isDetailsTransforming) {
            maxOf(
                if (state.predictiveBackProgress > 0f) state.predictiveBackProgress * 28f else 0f,
                if (dragCloseProgress > 0f) dragCloseProgress * 16f else 0f
            ).dp
        } else 0.dp
        val gestureClipShape = remember(gestureCornerDp) { RoundedCornerShape(gestureCornerDp) }

        val videoHeroEligible = !overlayState.suppressHeroClose &&
            (overlayState.heroItemIds == null || pageItem.id in overlayState.heroItemIds)
        val videoHeroKey = if (videoHeroEligible) {
            gridHeroSharedKey(
                mediaType = overlayState.mediaType,
                albumId = overlayState.albumId,
                itemId = pageItem.id,
                searchQuery = overlayState.searchQuery,
                searchFilter = overlayState.searchFilter
            )
        } else null
        val videoGridHeroSharedMod = if (videoHeroKey != null && sharedTransitionScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElementWithCallerManagedVisibility(
                    sharedContentState = rememberSharedContentState(key = videoHeroKey),
                    visible = overlayState.isVisible || !isCurrentPage,
                    boundsTransform = PhotoGridBoundsTransform,
                    clipInOverlayDuringTransition = OverlayClip(gestureClipShape)
                )
            }
        } else {
            Modifier
        }

        val videoSharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "share_hero_${pageItem.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(0.dp))
                )
            }
        } else Modifier

        Box(
            modifier = Modifier
                .offset { IntOffset(gestureOffsetX.roundToInt(), gestureOffsetY.roundToInt()) }
                .then(if (hasKnownVideoBounds) Modifier.size(gestureWidthDp, gestureHeightDp) else Modifier.fillMaxSize())
                .then(videoSharedMod)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    val fillScale = maxOf(screenWidth / rawVideoWidth, screenHeight / rawVideoHeight)
                    val detailsZoomTarget = (fillScale / fitScale).coerceAtLeast(1f)
                    val detailsScale = 1f + (detailsZoomTarget - 1f) * detailsProgress

                    if (isDetailsTransforming) {
                        val imageOffset = screenHeight * 0.25f * detailsProgress
                        this.translationY = -imageOffset
                        this.scaleX = detailsScale
                        this.scaleY = detailsScale
                    }

                    this.scaleX *= deleteScale
                    this.scaleY *= deleteScale
                    this.alpha *= deleteAlpha
                }
                .then(
                    if (isCurrentPage) {
                        Modifier.zoomable(
                            zoomState = videoZoomState,
                            onTap = {
                                if (!isDetailsOpen) {
                                    state.showBars = !state.showBars
                                    if (state.showBars) {
                                        state.lastInteractionTime = System.currentTimeMillis()
                                    }
                                    state.showControls = state.showBars
                                }
                            },
                            onDoubleTap = { position ->
                                if (latestDoubleTapToZoom) {
                                    val targetScale = when (latestDoubleTapZoomLevel) {
                                        "3x" -> 3f
                                        "4x" -> 4f
                                        "Fit" -> {
                                            val fillScale = maxOf(screenWidth / rawVideoWidth, screenHeight / rawVideoHeight)
                                            val ratio = fillScale / fitScale
                                            if (ratio <= 1.05f) 2f else ratio
                                        }
                                        else -> 2f
                                    }
                                    videoZoomState.toggleScale(targetScale = targetScale, position = position)
                                }
                            }
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(videoGridHeroSharedMod)
            ) {
                AsyncImage(
                    model = buildOverlayImageRequest(
                        context = context,
                        item = pageItem,
                        size = Size(1080, 1080),
                        useThumbPlaceholder = true,
                        crossfade = false
                    ),
                    contentDescription = if (isCurrentPage) null else pageItem.displayName,
                    onSuccess = { imgState ->
                        thumbIntrinsicSize = imgState.painter.intrinsicSize
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (gestureCornerDp > 0.dp) Modifier.clip(gestureClipShape) else Modifier),
                    contentScale = if (hasKnownVideoBounds) ContentScale.Crop else ContentScale.Fit
                )
            }

            if (player != null) {
                var videoTextureView by remember { mutableStateOf<TextureView?>(null) }
                DisposableEffect(player, videoTextureView) {
                    val tv = videoTextureView
                    if (tv != null) {
                        player.setVideoTextureView(tv)
                    }
                    onDispose {
                        if (tv != null) {
                            player.clearVideoTextureView(tv)
                        }
                    }
                }
                val isAwaitingInitialVideoHero =
                    isGridHeroOverlay(overlayState) &&
                        pageItem.id == initialLaunchVideoId &&
                        !state.isVideoOpeningSettled
                val isHeroTransitionRunning =
                    isGridHeroOverlay(overlayState) &&
                        sharedTransitionScope?.isTransitionActive == true
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            clipToOutline = true
                            videoTextureView = this
                        }
                    },
                    onRelease = { tv ->
                        player.clearVideoTextureView(tv)
                        if (videoTextureView === tv) {
                            videoTextureView = null
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (gestureCornerDp > 0.dp) Modifier.clip(gestureClipShape) else Modifier)
                        .onSizeChanged { textureSizePx = it }
                        .graphicsLayer {
                            alpha = if (
                                state.isDismissing ||
                                isAwaitingInitialVideoHero ||
                                isHeroTransitionRunning ||
                                !state.isVideoFirstFrameRendered ||
                                !textureMatchesVideoAspect
                            ) 0f else 1f
                        }
                )
            }

            if (player != null) {

            val latestIsZoomed by rememberUpdatedState(state.isZoomed)
            val handleSeekDoubleTap: (SeekIndicatorState) -> Unit = { direction ->
                if (latestIsZoomed) {
                    scope.launch { videoZoomState.reset() }
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.seekJob?.cancel()
                    if (state.seekIndicatorState != direction) state.seekAmount = 0
                    state.seekIndicatorState = direction
                    if (direction == SeekIndicatorState.LEFT) {
                        state.seekAmount -= 10
                        val target = (player.currentPosition - 10000L).coerceAtLeast(0L)
                        player.seekTo(target)
                    } else {
                        state.seekAmount += 10
                        val maxPos = if (player.duration > 0L) player.duration else Long.MAX_VALUE
                        val target = (player.currentPosition + 10000L).coerceAtMost(maxPos)
                        player.seekTo(target)
                    }
                    state.seekJob = scope.launch {
                        delay(600)
                        state.seekIndicatorState = null
                        state.seekAmount = 0
                    }
                }
            }
            val handleSeekTap: () -> Unit = {
                if (!isDetailsOpen) {
                    state.showBars = !state.showBars
                    if (state.showBars) {
                        state.lastInteractionTime = System.currentTimeMillis()
                    }
                    state.showControls = state.showBars
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.3f)
                    .align(Alignment.CenterStart)
                    .pointerInput(player) {
                        detectTapGestures(
                            onDoubleTap = { handleSeekDoubleTap(SeekIndicatorState.LEFT) },
                            onTap = { handleSeekTap() }
                        )
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.3f)
                    .align(Alignment.CenterEnd)
                    .pointerInput(player) {
                        detectTapGestures(
                            onDoubleTap = { handleSeekDoubleTap(SeekIndicatorState.RIGHT) },
                            onTap = { handleSeekTap() }
                        )
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.4f)
                    .align(Alignment.Center)
                    .pointerInput(player) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            if (player.isPlaying) {
                                var localHoldingFor2x = false
                                var barsWereVisibleOnHold = false
                                val holdJobLocal = scope.launch {
                                    delay(500)
                                    barsWereVisibleOnHold = state.showBars && state.showControls
                                    localHoldingFor2x = true
                                    state.isHoldingFor2x = true
                                    player.setPlaybackSpeed(2f)
                                }
                                try {
                                    var up = false
                                    while (!up) {
                                        val event = awaitPointerEvent()
                                        val multiTouch = event.changes.count { it.pressed } > 1
                                        if (multiTouch || event.changes.any { it.positionChange().getDistance() > 10f }) {
                                            holdJobLocal.cancel()
                                            if (localHoldingFor2x) {
                                                player.setPlaybackSpeed(1f)
                                                state.isHoldingFor2x = false
                                                localHoldingFor2x = false
                                                if (barsWereVisibleOnHold) {
                                                    state.showBars = true
                                                    state.showControls = true
                                                }
                                            }
                                        }
                                        if (event.changes.none { it.pressed }) {
                                            up = true
                                        }
                                    }
                                } finally {
                                    holdJobLocal.cancel()
                                    if (localHoldingFor2x || state.isHoldingFor2x) {
                                        player.setPlaybackSpeed(1f)
                                        state.isHoldingFor2x = false
                                        if (localHoldingFor2x && barsWereVisibleOnHold) {
                                            state.showBars = true
                                            state.showControls = true
                                        }
                                    }
                                }
                            }
                        }
                    }
            )

            AnimatedVisibility(
                visible = state.seekIndicatorState == SeekIndicatorState.LEFT,
                enter = slideInHorizontally(animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)) { -it } + fadeIn(),
                exit = slideOutHorizontally { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            shape = leftMorphShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FontIcon(
                            unicode = FontIcons.FastRewind,
                            contentDescription = "Rewind",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${abs(state.seekAmount)}s",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state.seekIndicatorState == SeekIndicatorState.RIGHT,
                enter = slideInHorizontally(animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)) { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            shape = rightMorphShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FontIcon(
                            unicode = FontIcons.FastForward,
                            contentDescription = "Forward",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${abs(state.seekAmount)}s",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state.isHoldingFor2x,
                enter = slideInVertically(animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f)) { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "2x Speed",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.width(8.dp))
                        FontIcon(
                            unicode = FontIcons.FastForward,
                            contentDescription = "Fast Forward",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            } // end if (player != null)
        }
    }
}

@Composable
private fun OverlayImagePageContent(
    state: OverlaySessionState,
    page: Int,
    pagerState: PagerState,
    pageItem: MediaItem,
    overlayState: MediaViewModel.MediaOverlayState,
    isDetailsOpen: Boolean,
    latestDoubleTapToZoom: Boolean,
    latestDoubleTapZoomLevel: String,
    muteByDefault: Boolean,
    screenWidth: Float,
    screenHeight: Float,
    targetDecodeSize: Size,
    deleteScale: Float,
    deleteAlpha: Float,
    overlayAudioAttributes: AudioAttributes,
    context: Context,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    val zoomState = rememberZoomState()
    var imageIntrinsicSize by remember(pageItem.uri, pageItem.size) {
        val initialSize = if (pageItem.width > 0 && pageItem.height > 0) {
            ComposeSize(pageItem.width.toFloat(), pageItem.height.toFloat())
        } else {
            val thumbKey = if (pageItem.uri.scheme == "secure") {
                SecureThumbnailMemoryKeyRegistry.get(pageItem.id)
            } else {
                ThumbnailMemoryKeyRegistry.get(pageItem.id)
                    ?: "${pageItem.uri}_${pageItem.size}_thumb_v4"
            }
            val bmp = thumbKey?.let { key ->
                Coil.imageLoader(context).memoryCache
                    ?.get(MemoryCache.Key(key))
                    ?.bitmap
            }
            if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                ComposeSize(bmp.width.toFloat(), bmp.height.toFloat())
            } else {
                ComposeSize.Zero
            }
        }
        mutableStateOf(initialSize)
    }

    LaunchedEffect(pagerState.currentPage, zoomState.scale) {
        if (page == pagerState.currentPage) {
            state.isZoomed = zoomState.scale > 1.0f
        }
    }
    LaunchedEffect(state.resetZoomTrigger) {
        if (state.resetZoomTrigger > 0 && page == pagerState.currentPage && zoomState.scale > 1.0f) {
            zoomState.reset()
        }
    }
    LaunchedEffect(state.animateResetZoomTrigger) {
        if (state.animateResetZoomTrigger > 0 && page == pagerState.currentPage && zoomState.scale > 1.0f) {
            zoomState.changeScale(1f, Offset.Zero)
        }
    }

    val rawImageWidth = when {
        imageIntrinsicSize.width > 0f -> imageIntrinsicSize.width
        pageItem.width > 0 -> pageItem.width.toFloat()
        else -> screenWidth
    }
    val rawImageHeight = when {
        imageIntrinsicSize.height > 0f -> imageIntrinsicSize.height
        pageItem.height > 0 -> pageItem.height.toFloat()
        else -> screenHeight
    }
    val fitScale = minOf(screenWidth / rawImageWidth, screenHeight / rawImageHeight)
    val fittedWidthPx = rawImageWidth * fitScale
    val fittedHeightPx = rawImageHeight * fitScale
    val density = LocalDensity.current
    val fittedWidthDp = with(density) { fittedWidthPx.toDp() }
    val fittedHeightDp = with(density) { fittedHeightPx.toDp() }

    val isCurrentPage = page == pagerState.currentPage
    val detailsProgress = state.detailsPanelProgress.value.coerceIn(0f, 1f)
    val isDetailsTransforming = isCurrentPage && detailsProgress > 0.01f

    val dragCloseProgress = if (isCurrentPage && !isDetailsTransforming && state.verticalOffset.value > 0f) {
        (state.verticalOffset.value / 400f).coerceIn(0f, 1f)
    } else 0f
    val dragScale = 1f - 0.25f * dragCloseProgress
    val predScale = if (isCurrentPage && !isDetailsTransforming && state.predictiveBackProgress > 0f) {
        1f - (state.predictiveBackProgress * 0.12f)
    } else 1f
    val combinedGestureScale = (dragScale * predScale).coerceIn(0.5f, 1f)

    val gestureWidthDp = fittedWidthDp * combinedGestureScale
    val gestureHeightDp = fittedHeightDp * combinedGestureScale
    val gestureOffsetX = if (isCurrentPage && !isDetailsTransforming && state.predictiveBackProgress > 0f) {
        val edgeSign = if (state.predictiveBackSwipeEdge == 0) 1f else -1f
        edgeSign * with(density) { 18.dp.toPx() } * state.predictiveBackProgress
    } else 0f
    val gestureOffsetY = if (isCurrentPage && !isDetailsTransforming) {
        state.verticalOffset.value
    } else 0f
    val gestureCornerDp = if (isCurrentPage && !isDetailsTransforming) {
        maxOf(
            if (state.predictiveBackProgress > 0f) state.predictiveBackProgress * 28f else 0f,
            if (dragCloseProgress > 0f) dragCloseProgress * 16f else 0f
        ).dp
    } else 0.dp
    val gestureClipShape = remember(gestureCornerDp) { RoundedCornerShape(gestureCornerDp) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val activeMotionFile = if (page == pagerState.currentPage && state.isMotionPlaying) {
            state.resolveCapabilities(pageItem, overlayState.mediaType == "secure")?.motionVideoFile
        } else null

        val photoHeroEligible = !pageItem.isVideo &&
            !overlayState.suppressHeroClose &&
            (overlayState.heroItemIds == null || pageItem.id in overlayState.heroItemIds)
        val photoHeroKey = if (photoHeroEligible) {
            gridHeroSharedKey(
                mediaType = overlayState.mediaType,
                albumId = overlayState.albumId,
                itemId = pageItem.id,
                searchQuery = overlayState.searchQuery,
                searchFilter = overlayState.searchFilter
            )
        } else null
        val gridHeroSharedMod = if (photoHeroKey != null && sharedTransitionScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElementWithCallerManagedVisibility(
                    sharedContentState = rememberSharedContentState(key = photoHeroKey),
                    visible = overlayState.isVisible || !isCurrentPage,
                    boundsTransform = PhotoGridBoundsTransform,
                    clipInOverlayDuringTransition = OverlayClip(gestureClipShape)
                )
            }
        } else {
            Modifier
        }

        val imageSharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "share_hero_${pageItem.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(0.dp))
                )
            }
        } else Modifier

        Box(
            modifier = Modifier
                .offset { IntOffset(gestureOffsetX.roundToInt(), gestureOffsetY.roundToInt()) }
                .size(gestureWidthDp, gestureHeightDp)
                .then(imageSharedMod)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    val fillScale = maxOf(screenWidth / rawImageWidth, screenHeight / rawImageHeight)
                    val detailsZoomTarget = (fillScale / fitScale).coerceAtLeast(1f)
                    val detailsScale = 1f + (detailsZoomTarget - 1f) * detailsProgress

                    if (isDetailsTransforming) {
                        val imageOffset = screenHeight * 0.25f * detailsProgress
                        this.translationY = -imageOffset
                        this.scaleX = detailsScale
                        this.scaleY = detailsScale
                    }

                    this.scaleX *= deleteScale
                    this.scaleY *= deleteScale
                    this.alpha *= deleteAlpha
                }
                .zoomable(
                    zoomState = zoomState,
                    enableOneFingerZoom = true,
                    onTap = {
                        if (!isDetailsOpen) {
                            state.showBars = !state.showBars
                            if (state.showBars) {
                                state.lastInteractionTime = System.currentTimeMillis()
                            }
                            state.showControls = state.showBars
                        }
                    },
                    onDoubleTap = { position ->
                        if (latestDoubleTapToZoom) {
                            val targetScale = when (latestDoubleTapZoomLevel) {
                                "3x" -> 3f
                                "4x" -> 4f
                                "Fit" -> {
                                    val fillScale = maxOf(screenWidth / rawImageWidth, screenHeight / rawImageHeight)
                                    val ratio = fillScale / fitScale
                                    if (ratio <= 1.05f) 2f else ratio
                                }
                                else -> 2f
                            }
                            zoomState.toggleScale(targetScale = targetScale, position = position)
                        }
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(gridHeroSharedMod)
            ) {
                AsyncImage(
                    model = buildOverlayImageRequest(
                        context = context,
                        item = pageItem,
                        size = targetDecodeSize,
                        useThumbPlaceholder = true,
                        crossfade = false
                    ),
                    contentDescription = pageItem.displayName,
                    contentScale = ContentScale.Crop,
                    onSuccess = { imgState ->
                        imageIntrinsicSize = imgState.painter.intrinsicSize
                        zoomState.setContentSize(imgState.painter.intrinsicSize)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (gestureCornerDp > 0.dp) Modifier.clip(gestureClipShape) else Modifier)
                )
            }

            if (activeMotionFile != null && activeMotionFile.exists()) {
                var isMotionFirstFrameRendered by remember(activeMotionFile.absolutePath) { mutableStateOf(false) }
                val motionPlayer = remember(activeMotionFile.absolutePath) {
                    val motionLoadControl = DefaultLoadControl.Builder()
                        .setBufferDurationsMs(1000, 4000, 300, 600)
                        .setTargetBufferBytes(4 * 1024 * 1024)
                        .setPrioritizeTimeOverSizeThresholds(false)
                        .build()
                    ExoPlayer.Builder(context)
                        .setLoadControl(motionLoadControl)
                        .setAudioAttributes(overlayAudioAttributes, !muteByDefault)
                        .build()
                        .apply {
                            repeatMode = Player.REPEAT_MODE_ONE
                            volume = if (muteByDefault) 0f else 1f
                            addListener(object : Player.Listener {
                                override fun onRenderedFirstFrame() {
                                    isMotionFirstFrameRendered = true
                                }
                            })
                            setMediaItem(ExoMediaItem.fromUri(Uri.fromFile(activeMotionFile)))
                            prepare()
                            playWhenReady = true
                        }
                }
                DisposableEffect(motionPlayer) {
                    onDispose { motionPlayer.release() }
                }
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(
                            R.layout.overlay_player_texture_view,
                            null
                        ) as PlayerView).apply {
                            player = motionPlayer
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setKeepContentOnPlayerReset(false)
                            useController = false
                            controllerAutoShow = false
                        }
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (isMotionFirstFrameRendered) 1f else 0f
                        }
                )
            }
        }
    }
}
