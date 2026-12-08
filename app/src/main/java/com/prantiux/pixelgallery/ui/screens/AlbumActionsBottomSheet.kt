package com.prantiux.pixelgallery.ui.screens

import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.AlbumDetailsInfo
import com.prantiux.pixelgallery.model.Album
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ActionButtonHeight = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumActionsBottomSheet(
    album: Album,
    onDismiss: () -> Unit,
    isFavorite: Boolean = false,
    isHidden: Boolean = false,
    isShownInPhotosTab: Boolean = true,
    onAddToFavourite: () -> Unit = {},
    onHideAlbum: () -> Unit = {},
    onToggleShowInPhotosTab: (() -> Unit)? = null,
    onLoadDetails: (suspend () -> AlbumDetailsInfo?)? = null,
    onDeleteAlbum: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var isInfoExpanded by remember { mutableStateOf(false) }
    var albumDetails by remember(album.id) { mutableStateOf<AlbumDetailsInfo?>(null) }
    var showDeleteConfirm by remember(album.id) { mutableStateOf(false) }

    LaunchedEffect(album.id, isInfoExpanded) {
        if (isInfoExpanded && albumDetails == null && onLoadDetails != null) {
            albumDetails = onLoadDetails()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        BackHandler(enabled = showDeleteConfirm) {
            showDeleteConfirm = false
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            // --- Header: album preview ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pluralStringResource(R.plurals.item_count, album.itemCount, album.itemCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(112.dp)
                ) {
                    if (album.coverUri != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(album.coverUri)
                                .size(224, 224)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(R.string.album_cover_cd, album.name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            FontIcon(
                                unicode = FontIcons.Folder,
                                contentDescription = null,
                                size = 32.sp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // --- Split quick actions row (Favourite | Hide Album) matching video player split pills ---
            AlbumSplitQuickActionsRow(
                isFavorite = isFavorite,
                isHidden = isHidden,
                onFavoriteClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddToFavourite()
                },
                onHideClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHideAlbum()
                    onDismiss()
                }
            )

            // --- Secondary options (Show in Photos tab + Album info dropdown card) ---
            val hasPhotosToggle = !isHidden && onToggleShowInPhotosTab != null
            val hasDetails = onLoadDetails != null
            if (hasPhotosToggle || hasDetails) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasPhotosToggle) {
                        AlbumPhotosVisibilityRow(
                            checked = isShownInPhotosTab,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleShowInPhotosTab?.invoke()
                            }
                        )
                    }
                    if (hasDetails) {
                        AlbumInfoDropdownSection(
                            expanded = isInfoExpanded,
                            details = albumDetails,
                            fallbackItemCount = album.itemCount,
                            onToggleExpand = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isInfoExpanded = !isInfoExpanded
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // --- Embedded Delete section (morphs cleanly into Cancel | Delete split buttons) ---
            AlbumEmbeddedDeleteSection(
                albumName = album.name,
                itemCount = album.itemCount,
                isConfirming = showDeleteConfirm,
                onRequestDelete = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDeleteConfirm = true
                },
                onCancelDelete = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDeleteConfirm = false
                },
                onConfirmDelete = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showDeleteConfirm = false
                    onDeleteAlbum()
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun AlbumSplitQuickActionsRow(
    isFavorite: Boolean,
    isHidden: Boolean,
    onFavoriteClick: () -> Unit,
    onHideClick: () -> Unit
) {
    val favInteraction = remember { MutableInteractionSource() }
    val isFavPressed by favInteraction.collectIsPressedAsState()
    var isFavClicking by remember { mutableStateOf(false) }
    val favScale by animateFloatAsState(
        targetValue = if (isFavPressed || isFavClicking) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "fav_split_scale"
    )
    val favInnerCorner by animateDpAsState(
        targetValue = if (isFavorite || isFavPressed || isFavClicking) 24.dp else 4.dp,
        animationSpec = tween(140),
        label = "fav_inner_corner"
    )
    val favContainerColor by animateColorAsState(
        targetValue = if (isFavorite) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(220),
        label = "fav_container_color"
    )
    val favContentColor by animateColorAsState(
        targetValue = if (isFavorite) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(220),
        label = "fav_content_color"
    )

    val hideInteraction = remember { MutableInteractionSource() }
    val isHidePressed by hideInteraction.collectIsPressedAsState()
    var isHideClicking by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val hideScale by animateFloatAsState(
        targetValue = if (isHidePressed || isHideClicking) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "hide_split_scale"
    )
    val hideInnerCorner by animateDpAsState(
        targetValue = if (isHidden || isHidePressed || isHideClicking) 24.dp else 4.dp,
        animationSpec = tween(140),
        label = "hide_inner_corner"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(ActionButtonHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Left half: Favourite / Unfavourite
        Surface(
            onClick = {
                coroutineScope.launch {
                    isFavClicking = true
                    onFavoriteClick()
                    delay(110)
                    isFavClicking = false
                }
            },
            interactionSource = favInteraction,
            shape = RoundedCornerShape(
                topStart = 24.dp,
                bottomStart = 24.dp,
                topEnd = favInnerCorner,
                bottomEnd = favInnerCorner
            ),
            color = favContainerColor,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = favScale
                    scaleY = favScale
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FontIcon(
                    unicode = if (isFavorite) FontIcons.Favorite else FontIcons.FavoriteBorder,
                    contentDescription = null,
                    size = 20.sp,
                    tint = favContentColor,
                    filled = isFavorite
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isFavorite) stringResource(R.string.unfavorite) else stringResource(R.string.favourite),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = favContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right half: Hide / Unhide Album
        Surface(
            onClick = {
                if (isHideClicking) return@Surface
                coroutineScope.launch {
                    isHideClicking = true
                    delay(120)
                    onHideClick()
                }
            },
            interactionSource = hideInteraction,
            shape = RoundedCornerShape(
                topStart = hideInnerCorner,
                bottomStart = hideInnerCorner,
                topEnd = 24.dp,
                bottomEnd = 24.dp
            ),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = hideScale
                    scaleY = hideScale
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FontIcon(
                    unicode = if (isHidden) FontIcons.Visibility else FontIcons.VisibilityOff,
                    contentDescription = null,
                    size = 20.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHidden) stringResource(R.string.unhide_album) else stringResource(R.string.hide_album),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AlbumPhotosVisibilityRow(
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .height(ActionButtonHeight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FontIcon(
                unicode = FontIcons.Home,
                contentDescription = null,
                size = 24.sp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.show_in_photos_tab),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.show_in_photos_tab_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            com.prantiux.pixelgallery.ui.screens.settings.ExpressiveSwitch(
                checked = checked,
                onCheckedChange = { onToggle() }
            )
        }
    }
}

@Composable
private fun AlbumInfoDropdownSection(
    expanded: Boolean,
    details: AlbumDetailsInfo?,
    fallbackItemCount: Int,
    onToggleExpand: () -> Unit
) {
    val context = LocalContext.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "album_info_chevron"
    )
    val triggerBottomCorner by animateDpAsState(
        targetValue = if (expanded) 8.dp else 24.dp,
        animationSpec = tween(durationMillis = 250),
        label = "album_info_trigger_corner"
    )
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Trigger button (always fixed ActionButtonHeight matching all other buttons)
        Surface(
            onClick = onToggleExpand,
            shape = RoundedCornerShape(
                topStart = 24.dp,
                topEnd = 24.dp,
                bottomStart = triggerBottomCorner,
                bottomEnd = triggerBottomCorner
            ),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .height(ActionButtonHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FontIcon(
                    unicode = FontIcons.Info,
                    contentDescription = null,
                    size = 24.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.album_info),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                FontIcon(
                    unicode = FontIcons.KeyboardArrowDown,
                    contentDescription = null,
                    size = 24.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }

        // Separate single expandable card below trigger (mirrors PreviewsSettingScreen badge dropdown)
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(300)) + fadeIn(animationSpec = tween(250)),
            exit = shrinkVertically(animationSpec = tween(280)) + fadeOut(animationSpec = tween(200))
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 8.dp,
                    topEnd = 8.dp,
                    bottomStart = 24.dp,
                    bottomEnd = 24.dp
                ),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(
                        RoundedCornerShape(
                            topStart = 8.dp,
                            topEnd = 8.dp,
                            bottomStart = 24.dp,
                            bottomEnd = 24.dp
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val breakdownText = if (details != null) {
                        buildList {
                            if (details.photoCount > 0) {
                                add("${details.photoCount} ${if (details.photoCount == 1) "photo" else "photos"}")
                            }
                            if (details.videoCount > 0) {
                                add("${details.videoCount} ${if (details.videoCount == 1) "video" else "videos"}")
                            }
                        }.ifEmpty {
                            listOf("$fallbackItemCount ${if (fallbackItemCount == 1) "item" else "items"}")
                        }.joinToString(", ")
                    } else {
                        stringResource(R.string.loading)
                    }

                    AlbumInfoDetailRow(
                        label = stringResource(R.string.album_info_items),
                        value = breakdownText
                    )

                    if (details != null) {
                        AlbumInfoDetailRow(
                            label = stringResource(R.string.album_info_total_size),
                            value = Formatter.formatShortFileSize(context, details.totalSize)
                        )

                        if (details.minDateAdded > 0L && details.maxDateAdded > 0L) {
                            val minMs = if (details.minDateAdded > 100_000_000_000L) details.minDateAdded else details.minDateAdded * 1000L
                            val maxMs = if (details.maxDateAdded > 100_000_000_000L) details.maxDateAdded else details.maxDateAdded * 1000L
                            val minStr = dateFormat.format(Date(minMs))
                            val maxStr = dateFormat.format(Date(maxMs))
                            AlbumInfoDetailRow(
                                label = stringResource(R.string.album_info_date_range),
                                value = if (minStr == maxStr) minStr else "$minStr – $maxStr"
                            )
                        }

                        val folderPath = details.samplePath
                            ?.takeIf { it.isNotBlank() }
                            ?.let { File(it).parent ?: it }
                            ?.removePrefix("/storage/emulated/0/")
                        if (!folderPath.isNullOrBlank()) {
                            AlbumInfoDetailRow(
                                label = stringResource(R.string.album_info_folder),
                                value = folderPath
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumInfoDetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AlbumEmbeddedDeleteSection(
    albumName: String,
    itemCount: Int,
    isConfirming: Boolean,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val confirmationProgress by animateFloatAsState(
        targetValue = if (isConfirming) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "album_delete_confirm_progress"
    )
    val itemWord = if (itemCount == 1) "item" else "items"
    val subtitleText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        stringResource(R.string.delete_album_dialog_message_bin, itemCount, itemWord)
    } else {
        stringResource(R.string.delete_album_dialog_message_permanent, itemCount, itemWord)
    }
    val headerIcon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        FontIcons.Delete
    } else {
        FontIcons.DeleteForever
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        // Inline confirmation message matching Navigation.kt / MediaOverlay confirmation header
        AnimatedVisibility(
            visible = isConfirming,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
            ) + fadeIn(animationSpec = tween(220)),
            exit = shrinkVertically(
                animationSpec = tween(200)
            ) + fadeOut(animationSpec = tween(160))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(top = 6.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FontIcon(
                    unicode = headerIcon,
                    contentDescription = null,
                    size = 28.sp,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .graphicsLayer {
                            scaleX = 0.8f + 0.2f * confirmationProgress
                            scaleY = 0.8f + 0.2f * confirmationProgress
                            alpha = confirmationProgress
                        }
                )
                Text(
                    text = stringResource(R.string.delete_album_dialog_title, albumName),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Single Delete Album pill <-> Embedded Cancel | Delete split buttons in same 64.dp slot
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ActionButtonHeight),
            contentAlignment = Alignment.Center
        ) {
            // Layer 1: Delete Album pill
            val idleAlpha = (1f - confirmationProgress * 1.4f).coerceIn(0f, 1f)
            if (idleAlpha > 0.001f) {
                Surface(
                    onClick = onRequestDelete,
                    enabled = !isConfirming && confirmationProgress <= 0.2f,
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = idleAlpha
                            val scale = 1f - confirmationProgress * 0.08f
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FontIcon(
                            unicode = FontIcons.Delete,
                            contentDescription = null,
                            size = 24.sp,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = stringResource(R.string.delete_album),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Layer 2: Split Cancel & Delete confirmation buttons emerging from center
            if (confirmationProgress > 0.001f) {
                val cancelInteraction = remember { MutableInteractionSource() }
                val isCancelPressed by cancelInteraction.collectIsPressedAsState()
                val confirmInteraction = remember { MutableInteractionSource() }
                val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

                val cancelInnerCorner by animateDpAsState(
                    targetValue = if (isCancelPressed) 24.dp else 4.dp,
                    animationSpec = tween(100),
                    label = "album_cancel_inner"
                )
                val confirmInnerCorner by animateDpAsState(
                    targetValue = if (isConfirmPressed) 24.dp else 4.dp,
                    animationSpec = tween(100),
                    label = "album_confirm_inner"
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onCancelDelete,
                        enabled = isConfirming && confirmationProgress >= 0.7f,
                        interactionSource = cancelInteraction,
                        shape = RoundedCornerShape(
                            topStart = 24.dp,
                            bottomStart = 24.dp,
                            topEnd = cancelInnerCorner,
                            bottomEnd = cancelInnerCorner
                        ),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = (1f - confirmationProgress) * 36.dp.toPx()
                                scaleX = 0.8f + 0.2f * confirmationProgress
                                scaleY = 0.8f + 0.2f * confirmationProgress
                                transformOrigin = TransformOrigin(1f, 0.5f)
                                alpha = confirmationProgress.coerceIn(0f, 1f)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.cancel),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        onClick = onConfirmDelete,
                        enabled = isConfirming && confirmationProgress >= 0.7f,
                        interactionSource = confirmInteraction,
                        shape = RoundedCornerShape(
                            topStart = confirmInnerCorner,
                            bottomStart = confirmInnerCorner,
                            topEnd = 24.dp,
                            bottomEnd = 24.dp
                        ),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = -(1f - confirmationProgress) * 36.dp.toPx()
                                scaleX = 0.8f + 0.2f * confirmationProgress
                                scaleY = 0.8f + 0.2f * confirmationProgress
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                alpha = confirmationProgress.coerceIn(0f, 1f)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.delete),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                }
            }
        }
    }
}
