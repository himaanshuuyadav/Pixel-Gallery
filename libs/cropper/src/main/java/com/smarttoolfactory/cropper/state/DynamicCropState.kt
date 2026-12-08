package com.smarttoolfactory.cropper.state

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.unit.IntSize
import com.smarttoolfactory.cropper.TouchRegion
import com.smarttoolfactory.cropper.handlesTouched
import com.smarttoolfactory.cropper.model.AspectRatio
import com.smarttoolfactory.cropper.settings.CropProperties
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * State for cropper with dynamic overlay. Overlay of this state can be moved or resized
 * using handles or touching inner position of overlay. When overlay overflow out of image bounds
 * or moves out of bounds it animates back to valid size and position
 *
 * @param handleSize size of the handle to control, move or scale dynamic overlay
 * @param imageSize size of the **Bitmap**
 * @param containerSize size of the Composable that draws **Bitmap**
 * @param maxZoom maximum zoom value
 * @param fling when set to true dragging pointer builds up velocity. When last
 * pointer leaves Composable a movement invoked against friction till velocity drops below
 * to threshold
 * @param zoomable when set to true zoom is enabled
 * @param pannable when set to true pan is enabled
 * @param rotatable when set to true rotation is enabled
 * @param limitPan limits pan to bounds of parent Composable. Using this flag prevents creating
 * @param minDimension minimum size of the overlay, if null defaults to handleSize * 2
 * @param fixedAspectRatio when set to true aspect ratio of overlay is fixed
 * empty space on sides or edges of parent
 */
