package com.prantiux.pixelgallery.share

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast

/**
 * Handles background-safe custom Sharesheet actions such as copying shared media URIs
 * directly to the system clipboard without disrupting the active window.
 */
class ShareActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COPY_MEDIA) return
        val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(EXTRA_URIS, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(EXTRA_URIS)
        }.orEmpty()
        if (uris.isEmpty()) return

        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clip = ClipData.newUri(context.contentResolver, "Media", uris.first()).apply {
                uris.drop(1).forEach { uri ->
                    addItem(ClipData.Item(uri))
                }
            }
            clipboard.setPrimaryClip(clip)
        } catch (_: Exception) {
            return
        }

        // Android 13+ automatically shows its native system clipboard confirmation overlay.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val label = if (uris.size == 1) "Copied to clipboard" else "Copied ${uris.size} items to clipboard"
            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val ACTION_COPY_MEDIA = "com.prantiux.pixelgallery.share.ACTION_COPY_MEDIA"
        const val EXTRA_URIS = "extra_uris"
    }
}
