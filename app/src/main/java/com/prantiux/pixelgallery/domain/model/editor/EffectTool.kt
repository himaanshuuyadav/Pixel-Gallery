package com.prantiux.pixelgallery.domain.model.editor

import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.prantiux.pixelgallery.ui.icons.FontIcons
import androidx.compose.ui.res.stringResource

import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class EffectTool {
    Pop,
    Sharpen,
    Denoise,
    Posterize,
    Edges,
    Borders;

    @get:Composable
    val translatedName: String
        get() = when (this) {
            Pop -> this.name
            Sharpen -> this.name
            Denoise -> this.name
            Posterize -> this.name
            Edges -> this.name
            Borders -> this.name
        }

    val icon: String
        get() = when (this) {
            Pop -> FontIcons.Contrast
            Sharpen -> FontIcons.Details
            Denoise -> FontIcons.Brightness4
            Posterize -> FontIcons.Texture
            Edges -> FontIcons.GridOn
            Borders -> FontIcons.CropDin
        }
}
