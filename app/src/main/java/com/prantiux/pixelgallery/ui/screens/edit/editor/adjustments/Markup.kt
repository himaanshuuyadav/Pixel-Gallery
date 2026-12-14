package com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Path
import com.prantiux.pixelgallery.domain.model.editor.Adjustment
import com.prantiux.pixelgallery.domain.model.editor.PathProperties
import com.prantiux.pixelgallery.domain.model.editor.TextAnnotation
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.overlayBitmaps

data class Markup(
    val overlayBitmap: Bitmap,
    val sessionPaths: List<Pair<Path, PathProperties>> = emptyList(),
    val sessionPathsUndone: List<Pair<Path, PathProperties>> = emptyList(),
    val sessionTextAnnotations: List<TextAnnotation> = emptyList()
) : Adjustment {

    override fun apply(bitmap: Bitmap): Bitmap {
        return overlayBitmaps(bitmap, overlayBitmap)
    }

}
