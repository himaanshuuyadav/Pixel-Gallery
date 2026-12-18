@file:OptIn(ExperimentalAnimationApi::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)

package com.prantiux.pixelgallery.ui.overlay

import com.prantiux.pixelgallery.ui.components.util.swipe
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.toggleScale
import net.engawapg.lib.zoomable.zoomable
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.prantiux.pixelgallery.ui.animation.bounceScale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.graphics.shapes.Morph
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import com.prantiux.pixelgallery.ui.shapes.SmoothCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.view.LayoutInflater
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.MenuToCloseIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.components.DetailsBottomSheetContent
import com.prantiux.pixelgallery.ui.components.ExpressiveQuickActionTiles
import com.prantiux.pixelgallery.ui.components.QuickActionTileItem
import com.prantiux.pixelgallery.ui.utils.PhotoGridBoundsTransform



@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun MediaOverlay(
    viewModel: MediaViewModel,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    videoPositionDataStore: com.prantiux.pixelgallery.data.VideoPositionDataStore,
    onDismiss: () -> Unit,
    isFallbackList: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    isShareSheetVisible: Boolean = false
) {
    val isSecure = overlayState.mediaType == "secure"
    if (isSecure) {
        com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme(darkTheme = true, amoledMode = true) {
            MediaOverlayImpl(
                viewModel, overlayState, mediaItems, settingsDataStore, videoPositionDataStore, onDismiss,
                isFallbackList, sharedTransitionScope, animatedVisibilityScope, isShareSheetVisible
            )
        }
    } else {
        MediaOverlayImpl(
            viewModel, overlayState, mediaItems, settingsDataStore, videoPositionDataStore, onDismiss,
            isFallbackList, sharedTransitionScope, animatedVisibilityScope, isShareSheetVisible
        )
    }
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
private fun MediaOverlayImpl(
    viewModel: MediaViewModel,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    videoPositionDataStore: com.prantiux.pixelgallery.data.VideoPositionDataStore,
    onDismiss: () -> Unit,
    isFallbackList: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    isShareSheetVisible: Boolean = false
) {
    val state = remember { OverlaySessionState(overlayState.selectedIndex) }
    val isHeroLaunch = overlayState.isVisible && com.prantiux.pixelgallery.ui.utils.isGridHeroOverlay(overlayState)

    val initialLaunchVideoId = remember(overlayState.launchId) {
        if (isHeroLaunch &&
            (overlayState.selectedItem?.isVideo == true || mediaItems.firstOrNull { it.id == overlayState.selectedItemId }?.isVideo == true)
        ) {
            overlayState.selectedItemId
        } else {
            null
        }
    }

    remember(overlayState.launchId) {
        state.isOpeningTransitionSettled = !isHeroLaunch
        state.isVideoOpeningSettled = initialLaunchVideoId == null
        state.showBars = true
        state.showControls = true
        state.startedWithSingleFallback = isFallbackList
        state.awaitingFullListResolution = isFallbackList
        if (isFallbackList) {
            state.frozenMediaItems.clear()
            state.frozenMediaItems.addAll(mediaItems)
        }
        true
    }

    val holdFallbackUntilOpeningSettles = state.startedWithSingleFallback &&
        !state.isOpeningTransitionSettled &&
        !isFallbackList

    LaunchedEffect(mediaItems, state.isDeleting, isFallbackList, state.isOpeningTransitionSettled) {
        if (!state.isDeleting) {
            if (state.startedWithSingleFallback && !state.isOpeningTransitionSettled) {
                if (isFallbackList && state.frozenMediaItems.isEmpty()) {
                    state.frozenMediaItems.addAll(mediaItems)
                }
            } else {
                state.frozenMediaItems.clear()
                state.frozenMediaItems.addAll(mediaItems)
                if (!isFallbackList) {
                    state.awaitingFullListResolution = false
                }
            }
        }
    }

    val effectiveMediaItems = if (state.isDeleting || holdFallbackUntilOpeningSettles) {
        state.frozenMediaItems
    } else {
        mediaItems
    }

    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val view = LocalView.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val pageWidthPx = remember(configuration.screenWidthDp, density.density) {
        if (configuration.screenWidthDp > 0) {
            configuration.screenWidthDp * density.density
        } else {
            1080f
        }
    }
    val screenWidth = pageWidthPx
    val screenHeight = remember(configuration.screenHeightDp, density.density) {
        with(density) { configuration.screenHeightDp.dp.toPx() }
    }
    val targetDecodeSize = remember(configuration.screenWidthDp, configuration.screenHeightDp, density.density) {
        val screenWidthPx = if (configuration.screenWidthDp > 0) {
            (configuration.screenWidthDp * density.density).roundToInt()
        } else {
            1080
        }
        val screenHeightPx = if (configuration.screenHeightDp > 0) {
            (configuration.screenHeightDp * density.density).roundToInt()
        } else {
            1920
        }
        Size(
            (screenWidthPx.coerceIn(720, 3000) * 1.5f).roundToInt().coerceAtMost(2560),
            (screenHeightPx.coerceIn(1280, 5000) * 1.5f).roundToInt().coerceAtMost(2560)
        )
    }

    val swipeDownToClose by settingsDataStore.swipeDownToCloseFlow.collectAsState(initial = true)
    val swipeUpToDetails by settingsDataStore.swipeUpToDetailsFlow.collectAsState(initial = true)
    val doubleTapToZoom by settingsDataStore.doubleTapToZoomFlow.collectAsState(initial = true)
    val doubleTapZoomLevel by settingsDataStore.doubleTapZoomLevelFlow.collectAsState(initial = "2x")
    val latestDoubleTapToZoom by rememberUpdatedState(doubleTapToZoom)
    val latestDoubleTapZoomLevel by rememberUpdatedState(doubleTapZoomLevel)

    val autoPlayVideos by settingsDataStore.autoPlayVideosFlow.collectAsState(initial = true)
    val resumePlayback by settingsDataStore.resumePlaybackFlow.collectAsState(initial = true)
    val loopVideos by settingsDataStore.loopVideosFlow.collectAsState(initial = false)
    val keepScreenOn by settingsDataStore.keepScreenOnFlow.collectAsState(initial = true)
    val muteByDefault by settingsDataStore.muteByDefaultFlow.collectAsState(initial = true)

    val isTrashMode = overlayState.mediaType == "trash"
    val isSecureMode = overlayState.mediaType == "secure"
    val isExternalMode = overlayState.mediaType == "external"
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val barColor = if (isDarkTheme) Color.Black else Color.White

    val activeIndex = remember(
        state.currentIndex,
        effectiveMediaItems,
        overlayState.selectedItemId,
        state.hasResolvedInitialIndex,
        state.currentlyViewedId
    ) {
        if (!state.hasResolvedInitialIndex && effectiveMediaItems.isNotEmpty() && overlayState.selectedItemId != null) {
            val idx = effectiveMediaItems.indexOfFirst { it.id == overlayState.selectedItemId }
            if (idx >= 0) idx else state.currentIndex
        } else if (state.hasResolvedInitialIndex && state.currentlyViewedId != null) {
            val idx = effectiveMediaItems.indexOfFirst { it.id == state.currentlyViewedId }
            if (idx >= 0) idx else state.currentIndex
        } else {
            state.currentIndex
        }
    }
    val currentItem = effectiveMediaItems.getOrNull(activeIndex)

    val overlayAudioAttributes = remember {
        androidx.media3.common.AudioAttributes.Builder()
            .setUsage(androidx.media3.common.C.USAGE_MEDIA)
            .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
    }
    val secureRepository = remember(context) {
        com.prantiux.pixelgallery.data.SecureMediaRepository(context)
    }

    val isDetailsOpen by remember { derivedStateOf { state.detailsPanelProgress.value > 0.5f } }
    val isSheetOpen by remember { derivedStateOf { state.detailsPanelProgress.value > 0.01f } }
    val isNotSwipingDown by remember { derivedStateOf { state.verticalOffset.value <= 0f } }
    val closeProgress by remember {
        derivedStateOf {
            if (state.gestureMode == GestureMode.VERTICAL_DOWN) {
                (abs(state.verticalOffset.value) / OverlayConstants.VERTICAL_CLOSE_THRESHOLD_PX).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }
    val controlsVisible = state.showControls &&
        state.showBars &&
        state.gestureMode != GestureMode.VERTICAL_UP &&
        !isDetailsOpen &&
        closeProgress == 0f
    // Drive open/close bar alpha directly from the outer overlay transition (no post-flight delay).
    val transitionBarProgress by (animatedVisibilityScope?.transition?.animateFloat(
        transitionSpec = {
            when {
                EnterExitState.PreEnter isTransitioningTo EnterExitState.Visible ->
                    tween(durationMillis = 280, easing = FastOutSlowInEasing)
                EnterExitState.Visible isTransitioningTo EnterExitState.PostExit ->
                    tween(durationMillis = 220, easing = FastOutLinearInEasing)
                else -> tween(durationMillis = 220, easing = FastOutSlowInEasing)
            }
        },
        label = "overlayBarsTransitionProgress"
    ) { enterExitState ->
        when (enterExitState) {
            EnterExitState.Visible -> 1f
            EnterExitState.PreEnter, EnterExitState.PostExit -> 0f
        }
    } ?: animateFloatAsState(
        targetValue = if (overlayState.isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "overlayBarsFallbackProgress"
    ))

    val morphProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    val baseMorph = remember { Morph(MaterialShapes.Square, MaterialShapes.Arrow) }
    val leftMorphShape = remember {
        MorphPolygonShape(baseMorph, { morphProgress.value }, rotationDegrees = -90f)
    }
    val rightMorphShape = remember {
        MorphPolygonShape(baseMorph, { morphProgress.value }, rotationDegrees = 90f)
    }

    OverlayExoPlayerEffects(
        state = state,
        context = context,
        view = view,
        mediaItems = effectiveMediaItems,
        keepScreenOn = keepScreenOn,
        autoPlayVideos = autoPlayVideos,
        resumePlayback = resumePlayback,
        loopVideos = loopVideos,
        muteByDefault = muteByDefault,
        videoPositionDataStore = videoPositionDataStore,
        overlayAudioAttributes = overlayAudioAttributes,
        secureRepository = secureRepository
    )

    OverlaySessionSetupEffects(
        state = state,
        viewModel = viewModel,
        overlayState = overlayState,
        mediaItems = effectiveMediaItems,
        currentItem = currentItem,
        activeIndex = activeIndex,
        isHeroLaunch = isHeroLaunch,
        initialLaunchVideoId = initialLaunchVideoId,
        isSecureMode = isSecureMode,
        isDarkTheme = isDarkTheme,
        isDetailsOpen = isDetailsOpen,
        controlsVisible = controlsVisible,
        targetDecodeSize = targetDecodeSize,
        morphProgress = morphProgress,
        context = context,
        view = view,
        sharedTransitionScope = sharedTransitionScope
    )

    OverlayBackHandlers(
        state = state,
        overlayState = overlayState,
        isSheetOpen = isSheetOpen,
        activeItemIsVideo = effectiveMediaItems.getOrNull(activeIndex)?.isVideo == true,
        scope = scope,
        onDismiss = onDismiss
    )

    val animatedOpeningProgress by animateFloatAsState(
        targetValue = state.openingProgress,
        animationSpec = tween(
            durationMillis = 220,
            delayMillis = 0,
            easing = FastOutSlowInEasing
        ),
        label = "openingProgress"
    )
    val isCurrentItemVideo = effectiveMediaItems.getOrNull(state.currentIndex)?.isVideo == true
    val scrimColor by animateColorAsState(
        targetValue = when {
            isDarkTheme || isCurrentItemVideo -> Color.Black
            state.showBars -> Color.White
            else -> Color.Black
        },
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "scrimColor"
    )

    val latestTopBarBounds by rememberUpdatedState(state.topBarBounds)
    val latestBottomBarBounds by rememberUpdatedState(state.bottomBarBounds)
    val latestVideoControlsBounds by rememberUpdatedState(state.videoControlsBounds)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val inBlockedZone =
                            (latestTopBarBounds?.contains(tapOffset) == true) ||
                                (latestBottomBarBounds?.contains(tapOffset) == true) ||
                                (latestVideoControlsBounds?.contains(tapOffset) == true)

                        if (!inBlockedZone && !isDetailsOpen) {
                            state.showBars = !state.showBars
                            if (state.showBars) {
                                state.lastInteractionTime = System.currentTimeMillis()
                            }
                            state.showControls = state.showBars
                        }
                    }
                )
            }
    ) {
        val pagerState = androidx.compose.foundation.pager.rememberPagerState(
            initialPage = activeIndex,
            pageCount = { effectiveMediaItems.size }
        )

        OverlayPagerSyncEffects(
            state = state,
            pagerState = pagerState,
            viewModel = viewModel,
            overlayState = overlayState,
            mediaItems = effectiveMediaItems,
            targetDecodeSize = targetDecodeSize,
            context = context
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val isPhotosGridHero = com.prantiux.pixelgallery.ui.utils.isGridHeroOverlay(overlayState)
                    val alpha = when {
                        state.isDismissing && !isPhotosGridHero -> 0f
                        state.predictiveBackProgress > 0f -> 1f - state.predictiveBackProgress
                        state.gestureMode == GestureMode.VERTICAL_DOWN ->
                            1f - (abs(state.verticalOffset.value) / OverlayConstants.VERTICAL_CLOSE_THRESHOLD_PX).coerceIn(0f, 1f)
                        else -> animatedOpeningProgress
                    }.coerceIn(0f, 1f)
                    drawRect(scrimColor.copy(alpha = alpha))
                }
        )

        OverlayMediaPager(
            state = state,
            pagerState = pagerState,
            overlayState = overlayState,
            mediaItems = effectiveMediaItems,
            isDetailsOpen = isDetailsOpen,
            swipeDownToClose = swipeDownToClose,
            swipeUpToDetails = swipeUpToDetails,
            latestDoubleTapToZoom = latestDoubleTapToZoom,
            latestDoubleTapZoomLevel = latestDoubleTapZoomLevel,
            muteByDefault = muteByDefault,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            targetDecodeSize = targetDecodeSize,
            initialLaunchVideoId = initialLaunchVideoId,
            leftMorphShape = leftMorphShape,
            rightMorphShape = rightMorphShape,
            overlayAudioAttributes = overlayAudioAttributes,
            context = context,
            haptic = haptic,
            scope = scope,
            onDismiss = onDismiss,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope
        )

        OverlayChromeLayer(
            state = state,
            viewModel = viewModel,
            overlayState = overlayState,
            mediaItems = effectiveMediaItems,
            currentItem = currentItem,
            barColor = barColor,
            isTrashMode = isTrashMode,
            isSecureMode = isSecureMode,
            isExternalMode = isExternalMode,
            isDetailsOpen = isDetailsOpen,
            controlsVisible = controlsVisible,
            closeProgress = closeProgress,
            transitionBarProgress = transitionBarProgress,
            isHeroLaunch = isHeroLaunch,
            isShareSheetVisible = isShareSheetVisible,
            sharedTransitionScope = sharedTransitionScope,
            screenHeight = screenHeight,
            context = context,
            view = view,
            scope = scope,
            onDismiss = onDismiss
        )
    }

    OverlayExtraDialogs(
        viewModel = viewModel,
        context = context,
        view = view,
        mediaItems = effectiveMediaItems,
        currentIndex = state.currentIndex,
        isTrashMode = isTrashMode,
        showVideoExternalEditors = state.showVideoExternalEditors,
        showDeleteDialog = state.showDeleteDialog,
        onDismissVideoExternalEditors = { state.showVideoExternalEditors = false },
        onDismissDeleteDialog = { state.showDeleteDialog = false },
        onDismissOverlay = onDismiss
    )
}