class DynamicCropState internal constructor(
    private var handleSize: Float,
    imageSize: IntSize,
    containerSize: IntSize,
    drawAreaSize: IntSize,
    aspectRatio: AspectRatio,
    overlayRatio: Float,
    maxZoom: Float,
    fling: Boolean,
    zoomable: Boolean,
    pannable: Boolean,
    rotatable: Boolean,
    limitPan: Boolean,
    private val minDimension: IntSize?,
    private var fixedAspectRatio: Boolean,
    initialOffsetY: Int = 0,
    safeDrawAreaHeight: Int = 0,
    initialZoom: Float = 1f,
    initialPanX: Float = 0f,
    initialPanY: Float = 0f,
    initialRotation: Float = 0f,
    initialNormalizedRect: android.graphics.RectF? = null
) : CropState(
    imageSize = imageSize,
    containerSize = containerSize,
    drawAreaSize = drawAreaSize,
    aspectRatio = aspectRatio,
    overlayRatio = overlayRatio,
    maxZoom = maxZoom,
    fling = fling,
    zoomable = zoomable,
    pannable = pannable,
    rotatable = rotatable,
    limitPan = limitPan,
    initialOffsetY = initialOffsetY,
    safeDrawAreaHeight = safeDrawAreaHeight,
    initialZoom = initialZoom,
    initialPanX = initialPanX,
    initialPanY = initialPanY,
    initialRotation = initialRotation,
    initialNormalizedRect = initialNormalizedRect
) {

    /**
     * Rectangle that covers bounds of Composable. This is a rectangle uses [containerSize] as
     * size and [Offset.Zero] as top left corner
     */
    private val rectBounds = Rect(
        offset = Offset.Zero,
        size = Size(containerSize.width.toFloat(), containerSize.height.toFloat())
    )

    // This rectangle is needed to set bounds set at first touch position while
    // moving to constraint current bounds to temp one from first down
    // When pointer is up
    private var rectTemp = Rect.Zero

    // Touch position for edge of the rectangle, used for not jumping to edge of rectangle
    // when user moves a handle. We set positionActual as position of selected handle
    // and using this distance as offset to not have a jump from touch position
    private var distanceToEdgeFromTouch = Offset.Zero

    private var doubleTapped = false

    // Check if transform gesture has been invoked
    // inside overlay but with multiple pointers to zoom
    private var gestureInvoked = false

    override suspend fun updateProperties(cropProperties: CropProperties, forceUpdate: Boolean) {
        handleSize = cropProperties.handleSize
        fixedAspectRatio = cropProperties.fixedAspectRatio
        super.updateProperties(cropProperties, forceUpdate)
        animateTransformationToOverlayBounds(overlayRect, animate = true)
        drawAreaRect = updateImageDrawRectFromTransformation()
    }

    override suspend fun onDown(change: PointerInputChange) {

        rectTemp = overlayRect.copy()

        val position = change.position
        val touchPositionScreenX = position.x
        val touchPositionScreenY = position.y

        val touchPositionOnScreen = Offset(touchPositionScreenX, touchPositionScreenY)

        // Get whether user touched outside, handles of rectangle or inner region or overlay
        // rectangle. Depending on where is touched we can move or scale overlay
        touchRegion = getTouchRegion(
            position = touchPositionOnScreen,
            rect = overlayRect,
            threshold = handleSize
        )

        // This is the difference between touch position and edge
        // This is required for not moving edge of draw rect to touch position on move
        distanceToEdgeFromTouch =
            getDistanceToEdgeFromTouch(touchRegion, rectTemp, touchPositionOnScreen)
    }

    override suspend fun onMove(changes: List<PointerInputChange>) {

        if (changes.isEmpty()) {
            touchRegion = TouchRegion.None
            return
        }

        // Allow a two-finger pinch to resize the crop box whether the gesture starts inside the
        // overlay or on a handle/edge. Previously only an inside start counted, so putting two
        // fingers on the resize handles/edges did nothing (couldn't grab two resizers at once).
        gestureInvoked = false // Disabled resizing frame on pinch

        // If overlay is touched and pointer size is one update
        // or pointer size is bigger than one but touched any handles update
        if (touchRegion != TouchRegion.None && changes.size == 1 && !gestureInvoked) {

            val change = changes.first()

            // Default min dimension is handle size * 2
            val doubleHandleSize = handleSize * 2
            val defaultMinDimension =
                IntSize(doubleHandleSize.roundToInt(), doubleHandleSize.roundToInt())

            // update overlay rectangle based on where its touched and touch position to corners
            // This function moves and/or scales overlay rectangle
            val newRect = updateOverlayRect(
                distanceToEdgeFromTouch = distanceToEdgeFromTouch,
                touchRegion = touchRegion,
                minDimension = minDimension ?: defaultMinDimension,
                rectTemp = rectTemp,
                overlayRect = overlayRect,
                change = change,
                aspectRatio = getAspectRatio(),
                fixedAspectRatio = fixedAspectRatio,
            )

            snapOverlayRectTo(newRect)
        }
    }

    private fun getAspectRatio(): Float {
        return if (aspectRatio == AspectRatio.Original) {
            if (imageSize.height > 0) imageSize.width / imageSize.height.toFloat() else 1f
        } else {
            aspectRatio.value
        }
    }

    override suspend fun onUp(change: PointerInputChange) = coroutineScope {
        val region = touchRegion
        touchRegion = TouchRegion.None

        try {
            if (region != TouchRegion.None) {

                // Resizing/moving the crop box with a handle no longer zooms the image to fit the
                // selection (the old one-way zoom-in felt klunky and could not be zoomed back out).
                // Constrain the crop box to the *visible image* (intersection of the container and
                // the image draw area), not just the container. Previously a box dragged past the
                // image edge - common when the image is letterboxed and the draw area is smaller than
                // the container - made animateTransformationToOverlayBounds() zoom the image in to
                // cover the oversized box. Clamping the overlay to the image first means no zoom-in is
                // ever required, so the crop box behaves like a plain selection rectangle (#956).
                val imageBounds = Rect(
                    left = maxOf(rectBounds.left, drawAreaRect.left),
                    top = maxOf(rectBounds.top, drawAreaRect.top),
                    right = minOf(rectBounds.right, drawAreaRect.right),
                    bottom = minOf(rectBounds.bottom, drawAreaRect.bottom)
                )
                val clampedOverlay = calculateOverlayRectInBounds(imageBounds, overlayRect)
                if (clampedOverlay != overlayRect) {

                    // Animate overlay to new bounds inside the visible image
                    rectTemp = clampedOverlay
                    animateOverlayRectTo(rectTemp)
                }

                // Pan the image so it keeps covering the (now in-bounds) overlay. Because the overlay
                // already fits within the image draw area, this no longer zooms in.
                animateTransformationToOverlayBounds(overlayRect, true)

                // Update image draw area after animating pan, zoom or rotation is completed
                drawAreaRect = updateImageDrawRectFromTransformation()
            }
        } finally {
            gestureInvoked = false
        }
    }

    override suspend fun onGesture(
        centroid: Offset,
        panChange: Offset,
        zoomChange: Float,
        rotationChange: Float,
        mainPointer: PointerInputChange,
        changes: List<PointerInputChange>
    ) {

        if (gestureInvoked) {
            // Two-finger pinch started inside the overlay: resize (and move) the crop box
            // itself instead of zooming the underlying image.
            doubleTapped = false
            snapOverlayRectTo(resizeOverlayBy(zoomChange, panChange))
        } else if (touchRegion == TouchRegion.None || changes.size > 1) {
            doubleTapped = false

            updateTransformState(
                centroid = centroid,
                zoomChange = zoomChange,
                panChange = panChange,
                rotationChange = rotationChange
            )

            // Update image draw rectangle based on pan, zoom or rotation change
            drawAreaRect = updateImageDrawRectFromTransformation()

            // Fling Gesture
            if (pannable && fling) {
                if (changes.size == 1) {
                    addPosition(mainPointer.uptimeMillis, mainPointer.position)
                }
            }
        }
    }

    /**
     * Resize the overlay rectangle by a pinch [zoomChange] around its center and move it by
     * [panChange], keeping the new rectangle inside container bounds and above the minimum
     * dimension. When [fixedAspectRatio] is set the overlay aspect ratio is preserved.
     */
    private fun resizeOverlayBy(zoomChange: Float, panChange: Offset): Rect {
        val current = overlayRect

        val doubleHandleSize = handleSize * 2
        val minWidth = (minDimension?.width ?: doubleHandleSize.roundToInt()).toFloat()
        val minHeight = (minDimension?.height ?: doubleHandleSize.roundToInt()).toFloat()

        val maxWidth = containerSize.width.toFloat()
        val maxHeight = containerSize.height.toFloat()

        var newWidth = (current.width * zoomChange)
        var newHeight = (current.height * zoomChange)

        if (fixedAspectRatio) {
            // Preserve aspect ratio by deriving height from the width scale
            val aspect = if (current.height != 0f) current.width / current.height else 1f
            newWidth = newWidth.coerceIn(minWidth, maxWidth)
            newHeight = (newWidth / aspect).coerceIn(minHeight, maxHeight)
            newWidth = newHeight * aspect
        } else {
            newWidth = newWidth.coerceIn(minWidth, maxWidth)
            newHeight = newHeight.coerceIn(minHeight, maxHeight)
        }

        val centerX = current.center.x + panChange.x
        val centerY = current.center.y + panChange.y

        var left = centerX - newWidth / 2f
        var top = centerY - newHeight / 2f

        left = left.coerceIn(0f, (maxWidth - newWidth).coerceAtLeast(0f))
        top = top.coerceIn(0f, (maxHeight - newHeight).coerceAtLeast(0f))

        return Rect(left, top, left + newWidth, top + newHeight)
    }

    /**
     * Issue: after resizing the crop box with a handle, expand the overlay back to fill the
     * available frame (keeping its aspect ratio) and zoom the image so the previously selected
     * region exactly fills the new overlay. This gives the expected "zoom to fit" behaviour.
     */
    private suspend fun animateResizeToFitOverlay() {
        val containerWidth = containerSize.width.toFloat()
        val containerHeight = containerSize.height.toFloat()

        val drawArea = drawAreaRect
        val overlay = overlayRect

        if (drawArea.width <= 0f || drawArea.height <= 0f ||
            overlay.width <= 0f || overlay.height <= 0f
        ) {
            // Fall back to the previous behaviour if we can't compute a valid transform
            animateTransformationToOverlayBounds(overlay, animate = true)
            drawAreaRect = updateImageDrawRectFromTransformation()
            return
        }

        // Largest box with the current overlay aspect ratio that fits the frame
        val boxRatio = overlay.width / overlay.height
        val maxWidth = containerWidth * overlayRatio
        val maxHeight = containerHeight * overlayRatio
        var targetWidth = maxWidth
        var targetHeight = targetWidth / boxRatio
        if (targetHeight > maxHeight) {
            targetHeight = maxHeight
            targetWidth = targetHeight * boxRatio
        }

        val rawScale = targetWidth / overlay.width
        val newZoom = (zoom * rawScale).coerceIn(zoomMin, zoomMax)
        val effectiveScale = if (zoom != 0f) newZoom / zoom else 1f

        // Recompute the achievable target size when zoom is clamped
        targetWidth = overlay.width * effectiveScale
        targetHeight = overlay.height * effectiveScale

        val targetLeft = (containerWidth - targetWidth) / 2f
        val targetTop = (containerHeight - targetHeight) / 2f
        val targetOverlay = Rect(
            targetLeft,
            targetTop,
            targetLeft + targetWidth,
            targetTop + targetHeight
        )

        // New image draw area that keeps the same image region under the new overlay
        val newDrawWidth = drawAreaSize.width * newZoom
        val newDrawHeight = drawAreaSize.height * newZoom
        val newDrawLeft = targetOverlay.left - (overlay.left - drawArea.left) * effectiveScale
        val newDrawTop = targetOverlay.top - (overlay.top - drawArea.top) * effectiveScale
        val newDrawArea = Rect(
            newDrawLeft,
            newDrawTop,
            newDrawLeft + newDrawWidth,
            newDrawTop + newDrawHeight
        )

        val newPanX = newDrawArea.center.x - containerWidth / 2f
        val newPanY = newDrawArea.center.y - containerHeight / 2f - initialOffsetY * newZoom

        drawAreaRect = newDrawArea

        coroutineScope {
            launch { animateOverlayRectTo(targetOverlay) }
            launch {
                resetWithAnimation(
                    pan = Offset(newPanX, newPanY),
                    zoom = newZoom,
                    rotation = rotation
                )
            }
        }

        resetTracking()
    }

    override suspend fun onGestureStart() = Unit

    override suspend fun onGestureEnd(onBoundsCalculated: () -> Unit) {

        if (touchRegion == TouchRegion.None && !gestureInvoked) {

            // Gesture end might be called after second tap and we don't want to fling
            // or animate back to valid bounds when doubled tapped
            if (!doubleTapped) {

                if (pannable && fling && zoom > 1) {
                    fling {
                        // We get target value on start instead of updating bounds after
                        // gesture has finished
                        drawAreaRect = updateImageDrawRectFromTransformation()
                        onBoundsCalculated()
                    }
                } else {
                    drawAreaRect = updateImageDrawRectFromTransformation()
                    onBoundsCalculated()
                }

                animateTransformationToOverlayBounds(overlayRect, animate = true)
            }
        }
    }

    override suspend fun onDoubleTap(
        offset: Offset,
        zoom: Float,
        onAnimationEnd: () -> Unit
    ) {
        doubleTapped = true

        if (fling) {
            resetTracking()
        }
        val panYComp = initialOffsetY * (zoom - this.zoom)
        val newPan = Offset(pan.x, pan.y - panYComp)
        resetWithAnimation(pan = newPan, zoom = zoom, rotation = rotation)

        // We get target value on start instead of updating bounds after
        // gesture has finished
        drawAreaRect = updateImageDrawRectFromTransformation()


        if (!isOverlayInImageDrawBounds()) {
            // Moves rectangle to bounds inside drawArea Rect while keeping aspect ratio
            // of current overlay rect
            animateOverlayRectTo(
                getOverlayFromAspectRatio(
                    containerSize.width.toFloat(),
                    containerSize.height.toFloat(),
                    drawAreaSize.width.toFloat(),
                    aspectRatio,
                    overlayRatio,
                    initialOffsetY.toFloat()
                )
            )

            animateTransformationToOverlayBounds(overlayRect, false)
        }
        onAnimationEnd()
    }


//    //TODO Change pan when zoom is bigger than 1f and touchRegion is inside overlay rect
//    private suspend fun moveOverlayToBounds(change: PointerInputChange, newRect: Rect) {
//        val bounds = drawAreaRect
//
//        val positionChange = change.positionChangeIgnoreConsumed()
//
//        // When zoom is bigger than 100% and dynamic overlay is not at any edge of
//        // image we can pan in the same direction motion goes towards when touch region
//        // of rectangle is not one of the handles but region inside
//        val isPanRequired = touchRegion == TouchRegion.Inside && zoom > 1f
//
//        // Overlay moving right
//        if (isPanRequired && newRect.right < bounds.right) {
//            println("Moving right newRect $newRect, bounds: $bounds")
//            snapOverlayRectTo(newRect.translate(-positionChange.x, 0f))
//            snapPanXto(pan.x - positionChange.x * zoom)
//            // Overlay moving left
//        } else if (isPanRequired && pan.x < bounds.left && newRect.left <= 0f) {
//            snapOverlayRectTo(newRect.translate(-positionChange.x, 0f))
//            snapPanXto(pan.x - positionChange.x * zoom)
//        } else if (isPanRequired && pan.y < bounds.top && newRect.top <= 0f) {
//            // Overlay moving top
//            snapOverlayRectTo(newRect.translate(0f, -positionChange.y))
//            snapPanYto(pan.y - positionChange.y * zoom)
//        } else if (isPanRequired && -pan.y < bounds.bottom && newRect.bottom >= containerSize.height) {
//            // Overlay moving bottom
//            snapOverlayRectTo(newRect.translate(0f, -positionChange.y))
//            snapPanYto(pan.y - positionChange.y * zoom)
//        } else {
//            snapOverlayRectTo(newRect)
//        }
//        if (touchRegion != TouchRegion.None) {
//            change.consume()
//        }
//    }

    /**
     * When pointer is up calculate valid position and size overlay can be updated to inside
     * a virtual rect between `topLeft = (0,0)` to `bottomRight=(containerWidth, containerHeight)`
     *
     * [overlayRect] might be shrunk or moved up/down/left/right to container bounds when
     * it's out of Composable region
     */
    private fun calculateOverlayRectInBounds(rectBounds: Rect, rectCurrent: Rect): Rect {

        var width = rectCurrent.width
        var height = rectCurrent.height

        if (width > rectBounds.width) {
            width = rectBounds.width
        }

        if (height > rectBounds.height) {
            height = rectBounds.height
        }

        var rect = Rect(offset = rectCurrent.topLeft, size = Size(width, height))

        if (rect.left < rectBounds.left) {
            rect = rect.translate(rectBounds.left - rect.left, 0f)
        }

        if (rect.top < rectBounds.top) {
            rect = rect.translate(0f, rectBounds.top - rect.top)
        }

        if (rect.right > rectBounds.right) {
            rect = rect.translate(rectBounds.right - rect.right, 0f)
        }

        if (rect.bottom > rectBounds.bottom) {
            rect = rect.translate(0f, rectBounds.bottom - rect.bottom)
        }

        return rect
    }

    /**
     * Update overlay rectangle based on touch gesture.
     */
    private fun updateOverlayRect(
        distanceToEdgeFromTouch: Offset,
        touchRegion: TouchRegion,
        minDimension: IntSize,
        rectTemp: Rect,
        overlayRect: Rect,
        change: PointerInputChange,
        aspectRatio: Float,
        fixedAspectRatio: Boolean,
    ): Rect {
        val position = change.position
        // Adjust the touch position using the distance from the edge so that the
        // rectangle doesn’t “jump” when starting the gesture.
        val screenPositionX = (position.x + distanceToEdgeFromTouch.x).coerceIn(drawAreaRect.left, drawAreaRect.right)
        val screenPositionY = (position.y + distanceToEdgeFromTouch.y).coerceIn(drawAreaRect.top, drawAreaRect.bottom)
        val safeAspect = aspectRatio.coerceAtLeast(0.01f)
        val safeMinW = maxOf(minDimension.width.toFloat(), minDimension.height.toFloat() * safeAspect)

        return when (touchRegion) {
            TouchRegion.TopLeft -> {
                if (fixedAspectRatio) {
                    val maxW = minOf(rectTemp.right - drawAreaRect.left, (rectTemp.bottom - drawAreaRect.top) * safeAspect)
                    val width = (rectTemp.right - screenPositionX).coerceIn(safeMinW, maxOf(safeMinW, maxW))
                    val height = width / safeAspect
                    Rect(
                        left = rectTemp.right - width,
                        top = rectTemp.bottom - height,
                        right = rectTemp.right,
                        bottom = rectTemp.bottom
                    )
                } else {
                    val left = screenPositionX.coerceAtMost(rectTemp.right - minDimension.width)
                    val top = screenPositionY.coerceAtMost(rectTemp.bottom - minDimension.height)
                    Rect(left = left, top = top, right = rectTemp.right, bottom = rectTemp.bottom)
                }
            }
            TouchRegion.TopRight -> {
                if (fixedAspectRatio) {
                    val maxW = minOf(drawAreaRect.right - rectTemp.left, (rectTemp.bottom - drawAreaRect.top) * safeAspect)
                    val width = (screenPositionX - rectTemp.left).coerceIn(safeMinW, maxOf(safeMinW, maxW))
                    val height = width / safeAspect
                    Rect(
                        left = rectTemp.left,
                        top = rectTemp.bottom - height,
                        right = rectTemp.left + width,
                        bottom = rectTemp.bottom
                    )
                } else {
                    val right = screenPositionX.coerceAtLeast(rectTemp.left + minDimension.width)
                    val top = screenPositionY.coerceAtMost(rectTemp.bottom - minDimension.height)
                    Rect(left = rectTemp.left, top = top, right = right, bottom = rectTemp.bottom)
                }
            }
            TouchRegion.BottomLeft -> {
                if (fixedAspectRatio) {
                    val maxW = minOf(rectTemp.right - drawAreaRect.left, (drawAreaRect.bottom - rectTemp.top) * safeAspect)
                    val width = (rectTemp.right - screenPositionX).coerceIn(safeMinW, maxOf(safeMinW, maxW))
                    val height = width / safeAspect
                    Rect(
                        left = rectTemp.right - width,
                        top = rectTemp.top,
                        right = rectTemp.right,
                        bottom = rectTemp.top + height
                    )
                } else {
                    val left = screenPositionX.coerceAtMost(rectTemp.right - minDimension.width)
                    val bottom = screenPositionY.coerceAtLeast(rectTemp.top + minDimension.height)
                    Rect(left = left, top = rectTemp.top, right = rectTemp.right, bottom = bottom)
                }
            }
            TouchRegion.BottomRight -> {
                if (fixedAspectRatio) {
                    val maxW = minOf(drawAreaRect.right - rectTemp.left, (drawAreaRect.bottom - rectTemp.top) * safeAspect)
                    val width = (screenPositionX - rectTemp.left).coerceIn(safeMinW, maxOf(safeMinW, maxW))
                    val height = width / safeAspect
                    Rect(
                        left = rectTemp.left,
                        top = rectTemp.top,
                        right = rectTemp.left + width,
                        bottom = rectTemp.top + height
                    )
                } else {
                    val right = screenPositionX.coerceAtLeast(rectTemp.left + minDimension.width)
                    val bottom = screenPositionY.coerceAtLeast(rectTemp.top + minDimension.height)
                    Rect(left = rectTemp.left, top = rectTemp.top, right = right, bottom = bottom)
                }
            }

            TouchRegion.TopEdge -> {
                if (fixedAspectRatio) {
                    val centerX = rectTemp.center.x
                    val safeMinH = safeMinW / safeAspect
                    val maxHalfW = minOf(centerX - drawAreaRect.left, drawAreaRect.right - centerX).coerceAtLeast(0f)
                    val maxH = minOf(rectTemp.bottom - drawAreaRect.top, (2f * maxHalfW) / safeAspect)
                    val newHeight = (rectTemp.bottom - screenPositionY).coerceIn(safeMinH, maxOf(safeMinH, maxH))
                    val newWidth = newHeight * safeAspect
                    Rect(centerX - newWidth / 2f, rectTemp.bottom - newHeight, centerX + newWidth / 2f, rectTemp.bottom)
                } else {
                    val top = screenPositionY.coerceAtMost(rectTemp.bottom - minDimension.height)
                    Rect(rectTemp.left, top, rectTemp.right, rectTemp.bottom)
                }
            }
            TouchRegion.BottomEdge -> {
                if (fixedAspectRatio) {
                    val centerX = rectTemp.center.x
                    val safeMinH = safeMinW / safeAspect
                    val maxHalfW = minOf(centerX - drawAreaRect.left, drawAreaRect.right - centerX).coerceAtLeast(0f)
                    val maxH = minOf(drawAreaRect.bottom - rectTemp.top, (2f * maxHalfW) / safeAspect)
                    val newHeight = (screenPositionY - rectTemp.top).coerceIn(safeMinH, maxOf(safeMinH, maxH))
                    val newWidth = newHeight * safeAspect
                    Rect(centerX - newWidth / 2f, rectTemp.top, centerX + newWidth / 2f, rectTemp.top + newHeight)
                } else {
                    val bottom = screenPositionY.coerceAtLeast(rectTemp.top + minDimension.height)
                    Rect(rectTemp.left, rectTemp.top, rectTemp.right, bottom)
                }
            }
            TouchRegion.LeftEdge -> {
                if (fixedAspectRatio) {
                    val centerY = rectTemp.center.y
                    val maxHalfH = minOf(centerY - drawAreaRect.top, drawAreaRect.bottom - centerY).coerceAtLeast(0f)
                    val maxW = minOf(rectTemp.right - drawAreaRect.left, 2f * maxHalfH * safeAspect)
                    val newWidth = (rectTemp.right - screenPositionX).coerceIn(safeMinW, maxOf(safeMinW, maxW))
                    val newHeight = newWidth / safeAspect
                    Rect(rectTemp.right - newWidth, centerY - newHeight / 2f, rectTemp.right, centerY + newHeight / 2f)
                } else {
                    val left = screenPositionX.coerceAtMost(rectTemp.right - minDimension.width)
                    Rect(left, rectTemp.top, rectTemp.right, rectTemp.bottom)
                }
            }
            TouchRegion.RightEdge -> {
                if (fixedAspectRatio) {
                    val centerY = rectTemp.center.y
                    val maxHalfH = minOf(centerY - drawAreaRect.top, drawAreaRect.bottom - centerY).coerceAtLeast(0f)
                    val maxW = minOf(drawAreaRect.right - rectTemp.left, 2f * maxHalfH * safeAspect)
                    val newWidth = (screenPositionX - rectTemp.left).coerceIn(safeMinW, maxOf(safeMinW, maxW))
                    val newHeight = newWidth / safeAspect
                    Rect(rectTemp.left, centerY - newHeight / 2f, rectTemp.left + newWidth, centerY + newHeight / 2f)
                } else {
                    val right = screenPositionX.coerceAtLeast(rectTemp.left + minDimension.width)
                    Rect(rectTemp.left, rectTemp.top, right, rectTemp.bottom)
                }
            }

            // --- Dragging the entire rectangle ---
            TouchRegion.Inside -> {
                val drag = change.positionChangeIgnoreConsumed()
                // Translate the whole rectangle by the drag amount.
                val translatedRect = overlayRect.translate(drag.x, drag.y)
                
                // Restrict translatedRect within drawAreaRect bounds
                val dx = if (translatedRect.left < drawAreaRect.left) drawAreaRect.left - translatedRect.left
                         else if (translatedRect.right > drawAreaRect.right) drawAreaRect.right - translatedRect.right
                         else 0f
                val dy = if (translatedRect.top < drawAreaRect.top) drawAreaRect.top - translatedRect.top
                         else if (translatedRect.bottom > drawAreaRect.bottom) drawAreaRect.bottom - translatedRect.bottom
                         else 0f
                         
                translatedRect.translate(dx, dy)
            }

            // --- Default: no change ---
            else -> overlayRect
        }
    }


    /**
     * get [TouchRegion] based on touch position on screen relative to [overlayRect].
     */
    private fun getTouchRegion(
        position: Offset,
        rect: Rect,
        threshold: Float
    ): TouchRegion {
        // For small overlays the fixed handle threshold can cover the whole rectangle,
        // leaving no inner region to grab for moving. Shrink the effective threshold so
        // there is always a central "Inside" band (at least ~1/3 of each dimension).
        val effectiveThreshold = minOf(
            threshold,
            rect.width / 3f,
            rect.height / 3f
        ).coerceAtLeast(0f)
        return getTouchRegionInternal(position, rect, effectiveThreshold)
    }

    private fun getTouchRegionInternal(
        position: Offset,
        rect: Rect,
        threshold: Float
    ): TouchRegion {
        // Check for corners first
        if (abs(position.x - rect.left) <= threshold && abs(position.y - rect.top) <= threshold) {
            return TouchRegion.TopLeft
        }
        if (abs(position.x - rect.right) <= threshold && abs(position.y - rect.top) <= threshold) {
            return TouchRegion.TopRight
        }
        if (abs(position.x - rect.right) <= threshold && abs(position.y - rect.bottom) <= threshold) {
            return TouchRegion.BottomRight
        }
        if (abs(position.x - rect.left) <= threshold && abs(position.y - rect.bottom) <= threshold) {
            return TouchRegion.BottomLeft
        }

        // Then check for the edges. Note that we exclude the corners by checking that the
        // touch is not too near the endpoints (using an offset of 'threshold').
        if (abs(position.x - rect.left) <= threshold &&
            position.y in (rect.top + threshold)..(rect.bottom - threshold)
        ) {
            return TouchRegion.LeftEdge
        }
        if (abs(position.x - rect.right) <= threshold &&
            position.y in (rect.top + threshold)..(rect.bottom - threshold)
        ) {
            return TouchRegion.RightEdge
        }
        if (abs(position.y - rect.top) <= threshold &&
            position.x in (rect.left + threshold)..(rect.right - threshold)
        ) {
            return TouchRegion.TopEdge
        }
        if (abs(position.y - rect.bottom) <= threshold &&
            position.x in (rect.left + threshold)..(rect.right - threshold)
        ) {
            return TouchRegion.BottomEdge
        }

        // Finally, if the touch is within the rectangle, return inside.
        if (rect.contains(position)) {
            return TouchRegion.None // Changed from Inside to None to pan image instead of moving frame
        }

        return TouchRegion.None
    }

    /**
     * Returns how far user touched to corner or center of sides of the screen. [TouchRegion]
     * where user exactly has touched is already passed to this function. For instance user
     * touched top left then this function returns distance to top left from user's position so
     * we can add an offset to not jump edge to position user touched.
     */
    private fun getDistanceToEdgeFromTouch(
        touchRegion: TouchRegion,
        rect: Rect,
        touchPosition: Offset
    ) = when (touchRegion) {
        TouchRegion.TopLeft -> {
            rect.topLeft - touchPosition
        }

        TouchRegion.TopRight -> {
            rect.topRight - touchPosition
        }

        TouchRegion.BottomLeft -> {
            rect.bottomLeft - touchPosition
        }

        TouchRegion.BottomRight -> {
            rect.bottomRight - touchPosition
        }

        TouchRegion.LeftEdge -> {
            Offset(rect.left - touchPosition.x, 0f)
        }

        TouchRegion.RightEdge -> {
            Offset(rect.right - touchPosition.x, 0f)
        }

        TouchRegion.TopEdge -> {
            Offset(0f, rect.top - touchPosition.y)
        }

        TouchRegion.BottomEdge -> {
            Offset(0f, rect.bottom - touchPosition.y)
        }

        else -> {
            Offset.Zero
        }
    }
}
