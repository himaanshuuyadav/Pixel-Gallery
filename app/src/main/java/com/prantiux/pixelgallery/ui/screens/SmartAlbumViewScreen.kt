package com.prantiux.pixelgallery.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.graphics.graphicsLayer
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import com.prantiux.pixelgallery.ui.utils.shimmerEffect
import kotlinx.coroutines.isActive
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.components.SubPageScaffoldGrid
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.components.SelectionCountBar
import com.prantiux.pixelgallery.ui.utils.GridOverlayScrollSyncEffect
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.calculateSubPageNavBarPadding
import com.prantiux.pixelgallery.ui.utils.rememberGridHeroLaunchState
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
import com.prantiux.pixelgallery.ui.utils.SetStatusBarColor
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SmartAlbumViewScreen(
    viewModel: MediaViewModel,
    albumId: String,
    onNavigateBack: () -> Unit,
    onNavigateToViewer: (Int) -> Unit,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore
) {
    // ROOM-FIRST: Use unfiltered media flow for smart albums (independent of Photos View filters)
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    val gridType by viewModel.gridType.collectAsState()
    val columnCount = when (gridType) {
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_3 -> 3
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_4 -> 4
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_6 -> 6
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_9 -> 9
    }
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val view = LocalView.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current

    // Hero top scrim is dark gradient, so use light status bar icons
    SetStatusBarColor(Color.Black)
    
    // Add BackHandler to exit selection mode on back press
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    // ROOM-FIRST: Album media from Paged Flow
    val pagedAlbumMediaFlow = remember(albumId) { viewModel.pagedAlbumMediaFlow(context, albumId) }
    val pagedAlbumMedia = pagedAlbumMediaFlow.collectAsLazyPagingItems()
    val favoriteIds by viewModel.favoriteIdsSetFlow.collectAsState()
    val overlayState by viewModel.overlayState.collectAsState()
    LaunchedEffect(albumId) {
        viewModel.setActiveAlbumForOverlay(albumId, context)
    }
    @Suppress("UNUSED_VARIABLE")
    val preloadedSmartAlbumOverlayMedia by viewModel.activeAlbumOverlayMedia.collectAsState()
    val density = LocalDensity.current
    val statusBarsIgnoringTopDp = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(density).toDp() }
    val statusBarsIgnoringTopPx = with(density) { statusBarsIgnoringTopDp.toPx() }.toInt()
    
    val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
    val navBarHeight = calculateNavBarPadding()
    val subPageNavBarHeight = calculateSubPageNavBarPadding()
    val effectiveSelectionPadding = if (isSelectionMode || deleteSuccessMessage != null) navBarHeight else subPageNavBarHeight
    
    // Get smart album name
    val albumType = SmartAlbumGenerator.fromId(albumId)
    val albumName = albumType?.displayName ?: "Smart Album"

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val isMatchingSmartAlbumOverlay = overlayState.isVisible &&
        overlayState.mediaType == "smartalbum" &&
        overlayState.albumId == albumId
    val heroLaunchState = rememberGridHeroLaunchState(
        overlayState = overlayState,
        isMatchingOverlay = isMatchingSmartAlbumOverlay
    )
    GridOverlayScrollSyncEffect(
        isMatchingOverlay = isMatchingSmartAlbumOverlay,
        overlayState = overlayState,
        pagedItems = pagedAlbumMedia,
        gridState = gridState,
        hasDateHeaders = false,
        headerItemCount = 1,
        topClearancePx = statusBarsIgnoringTopPx,
        bottomClearancePx = with(density) { subPageNavBarHeight.toPx() }.toInt()
    )
    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = isSelectionMode,
        autoPlayEnabled = autoPlayGridVideos,
        itemCount = pagedAlbumMedia.itemCount + 1,
        getItemIsVideo = { index ->
            val mediaIndex = index - 1
            if (mediaIndex in 0 until pagedAlbumMedia.itemCount) {
                val gridItem = pagedAlbumMedia.peek(mediaIndex)
                gridItem is com.prantiux.pixelgallery.model.MediaGridItem.Media && gridItem.mediaItem.isVideo
            } else false
        },
        getItemId = { index ->
            val mediaIndex = index - 1
            if (mediaIndex in 0 until pagedAlbumMedia.itemCount) {
                (pagedAlbumMedia.peek(mediaIndex) as? com.prantiux.pixelgallery.model.MediaGridItem.Media)?.mediaItem?.id
            } else null
        }
    )

    val hiddenAlbumIds by viewModel.hiddenAlbumsFlow.collectAsState()
    val smartAlbumsRevision by viewModel.smartAlbumsRevision.collectAsState()
    var headerImageUri by remember { mutableStateOf<android.net.Uri?>(viewModel.smartAlbumThumbnailCache[albumId]) }
    var lastCoverRevision by remember(albumId) { mutableStateOf(smartAlbumsRevision) }
    var lastCoverHiddenAlbums by remember(albumId) { mutableStateOf(hiddenAlbumIds) }
    LaunchedEffect(albumType, hiddenAlbumIds, smartAlbumsRevision) {
        val revisionChanged = smartAlbumsRevision != lastCoverRevision
        val hiddenChanged = hiddenAlbumIds != lastCoverHiddenAlbums
        if (albumType != null && (headerImageUri == null || revisionChanged || hiddenChanged)) {
            lastCoverRevision = smartAlbumsRevision
            lastCoverHiddenAlbums = hiddenAlbumIds
            val uri = SmartAlbumGenerator.getCoverUriForSmartAlbum(context, albumType, hiddenAlbumIds)
            headerImageUri = uri
            viewModel.smartAlbumThumbnailCache[albumId] = uri
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
        LaunchedEffect(isSelectionMode) {
            if (!isSelectionMode) return@LaunchedEffect
            androidx.compose.runtime.snapshotFlow { autoScrollSpeed.floatValue != 0f }.collect { scrolling ->
                if (scrolling) {
                    while (isActive && autoScrollSpeed.floatValue != 0f) {
                        gridState.scrollBy(autoScrollSpeed.floatValue)
                        kotlinx.coroutines.delay(10)
                    }
                }
            }
        }
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            flingBehavior = rememberExpressiveFlingBehavior(),
            state = gridState,
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(columnCount),
            contentPadding = PaddingValues(bottom = if (isSelectionMode) navBarHeight + 16.dp else subPageNavBarHeight),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxSize()
                .dragToSelect(
                    gridState = gridState,
                    isSelectionMode = isSelectionMode,
                    selectedItems = selectedItems,
                    onEnterSelectionMode = { id -> viewModel.enterSelectionMode(id) },
                    onSelectionChange = { newSelection -> viewModel.setSelectedItems(newSelection) },
                    getItemIdAtLayoutIndex = { layoutIndex ->
                        val pagingIndex = layoutIndex - 1 // offset for top header image
                        if (pagingIndex >= 0 && pagingIndex < pagedAlbumMedia.itemCount) {
                            val item = pagedAlbumMedia.peek(pagingIndex)
                            if (item is com.prantiux.pixelgallery.model.MediaGridItem.Media) item.mediaItem.id else null
                        } else null
                    },
                    haptic = androidx.compose.ui.platform.LocalHapticFeedback.current,
                    autoScrollSpeed = autoScrollSpeed
                )
        ) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp) // Increased header area
                ) {
                    if (headerImageUri != null) {
                        val headerRequest = remember(headerImageUri, context) {
                            coil.request.ImageRequest.Builder(context)
                                .data(headerImageUri)
                                .size(coil.size.Size(1080, 720))
                                .build()
                        }
                        coil.compose.AsyncImage(
                            model = headerRequest,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (pagedAlbumMedia.loadState.refresh is androidx.paging.LoadState.Loading) {
                        Box(modifier = Modifier.fillMaxSize().shimmerEffect())
                    } else {
                        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                    }
                    
                    // Gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.3f), Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                                    startY = 0f,
                                    endY = Float.POSITIVE_INFINITY
                                )
                            )
                    ) {
                        Text(
                            text = albumName,
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            }
            
            if (pagedAlbumMedia.itemCount == 0 && pagedAlbumMedia.loadState.refresh is androidx.paging.LoadState.Loading) {
                val skeletonCount = columnCount * 6
                items(
                    count = skeletonCount,
                    key = { idx -> "smart_album_skeleton_$idx" }
                ) { index ->
                    val skeletonShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                        index = index,
                        totalItems = skeletonCount,
                        columns = columnCount,
                        cornerType = cornerType
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(skeletonShape)
                            .shimmerEffect()
                    )
                }
            } else if (pagedAlbumMedia.itemCount == 0 && pagedAlbumMedia.loadState.refresh !is androidx.paging.LoadState.Loading) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    com.prantiux.pixelgallery.ui.components.PremiumEmptyState(
                        icon = FontIcons.Image,
                        title = "No items in this album",
                        subtitle = "Photos or videos you add to this album will appear here.",
                        variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.ALBUM_DETAIL,
                        modifier = Modifier.padding(vertical = 64.dp)
                    )
                }
            } else {
                items(
                    count = pagedAlbumMedia.itemCount,
                    key = pagedAlbumMedia.itemKey { item ->
                        when (item) {
                            is com.prantiux.pixelgallery.model.MediaGridItem.Header -> "header_${item.dateGroupKey}"
                            is com.prantiux.pixelgallery.model.MediaGridItem.Media -> item.mediaItem.id
                        }
                    },
                    span = { index ->
                        val item = pagedAlbumMedia.peek(index)
                        if (item is com.prantiux.pixelgallery.model.MediaGridItem.Header) {
                            androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan)
                        } else {
                            androidx.compose.foundation.lazy.grid.GridItemSpan(1)
                        }
                    }
                ) { index ->
                    val item = pagedAlbumMedia[index]
                    when (item) {
                        is com.prantiux.pixelgallery.model.MediaGridItem.Header -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .padding(start = 8.dp, top = 16.dp, bottom = 8.dp, end = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.displayDate,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        is com.prantiux.pixelgallery.model.MediaGridItem.Media -> {
                            val mediaItem = item.mediaItem
                            val resolvedItem = if ((mediaItem.id in favoriteIds) != mediaItem.isFavorite) {
                                mediaItem.copy(isFavorite = mediaItem.id in favoriteIds)
                            } else {
                                mediaItem
                            }
                            val gridShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                index = index,
                                totalItems = pagedAlbumMedia.itemCount,
                                columns = columnCount,
                                cornerType = cornerType
                            )
                            val mediaOnlyIndex = remember(index, pagedAlbumMedia.itemCount) {
                                var count = 0
                                for (i in 0 until index) {
                                    if (pagedAlbumMedia.peek(i) is com.prantiux.pixelgallery.model.MediaGridItem.Media) {
                                        count++
                                    }
                                }
                                count
                            }

                            SelectableMediaItem(
                                modifier = Modifier.animateItem(),
                                item = resolvedItem,
                                isSelectionMode = isSelectionMode,
                                selectedItems = selectedItems,
                                viewModel = viewModel,
                                view = view,
                                shape = gridShape,
                                mediaType = "smartalbum",
                                albumId = albumId,
                                index = mediaOnlyIndex,
                                showFavorite = true,
                                badgeType = badgeType,
                                badgeEnabled = badgeEnabled,
                                thumbnailQuality = thumbnailQuality,
                                isPlaying = (autoPlayState.playingMediaId == mediaItem.id),
                                onVideoPlaybackComplete = { autoPlayState.onPlaybackComplete(mediaItem.id) },
                                enableLongPress = false,
                                heroLaunchState = heroLaunchState
                            )
                        }
                        null -> {
                            Box(modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .aspectRatio(1f)
                                .background(MaterialTheme.colorScheme.surfaceVariant))
                        }
                    }
                }
            }
        }
        
        // Sticky floating Back Button
        // Top Status Bar Gradient
        com.prantiux.pixelgallery.ui.components.TopStatusBarGradient(
            modifier = Modifier.align(Alignment.TopCenter)
        )
        
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.85f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "BackButtonScale"
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = statusBarsIgnoringTopDp)
                .padding(start = 12.dp, top = 12.dp)
                .size(48.dp)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onNavigateBack
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                FontIcon(
                    unicode = FontIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    size = 20.sp
                )
            }
        }

        // Smooth scrollbar
        com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
            modifier = Modifier.align(Alignment.TopEnd),
            gridState = gridState,
            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.SMOOTH_SCROLLING,
            contentOffsetIndex = 1,
            topPadding = 72.dp + statusBarsIgnoringTopDp,
            totalItems = pagedAlbumMedia.itemCount,
            dateGroups = emptyList(),
            coroutineScope = coroutineScope,
            isDarkTheme = isDarkTheme,
            onScrollbarVisibilityChanged = { visible ->
                viewModel.setScrollbarVisible(visible)
            },
            onOverlayTextChanged = { }
        )
        
        // Selection Count Bar - overlay above navigation bar
        com.prantiux.pixelgallery.ui.components.SelectionCountBar(
            isVisible = (isSelectionMode || deleteSuccessMessage != null) && !isDeleteConfirmationActive,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitSelectionMode() },
            onSelectAll = { viewModel.selectAllSmartAlbumMedia(albumId, context) },
            successMessage = deleteSuccessMessage,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = effectiveSelectionPadding) // Connects directly to nav bar
        )
    }
}
