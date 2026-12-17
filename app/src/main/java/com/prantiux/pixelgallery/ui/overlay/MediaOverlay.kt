@file:OptIn(ExperimentalAnimationApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)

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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.MenuToCloseIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.components.DetailsBottomSheetContent
import com.prantiux.pixelgallery.ui.components.ExpressiveQuickActionTiles
import com.prantiux.pixelgallery.ui.components.QuickActionTileItem


// Gesture direction locking
private enum class GestureMode {
    NONE,
    HORIZONTAL_SWIPE,
    VERTICAL_UP,
    VERTICAL_DOWN,
    ZOOM
}

enum class SeekIndicatorState {
    LEFT, RIGHT
}

class MorphPolygonShape(
    private val morph: Morph,
    private val progressProvider: () -> Float,
    private val rotationDegrees: Float = 0f
) : Shape {
    private val matrix = android.graphics.Matrix()

    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val composePath = androidx.compose.ui.graphics.Path()
        morph.toPath(progressProvider().coerceIn(0f, 1f), composePath)
        val androidPath = composePath.asAndroidPath()

        val bounds = android.graphics.RectF()
        androidPath.computeBounds(bounds, true)

        matrix.reset()
        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees, bounds.centerX(), bounds.centerY())
            androidPath.transform(matrix)
            androidPath.computeBounds(bounds, true)
            matrix.reset()
        }

        // Translate to origin (0,0)
        matrix.postTranslate(-bounds.left, -bounds.top)
        
        // Scale to fit Box size uniformly
        val scaleX = size.width / bounds.width()
        val scaleY = size.height / bounds.height()
        val scale = minOf(scaleX, scaleY)
        matrix.postScale(scale, scale)
        
        // Center perfectly within the Box
        val scaledWidth = bounds.width() * scale
        val scaledHeight = bounds.height() * scale
        matrix.postTranslate((size.width - scaledWidth) / 2f, (size.height - scaledHeight) / 2f)
        
        androidPath.transform(matrix)

        return Outline.Generic(androidPath.asComposePath())
    }
}

object OverlayConstants {
    const val MIN_ZOOM_SCALE = 1f
    const val MAX_ZOOM_SCALE = 5f
    const val VERTICAL_CLOSE_THRESHOLD_PX = 200f
}

