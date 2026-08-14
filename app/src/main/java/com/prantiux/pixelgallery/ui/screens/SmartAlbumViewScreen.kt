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
import kotlinx.coroutines.isActive
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.dialogs.CopyToAlbumDialog
import com.prantiux.pixelgallery.ui.dialogs.MoveToAlbumDialog
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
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

@OptIn(ExperimentalFoundationApi::class)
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
    val showCustomTrashDialog by viewModel.showCustomTrashDialog.collectAsState()
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val view = LocalView.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    // Add BackHandler to exit selection mode on back press
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    // ROOM-FIRST: Album media from Paged Flow
    val pagedAlbumMediaFlow = remember(albumId) { viewModel.pagedAlbumMediaFlow(context, albumId) }
    val pagedAlbumMedia = pagedAlbumMediaFlow.collectAsLazyPagingItems()
    
    val navBarHeight = calculateNavBarPadding()
    
    // Get smart album name
    val albumType = SmartAlbumGenerator.fromId(albumId)
    val albumName = albumType?.displayName ?: "Smart Album"

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    var headerImageUri by remember { mutableStateOf<android.net.Uri?>(viewModel.smartAlbumThumbnailCache[albumId]) }
    LaunchedEffect(albumType) {
        if (headerImageUri == null && albumType != null) {
            val uri = SmartAlbumGenerator.getCoverUriForSmartAlbum(context, albumType)
            if (uri != null) {
                headerImageUri = uri
                // Cache it for future use as well
                viewModel.smartAlbumThumbnailCache[albumId] = uri
            }
        }
    }

    if (showCustomTrashDialog) {
        com.prantiux.pixelgallery.ui.components.DeleteConfirmationDialog(
            itemCount = selectedItems.size,
            isPermanent = false,
            onConfirm = { viewModel.confirmCustomTrash(context) },
            onDismiss = { viewModel.cancelCustomTrash() },
            view = view
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) {
            while (isActive) {
                if (autoScrollSpeed.floatValue != 0f) {
                    gridState.scrollBy(autoScrollSpeed.floatValue)
                }
                kotlinx.coroutines.delay(10)
            }
        }
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            flingBehavior = rememberExpressiveFlingBehavior(),
            state = gridState,
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
            contentPadding = PaddingValues(bottom = 16.dp), // Minimal spacing around grid edges, 0 top to touch edges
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
                        android.util.Log.e("DragToSelect", "SmartAlbumViewScreen: layoutIndex=$layoutIndex, pagingIndex=$pagingIndex, itemCount=${pagedAlbumMedia.itemCount}")
                        if (pagingIndex >= 0 && pagingIndex < pagedAlbumMedia.itemCount) {
                            val item = pagedAlbumMedia.peek(pagingIndex)
                            android.util.Log.e("DragToSelect", "SmartAlbumViewScreen: item=$item")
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
                        coil.compose.AsyncImage(
                            model = headerImageUri,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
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
            
            if (pagedAlbumMedia.itemCount == 0 && pagedAlbumMedia.loadState.refresh !is androidx.paging.LoadState.Loading) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    com.prantiux.pixelgallery.ui.components.PremiumEmptyState(
                        icon = FontIcons.Image,
                        title = "No items in this album",
                        subtitle = "Photos or videos you add to this album will appear here.",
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
                            else -> "unknown"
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
                            val gridShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                index = index,
                                totalItems = pagedAlbumMedia.itemCount,
                                columns = 3,
                                cornerType = cornerType
                            )
                            
                            SelectableMediaItem(
                                modifier = Modifier.animateItem(),
                                item = mediaItem,
                                isSelectionMode = isSelectionMode,
                                selectedItems = selectedItems,
                                viewModel = viewModel,
                                view = view,
                                shape = gridShape,
                                mediaType = "smartalbum",
                                albumId = albumId,
                                index = index,
                                showFavorite = true)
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
                .statusBarsPadding()
                .padding(start = 16.dp, top = 16.dp)
                .size(40.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onNavigateBack
                ),
            contentAlignment = Alignment.Center
        ) {
            FontIcon(
                unicode = FontIcons.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                size = 20.sp
            )
        }
        
        // Selection Count Bar - overlay above navigation bar
        com.prantiux.pixelgallery.ui.components.SelectionCountBar(
            isVisible = isSelectionMode,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitSelectionMode() },
            onSelectAll = { viewModel.selectAllSmartAlbumMedia(albumId, context) },
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarHeight) // Connects directly to nav bar
        )
        
    }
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
