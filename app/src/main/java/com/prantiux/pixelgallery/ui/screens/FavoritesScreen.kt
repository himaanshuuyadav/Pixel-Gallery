package com.prantiux.pixelgallery.ui.screens

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.components.SubPageScaffoldGrid
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.components.SelectionCountBar
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.calculateSubPageNavBarPadding
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.gestures.scrollBy
@Composable
fun FavoritesScreen(
    viewModel: MediaViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore
) {
    // ROOM-FIRST: Use Room-based favorites flow
    val favoriteItems by viewModel.favoritesFlow.collectAsState()
    val allAlbums by viewModel.allAlbumsFlow.collectAsState()
    val favoriteAlbumIds by settingsDataStore.favoriteAlbumsFlow.collectAsState(initial = emptySet())
    val hiddenAlbumIds by settingsDataStore.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val favoriteAlbums = remember(allAlbums, favoriteAlbumIds, hiddenAlbumIds) {
        allAlbums.filter { it.id in favoriteAlbumIds && it.id !in hiddenAlbumIds }
    }
    
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val view = LocalView.current
    val navBarHeight = calculateNavBarPadding()
    val subPageNavBarHeight = calculateSubPageNavBarPadding()
    val effectiveSelectionPadding = if (isSelectionMode) navBarHeight else subPageNavBarHeight

    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val hasFavoriteAlbums = favoriteAlbums.isNotEmpty()
    val gridTopOffset = 1 + if (hasFavoriteAlbums) 1 else 0
    
    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = isSelectionMode,
        autoPlayEnabled = autoPlayGridVideos,
        itemCount = favoriteItems.size + gridTopOffset,
        getItemIsVideo = { index ->
            val itemIndex = index - gridTopOffset
            if (itemIndex in favoriteItems.indices) {
                favoriteItems[itemIndex].isVideo
            } else false
        },
        getItemId = { index ->
            val itemIndex = index - gridTopOffset
            if (itemIndex in favoriteItems.indices) {
                favoriteItems[itemIndex].id
            } else null
        }
    )
    
    val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) return@LaunchedEffect
        while (isActive) {
            if (autoScrollSpeed.floatValue != 0f) {
                gridState.scrollBy(autoScrollSpeed.floatValue)
            }
            delay(10)
        }
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        SubPageScaffoldGrid(
            title = stringResource(R.string.favourites),
            subtitle = if (favoriteItems.isEmpty()) null else "${favoriteItems.size} ${if (favoriteItems.size == 1) "item" else "items"}",
            onNavigateBack = onNavigateBack,
            columns = 3,
            gridState = gridState,
            gridModifier = Modifier.dragToSelect(
                gridState = gridState,
                isSelectionMode = isSelectionMode,
                selectedItems = selectedItems,
                onEnterSelectionMode = { id -> viewModel.enterSelectionMode(id) },
                onSelectionChange = { newSelection -> viewModel.setSelectedItems(newSelection) },
                getItemIdAtLayoutIndex = { layoutIndex ->
                    val itemIndex = layoutIndex - gridTopOffset
                    if (itemIndex >= 0 && itemIndex < favoriteItems.size) {
                        favoriteItems[itemIndex].id
                    } else null
                },
                haptic = LocalHapticFeedback.current,
                autoScrollSpeed = autoScrollSpeed
            ),
            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 16.dp, bottom = if (isSelectionMode) navBarHeight + 16.dp else subPageNavBarHeight),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
        if (hasFavoriteAlbums) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(favoriteAlbums.size, key = { favoriteAlbums[it].id }) { albumIdx ->
                        val album = favoriteAlbums[albumIdx]
                        AssistChip(
                            onClick = {
                                if (isSelectionMode) viewModel.exitSelectionMode()
                                onNavigateToAlbum(album.id)
                            },
                            leadingIcon = {
                                FontIcon(
                                    unicode = FontIcons.Favorite,
                                    contentDescription = null,
                                    size = 16.sp,
                                    tint = MaterialTheme.colorScheme.primary,
                                    filled = true
                                )
                            },
                            label = {
                                Text(
                                    text = "${album.name} (${album.itemCount})",
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }
        }
        if (favoriteItems.isEmpty() && !hasFavoriteAlbums) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                PremiumEmptyState(
                    icon = FontIcons.Favorite,
                    title = stringResource(R.string.empty_favourites_title),
                    subtitle = stringResource(R.string.empty_favourites_subtitle),
                    variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.FAVORITES,
                    modifier = Modifier.padding(vertical = 64.dp)
                )
            }
        } else if (favoriteItems.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                PremiumEmptyState(
                    icon = FontIcons.Favorite,
                    title = stringResource(R.string.empty_favourites_title),
                    subtitle = stringResource(R.string.empty_favourites_subtitle),
                    variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.FAVORITES,
                    modifier = Modifier.padding(vertical = 48.dp)
                )
            }
        } else {
            itemsIndexed(favoriteItems, key = { _, item -> item.id }) { index, item ->
                val gridShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                    index = index,
                    totalItems = favoriteItems.size,
                    columns = 3,
                    cornerType = cornerType
                )
                SelectableMediaItem(
                    item = item,
                    isSelectionMode = isSelectionMode,
                    selectedItems = selectedItems,
                    viewModel = viewModel,
                    view = view,
                    shape = gridShape,
                    mediaType = "favorites",
                    albumId = "",
                    index = index,
                    showFavorite = false, // Don't show favorite icon inside Favorites screen
                    badgeType = badgeType,
                    badgeEnabled = badgeEnabled,
                    thumbnailQuality = thumbnailQuality,
                    isPlaying = (autoPlayState.playingMediaId == item.id),
                    onVideoPlaybackComplete = { autoPlayState.onPlaybackComplete(item.id) },
                    enableLongPress = false
                )
            }
            }
        }

        com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
            modifier = Modifier.align(Alignment.TopEnd),
            gridState = gridState,
            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.SMOOTH_SCROLLING,
            contentOffsetIndex = gridTopOffset,
            topPadding = 72.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
            totalItems = favoriteItems.size,
            dateGroups = emptyList(),
            coroutineScope = coroutineScope,
            isDarkTheme = isDarkTheme,
            onScrollbarVisibilityChanged = { visible ->
                viewModel.setScrollbarVisible(visible)
            },
            onOverlayTextChanged = { }
        )
        
        // Selection Count Bar - overlay above navigation bar
        val copySuccessMessage by viewModel.copySuccessMessage.collectAsState()
        val moveSuccessMessage by viewModel.moveSuccessMessage.collectAsState()
        val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
        SelectionCountBar(
            isVisible = (isSelectionMode || copySuccessMessage != null || moveSuccessMessage != null || deleteSuccessMessage != null) && !isDeleteConfirmationActive,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitSelectionMode() },
            onSelectAll = {
                val allIds = favoriteItems.map { it.id }.toSet()
                if (allIds.isNotEmpty() && selectedItems.containsAll(allIds)) {
                    viewModel.exitSelectionMode()
                } else if (allIds.isNotEmpty()) {
                    viewModel.setSelectedItems(allIds)
                }
            },
            successMessage = copySuccessMessage ?: moveSuccessMessage ?: deleteSuccessMessage,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = effectiveSelectionPadding) // Connects directly to nav bar
        )
    }
}
