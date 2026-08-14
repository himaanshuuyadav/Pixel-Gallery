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
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.components.SelectionCountBar
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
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
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore
) {
    // ROOM-FIRST: Use Room-based favorites flow
    val favoriteItems by viewModel.favoritesFlow.collectAsState()
    
    // DETAILED LOGGING FOR DEBUGGING
    val collectionTime = try {
        java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss.SSS"))
    } catch (e: Exception) {
        "??:??:??.???"
    }
    
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("SCREEN_TAB", "[$collectionTime] FavoritesScreen collected ${favoriteItems.size} favorites from favoritesFlow")
    if (favoriteItems.isNotEmpty()) {
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("SCREEN_TAB", "  Items: ${favoriteItems.take(3).map { "${it.id}: ${it.displayName}" }.joinToString(", ")}${if (favoriteItems.size > 3) ", ..." else ""}")
    }
    
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val view = LocalView.current
    val navBarHeight = calculateNavBarPadding()

    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Standard")
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = true)
    
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    
    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = false,
        autoPlayEnabled = autoPlayGridVideos,
        itemCount = favoriteItems.size + 1, // +1 for SubPageScaffoldGrid spacer
        getItemIsVideo = { index ->
            val itemIndex = index - 1
            if (itemIndex in favoriteItems.indices) {
                favoriteItems[itemIndex].isVideo
            } else false
        },
        getItemId = { index ->
            val itemIndex = index - 1
            if (itemIndex in favoriteItems.indices) {
                favoriteItems[itemIndex].id
            } else null
        }
    )
    
    val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (isActive) {
            if (autoScrollSpeed.floatValue != 0f) {
                gridState.scrollBy(autoScrollSpeed.floatValue)
            }
            delay(10)
        }
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        SubPageScaffoldGrid(
            title = "Favourites",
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
                    val itemIndex = layoutIndex - 1 // offset for SubPageScaffoldGrid's top spacer
                    if (itemIndex >= 0 && itemIndex < favoriteItems.size) {
                        favoriteItems[itemIndex].id
                    } else null
                },
                haptic = LocalHapticFeedback.current,
                autoScrollSpeed = autoScrollSpeed
            ),
            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
        if (favoriteItems.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                PremiumEmptyState(
                    icon = FontIcons.Favorite,
                    title = "No favourites yet",
                    subtitle = "Tap the heart icon on any photo or video to add it here",
                    modifier = Modifier.padding(vertical = 64.dp)
                )
            }
        } else {
            itemsIndexed(favoriteItems) { index, item ->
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
                    showFavorite = false // Don't show favorite icon inside Favorites screen
                )
            }
            }
        }
        
        // Selection Count Bar - overlay above navigation bar
        SelectionCountBar(
            isVisible = isSelectionMode,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitSelectionMode() },
            onSelectAll = { 
                viewModel.setSelectedItems(favoriteItems.map { it.id }.toSet()) 
            },
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarHeight) // Connects directly to nav bar
        )
    }
}
