package com.prantiux.pixelgallery.ui.dialogs


import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.BottomSheetDefaults
import com.prantiux.pixelgallery.ui.utils.bounceClick
import coil.compose.rememberAsyncImagePainter
import com.prantiux.pixelgallery.data.AlbumRepository
import com.prantiux.pixelgallery.model.Album
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToAlbumDialog(
    viewModel: MediaViewModel,
    albumRepository: AlbumRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isMoving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    // UNFILTERED: Use allAlbumsFlow (not affected by Photos View Settings filter)
    // Move dialog must show ALL albums regardless of Photos tab selection
    val cachedAlbums by viewModel.allAlbumsFlow.collectAsState(initial = emptyList())
    val hiddenAlbums by viewModel.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val isLoading by viewModel.isLoading.collectAsState()
    
    // Debug log for album loading
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DIALOG_DEBUG", "Albums loaded in MoveToAlbumDialog: ${cachedAlbums.size}")
    
    // Filter out hidden albums and albums in restricted directories (Android/)
    val albums = remember(cachedAlbums, hiddenAlbums) {
        val restrictedAlbums = mutableListOf<String>()
        cachedAlbums.filter { album ->
                if (album.id in hiddenAlbums) return@filter false
                // Check if album has media items with paths
                if (album.topMediaItems.isNotEmpty()) {
                    val samplePath = album.topMediaItems.first().path
                    // Exclude albums in Android directory (not writable via MediaStore)
                    val isRestricted = samplePath.contains("/Android/", ignoreCase = true)
                    if (isRestricted) {
                        restrictedAlbums.add(album.name)
                    }
                    !isRestricted
                } else {
                    // If no sample path, allow it (shouldn't happen)
                    true
                }
        }.also {
            if (restrictedAlbums.isNotEmpty()) {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MoveToAlbumDialog", "Filtered out ${restrictedAlbums.size} restricted albums: ${restrictedAlbums.joinToString()}")
            }
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MoveToAlbumDialog", "Available albums for move: ${it.size}")
        }
    }
    
    // Categorize albums
    val systemAlbums = remember(albums) {
        albums.filter { album ->
            val name = album.name.lowercase()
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
        albums.filter { !systemAlbums.contains(it) }
    }
    
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
            Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Move to album",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        com.prantiux.pixelgallery.ui.icons.FontIcon(
                            unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.Close,
                            contentDescription = "Close",
                            size = 24.sp
                        )
                    }
                }
                
                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator()
                    }
                } else {
                    LazyColumn(
    flingBehavior = rememberExpressiveFlingBehavior(),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // System Albums Section
                        if (systemAlbums.isNotEmpty()) {
                            item {
                                Text(
                                    text = "System Albums",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                                )
                            }
                            
                            items(systemAlbums) { album ->
                                AlbumItem(
                                    album = album,
                                    enabled = !isMoving,
                                    onClick = {
                                        scope.launch {
                                            isMoving = true
                                            val success = viewModel.moveToAlbum(context, album)
                                            isMoving = false
                                            if (!success) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Couldn't move selected items to ${album.name}",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                        
                        // User Albums Section
                        if (userAlbums.isNotEmpty()) {
                            item {
                                Text(
                                    text = "User Albums",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp)
                                )
                            }
                            
                            items(userAlbums) { album ->
                                AlbumItem(
                                    album = album,
                                    enabled = !isMoving,
                                    onClick = {
                                        scope.launch {
                                            isMoving = true
                                            val success = viewModel.moveToAlbum(context, album)
                                            isMoving = false
                                            if (!success) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Couldn't move selected items to ${album.name}",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                
                if (isMoving) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
}

@Composable
private fun AlbumItem(
    album: Album,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .bounceClick()
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            Image(
                painter = rememberAsyncImagePainter(album.coverUri),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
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
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${album.itemCount} items",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            // Arrow icon
            com.prantiux.pixelgallery.ui.icons.FontIcon(
                unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.KeyboardArrowRight,
                contentDescription = null,
                size = 24.sp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
