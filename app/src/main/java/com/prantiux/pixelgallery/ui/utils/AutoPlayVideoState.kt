package com.prantiux.pixelgallery.ui.utils

import android.content.Context
import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

object GridVideoPlaybackCoordinator {
    private val _isOverlayActive = MutableStateFlow(false)
    val isOverlayActive: StateFlow<Boolean> = _isOverlayActive.asStateFlow()

    fun setOverlayActive(active: Boolean) {
        _isOverlayActive.value = active
        if (active) {
            GridVideoPlayerPool.pauseAndDetach()
        }
    }
}

/**
 * Single pooled ExoPlayer shared by inline grid video previews so scroll start/stop
 * never creates or calls ExoPlayer.release() on the main thread.
 */
object GridVideoPlayerPool {
    private var sharedPlayer: ExoPlayer? = null
    private var attachedTextureView: TextureView? = null
    private var activeListener: Player.Listener? = null
    private var activeUri: Uri? = null

    fun attachAndPlay(
        context: Context,
        uri: Uri,
        textureView: TextureView,
        onFirstFrame: () -> Unit,
        onPlaybackEnded: () -> Unit
    ): ExoPlayer {
        val player = sharedPlayer ?: run {
            val trackSelector = DefaultTrackSelector(context.applicationContext).apply {
                parameters = buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .setMaxVideoSize(720, 720)
                    .build()
            }
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(1000, 2500, 400, 800)
                .setTargetBufferBytes(2 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build()
            ExoPlayer.Builder(context.applicationContext)
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_OFF
                }
                .also { sharedPlayer = it }
        }

        activeListener?.let { player.removeListener(it) }
        if (attachedTextureView != null && attachedTextureView !== textureView) {
            player.clearVideoTextureView(attachedTextureView)
        }
        attachedTextureView = textureView

        fun updateMatrix() {
            val tv = attachedTextureView ?: return
            val videoSize = player.videoSize
            val format = player.videoFormat
            val dispW: Float
            val dispH: Float
            when {
                videoSize.width > 0 && videoSize.height > 0 -> {
                    dispW = videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio
                    dispH = videoSize.height.toFloat()
                }
                format != null && format.width > 0 && format.height > 0 -> {
                    val swap = (format.rotationDegrees % 180) != 0
                    dispW = (if (swap) format.height else format.width).toFloat()
                    dispH = (if (swap) format.width else format.height).toFloat()
                }
                else -> return
            }
            val viewWidth = tv.width.toFloat()
            val viewHeight = tv.height.toFloat()
            if (dispW <= 0f || dispH <= 0f || viewWidth <= 0f || viewHeight <= 0f) return
            val viewRatio = viewWidth / viewHeight
            val videoRatio = dispW / dispH
            val scaleX: Float
            val scaleY: Float
            if (videoRatio > viewRatio) {
                scaleX = videoRatio / viewRatio
                scaleY = 1f
            } else {
                scaleX = 1f
                scaleY = viewRatio / videoRatio
            }
            val matrix = Matrix()
            matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
            tv.setTransform(matrix)
        }

        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                updateMatrix()
                onFirstFrame()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onPlaybackEnded()
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                updateMatrix()
            }
        }
        activeListener = listener
        player.addListener(listener)
        player.setVideoTextureView(textureView)
        textureView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateMatrix() }

        if (activeUri != uri || player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
            activeUri = uri
            player.setMediaItem(ExoMediaItem.fromUri(uri))
            player.prepare()
        } else {
            updateMatrix()
            player.seekTo(player.currentPosition)
        }
        player.playWhenReady = true
        return player
    }

    fun detach(textureView: TextureView?) {
        val player = sharedPlayer ?: return
        if (textureView == null || attachedTextureView === textureView) {
            activeListener?.let { player.removeListener(it) }
            activeListener = null
            player.playWhenReady = false
            player.pause()
            if (attachedTextureView != null) {
                player.clearVideoTextureView(attachedTextureView)
                attachedTextureView = null
            }
        }
    }

    fun pauseAndDetach() {
        detach(attachedTextureView)
    }

    fun release() {
        val player = sharedPlayer ?: return
        activeListener?.let { player.removeListener(it) }
        activeListener = null
        attachedTextureView?.let { player.clearVideoTextureView(it) }
        attachedTextureView = null
        activeUri = null
        player.release()
        sharedPlayer = null
    }
}