@Composable
private fun OverlaySessionSetupEffects(
    state: OverlaySessionState,
    viewModel: MediaViewModel,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    currentItem: MediaItem?,
    activeIndex: Int,
    isHeroLaunch: Boolean,
    initialLaunchVideoId: Long?,
    isSecureMode: Boolean,
    isDarkTheme: Boolean,
    isDetailsOpen: Boolean,
    controlsVisible: Boolean,
    targetDecodeSize: Size,
    morphProgress: Animatable<Float, AnimationVector1D>,
    context: Context,
    view: android.view.View,
    sharedTransitionScope: SharedTransitionScope?
) {
    DisposableEffect(isSecureMode) {
        val activity = context as? Activity
        if (isSecureMode) {
            com.prantiux.pixelgallery.data.AppLockCoordinator.enterSecureScreen(activity)
        }
        onDispose {
            if (isSecureMode) {
                com.prantiux.pixelgallery.data.AppLockCoordinator.exitSecureScreen(activity)
            }
        }
    }

    LaunchedEffect(state.currentIndex, state.hasResolvedInitialIndex) {
        if (state.hasResolvedInitialIndex && state.currentIndex >= 0 && state.currentIndex < mediaItems.size) {
            state.currentlyViewedId = mediaItems[state.currentIndex].id
        }
    }

    LaunchedEffect(state.showNotificationPill, state.notificationEventId) {
        if (state.showNotificationPill) {
            kotlinx.coroutines.delay(if (state.notificationActionLabel != null) 3200 else 2000)
            state.showNotificationPill = false
        }
    }

    val operationFeedback by viewModel.operationFeedback.collectAsState()
    LaunchedEffect(operationFeedback?.eventId) {
        val fb = operationFeedback ?: return@LaunchedEffect
        val message = if (fb.subtitle.isNotBlank()) "${fb.title} • ${fb.subtitle}" else fb.title
        val undo = fb.undoPayload
        if (undo != null && !fb.isError) {
            state.showPillNotificationWithAction(
                message,
                FontIcons.CheckCircle,
                true,
                "Undo",
                { viewModel.undoOperationFeedback(context, undo) }
            )
        } else {
            state.showPillNotification(
                message,
                if (fb.isError) FontIcons.Close else FontIcons.CheckCircle,
                !fb.isError
            )
        }
        viewModel.dismissOperationFeedback()
    }

    LaunchedEffect(mediaItems, state.pendingExportedFrameUri) {
        val targetUri = state.pendingExportedFrameUri ?: return@LaunchedEffect
        val idx = mediaItems.indexOfFirst { it.uri == targetUri }
        if (idx >= 0) {
            state.currentIndex = idx
            state.currentlyViewedId = mediaItems[idx].id
            state.pendingExportedFrameUri = null
        } else {
            kotlinx.coroutines.delay(1200)
            if (state.pendingExportedFrameUri == targetUri) {
                state.pendingExportedFrameUri = null
                viewModel.openExternalMedia(context, targetUri, "image/jpeg")
            }
        }
    }

    val lastSavedUri by com.prantiux.pixelgallery.model.MediaEventBus.lastSavedUri.collectAsState()
    val editCompletion by com.prantiux.pixelgallery.model.MediaEventBus.editCompletion.collectAsState()
    LaunchedEffect(mediaItems, lastSavedUri, editCompletion, state.pendingEditTargetId) {
        val targetId = state.pendingEditTargetId ?: editCompletion?.id
        val targetUri = editCompletion?.uri ?: lastSavedUri
        val isSaveCopy = editCompletion?.action == "save_copy" ||
            (lastSavedUri != null && editCompletion == null) ||
            state.pendingEditTargetId != null

        if (isSaveCopy && mediaItems.isNotEmpty() && (targetId != null || targetUri != null)) {
            val newIdx = mediaItems.indexOfFirst {
                (targetId != null && it.id == targetId) || (targetUri != null && it.uri == targetUri)
            }
            if (newIdx >= 0) {
                state.currentIndex = newIdx
                state.currentlyViewedId = mediaItems[newIdx].id
                state.pendingEditTargetId = null
                com.prantiux.pixelgallery.model.MediaEventBus.lastSavedUri.value = null
                com.prantiux.pixelgallery.model.MediaEventBus.editCompletion.value = null
                if (!state.showNotificationPill) {
                    state.showPillNotification("Image saved as copy", FontIcons.Check, false)
                }
            }
        } else if (state.hasResolvedInitialIndex && state.currentlyViewedId != null) {
            val newIdx = mediaItems.indexOfFirst { it.id == state.currentlyViewedId }
            if (newIdx >= 0 && newIdx != state.currentIndex) {
                state.currentIndex = newIdx
            }
            if (editCompletion?.action == "replace") {
                com.prantiux.pixelgallery.model.MediaEventBus.editCompletion.value = null
                if (!state.showNotificationPill) {
                    state.showPillNotification("Image replaced successfully", FontIcons.Check, false)
                }
            }
        }
    }

    LaunchedEffect(state.currentIndex) {
        state.showDeleteConfirmation = false
        state.isRestoreConfirmation = false
    }

    LaunchedEffect(overlayState.isVisible, state.hasResolvedInitialIndex, state.awaitingFullListResolution, mediaItems.size) {
        if (overlayState.isVisible &&
            state.hasResolvedInitialIndex &&
            !state.awaitingFullListResolution &&
            !state.isDeleting &&
            mediaItems.isEmpty()
        ) {
            viewModel.hideMediaOverlay(suppressHeroClose = true)
        }
    }

    LaunchedEffect(overlayState.isVisible, overlayState.launchId, sharedTransitionScope) {
        if (!overlayState.isVisible) {
            state.exoPlayer?.pause()
        } else if (!state.isOpeningTransitionSettled || (initialLaunchVideoId != null && !state.isVideoOpeningSettled)) {
            if (sharedTransitionScope != null) {
                val becameActive = withTimeoutOrNull(350L) {
                    snapshotFlow { sharedTransitionScope.isTransitionActive }.first { it }
                    true
                } ?: false
                if (becameActive) {
                    snapshotFlow { !sharedTransitionScope.isTransitionActive }.first { it }
                }
            }
            state.isOpeningTransitionSettled = true
            state.isVideoOpeningSettled = true
        }
    }

    val windowInsetsController = remember(view) {
        WindowInsetsControllerCompat((view.context as Activity).window, view)
    }

    LaunchedEffect(view, state.isDismissing, state.showBars, isDetailsOpen, isDarkTheme) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        if (state.isDismissing || state.showBars || isDetailsOpen) {
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.isAppearanceLightStatusBars = !isDarkTheme
            windowInsetsController.isAppearanceLightNavigationBars = !isDarkTheme
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        } else {
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    DisposableEffect(Unit) {
        com.prantiux.pixelgallery.ui.utils.GridVideoPlaybackCoordinator.setOverlayActive(true)
        onDispose {
            com.prantiux.pixelgallery.ui.utils.GridVideoPlaybackCoordinator.setOverlayActive(false)
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(mediaItems) {
        mediaItems.forEach { item ->
            state.favoriteStates.getOrPut(item.id) { item.isFavorite }
        }
    }

    LaunchedEffect(overlayState.isVisible, overlayState.launchId, overlayState.mediaType) {
        if (overlayState.isVisible) {
            state.hasResolvedInitialIndex = false
            state.isDismissing = false
            state.showBars = true
            state.showControls = true
            state.imageZIndex.snapTo(1f)
            state.openingProgress = 0f
            state.scale = OverlayConstants.MIN_ZOOM_SCALE
            state.offsetX = 0f
            state.offsetY = 0f
            state.isZoomed = false
            state.resetZoomTrigger++
            state.gestureMode = GestureMode.NONE
            state.horizontalOffset.snapTo(0f)
            state.verticalOffset.snapTo(0f)
            state.predictiveBackAnim.snapTo(0f)
            state.detailsPanelProgress.snapTo(0f)

            val imageLoader = coil.Coil.imageLoader(context)
            mediaItems.getOrNull(state.currentIndex)?.takeIf { !it.isVideo }?.let { media ->
                imageLoader.enqueue(buildOverlayImageRequest(context, media, targetDecodeSize))
            }
            mediaItems.getOrNull(state.currentIndex - 1)?.takeIf { !it.isVideo }?.let { prev ->
                imageLoader.enqueue(buildOverlayImageRequest(context, prev, targetDecodeSize))
            }
            mediaItems.getOrNull(state.currentIndex + 1)?.takeIf { !it.isVideo }?.let { next ->
                imageLoader.enqueue(buildOverlayImageRequest(context, next, targetDecodeSize))
            }
            if (!isSecureMode) {
                listOf(state.currentIndex, state.currentIndex - 1, state.currentIndex + 1)
                    .mapNotNull { idx -> mediaItems.getOrNull(idx) }
                    .forEach { target ->
                        launch {
                            val caps = com.prantiux.pixelgallery.media.MediaCapabilitiesDetector
                                .inspectMediaCapabilities(context, target)
                            state.storeCapabilities(target, caps)
                        }
                    }
            }

            state.openingProgress = 1f
            state.imageZIndex.snapTo(0f)
        }
    }

    LaunchedEffect(mediaItems, overlayState.selectedItemId, state.hasResolvedInitialIndex, overlayState.isVisible, state.awaitingFullListResolution) {
        if (overlayState.isVisible && !state.hasResolvedInitialIndex && !state.awaitingFullListResolution && mediaItems.isNotEmpty()) {
            val targetId = overlayState.selectedItemId
            if (targetId != null) {
                val idx = mediaItems.indexOfFirst { it.id == targetId }
                state.currentIndex = if (idx >= 0) idx else overlayState.selectedIndex
            } else {
                state.currentIndex = overlayState.selectedIndex
            }
            state.hasResolvedInitialIndex = true
        }
    }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val previousColorMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            window.colorMode
        } else 0
        if (window != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                window.colorMode = ActivityInfo.COLOR_MODE_HDR
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window.colorMode = ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
            }
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
                window.colorMode = previousColorMode
            }
            com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.clearMotionPreviewCache(context)
        }
    }

    LaunchedEffect(currentItem?.id, isSecureMode) {
        state.isMotionPlaying = false
        val item = currentItem ?: return@LaunchedEffect
        if (isSecureMode) return@LaunchedEffect
        val existing = state.resolveCapabilities(item, isSecureMode = false)
        if (existing == null || (existing.hasMotionPhoto && existing.motionVideoFile == null)) {
            val caps = com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.inspectMediaCapabilities(context, item)
            state.storeCapabilities(item, caps)
        }
    }

    LaunchedEffect(state.isZoomed) {
        if (state.isZoomed) {
            state.showBars = false
            state.showControls = false
        }
    }

    LaunchedEffect(state.isHoldingFor2x) {
        if (state.isHoldingFor2x) {
            state.showBars = false
            state.showControls = false
        }
    }

    LaunchedEffect(state.seekIndicatorState) {
        if (state.seekIndicatorState != null) {
            morphProgress.snapTo(0f)
            kotlinx.coroutines.delay(200)
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(state.showBars, state.showControls, isDetailsOpen, state.isDismissing) {
        if (!state.showBars || !state.showControls || isDetailsOpen || state.isDismissing) {
            state.topBarBounds = null
            state.bottomBarBounds = null
        }
    }

    LaunchedEffect(controlsVisible, currentItem?.isVideo) {
        if (!controlsVisible || currentItem?.isVideo != true) {
            state.videoControlsBounds = null
        }
    }
}

@Composable
private fun OverlayPagerSyncEffects(
    state: OverlaySessionState,
    pagerState: androidx.compose.foundation.pager.PagerState,
    viewModel: MediaViewModel,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    targetDecodeSize: Size,
    context: Context
) {
    LaunchedEffect(pagerState, mediaItems.size) {
        state.onAnimateToNextPage = {
            if (mediaItems.size > 1) {
                val nextIndex = if (pagerState.currentPage < mediaItems.size - 1) {
                    pagerState.currentPage + 1
                } else {
                    pagerState.currentPage - 1
                }
                pagerState.animateScrollToPage(nextIndex)
            }
        }
    }

    LaunchedEffect(state.currentIndex, mediaItems.size) {
        if (state.currentIndex in 0 until mediaItems.size && pagerState.currentPage != state.currentIndex) {
            pagerState.scrollToPage(state.currentIndex)
        }
    }

    LaunchedEffect(pagerState.currentPage, mediaItems.size, state.hasResolvedInitialIndex, state.awaitingFullListResolution) {
        state.currentIndex = pagerState.currentPage
        val viewedItem = mediaItems.getOrNull(pagerState.currentPage)
        state.currentlyViewedId = viewedItem?.id
        if (overlayState.isVisible &&
            state.hasResolvedInitialIndex &&
            !state.awaitingFullListResolution &&
            viewedItem != null &&
            (viewedItem.id != overlayState.selectedItemId || pagerState.currentPage != overlayState.selectedIndex)
        ) {
            viewModel.updateOverlaySelectedIndex(pagerState.currentPage, viewedItem.id, viewedItem)
        }
    }

    LaunchedEffect(pagerState.currentPage, pagerState.targetPage, state.hasResolvedInitialIndex, overlayState.isVisible) {
        if (overlayState.isVisible && state.hasResolvedInitialIndex) {
            val imageLoader = coil.Coil.imageLoader(context)
            val anchor = pagerState.targetPage
            val neighborIndices = listOf(anchor - 2, anchor - 1, anchor, anchor + 1, anchor + 2).distinct()
            neighborIndices.forEach { idx ->
                val neighbor = mediaItems.getOrNull(idx) ?: return@forEach
                if (!neighbor.isVideo && (idx == anchor - 1 || idx == anchor + 1)) {
                    imageLoader.enqueue(buildOverlayImageRequest(context, neighbor, targetDecodeSize))
                }
                if (overlayState.mediaType != "secure") {
                    val existing = state.resolveCapabilities(neighbor, isSecureMode = false)
                    if (existing == null || (existing.hasMotionPhoto && existing.motionVideoFile == null)) {
                        launch {
                            val caps = com.prantiux.pixelgallery.media.MediaCapabilitiesDetector
                                .inspectMediaCapabilities(context, neighbor)
                            state.storeCapabilities(neighbor, caps)
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
private fun BoxScope.OverlayChromeLayer(
    state: OverlaySessionState,
    viewModel: MediaViewModel,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    currentItem: MediaItem?,
    barColor: Color,
    isTrashMode: Boolean,
    isSecureMode: Boolean,
    isExternalMode: Boolean,
    isDetailsOpen: Boolean,
    controlsVisible: Boolean,
    closeProgress: Float,
    transitionBarProgress: Float,
    isHeroLaunch: Boolean,
    isShareSheetVisible: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    screenHeight: Float,
    context: Context,
    view: android.view.View,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit
) {
    val editLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val action = data?.getStringExtra("edit_action")
            val savedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra("saved_uri", Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra("saved_uri")
            }
            val savedId = data?.getLongExtra("saved_id", -1L) ?: -1L
            if (action == "save_copy") {
                if (savedId != -1L) {
                    state.pendingEditTargetId = savedId
                } else if (savedUri != null) {
                    com.prantiux.pixelgallery.model.MediaEventBus.lastSavedUri.value = savedUri
                }
                state.showPillNotification("Image saved as copy", FontIcons.Check, false)
            } else if (action == "replace") {
                if (savedId != -1L) {
                    state.currentlyViewedId = savedId
                }
                state.showPillNotification("Image replaced successfully", FontIcons.Check, false)
            }
        }
    }

    val latestIsCurrentItemVideo by rememberUpdatedState(currentItem?.isVideo == true)
    val latestVideoControlsBounds by rememberUpdatedState(state.videoControlsBounds)

    val shareItem: () -> Unit = {
        mediaItems.getOrNull(state.currentIndex)?.let { item ->
            if (!isSecureMode && overlayState.mediaType != "secure" && item.uri.scheme != "secure") {
                viewModel.updateOverlaySelectedIndex(state.currentIndex, item.id, item)
                viewModel.openShareForItems(
                    items = listOf(item),
                    fromOverlay = true,
                    heroItemId = item.id
                )
            }
        }
    }

    val confirmRestoreItem: () -> Unit = {
        mediaItems.getOrNull(state.currentIndex)?.let { item ->
            scope.launch {
                state.showDeleteConfirmation = false
                state.isRestoreConfirmation = false
                kotlinx.coroutines.delay(350)

                val preActionSnapshot = mediaItems.toList()
                val hadSingleItem = preActionSnapshot.size <= 1
                state.frozenMediaItems.clear()
                state.frozenMediaItems.addAll(preActionSnapshot)
                state.isDeleting = true

                viewModel.restoreFromTrash(context, item, skipConfirmation = true) { success ->
                    try {
                        scope.launch {
                            if (success) {
                                state.deletingItemId = item.id
                                kotlinx.coroutines.delay(300)
                                if (!hadSingleItem) {
                                    state.onAnimateToNextPage?.invoke()
                                    kotlinx.coroutines.delay(100)
                                    state.isDeleting = false
                                    state.deletingItemId = null
                                } else {
                                    // Keep deleted page hidden and hero suppressed so closing does not fly to a missing tile.
                                    viewModel.hideMediaOverlay(suppressHeroClose = true)
                                    onDismiss()
                                }
                            } else {
                                state.isDeleting = false
                                state.deletingItemId = null
                            }
                            viewModel.exitTrashSelectionMode()
                        }
                    } catch (e: Throwable) {
                        android.util.Log.e("MediaOverlay", "Error in onComplete", e)
                    }
                }
            }
        }
    }

    val confirmDeleteItem: () -> Unit = {
        mediaItems.getOrNull(state.currentIndex)?.let { item ->
            scope.launch {
                state.showDeleteConfirmation = false
                val wasRestore = state.isRestoreConfirmation
                state.isRestoreConfirmation = false
                kotlinx.coroutines.delay(250)

                val preActionSnapshot = mediaItems.toList()
                val hadSingleItem = preActionSnapshot.size <= 1
                state.frozenMediaItems.clear()
                state.frozenMediaItems.addAll(preActionSnapshot)
                state.isDeleting = true

                val onComplete: (Boolean) -> Unit = { success ->
                    try {
                        scope.launch {
                            if (success) {
                                state.deletingItemId = item.id
                                kotlinx.coroutines.delay(300)
                                if (!hadSingleItem) {
                                    state.onAnimateToNextPage?.invoke()
                                    kotlinx.coroutines.delay(100)
                                    state.isDeleting = false
                                    state.deletingItemId = null
                                } else {
                                    // Keep deleted page hidden and hero suppressed so closing does not fly to a missing tile.
                                    viewModel.hideMediaOverlay(suppressHeroClose = true)
                                    onDismiss()
                                }
                            } else {
                                state.isDeleting = false
                                state.deletingItemId = null
                            }
                        }
                    } catch (e: Throwable) {
                        android.util.Log.e("MediaOverlay", "Error in onComplete", e)
                    }
                }

                when {
                    isSecureMode -> viewModel.deleteSingleSecureItem(context, item, onComplete = onComplete)
                    isTrashMode && wasRestore -> viewModel.restoreFromTrash(context, item, skipConfirmation = true, onComplete = onComplete)
                    isTrashMode -> viewModel.permanentlyDelete(context, item, skipConfirmation = true, onComplete = onComplete)
                    else -> viewModel.deleteSingleMediaItem(context, item, skipConfirmation = true, onComplete = onComplete)
                }
            }
        }
    }

    val editItem: () -> Unit = {
        val targetItem = mediaItems.getOrNull(state.currentIndex)
        if (targetItem != null && !isSecureMode && targetItem.uri.scheme != "secure") {
            if (!targetItem.isVideo) {
                val intent = Intent(context, com.prantiux.pixelgallery.ui.screens.edit.editor.EditActivity::class.java).apply {
                    data = targetItem.uri
                }
                val options = androidx.core.app.ActivityOptionsCompat.makeCustomAnimation(
                    context,
                    com.prantiux.pixelgallery.R.anim.editor_enter,
                    com.prantiux.pixelgallery.R.anim.gallery_exit
                )
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                editLauncher.launch(intent, options)
            } else {
                state.showVideoExternalEditors = true
            }
        }
    }

    val setAsWallpaper: () -> Unit = {
        mediaItems.getOrNull(state.currentIndex)?.let { item ->
            if (item.isVideo) {
                state.showPillNotification("Cannot set video as wallpaper", FontIcons.Close, false)
            } else {
                viewModel.openWallpaperSetter(
                    context = context,
                    uri = item.uri,
                    mimeType = item.mimeType
                )
            }
        }
    }

    val toggleFavorite: () -> Unit = {
        mediaItems.getOrNull(state.currentIndex)?.let { item ->
            view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
            val currentState = state.favoriteStates[item.id] ?: item.isFavorite
            val newState = !currentState
            state.favoriteStates[item.id] = newState
            viewModel.toggleFavorite(item.id, newState)
            state.showPillNotification(
                if (newState) "Added to favourites" else "Removed from favourites",
                if (newState) FontIcons.Favorite else FontIcons.FavoriteBorder,
                newState
            )
        }
    }

    val detailsTopBarLayerVisible = isDetailsOpen && !state.isAnyVideoFullscreen
    if (detailsTopBarLayerVisible) {
        val topInset = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topInset + 20.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to barColor,
                            0.45f to barColor,
                            0.65f to barColor.copy(alpha = 0.85f),
                            0.8f to barColor.copy(alpha = 0.5f),
                            0.92f to barColor.copy(alpha = 0.15f),
                            1.0f to Color.Transparent
                        )
                    )
                )
        )
    }

    val gestureBarFactor = (1f - maxOf(closeProgress, state.predictiveBackProgress)).coerceIn(0f, 1f)
    val barsUserVisible = state.showControls &&
        state.showBars &&
        !state.isAnyVideoFullscreen &&
        !isDetailsOpen &&
        state.gestureMode != GestureMode.VERTICAL_UP
    val userBarsAlpha by animateFloatAsState(
        targetValue = if (barsUserVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (barsUserVisible) 200 else 150,
            easing = if (barsUserVisible) FastOutSlowInEasing else FastOutLinearInEasing
        ),
        label = "userBarsAlpha"
    )
    val topBarAlpha = (transitionBarProgress * gestureBarFactor * userBarsAlpha).coerceIn(0f, 1f)
    val confirmationProgress by animateFloatAsState(
        targetValue = if (state.showDeleteConfirmation) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "confirmationProgress"
    )
    val bottomBarAlpha = (transitionBarProgress * gestureBarFactor * maxOf(userBarsAlpha, confirmationProgress)).coerceIn(0f, 1f)
    val videoControlsVisible = barsUserVisible &&
        !state.isVideoFullscreen &&
        !state.showDeleteConfirmation &&
        confirmationProgress <= 0.001f &&
        !state.menuExpanded
    val videoControlsToggleAlpha by animateFloatAsState(
        targetValue = if (videoControlsVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (videoControlsVisible) 200 else 140,
            easing = if (videoControlsVisible) FastOutSlowInEasing else FastOutLinearInEasing
        ),
        label = "videoControlsToggleAlpha"
    )
    val videoControlsAlpha = (transitionBarProgress * gestureBarFactor * videoControlsToggleAlpha).coerceIn(0f, 1f)

    val latestIsShareOpen by rememberUpdatedState(isShareSheetVisible)
    val latestIsDetailsOpen by rememberUpdatedState(isDetailsOpen)
    val latestMenuExpanded by rememberUpdatedState(state.menuExpanded)
    val barsSharedOverlayModifier = if (sharedTransitionScope != null) {
        val renderBarsInOverlay = remember(sharedTransitionScope, isHeroLaunch) {
            {
                isHeroLaunch &&
                    sharedTransitionScope.isTransitionActive &&
                    !latestIsShareOpen &&
                    !latestIsDetailsOpen &&
                    !latestMenuExpanded
            }
        }
        with(sharedTransitionScope) {
            Modifier.renderInSharedTransitionScopeOverlay(
                zIndexInOverlay = 5f,
                renderInOverlay = renderBarsInOverlay
            )
        }
    } else {
        Modifier
    }

    val isCurrentItemFavorited = currentItem?.let { state.favoriteStates[it.id] ?: it.isFavorite } ?: false
    val resolvedCapabilities = state.resolveCapabilities(currentItem, isSecureMode)
    OverlayTopBar(
        shouldCompose = topBarAlpha > 0.001f || barsUserVisible,
        barAlpha = topBarAlpha,
        barsInteractive = topBarAlpha > 0.05f && !state.isDismissing && barsUserVisible,
        barsOverlayModifier = barsSharedOverlayModifier,
        closeProgress = closeProgress,
        isZoomed = state.isZoomed,
        barColor = barColor,
        currentItem = currentItem,
        currentCapabilities = resolvedCapabilities,
        isMotionPlaying = state.isMotionPlaying,
        onToggleMotion = { state.isMotionPlaying = !state.isMotionPlaying },
        isTrashMode = isTrashMode,
        isSecureMode = isSecureMode,
        isExternalMode = isExternalMode,
        isFavorited = isCurrentItemFavorited,
        onToggleFavorite = toggleFavorite,
        onBackClick = {
            state.exoPlayer?.pause()
            state.isDismissing = true
            onDismiss()
        },
        onTopBarBoundsChanged = { state.topBarBounds = it }
    )

    val barTopCornerRadius by animateDpAsState(
        targetValue = if (state.showDeleteConfirmation) 28.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "barTopCornerRadius"
    )

    LaunchedEffect(state.showDeleteConfirmation) {
        if (state.showDeleteConfirmation) state.menuExpanded = false
    }
    LaunchedEffect(state.showControls) {
        if (!state.showControls) state.menuExpanded = false
    }
    LaunchedEffect(state.currentIndex) {
        state.menuExpanded = false
    }

    OverlayMoreAndBottomBar(
        viewModel = viewModel,
        context = context,
        view = view,
        scope = scope,
        barColor = barColor,
        currentItem = currentItem,
        currentIndex = state.currentIndex,
        mediaItems = mediaItems,
        isTrashMode = isTrashMode,
        isSecureMode = isSecureMode,
        isExternalMode = isExternalMode,
        isZoomed = state.isZoomed,
        isDetailsOpen = isDetailsOpen,
        isDismissing = state.isDismissing,
        bottomBarAlpha = bottomBarAlpha,
        barsUserVisible = barsUserVisible,
        barsOverlayModifier = barsSharedOverlayModifier,
        showControls = state.showControls,
        showBars = state.showBars,
        closeProgress = closeProgress,
        menuExpanded = state.menuExpanded,
        showDeleteConfirmation = state.showDeleteConfirmation,
        isRestoreConfirmation = state.isRestoreConfirmation,
        confirmationProgress = confirmationProgress,
        barTopCornerRadius = barTopCornerRadius,
        latestIsCurrentItemVideo = latestIsCurrentItemVideo,
        latestVideoControlsBounds = latestVideoControlsBounds,
        detailsPanelProgress = state.detailsPanelProgress,
        frozenMediaItems = state.frozenMediaItems,
        onMenuExpandedChange = { state.menuExpanded = it },
        onShowControlsChange = { state.showControls = it },
        onShowDeleteConfirmationChange = { state.showDeleteConfirmation = it },
        onIsRestoreConfirmationChange = { state.isRestoreConfirmation = it },
        onIsDeletingChange = { state.isDeleting = it },
        onDeletingItemIdChange = { state.deletingItemId = it },
        onAnimateToNextPage = state.onAnimateToNextPage,
        onBottomBarBoundsChanged = { state.bottomBarBounds = it },
        onEditItem = editItem,
        onShareItem = shareItem,
        onSetAsWallpaper = setAsWallpaper,
        onConfirmDeleteItem = confirmDeleteItem,
        onConfirmRestoreItem = confirmRestoreItem,
        onDismiss = onDismiss
    )

    val statusBarTopPadding = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val pillTopPadding = if (controlsVisible && !state.isVideoFullscreen && state.topBarBounds != null) {
        with(LocalDensity.current) { state.topBarBounds!!.height.toDp() + 16.dp }
    } else {
        statusBarTopPadding + 16.dp
    }
    OverlayNotificationPill(
        visible = state.showNotificationPill,
        topPadding = pillTopPadding,
        notificationIcon = state.notificationIcon,
        notificationIconFilled = state.notificationIconFilled,
        notificationMessage = state.notificationMessage,
        notificationActionLabel = state.notificationActionLabel,
        notificationAction = state.notificationAction,
        onDismissPill = { state.showNotificationPill = false }
    )

    state.exoPlayer?.let { player ->
        if (currentItem?.isVideo == true && (videoControlsAlpha > 0.001f || videoControlsVisible)) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(86f)
                    .then(barsSharedOverlayModifier)
                    .graphicsLayer {
                        alpha = videoControlsAlpha
                        translationY = closeProgress * 100f
                    }
            ) {
                val bottomBarHeightDp = with(LocalDensity.current) {
                    state.bottomBarBounds?.height?.toDp() ?: 0.dp
                }
                key(currentItem.id) {
                    CustomVideoControls(
                        exoPlayer = player,
                        mediaItem = currentItem,
                        isPlaying = state.isPlaying,
                        canExportFrame = !isTrashMode && currentItem.uri.scheme != "secure",
                        bottomPadding = bottomBarHeightDp,
                        onPlayPauseClick = {
                            if (player.isPlaying) {
                                player.pause()
                                state.isPlaying = false
                            } else {
                                if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                                    player.prepare()
                                } else if (player.playbackState == Player.STATE_ENDED) {
                                    player.seekTo(0)
                                }
                                player.play()
                                state.isPlaying = true
                            }
                        },
                        onFullscreenChange = { isFullscreen ->
                            state.isVideoFullscreen = isFullscreen
                            state.isAnyVideoFullscreen = isFullscreen
                        },
                        onControlsBoundsChanged = { bounds ->
                            state.videoControlsBounds = bounds
                        },
                        onInteraction = {
                            state.lastInteractionTime = System.currentTimeMillis()
                        },
                        onFrameExportResult = { savedUri ->
                            if (savedUri != null) {
                                viewModel.refresh(context, showLoader = false, force = true)
                                state.showPillNotificationWithAction(
                                    "Frame saved to gallery",
                                    FontIcons.Check,
                                    false,
                                    "View"
                                ) {
                                    state.exoPlayer?.pause()
                                    state.isPlaying = false
                                    if (state.isVideoFullscreen) {
                                        state.isVideoFullscreen = false
                                        state.isAnyVideoFullscreen = false
                                    }
                                    val existingIdx = mediaItems.indexOfFirst { it.uri == savedUri }
                                    if (existingIdx >= 0) {
                                        state.currentIndex = existingIdx
                                        state.currentlyViewedId = mediaItems[existingIdx].id
                                    } else {
                                        state.pendingExportedFrameUri = savedUri
                                    }
                                }
                            } else {
                                state.showPillNotification(
                                    "Failed to export frame",
                                    FontIcons.Close,
                                    false
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    val hasSheetProgress by remember { derivedStateOf { state.detailsPanelProgress.value > 0f } }
    if (hasSheetProgress) {
        OverlayDetailsSheet(
            viewModel = viewModel,
            scope = scope,
            screenHeight = screenHeight,
            currentItem = currentItem,
            currentCapabilities = state.resolveCapabilities(currentItem, isSecureMode),
            isSecureMode = isSecureMode,
            isTrashMode = isTrashMode,
            detailsPanelProgress = state.detailsPanelProgress,
            verticalOffset = state.verticalOffset,
            onShowControlsChange = { state.showControls = it },
            onSetAsWallpaper = setAsWallpaper
        )
    }
}

@Composable
private fun BoxScope.OverlayTopBar(
    shouldCompose: Boolean,
    barAlpha: Float,
    barsInteractive: Boolean,
    barsOverlayModifier: Modifier,
    closeProgress: Float,
    isZoomed: Boolean,
    barColor: Color,
    currentItem: MediaItem?,
    currentCapabilities: com.prantiux.pixelgallery.media.PhotoCapabilities?,
    isMotionPlaying: Boolean,
    onToggleMotion: () -> Unit,
    isTrashMode: Boolean,
    isSecureMode: Boolean,
    isExternalMode: Boolean,
    isFavorited: Boolean,
    onToggleFavorite: () -> Unit,
    onBackClick: () -> Unit,
    onTopBarBoundsChanged: (Rect) -> Unit
) {
    if (!shouldCompose) return
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(85f)
            .fillMaxWidth()
            .then(barsOverlayModifier)
            .graphicsLayer {
                alpha = barAlpha
                translationY = -closeProgress * 100f
            }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (isZoomed) {
                            val extraHeight = 48.dp.toPx()
                            val totalHeight = size.height + extraHeight
                            val brush = Brush.verticalGradient(
                                colors = listOf(
                                    barColor,
                                    barColor.copy(alpha = barColor.alpha * 0.7f),
                                    barColor.copy(alpha = barColor.alpha * 0.3f),
                                    barColor.copy(alpha = barColor.alpha * 0.1f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = totalHeight
                            )
                            drawRect(
                                brush = brush,
                                size = androidx.compose.ui.geometry.Size(size.width, totalHeight)
                            )
                        } else {
                            drawRect(color = barColor)
                        }
                    }
                    .onGloballyPositioned { coordinates ->
                        onTopBarBoundsChanged(coordinates.boundsInRoot())
                    }
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick, enabled = barsInteractive) {
                        FontIcon(
                            unicode = FontIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val quickBadges = remember(currentItem?.id, currentItem?.size) {
                        currentItem?.let { com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.detectQuickBadges(it) }
                    }
                    val badgeTags = remember(currentItem?.id, currentCapabilities, quickBadges) {
                        buildList {
                            val isRaw = currentCapabilities?.isRaw ?: quickBadges?.isRaw ?: false
                            val isUltraHdr = currentCapabilities?.isUltraHdr == true
                            val is4k = currentCapabilities?.is4k ?: quickBadges?.is4k ?: false
                            val isBurst = currentCapabilities?.isBurst ?: quickBadges?.isBurst ?: false
                            if (isRaw) add("RAW")
                            if (isUltraHdr) add("Ultra HDR")
                            if (is4k) add("4K")
                            if (isBurst) add("Burst")
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = remember(currentItem?.dateAdded) {
                                currentItem?.let {
                                    java.text.SimpleDateFormat(
                                        "MMM d, yyyy • h:mm a",
                                        java.util.Locale.getDefault()
                                    ).format(java.util.Date(it.dateAdded * 1000))
                                } ?: ""
                            },
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (badgeTags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                badgeTags.forEach { tag ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val showMotionSlot = !isSecureMode &&
                        currentItem?.isVideo == false &&
                        (currentCapabilities?.hasMotionPhoto == true ||
                            currentCapabilities?.motionVideoFile != null ||
                            (currentCapabilities == null && quickBadges?.isLikelyMotion == true))
                    if (showMotionSlot) {
                        val motionReady = currentCapabilities?.motionVideoFile != null
                        val motionRotation by animateFloatAsState(
                            targetValue = if (isMotionPlaying) 360f else 0f,
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                            label = "motionIconRotation"
                        )
                        IconButton(
                            onClick = onToggleMotion,
                            enabled = barsInteractive && motionReady,
                            modifier = Modifier
                                .bounceScale(scaleDown = 0.85f)
                                .graphicsLayer { alpha = if (motionReady) 1f else 0.5f }
                        ) {
                            AnimatedContent(
                                targetState = isMotionPlaying,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(200)) togetherWith
                                        fadeOut(animationSpec = tween(160))
                                },
                                modifier = Modifier.graphicsLayer { rotationZ = motionRotation },
                                label = "motionIconSwitch"
                            ) { playing ->
                                FontIcon(
                                    unicode = if (playing) FontIcons.MotionPhotosPaused else FontIcons.MotionPhotosPlay,
                                    contentDescription = if (playing) "Pause motion photo" else "Play motion photo",
                                    tint = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (!isTrashMode && !isSecureMode && !isExternalMode) {
                        IconButton(
                            onClick = onToggleFavorite,
                            enabled = barsInteractive,
                            modifier = Modifier.bounceScale(scaleDown = 0.85f)
                        ) {
                            FontIcon(
                                unicode = if (isFavorited) FontIcons.Favorite else FontIcons.FavoriteBorder,
                                contentDescription = if (isFavorited) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                filled = isFavorited
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.OverlayMoreAndBottomBar(
    viewModel: MediaViewModel,
    context: Context,
    view: android.view.View,
    scope: kotlinx.coroutines.CoroutineScope,
    barColor: Color,
    currentItem: MediaItem?,
    currentIndex: Int,
    mediaItems: List<MediaItem>,
    isTrashMode: Boolean,
    isSecureMode: Boolean,
    isExternalMode: Boolean,
    isZoomed: Boolean,
    isDetailsOpen: Boolean,
    isDismissing: Boolean,
    bottomBarAlpha: Float,
    barsUserVisible: Boolean,
    barsOverlayModifier: Modifier,
    showControls: Boolean,
    showBars: Boolean,
    closeProgress: Float,
    menuExpanded: Boolean,
    showDeleteConfirmation: Boolean,
    isRestoreConfirmation: Boolean,
    confirmationProgress: Float,
    barTopCornerRadius: androidx.compose.ui.unit.Dp,
    latestIsCurrentItemVideo: Boolean,
    latestVideoControlsBounds: Rect?,
    detailsPanelProgress: Animatable<Float, AnimationVector1D>,
    frozenMediaItems: androidx.compose.runtime.snapshots.SnapshotStateList<MediaItem>,
    onMenuExpandedChange: (Boolean) -> Unit,
    onShowControlsChange: (Boolean) -> Unit,
    onShowDeleteConfirmationChange: (Boolean) -> Unit,
    onIsRestoreConfirmationChange: (Boolean) -> Unit,
    onIsDeletingChange: (Boolean) -> Unit,
    onDeletingItemIdChange: (Long?) -> Unit,
    onAnimateToNextPage: (suspend () -> Unit)?,
    onBottomBarBoundsChanged: (Rect) -> Unit,
    onEditItem: () -> Unit,
    onShareItem: () -> Unit,
    onSetAsWallpaper: () -> Unit,
    onConfirmDeleteItem: () -> Unit,
    onConfirmRestoreItem: () -> Unit,
    onDismiss: () -> Unit
) {
    val tileBadgeColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
    val tileBadgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer
    val wallpaperTitle = androidx.compose.ui.res.stringResource(com.prantiux.pixelgallery.R.string.set_as_wallpaper)

    val mediaOverlayMoreActions = remember(
        currentItem?.id, isSecureMode, isExternalMode, isTrashMode,
        tileBadgeColor, tileBadgeContentColor, wallpaperTitle
    ) {
        buildList {
            if (!isSecureMode && !isExternalMode && !isTrashMode) {
                add(
                    QuickActionTileItem(
                        id = "copy_to_album",
                        title = "Copy to album",
                        iconUnicode = FontIcons.Copy,
                        containerColor = tileBadgeColor,
                        contentColor = tileBadgeContentColor,
                        onClick = {
                            onMenuExpandedChange(false)
                            viewModel.showCopyToAlbumDialog(listOfNotNull(currentItem?.id))
                        }
                    )
                )
                add(
                    QuickActionTileItem(
                        id = "move_to_album",
                        title = "Move to album",
                        iconUnicode = FontIcons.Move,
                        containerColor = tileBadgeColor,
                        contentColor = tileBadgeContentColor,
                        onClick = {
                            onMenuExpandedChange(false)
                            viewModel.showMoveToAlbumDialog(listOfNotNull(currentItem?.id))
                        }
                    )
                )
            }
            if (currentItem?.isVideo == false && !isSecureMode && !isTrashMode) {
                add(
                    QuickActionTileItem(
                        id = "wallpaper",
                        title = wallpaperTitle,
                        iconUnicode = FontIcons.Wallpaper,
                        containerColor = tileBadgeColor,
                        contentColor = tileBadgeContentColor,
                        onClick = {
                            onMenuExpandedChange(false)
                            onSetAsWallpaper()
                        }
                    )
                )
            }
            add(
                QuickActionTileItem(
                    id = "details",
                    title = "Details",
                    iconUnicode = FontIcons.Info,
                    containerColor = tileBadgeColor,
                    contentColor = tileBadgeContentColor,
                    onClick = {
                        onMenuExpandedChange(false)
                        onShowControlsChange(false)
                        scope.launch {
                            detailsPanelProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f)
                            )
                        }
                    }
                )
            )
        }
    }

    val navBarInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val tilesContainerModifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = navBarInset + 60.dp + 12.dp)
        .fillMaxWidth()
        .padding(horizontal = 16.dp)

    ExpressiveQuickActionTiles(
        visible = menuExpanded && !showDeleteConfirmation && confirmationProgress <= 0.001f && showControls && showBars && !isDetailsOpen && !isDismissing,
        actions = mediaOverlayMoreActions,
        onDismiss = { onMenuExpandedChange(false) },
        modifier = Modifier.zIndex(95f),
        containerModifier = tilesContainerModifier,
        containerColor = barColor,
        view = view
    )

    if (confirmationProgress > 0.001f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f * confirmationProgress))
                .clickable(
                    enabled = showDeleteConfirmation,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                        onShowDeleteConfirmationChange(false)
                        onIsRestoreConfirmationChange(false)
                    }
                )
        )
    }

    val shouldComposeBottomBar = bottomBarAlpha > 0.001f || barsUserVisible || showDeleteConfirmation || confirmationProgress > 0.001f
    if (shouldComposeBottomBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(85f)
                .fillMaxWidth()
                .then(barsOverlayModifier)
                .graphicsLayer {
                    alpha = bottomBarAlpha
                    translationY = closeProgress * 100f
                }
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (latestIsCurrentItemVideo && !showDeleteConfirmation && confirmationProgress <= 0.001f) {
                            val vcHeight = (latestVideoControlsBounds?.height ?: 0f).coerceAtLeast(110.dp.toPx())
                            if (isZoomed) {
                                val totalHeight = size.height + vcHeight
                                if (totalHeight > 0f && size.width > 0f) {
                                    val brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.22f to barColor.copy(alpha = barColor.alpha * 0.14f),
                                            0.48f to barColor.copy(alpha = barColor.alpha * 0.42f),
                                            0.74f to barColor.copy(alpha = barColor.alpha * 0.78f),
                                            0.90f to barColor.copy(alpha = barColor.alpha * 0.94f),
                                            1.0f to barColor
                                        ),
                                        startY = -vcHeight,
                                        endY = size.height
                                    )
                                    drawRect(
                                        brush = brush,
                                        topLeft = Offset(0f, -vcHeight),
                                        size = androidx.compose.ui.geometry.Size(size.width, totalHeight)
                                    )
                                }
                            } else {
                                if (vcHeight > 0f && size.width > 0f) {
                                    val brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.24f to barColor.copy(alpha = barColor.alpha * 0.14f),
                                            0.52f to barColor.copy(alpha = barColor.alpha * 0.44f),
                                            0.80f to barColor.copy(alpha = barColor.alpha * 0.80f),
                                            1.0f to barColor
                                        ),
                                        startY = -vcHeight,
                                        endY = 0f
                                    )
                                    drawRect(
                                        brush = brush,
                                        topLeft = Offset(0f, -vcHeight),
                                        size = androidx.compose.ui.geometry.Size(size.width, vcHeight)
                                    )
                                }
                                drawRect(color = barColor)
                            }
                        } else {
                            if (isZoomed) {
                                val extraHeight = 48.dp.toPx()
                                val totalHeight = size.height + extraHeight
                                if (totalHeight > 0f && size.width > 0f) {
                                    val brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            barColor.copy(alpha = barColor.alpha * 0.1f),
                                            barColor.copy(alpha = barColor.alpha * 0.3f),
                                            barColor.copy(alpha = barColor.alpha * 0.7f),
                                            barColor
                                        ),
                                        startY = -extraHeight,
                                        endY = size.height
                                    )
                                    drawRect(
                                        brush = brush,
                                        topLeft = Offset(0f, -extraHeight),
                                        size = androidx.compose.ui.geometry.Size(size.width, totalHeight)
                                    )
                                }
                            } else {
                                if (barTopCornerRadius > 0.5.dp) {
                                    val radiusPx = barTopCornerRadius.toPx()
                                    val path = androidx.compose.ui.graphics.Path().apply {
                                        addRoundRect(
                                            androidx.compose.ui.geometry.RoundRect(
                                                rect = Rect(Offset.Zero, size),
                                                topLeft = androidx.compose.ui.geometry.CornerRadius(radiusPx),
                                                topRight = androidx.compose.ui.geometry.CornerRadius(radiusPx),
                                                bottomLeft = androidx.compose.ui.geometry.CornerRadius.Zero,
                                                bottomRight = androidx.compose.ui.geometry.CornerRadius.Zero
                                            )
                                        )
                                    }
                                    drawPath(path = path, color = barColor)
                                } else {
                                    drawRect(color = barColor)
                                }
                            }
                        }
                    }
                    .onGloballyPositioned { coordinates ->
                        onBottomBarBoundsChanged(coordinates.boundsInRoot())
                    }
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clipToBounds()
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val animatedHeight = (placeable.height * confirmationProgress.coerceIn(0f, 1f)).roundToInt()
                                layout(placeable.width, animatedHeight) {
                                    val yOffset = animatedHeight - placeable.height
                                    placeable.placeRelative(0, yOffset)
                                }
                            }
                    ) {
                        if (confirmationProgress > 0.0001f) {
                            val headerIcon = when {
                                isRestoreConfirmation -> FontIcons.Refresh
                                isTrashMode || isSecureMode -> FontIcons.DeleteForever
                                else -> FontIcons.Delete
                            }
                            val headerTitle = when {
                                isRestoreConfirmation -> "Restore item?"
                                isTrashMode || isSecureMode -> "Permanently delete item?"
                                else -> "Move to Recycle Bin?"
                            }
                            val headerSubtitle = when {
                                isRestoreConfirmation -> "This item will be restored to your gallery."
                                isTrashMode || isSecureMode -> "This item will be permanently removed."
                                else -> "This item will be moved to the Recycle Bin."
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .padding(top = 18.dp, bottom = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FontIcon(
                                    unicode = headerIcon,
                                    contentDescription = null,
                                    size = 32.sp,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(bottom = 10.dp)
                                        .graphicsLayer {
                                            scaleX = 0.75f + 0.25f * confirmationProgress
                                            scaleY = 0.75f + 0.25f * confirmationProgress
                                            alpha = confirmationProgress
                                            translationY = (1f - confirmationProgress) * 20.dp.toPx()
                                        }
                                )

                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = confirmationProgress
                                            translationY = (1f - confirmationProgress) * 16.dp.toPx()
                                        }
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = headerSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = confirmationProgress
                                            translationY = (1f - confirmationProgress) * 12.dp.toPx()
                                        }
                                )
                            }
                        }
                    }

                    val leftIconsModifier = Modifier.graphicsLayer {
                        translationX = -confirmationProgress * 90.dp.toPx()
                        scaleX = 1f - 0.15f * confirmationProgress
                        scaleY = 1f - 0.15f * confirmationProgress
                        alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                    }
                    val rightIconsModifier = Modifier.graphicsLayer {
                        translationX = confirmationProgress * 90.dp.toPx()
                        scaleX = 1f - 0.15f * confirmationProgress
                        scaleY = 1f - 0.15f * confirmationProgress
                        alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (confirmationProgress < 0.999f) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isTrashMode) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .then(leftIconsModifier)
                                            .clickable(
                                                enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, radius = 32.dp)
                                            ) {
                                                onIsRestoreConfirmationChange(true)
                                                onShowDeleteConfirmationChange(true)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Refresh,
                                            contentDescription = "Restore",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "Restore",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .then(rightIconsModifier)
                                            .clickable(
                                                enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, radius = 32.dp)
                                            ) {
                                                onIsRestoreConfirmationChange(false)
                                                onShowDeleteConfirmationChange(true)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.DeleteForever,
                                            contentDescription = "Delete permanently",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "Delete",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else if (isSecureMode) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .then(leftIconsModifier)
                                            .clickable(
                                                enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, radius = 32.dp)
                                            ) {
                                                onIsRestoreConfirmationChange(false)
                                                onShowDeleteConfirmationChange(true)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.DeleteForever,
                                            contentDescription = "Permanently Delete",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "Delete",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .then(rightIconsModifier)
                                            .clickable(
                                                enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, radius = 32.dp)
                                            ) {
                                                mediaItems.getOrNull(currentIndex)?.let { item ->
                                                    val preActionSnapshot = mediaItems.toList()
                                                    val hadSingleItem = preActionSnapshot.size <= 1
                                                    viewModel.removeSingleFromSecureFolder(context, item) { success ->
                                                        if (success) {
                                                            scope.launch {
                                                                frozenMediaItems.clear()
                                                                frozenMediaItems.addAll(preActionSnapshot)
                                                                onIsDeletingChange(true)
                                                                onDeletingItemIdChange(item.id)
                                                                delay(300)
                                                                if (!hadSingleItem) {
                                                                    onAnimateToNextPage?.invoke()
                                                                    delay(100)
                                                                    onIsDeletingChange(false)
                                                                    onDeletingItemIdChange(null)
                                                                } else {
                                                                    viewModel.hideMediaOverlay(suppressHeroClose = true)
                                                                    onDismiss()
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Refresh,
                                            contentDescription = "Move out",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "Move out",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .then(leftIconsModifier)
                                            .clickable(
                                                enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, radius = 32.dp)
                                            ) { onEditItem() }
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Edit,
                                            contentDescription = "Edit",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .then(leftIconsModifier)
                                            .clickable(
                                                enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, radius = 32.dp)
                                            ) { onShareItem() }
                                            .padding(horizontal = 10.dp, vertical = 2.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Share,
                                            contentDescription = "Share",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = "Share",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    if (!isExternalMode || currentItem?.uri?.authority == "media") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .then(rightIconsModifier)
                                                .clickable(
                                                    enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = false, radius = 32.dp)
                                                ) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                                    onShowDeleteConfirmationChange(true)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                        ) {
                                            FontIcon(
                                                unicode = FontIcons.Delete,
                                                contentDescription = "Delete",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(1.dp))
                                            Text(
                                                text = "Delete",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Box(modifier = Modifier.then(rightIconsModifier)) {
                                        val moreIconTint = MaterialTheme.colorScheme.onSurface
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .clickable(
                                                    enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = false, radius = 32.dp)
                                                ) { onMenuExpandedChange(!menuExpanded) }
                                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                        ) {
                                            MenuToCloseIcon(
                                                isClose = menuExpanded,
                                                tint = moreIconTint,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.height(1.dp))
                                            Text(
                                                text = if (menuExpanded) "Close" else "More",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = moreIconTint
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (confirmationProgress > 0.001f) {
                            val cancelInteraction = remember { MutableInteractionSource() }
                            val isCancelPressed by cancelInteraction.collectIsPressedAsState()

                            val confirmInteraction = remember { MutableInteractionSource() }
                            val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

                            val cancelTopEnd by animateDpAsState(
                                targetValue = if (isCancelPressed) 24.dp else 4.dp,
                                animationSpec = tween(100),
                                label = "cancelTE"
                            )
                            val cancelBottomEnd by animateDpAsState(
                                targetValue = if (isCancelPressed) 24.dp else 4.dp,
                                animationSpec = tween(100),
                                label = "cancelBE"
                            )

                            val confirmTopStart by animateDpAsState(
                                targetValue = if (isConfirmPressed) 24.dp else 4.dp,
                                animationSpec = tween(100),
                                label = "confirmTS"
                            )
                            val confirmBottomStart by animateDpAsState(
                                targetValue = if (isConfirmPressed) 24.dp else 4.dp,
                                animationSpec = tween(100),
                                label = "confirmBS"
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .height(48.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                        onShowDeleteConfirmationChange(false)
                                        onIsRestoreConfirmationChange(false)
                                    },
                                    enabled = showDeleteConfirmation && confirmationProgress >= 0.7f,
                                    interactionSource = cancelInteraction,
                                    shape = RoundedCornerShape(
                                        topStart = 24.dp,
                                        bottomStart = 24.dp,
                                        topEnd = cancelTopEnd,
                                        bottomEnd = cancelBottomEnd
                                    ),
                                    color = Color.Transparent,
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            translationX = (1f - confirmationProgress) * 48.dp.toPx()
                                            scaleX = 0.75f + 0.25f * confirmationProgress
                                            scaleY = 0.75f + 0.25f * confirmationProgress
                                            transformOrigin = TransformOrigin(1f, 0.5f)
                                            alpha = confirmationProgress.coerceIn(0f, 1f)
                                        }
                                        .bounceScale(0.95f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Cancel",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                        if (isRestoreConfirmation) {
                                            onConfirmRestoreItem()
                                        } else {
                                            onConfirmDeleteItem()
                                        }
                                    },
                                    enabled = showDeleteConfirmation && confirmationProgress >= 0.7f,
                                    interactionSource = confirmInteraction,
                                    shape = RoundedCornerShape(
                                        topStart = confirmTopStart,
                                        bottomStart = confirmBottomStart,
                                        topEnd = 24.dp,
                                        bottomEnd = 24.dp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            translationX = -(1f - confirmationProgress) * 48.dp.toPx()
                                            scaleX = 0.75f + 0.25f * confirmationProgress
                                            scaleY = 0.75f + 0.25f * confirmationProgress
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                            alpha = confirmationProgress.coerceIn(0f, 1f)
                                        }
                                        .bounceScale(0.95f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (isRestoreConfirmation) "Restore" else "Delete",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun BoxScope.OverlayNotificationPill(
    visible: Boolean,
    topPadding: androidx.compose.ui.unit.Dp,
    notificationIcon: String,
    notificationIconFilled: Boolean,
    notificationMessage: String,
    notificationActionLabel: String?,
    notificationAction: (() -> Unit)?,
    onDismissPill: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(200)) + slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        ),
        exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
        ),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(95f)
            .padding(top = topPadding)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = if (notificationActionLabel != null) 8.dp else 16.dp,
                    top = if (notificationActionLabel != null) 6.dp else 12.dp,
                    bottom = if (notificationActionLabel != null) 6.dp else 12.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FontIcon(
                    unicode = notificationIcon,
                    contentDescription = null,
                    size = 18.sp,
                    tint = MaterialTheme.colorScheme.primary,
                    filled = notificationIconFilled
                )
                AnimatedContent(
                    targetState = notificationMessage,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(150))
                    },
                    label = "toast_text_anim"
                ) { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (notificationActionLabel != null && notificationAction != null) {
                    Surface(
                        onClick = {
                            onDismissPill()
                            notificationAction()
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.height(32.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = notificationActionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayExtraDialogs(
    viewModel: MediaViewModel,
    context: Context,
    view: android.view.View,
    mediaItems: List<MediaItem>,
    currentIndex: Int,
    isTrashMode: Boolean,
    showVideoExternalEditors: Boolean,
    showDeleteDialog: Boolean,
    onDismissVideoExternalEditors: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onDismissOverlay: () -> Unit
) {
    if (showVideoExternalEditors) {
        ModalBottomSheet(
            onDismissRequest = onDismissVideoExternalEditors,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            val currentItem = mediaItems.getOrNull(currentIndex)
            if (currentItem != null && currentItem.isVideo) {
                com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.ExternalEditor(
                    currentUri = currentItem.uri,
                    isVideo = true,
                    isSupportingPanel = false,
                    onDismiss = onDismissVideoExternalEditors
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (showDeleteDialog && Build.VERSION.SDK_INT < Build.VERSION_CODES.R && !isTrashMode) {
        AlertDialog(
            onDismissRequest = onDismissDeleteDialog,
            title = { Text("Delete item?") },
            text = { Text("This item will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                        onDismissDeleteDialog()
                        mediaItems.getOrNull(currentIndex)?.let { item ->
                            viewModel.deleteSingleMediaItem(context, item, skipConfirmation = true) { success ->
                                if (success) {
                                    Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                                    if (mediaItems.size <= 1) {
                                        onDismissOverlay()
                                    }
                                } else {
                                    Toast.makeText(context, "Failed to delete", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                    onDismissDeleteDialog()
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Extracted details bottom sheet container so MediaOverlayImpl stays well below Dalvik/D8 register limits.
 */
@Composable
private fun BoxScope.OverlayDetailsSheet(
    viewModel: MediaViewModel,
    scope: kotlinx.coroutines.CoroutineScope,
    screenHeight: Float,
    currentItem: MediaItem?,
    currentCapabilities: com.prantiux.pixelgallery.media.PhotoCapabilities?,
    isSecureMode: Boolean,
    isTrashMode: Boolean,
    detailsPanelProgress: Animatable<Float, AnimationVector1D>,
    verticalOffset: Animatable<Float, AnimationVector1D>,
    onShowControlsChange: (Boolean) -> Unit,
    onSetAsWallpaper: () -> Unit
) {
    val context = LocalContext.current
    val sheetScrimColor = MaterialTheme.colorScheme.scrim
    var isDetailsEditing by remember(currentItem?.uri) { mutableStateOf(false) }
    val latestIsDetailsEditing by rememberUpdatedState(isDetailsEditing)
    val detailsExpandProgress = remember(currentItem?.uri) { Animatable(0f) }
    val editExpandTarget by animateFloatAsState(
        targetValue = if (isDetailsEditing) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "detailsEditExpand"
    )
    val effectiveExpansion = maxOf(
        detailsExpandProgress.value.coerceIn(0f, 1f),
        editExpandTarget.coerceIn(0f, 1f)
    ).coerceIn(0f, 1f)
    val detailsTopCorner = (28.dp * (1f - effectiveExpansion)).coerceAtLeast(0.dp)
    val sheetHeightFraction = (0.55f + 0.45f * effectiveExpansion).coerceIn(0.55f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
            .drawBehind {
                val progress = detailsPanelProgress.value.coerceIn(0f, 1f)
                drawRect(sheetScrimColor.copy(alpha = 0.32f * progress))
            }
            .pointerInput(isDetailsEditing) {
                detectTapGestures(
                    onTap = {
                        if (!latestIsDetailsEditing) {
                            scope.launch {
                                detailsExpandProgress.snapTo(0f)
                                detailsPanelProgress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 300f))
                                onShowControlsChange(true)
                            }
                        }
                    }
                )
            }
            .swipe(
                enabled = !isDetailsEditing,
                onDragStart = {
                    scope.launch { detailsPanelProgress.stop(); detailsExpandProgress.stop(); verticalOffset.stop() }
                },
                onDrag = { dragAmount ->
                    scope.launch {
                        if (detailsPanelProgress.value > 0f && !latestIsDetailsEditing) {
                            if (dragAmount < 0f && detailsPanelProgress.value >= 0.999f && detailsExpandProgress.value < 1f) {
                                val expandDelta = -dragAmount / (screenHeight * 0.45f)
                                detailsExpandProgress.snapTo((detailsExpandProgress.value + expandDelta).coerceIn(0f, 1f))
                            } else if (dragAmount > 0f && detailsExpandProgress.value > 0f) {
                                val collapseDelta = dragAmount / (screenHeight * 0.45f)
                                detailsExpandProgress.snapTo((detailsExpandProgress.value - collapseDelta).coerceIn(0f, 1f))
                            } else {
                                val deltaProgress = dragAmount / (screenHeight * 0.5f)
                                detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                onShowControlsChange(detailsPanelProgress.value < 0.1f)
                            }
                        }
                    }
                },
                onDragEnd = { velocity ->
                    scope.launch {
                        if (detailsPanelProgress.value > 0f && !latestIsDetailsEditing) {
                            if (detailsPanelProgress.value < 0.999f) {
                                val shouldOpen = if (velocity < -800f) true
                                    else if (velocity > 800f) false
                                    else detailsPanelProgress.value > 0.5f
                                if (!shouldOpen) detailsExpandProgress.snapTo(0f)
                                detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 380f))
                                onShowControlsChange(!shouldOpen)
                            } else if (detailsExpandProgress.value in 0.001f..0.999f) {
                                val shouldExpand = if (velocity < -600f) true
                                    else if (velocity > 600f) false
                                    else detailsExpandProgress.value > 0.35f
                                detailsExpandProgress.animateTo(
                                    targetValue = if (shouldExpand) 1f else 0f,
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                                )
                            }
                        }
                    }
                }
            )
    )

    Surface(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .zIndex(101f)
            .fillMaxWidth()
            .fillMaxHeight(sheetHeightFraction)
            .graphicsLayer {
                val progress = detailsPanelProgress.value.coerceIn(0f, 1f)
                val panelHeight = size.height
                translationY = (1f - progress) * panelHeight
                alpha = (progress * 1.5f).coerceIn(0f, 1f)
            }
            .nestedScroll(remember {
                object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                        if (latestIsDetailsEditing) return Offset.Zero
                        if (available.y < 0f && detailsPanelProgress.value > 0f) {
                            if (detailsPanelProgress.value < 1f) {
                                scope.launch {
                                    val deltaProgress = available.y / (screenHeight * 0.5f)
                                    detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                    onShowControlsChange(detailsPanelProgress.value < 0.1f)
                                }
                                return Offset(0f, available.y)
                            }
                            if (detailsExpandProgress.value < 1f) {
                                scope.launch {
                                    val expandDelta = -available.y / (screenHeight * 0.45f)
                                    detailsExpandProgress.snapTo((detailsExpandProgress.value + expandDelta).coerceIn(0f, 1f))
                                }
                                return Offset(0f, available.y)
                            }
                        }
                        if (available.y > 0f && detailsPanelProgress.value > 0f && detailsPanelProgress.value < 1f) {
                            scope.launch {
                                val deltaProgress = available.y / (screenHeight * 0.5f)
                                detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                onShowControlsChange(detailsPanelProgress.value < 0.1f)
                            }
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                        if (latestIsDetailsEditing) return Offset.Zero
                        if (available.y > 0f && detailsPanelProgress.value > 0f) {
                            if (detailsExpandProgress.value > 0f) {
                                scope.launch {
                                    val collapseDelta = available.y / (screenHeight * 0.45f)
                                    detailsExpandProgress.snapTo((detailsExpandProgress.value - collapseDelta).coerceIn(0f, 1f))
                                }
                                return Offset(0f, available.y)
                            }
                            scope.launch {
                                val deltaProgress = available.y / (screenHeight * 0.5f)
                                detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                onShowControlsChange(detailsPanelProgress.value < 0.1f)
                            }
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                        if (latestIsDetailsEditing) return androidx.compose.ui.unit.Velocity.Zero
                        if (detailsPanelProgress.value > 0f && detailsPanelProgress.value < 1f) {
                            val shouldOpen = if (available.y < -800f) true
                                else if (available.y > 800f) false
                                else detailsPanelProgress.value > 0.5f
                            if (!shouldOpen) detailsExpandProgress.snapTo(0f)
                            detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 380f))
                            onShowControlsChange(!shouldOpen)
                            return available
                        }
                        if (detailsExpandProgress.value > 0f && detailsExpandProgress.value < 1f) {
                            val shouldExpand = if (available.y < -600f) true
                                else if (available.y > 600f) false
                                else detailsExpandProgress.value > 0.35f
                            detailsExpandProgress.animateTo(
                                targetValue = if (shouldExpand) 1f else 0f,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                            )
                            return available
                        }
                        return androidx.compose.ui.unit.Velocity.Zero
                    }

                    override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                        if (latestIsDetailsEditing) return androidx.compose.ui.unit.Velocity.Zero
                        if (available.y > 0f && detailsPanelProgress.value > 0f) {
                            if (detailsExpandProgress.value > 0f) {
                                val shouldExpand = if (available.y > 600f) false else detailsExpandProgress.value > 0.5f
                                detailsExpandProgress.animateTo(
                                    targetValue = if (shouldExpand) 1f else 0f,
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                                )
                                return available
                            }
                            val shouldOpen = if (available.y < -800f) true
                                else if (available.y > 800f) false
                                else detailsPanelProgress.value > 0.5f
                            detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 380f))
                            onShowControlsChange(!shouldOpen)
                            return available
                        }
                        return androidx.compose.ui.unit.Velocity.Zero
                    }
                }
            })
            .pointerInput(Unit) {
                detectTapGestures { }
            },
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(
            topStart = detailsTopCorner,
            topEnd = detailsTopCorner,
            bottomStart = 0.dp,
            bottomEnd = 0.dp
        ),
        tonalElevation = 1.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = !isDetailsEditing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    if (delta < 0f && detailsExpandProgress.value < 1f) {
                                        val expandDelta = -delta / (screenHeight * 0.45f)
                                        detailsExpandProgress.snapTo((detailsExpandProgress.value + expandDelta).coerceIn(0f, 1f))
                                    } else if (delta > 0f && detailsExpandProgress.value > 0f) {
                                        val collapseDelta = delta / (screenHeight * 0.45f)
                                        detailsExpandProgress.snapTo((detailsExpandProgress.value - collapseDelta).coerceIn(0f, 1f))
                                    } else if (delta > 0f) {
                                        val closeDelta = delta / (screenHeight * 0.5f)
                                        detailsPanelProgress.snapTo((detailsPanelProgress.value - closeDelta).coerceIn(0f, 1f))
                                        onShowControlsChange(detailsPanelProgress.value < 0.1f)
                                    }
                                }
                            },
                            onDragStopped = { velocity ->
                                scope.launch {
                                    if (detailsPanelProgress.value < 0.999f) {
                                        val shouldOpen = if (velocity < -800f) true
                                            else if (velocity > 800f) false
                                            else detailsPanelProgress.value > 0.5f
                                        if (!shouldOpen) detailsExpandProgress.snapTo(0f)
                                        detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 380f))
                                        onShowControlsChange(!shouldOpen)
                                    } else if (detailsExpandProgress.value in 0.001f..0.999f) {
                                        val shouldExpand = if (velocity < -600f) true
                                            else if (velocity > 600f) false
                                            else detailsExpandProgress.value > 0.35f
                                        detailsExpandProgress.animateTo(
                                            targetValue = if (shouldExpand) 1f else 0f,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                                        )
                                    }
                                }
                            }
                        )
                        .padding(top = 22.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                    )
                }
            }

            currentItem?.let { item ->
                DetailsBottomSheetContent(
                    mediaItem = item,
                    canEdit = !isSecureMode && !isTrashMode,
                    canPerformExternalActions = !isSecureMode && !isTrashMode,
                    topExpansionFraction = effectiveExpansion,
                    preloadedCapabilities = currentCapabilities,
                    onMetadataUpdated = {
                        viewModel.syncMediaByIds(context, setOf(item.id))
                    },
                    onEditModeChanged = { editing ->
                        isDetailsEditing = editing
                    },
                    onSetAsWallpaper = {
                        if (!isSecureMode && !isTrashMode && !item.isVideo) {
                            scope.launch {
                                detailsPanelProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 300f)
                                )
                                onShowControlsChange(true)
                            }
                            onSetAsWallpaper()
                        }
                    }
                )
            }
        }
    }
}

/**
 * Custom video controls overlay with Material 3 design
 */
@Composable
private fun CustomVideoControls(
    exoPlayer: ExoPlayer,
    mediaItem: com.prantiux.pixelgallery.model.MediaItem?,
    isPlaying: Boolean,
    canExportFrame: Boolean = true,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onPlayPauseClick: () -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    onControlsBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit,
    onInteraction: () -> Unit,
    onFrameExportResult: (Uri?) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var isMuted by remember { mutableStateOf(exoPlayer.volume == 0f) }
    var isFullscreen by remember { mutableStateOf(false) }
    
    // Track duration and ended state
    var duration by remember { mutableLongStateOf(exoPlayer.duration.coerceAtLeast(0L)) }
    var videoEnded by remember { mutableStateOf(exoPlayer.playbackState == androidx.media3.common.Player.STATE_ENDED) }
    
    // Shared scrub and position state between slider and time text
    val scrubPosition = remember { mutableStateOf<Long?>(null) }
    val currentPositionState = remember { mutableLongStateOf(exoPlayer.currentPosition.coerceAtLeast(0L)) }
    val displaySecondsState = remember {
        derivedStateOf { (scrubPosition.value ?: currentPositionState.longValue) / 1000L }
    }
    
    // Continually check for end state and duration changes
    LaunchedEffect(Unit) {
        while (isActive) {
            duration = exoPlayer.duration.coerceAtLeast(0L)
            videoEnded = exoPlayer.playbackState == androidx.media3.common.Player.STATE_ENDED
            kotlinx.coroutines.delay(200L)
        }
    }
    
    val context = LocalContext.current
    val activity = context as? Activity
    val coroutineScope = rememberCoroutineScope()
    var isExportingFrame by remember { mutableStateOf(false) }
    
    // Notify parent about fullscreen changes
    LaunchedEffect(isFullscreen) {
        onFullscreenChange(isFullscreen)
    }

    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val controlsContentColor = if (isDarkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val controlsPillColor = if (isDarkTheme) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Video progress bar and time above bottom bar (unified gradient rendered by MediaOverlay bottom bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding) // Positioned strictly above bottom bar
                .onGloballyPositioned { coordinates ->
                    onControlsBoundsChanged(coordinates.boundsInRoot())
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                            onInteraction()
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Play/Pause button and Time display - button left, time center
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Play/Pause/Restart button (left-aligned as a pill with bounce effect)
                    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (isPressed) 0.85f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "playScale"
                    )
                    
                    Surface(
                        onClick = {
                            if (videoEnded) {
                                // Restart video
                                exoPlayer.seekTo(0)
                                exoPlayer.play()
                                videoEnded = false
                            } else {
                                onPlayPauseClick()
                            }
                        },
                        interactionSource = interactionSource,
                        shape = CircleShape,
                        color = controlsPillColor,
                        modifier = Modifier
                            .height(36.dp)
                            .width(64.dp)
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            FontIcon(
                                unicode = when {
                                    videoEnded -> FontIcons.Refresh
                                    isPlaying -> FontIcons.Pause
                                    else -> FontIcons.PlayArrow
                                },
                                contentDescription = when {
                                    videoEnded -> "Restart"
                                    isPlaying -> "Pause"
                                    else -> "Play"
                                },
                                tint = controlsContentColor,
                                size = 20.sp,
                                filled = true // Play, Pause and Restart look best filled
                            )
                        }
                    }
                    
                    // Time display (center-aligned)
                    Row(
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        VideoTime(
                            duration = duration,
                            displaySecondsState = displaySecondsState,
                            contentColor = controlsContentColor
                        )
                    }
                    
                    // Right-aligned controls: Mute/Unmute and Frame Export
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        // Mute/Unmute button (left half of split pill)
                        val muteInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val isMutePressed by muteInteraction.collectIsPressedAsState()
                        val muteScale by animateFloatAsState(
                            targetValue = if (isMutePressed) 0.85f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "muteScale"
                        )
                        
                        val isSecureVideo = mediaItem?.uri?.scheme == "secure"
                        val showFrameExport = canExportFrame && !isSecureVideo
                        Surface(
                            onClick = {
                                isMuted = !isMuted
                                exoPlayer.volume = if (isMuted) 0f else 1f
                                val audioAttributes = androidx.media3.common.AudioAttributes.Builder()
                                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                                    .build()
                                exoPlayer.setAudioAttributes(audioAttributes, !isMuted)
                            },
                            interactionSource = muteInteraction,
                            shape = if (!showFrameExport) CircleShape else androidx.compose.foundation.shape.RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                            color = controlsPillColor,
                            modifier = Modifier
                                .size(width = 44.dp, height = 36.dp)
                                .graphicsLayer {
                                    scaleX = muteScale
                                    scaleY = muteScale
                                }
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                FontIcon(
                                    unicode = if (isMuted) FontIcons.VolumeOff else FontIcons.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = controlsContentColor,
                                    size = 20.sp
                                )
                            }
                        }
                        
                        if (showFrameExport) {
                            // Frame Export button (right half of split pill)
                            val exportInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                            val isExportPressed by exportInteraction.collectIsPressedAsState()
                            val exportScale by animateFloatAsState(
                                targetValue = if (isExportPressed) 0.85f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "exportScale"
                            )
                            
                            Surface(
                                onClick = {
                                    if (isExportingFrame) return@Surface
                                    isExportingFrame = true
                                    if (mediaItem != null) {
                                        val position = exoPlayer.currentPosition
                                        coroutineScope.launch {
                                            extractAndSaveFrame(context, mediaItem.uri, position, mediaItem.dateAdded * 1000L) { savedUri ->
                                                isExportingFrame = false
                                                onFrameExportResult(savedUri)
                                            }
                                        }
                                    } else {
                                        isExportingFrame = false
                                    }
                                },
                                interactionSource = exportInteraction,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp),
                                color = controlsPillColor,
                                modifier = Modifier
                                    .size(width = 44.dp, height = 36.dp)
                                    .graphicsLayer {
                                        scaleX = exportScale
                                        scaleY = exportScale
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isExportingFrame) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = controlsContentColor,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            painter = androidx.compose.ui.res.painterResource(
                                                id = if (isExportPressed) {
                                                    com.prantiux.pixelgallery.R.drawable.ic_capture_frame_filled
                                                } else {
                                                    com.prantiux.pixelgallery.R.drawable.ic_capture_frame
                                                }
                                            ),
                                            contentDescription = "Export Frame",
                                            tint = controlsContentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Seek bar
                VideoSlider(
                    exoPlayer = exoPlayer,
                    duration = duration,
                    haptic = haptic,
                    scrubPosition = scrubPosition,
                    currentPositionState = currentPositionState,
                    isPlaying = isPlaying,
                    contentColor = controlsContentColor
                )
            }
        }
    }
}

/**
 * Format milliseconds to MM:SS or HH:MM:SS
 */
private fun formatVideoTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    
    return if (hours > 0) {
        String.format(java.util.Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
       return String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoSlider(
    exoPlayer: androidx.media3.exoplayer.ExoPlayer,
    duration: Long,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    scrubPosition: androidx.compose.runtime.MutableState<Long?>,
    currentPositionState: androidx.compose.runtime.MutableLongState,
    isPlaying: Boolean,
    contentColor: Color = Color.White
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var lastSeekTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying, isScrubbing) {
        while (isPlaying && !isScrubbing) {
            currentPositionState.longValue = exoPlayer.currentPosition
            kotlinx.coroutines.delay(50L) // Smooth 20fps updates without 60Hz recomposition churn
        }
    }

    LaunchedEffect(isScrubbing, isPlaying) {
        while (isActive && !isScrubbing && !isPlaying) {
            currentPositionState.longValue = exoPlayer.currentPosition
            kotlinx.coroutines.delay(100L)
        }
    }

    Slider(
        value = if (duration > 0L) {
            currentPositionState.longValue.toFloat().coerceIn(0f, duration.toFloat())
        } else {
            0f
        },
        onValueChange = { newValue ->
            if (!isScrubbing) {
                exoPlayer.setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
            }
            isScrubbing = true
            currentPositionState.longValue = newValue.toLong()
            scrubPosition.value = currentPositionState.longValue
            
            // Throttle seeks during scrub to avoid decoder lag
            val now = System.currentTimeMillis()
            if (now - lastSeekTime > 40) {
                lastSeekTime = now
                exoPlayer.seekTo(currentPositionState.longValue)
            }
        },
        onValueChangeFinished = {
            isScrubbing = false
            scrubPosition.value = null
            exoPlayer.setSeekParameters(androidx.media3.exoplayer.SeekParameters.EXACT)
            exoPlayer.seekTo(currentPositionState.longValue)
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        },
        valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
        colors = SliderDefaults.colors(
            thumbColor = contentColor,
            activeTrackColor = contentColor,
            inactiveTrackColor = contentColor.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth().scale(scaleX = 1f, scaleY = 0.7f)
    )
}

@Composable
private fun VideoTime(
    duration: Long,
    displaySecondsState: androidx.compose.runtime.State<Long>,
    contentColor: Color = Color.White
) {
    val displaySeconds = displaySecondsState.value
    val formattedPosition = remember(displaySeconds) { formatVideoTime(displaySeconds * 1000L) }
    val formattedDuration = remember(duration) { formatVideoTime(duration) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formattedPosition,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "/",
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor.copy(alpha = 0.7f)
        )
        Text(
            text = formattedDuration,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor.copy(alpha = 0.9f)
        )
    }
}

/**
 * Extracts a frame from a video at a specific time and saves it to MediaStore.
 */
private suspend fun extractAndSaveFrame(context: Context, uri: android.net.Uri, positionMs: Long, mediaDateAddedMs: Long, onResult: (Uri?) -> Unit) {
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val retriever = android.media.MediaMetadataRetriever()
        var bitmap: android.graphics.Bitmap? = null
        try {
            retriever.setDataSource(context, uri)
            // Use OPTION_CLOSEST for exact frame extraction instead of closest keyframe
            bitmap = retriever.getFrameAtTime(positionMs * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST)
            val capturedBitmap = bitmap
            if (capturedBitmap != null) {
                // Use exact timestamp from source video
                val exactFrameTimeMs = mediaDateAddedMs
                val exactFrameTimeSeconds = exactFrameTimeMs / 1000
                
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "Frame_${System.currentTimeMillis()}.jpg")
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(android.provider.MediaStore.Images.Media.DATE_ADDED, exactFrameTimeSeconds)
                    put(android.provider.MediaStore.Images.Media.DATE_MODIFIED, exactFrameTimeSeconds)
                    put(android.provider.MediaStore.Images.Media.DATE_TAKEN, exactFrameTimeMs)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/PixelGallery")
                        put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val imageUri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (imageUri != null) {
                    context.contentResolver.openOutputStream(imageUri)?.use { out ->
                        capturedBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 100, out)
                    }

                    // Write EXIF Date so MediaStore picks it up on Android Q+
                    try {
                        context.contentResolver.openFileDescriptor(imageUri, "rw")?.use { pfd ->
                            val exif = androidx.exifinterface.media.ExifInterface(pfd.fileDescriptor)
                            val date = java.util.Date(exactFrameTimeMs)
                            
                            val sdf = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
                            val dateString = sdf.format(date)
                            exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL, dateString)
                            exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME, dateString)
                            exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_DIGITIZED, dateString)
                            
                            val offsetSdf = java.text.SimpleDateFormat("XXX", java.util.Locale.US)
                            val offsetString = offsetSdf.format(date)
                            exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME, offsetString)
                            exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offsetString)
                            exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME_DIGITIZED, offsetString)
                            
                            exif.saveAttributes()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                        values.put(android.provider.MediaStore.Images.Media.DATE_TAKEN, exactFrameTimeMs)
                        values.put(android.provider.MediaStore.Images.Media.DATE_ADDED, exactFrameTimeSeconds)
                        values.put(android.provider.MediaStore.Images.Media.DATE_MODIFIED, exactFrameTimeSeconds)
                        context.contentResolver.update(imageUri, values, null, null)
                    }

                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onResult(imageUri)
                    }
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onResult(null)
                    }
                }
            } else {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(null)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(null)
            }
        } finally {
            try {
                if (bitmap != null && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
            } catch (_: Exception) {}
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
    }
}

