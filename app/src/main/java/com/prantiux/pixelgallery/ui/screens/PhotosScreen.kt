package com.prantiux.pixelgallery.ui.screens

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.provider.MediaStore
import androidx.activity.compose.BackHandler

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.prantiux.pixelgallery.R
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.BuildConfig
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.viewmodel.SortMode
import com.prantiux.pixelgallery.ui.components.SelectionCountBar
import com.prantiux.pixelgallery.ui.components.UnifiedScrollbar
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import com.prantiux.pixelgallery.ui.components.PermissionRequestScreen
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.prantiux.pixelgallery.model.MediaGridItem
import com.prantiux.pixelgallery.ui.utils.GridOverlayScrollSyncEffect
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import com.prantiux.pixelgallery.ui.utils.gridHeroSharedKey
import com.prantiux.pixelgallery.ui.utils.pinchToResizeGrid
import com.prantiux.pixelgallery.ui.utils.rememberGridHeroLaunchState

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhotosScreen(
    viewModel: MediaViewModel,
    onNavigateToSettings: () -> Unit = {},
    isActiveTab: Boolean = true
) {
    val context = LocalContext.current
    // ROOM-FIRST: Observe pagedMediaFlow
    val pagedMedia = viewModel.pagedMediaFlow.collectAsLazyPagingItems()
    val isLoading by viewModel.isLoading.collectAsState()
    
    val settingsDataStore = remember(context) { com.prantiux.pixelgallery.data.SettingsDataStore(context) }
    val stickyDateHeaders by settingsDataStore.stickyDateHeadersFlow.collectAsState(initial = true)
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )

    val permissions = remember { com.prantiux.pixelgallery.ui.utils.PermissionUtils.getRequiredMediaPermissions() }


    val permissionsState = rememberMultiplePermissionsState(permissions)
    val isPermissionGranted = com.prantiux.pixelgallery.ui.utils.PermissionUtils.isMediaPermissionGranted(permissionsState)
    val hasPartialAccess = com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasPartialMediaAccess(permissionsState)

    LaunchedEffect(isPermissionGranted) {
        viewModel.setMediaPermissionsGranted(isPermissionGranted, context)
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        // ROOM-FIRST: No manual refresh needed - Room flows are reactive
        // ContentObserver will trigger MediaStore sync automatically when media changes
    }

    if (isPermissionGranted) {
        PhotosContent(
            pagedMedia = pagedMedia,
            isLoading = isLoading,
            viewModel = viewModel,
            navBarStyle = navBarStyle,
            hasPartialAccess = hasPartialAccess,
            onManagePartialAccess = { permissionsState.launchMultiplePermissionRequest() },
            onNavigateToSettings = onNavigateToSettings,
            isActiveTab = isActiveTab
        )
    } else {
        PermissionRequestScreen(
            onRequestPermission = {
                permissionsState.launchMultiplePermissionRequest()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PhotosContent(
    pagedMedia: androidx.paging.compose.LazyPagingItems<MediaGridItem>,
    isLoading: Boolean,
    viewModel: MediaViewModel,
    navBarStyle: com.prantiux.pixelgallery.data.NavBarStyle,
    hasPartialAccess: Boolean = false,
    onManagePartialAccess: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    isActiveTab: Boolean = true
) {
    val context = LocalContext.current
    val settingsDataStore = remember { com.prantiux.pixelgallery.data.SettingsDataStore(context) }
    val overlayState by viewModel.overlayState.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
    val scrollbarVisible by viewModel.scrollbarVisible.collectAsState()
    val scrollbarMonth by viewModel.scrollbarMonth.collectAsState()
    val gridType by viewModel.gridType.collectAsState()
    val pinchGestureEnabled by viewModel.pinchGestureEnabled.collectAsState()
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
    val stickyDateHeaders by settingsDataStore.stickyDateHeadersFlow.collectAsState(initial = true)
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    val fullySelectedDateGroups by viewModel.fullySelectedDateGroups.collectAsState()
    val favoriteIds by viewModel.favoriteIdsSetFlow.collectAsState()
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current


    val gridState = rememberLazyGridState()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val density = LocalDensity.current
    var contentTopPx by remember { mutableStateOf<Float?>(null) }
    var firstHeaderTopPx by remember { mutableStateOf<Float?>(null) }

    // Scrollbar state for overlay
    var scrollbarOverlayText by remember { mutableStateOf("") }
    var showScrollbarOverlay by remember { mutableStateOf(false) }
    
    // Track if initial load is complete - only show loader on FIRST load after permission grant
    // Initialize based on whether we already have data
    var hasLoadedOnce by remember { mutableStateOf(pagedMedia.itemCount > 0) }
    var previousIsLoading by remember { mutableStateOf(isLoading) }
    
    LaunchedEffect(isLoading) {
        // Only set hasLoadedOnce when isLoading transitions from true -> false
        // AND we have media items
        // AND hasLoadedOnce is still false
        if (previousIsLoading && !isLoading && !hasLoadedOnce) {
            if (pagedMedia.itemCount > 0) {
                hasLoadedOnce = true
            }
        }
        
        // Update previous state for next comparison
        previousIsLoading = isLoading
    }
    
    // Show loading when refreshing/syncing AND grid is empty
    val showLoading = (isLoading || pagedMedia.loadState.refresh is androidx.paging.LoadState.Loading) && pagedMedia.itemCount == 0
    
    // Create index map for O(1) lookups instead of O(n) indexOf()
    // Note: With paging, a simple map is not sufficient without full list observation,
    // which is not how Paging3 works. The indexMap is omitted here as it's not feasible.

    // Determine column count and exact tile size once per grid configuration
    val columnCount = when (gridType) {
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_3 -> 3
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_4 -> 4
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_6 -> 6
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_9 -> 9
    }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val tileWidthDp = remember(columnCount, screenWidthDp) {
        ((screenWidthDp.dp - 2.dp * (columnCount + 1)) / columnCount).coerceAtLeast(32.dp)
    }

    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = isSelectionMode,
        autoPlayEnabled = autoPlayGridVideos && isActiveTab,
        itemCount = pagedMedia.itemCount + 1,
        getItemIsVideo = { index ->
            val pagingIndex = index - 1
            if (pagingIndex in 0 until pagedMedia.itemCount) {
                val gridItem = pagedMedia.peek(pagingIndex)
                gridItem is com.prantiux.pixelgallery.model.MediaGridItem.Media && gridItem.mediaItem.isVideo
            } else false
        },
        getItemId = { index ->
            val pagingIndex = index - 1
            if (pagingIndex in 0 until pagedMedia.itemCount) {
                (pagedMedia.peek(pagingIndex) as? com.prantiux.pixelgallery.model.MediaGridItem.Media)?.mediaItem?.id
            } else null
        }
    )
    val playingMediaId = autoPlayState.playingMediaId

    // Scrollbar date groups & O(log G) lookup
    val dateGroupsForScrollbar by viewModel.photosDateGroups.collectAsState()
    val dateGroupLookup = remember(dateGroupsForScrollbar) {
        com.prantiux.pixelgallery.ui.utils.DateGroupIndexLookup(dateGroupsForScrollbar, contentOffsetIndex = 0)
    }

    // Floating Settings button tracking on upward scroll:
    // Reveals after slight upward scroll below the latest date header, then hides before
    // the Photos header enters so the original header icon scrolls cleanly into view later.
    val topInsetPx = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(density).toFloat() }.toInt()
    val stickyThresholdPx = topInsetPx - with(density) { 32.dp.toPx() }.toInt()
    val hasDateHeaders = sortMode == SortMode.DATE_DESC || sortMode == SortMode.DATE_ASC
    val headerRevealThresholdPx = if (hasDateHeaders) stickyThresholdPx else topInsetPx
    var showFloatingOnUpwardScroll by remember { mutableStateOf(false) }

    val isPastHeaderDock by remember(gridState, headerRevealThresholdPx) {
        derivedStateOf {
            val visibleItems = gridState.layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                false
            } else {
                val latestDateItem = visibleItems.firstOrNull { it.index == 1 }
                val headerItem = visibleItems.firstOrNull { it.index == 0 }
                when {
                    latestDateItem != null -> latestDateItem.offset.y < headerRevealThresholdPx
                    headerItem != null -> headerItem.offset.y + headerItem.size.height < headerRevealThresholdPx
                    else -> gridState.firstVisibleItemIndex > 1
                }
            }
        }
    }

    LaunchedEffect(isPastHeaderDock) {
        if (!isPastHeaderDock) {
            showFloatingOnUpwardScroll = false
        }
    }

    val floatingSettingsNestedScroll = remember(density, isActiveTab) {
        val showThresholdPx = with(density) { 20.dp.toPx() }
        val hideThresholdPx = with(density) { 24.dp.toPx() }
        object : NestedScrollConnection {
            private var upwardAcc = 0f
            private var downwardAcc = 0f

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (!isActiveTab || isSelectionMode || showScrollbarOverlay) {
                    upwardAcc = 0f
                    downwardAcc = 0f
                    return Offset.Zero
                }
                val dy = consumed.y
                if (kotlin.math.abs(dy) < 1.5f) return Offset.Zero

                if (dy > 0f) {
                    // Consumed +Y = finger moving down = scrolling UP toward newer photos / header
                    if (isPastHeaderDock) {
                        upwardAcc += dy
                        downwardAcc = 0f
                        if (upwardAcc >= showThresholdPx) {
                            showFloatingOnUpwardScroll = true
                        }
                    } else {
                        upwardAcc = 0f
                        downwardAcc = 0f
                        showFloatingOnUpwardScroll = false
                    }
                } else {
                    // Consumed -Y = finger moving up = scrolling DOWN through timeline
                    downwardAcc += -dy
                    upwardAcc = 0f
                    if (downwardAcc >= hideThresholdPx) {
                        showFloatingOnUpwardScroll = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    // Calculate Sticky Header State using O(log G) dateGroupLookup

    val stickyHeaderInfo by remember(
        gridState,
        dateGroupLookup,
        topInsetPx,
        stickyThresholdPx,
        columnCount,
        stickyDateHeaders
    ) {
        derivedStateOf {
            if (!stickyDateHeaders || dateGroupLookup.groupCount == 0) return@derivedStateOf null

            val visibleItems = gridState.layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) return@derivedStateOf null

            val topItem = visibleItems.firstOrNull { it.offset.y + it.size.height >= stickyThresholdPx }
                ?: visibleItems.first()
            if (topItem.index == 0) return@derivedStateOf null

            val topPagingIdx = (topItem.index - 1).coerceAtLeast(0)
            var groupIdx = dateGroupLookup.getOwningGroupIndex(topPagingIdx)
            if (groupIdx < 0) return@derivedStateOf null

            val headerLayoutIndex = dateGroupLookup.headerIndexAt(groupIdx) + 1
            val visibleHeader = visibleItems.firstOrNull { it.index == headerLayoutIndex }
            if (visibleHeader != null && visibleHeader.offset.y > stickyThresholdPx) {
                groupIdx -= 1
            }
            if (groupIdx < 0) return@derivedStateOf null

            // Hide sticky header if this group fits on a single row
            if (dateGroupLookup.itemCountAt(groupIdx) <= columnCount) {
                return@derivedStateOf null
            }

            val activeHeader = MediaGridItem.Header(
                displayDate = dateGroupLookup.displayDateAt(groupIdx),
                dateGroupKey = dateGroupLookup.dateKeyAt(groupIdx)
            )

            var pushUpOffset = 0
            if (groupIdx + 1 < dateGroupLookup.groupCount) {
                val nextHeaderLayoutIndex = dateGroupLookup.headerIndexAt(groupIdx + 1) + 1
                val nextVisibleHeader = visibleItems.firstOrNull {
                    it.index == nextHeaderLayoutIndex && it.offset.y > stickyThresholdPx
                }
                if (nextVisibleHeader != null) {
                    val headerHeight = nextVisibleHeader.size.height
                    val extraThreshold = (75f * density.density).toInt()
                    val threshold = stickyThresholdPx + headerHeight + extraThreshold
                    if (nextVisibleHeader.offset.y <= threshold) {
                        pushUpOffset = nextVisibleHeader.offset.y - threshold
                    }
                }
            }

            Pair(activeHeader, pushUpOffset)
        }
    }

    val activeStickyHeaderKey by remember {
        derivedStateOf { stickyHeaderInfo?.first?.dateGroupKey }
    }
    val navBarHeight = calculateNavBarPadding()

    // Reuse shared grid hero launch & offscreen scroll sync helpers
    val isPhotosOverlayVisible = overlayState.isVisible && overlayState.mediaType == "photos"
    val heroLaunchState = rememberGridHeroLaunchState(
        overlayState = overlayState,
        isMatchingOverlay = isPhotosOverlayVisible
    )
    val navBarPx = with(density) { navBarHeight.toPx() }.toInt()
    GridOverlayScrollSyncEffect(
        isMatchingOverlay = isPhotosOverlayVisible,
        overlayState = overlayState,
        pagedItems = pagedMedia,
        gridState = gridState,
        dateGroupLookup = dateGroupLookup,
        hasDateHeaders = hasDateHeaders,
        headerItemCount = 1,
        topClearancePx = topInsetPx,
        bottomClearancePx = navBarPx
    )
    
    // Add BackHandler to exit selection mode on back press
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // Content area with grid
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color = MaterialTheme.colorScheme.surface)
                .onGloballyPositioned { coords ->
                    if (contentTopPx == null) {
                        contentTopPx = coords.positionInRoot().y
                    }
                }
        ) {
            // Material 3 Expressive: Show LoadingIndicator ONLY on FIRST load after permission grant
            // Never show on subsequent navigations to prevent UI jank
            // Show loading FIRST, only show "no media" after loading completes
            if (showLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                                        .changes
                                        .forEach { it.consume() }
                                }
                            }
                        }
                ) {
                    com.prantiux.pixelgallery.ui.components.PhotosTabHeader(
                        title = stringResource(R.string.photos),
                        onSettingsClick = onNavigateToSettings,
                        modifier = Modifier.fillMaxWidth(),
                        setStatusBarEnabled = isActiveTab
                    )
                    if (hasPartialAccess) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = stringResource(com.prantiux.pixelgallery.R.string.permission_denied_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onManagePartialAccess) {
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator()
                    }
                }
            } else if (pagedMedia.itemCount == 0) {
                // Keep Settings icon accessible and block clicks from bleeding through to background tabs
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                                        .changes
                                        .forEach { it.consume() }
                                }
                            }
                        }
                ) {
                    com.prantiux.pixelgallery.ui.components.PhotosTabHeader(
                        title = stringResource(R.string.photos),
                        onSettingsClick = onNavigateToSettings,
                        modifier = Modifier.fillMaxWidth(),
                        setStatusBarEnabled = isActiveTab
                    )
                    if (hasPartialAccess) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = stringResource(com.prantiux.pixelgallery.R.string.permission_denied_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onManagePartialAccess) {
                                    Text(
                                        text = "Manage",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        PremiumEmptyState(
                            icon = FontIcons.Image,
                            title = stringResource(R.string.empty_photos_title),
                            subtitle = stringResource(R.string.empty_photos_subtitle),
                            variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.PHOTOS
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
    flingBehavior = rememberExpressiveFlingBehavior(),
                        columns = GridCells.Fixed(columnCount),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(floatingSettingsNestedScroll)
                            .pinchToResizeGrid(
                                enabled = pinchGestureEnabled && !isSelectionMode,
                                currentGridType = gridType,
                                onGridTypeChange = { viewModel.setGridType(it) }
                            )
                            .let {
                                val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
                                LaunchedEffect(isSelectionMode) {
                                    if (!isSelectionMode) return@LaunchedEffect
                                    snapshotFlow { autoScrollSpeed.floatValue != 0f }.collect { scrolling ->
                                        if (scrolling) {
                                            var lastNanos = 0L
                                            while (isActive && autoScrollSpeed.floatValue != 0f) {
                                                withFrameNanos { frameNanos ->
                                                    val deltaScale = if (lastNanos == 0L) 1f else ((frameNanos - lastNanos) / 16_666_666f).coerceIn(0.25f, 3f)
                                                    lastNanos = frameNanos
                                                    gridState.dispatchRawDelta(autoScrollSpeed.floatValue * deltaScale)
                                                }
                                            }
                                        }
                                    }
                                }
                                it.dragToSelect(
                                    gridState = gridState,
                                    isSelectionMode = isSelectionMode,
                                    selectedItems = selectedItems,
                                    onEnterSelectionMode = { id -> viewModel.enterSelectionMode(id) },
                                    onSelectionChange = { newSelection -> viewModel.setSelectedItems(newSelection) },
                                    getItemIdAtLayoutIndex = { layoutIndex ->
                                        val pagingIndex = layoutIndex - 1 // offset for PhotosTabHeader
                                        if (pagingIndex >= 0 && pagingIndex < pagedMedia.itemCount) {
                                            val item = pagedMedia.peek(pagingIndex)
                                            if (item is com.prantiux.pixelgallery.model.MediaGridItem.Media) item.mediaItem.id else null
                                        } else null
                                    },
                                    haptic = haptic,
                                    autoScrollSpeed = autoScrollSpeed
                                )
                            },
                        contentPadding = PaddingValues(
                            bottom = navBarHeight + 2.dp,
                            start = 2.dp,
                            end = 2.dp,
                            top = 0.dp // No top padding - app bar is above grid now
                        ),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        
                        item(key = "photos_header", contentType = "header_banner", span = { GridItemSpan(maxLineSpan) }) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                com.prantiux.pixelgallery.ui.components.PhotosTabHeader(
                                    title = stringResource(R.string.photos),
                                    onSettingsClick = onNavigateToSettings,
                                    modifier = Modifier.fillMaxWidth(),
                                    setStatusBarEnabled = isActiveTab
                                )
                                if (hasPartialAccess) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = stringResource(com.prantiux.pixelgallery.R.string.permission_denied_notice),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = onManagePartialAccess) {
                                                Text(
                                                    text = "Manage",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(
                            count = pagedMedia.itemCount,
                            key = pagedMedia.itemKey { item ->
                                when (item) {
                                    is MediaGridItem.Header -> "header_${item.dateGroupKey}"
                                    is MediaGridItem.Media -> item.mediaItem.id
                                }
                            },
                            contentType = { index ->
                                if (pagedMedia.peek(index) is MediaGridItem.Header) 0 else 1
                            },
                            span = { index ->
                                val item = pagedMedia.peek(index)
                                if (item is MediaGridItem.Header) {
                                    GridItemSpan(columnCount)
                                } else {
                                    GridItemSpan(1)
                                }
                            }
                        ) { index ->
                            val item = pagedMedia[index]
                            
                            if (item != null) {
                                when (item) {
                                    is MediaGridItem.Header -> {
                                        val isDay = gridType.isDay
                                        val isCurrentlySticky = activeStickyHeaderKey == item.dateGroupKey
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
                                                .padding(start = 8.dp, top = 32.dp, bottom = 8.dp, end = 8.dp)
                                                .alpha(if (isCurrentlySticky) 0f else 1f)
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
                                            // Date text
                                            Text(
                                                text = item.displayDate,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            
                                            // Always reserve space for checkbox to prevent layout shift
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
                                        val localPos = dateGroupLookup.getLocalPosition(index)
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
                                        val attachSharedHero = heroLaunchState.attachSharedHero(mediaItem.id)
                                        MediaThumbnail(
                                            item = if ((mediaItem.id in favoriteIds) != mediaItem.isFavorite) {
                                                mediaItem.copy(isFavorite = mediaItem.id in favoriteIds)
                                            } else {
                                                mediaItem
                                            },
                                            isSelected = isSelected,
                                            isSelectionMode = isSelectionMode,
                                            shape = gridShape,
                                            badgeType = badgeType,
                                            badgeEnabled = badgeEnabled,
                                            thumbnailQuality = thumbnailQuality,
                                            thumbnailSizeDp = tileWidthDp,
                                            sharedElementKey = if (attachSharedHero) gridHeroSharedKey("photos", "all", mediaItem.id) else null,
                                            isSharedElementVisible = heroLaunchState.isSharedElementVisible(mediaItem.id),
                                            isHiddenForOverlay = heroLaunchState.isHiddenForOverlay(mediaItem.id),
                                            areTileBadgesHidden = heroLaunchState.isHeroBadgesHidden(mediaItem.id),
                                            elevateTileBadgesInOverlay = heroLaunchState.elevateHeroBadgesInOverlay(mediaItem.id),
                                            isPlaying = (playingMediaId == mediaItem.id),
                                            onVideoPlaybackComplete = {
                                                autoPlayState.onPlaybackComplete(mediaItem.id)
                                            },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                    viewModel.toggleSelection(mediaItem.id)
                                                } else {
                                                    viewModel.showMediaOverlayWithItem(
                                                        mediaType = "photos",
                                                        albumId = "all",
                                                        item = if ((mediaItem.id in favoriteIds) != mediaItem.isFavorite) {
                                                            mediaItem.copy(isFavorite = mediaItem.id in favoriteIds)
                                                        } else {
                                                            mediaItem
                                                        }
                                                    )
                                                }
                                            },
                                            onLongClick = null,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                }
            }
            
            // Top Status Bar Gradient (drawn under the sticky header)
            com.prantiux.pixelgallery.ui.components.TopStatusBarGradient(
                modifier = Modifier.align(Alignment.TopCenter)
            )
            
            // Sticky Header Overlay positioned via graphicsLayer (zero measure/layout overhead)
            val currentStickyHeaderInfo = stickyHeaderInfo
            if (currentStickyHeaderInfo != null) {
                val (header, pushUpOffset) = currentStickyHeaderInfo
                val totalOffsetY = stickyThresholdPx + pushUpOffset
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = totalOffsetY.toFloat() }
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) {
                            if (isSelectionMode) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                viewModel.selectAllInDateGroup(header.dateGroupKey, gridType.isDay)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, top = 32.dp, bottom = 8.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = header.displayDate,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelectionMode) {
                                val isFullySelected = fullySelectedDateGroups.contains(header.dateGroupKey)
                                com.prantiux.pixelgallery.ui.components.SelectionCheckmark(
                                    isSelected = isFullySelected
                                )
                            }
                        }
                    }
                }
            }
            
            // Unified Scrollbar Component - overlaid on grid
            com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
                modifier = Modifier.align(Alignment.TopEnd),
                gridState = gridState,
                targetScrollOffset = -stickyThresholdPx,
                contentOffsetIndex = 1,
                mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.DATE_JUMPING,
                topPadding = if (contentTopPx != null && firstHeaderTopPx != null) {
                    with(density) { (firstHeaderTopPx!! - contentTopPx!!).coerceAtLeast(0f).toDp() }
                } else {
                    0.dp
                },
                dateGroups = dateGroupsForScrollbar,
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

            // Floating Settings icon: reveals on slight upward scroll, hides cleanly when latest date hits top
            val shouldShowFloatingSettings = showFloatingOnUpwardScroll &&
                isPastHeaderDock &&
                !isSelectionMode &&
                !showScrollbarOverlay &&
                isActiveTab

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(top = 12.dp, end = 20.dp)
                    .size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = shouldShowFloatingSettings,
                    enter = fadeIn(animationSpec = tween(180)) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = tween(180)
                    ),
                    exit = fadeOut(animationSpec = tween(150)) + scaleOut(
                        targetScale = 0.88f,
                        animationSpec = tween(150)
                    )
                ) {
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                                .copy(alpha = 0.4f)
                                .compositeOver(MaterialTheme.colorScheme.surface),
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                com.prantiux.pixelgallery.ui.icons.FontIcon(
                                    unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    size = 22.sp
                                )
                            }
                        }
                    }
                }
            }
            
            // Selection Top Bar - overlay above navigation bar
            val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
            com.prantiux.pixelgallery.ui.components.SelectionCountBar(
                isVisible = (isSelectionMode || deleteSuccessMessage != null) && !isDeleteConfirmationActive,
                selectedCount = selectedItems.size,
                navBarStyle = navBarStyle,
                onCancelSelection = { viewModel.exitSelectionMode() },
                onSelectAll = { viewModel.selectAllMedia() },
                successMessage = deleteSuccessMessage,
                view = view,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBarHeight) // No gap - connects directly to nav bar
            )
        }
    }
}
