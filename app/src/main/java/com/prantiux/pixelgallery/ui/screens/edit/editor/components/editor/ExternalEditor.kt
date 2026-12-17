package com.prantiux.pixelgallery.ui.screens.edit.editor.components.editor

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.SupportiveLazyLayout
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.safeSystemGesturesPadding
import com.prantiux.pixelgallery.ui.screens.edit.editor.utils.getEditImageCapableApps
import com.prantiux.pixelgallery.ui.screens.edit.editor.utils.getEditVideoCapableApps
import com.prantiux.pixelgallery.ui.screens.edit.editor.utils.launchEditImageIntent
import com.prantiux.pixelgallery.ui.screens.edit.editor.utils.launchEditVideoIntent

@Composable
fun ExternalEditor(
    currentUri: Uri?,
    isVideo: Boolean = false,
    isSupportingPanel: Boolean,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val editApps by produceState<List<android.content.pm.ResolveInfo>>(
        initialValue = emptyList(),
        key1 = context,
        key2 = isVideo
    ) {
        value = withContext(Dispatchers.IO) {
            if (isVideo) context.getEditVideoCapableApps() else context.getEditImageCapableApps()
        }
    }
    val padding = remember(isSupportingPanel) {
        if (isSupportingPanel) PaddingValues(0.dp) else PaddingValues(horizontal = 16.dp)
    }

    AnimatedVisibility(
        visible = currentUri != null,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f)
    ) {
        SupportiveLazyLayout(
            modifier = Modifier
                .animateContentSize()
                .fillMaxWidth()
                .then(
                    if (isSupportingPanel) Modifier
                        .safeSystemGesturesPadding(onlyRight = true)
                        .clipToBounds()
                        .clip(RoundedCornerShape(16.dp))
                    else Modifier
                ),
            contentPadding = padding,
            isSupportingPanel = isSupportingPanel
        ) {
            items(items = editApps) { app ->
                val appMeta by produceState<Pair<ImageBitmap, String>?>(
                    initialValue = null,
                    key1 = app.activityInfo.packageName,
                    key2 = app.activityInfo.name
                ) {
                    value = withContext(Dispatchers.IO) {
                        try {
                            val bmp = app.loadIcon(context.packageManager).toBitmap().asImageBitmap()
                            val label = app.loadLabel(context.packageManager).toString()
                            bmp to label
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                AnimatedVisibility(
                    visible = appMeta != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.9f),
                    exit = fadeOut() + scaleOut(targetScale = 0.9f)
                ) {
                    val resolved = appMeta ?: return@AnimatedVisibility
                    EditApp(
                        bitmap = resolved.first,
                        title = resolved.second,
                        horizontal = isSupportingPanel
                    ) {
                        if (isVideo) {
                            context.launchEditVideoIntent(
                                packageName = app.activityInfo.packageName,
                                activityName = app.activityInfo.name,
                                uri = currentUri!!
                            )
                        } else {
                            context.launchEditImageIntent(
                                packageName = app.activityInfo.packageName,
                                activityName = app.activityInfo.name,
                                uri = currentUri!!
                            )
                        }
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
private fun EditApp(
    bitmap: ImageBitmap,
    title: String,
    enabled: Boolean = true,
    horizontal: Boolean = false,
    onItemLongClick: (() -> Unit)? = null,
    onItemClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.5f
    val tintColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)

    val modifier = Modifier
        .clip(RoundedCornerShape(12.dp))
        .defaultMinSize(
            minWidth = 90.dp,
            minHeight = 80.dp
        )
        .combinedClickable(
            enabled = enabled,
            onLongClick = onItemLongClick,
            onClick = onItemClick
        )

    if (horizontal) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(vertical = 12.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    .size(width = 76.dp, height = 68.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = title,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.size(16.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyLarge,
                color = tintColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.size(24.dp))
        }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodySmall,
                color = tintColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.size(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    .size(width = 76.dp, height = 68.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = title,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
