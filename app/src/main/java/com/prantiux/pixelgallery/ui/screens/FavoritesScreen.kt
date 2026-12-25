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
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.model.Album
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
import com.prantiux.pixelgallery.ui.utils.ListGridOverlayScrollSyncEffect
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.calculateSubPageNavBarPadding
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import com.prantiux.pixelgallery.ui.utils.rememberGridHeroLaunchState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.gestures.scrollBy
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FavoritesScreen(
    viewModel: MediaViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore
) {
    // ROOM-FIRST: Use Room-based favorites flow
    val context = LocalContext.current
    val favoriteItems by viewModel.favoritesFlow.collectAsState()
    val allAlbums by viewModel.allAlbumsFlow.collectAsState()
    val favoriteAlbumIds by settingsDataStore.favoriteAlbumsFlow.collectAsState(initial = emptySet())
    val hiddenAlbumIds by settingsDataStore.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val excludedFromPhotos by viewModel.excludedFromPhotos.collectAsState()
    val favoriteAlbums = remember(allAlbums, favoriteAlbumIds, hiddenAlbumIds) {
        allAlbums.filter { it.id in favoriteAlbumIds && it.id !in hiddenAlbumIds }
    }
    var albumActionsSheet by remember { mutableStateOf<Album?>(null) }
    
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
    val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val view = LocalView.current
    val navBarHeight = calculateNavBarPadding()
    val subPageNavBarHeight = calculateSubPageNavBarPadding()
    val effectiveSelectionPadding = if (isSelectionMode || deleteSuccessMessage != null) navBarHeight else subPageNavBarHeight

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
    val density = LocalDensity.current
    val overlayState by viewModel.overlayState.collectAsState()
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val hasFavoriteAlbums = favoriteAlbums.isNotEmpty()
    val hasFavoriteMedia = favoriteItems.isNotEmpty()
    val albumsHeaderCount = if (hasFavoriteAlbums) 3 else 0
    val mediaHeaderCount = if (hasFavoriteAlbums && hasFavoriteMedia) 1 else 0
    val gridTopOffset = 1 + albumsHeaderCount + mediaHeaderCount
    val statusBarsIgnoringTopDp = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(density).toDp() }
    val statusBarsIgnoringTopPx = with(density) { statusBarsIgnoringTopDp.toPx() }.toInt()
    val isMatchingFavoritesOverlay = overlayState.isVisible && overlayState.mediaType == "favorites"
    val heroLaunchState = rememberGridHeroLaunchState(
        overlayState = overlayState,
        isMatchingOverlay = isMatchingFavoritesOverlay
    )
    ListGridOverlayScrollSyncEffect(
        isMatchingOverlay = isMatchingFavoritesOverlay,
        overlayState = overlayState,
        items = favoriteItems,
        gridState = gridState,
        headerItemCount = gridTopOffset,
        topClearancePx = with(density) { 72.dp.toPx() }.toInt() + statusBarsIgnoringTopPx,
        bottomClearancePx = with(density) { subPageNavBarHeight.toPx() }.toInt()
    )
    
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
        androidx.compose.runtime.snapshotFlow { autoScrollSpeed.floatValue != 0f }.collect { scrolling ->
            if (scrolling) {
                while (isActive && autoScrollSpeed.floatValue != 0f) {
                    gridState.scrollBy(autoScrollSpeed.floatValue)
                    delay(10)
                }
            }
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
                Text(
                    text = "Albums (${favoriteAlbums.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                key(favoriteAlbums.size) {
                    val carouselState = rememberCarouselState { favoriteAlbums.size }
                    HorizontalMultiBrowseCarousel(
                        state = carouselState,
                        preferredItemWidth = 160.dp,
                        itemSpacing = 4.dp,
                        flingBehavior = CarouselDefaults.multiBrowseFlingBehavior(state = carouselState),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    ) { index ->
                        val album = favoriteAlbums[index]
                        val visibleFraction = if (carouselItemDrawInfo.maxSize > 0f) {
                            (carouselItemDrawInfo.size / carouselItemDrawInfo.maxSize).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val isMostlyVisible = visibleFraction > 0.5f

                        OtherAlbumPillButton(
                            album = album,
                            onClick = {
                                if (isSelectionMode) viewModel.exitSelectionMode()
                                onNavigateToAlbum(album.id)
                            },
                            onLongPress = null,
                            onMenuClick = { albumActionsSheet = album },
                            showTitle = isMostlyVisible,
                            isFavorite = true,
                            modifier = Modifier
                                .width(160.dp)
                                .height(170.dp)
                                .maskClip(MaterialTheme.shapes.extraLarge)
                        )
                    }
                }
            }

            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                Spacer(modifier = Modifier.height(16.dp))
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
        } else if (favoriteItems.isNotEmpty()) {
            if (hasFavoriteAlbums) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                    Text(
                        text = "Photos & Videos (${favoriteItems.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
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
                    enableLongPress = false,
                    heroLaunchState = heroLaunchState
                )
            }
            }
        }

        com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
            modifier = Modifier.align(Alignment.TopEnd),
            gridState = gridState,
            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.SMOOTH_SCROLLING,
            contentOffsetIndex = gridTopOffset,
            columns = 3,
            topPadding = 72.dp + statusBarsIgnoringTopDp,
            totalItems = favoriteItems.size,
            dateGroups = emptyList(),
            coroutineScope = coroutineScope,
            isDarkTheme = isDarkTheme,
            onScrollbarVisibilityChanged = { visible ->
                viewModel.setScrollbarVisible(visible)
            },
            onOverlayTextChanged = { }
        )

        albumActionsSheet?.let { album ->
            AlbumActionsBottomSheet(
                album = album,
                onDismiss = { albumActionsSheet = null },
                isFavorite = album.id in favoriteAlbumIds,
                isHidden = album.id in hiddenAlbumIds,
                isShownInPhotosTab = album.id !in excludedFromPhotos,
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
        
        // Selection Count Bar - overlay above navigation bar
        SelectionCountBar(
            isVisible = (isSelectionMode || deleteSuccessMessage != null) && !isDeleteConfirmationActive,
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
            successMessage = deleteSuccessMessage,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = effectiveSelectionPadding) // Connects directly to nav bar
        )
    }
}
