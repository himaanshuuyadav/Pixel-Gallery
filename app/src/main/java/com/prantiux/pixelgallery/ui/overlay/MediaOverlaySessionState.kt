@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.prantiux.pixelgallery.ui.overlay

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.toPath
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.graphics.shapes.Morph
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import com.prantiux.pixelgallery.data.SecureMediaRepository
import com.prantiux.pixelgallery.data.SecureVaultCrypto
import com.prantiux.pixelgallery.data.VideoPositionDataStore
import com.prantiux.pixelgallery.media.PhotoCapabilities
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.components.ThumbnailMemoryKeyRegistry
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal enum class GestureMode {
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
        size: ComposeSize,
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

        matrix.postTranslate(-bounds.left, -bounds.top)

        val scaleX = size.width / bounds.width()
        val scaleY = size.height / bounds.height()
        val scale = minOf(scaleX, scaleY)
        matrix.postScale(scale, scale)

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

internal fun buildOverlayImageRequest(
    context: Context,
    item: MediaItem,
    size: Size,
    useThumbPlaceholder: Boolean = false,
    crossfade: Boolean = false
): ImageRequest {
    val isSecure = item.uri.scheme == "secure"
    return ImageRequest.Builder(context)
        .data(item.uri)
        .size(size)
        .apply {
            if (isSecure) {
                val epoch = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionEpoch()
                val securePreviewKey = if (item.isVideo) {
                    "secure_${epoch}_video_thumb_${item.uri}_${item.size}_${size.width}_${size.height}"
                } else {
                    "secure_${epoch}_full_${item.uri}_${item.size}_${size.width}_${size.height}"
                }
                memoryCachePolicy(CachePolicy.ENABLED)
                memoryCacheKey(securePreviewKey)
                diskCachePolicy(CachePolicy.DISABLED)
                networkCachePolicy(CachePolicy.DISABLED)
                if (useThumbPlaceholder) {
                    com.prantiux.pixelgallery.ui.components.SecureThumbnailMemoryKeyRegistry.get(item.id)
                        ?.takeIf { it.startsWith("secure_${epoch}_") }
                        ?.let { placeholderMemoryCacheKey(it) }
                }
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
                    val thumbKey = ThumbnailMemoryKeyRegistry.get(item.id)
                        ?: "${item.uri}_${item.size}_thumb_v4"
                    placeholderMemoryCacheKey(thumbKey)
                }
            }
            if (crossfade) {
                crossfade(true)
            }
        }
        .build()
}

/**
 * Cohesive Compose snapshot-backed state holder for MediaOverlayImpl so sub-composables share
 * mutable state and animatables without blowing up Dalvik register pressure in MediaOverlayImpl.
 */
@Stable
internal class OverlaySessionState(initialIndex: Int) {
    var isDeleting by mutableStateOf(false)
    var deletingItemId by mutableStateOf<Long?>(null)
    val frozenMediaItems = mutableStateListOf<MediaItem>()

    var currentIndex by mutableIntStateOf(initialIndex)
    var hasResolvedInitialIndex by mutableStateOf(false)
    var currentlyViewedId by mutableStateOf<Long?>(null)
    var pendingEditTargetId by mutableStateOf<Long?>(null)

    var showNotificationPill by mutableStateOf(false)
    var notificationEventId by mutableLongStateOf(0L)
    var notificationMessage by mutableStateOf("")
    var notificationIcon by mutableStateOf(FontIcons.Favorite)
    var notificationIconFilled by mutableStateOf(true)
    var notificationActionLabel by mutableStateOf<String?>(null)
    var notificationAction by mutableStateOf<(() -> Unit)?>(null)
    var pendingExportedFrameUri by mutableStateOf<Uri?>(null)

    var scale by mutableFloatStateOf(OverlayConstants.MIN_ZOOM_SCALE)
    var offsetX by mutableFloatStateOf(0f)
    var offsetY by mutableFloatStateOf(0f)

    var exoPlayer by mutableStateOf<ExoPlayer?>(null)
    var isPlaying by mutableStateOf(false)
    var isVideoFirstFrameRendered by mutableStateOf(false)
    var isMotionPlaying by mutableStateOf(false)
    var showVideoExternalEditors by mutableStateOf(false)