@Composable
fun rememberAutoPlayVideoState(
    gridState: LazyGridState,
    isSelectionMode: Boolean = false,
    autoPlayEnabled: Boolean = true,
    itemCount: Int,
    getItemIsVideo: (index: Int) -> Boolean,
    getItemId: (index: Int) -> Long?
): AutoPlayVideoState {
    var playingMediaId by remember { mutableStateOf<Long?>(null) }
    var visibleVideoIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    val isOverlayActive by GridVideoPlaybackCoordinator.isOverlayActive.collectAsState()
    val effectiveAutoPlay = autoPlayEnabled && !isOverlayActive
    val latestGetIsVideo by rememberUpdatedState(getItemIsVideo)
    val latestGetId by rememberUpdatedState(getItemId)

    LaunchedEffect(gridState, isSelectionMode, effectiveAutoPlay) {
        if (!effectiveAutoPlay) {
            playingMediaId = null
            visibleVideoIds = emptyList()
            GridVideoPlayerPool.pauseAndDetach()
            return@LaunchedEffect
        }

        snapshotFlow {
            if (gridState.isScrollInProgress || isSelectionMode) {
                null
            } else {
                gridState.firstVisibleItemIndex to gridState.layoutInfo.visibleItemsInfo.size
            }
        }.collectLatest { scrollAnchor ->
            if (scrollAnchor == null) {
                playingMediaId = null
                visibleVideoIds = emptyList()
                GridVideoPlayerPool.pauseAndDetach()
                return@collectLatest
            }

            // Wait to ensure scrolling has definitively stopped
            delay(250)

            val layoutInfo = gridState.layoutInfo
            val topBound = layoutInfo.beforeContentPadding
            val bottomBound = layoutInfo.viewportSize.height - layoutInfo.afterContentPadding

            val visibleVideos = layoutInfo.visibleItemsInfo.filter { itemInfo ->
                val itemTop = itemInfo.offset.y
                val itemBottom = itemTop + itemInfo.size.height
                val itemHeight = itemInfo.size.height

                val visibleTop = kotlin.math.max(topBound, itemTop)
                val visibleBottom = kotlin.math.min(bottomBound, itemBottom)
                val visibleHeight = kotlin.math.max(0, visibleBottom - visibleTop)

                val isMostlyVisible = itemHeight > 0 && visibleHeight >= itemHeight * 0.7f
                isMostlyVisible && latestGetIsVideo(itemInfo.index)
            }.sortedBy { it.offset.y }

            val newVisibleVideoIds = visibleVideos.mapNotNull { itemInfo ->
                latestGetId(itemInfo.index)
            }

            visibleVideoIds = newVisibleVideoIds
            if (playingMediaId !in newVisibleVideoIds) {
                playingMediaId = newVisibleVideoIds.firstOrNull()
            }
        }
    }

    return remember(playingMediaId, visibleVideoIds) {
        AutoPlayVideoState(
            playingMediaId = playingMediaId,
            visibleVideoIds = visibleVideoIds,
            onPlaybackComplete = { completedId ->
                val currentIndex = visibleVideoIds.indexOf(completedId)
                if (currentIndex != -1 && visibleVideoIds.isNotEmpty()) {
                    val nextIndex = (currentIndex + 1) % visibleVideoIds.size
                    playingMediaId = visibleVideoIds[nextIndex]
                }
            }
        )
    }
}

class AutoPlayVideoState(
    val playingMediaId: Long?,
    val visibleVideoIds: List<Long>,
    val onPlaybackComplete: (Long) -> Unit
)
