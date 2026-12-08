package com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter

import android.graphics.Bitmap
import androidx.annotation.FloatRange
import androidx.compose.ui.graphics.ColorMatrix
import com.prantiux.pixelgallery.domain.model.editor.VariableFilter
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.applyLuminanceCurve

data class BlackPoint(
    @param:FloatRange(from = -1.0, to = 1.0)
    override val value: Float = 0f
) : VariableFilter {
    override val maxValue = 1f
    override val minValue = -1f
    override val defaultValue = 0f

    override fun apply(bitmap: Bitmap): Bitmap {
        if (value == 0f) return bitmap
        val lut = FloatArray(256) { i ->
            val t = i / 255f
            if (value >= 0f) {
                val floor = value * 0.16f
                ((t - floor) / (1f - floor)).coerceIn(0f, 1f)
            } else {
                val lift = -value * 0.18f * (1f - t) * (1f - t)
                (t + lift).coerceIn(0f, 1f)
            }
        }
        return applyLuminanceCurve(bitmap, lut)
    }

    override fun revert(bitmap: Bitmap): Bitmap = BlackPoint(-value).apply(bitmap)

    override fun colorMatrix(): ColorMatrix? = null
}
