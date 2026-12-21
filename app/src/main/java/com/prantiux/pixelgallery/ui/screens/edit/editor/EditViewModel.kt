package com.prantiux.pixelgallery.ui.screens.edit.editor

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.prantiux.pixelgallery.data.AppDatabase
import com.prantiux.pixelgallery.data.MediaEntity
import com.prantiux.pixelgallery.domain.model.editor.Adjustment
import com.prantiux.pixelgallery.domain.model.editor.AppliedImageFilter
import com.prantiux.pixelgallery.domain.model.editor.DrawMode
import com.prantiux.pixelgallery.domain.model.editor.DrawType
import com.prantiux.pixelgallery.domain.model.editor.ImageFilter
import com.prantiux.pixelgallery.domain.model.editor.PathProperties
import com.prantiux.pixelgallery.domain.model.editor.SaveFormat
import com.prantiux.pixelgallery.domain.model.editor.VariableFilter
import com.prantiux.pixelgallery.model.EditResultEvent
import com.prantiux.pixelgallery.model.MediaEventBus
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Crop
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Flip
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Markup
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Rotate90CW
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Borders
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Brightness
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Contrast
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Denoise
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Rotate
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Saturation
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Sharpness
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.VariableFilterTypes
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Vignette
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Warmth
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.applyColorMatrix
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.resizeBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class EditViewModel : ViewModel() {

    private val _originalBitmap = MutableStateFlow<Bitmap?>(null)
    val originalBitmap = _originalBitmap.asStateFlow()

    private val _targetBitmap = MutableStateFlow<Bitmap?>(null)
    val targetBitmap = _targetBitmap.asStateFlow()

    private val _previewMatrix = MutableStateFlow<ColorMatrix?>(null)
    val previewMatrix = _previewMatrix.asStateFlow()

    private val _previewRotation = MutableStateFlow(0f)
    val previewRotation = _previewRotation.asStateFlow()

    private val _previewRotation90 = MutableStateFlow(0f)
    val previewRotation90 = _previewRotation90.asStateFlow()

    private val _previewFlipH = MutableStateFlow(false)
    val previewFlipH = _previewFlipH.asStateFlow()

    private val _currentBitmap = MutableStateFlow<Bitmap?>(null)
    val currentBitmap = _currentBitmap.asStateFlow()

    private val _appliedAdjustments = MutableStateFlow<List<Adjustment>>(emptyList())
    val appliedAdjustments = _appliedAdjustments.asStateFlow()

    private val activeMedia = MutableStateFlow<Uri?>(null)

    private val _isSaving = MutableStateFlow(false)
    val isSaving = _isSaving.asStateFlow()

    private val _canOverride = MutableStateFlow(false)
    val canOverride = _canOverride.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing = _isProcessing.asStateFlow()

    private val _uri = MutableStateFlow<Uri?>(null)
    val uri = _uri.asStateFlow()

    private val _paths = MutableStateFlow<List<Pair<Path, PathProperties>>>(emptyList())
    val paths = _paths.asStateFlow()

    private val _pathsUndone = MutableStateFlow<List<Pair<Path, PathProperties>>>(emptyList())
    val pathsUndone = _pathsUndone.asStateFlow()

    private val _currentPosition = MutableStateFlow(Offset.Unspecified)
    val currentPosition = _currentPosition.asStateFlow()

    private val _previousPosition = MutableStateFlow(Offset.Unspecified)
    val previousPosition = _previousPosition.asStateFlow()

    private val _drawMode = MutableStateFlow(DrawMode.Draw)
    val drawMode = _drawMode.asStateFlow()

    private val _drawType = MutableStateFlow(DrawType.Stylus)
    val drawType = _drawType.asStateFlow()

    private val _currentPath = MutableStateFlow(Path())
    val currentPath = _currentPath.asStateFlow()

    private val _currentPathProperty = MutableStateFlow(PathProperties())
    val currentPathProperty = _currentPathProperty.asStateFlow()

    private val undoHistory = mutableListOf<List<Adjustment>>()
    private val redoHistory = mutableListOf<List<Adjustment>>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo = _canRedo.asStateFlow()

    private val _canSave = MutableStateFlow(false)
    val canSave = _canSave.asStateFlow()

    private val _filterIntensity = MutableStateFlow(1f)
    val filterIntensity = _filterIntensity.asStateFlow()

    private val _previewVignette = MutableStateFlow(0f)
    val previewVignette = _previewVignette.asStateFlow()

    private val _previewBlur = MutableStateFlow(0f)
    val previewBlur = _previewBlur.asStateFlow()

    private val _previewSharpness = MutableStateFlow(0f)
    val previewSharpness = _previewSharpness.asStateFlow()

    private val _activeFilterFlow = MutableStateFlow<ImageFilter?>(null)
    val activeFilter = _activeFilterFlow.asStateFlow()
    private var _activeFilter: ImageFilter?
        get() = _activeFilterFlow.value
        set(value) {
            _activeFilterFlow.value = value
        }

    private var _previewJob: Job? = null
    private var _filterPreviewJob: Job? = null
    private var applyDrawingJob: Job? = null
    val mutex = Mutex()

    private var lastExtractedMarkupIndex: Int? = null
    private var pendingRotate90Count = 0
    private var pendingFlipHCount = 0
    private var stateRevision = 0L
    private var committedPreviewCache: Pair<Long, Bitmap>? = null
    private var scrubBaseCache: Pair<String, Bitmap>? = null
    private var previewBaseCache: Pair<Bitmap, Bitmap>? = null

    private fun hasUncommittedFilter(): Boolean {
        val active = _activeFilterFlow.value ?: return false
        if (active.name == "None") return false
        val committed = _appliedAdjustments.value.filterIsInstance<AppliedImageFilter>().lastOrNull()
        return committed == null ||
            committed.filter.name != active.name ||
            abs(committed.intensity - _filterIntensity.value) > 1e-4f
    }

    private fun updateUndoRedoAndSaveState() {
        val pendingFilter = hasUncommittedFilter()
        _canUndo.value = undoHistory.isNotEmpty() || pendingFilter
        _canRedo.value = redoHistory.isNotEmpty()
        _canSave.value = _appliedAdjustments.value.isNotEmpty() ||
            (_activeFilterFlow.value != null && _activeFilterFlow.value!!.name != "None")
    }

    private fun Adjustment.getColorMatrix(): ColorMatrix? = when (this) {
        is VariableFilter -> colorMatrix()
        is ImageFilter -> colorMatrix()
        else -> null
    }

    /**
     * Replays [adjustments] non-destructively onto [base]. Consecutive matrix-based
     * operations are multiplied into a single [ColorMatrix] pass to avoid intermediate
     * 8-bit quantization losses and speed up replay.
     */
    private fun replayAdjustments(base: Bitmap, adjustments: List<Adjustment>, recycleIntermediates: Boolean = false): Bitmap {
        if (adjustments.isEmpty()) return base
        var current = base
        var pendingMatrix: ColorMatrix? = null

        fun flushMatrix() {
            val matrix = pendingMatrix ?: return
            val next = applyColorMatrix(current, matrix.values)
            if (recycleIntermediates && next !== current && current !== base) {
                current.recycle()
            }
            current = next
            pendingMatrix = null
        }

        for (adjustment in adjustments) {
            val matrix = adjustment.getColorMatrix()
            if (matrix != null) {
                pendingMatrix = (pendingMatrix ?: identityColorMatrix()).also { it.timesAssign(matrix) }
            } else {
                flushMatrix()
                val next = adjustment.apply(current)
                if (recycleIntermediates && next !== current && current !== base) {
                    current.recycle()
                }
                current = next
            }
        }
        flushMatrix()
        return current
    }

    private fun renderCommittedBitmap(): Bitmap? {
        val orig = _originalBitmap.value ?: return null
        committedPreviewCache?.let { (rev, bmp) ->
            if (rev == stateRevision) return bmp
        }
        val rendered = replayAdjustments(orig, _appliedAdjustments.value)
        committedPreviewCache = stateRevision to rendered
        return rendered
    }

    private fun renderBaseExcluding(keyName: String, predicate: (Adjustment) -> Boolean): Bitmap? {
        val orig = _originalBitmap.value ?: return null
        val cacheKey = "$keyName|$stateRevision"
        scrubBaseCache?.let { (key, bmp) ->
            if (key == cacheKey) return bmp
        }
        val filtered = _appliedAdjustments.value.filterNot(predicate)
        val rendered = replayAdjustments(orig, filtered)
        scrubBaseCache = cacheKey to rendered
        return rendered
    }

    private fun syncActiveFilterFromAdjustments(adjustments: List<Adjustment>) {
        val lastFilter = adjustments.filterIsInstance<AppliedImageFilter>().lastOrNull()
        if (lastFilter != null) {
            _activeFilter = lastFilter.filter
            _filterIntensity.value = lastFilter.intensity
        } else {
            _activeFilter = null
            _filterIntensity.value = 1f
        }
    }

    private suspend fun commitAdjustmentsLocked(newAdjustments: List<Adjustment>, recordUndo: Boolean = true) {
        _previewJob?.cancel()
        _filterPreviewJob?.cancel()
        val orig = _originalBitmap.value ?: return
        val oldAdjustments = _appliedAdjustments.value
        if (recordUndo && oldAdjustments != newAdjustments) {
            undoHistory.add(oldAdjustments)
            if (undoHistory.size > MAX_UNDO_STEPS) {
                undoHistory.removeAt(0)
            }
            redoHistory.clear()
        }
        stateRevision++
        scrubBaseCache = null
        previewBaseCache = null

        val rendered = replayAdjustments(orig, newAdjustments)
        committedPreviewCache = stateRevision to rendered

        withContext(Dispatchers.Main) {
            _appliedAdjustments.value = newAdjustments
            _currentBitmap.value = rendered
            _targetBitmap.value = rendered
            _previewMatrix.value = null
            _previewRotation.value = 0f
            _previewRotation90.value = pendingRotate90Count * 90f
            _previewFlipH.value = (pendingFlipHCount % 2) != 0
            clearGpuPreviewEffects()
            syncActiveFilterFromAdjustments(newAdjustments)
            _canOverride.value = true
            updateUndoRedoAndSaveState()
        }
    }

    private suspend fun commitFilterLocked() {
        val active = _activeFilter
        val intensity = _filterIntensity.value.coerceIn(0f, 1f)
        val currentList = _appliedAdjustments.value
        val existingIdx = currentList.indexOfLast { it is ImageFilter }

        if (active == null || active.name == "None" || intensity <= 0f) {
            if (existingIdx != -1) {
                val updated = currentList.filterNot { it is ImageFilter }
                commitAdjustmentsLocked(updated, recordUndo = true)
            } else {
                withContext(Dispatchers.Main) {
                    _activeFilter = null
                    _filterIntensity.value = 1f
                    _previewMatrix.value = null
                    _currentBitmap.value = renderCommittedBitmap()
                    updateUndoRedoAndSaveState()
                }
            }
            return
        }

        if (!hasUncommittedFilter()) {
            withContext(Dispatchers.Main) {
                _previewMatrix.value = null
                _currentBitmap.value = renderCommittedBitmap()
                updateUndoRedoAndSaveState()
            }
            return
        }

        val appliedFilter = AppliedImageFilter(active, intensity)
        val updated = currentList.toMutableList()
        if (existingIdx != -1) {
            updated[existingIdx] = appliedFilter
        } else {
            updated.add(appliedFilter)
        }
        commitAdjustmentsLocked(updated, recordUndo = true)
    }

    private fun bestSaveFormat(context: Context): SaveFormat {
        val mime = context.contentResolver.getType(activeMedia.value ?: Uri.EMPTY)?.lowercase()
        return when {
            mime?.contains("png") == true -> SaveFormat.PNG
            mime?.contains("webp") == true -> SaveFormat.WEBP_LOSSY
            else -> SaveFormat.JPEG
        }
    }

    fun addPath(path: Path, properties: PathProperties) {
        _paths.value += path to properties
    }

    fun clearPathsUndone() {
        _pathsUndone.value = emptyList()
    }

    fun setCurrentPosition(offset: Offset) {
        _currentPosition.value = offset
    }

    fun setPreviousPosition(offset: Offset) {
        _previousPosition.value = offset
    }

    fun setDrawMode(mode: DrawMode) {
        setCurrentPathProperty(
            _currentPathProperty.value.copy(
                eraseMode = mode == DrawMode.Erase
            )
        )
        _drawMode.value = mode
    }

    fun setDrawType(type: DrawType) {
        when (type) {
            DrawType.Stylus -> {
                setCurrentPathProperty(
                    _currentPathProperty.value.copy(
                        strokeWidth = 20f,
                        color = _currentPathProperty.value.color.copy(alpha = 1f),
                        strokeCap = StrokeCap.Round
                    )
                )
            }

            DrawType.Highlighter -> {
                setCurrentPathProperty(
                    _currentPathProperty.value.copy(
                        strokeWidth = 30f,
                        color = _currentPathProperty.value.color.copy(alpha = 0.4f),
                        strokeCap = StrokeCap.Square
                    )
                )
            }

            DrawType.Marker -> {
                setCurrentPathProperty(
                    _currentPathProperty.value.copy(
                        strokeWidth = 40f,
                        color = _currentPathProperty.value.color.copy(alpha = 1f),
                        strokeCap = StrokeCap.Round
                    )
                )
            }
        }
        _drawType.value = type
    }

    fun setCurrentPath(path: Path) {
        _currentPath.value = path
    }

    fun setCurrentPathProperty(properties: PathProperties) {
        _currentPathProperty.value = properties
    }

    fun undoLastPath() {
        val paths = _paths.value
        if (paths.isNotEmpty()) {
            val lastPath = paths.last()
            _paths.value = paths.dropLast(1)
            _pathsUndone.value += lastPath
        }
    }

    fun redoLastPath() {
        val pathsUndone = _pathsUndone.value
        if (pathsUndone.isNotEmpty()) {
            val lastPath = pathsUndone.last()
            _pathsUndone.value = pathsUndone.dropLast(1)
            _paths.value += lastPath
        }
    }

    fun clearDrawingBoard() {
        _paths.value = emptyList()
        _pathsUndone.value = emptyList()
        _currentPath.value = Path()
        _currentPathProperty.value = PathProperties()
        _drawMode.value = DrawMode.Draw
    }

    fun setSourceData(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uri.value = uri
            activeMedia.value = uri
            _canOverride.value = true
            setOriginalBitmap(context)
        }
    }

    private fun setOriginalBitmap(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = try {
                val request = ImageRequest.Builder(context)
                    .data(_uri.value)
                    .size(PREVIEW_MAX_DIMENSION)
                    .scale(Scale.FIT)
                    .bitmapConfig(Bitmap.Config.ARGB_8888)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request)
                (result as? SuccessResult)?.drawable?.let { drawable ->
                    (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                        ?: drawable.toBitmap()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            } ?: return@launch

            val safeBitmap = if (loaded.config != Bitmap.Config.ARGB_8888) {
                loaded.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                loaded
            }

            mutex.withLock {
                undoHistory.clear()
                redoHistory.clear()
                stateRevision++
                committedPreviewCache = stateRevision to safeBitmap
                scrubBaseCache = null
                previewBaseCache = null

                withContext(Dispatchers.Main) {
                    _originalBitmap.value = safeBitmap
                    _currentBitmap.value = safeBitmap
                    _targetBitmap.value = safeBitmap
                    _appliedAdjustments.value = emptyList()
                    _activeFilter = null
                    _filterIntensity.value = 1f
                    _previewMatrix.value = null
                    _previewRotation.value = 0f
                    _previewRotation90.value = 0f
                    _previewFlipH.value = false
                    clearGpuPreviewEffects()
                    _isSaving.value = false
                    updateUndoRedoAndSaveState()
                }
            }
        }
    }

    fun removeLast() {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                if (hasUncommittedFilter()) {
                    _filterPreviewJob?.cancel()
                    val prevFilter = _appliedAdjustments.value.filterIsInstance<AppliedImageFilter>().lastOrNull()
                    val rendered = renderCommittedBitmap()
                    withContext(Dispatchers.Main) {
                        _activeFilter = prevFilter?.filter
                        _filterIntensity.value = prevFilter?.intensity ?: 1f
                        _previewMatrix.value = null
                        _currentBitmap.value = rendered
                        clearGpuPreviewEffects()
                        updateUndoRedoAndSaveState()
                    }
                    return@withLock
                }

                if (undoHistory.isNotEmpty()) {
                    redoHistory.add(_appliedAdjustments.value)
                    val previous = undoHistory.removeAt(undoHistory.lastIndex)
                    commitAdjustmentsLocked(previous, recordUndo = false)
                }
            }
        }
    }

    fun redoLast() {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                if (redoHistory.isEmpty()) return@withLock
                undoHistory.add(_appliedAdjustments.value)
                if (undoHistory.size > MAX_UNDO_STEPS) {
                    undoHistory.removeAt(0)
                }
                val restored = redoHistory.removeAt(redoHistory.lastIndex)
                commitAdjustmentsLocked(restored, recordUndo = false)
            }
        }
    }

    fun setFilterIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        _filterIntensity.value = clamped
        val filter = _activeFilter ?: return

        _filterPreviewJob?.cancel()
        _filterPreviewJob = viewModelScope.launch(Dispatchers.Default) {
            val baseBitmap = renderBaseExcluding(FILTER_BASE_KEY) { it is ImageFilter } ?: return@launch
            val blendedMatrix = if (clamped <= 0f) {
                null
            } else {
                lerpColorMatrix(identityColorMatrix(), filter.colorMatrix(), clamped)
            }
            withContext(Dispatchers.Main) {
                _currentBitmap.value = baseBitmap
                _previewMatrix.value = blendedMatrix
                updateUndoRedoAndSaveState()
            }
        }
    }

    private fun identityColorMatrix(): ColorMatrix = ColorMatrix(
        floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )

    private fun lerpColorMatrix(from: ColorMatrix, to: ColorMatrix?, t: Float): ColorMatrix {
        if (to == null) return from
        val result = FloatArray(20)
        for (i in 0 until 20) {
            result[i] = from.values[i] + t * (to.values[i] - from.values[i])
        }
        return ColorMatrix(result)
    }

    fun removeKind(variableFilterTypes: VariableFilterTypes) {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                commitFilterLocked()
                val updated = _appliedAdjustments.value.filterNot {
                    it.name.equals(variableFilterTypes.name, ignoreCase = true)
                }
                if (updated.size != _appliedAdjustments.value.size) {
                    commitAdjustmentsLocked(updated, recordUndo = true)
                }
            }
        }
    }

    /**
     * One-tap balanced enhancement preset compatible with undo/redo history.
     */
    fun autoEnhance() {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                commitFilterLocked()
                val current = _appliedAdjustments.value.toMutableList()
                val targets: List<Adjustment> = listOf(
                    Brightness(0.05f),
                    Contrast(1.12f),
                    Saturation(1.10f),
                    Warmth(0.04f)
                )
                targets.forEach { target ->
                    val existingIdx = current.indexOfLast { it.name.equals(target.name, ignoreCase = true) }
                    if (existingIdx != -1) {
                        current[existingIdx] = target
                    } else {
                        current.add(target)
                    }
                }
                commitAdjustmentsLocked(current, recordUndo = true)
            }
        }
    }

    fun applyAdjustment(adjustment: Adjustment) {
        viewModelScope.launch(Dispatchers.IO) {
            _isProcessing.value = true
            try {
                mutex.withLock {
                    commitFilterLocked()
                    val currentList = _appliedAdjustments.value.toMutableList()
                    val isDefaultVar = adjustment is VariableFilter &&
                        abs(adjustment.value - adjustment.defaultValue) < 1e-4f

                    when (adjustment) {
                        is VariableFilter -> {
                            val existingIdx = currentList.indexOfLast {
                                it.name.equals(adjustment.name, ignoreCase = true)
                            }
                            if (isDefaultVar) {
                                if (existingIdx != -1) {
                                    currentList.removeAll {
                                        it.name.equals(adjustment.name, ignoreCase = true)
                                    }
                                    commitAdjustmentsLocked(currentList, recordUndo = true)
                                } else {
                                    withContext(Dispatchers.Main) {
                                        _currentBitmap.value = renderCommittedBitmap()
                                        _previewMatrix.value = null
                                        if (adjustment is Rotate) _previewRotation.value = 0f
                                        clearGpuPreviewEffects()
                                        updateUndoRedoAndSaveState()
                                    }
                                }
                            } else {
                                if (existingIdx != -1) {
                                    currentList[existingIdx] = adjustment
                                } else {
                                    currentList.add(adjustment)
                                }
                                commitAdjustmentsLocked(currentList, recordUndo = true)
                            }
                        }

                        is ImageFilter -> {
                            val wrapped = if (adjustment is AppliedImageFilter) adjustment else AppliedImageFilter(adjustment, 1f)
                            val existingIdx = currentList.indexOfLast { it is ImageFilter }
                            if (wrapped.filter.name == "None") {
                                if (existingIdx != -1) {
                                    currentList.removeAll { it is ImageFilter }
                                    commitAdjustmentsLocked(currentList, recordUndo = true)
                                }
                            } else {
                                if (existingIdx != -1) {
                                    currentList[existingIdx] = wrapped
                                } else {
                                    currentList.add(wrapped)
                                }
                                commitAdjustmentsLocked(currentList, recordUndo = true)
                            }
                        }

                        else -> {
                            currentList.add(adjustment)
                            lastExtractedMarkupIndex = null
                            if (adjustment is Rotate90CW) {
                                pendingRotate90Count = (pendingRotate90Count - 1).coerceAtLeast(0)
                            } else if (adjustment is Flip) {
                                pendingFlipHCount = (pendingFlipHCount - 1).coerceAtLeast(0)
                            }
                            commitAdjustmentsLocked(currentList, recordUndo = true)
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    _isProcessing.value = false
                }
            }
        }
    }

    /**
     * Extracts and removes the latest Crop adjustment if it is the very last adjustment in the stack.
     * This allows the UI to re-enter the Crop Scrubber in the pre-cropped state and restore the crop UI parameters.
     */
    suspend fun extractAndRemoveLastCrop(): Crop? = mutex.withLock {
        val currentList = _appliedAdjustments.value
        val lastCrop = currentList.lastOrNull() as? Crop ?: return@withLock null
        val updated = currentList.dropLast(1)
        stateRevision++
        scrubBaseCache = null
        previewBaseCache = null

        val orig = _originalBitmap.value
        val restored = if (orig != null) {
            withContext(Dispatchers.Default) {
                replayAdjustments(orig, updated)
            }
        } else null
        if (restored != null) {
            committedPreviewCache = stateRevision to restored
        }
        withContext(Dispatchers.Main) {
            _appliedAdjustments.value = updated
            _currentBitmap.value = restored
            _targetBitmap.value = restored
            updateUndoRedoAndSaveState()
        }
        lastCrop
    }

    fun restoreCrop(crop: Crop) {
        viewModelScope.launch(Dispatchers.IO) {
            _isProcessing.value = true
            try {
                mutex.withLock {
                    val updated = _appliedAdjustments.value + crop
                    commitAdjustmentsLocked(updated, recordUndo = false)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    _isProcessing.value = false
                }
            }
        }
    }

    fun applyRotate90() {
        pendingRotate90Count++
        _previewRotation90.value += 90f
        applyAdjustment(Rotate90CW(90f))
    }

    fun applyFlipH() {
        pendingFlipHCount++
        _previewFlipH.value = !_previewFlipH.value
        applyAdjustment(Flip(horizontal = true))
    }

    fun applyDrawing(
        graphicsImage: Bitmap,
        sessionTextAnnotations: List<com.prantiux.pixelgallery.domain.model.editor.TextAnnotation> = emptyList(),
        onFinish: () -> Unit
    ) {
        val capturedPaths = _paths.value.toList()
        val capturedUndone = _pathsUndone.value.toList()
        applyDrawingJob?.cancel()
        applyDrawingJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val baseBitmap = mutex.withLock {
                    commitFilterLocked()
                    renderCommittedBitmap()
                }
                if (baseBitmap != null && baseBitmap.width > 0 && baseBitmap.height > 0 &&
                    graphicsImage.width > 0 && graphicsImage.height > 0
                ) {
                    val safeCopy = graphicsImage.copy(Bitmap.Config.ARGB_8888, false)
                    val hasDrawnPixels = hasNonTransparentPixels(safeCopy)
                    if (hasDrawnPixels || capturedPaths.isNotEmpty() || sessionTextAnnotations.isNotEmpty()) {
                        val scaledOverlay = if (
                            safeCopy.width == baseBitmap.width && safeCopy.height == baseBitmap.height
                        ) {
                            safeCopy
                        } else {
                            safeCopy.scale(baseBitmap.width, baseBitmap.height).also {
                                if (!safeCopy.isRecycled) safeCopy.recycle()
                            }
                        }
                        mutex.withLock {
                            val currentList = _appliedAdjustments.value.toMutableList()
                            val insertIdx = (lastExtractedMarkupIndex ?: currentList.size).coerceIn(0, currentList.size)
                            lastExtractedMarkupIndex = null
                            currentList.add(
                                insertIdx,
                                Markup(
                                    overlayBitmap = scaledOverlay,
                                    sessionPaths = capturedPaths,
                                    sessionPathsUndone = capturedUndone,
                                    sessionTextAnnotations = sessionTextAnnotations
                                )
                            )
                            commitAdjustmentsLocked(currentList, recordUndo = true)
                        }
                    } else if (!safeCopy.isRecycled) {
                        safeCopy.recycle()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                withContext(Dispatchers.Main) {
                    clearDrawingBoard()
                    onFinish()
                }
            }
        }
    }

    /**
     * Extracts the latest Markup adjustment back into live editable vector strokes & text
     * if no geometry-changing transform (crop, rotate, flip, borders) happened after it.
     */
    suspend fun extractLastMarkupIfEditable(): Markup? = mutex.withLock {
        val currentList = _appliedAdjustments.value
        val lastMarkupIdx = currentList.indexOfLast { it is Markup }
        if (lastMarkupIdx == -1) {
            lastExtractedMarkupIndex = null
            return@withLock null
        }
        val trailingAdjustments = currentList.subList(lastMarkupIdx + 1, currentList.size)
        val hasGeometryAfter = trailingAdjustments.any {
            it is Crop ||
                it is com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Rotate90CW ||
                it is com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Rotate ||
                it is Flip ||
                it is com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Borders
        }
        if (hasGeometryAfter) {
            lastExtractedMarkupIndex = null
            return@withLock null
        }
        lastExtractedMarkupIndex = lastMarkupIdx
        val markup = currentList[lastMarkupIdx] as? Markup ?: return@withLock null
        val updated = currentList.toMutableList().apply { removeAt(lastMarkupIdx) }
        stateRevision++
        scrubBaseCache = null
        previewBaseCache = null

        val orig = _originalBitmap.value
        val restored = if (orig != null) {
            withContext(Dispatchers.Default) {
                replayAdjustments(orig, updated)
            }
        } else null
        if (restored != null) {
            committedPreviewCache = stateRevision to restored
        }
        withContext(Dispatchers.Main) {
            _appliedAdjustments.value = updated
            _currentBitmap.value = restored
            _targetBitmap.value = restored
            _paths.value = markup.sessionPaths
            _pathsUndone.value = markup.sessionPathsUndone
            updateUndoRedoAndSaveState()
        }
        markup
    }

    fun restoreMarkupBackup(markup: Markup) {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                val currentList = _appliedAdjustments.value.toMutableList()
                val insertIdx = (lastExtractedMarkupIndex ?: currentList.size).coerceIn(0, currentList.size)
                lastExtractedMarkupIndex = null
                currentList.add(insertIdx, markup)
                commitAdjustmentsLocked(currentList, recordUndo = false)
            }
        }
    }

    private fun hasNonTransparentPixels(bitmap: Bitmap): Boolean {
        val pixels = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(pixels, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (p in pixels) {
                if ((p ushr 24) != 0) return true
            }
        }
        return false
    }

    fun toggleFilter(filter: ImageFilter) {
        _filterPreviewJob?.cancel()
        if (filter.name != "None") {
            _activeFilter = filter
            _filterIntensity.value = 1f
            _filterPreviewJob = viewModelScope.launch(Dispatchers.Default) {
                val baseBitmap = renderBaseExcluding(FILTER_BASE_KEY) { it is ImageFilter } ?: return@launch
                val matrix = filter.colorMatrix()
                val rendered = if (matrix == null) filter.apply(previewBaseFor(baseBitmap)) else baseBitmap
                withContext(Dispatchers.Main) {
                    _currentBitmap.value = rendered
                    _previewMatrix.value = matrix
                    clearGpuPreviewEffects()
                    updateUndoRedoAndSaveState()
                }
            }
        } else {
            _activeFilter = null
            _filterIntensity.value = 1f
            viewModelScope.launch(Dispatchers.IO) {
                mutex.withLock {
                    if (_appliedAdjustments.value.any { it is ImageFilter }) {
                        val updated = _appliedAdjustments.value.filterNot { it is ImageFilter }
                        commitAdjustmentsLocked(updated, recordUndo = true)
                    } else {
                        val committed = renderCommittedBitmap()
                        withContext(Dispatchers.Main) {
                            _currentBitmap.value = committed
                            _previewMatrix.value = null
                            clearGpuPreviewEffects()
                            updateUndoRedoAndSaveState()
                        }
                    }
                }
            }
        }
    }

    /**
     * Bake the currently previewed filter into the adjustment stack.
     * Called when navigating away from the Filters section or before saving.
     */
    fun commitFilter() {
        viewModelScope.launch(Dispatchers.IO) {
            _isProcessing.value = true
            try {
                _filterPreviewJob?.cancel()
                mutex.withLock {
                    commitFilterLocked()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    _isProcessing.value = false
                }
            }
        }
    }

    private fun clearGpuPreviewEffects() {
        _previewVignette.value = 0f
        _previewBlur.value = 0f
        _previewSharpness.value = 0f
    }

    private fun previewBaseFor(base: Bitmap): Bitmap {
        previewBaseCache?.let { (original, scaled) ->
            if (original === base) return scaled
        }
        val scaled = if (base.width > 1280 || base.height > 1280) {
            resizeBitmap(base, 1280, 1280)
        } else base
        previewBaseCache = base to scaled
        return scaled
    }

    fun previewAdjustment(adjustment: Adjustment) {
        _previewJob?.cancel()
        if (adjustment is Rotate) {
            _previewRotation.value = adjustment.value
            return
        }

        _previewJob = viewModelScope.launch(Dispatchers.Default) {
            val baseBitmap = renderBaseExcluding(adjustment.name) {
                it.name.equals(adjustment.name, ignoreCase = true)
            } ?: return@launch

            when {
                adjustment is Vignette -> {
                    withContext(Dispatchers.Main) {
                        _currentBitmap.value = baseBitmap
                        _previewMatrix.value = null
                        _previewVignette.value = adjustment.value
                        _previewBlur.value = 0f
                        _previewSharpness.value = 0f
                    }
                }

                adjustment is Denoise -> {
                    withContext(Dispatchers.Main) {
                        _currentBitmap.value = baseBitmap
                        _previewMatrix.value = null
                        _previewBlur.value = adjustment.value
                        _previewVignette.value = 0f
                        _previewSharpness.value = 0f
                    }
                    if (adjustment.value > 0f) {
                        delay(70)
                        if (!isActive) return@launch
                        val proxy = previewBaseFor(baseBitmap)
                        val result = adjustment.apply(proxy)
                        if (!isActive) return@launch
                        withContext(Dispatchers.Main) {
                            _currentBitmap.value = result
                            _previewBlur.value = 0f
                        }
                    }
                }

                adjustment is Sharpness -> {
                    withContext(Dispatchers.Main) {
                        _currentBitmap.value = baseBitmap
                        _previewMatrix.value = null
                        _previewSharpness.value = adjustment.value
                        _previewVignette.value = 0f
                        _previewBlur.value = 0f
                    }
                    if (abs(adjustment.value - adjustment.defaultValue) > 0.25f) {
                        delay(70)
                        if (!isActive) return@launch
                        val proxy = previewBaseFor(baseBitmap)
                        val result = adjustment.apply(proxy)
                        if (!isActive) return@launch
                        withContext(Dispatchers.Main) {
                            _currentBitmap.value = result
                            _previewSharpness.value = 0f
                        }
                    }
                }

                adjustment is VariableFilter && adjustment.colorMatrix() != null -> {
                    val isDefault = abs(adjustment.value - adjustment.defaultValue) < 1e-4f
                    withContext(Dispatchers.Main) {
                        _currentBitmap.value = baseBitmap
                        _previewMatrix.value = if (isDefault) null else adjustment.colorMatrix()
                        clearGpuPreviewEffects()
                    }
                }

                adjustment is VariableFilter -> {
                    withContext(Dispatchers.Main) {
                        _previewMatrix.value = null
                        clearGpuPreviewEffects()
                    }
                    if (abs(adjustment.value - adjustment.defaultValue) < 1e-4f) {
                        withContext(Dispatchers.Main) {
                            _currentBitmap.value = baseBitmap
                        }
                    } else {
                        delay(40)
                        if (!isActive) return@launch
                        val preview = previewBaseFor(baseBitmap)
                        val result = adjustment.apply(preview)
                        if (!isActive) return@launch
                        withContext(Dispatchers.Main) {
                            _currentBitmap.value = result
                        }
                    }
                }

                else -> {
                    withContext(Dispatchers.Main) {
                        clearGpuPreviewEffects()
                    }
                }
            }
        }
    }

    private fun decodeFullResolutionBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            } else {
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: return null
                val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
                applyExifOrientation(raw, orientation)
            }
        } catch (oom: OutOfMemoryError) {
            oom.printStackTrace()
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun renderExportBitmap(
        context: Context,
        uri: Uri,
        adjustments: List<Adjustment>,
        allowProxyFallback: Boolean = false
    ): Bitmap? {
        val fullRes = decodeFullResolutionBitmap(context, uri)
        if (fullRes != null) {
            return try {
                replayAdjustments(fullRes, adjustments, recycleIntermediates = true)
            } catch (oom: OutOfMemoryError) {
                oom.printStackTrace()
                if (!fullRes.isRecycled) fullRes.recycle()
                if (allowProxyFallback) renderCommittedBitmap() else null
            }
        }
        return if (allowProxyFallback) renderCommittedBitmap() else null
    }

    private fun hasGeometryChanged(adjustments: List<Adjustment>): Boolean {
        return adjustments.any { it is Crop || it is Rotate90CW || it is Rotate || it is Flip || it is Borders }
    }

    private fun readExifTags(context: Context, uri: Uri): Map<String, String> {
        val result = mutableMapOf<String, String>()
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val srcExif = ExifInterface(stream)
                for (tag in EXIF_TAGS_TO_COPY) {
                    val value = srcExif.getAttribute(tag)
                    if (value != null) {
                        result[tag] = value
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    private fun writeExifTags(
        context: Context,
        targetUri: Uri,
        sourceTags: Map<String, String>,
        width: Int,
        height: Int,
        fallbackTimeMs: Long
    ) {
        try {
            context.contentResolver.openFileDescriptor(targetUri, "rw")?.use { pfd ->
                val destExif = ExifInterface(pfd.fileDescriptor)
                for ((tag, value) in sourceTags) {
                    destExif.setAttribute(tag, value)
                }

                // Pixel output already reflects orientation, crop, and rotation
                destExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                destExif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
                destExif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
                destExif.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, width.toString())
                destExif.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, height.toString())

                val date = Date(fallbackTimeMs)
                val sdf = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                val offsetSdf = SimpleDateFormat("XXX", Locale.US)
                val dateStr = sdf.format(date)
                val offsetStr = offsetSdf.format(date)

                destExif.setAttribute(ExifInterface.TAG_DATETIME, dateStr)
                destExif.setAttribute(ExifInterface.TAG_OFFSET_TIME, offsetStr)
                if (!sourceTags.containsKey(ExifInterface.TAG_DATETIME_ORIGINAL)) {
                    destExif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateStr)
                }
                if (!sourceTags.containsKey(ExifInterface.TAG_DATETIME_DIGITIZED)) {
                    destExif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, dateStr)
                }
                if (!sourceTags.containsKey(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)) {
                    destExif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offsetStr)
                }
                if (!sourceTags.containsKey(ExifInterface.TAG_OFFSET_TIME_DIGITIZED)) {
                    destExif.setAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED, offsetStr)
                }

                destExif.saveAttributes()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun compressionQuality(format: SaveFormat): Int = when (format) {
        SaveFormat.JPEG, SaveFormat.WEBP_LOSSY -> 96
        SaveFormat.PNG, SaveFormat.WEBP_LOSSLESS -> 100
    }

    @OptIn(ExperimentalCoilApi::class)
    private fun primeCoilCache(context: Context, uri: Uri, fullBitmap: Bitmap, oldSize: Long, newSize: Long) {
        try {
            val imageLoader = Coil.imageLoader(context)
            val thumbBuckets = listOf(192, 256, 384, 512)
            if (oldSize >= 0L) {
                imageLoader.diskCache?.remove(uri.toString())
                imageLoader.diskCache?.remove("${uri}_${oldSize}_full")
                thumbBuckets.forEach { b ->
                    imageLoader.diskCache?.remove("${uri}_${oldSize}_${b}_thumb_v4")
                }
            }
            imageLoader.diskCache?.remove("${uri}_${newSize}_full")
            thumbBuckets.forEach { b ->
                imageLoader.diskCache?.remove("${uri}_${newSize}_${b}_thumb_v4")
            }

            val thumbBitmap = resizeBitmap(fullBitmap, 512, 512)
            val cachedPreviewBitmap = resizeBitmap(fullBitmap, PREVIEW_MAX_DIMENSION, PREVIEW_MAX_DIMENSION)
            if (oldSize >= 0L) {
                imageLoader.memoryCache?.set(
                    MemoryCache.Key("${uri}_${oldSize}_full"),
                    MemoryCache.Value(cachedPreviewBitmap)
                )
                thumbBuckets.forEach { b ->
                    imageLoader.memoryCache?.set(
                        MemoryCache.Key("${uri}_${oldSize}_${b}_thumb_v4"),
                        MemoryCache.Value(thumbBitmap)
                    )
                }
            }
            if (newSize > 0L || oldSize < 0L) {
                imageLoader.memoryCache?.set(
                    MemoryCache.Key("${uri}_${newSize}_full"),
                    MemoryCache.Value(cachedPreviewBitmap)
                )
                thumbBuckets.forEach { b ->
                    imageLoader.memoryCache?.set(
                        MemoryCache.Key("${uri}_${newSize}_${b}_thumb_v4"),
                        MemoryCache.Value(thumbBitmap)
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onCleared() {
        _previewJob?.cancel()
        _filterPreviewJob?.cancel()
        applyDrawingJob?.cancel()
        committedPreviewCache = null
        scrubBaseCache = null
        previewBaseCache = null
        undoHistory.clear()
        redoHistory.clear()
        super.onCleared()
    }

    fun saveCopy(
        context: Context,
        saveFormat: SaveFormat? = null,
        onSuccess: (uri: Uri, id: Long) -> Unit = { _, _ -> },
        onFail: () -> Unit = {},
        customQuality: Int? = null,
        resizeScale: Float = 1f
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _isSaving.value = true
            val uri = activeMedia.value ?: run {
                withContext(Dispatchers.Main) {
                    _isSaving.value = false
                    onFail()
                }
                return@launch
            }
            val format = saveFormat ?: bestSaveFormat(context)

            val adjustmentsToExport = mutex.withLock {
                commitFilterLocked()
                _appliedAdjustments.value.toList()
            }

            var originalDateAdded = System.currentTimeMillis() / 1000
            var originalDateTaken = System.currentTimeMillis()
            var originalRelativePath = Environment.DIRECTORY_PICTURES + "/PixelGallery/"

            val projection = mutableListOf(
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_TAKEN
            ).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Images.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

            try {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val dateAddedCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                        val dateTakenCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                        if (dateAddedCol != -1) originalDateAdded = cursor.getLong(dateAddedCol)
                        if (dateTakenCol != -1) originalDateTaken = cursor.getLong(dateTakenCol)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val relativePathCol = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                            if (relativePathCol != -1) {
                                val path = cursor.getString(relativePathCol)
                                if (!path.isNullOrEmpty()) {
                                    originalRelativePath = if (path.endsWith("/")) path else "$path/"
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            val sourceExif = readExifTags(context, uri)
            val rawBitmap = renderExportBitmap(context, uri, adjustmentsToExport, allowProxyFallback = false)
            if (rawBitmap == null) {
                withContext(Dispatchers.Main) {
                    _isSaving.value = false
                    onFail()
                }
                return@launch
            }
            val safeScale = resizeScale.coerceIn(0.1f, 1f)
            val scaledCreated = safeScale < 0.99f
            val bitmap = if (scaledCreated) {
                val targetW = (rawBitmap.width * safeScale).toInt().coerceAtLeast(1)
                val targetH = (rawBitmap.height * safeScale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
                if (scaled !== rawBitmap) rawBitmap.recycle()
                scaled
            } else {
                rawBitmap
            }

            var insertedUri: Uri? = null
            try {
                val resolver = context.contentResolver
                val displayName = "Edited_${System.currentTimeMillis()}.${format.extension}"
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.DATE_ADDED, originalDateAdded)
                    put(MediaStore.Images.Media.DATE_MODIFIED, originalDateAdded)
                    put(MediaStore.Images.Media.DATE_TAKEN, originalDateTaken)
                    put(MediaStore.Images.Media.WIDTH, bitmap.width)
                    put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val safeRelativePath = if (
                            originalRelativePath.startsWith("DCIM/") ||
                            originalRelativePath.startsWith("Pictures/")
                        ) {
                            originalRelativePath
                        } else {
                            "Pictures/PixelGallery/"
                        }
                        put(MediaStore.Images.Media.RELATIVE_PATH, safeRelativePath)
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val newUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                insertedUri = newUri
                if (newUri != null) {
                    val quality = if (format == SaveFormat.PNG || format == SaveFormat.WEBP_LOSSLESS) {
                        100
                    } else {
                        (customQuality ?: compressionQuality(format)).coerceIn(10, 100)
                    }
                    val preserveGainmap = format == SaveFormat.JPEG && safeScale >= 0.99f && !hasGeometryChanged(adjustmentsToExport)
                    if (preserveGainmap) {
                        com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.attachPreservedGainmapIfSupported(
                            context = context,
                            sourceUri = uri,
                            exportBitmap = bitmap
                        )
                    }
                    val compressedOk = resolver.openOutputStream(newUri)?.use { out ->
                        bitmap.compress(format.format, quality, out)
                    } ?: false
                    if (!compressedOk) {
                        throw IOException("Failed to write compressed image")
                    }

                    val exactFrameTimeMs = if (originalDateTaken > 0) originalDateTaken else originalDateAdded * 1000
                    // Skip post-compression EXIF header rewrite when an Ultra HDR gainmap was written so MPF offsets stay intact
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || !bitmap.hasGainmap()) {
                        writeExifTags(context, newUri, sourceExif, bitmap.width, bitmap.height, exactFrameTimeMs)
                    }

                    val fileSize = try {
                        resolver.openFileDescriptor(newUri, "r")?.use { it.statSize } ?: 0L
                    } catch (e: Exception) {
                        0L
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val updateValues = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                            put(MediaStore.Images.Media.DATE_TAKEN, exactFrameTimeMs)
                            put(MediaStore.Images.Media.DATE_ADDED, originalDateAdded)
                            put(MediaStore.Images.Media.DATE_MODIFIED, originalDateAdded)
                            if (fileSize > 0L) put(MediaStore.Images.Media.SIZE, fileSize)
                        }
                        resolver.update(newUri, updateValues, null, null)
                    }

                    val newId = try {
                        ContentUris.parseId(newUri)
                    } catch (e: Exception) {
                        -1L
                    }

                    primeCoilCache(context, newUri, bitmap, oldSize = -1L, newSize = fileSize)

                    if (newId != -1L) {
                        try {
                            val millis = if (originalDateAdded > 100000000000L) originalDateAdded else originalDateAdded * 1000
                            val instant = Instant.ofEpochMilli(millis)
                            val zonedDateTime = instant.atZone(ZoneId.systemDefault())
                            val dayStr = DateTimeFormatter.ofPattern("yyyy-MM-dd").format(zonedDateTime)
                            val monthStr = DateTimeFormatter.ofPattern("yyyy-MM").format(zonedDateTime)

                            var resolvedName = displayName
                            var bId: String? = null
                            var bName: String? = null
                            var mPath = ""
                            resolver.query(
                                newUri,
                                arrayOf(
                                    MediaStore.Images.Media.DISPLAY_NAME,
                                    MediaStore.Images.Media.BUCKET_ID,
                                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                                    MediaStore.Images.Media.DATA
                                ),
                                null, null, null
                            )?.use { c ->
                                if (c.moveToFirst()) {
                                    val nameCol = c.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                                    val bIdCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
                                    val bNameCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                                    val dataCol = c.getColumnIndex(MediaStore.Images.Media.DATA)
                                    if (nameCol != -1) resolvedName = c.getString(nameCol) ?: resolvedName
                                    if (bIdCol != -1) bId = c.getString(bIdCol)
                                    if (bNameCol != -1) bName = c.getString(bNameCol)
                                    if (dataCol != -1) mPath = c.getString(dataCol) ?: ""
                                }
                            }

                            val entity = MediaEntity(
                                id = newId,
                                uri = newUri.toString(),
                                displayName = resolvedName,
                                dateAdded = originalDateAdded,
                                bucketId = bId,
                                bucketName = bName,
                                mimeType = format.mimeType,
                                width = bitmap.width,
                                height = bitmap.height,
                                size = fileSize,
                                duration = null,
                                isVideo = false,
                                path = mPath,
                                dateGroupDay = dayStr,
                                dateGroupMonth = monthStr
                            )
                            AppDatabase.getDatabase(context).mediaDao().upsertAll(listOf(entity))
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    withContext(Dispatchers.Main) {
                        MediaEventBus.lastSavedUri.value = newUri
                        MediaEventBus.editCompletion.value = EditResultEvent(
                            action = "save_copy",
                            uri = newUri,
                            id = newId
                        )
                        _isSaving.value = false
                        onSuccess(newUri, newId)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        _isSaving.value = false
                        onFail()
                    }
                }
            } catch (e: Exception) {
                insertedUri?.let { orphan ->
                    try { context.contentResolver.delete(orphan, null, null) } catch (_: Exception) {}
                }
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    _isSaving.value = false
                    onFail()
                }
            }
        }
    }

    fun saveOverride(
        context: Context,
        saveFormat: SaveFormat? = null,
        onSuccess: (uri: Uri, id: Long) -> Unit = { _, _ -> },
        onFail: () -> Unit = {},
        onRequestPermission: ((IntentSenderRequest) -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _isSaving.value = true
            val uri = activeMedia.value ?: run {
                withContext(Dispatchers.Main) {
                    _isSaving.value = false
                    onFail()
                }
                return@launch
            }
            val format = saveFormat ?: bestSaveFormat(context)

            val adjustmentsToExport = mutex.withLock {
                commitFilterLocked()
                _appliedAdjustments.value.toList()
            }

            val resolver = context.contentResolver
            val sourceMime = resolver.getType(uri)?.lowercase()
            if (saveFormat == null && sourceMime != null && !sourceMime.contains("jpeg") && !sourceMime.contains("jpg") && !sourceMime.contains("png") && !sourceMime.contains("webp")) {
                // Avoid overwriting RAW/HEIC/AVIF/GIF containers with mismatched JPEG bytes
                saveCopy(context, format, onSuccess, onFail)
                return@launch
            }
            val originalSize = try {
                resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
            } catch (e: Exception) {
                0L
            }
            val originalId = try {
                ContentUris.parseId(uri)
            } catch (e: Exception) {
                -1L
            }

            // Read source EXIF BEFORE overwriting the file!
            val sourceExif = readExifTags(context, uri)
            val bitmap = renderExportBitmap(context, uri, adjustmentsToExport, allowProxyFallback = false)
            if (bitmap == null) {
                withContext(Dispatchers.Main) {
                    _isSaving.value = false
                    onFail()
                }
                return@launch
            }

            var success = false
            var recoverableSender: android.content.IntentSender? = null
            val quality = compressionQuality(format)
            val preserveGainmap = format == SaveFormat.JPEG && !hasGeometryChanged(adjustmentsToExport)
            if (preserveGainmap) {
                com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.attachPreservedGainmapIfSupported(
                    context = context,
                    sourceUri = uri,
                    exportBitmap = bitmap
                )
            }

            // Compress in memory first so compression errors never truncate the original file via "wt"
            val encodedBytes = try {
                java.io.ByteArrayOutputStream().use { baos ->
                    if (!bitmap.compress(format.format, quality, baos)) null else baos.toByteArray()
                }
            } catch (e: OutOfMemoryError) {
                e.printStackTrace()
                null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
            if (encodedBytes == null || encodedBytes.isEmpty()) {
                withContext(Dispatchers.Main) {
                    _isSaving.value = false
                    onFail()
                }
                return@launch
            }

            try {
                resolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(encodedBytes)
                    out.flush()
                    success = true
                }
            } catch (e: RecoverableSecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                    recoverableSender = e.userAction.actionIntent.intentSender
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (!success) {
                try {
                    val filePath = getFilePathFromUri(context, uri)
                    if (filePath != null) {
                        val file = File(filePath)
                        if (file.exists() && file.canWrite()) {
                            FileOutputStream(file).use { out ->
                                out.write(encodedBytes)
                                out.flush()
                                success = true
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            if (success) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || !bitmap.hasGainmap()) {
                    writeExifTags(context, uri, sourceExif, bitmap.width, bitmap.height, System.currentTimeMillis())
                }

                val newSize = try {
                    resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
                } catch (e: Exception) {
                    0L
                }

                try {
                    val updateValues = ContentValues().apply {
                        put(MediaStore.Images.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000)
                        put(MediaStore.Images.Media.WIDTH, bitmap.width)
                        put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                        if (newSize > 0L) put(MediaStore.Images.Media.SIZE, newSize)
                    }
                    resolver.update(uri, updateValues, null, null)
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                primeCoilCache(context, uri, bitmap, oldSize = originalSize, newSize = newSize)

                if (originalId != -1L) {
                    try {
                        val existing = AppDatabase.getDatabase(context).mediaDao()
                            .getMediaByIds(listOf(originalId))
                            .firstOrNull()
                        if (existing != null) {
                            val updated = existing.copy(
                                size = if (newSize > 0L) newSize else existing.size,
                                width = bitmap.width,
                                height = bitmap.height
                            )
                            AppDatabase.getDatabase(context).mediaDao().upsertAll(listOf(updated))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                withContext(Dispatchers.Main) {
                    MediaEventBus.editCompletion.value = EditResultEvent(
                        action = "replace",
                        uri = uri,
                        id = originalId,
                        originalId = originalId
                    )
                    _isSaving.value = false
                    onSuccess(uri, originalId)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && onRequestPermission != null) {
                    try {
                        val intentSender = MediaStore.createWriteRequest(resolver, listOf(uri)).intentSender
                        withContext(Dispatchers.Main) {
                            onRequestPermission(IntentSenderRequest.Builder(intentSender).build())
                        }
                        return@launch
                    } catch (innerE: Exception) {
                        innerE.printStackTrace()
                    }
                } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && onRequestPermission != null && recoverableSender != null) {
                    val sender = recoverableSender
                    withContext(Dispatchers.Main) {
                        onRequestPermission(IntentSenderRequest.Builder(sender).build())
                    }
                    return@launch
                }

                saveCopy(context, saveFormat, onSuccess, onFail)
            }
        }
    }

    private fun getFilePathFromUri(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path
        val projection = arrayOf(MediaStore.MediaColumns.DATA)
        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx != -1) cursor.getString(idx) else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun cancelSaving() {
        _isSaving.value = false
    }

    companion object {
        private const val PREVIEW_MAX_DIMENSION = 2048
        private const val MAX_UNDO_STEPS = 20
        private const val FILTER_BASE_KEY = "__filter_base__"

        private val EXIF_TAGS_TO_COPY = listOf(
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_SOFTWARE,
            ExifInterface.TAG_ARTIST,
            ExifInterface.TAG_COPYRIGHT,
            ExifInterface.TAG_IMAGE_DESCRIPTION,
            ExifInterface.TAG_USER_COMMENT,
            ExifInterface.TAG_LENS_MAKE,
            ExifInterface.TAG_LENS_MODEL,
            ExifInterface.TAG_LENS_SPECIFICATION,
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
            ExifInterface.TAG_FLASH,
            ExifInterface.TAG_WHITE_BALANCE,
            ExifInterface.TAG_METERING_MODE,
            ExifInterface.TAG_EXPOSURE_PROGRAM,
            ExifInterface.TAG_EXPOSURE_MODE,
            ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
            ExifInterface.TAG_DIGITAL_ZOOM_RATIO,
            ExifInterface.TAG_SCENE_CAPTURE_TYPE,
            ExifInterface.TAG_LIGHT_SOURCE,
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_SUBSEC_TIME,
            ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            ExifInterface.TAG_COLOR_SPACE
        )
    }
}
