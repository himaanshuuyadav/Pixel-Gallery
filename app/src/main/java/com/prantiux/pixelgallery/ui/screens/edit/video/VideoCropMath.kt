package com.prantiux.pixelgallery.ui.screens.edit.video

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Shared geometric source of truth for crop, 90° rotation, straighten, and flip.
 * Used identically by Compose live preview and Media3 Transformer export so what the user
 * frames in the editor matches the exported MP4 pixel-for-pixel.
 */
object VideoCropMath {

    /** Dimensions of the source video after 90°/270° rotation. */
    fun displaySize(srcWidth: Int, srcHeight: Int, rotationDegrees: Int): Pair<Int, Int> {
        val safeW = srcWidth.coerceAtLeast(1)
        val safeH = srcHeight.coerceAtLeast(1)
        val swap = (rotationDegrees % 180) != 0
        return if (swap) Pair(safeH, safeW) else Pair(safeW, safeH)
    }

    /** Aspect ratio of the full uncropped video after 90°/270° rotation. */
    fun fullDisplayAspect(srcWidth: Int, srcHeight: Int, rotationDegrees: Int): Float {
        val (w, h) = displaySize(srcWidth, srcHeight, rotationDegrees)
        return (w.toFloat() / h.toFloat()).coerceIn(0.2f, 5f)
    }

    /** Aspect ratio of the cropped output rectangle. */
    fun croppedDisplayAspect(srcWidth: Int, srcHeight: Int, crop: VideoCropSpec): Float {
        val base = fullDisplayAspect(srcWidth, srcHeight, crop.rotationDegrees)
        val cw = (crop.right - crop.left).coerceIn(0.05f, 1f)
        val ch = (crop.bottom - crop.top).coerceIn(0.05f, 1f)
        return (base * (cw / ch)).coerceIn(0.2f, 5f)
    }

    /**
     * Exact trigonometric zoom factor that hides black triangular corners when straightening
     * a rectangular frame of dimensions [width] x [height] by [straightenDegrees].
     */
    fun straightenAutoZoom(width: Int, height: Int, straightenDegrees: Float): Float {
        val absDeg = abs(straightenDegrees)
        if (absDeg <= 0.05f) return 1f
        val rad = Math.toRadians(absDeg.toDouble())
        val aspect = (width.coerceAtLeast(1).toFloat() / height.coerceAtLeast(1).toFloat()).coerceIn(0.2f, 5f)
        val maxRatio = max(aspect, 1f / aspect)
        return (cos(rad) + sin(rad) * maxRatio).toFloat().coerceIn(1f, 2.5f)
    }
}
