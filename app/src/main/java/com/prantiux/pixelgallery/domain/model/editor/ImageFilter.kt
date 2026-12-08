package com.prantiux.pixelgallery.domain.model.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.annotation.Keep
import androidx.compose.ui.graphics.ColorMatrix
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.applyColorMatrix
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.createMatchingBitmap

@Keep
interface ImageFilter : Adjustment {

    fun colorMatrix(): ColorMatrix?
}

/**
 * Wraps an [ImageFilter] together with a user-selected [intensity] in 0f..1f so both
 * preview rendering and full-resolution export preserve partial filter strength.
 */
data class AppliedImageFilter(
    val filter: ImageFilter,
    val intensity: Float = 1f
) : ImageFilter {
    override val name: String get() = filter.name

    override fun colorMatrix(): ColorMatrix? {
        val target = filter.colorMatrix() ?: return null
        val t = intensity.coerceIn(0f, 1f)
        if (t >= 0.999f) return target
        val values = FloatArray(20)
        val identity = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        for (i in 0 until 20) {
            values[i] = identity[i] + t * (target.values[i] - identity[i])
        }
        return ColorMatrix(values)
    }

    override fun apply(bitmap: Bitmap): Bitmap {
        val t = intensity.coerceIn(0f, 1f)
        if (t <= 0f) return bitmap
        val matrix = colorMatrix()
        if (matrix != null) {
            return applyColorMatrix(bitmap, matrix.values)
        }
        val filtered = filter.apply(bitmap)
        if (t >= 0.999f) return filtered
        val result = createMatchingBitmap(bitmap)
        val canvas = Canvas(result)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        val blendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (t * 255f).toInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(filtered, 0f, 0f, blendPaint)
        return result
    }
}
