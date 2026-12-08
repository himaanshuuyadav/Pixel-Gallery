package com.smarttoolfactory.cropper.draw

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.roundToInt

/**
 * Draw image to be cropped
 */
@Composable
internal fun ImageDrawCanvas(
    modifier: Modifier,
    imageBitmap: ImageBitmap,
    imageWidth: Int,
    imageHeight: Int,
    offsetY: Int = 0,
    flipHorizontal: Boolean = false,
    colorFilter: ColorFilter? = null
) {
    Canvas(modifier = modifier) {

        val canvasWidth = size.width.roundToInt()
        val canvasHeight = size.height.roundToInt()

        val dstX = (canvasWidth - imageWidth) / 2
        val dstY = (canvasHeight - imageHeight) / 2 + offsetY
        val drawImg: () -> Unit = {
            drawImage(
                image = imageBitmap,
                srcSize = IntSize(imageBitmap.width, imageBitmap.height),
                dstSize = IntSize(imageWidth, imageHeight),
                dstOffset = IntOffset(x = dstX, y = dstY),
                colorFilter = colorFilter
            )
        }
        if (flipHorizontal) {
            scale(scaleX = -1f, scaleY = 1f, pivot = center) {
                drawImg()
            }
        } else {
            drawImg()
        }
    }
}
