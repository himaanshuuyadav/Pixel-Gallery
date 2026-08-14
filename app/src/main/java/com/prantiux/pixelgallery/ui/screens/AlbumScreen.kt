@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.prantiux.pixelgallery.ui.screens

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.prantiux.pixelgallery.model.MediaGroup
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.components.ConsistentHeader
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.dialogs.CopyToAlbumDialog
import com.prantiux.pixelgallery.ui.dialogs.MoveToAlbumDialog
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
import com.prantiux.pixelgallery.ui.shapes.SmoothCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.prantiux.pixelgallery.model.MediaGridItem
import com.prantiux.pixelgallery.ui.utils.shimmerEffect
import com.prantiux.pixelgallery.ui.utils.dragToSelect

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AlbumDetailScreen(
    viewModel: MediaViewModel,
    albumId: String,
    onNavigateBack: () -> Unit,
    onNavigateToViewer: (Int) -> Unit,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore
) {
    // Get context
    val context = LocalContext.current
    
    // ROOM-FIRST: Album media from Paged Flow
    val pagedAlbumMediaFlow = remember(albumId) { viewModel.pagedAlbumMediaFlow(context, albumId) }
    val pagedAlbumMedia = pagedAlbumMediaFlow.collectAsLazyPagingItems()
    
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = true)
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val fullySelectedDateGroups by viewModel.fullySelectedDateGroups.collectAsState()
    
    val scrollbarVisible = viewModel.scrollbarVisible.collectAsState().value
    val scrollbarMonth = viewModel.scrollbarMonth.collectAsState().value
    val gridType by viewModel.gridType.collectAsState()
    val gridState = rememberLazyGridState()
    
    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = isSelectionMode,
        autoPlayEnabled = autoPlayGridVideos,
        itemCount = pagedAlbumMedia.itemCount,
        getItemIsVideo = { index ->
            if (index in 0 until pagedAlbumMedia.itemCount) {
                val gridItem = pagedAlbumMedia.peek(index)
                gridItem is com.prantiux.pixelgallery.model.MediaGridItem.Media && gridItem.mediaItem.isVideo
            } else false
        },
        getItemId = { index ->
            if (index in 0 until pagedAlbumMedia.itemCount) {
                (pagedAlbumMedia.peek(index) as? com.prantiux.pixelgallery.model.MediaGridItem.Media)?.mediaItem?.id
            } else null
        }
    )
    
    val isScrollbarDragging by viewModel.isScrollbarDragging.collectAsState()
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val showCustomTrashDialog by viewModel.showCustomTrashDialog.collectAsState()
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val isDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = LocalDensity.current
    var contentTopPx by remember { mutableStateOf<Float?>(null) }
    var firstHeaderTopPx by remember { mutableStateOf<Float?>(null) }
    
    // Track last selected item during drag-to-select
    var lastSelectedKey by remember { mutableStateOf<Any?>(null) }
    
    // Grid state for scrollbar is now defined above for autoPlayState

    if (showCustomTrashDialog) {
        com.prantiux.pixelgallery.ui.components.DeleteConfirmationDialog(
            itemCount = selectedItems.size,
            isPermanent = false,
            onConfirm = { viewModel.confirmCustomTrash(context) },
            onDismiss = { viewModel.cancelCustomTrash() },
            view = view
        )
    }

    // Shared element scroll guard
    val isGridScrolling by remember { derivedStateOf { gridState.isScrollInProgress } }
    var canAnimate by remember { mutableStateOf(true) }
    LaunchedEffect(isGridScrolling) {
        if (isGridScrolling) {
            canAnimate = false
        } else {
            kotlinx.coroutines.delay(300)
            canAnimate = true
        }
    }
    

    // Scrollbar state for overlay
    var scrollbarOverlayText by remember { mutableStateOf("") }
    var showScrollbarOverlay by remember { mutableStateOf(false) }
    
    // Add BackHandler to exit selection mode on back press
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    // More menu state
    var showMoreMenu by remember { mutableStateOf(false) }
    
    // Determine column count based on grid type
    val columnCount = when (gridType) {
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_3 -> 3
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_4 -> 4
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_6 -> 6
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_9 -> 9
    }
    
    // Prepare date group info for scrollbar
    val dateGroupsFlow = remember(albumId) { viewModel.getAlbumDateGroups(albumId) }
    val dateGroupsForScrollbar by dateGroupsFlow.collectAsState(initial = emptyList())
    
    val isSmartAlbum = SmartAlbumGenerator.isSmartAlbum(albumId)
    val allAlbums by viewModel.allAlbumsFlow.collectAsState()
    val album = remember(albumId, allAlbums) {
        allAlbums.find { it.id == albumId }
    }
    val albumName = remember(albumId, album) {
        if (isSmartAlbum) {
            SmartAlbumGenerator.fromId(albumId)?.displayName ?: "Smart Album"
        } else {
            album?.name ?: ""
        }
    }
    val albumItemCount = album?.itemCount ?: 0
    
    val navBarHeight = calculateNavBarPadding()
    
    Box(modifier = Modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Content Box
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (contentTopPx == null) {
                        contentTopPx = coords.positionInRoot().y
                    }
                }
        ) {
            if (pagedAlbumMedia.itemCount == 0) {
                if (!pagedAlbumMedia.loadState.append.endOfPaginationReached) {
                    // Show expressive skeleton loader
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                            )
                    ) {
                        LazyVerticalGrid(
    flingBehavior = rememberExpressiveFlingBehavior(),
                            columns = GridCells.Fixed(columnCount),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 2.dp,
                                end = 2.dp,
                                top = 72.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp,
                                bottom = navBarHeight + 2.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(30) {
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .background(Color.LightGray.copy(alpha = 0.2f))
                                        .shimmerEffect()
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No media in this album",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                        )
                ) {
                LazyVerticalGrid(
    flingBehavior = rememberExpressiveFlingBehavior(),
                    columns = GridCells.Fixed(columnCount),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                            .let {
                                val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
                                LaunchedEffect(Unit) {
                                    while (isActive) {
                                        if (autoScrollSpeed.floatValue != 0f) {
                                            gridState.scrollBy(autoScrollSpeed.floatValue)
                                        }
                                        delay(10)
                                    }
                                }
                                it.dragToSelect(
                                    gridState = gridState,
                                    isSelectionMode = isSelectionMode,
                                    selectedItems = selectedItems,
                                    onEnterSelectionMode = { id -> viewModel.enterSelectionMode(id) },
                                    onSelectionChange = { newSelection -> viewModel.setSelectedItems(newSelection) },
                                    getItemIdAtLayoutIndex = { layoutIndex ->
                                        val pagingIndex = layoutIndex - 1 // offset for top Spacer
                                        if (pagingIndex >= 0 && pagingIndex < pagedAlbumMedia.itemCount) {
                                            val item = pagedAlbumMedia.peek(pagingIndex)
                                            if (item is com.prantiux.pixelgallery.model.MediaGridItem.Media) item.mediaItem.id else null
                                        } else null
                                    },
                                    haptic = haptic,
                                    autoScrollSpeed = autoScrollSpeed
                                )
                            },
                    contentPadding = PaddingValues(
                        start = 2.dp,
                        end = 2.dp,
                        top = 0.dp, // Top padding handled by Spacer item for drag-to-select consistency
                        bottom = navBarHeight + 2.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(columnCount) }) {
                        Spacer(modifier = Modifier.height(72.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp))
                    }
                    
                    items(
                        count = pagedAlbumMedia.itemCount,
                        key = pagedAlbumMedia.itemKey { 
                            when (it) {
                                is MediaGridItem.Media -> it.mediaItem.id
                                is MediaGridItem.Header -> "header_${it.dateGroupKey}"
                            }
                        },
                        span = { index ->
                            val item = pagedAlbumMedia[index]
                            if (item is MediaGridItem.Header) {
                                androidx.compose.foundation.lazy.grid.GridItemSpan(columnCount)
                            } else {
                                androidx.compose.foundation.lazy.grid.GridItemSpan(1)
                            }
                        }
                    ) { index ->
                        val item = pagedAlbumMedia[index]
                        
                        if (item != null) {
                            when (item) {
                                is MediaGridItem.Header -> {
                                    val isDay = gridType.isDay
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (isSelectionMode) {
                                                    Modifier.clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                        viewModel.selectAllInDateGroup(item.dateGroupKey, isDay)
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(start = 8.dp, top = if (index == 0) 0.dp else 32.dp, bottom = 8.dp, end = 8.dp)
                                            .then(
                                                if (index == 0) {
                                                    Modifier.onGloballyPositioned { coords ->
                                                        if (firstHeaderTopPx == null) {
                                                            firstHeaderTopPx = coords.positionInRoot().y
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.displayDate,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        
                                        Box(
                                            modifier = Modifier.size(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelectionMode) {
                                                val isFullySelected = fullySelectedDateGroups.contains(item.dateGroupKey)
                                                com.prantiux.pixelgallery.ui.components.SelectionCheckmark(
                                                    isSelected = isFullySelected
                                                )
                                            }
                                        }
                                    }
                                }
                                is MediaGridItem.Media -> {
                                    val mediaItem = item.mediaItem
                                    val isSelected = selectedItems.contains(mediaItem.id)
                                    val localPos = com.prantiux.pixelgallery.ui.utils.getLocalPositionInDateGroup(
                                        globalIndex = index,
                                        dateGroups = dateGroupsForScrollbar,
                                        contentOffsetIndex = 0
                                    )
                                    val (accentR, defaultR) = com.prantiux.pixelgallery.ui.utils.cornerRadiiForGridType(gridType)
                                    val gridShape = if (localPos != null) {
                                        com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                            index = localPos.first,
                                            totalItems = localPos.second,
                                            columns = columnCount,
                                            accentRadius = accentR,
                                            defaultRadius = defaultR,
                                            cornerType = cornerType
                                        )
                                    } else {
                                        com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                            index = 0,
                                            totalItems = 1,
                                            columns = columnCount,
                                            accentRadius = accentR,
                                            defaultRadius = defaultR,
                                            cornerType = cornerType
                                        )
                                    }
                                    
                                    com.prantiux.pixelgallery.ui.components.MediaThumbnail(
                                        item = mediaItem,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode,
                                        shape = gridShape,
                                        isPlaying = (autoPlayState.playingMediaId == mediaItem.id),
                                        onVideoPlaybackComplete = {
                                            autoPlayState.onPlaybackComplete(mediaItem.id)
                                        },
                                        onClick = {
                                            if (isSelectionMode) {
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleSelection(mediaItem.id)
                                            } else {
                                                // Compute the media-only index (skip header items)
                                                // so the overlay pager opens the correct item immediately
                                                var mediaIndex = 0
                                                for (i in 0 until index) {
                                                    val gridItem = pagedAlbumMedia.peek(i)
                                                    if (gridItem is MediaGridItem.Media) mediaIndex++
                                                }
                                                viewModel.showMediaOverlay(
                                                    mediaType = "album",
                                                    albumId = albumId,
                                                    selectedIndex = mediaIndex,
                                                    selectedItemId = mediaItem.id
                                                )
                                            }
                                        },
                                        onLongClick = null,
                                        showFavorite = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        
        // Unified Scrollbar Component with date-based snapping
        com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
            modifier = Modifier.align(Alignment.TopEnd),
            gridState = gridState,
            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.DATE_JUMPING,
            topPadding = if (contentTopPx != null && firstHeaderTopPx != null) {
                with(density) { (firstHeaderTopPx!! - contentTopPx!!).coerceAtLeast(0f).toDp() }
            } else {
                0.dp
            },
            dateGroups = dateGroupsForScrollbar,
            coroutineScope = coroutineScope,
            isDarkTheme = isDarkTheme,
            onScrollbarVisibilityChanged = { /* No ViewModel state needed */ },
            onOverlayTextChanged = { text ->
                scrollbarOverlayText = text
                showScrollbarOverlay = text.isNotEmpty()
            }
        )
        

        // Selection Top Bar - overlay above navigation bar
        val copySuccessMessage by viewModel.copySuccessMessage.collectAsState()
        val moveSuccessMessage by viewModel.moveSuccessMessage.collectAsState()
        val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
        com.prantiux.pixelgallery.ui.components.SelectionCountBar(
            isVisible = isSelectionMode || copySuccessMessage != null || moveSuccessMessage != null || deleteSuccessMessage != null,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitSelectionMode() },
            onSelectAll = { viewModel.selectAllAlbumMedia(albumId) },
            successMessage = copySuccessMessage ?: moveSuccessMessage ?: deleteSuccessMessage,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarHeight) // No gap - connects directly to nav bar
        )
        
    } // close inner Box (all content including overlays)
    
    // ExpressiveSubHeader is a sibling of the inner Box inside the outer Box
    // This guarantees it always renders on top of everything
    com.prantiux.pixelgallery.ui.components.ExpressiveSubHeader(
        title = albumName,
        onNavigateBack = onNavigateBack,
        modifier = Modifier.align(Alignment.TopCenter)
    )
    } // close outer Box
    
    // Copy to Album Dialog
    val showCopyDialog by viewModel.showCopyToAlbumDialog.collectAsState()
    if (showCopyDialog) {
        CopyToAlbumDialog(
            viewModel = viewModel,
            albumRepository = com.prantiux.pixelgallery.data.AlbumRepository(context),
            onDismiss = { viewModel.hideCopyToAlbumDialog() }
        )
    }
    
    // Move to Album Dialog
    val showMoveDialog by viewModel.showMoveToAlbumDialog.collectAsState()
    if (showMoveDialog) {
        MoveToAlbumDialog(
            viewModel = viewModel,
            albumRepository = com.prantiux.pixelgallery.data.AlbumRepository(context),
            onDismiss = { viewModel.hideMoveToAlbumDialog() }
        )
    }
}
}
