package com.prantiux.pixelgallery.share

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme
import com.prantiux.pixelgallery.ui.utils.ShareMediaEntry
import com.prantiux.pixelgallery.ui.utils.ShareUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight translucent Activity invoked by Sharesheet `ChooserAction` pills
 * (`Hide location` and `Smaller size`) so transformed `FileProvider` copies can be
 * prepared off the main thread and immediately re-opened inside the native Sharesheet
 * without hitting Android 14+ background activity launch restrictions.
 */
class ShareTransformActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val action = intent.action
        val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(EXTRA_URIS, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(EXTRA_URIS)
        }.orEmpty()

        if (uris.isEmpty() || (action != ACTION_HIDE_LOCATION && action != ACTION_RESIZE_IMAGES)) {
            finish()
            return
        }

        val mimes = intent.getStringArrayListExtra(EXTRA_MIME_TYPES_LIST).orEmpty()
        val names = intent.getStringArrayListExtra(EXTRA_NAMES_LIST).orEmpty()
        val alreadyResized = intent.getBooleanExtra(EXTRA_ALREADY_RESIZED, false)
        val alreadyStripped = intent.getBooleanExtra(EXTRA_ALREADY_STRIPPED, false)

        val entries = uris.mapIndexed { index, uri ->
            ShareMediaEntry(
                uri = uri,
                mimeType = mimes.getOrNull(index).orEmpty(),
                displayName = names.getOrNull(index).orEmpty()
            )
        }

        val statusLabel = when (action) {
            ACTION_HIDE_LOCATION -> "Hiding location..."
            else -> "Preparing smaller images..."
        }

        val settingsDataStore = SettingsDataStore(this)
        setContent {
            val appTheme by settingsDataStore.appThemeFlow.collectAsState(initial = "System Default")
            val dynamicColor by settingsDataStore.dynamicColorFlow.collectAsState(initial = true)
            val amoledMode by settingsDataStore.amoledModeFlow.collectAsState(initial = false)
            val isSystemDark = isSystemInDarkTheme()
            val darkTheme = when (appTheme) {
                "Light" -> false
                "Dark" -> true
                else -> isSystemDark
            }
            var showIndicator by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(120)
                showIndicator = true
            }

            PixelGalleryTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                amoledMode = amoledMode
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (showIndicator) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        lifecycleScope.launch {
            val prepared = when (action) {
                ACTION_HIDE_LOCATION -> ShareUtils.stripLocationMetadata(this@ShareTransformActivity, entries)
                else -> ShareUtils.resizeImagesForSharing(
                    context = this@ShareTransformActivity,
                    entries = entries,
                    stripLocationIfNotResized = alreadyStripped
                )
            }
            val relaunched = ShareUtils.shareMediaItems(
                context = this@ShareTransformActivity,
                selectedItems = prepared,
                isLocationHidden = alreadyStripped || action == ACTION_HIDE_LOCATION || action == ACTION_RESIZE_IMAGES,
                isResized = alreadyResized || action == ACTION_RESIZE_IMAGES
            )
            if (!relaunched) {
                Toast.makeText(this@ShareTransformActivity, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }

    companion object {
        const val ACTION_HIDE_LOCATION = "com.prantiux.pixelgallery.share.ACTION_HIDE_LOCATION"
        const val ACTION_RESIZE_IMAGES = "com.prantiux.pixelgallery.share.ACTION_RESIZE_IMAGES"
        const val EXTRA_URIS = "extra_uris"
        const val EXTRA_MIME_TYPES_LIST = "extra_mime_types_list"
        const val EXTRA_NAMES_LIST = "extra_names_list"
        const val EXTRA_ALREADY_RESIZED = "extra_already_resized"
        const val EXTRA_ALREADY_STRIPPED = "extra_already_stripped"
    }
}
