@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
package com.prantiux.pixelgallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.components.SubPageScaffoldGrid
import com.prantiux.pixelgallery.ui.utils.calculateFloatingNavBarHeight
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
    // UNFILTERED: Use allCategorizedAlbumsFlow (not affected by Photos View Settings filter)
    // All Albums screen must show ALL albums regardless of Photos tab selection
    val categorizedAlbums by viewModel.allCategorizedAlbumsFlow.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val smartAlbumThumbnailCache = viewModel.smartAlbumThumbnailCache
    
    val allAlbums = remember(categorizedAlbums) {
        categorizedAlbums.mainAlbums + categorizedAlbums.otherAlbums
    }
    
    var albumActionsSheet by remember { mutableStateOf<com.prantiux.pixelgallery.model.Album?>(null) }
    
    val navBarHeight = calculateFloatingNavBarHeight()

    Box(modifier = modifier.fillMaxSize()) {
        SubPageScaffoldGrid(
            title = "All Albums",
            subtitle = if (allAlbums.isEmpty()) null else "${allAlbums.size} ${if (allAlbums.size == 1) "album" else "albums"}",
            onNavigateBack = onNavigateBack,
            columns = 2,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = navBarHeight + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading) {
                items(12) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(Color.LightGray.copy(alpha = 0.2f), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                            .shimmerEffect()
                    )
                }
            } else if (allAlbums.isEmpty()) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    com.prantiux.pixelgallery.ui.components.PremiumEmptyState(
                        icon = FontIcons.Folder,
                        title = "No albums found",
                        subtitle = "Albums created by apps or folders will appear here.",
                        modifier = Modifier.padding(vertical = 64.dp)
                    )
                }
            } else {
                items(allAlbums.size) { index ->
                    val album = allAlbums[index]
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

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
                        albumIndex = index
                    )
                }
            }
        }
        
        // Album Actions Bottom Sheet
        albumActionsSheet?.let { album ->
            AlbumActionsBottomSheet(
                album = album,
                onDismiss = { albumActionsSheet = null }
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
    albumIndex: Int
) {
    val countBadgeShape = when (albumIndex % 4) {
        0 -> MaterialShapes.Clover8Leaf.toShape()
        1 -> MaterialShapes.Pill.toShape()
        2 -> MaterialShapes.Gem.toShape()
        else -> MaterialShapes.Cookie6Sided.toShape()
    }

    val thumbnailUri = cachedThumbnailUri ?: album.coverUri

    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                AsyncImage(
                    model = thumbnailUri,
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
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        strokeWidth = 2.dp
                    )
                }
            }
            
            // Three dots menu button
            Surface(
                onClick = onMenuClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FontIcon(
                        unicode = FontIcons.MoreVert,
                        contentDescription = "Album actions",
                        size = 18.sp,
                        tint = Color.White
                    )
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
                    modifier = Modifier.size(28.dp),
                    shape = countBadgeShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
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
