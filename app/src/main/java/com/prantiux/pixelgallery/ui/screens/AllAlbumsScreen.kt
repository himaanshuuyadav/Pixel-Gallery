@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
package com.prantiux.pixelgallery.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.components.SubPageScaffoldGrid
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.shimmerEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import kotlinx.coroutines.launch

/**
 * Screen showing all albums in a grid layout
 */
@Composable
fun AllAlbumsScreen(
    onNavigateToAlbum: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: com.prantiux.pixelgallery.viewmodel.MediaViewModel,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settingsDataStore = remember(context) { com.prantiux.pixelgallery.data.SettingsDataStore(context) }
    val favoriteAlbums by settingsDataStore.favoriteAlbumsFlow.collectAsState(initial = emptySet())
    val hiddenAlbums by settingsDataStore.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val isListMode by settingsDataStore.allAlbumsListModeFlow.collectAsState(initial = false)
    val selectedAlbums by viewModel.selectedAlbums.collectAsState()
    val exitingIds by viewModel.pendingVisibilityExitIds.collectAsState()
    val hideEmptyAlbums by settingsDataStore.hideEmptyAlbumsFlow.collectAsState(initial = false)
    
    // UNFILTERED: Use allCategorizedAlbumsFlow (not affected by Photos View Settings filter)
    // All Albums screen must show ALL albums regardless of Photos tab selection
    val categorizedAlbums by viewModel.allCategorizedAlbumsFlow.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val smartAlbumThumbnailCache = viewModel.smartAlbumThumbnailCache
    
    val allAlbums = remember(categorizedAlbums, hiddenAlbums, hideEmptyAlbums) {
        (categorizedAlbums.mainAlbums + categorizedAlbums.otherAlbums)
            .filterNot { it.id in hiddenAlbums || (hideEmptyAlbums && it.itemCount <= 0) }
    }
    
    var albumActionsSheet by remember { mutableStateOf<com.prantiux.pixelgallery.model.Album?>(null) }
    
    val navBarHeight = calculateNavBarPadding()

    Box(modifier = modifier.fillMaxSize()) {
        SubPageScaffoldGrid(
            title = stringResource(R.string.all_albums),
            subtitle = if (allAlbums.isEmpty()) null else "${allAlbums.size} ${if (allAlbums.size == 1) "album" else "albums"}",
            onNavigateBack = onNavigateBack,
            actions = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                coroutineScope.launch {
                                    settingsDataStore.saveAllAlbumsListMode(!isListMode)
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        FontIcon(
                            unicode = if (isListMode) FontIcons.GridView else FontIcons.ViewList,
                            contentDescription = if (isListMode) "Switch to grid view" else "Switch to list view",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 20.sp
                        )
                    }
                }
            },
            columns = if (isListMode) 1 else 2,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = navBarHeight + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isListMode) 8.dp else 12.dp)
        ) {
            if (isLoading && allAlbums.isEmpty()) {
                items(12) {
                    Box(
                        modifier = if (isListMode) {
                            Modifier
                                .fillMaxWidth()
                                .height(76.dp)
                                .background(Color.LightGray.copy(alpha = 0.2f), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                                .shimmerEffect()
                        } else {
                            Modifier
                                .aspectRatio(1f)
                                .background(Color.LightGray.copy(alpha = 0.2f), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                                .shimmerEffect()
                        }
                    )
                }
            } else if (allAlbums.isEmpty()) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    com.prantiux.pixelgallery.ui.components.PremiumEmptyState(
                        icon = FontIcons.Folder,
                        title = "No albums found",
                        subtitle = "Albums created by apps or folders will appear here.",
                        variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.ALBUMS,
                        modifier = Modifier.padding(vertical = 64.dp)
                    )
                }
            } else {
                items(allAlbums.size, key = { allAlbums[it].id }) { index ->
                    val album = allAlbums[index]
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    val itemModifier = Modifier.animateItem(
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )

                    if (isListMode) {
                        AlbumListCard(
                            album = album,
                            cachedThumbnailUri = smartAlbumThumbnailCache[album.id] ?: album.coverUri,
                            onClick = { onNavigateToAlbum(album.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                albumActionsSheet = album
                            },
                            onMenuClick = {
                                albumActionsSheet = album
                            },
                            albumIndex = index,
                            isFavorite = album.id in favoriteAlbums,
                            isExiting = album.id in exitingIds,
                            modifier = itemModifier
                        )
                    } else {
                        AlbumSimpleCard(
                            album = album,
                            cachedThumbnailUri = smartAlbumThumbnailCache[album.id] ?: album.coverUri,
                            onThumbnailCached = { uri ->
                                smartAlbumThumbnailCache[album.id] = uri
                            },
                            onClick = { onNavigateToAlbum(album.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                albumActionsSheet = album
                            },
                            onMenuClick = {
                                albumActionsSheet = album
                            },
                            albumIndex = index,
                            isFavorite = album.id in favoriteAlbums,
                            isExiting = album.id in exitingIds,
                            modifier = itemModifier
                        )
                    }
                }
            }
        }
        
        // Album Actions Bottom Sheet
        albumActionsSheet?.let { album ->
            AlbumActionsBottomSheet(
                album = album,
                onDismiss = { albumActionsSheet = null },
                isFavorite = album.id in favoriteAlbums,
                isHidden = album.id in hiddenAlbums,
                isShownInPhotosTab = selectedAlbums?.let { album.id in it } ?: true,
                onAddToFavourite = {
                    viewModel.toggleFavoriteAlbum(album.id)
                },
                onHideAlbum = {
                    viewModel.hideAlbum(album.id, album.name)
                },
                onToggleShowInPhotosTab = {
                    viewModel.toggleShowInPhotosTab(album.id)
                },
                onLoadDetails = {
                    viewModel.getAlbumDetails(album.id)
                },
                onDeleteAlbum = {
                    viewModel.deleteAlbum(context, album.id, skipConfirmation = true)
                }
            )
        }
    }
}

