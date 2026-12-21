package com.prantiux.pixelgallery.ui.screens.edit.video

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.model.EditResultEvent
import com.prantiux.pixelgallery.model.MediaEventBus
import com.prantiux.pixelgallery.ui.theme.AppColorPalette
import com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme

class VideoEditActivity : ComponentActivity() {

    private val viewModel: VideoEditViewModel by viewModels()
    private var sourceUri: Uri? = null

    private var pendingReplaceError: ((String) -> Unit)? = null
    private var pendingReplaceSuccess: ((Uri, Long) -> Unit)? = null

    private val writeConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val onSuccess = pendingReplaceSuccess
        val onError = pendingReplaceError
        pendingReplaceSuccess = null
        pendingReplaceError = null
        viewModel.retryReplaceAfterConsent(
            context = this,
            resultCode = result.resultCode,
            onSuccess = { uri, id -> onSuccess?.invoke(uri, id) },
            onError = { msg -> onError?.invoke(msg) }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val uri = intent?.data
        if (uri == null) {
            Toast.makeText(this, "Unable to open video", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        sourceUri = uri
        val settingsDataStore = SettingsDataStore(applicationContext)

        setContent {
            val dynamicColor by settingsDataStore.dynamicColorFlow.collectAsState(initial = true)
            val colorPaletteRaw by settingsDataStore.colorPaletteFlow.collectAsState(initial = AppColorPalette.PIXEL_COBALT.name)
            val amoledMode by settingsDataStore.amoledModeFlow.collectAsState(initial = false)
            val colorPalette = AppColorPalette.entries.firstOrNull {
                it.id == colorPaletteRaw || it.name == colorPaletteRaw
            } ?: AppColorPalette.PIXEL_COBALT

            LaunchedEffect(uri) {
                viewModel.loadSource(applicationContext, uri)
            }

            PixelGalleryTheme(
                darkTheme = true,
                dynamicColor = dynamicColor,
                colorPalette = colorPalette,
                amoledMode = amoledMode
            ) {
                VideoEditorScreen(
                    sourceUri = uri,
                    viewModel = viewModel,
                    onClose = { finishWithTransition() },
                    onSaveCopy = {
                        viewModel.exportCopy(
                            context = applicationContext,
                            onSuccess = { savedUri, savedId ->
                                completeAndFinish("save_copy", savedUri, savedId)
                            },
                            onError = { error ->
                                runOnUiThread {
                                    Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                                }
                            }
                        )
                    },
                    onReplaceOriginal = {
                        val onSuccess: (Uri, Long) -> Unit = { savedUri, savedId ->
                            completeAndFinish("replace", savedUri, savedId)
                        }
                        val onError: (String) -> Unit = { error ->
                            runOnUiThread {
                                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                            }
                        }
                        pendingReplaceSuccess = onSuccess
                        pendingReplaceError = onError
                        viewModel.exportReplace(
                            context = applicationContext,
                            onRequestWriteConsent = { req: IntentSenderRequest ->
                                writeConsentLauncher.launch(req)
                            },
                            onSuccess = { savedUri, savedId ->
                                pendingReplaceSuccess = null
                                pendingReplaceError = null
                                onSuccess(savedUri, savedId)
                            },
                            onError = { error ->
                                pendingReplaceSuccess = null
                                pendingReplaceError = null
                                onError(error)
                            }
                        )
                    },
                    onOpenExternalEditor = {
                        launchExternalVideoEditor(uri)
                    }
                )
            }
        }
    }

    private fun completeAndFinish(action: String, savedUri: Uri, savedId: Long) {
        // MediaEventBus is already emitted by VideoEditViewModel.notifyMediaSaved()
        val resultIntent = Intent().apply {
            putExtra("edit_action", action)
            putExtra("saved_uri", savedUri)
            putExtra("saved_id", savedId)
            putExtra("is_video", true)
        }
        setResult(RESULT_OK, resultIntent)
        finishWithTransition()
    }

    private fun launchExternalVideoEditor(uri: Uri) {
        val editIntent = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(editIntent, "Edit video with"))
        }.onFailure {
            Toast.makeText(this, "No external video editor found", Toast.LENGTH_SHORT).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun finishWithTransition() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.gallery_enter, R.anim.editor_exit)
        } else {
            overridePendingTransition(R.anim.gallery_enter, R.anim.editor_exit)
        }
    }
}
