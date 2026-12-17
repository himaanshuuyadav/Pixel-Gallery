package com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor

import android.graphics.Bitmap
import android.graphics.ColorMatrix as NativeColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RectF
import android.graphics.RenderEffect
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.prantiux.pixelgallery.domain.model.editor.CropState
import com.prantiux.pixelgallery.domain.model.editor.DrawMode
import com.prantiux.pixelgallery.domain.model.editor.PathProperties
import com.prantiux.pixelgallery.domain.model.editor.TextAnnotation
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.markup.MarkupPainter
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.resizeBitmap
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.safeSystemGesturesPadding
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable
import com.smarttoolfactory.cropper.ImageCropper
import com.smarttoolfactory.cropper.model.AspectRatio
import com.smarttoolfactory.cropper.model.OutlineType
import com.smarttoolfactory.cropper.model.RectCropShape
import com.smarttoolfactory.cropper.settings.CropDefaults
import com.smarttoolfactory.cropper.settings.CropOutlineProperty
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity


@Composable
fun ImageViewer(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentImage: Bitmap?,
    originalImage: Bitmap? = null,
    isComparingOriginal: Boolean = false,
    onCompareOriginalChange: (Boolean) -> Unit = {},
    previewMatrix: ColorMatrix?,
    previewRotation: Float,
    cropState: CropState,
    cropAspectRatio: AspectRatio = AspectRatio.Original,
    cropResetTrigger: Int = 0,
    initialZoom: Float = 1f,
    initialPanX: Float = 0f,
    initialPanY: Float = 0f,
    initialCropRect: android.graphics.RectF? = null,
    showGridOverlay: Boolean = false,
    showMarkup: Boolean,
    paths: List<Pair<Path, PathProperties>>,
    currentPosition: Offset,
    previousPosition: Offset,
    drawMode: DrawMode,
    currentPath: Path,
    currentPathProperty: PathProperties,
    isSupportingPanel: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onHandleTouchChange: (Boolean) -> Unit = {},
    onGestureEnd: () -> Unit = {},
    onCropRect: (RectF, Float, Float, Float) -> Unit,
    addPath: (Path, PathProperties) -> Unit,
    clearPathsUndone: () -> Unit,
    setCurrentPosition: (Offset) -> Unit,
    setPreviousPosition: (Offset) -> Unit,
    setCurrentPath: (Path) -> Unit,
    setCurrentPathProperty: (PathProperties) -> Unit,
    applyDrawing: (Bitmap, () -> Unit) -> Unit,
    onNavigateBack: () -> Unit = {},
    requestApply: Boolean = false,
    onApplyHandled: () -> Unit = {},
    textAnnotations: List<TextAnnotation> = emptyList(),
    onTextAnnotationsChange: (List<TextAnnotation>) -> Unit = {},
    selectedTextIndex: Int = -1,
    onSelectedTextIndexChange: (Int) -> Unit = {},
    vignetteIntensity: Float = 0f,
    blurRadius: Float = 0f,
    sharpnessValue: Float = 0f,
    previewRotation90: Float = 0f,
    previewFlipH: Boolean = false
) {

    val resizedBitmap by produceState<Bitmap?>(
        initialValue = currentImage?.takeIf { it.width <= 2048 && it.height <= 2048 },
        key1 = currentImage
    ) {
        val src = currentImage
        value = if (src == null || (src.width <= 2048 && src.height <= 2048)) {
            src
        } else {
            withContext(Dispatchers.Default) { resizeBitmap(src, 2048, 2048) }
        }
    }
    val resizedOriginalBitmap by produceState<Bitmap?>(
        initialValue = originalImage?.takeIf { it.width <= 2048 && it.height <= 2048 },
        key1 = originalImage
    ) {
        val src = originalImage
        value = if (src == null || (src.width <= 2048 && src.height <= 2048)) {
            src
        } else {
            withContext(Dispatchers.Default) { resizeBitmap(src, 2048, 2048) }
        }
    }

    // Compose the effective preview matrix: existing previewMatrix + sharpness contrast boost
    val effectiveMatrix = remember(previewMatrix, sharpnessValue) {
        val base = previewMatrix
        if (sharpnessValue <= 5f) base
        else {
            val t = ((sharpnessValue - 5f) / 4f).coerceIn(0f, 1f)
            val contrast = 1f + t * 0.4f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val sharpMatrix = ColorMatrix(floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            ))
            if (base != null) {
                sharpMatrix.timesAssign(base)
                sharpMatrix
            } else sharpMatrix
        }
    }


    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val animatedCornerRadius by animateDpAsState(
        targetValue = if (showMarkup) 0.dp else 16.dp,
        animationSpec = tween(350),
        label = "cornerRadius"
    )
    val animatedBgAlpha by animateFloatAsState(
        targetValue = if (showMarkup) 0f else 1f,
        animationSpec = tween(350),
        label = "bgAlpha"
    )
    val animatedTopPadding by animateDpAsState(
        targetValue = if (showMarkup || isSupportingPanel) 0.dp else 16.dp,
        animationSpec = tween(350),
        label = "topPadding"
    )

    Box(
        modifier = modifier
            .padding(top = animatedTopPadding)
            .then(
                if (!showMarkup) Modifier.safeSystemGesturesPadding(onlyLeft = isSupportingPanel)
                else Modifier
            )
            .background(
                color = surfaceColor.copy(alpha = animatedBgAlpha),
                shape = RoundedCornerShape(animatedCornerRadius)
            )
            .then(
                if (!cropState.showCropper) {
                    Modifier
                        .clip(RoundedCornerShape(animatedCornerRadius))
                        .clipToBounds()
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            modifier = Modifier.fillMaxSize(),
            visible = resizedBitmap != null && !cropState.showCropper,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = previewRotation + previewRotation90
                        scaleX = if (previewFlipH) -1f else 1f
                    },
                contentAlignment = Alignment.Center
            ) {
                if (!showMarkup) {
                    Box(modifier = Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
                        val showOriginal = isComparingOriginal && resizedOriginalBitmap != null
                        val displayedBitmap = if (showOriginal) resizedOriginalBitmap else resizedBitmap
                        val latestOnCompareOriginalChange by rememberUpdatedState(onCompareOriginalChange)
                        androidx.compose.animation.AnimatedContent(
                            targetState = displayedBitmap,
                            transitionSpec = {
                                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(0)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150))
                            },
                            label = "ImageCrossfade"
                        ) { bitmap ->
                            if (bitmap != null) {
                                val zoomState = rememberZoomState()
                                val latestOnLongClick by rememberUpdatedState(onLongClick)
                                LaunchedEffect(bitmap) {
                                    zoomState.setContentSize(
                                        Size(bitmap.width.toFloat(), bitmap.height.toFloat())
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zoomable(zoomState = zoomState)
                                ) {
                                    Image(
                                        bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        alignment = Alignment.Center,
                                        colorFilter = if (showOriginal) null else effectiveMatrix?.let { ColorFilter.colorMatrix(it) },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (!showOriginal && blurRadius > 0f) Modifier.blur(
                                                    radiusX = (blurRadius * 2f).dp,
                                                    radiusY = (blurRadius * 2f).dp
                                                ) else Modifier
                                            )
                                            .pointerInput(Unit) {
                                                val touchSlopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    val triggeredTimeout = withTimeoutOrNull(220L) {
                                                        while (true) {
                                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                                            if (event.changes.count { it.pressed } > 1) return@withTimeoutOrNull false
                                                            val ch = event.changes.firstOrNull { it.id == down.id }
                                                                ?: return@withTimeoutOrNull false
                                                            if (!ch.pressed) return@withTimeoutOrNull false
                                                            val dx = ch.position.x - down.position.x
                                                            val dy = ch.position.y - down.position.y
                                                            if (dx * dx + dy * dy > touchSlopSq) return@withTimeoutOrNull false
                                                        }
                                                    }
                                                    if (triggeredTimeout == null) {
                                                        latestOnLongClick?.invoke()
                                                        latestOnCompareOriginalChange(true)
                                                        try {
                                                            while (true) {
                                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                                val ch = event.changes.firstOrNull { it.id == down.id }
                                                                if (ch == null || !ch.pressed || event.changes.count { it.pressed } > 1) {
                                                                    break
                                                                }
                                                            }
                                                        } finally {
                                                            latestOnCompareOriginalChange(false)
                                                        }
                                                    }
                                                }
                                            }
                                    )
                                    // Vignette overlay clipped strictly inside the fitted image rectangle so it tracks zoom/crop
                                    if (!showOriginal && vignetteIntensity > 0f) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val imgW = bitmap.width.toFloat().coerceAtLeast(1f)
                                            val imgH = bitmap.height.toFloat().coerceAtLeast(1f)
                                            val scale = minOf(size.width / imgW, size.height / imgH)
                                            val contentW = imgW * scale
                                            val contentH = imgH * scale
                                            val left = (size.width - contentW) / 2f
                                            val top = (size.height - contentH) / 2f
                                            val contentCx = size.width / 2f
                                            val contentCy = size.height / 2f
                                            val contentRadius = maxOf(contentW, contentH) / 2f * 1.2f

                                            val alpha = (vignetteIntensity * 200f / 255f).coerceIn(0f, 1f)
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colorStops = arrayOf(
                                                        0.0f to Color.Transparent,
                                                        0.5f to Color.Transparent,
                                                        1.0f to Color.Black.copy(alpha = alpha)
                                                    ),
                                                    center = Offset(contentCx, contentCy),
                                                    radius = contentRadius,
                                                    tileMode = TileMode.Clamp
                                                ),
                                                topLeft = Offset(left, top),
                                                size = Size(contentW, contentH)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (showOriginal) {
                            androidx.compose.material3.Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 12.dp)
                            ) {
                                androidx.compose.material3.Text(
                                    text = "Original",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .clipToBounds(),
                        contentAlignment = Alignment.Center
                    ) {
                        MarkupPainter(
                            bitmap = resizedBitmap!!,
                            paths = paths,
                            addPath = addPath,
                            clearPathsUndone = clearPathsUndone,
                            currentPosition = currentPosition,
                            setCurrentPosition = setCurrentPosition,
                            previousPosition = previousPosition,
                            setPreviousPosition = setPreviousPosition,
                            drawMode = drawMode,
                            currentPath = currentPath,
                            setCurrentPath = setCurrentPath,
                            currentPathProperty = currentPathProperty,
                            setCurrentPathProperty = setCurrentPathProperty,
                            currentImage = currentImage,
                            applyDrawing = applyDrawing,
                            onNavigateBack = onNavigateBack,
                            requestApply = requestApply,
                            onApplyHandled = onApplyHandled,
                            textAnnotations = textAnnotations,
                            onTextAnnotationsChange = onTextAnnotationsChange,
                            selectedTextIndex = selectedTextIndex,
                            onSelectedTextIndexChange = onSelectedTextIndexChange
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            modifier = Modifier.fillMaxSize(),
            visible = resizedBitmap != null && cropState.showCropper,
            enter = fadeIn(tween(250)) + scaleIn(
                initialScale = 0.9f, 
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ),
            exit = fadeOut(tween(200)) + scaleOut(
                targetScale = 0.9f,
                animationSpec = tween(200)
            )
        ) {
            val showOriginal = isComparingOriginal && resizedOriginalBitmap != null
            val bitmap = (if (showOriginal) resizedOriginalBitmap else resizedBitmap) ?: return@AnimatedVisibility
            val previewBitmap = remember(bitmap) { bitmap.asImageBitmap() }
            val targetRatio = cropAspectRatio
                val props = remember(targetRatio) {
                    CropDefaults.properties(
                        handleSize = 40f,
                        cropOutlineProperty = CropOutlineProperty(
                            outlineType = OutlineType.RoundedRect,
                            cropOutline = RectCropShape(
                                id = 0,
                                title = OutlineType.RoundedRect.name
                            )
                        ),
                        aspectRatio = targetRatio,
                        overlayRatio = 1f,
                        fixedAspectRatio = targetRatio != AspectRatio.Original
                    )
                }
                val effectiveColorFilter = if (showOriginal) null else effectiveMatrix?.let { ColorFilter.colorMatrix(it) }
                ImageCropper(
                    modifier = Modifier.fillMaxSize(),
                    imageBitmap = previewBitmap,
                    colorFilter = effectiveColorFilter,
                    contentDescription = null,
                    cropStyle = CropDefaults.style(
                        drawGrid = showGridOverlay,
                        handleColor = MaterialTheme.colorScheme.tertiary,
                        overlayColor = Color.DarkGray,
                        strokeWidth = 2.dp,
                        backgroundColor = Color(0xD9000000)
                    ),
                    cropProperties = props,
                    crop = cropState.isCropping,
                    onCropStart = {},
                    onCropSuccess = {},
                    onCropRect = onCropRect,
                    cropResetTrigger = cropResetTrigger,
                    initialZoom = initialZoom,
                    initialPanX = initialPanX,
                    initialPanY = initialPanY,
                    initialCropRect = initialCropRect,
                    onHandleTouchChange = onHandleTouchChange,
                    onGestureEnd = onGestureEnd,
                    imageRotation = previewRotation + previewRotation90,
                    flipHorizontal = previewFlipH,
                    contentPadding = contentPadding
                )
        }
    }
}
