@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.prantiux.pixelgallery.ui.screens

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.toShape
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.launch
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.Brush
import coil.compose.AsyncImage
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.ui.utils.ListGridOverlayScrollSyncEffect
import com.prantiux.pixelgallery.ui.utils.rememberGridHeroLaunchState
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.shimmerEffect
import com.prantiux.pixelgallery.search.SearchEngine
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
import com.prantiux.pixelgallery.model.Album
import com.prantiux.pixelgallery.ui.components.SelectionCountBar
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.prantiux.pixelgallery.ui.components.UnifiedScrollbar
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.SetStatusBarColor
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: MediaViewModel, 
    navController: androidx.navigation.NavController,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    isActiveTab: Boolean = true
) {
    SetStatusBarColor(MaterialTheme.colorScheme.surface, enabled = isActiveTab)
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    // ROOM-FIRST: Use Room flows for base media lists
    val isLoading by viewModel.isLoading.collectAsState()
    val overlayState by viewModel.overlayState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    
    // Derived values for backward compatibility in the rest of the file
    val searchResults = remember(searchState) {
        when (searchState) {
            is com.prantiux.pixelgallery.viewmodel.SearchState.Success -> (searchState as com.prantiux.pixelgallery.viewmodel.SearchState.Success).results
            else -> SearchEngine.SearchResult(emptyList(), emptyList(), searchQuery)
        }
    }
    
    val showLoadingIndicator = searchState is com.prantiux.pixelgallery.viewmodel.SearchState.Loading
    val isSearchEmpty = searchState is com.prantiux.pixelgallery.viewmodel.SearchState.Empty
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    val favoriteAlbums by settingsDataStore.favoriteAlbumsFlow.collectAsState(initial = emptySet())
    val hiddenAlbums by settingsDataStore.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val allAlbums by viewModel.allAlbumsFlow.collectAsState()
    val excludedFromPhotos by viewModel.excludedFromPhotos.collectAsState()
    val exitingIds by viewModel.pendingVisibilityExitIds.collectAsState()
    
    // SearchBar active state
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
    val view = LocalView.current
    
    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    // SearchBar active state
    val isSearchBarActive by viewModel.isSearchBarActive.collectAsState()
    val searchFocusRequestId by viewModel.searchFocusRequestId.collectAsState()
    val searchFocusRequester = remember { FocusRequester() }
    var handledFocusRequestId by remember { mutableLongStateOf(0L) }

    LaunchedEffect(searchFocusRequestId, isActiveTab) {
        if (isActiveTab && searchFocusRequestId > handledFocusRequestId) {
            handledFocusRequestId = searchFocusRequestId
            // Allow tab transition and DockedSearchBar attachment to settle before focusing
            delay(60)
            try {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
            }
        }
    }
    
    // Search filter state
    var selectedFilter by remember { mutableStateOf("All") }
    val filterOptions = listOf("All", "Albums", "Images and Videos", "Images", "Videos")
    var albumActionsSheet by remember { mutableStateOf<Album?>(null) }

    val filteredMedia = remember(searchResults.matchedMedia, selectedFilter) {
        when (selectedFilter) {
            "All", "Images and Videos" -> searchResults.matchedMedia
            "Images" -> searchResults.matchedMedia.filter { !it.isVideo }
            "Videos" -> searchResults.matchedMedia.filter { it.isVideo }
            else -> emptyList()
        }
    }
    
    // Get real recent searches from DataStore
    val recentSearches by viewModel.recentSearches.collectAsState()
    
    // Smart albums & ML indexing state
    var smartAlbums by remember { mutableStateOf<List<Album>>(emptyList()) }
    var smartAlbumsLoaded by remember { mutableStateOf(false) }
    val smartAlbumThumbnailCache = viewModel.smartAlbumThumbnailCache
    val isLabelingInProgress by viewModel.isLabelingInProgress.collectAsState()
    val labelingProgress by viewModel.labelingProgress.collectAsState()
    val indexingStatus by viewModel.indexingStatus.collectAsState()
    val smartAlbumsRevision by viewModel.smartAlbumsRevision.collectAsState()

    val indexingProcessed = maxOf(labelingProgress?.first ?: 0, indexingStatus.first)
    val indexingTotal = maxOf(labelingProgress?.second ?: 0, indexingStatus.second)
    val isIndexingActive = isLabelingInProgress || (indexingTotal > 0 && indexingProcessed < indexingTotal)
    val isHalfOrDone = !isIndexingActive || indexingTotal == 0 || (indexingProcessed * 2 >= indexingTotal)

    LaunchedEffect(isActiveTab, isLoading, isLabelingInProgress, indexingProcessed / 25, smartAlbumsRevision) {
        if (isActiveTab) {
            viewModel.refreshIndexingStatus()
        }
    }

    // Hold Smart Albums until indexing reaches at least 50% or completes; refresh live on revisions
    LaunchedEffect(isLoading, isHalfOrDone, isIndexingActive, hiddenAlbums, smartAlbumsRevision) {
        if (!isLoading) {
            if (isHalfOrDone) {
                smartAlbums = SmartAlbumGenerator.generateSmartAlbums(context, hiddenAlbums)
            } else {
                smartAlbums = emptyList()
            }
            smartAlbumsLoaded = true
            viewModel.loadTopMlLabels()
        }
    }
    
    // Animated values for search bar shape
    val bottomCornerRadius by animateDpAsState(
        targetValue = if (isSearchBarActive || searchQuery.isNotBlank()) 8.dp else 24.dp,
        animationSpec = tween(300),
        label = "SearchBarBottomCornerRadius"
    )
    
    val topMlLabels by viewModel.topMlLabels.collectAsState()
    
    val quickFilters = remember(topMlLabels) { 
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()
        val types = listOf("Videos", "Screenshots", "Favourites", "Selfies")
        val dates = listOf("Today", "This Month", "Last Month", currentYear)
        val ml = topMlLabels.map { label -> label.replaceFirstChar { it.uppercase() } }
        (types + dates + ml).distinct()
    }

    val navBarHeight = calculateNavBarPadding()
    val showSearchCards = isSearchBarActive && searchQuery.isBlank()
    val showFilterCard = searchQuery.isNotBlank()
    var isSmartAlbumsExpanded by remember { mutableStateOf(false) }
    
    val headerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    
    Box(modifier = Modifier.fillMaxSize()) {

        // Gradient background layer - covers search bar area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            headerColor,
                            headerColor.copy(alpha = 0.3f),
                            headerColor.copy(alpha = 0.1f),
                            headerColor.copy(alpha = 0.05f)
                        )
                    )
                )
                .pointerInput(Unit) {
                    detectTapGestures { /* Consume tap to prevent color changes */ }
                }
        )
        
        val headerDensity = LocalDensity.current
        val statusBarsIgnoringTopDp = with(headerDensity) { WindowInsets.statusBarsIgnoringVisibility.getTop(headerDensity).toDp() }
        Column(modifier = Modifier.fillMaxSize()) {
        // Search Bar Header with Animated Cards
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusBarsIgnoringTopDp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Material 3 DockedSearchBar with animated shape
            DockedSearchBar(
                inputField = {
                    SearchBarDefaults.InputField(
                        query = searchQuery,
                        onQueryChange = { viewModel.setSearchQuery(it) },
                        onSearch = {
                            if (searchQuery.isNotBlank()) {
                                viewModel.addRecentSearch(searchQuery.trim())
                            }
                            viewModel.setSearchBarActive(false)
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        },
                        expanded = isSearchBarActive,
                        onExpandedChange = { viewModel.setSearchBarActive(it) },
                        modifier = Modifier.focusRequester(searchFocusRequester),
                        placeholder = { Text("Search your photos") },
                        leadingIcon = {
                            if (isSearchBarActive) {
                                IconButton(onClick = {
                                    // Clear search and close search bar
                                    if (searchQuery.isNotEmpty()) {
                                        viewModel.clearSearchQuery()
                                        selectedFilter = "All"
                                    }
                                    viewModel.setSearchBarActive(false)
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }) {
                                    FontIcon(
                                        unicode = FontIcons.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            } else {
                                FontIcon(
                                    unicode = FontIcons.Search,
                                    contentDescription = "Search"
                                )
                            }
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = {
                                    viewModel.clearSearchQuery()
                                    selectedFilter = "All"
                                }) {
                                    FontIcon(unicode = FontIcons.Clear, contentDescription = "Clear")
                                }
                            }
                        }
                    )
                },
                expanded = isSearchBarActive,
                onExpandedChange = { viewModel.setSearchBarActive(it) },
                shape = RoundedCornerShape(
                    topStart = 24.dp,
                    topEnd = 24.dp,
                    bottomStart = bottomCornerRadius,
                    bottomEnd = bottomCornerRadius
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 56.dp)
            ) {}
            
            AnimatedVisibility(
                visible = showSearchCards && recentSearches.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        shape = RoundedCornerShape(
                            topStart = 8.dp,
                            topEnd = 8.dp,
                            bottomStart = 8.dp,
                            bottomEnd = 8.dp
                        ),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        LazyColumn(
    flingBehavior = rememberExpressiveFlingBehavior(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Recent searches",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(
                                        onClick = { viewModel.clearRecentSearches() },
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text(
                                            text = "Clear all",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            item {
                                val recentSlice = remember(recentSearches) { recentSearches.take(10) }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(recentSlice.size, key = { recentSlice[it] }) { index ->
                                        val search = recentSlice[index]
                                        RecentSearchPill(
                                            text = search,
                                            onClick = {
                                                viewModel.setSearchQuery(search)
                                                viewModel.addRecentSearch(search)
                                                viewModel.setSearchBarActive(false)
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                            },
                                            onDelete = {
                                                viewModel.removeRecentSearch(search)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showSearchCards,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(
                            topStart = 8.dp,
                            topEnd = 8.dp,
                            bottomStart = 24.dp,
                            bottomEnd = 24.dp
                        ),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        LazyColumn(
    flingBehavior = rememberExpressiveFlingBehavior(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            item {
                                Text(
                                    text = "Suggestions",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            item {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    quickFilters.forEach { filterText ->
                                        // Simple pill shape like recent searches - text only, no icon, no delete
                                        Surface(
                                            modifier = Modifier
                                                .wrapContentWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable {
                                                    viewModel.setSearchQuery(filterText.lowercase())
                                                    viewModel.addRecentSearch(filterText)
                                                    viewModel.setSearchBarActive(false)
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                },
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                            tonalElevation = 1.dp
                                        ) {
                                            Text(
                                                text = filterText,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }            
            // Filter Card - Animated In when typing
            AnimatedVisibility(
                visible = showFilterCard,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(
                            topStart = 8.dp,
                            topEnd = 8.dp,
                            bottomStart = 24.dp,
                            bottomEnd = 24.dp
                        ),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filterOptions.forEach { filter ->
                                val isSelected = selectedFilter == filter
                                Surface(
                                    modifier = Modifier
                                        .wrapContentWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { selectedFilter = filter },
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isSelected) 
                                        MaterialTheme.colorScheme.primaryContainer 
                                    else 
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    tonalElevation = if (isSelected) 2.dp else 1.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isSelected) {
                                            FontIcon(
                                                unicode = FontIcons.CheckCircle,
                                                contentDescription = null,
                                                size = 16.sp,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Text(
                                            text = filter,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) 
                                                MaterialTheme.colorScheme.onPrimaryContainer 
                                            else 
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        
        val emptyLazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
        val resultsGridState = rememberLazyGridState()

        // Main content area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                searchQuery.isBlank() && !isSearchBarActive -> {
                    // Empty state with quick filters and date shortcuts only
                    val lazyListState = emptyLazyListState
                    
                    // Track scrolling to save search
                    LaunchedEffect(lazyListState.isScrollInProgress) {
                        if (lazyListState.isScrollInProgress && searchQuery.isNotBlank()) {
                            viewModel.addRecentSearch(searchQuery.trim())
                        }
                    }
                    
                    val isLoadingSmartAlbums = isLoading || !smartAlbumsLoaded
                    val density = LocalDensity.current
                    var expandScrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                    val toggleSmartAlbumsExpanded: (Boolean) -> Unit = { fromBottomToggle ->
                        expandScrollJob?.cancel()
                        val nextExpanded = !isSmartAlbumsExpanded
                        isSmartAlbumsExpanded = nextExpanded
                        if (nextExpanded && fromBottomToggle) {
                            val extraChunks = ((smartAlbums.size - 6) + 2) / 3
                            val revealDistancePx = with(density) {
                                (extraChunks * 210f).coerceIn(220f, 440f).dp.toPx()
                            }
                            expandScrollJob = coroutineScope.launch {
                                // Let expandVertically settle before scrolling so rapid open/close taps never fight scroll.
                                delay(230)
                                if (isSmartAlbumsExpanded) {
                                    lazyListState.animateScrollBy(
                                        value = revealDistancePx,
                                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        }
                    }
                    val quickBrowseSlice = remember(quickFilters) { quickFilters.take(8) }
                    val applyQuickBrowseFilter: (String) -> Unit = remember {
                        { filterText ->
                            viewModel.setSearchQuery(filterText.lowercase())
                            viewModel.addRecentSearch(filterText)
                            viewModel.setSearchBarActive(false)
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    }

                    LazyColumn(
    flingBehavior = rememberExpressiveFlingBehavior(),
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 16.dp, bottom = navBarHeight + 16.dp)
                    ) {
                        // Smart Albums section - Horizontal Hero Layout
                        if (isLoadingSmartAlbums || smartAlbums.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SectionLabel("Suggested")
                                    AnimatedVisibility(
                                        visible = !isLoadingSmartAlbums && smartAlbums.size > 6 && isSmartAlbumsExpanded,
                                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
                                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f)
                                    ) {
                                        SmartAlbumsExpandPill(
                                            isExpanded = true,
                                            hiddenCount = (smartAlbums.size - 6).coerceAtLeast(0),
                                            compact = true,
                                            onClick = { toggleSmartAlbumsExpanded(false) }
                                        )
                                    }
                                }
                            }
                        }
                        
                        // Show loading state, expressive indexing/empty hero, or actual albums
                        item {
                            if (isLoadingSmartAlbums) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val dummyItems = List(6) { it }
                                    val chunked = dummyItems.chunked(3)
                                    val cardHeight = 240.dp
                                    
                                    chunked.forEachIndexed { index, chunk ->
                                        val isLeftLarge = index % 2 == 0
                                        if (chunk.size == 3) {
                                            Row(modifier = Modifier.fillMaxWidth().height(cardHeight), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                if (isLeftLarge) {
                                                    Box(modifier = Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                    }
                                                } else {
                                                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                    }
                                                    Box(modifier = Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                }
                                            }
                                        } else if (chunk.size == 2) {
                                            Row(modifier = Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                                Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                            }
                                        } else if (chunk.size == 1) {
                                            Box(modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(28.dp)).shimmerEffect())
                                        }
                                    }
                                }
                            } else if (smartAlbums.isEmpty()) {
                                com.prantiux.pixelgallery.ui.components.SearchIndexingHero(
                                    isIndexingActive = isIndexingActive,
                                    quickBrowseFilters = quickBrowseSlice,
                                    onQuickBrowseClick = applyQuickBrowseFilter
                                )
                            } else if (smartAlbums.isNotEmpty()) {
                                val chunked = remember(smartAlbums) { smartAlbums.chunked(3) }
                                val hiddenCount = (smartAlbums.size - 6).coerceAtLeast(0)
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val cardHeight = 240.dp
                                    
                                    val RenderChunk: @Composable (Int, List<Album>) -> Unit = { chunkIndex, chunk ->
                                        val isLeftLarge = chunkIndex % 2 == 0
                                        val baseIndex = chunkIndex * 3
                                        
                                        if (chunk.size == 3) {
                                            Row(modifier = Modifier.fillMaxWidth().height(cardHeight), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                if (isLeftLarge) {
                                                    Box(modifier = Modifier.weight(2f).fillMaxHeight()) {
                                                        SmartAlbumHeroCardWrapped(chunk[0], baseIndex, smartAlbumThumbnailCache, navController, isSmallCard = false)
                                                    }
                                                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { SmartAlbumHeroCardWrapped(chunk[1], baseIndex+1, smartAlbumThumbnailCache, navController, isSmallCard = true) }
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { SmartAlbumHeroCardWrapped(chunk[2], baseIndex+2, smartAlbumThumbnailCache, navController, isSmallCard = true) }
                                                    }
                                                } else {
                                                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { SmartAlbumHeroCardWrapped(chunk[0], baseIndex, smartAlbumThumbnailCache, navController, isSmallCard = true) }
                                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { SmartAlbumHeroCardWrapped(chunk[1], baseIndex+1, smartAlbumThumbnailCache, navController, isSmallCard = true) }
                                                    }
                                                    Box(modifier = Modifier.weight(2f).fillMaxHeight()) {
                                                        SmartAlbumHeroCardWrapped(chunk[2], baseIndex+2, smartAlbumThumbnailCache, navController, isSmallCard = false)
                                                    }
                                                }
                                            }
                                        } else if (chunk.size == 2) {
                                            Row(modifier = Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) { SmartAlbumHeroCardWrapped(chunk[0], baseIndex, smartAlbumThumbnailCache, navController, isSmallCard = false) }
                                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) { SmartAlbumHeroCardWrapped(chunk[1], baseIndex+1, smartAlbumThumbnailCache, navController, isSmallCard = false) }
                                            }
                                        } else if (chunk.size == 1) {
                                            Box(modifier = Modifier.fillMaxWidth().height(160.dp)) { SmartAlbumHeroCardWrapped(chunk[0], baseIndex, smartAlbumThumbnailCache, navController, isSmallCard = false) }
                                        }
                                    }
                                    
                                    // Visible chunks
                                    chunked.take(2).forEachIndexed { index, chunk ->
                                        RenderChunk(index, chunk)
                                    }
                                    
                                    // Hidden chunks with non-oscillating transition so clicks stay responsive
                                    if (chunked.size > 2) {
                                        AnimatedVisibility(
                                            visible = isSmartAlbumsExpanded,
                                            enter = expandVertically(
                                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                                            ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                                            exit = shrinkVertically(
                                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                                            ) + fadeOut(animationSpec = tween(durationMillis = 140))
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                chunked.drop(2).forEachIndexed { index, chunk ->
                                                    RenderChunk(index + 2, chunk)
                                                }
                                            }
                                        }
                                    }

                                    if (hiddenCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SmartAlbumsExpandPill(
                                                isExpanded = isSmartAlbumsExpanded,
                                                hiddenCount = hiddenCount,
                                                compact = false,
                                                onClick = { toggleSmartAlbumsExpanded(true) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                    }
                }
                searchQuery.isBlank() && isSearchBarActive -> {
                    // Search bar expanded with no query yet: show Recent/Suggestions above
                    // and tap-to-dismiss empty space below instead of "No matching" empty state.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    viewModel.setSearchBarActive(false)
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            }
                    )
                }
                // Material 3 Expressive: Skeletal Shimmer Loader matching results grid alignment & corners
                showLoadingIndicator && searchQuery.isNotBlank() && searchResults.matchedMedia.isEmpty() && searchResults.matchedAlbums.isEmpty() -> {
                    val skeletonCount = 24
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 0.dp, bottom = navBarHeight + 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = false
                    ) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(128.dp)
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .shimmerEffect()
                                )
                            }
                        }
                        items(skeletonCount) { index ->
                            val tileShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                index = index,
                                totalItems = skeletonCount,
                                columns = 3,
                                cornerType = cornerType
                            )
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(tileShape)
                                    .shimmerEffect()
                            )
                        }
                    }
                }
                searchQuery.isNotBlank() && isSearchEmpty -> {
                    PremiumEmptyState(
                        icon = FontIcons.SearchOff,
                        title = stringResource(R.string.empty_search_title),
                        subtitle = stringResource(R.string.empty_search_subtitle),
                        variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.SEARCH_NO_RESULTS,
                        actionLabel = "Clear search",
                        onActionClick = {
                            viewModel.clearSearchQuery()
                            selectedFilter = "All"
                        }
                    )
                }
                else -> {
                    // Show search results with filter applied
                    val gridState = resultsGridState
                    val coroutineScope = rememberCoroutineScope()
                    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
                    val density = LocalDensity.current
                    var contentTopPx by remember { mutableStateOf<Float?>(null) }
                    var albumsHeaderTopPx by remember { mutableStateOf<Float?>(null) }
                    var mediaHeaderTopPx by remember { mutableStateOf<Float?>(null) }

                    // Apply filter logic
                    val showAlbums = when (selectedFilter) {
                        "All", "Albums" -> true
                        else -> false
                    }
                    
                    val hasFilteredResults = filteredMedia.isNotEmpty() || (showAlbums && searchResults.matchedAlbums.isNotEmpty())
                    if (!hasFilteredResults && !showLoadingIndicator) {
                        PremiumEmptyState(
                            icon = FontIcons.SearchOff,
                            title = "No matching $selectedFilter",
                            subtitle = "Try switching filter chips or refining your search query.",
                            variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.SEARCH_NO_RESULTS,
                            actionLabel = "Show all",
                            onActionClick = { selectedFilter = "All" }
                        )
                    } else {
                    val categoryHeading = when (selectedFilter) {
                        "Images" -> "Images (${filteredMedia.size})"
                        "Videos" -> "Videos (${filteredMedia.size})"
                        else -> "Photos & Videos (${filteredMedia.size})"
                    }
                    
                    val spacerCount = 1
                    val headerCount = if (showAlbums && searchResults.matchedAlbums.isNotEmpty()) 3 else 0
                    val mediaHeaderCount = if (filteredMedia.isNotEmpty()) 1 else 0
                    val headerItemsCount = remember(showAlbums, searchResults.matchedAlbums, filteredMedia) {
                        spacerCount + headerCount + mediaHeaderCount
                    }
                    val isMatchingSearchOverlay = overlayState.isVisible && overlayState.mediaType == "search"
                    val heroLaunchState = rememberGridHeroLaunchState(
                        overlayState = overlayState,
                        isMatchingOverlay = isMatchingSearchOverlay
                    )
                    ListGridOverlayScrollSyncEffect(
                        isMatchingOverlay = isMatchingSearchOverlay,
                        overlayState = overlayState,
                        items = filteredMedia,
                        gridState = gridState,
                        headerItemCount = headerItemsCount,
                        topClearancePx = 0,
                        bottomClearancePx = with(density) { navBarHeight.toPx() }.toInt()
                    )
                    
                    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
                        gridState = gridState,
                        isSelectionMode = isSelectionMode,
                        autoPlayEnabled = autoPlayGridVideos && isActiveTab,
                        itemCount = headerItemsCount + filteredMedia.size,
                        getItemIsVideo = { index ->
                            val mediaIndex = index - headerItemsCount
                            if (mediaIndex in filteredMedia.indices) {
                                filteredMedia[mediaIndex].isVideo
                            } else false
                        },
                        getItemId = { index ->
                            val mediaIndex = index - headerItemsCount
                            if (mediaIndex in filteredMedia.indices) {
                                filteredMedia[mediaIndex].id
                            } else null
                        }
                    )

                    // Save search query only when scrolling results after search input closes
                    LaunchedEffect(gridState.isScrollInProgress) {
                        if (gridState.isScrollInProgress && !isSearchBarActive && searchQuery.isNotBlank()) {
                            viewModel.addRecentSearch(searchQuery.trim())
                        }
                    }
                    
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                if (contentTopPx == null) {
                                    contentTopPx = coords.positionInRoot().y
                                }
                            }
                    ) {
                        val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
                        LaunchedEffect(isSelectionMode) {
                            if (isSelectionMode) {
                                androidx.compose.runtime.snapshotFlow { autoScrollSpeed.floatValue != 0f }.collect { scrolling ->
                                    if (scrolling) {
                                        while (isActive && autoScrollSpeed.floatValue != 0f) {
                                            gridState.scrollBy(autoScrollSpeed.floatValue)
                                            delay(10)
                                        }
                                    }
                                }
                            }
                        }
                        LazyVerticalGrid(
                            flingBehavior = rememberExpressiveFlingBehavior(),
                            columns = GridCells.Fixed(3),
                            state = gridState,
                            modifier = Modifier
                                .fillMaxSize()
                                .dragToSelect(
                                    gridState = gridState,
                                    isSelectionMode = isSelectionMode,
                                    selectedItems = selectedItems,
                                    onEnterSelectionMode = { id -> viewModel.enterSelectionMode(id) },
                                    onSelectionChange = { newSelection -> viewModel.setSelectedItems(newSelection) },
                                    getItemIdAtLayoutIndex = { layoutIndex ->
                                        val spacerCount = 1
                                        val headerCount = if (showAlbums && searchResults.matchedAlbums.isNotEmpty()) 3 else 0
                                        val mediaHeaderCount = if (filteredMedia.isNotEmpty()) 1 else 0
                                        val totalHeaders = spacerCount + headerCount + mediaHeaderCount
                                        val pagingIndex = layoutIndex - totalHeaders
                                        
                                        if (pagingIndex >= 0 && pagingIndex < filteredMedia.size) {
                                            filteredMedia[pagingIndex].id
                                        } else null
                                    },
                                    haptic = LocalHapticFeedback.current,
                                    autoScrollSpeed = autoScrollSpeed
                                ),
                            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 0.dp, bottom = navBarHeight + 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        
                        // Matched albums section
                        if (showAlbums && searchResults.matchedAlbums.isNotEmpty()) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                                Text(
                                    text = "Albums (${searchResults.matchedAlbums.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .then(
                                            if (albumsHeaderTopPx == null) {
                                                Modifier.onGloballyPositioned { coords ->
                                                    albumsHeaderTopPx = coords.positionInRoot().y
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                            
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                                val carouselState = key(searchResults.matchedAlbums.size) {
                                    rememberCarouselState { searchResults.matchedAlbums.size }
                                }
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
                                    val albumMatch = searchResults.matchedAlbums[index]
                                    val visibleFraction = if (carouselItemDrawInfo.maxSize > 0f) {
                                        (carouselItemDrawInfo.size / carouselItemDrawInfo.maxSize).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    val isMostlyVisible = visibleFraction > 0.5f
                                    val bucketId = albumMatch.items.firstOrNull()?.bucketId
                                    val resolvedAlbum = remember(bucketId, albumMatch.albumName, allAlbums) {
                                        bucketId?.let { id -> allAlbums.firstOrNull { it.id == id } }
                                            ?: allAlbums.firstOrNull { it.name.equals(albumMatch.albumName, ignoreCase = true) }
                                    }
                                    val actionAlbum = resolvedAlbum ?: Album(
                                        id = bucketId ?: albumMatch.albumName,
                                        name = albumMatch.albumName,
                                        coverUri = albumMatch.items.firstOrNull()?.uri,
                                        itemCount = albumMatch.items.size
                                    )

                                    OtherAlbumPillButton(
                                        album = Album(
                                            id = actionAlbum.id,
                                            name = albumMatch.albumName,
                                            coverUri = albumMatch.items.firstOrNull()?.uri ?: actionAlbum.coverUri,
                                            itemCount = albumMatch.items.size
                                        ),
                                        onClick = {
                                            if (bucketId != null) {
                                                if (isSelectionMode) viewModel.exitSelectionMode()
                                                // Save search to recent searches first
                                                viewModel.addRecentSearch(searchQuery)
                                                navController.navigate(com.prantiux.pixelgallery.navigation.Screen.AlbumDetail.createRoute(bucketId))
                                            }
                                        },
                                        onLongPress = null,
                                        onMenuClick = {
                                            albumActionsSheet = actionAlbum
                                        },
                                        showTitle = isMostlyVisible,
                                        isFavorite = actionAlbum.id in favoriteAlbums,
                                        isExiting = actionAlbum.id in exitingIds,
                                        modifier = Modifier
                                            .width(160.dp)
                                            .height(170.dp)
                                            .maskClip(MaterialTheme.shapes.extraLarge)
                                    )
                                }
                            }
                            
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) { 
                                Spacer(modifier = Modifier.height(16.dp)) 
                            }
                        }
                        
                        // Matched media section
                        if (filteredMedia.isNotEmpty()) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                                Text(
                                    text = categoryHeading,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .then(
                                            if (mediaHeaderTopPx == null) {
                                                Modifier.onGloballyPositioned { coords ->
                                                    mediaHeaderTopPx = coords.positionInRoot().y
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                            
                            // Grid of media items
                            items(filteredMedia.size, key = { filteredMedia[it].id }) { index ->
                                val item = filteredMedia[index]
                                SelectableMediaItem(
                                    item = item,
                                    isSelectionMode = isSelectionMode,
                                    selectedItems = selectedItems,
                                    viewModel = viewModel,
                                    view = view,
                                    shape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                                        index = index,
                                        totalItems = filteredMedia.size,
                                        columns = 3,
                                        cornerType = cornerType
                                    ),
                                    mediaType = "search",
                                    albumId = "search_results",
                                    index = index,
                                    showFavorite = true,
                                    badgeType = badgeType,
                                    badgeEnabled = badgeEnabled,
                                    thumbnailQuality = thumbnailQuality,
                                    isPlaying = (autoPlayState.playingMediaId == item.id),
                                    onVideoPlaybackComplete = { autoPlayState.onPlaybackComplete(item.id) },
                                    searchQuery = searchQuery,
                                    searchFilter = selectedFilter,
                                    enableLongPress = false,
                                    heroLaunchState = heroLaunchState
                                )
                            }
                        }
                    }
                        
                        // Unified scrollbar with smooth scrolling mode
                        com.prantiux.pixelgallery.ui.components.UnifiedScrollbar(
                            modifier = Modifier.align(Alignment.TopEnd),
                            gridState = gridState,
                            mode = com.prantiux.pixelgallery.ui.components.ScrollbarMode.SMOOTH_SCROLLING,
                            topPadding = if (contentTopPx != null && (albumsHeaderTopPx != null || mediaHeaderTopPx != null)) {
                                val headerTopPx = if (showAlbums && searchResults.matchedAlbums.isNotEmpty() && albumsHeaderTopPx != null) {
                                    albumsHeaderTopPx!!
                                } else {
                                    mediaHeaderTopPx ?: 0f
                                }
                                with(density) { (headerTopPx - contentTopPx!!).coerceAtLeast(0f).toDp() }
                            } else {
                                0.dp
                            },
                            totalItems = (if (showAlbums) searchResults.matchedAlbums.size else 0) + filteredMedia.size + 3,
                            coroutineScope = coroutineScope,
                            isDarkTheme = isDarkTheme
                        )
                    }
                    }
                }
            }
        }
            albumActionsSheet?.let { album ->
                AlbumActionsBottomSheet(
                    album = album,
                    onDismiss = { albumActionsSheet = null },
                    isFavorite = album.id in favoriteAlbums,
                    isHidden = album.id in hiddenAlbums,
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
            } // End of let
    } // End of Column

    val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
    SelectionCountBar(
        isVisible = (isSelectionMode || deleteSuccessMessage != null) && !isDeleteConfirmationActive,
        selectedCount = selectedItems.size,
        navBarStyle = navBarStyle,
        onCancelSelection = { viewModel.exitSelectionMode() },
        onSelectAll = {
            val filteredIds = filteredMedia.map { it.id }.toSet()
            if (filteredIds.isNotEmpty() && selectedItems.containsAll(filteredIds)) {
                viewModel.exitSelectionMode()
            } else if (filteredIds.isNotEmpty()) {
                viewModel.setSelectedItems(filteredIds)
            }
        },
        successMessage = deleteSuccessMessage,
        view = view,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = navBarHeight) // Connects directly to nav bar
    )
} // End of Box
} // End of SearchScreen

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun SmartAlbumsExpandPill(
    isExpanded: Boolean,
    hiddenCount: Int,
    compact: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "smart_albums_pill_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 200),
        label = "smart_albums_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 200),
        label = "smart_albums_pill_fg"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "smart_albums_pill_chevron"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = if (isExpanded) null else BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .heightIn(min = if (compact) 34.dp else 44.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 18.dp,
                vertical = if (compact) 6.dp else 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.95f))
                        .togetherWith(fadeOut(tween(110)) + scaleOut(targetScale = 0.95f))
                },
                label = "smart_albums_pill_label"
            ) { expanded ->
                Text(
                    text = if (expanded) "Show less" else "Show $hiddenCount more",
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            FontIcon(
                unicode = FontIcons.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Show less" else "Show $hiddenCount more",
                size = if (compact) 18.sp else 20.sp,
                tint = contentColor,
                modifier = Modifier.graphicsLayer { rotationZ = iconRotation }
            )
        }
    }
}

