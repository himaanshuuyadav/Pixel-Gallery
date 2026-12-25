package com.prantiux.pixelgallery.ui.screens.edit.editor

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog
import androidx.compose.ui.unit.sp

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AdaptStrategy
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffold
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffoldDefaults
import androidx.compose.material3.adaptive.layout.SupportingPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberSupportingPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableFloatStateOf
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.HorizontalScrubber
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.activity.compose.BackHandler
import androidx.navigation.compose.rememberNavController
import com.prantiux.pixelgallery.domain.model.editor.Adjustment
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Crop
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.Markup
import com.prantiux.pixelgallery.domain.model.editor.CropState
import com.prantiux.pixelgallery.domain.model.editor.DrawMode
import com.prantiux.pixelgallery.domain.model.editor.DrawType
import com.prantiux.pixelgallery.domain.model.editor.EditorDestination
import com.prantiux.pixelgallery.domain.model.editor.EditorItems
import com.prantiux.pixelgallery.domain.model.editor.ImageFilter
import com.prantiux.pixelgallery.domain.model.editor.PathProperties
import com.prantiux.pixelgallery.domain.model.editor.TextAnnotation
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.VariableFilterTypes
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.EditorNavigator
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.EditorSelector
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.ImageViewer
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.markup.TextMarkupOverlay
import com.smarttoolfactory.cropper.model.AspectRatio

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun EditScreen2(
    canOverride: Boolean = false,
    canSave: Boolean = false,
    isChanged: Boolean = false,
    isSaving: Boolean = false,
    isProcessing: Boolean = false,
    currentImage: Bitmap?,
    originalImage: Bitmap? = null,
    targetImage: Bitmap?,
    targetUri: Uri?,
    previewMatrix: ColorMatrix? = null,
    previewRotation: Float = 0f,
    appliedAdjustments: List<Adjustment> = emptyList(),
    currentPosition: Offset,
    paths: List<Pair<Path, PathProperties>>,
    pathsUndone: List<Pair<Path, PathProperties>>,
    previousPosition: Offset,
    drawMode: DrawMode,
    drawType: DrawType,
    currentPathProperty: PathProperties,
    currentPath: Path,
    onClose: () -> Unit,
    onOverride: () -> Unit,
    onSaveCopy: () -> Unit,
    onAdjustItemLongClick: (VariableFilterTypes) -> Unit,
    onAdjustmentChange: (Adjustment) -> Unit,
    onAdjustmentPreview: (Adjustment) -> Unit,
    onToggleFilter: (ImageFilter) -> Unit,
    commitFilter: () -> Unit = {},
    removeLast: () -> Unit,
    onCropRect: (RectF, Float, Float, Float, Float, Float) -> Unit,
    onRestoreCrop: (Crop) -> Unit = { crop ->
        onCropRect(
            crop.normalizedRect,
            crop.rotation,
            crop.zoom,
            crop.panX,
            crop.panY,
            crop.aspectRatioValue
        )
    },
    extractLastCrop: suspend () -> Crop?,
    extractLastMarkup: suspend () -> Markup? = { null },
    restoreMarkupBackup: (Markup) -> Unit = {},
    addPath: (Path, PathProperties) -> Unit,
    clearPathsUndone: () -> Unit,
    setCurrentPosition: (Offset) -> Unit,
    setPreviousPosition: (Offset) -> Unit,
    setDrawMode: (DrawMode) -> Unit,
    setDrawType: (DrawType) -> Unit,
    setCurrentPath: (Path) -> Unit,
    setCurrentPathProperty: (PathProperties) -> Unit,
    applyDrawing: (Bitmap, List<TextAnnotation>, () -> Unit) -> Unit,
    undoLastPath: () -> Unit,
    redoLastPath: () -> Unit,
    clearDrawing: () -> Unit = {},
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onRedo: () -> Unit = {},
    filterIntensity: Float = 1f,
    onFilterIntensityChange: (Float) -> Unit = {},
    activeFilterName: String? = null,
    vignetteIntensity: Float = 0f,
    blurRadius: Float = 0f,
    sharpnessValue: Float = 0f,
    previewRotation90: Float = 0f,
    previewFlipH: Boolean = false,
    onRotate90: () -> Unit = {},
    onFlipH: () -> Unit = {},
    onAutoEnhance: () -> Unit = {},
    onSaveCustom: (com.prantiux.pixelgallery.domain.model.editor.SaveFormat, Int, Float) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    var isComparingOriginal by remember { mutableStateOf(false) }
    var showExportOptionsSheet by remember { mutableStateOf(false) }
    val enterAnimation = remember { 
        androidx.compose.animation.slideInVertically(initialOffsetY = { it / 2 }) + 
        androidx.compose.animation.expandVertically() + 
        androidx.compose.animation.fadeIn() 
    }
    val exitAnimation = remember { 
        androidx.compose.animation.slideOutVertically(targetOffsetY = { it / 2 }) + 
        androidx.compose.animation.shrinkVertically() + 
        androidx.compose.animation.fadeOut() 
    }

    val topEnterAnimation = remember { slideInVertically(initialOffsetY = { -it }) + androidx.compose.animation.expandVertically(expandFrom = androidx.compose.ui.Alignment.Top) + fadeIn() }
    val topExitAnimation = remember { slideOutVertically(targetOffsetY = { -it }) + androidx.compose.animation.shrinkVertically(shrinkTowards = androidx.compose.ui.Alignment.Top) + fadeOut() }
    val navigator = rememberSupportingPaneScaffoldNavigator(
        adaptStrategies = SupportingPaneScaffoldDefaults.adaptStrategies(
            supportingPaneAdaptStrategy = AdaptStrategy.Hide
        )
    )
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    // Track if we're in actual drawing mode (MarkupDraw), not the Markup tool-picker tab
    val isMarkupDrawing by rememberedDerivedState {
        navBackStackEntry?.destination?.hasRoute<EditorDestination.MarkupDraw>() == true
    }

    // Track if we're in any detail mode (adjust scrubber, markup draw)
    val isInDetailMode by rememberedDerivedState {
        isMarkupDrawing ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.AdjustDetail>() == true
    }

    var requestMarkupApply by remember { mutableStateOf(false) }

    // Auto-apply markup when leaving drawing mode, and restore previous editable markup on entry
    var wasDrawing by remember { mutableStateOf(false) }
    var textAnnotations by remember { mutableStateOf<List<TextAnnotation>>(emptyList()) }
    var entryMarkupBackup by remember { mutableStateOf<Markup?>(null) }
    LaunchedEffect(isMarkupDrawing) {
        if (isMarkupDrawing && !wasDrawing) {
            val extracted = extractLastMarkup()
            entryMarkupBackup = extracted
            if (extracted != null) {
                textAnnotations = extracted.sessionTextAnnotations
            }
        } else if (wasDrawing && !isMarkupDrawing && (paths.isNotEmpty() || textAnnotations.isNotEmpty())) {
            requestMarkupApply = true
        }
        wasDrawing = isMarkupDrawing
    }

    var showReplaceConfirmDialog by remember { mutableStateOf(false) }

    // Track which tab is currently selected for the tab bar highlight
    var selectedTab by remember { mutableStateOf<EditorItems?>(EditorItems.Lighting) }
    val showingEditorScreen by rememberedDerivedState {
        navBackStackEntry?.destination?.hasRoute<EditorDestination.Editor>() == true
    }

    var wasInFilters by remember { mutableStateOf(false) }
    LaunchedEffect(navBackStackEntry) {
        val isFilters = navBackStackEntry?.destination?.hasRoute<EditorDestination.Filters>() == true
        if (wasInFilters && !isFilters) {
            commitFilter()
        }
        wasInFilters = isFilters
    }

    // Determine if we're on a top-level tab (not in a detail view)
    val isOnTopLevelTab by rememberedDerivedState {
        showingEditorScreen ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.Markup>() == true ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.Lighting>() == true ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.Colour>() == true ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.Effects>() == true ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.More>() == true ||
        navBackStackEntry?.destination?.hasRoute<EditorDestination.Filters>() == true
    }

    var cropState by rememberSaveable { mutableStateOf(CropState(showCropper = true)) }
    var isFraming by remember { mutableStateOf(false) }
    
    val scrubberInteraction = remember { mutableStateOf(false) }
    val isImmersiveMode by rememberedDerivedState(scrubberInteraction.value) {
        scrubberInteraction.value
    }
    
    var isHandleTouched by remember { mutableStateOf(false) }
    var hasEverTouchedHandle by remember { mutableStateOf(false) }
    var isCropScrubbingMode by remember { mutableStateOf(false) }
    var extractedCrop by remember { mutableStateOf<Crop?>(null) }
    var initialZoom by remember { mutableFloatStateOf(1f) }
    var cropInitialRotation by remember { mutableFloatStateOf(0f) }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var initialPanX by remember { mutableFloatStateOf(0f) }
    var initialPanY by remember { mutableFloatStateOf(0f) }

    var imageRotation by remember { mutableFloatStateOf(0f) }

    val immersiveAlpha by animateFloatAsState(
        targetValue = if (isImmersiveMode) 0f else 1f,
        label = "immersiveAlpha"
    )

    // Grid overlay state
    var showGridOverlay by remember { mutableStateOf(false) }

    var topToolbarHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var bottomToolbarHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    // Pre-enable cropper: visible on all top-level tabs, hidden during detail/adjust/markup-draw modes
    val shouldShowCropper by rememberedDerivedState {
        isOnTopLevelTab
    }
    LaunchedEffect(shouldShowCropper) {
        cropState = cropState.copy(showCropper = shouldShowCropper)
    }

    var showSavingModal by remember { mutableStateOf(false) }
    LaunchedEffect(isSaving) {
        if (isSaving) {
            kotlinx.coroutines.delay(250)
            showSavingModal = true
        } else {
            showSavingModal = false
        }
    }

    val animatedBlurRadius by animateDpAsState(
        if (cropState.isCropping || requestMarkupApply) 50.dp else 0.dp,
        label = "animatedBlurRadius"
    )

    // Save options dropdown menu state
    var showSaveMenu by remember { mutableStateOf(false) }

    // Aspect ratio state for crop
    var selectedAspectRatio by remember { mutableStateOf(AspectRatio.Original) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var cropResetTrigger by remember { mutableIntStateOf(0) }

    val cancelCrop: () -> Unit = {
        val crop = extractedCrop
        if (crop != null) {
            onRestoreCrop(crop)
            extractedCrop = null
        }
        imageRotation = cropInitialRotation
        selectedAspectRatio = AspectRatio.Original
        initialZoom = 1f
        initialPanX = 0f
        initialPanY = 0f
        cropResetTrigger++
        isCropScrubbingMode = false
    }

    // Text annotation UI states
    var showTextOverlay by remember { mutableStateOf(false) }
    var selectedTextIndex by remember { mutableIntStateOf(-1) }
    var editingTextIndex by remember { mutableIntStateOf(-1) }

    val onRequestTextInput: () -> Unit = {
        editingTextIndex = -1
        showTextOverlay = true
    }

    val hasUnsavedChanges = canUndo || isChanged || extractedCrop != null || imageRotation != 0f || paths.isNotEmpty() || textAnnotations.isNotEmpty() || activeFilterName != null
    val handleClose: () -> Unit = {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onClose()
        }
    }


    // Safety net: if an apply was requested but we're no longer in drawing mode
    // (the painter is already gone and can't handle it), clear the flag so the
    // loading/blur overlay can never hang indefinitely (#955).
    LaunchedEffect(requestMarkupApply, isMarkupDrawing) {
        if (requestMarkupApply && !isMarkupDrawing) {
            // If the painter unmounted before applying, restore the backup markup so edits aren't silently lost.
            entryMarkupBackup?.let { backup ->
                restoreMarkupBackup(backup)
            }
            entryMarkupBackup = null
            requestMarkupApply = false
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.LocalScrubberInteraction provides scrubberInteraction
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (cropState.isCropping) Modifier.blur(animatedBlurRadius) else Modifier)
            .background(Color.Black)
    ) {
        // Top Bars
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(1f) // Ensure it floats above the Image Area
                .onSizeChanged { topToolbarHeight = it.height }
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        ) {
            // TOP BAR
            AnimatedVisibility(
                visible = !isInDetailMode && !isCropScrubbingMode,
                enter = topEnterAnimation,
                exit = topExitAnimation
            ) {
                Row(
                    modifier = Modifier
                        .zIndex(1f)
                        .fillMaxWidth()
                        .alpha(immersiveAlpha)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left cluster: Close + Undo + Redo
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        IconButton(
                            onClick = handleClose,
                            modifier = Modifier.size(40.dp)
                        ) {
                            FontIcon(
                                unicode = FontIcons.Close,
                                size = 24.sp,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = canUndo || canRedo,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // Undo split pill left
                                val undoInteraction = remember { MutableInteractionSource() }
                                val isUndoPressed by undoInteraction.collectIsPressedAsState()
                                val undoScale by animateFloatAsState(
                                    targetValue = if (isUndoPressed && canUndo) 0.85f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    ),
                                    label = "undoScale"
                                )
                                
                                Surface(
                                    onClick = { if (canUndo) removeLast() },
                                    interactionSource = undoInteraction,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 36.dp)
                                        .graphicsLayer {
                                            scaleX = undoScale
                                            scaleY = undoScale
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Undo,
                                            contentDescription = "Undo",
                                            tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                            size = 20.sp
                                        )
                                    }
                                }

                                // Redo split pill right
                                val redoInteraction = remember { MutableInteractionSource() }
                                val isRedoPressed by redoInteraction.collectIsPressedAsState()
                                val redoScale by animateFloatAsState(
                                    targetValue = if (isRedoPressed && canRedo) 0.85f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    ),
                                    label = "redoScale"
                                )
                                
                                Surface(
                                    onClick = { if (canRedo) onRedo() },
                                    interactionSource = redoInteraction,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 36.dp)
                                        .graphicsLayer {
                                            scaleX = redoScale
                                            scaleY = redoScale
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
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
                    }

                    // Right cluster: Auto Enhance + Save pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onAutoEnhance,
                            enabled = !isProcessing && !isSaving,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.size(36.dp)
                        ) {
                            FontIcon(
                                unicode = FontIcons.AutoFixHigh,
                                size = 18.sp,
                                contentDescription = "Auto enhance",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (canOverride) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            SplitButtonLayout(
                                leadingButton = {
                                    Button(
                                        onClick = {
                                            onSaveCopy()
                                        },
                                        enabled = canSave && !isProcessing && !isSaving,
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = androidx.compose.foundation.shape.CornerSize(50), bottomStart = androidx.compose.foundation.shape.CornerSize(50), topEnd = androidx.compose.foundation.shape.CornerSize(4.dp), bottomEnd = androidx.compose.foundation.shape.CornerSize(4.dp)),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                        )
                                    ) {
                                        if (isProcessing || isSaving) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Text(
                                                text = "Save as copy",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                },
                                trailingButton = {
                                    Box {
                                        val rotationAngle by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (showSaveMenu) 180f else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 300)
                                        )
                                        val startCorner by androidx.compose.animation.core.animateDpAsState(
                                            targetValue = if (showSaveMenu) 50.dp else 4.dp,
                                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 300)
                                        )
                                        val buttonInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                        val isPressed by buttonInteraction.collectIsPressedAsState()
                                        val buttonScale by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (isPressed) 0.8f else 1f,
                                            animationSpec = androidx.compose.animation.core.spring(
                                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                                            )
                                        )
                                        Button(
                                            onClick = { showSaveMenu = true },
                                            interactionSource = buttonInteraction,
                                            enabled = canSave && !isProcessing && !isSaving,
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = androidx.compose.foundation.shape.CornerSize(startCorner), bottomStart = androidx.compose.foundation.shape.CornerSize(startCorner), topEnd = androidx.compose.foundation.shape.CornerSize(50), bottomEnd = androidx.compose.foundation.shape.CornerSize(50)),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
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
                                                size = 20.sp,
                                                contentDescription = "Save options dropdown",
                                                modifier = Modifier.graphicsLayer { rotationZ = rotationAngle }
                                            )
                                        }
                                        DropdownMenu(expanded = showSaveMenu, onDismissRequest = { showSaveMenu = false }) {
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("Save")
                                                        Text("Replace current image", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                },
                                                onClick = {
                                                    showSaveMenu = false
                                                    showReplaceConfirmDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text("Export options…")
                                                        Text("Convert, compress & resize", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                },
                                                onClick = {
                                                    showSaveMenu = false
                                                    showExportOptionsSheet = true
                                                }
                                            )
                                        }
                                    }
                                },
                                spacing = androidx.compose.material3.SplitButtonDefaults.Spacing
                            )
                        } else {
                            Button(
                                onClick = {
                                    onSaveCopy()
                                },
                                enabled = canSave && !isProcessing && !isSaving
                            ) {
                                if (isProcessing || isSaving) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Text(
                                        text = "Save as copy",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            } // end top bar

            // CROP TOOLBAR
            AnimatedVisibility(
                visible = !isInDetailMode && cropState.showCropper,
                enter = topEnterAnimation,
                exit = topExitAnimation
            ) {
                Row(
                    modifier = Modifier
                        .zIndex(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Grid + Straighten
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showGridOverlay = !showGridOverlay },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (showGridOverlay) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (showGridOverlay) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape,
                        ) {
                            FontIcon(
                                unicode = FontIcons.GridOn,
                                size = 24.sp,
                                contentDescription = "Show Grid",
                                tint = if (showGridOverlay) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Right cluster: Aspect ratio, Flip, Rotate, Crop Button
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            IconButton(
                                onClick = { showAspectMenu = true },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = CircleShape,
                            ) {
                                FontIcon(
                                    unicode = FontIcons.AspectRatio,
                                    size = 24.sp,
                                    contentDescription = "Aspect ratio",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showAspectMenu,
                                onDismissRequest = { showAspectMenu = false }
                            ) {
                                data class RatioOption(val label: String, val ratio: AspectRatio)
                                val options = listOf(
                                    RatioOption("Freeform", AspectRatio.Original),
                                    RatioOption("Square", AspectRatio(1f)),
                                    RatioOption("5:4", AspectRatio(5f / 4f)),
                                    RatioOption("4:3", AspectRatio(4f / 3f)),
                                    RatioOption("3:2", AspectRatio(3f / 2f)),
                                    RatioOption("16:9", AspectRatio(16f / 9f)),
                                    RatioOption("4:5", AspectRatio(4f / 5f)),
                                    RatioOption("3:4", AspectRatio(3f / 4f)),
                                    RatioOption("2:3", AspectRatio(2f / 3f)),
                                    RatioOption("9:16", AspectRatio(9f / 16f))
                                )
                                options.forEach { option ->
                                    val isSelected = selectedAspectRatio == option.ratio
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(option.label)
                                                if (isSelected) {
                                                    FontIcon(
                                                        unicode = FontIcons.Check,
                                                        size = 16.sp,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            selectedAspectRatio = option.ratio
                                            showAspectMenu = false
                                            isCropScrubbingMode = true
                                        }
                                    )
                                }
                            }
                        }

                        // Restore previous crop if available when first entering crop mode
                        LaunchedEffect(isCropScrubbingMode) {
                            if (isCropScrubbingMode) {
                                val lastCrop = extractLastCrop()
                                if (lastCrop != null) {
                                    extractedCrop = lastCrop
                                    cropInitialRotation = lastCrop.rotation
                                    imageRotation = lastCrop.rotation
                                    if (lastCrop.aspectRatioValue != -1f) {
                                        selectedAspectRatio = AspectRatio(lastCrop.aspectRatioValue)
                                    } else {
                                        selectedAspectRatio = AspectRatio.Original
                                    }
                                    initialZoom = lastCrop.zoom
                                    initialPanX = lastCrop.panX
                                    initialPanY = lastCrop.panY
                                    cropResetTrigger++
                                } else {
                                    cropInitialRotation = imageRotation
                                }
                            }
                        }

                        IconButton(
                            onClick = onFlipH,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape,
                        ) {
                            FontIcon(
                                unicode = FontIcons.Flip,
                                size = 24.sp,
                                contentDescription = "Mirror image",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onRotate90,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = CircleShape,
                        ) {
                            FontIcon(
                                unicode = FontIcons.RotateRight, // rotate 90
                                size = 24.sp,
                                contentDescription = "Rotate 90 degrees",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } // end crop toolbar
        } // end top bars Column

        val density = LocalDensity.current
        val currentTopPadding = with(density) { topToolbarHeight.toDp() } + 16.dp
        val currentBottomPadding = with(density) { bottomToolbarHeight.toDp() } + 24.dp // Safe buffer for labels and dynamic expansions

        var frozenTopPadding by remember { mutableStateOf(-1.dp) }
        var frozenBottomPadding by remember { mutableStateOf(-1.dp) }

        LaunchedEffect(isCropScrubbingMode) {
            if (isCropScrubbingMode) {
                if (frozenTopPadding < 0.dp) frozenTopPadding = currentTopPadding
                if (frozenBottomPadding < 0.dp) frozenBottomPadding = currentBottomPadding
            } else {
                frozenTopPadding = -1.dp
                frozenBottomPadding = -1.dp
            }
        }

        val effectiveTopPadding = if (frozenTopPadding >= 0.dp) frozenTopPadding else currentTopPadding
        val effectiveBottomPadding = if (frozenBottomPadding >= 0.dp) frozenBottomPadding else currentBottomPadding

        // IMAGE AREA
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
                SupportingPaneScaffold(
                    directive = navigator.scaffoldDirective,
                    value = navigator.scaffoldValue,
                    modifier = Modifier
                        .animateContentSize()
                        .fillMaxSize(),
                    mainPane = {
                        ImageViewer(
                            modifier = Modifier
                                .fillMaxSize(),
                            contentPadding = PaddingValues(top = effectiveTopPadding, bottom = effectiveBottomPadding),
                            currentImage = currentImage,
                            originalImage = originalImage,
                            isComparingOriginal = isComparingOriginal,
                            onCompareOriginalChange = { isComparingOriginal = it },
                            previewMatrix = previewMatrix,
                            previewRotation = previewRotation + imageRotation,
                            cropState = cropState,
                            cropAspectRatio = selectedAspectRatio,
                            cropResetTrigger = cropResetTrigger,
                            initialZoom = initialZoom,
                            initialPanX = initialPanX,
                            initialPanY = initialPanY,
                            initialCropRect = extractedCrop?.normalizedRect,
                            showGridOverlay = showGridOverlay,
                            showMarkup = isMarkupDrawing,
                            paths = paths,
                            currentPosition = currentPosition,
                            previousPosition = previousPosition,
                            drawMode = drawMode,
                            currentPath = currentPath,
                            currentPathProperty = currentPathProperty,
                            isSupportingPanel = navigator.scaffoldValue[SupportingPaneScaffoldRole.Supporting] == PaneAdaptedValue.Expanded,
                            onHandleTouchChange = { 
                                isHandleTouched = it
                                if (it) {
                                    hasEverTouchedHandle = true
                                } else if (hasEverTouchedHandle) {
                                    cropState = cropState.copy(hasCropChanged = true)
                                    isCropScrubbingMode = true
                                    hasEverTouchedHandle = false
                                }
                            },
                            onGestureEnd = {
                                cropState = cropState.copy(hasCropChanged = true)
                                isCropScrubbingMode = true
                            },
                            onCropRect = { rect, zoom, panX, panY ->
                                onCropRect(
                                    rect,
                                    imageRotation,
                                    zoom,
                                    panX,
                                    panY,
                                    selectedAspectRatio.value
                                )
                                imageRotation = 0f
                                initialZoom = 1f
                                initialPanX = 0f
                                initialPanY = 0f
                                cropState = cropState.copy(isCropping = false, requestSave = false, hasCropChanged = false)
                                isCropScrubbingMode = false
                                cropResetTrigger++
                                extractedCrop = null
                            },
                            addPath = addPath,
                            clearPathsUndone = clearPathsUndone,
                            setCurrentPosition = setCurrentPosition,
                            setPreviousPosition = setPreviousPosition,
                            setCurrentPath = setCurrentPath,
                            setCurrentPathProperty = setCurrentPathProperty,
                            applyDrawing = { bitmap, onFinish ->
                                entryMarkupBackup = null
                                applyDrawing(bitmap, textAnnotations) {
                                    textAnnotations = emptyList()
                                    selectedTextIndex = -1
                                    onFinish()
                                }
                            },
                            onNavigateBack = { navController.popBackStack() },
                            requestApply = requestMarkupApply,
                            onApplyHandled = { requestMarkupApply = false },
                            textAnnotations = textAnnotations,
                            onTextAnnotationsChange = { textAnnotations = it },
                            selectedTextIndex = selectedTextIndex,
                            onSelectedTextIndexChange = { selectedTextIndex = it },
                            vignetteIntensity = vignetteIntensity,
                            blurRadius = blurRadius,
                            sharpnessValue = sharpnessValue,
                            previewRotation90 = previewRotation90,
                            previewFlipH = previewFlipH
                        )
                    },
                    supportingPane = {
                        AnimatedPane(modifier = Modifier) {
                            EditorNavigator(
                                modifier = Modifier.animateContentSize(),
                                navController = navController,
                                appliedAdjustments = appliedAdjustments,
                                targetImage = targetImage,
                                targetUri = targetUri,
                                onAdjustItemLongClick = onAdjustItemLongClick,
                                onAdjustmentChange = onAdjustmentChange,
                                onAdjustmentPreview = onAdjustmentPreview,
                                onToggleFilter = onToggleFilter,
                                drawMode = drawMode,
                                setDrawMode = setDrawMode,
                                drawType = drawType,
                                setDrawType = setDrawType,
                                currentPathProperty = currentPathProperty,
                                setCurrentPathProperty = setCurrentPathProperty,
                                filterIntensity = filterIntensity,
                                onFilterIntensityChange = onFilterIntensityChange,
                                activeFilterName = activeFilterName,
                                isSupportingPanel = true,
                                onRequestTextInput = onRequestTextInput,
                                textAnnotations = textAnnotations,
                                onTextAnnotationsChange = { textAnnotations = it },
                                selectedTextIndex = selectedTextIndex
                            )
                        }
                    }
                )
            } // end image area box
            
        // Bottom Bars
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(1f) // Ensure it floats above the Image Area
                .onSizeChanged { bottomToolbarHeight = it.height }
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        ) {

            Spacer(modifier = Modifier.height(12.dp))

            // BOTTOM SECTION
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            stiffness = Spring.StiffnessHigh,
                            visibilityThreshold = IntSize.VisibilityThreshold
                        )
                    )
            ) {
                // Tool content area
                AnimatedVisibility(
                    visible = navigator.scaffoldValue[SupportingPaneScaffoldRole.Supporting] == PaneAdaptedValue.Hidden
                            && !showingEditorScreen && !isCropScrubbingMode,
                    enter = enterAnimation,
                    exit = exitAnimation
                ) {
                    EditorNavigator(
                        modifier = Modifier
                            .animateContentSize()
                            .fillMaxWidth(),
                        navController = navController,
                        appliedAdjustments = appliedAdjustments,
                        targetImage = targetImage,
                        targetUri = targetUri,
                        onAdjustItemLongClick = onAdjustItemLongClick,
                        onAdjustmentChange = onAdjustmentChange,
                        onAdjustmentPreview = onAdjustmentPreview,
                        onToggleFilter = onToggleFilter,
                        drawMode = drawMode,
                        setDrawMode = setDrawMode,
                        drawType = drawType,
                        setDrawType = setDrawType,
                        currentPathProperty = currentPathProperty,
                        setCurrentPathProperty = setCurrentPathProperty,
                        filterIntensity = filterIntensity,
                        onFilterIntensityChange = onFilterIntensityChange,
                        activeFilterName = activeFilterName,
                        isSupportingPanel = false,
                        onRequestTextInput = onRequestTextInput,
                        textAnnotations = textAnnotations,
                        onTextAnnotationsChange = { textAnnotations = it },
                        selectedTextIndex = selectedTextIndex
                    )
                }

                androidx.compose.animation.AnimatedContent(
                    targetState = when {
                        isMarkupDrawing -> 0
                        navBackStackEntry?.destination?.hasRoute<EditorDestination.AdjustDetail>() == true -> 1
                        isCropScrubbingMode -> 2
                        else -> 3
                    },
                    label = "BottomBarTransition"
                ) { targetState ->
                    when (targetState) {
                        0 -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(immersiveAlpha)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                            // Cancel / Clear button
                            androidx.compose.material3.Surface(
                                onClick = {
                                    clearDrawing()
                                    textAnnotations = emptyList()
                                    selectedTextIndex = -1
                                    entryMarkupBackup?.let { backup ->
                                        restoreMarkupBackup(backup)
                                        entryMarkupBackup = null
                                    }
                                    navController.popBackStack()
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.size(width = 64.dp, height = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FontIcon(
                                        unicode = FontIcons.Close,
                                        size = 24.sp,
                                        contentDescription = "Cancel markup",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Center tools (Undo / Redo / Add or Edit Text)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val undoEnabled by rememberedDerivedState(paths, textAnnotations) {
                                    paths.isNotEmpty() || textAnnotations.isNotEmpty()
                                }
                                IconButton(
                                    onClick = {
                                        if (paths.isNotEmpty()) {
                                            undoLastPath()
                                        } else if (textAnnotations.isNotEmpty()) {
                                            textAnnotations = textAnnotations.dropLast(1)
                                            selectedTextIndex = -1
                                        }
                                    },
                                    enabled = undoEnabled,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    FontIcon(
                                        unicode = FontIcons.Undo,
                                        size = 24.sp,
                                        contentDescription = "Undo",
                                        tint = if (undoEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    )
                                }

                                if (drawMode == DrawMode.Text) {
                                    if (selectedTextIndex in textAnnotations.indices) {
                                        IconButton(
                                            onClick = {
                                                editingTextIndex = selectedTextIndex
                                                showTextOverlay = true
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            FontIcon(
                                                unicode = FontIcons.Edit,
                                                size = 22.sp,
                                                contentDescription = "Edit Text",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onRequestTextInput,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Add,
                                            size = 24.sp,
                                            contentDescription = "Add Text",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }

                                val redoEnabled by rememberedDerivedState(pathsUndone) { pathsUndone.isNotEmpty() }
                                IconButton(
                                    onClick = redoLastPath,
                                    enabled = redoEnabled,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    FontIcon(
                                        unicode = FontIcons.Redo,
                                        size = 24.sp,
                                        contentDescription = "Redo",
                                        tint = if (redoEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    )
                                }
                            }

                            // Apply button
                            androidx.compose.material3.Surface(
                                onClick = { requestMarkupApply = true },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(width = 64.dp, height = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    FontIcon(
                                        unicode = FontIcons.Check,
                                        size = 24.sp,
                                        contentDescription = "Apply markup",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                        1 -> {
                            // Empty branch to hide bottom tabs while in detail view
                        }
                        2 -> {
                        // Show the CropScrubber (with Save/Cancel buttons) without stale clamped height
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor.CropScrubber(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                isSupportingPanel = false,
                                currentValue = imageRotation,
                                onValueChanged = { imageRotation = it },
                                onCancel = cancelCrop,
                                onDone = {
                                    cropState = cropState.copy(isCropping = true, requestSave = false)
                                    // The scrubber mode will be closed automatically when crop is successful
                                }
                            )
                        }
                    }
                    3 -> {
                        LaunchedEffect(navBackStackEntry) {
                            val dest = navBackStackEntry?.destination
                            val tab = when {
                                dest?.hasRoute<EditorDestination.Lighting>() == true -> EditorItems.Lighting
                                dest?.hasRoute<EditorDestination.Filters>() == true -> EditorItems.Filters
                                dest?.hasRoute<EditorDestination.Markup>() == true -> EditorItems.Markup
                                dest?.hasRoute<EditorDestination.Colour>() == true -> EditorItems.Colour
                                dest?.hasRoute<EditorDestination.Effects>() == true -> EditorItems.Effects
                                dest?.hasRoute<EditorDestination.More>() == true -> EditorItems.More
                                else -> null
                            }
                            if (tab != null) selectedTab = tab
                        }
                        EditorSelector(
                            modifier = Modifier.fillMaxWidth().alpha(immersiveAlpha),
                            selectedItem = selectedTab,
                            isSupportingPanel = false,
                            onItemClick = { editorItem ->
                                if (selectedTab == EditorItems.Filters && editorItem != EditorItems.Filters) {
                                    commitFilter()
                                }
                                selectedTab = editorItem
                                val dest = when (editorItem) {
                                    EditorItems.Lighting -> EditorDestination.Lighting
                                    EditorItems.Filters -> EditorDestination.Filters
                                    EditorItems.Markup -> EditorDestination.Markup
                                    EditorItems.Colour -> EditorDestination.Colour
                                    EditorItems.Effects -> EditorDestination.Effects
                                    EditorItems.More -> EditorDestination.More
                                }
                                navController.navigate(dest) {
                                    popUpTo(navController.graph.id) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Loading overlay (debounced for saving so fast saves never flicker full-screen spinner)
        androidx.compose.animation.AnimatedVisibility(
            visible = showSavingModal || requestMarkupApply || isProcessing,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .background(color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f))
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                com.prantiux.pixelgallery.ui.components.ContainedExpressiveLoadingIndicator()
            }
        }

        // Invisible touch blocker during save
        if (isSaving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
            )
        }

        // Text markup overlay
        if (showTextOverlay) {
            val editingAnn = textAnnotations.getOrNull(editingTextIndex)
            BackHandler {
                editingTextIndex = -1
                showTextOverlay = false
            }
            TextMarkupOverlay(
                initialText = editingAnn?.text.orEmpty(),
                initialColor = editingAnn?.color ?: Color.White,
                onDone = { text, color ->
                    if (editingTextIndex in textAnnotations.indices) {
                        val updated = textAnnotations.toMutableList()
                        updated[editingTextIndex] = updated[editingTextIndex].copy(text = text, color = color)
                        textAnnotations = updated
                    } else {
                        textAnnotations = textAnnotations + TextAnnotation(
                            text = text,
                            color = color,
                            position = Offset(0.1f, 0.45f)
                        )
                    }
                    editingTextIndex = -1
                    showTextOverlay = false
                },
                onRemove = {
                    if (editingTextIndex in textAnnotations.indices) {
                        val updated = textAnnotations.toMutableList()
                        updated.removeAt(editingTextIndex)
                        textAnnotations = updated
                        selectedTextIndex = -1
                    }
                    editingTextIndex = -1
                    showTextOverlay = false
                }
            )
        }

        if (showExportOptionsSheet) {
            val previewBmp = currentImage ?: targetImage
            val baseW = previewBmp?.width ?: 0
            val baseH = previewBmp?.height ?: 0
            PhotoExportOptionsSheet(
                baseWidth = baseW,
                baseHeight = baseH,
                previewBitmap = previewBmp,
                onExport = { fmt, quality, scale ->
                    showExportOptionsSheet = false
                    onSaveCustom(fmt, quality, scale)
                },
                onDismiss = { showExportOptionsSheet = false }
            )
        }

        // Replace confirmation dialog
        ExpressiveConfirmationDialog(
            visible = showReplaceConfirmDialog,
            modifier = Modifier.zIndex(99f),
            title = "Replace original image?",
            subtitle = "This will overwrite the original image with your changes. You won't be able to undo this action.",
            confirmText = "Replace",
            confirmButtonColor = MaterialTheme.colorScheme.primary,
            confirmTextColor = MaterialTheme.colorScheme.onPrimary,
            iconUnicode = FontIcons.Save,
            iconTint = MaterialTheme.colorScheme.primary,
            fullWidth = true,
            onConfirm = {
                showReplaceConfirmDialog = false
                onOverride()
            },
            onDismiss = { showReplaceConfirmDialog = false }
        )

        // Discard edits confirmation dialog
        ExpressiveConfirmationDialog(
            visible = showDiscardDialog,
            modifier = Modifier.zIndex(99f),
            title = "Discard edits?",
            subtitle = "If you go back now, you will lose all the changes you've made.",
            confirmText = "Discard",
            confirmButtonColor = MaterialTheme.colorScheme.error,
            confirmTextColor = MaterialTheme.colorScheme.onError,
            iconUnicode = FontIcons.Delete,
            iconTint = MaterialTheme.colorScheme.error,
            fullWidth = true,
            onConfirm = {
                showDiscardDialog = false
                onClose()
            },
            onDismiss = { showDiscardDialog = false }
        )

        // Image loading overlay
        androidx.compose.animation.AnimatedVisibility(
            visible = currentImage == null,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut()
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                com.prantiux.pixelgallery.ui.components.ContainedExpressiveLoadingIndicator()
            }
        }

        // Tier 0: Protect save/replace operation from back navigation interruption
        BackHandler(enabled = isSaving) {
            // No-op: Consume back event while save/replace is writing to disk
        }

        // Tier 1: Menu dismissals on back
        BackHandler(enabled = showSaveMenu || showAspectMenu) {
            showSaveMenu = false
            showAspectMenu = false
        }

        // Tier 2: Cancel markup cleanly on system Back (matches explicit Cancel button and restores backup markup)
        BackHandler(enabled = isMarkupDrawing) {
            clearDrawing()
            textAnnotations = emptyList()
            selectedTextIndex = -1
            entryMarkupBackup?.let { backup ->
                restoreMarkupBackup(backup)
                entryMarkupBackup = null
            }
            navController.popBackStack()
        }

        // Tier 3: Crop Scrubbing Mode -> cancel crop/rotation adjustments
        BackHandler(enabled = !isMarkupDrawing && isCropScrubbingMode) {
            cancelCrop()
        }

        // Tier 4: Nested Sub-screens in NavHost (excluding AdjustDetail, whose AdjustScrubber BackHandler resets preview first)
        val isInAdjustDetail = navBackStackEntry?.destination?.hasRoute<EditorDestination.AdjustDetail>() == true
        BackHandler(enabled = !isMarkupDrawing && !isCropScrubbingMode && !isOnTopLevelTab && !isInAdjustDetail) {
            navController.popBackStack()
        }

        // Tier 5: Top-Level Tabs (Lighting, Filters, Markup, Colour, Effects, More) -> Exit editor directly when unsaved changes exist; otherwise allow system predictive back
        BackHandler(enabled = !isMarkupDrawing && !isCropScrubbingMode && isOnTopLevelTab && hasUnsavedChanges) {
            handleClose()
        }
    }
    } } // End of CompositionLocalProvider
@Composable
inline fun <T> rememberedDerivedState(
    vararg inputs: Any?,
    crossinline producer: () -> T
): androidx.compose.runtime.State<T> {
    return androidx.compose.runtime.remember(*inputs) {
        androidx.compose.runtime.derivedStateOf { producer() }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PhotoExportOptionsSheet(
    baseWidth: Int,
    baseHeight: Int,
    previewBitmap: Bitmap?,
    onExport: (com.prantiux.pixelgallery.domain.model.editor.SaveFormat, Int, Float) -> Unit,
    onDismiss: () -> Unit
) {
    val formats = listOf(
        com.prantiux.pixelgallery.domain.model.editor.SaveFormat.JPEG to "JPEG",
        com.prantiux.pixelgallery.domain.model.editor.SaveFormat.PNG to "PNG",
        com.prantiux.pixelgallery.domain.model.editor.SaveFormat.WEBP_LOSSY to "WebP",
        com.prantiux.pixelgallery.domain.model.editor.SaveFormat.WEBP_LOSSLESS to "WebP Lossless"
    )
    val scales = listOf(1f to "100%", 0.75f to "75%", 0.5f to "50%", 0.25f to "25%")

    var selectedFormat by remember { mutableStateOf<com.prantiux.pixelgallery.domain.model.editor.SaveFormat>(com.prantiux.pixelgallery.domain.model.editor.SaveFormat.JPEG) }
    var quality by remember { mutableFloatStateOf(92f) }
    var selectedScale by remember { mutableFloatStateOf(1f) }
    val isLossy = selectedFormat == com.prantiux.pixelgallery.domain.model.editor.SaveFormat.JPEG ||
        selectedFormat == com.prantiux.pixelgallery.domain.model.editor.SaveFormat.WEBP_LOSSY

    val targetW = (baseWidth * selectedScale).roundToInt().coerceAtLeast(1)
    val targetH = (baseHeight * selectedScale).roundToInt().coerceAtLeast(1)

    // Real estimated file size computed off the UI thread when format, quality, or resolution changes
    val estimatedBytes by androidx.compose.runtime.produceState<Long?>(
        initialValue = null,
        previewBitmap, selectedFormat, quality.roundToInt(), selectedScale
    ) {
        val bmp = previewBitmap ?: return@produceState
        kotlinx.coroutines.delay(90)
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val outBmp = if (selectedScale < 0.99f) {
                    Bitmap.createScaledBitmap(
                        bmp,
                        (bmp.width * selectedScale).roundToInt().coerceAtLeast(1),
                        (bmp.height * selectedScale).roundToInt().coerceAtLeast(1),
                        true
                    )
                } else bmp
                val baos = java.io.ByteArrayOutputStream()
                val q = if (isLossy) quality.roundToInt().coerceIn(10, 100) else 100
                outBmp.compress(selectedFormat.format, q, baos)
                if (outBmp !== bmp) outBmp.recycle()
                baos.size().toLong()
            }.getOrNull()
        }
    }

    val estLabel = estimatedBytes?.let { bytes ->
        when {
            bytes >= 1_048_576L -> String.format(java.util.Locale.US, "~%.1f MB", bytes / 1_048_576.0)
            bytes >= 1024L -> String.format(java.util.Locale.US, "~%d KB", (bytes / 1024.0).roundToInt())
            else -> "~$bytes B"
        }
    }

    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Export Options", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (baseWidth > 0 && baseHeight > 0) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = if (estLabel != null) "$targetW × $targetH · $estLabel" else "$targetW × $targetH",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Text("Format", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                formats.forEach { (fmt, label) ->
                    val selected = selectedFormat == fmt
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedFormat = fmt },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (isLossy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quality", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${quality.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                androidx.compose.material3.Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 10f..100f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(95f to "High", 80f to "Balanced", 60f to "Small").forEach { (q, presetLabel) ->
                        val active = kotlin.math.abs(quality - q) < 2f
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { quality = q },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$presetLabel (${q.toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Lossless format — saves at full 100% quality",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text("Resolution", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                scales.forEach { (scale, label) ->
                    val selected = kotlin.math.abs(selectedScale - scale) < 0.01f
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedScale = scale },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = { onExport(selectedFormat, if (isLossy) quality.roundToInt() else 100, selectedScale) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = CircleShape
            ) {
                Text("Export copy", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

