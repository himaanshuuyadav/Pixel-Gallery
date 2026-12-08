package com.prantiux.pixelgallery.domain.model.editor

import android.graphics.Bitmap.CompressFormat
import android.os.Build
import androidx.annotation.Keep

@Keep
sealed interface SaveFormat {
    
    val format: CompressFormat
    val mimeType: String
    val extension: String
    
    data object PNG : SaveFormat {
        override val format = CompressFormat.PNG
        override val mimeType = "image/png"
        override val extension = "png"
    }
    
    data object JPEG : SaveFormat {
        override val format = CompressFormat.JPEG
        override val mimeType = "image/jpeg"
        override val extension = "jpg"
    }
    
    data object WEBP_LOSSLESS : SaveFormat {
        @Suppress("DEPRECATION")
        override val format: CompressFormat
            get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                CompressFormat.WEBP_LOSSLESS
            } else {
                CompressFormat.WEBP
            }
        override val mimeType = "image/webp"
        override val extension = "webp"
    }
    
    data object WEBP_LOSSY : SaveFormat {
        @Suppress("DEPRECATION")
        override val format: CompressFormat
            get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                CompressFormat.WEBP_LOSSY
            } else {
                CompressFormat.WEBP
            }
        override val mimeType = "image/webp"
        override val extension = "webp"
    }
    
}
