package com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter

import androidx.annotation.Keep
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.domain.model.editor.VariableFilter
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class VariableFilterTypes {
    // Legacy
    Brightness, Contrast, Saturation, Rotate,
    // Lighting
    Tone, BlackPoint, WhitePoint, Highlights, Shadows, Vignette,
    // Colour
    Warmth, Tint, SkinTone, BlueTone, Hue, BlackWhite,
    // Effects
    Posterize, Edges, Borders,
    // Actions
    Pop, Sharpen, Denoise;

    fun createFilter(value: Float): VariableFilter =
        when (this) {
            Brightness -> Brightness(value)
            Contrast -> Contrast(value)
            Saturation -> Saturation(value)
            Rotate -> Rotate(value)
            Tone -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Tone(value)
            BlackPoint -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.BlackPoint(value)
            WhitePoint -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.WhitePoint(value)
            Highlights -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Highlights(value)
            Shadows -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Shadows(value)
            Vignette -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Vignette(value)
            Warmth -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Warmth(value)
            Tint -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Tint(value)
            SkinTone -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.SkinTone(value)
            BlueTone -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.BlueTone(value)
            Hue -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Hue(value)
            BlackWhite -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.BlackWhite(value)
            Posterize -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Posterize(value)
            Edges -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Edges(value)
            Borders -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Borders(value)
            Pop -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Pop(value)
            Sharpen -> Sharpness(value)
            Denoise -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Denoise(value)
        }

    fun createDefaultFilter(): VariableFilter =
        when (this) {
            Brightness -> Brightness()
            Contrast -> Contrast()
            Saturation -> Saturation()
            Rotate -> Rotate()
            Tone -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Tone()
            BlackPoint -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.BlackPoint()
            WhitePoint -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.WhitePoint()
            Highlights -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Highlights()
            Shadows -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Shadows()
            Vignette -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Vignette()
            Warmth -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Warmth()
            Tint -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Tint()
            SkinTone -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.SkinTone()
            BlueTone -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.BlueTone()
            Hue -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Hue()
            BlackWhite -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.BlackWhite()
            Posterize -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Posterize()
            Edges -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Edges()
            Borders -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Borders()
            Pop -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Pop()
            Sharpen -> Sharpness()
            Denoise -> com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.Denoise()
        }

    val icon: String get() =
        when (this) {
            Brightness -> FontIcons.Brightness5
            Contrast -> FontIcons.Contrast
            Saturation -> FontIcons.WaterDrop
            Rotate -> FontIcons.Rotate90DegreesCcw
            Tone -> FontIcons.Tonality
            BlackPoint -> FontIcons.RadioButtonUnchecked
            WhitePoint -> FontIcons.Circle
            Highlights -> FontIcons.Layers
            Shadows -> FontIcons.FilterDrama
            Vignette -> FontIcons.Vignette
            Warmth -> FontIcons.Thermostat
            Tint -> FontIcons.Palette
            SkinTone -> FontIcons.InvertColors
            BlueTone -> FontIcons.Waves
            Hue -> FontIcons.Gradient
            BlackWhite -> FontIcons.FilterBAndW
            Posterize -> FontIcons.Texture
            Edges -> FontIcons.GridOn
            Borders -> FontIcons.CropDin
            Pop -> FontIcons.Contrast
            Sharpen -> FontIcons.Details
            Denoise -> FontIcons.Brightness4
        }
}
