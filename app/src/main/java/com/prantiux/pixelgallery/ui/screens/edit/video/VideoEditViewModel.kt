package com.prantiux.pixelgallery.ui.screens.edit.video

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.result.IntentSenderRequest
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.prantiux.pixelgallery.model.EditResultEvent
import com.prantiux.pixelgallery.model.MediaEventBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class VideoEditViewModel : ViewModel() {

    private val _sourceMeta = MutableStateFlow<VideoSourceMetadata?>(null)
    val sourceMeta: StateFlow<VideoSourceMetadata?> = _sourceMeta.asStateFlow()

    private val _filmstripThumbnails = MutableStateFlow<List<Bitmap>>(emptyList())
    val filmstripThumbnails: StateFlow<List<Bitmap>> = _filmstripThumbnails.asStateFlow()

    private val _snapshot = MutableStateFlow(defaultSnapshot(0L))
    val snapshot: StateFlow<VideoEditSnapshot> = _snapshot.asStateFlow()

    private val _exportConfig = MutableStateFlow(VideoExportConfig())
    val exportConfig: StateFlow<VideoExportConfig> = _exportConfig.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportProgress = MutableStateFlow(0f)
    val exportProgress: StateFlow<Float> = _exportProgress.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _canOverride = MutableStateFlow(false)
    val canOverride: StateFlow<Boolean> = _canOverride.asStateFlow()

    private val _isBakingPreview = MutableStateFlow(false)
    val isBakingPreview: StateFlow<Boolean> = _isBakingPreview.asStateFlow()

    private val _isWaitingForBake = MutableStateFlow(false)
    val isWaitingForBake: StateFlow<Boolean> = _isWaitingForBake.asStateFlow()

    private val _bakeProgress = MutableStateFlow(0f)
    val bakeProgress: StateFlow<Float> = _bakeProgress.asStateFlow()

    private val _bakedPreviewUri = MutableStateFlow<Uri?>(null)
    val bakedPreviewUri: StateFlow<Uri?> = _bakedPreviewUri.asStateFlow()

    private val _bakedPreviewKey = MutableStateFlow<String?>(null)
    val bakedPreviewKey: StateFlow<String?> = _bakedPreviewKey.asStateFlow()

    private val _committedVisualVersion = MutableStateFlow(0)
    val committedVisualVersion: StateFlow<Int> = _committedVisualVersion.asStateFlow()

    private val undoStack = mutableListOf<VideoEditSnapshot>()
    private val redoStack = mutableListOf<VideoEditSnapshot>()
    private var initialSnapshot: VideoEditSnapshot = defaultSnapshot(0L)

    private var activeTransformer: Transformer? = null
    private var progressPollingJob: Job? = null
    private var bakeTransformer: Transformer? = null
    private var bakeProgressJob: Job? = null
    private var bakedPreviewFile: File? = null
    private var inFlightBakeKey: String? = null
    private var pendingBakeOnReady: ((Uri) -> Unit)? = null
    private var pendingBakeOnError: ((String) -> Unit)? = null
    private var loadSourceJob: Job? = null
    private var pendingTempOutputFile: File? = null
    private var pendingReplaceTargetUri: Uri? = null

    val hasUnsavedChanges: Boolean
        get() = _snapshot.value != initialSnapshot

    fun loadSource(context: Context, uri: Uri) {
        if (_sourceMeta.value?.uri == uri) return
        loadSourceJob?.cancel()
        loadSourceJob = viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) { readVideoMetadata(context, uri) }
            _sourceMeta.value = meta
            val base = defaultSnapshot(meta.durationMs)
            initialSnapshot = base
            _snapshot.value = base
            undoStack.clear()
            redoStack.clear()
            updateHistoryFlags()
            _canOverride.value = uri.scheme == "content"

            // Fast progressive filmstrip: show instant placeholder frame first so trim timeline is never blank
            decodeFilmstripProgressive(context, uri, meta.durationMs)
        }
    }

    fun updatePreviewOnly(transform: (VideoEditSnapshot) -> VideoEditSnapshot) {
        _snapshot.value = transform(_snapshot.value)
    }

    fun commitState(transform: (VideoEditSnapshot) -> VideoEditSnapshot) {
        val prev = _snapshot.value
        val next = transform(prev)
        if (next == prev) return
        undoStack.add(prev)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
        _snapshot.value = next
        updateHistoryFlags()
        if (computeVisualBakeKey(prev) != computeVisualBakeKey(next)) {
            _committedVisualVersion.value++
        }
    }

    fun commitPreCapturedSnapshot(beforeDrag: VideoEditSnapshot) {
        val current = _snapshot.value
        if (current == beforeDrag) return
        undoStack.add(beforeDrag)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
        updateHistoryFlags()
        if (computeVisualBakeKey(beforeDrag) != computeVisualBakeKey(current)) {
            _committedVisualVersion.value++
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _snapshot.value
        val previous = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(current)
        _snapshot.value = previous
        updateHistoryFlags()
        if (computeVisualBakeKey(current) != computeVisualBakeKey(previous)) {
            _committedVisualVersion.value++
        }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _snapshot.value
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(current)
        _snapshot.value = next
        updateHistoryFlags()
        if (computeVisualBakeKey(current) != computeVisualBakeKey(next)) {
            _committedVisualVersion.value++
        }
    }

    fun resetAllEdits() {
        if (_snapshot.value == initialSnapshot) return
        commitState { initialSnapshot }
    }

    fun setMusicTrack(context: Context, uri: Uri?) {
        if (uri == null) {
            commitState { it.copy(audio = it.audio.copy(musicUri = null, musicTitle = null)) }
            return
        }
        viewModelScope.launch {
            val title = withContext(Dispatchers.IO) { resolveDisplayName(context, uri) ?: "Audio Track" }
            commitState {
                it.copy(
                    audio = it.audio.copy(
                        musicUri = uri,
                        musicTitle = title
                    )
                )
            }
        }
    }

    fun updateExportConfig(transform: (VideoExportConfig) -> VideoExportConfig) {
        _exportConfig.value = transform(_exportConfig.value)
    }

    fun estimateExportSizeBytes(): Long {
        val meta = _sourceMeta.value ?: return 0L
        val s = _snapshot.value
        val cfg = _exportConfig.value
        val trimmedMs = (s.trimEndMs - s.trimStartMs).coerceAtLeast(500L)
        val outDurationSec = (trimmedMs / 1000.0) / s.speed.coerceIn(0.25f, 4f)

        // Compute actual post-crop, post-resolution-cap output dimensions
        val (rotW, rotH) = VideoCropMath.displaySize(meta.width, meta.height, s.crop.rotationDegrees)
        val cropW = (rotW * (s.crop.right - s.crop.left)).coerceAtLeast(2f)
        val cropH = (rotH * (s.crop.bottom - s.crop.top)).coerceAtLeast(2f)
        val shortSide = kotlin.math.min(cropW, cropH)
        val scale = cfg.resolution.maxShortSidePx?.let { cap ->
            if (shortSide > cap) cap.toFloat() / shortSide else 1f
        } ?: 1f
        val outW = cropW * scale
        val outH = cropH * scale
        val outPixels = (outW * outH).toDouble()
        val fps = meta.fps.coerceIn(24, 60).toDouble()

        // Bits-per-pixel model matching Media3 Transformer hardware encoder defaults
        val bpp = if (cfg.codec == VideoExportCodec.HEVC) 0.085 else 0.135
        val modelTargetBps = (outPixels * fps * bpp).coerceIn(800_000.0, 45_000_000.0)

        // Cap against scaled source bitrate when source is already heavily compressed
        val sourceArea = (meta.width.toDouble() * meta.height.toDouble()).coerceAtLeast(1.0)
        val areaRatio = (outPixels / sourceArea).coerceIn(0.05, 1.0)
        val sourceScaledBps = if (meta.bitrateBps > 0L) {
            meta.bitrateBps * areaRatio * (if (cfg.codec == VideoExportCodec.HEVC) 0.65 else 1.0)
        } else {
            modelTargetBps
        }
        val videoBps = kotlin.math.min(modelTargetBps, sourceScaledBps * 1.15).coerceIn(600_000.0, 45_000_000.0)
        val audioBps = if (cfg.muteExport || (s.audio.videoVolume <= 0.01f && s.audio.musicUri == null)) 0.0 else 128_000.0
        // Add ~2% MP4 container overhead
        return (((videoBps + audioBps) / 8.0) * outDurationSec * 1.02).toLong().coerceAtLeast(16_384L)
    }

    fun grabStillFrame(
        context: Context,
        positionMs: Long,
        onResult: (Uri?) -> Unit
    ) {
        val meta = _sourceMeta.value ?: run {
            onResult(null)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            var bitmap: Bitmap? = null
            try {
                retriever.setDataSource(context, meta.uri)
                bitmap = retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                if (bitmap != null) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "Frame_${System.currentTimeMillis()}.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PixelGallery")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val outUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (outUri != null) {
                        context.contentResolver.openOutputStream(outUri)?.use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            values.clear()
                            values.put(MediaStore.Images.Media.IS_PENDING, 0)
                            context.contentResolver.update(outUri, values, null, null)
                        }
                        withContext(Dispatchers.Main) { onResult(outUri) }
                        return@launch
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
                } catch (_: Exception) {
                }
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
            withContext(Dispatchers.Main) { onResult(null) }
        }
    }

    fun exportCopy(
        context: Context,
        onSuccess: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        startExportPipeline(
            context = context,
            replaceOriginal = false,
            onRequestWriteConsent = {},
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun exportReplace(
        context: Context,
        onRequestWriteConsent: (IntentSenderRequest) -> Unit,
        onSuccess: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        startExportPipeline(
            context = context,
            replaceOriginal = true,
            onRequestWriteConsent = onRequestWriteConsent,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun retryReplaceAfterConsent(
        context: Context,
        resultCode: Int,
        onSuccess: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val tempFile = pendingTempOutputFile
        val targetUri = pendingReplaceTargetUri
        pendingTempOutputFile = null
        pendingReplaceTargetUri = null

        if (resultCode != Activity.RESULT_OK || tempFile == null || targetUri == null || !tempFile.exists() || tempFile.length() == 0L) {
            tempFile?.delete()
            _isExporting.value = false
            _exportProgress.value = 0f
            onError("Write permission denied; changes were not saved")
            return
        }

        viewModelScope.launch {
            val replaced = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                        FileInputStream(tempFile).use { input ->
                            input.copyTo(out, bufferSize = 131_072)
                        }
                    } ?: return@withContext false

                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
                    }
                    context.contentResolver.update(targetUri, values, null, null)
                    true
                } catch (_: Exception) {
                    false
                } finally {
                    tempFile.delete()
                }
            }

            _isExporting.value = false
            if (replaced) {
                val id = targetUri.lastPathSegment?.toLongOrNull() ?: -1L
                notifyMediaSaved(targetUri, id, "replace")
                onSuccess(targetUri, id)
            } else {
                onError("Failed to replace original video")
            }
        }
    }

    fun cancelExport() {
        progressPollingJob?.cancel()
        progressPollingJob = null
        try {
            activeTransformer?.cancel()
        } catch (_: Exception) {
        }
        activeTransformer = null
        pendingTempOutputFile?.delete()
        pendingTempOutputFile = null
        pendingReplaceTargetUri = null
        _isExporting.value = false
        _exportProgress.value = 0f
    }

    fun hasVisualGradeOrMotion(snap: VideoEditSnapshot): Boolean {
        val adj = snap.adjustments
        val eff = snap.effects
        return snap.filter != VideoFilterPreset.NONE ||
            snap.motion != VideoMotionPreset.NONE ||
            abs(adj.brightness) > 0.004f ||
            abs(adj.exposure) > 0.004f ||
            abs(adj.contrast) > 0.004f ||
            abs(adj.saturation) > 0.004f ||
            abs(adj.warmth) > 0.004f ||
            abs(adj.tint) > 0.004f ||
            abs(adj.highlights) > 0.004f ||
            abs(adj.shadows) > 0.004f ||
            adj.sharpness > 0.004f ||
            eff.vignette > 0.004f ||
            eff.blur > 0.004f ||
            eff.filmGrain > 0.004f ||
            eff.glitch > 0.004f
    }

    fun computeVisualBakeKey(snap: VideoEditSnapshot): String {
        val uri = _sourceMeta.value?.uri?.toString() ?: ""
        return "$uri|${snap.adjustments}|${snap.filter}|${snap.filterIntensity}|${snap.effects}|${snap.motion}|${snap.motionIntensity}"
    }

    fun cancelWaitingForBake() {
        _isWaitingForBake.value = false
        pendingBakeOnReady = null
        pendingBakeOnError = null
    }

    fun cancelPreviewBake() {
        bakeProgressJob?.cancel()
        bakeProgressJob = null
        try {
            bakeTransformer?.cancel()
        } catch (_: Exception) {
        }
        bakeTransformer = null
        inFlightBakeKey = null
        pendingBakeOnReady = null
        pendingBakeOnError = null
        _isBakingPreview.value = false
        _isWaitingForBake.value = false
        _bakeProgress.value = 0f
    }

    /**
     * Silently starts pre-rendering the current committed visual edits in the background
     * (no loader shown) so pressing Play later is instant or nearly instant.
     */
    fun bakePreviewInBackground(context: Context, snap: VideoEditSnapshot) {
        if (_isExporting.value) return
        val meta = _sourceMeta.value ?: return
        if (!hasVisualGradeOrMotion(snap)) {
            cancelPreviewBake()
            return
        }
        val targetKey = computeVisualBakeKey(snap)
        val cachedUri = _bakedPreviewUri.value
        if (_bakedPreviewKey.value == targetKey && cachedUri != null && bakedPreviewFile?.exists() == true) {
            return
        }
        if (_isBakingPreview.value && inFlightBakeKey == targetKey) {
            return
        }
        startBakeInternal(context = context, meta = meta, snap = snap, targetKey = targetKey, waitForPlay = false)
    }

    /**
     * Pre-renders visual edits (adjustments, filter, effects, motion) into a fast 720p cached MP4
     * so playback runs natively in ExoPlayer with ZERO GL shader lag or audio/video desync.
     * Reuses an already-running background bake when the key matches.
     */
    fun bakePreviewIfNeeded(
        context: Context,
        snap: VideoEditSnapshot,
        onReady: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val meta = _sourceMeta.value ?: run {
            onError("Video metadata not ready")
            return
        }
        if (!hasVisualGradeOrMotion(snap)) {
            onReady(meta.uri)
            return
        }
        val targetKey = computeVisualBakeKey(snap)
        val cachedUri = _bakedPreviewUri.value
        if (_bakedPreviewKey.value == targetKey && cachedUri != null && bakedPreviewFile?.exists() == true) {
            onReady(cachedUri)
            return
        }
        // Attach to the already-running background bake so the user waits much less!
        if (_isBakingPreview.value && inFlightBakeKey == targetKey) {
            pendingBakeOnReady = onReady
            pendingBakeOnError = onError
            _isWaitingForBake.value = true
            return
        }

        pendingBakeOnReady = onReady
        pendingBakeOnError = onError
        startBakeInternal(context = context, meta = meta, snap = snap, targetKey = targetKey, waitForPlay = true)
    }

    private fun startBakeInternal(
        context: Context,
        meta: VideoSourceMetadata,
        snap: VideoEditSnapshot,
        targetKey: String,
        waitForPlay: Boolean
    ) {
        val savedReady = pendingBakeOnReady
        val savedError = pendingBakeOnError
        cancelPreviewBake()
        pendingBakeOnReady = savedReady
        pendingBakeOnError = savedError
        inFlightBakeKey = targetKey
        _isBakingPreview.value = true
        _isWaitingForBake.value = waitForPlay
        _bakeProgress.value = 0f

        val outFile = File(context.cacheDir, "preview_bake_${System.currentTimeMillis()}.mp4")
        val bakeSnapshot = snap.copy(
            trimStartMs = 0L,
            trimEndMs = meta.durationMs.coerceAtLeast(500L),
            crop = VideoCropSpec(),
            speed = 1f,
            audio = VideoAudioSettings(),
            textOverlays = emptyList()
        )
        val bakeConfig = VideoExportConfig(
            resolution = VideoExportResolution.HD_720P,
            codec = VideoExportCodec.H264,
            muteExport = false
        )
        val videoEffects = VideoEffectsPipeline.buildVideoEffects(
            snapshot = bakeSnapshot,
            sourceMeta = meta,
            forExport = true,
            exportConfig = bakeConfig
        )

        val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(meta.uri))
            .setRemoveAudio(false)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()
        val composition = Composition.Builder(
            listOf(EditedMediaItemSequence.Builder(editedItem).build())
        ).build()

        val transformer = Transformer.Builder(context)
            .setLooper(Looper.getMainLooper())
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    bakeProgressJob?.cancel()
                    bakeProgressJob = null
                    bakeTransformer = null
                    inFlightBakeKey = null
                    val oldFile = bakedPreviewFile
                    bakedPreviewFile = outFile
                    val newUri = Uri.fromFile(outFile)
                    _bakedPreviewUri.value = newUri
                    _bakedPreviewKey.value = targetKey
                    _bakeProgress.value = 1f
                    _isBakingPreview.value = false
                    _isWaitingForBake.value = false
                    if (oldFile != null && oldFile != outFile) {
                        runCatching { oldFile.delete() }
                    }
                    val callback = pendingBakeOnReady
                    pendingBakeOnReady = null
                    pendingBakeOnError = null
                    callback?.invoke(newUri)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    bakeProgressJob?.cancel()
                    bakeProgressJob = null
                    bakeTransformer = null
                    inFlightBakeKey = null
                    runCatching { outFile.delete() }
                    _isBakingPreview.value = false
                    _isWaitingForBake.value = false
                    _bakeProgress.value = 0f
                    val errCb = pendingBakeOnError
                    pendingBakeOnReady = null
                    pendingBakeOnError = null
                    errCb?.invoke(exportException.localizedMessage ?: "Failed to apply edits for preview")
                }
            })
            .build()

        bakeTransformer = transformer
        viewModelScope.launch(Dispatchers.Main) {
            try {
                transformer.start(composition, outFile.absolutePath)
                bakeProgressJob?.cancel()
                bakeProgressJob = viewModelScope.launch {
                    val holder = ProgressHolder()
                    while (_isBakingPreview.value && bakeTransformer != null) {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            _bakeProgress.value = (holder.progress / 100f).coerceIn(0f, 0.99f)
                        }
                        delay(120)
                    }
                }
            } catch (e: Exception) {
                runCatching { outFile.delete() }
                bakeTransformer = null
                inFlightBakeKey = null
                _isBakingPreview.value = false
                _isWaitingForBake.value = false
                _bakeProgress.value = 0f
                val errCb = pendingBakeOnError
                pendingBakeOnReady = null
                pendingBakeOnError = null
                errCb?.invoke(e.localizedMessage ?: "Unable to prepare edited preview")
            }
        }
    }

    private fun startExportPipeline(
        context: Context,
        replaceOriginal: Boolean,
        onRequestWriteConsent: (IntentSenderRequest) -> Unit,
        onSuccess: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val meta = _sourceMeta.value ?: run {
            onError("Video metadata not ready")
            return
        }
        if (_isExporting.value) return

        val snap = _snapshot.value
        val cfg = _exportConfig.value
        _isExporting.value = true
        _exportProgress.value = 0f

        val tempFile = File(context.cacheDir, "video_edit_${System.currentTimeMillis()}.mp4")
        val clippedStart = snap.trimStartMs.coerceIn(0L, (meta.durationMs - 200L).coerceAtLeast(0L))
        val clippedEnd = snap.trimEndMs.coerceIn(clippedStart + 200L, meta.durationMs.coerceAtLeast(clippedStart + 200L))
        val clipDurationMs = clippedEnd - clippedStart

        val mediaItem = MediaItem.Builder()
            .setUri(meta.uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clippedStart)
                    .setEndPositionMs(clippedEnd)
                    .build()
            )
            .build()

        val videoEffects = VideoEffectsPipeline.buildVideoEffects(
            snapshot = snap,
            sourceMeta = meta,
            forExport = true,
            exportConfig = cfg
        ).toMutableList<Effect>()

        val audioProcessors = mutableListOf<AudioProcessor>()
        val speedChanged = abs(snap.speed - 1f) > 0.02f
        if (speedChanged) {
            val pair = Effects.createExperimentalSpeedChangingEffect(
                VideoEffectsPipeline.buildConstantSpeedProvider(snap.speed)
            )
            audioProcessors.add(pair.first)
            videoEffects.add(pair.second)
        }

        val muteVideo = cfg.muteExport || snap.audio.videoVolume <= 0.01f
        if (!muteVideo && (abs(snap.audio.videoVolume - 1f) > 0.01f || snap.audio.fadeInMs > 0L || snap.audio.fadeOutMs > 0L)) {
            audioProcessors.add(
                GainAndFadeAudioProcessor(
                    gain = snap.audio.videoVolume,
                    fadeInMs = snap.audio.fadeInMs,
                    fadeOutMs = snap.audio.fadeOutMs,
                    totalDurationMs = (clipDurationMs / snap.speed).toLong()
                )
            )
        }

        val editedVideoItem = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(muteVideo)
            .setEffects(Effects(audioProcessors, videoEffects))
            .build()

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence.Builder(editedVideoItem).build())

        val musicUri = if (!cfg.muteExport) snap.audio.musicUri else null
        if (musicUri != null) {
            val outDurationMs = (clipDurationMs / snap.speed).toLong().coerceAtLeast(300L)
            val musicStart = snap.audio.musicOffsetMs.coerceAtLeast(0L)
            val musicEnd = musicStart + outDurationMs
            val musicMedia = MediaItem.Builder()
                .setUri(musicUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(musicStart)
                        .setEndPositionMs(musicEnd)
                        .build()
                )
                .build()
            val effectiveMusicGain = if (snap.audio.autoDuckMusic && !muteVideo && snap.audio.videoVolume > 0.1f) {
                snap.audio.musicVolume * 0.45f
            } else {
                snap.audio.musicVolume
            }
            val musicAudioProc = GainAndFadeAudioProcessor(
                gain = effectiveMusicGain,
                fadeInMs = snap.audio.fadeInMs.coerceAtLeast(400L),
                fadeOutMs = snap.audio.fadeOutMs.coerceAtLeast(600L),
                totalDurationMs = outDurationMs
            )
            val editedMusicItem = EditedMediaItem.Builder(musicMedia)
                .setRemoveVideo(true)
                .setEffects(Effects(listOf(musicAudioProc), emptyList()))
                .build()
            sequences.add(EditedMediaItemSequence.Builder(editedMusicItem).build())
        }

        val composition = Composition.Builder(sequences).build()

        val targetVideoMime = if (cfg.codec == VideoExportCodec.HEVC && hasHardwareEncoderForMime(MimeTypes.VIDEO_H265)) {
            MimeTypes.VIDEO_H265
        } else {
            MimeTypes.VIDEO_H264
        }

        val transformer = Transformer.Builder(context)
            .setLooper(Looper.getMainLooper())
            .setVideoMimeType(targetVideoMime)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressPollingJob?.cancel()
                    progressPollingJob = null
                    activeTransformer = null
                    _exportProgress.value = 1f
                    handleExportFileReady(
                        context = context,
                        tempFile = tempFile,
                        meta = meta,
                        replaceOriginal = replaceOriginal,
                        onRequestWriteConsent = onRequestWriteConsent,
                        onSuccess = onSuccess,
                        onError = onError
                    )
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    progressPollingJob?.cancel()
                    progressPollingJob = null
                    activeTransformer = null
                    tempFile.delete()
                    _isExporting.value = false
                    onError(exportException.localizedMessage ?: "Failed to export video")
                }
            })
            .build()

        activeTransformer = transformer
        viewModelScope.launch(Dispatchers.Main) {
            try {
                transformer.start(composition, tempFile.absolutePath)
                progressPollingJob?.cancel()
                progressPollingJob = viewModelScope.launch {
                    val holder = ProgressHolder()
                    while (_isExporting.value && activeTransformer != null) {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            _exportProgress.value = (holder.progress / 100f).coerceIn(0f, 0.99f)
                        }
                        delay(150)
                    }
                }
            } catch (e: Exception) {
                tempFile.delete()
                activeTransformer = null
                _isExporting.value = false
                _exportProgress.value = 0f
                onError(e.localizedMessage ?: "Unable to start video export")
            }
        }
    }

    private fun handleExportFileReady(
        context: Context,
        tempFile: File,
        meta: VideoSourceMetadata,
        replaceOriginal: Boolean,
        onRequestWriteConsent: (IntentSenderRequest) -> Unit,
        onSuccess: (Uri, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            if (!replaceOriginal) {
                val savedUri = withContext(Dispatchers.IO) {
                    val baseStem = meta.displayName.substringBeforeLast('.').ifBlank { "Video" }
                    val outName = "${baseStem}_edited_${System.currentTimeMillis()}.mp4"
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, outName)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/PixelGallery")
                            put(MediaStore.Video.Media.IS_PENDING, 1)
                        }
                    }
                    val destUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext null
                    try {
                        val outStream = context.contentResolver.openOutputStream(destUri)
                        if (outStream == null) {
                            runCatching { context.contentResolver.delete(destUri, null, null) }
                            return@withContext null
                        }
                        outStream.use { out ->
                            FileInputStream(tempFile).use { input -> input.copyTo(out, bufferSize = 131_072) }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            values.clear()
                            values.put(MediaStore.Video.Media.IS_PENDING, 0)
                            context.contentResolver.update(destUri, values, null, null)
                        } else {
                            try {
                                val filePath = queryDataPath(context, destUri)
                                if (filePath != null) {
                                    MediaScannerConnection.scanFile(context, arrayOf(filePath), arrayOf("video/mp4"), null)
                                }
                            } catch (_: Exception) {
                            }
                        }
                        destUri
                    } catch (_: Exception) {
                        runCatching { context.contentResolver.delete(destUri, null, null) }
                        null
                    } finally {
                        tempFile.delete()
                    }
                }
                _isExporting.value = false
                if (savedUri != null) {
                    val id = savedUri.lastPathSegment?.toLongOrNull() ?: -1L
                    notifyMediaSaved(savedUri, id, "save_copy")
                    onSuccess(savedUri, id)
                } else {
                    onError("Failed to save exported video copy")
                }
            } else {
                val writeOutcome = withContext(Dispatchers.IO) {
                    if (!tempFile.exists() || tempFile.length() == 0L) {
                        tempFile.delete()
                        return@withContext ReplaceOutcome.Failure("Exported video file is empty")
                    }
                    try {
                        context.contentResolver.openOutputStream(meta.uri, "wt")?.use { out ->
                            FileInputStream(tempFile).use { input -> input.copyTo(out, bufferSize = 131_072) }
                        } ?: return@withContext ReplaceOutcome.Failure("Unable to open original file")
                        val values = ContentValues().apply {
                            put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
                        }
                        context.contentResolver.update(meta.uri, values, null, null)
                        tempFile.delete()
                        ReplaceOutcome.Success
                    } catch (se: SecurityException) {
                        val sender = createWriteRequestSender(context, meta.uri)
                        if (sender != null) {
                            ReplaceOutcome.NeedsConsent(sender)
                        } else {
                            tempFile.delete()
                            ReplaceOutcome.Failure(se.message ?: "Write permission required")
                        }
                    } catch (e: Exception) {
                        tempFile.delete()
                        ReplaceOutcome.Failure(e.message ?: "Failed to overwrite video")
                    }
                }

                when (writeOutcome) {
                    ReplaceOutcome.Success -> {
                        _isExporting.value = false
                        val id = meta.uri.lastPathSegment?.toLongOrNull() ?: -1L
                        notifyMediaSaved(meta.uri, id, "replace")
                        onSuccess(meta.uri, id)
                    }
                    is ReplaceOutcome.NeedsConsent -> {
                        pendingTempOutputFile = tempFile
                        pendingReplaceTargetUri = meta.uri
                        onRequestWriteConsent(IntentSenderRequest.Builder(writeOutcome.sender).build())
                    }
                    is ReplaceOutcome.Failure -> {
                        _isExporting.value = false
                        onError(writeOutcome.message)
                    }
                }
            }
        }
    }

    private fun readVideoMetadata(context: Context, uri: Uri): VideoSourceMetadata {
        val retriever = MediaMetadataRetriever()
        var width = 1080
        var height = 1920
        var durationMs = 0L
        var bitrateBps = 8_000_000L
        var fps = 30
        var mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
        var hasAudio = true
        var displayName = resolveDisplayName(context, uri) ?: "Video.mp4"
        var sizeBytes = 0L

        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0) c.getString(nIdx)?.let { displayName = it }
                    if (sIdx >= 0 && !c.isNull(sIdx)) sizeBytes = c.getLong(sIdx)
                }
            }
        } catch (_: Exception) {
        }

        try {
            retriever.setDataSource(context, uri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot % 180 != 0) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 8_000_000L
            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            if (captureFps != null && captureFps > 0f) {
                fps = captureFps.roundToInt()
            } else if (durationMs > 0L) {
                val frames = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                if (frames != null) {
                    fps = ((frames * 1000f) / durationMs).roundToInt().coerceIn(15, 120)
                }
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mimeType = it }
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)?.equals("yes", ignoreCase = true) ?: true
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        return VideoSourceMetadata(
            uri = uri,
            displayName = displayName,
            mimeType = mimeType,
            width = width.coerceAtLeast(1),
            height = height.coerceAtLeast(1),
            durationMs = durationMs.coerceAtLeast(500L),
            bitrateBps = bitrateBps,
            fps = fps,
            fileSizeBytes = sizeBytes,
            hasAudio = hasAudio
        )
    }

    private fun hasHardwareEncoderForMime(mimeType: String): Boolean {
        return try {
            val list = android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Progressive filmstrip loader so the trim timeline is never blank:
     * 1. Immediately displays a single fast thumbnail (MediaStore loadThumbnail on API 29+ or sync keyframe) across all slots.
     * 2. Progressively fills real keyframe-aligned thumbnails across the duration using OPTION_CLOSEST_SYNC (fast on 4K/HEVC).
     */
    private suspend fun decodeFilmstripProgressive(context: Context, uri: Uri, durationMs: Long) {
        val count = 10
        val slots = arrayOfNulls<Bitmap>(count)

        // Stage 1: instant single thumbnail so timeline appears right away
        val seed = withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    context.contentResolver.loadThumbnail(uri, android.util.Size(160, 160), null)
                }.getOrNull()
            } else null
        }
        if (seed != null) {
            for (i in 0 until count) slots[i] = seed
            _filmstripThumbnails.value = slots.filterNotNull()
        }

        // Stage 2: fast keyframe filmstrip streaming in chunks
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val safeDur = durationMs.coerceAtLeast(1000L)
                for (i in 0 until count) {
                    val timeUs = (safeDur * i / (count - 1).coerceAtLeast(1)) * 1000L
                    val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            160,
                            160
                        )
                    } else {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } ?: continue
                    if (i == 0 && slots[0] == null) {
                        for (j in 0 until count) slots[j] = frame
                    } else {
                        slots[i] = frame
                    }
                    // Publish immediately for frame 0, then every 2 frames to keep UI updates light
                    if (i == 0 || i == 2 || i == 4 || i == 6 || i == count - 1) {
                        _filmstripThumbnails.value = slots.filterNotNull()
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryDataPath(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun createWriteRequestSender(context: Context, uri: Uri): IntentSender? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    private fun updateHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun defaultSnapshot(durationMs: Long) = VideoEditSnapshot(
        trimStartMs = 0L,
        trimEndMs = durationMs.coerceAtLeast(500L),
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
    )

    private fun recycleThumbnails() {
        _filmstripThumbnails.value.forEach { bmp ->
            try {
                if (!bmp.isRecycled) bmp.recycle()
            } catch (_: Exception) {
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelExport()
        cancelPreviewBake()
        bakedPreviewFile?.let { runCatching { it.delete() } }
        bakedPreviewFile = null
        recycleThumbnails()
    }

    private sealed class ReplaceOutcome {
        data object Success : ReplaceOutcome()
        data class NeedsConsent(val sender: IntentSender) : ReplaceOutcome()
        data class Failure(val message: String) : ReplaceOutcome()
    }

    private fun notifyMediaSaved(uri: Uri, id: Long, action: String) {
        val originalId = _sourceMeta.value?.uri?.lastPathSegment?.toLongOrNull()
        MediaEventBus.lastSavedUri.value = uri
        MediaEventBus.editCompletion.value = EditResultEvent(
            action = action,
            uri = uri,
            id = id,
            originalId = originalId
        )
    }
}
