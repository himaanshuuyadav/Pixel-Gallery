package com.prantiux.pixelgallery.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.model.Album
import com.prantiux.pixelgallery.ui.components.EmptyStateVariant
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import com.prantiux.pixelgallery.ui.components.SubPageScaffold
import com.prantiux.pixelgallery.ui.icons.FontIcons
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryViewSettingScreen(
    viewModel: com.prantiux.pixelgallery.viewmodel.MediaViewModel,
    settingsDataStore: SettingsDataStore,
    onBackClick: () -> Unit = {}
) {
    // SETTINGS: Use UNFILTERED album list (not affected by Photos View album selection)
    // allCategorizedAlbumsFlow shows ALL albums regardless of _selectedAlbums state
    val categorizedAlbums by viewModel.allCategorizedAlbumsFlow.collectAsState()
    val albumsLoaded by viewModel.albumsLoaded.collectAsState()
    val hiddenAlbumIds by settingsDataStore.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val isLoading by viewModel.isLoading.collectAsState()
    
    val albums = remember(categorizedAlbums, hiddenAlbumIds) {
        (categorizedAlbums.mainAlbums + categorizedAlbums.otherAlbums)
            .filterNot { it.id in hiddenAlbumIds }
    }
    
    var selectedAlbums by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isInitialized by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    // Categorize albums into system and user-created
    val systemAlbums = remember(albums) {
        albums.filter { album ->
            val name = album.name.lowercase()
            // Only true system album names (not app-specific folders)
            name == "camera" || 
            name == "screenshots" || 
            name == "screen recordings" ||
            name == "screen recording" ||
            name == "screenrecorder" ||
            name == "movies" ||
            name == "downloads" ||
            name == "download" ||
            name == "pictures" ||
            name == "dcim"
        }
    }
    
    val userAlbums = remember(albums) {
        albums.filter { album ->
            !systemAlbums.contains(album)
        }
    }
    
    // Load saved selections and initialize defaults only if never configured
    LaunchedEffect(albums) {
        if (albums.isNotEmpty()) {
            combine(
                settingsDataStore.selectedAlbumsFlow,
                settingsDataStore.selectedAlbumsInitializedFlow
            ) { saved, initialized ->
                saved to initialized
            }.collect { (saved, initialized) ->
                if (!initialized && saved.isEmpty() && !isInitialized) {
                    val allIds = albums.map { it.id }.toSet()
                    selectedAlbums = allIds
                    settingsDataStore.saveSelectedAlbums(allIds)
                } else {
                    selectedAlbums = saved
                }
                isInitialized = true
            }
        }
    }
    
    SubPageScaffold(
        title = "Photos view",
        subtitle = "Choose folder to show in main Photos tab",
        onNavigateBack = onBackClick
    ) {
        if ((isLoading || !albumsLoaded) && albums.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight(0.7f),
                    contentAlignment = Alignment.Center
                ) {
                    com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator()
                }
            }
        } else if (albums.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight(0.7f),
                    contentAlignment = Alignment.Center
                ) {
                    PremiumEmptyState(
                        icon = FontIcons.Folder,
                        title = "No albums found yet",
                        subtitle = "Folders will appear here once photos or videos are indexed.",
                        variant = EmptyStateVariant.ALBUMS
                    )
                }
            }
        } else {
            // System Albums Section
            if (systemAlbums.isNotEmpty()) {
                item {
                    CategoryHeader("System Albums", topPadding = 0.dp)
                }
                
                items(systemAlbums.size) { index ->
                    val album = systemAlbums[index]
                    val position = when {
                        systemAlbums.size == 1 -> SettingPosition.SINGLE
                        index == 0 -> SettingPosition.TOP
                        index == systemAlbums.size - 1 -> SettingPosition.BOTTOM
                        else -> SettingPosition.MIDDLE
                    }
                    
                    AlbumCheckboxCard(
                        album = album,
                        isChecked = selectedAlbums.contains(album.id),
                        position = position,
                        onCheckedChange = { checked ->
                            selectedAlbums = if (checked) {
                                selectedAlbums + album.id
                            } else {
                                selectedAlbums - album.id
                            }
                            // Save immediately on change
                            scope.launch {
                                settingsDataStore.saveSelectedAlbums(selectedAlbums)
                            }
                        }
                    )
                }
            }
            
            // User Albums Section
            if (userAlbums.isNotEmpty()) {
                // Add spacing only if systemAlbums exist
                if (systemAlbums.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                
                item {
                    CategoryHeader("User Albums")
                }
                
                items(userAlbums.size) { index ->
                    val album = userAlbums[index]
                    val position = when {
                        userAlbums.size == 1 -> SettingPosition.SINGLE
                        index == 0 -> SettingPosition.TOP
                        index == userAlbums.size - 1 -> SettingPosition.BOTTOM
                        else -> SettingPosition.MIDDLE
                    }
                    
                    AlbumCheckboxCard(
                        album = album,
                        isChecked = selectedAlbums.contains(album.id),
                        position = position,
                        onCheckedChange = { checked ->
                            selectedAlbums = if (checked) {
                                selectedAlbums + album.id
                            } else {
                                selectedAlbums - album.id
                            }
                            // Save immediately on change
                            scope.launch {
                                settingsDataStore.saveSelectedAlbums(selectedAlbums)
                            }
                        }
                    )
                }
            }
            
            // Warning text with icon - only show after loading
            item {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.prantiux.pixelgallery.ui.icons.FontIcon(
                    unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.Info,
                    contentDescription = null,
                    size = 20.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Excluded folders remain accessible in Albums",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            }
        }
    }
}

@Composable
private fun AlbumCheckboxCard(
    album: Album,
    isChecked: Boolean,
    position: SettingPosition,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
        when (position) {
            SettingPosition.TOP -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.TOP
            SettingPosition.MIDDLE -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
            SettingPosition.BOTTOM -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
            SettingPosition.SINGLE -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.SINGLE
        }
    )

    val handleCheckedChange: (Boolean) -> Unit = { newValue ->
        if (newValue != isChecked) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onCheckedChange(newValue)
    }
    
    Surface(
        onClick = { handleCheckedChange(!isChecked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail instead of icon
            val context = androidx.compose.ui.platform.LocalContext.current
            val thumbnailRequest = remember(album.coverUri, context) {
                coil.request.ImageRequest.Builder(context)
                    .data(album.coverUri)
                    .size(160)
                    .crossfade(150)
                    .build()
            }
            Image(
                painter = rememberAsyncImagePainter(thumbnailRequest),
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Album info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${album.itemCount} items",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))

            // Consistent settings toggle with check & cross thumb icons
            ExpressiveSwitch(
                checked = isChecked,
                onCheckedChange = { handleCheckedChange(it) }
            )
        }
    }
}
