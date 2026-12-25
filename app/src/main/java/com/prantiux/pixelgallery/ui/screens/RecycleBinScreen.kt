package com.prantiux.pixelgallery.ui.screens

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import android.Manifest
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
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
import com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog
import com.prantiux.pixelgallery.ui.components.PermissionRequestScreen
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.calculateSubPageNavBarPadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.scrollBy
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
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
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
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

    val permissions = remember { com.prantiux.pixelgallery.ui.utils.PermissionUtils.getRequiredMediaPermissions() }


    val permissionsState = rememberMultiplePermissionsState(permissions)
    val isPermissionGranted = com.prantiux.pixelgallery.ui.utils.PermissionUtils.isMediaPermissionGranted(permissionsState)

    LaunchedEffect(isPermissionGranted) {
        if (isPermissionGranted) {
            viewModel.loadTrashedItems(context)
        }
    }

    if (showCustomDeleteDialog && !isSelectionMode) {
        val pendingCount = viewModel.pendingItemsForCustomDelete.size
        com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog(
            visible = true,
            title = if (pendingCount <= 1) {
                stringResource(R.string.delete_forever_title)
            } else {
                "Delete $pendingCount items permanently?"
            },
            subtitle = stringResource(R.string.delete_forever_subtitle),
            confirmText = stringResource(R.string.permanently_delete),
            confirmButtonColor = MaterialTheme.colorScheme.error,
            confirmTextColor = MaterialTheme.colorScheme.onError,
            iconUnicode = FontIcons.DeleteForever,
            iconTint = MaterialTheme.colorScheme.error,
            onConfirm = { viewModel.confirmCustomDelete(context) },
            onDismiss = { viewModel.cancelCustomDelete() }
        )
    }
    
    if (showCustomRestoreDialog && !isSelectionMode) {
        val pendingCount = viewModel.pendingItemsForCustomRestore.size
        com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog(
            visible = true,
            title = if (pendingCount <= 1) {
                stringResource(R.string.restore_single_confirm)
            } else {
                stringResource(R.string.restore_items_confirm, pendingCount)
            },
            subtitle = stringResource(R.string.restore_items_subtitle),
            confirmText = stringResource(R.string.restore),
            iconUnicode = FontIcons.Refresh,
            iconTint = MaterialTheme.colorScheme.primary,
            onConfirm = { viewModel.confirmCustomRestore(context) },
            onDismiss = { viewModel.cancelCustomRestore() }
        )
    }
    
    // Back handler for selection mode
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitTrashSelectionMode()
    }

    if (isPermissionGranted) {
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

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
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
    val subPageNavBarHeight = calculateSubPageNavBarPadding()
    val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
    val restoreSuccessMessage by viewModel.restoreSuccessMessage.collectAsState()
    val effectiveSelectionPadding = if (isSelectionMode || deleteSuccessMessage != null || restoreSuccessMessage != null) navBarHeight else subPageNavBarHeight
    var showEmptyBinDialog by remember { mutableStateOf(false) }
    val view = LocalView.current
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val density = LocalDensity.current
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
    val isRestoreConfirmationActive by viewModel.isRestoreConfirmationActive.collectAsState()
    var contentTopPx by remember { mutableStateOf<Float?>(null) }
    var firstHeaderTopPx by remember { mutableStateOf<Float?>(null) }
    
    // Scrollbar state for overlay
    var scrollbarOverlayText by remember { mutableStateOf("") }
    var showScrollbarOverlay by remember { mutableStateOf(false) }
    
    // Remember grid state for scrollbar
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current
    val overlayState by viewModel.overlayState.collectAsState()
    val isMatchingTrashOverlay = overlayState.isVisible && overlayState.mediaType == "trash"
    val heroLaunchState = com.prantiux.pixelgallery.ui.utils.rememberGridHeroLaunchState(
        overlayState = overlayState,
        isMatchingOverlay = isMatchingTrashOverlay
    )
    
    // Group items by days left
    val groupedItems = remember(trashedItems) {
        groupByDaysLeft(trashedItems)
    }
    val minDaysLeft = remember(groupedItems) {
        groupedItems.minOfOrNull { it.maxDaysLeft }
    }
    val isNoticeDismissed by viewModel.isRecycleBinNoticeDismissed.collectAsState()
    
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

    val statusBarsIgnoringTopDp = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(density).toDp() }
    val scrollTopClearancePx = with(density) { (statusBarsIgnoringTopDp + 84.dp).toPx().toInt() }
    val scrollBottomClearancePx = with(density) { effectiveSelectionPadding.toPx().toInt() }
    com.prantiux.pixelgallery.ui.utils.ListGridOverlayScrollSyncEffect(
        isMatchingOverlay = isMatchingTrashOverlay,
        overlayState = overlayState,
        items = trashedItems,
        gridState = gridState,
        headerItemCount = 1,
        topClearancePx = scrollTopClearancePx,
        bottomClearancePx = scrollBottomClearancePx,
        getLayoutIndexForItemId = { id -> flatLayoutItems.indexOf(id).takeIf { it >= 0 } }
    )
    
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
    
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    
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
                if (isLoading && trashedItems.isEmpty()) {
                    com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (trashedItems.isEmpty()) {
                    com.prantiux.pixelgallery.ui.components.PremiumEmptyState(
                        icon = FontIcons.Delete,
                        title = stringResource(R.string.empty_recycle_bin_title),
                        subtitle = stringResource(
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                R.string.empty_recycle_bin_subtitle
                            } else {
                                R.string.recycle_bin_unsupported_subtitle
                            }
                        ),
                        variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.RECYCLE_BIN,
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
                            bottom = if (isSelectionMode) navBarHeight + 2.dp else subPageNavBarHeight,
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
                        
                        item(key = "trash_notice_header", span = { GridItemSpan(capturedColumnCount) }) {
                            val isExpiringSoon = minDaysLeft != null && minDaysLeft <= 3
                            val bannerContainerColor = if (isExpiringSoon) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val badgeContainerColor = if (isExpiringSoon) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                            val badgeTint = if (isExpiringSoon) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                            val expiryDetail = when (minDaysLeft) {
                                null -> "Tap and hold any item to restore or delete"
                                0 -> "Oldest item expires today • Hold to select"
                                1 -> "Oldest item expires in 1 day • Hold to select"
                                else -> "Nearest expiry in $minDaysLeft days • Hold to select"
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(72.dp + statusBarsIgnoringTopDp + 12.dp))
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                    AnimatedVisibility(
                                        visible = !isNoticeDismissed,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(24.dp),
                                            color = bannerContainerColor
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(MaterialShapes.Cookie6Sided.toShape())
                                                        .background(badgeContainerColor),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    FontIcon(
                                                        unicode = FontIcons.History,
                                                        contentDescription = null,
                                                        size = 18.sp,
                                                        tint = badgeTint
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = if (isExpiringSoon) {
                                                            "Items expiring soon"
                                                        } else {
                                                            stringResource(R.string.recycle_bin_days_notice)
                                                        },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = expiryDetail,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { viewModel.dismissRecycleBinNotice() },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    FontIcon(
                                                        unicode = FontIcons.Close,
                                                        contentDescription = "Dismiss notice",
                                                        size = 18.sp,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        
                        groupedItems.forEachIndexed { index, group ->
                            // Section header with checkbox for selecting all in category
                            item(key = "trash_header_${group.maxDaysLeft}", span = { GridItemSpan(capturedColumnCount) }) {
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
                                                    if (firstHeaderTopPx == null ||
                                                        (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0)
                                                    ) {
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
                                            com.prantiux.pixelgallery.ui.components.SelectionCheckmark(
                                                isSelected = allSelected
                                            )
                                        }
                                    }
                                }
                            }
                            
                            // Media items
                            items(group.items.size, key = { group.items[it].id }) { index ->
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
                                
                                val heroKey = if (heroLaunchState.attachSharedHero(item.id)) {
                                    com.prantiux.pixelgallery.ui.utils.gridHeroSharedKey(
                                        mediaType = "trash",
                                        albumId = "",
                                        itemId = item.id
                                    )
                                } else {
                                    null
                                }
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
                                    sharedElementKey = heroKey,
                                    isSharedElementVisible = heroLaunchState.isSharedElementVisible(item.id),
                                    isHiddenForOverlay = heroLaunchState.isHiddenForOverlay(item.id),
                                    areTileBadgesHidden = heroLaunchState.isHeroBadgesHidden(item.id),
                                    elevateTileBadgesInOverlay = heroLaunchState.elevateHeroBadgesInOverlay(item.id),
                                    onClick = {
                                        if (isSelectionMode) {
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            viewModel.toggleTrashSelection(item)
                                        } else {
                                            viewModel.showTrashMediaOverlay(
                                                selectedIndex = trashedItems.indexOf(item),
                                                selectedItemId = item.id,
                                                selectedItem = item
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
            contentOffsetIndex = 1,
            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.DAY_LEFT_JUMPING,
            topPadding = if (contentTopPx != null && firstHeaderTopPx != null) {
                with(density) { (firstHeaderTopPx!! - contentTopPx!!).coerceAtLeast(0f).toDp() }
            } else {
                0.dp
            },
            dayLeftGroups = dayLeftGroupsForScrollbar,
            coroutineScope = coroutineScope,
            isDarkTheme = isDarkTheme,
            onScrollbarVisibilityChanged = { visible ->
                viewModel.setScrollbarVisible(visible)
            },
            onOverlayTextChanged = { text ->
                scrollbarOverlayText = text
                showScrollbarOverlay = text.isNotEmpty()
            }
        )
        
        // Selection Top Bar - overlay above navigation bar
        com.prantiux.pixelgallery.ui.components.SelectionCountBar(
            isVisible = (isSelectionMode || deleteSuccessMessage != null || restoreSuccessMessage != null) && !isDeleteConfirmationActive && !isRestoreConfirmationActive,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitTrashSelectionMode() },
            onSelectAll = { viewModel.selectAllTrashMedia() },
            successMessage = deleteSuccessMessage ?: restoreSuccessMessage,
            isRecycleBin = true,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = effectiveSelectionPadding) // No gap - connects directly to nav bar
        )
        
        com.prantiux.pixelgallery.ui.components.ExpressiveSubHeader(
            title = stringResource(R.string.recycle_bin),
            subtitle = if (trashedItems.isNotEmpty()) "${trashedItems.size} ${if (trashedItems.size == 1) "item" else "items"}" else null,
            onNavigateBack = onNavigateBack,
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                if (trashedItems.isNotEmpty() && !isSelectionMode) {
                    IconButton(
                        onClick = { showEmptyBinDialog = true }
                    ) {
                        FontIcon(
                            unicode = FontIcons.DeleteForever,
                            contentDescription = stringResource(R.string.empty_bin),
                            tint = MaterialTheme.colorScheme.error,
                            size = 24.sp
                        )
                    }
                }
            }
        )

        ExpressiveConfirmationDialog(
            visible = showEmptyBinDialog,
            title = stringResource(R.string.empty_bin_dialog_title),
            subtitle = stringResource(R.string.empty_bin_dialog_message),
            confirmText = stringResource(R.string.empty_bin_confirm),
            confirmButtonColor = MaterialTheme.colorScheme.error,
            confirmTextColor = MaterialTheme.colorScheme.onError,
            iconUnicode = FontIcons.DeleteForever,
            iconTint = MaterialTheme.colorScheme.error,
            onConfirm = {
                showEmptyBinDialog = false
                viewModel.emptyRecycleBin(context, skipConfirmation = true)
            },
            onDismiss = { showEmptyBinDialog = false }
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

