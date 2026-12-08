package com.prantiux.pixelgallery.ui.screens.edit.editor.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale

fun createMatchingBitmap(src: Bitmap, width: Int = src.width, height: Int = src.height): Bitmap {
    val config = src.config
    val safeConfig = if (config == null || config == Bitmap.Config.HARDWARE) {
        Bitmap.Config.ARGB_8888
    } else {
        config
    }
    val cs = src.colorSpace ?: android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB)
    return Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), safeConfig, true, cs)
}

fun applyColorMatrix(src: Bitmap, matrix: FloatArray): Bitmap {
    val result = createMatchingBitmap(src)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix))
    }
    canvas.drawBitmap(src, 0f, 0f, paint)
    return result
}

fun applyLuminanceCurve(src: Bitmap, newLumLut: FloatArray): Bitmap {
    val width = src.width
    val height = src.height
    if (width <= 0 || height <= 0) return src
    val pixels = IntArray(width * height)
    src.getPixels(pixels, 0, width, 0, 0, width, height)
    val zeroLift = (newLumLut[0] * 255f).toInt()
    for (i in pixels.indices) {
        val c = pixels[i]
        val a = c ushr 24 and 0xFF
        val r = c ushr 16 and 0xFF
        val g = c ushr 8 and 0xFF
        val b = c and 0xFF
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        if (lum < 0.5f) {
            val lift = zeroLift.coerceIn(-255, 255)
            val nr = (r + lift).coerceIn(0, 255)
            val ng = (g + lift).coerceIn(0, 255)
            val nb = (b + lift).coerceIn(0, 255)
            pixels[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        } else {
            val idx = lum.toInt().coerceIn(1, 255)
            val scale = (newLumLut[idx] * 255f) / lum
            val nr = (r * scale).toInt().coerceIn(0, 255)
            val ng = (g * scale).toInt().coerceIn(0, 255)
            val nb = (b * scale).toInt().coerceIn(0, 255)
            pixels[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
    }
    val result = createMatchingBitmap(src)
    result.setPixels(pixels, 0, width, 0, 0, width, height)
    return result
}

fun resizeBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0 || maxWidth <= 0 || maxHeight <= 0) return bitmap

    val scale = minOf(maxWidth.toFloat() / width, maxHeight.toFloat() / height)
    if (scale >= 1f) return bitmap

    val newWidth = (width * scale).toInt().coerceAtLeast(1)
    val newHeight = (height * scale).toInt().coerceAtLeast(1)
    return bitmap.scale(newWidth, newHeight)
}

fun overlayBitmaps(currentImage: Bitmap, markupBitmap: Bitmap): Bitmap {
    val resultBitmap = createMatchingBitmap(currentImage)
    val canvas = Canvas(resultBitmap)
    canvas.drawBitmap(currentImage, 0f, 0f, null)
    val srcOverlay = if (markupBitmap.config == Bitmap.Config.HARDWARE) {
        markupBitmap.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        markupBitmap
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val dstRect = android.graphics.Rect(0, 0, currentImage.width, currentImage.height)
    canvas.drawBitmap(srcOverlay, null, dstRect, paint)
    return resultBitmap
}

fun Bitmap.flipHorizontally(): Bitmap {
    val matrix = Matrix().apply { postScale(-1f, 1f, width / 2f, height / 2f) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

fun Bitmap.flipVertically(): Bitmap {
    val matrix = Matrix().apply { postScale(1f, -1f, width / 2f, height / 2f) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

fun Bitmap.rotate(degrees: Float): Bitmap {
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}
