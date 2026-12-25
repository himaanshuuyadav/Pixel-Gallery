package com.prantiux.pixelgallery.ui.screens.edit.editor

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.model.MediaEventBus
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Crop
import com.prantiux.pixelgallery.ui.screens.edit.editor.EditScreen2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class EditActivity : ComponentActivity() {

    override fun finish() {
        super.finish()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                com.prantiux.pixelgallery.R.anim.gallery_enter,
                com.prantiux.pixelgallery.R.anim.editor_exit
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(
                com.prantiux.pixelgallery.R.anim.gallery_enter,
                com.prantiux.pixelgallery.R.anim.editor_exit
            )
        }
    }

    private lateinit var intentSenderLauncher: androidx.activity.result.ActivityResultLauncher<androidx.activity.result.IntentSenderRequest>
    private var pendingOverrideOnLocationGrant: (() -> Unit)? = null
    private val locationPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val pending = pendingOverrideOnLocationGrant
        pendingOverrideOnLocationGrant = null
        if (pending != null) {
            if (!isGranted) {
                Toast.makeText(
                    this,
                    "Location permission denied; saving without GPS metadata.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            pending.invoke()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        intentSenderLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val viewModel: EditViewModel = androidx.lifecycle.ViewModelProvider(this)[EditViewModel::class.java]
                viewModel.saveOverride(
                    context = this,
                    onSuccess = { savedUri, savedId ->
                        val actualAction = MediaEventBus.editCompletion.value?.action ?: "replace"
                        val resultIntent = android.content.Intent().apply {
                            putExtra("edit_action", actualAction)
                            putExtra("saved_uri", savedUri)
                            putExtra("saved_id", savedId)
                        }
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    },
                    onFail = {
                        Toast.makeText(this, "Failed to replace image", Toast.LENGTH_SHORT).show()
                    }
                )
            } else {
                Toast.makeText(this, "Permission to modify image denied", Toast.LENGTH_SHORT).show()
                val viewModel: EditViewModel = androidx.lifecycle.ViewModelProvider(this)[EditViewModel::class.java]
                viewModel.cancelSaving()
            }
        }

        // Ensure ACCESS_MEDIA_LOCATION is requested so MediaStore.createWriteRequest executes silently under MANAGE_MEDIA
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_MEDIA_LOCATION
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            locationPermissionLauncher.launch(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
        }
        
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val settingsDataStore = SettingsDataStore(this)
        setContent {
            val dynamicColor by settingsDataStore.dynamicColorFlow.collectAsState(initial = true)
            val amoledMode by settingsDataStore.amoledModeFlow.collectAsState(initial = false)
            // Keep editor consistently in dark theme (matching Google Photos) for accurate color perception
            val darkTheme = true

            com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                amoledMode = amoledMode
            ) {
                LaunchedEffect(Unit) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                }
                val viewModel: EditViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

                LaunchedEffect(intent.data) {
                    val dataUri = intent.data
                    if (dataUri == null) {
                        Toast.makeText(this@EditActivity, "Unable to open image", Toast.LENGTH_SHORT).show()
                        finish()
                    } else if (viewModel.uri.value != dataUri) {
                        viewModel.setSourceData(this@EditActivity, dataUri)
                    }
                }
                val currentImage by viewModel.currentBitmap.collectAsStateWithLifecycle()
                val originalImage by viewModel.originalBitmap.collectAsStateWithLifecycle()
                val targetImage by viewModel.targetBitmap.collectAsStateWithLifecycle()
                val uri by viewModel.uri.collectAsStateWithLifecycle()
                val canOverride by viewModel.canOverride.collectAsStateWithLifecycle()
                val canSave by viewModel.canSave.collectAsStateWithLifecycle()
                val appliedAdjustments by viewModel.appliedAdjustments.collectAsStateWithLifecycle()
                val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
                val previewMatrix by viewModel.previewMatrix.collectAsStateWithLifecycle()
                val previewRotation by viewModel.previewRotation.collectAsStateWithLifecycle()

                // Markup states
                val paths by viewModel.paths.collectAsStateWithLifecycle()
                val pathsUndone by viewModel.pathsUndone.collectAsStateWithLifecycle()
                val currentPosition by viewModel.currentPosition.collectAsStateWithLifecycle()
                val previousPosition by viewModel.previousPosition.collectAsStateWithLifecycle()
                val drawMode by viewModel.drawMode.collectAsStateWithLifecycle()
                val drawType by viewModel.drawType.collectAsStateWithLifecycle()
                val currentPath by viewModel.currentPath.collectAsStateWithLifecycle()
                val currentPathProperty by viewModel.currentPathProperty.collectAsStateWithLifecycle()
                val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
                val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
                val filterIntensity by viewModel.filterIntensity.collectAsStateWithLifecycle()
                val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
                val vignetteIntensity by viewModel.previewVignette.collectAsStateWithLifecycle()
                val blurRadius by viewModel.previewBlur.collectAsStateWithLifecycle()
                val sharpnessValue by viewModel.previewSharpness.collectAsStateWithLifecycle()
                val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
                val previewRotation90 by viewModel.previewRotation90.collectAsStateWithLifecycle()
                val previewFlipH by viewModel.previewFlipH.collectAsStateWithLifecycle()

                val scope = rememberCoroutineScope { Dispatchers.IO }

                val doOverride: () -> Unit = {
                    val executeOverride = {
                        viewModel.saveOverride(
                            context = this@EditActivity,
                            onSuccess = { savedUri, savedId ->
                                val actualAction = MediaEventBus.editCompletion.value?.action ?: "replace"
                                val resultIntent = android.content.Intent().apply {
                                    putExtra("edit_action", actualAction)
                                    putExtra("saved_uri", savedUri)
                                    putExtra("saved_id", savedId)
                                }
                                setResult(RESULT_OK, resultIntent)
                                finish()
                            },
                            onFail = {
                                Toast.makeText(this@EditActivity, "Failed to replace image", Toast.LENGTH_SHORT).show()
                            },
                            onRequestPermission = { request ->
                                intentSenderLauncher.launch(request)
                            }
                        )
                    }

                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            this@EditActivity,
                            android.Manifest.permission.ACCESS_MEDIA_LOCATION
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingOverrideOnLocationGrant = executeOverride
                        locationPermissionLauncher.launch(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
                    } else {
                        executeOverride()
                    }
                }

                val doSaveCopy: () -> Unit = {
                    viewModel.saveCopy(
                        context = this@EditActivity,
                        onSuccess = { savedUri, savedId ->
                            val resultIntent = android.content.Intent().apply {
                                putExtra("edit_action", "save_copy")
                                putExtra("saved_uri", savedUri)
                                putExtra("saved_id", savedId)
                            }
                            setResult(RESULT_OK, resultIntent)
                            finish()
                        },
                        onFail = {
                            Toast.makeText(this@EditActivity, "Failed to save copy", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                EditScreen2(
                    canOverride = canOverride,
                    canSave = canSave,
                    isChanged = canSave,
                    isSaving = isSaving,
                    isProcessing = isProcessing,
                    currentImage = currentImage,
                    originalImage = originalImage,
                    targetImage = targetImage ?: currentImage,
                    targetUri = uri,
                    previewMatrix = previewMatrix,
                    previewRotation = previewRotation,
                    appliedAdjustments = appliedAdjustments,
                    currentPosition = currentPosition,
                    paths = paths,
                    pathsUndone = pathsUndone,
                    previousPosition = previousPosition,
                    drawMode = drawMode,
                    drawType = drawType,
                    currentPathProperty = currentPathProperty,
                    currentPath = currentPath,
                    onClose = {
                        finish()
                    },
                    onOverride = {
                        scope.launch {
                            uri?.let { _ ->
                                doOverride()
                            }
                        }
                    },
                    onSaveCopy = {
                        scope.launch {
                            uri?.let { _ ->
                                doSaveCopy()
                            }
                        }
                    },
                    onSaveCustom = { fmt, quality, scale ->
                        scope.launch {
                            uri?.let { _ ->
                                viewModel.saveCopy(
                                    context = this@EditActivity,
                                    saveFormat = fmt,
                                    customQuality = quality,
                                    resizeScale = scale,
                                    onSuccess = { savedUri, savedId ->
                                        val resultIntent = android.content.Intent().apply {
                                            putExtra("edit_action", "save_copy")
                                            putExtra("saved_uri", savedUri)
                                            putExtra("saved_id", savedId)
                                        }
                                        setResult(RESULT_OK, resultIntent)
                                        finish()
                                    },
                                    onFail = {
                                        Toast.makeText(this@EditActivity, "Failed to export image", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    },
                    onAdjustItemLongClick = viewModel::removeKind,
                    onAdjustmentChange = viewModel::applyAdjustment,
                    onAdjustmentPreview = viewModel::previewAdjustment,
                    onToggleFilter = viewModel::toggleFilter,
                    commitFilter = viewModel::commitFilter,
                    removeLast = viewModel::removeLast,
                    onCropRect = { normalizedRect, rotation, zoom, panX, panY, aspectRatioValue ->
                        viewModel.applyAdjustment(Crop(normalizedRect, rotation, zoom, panX, panY, aspectRatioValue))
                    },
                    onRestoreCrop = viewModel::restoreCrop,
                    extractLastCrop = viewModel::extractAndRemoveLastCrop,
                    extractLastMarkup = viewModel::extractLastMarkupIfEditable,
                    restoreMarkupBackup = viewModel::restoreMarkupBackup,
                    addPath = viewModel::addPath,
                    clearPathsUndone = viewModel::clearPathsUndone,
                    setCurrentPosition = viewModel::setCurrentPosition,
                    setPreviousPosition = viewModel::setPreviousPosition,
                    setDrawMode = viewModel::setDrawMode,
                    setDrawType = viewModel::setDrawType,
                    setCurrentPath = viewModel::setCurrentPath,
                    setCurrentPathProperty = viewModel::setCurrentPathProperty,
                    applyDrawing = viewModel::applyDrawing,
                    undoLastPath = viewModel::undoLastPath,
                    redoLastPath = viewModel::redoLastPath,
                    clearDrawing = viewModel::clearDrawingBoard,
                    canUndo = canUndo,
                    canRedo = canRedo,
                    onRedo = viewModel::redoLast,
                    filterIntensity = filterIntensity,
                    onFilterIntensityChange = viewModel::setFilterIntensity,
                    activeFilterName = activeFilter?.name,
                    vignetteIntensity = vignetteIntensity,
                    blurRadius = blurRadius,
                    sharpnessValue = sharpnessValue,
                    previewRotation90 = previewRotation90,
                    previewFlipH = previewFlipH,
                    onRotate90 = viewModel::applyRotate90,
                    onFlipH = viewModel::applyFlipH,
                    onAutoEnhance = viewModel::autoEnhance
                )
            }
        }
    }

    companion object {

        fun launchEditor(context: Context, uri: Uri) {
            context.startActivity(Intent(context, EditActivity::class.java).apply { data = uri })
        }
    }

}