private fun buildOverlayImageRequest(
    context: Context,
    item: MediaItem,
    size: coil.size.Size,
    useThumbPlaceholder: Boolean = false,
    crossfade: Boolean = false
): ImageRequest {
    val isSecure = item.uri.scheme == "secure"
    return ImageRequest.Builder(context)
        .data(item.uri)
        .size(size)
        .apply {
            if (isSecure) {
                memoryCachePolicy(coil.request.CachePolicy.DISABLED)
                diskCachePolicy(coil.request.CachePolicy.DISABLED)
                networkCachePolicy(coil.request.CachePolicy.DISABLED)
            } else {
                if (item.isVideo) {
                    val videoKey = "${item.uri}_${item.size}_video_thumb_${size.width}_${size.height}"
                    memoryCacheKey(videoKey)
                    diskCacheKey(videoKey)
                } else {
                    memoryCacheKey("${item.uri}_${item.size}_full")
                    diskCacheKey("${item.uri}_${item.size}_full")
                    bitmapConfig(android.graphics.Bitmap.Config.ARGB_8888)
                }
                if (useThumbPlaceholder) {
                    val thumbKey = com.prantiux.pixelgallery.ui.components.ThumbnailMemoryKeyRegistry.get(item.id)
                        ?: "${item.uri}_${item.size}_thumb_v3"
                    placeholderMemoryCacheKey(thumbKey)
                }
            }
            if (crossfade) {
                crossfade(true)
            }
        }
        .build()
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun MediaOverlay(
    viewModel: MediaViewModel,
    overlayState: MediaViewModel.MediaOverlayState,
    mediaItems: List<MediaItem>,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    videoPositionDataStore: com.prantiux.pixelgallery.data.VideoPositionDataStore,
    onDismiss: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val isSecure = overlayState.mediaType == "secure"
    if (isSecure) {
        com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme(darkTheme = true, amoledMode = true) {
            MediaOverlayImpl(
                viewModel, overlayState, mediaItems, settingsDataStore, videoPositionDataStore, onDismiss,
                sharedTransitionScope, animatedVisibilityScope
            )
        }
    } else {
        MediaOverlayImpl(
            viewModel, overlayState, mediaItems, settingsDataStore, videoPositionDataStore, onDismiss,
            sharedTransitionScope, animatedVisibilityScope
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
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    var isDeleting by remember { mutableStateOf(false) }
    var deletingItemId by remember { mutableStateOf<Long?>(null) }
    val frozenMediaItems = remember { mutableStateListOf<MediaItem>() }
    
    LaunchedEffect(mediaItems, isDeleting) {
        if (!isDeleting) {
            frozenMediaItems.clear()
            frozenMediaItems.addAll(mediaItems)
        }
    }
    
    @Suppress("NAME_SHADOWING")
    val mediaItems = if (isDeleting) frozenMediaItems else mediaItems

    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val view = LocalView.current
    val context = LocalContext.current
    val pageWidthPx = remember(configuration.screenWidthDp, density.density) {
        if (configuration.screenWidthDp > 0) {
            configuration.screenWidthDp * density.density
        } else {
            1080f
        }
    }
    val maxHorizontalOffset = remember(pageWidthPx) { pageWidthPx }
    val navigationThreshold = remember(pageWidthPx) { pageWidthPx * 0.5f }
    
    // Collect gesture settings
    val swipeDownToClose by settingsDataStore.swipeDownToCloseFlow.collectAsState(initial = true)
    val swipeUpToDetails by settingsDataStore.swipeUpToDetailsFlow.collectAsState(initial = true)
    val doubleTapToZoom by settingsDataStore.doubleTapToZoomFlow.collectAsState(initial = true)
    val doubleTapZoomLevel by settingsDataStore.doubleTapZoomLevelFlow.collectAsState(initial = "2x")
    val latestDoubleTapToZoom by rememberUpdatedState(doubleTapToZoom)
    val latestDoubleTapZoomLevel by rememberUpdatedState(doubleTapZoomLevel)
    
    // Collect playback settings
    val autoPlayVideos by settingsDataStore.autoPlayVideosFlow.collectAsState(initial = true)
    val resumePlayback by settingsDataStore.resumePlaybackFlow.collectAsState(initial = true)
    val loopVideos by settingsDataStore.loopVideosFlow.collectAsState(initial = false)
    val keepScreenOn by settingsDataStore.keepScreenOnFlow.collectAsState(initial = true)
    val muteByDefault by settingsDataStore.muteByDefaultFlow.collectAsState(initial = true)
    
    // Check if this is trash, secure, or external mode
    val isTrashMode = overlayState.mediaType == "trash"
    val isSecureMode = overlayState.mediaType == "secure"
    val isExternalMode = overlayState.mediaType == "external"
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val barColor = if (isDarkTheme) Color.Black else Color.White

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

    // Current index state
    var currentIndex by remember { mutableIntStateOf(overlayState.selectedIndex) }
    var hasResolvedInitialIndex by remember { mutableStateOf(false) }
    
    // Keep track of the currently viewed ID to maintain position when list updates
    var currentlyViewedId by remember { mutableStateOf<Long?>(null) }
    
    LaunchedEffect(currentIndex, hasResolvedInitialIndex) {
        if (hasResolvedInitialIndex && currentIndex >= 0 && currentIndex < mediaItems.size) {
            currentlyViewedId = mediaItems[currentIndex].id
        }
    }
    
    val lastSavedUri by com.prantiux.pixelgallery.model.MediaEventBus.lastSavedUri.collectAsState()
    val editCompletion by com.prantiux.pixelgallery.model.MediaEventBus.editCompletion.collectAsState()
    var pendingEditTargetId by remember { mutableStateOf<Long?>(null) }

    // Notification pill state (favorites, save as copy, replace, frame export)
    var showNotificationPill by remember { mutableStateOf(false) }
    var notificationEventId by remember { mutableLongStateOf(0L) }
    var notificationMessage by remember { mutableStateOf("") }
    var notificationIcon by remember { mutableStateOf(FontIcons.Favorite) }
    var notificationIconFilled by remember { mutableStateOf(true) }
    var notificationActionLabel by remember { mutableStateOf<String?>(null) }
    var notificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingExportedFrameUri by remember { mutableStateOf<Uri?>(null) }

    // Auto-hide notification message; reset timer whenever a new pill triggers
    LaunchedEffect(showNotificationPill, notificationEventId) {
        if (showNotificationPill) {
            kotlinx.coroutines.delay(if (notificationActionLabel != null) 3200 else 2000)
            showNotificationPill = false
        }
    }

    val showPillNotificationWithAction: (message: String, icon: String, filled: Boolean, actionLabel: String?, onAction: (() -> Unit)?) -> Unit = { msg, icon, filled, actionLabel, onAction ->
        notificationMessage = msg
        notificationIcon = icon
        notificationIconFilled = filled
        notificationActionLabel = actionLabel
        notificationAction = onAction
        notificationEventId += 1L
        showNotificationPill = true
    }

    val showPillNotification: (message: String, icon: String, filled: Boolean) -> Unit = { msg, icon, filled ->
        showPillNotificationWithAction(msg, icon, filled, null, null)
    }

    val operationFeedback by viewModel.operationFeedback.collectAsState()
    LaunchedEffect(operationFeedback?.eventId) {
        val fb = operationFeedback ?: return@LaunchedEffect
        val message = if (fb.subtitle.isNotBlank()) "${fb.title} • ${fb.subtitle}" else fb.title
        val undo = fb.undoPayload
        if (undo != null && !fb.isError) {
            showPillNotificationWithAction(
                message,
                FontIcons.CheckCircle,
                true,
                "Undo",
                { viewModel.undoOperationFeedback(context, undo) }
            )
        } else {
            showPillNotification(
                message,
                if (fb.isError) FontIcons.Close else FontIcons.CheckCircle,
                !fb.isError
            )
        }
        viewModel.dismissOperationFeedback()
    }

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
                    pendingEditTargetId = savedId
                } else if (savedUri != null) {
                    com.prantiux.pixelgallery.model.MediaEventBus.lastSavedUri.value = savedUri
                }
                showPillNotification("Image saved as copy", FontIcons.Check, false)
            } else if (action == "replace") {
                if (savedId != -1L) {
                    currentlyViewedId = savedId
                }
                showPillNotification("Image replaced successfully", FontIcons.Check, false)
            }
        }
    }

    // Jump to an exported video frame once Room sync makes it available (or open via external viewer if filtered out of current album)
    LaunchedEffect(mediaItems, pendingExportedFrameUri) {
        val targetUri = pendingExportedFrameUri ?: return@LaunchedEffect
        val idx = mediaItems.indexOfFirst { it.uri == targetUri }
        if (idx >= 0) {
            currentIndex = idx
            currentlyViewedId = mediaItems[idx].id
            pendingExportedFrameUri = null
        } else {
            kotlinx.coroutines.delay(1200)
            if (pendingExportedFrameUri == targetUri) {
                pendingExportedFrameUri = null
                viewModel.openExternalMedia(context, targetUri, "image/jpeg")
            }
        }
    }

    // When mediaItems updates (e.g. after frame export or edit), adjust currentIndex to keep looking at the same item,
    // OR jump to the newly saved item if it exists.
    LaunchedEffect(mediaItems, lastSavedUri, editCompletion, pendingEditTargetId) {
        val targetId = pendingEditTargetId ?: editCompletion?.id
        val targetUri = editCompletion?.uri ?: lastSavedUri
        val isSaveCopy = editCompletion?.action == "save_copy" || (lastSavedUri != null && editCompletion == null) || pendingEditTargetId != null

        if (isSaveCopy && mediaItems.isNotEmpty() && (targetId != null || targetUri != null)) {
            val newIdx = mediaItems.indexOfFirst { 
                (targetId != null && it.id == targetId) || (targetUri != null && it.uri == targetUri) 
            }
            if (newIdx >= 0) {
                currentIndex = newIdx
                currentlyViewedId = mediaItems[newIdx].id
                pendingEditTargetId = null
                com.prantiux.pixelgallery.model.MediaEventBus.lastSavedUri.value = null
                com.prantiux.pixelgallery.model.MediaEventBus.editCompletion.value = null
                if (!showNotificationPill) {
                    showPillNotification("Image saved as copy", FontIcons.Check, false)
                }
            }
        } else if (hasResolvedInitialIndex && currentlyViewedId != null) {
            val newIdx = mediaItems.indexOfFirst { it.id == currentlyViewedId }
            if (newIdx >= 0 && newIdx != currentIndex) {
                currentIndex = newIdx
            }
            if (editCompletion?.action == "replace") {
                com.prantiux.pixelgallery.model.MediaEventBus.editCompletion.value = null
                if (!showNotificationPill) {
                    showPillNotification("Image replaced successfully", FontIcons.Check, false)
                }
            }
        }
    }
    // Determine the true active index synchronously for rendering
    val activeIndex = remember(currentIndex, mediaItems, overlayState.selectedItemId, hasResolvedInitialIndex, currentlyViewedId) {
        if (!hasResolvedInitialIndex && mediaItems.isNotEmpty() && overlayState.selectedItemId != null) {
            val idx = mediaItems.indexOfFirst { it.id == overlayState.selectedItemId }
            if (idx >= 0) idx else currentIndex
        } else if (hasResolvedInitialIndex && currentlyViewedId != null) {
            val idx = mediaItems.indexOfFirst { it.id == currentlyViewedId }
            if (idx >= 0) idx else currentIndex
        } else {
            currentIndex
        }
    }

    // Zoom state
    var scale by remember { mutableFloatStateOf(OverlayConstants.MIN_ZOOM_SCALE) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    
    // Video player state
    var exoPlayer: ExoPlayer? by remember { mutableStateOf(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isMotionPlaying by remember { mutableStateOf(false) }
    var showVideoExternalEditors by remember { mutableStateOf(false) }
    
    val haptic = LocalHapticFeedback.current

    DisposableEffect(keepScreenOn, isPlaying, currentlyViewedId) {
        val window = (view.context as? Activity)?.window
        val isVideo = mediaItems.find { it.id == currentlyViewedId }?.isVideo == true
        if (window != null && keepScreenOn && isVideo && isPlaying) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    
    // Delete confirmation dialog
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var isRestoreConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(currentIndex) {
        showDeleteConfirmation = false
        isRestoreConfirmation = false
    }

    // Gesture state - PERSISTENT ANIMATABLE OFFSETS
    var gestureMode by remember { mutableStateOf(GestureMode.NONE) }
    val horizontalOffset = remember { androidx.compose.animation.core.Animatable(0f) }
    val verticalOffset = remember { androidx.compose.animation.core.Animatable(0f) }
    val detailsPanelProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    val imageZIndex = remember { Animatable(1f) }  // For smooth z-order transition during bar entrance
    var isNavigating by remember { mutableStateOf(false) }

    // UI visibility
    var showControls by remember { mutableStateOf(false) }
    var showBars by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Autohide logic removed as requested by user
    var barsRevealUnlocked by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }
    var openingProgress by remember { mutableStateOf(0f) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    val animatedOpeningProgress by animateFloatAsState(
        targetValue = openingProgress,
        animationSpec = tween(
            durationMillis = 220,
            delayMillis = 0,
            easing = FastOutSlowInEasing
        ),
        label = "openingProgress"
    )
    var isVideoFullscreen by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val isDetailsOpen by remember { derivedStateOf { detailsPanelProgress.value > 0.5f } }

    val windowInsetsController = remember(view) {
        WindowInsetsControllerCompat(
            (view.context as Activity).window,
            view
        )
    }

    LaunchedEffect(view, isDismissing, showBars, isDetailsOpen, isDarkTheme) {
        val window = (view.context as? Activity)?.window
            ?: return@LaunchedEffect
        if (isDismissing) {
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.isAppearanceLightStatusBars = !isDarkTheme
            windowInsetsController.isAppearanceLightNavigationBars = !isDarkTheme
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        } else if (showBars || isDetailsOpen) {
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

    // Calculate screen dimensions
    // IMPORTANT: These values should stay in the same coordinate space as gesture math
    val screenWidth = pageWidthPx
    val screenHeight = remember(configuration.screenHeightDp, density.density) {
        with(density) { configuration.screenHeightDp.dp.toPx() }
    }

    val targetDecodeSize = remember(configuration.screenWidthDp, configuration.screenHeightDp, density.density) {
        val fallbackScreenWidthPx = 1080
        val fallbackScreenHeightPx = 1920

        val screenWidthPx = if (configuration.screenWidthDp > 0) {
            (configuration.screenWidthDp * density.density).roundToInt()
        } else {
            fallbackScreenWidthPx
        }

        val screenHeightPx = if (configuration.screenHeightDp > 0) {
            (configuration.screenHeightDp * density.density).roundToInt()
        } else {
            fallbackScreenHeightPx
        }

        val clampedScreenWidthPx = screenWidthPx.coerceIn(720, 3000)
        val clampedScreenHeightPx = screenHeightPx.coerceIn(1280, 5000)

        val targetWidth = (clampedScreenWidthPx * 1.5f).roundToInt().coerceAtMost(2560)
        val targetHeight = (clampedScreenHeightPx * 1.5f).roundToInt().coerceAtMost(2560)

        Size(targetWidth, targetHeight)
    }

    // Favorite states - track which items are favorited
    val favoriteStates = remember { mutableStateMapOf<Long, Boolean>().apply {
        mediaItems.forEach { item -> 
            put(item.id, item.isFavorite)
        }
    } }

    LaunchedEffect(mediaItems) {
        mediaItems.forEach { item ->
            favoriteStates.getOrPut(item.id) { item.isFavorite }
        }
    }

    
    var videoIntrinsicSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    var isHoldingFor2x by remember { mutableStateOf(false) }
    var isZoomed by remember { mutableStateOf(false) }
    var resetZoomTrigger by remember { mutableIntStateOf(0) }
    var lastLoadedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var lastLoadedVideoIsSecure by remember { mutableStateOf(false) }
    var seekIndicatorState by remember { mutableStateOf<SeekIndicatorState?>(null) }
    var seekAmount by remember { mutableIntStateOf(0) }
    var seekJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    
    val secureRepository = remember(context) {
        com.prantiux.pixelgallery.data.SecureMediaRepository(context)
    }

    // ExoPlayer lifecycle management
    DisposableEffect(context) {
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(3000, 12000, 1000, 2000)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        val audioAttributes = androidx.media3.common.AudioAttributes.Builder()
            .setUsage(androidx.media3.common.C.USAGE_MEDIA)
            .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val player = ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .build()
            .apply {
                setSeekParameters(SeekParameters.EXACT)
                // Set repeat mode based on loop setting
                repeatMode = if (loopVideos) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                // Set volume based on mute setting
                volume = if (muteByDefault) 0f else 1f
                
                addListener(object : androidx.media3.common.Player.Listener {
                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        videoIntrinsicSize = androidx.compose.ui.geometry.Size(
                            videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio,
                            videoSize.height.toFloat()
                        )
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == androidx.media3.common.Player.STATE_ENDED) {
                            isPlaying = false
                        }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        isPlaying = false
                        android.util.Log.e("MediaOverlay", "ExoPlayer playback error: ${error.errorCodeName}", error)
                    }
                })
            }
        exoPlayer = player
        onDispose {
            val savedUri = lastLoadedVideoUri
            val savedIsSecure = lastLoadedVideoIsSecure
            val shouldSave = resumePlayback
            val pos = player.currentPosition
            val dur = player.duration
            if (savedUri != null && !savedIsSecure && shouldSave) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable).launch {
                    if (pos > 2000L && dur > 0L && pos < dur - 3000L) {
                        videoPositionDataStore.savePosition(savedUri.toString(), pos)
                    } else if (dur > 0L && pos >= dur - 3000L) {
                        videoPositionDataStore.clearPosition(savedUri.toString())
                    }
                }
            }
            player.release()
            exoPlayer = null
            secureRepository.clearTempPlaybackCache()
        }
    }
    
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                exoPlayer?.pause()
                isPlaying = false
                isMotionPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    // Update loop mode when setting changes
    LaunchedEffect(loopVideos) {
        exoPlayer?.repeatMode = if (loopVideos) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    
    // Update mute when setting changes
    LaunchedEffect(muteByDefault) {
        exoPlayer?.volume = if (muteByDefault) 0f else 1f
    }
    
    // Update video playback when current item changes
    LaunchedEffect(currentlyViewedId, autoPlayVideos, resumePlayback) {
        videoIntrinsicSize = androidx.compose.ui.geometry.Size.Zero
        seekJob?.cancel()
        seekJob = null
        seekIndicatorState = null
        seekAmount = 0
        if (isHoldingFor2x) {
            exoPlayer?.setPlaybackSpeed(1f)
            isHoldingFor2x = false
        }
        exoPlayer?.let { player ->
            // Save position of previous non-secure video before switching
            val previousUri = lastLoadedVideoUri
            if (previousUri != null && !lastLoadedVideoIsSecure && resumePlayback) {
                val position = player.currentPosition
                val duration = player.duration
                if (position > 2000 && duration > 0 && position < duration - 3000) {
                    videoPositionDataStore.savePosition(previousUri.toString(), position)
                } else if (position >= duration - 3000 && duration > 0) {
                    videoPositionDataStore.clearPosition(previousUri.toString())
                }
            }
            
            val currentItem = mediaItems.find { it.id == currentlyViewedId }
            if (currentItem?.isVideo == true) {
                val isCurrentSecure = currentItem.uri.scheme == "secure"
                val playbackUri = if (isCurrentSecure) {
                    val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionPin()
                    val tempFile = try {
                        secureRepository.decryptToTempPlaybackFile(currentItem, pin)
                    } finally {
                        com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(pin)
                    }
                    tempFile?.let { android.net.Uri.fromFile(it) }
                } else {
                    currentItem.uri
                }

                if (playbackUri == null) {
                    lastLoadedVideoUri = null
                    lastLoadedVideoIsSecure = false
                    player.pause()
                    player.clearMediaItems()
                    isPlaying = false
                    Toast.makeText(context, "Unable to decrypt secure video", Toast.LENGTH_SHORT).show()
                    return@LaunchedEffect
                }

                lastLoadedVideoUri = currentItem.uri
                lastLoadedVideoIsSecure = isCurrentSecure
                val mediaItem = ExoMediaItem.fromUri(playbackUri)
                player.setMediaItem(mediaItem)
                player.prepare()
                
                // Restore saved position if resume playback is enabled (exclude secure videos)
                if (resumePlayback && !isCurrentSecure) {
                    val savedPosition = videoPositionDataStore.getPosition(currentItem.uri.toString())
                    if (savedPosition > 0) {
                        player.seekTo(savedPosition)
                    }
                }
                
                // Auto-play based on setting
                player.playWhenReady = autoPlayVideos
                isPlaying = autoPlayVideos
            } else {
                lastLoadedVideoUri = null
                lastLoadedVideoIsSecure = false
                player.pause()
                player.clearMediaItems()
                isPlaying = false
            }
        }
    }
    
    // Save video position periodically while playing
    LaunchedEffect(currentlyViewedId, resumePlayback) {
        while (isActive && resumePlayback) {
            val currentItem = mediaItems.find { it.id == currentlyViewedId }
            if (currentItem?.isVideo == true && currentItem.uri.scheme != "secure" && isPlaying) {
                exoPlayer?.let { player ->
                    val position = player.currentPosition
                    val duration = player.duration
                    // Save position every 3 seconds if video is playing
                    if (position > 2000 && duration > 0 && position < duration - 3000) {
                        videoPositionDataStore.savePosition(currentItem.uri.toString(), position)
                    } else if (position >= duration - 3000 && duration > 0) {
                        // Video near end, clear saved position
                        videoPositionDataStore.clearPosition(currentItem.uri.toString())
                    }
                }
            }
            kotlinx.coroutines.delay(3000)
        }
    }
    
    var wasPlayingBeforeDrag by remember { mutableStateOf(false) }
    
    // Close progress for downward swipe (0f = not dragging, 1f = at threshold)
    val closeProgress by remember {
        derivedStateOf {
            if (gestureMode == GestureMode.VERTICAL_DOWN) {
                (abs(verticalOffset.value) / OverlayConstants.VERTICAL_CLOSE_THRESHOLD_PX).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }

    val isSheetOpen by remember { derivedStateOf { detailsPanelProgress.value > 0.01f } }

    // When delete confirmation is open, back gesture cancels confirmation only
    BackHandler(enabled = overlayState.isVisible && showDeleteConfirmation) {
        showDeleteConfirmation = false
        isRestoreConfirmation = false
    }

    // When sheet is open, back gesture closes sheet only
    BackHandler(enabled = overlayState.isVisible && isSheetOpen && !showDeleteConfirmation) {
        scope.launch {
            detailsPanelProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 1.0f,
                    stiffness = 300f
                )
            )
            showControls = true
        }
    }

    BackHandler(enabled = overlayState.isVisible && menuExpanded && !showDeleteConfirmation) {
        menuExpanded = false
    }

    // When sheet is closed, back gesture closes overlay with predictive back
    PredictiveBackHandler(enabled = overlayState.isVisible && !isSheetOpen && !showDeleteConfirmation && !menuExpanded) { progressFlow ->
        val wasPlaying = exoPlayer?.isPlaying == true
        try {
            exoPlayer?.pause() // Pause video during back gesture
            progressFlow.collect { backEvent ->
                predictiveBackProgress = backEvent.progress
            }
            // Swipe committed
            if (scale > OverlayConstants.MIN_ZOOM_SCALE || isZoomed) {
                scale = OverlayConstants.MIN_ZOOM_SCALE
                offsetX = 0f
                offsetY = 0f
                isZoomed = false
                resetZoomTrigger++
                predictiveBackProgress = 0f
            } else {
                isDismissing = true
                onDismiss()
                // Do not reset predictiveBackProgress here so the image doesn't jump back to full size before AnimatedVisibility exit transition
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Swipe cancelled
            predictiveBackProgress = 0f
            if (wasPlaying) exoPlayer?.play()
        }
    }

    val requestImageForIndex: (Int) -> Unit = { index ->
        mediaItems.getOrNull(index)?.takeIf { !it.isVideo }?.let { media ->
            val imageLoader = coil.Coil.imageLoader(context)
            imageLoader.enqueue(buildOverlayImageRequest(context, media, targetDecodeSize))
        }
    }

    val preloadNeighbors: (Int) -> Unit = preload@{ index ->
        val prevIndex = index - 1
        val nextIndex = index + 1

        val imageLoader = coil.Coil.imageLoader(context)
        mediaItems.getOrNull(prevIndex)?.takeIf { !it.isVideo }?.let { prev ->
            imageLoader.enqueue(buildOverlayImageRequest(context, prev, targetDecodeSize))
        }

        mediaItems.getOrNull(nextIndex)?.takeIf { !it.isVideo }?.let { next ->
            imageLoader.enqueue(buildOverlayImageRequest(context, next, targetDecodeSize))
        }
    }

    // Initialize state when overlay opens or target item changes
    LaunchedEffect(overlayState.isVisible, overlayState.selectedItemId, overlayState.mediaType) {
        if (overlayState.isVisible) {
            hasResolvedInitialIndex = false
            isDismissing = false
            barsRevealUnlocked = false
            showControls = false
            imageZIndex.snapTo(1f)  // Image on top during opening animation
            openingProgress = 0f
            scale = OverlayConstants.MIN_ZOOM_SCALE
            offsetX = 0f
            offsetY = 0f
            isZoomed = false
            resetZoomTrigger++
            gestureMode = GestureMode.NONE
            horizontalOffset.snapTo(0f)
            verticalOffset.snapTo(0f)
            detailsPanelProgress.snapTo(0f)
            requestImageForIndex(currentIndex)
            preloadNeighbors(currentIndex)
            // Scrim fades in starting immediately, peaks around when shared element lands
            openingProgress = 1f
            barsRevealUnlocked = true
            showControls = true
            imageZIndex.snapTo(0f)
        }
    }
    
    // Asynchronously resolve initial index when mediaItems loads
    LaunchedEffect(mediaItems, overlayState.selectedItemId, hasResolvedInitialIndex, overlayState.isVisible) {
        if (overlayState.isVisible && !hasResolvedInitialIndex && mediaItems.isNotEmpty()) {
            val targetId = overlayState.selectedItemId
            if (targetId != null) {
                val idx = mediaItems.indexOfFirst { it.id == targetId }
                if (idx >= 0) {
                    currentIndex = idx
                    hasResolvedInitialIndex = true
                } else {
                    currentIndex = overlayState.selectedIndex
                    hasResolvedInitialIndex = true
                }
            } else {
                currentIndex = overlayState.selectedIndex
                hasResolvedInitialIndex = true
            }
        }
    }
    


    // Current media item (use activeIndex for rendering to prevent blink)
    val currentItem = mediaItems.getOrNull(activeIndex)

    // Wide Color / Ultra HDR window color mode while viewing full-screen media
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

    var currentCapabilities by remember {
        mutableStateOf<com.prantiux.pixelgallery.media.PhotoCapabilities?>(null)
    }

    LaunchedEffect(currentItem?.id, isSecureMode) {
        isMotionPlaying = false
        currentCapabilities = null
        val item = currentItem
        currentCapabilities = if (item != null && !isSecureMode) {
            com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.inspectMediaCapabilities(context, item)
        } else {
            null
        }
    }
    
    // Action handlers (defined after currentItem)
    val shareItem: () -> Unit = {
        mediaItems.getOrNull(currentIndex)?.let { item ->
            if (isSecureMode || overlayState.mediaType == "secure" || item.uri.scheme == "secure") {
                return@let
            }
            viewModel.updateOverlaySelectedIndex(currentIndex, item.id)
            viewModel.openShareForItems(
                items = listOf(item),
                fromOverlay = true,
                heroItemId = item.id
            )
        }
    }
    
    var onAnimateToNextPage: (suspend () -> Unit)? by remember { mutableStateOf(null) }

    val beginFrozenRemoval: (Long) -> Unit = { itemId ->
        frozenMediaItems.clear()
        frozenMediaItems.addAll(mediaItems)
        isDeleting = true
        deletingItemId = itemId
    }

    val confirmRestoreItem: () -> Unit = {
        mediaItems.getOrNull(currentIndex)?.let { item ->
            scope.launch {
                // 1. Smoothly close confirmation popup first
                showDeleteConfirmation = false
                isRestoreConfirmation = false
                kotlinx.coroutines.delay(350)

                // 2. Smoothly shrink image using frozen list snapshot
                beginFrozenRemoval(item.id)
                kotlinx.coroutines.delay(320)

                // 3. Smoothly swipe to next image
                if (mediaItems.size > 1) {
                    onAnimateToNextPage?.invoke()
                    kotlinx.coroutines.delay(100)
                }

                // 4. Perform actual restore via ViewModel
                val onComplete: (Boolean) -> Unit = { success ->
                    try {
                        scope.launch {
                            val hadSingleItem = mediaItems.size <= 1
                            isDeleting = false
                            deletingItemId = null

                            if (success && hadSingleItem) {
                                onDismiss()
                            }
                            viewModel.exitTrashSelectionMode()
                        }
                    } catch (e: Throwable) {
                        android.util.Log.e("MediaOverlay", "Error in onComplete", e)
                    }
                }

                viewModel.restoreFromTrash(context, item, skipConfirmation = true, onComplete = onComplete)
            }
        }
    }

    val confirmDeleteItem: () -> Unit = {
        mediaItems.getOrNull(currentIndex)?.let { item ->
            scope.launch {
                // 1. Smoothly close confirmation popup first
                showDeleteConfirmation = false
                val wasRestore = isRestoreConfirmation
                isRestoreConfirmation = false
                kotlinx.coroutines.delay(250)

                val preActionSnapshot = mediaItems.toList()
                frozenMediaItems.clear()
                frozenMediaItems.addAll(preActionSnapshot)
                isDeleting = true

                val onComplete: (Boolean) -> Unit = { success ->
                    try {
                        scope.launch {
                            if (success) {
                                deletingItemId = item.id
                                kotlinx.coroutines.delay(300)

                                if (mediaItems.size > 1) {
                                    onAnimateToNextPage?.invoke()
                                    kotlinx.coroutines.delay(100)
                                }

                                val hadSingleItem = mediaItems.size <= 1
                                isDeleting = false
                                deletingItemId = null

                                if (hadSingleItem) {
                                    onDismiss()
                                }
                            } else {
                                isDeleting = false
                                deletingItemId = null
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

    val deleteItem: () -> Unit = {
        mediaItems.getOrNull(currentIndex)?.let { item ->
            scope.launch {
                val preActionSnapshot = mediaItems.toList()
                val onComplete: (Boolean) -> Unit = { success ->
                    try {
                        if (success) {
                            scope.launch {
                                frozenMediaItems.clear()
                                frozenMediaItems.addAll(preActionSnapshot)
                                isDeleting = true
                                deletingItemId = item.id
                                kotlinx.coroutines.delay(300)

                                if (mediaItems.size > 1) {
                                    onAnimateToNextPage?.invoke()
                                }

                                val hadSingleItem = mediaItems.size <= 1
                                isDeleting = false
                                deletingItemId = null

                                if (hadSingleItem) {
                                    onDismiss()
                                }
                            }
                        }
                    } catch (e: Throwable) {
                        android.util.Log.e("MediaOverlay", "Error in onComplete", e)
                    }
                }

                when {
                    isSecureMode -> showDeleteConfirmation = true
                    isTrashMode -> viewModel.permanentlyDelete(context, item, onComplete = onComplete)
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                        viewModel.deleteSingleMediaItem(context, item, skipConfirmation = false, onComplete = onComplete)
                    }
                    else -> showDeleteDialog = true
                }
            }
        }
    }
    
    // Restore from trash action (only for trash mode)
    val restoreItem: () -> Unit = {
        if (isTrashMode) {
            mediaItems.getOrNull(currentIndex)?.let { item ->
                scope.launch {
                    val preActionSnapshot = mediaItems.toList()
                    frozenMediaItems.clear()
                    frozenMediaItems.addAll(preActionSnapshot)
                    isDeleting = true
                    val onComplete: (Boolean) -> Unit = { success ->
                        if (success) {
                            scope.launch {
                                deletingItemId = item.id
                                
                                kotlinx.coroutines.delay(300)
                                onAnimateToNextPage?.invoke()
                                
                                val hadSingleItem = mediaItems.size <= 1
                                isDeleting = false
                                deletingItemId = null
                                
                                if (hadSingleItem) {
                                    onDismiss()
                                }
                            }
                        } else {
                            isDeleting = false
                            deletingItemId = null
                        }
                    }
                    viewModel.restoreFromTrash(context, item, onComplete = onComplete)
                }
            }
        }
    }
    
    val editItem: () -> Unit = {
        val currentItem = mediaItems.getOrNull(currentIndex)
        if (currentItem != null && !isSecureMode && currentItem.uri.scheme != "secure") {
            if (!currentItem.isVideo) {
                val intent = Intent(context, com.prantiux.pixelgallery.ui.screens.edit.editor.EditActivity::class.java).apply {
                    data = currentItem.uri
                }
                val options = androidx.core.app.ActivityOptionsCompat.makeCustomAnimation(
                    context,
                    com.prantiux.pixelgallery.R.anim.editor_enter,
                    com.prantiux.pixelgallery.R.anim.gallery_exit
                )
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                editLauncher.launch(intent, options)
            } else {
                showVideoExternalEditors = true
            }
        }
    }
    
    val setAsWallpaper: () -> Unit = {
        mediaItems.getOrNull(currentIndex)?.let { item ->
            if (item.isVideo) {
                showPillNotification("Cannot set video as wallpaper", FontIcons.Close, false)
                return@let
            }
            viewModel.openWallpaperSetter(
                context = context,
                uri = item.uri,
                mimeType = item.mimeType
            )
        }
    }
    
    val toggleFavorite: () -> Unit = {
        mediaItems.getOrNull(currentIndex)?.let { item ->
            // Haptic feedback
            view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
            
            // Toggle the favorite state
            val currentState = favoriteStates[item.id] ?: item.isFavorite
            val newState = !currentState
            favoriteStates[item.id] = newState
            
            // Persist to database via ViewModel
            viewModel.toggleFavorite(item.id, newState)
            
            // Show pill message
            showPillNotification(
                if (newState) "Added to favourites" else "Removed from favourites",
                if (newState) FontIcons.Favorite else FontIcons.FavoriteBorder,
                newState
            )
        }
    }
    
    // Double-tap zoom handler (images only)
    // Thumbnail bounds are captured in window coordinates, so we use them directly
    // without inset adjustment (they're already positioned relative to the window)

    val isNotSwipingDown by remember {
        derivedStateOf { verticalOffset.value <= 0f }
    }

    // In light theme, scrim transitions between surface color (controls visible)
    // and black (controls hidden) — matching Google Photos cinema mode behaviour.
    // In dark theme, scrim is always black.
    val isCurrentItemVideo = mediaItems.getOrNull(currentIndex)?.isVideo == true
    val scrimColor by animateColorAsState(
        targetValue = when {
            isDarkTheme || isCurrentItemVideo -> Color.Black
            showBars -> Color.White
            else -> Color.Black
        },
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "scrimColor"
    )

    // Controls visibility based on gesture
    // Hide bars when zoomed in
    LaunchedEffect(isZoomed) {
        if (isZoomed) {
            showBars = false
            showControls = false
        }
    }
    
    LaunchedEffect(isHoldingFor2x) {
        if (isHoldingFor2x) {
            showBars = false
            showControls = false
        }
    }


    val controlsVisible = barsRevealUnlocked && showControls && 
        showBars &&
        gestureMode != GestureMode.VERTICAL_UP &&
        !isDetailsOpen &&
        closeProgress == 0f

    // Protected UI zones where parent overlay gestures should not start.
    var topBarBounds by remember { mutableStateOf<Rect?>(null) }
    var bottomBarBounds by remember { mutableStateOf<Rect?>(null) }
    var videoControlsBounds by remember { mutableStateOf<Rect?>(null) }
    var isAnyVideoFullscreen by remember { mutableStateOf(false) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPosition by remember { mutableStateOf(Offset.Zero) }

    val latestTopBarBounds by rememberUpdatedState(topBarBounds)
    val latestBottomBarBounds by rememberUpdatedState(bottomBarBounds)
    val latestVideoControlsBounds by rememberUpdatedState(videoControlsBounds)
    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestIsAnyVideoFullscreen by rememberUpdatedState(isAnyVideoFullscreen)
    val latestIsCurrentItemVideo by rememberUpdatedState(currentItem?.isVideo == true)

    val morphProgress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(seekIndicatorState) {
        if (seekIndicatorState != null) {
            morphProgress.snapTo(0f)
            kotlinx.coroutines.delay(200) // Wait a bit for the enter animation so user can see the shape start as a square
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
            )
        }
    }
    
    val baseMorph = remember { Morph(MaterialShapes.Square, MaterialShapes.Arrow) }
    val leftMorphShape = remember {
        MorphPolygonShape(baseMorph, { morphProgress.value }, rotationDegrees = -90f)
    }
    val rightMorphShape = remember {
        MorphPolygonShape(baseMorph, { morphProgress.value }, rotationDegrees = 90f)
    }

    LaunchedEffect(showBars, showControls, isDetailsOpen, isDismissing) {
        if (!showBars || !showControls || isDetailsOpen || isDismissing) {
            topBarBounds = null
            bottomBarBounds = null
        }
    }

    LaunchedEffect(controlsVisible, currentItem?.isVideo) {
        if (!controlsVisible || currentItem?.isVideo != true) {
            videoControlsBounds = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Still capture tap for UI controls
                detectTapGestures(
                    onTap = { tapOffset ->
                        val inBlockedZone =
                            (latestTopBarBounds?.contains(tapOffset) == true) ||
                                (latestBottomBarBounds?.contains(tapOffset) == true) ||
                                (latestVideoControlsBounds?.contains(tapOffset) == true)

                        if (!inBlockedZone) {
                            if (!isDetailsOpen) {
                                showBars = !showBars
                                if (showBars) {
                                    lastInteractionTime = System.currentTimeMillis()
                                }
                                showControls = showBars
                            }
                        }
                    }
                )
            }
    ) {
        val pagerState = androidx.compose.foundation.pager.rememberPagerState(
            initialPage = activeIndex,
            pageCount = { mediaItems.size }
        )
        
        LaunchedEffect(pagerState, mediaItems.size) {
            onAnimateToNextPage = {
                if (mediaItems.size > 1) {
                    val nextIndex = if (pagerState.currentPage < mediaItems.size - 1) pagerState.currentPage + 1 else pagerState.currentPage - 1
                    pagerState.animateScrollToPage(nextIndex)
                }
            }
        }

        // Keep pagerState synchronized when currentIndex changes programmatically (e.g. edit completion, external navigation)
        LaunchedEffect(currentIndex, mediaItems.size) {
            if (currentIndex in 0 until mediaItems.size && pagerState.currentPage != currentIndex) {
                pagerState.scrollToPage(currentIndex)
            }
        }

        // Keep currentIndex synchronized with pagerState
        LaunchedEffect(pagerState.currentPage) {
            currentIndex = pagerState.currentPage
            currentlyViewedId = mediaItems.getOrNull(pagerState.currentPage)?.id
        }

        LaunchedEffect(pagerState.currentPage, hasResolvedInitialIndex, overlayState.isVisible) {
            if (overlayState.isVisible && hasResolvedInitialIndex) {
                preloadNeighbors(pagerState.currentPage)
            }
        }

        // Background scrim (drawn without triggering composition per drag frame)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = when {
                        isDismissing -> 0f
                        predictiveBackProgress > 0f -> 1f - predictiveBackProgress
                        gestureMode == GestureMode.VERTICAL_DOWN ->
                            1f - (abs(verticalOffset.value) / OverlayConstants.VERTICAL_CLOSE_THRESHOLD_PX).coerceIn(0f, 1f)
                        else -> animatedOpeningProgress
                    }.coerceIn(0f, 1f)
                    drawRect(scrimColor.copy(alpha = alpha))
                }
        )

        androidx.compose.foundation.pager.HorizontalPager(
            state = pagerState,
            key = { index -> mediaItems.getOrNull(index)?.id ?: index },
            userScrollEnabled = !showDeleteConfirmation && !isZoomed && !isDetailsOpen,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(imageZIndex.value)
                .swipe(
                    enabled = !isZoomed && !showDeleteConfirmation && !isDetailsOpen && !isVideoFullscreen,
                    onDragStart = {
                        scope.launch {
                            detailsPanelProgress.stop()
                            verticalOffset.stop()
                        }
                        wasPlayingBeforeDrag = exoPlayer?.isPlaying == true
                        exoPlayer?.pause() // Pause video on swipe down drag start
                    },
                    onDrag = { dragAmount ->
                        scope.launch {
                            if (detailsPanelProgress.value > 0f) {
                                val deltaProgress = dragAmount / (screenHeight * 0.5f)
                                detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                showControls = detailsPanelProgress.value < 0.1f
                            } else if (verticalOffset.value > 0f) {
                                // If already swiping down, all drag amounts affect verticalOffset
                                gestureMode = GestureMode.VERTICAL_DOWN
                                val newOffset = (verticalOffset.value + dragAmount).coerceAtLeast(0f)
                                verticalOffset.snapTo(newOffset)
                            } else if (dragAmount < 0 && swipeUpToDetails) {
                                // Start swiping up to details
                                val deltaProgress = dragAmount / (screenHeight * 0.5f)
                                detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                showControls = detailsPanelProgress.value < 0.1f
                            } else {
                                // Start swiping down to close
                                if (dragAmount > 0 && swipeDownToClose) {
                                    gestureMode = GestureMode.VERTICAL_DOWN
                                    val newOffset = (verticalOffset.value + dragAmount).coerceAtLeast(0f)
                                    verticalOffset.snapTo(newOffset)
                                }
                            }
                        }
                    },
                    onDragEnd = { velocity ->
                        scope.launch {
                            if (detailsPanelProgress.value > 0f) {
                                val shouldOpen = if (velocity < -800f) true 
                                                 else if (velocity > 800f) false
                                                 else detailsPanelProgress.value > 0.5f
                                
                                detailsPanelProgress.animateTo(
                                    targetValue = if (shouldOpen) 1f else 0f,
                                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f)
                                )
                                showControls = !shouldOpen
                            }
                            
                            if (verticalOffset.value > 0f) {
                                if (velocity > 800f || verticalOffset.value > OverlayConstants.VERTICAL_CLOSE_THRESHOLD_PX) {
                                    isDismissing = true
                                    onDismiss()
                                } else {
                                    // Launch animation concurrently so we can reset gestureMode cleanly
                                    launch {
                                        verticalOffset.animateTo(0f, androidx.compose.animation.core.spring())
                                        gestureMode = GestureMode.NONE
                                    }
                                    if (wasPlayingBeforeDrag) exoPlayer?.play()
                                }
                            } else {
                                gestureMode = GestureMode.NONE
                            }
                        }
                    }
                ),
            pageSpacing = 16.dp,
            beyondViewportPageCount = 1
        ) { page ->
            val pageItem = mediaItems.getOrNull(page) ?: return@HorizontalPager
            
            val deleteScale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (pageItem.id == deletingItemId) 0f else 1f,
                animationSpec = androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            )
            val deleteAlpha by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (pageItem.id == deletingItemId) 0f else 1f,
                animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)
            )
            
            if (pageItem.isVideo) {
                if (page == pagerState.currentPage) {
                    exoPlayer?.let { player ->
                        val videoZoomState = rememberZoomState()
                        val activeVideoSize = player.videoSize
                        val activeFormat = player.videoFormat
                        val (resolvedVideoWidth, resolvedVideoHeight) = when {
                            videoIntrinsicSize.width > 0f && videoIntrinsicSize.height > 0f -> {
                                videoIntrinsicSize.width to videoIntrinsicSize.height
                            }
                            activeVideoSize.width > 0 && activeVideoSize.height > 0 -> {
                                (activeVideoSize.width * activeVideoSize.pixelWidthHeightRatio) to activeVideoSize.height.toFloat()
                            }
                            activeFormat != null && activeFormat.width > 0 && activeFormat.height > 0 -> {
                                val swap = (activeFormat.rotationDegrees % 180) != 0
                                val w = (if (swap) activeFormat.height else activeFormat.width).toFloat()
                                val h = (if (swap) activeFormat.width else activeFormat.height).toFloat()
                                w to h
                            }
                            pageItem.width > 0 && pageItem.height > 0 -> {
                                pageItem.width.toFloat() to pageItem.height.toFloat()
                            }
                            else -> screenWidth to screenHeight
                        }
                        LaunchedEffect(resolvedVideoWidth, resolvedVideoHeight) {
                            if (resolvedVideoWidth > 0f && resolvedVideoHeight > 0f) {
                                videoZoomState.setContentSize(androidx.compose.ui.geometry.Size(resolvedVideoWidth, resolvedVideoHeight))
                            }
                        }
                        
                        LaunchedEffect(pagerState.currentPage, videoZoomState.scale) {
                            if (page == pagerState.currentPage) {
                                isZoomed = videoZoomState.scale > 1.0f
                            }
                        }
                        LaunchedEffect(resetZoomTrigger) {
                            if (resetZoomTrigger > 0 && page == pagerState.currentPage && videoZoomState.scale > 1.0f) {
                                videoZoomState.reset()
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val rawVideoWidth = resolvedVideoWidth
                            val rawVideoHeight = resolvedVideoHeight
                            val fitScale = kotlin.math.min(screenWidth / rawVideoWidth, screenHeight / rawVideoHeight)
                            val fittedWidthPx = rawVideoWidth * fitScale
                            val fittedHeightPx = rawVideoHeight * fitScale
                            val density = LocalDensity.current
                            val fittedWidthDp = with(density) { fittedWidthPx.toDp() }
                            val fittedHeightDp = with(density) { fittedHeightPx.toDp() }

                            val videoSharedMod = if (page == pagerState.currentPage && sharedTransitionScope != null && animatedVisibilityScope != null) {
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
                                    .size(fittedWidthDp, fittedHeightDp)
                                    .then(videoSharedMod)
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                        val detailsProgress = detailsPanelProgress.value.coerceIn(0f, 1f)
                                        
                                        val fillScale = kotlin.math.max(screenWidth / rawVideoWidth, screenHeight / rawVideoHeight)
                                        val detailsZoomTarget = (fillScale / fitScale).coerceAtLeast(1f)
                                        val detailsScale = 1f + (detailsZoomTarget - 1f) * detailsProgress

                                        if (page == pagerState.currentPage && detailsProgress > 0.01f) {
                                            val imageOffset = screenHeight * 0.25f * detailsProgress
                                            this.translationY = -imageOffset
                                            this.scaleX = detailsScale
                                            this.scaleY = detailsScale
                                        } else {
                                            this.translationY = verticalOffset.value
                                            if (verticalOffset.value > 0f) {
                                                val closeProgress = (verticalOffset.value / 400f).coerceIn(0f, 1f)
                                                this.scaleX = 1f - 0.25f * closeProgress
                                                this.scaleY = 1f - 0.25f * closeProgress
                                            }
                                            if (predictiveBackProgress > 0f) {
                                                val predScale = 1f - (predictiveBackProgress * 0.1f)
                                                this.scaleX *= predScale
                                                this.scaleY *= predScale
                                                this.shape = androidx.compose.foundation.shape.RoundedCornerShape((predictiveBackProgress * 32f).dp)
                                                this.clip = true
                                            }
                                        }
                                        
                                        this.scaleX *= deleteScale
                                        this.scaleY *= deleteScale
                                        this.alpha *= deleteAlpha
                                    }
                                    .zoomable(
                                        zoomState = videoZoomState,
                                        onTap = {
                                            if (!isDetailsOpen) {
                                                showBars = !showBars
                                                if (showBars) {
                                                    lastInteractionTime = System.currentTimeMillis()
                                                }
                                                showControls = showBars
                                            }
                                        },
                                        onDoubleTap = { position ->
                                            if (latestDoubleTapToZoom) {
                                                val targetScale = when (latestDoubleTapZoomLevel) {
                                                    "3x" -> 3f
                                                    "4x" -> 4f
                                                    "Fit" -> {
                                                        val fillScale = kotlin.math.max(screenWidth / rawVideoWidth, screenHeight / rawVideoHeight)
                                                        val ratio = fillScale / fitScale
                                                        if (ratio <= 1.05f) 2f else ratio
                                                    }
                                                    else -> 2f
                                                }
                                                videoZoomState.toggleScale(targetScale = targetScale, position = position)
                                            }
                                        }
                                    )
                            ) {
                                // Render thumbnail behind the video so it can gracefully scale/fade out during dismissal
                                // (PlayerView uses TextureView so transforms and Compose clips compose smoothly)
                                coil.compose.AsyncImage(
                                    model = buildOverlayImageRequest(
                                        context = context,
                                        item = pageItem,
                                        size = coil.size.Size(720, 720),
                                        useThumbPlaceholder = true
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                )
                                
                                AndroidView(
                                    factory = { ctx ->
                                        (LayoutInflater.from(ctx).inflate(
                                            com.prantiux.pixelgallery.R.layout.overlay_player_texture_view,
                                            null
                                        ) as androidx.media3.ui.PlayerView).apply {
                                            this.player = player
                                            useController = false
                                            controllerAutoShow = false
                                            clipToOutline = true
                                        }
                                    },
                                    update = { view ->
                                        if (view.player != player) {
                                            view.player = player
                                        }
                                        view.useController = false
                                        view.controllerAutoShow = false
                                        view.clipToOutline = true
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(if (isDismissing) 0f else 1f)
                                )
                            
                            val latestIsZoomed by rememberUpdatedState(isZoomed)
                            val handleSeekDoubleTap: (SeekIndicatorState) -> Unit = { direction ->
                                if (latestIsZoomed) {
                                    scope.launch { videoZoomState.reset() }
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    seekJob?.cancel()
                                    if (seekIndicatorState != direction) seekAmount = 0
                                    seekIndicatorState = direction
                                    if (direction == SeekIndicatorState.LEFT) {
                                        seekAmount -= 10
                                        val target = (player.currentPosition - 10000L).coerceAtLeast(0L)
                                        player.seekTo(target)
                                    } else {
                                        seekAmount += 10
                                        val maxPos = if (player.duration > 0L) player.duration else Long.MAX_VALUE
                                        val target = (player.currentPosition + 10000L).coerceAtMost(maxPos)
                                        player.seekTo(target)
                                    }
                                    seekJob = scope.launch {
                                        kotlinx.coroutines.delay(600)
                                        seekIndicatorState = null
                                        seekAmount = 0
                                    }
                                }
                            }
                            val handleSeekTap: () -> Unit = {
                                if (!isDetailsOpen) {
                                    showBars = !showBars
                                    if (showBars) {
                                        lastInteractionTime = System.currentTimeMillis()
                                    }
                                    showControls = showBars
                                }
                            }

                            // Left Seek Zone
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

                            // Right Seek Zone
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

                            // Center area for 2x speed (long press)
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
                                                    kotlinx.coroutines.delay(500)
                                                    barsWereVisibleOnHold = showBars && showControls
                                                    localHoldingFor2x = true
                                                    isHoldingFor2x = true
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
                                                                isHoldingFor2x = false
                                                                localHoldingFor2x = false
                                                                if (barsWereVisibleOnHold) {
                                                                    showBars = true
                                                                    showControls = true
                                                                }
                                                            }
                                                        }
                                                        if (event.changes.none { it.pressed }) {
                                                            up = true
                                                        }
                                                    }
                                                } finally {
                                                    holdJobLocal.cancel()
                                                    if (localHoldingFor2x || isHoldingFor2x) {
                                                        player.setPlaybackSpeed(1f)
                                                        isHoldingFor2x = false
                                                        if (localHoldingFor2x && barsWereVisibleOnHold) {
                                                            showBars = true
                                                            showControls = true
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                            )

                            // Seek Ripples
                            AnimatedVisibility(
                                visible = seekIndicatorState == SeekIndicatorState.LEFT,
                                enter = slideInHorizontally(animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)) { -it } + fadeIn(),
                                exit = slideOutHorizontally() { -it } + fadeOut(),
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
                                            text = "${abs(seekAmount)}s",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = seekIndicatorState == SeekIndicatorState.RIGHT,
                                enter = slideInHorizontally(animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)) { it } + fadeIn(),
                                exit = slideOutHorizontally() { it } + fadeOut(),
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
                                            text = "${abs(seekAmount)}s",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                            }

                            // 2x Speed Pill
                            AnimatedVisibility(
                                visible = isHoldingFor2x,
                                enter = slideInVertically(animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f)) { -it } + fadeIn(),
                                exit = slideOutVertically() { -it } + fadeOut(),
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp)
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.6f),
                                    shape = androidx.compose.foundation.shape.CircleShape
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
                        }
                    }
                }
            } else {
                    // Video Thumbnail
                    AsyncImage(
                        model = buildOverlayImageRequest(
                            context = context,
                            item = pageItem,
                            size = targetDecodeSize,
                            useThumbPlaceholder = true,
                            crossfade = true
                        ),
                        contentDescription = pageItem.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                // Image Page
                val zoomState = rememberZoomState()
                var imageIntrinsicSize by remember(pageItem.uri, pageItem.size) {
                    mutableStateOf(
                        if (pageItem.width > 0 && pageItem.height > 0) {
                            androidx.compose.ui.geometry.Size(pageItem.width.toFloat(), pageItem.height.toFloat())
                        } else {
                            androidx.compose.ui.geometry.Size.Zero
                        }
                    )
                }
                
                // Disable pager scrolling when zoomed in
                LaunchedEffect(pagerState.currentPage, zoomState.scale) {
                    if (page == pagerState.currentPage) {
                        isZoomed = zoomState.scale > 1.0f
                    }
                }
                LaunchedEffect(resetZoomTrigger) {
                    if (resetZoomTrigger > 0 && page == pagerState.currentPage && zoomState.scale > 1.0f) {
                        zoomState.reset()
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
                val fitScale = kotlin.math.min(screenWidth / rawImageWidth, screenHeight / rawImageHeight)
                val fittedWidthPx = rawImageWidth * fitScale
                val fittedHeightPx = rawImageHeight * fitScale
                val density = LocalDensity.current
                val fittedWidthDp = with(density) { fittedWidthPx.toDp() }
                val fittedHeightDp = with(density) { fittedHeightPx.toDp() }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val activeMotionFile = if (page == pagerState.currentPage && isMotionPlaying) {
                        currentCapabilities?.motionVideoFile
                    } else null

                    val imageSharedMod = if (page == pagerState.currentPage && sharedTransitionScope != null && animatedVisibilityScope != null) {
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
                            .size(fittedWidthDp, fittedHeightDp)
                            .then(imageSharedMod)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                val detailsProgress = detailsPanelProgress.value.coerceIn(0f, 1f)
                                
                                val fillScale = kotlin.math.max(screenWidth / rawImageWidth, screenHeight / rawImageHeight)
                                val detailsZoomTarget = (fillScale / fitScale).coerceAtLeast(1f)
                                val detailsScale = 1f + (detailsZoomTarget - 1f) * detailsProgress

                                if (page == pagerState.currentPage && detailsProgress > 0.01f) {
                                    val imageOffset = screenHeight * 0.25f * detailsProgress
                                    this.translationY = -imageOffset
                                    this.scaleX = detailsScale
                                    this.scaleY = detailsScale
                                } else {
                                    this.translationY = verticalOffset.value
                                    if (verticalOffset.value > 0f) {
                                        val closeProgress = (verticalOffset.value / 400f).coerceIn(0f, 1f)
                                        this.scaleX = 1f - 0.25f * closeProgress
                                        this.scaleY = 1f - 0.25f * closeProgress
                                    }
                                    if (predictiveBackProgress > 0f) {
                                        val predScale = 1f - (predictiveBackProgress * 0.1f)
                                        this.scaleX *= predScale
                                        this.scaleY *= predScale
                                        this.shape = androidx.compose.foundation.shape.RoundedCornerShape((predictiveBackProgress * 32f).dp)
                                        this.clip = true
                                    }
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
                                        showBars = !showBars
                                        if (showBars) {
                                            lastInteractionTime = System.currentTimeMillis()
                                        }
                                        showControls = showBars
                                    }
                                },
                                onDoubleTap = { position ->
                                    if (latestDoubleTapToZoom) {
                                        val targetScale = when (latestDoubleTapZoomLevel) {
                                            "3x" -> 3f
                                            "4x" -> 4f
                                            "Fit" -> {
                                                val fillScale = kotlin.math.max(screenWidth / rawImageWidth, screenHeight / rawImageHeight)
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
                        AsyncImage(
                            model = buildOverlayImageRequest(
                                context = context,
                                item = pageItem,
                                size = targetDecodeSize,
                                useThumbPlaceholder = true,
                                crossfade = true
                            ),
                            contentDescription = pageItem.displayName,
                            contentScale = ContentScale.Fit,
                            onSuccess = { state ->
                                imageIntrinsicSize = state.painter.intrinsicSize
                                zoomState.setContentSize(state.painter.intrinsicSize)
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (activeMotionFile != null && activeMotionFile.exists()) {
                            val motionPlayer = remember(activeMotionFile.absolutePath) {
                                val motionLoadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
                                    .setBufferDurationsMs(1000, 4000, 300, 600)
                                    .setTargetBufferBytes(4 * 1024 * 1024)
                                    .setPrioritizeTimeOverSizeThresholds(false)
                                    .build()
                                ExoPlayer.Builder(context)
                                    .setLoadControl(motionLoadControl)
                                    .build()
                                    .apply {
                                        repeatMode = Player.REPEAT_MODE_ONE
                                        volume = if (muteByDefault) 0f else 1f
                                        setMediaItem(ExoMediaItem.fromUri(android.net.Uri.fromFile(activeMotionFile)))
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
                                        com.prantiux.pixelgallery.R.layout.overlay_player_texture_view,
                                        null
                                    ) as PlayerView).apply {
                                        player = motionPlayer
                                        useController = false
                                        controllerAutoShow = false
                                    }
                                },
                                onRelease = { view ->
                                    view.player = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
        val detailsTopBarLayerVisible = isDetailsOpen && !isAnyVideoFullscreen

        if (detailsTopBarLayerVisible) {
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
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

        // Top header (animated) - hide during fullscreen
        AnimatedVisibility(
            visible = barsRevealUnlocked && showControls && showBars && !isAnyVideoFullscreen &&
                !isDetailsOpen && !isDismissing &&
                gestureMode != GestureMode.VERTICAL_DOWN &&
                isNotSwipingDown && predictiveBackProgress == 0f,
            enter = fadeIn(
                animationSpec = tween(
                    durationMillis = 200,
                    delayMillis = 0,
                    easing = FastOutSlowInEasing
                )
            ),
            exit = fadeOut(
                animationSpec = tween(
                    durationMillis = 120,
                    delayMillis = 30,
                    easing = FastOutLinearInEasing
                )
            ) + slideOutVertically(
                animationSpec = tween(
                    durationMillis = 140,
                    delayMillis = 30,
                    easing = FastOutLinearInEasing
                )
            ) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    // Fade out and slide up during downward swipe
                    alpha = 1f - closeProgress
                    translationY = -closeProgress * 100f
                }
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Background extends behind status bar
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
                            topBarBounds = coordinates.boundsInRoot()
                        }
                        .statusBarsPadding()  // Content respects status bar inset
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left side: Back button
                        IconButton(onClick = onDismiss) {
                            FontIcon(
                                unicode = FontIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Middle: Date/Time + capability badges
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            // Date + Time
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
                            val badgeTags = buildList {
                                val caps = currentCapabilities
                                if (caps?.isRaw == true) add("RAW")
                                if (caps?.isUltraHdr == true) add("Ultra HDR")
                                if (caps?.is4k == true) add("4K")
                                if (caps?.isBurst == true) add("Burst")
                            }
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

                        // Motion Photo playback toggle (0° -> 360° clockwise to play, 360° -> 0° anticlockwise to pause)
                        if (currentCapabilities?.motionVideoFile != null && currentItem?.isVideo == false) {
                            val motionRotation by animateFloatAsState(
                                targetValue = if (isMotionPlaying) 360f else 0f,
                                animationSpec = tween(
                                    durationMillis = 360,
                                    easing = FastOutSlowInEasing
                                ),
                                label = "motionIconRotation"
                            )
                            IconButton(
                                onClick = { isMotionPlaying = !isMotionPlaying },
                                modifier = Modifier.bounceScale(scaleDown = 0.85f)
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

                        // Right side: Favorite button (hidden in trash, secure, and external mode)
                        if (!isTrashMode && !isSecureMode && !isExternalMode) {
                            val isFavorited = currentItem?.let { favoriteStates[it.id] ?: it.isFavorite } ?: false

                            IconButton(
                                onClick = toggleFavorite,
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

        val confirmationProgress by animateFloatAsState(
            targetValue = if (showDeleteConfirmation) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
            label = "confirmationProgress"
        )

        val barTopCornerRadius by animateDpAsState(
            targetValue = if (showDeleteConfirmation) 28.dp else 0.dp,
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
            label = "barTopCornerRadius"
        )

        LaunchedEffect(showDeleteConfirmation) {
            if (showDeleteConfirmation) {
                menuExpanded = false
            }
        }

        LaunchedEffect(showControls) {
            if (!showControls) {
                menuExpanded = false
            }
        }

        LaunchedEffect(pagerState.currentPage) {
            menuExpanded = false
        }

        val tileBadgeColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        val tileBadgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer
        val wallpaperTitle = androidx.compose.ui.res.stringResource(com.prantiux.pixelgallery.R.string.set_as_wallpaper)

        val mediaOverlayMoreActions = remember(currentItem?.id, isSecureMode, isExternalMode, isTrashMode, tileBadgeColor, tileBadgeContentColor, wallpaperTitle) {
            buildList {
                if (!isSecureMode && !isExternalMode) {
                    add(
                        QuickActionTileItem(
                            id = "copy_to_album",
                            title = "Copy to album",
                            iconUnicode = FontIcons.Copy,
                            containerColor = tileBadgeColor,
                            contentColor = tileBadgeContentColor,
                            onClick = {
                                menuExpanded = false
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
                                menuExpanded = false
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
                                menuExpanded = false
                                setAsWallpaper()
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
                            menuExpanded = false
                            showControls = false
                            scope.launch {
                                detailsPanelProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(
                                        dampingRatio = 0.8f,
                                        stiffness = 380f
                                    )
                                )
                            }
                        }
                    )
                )
            }
        }

        val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val tilesContainerModifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = navBarInset + 60.dp + 12.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)

        ExpressiveQuickActionTiles(
            visible = menuExpanded && !showDeleteConfirmation && confirmationProgress <= 0.001f && showControls && showBars && !isDetailsOpen && !isDismissing,
            actions = mediaOverlayMoreActions,
            onDismiss = { menuExpanded = false },
            modifier = Modifier.zIndex(95f),
            containerModifier = tilesContainerModifier,
            containerColor = barColor,
            view = view
        )

        // Slight tint / touch catcher on media outside bottom bar to dismiss when tapping photo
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
                            view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                            showDeleteConfirmation = false
                            isRestoreConfirmation = false
                        }
                    )
            )
        }

        // Bottom controls (animated)
        AnimatedVisibility(
            visible = (barsRevealUnlocked && showControls && showBars && !isDetailsOpen &&
                !isDismissing && gestureMode != GestureMode.VERTICAL_DOWN &&
                isNotSwipingDown && predictiveBackProgress == 0f) || showDeleteConfirmation || confirmationProgress > 0.001f,
            enter = fadeIn(
                animationSpec = tween(
                    durationMillis = 160,
                    easing = FastOutSlowInEasing
                )
            ),
            exit = fadeOut(
                animationSpec = tween(
                    durationMillis = 120,
                    easing = FastOutLinearInEasing
                )
            ) + slideOutVertically(
                animationSpec = tween(
                    durationMillis = 140,
                    easing = FastOutLinearInEasing
                )
            ) { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(85f)
                .graphicsLayer {
                    // Fade out and slide down during downward swipe
                    alpha = 1f - closeProgress
                    translationY = closeProgress * 100f
                }
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Background extends behind navigation bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (latestIsCurrentItemVideo && !showDeleteConfirmation && confirmationProgress <= 0.001f) {
                                val vcHeight = (latestVideoControlsBounds?.height ?: 0f).coerceAtLeast(110.dp.toPx())
                                if (isZoomed) {
                                    // Zoomed in: single continuous gradient from top of video controls to bottom edge of screen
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
                                            topLeft = androidx.compose.ui.geometry.Offset(0f, -vcHeight),
                                            size = androidx.compose.ui.geometry.Size(size.width, totalHeight)
                                        )
                                    }
                                } else {
                                    // Normal (not zoomed): solid bottom bar + single smooth gradient behind video controls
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
                                            topLeft = androidx.compose.ui.geometry.Offset(0f, -vcHeight),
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
                                            topLeft = androidx.compose.ui.geometry.Offset(0f, -extraHeight),
                                            size = androidx.compose.ui.geometry.Size(size.width, totalHeight)
                                        )
                                    }
                                } else {
                                    if (barTopCornerRadius > 0.5.dp) {
                                        val radiusPx = barTopCornerRadius.toPx()
                                        val path = androidx.compose.ui.graphics.Path().apply {
                                            addRoundRect(
                                                androidx.compose.ui.geometry.RoundRect(
                                                    rect = androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, size),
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
                            bottomBarBounds = coordinates.boundsInRoot()
                        }
                        .navigationBarsPadding()  // Content respects navigation bar inset
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {} // Consume clicks within bottom bar
                            )
                    ) {
                        // Extra confirmation content (Icon & Text) that smoothly expands/contracts the bar height
                        // Height is directly driven by confirmationProgress via Modifier.layout so closing is
                        // the exact continuous reverse of opening, sliding downwards and fading out.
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

                        // Bottom action row: Icons part smoothly to the left/right while Split Buttons emerge from center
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
                            // Layer 1: Normal bottom bar icons (slide 2 left, 2 right)
                            if (confirmationProgress < 0.999f) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isTrashMode) {
                                        // Trash mode: Only Restore and Delete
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
                                                    isRestoreConfirmation = true
                                                    showDeleteConfirmation = true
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
                                                    isRestoreConfirmation = false
                                                    showDeleteConfirmation = true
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
                                        // Secure mode: Delete, Move out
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
                                                    isRestoreConfirmation = false
                                                    showDeleteConfirmation = true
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
                                                        viewModel.removeSingleFromSecureFolder(context, item) { success ->
                                                            if (success) {
                                                                scope.launch {
                                                                    frozenMediaItems.clear()
                                                                    frozenMediaItems.addAll(preActionSnapshot)
                                                                    isDeleting = true
                                                                    deletingItemId = item.id
                                                                    kotlinx.coroutines.delay(300)
                                                                    if (mediaItems.size > 1) {
                                                                        onAnimateToNextPage?.invoke()
                                                                        kotlinx.coroutines.delay(100)
                                                                    }
                                                                    val hadSingleItem = mediaItems.size <= 1
                                                                    isDeleting = false
                                                                    deletingItemId = null
                                                                    if (hadSingleItem) {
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
                                        // Normal mode: Edit -> Share -> Delete -> Hamburger Menu

                                        // 1. Edit (slide left)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .then(leftIconsModifier)
                                                .clickable(
                                                    enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = false, radius = 32.dp)
                                                ) { editItem() }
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

                                        // 2. Share (slide left)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .then(leftIconsModifier)
                                                .clickable(
                                                    enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = false, radius = 32.dp)
                                                ) { shareItem() }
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

                                        // 3. Delete (slide right; hidden for external non-MediaStore URIs)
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
                                                        view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                                        showDeleteConfirmation = true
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

                                        // 4. Hamburger / Close Menu (slide right, more options)
                                        Box(
                                            modifier = Modifier.then(rightIconsModifier)
                                        ) {
                                            val moreIconTint = MaterialTheme.colorScheme.onSurface
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .clickable(
                                                        enabled = !showDeleteConfirmation && confirmationProgress == 0f,
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = false, radius = 32.dp)
                                                    ) { menuExpanded = !menuExpanded }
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

                            // Layer 2: Split Buttons (Cancel & Delete) emerging from center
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
                                    // Cancel Button (left half of split)
                                    Surface(
                                        onClick = {
                                            view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                            showDeleteConfirmation = false
                                            isRestoreConfirmation = false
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

                                    // Confirm / Delete Button (right half of split)
                                    Surface(
                                        onClick = {
                                            view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                            if (isRestoreConfirmation) {
                                                confirmRestoreItem()
                                            } else {
                                                confirmDeleteItem()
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


        // Notification message pill (favorites, save as copy, replace, frame export)
        val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val pillTopPadding = if (controlsVisible && !isVideoFullscreen && topBarBounds != null) {
            with(density) { topBarBounds!!.height.toDp() + 16.dp }
        } else {
            statusBarTopPadding + 16.dp
        }
        AnimatedVisibility(
            visible = showNotificationPill,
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
                .padding(top = pillTopPadding)
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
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
                    val actionText = notificationActionLabel
                    val actionCallback = notificationAction
                    if (actionText != null && actionCallback != null) {
                        Surface(
                            onClick = {
                                showNotificationPill = false
                                actionCallback()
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
                                    text = actionText,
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
        
        // Custom video controls overlay (Placed here with higher zIndex to draw natively on top of the bottom bar)
        exoPlayer?.let { player ->
            if (currentItem?.isVideo == true) {
                AnimatedVisibility(
                    visible = controlsVisible && !isVideoFullscreen && !isDetailsOpen && predictiveBackProgress == 0f && !isDismissing && isNotSwipingDown && !showDeleteConfirmation && confirmationProgress <= 0.001f && !menuExpanded,
                    enter = fadeIn(animationSpec = tween(150)),
                    exit = fadeOut(animationSpec = tween(150)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(86f)
                ) {
                    val bottomBarHeightDp = with(LocalDensity.current) {
                        bottomBarBounds?.height?.toDp() ?: 0.dp
                    }
                    key(currentItem.id) {
                        CustomVideoControls(
                            exoPlayer = player,
                            mediaItem = currentItem,
                            isPlaying = isPlaying,
                            canExportFrame = !isTrashMode && currentItem.uri.scheme != "secure",
                            bottomPadding = bottomBarHeightDp,
                            onPlayPauseClick = {
                                if (player.isPlaying) {
                                    player.pause()
                                    isPlaying = false
                                } else {
                                    player.play()
                                    isPlaying = true
                                }
                            },
                            onFullscreenChange = { isFullscreen ->
                                isVideoFullscreen = isFullscreen
                                isAnyVideoFullscreen = isFullscreen
                            },
                            onControlsBoundsChanged = { bounds ->
                                videoControlsBounds = bounds
                            },
                            onInteraction = {
                                lastInteractionTime = System.currentTimeMillis()
                            },
                            onFrameExportResult = { savedUri ->
                                if (savedUri != null) {
                                    viewModel.refresh(context, showLoader = false, force = true)
                                    showPillNotificationWithAction(
                                        "Frame saved to gallery",
                                        FontIcons.Check,
                                        false,
                                        "View"
                                    ) {
                                        exoPlayer?.pause()
                                        isPlaying = false
                                        if (isVideoFullscreen) {
                                            isVideoFullscreen = false
                                            isAnyVideoFullscreen = false
                                        }
                                        val existingIdx = mediaItems.indexOfFirst { it.uri == savedUri }
                                        if (existingIdx >= 0) {
                                            currentIndex = existingIdx
                                            currentlyViewedId = mediaItems[existingIdx].id
                                        } else {
                                            pendingExportedFrameUri = savedUri
                                        }
                                    }
                                } else {
                                    showPillNotification(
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

        val hasSheetProgress by remember { derivedStateOf { detailsPanelProgress.value > 0f } }
        if (hasSheetProgress) {
            val sheetScrimColor = MaterialTheme.colorScheme.scrim
            var isDetailsEditing by remember(currentItem?.uri) { mutableStateOf(false) }
            val latestIsDetailsEditing by rememberUpdatedState(isDetailsEditing)
            val detailsExpandProgress = remember(currentItem?.uri) { androidx.compose.animation.core.Animatable(0f) }
            val editExpandTarget by animateFloatAsState(
                targetValue = if (isDetailsEditing) 1f else 0f,
                animationSpec = spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
                label = "detailsEditExpand"
            )
            val effectiveExpansion = maxOf(
                detailsExpandProgress.value.coerceIn(0f, 1f),
                editExpandTarget.coerceIn(0f, 1f)
            ).coerceIn(0f, 1f)
            val detailsTopCorner = (28.dp * (1f - effectiveExpansion)).coerceAtLeast(0.dp)
            val sheetHeightFraction = (0.55f + 0.45f * effectiveExpansion).coerceIn(0.55f, 1f)

            // Scrim — matches ModalBottomSheet scrim behavior (drawn without recomposing per frame)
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
                                        detailsPanelProgress.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 300f))
                                        showControls = true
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
                                        showControls = detailsPanelProgress.value < 0.1f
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
                                        detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f))
                                        showControls = !shouldOpen
                                    } else if (detailsExpandProgress.value in 0.001f..0.999f) {
                                        val shouldExpand = if (velocity < -600f) true
                                            else if (velocity > 600f) false
                                            else detailsExpandProgress.value > 0.35f
                                        detailsExpandProgress.animateTo(
                                            targetValue = if (shouldExpand) 1f else 0f,
                                            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 380f)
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
                            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                                if (latestIsDetailsEditing) return androidx.compose.ui.geometry.Offset.Zero
                                // Dragging/scrolling UP while sheet isn't full-screen expands it to full screen first
                                if (available.y < 0f && detailsPanelProgress.value > 0f) {
                                    if (detailsPanelProgress.value < 1f) {
                                        scope.launch {
                                            val deltaProgress = available.y / (screenHeight * 0.5f)
                                            detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                            showControls = detailsPanelProgress.value < 0.1f
                                        }
                                        return androidx.compose.ui.geometry.Offset(0f, available.y)
                                    }
                                    if (detailsExpandProgress.value < 1f) {
                                        scope.launch {
                                            val expandDelta = -available.y / (screenHeight * 0.45f)
                                            detailsExpandProgress.snapTo((detailsExpandProgress.value + expandDelta).coerceIn(0f, 1f))
                                        }
                                        return androidx.compose.ui.geometry.Offset(0f, available.y)
                                    }
                                }
                                if (available.y > 0f && detailsPanelProgress.value > 0f && detailsPanelProgress.value < 1f) {
                                    scope.launch {
                                        val deltaProgress = available.y / (screenHeight * 0.5f)
                                        detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                        showControls = detailsPanelProgress.value < 0.1f
                                    }
                                    return androidx.compose.ui.geometry.Offset(0f, available.y)
                                }
                                return androidx.compose.ui.geometry.Offset.Zero
                            }
                            
                            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                                if (latestIsDetailsEditing) return androidx.compose.ui.geometry.Offset.Zero
                                if (available.y > 0f && detailsPanelProgress.value > 0f) {
                                    if (detailsExpandProgress.value > 0f) {
                                        scope.launch {
                                            val collapseDelta = available.y / (screenHeight * 0.45f)
                                            detailsExpandProgress.snapTo((detailsExpandProgress.value - collapseDelta).coerceIn(0f, 1f))
                                        }
                                        return androidx.compose.ui.geometry.Offset(0f, available.y)
                                    }
                                    scope.launch {
                                        val deltaProgress = available.y / (screenHeight * 0.5f)
                                        detailsPanelProgress.snapTo((detailsPanelProgress.value - deltaProgress).coerceIn(0f, 1f))
                                        showControls = detailsPanelProgress.value < 0.1f
                                    }
                                    return androidx.compose.ui.geometry.Offset(0f, available.y)
                                }
                                return androidx.compose.ui.geometry.Offset.Zero
                            }

                            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                                if (latestIsDetailsEditing) return androidx.compose.ui.unit.Velocity.Zero
                                if (detailsPanelProgress.value > 0f && detailsPanelProgress.value < 1f) {
                                    val shouldOpen = if (available.y < -800f) true
                                        else if (available.y > 800f) false
                                        else detailsPanelProgress.value > 0.5f
                                    if (!shouldOpen) detailsExpandProgress.snapTo(0f)
                                    detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f))
                                    showControls = !shouldOpen
                                    return available
                                }
                                if (detailsExpandProgress.value > 0f && detailsExpandProgress.value < 1f) {
                                    val shouldExpand = if (available.y < -600f) true
                                        else if (available.y > 600f) false
                                        else detailsExpandProgress.value > 0.35f
                                    detailsExpandProgress.animateTo(
                                        targetValue = if (shouldExpand) 1f else 0f,
                                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 380f)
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
                                            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 380f)
                                        )
                                        return available
                                    }
                                    val shouldOpen = if (available.y < -800f) true
                                        else if (available.y > 800f) false
                                        else detailsPanelProgress.value > 0.5f
                                    detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f))
                                    showControls = !shouldOpen
                                    return available
                                }
                                return androidx.compose.ui.unit.Velocity.Zero
                            }
                        }
                    })
                    .pointerInput(Unit) {
                        detectTapGestures { } // Consume taps so they don't fall through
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
                    // Drag handle pill (interactive vertical drag to expand/collapse sheet)
                    AnimatedVisibility(visible = !isDetailsEditing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = androidx.compose.foundation.gestures.Orientation.Vertical,
                                    state = androidx.compose.foundation.gestures.rememberDraggableState { delta ->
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
                                                showControls = detailsPanelProgress.value < 0.1f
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
                                                detailsPanelProgress.animateTo(if (shouldOpen) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f))
                                                showControls = !shouldOpen
                                            } else if (detailsExpandProgress.value in 0.001f..0.999f) {
                                                val shouldExpand = if (velocity < -600f) true
                                                    else if (velocity > 600f) false
                                                    else detailsExpandProgress.value > 0.35f
                                                detailsExpandProgress.animateTo(
                                                    targetValue = if (shouldExpand) 1f else 0f,
                                                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 380f)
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                            .copy(alpha = 0.4f),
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
                                            animationSpec = spring(
                                                dampingRatio = 1.0f,
                                                stiffness = 300f
                                            )
                                        )
                                        showControls = true
                                    }
                                    setAsWallpaper()
                                }
                            }
                        )
                    }
                }
            }
        }

    }
    
    // Video External Editor Overlay
    if (showVideoExternalEditors) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showVideoExternalEditors = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            val currentItem = mediaItems.getOrNull(currentIndex)
            if (currentItem != null && currentItem.isVideo) {
                com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.ExternalEditor(
                    currentUri = currentItem.uri,
                    isVideo = true,
                    isSupportingPanel = false,
                    onDismiss = { showVideoExternalEditors = false }
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Delete confirmation dialog (only for older Android versions, not for trash)
    if (showDeleteDialog && Build.VERSION.SDK_INT < Build.VERSION_CODES.R && !isTrashMode) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete item?") },
            text = { Text("This item will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                        showDeleteDialog = false
                        mediaItems.getOrNull(currentIndex)?.let { item ->
                            viewModel.deleteSingleMediaItem(context, item, skipConfirmation = true) { success ->
                                if (success) {
                                    Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                                    if (mediaItems.size <= 1) {
                                        onDismiss()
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
                    view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                    showDeleteDialog = false 
                }) {
                    Text("Cancel")
                }
            }
        )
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

