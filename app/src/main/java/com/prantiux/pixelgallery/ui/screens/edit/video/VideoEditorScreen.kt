package com.prantiux.pixelgallery.ui.screens.edit.video

import android.net.Uri
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.ui.components.ContainedExpressiveLoadingIndicator
import com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.CropScrubber
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.LocalAnimatedVisibilityScope
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.LocalSharedTransitionScope
import com.prantiux.pixelgallery.ui.utils.bounceClick
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VideoEditorScreen(
    sourceUri: Uri,
    viewModel: VideoEditViewModel,
    onClose: () -> Unit,
    onSaveCopy: () -> Unit,
    onReplaceOriginal: () -> Unit,
    onOpenExternalEditor: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val sourceMeta by viewModel.sourceMeta.collectAsState()
    val filmstrip by viewModel.filmstripThumbnails.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()
    val exportConfig by viewModel.exportConfig.collectAsState()
    val isExporting by viewModel.isExporting.collectAsState()
    val exportProgress by viewModel.exportProgress.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val canOverride by viewModel.canOverride.collectAsState()
    val isWaitingForBake by viewModel.isWaitingForBake.collectAsState()
    val bakeProgress by viewModel.bakeProgress.collectAsState()
    val bakedPreviewUri by viewModel.bakedPreviewUri.collectAsState()
    val bakedPreviewKey by viewModel.bakedPreviewKey.collectAsState()
    val committedVisualVersion by viewModel.committedVisualVersion.collectAsState()

    var activeTab by remember { mutableStateOf(VideoEditorTab.TRIM) }
    var activeScrubber by remember { mutableStateOf<VideoScrubberTarget?>(null) }
    var scrubberBeforeSnapshot by remember { mutableStateOf<VideoEditSnapshot?>(null) }
    var selectedTextId by remember { mutableStateOf<Long?>(null) }

    var isCropMode by remember { mutableStateOf(false) }
    var cropBeforeSnapshot by remember { mutableStateOf<VideoEditSnapshot?>(null) }
    var showCropGrid by remember { mutableStateOf(true) }
    var showAspectMenu by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(false) }
    var isFirstFrameReady by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var isComparing by remember { mutableStateOf(false) }
    var isPreviewMuted by remember(sourceUri) { mutableStateOf(false) }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }
    var showExportSettings by remember { mutableStateOf(false) }
    var editingTextTarget by remember { mutableStateOf<VideoTextOverlayItem?>(null) }
    var showAddTextDialog by remember { mutableStateOf(false) }

    // Persistent live GPU grade parameter holder for instant 120fps paused AGSL preview
    val liveGradeParams = remember(sourceUri) { LiveVideoGradeParams() }

    // Still-frame GPU overlay state: while paused, dragging Adjust/Filter/Effect sliders updates a
    // frozen ungraded frame at 120fps via AGSL RuntimeShader with ZERO ExoPlayer seeks or jitter!
    var pausedRawFrame by remember(sourceUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var pausedRawFramePosMs by remember(sourceUri) { mutableLongStateOf(-1L) }
    var pausedGradeActive by remember(sourceUri) { mutableStateOf(false) }
    var playerViewRef by remember(sourceUri) { mutableStateOf<PlayerView?>(null) }
    var pausedGradeVersion by remember(sourceUri) { mutableIntStateOf(0) }
    var isScrubbingTimeline by remember(sourceUri) { mutableStateOf(false) }
    var loadedPlayerUri by remember(sourceUri) { mutableStateOf(sourceUri) }

    val cancelCropMode: () -> Unit = {
        cropBeforeSnapshot?.let { prev -> viewModel.updatePreviewOnly { prev } }
        cropBeforeSnapshot = null
        isCropMode = false
        showAspectMenu = false
    }

    val commitCropMode: () -> Unit = {
        cropBeforeSnapshot?.let { prev -> viewModel.commitPreCapturedSnapshot(prev) }
        cropBeforeSnapshot = null
        isCropMode = false
        showAspectMenu = false
    }

    val cancelScrubber: () -> Unit = {
        scrubberBeforeSnapshot?.let { prev ->
            liveGradeParams.updateFrom(prev, sourceMeta)
            viewModel.updatePreviewOnly { prev }
            if (!isPlaying && isFirstFrameReady) {
                pausedGradeActive = true
                pausedGradeVersion++
            }
        }
        scrubberBeforeSnapshot = null
        activeScrubber = null
    }

    val commitScrubber: () -> Unit = {
        scrubberBeforeSnapshot?.let { prev ->
            viewModel.commitPreCapturedSnapshot(prev)
        }
        scrubberBeforeSnapshot = null
        activeScrubber = null
    }

    val handleBack: () -> Unit = {
        when {
            isExporting -> viewModel.cancelExport()
            isWaitingForBake -> viewModel.cancelWaitingForBake()
            isCropMode -> cancelCropMode()
            activeScrubber != null -> cancelScrubber()
            viewModel.hasUnsavedChanges -> showDiscardDialog = true
            else -> onClose()
        }
    }
    BackHandler(onBack = handleBack)

    // Event-driven exact-frame seek dispatcher: always keeps only the newest target and fires the
    // next exact seek the instant the previous frame finishes decoding (zero blind delay, zero queue lag).
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    var isSeekInFlight by remember(sourceUri) { mutableStateOf(false) }
    var pendingSeekTargetMs by remember(sourceUri) { mutableStateOf<Long?>(null) }
    val dispatchNextSeekRef = remember(sourceUri) { mutableStateOf<((Long) -> Unit)?>(null) }
    val seekFallbackReset = remember(sourceUri) {
        Runnable {
            isSeekInFlight = false
            val next = pendingSeekTargetMs
            pendingSeekTargetMs = null
            if (next != null) {
                dispatchNextSeekRef.value?.invoke(next)
            }
        }
    }

    // Primary video preview ExoPlayer — pure native hardware playback (ZERO live GlEffect lag!).
    // Visual edits run via AGSL PausedFrameGradeOverlay while paused, and bake into a fast cached 720p MP4 on Play.
    val exoPlayer = remember(sourceUri) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    isFirstFrameReady = true
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY && isSeekInFlight) {
                        mainHandler.removeCallbacks(seekFallbackReset)
                        isSeekInFlight = false
                        val next = pendingSeekTargetMs
                        pendingSeekTargetMs = null
                        if (next != null) {
                            dispatchNextSeekRef.value?.invoke(next)
                        }
                    }
                }
            })
            setSeekParameters(SeekParameters.EXACT)
            setMediaItem(MediaItem.fromUri(sourceUri))
            prepare()
            playWhenReady = false
        }
    }

    val requestExactSeek: (Long) -> Unit = remember(exoPlayer, mainHandler) {
        { targetMs ->
            val safeTarget = targetMs.coerceAtLeast(0L)
            if (isSeekInFlight) {
                pendingSeekTargetMs = safeTarget
            } else {
                isSeekInFlight = true
                exoPlayer.setSeekParameters(SeekParameters.EXACT)
                exoPlayer.seekTo(safeTarget)
                mainHandler.removeCallbacks(seekFallbackReset)
                mainHandler.postDelayed(seekFallbackReset, 95L)
            }
        }
    }
    dispatchNextSeekRef.value = requestExactSeek

    // Lazy secondary music preview player (allocated only when user attaches a music track)
    var musicPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
                musicPlayer?.pause()
                isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            mainHandler.removeCallbacks(seekFallbackReset)
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
            musicPlayer?.release()
        }
    }

    // Pause live preview during export so decoder hardware isn't contended
    LaunchedEffect(isExporting) {
        if (isExporting) {
            exoPlayer.pause()
            musicPlayer?.pause()
            isPlaying = false
        }
    }

    val safeSourceMeta = sourceMeta ?: VideoSourceMetadata(
        uri = sourceUri,
        displayName = "",
        mimeType = "video/mp4",
        width = 1080,
        height = 1920,
        durationMs = snapshot.trimEndMs.coerceAtLeast(1000L),
        bitrateBps = 8_000_000L,
        fps = 30,
        fileSizeBytes = 0L,
        hasAudio = true
    )

    // Apply throttled video effects (only once sourceMeta has loaded and not redundant on first frame)
    val previewEffectSnapshot = remember(snapshot, isCropMode, isComparing) {
        if (isComparing) VideoEditSnapshot(
            trimStartMs = snapshot.trimStartMs,
            trimEndMs = snapshot.trimEndMs,
            crop = VideoCropSpec(),
            adjustments = VideoAdjustValues(),
            filter = VideoFilterPreset.NONE,
            filterIntensity = 1f,
            effects = VideoEffectsValues(),
            motion = VideoMotionPreset.NONE,
            motionIntensity = 1f,
            speed = 1f,
            preserveAudioPitch = true,
            audio = VideoAudioSettings(),
            textOverlays = emptyList()
        ) else if (isCropMode) {
            snapshot.copy(crop = snapshot.crop.copy(left = 0f, top = 0f, right = 1f, bottom = 1f))
        } else {
            snapshot
        }
    }

    // Conflated non-cancelling channel so continuous drags never starve ExoPlayer seeks
    val trimSeekChannel = remember(sourceUri) { Channel<Long>(Channel.CONFLATED) }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestFirstFrameReady by rememberUpdatedState(isFirstFrameReady)
    val latestCurrentPosMs by rememberUpdatedState(currentPosMs)
    val latestDurationMs by rememberUpdatedState(safeSourceMeta.durationMs)

    // Lock exact paused ungraded frame so tab switches, tool opens & ticks NEVER jump or double-grade frames
    LaunchedEffect(sourceUri, isPlaying, isScrubbingTimeline, pausedGradeActive, currentPosMs, loadedPlayerUri) {
        if (isPlaying || isScrubbingTimeline) {
            pausedGradeActive = false
            return@LaunchedEffect
        }
        if (pausedGradeActive && (pausedRawFrame == null || kotlin.math.abs(pausedRawFramePosMs - currentPosMs) > 20L)) {
            val targetPos = currentPosMs.coerceIn(0L, safeSourceMeta.durationMs)
            // When playing the ungraded sourceUri, grab the instant pixel-identical TextureView bitmap.
            // When playing a baked preview, decode from sourceUri so AGSL never double-grades the frame.
            val tvBitmap = if (loadedPlayerUri == sourceUri) {
                (playerViewRef?.videoSurfaceView as? android.view.TextureView)
                    ?.takeIf { it.isAvailable && it.width > 0 && it.height > 0 }
                    ?.let { runCatching { it.bitmap }.getOrNull() }
            } else {
                null
            }
            if (tvBitmap != null) {
                pausedRawFrame = tvBitmap
                pausedRawFramePosMs = targetPos
            } else {
                val decoded = decodeRawFrameAtPosition(context, sourceUri, targetPos, maxDimensionPx = 1080)
                if (decoded != null) {
                    pausedRawFrame = decoded
                    pausedRawFramePosMs = targetPos
                }
            }
        }
    }

    // Persistent exact-frame seek loop for smooth sub-second trimming & playhead scrubbing
    LaunchedEffect(exoPlayer, trimSeekChannel) {
        for (targetMs in trimSeekChannel) {
            val dur = latestDurationMs.coerceAtLeast(1L)
            requestExactSeek(targetMs.coerceIn(0L, dur))
        }
    }

    // Update live GPU color/adjust/filter/effect uniforms instantly (zero GL graph rebuild, zero ExoPlayer seek!).
    // Keyed strictly on visual grading parameters so Audio / Speed / Text changes never touch video frames.
    val visualGradeKey = remember(
        previewEffectSnapshot.adjustments,
        previewEffectSnapshot.filter,
        previewEffectSnapshot.filterIntensity,
        previewEffectSnapshot.effects,
        isComparing
    ) {
        if (isComparing) "compare"
        else "${previewEffectSnapshot.adjustments}|${previewEffectSnapshot.filter}|${previewEffectSnapshot.filterIntensity}|${previewEffectSnapshot.effects}"
    }
    var lastVisualGradeKey by remember(sourceUri) { mutableStateOf("") }
    LaunchedEffect(visualGradeKey, sourceMeta, isComparing) {
        if (isComparing) {
            liveGradeParams.reset()
        } else {
            liveGradeParams.updateFrom(previewEffectSnapshot, sourceMeta)
        }
        if (visualGradeKey != lastVisualGradeKey) {
            val hadPrevious = lastVisualGradeKey.isNotEmpty()
            lastVisualGradeKey = visualGradeKey
            if (hadPrevious && !isPlaying && isFirstFrameReady) {
                pausedGradeActive = true
                pausedGradeVersion++
            }
        }
    }

    // Live GlEffect removed from ExoPlayer — baked 720p preview gives 100% lag-free native playback.
    LaunchedEffect(isComparing) {
        if (isComparing && loadedPlayerUri != sourceUri) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            exoPlayer.pause()
            isPlaying = false
            exoPlayer.setMediaItem(MediaItem.fromUri(sourceUri), pos)
            exoPlayer.prepare()
            loadedPlayerUri = sourceUri
        }
    }

    // Instant live speed, pitch preservation & volume (Trim mute is preview-only!)
    LaunchedEffect(snapshot.speed, snapshot.preserveAudioPitch, snapshot.audio.videoVolume, isPreviewMuted, isComparing) {
        val speed = if (isComparing) 1f else snapshot.speed
        val pitch = if (isComparing || snapshot.preserveAudioPitch) 1f else speed
        exoPlayer.playbackParameters = androidx.media3.common.PlaybackParameters(speed, pitch)
        exoPlayer.volume = when {
            isPreviewMuted -> 0f
            isComparing -> 1f
            else -> snapshot.audio.videoVolume.coerceIn(0f, 1f)
        }
    }

    // Prepare music track lazily when attached/removed
    LaunchedEffect(snapshot.audio.musicUri) {
        val uri = snapshot.audio.musicUri
        if (uri == null) {
            musicPlayer?.stop()
            musicPlayer?.clearMediaItems()
        } else {
            val mp = musicPlayer ?: ExoPlayer.Builder(context).build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
            }.also { musicPlayer = it }
            mp.setMediaItem(MediaItem.fromUri(uri))
            mp.prepare()
        }
    }

    LaunchedEffect(
        snapshot.audio.musicVolume,
        snapshot.audio.autoDuckMusic,
        snapshot.audio.videoVolume,
        snapshot.speed,
        isComparing
    ) {
        val duckFactor = if (snapshot.audio.autoDuckMusic && snapshot.audio.videoVolume > 0.1f) 0.45f else 1f
        musicPlayer?.volume = if (isComparing) 0f else (snapshot.audio.musicVolume * duckFactor).coerceIn(0f, 1f)
        musicPlayer?.setPlaybackSpeed(if (isComparing) 1f else snapshot.speed)
    }

    // Playhead polling & trim-window looping
    val latestSnapshot by rememberUpdatedState(snapshot)

    // Silently pre-bake visual edits in the background whenever the user commits (tick/filter/undo/redo/reset)
    LaunchedEffect(committedVisualVersion) {
        if (committedVisualVersion <= 0) return@LaunchedEffect
        delay(120)
        viewModel.bakePreviewInBackground(context, latestSnapshot)
    }

    LaunchedEffect(isPlaying, latestSnapshot.trimStartMs, latestSnapshot.trimEndMs) {
        while (isPlaying) {
            val pos = exoPlayer.currentPosition
            val start = latestSnapshot.trimStartMs
            val end = latestSnapshot.trimEndMs
            if (pos < start - 80L || pos >= end) {
                exoPlayer.seekTo(start)
                if (latestSnapshot.audio.musicUri != null) {
                    musicPlayer?.seekTo(latestSnapshot.audio.musicOffsetMs)
                }
                currentPosMs = start
            } else {
                currentPosMs = pos
            }
            delay(55)
        }
    }

    val pauseAndFreeze: () -> Unit = {
        val wasPlaying = isPlaying || exoPlayer.isPlaying || exoPlayer.playWhenReady
        exoPlayer.pause()
        musicPlayer?.pause()
        isPlaying = false
        if (wasPlaying && isFirstFrameReady) {
            val frozenPos = exoPlayer.currentPosition.coerceIn(snapshot.trimStartMs, snapshot.trimEndMs)
            currentPosMs = frozenPos
            if (loadedPlayerUri == sourceUri) {
                val tvBitmap = (playerViewRef?.videoSurfaceView as? android.view.TextureView)
                    ?.takeIf { it.isAvailable && it.width > 0 && it.height > 0 }
                    ?.let { runCatching { it.bitmap }.getOrNull() }
                if (tvBitmap != null) {
                    pausedRawFrame = tvBitmap
                    pausedRawFramePosMs = frozenPos
                }
            }
            pausedGradeActive = true
            pausedGradeVersion++
        }
    }

    val startNativePlayback: (Uri) -> Unit = { targetUri ->
        val start = snapshot.trimStartMs
        val end = snapshot.trimEndMs
        val resumePos = exoPlayer.currentPosition.let { if (it in start until end) it else start }
        exoPlayer.setSeekParameters(SeekParameters.DEFAULT)
        if (loadedPlayerUri != targetUri) {
            exoPlayer.setMediaItem(MediaItem.fromUri(targetUri), resumePos)
            exoPlayer.prepare()
            loadedPlayerUri = targetUri
        } else if (exoPlayer.currentPosition !in start until end) {
            exoPlayer.seekTo(start)
        }
        val relPos = (resumePos - start).coerceAtLeast(0L) + snapshot.audio.musicOffsetMs
        if (snapshot.audio.musicUri != null) {
            musicPlayer?.seekTo(relPos)
            musicPlayer?.play()
        }
        pausedGradeActive = false
        exoPlayer.play()
        isPlaying = true
    }

    val togglePlay: () -> Unit = {
        if (isWaitingForBake) {
            viewModel.cancelWaitingForBake()
        } else if (isPlaying) {
            pauseAndFreeze()
        } else if (isComparing || !viewModel.hasVisualGradeOrMotion(snapshot)) {
            startNativePlayback(sourceUri)
        } else {
            val desiredKey = viewModel.computeVisualBakeKey(snapshot)
            val cached = bakedPreviewUri
            if (bakedPreviewKey == desiredKey && cached != null) {
                startNativePlayback(cached)
            } else {
                pauseAndFreeze()
                viewModel.bakePreviewIfNeeded(
                    context = context,
                    snap = snapshot,
                    onReady = { readyUri ->
                        startNativePlayback(readyUri)
                    },
                    onError = { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
    val latestTogglePlay by rememberUpdatedState(togglePlay)

    val scrubTo: (Long, Boolean) -> Unit = { ms, isDragging ->
        val clamped = ms.coerceIn(snapshot.trimStartMs, snapshot.trimEndMs)
        isScrubbingTimeline = isDragging
        if (isDragging) {
            pausedGradeActive = false
        } else {
            pausedRawFramePosMs = -1L
        }
        currentPosMs = clamped
        requestExactSeek(clamped)
        if (!isDragging && snapshot.audio.musicUri != null) {
            musicPlayer?.seekTo((clamped - snapshot.trimStartMs).coerceAtLeast(0L) + snapshot.audio.musicOffsetMs)
        }
    }

    val grabFrame: () -> Unit = {
        val pos = exoPlayer.currentPosition.coerceIn(0L, safeSourceMeta.durationMs.coerceAtLeast(1L))
        viewModel.grabStillFrame(context, pos) { saved ->
            Toast.makeText(
                context,
                if (saved != null) "Still frame saved" else "Failed to capture frame",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // 1. Top App Bar (matches Photo Editor — no separate Crop toggle button!)
            VideoEditorTopBar(
                canUndo = canUndo,
                canRedo = canRedo,
                canSave = viewModel.hasUnsavedChanges,
                canOverride = canOverride,
                isComparing = isComparing,
                onClose = handleBack,
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                onCompareChanged = { isComparing = it },
                onOpenExportSettings = { showExportSettings = true },
                onResetAll = {
                    activeScrubber = null
                    scrubberBeforeSnapshot = null
                    isCropMode = false
                    cropBeforeSnapshot = null
                    viewModel.resetAllEdits()
                },
                onOpenExternalEditor = onOpenExternalEditor,
                onSaveCopy = onSaveCopy,
                onReplaceRequested = { showReplaceDialog = true }
            )

            // Fixed-height crop toolbar slot so opening any detail scrubber shifts the preview by 0px
            val cropBarAlpha by animateFloatAsState(
                targetValue = if (activeScrubber == null) 1f else 0f,
                animationSpec = tween(140),
                label = "cropToolbarAlpha"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .graphicsLayer { alpha = cropBarAlpha },
                contentAlignment = Alignment.Center
            ) {
                if (cropBarAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showCropGrid = !showCropGrid },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (showCropGrid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (showCropGrid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        ),
                        shape = CircleShape
                    ) {
                        FontIcon(FontIcons.GridOn, "Toggle grid", size = 20.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Crop / Adjust Frame button to re-open full uncropped frame anytime
                        IconButton(
                            onClick = {
                                if (!isCropMode) {
                                    cropBeforeSnapshot = snapshot
                                    isCropMode = true
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (isCropMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (isCropMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape
                        ) {
                            FontIcon(FontIcons.Crop, "Crop frame", size = 20.sp)
                        }

                        Box {
                            IconButton(
                                onClick = { showAspectMenu = true },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = CircleShape
                            ) {
                                FontIcon(FontIcons.AspectRatio, "Aspect ratio", size = 20.sp)
                            }
                            DropdownMenu(expanded = showAspectMenu, onDismissRequest = { showAspectMenu = false }) {
                                VideoAspectPreset.entries.forEach { preset ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(preset.label)
                                                if (snapshot.crop.aspectPreset == preset) {
                                                    FontIcon(FontIcons.Check, null, size = 16.sp)
                                                }
                                            }
                                        },
                                        onClick = {
                                            showAspectMenu = false
                                            if (!isCropMode) {
                                                cropBeforeSnapshot = snapshot
                                                isCropMode = true
                                            }
                                            val swap = (snapshot.crop.rotationDegrees % 180) != 0
                                            val srcW = if (swap) safeSourceMeta.height else safeSourceMeta.width
                                            val srcH = if (swap) safeSourceMeta.width else safeSourceMeta.height
                                            viewModel.updatePreviewOnly { s ->
                                                s.copy(crop = applyAspectPreset(s.crop, preset, srcW, srcH))
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (!isCropMode) {
                                    cropBeforeSnapshot = snapshot
                                    isCropMode = true
                                }
                                viewModel.updatePreviewOnly { s -> s.copy(crop = s.crop.copy(flipHorizontal = !s.crop.flipHorizontal)) }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (snapshot.crop.flipHorizontal) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (snapshot.crop.flipHorizontal) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape
                        ) {
                            FontIcon(FontIcons.Flip, "Flip horizontal", size = 20.sp)
                        }

                        IconButton(
                            onClick = {
                                if (!isCropMode) {
                                    cropBeforeSnapshot = snapshot
                                    isCropMode = true
                                }
                                viewModel.updatePreviewOnly { s -> s.copy(crop = s.crop.copy(flipVertical = !s.crop.flipVertical)) }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (snapshot.crop.flipVertical) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (snapshot.crop.flipVertical) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape
                        ) {
                            FontIcon(
                                unicode = FontIcons.Flip,
                                contentDescription = "Flip vertical",
                                size = 20.sp,
                                modifier = Modifier.rotate(90f)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (!isCropMode) {
                                    cropBeforeSnapshot = snapshot
                                    isCropMode = true
                                }
                                viewModel.updatePreviewOnly { s ->
                                    s.copy(crop = s.crop.copy(rotationDegrees = (s.crop.rotationDegrees + 90) % 360))
                                }
                                if (!isPlaying && isFirstFrameReady) {
                                    pausedGradeActive = true
                                    pausedGradeVersion++
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape
                        ) {
                            FontIcon(FontIcons.RotateRight, "Rotate 90 degrees", size = 20.sp)
                        }
                    }
                }
                }
            }

            // 2. Main Video Preview Canvas
            // - Active Crop Mode (isCropMode == true): full uncropped video + VideoCropOverlay (handles, scrim, grid)
            // - Viewing Mode (isCropMode == false): exact cropped region ONLY, filling stage cleanly with no overlay
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                val metaLoaded = sourceMeta != null
                if (metaLoaded) {
                    var isDraggingCropOnStage by remember { mutableStateOf(false) }
                    val useFullStage = (isCropMode || isDraggingCropOnStage) && !isComparing
                    val activeCrop = if (isComparing) VideoCropSpec() else snapshot.crop
                    val (postRotW, postRotH) = VideoCropMath.displaySize(
                        safeSourceMeta.width,
                        safeSourceMeta.height,
                        activeCrop.rotationDegrees
                    )
                    val swap = (activeCrop.rotationDegrees % 180) != 0
                    val stageAspect = if (useFullStage) {
                        VideoCropMath.fullDisplayAspect(
                            safeSourceMeta.width,
                            safeSourceMeta.height,
                            activeCrop.rotationDegrees
                        )
                    } else {
                        VideoCropMath.croppedDisplayAspect(
                            safeSourceMeta.width,
                            safeSourceMeta.height,
                            activeCrop
                        )
                    }
                    val straightenAutoZoom = if (isComparing) 1f else {
                        VideoCropMath.straightenAutoZoom(postRotW, postRotH, activeCrop.straightenDegrees)
                    }

                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        val containerRatio = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
                        val stageW = if (stageAspect > containerRatio) maxWidth else maxHeight * stageAspect
                        val stageH = if (stageAspect > containerRatio) maxWidth / stageAspect else maxHeight

                        val cropWFrac = if (useFullStage) 1f else (activeCrop.right - activeCrop.left).coerceIn(0.05f, 1f)
                        val cropHFrac = if (useFullStage) 1f else (activeCrop.bottom - activeCrop.top).coerceIn(0.05f, 1f)
                        val fullW = stageW / cropWFrac
                        val fullH = stageH / cropHFrac

                        val playerLayoutW = if (swap) fullH else fullW
                        val playerLayoutH = if (swap) fullW else fullH

                        val shiftXPx = if (useFullStage || isComparing) 0f else {
                            val cropCenterX = (activeCrop.left + activeCrop.right) * 0.5f
                            with(density) { ((0.5f - cropCenterX) * fullW.toPx()) }
                        }
                        val shiftYPx = if (useFullStage || isComparing) 0f else {
                            val cropCenterY = (activeCrop.top + activeCrop.bottom) * 0.5f
                            with(density) { ((0.5f - cropCenterY) * fullH.toPx()) }
                        }

                        Box(
                            modifier = Modifier
                                .requiredSize(stageW, stageH)
                                .then(
                                    if (!isCropMode && activeTab != VideoEditorTab.TRIM || isComparing) {
                                        Modifier.pointerInput(activeTab, isCropMode) {
                                            detectTapGestures(onTap = {
                                                if (activeTab == VideoEditorTab.TEXT && !isCropMode) selectedTextId = null
                                                else latestTogglePlay()
                                            })
                                        }
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Inner clipped box keeps video tight inside stage bounds while crop handles/shadows bleed freely outside
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                                    .clipToBounds(),
                                contentAlignment = Alignment.Center
                            ) {
                            AndroidView(
                                factory = { ctx ->
                                    (LayoutInflater.from(ctx).inflate(
                                        R.layout.overlay_player_texture_view,
                                        null
                                    ) as PlayerView).apply {
                                        useController = false
                                        controllerAutoShow = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                        setKeepContentOnPlayerReset(true)
                                        player = exoPlayer
                                        playerViewRef = this
                                    }
                                },
                                update = { view ->
                                    if (view.player !== exoPlayer) view.player = exoPlayer
                                    if (playerViewRef !== view) playerViewRef = view
                                },
                                onRelease = { view ->
                                    if (playerViewRef === view) playerViewRef = null
                                    view.player = null
                                },
                                modifier = Modifier
                                    .requiredSize(playerLayoutW, playerLayoutH)
                                    .graphicsLayer {
                                        translationX = shiftXPx
                                        translationY = shiftYPx
                                        rotationZ = activeCrop.rotationDegrees + activeCrop.straightenDegrees
                                        scaleX = (if (activeCrop.flipHorizontal) -1f else 1f) * straightenAutoZoom
                                        scaleY = (if (activeCrop.flipVertical) -1f else 1f) * straightenAutoZoom
                                    }
                            )

                            val frozenBitmap = pausedRawFrame
                            if (!isPlaying && !isScrubbingTimeline && pausedGradeActive && frozenBitmap != null) {
                                PausedFrameGradeOverlay(
                                    frameBitmap = frozenBitmap,
                                    gradeParams = liveGradeParams,
                                    gradeVersion = pausedGradeVersion,
                                    positionMs = currentPosMs,
                                    modifier = Modifier
                                        .requiredSize(playerLayoutW, playerLayoutH)
                                        .graphicsLayer {
                                            translationX = shiftXPx
                                            translationY = shiftYPx
                                            rotationZ = activeCrop.rotationDegrees + activeCrop.straightenDegrees
                                            scaleX = (if (activeCrop.flipHorizontal) -1f else 1f) * straightenAutoZoom
                                            scaleY = (if (activeCrop.flipVertical) -1f else 1f) * straightenAutoZoom
                                        }
                                )
                            }
                            }

                            if (!isComparing && (isCropMode || activeTab == VideoEditorTab.TRIM)) {
                                val showLiveRect = isCropMode || isDraggingCropOnStage
                                VideoCropOverlay(
                                    cropSpec = if (showLiveRect) snapshot.crop else VideoCropSpec(),
                                    sourceWidth = postRotW,
                                    sourceHeight = postRotH,
                                    showGrid = showCropGrid,
                                    isActivelyCropping = showLiveRect,
                                    onCropInteractionStart = {
                                        if (!isCropMode) {
                                            cropBeforeSnapshot = snapshot
                                            isDraggingCropOnStage = true
                                        }
                                    },
                                    onCropPreview = { nextCrop ->
                                        viewModel.updatePreviewOnly { it.copy(crop = nextCrop) }
                                    },
                                    onCropCommit = { _, after ->
                                        isDraggingCropOnStage = false
                                        viewModel.updatePreviewOnly { it.copy(crop = after) }
                                        if (!isCropMode) {
                                            isCropMode = true
                                        }
                                    },
                                    onVideoTap = togglePlay,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            if (!isComparing && !isCropMode) {
                                LiveTextOverlayStage(
                                    overlays = snapshot.textOverlays,
                                    selectedTextId = selectedTextId,
                                    activeTab = activeTab,
                                    currentPosMs = currentPosMs,
                                    currentSnapshot = snapshot,
                                    onSelect = { id ->
                                        selectedTextId = id
                                        activeTab = VideoEditorTab.TEXT
                                    },
                                    onEdit = { editingTextTarget = it },
                                    onTransformPreview = { id, nx, ny, sz, rot ->
                                        viewModel.updatePreviewOnly { s ->
                                            s.copy(
                                                textOverlays = s.textOverlays.map { item ->
                                                    if (item.id == id) {
                                                        item.copy(
                                                            normalizedX = nx,
                                                            normalizedY = ny,
                                                            sizeSp = sz,
                                                            rotationDeg = rot
                                                        )
                                                    } else item
                                                }
                                            )
                                        }
                                    },
                                    onTransformEndCommit = { beforeSnapshot ->
                                        viewModel.commitPreCapturedSnapshot(beforeSnapshot)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = !metaLoaded || !isFirstFrameReady,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    ContainedExpressiveLoadingIndicator()
                }

                // Applying-edits loader overlay (only shown if user taps Play before background bake finishes)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isWaitingForBake,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120))
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ContainedExpressiveLoadingIndicator()
                            val pct = (bakeProgress * 100f).roundToInt().coerceIn(0, 100)
                            Text(
                                text = if (pct > 0) "Applying edits… $pct%" else "Applying edits…",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = isComparing,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        Text(
                            text = "Original",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Fixed-height transport slot so switching between Trim and other tabs shifts the video frame by 0px
            val showTransportStrip = !isComparing && !isCropMode && activeTab != VideoEditorTab.TRIM && sourceMeta != null && isFirstFrameReady
            val transportAlpha by animateFloatAsState(
                targetValue = if (showTransportStrip) 1f else 0f,
                animationSpec = tween(140),
                label = "transportStripAlpha"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 12.dp)
                    .graphicsLayer { alpha = transportAlpha },
                contentAlignment = Alignment.Center
            ) {
                if (transportAlpha > 0.01f) {
                    VideoPreviewOverlayControls(
                        isPlaying = isPlaying,
                        currentPositionMs = currentPosMs,
                        trimStartMs = snapshot.trimStartMs,
                        trimEndMs = snapshot.trimEndMs,
                        onTogglePlay = togglePlay,
                        onScrub = scrubTo
                    )
                }
            }

            // 3. Bottom Area — Exact Photo Editor Structure (SharedTransition morph + Trimmer ONLY on Trim tab + CropScrubber)
            SharedTransitionLayout {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalSharedTransitionScope provides this
                ) {
                    val bottomMode = when {
                        isCropMode -> 2
                        activeScrubber != null -> 1
                        else -> 0
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 192.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        AnimatedContent(
                            targetState = bottomMode,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                            label = "VideoBottomModeTransition"
                        ) { mode ->
                            androidx.compose.runtime.CompositionLocalProvider(
                                LocalAnimatedVisibilityScope provides this
                            ) {
                                when (mode) {
                                    2 -> {
                                        CropScrubber(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 12.dp),
                                            isSupportingPanel = false,
                                            currentValue = snapshot.crop.straightenDegrees,
                                            onValueChanged = { deg ->
                                                viewModel.updatePreviewOnly { it.copy(crop = it.crop.copy(straightenDegrees = deg)) }
                                            },
                                            onCancel = cancelCropMode,
                                            onDone = commitCropMode
                                        )
                                    }

                                    1 -> {
                                        val scrubberTarget = activeScrubber ?: return@CompositionLocalProvider
                                        val scrubbedVal = readScrubberValue(scrubberTarget, snapshot)
                                        VideoDetailScrubberBar(
                                            target = scrubberTarget,
                                            currentScrubbedValue = scrubbedVal,
                                            displayValue = { v -> formatScrubberValue(scrubberTarget, v) },
                                            onValueChange = { next ->
                                                val updated = applyScrubberValue(scrubberTarget, snapshot, next)
                                                val isVisualScrubber = scrubberTarget is VideoScrubberTarget.Adjust ||
                                                    scrubberTarget is VideoScrubberTarget.Effect
                                                if (isVisualScrubber) {
                                                    liveGradeParams.updateFrom(updated, sourceMeta)
                                                }
                                                viewModel.updatePreviewOnly { applyScrubberValue(scrubberTarget, it, next) }
                                                if (isVisualScrubber && !isPlaying && isFirstFrameReady) {
                                                    pausedGradeActive = true
                                                    pausedGradeVersion++
                                                }
                                            },
                                            onReset = {
                                                val updated = applyScrubberValue(scrubberTarget, snapshot, scrubberTarget.defaultValue)
                                                val isVisualScrubber = scrubberTarget is VideoScrubberTarget.Adjust ||
                                                    scrubberTarget is VideoScrubberTarget.Effect
                                                if (isVisualScrubber) {
                                                    liveGradeParams.updateFrom(updated, sourceMeta)
                                                }
                                                viewModel.updatePreviewOnly {
                                                    applyScrubberValue(scrubberTarget, it, scrubberTarget.defaultValue)
                                                }
                                                if (isVisualScrubber && !isPlaying && isFirstFrameReady) {
                                                    pausedGradeActive = true
                                                    pausedGradeVersion++
                                                }
                                            },
                                            onCancel = cancelScrubber,
                                            onDone = commitScrubber
                                        )
                                    }

                                    else -> {
                                        val filmstripBitmaps = remember(filmstrip) { filmstrip.map { it.asImageBitmap() } }
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            AnimatedContent(
                                                targetState = activeTab,
                                                transitionSpec = {
                                                    fadeIn(tween(140)) togetherWith fadeOut(tween(90))
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 126.dp),
                                                contentAlignment = Alignment.BottomCenter,
                                                label = "VideoTabPanelSwitch"
                                            ) { tab ->
                                            if (tab == VideoEditorTab.TRIM) {
                                                VideoMiniTrimmer(
                                                    thumbnails = filmstripBitmaps,
                                                    durationMs = safeSourceMeta.durationMs,
                                                    trimStartMs = snapshot.trimStartMs,
                                                    trimEndMs = snapshot.trimEndMs,
                                                    currentPositionMs = currentPosMs,
                                                    isPlaying = isPlaying,
                                                    isMuted = isPreviewMuted,
                                                    musicTitle = null,
                                                    onTogglePlay = togglePlay,
                                                    onToggleMute = {
                                                        isPreviewMuted = !isPreviewMuted
                                                    },
                                                    onGrabStillFrame = grabFrame,
                                                    onResetTrim = {
                                                        viewModel.commitState {
                                                            it.copy(
                                                                trimStartMs = 0L,
                                                                trimEndMs = safeSourceMeta.durationMs.coerceAtLeast(1000L)
                                                            )
                                                        }
                                                        requestExactSeek(0L)
                                                        currentPosMs = 0L
                                                    },
                                                    onDragStart = {
                                                        isScrubbingTimeline = true
                                                        pauseAndFreeze()
                                                        pausedGradeActive = false
                                                    },
                                                    onScrub = scrubTo,
                                                    onTrimPreview = { s, e, activeHandleMs ->
                                                        viewModel.updatePreviewOnly { it.copy(trimStartMs = s, trimEndMs = e) }
                                                        currentPosMs = activeHandleMs
                                                        requestExactSeek(activeHandleMs.coerceIn(0L, safeSourceMeta.durationMs))
                                                    },
                                                    onTrimCommit = { prevS, prevE, newS, newE ->
                                                        isScrubbingTimeline = false
                                                        val clampedPos = currentPosMs.coerceIn(newS, newE)
                                                        viewModel.updatePreviewOnly { it.copy(trimStartMs = newS, trimEndMs = newE) }
                                                        viewModel.commitPreCapturedSnapshot(latestSnapshot.copy(trimStartMs = prevS, trimEndMs = prevE))
                                                        if (clampedPos != currentPosMs) {
                                                            pausedRawFramePosMs = -1L
                                                            currentPosMs = clampedPos
                                                            requestExactSeek(clampedPos)
                                                        }
                                                    }
                                                )
                                            } else {
                                                VideoEditorToolRow(
                                                    activeTab = tab,
                                                    snapshot = snapshot,
                                                    sourceMeta = safeSourceMeta,
                                                    previewThumbnail = filmstrip.firstOrNull(),
                                                    selectedTextId = selectedTextId,
                                                    onSelectTextId = { selectedTextId = it },
                                                    onOpenScrubber = { target ->
                                                        pauseAndFreeze()
                                                        scrubberBeforeSnapshot = snapshot
                                                        activeScrubber = target
                                                    },
                                                    onPreviewChange = viewModel::updatePreviewOnly,
                                                    onCommitChange = viewModel::commitState,
                                                    onCommitBeforeDrag = viewModel::commitPreCapturedSnapshot,
                                                    onFilterIntensityLive = { frac ->
                                                        val updated = snapshot.copy(filterIntensity = frac)
                                                        liveGradeParams.updateFrom(updated, sourceMeta)
                                                        if (!isPlaying && isFirstFrameReady) {
                                                            pausedGradeActive = true
                                                            pausedGradeVersion++
                                                        }
                                                    },
                                                    onEffectLive = { nextEffects ->
                                                        val updated = snapshot.copy(effects = nextEffects)
                                                        liveGradeParams.updateFrom(updated, sourceMeta)
                                                        if (!isPlaying && isFirstFrameReady) {
                                                            pausedGradeActive = true
                                                            pausedGradeVersion++
                                                        }
                                                    },
                                                    onAddNewText = { showAddTextDialog = true },
                                                    onEditTextContent = { editingTextTarget = it },
                                                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                                                )
                                            }
                                            }

                                            VideoEditorTabSelector(
                                                selectedTab = activeTab,
                                                onTabSelected = { activeTab = it }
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

        // Discard Changes Confirmation
        ExpressiveConfirmationDialog(
            visible = showDiscardDialog,
            title = "Discard edits?",
            subtitle = "All unsaved video changes will be discarded.",
            confirmText = "Discard",
            onConfirm = {
                showDiscardDialog = false
                onClose()
            },
            onDismiss = { showDiscardDialog = false },
            confirmButtonColor = MaterialTheme.colorScheme.error,
            confirmTextColor = MaterialTheme.colorScheme.onError,
            iconUnicode = FontIcons.Delete,
            fullWidth = true
        )

        // Replace Original Confirmation
        ExpressiveConfirmationDialog(
            visible = showReplaceDialog,
            title = "Replace original video?",
            subtitle = "This will overwrite the original file in your gallery.",
            confirmText = "Replace",
            onConfirm = {
                showReplaceDialog = false
                onReplaceOriginal()
            },
            onDismiss = { showReplaceDialog = false },
            iconUnicode = FontIcons.Save,
            fullWidth = true
        )

        if (showExportSettings) {
            VideoExportSettingsSheet(
                config = exportConfig,
                estimatedSizeBytes = viewModel.estimateExportSizeBytes(),
                onUpdate = viewModel::updateExportConfig,
                onExport = { onSaveCopy() },
                onDismiss = { showExportSettings = false }
            )
        }

        if (showAddTextDialog || editingTextTarget != null) {
            VideoTextComposerOverlay(
                initialItem = editingTextTarget,
                durationMs = safeSourceMeta.durationMs,
                onCancel = {
                    showAddTextDialog = false
                    editingTextTarget = null
                },
                onDelete = { deleteId ->
                    viewModel.commitState { s ->
                        s.copy(textOverlays = s.textOverlays.filterNot { it.id == deleteId })
                    }
                    if (selectedTextId == deleteId) selectedTextId = null
                    showAddTextDialog = false
                    editingTextTarget = null
                },
                onConfirm = { item ->
                    viewModel.commitState { s ->
                        val exists = s.textOverlays.any { it.id == item.id }
                        val updated = if (exists) {
                            s.textOverlays.map { if (it.id == item.id) item else it }
                        } else {
                            s.textOverlays + item
                        }
                        s.copy(textOverlays = updated)
                    }
                    selectedTextId = item.id
                    showAddTextDialog = false
                    editingTextTarget = null
                }
            )
        }

        if (isExporting) {
            VideoExportProgressOverlay(
                progress = exportProgress,
                onCancel = { viewModel.cancelExport() }
            )
        }
    }
}

private fun readScrubberValue(target: VideoScrubberTarget, snapshot: VideoEditSnapshot): Float = when (target) {
    is VideoScrubberTarget.Adjust -> snapshot.adjustments.get(target.param) * 100f
    VideoScrubberTarget.VideoVolume -> snapshot.audio.videoVolume * 100f
    VideoScrubberTarget.FadeIn -> snapshot.audio.fadeInMs.toFloat()
    VideoScrubberTarget.FadeOut -> snapshot.audio.fadeOutMs.toFloat()
    is VideoScrubberTarget.TextSize -> snapshot.textOverlays.firstOrNull { it.id == target.textId }?.sizeSp ?: 28f
    is VideoScrubberTarget.Effect -> when (target.type) {
        VideoEffectSliderType.VIGNETTE -> snapshot.effects.vignette * 100f
        VideoEffectSliderType.BLUR -> snapshot.effects.blur * 100f
        VideoEffectSliderType.GRAIN -> snapshot.effects.filmGrain * 100f
        VideoEffectSliderType.GLITCH -> snapshot.effects.glitch * 100f
    }
}

private fun formatScrubberValue(target: VideoScrubberTarget, value: Float): String = when (target) {
    VideoScrubberTarget.VideoVolume,
    is VideoScrubberTarget.Effect -> "${value.roundToInt()}%"
    VideoScrubberTarget.FadeIn,
    VideoScrubberTarget.FadeOut -> String.format(java.util.Locale.US, "%.1fs", value / 1000f)
    is VideoScrubberTarget.TextSize -> "${value.roundToInt()} sp"
    is VideoScrubberTarget.Adjust -> value.roundToInt().toString()
}

private fun applyScrubberValue(
    target: VideoScrubberTarget,
    snapshot: VideoEditSnapshot,
    scrubbedValue: Float
): VideoEditSnapshot = when (target) {
    is VideoScrubberTarget.Adjust -> snapshot.copy(
        adjustments = snapshot.adjustments.set(target.param, (scrubbedValue / 100f).coerceIn(target.param.min, target.param.max))
    )
    VideoScrubberTarget.VideoVolume -> snapshot.copy(
        audio = snapshot.audio.copy(videoVolume = (scrubbedValue / 100f).coerceIn(0f, 2f))
    )
    VideoScrubberTarget.FadeIn -> snapshot.copy(
        audio = snapshot.audio.copy(fadeInMs = scrubbedValue.toLong().coerceIn(0L, 3000L))
    )
    VideoScrubberTarget.FadeOut -> snapshot.copy(
        audio = snapshot.audio.copy(fadeOutMs = scrubbedValue.toLong().coerceIn(0L, 3000L))
    )
    is VideoScrubberTarget.TextSize -> snapshot.copy(
        textOverlays = snapshot.textOverlays.map { item ->
            if (item.id == target.textId) item.copy(sizeSp = scrubbedValue.coerceIn(16f, 54f)) else item
        }
    )
    is VideoScrubberTarget.Effect -> {
        val v = (scrubbedValue / 100f).coerceIn(0f, 1f)
        snapshot.copy(
            effects = when (target.type) {
                VideoEffectSliderType.VIGNETTE -> snapshot.effects.copy(vignette = v)
                VideoEffectSliderType.BLUR -> snapshot.effects.copy(blur = v)
                VideoEffectSliderType.GRAIN -> snapshot.effects.copy(filmGrain = v)
                VideoEffectSliderType.GLITCH -> snapshot.effects.copy(glitch = v)
            }
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VideoEditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    canSave: Boolean,
    canOverride: Boolean,
    isComparing: Boolean,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCompareChanged: (Boolean) -> Unit,
    onOpenExportSettings: () -> Unit,
    onResetAll: () -> Unit,
    onOpenExternalEditor: () -> Unit,
    onSaveCopy: () -> Unit,
    onReplaceRequested: () -> Unit
) {
    var showSaveMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onClose,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.size(36.dp)
        ) {
            FontIcon(FontIcons.Close, contentDescription = "Close", size = 19.sp)
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = canUndo || canRedo,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val undoInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val isUndoPressed by undoInteraction.collectIsPressedAsState()
                val undoScale by animateFloatAsState(
                    targetValue = if (isUndoPressed && canUndo) 0.85f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "videoUndoScale"
                )
                Surface(
                    onClick = { if (canUndo) onUndo() },
                    interactionSource = undoInteraction,
                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(width = 44.dp, height = 36.dp)
                        .graphicsLayer {
                            scaleX = undoScale
                            scaleY = undoScale
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FontIcon(
                            unicode = FontIcons.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            size = 20.sp
                        )
                    }
                }

                val redoInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val isRedoPressed by redoInteraction.collectIsPressedAsState()
                val redoScale by animateFloatAsState(
                    targetValue = if (isRedoPressed && canRedo) 0.85f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "videoRedoScale"
                )
                Surface(
                    onClick = { if (canRedo) onRedo() },
                    interactionSource = redoInteraction,
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(width = 44.dp, height = 36.dp)
                        .graphicsLayer {
                            scaleX = redoScale
                            scaleY = redoScale
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FontIcon(
                            unicode = FontIcons.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            size = 20.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (canOverride) {
            SplitButtonLayout(
                leadingButton = {
                    Button(
                        onClick = onSaveCopy,
                        enabled = canSave,
                        shape = RoundedCornerShape(
                            topStart = CornerSize(50),
                            bottomStart = CornerSize(50),
                            topEnd = CornerSize(4.dp),
                            bottomEnd = CornerSize(4.dp)
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    ) {
                        Text("Save as copy", style = MaterialTheme.typography.labelLarge)
                    }
                },
                trailingButton = {
                    Box {
                        val chevronRot by animateFloatAsState(
                            targetValue = if (showSaveMenu) 180f else 0f,
                            animationSpec = tween(300),
                            label = "saveMenuChevron"
                        )
                        val startCorner by animateDpAsState(
                            targetValue = if (showSaveMenu) 50.dp else 4.dp,
                            animationSpec = tween(300),
                            label = "saveMenuCorner"
                        )
                        val buttonInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val isPressed by buttonInteraction.collectIsPressedAsState()
                        val buttonScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.8f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "saveMenuScale"
                        )
                        Button(
                            onClick = { showSaveMenu = true },
                            interactionSource = buttonInteraction,
                            enabled = canSave,
                            shape = RoundedCornerShape(
                                topStart = CornerSize(startCorner),
                                bottomStart = CornerSize(startCorner),
                                topEnd = CornerSize(50),
                                bottomEnd = CornerSize(50)
                            ),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .requiredWidth(48.dp)
                                .graphicsLayer {
                                    scaleX = buttonScale
                                    scaleY = buttonScale
                                }
                        ) {
                            FontIcon(
                                unicode = FontIcons.KeyboardArrowDown,
                                contentDescription = "Save options dropdown",
                                size = 20.sp,
                                modifier = Modifier.rotate(chevronRot)
                            )
                        }

                        DropdownMenu(
                            expanded = showSaveMenu,
                            onDismissRequest = { showSaveMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Save")
                                        Text(
                                            "Replace current video",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    showSaveMenu = false
                                    onReplaceRequested()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Export options…")
                                        Text(
                                            "Codec, resolution & compress",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    showSaveMenu = false
                                    onOpenExportSettings()
                                }
                            )
                        }
                    }
                },
                spacing = SplitButtonDefaults.Spacing
            )
        } else {
            Button(
                onClick = onSaveCopy,
                enabled = canSave,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp)
            ) {
                Text("Save as copy", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LiveTextOverlayStage(
    overlays: List<VideoTextOverlayItem>,
    selectedTextId: Long?,
    activeTab: VideoEditorTab,
    currentPosMs: Long,
    currentSnapshot: VideoEditSnapshot,
    onSelect: (Long) -> Unit,
    onEdit: (VideoTextOverlayItem) -> Unit,
    onTransformPreview: (Long, Float, Float, Float, Float) -> Unit,
    onTransformEndCommit: (VideoEditSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestSnapshot by rememberUpdatedState(currentSnapshot)
    val haptic = LocalHapticFeedback.current
    var showSnapCenterX by remember { mutableStateOf(false) }
    var showSnapCenterY by remember { mutableStateOf(false) }
    var lastSnappedX by remember { mutableStateOf(false) }
    var lastSnappedY by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier) {
        val stageW = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
        val stageH = with(LocalDensity.current) { maxHeight.toPx().coerceAtLeast(1f) }

        // Magnetic center alignment snap guides (visible while dragging near center)
        if (showSnapCenterX || showSnapCenterY) {
            val guideColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (showSnapCenterX) {
                    drawLine(
                        color = guideColor,
                        start = Offset(size.width * 0.5f, 0f),
                        end = Offset(size.width * 0.5f, size.height),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                if (showSnapCenterY) {
                    drawLine(
                        color = guideColor,
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
        }

        overlays.forEach { item ->
            key(item.id) {
            val isSelected = item.id == selectedTextId && activeTab == VideoEditorTab.TEXT
            val isInTimingWindow = currentPosMs in item.startMs..item.endMs
            if (isInTimingWindow || isSelected) {

            var beforeGesture by remember(item.id) { mutableStateOf<VideoEditSnapshot?>(null) }
            var curX by remember(item.id, item.normalizedX) { mutableStateOf(item.normalizedX) }
            var curY by remember(item.id, item.normalizedY) { mutableStateOf(item.normalizedY) }
            var unsnappedX by remember(item.id) { mutableStateOf(item.normalizedX) }
            var unsnappedY by remember(item.id) { mutableStateOf(item.normalizedY) }
            var curSize by remember(item.id, item.sizeSp) { mutableStateOf(item.sizeSp) }
            var curRot by remember(item.id, item.rotationDeg) { mutableStateOf(item.rotationDeg) }
            var boxW by remember(item.id) { mutableIntStateOf(0) }
            var boxH by remember(item.id) { mutableIntStateOf(0) }

            val isDarkText = isColorDark(item.colorArgb)
            val textAlign = when (item.alignment) {
                VideoTextAlignment.START -> TextAlign.Start
                VideoTextAlignment.CENTER -> TextAlign.Center
                VideoTextAlignment.END -> TextAlign.End
            }
            val bgModifier = when (item.backgroundStyle) {
                VideoTextBackgroundStyle.NONE -> Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                VideoTextBackgroundStyle.PILL -> Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isDarkText) Color.White.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.60f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                VideoTextBackgroundStyle.SOLID -> Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isDarkText) Color.White else Color(0xFF14161B))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                VideoTextBackgroundStyle.OUTLINE -> Modifier
                    .border(2.dp, if (isDarkText) Color.White else Color.Black, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            }

            Box(
                modifier = Modifier
                    .onSizeChanged { sz ->
                        boxW = sz.width
                        boxH = sz.height
                    }
                    .offset {
                        // True center-anchored layout matching export BitmapOverlay 1:1
                        IntOffset(
                            (curX * stageW - boxW * 0.5f).roundToInt(),
                            (curY * stageH - boxH * 0.5f).roundToInt()
                        )
                    }
                    .graphicsLayer { rotationZ = curRot }
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onTap = { onSelect(item.id) },
                            onDoubleTap = {
                                onSelect(item.id)
                                onEdit(item)
                            }
                        )
                    }
                    .pointerInput(item.id, stageW, stageH) {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            if (beforeGesture == null) {
                                beforeGesture = latestSnapshot
                                unsnappedX = curX
                                unsnappedY = curY
                                onSelect(item.id)
                            }
                            unsnappedX = (unsnappedX + pan.x / stageW).coerceIn(0.06f, 0.94f)
                            unsnappedY = (unsnappedY + pan.y / stageH).coerceIn(0.06f, 0.94f)
                            val snapThreshold = 0.014f
                            val snapX = kotlin.math.abs(unsnappedX - 0.5f) < snapThreshold
                            val snapY = kotlin.math.abs(unsnappedY - 0.5f) < snapThreshold
                            if ((snapX && !lastSnappedX) || (snapY && !lastSnappedY)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastSnappedX = snapX
                            lastSnappedY = snapY
                            showSnapCenterX = snapX
                            showSnapCenterY = snapY
                            curX = if (snapX) 0.5f else unsnappedX
                            curY = if (snapY) 0.5f else unsnappedY
                            if (zoom != 1f) curSize = (curSize * zoom).coerceIn(16f, 54f)
                            if (rotation != 0f) curRot = (curRot + rotation) % 360f
                            onTransformPreview(item.id, curX, curY, curSize, curRot)
                        }
                    }
                    .pointerInput(item.id) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.none { it.pressed } && beforeGesture != null) {
                                    unsnappedX = curX
                                    unsnappedY = curY
                                    showSnapCenterX = false
                                    showSnapCenterY = false
                                    lastSnappedX = false
                                    lastSnappedY = false
                                    beforeGesture?.let { onTransformEndCommit(it) }
                                    beforeGesture = null
                                }
                            }
                        }
                    }
                    .border(
                        width = if (isSelected) 1.5.dp else 0.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .then(bgModifier)
            ) {
                Text(
                    text = item.text,
                    style = TextStyle(
                        color = Color(item.colorArgb),
                        fontSize = (curSize * 0.65f).sp,
                        fontFamily = videoTextFontFamily(item.fontStyle),
                        fontWeight = videoTextFontWeight(item.fontStyle),
                        textAlign = textAlign,
                        shadow = if (item.backgroundStyle == VideoTextBackgroundStyle.NONE) {
                            Shadow(color = Color.Black.copy(alpha = 0.72f), offset = Offset(0f, 2f), blurRadius = 6f)
                        } else null
                    )
                )
            }
            }
            }
        }
    }
}

private fun computeEffectiveDisplayAspect(
    sourceMeta: VideoSourceMetadata,
    crop: VideoCropSpec,
    isCropTab: Boolean
): Float {
    val swap = (crop.rotationDegrees % 180) != 0
    val baseW = if (swap) sourceMeta.height else sourceMeta.width
    val baseH = if (swap) sourceMeta.width else sourceMeta.height
    val baseAspect = (baseW.toFloat() / baseH.coerceAtLeast(1)).coerceIn(0.25f, 4f)
    if (isCropTab) return baseAspect
    val cw = (crop.right - crop.left).coerceAtLeast(0.1f)
    val ch = (crop.bottom - crop.top).coerceAtLeast(0.1f)
    return (baseAspect * (cw / ch)).coerceIn(0.25f, 4f)
}
