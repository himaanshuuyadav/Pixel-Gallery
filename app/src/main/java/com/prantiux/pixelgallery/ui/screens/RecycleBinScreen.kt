package com.prantiux.pixelgallery.ui.screens

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import android.Manifest
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Rect
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.components.ConsistentHeader
import com.prantiux.pixelgallery.ui.components.PermissionRequestScreen
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.scrollBy
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.navigation.NavItem

data class TrashedGroup(
    val daysLeftRange: String,
    val items: List<MediaItem>,
    val maxDaysLeft: Int
)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun RecycleBinScreen(
    viewModel: MediaViewModel,
    onNavigateBack: () -> Unit,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    videoPositionDataStore: com.prantiux.pixelgallery.data.VideoPositionDataStore
) {
    val context = LocalContext.current
    val trashedItems by viewModel.trashedItems.collectAsState()
    val isLoading by viewModel.isLoadingTrash.collectAsState()
    val isSelectionMode by viewModel.isTrashSelectionMode.collectAsState()
    val showCustomDeleteDialog by viewModel.showCustomDeleteDialog.collectAsState()
    val showCustomRestoreDialog by viewModel.showCustomRestoreDialog.collectAsState()
    val selectedItems by viewModel.selectedTrashItems.collectAsState()
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Standard")
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val gridType by settingsDataStore.gridTypeFlow.collectAsState(initial = com.prantiux.pixelgallery.viewmodel.GridType.DAY_4)

    val effectiveGridType = remember(gridType) {
        when (gridType) {
            com.prantiux.pixelgallery.viewmodel.GridType.MONTH_6,
            com.prantiux.pixelgallery.viewmodel.GridType.MONTH_9 -> com.prantiux.pixelgallery.viewmodel.GridType.DAY_4
            else -> gridType
        }
    }

    val columnCount = when (effectiveGridType) {
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_3 -> 3
        else -> 4
    }

    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val permissionsState = rememberMultiplePermissionsState(permissions)

    LaunchedEffect(permissionsState.allPermissionsGranted) {
        if (permissionsState.allPermissionsGranted) {
            viewModel.loadTrashedItems(context)
        }
    }

    if (showCustomDeleteDialog) {
        val view = androidx.compose.ui.platform.LocalView.current
        com.prantiux.pixelgallery.ui.components.DeleteConfirmationDialog(
            itemCount = viewModel.pendingItemsForCustomDelete.size,
            isPermanent = true,
            onConfirm = { viewModel.confirmCustomDelete(context) },
            onDismiss = { viewModel.cancelCustomDelete() },
            view = view
        )
    }
    
    if (showCustomRestoreDialog) {
        val view = androidx.compose.ui.platform.LocalView.current
        com.prantiux.pixelgallery.ui.components.DeleteConfirmationDialog(
            itemCount = viewModel.pendingItemsForCustomRestore.size,
            isRestore = true,
            onConfirm = { viewModel.confirmCustomRestore(context) },
            onDismiss = { viewModel.cancelCustomRestore() },
            view = view
        )
    }
    
    // Back handler for selection mode
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitTrashSelectionMode()
    }

    if (permissionsState.allPermissionsGranted) {
        RecycleBinContent(
            trashedItems = trashedItems,
            isLoading = isLoading,
            isSelectionMode = isSelectionMode,
            selectedItems = selectedItems,
            onNavigateBack = onNavigateBack,
            viewModel = viewModel,
            badgeType = badgeType,
            badgeEnabled = badgeEnabled,
            thumbnailQuality = thumbnailQuality,
            cornerType = cornerType,
            effectiveGridType = effectiveGridType,
            columnCount = columnCount,
            settingsDataStore = settingsDataStore,
            videoPositionDataStore = videoPositionDataStore
        )
    } else {
        PermissionRequestScreen(
            onRequestPermission = { permissionsState.launchMultiplePermissionRequest() }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecycleBinContent(
    trashedItems: List<MediaItem>,
    isLoading: Boolean,
    isSelectionMode: Boolean,
    selectedItems: Set<Long>,
    onNavigateBack: () -> Unit,
    viewModel: MediaViewModel,
    badgeType: String,
    badgeEnabled: Boolean,
    thumbnailQuality: String,
    cornerType: String,
    effectiveGridType: com.prantiux.pixelgallery.viewmodel.GridType,
    columnCount: Int,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    videoPositionDataStore: com.prantiux.pixelgallery.data.VideoPositionDataStore
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val navBarHeight = calculateNavBarPadding()
    val view = LocalView.current
    val isDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
    val density = LocalDensity.current
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    var contentTopPx by remember { mutableStateOf<Float?>(null) }
    var firstHeaderTopPx by remember { mutableStateOf<Float?>(null) }
    
    // Scrollbar state for overlay
    var scrollbarOverlayText by remember { mutableStateOf("") }
    var showScrollbarOverlay by remember { mutableStateOf(false) }
    
    // Remember grid state for scrollbar
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current
    
    // Group items by days left
    val groupedItems = remember(trashedItems) {
        groupByDaysLeft(trashedItems)
    }
    
    // Flat layout items for drag-to-select mapping and autoplay
    val flatLayoutItems = remember(groupedItems) {
        val list = mutableListOf<Long?>()
        list.add(null) // Spacer at index 0
        groupedItems.forEach { group ->
            list.add(null) // Date Header
            group.items.forEach { item ->
                list.add(item.id)
            }
        }
        list
    }
    
    val flatLayoutItemsVideoMap = remember(groupedItems) {
        val list = mutableListOf<Boolean>()
        list.add(false) // Spacer at index 0
        groupedItems.forEach { group ->
            list.add(false) // Date Header
            group.items.forEach { item ->
                list.add(item.isVideo)
            }
        }
        list
    }
    
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = true)
    
    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = isSelectionMode,
        autoPlayEnabled = autoPlayGridVideos,
        itemCount = flatLayoutItems.size,
        getItemIsVideo = { index ->
            if (index in flatLayoutItemsVideoMap.indices) {
                flatLayoutItemsVideoMap[index]
            } else false
        },
        getItemId = { index ->
            if (index in flatLayoutItems.indices) {
                flatLayoutItems[index]
            } else null
        }
    )
    
    // Prepare day-left group info for scrollbar
    val dayLeftGroupsForScrollbar = remember(groupedItems) {
        groupedItems.map { group ->
            com.prantiux.pixelgallery.ui.components.DayLeftGroupInfo(
                daysLeft = group.maxDaysLeft,
                displayText = group.daysLeftRange,
                itemCount = group.items.size
            )
        }
    }
    
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        state = rememberTopAppBarState()
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (contentTopPx == null) {
                    contentTopPx = coords.positionInRoot().y
                }
            }
    ) {
        // Content Box
            
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
            ) {
                // Material 3 Expressive: Show LoadingIndicator for MediaStore trashed query (200ms-1s)
                // Uses shape-morphing expressive motion for SHORT operations
                if (isLoading) {
                    com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (trashedItems.isEmpty()) {
                    com.prantiux.pixelgallery.ui.components.PremiumEmptyState(
                        icon = FontIcons.Delete,
                        title = "Recycle Bin is Empty",
                        subtitle = "Deleted items will appear here\nThey'll be removed after 30 days",
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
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
                                    onEnterSelectionMode = { id -> 
                                        val item = trashedItems.find { it.id == id }
                                        if (item != null) viewModel.enterTrashSelectionMode(item) 
                                    },
                                    onSelectionChange = { newSelection -> 
                                        viewModel.setSelectedTrashItems(newSelection)
                                    },
                                    getItemIdAtLayoutIndex = { layoutIndex ->
                                        flatLayoutItems.getOrNull(layoutIndex)
                                    },
                                    haptic = haptic,
                                    autoScrollSpeed = autoScrollSpeed
                                )
                            },
                        contentPadding = PaddingValues(
                            bottom = navBarHeight + 2.dp,
                            start = 2.dp,
                            end = 2.dp,
                            top = 0.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Capture variables for use in forEach lambda
                        val capturedBadgeType = badgeType
                        val capturedBadgeEnabled = badgeEnabled
                        val capturedThumbnailQuality = thumbnailQuality
                        val capturedCornerType = cornerType
                        val capturedSelectedItems = selectedItems
                        val capturedIsSelectionMode = isSelectionMode
                        val capturedEffectiveGridType = effectiveGridType
                        val capturedColumnCount = columnCount
                        
                        item(span = { GridItemSpan(capturedColumnCount) }) {
                            Spacer(modifier = Modifier.height(72.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp))
                        }
                        
                        groupedItems.forEachIndexed { index, group ->
                            // Section header with checkbox for selecting all in category
                            item(span = { GridItemSpan(capturedColumnCount) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .padding(start = 8.dp, top = if (index == 0) 0.dp else 32.dp, bottom = 8.dp, end = 8.dp)
                                        .then(
                                            if (capturedIsSelectionMode) {
                                                Modifier.clickable(
                                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    val allSelected = group.items.all { capturedSelectedItems.contains(it.id) }
                                                    if (allSelected) {
                                                        viewModel.deselectTrashGroup(group.items)
                                                    } else {
                                                        viewModel.selectTrashGroup(group.items)
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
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
                                        text = group.daysLeftRange,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    
                                    // Always reserve space for checkbox to prevent layout shift
                                    Box(
                                        modifier = Modifier.size(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        // Show checkbox only in selection mode
                                        if (capturedIsSelectionMode) {
                                            val allSelected = group.items.all { capturedSelectedItems.contains(it.id) }
                                            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("RecycleBinScreen", "Selection mode - checkbox for ${group.daysLeftRange}: allSelected=$allSelected")
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .border(
                                                        width = 2.dp,
                                                        color = if (allSelected) Color.Transparent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        shape = CircleShape
                                                    )
                                                    .background(
                                                        if (allSelected) MaterialTheme.colorScheme.primary.copy(alpha = 1.0f) else Color.Transparent,
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (allSelected) {
                                                    FontIcon(
                                                        unicode = FontIcons.Done,
                                                        contentDescription = "Selected",
                                                        size = 16.sp,
                                                        tint = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            
                            // Media items
                            items(group.items.size) { index ->
                                val item = group.items[index]
                                val isSelected = capturedSelectedItems.contains(item.id)
                                val (accentR, defaultR) = com.prantiux.pixelgallery.ui.utils.cornerRadiiForGridType(capturedEffectiveGridType)
                                val gridShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                    index = index,
                                    totalItems = group.items.size,
                                    columns = capturedColumnCount,
                                    accentRadius = accentR,
                                    defaultRadius = defaultR,
                                    cornerType = capturedCornerType
                                )
                                
                                MediaThumbnail(
                                    item = item,
                                    isSelected = isSelected,
                                    isSelectionMode = capturedIsSelectionMode,
                                    shape = gridShape,
                                    badgeType = capturedBadgeType,
                                    badgeEnabled = capturedBadgeEnabled,
                                    thumbnailQuality = capturedThumbnailQuality,
                                    isPlaying = (autoPlayState.playingMediaId == item.id),
                                    onVideoPlaybackComplete = {
                                        autoPlayState.onPlaybackComplete(item.id)
                                    },
                                    onClick = {
                                        if (isSelectionMode) {
                                            viewModel.toggleTrashSelection(item)
                                        } else {
                                            viewModel.showTrashMediaOverlay(
                                                selectedIndex = trashedItems.indexOf(item)
                                            )
                                        }
                                    },
                                    onLongClick = null,
                                    showFavorite = true,
                                    modifier = Modifier.fillMaxSize().animateItem()
                                )
                            }
                        }
                    }
                }
            }
        
        // Unified Scrollbar Component with day-left jumping
        com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
            modifier = Modifier.align(Alignment.TopEnd),
            gridState = gridState,
            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.DAY_LEFT_JUMPING,
            topPadding = if (contentTopPx != null && firstHeaderTopPx != null) {
                with(density) { (firstHeaderTopPx!! - contentTopPx!!).coerceAtLeast(0f).toDp() }
            } else {
                0.dp
            },
            dayLeftGroups = dayLeftGroupsForScrollbar,
            coroutineScope = coroutineScope,
            isDarkTheme = isDarkTheme,
            onScrollbarVisibilityChanged = { /* No ViewModel state needed */ },
            onOverlayTextChanged = { text ->
                scrollbarOverlayText = text
                showScrollbarOverlay = text.isNotEmpty()
            }
        )
        
        // Selection Top Bar - overlay above navigation bar
        val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
        val restoreSuccessMessage by viewModel.restoreSuccessMessage.collectAsState()
        com.prantiux.pixelgallery.ui.components.SelectionCountBar(
            isVisible = isSelectionMode || deleteSuccessMessage != null || restoreSuccessMessage != null,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitTrashSelectionMode() },
            onSelectAll = { viewModel.selectAllTrashMedia() },
            successMessage = deleteSuccessMessage ?: restoreSuccessMessage,
            isRecycleBin = true,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarHeight) // No gap - connects directly to nav bar
        )
        
        
        com.prantiux.pixelgallery.ui.components.ExpressiveSubHeader(
            title = "Recycle Bin",
            subtitle = if (trashedItems.isNotEmpty()) "${trashedItems.size} ${if (trashedItems.size == 1) "item" else "items"}" else null,
            onNavigateBack = onNavigateBack,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

// Group items by days left until expiry
private fun groupByDaysLeft(items: List<MediaItem>): List<TrashedGroup> {
    // Get midnight of current day (start of today)
    val calendar = java.util.Calendar.getInstance()
    calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
    calendar.set(java.util.Calendar.MINUTE, 0)
    calendar.set(java.util.Calendar.SECOND, 0)
    calendar.set(java.util.Calendar.MILLISECOND, 0)
    val todayMidnight = calendar.timeInMillis / 1000
    
    val groups = mutableMapOf<Int, MutableList<MediaItem>>()
    
    items.forEach { item ->
        // Use DATE_EXPIRES directly from MediaItem (already set by MediaStore)
        val expiryTime = item.dateExpires
        
        // Get midnight of expiry day
        calendar.timeInMillis = expiryTime * 1000
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        val expiryMidnight = calendar.timeInMillis / 1000
        
        // Calculate days between midnights
        val secondsBetween = expiryMidnight - todayMidnight
        val daysLeft = (secondsBetween / (24 * 60 * 60)).toInt().coerceAtLeast(0)
        
        groups.getOrPut(daysLeft) { mutableListOf() }.add(item)
    }
    
    // Convert to TrashedGroup and sort by days left (descending - most time left first)
    return groups.entries
        .sortedByDescending { it.key }
        .map { (days, items) ->
            val rangeText = when {
                days > 1 -> "$days days left"
                days == 1 -> "1 day left"
                else -> "0 days left"
            }
            TrashedGroup(
                daysLeftRange = rangeText,
                items = items, // Preserve order from database (which is sorted by DATE_EXPIRES DESC)
                maxDaysLeft = days
            )
        }
}