@Composable
fun RecentSearchPill(text: String, onClick: () -> Unit, onDelete: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.height(40.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Surface(
                onClick = onDelete,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f),
                modifier = Modifier.size(28.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    FontIcon(
                        unicode = FontIcons.Close,
                        contentDescription = "Remove",
                        size = 16.sp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Smart Album Vertical Card - Editorial-style vertical layout with pastel backgrounds and centered elements
 */
@Composable
fun SmartAlbumHeroCard(
    album: Album,
    dominantColor: Color,
    cachedThumbnailUri: android.net.Uri?,
    onThumbnailCached: (android.net.Uri) -> Unit,
    onClick: () -> Unit,
    albumIndex: Int = 0,
    isSmallCard: Boolean = false
) {
    val context = LocalContext.current
    val thumbnailUri = cachedThumbnailUri ?: album.coverUri

    // Use a different expressive shape for each card's item-count badge.
    val countBadgeShape = when (albumIndex % 4) {
        0 -> MaterialShapes.Clover8Leaf.toShape()
        1 -> MaterialShapes.Pill.toShape()
        2 -> MaterialShapes.Gem.toShape()
        else -> MaterialShapes.Cookie6Sided.toShape()
    }
    
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // Full thumbnail area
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
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f)),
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

            // Gradient Label Overlay
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.5f),
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = album.name,
                        style = if (isSmallCard) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = countBadgeShape,
                        color = Color.White.copy(alpha = 0.25f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = album.itemCount.toString(),
                                style = if (isSmallCard) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartAlbumHeroCardWrapped(
    album: com.prantiux.pixelgallery.model.Album,
    index: Int,
    thumbnailCache: MutableMap<String, android.net.Uri?>,
    navController: androidx.navigation.NavController,
    isSmallCard: Boolean = false
) {
    val dominantColor = MaterialTheme.colorScheme.primaryContainer
    
    // Keep cover cache synced when Smart Album cover changes after edits or deletions
    LaunchedEffect(album.id, album.coverUri) {
        if (album.coverUri != null && thumbnailCache[album.id] != album.coverUri) {
            thumbnailCache[album.id] = album.coverUri
        }
    }
    
    SmartAlbumHeroCard(
        album = album,
        dominantColor = dominantColor,
        cachedThumbnailUri = thumbnailCache[album.id],
        onThumbnailCached = { uri -> thumbnailCache[album.id] = uri },
        onClick = {
            navController.navigate(com.prantiux.pixelgallery.navigation.Screen.SmartAlbumView.createRoute(album.id))
        },
        albumIndex = index,
        isSmallCard = isSmallCard
    )
}