    var videoIntrinsicSize by mutableStateOf(ComposeSize.Zero)
    var isHoldingFor2x by mutableStateOf(false)
    var isZoomed by mutableStateOf(false)
    var resetZoomTrigger by mutableIntStateOf(0)
    var animateResetZoomTrigger by mutableIntStateOf(0)

    var lastLoadedVideoId by mutableStateOf<Long?>(null)
    var lastLoadedVideoUri by mutableStateOf<Uri?>(null)
    var lastLoadedVideoIsSecure by mutableStateOf(false)

    var seekIndicatorState by mutableStateOf<SeekIndicatorState?>(null)
    var seekAmount by mutableIntStateOf(0)
    var seekJob by mutableStateOf<Job?>(null)

    val favoriteStates = mutableStateMapOf<Long, Boolean>()
    var wasPlayingBeforeDrag by mutableStateOf(false)

    var showDeleteDialog by mutableStateOf(false)
    var showDeleteConfirmation by mutableStateOf(false)
    var isRestoreConfirmation by mutableStateOf(false)

    var gestureMode by mutableStateOf(GestureMode.NONE)
    val horizontalOffset = Animatable(0f)
    val verticalOffset = Animatable(0f)
    val detailsPanelProgress = Animatable(0f)
    var sheetDragEpoch by mutableIntStateOf(0)
    var isNavigating by mutableStateOf(false)

    var showControls by mutableStateOf(true)
    var showBars by mutableStateOf(true)
    var lastInteractionTime by mutableLongStateOf(System.currentTimeMillis())

    var isDismissing by mutableStateOf(false)
    val predictiveBackAnim = Animatable(0f)
    var predictiveBackSwipeEdge by mutableIntStateOf(0)

    val predictiveBackProgress: Float
        get() = predictiveBackAnim.value

    var isVideoFullscreen by mutableStateOf(false)
    var menuExpanded by mutableStateOf(false)
    var isAnyVideoFullscreen by mutableStateOf(false)

    var topBarBounds by mutableStateOf<Rect?>(null)
    var bottomBarBounds by mutableStateOf<Rect?>(null)
    var videoControlsBounds by mutableStateOf<Rect?>(null)

    val capabilitiesByKey = mutableStateMapOf<String, PhotoCapabilities>()

    fun resolveCapabilities(item: MediaItem?, isSecureMode: Boolean): PhotoCapabilities? {
        if (item == null || isSecureMode) return null
        val key = com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.cacheKeyFor(item)
        return capabilitiesByKey[key]
            ?: com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.getCachedCapabilities(item)
    }

    fun storeCapabilities(item: MediaItem, caps: PhotoCapabilities) {
        capabilitiesByKey[com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.cacheKeyFor(item)] = caps
    }
    var onAnimateToNextPage by mutableStateOf<(suspend () -> Unit)?>(null)
    var isVideoOpeningSettled by mutableStateOf(true)
    var isOpeningTransitionSettled by mutableStateOf(true)
    var startedWithSingleFallback by mutableStateOf(false)
    var awaitingFullListResolution by mutableStateOf(false)

    fun showPillNotificationWithAction(
        msg: String,
        icon: String,
        filled: Boolean,
        actionLabel: String?,
        onAction: (() -> Unit)?
    ) {
        notificationMessage = msg
        notificationIcon = icon
        notificationIconFilled = filled
        notificationActionLabel = actionLabel
        notificationAction = onAction
        notificationEventId += 1L
        showNotificationPill = true
    }

    fun showPillNotification(msg: String, icon: String, filled: Boolean) {
        showPillNotificationWithAction(msg, icon, filled, null, null)
    }
}