@Composable
fun AlbumSimpleCard(
    album: com.prantiux.pixelgallery.model.Album,
    cachedThumbnailUri: android.net.Uri?,
    onThumbnailCached: (android.net.Uri) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    albumIndex: Int,
    isFavorite: Boolean = false,
    isExiting: Boolean = false,
    modifier: Modifier = Modifier
) {
    val countBadgeShape = when (albumIndex % 4) {
        0 -> MaterialShapes.Clover8Leaf.toShape()
        1 -> MaterialShapes.Pill.toShape()
        2 -> MaterialShapes.Gem.toShape()
        else -> MaterialShapes.Cookie6Sided.toShape()
    }

    val thumbnailUri = cachedThumbnailUri ?: album.coverUri
    val exitScale by animateFloatAsState(
        targetValue = if (isExiting) 0.8f else 1f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "all_album_exit_scale"
    )
    val exitAlpha by animateFloatAsState(
        targetValue = if (isExiting) 0f else 1f,
        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        label = "all_album_exit_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = exitScale
                scaleY = exitScale
                alpha = exitAlpha
            }
            .bounceClick()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Thumbnail Box (Rounded Square shape -> aspect ratio 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(
                    androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 24.dp,
                        bottomStart = 8.dp,
                        bottomEnd = 8.dp
                    )
                )
        ) {
            if (thumbnailUri != null) {
                val cardContext = androidx.compose.ui.platform.LocalContext.current
                val cardRequest = remember(thumbnailUri, cardContext) {
                    coil.request.ImageRequest.Builder(cardContext)
                        .data(thumbnailUri)
                        .size(coil.size.Size(512, 512))
                        .build()
                }
                AsyncImage(
                    model = cardRequest,
                    contentDescription = album.name,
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
            
            // Three dots menu button (48.dp touch target wrapping compact visual badge)
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FontIcon(
                            unicode = FontIcons.MoreVert,
                            contentDescription = stringResource(R.string.album_actions_cd),
                            size = 18.sp,
                            tint = Color.White
                        )
                    }
                }
            }

            if (isFavorite) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FontIcon(
                            unicode = FontIcons.Favorite,
                            contentDescription = stringResource(R.string.favourite_album_cd),
                            size = 15.sp,
                            tint = MaterialTheme.colorScheme.primary,
                            filled = true
                        )
                    }
                }
            }
        }
        
        // Label Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(
                    androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 8.dp,
                        bottomStart = 24.dp,
                        bottomEnd = 24.dp
                    )
                )
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp),
                    shape = if (album.itemCount >= 100) CircleShape else countBadgeShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = if (album.itemCount >= 100) 8.dp else 4.dp)
                    ) {
                        Text(
                            text = album.itemCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumListCard(
    album: com.prantiux.pixelgallery.model.Album,
    cachedThumbnailUri: android.net.Uri?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    albumIndex: Int,
    isFavorite: Boolean = false,
    isExiting: Boolean = false,
    modifier: Modifier = Modifier
) {
    val countBadgeShape = when (albumIndex % 4) {
        0 -> MaterialShapes.Clover8Leaf.toShape()
        1 -> MaterialShapes.Pill.toShape()
        2 -> MaterialShapes.Gem.toShape()
        else -> MaterialShapes.Cookie6Sided.toShape()
    }

    val thumbnailUri = cachedThumbnailUri ?: album.coverUri
    val exitScale by animateFloatAsState(
        targetValue = if (isExiting) 0.85f else 1f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "all_album_list_exit_scale"
    )
    val exitAlpha by animateFloatAsState(
        targetValue = if (isExiting) 0f else 1f,
        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        label = "all_album_list_exit_alpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .graphicsLayer {
                scaleX = exitScale
                scaleY = exitScale
                alpha = exitAlpha
            }
            .bounceClick()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Split Thumbnail Card
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(
                    androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 24.dp,
                        bottomStart = 24.dp,
                        topEnd = 8.dp,
                        bottomEnd = 8.dp
                    )
                )
        ) {
            if (thumbnailUri != null) {
                val rowContext = androidx.compose.ui.platform.LocalContext.current
                val rowRequest = remember(thumbnailUri, rowContext) {
                    coil.request.ImageRequest.Builder(rowContext)
                        .data(thumbnailUri)
                        .size(coil.size.Size(256, 256))
                        .build()
                }
                AsyncImage(
                    model = rowRequest,
                    contentDescription = album.name,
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
                        size = 24.sp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }

            if (isFavorite) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FontIcon(
                            unicode = FontIcons.Favorite,
                            contentDescription = stringResource(R.string.favourite_album_cd),
                            size = 12.sp,
                            tint = MaterialTheme.colorScheme.primary,
                            filled = true
                        )
                    }
                }
            }
        }

        // Right Split Label + Count + Actions Card
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(
                    androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 8.dp,
                        bottomStart = 8.dp,
                        topEnd = 24.dp,
                        bottomEnd = 24.dp
                    )
                )
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                modifier = Modifier
                    .defaultMinSize(minWidth = 30.dp, minHeight = 30.dp),
                shape = if (album.itemCount >= 100) CircleShape else countBadgeShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = if (album.itemCount >= 100) 10.dp else 6.dp)
                ) {
                    Text(
                        text = album.itemCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(40.dp)
            ) {
                FontIcon(
                    unicode = FontIcons.MoreVert,
                    contentDescription = stringResource(R.string.album_actions_cd),
                    size = 18.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
