package com.prantiux.pixelgallery.model

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow

data class EditResultEvent(
    val action: String, // "save_copy" or "replace"
    val uri: Uri,
    val id: Long,
    val originalId: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)

object MediaEventBus {
    val lastSavedUri = MutableStateFlow<Uri?>(null)
    val editCompletion = MutableStateFlow<EditResultEvent?>(null)
}