@Composable
internal fun OverlayExoPlayerEffects(
    state: OverlaySessionState,
    context: Context,
    view: android.view.View,
    mediaItems: List<MediaItem>,
    keepScreenOn: Boolean,
    autoPlayVideos: Boolean,
    resumePlayback: Boolean,
    loopVideos: Boolean,
    muteByDefault: Boolean,
    videoPositionDataStore: VideoPositionDataStore,
    overlayAudioAttributes: AudioAttributes,
    secureRepository: SecureMediaRepository
) {
    DisposableEffect(keepScreenOn, state.isPlaying, state.currentlyViewedId) {
        val window = (view.context as? Activity)?.window
        val isVideo = mediaItems.find { it.id == state.currentlyViewedId }?.isVideo == true
        if (window != null && keepScreenOn && isVideo && state.isPlaying) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(context) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(3000, 12000, 1000, 2000)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        val player = ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setAudioAttributes(overlayAudioAttributes, !muteByDefault)
            .build()
            .apply {
                setSeekParameters(SeekParameters.EXACT)
                repeatMode = if (loopVideos) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                volume = if (muteByDefault) 0f else 1f

                addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            state.videoIntrinsicSize = ComposeSize(
                                videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio,
                                videoSize.height.toFloat()
                            )
                        }
                    }

                    override fun onRenderedFirstFrame() {
                        state.isVideoFirstFrameRendered = true
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        state.isPlaying = playing
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            state.isPlaying = false
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        state.isPlaying = false
                        android.util.Log.e("MediaOverlay", "ExoPlayer playback error: ${error.errorCodeName}", error)
                    }
                })
            }
        state.exoPlayer = player
        onDispose {
            val savedUri = state.lastLoadedVideoUri
            val savedIsSecure = state.lastLoadedVideoIsSecure
            val pos = player.currentPosition
            val dur = player.duration
            if (savedUri != null && !savedIsSecure && resumePlayback) {
                CoroutineScope(Dispatchers.IO + NonCancellable).launch {
                    if (pos > 2000L && dur > 0L && pos < dur - 3000L) {
                        videoPositionDataStore.savePosition(savedUri.toString(), pos)
                    } else if (dur > 0L && pos >= dur - 3000L) {
                        videoPositionDataStore.clearPosition(savedUri.toString())
                    }
                }
            }
            player.release()
            state.exoPlayer = null
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                secureRepository.clearTempPlaybackCache()
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                state.exoPlayer?.pause()
                state.isPlaying = false
                state.isMotionPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(loopVideos) {
        state.exoPlayer?.repeatMode = if (loopVideos) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(muteByDefault) {
        state.exoPlayer?.let { player ->
            player.volume = if (muteByDefault) 0f else 1f
            player.setAudioAttributes(overlayAudioAttributes, !muteByDefault)
        }
    }

    LaunchedEffect(state.exoPlayer, state.currentlyViewedId, autoPlayVideos, resumePlayback) {
        val player = state.exoPlayer ?: return@LaunchedEffect
        val itemChanged = state.currentlyViewedId != state.lastLoadedVideoId
        if (itemChanged) {
            state.isVideoFirstFrameRendered = false
            state.videoIntrinsicSize = ComposeSize.Zero
            state.seekJob?.cancel()
            state.seekJob = null
            state.seekIndicatorState = null
            state.seekAmount = 0
            if (state.isHoldingFor2x) {
                player.setPlaybackSpeed(1f)
                state.isHoldingFor2x = false
            }
            val previousUri = state.lastLoadedVideoUri
            if (previousUri != null && !state.lastLoadedVideoIsSecure && resumePlayback) {
                val position = player.currentPosition
                val duration = player.duration
                if (position > 2000 && duration > 0 && position < duration - 3000) {
                    videoPositionDataStore.savePosition(previousUri.toString(), position)
                } else if (position >= duration - 3000 && duration > 0) {
                    videoPositionDataStore.clearPosition(previousUri.toString())
                }
            }
        }

        val currentItem = mediaItems.find { it.id == state.currentlyViewedId }
        if (currentItem?.isVideo == true) {
            if (!itemChanged && state.lastLoadedVideoUri == currentItem.uri) {
                player.playWhenReady = autoPlayVideos
                return@LaunchedEffect
            }
            val isCurrentSecure = currentItem.uri.scheme == "secure"
            val playbackUri = if (isCurrentSecure) {
                val pin = SecureMediaRepository.getSessionPin()
                val tempFile = try {
                    secureRepository.decryptToTempPlaybackFile(currentItem, pin)
                } finally {
                    SecureVaultCrypto.zeroChars(pin)
                }
                tempFile?.let { Uri.fromFile(it) }
            } else {
                currentItem.uri
            }

            if (playbackUri == null) {
                state.lastLoadedVideoId = state.currentlyViewedId
                state.lastLoadedVideoUri = null
                state.lastLoadedVideoIsSecure = false
                state.isVideoFirstFrameRendered = false
                player.pause()
                player.clearMediaItems()
                state.isPlaying = false
                Toast.makeText(context, "Unable to decrypt secure video", Toast.LENGTH_SHORT).show()
                return@LaunchedEffect
            }

            val savedPosition = if (resumePlayback && !isCurrentSecure) {
                val saved = videoPositionDataStore.getPosition(currentItem.uri.toString())
                if (saved > 2000L && (currentItem.duration <= 0L || saved < currentItem.duration - 2500L)) {
                    saved
                } else 0L
            } else 0L

            state.lastLoadedVideoId = currentItem.id
            state.lastLoadedVideoUri = currentItem.uri
            state.lastLoadedVideoIsSecure = isCurrentSecure
            state.isVideoFirstFrameRendered = false
            val mediaItem = ExoMediaItem.fromUri(playbackUri)
            if (savedPosition > 0L) {
                player.setMediaItem(mediaItem, savedPosition)
            } else {
                player.setMediaItem(mediaItem)
            }
            player.prepare()
            player.playWhenReady = autoPlayVideos
        } else {
            state.lastLoadedVideoId = state.currentlyViewedId
            state.lastLoadedVideoUri = null
            state.lastLoadedVideoIsSecure = false
            state.isVideoFirstFrameRendered = false
            player.pause()
            player.clearMediaItems()
            state.isPlaying = false
        }
    }

    LaunchedEffect(state.currentlyViewedId, resumePlayback) {
        while (isActive && resumePlayback) {
            val currentItem = mediaItems.find { it.id == state.currentlyViewedId }
            if (currentItem?.isVideo == true && currentItem.uri.scheme != "secure" && state.isPlaying) {
                state.exoPlayer?.let { player ->
                    val position = player.currentPosition
                    val duration = player.duration
                    if (position > 2000 && duration > 0 && position < duration - 3000) {
                        videoPositionDataStore.savePosition(currentItem.uri.toString(), position)
                    } else if (position >= duration - 3000 && duration > 0) {
                        videoPositionDataStore.clearPosition(currentItem.uri.toString())
                    }
                }
            }
            delay(3000)
        }
    }
}

@Composable
internal fun OverlayBackHandlers(
    state: OverlaySessionState,
    overlayState: MediaViewModel.MediaOverlayState,
    isSheetOpen: Boolean,
    activeItemIsVideo: Boolean,
    scope: CoroutineScope,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = overlayState.isVisible && state.showDeleteConfirmation) {
        state.showDeleteConfirmation = false
        state.isRestoreConfirmation = false
    }

    BackHandler(enabled = overlayState.isVisible && isSheetOpen && !state.showDeleteConfirmation) {
        scope.launch {
            state.sheetDragEpoch++
            state.detailsPanelProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 300f)
            )
            state.showControls = true
        }
    }

    BackHandler(enabled = overlayState.isVisible && state.menuExpanded && !state.showDeleteConfirmation) {
        state.menuExpanded = false
    }

    BackHandler(
        enabled = overlayState.isVisible &&
            (state.isZoomed || state.scale > OverlayConstants.MIN_ZOOM_SCALE) &&
            !isSheetOpen && !state.showDeleteConfirmation && !state.menuExpanded
    ) {
        state.scale = OverlayConstants.MIN_ZOOM_SCALE
        state.offsetX = 0f
        state.offsetY = 0f
        if (activeItemIsVideo) {
            state.isZoomed = false
            state.resetZoomTrigger++
        } else {
            state.animateResetZoomTrigger++
        }
        scope.launch { state.predictiveBackAnim.snapTo(0f) }
    }

    PredictiveBackHandler(
        enabled = overlayState.isVisible &&
            !state.isZoomed &&
            state.scale <= OverlayConstants.MIN_ZOOM_SCALE &&
            !isSheetOpen && !state.showDeleteConfirmation && !state.menuExpanded
    ) { progressFlow ->
        val wasPlaying = state.exoPlayer?.isPlaying == true
        try {
            state.exoPlayer?.pause()
            progressFlow.collect { backEvent ->
                state.predictiveBackSwipeEdge = backEvent.swipeEdge
                state.predictiveBackAnim.snapTo(backEvent.progress)
            }
            state.exoPlayer?.pause()
            state.isDismissing = true
            onDismiss()
        } catch (e: CancellationException) {
            if (!state.isDismissing && overlayState.isVisible) {
                scope.launch {
                    state.predictiveBackAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
            if (wasPlaying) state.exoPlayer?.play()
        }
    }
}
