package com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter

import android.graphics.Bitmap
import androidx.annotation.FloatRange
import androidx.compose.ui.graphics.ColorMatrix
import com.prantiux.pixelgallery.domain.model.editor.VariableFilter
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.applyLuminanceCurve

data class Shadows(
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
            val shadowMask = (1f - t) * (1f - t)
            (t + value * 0.42f * shadowMask * (0.25f + 0.75f * t.coerceAtLeast(0.05f))).coerceIn(0f, 1f)
        }
        return applyLuminanceCurve(bitmap, lut)
    }

    override fun revert(bitmap: Bitmap): Bitmap = Shadows(-value).apply(bitmap)

    override fun colorMatrix(): ColorMatrix? = null
}
