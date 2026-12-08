package com.prantiux.pixelgallery.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.components.MediaThumbnail
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import com.prantiux.pixelgallery.ui.components.SubPageScaffoldGrid
import com.prantiux.pixelgallery.ui.utils.shimmerEffect
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.PermissionUtils
import com.prantiux.pixelgallery.viewmodel.MediaViewModel

@Composable
fun MediaPickerScreen(
    viewModel: MediaViewModel,
    allowMultiple: Boolean,
    mimeTypeFilter: String?,
    extraMimeTypes: Array<String>? = null,
    onMediaSelected: (List<Uri>) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var permissionsGranted by remember {
        mutableStateOf(PermissionUtils.hasMediaPermission(context))
    }

    BackHandler {
        onCancel()
    }

    LaunchedEffect(permissionsGranted) {
        if (permissionsGranted) {
            viewModel.setMediaPermissionsGranted(true, context)
        }
    }

    if (!permissionsGranted) {
        OnboardingScreen(
            onMediaAccessPreload = {
                viewModel.setMediaPermissionsGranted(true, context)
            },
            onPermissionGranted = {
                viewModel.setMediaPermissionsGranted(true, context)
                permissionsGranted = true
            }
        )
        return
    }

    val buckets by viewModel.pickerBucketsFlow.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val settingsDataStore = remember(context) { com.prantiux.pixelgallery.data.SettingsDataStore(context) }
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    var selectedBucketId by remember { mutableStateOf<String?>(null) }
    var selectedMedia by remember { mutableStateOf<Map<Long, Uri>>(emptyMap()) }

    val (mediaMode, exactMimes, titleRes) = remember(mimeTypeFilter, extraMimeTypes?.contentHashCode(), allowMultiple) {
        val rawFilters = when {
            !extraMimeTypes.isNullOrEmpty() -> extraMimeTypes.toList()
            !mimeTypeFilter.isNullOrEmpty() -> mimeTypeFilter.split(",")
            else -> emptyList()
        }.map { it.trim() }.filter { it.isNotEmpty() }

        val allImages = rawFilters.isNotEmpty() && rawFilters.all {
            it.startsWith("image/", ignoreCase = true) || it.equals("vnd.android.cursor.dir/image", ignoreCase = true)
        }
        val allVideos = rawFilters.isNotEmpty() && rawFilters.all {
            it.startsWith("video/", ignoreCase = true) || it.equals("vnd.android.cursor.dir/video", ignoreCase = true)
        }
        val hasWildcard = rawFilters.any {
            it == "*/*" ||
                it.endsWith("/*", ignoreCase = true) ||
                it.startsWith("vnd.android.cursor.dir/", ignoreCase = true)
        }

        val mode = when {
            rawFilters.isEmpty() || rawFilters.any { it == "*/*" } -> 0
            allImages -> 1
            allVideos -> 2
            else -> 0
        }
        val mimes = if (rawFilters.isEmpty() || hasWildcard) emptyList() else rawFilters
        val title = when {
            allImages -> if (allowMultiple) R.string.select_photos else R.string.select_photo
            allVideos -> if (allowMultiple) R.string.select_videos else R.string.select_video
            else -> R.string.select_media
        }
        Triple(mode, mimes, title)
    }

    val pickerScope = rememberCoroutineScope()
    val pagedPickerMediaFlow = remember(selectedBucketId, mediaMode, exactMimes, pickerScope) {
        viewModel.pagedPickerMediaFlow(
            bucketId = selectedBucketId,
            mediaMode = mediaMode,
            exactMimes = exactMimes
        ).cachedIn(pickerScope)
    }
    val pagedPickerMedia = pagedPickerMediaFlow.collectAsLazyPagingItems()

    val albumOptions = remember(buckets) {
        buckets.filter { !it.bucketName.isNullOrBlank() }
    }

    val selectedBucketCount = remember(albumOptions, selectedBucketId, buckets) {
        if (selectedBucketId == null) buckets.sumOf { it.count }
        else albumOptions.firstOrNull { it.bucketId == selectedBucketId }?.count ?: pagedPickerMedia.itemCount
    }

    val subtitle = if (allowMultiple && selectedMedia.isNotEmpty()) {
        "${selectedMedia.size} selected"
    } else if (selectedBucketCount > 0) {
        "$selectedBucketCount items"
    } else {
        null
    }

    SubPageScaffoldGrid(
        title = stringResource(titleRes),
        subtitle = subtitle,
        onNavigateBack = onCancel,
        columns = 3,
        contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 8.dp, bottom = 16.dp),
        actions = {
            if (allowMultiple) {
                Button(
                    onClick = {
                        val selectedUris = selectedMedia.values.toList()
                        if (selectedUris.isNotEmpty()) {
                            onMediaSelected(selectedUris)
                        }
                    },
                    enabled = selectedMedia.isNotEmpty(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (selectedMedia.isEmpty()) "Done" else stringResource(R.string.picker_done_count, selectedMedia.size),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    ) {
        if (albumOptions.size > 1) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "all_buckets") {
                        FilterChip(
                            selected = selectedBucketId == null,
                            onClick = { selectedBucketId = null },
                            label = { Text("All") }
                        )
                    }
                    items(
                        count = albumOptions.size,
                        key = { idx -> albumOptions[idx].bucketId }
                    ) { idx ->
                        val bucket = albumOptions[idx]
                        FilterChip(
                            selected = selectedBucketId == bucket.bucketId,
                            onClick = {
                                selectedBucketId = if (selectedBucketId == bucket.bucketId) null else bucket.bucketId
                            },
                            label = { Text(bucket.bucketName ?: "", maxLines = 1) }
                        )
                    }
                }
            }
        }
        val isInitialLoading = (isLoading || pagedPickerMedia.loadState.refresh is LoadState.Loading) && pagedPickerMedia.itemCount == 0
        if (isInitialLoading) {
            items(15) {
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .background(Color.LightGray.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp))
                        .shimmerEffect()
                )
            }
        } else if (pagedPickerMedia.itemCount == 0 && pagedPickerMedia.loadState.refresh !is LoadState.Loading) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                PremiumEmptyState(
                    icon = FontIcons.Image,
                    title = stringResource(R.string.empty_photos_title),
                    subtitle = stringResource(R.string.empty_photos_subtitle),
                    variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.PHOTOS,
                    modifier = Modifier.padding(vertical = 64.dp)
                )
            }
        } else {
            items(
                count = pagedPickerMedia.itemCount,
                key = pagedPickerMedia.itemKey { it.id }
            ) { index ->
                val item = pagedPickerMedia[index] ?: return@items
                val isSelected = selectedMedia.containsKey(item.id)

                val gridShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                    index = index,
                    totalItems = pagedPickerMedia.itemCount,
                    columns = 3,
                    cornerType = cornerType
                )
                MediaThumbnail(
                    item = item,
                    isSelected = isSelected,
                    isSelectionMode = allowMultiple,
                    shape = gridShape,
                    showFavorite = false,
                    onClick = {
                        if (!allowMultiple) {
                            onMediaSelected(listOf(item.uri))
                        } else {
                            selectedMedia = if (isSelected) {
                                selectedMedia - item.id
                            } else {
                                selectedMedia + (item.id to item.uri)
                            }
                        }
                    }
                )
            }
        }
    }
}
