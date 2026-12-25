package com.prantiux.pixelgallery.viewmodel

import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import java.io.File
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.prantiux.pixelgallery.data.AlbumRepository
import com.prantiux.pixelgallery.data.AppDatabase
import com.prantiux.pixelgallery.data.FavoriteEntity
import com.prantiux.pixelgallery.data.MediaContentObserver
import com.prantiux.pixelgallery.data.MediaEntity
import com.prantiux.pixelgallery.data.MediaRepository
import com.prantiux.pixelgallery.data.RecentSearchesDataStore
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.data.toMediaItem
import com.prantiux.pixelgallery.data.toMediaItems
import com.prantiux.pixelgallery.data.toMediaEntity
import com.prantiux.pixelgallery.BuildConfig
import com.prantiux.pixelgallery.ml.ImageLabelWorker
import com.prantiux.pixelgallery.model.Album
import com.prantiux.pixelgallery.model.CategorizedAlbums
import com.prantiux.pixelgallery.model.MediaGroup
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.search.SearchEngine
import com.prantiux.pixelgallery.search.SearchResultFilter
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.text.SimpleDateFormat
import java.util.Calendar
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import androidx.room.withTransaction
import com.prantiux.pixelgallery.model.MediaGridItem
import java.util.Locale
import kotlin.math.roundToInt

enum class SortMode {
    DATE_DESC, DATE_ASC, NAME_ASC, NAME_DESC, SIZE_DESC, SIZE_ASC
}

enum class GridType {
    DAY_3, DAY_4, MONTH_6, MONTH_9;
    
    /** True when this is a day-level grouping */
    val isDay: Boolean get() = this == DAY_3 || this == DAY_4
}

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Success(val results: SearchEngine.SearchResult) : SearchState
    data object Empty : SearchState
}

/**
 * Holds computed media state after heavy processing
 * Used to defer StateFlow updates until Main thread
 */
private data class ComputedMediaState(
    val images: List<MediaItem>,
    val videos: List<MediaItem>,
    val combined: List<MediaItem>,
    val albums: List<Album>,
    val groupedMedia: List<MediaGroup>,
    val groupingDurationMs: Long
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MediaViewModel : ViewModel() {
    private companion object {
        private const val GALLERY_PERF_TAG = "GalleryPerf"
        private const val PERF_LOG_THRESHOLD = 1000
        private val INCREMENTAL_MEDIA_BATCHES = listOf(50, 200, 500, 1000)
        private const val FINAL_STAGE_SPLIT_START = 1000
        private const val FINAL_STAGE_STEP_SIZE = 100
        private const val LARGE_BATCH_EMIT_DELAY_MS = 12L

        private val SEARCH_TODAY_REGEX = Regex("\\btoday\\b")
        private val SEARCH_YESTERDAY_REGEX = Regex("\\byesterday\\b")
        private val SEARCH_THIS_WEEK_REGEX = Regex("\\bthis week\\b")
        private val SEARCH_LAST_WEEK_REGEX = Regex("\\blast week\\b")
        private val SEARCH_THIS_MONTH_REGEX = Regex("\\bthis month\\b")
        private val SEARCH_LAST_MONTH_REGEX = Regex("\\blast month\\b")
        private val SEARCH_YEAR_REGEX = Regex("\\b(202[0-9]|201[0-9])\\b")
        private val SEARCH_MONTH_REGEXES = listOf(
            Regex("\\b(january|jan)\\b") to Calendar.JANUARY,
            Regex("\\b(february|feb)\\b") to Calendar.FEBRUARY,
            Regex("\\b(march|mar)\\b") to Calendar.MARCH,
            Regex("\\b(april|apr)\\b") to Calendar.APRIL,
            Regex("\\bmay\\b") to Calendar.MAY,
            Regex("\\b(june|jun)\\b") to Calendar.JUNE,
            Regex("\\b(july|jul)\\b") to Calendar.JULY,
            Regex("\\b(august|aug)\\b") to Calendar.AUGUST,
            Regex("\\b(september|sep)\\b") to Calendar.SEPTEMBER,
            Regex("\\b(october|oct)\\b") to Calendar.OCTOBER,
            Regex("\\b(november|nov)\\b") to Calendar.NOVEMBER,
            Regex("\\b(december|dec)\\b") to Calendar.DECEMBER
        )
        private val SEARCH_VIDEOS_REGEX = Regex("\\b(videos?|mp4|movies?|recordings?)\\b")
        private val SEARCH_PHOTOS_REGEX = Regex("\\b(photos?|images?|pictures?|pics?)\\b")
        private val SEARCH_GIFS_REGEX = Regex("\\b(gifs?|animations?|animated)\\b")
        private val SEARCH_SCREENSHOTS_REGEX = Regex("\\b(screenshots?|screen captures?|capture|ss)\\b")
        private val SEARCH_CAMERA_REGEX = Regex("\\b(camera|dcim|shots?)\\b")
        private val SEARCH_SMALL_REGEX = Regex("\\bsmall\\b")
        private val SEARCH_MEDIUM_REGEX = Regex("\\bmedium\\b")
        private val SEARCH_LARGE_REGEX = Regex("\\blarge\\b")
        private val SEARCH_WHITESPACE_REGEX = Regex("\\s+")
        private val SEARCH_STRIP_KEYWORD_REGEXES: List<Regex> by lazy {
            val dateKeywords = listOf(
                "today", "yesterday", "this week", "last week", "this month", "last month",
                "january", "february", "march", "april", "may", "june",
                "july", "august", "september", "october", "november", "december",
                "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "oct", "nov", "dec"
            )
            val typeKeywords = listOf(
                "photos", "photo", "images", "image", "pictures", "picture", "pics", "pic",
                "videos", "video", "movies", "movie", "recordings", "recording", "mp4",
                "animations", "animation", "animated", "gifs", "gif",
                "screenshots", "screenshot", "screen capture", "ss",
                "camera", "dcim", "shots", "shot", "captured",
                "favourites", "favourite", "favorites", "favorite",
                "selfies", "selfie"
            ).sortedByDescending { it.length }
            val sizeKeywords = listOf("small", "medium", "large")
            val commonWords = listOf("from", "in", "on", "the", "a", "an", "file", "files")
            buildList {
                dateKeywords.forEach { add(Regex("\\b${Regex.escape(it)}\\b")) }
                add(SEARCH_YEAR_REGEX)
                typeKeywords.forEach { add(Regex("\\b${Regex.escape(it)}\\b")) }
                sizeKeywords.forEach { add(Regex("\\b${Regex.escape(it)}\\b")) }
                commonWords.forEach { add(Regex("\\b$it\\b")) }
            }
        }
    }

    private lateinit var repository: MediaRepository
    private lateinit var albumRepository: AlbumRepository
    private lateinit var recentSearchesDataStore: RecentSearchesDataStore
    private lateinit var settingsDataStore: SettingsDataStore
    private lateinit var database: AppDatabase
    private var mediaContentObserver: MediaContentObserver? = null
    private var isSyncing = false
    private var pendingRefresh = false
    private var initialSyncCompletedCached: Boolean? = null
    private val refreshStateLock = Any()

    // Active Album management for smart albums only
    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _smartAlbumThumbnailCache = mutableStateMapOf<String, android.net.Uri?>()
    val smartAlbumThumbnailCache: SnapshotStateMap<String, android.net.Uri?>
        get() = _smartAlbumThumbnailCache
    


    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _mediaPermissionsGranted = MutableStateFlow(false)
    val mediaPermissionsGranted: StateFlow<Boolean> = _mediaPermissionsGranted.asStateFlow()

    private val _sortMode = MutableStateFlow(SortMode.DATE_DESC)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _selectedItems = MutableStateFlow<Set<Long>>(emptySet())
    val selectedItems: StateFlow<Set<Long>> = _selectedItems.asStateFlow()
    
    private val _fullySelectedDateGroups = MutableStateFlow<Set<String>>(emptySet())
    val fullySelectedDateGroups: StateFlow<Set<String>> = _fullySelectedDateGroups.asStateFlow()

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()
    
    private val _scrollbarVisible = MutableStateFlow(false)
    val scrollbarVisible: StateFlow<Boolean> = _scrollbarVisible.asStateFlow()
    
    private val _scrollbarMonth = MutableStateFlow("")
    val scrollbarMonth: StateFlow<String> = _scrollbarMonth.asStateFlow()
    
    data class WallpaperPreviewRequest(
        val uri: android.net.Uri,
        val mimeType: String,
        val requestId: Long = System.nanoTime()
    )

    private val _wallpaperPreviewRequest = MutableStateFlow<WallpaperPreviewRequest?>(null)
    val wallpaperPreviewRequest: StateFlow<WallpaperPreviewRequest?> = _wallpaperPreviewRequest.asStateFlow()

    fun openWallpaperSetter(
        context: Context,
        uri: android.net.Uri,
        mimeType: String
    ) {
        val launchedModern = com.prantiux.pixelgallery.ui.utils.WallpaperUtils.tryLaunchModernSystemWallpaper(
            context = context,
            uri = uri,
            mimeType = mimeType
        )
        if (!launchedModern) {
            _wallpaperPreviewRequest.value = WallpaperPreviewRequest(uri = uri, mimeType = mimeType)
        }
    }

    fun dismissWallpaperPreview() {
        _wallpaperPreviewRequest.value = null
    }

    private val _trashedItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val trashedItems: StateFlow<List<MediaItem>> = _trashedItems.asStateFlow()
    
    private val _isLoadingTrash = MutableStateFlow(false)
    val isLoadingTrash: StateFlow<Boolean> = _isLoadingTrash.asStateFlow()

    private val _isRecycleBinNoticeDismissed = MutableStateFlow(false)
    val isRecycleBinNoticeDismissed: StateFlow<Boolean> = _isRecycleBinNoticeDismissed.asStateFlow()

    fun dismissRecycleBinNotice() {
        _isRecycleBinNoticeDismissed.value = true
    }
    
    // Trash selection mode
    private val _isTrashSelectionMode = MutableStateFlow(false)
    val isTrashSelectionMode: StateFlow<Boolean> = _isTrashSelectionMode.asStateFlow()
    
    private val _selectedTrashItems = MutableStateFlow<Set<Long>>(emptySet())
    val selectedTrashItems: StateFlow<Set<Long>> = _selectedTrashItems.asStateFlow()
    
    // Custom Popups (MANAGE_MEDIA)
    private val _showCustomTrashDialog = MutableStateFlow(false)
    val showCustomTrashDialog: StateFlow<Boolean> = _showCustomTrashDialog.asStateFlow()
    
    private val _showCustomDeleteDialog = MutableStateFlow(false)
    val showCustomDeleteDialog: StateFlow<Boolean> = _showCustomDeleteDialog.asStateFlow()
    
    private val _isDeleteConfirmationActive = MutableStateFlow(false)
    val isDeleteConfirmationActive: StateFlow<Boolean> = _isDeleteConfirmationActive.asStateFlow()
    
    fun setDeleteConfirmationActive(active: Boolean) {
        _isDeleteConfirmationActive.value = active
        if (active) {
            _isRestoreConfirmationActive.value = false
        }
    }

    private val _isRestoreConfirmationActive = MutableStateFlow(false)
    val isRestoreConfirmationActive: StateFlow<Boolean> = _isRestoreConfirmationActive.asStateFlow()

    fun setRestoreConfirmationActive(active: Boolean) {
        _isRestoreConfirmationActive.value = active
        if (active) {
            _isDeleteConfirmationActive.value = false
        }
    }
    
    private val _showCustomRestoreDialog = MutableStateFlow(false)
    val showCustomRestoreDialog: StateFlow<Boolean> = _showCustomRestoreDialog.asStateFlow()
    
    var pendingItemsForCustomDelete = emptyList<MediaItem>()
    var pendingItemsForCustomRestore = emptyList<MediaItem>()
    
    // Trash request launcher for Android 11+
    private var trashRequestLauncher: ((android.app.PendingIntent) -> Unit)? = null
    private var restoreRequestLauncher: ((android.app.PendingIntent) -> Unit)? = null
    private var permanentDeleteRequestLauncher: ((android.app.PendingIntent) -> Unit)? = null
    
    // ML labeling progress state
    private val _labelingProgress = MutableStateFlow<Pair<Int, Int>?>(null) // (processed, total)
    val labelingProgress: StateFlow<Pair<Int, Int>?> = _labelingProgress.asStateFlow()
    
    private val _isLabelingInProgress = MutableStateFlow(false)
    val isLabelingInProgress: StateFlow<Boolean> = _isLabelingInProgress.asStateFlow()
    
    // Grid type state
    private val _gridType = MutableStateFlow(GridType.DAY_4)
    val gridType: StateFlow<GridType> = _gridType.asStateFlow()
    
    // Selected albums for gallery view (legacy allowlist — kept null when exclude-list mode is active)
    private val _selectedAlbums = MutableStateFlow<Set<String>?>(null)
    val selectedAlbums: StateFlow<Set<String>?> = _selectedAlbums.asStateFlow()

    // Albums explicitly excluded from the main Photos tab (exclude-list so new folders default ON)
    private val _excludedFromPhotos = MutableStateFlow<Set<String>>(emptySet())
    val excludedFromPhotos: StateFlow<Set<String>> = _excludedFromPhotos.asStateFlow()

    // Hidden albums excluded from search and album views
    private val _hiddenAlbums = MutableStateFlow<Set<String>>(emptySet())
    val hiddenAlbumsFlow: StateFlow<Set<String>> = _hiddenAlbums.asStateFlow()

    private val _pendingVisibilityExitIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingVisibilityExitIds: StateFlow<Set<String>> = _pendingVisibilityExitIds.asStateFlow()

    data class AlbumVisibilityFeedback(
        val albumId: String,
        val albumName: String,
        val isHidden: Boolean,
        val eventId: Long = System.nanoTime()
    )

    private val _albumVisibilityFeedback = MutableStateFlow<AlbumVisibilityFeedback?>(null)
    val albumVisibilityFeedback: StateFlow<AlbumVisibilityFeedback?> = _albumVisibilityFeedback.asStateFlow()

    data class SmartLabelVisibilityFeedback(
        val smartAlbumId: String,
        val albumName: String,
        val itemCount: Int,
        val previousEntities: List<com.prantiux.pixelgallery.data.MediaLabelEntity>,
        val isRestored: Boolean = false,
        val eventId: Long = System.nanoTime()
    )

    private val _smartLabelVisibilityFeedback = MutableStateFlow<SmartLabelVisibilityFeedback?>(null)
    val smartLabelVisibilityFeedback: StateFlow<SmartLabelVisibilityFeedback?> = _smartLabelVisibilityFeedback.asStateFlow()

    private val _smartAlbumsRevision = MutableStateFlow(0L)
    val smartAlbumsRevision: StateFlow<Long> = _smartAlbumsRevision.asStateFlow()
    
    // Pinch gesture enabled state
    private val _pinchGestureEnabled = MutableStateFlow(true)
    val pinchGestureEnabled: StateFlow<Boolean> = _pinchGestureEnabled.asStateFlow()
    
    // Copy to album dialog state
    private val _showCopyToAlbumDialog = MutableStateFlow(false)
    val showCopyToAlbumDialog: StateFlow<Boolean> = _showCopyToAlbumDialog.asStateFlow()
    
    private val _itemsToCopy = MutableStateFlow<List<Long>>(emptyList())
    val itemsToCopy: StateFlow<List<Long>> = _itemsToCopy.asStateFlow()
    
    // Move to album dialog state
    private val _showMoveToAlbumDialog = MutableStateFlow(false)
    val showMoveToAlbumDialog: StateFlow<Boolean> = _showMoveToAlbumDialog.asStateFlow()
    
    private val _itemsToMove = MutableStateFlow<List<Long>>(emptyList())
    val itemsToMove: StateFlow<List<Long>> = _itemsToMove.asStateFlow()
    
    private val _copySuccessMessage = MutableStateFlow<String?>(null)
    val copySuccessMessage: StateFlow<String?> = _copySuccessMessage.asStateFlow()
    
    private val _moveSuccessMessage = MutableStateFlow<String?>(null)
    val moveSuccessMessage: StateFlow<String?> = _moveSuccessMessage.asStateFlow()
    
    private val _deleteSuccessMessage = MutableStateFlow<String?>(null)
    val deleteSuccessMessage: StateFlow<String?> = _deleteSuccessMessage.asStateFlow()
    
    private val _restoreSuccessMessage = MutableStateFlow<String?>(null)
    val restoreSuccessMessage: StateFlow<String?> = _restoreSuccessMessage.asStateFlow()

    private val _operationFeedback = MutableStateFlow<com.prantiux.pixelgallery.ui.components.OperationFeedback?>(null)
    val operationFeedback: StateFlow<com.prantiux.pixelgallery.ui.components.OperationFeedback?> = _operationFeedback.asStateFlow()

    fun showOperationFeedback(
        title: String,
        subtitle: String = "",
        isError: Boolean = false,
        undoPayload: com.prantiux.pixelgallery.ui.components.OperationUndoPayload? = null
    ) {
        _operationFeedback.value = com.prantiux.pixelgallery.ui.components.OperationFeedback(
            eventId = System.nanoTime(),
            title = title,
            subtitle = subtitle,
            isError = isError,
            undoPayload = if (isError) null else undoPayload
        )
    }

    fun dismissOperationFeedback() {
        _operationFeedback.value = null
    }

    fun undoOperationFeedback(
        context: Context,
        payload: com.prantiux.pixelgallery.ui.components.OperationUndoPayload
    ) {
        dismissOperationFeedback()
        viewModelScope.launch {
            when (payload) {
                is com.prantiux.pixelgallery.ui.components.OperationUndoPayload.RestoreTrashedUris -> {
                    val uris = payload.uris
                    if (uris.isEmpty()) return@launch
                    val canSilent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)
                    if (canSilent) {
                        val ok = repository.performRestore(context, uris)
                        if (ok) {
                            markLocalMutation()
                            refresh(context, showLoader = false, force = true)
                            loadTrashedItems(context, showLoader = false)
                            val word = if (uris.size == 1) "item" else "items"
                            showOperationFeedback(
                                title = "Restored ${uris.size} $word",
                                subtitle = "Back in your library"
                            )
                        } else {
                            showOperationFeedback(
                                title = "Couldn't undo trash",
                                subtitle = "Failed to restore items",
                                isError = true
                            )
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        pendingRestoreUris = uris
                        val pendingIntent = repository.createRestoreRequest(uris)
                        if (pendingIntent != null && restoreRequestLauncher != null) {
                            restoreRequestLauncher?.invoke(pendingIntent)
                        } else {
                            pendingRestoreUris = emptyList()
                            showOperationFeedback(
                                title = "Couldn't undo trash",
                                subtitle = "Enable Media management access in Settings",
                                isError = true
                            )
                        }
                    }
                }

                is com.prantiux.pixelgallery.ui.components.OperationUndoPayload.DeleteCopiedUris -> {
                    val uris = payload.uris
                    if (uris.isEmpty()) return@launch
                    val canSilent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)
                    if (canSilent) {
                        val deleted = repository.deleteMediaItemsDirectly(context, uris)
                        if (deleted) {
                            markLocalMutation()
                            refresh(context, showLoader = false, force = true)
                            val word = if (uris.size == 1) "item" else "items"
                            showOperationFeedback(
                                title = "Copy undone",
                                subtitle = "Removed ${uris.size} copied $word"
                            )
                        } else {
                            showOperationFeedback(
                                title = "Couldn't undo copy",
                                subtitle = "Failed removing copied files",
                                isError = true
                            )
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pendingIntent = repository.createPermanentDeleteRequest(uris)
                        if (pendingIntent != null && permanentDeleteRequestLauncher != null) {
                            pendingDeleteUris = uris
                            pendingDeleteIds = emptyList()
                            permanentDeleteRequestLauncher?.invoke(pendingIntent)
                        } else {
                            showOperationFeedback(
                                title = "Couldn't undo copy",
                                subtitle = "Enable Media management access in Settings",
                                isError = true
                            )
                        }
                    }
                }

                is com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoMovedItems -> {
                    val entries = payload.entries
                    if (entries.isEmpty()) return@launch
                    val movedBack = repository.moveEntriesBackToOriginals(entries)
                    if (movedBack > 0) {
                        markLocalMutation()
                        refresh(context, showLoader = false, force = true)
                        val word = if (movedBack == 1) "item" else "items"
                        showOperationFeedback(
                            title = "Move undone",
                            subtitle = "Returned $movedBack $word to original album"
                        )
                    } else {
                        showOperationFeedback(
                            title = "Couldn't undo move",
                            subtitle = "Original location unavailable",
                            isError = true
                        )
                    }
                }

                is com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveIn -> {
                    val files = payload.vaultedFiles
                    if (files.isEmpty()) return@launch
                    val secureRepo = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
                    val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionPin()
                    val restored = try {
                        secureRepo.restoreVaultFiles(files, pin)
                    } finally {
                        com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(pin)
                    }
                    if (restored.isNotEmpty()) {
                        updateSecureMediaCount(context)
                        markLocalMutation()
                        refresh(context, showLoader = false, force = true)
                        val word = if (restored.size == 1) "item" else "items"
                        showOperationFeedback(
                            title = "Lock undone",
                            subtitle = "Returned ${restored.size} $word from Secure Folder"
                        )
                    } else {
                        showOperationFeedback(
                            title = "Couldn't undo Secure Folder",
                            subtitle = "Failed to restore items",
                            isError = true
                        )
                    }
                }

                is com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveOut -> {
                    val entries = payload.restoredEntries
                    if (entries.isEmpty()) return@launch
                    val secureRepo = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
                    val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionPin()
                    val reSecuredFiles = mutableListOf<File>()
                    val urisToDelete = mutableListOf<android.net.Uri>()
                    try {
                        for (entry in entries) {
                            val vaulted = secureRepo.moveToSecureFolder(entry.sourceItem, pin)
                            if (vaulted != null) {
                                reSecuredFiles.add(vaulted)
                                urisToDelete.add(entry.restoredUri)
                            }
                        }
                    } finally {
                        com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(pin)
                    }
                    if (reSecuredFiles.isNotEmpty() && urisToDelete.isNotEmpty()) {
                        val canSilent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                            com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)
                        if (canSilent && repository.deleteMediaItemsDirectly(context, urisToDelete)) {
                            loadSecureMedia(context)
                            updateSecureMediaCount(context)
                            markLocalMutation()
                            refresh(context, showLoader = false, force = true)
                            val word = if (reSecuredFiles.size == 1) "item" else "items"
                            showOperationFeedback(
                                title = "Move out undone",
                                subtitle = "Moved ${reSecuredFiles.size} $word back to Secure Folder"
                            )
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            isDeletingForSecureMove = true
                            pendingDeleteUris = urisToDelete
                            pendingDeleteIds = emptyList()
                            pendingSecureFilesToRollback = reSecuredFiles
                            val pendingIntent = android.provider.MediaStore.createDeleteRequest(context.contentResolver, urisToDelete)
                            if (permanentDeleteRequestLauncher != null) {
                                permanentDeleteRequestLauncher?.invoke(pendingIntent)
                            } else {
                                withContext(Dispatchers.IO) { reSecuredFiles.forEach { if (it.exists()) it.delete() } }
                                pendingSecureFilesToRollback = emptyList()
                                isDeletingForSecureMove = false
                            }
                        }
                    } else {
                        showOperationFeedback(
                            title = "Couldn't undo move out",
                            subtitle = "Unable to return items to Secure Folder",
                            isError = true
                        )
                    }
                }
            }
        }
    }
    
    // Store URIs being processed
    private var pendingRestoreUris: List<android.net.Uri> = emptyList()
    private var pendingDeleteUris: List<android.net.Uri> = emptyList()
    private var pendingDeleteIds: List<Long> = emptyList()
    private var pendingSecureFilesToRollback: List<File> = emptyList()
    private var pendingAlbumMoveCopiedUris: List<android.net.Uri> = emptyList()
    private var pendingAlbumMoveRollbackEntries: List<com.prantiux.pixelgallery.ui.components.MovedRollbackEntry> = emptyList()
    private var pendingAlbumMoveTargetName: String = ""
    private var isDeletingForAlbumMove = false
    
    // Secure media list & count
    private val _secureMediaFlow = MutableStateFlow<List<MediaItem>>(emptyList())
    val secureMediaFlow: StateFlow<List<MediaItem>> = _secureMediaFlow.asStateFlow()

    private val _secureMediaCount = MutableStateFlow(0)
    val secureMediaCount: StateFlow<Int> = _secureMediaCount.asStateFlow()
    
    fun updateSecureMediaCount(context: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val secureRepository = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
            _secureMediaCount.value = secureRepository.getSecureMediaCount()
        }
    }

    fun loadSecureMedia(context: android.content.Context) {
        viewModelScope.launch {
            val secureRepository = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
            val items = secureRepository.getSecureMedia()
            _secureMediaFlow.value = items
            _secureMediaCount.value = items.size
        }
    }

    // Smart Search ML Indexing Status (indexedCount to totalImages)
    private val _indexingStatus = MutableStateFlow<Pair<Int, Int>>(Pair(0, 0))
    val indexingStatus: StateFlow<Pair<Int, Int>> = _indexingStatus.asStateFlow()

    fun refreshIndexingStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val totalImages = database.mediaDao().getImageCount()
                val unlabeledImages = database.mediaDao().getUnlabeledImageCount()
                val processedCount = (totalImages - unlabeledImages).coerceIn(0, totalImages)
                _indexingStatus.value = Pair(processedCount, totalImages)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun triggerManualIndexing(context: android.content.Context) {
        viewModelScope.launch {
            com.prantiux.pixelgallery.ml.ImageLabelScheduler.enqueueManualLabeling(context)
            refreshIndexingStatus()
        }
    }

    fun rebuildSearchIndex(context: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            if (::database.isInitialized) {
                database.mediaLabelDao().clearAllLabels()
                val totalImages = database.mediaDao().getImageCount()
                _indexingStatus.value = Pair(0, totalImages)
                _labelingProgress.value = Pair(0, totalImages)
                _smartAlbumsRevision.value += 1L
            }
            triggerManualIndexing(context.applicationContext)
        }
    }
    private var suppressObserverUntilMs: Long = 0L
    
    fun setTrashRequestLauncher(launcher: (android.app.PendingIntent) -> Unit) {
        trashRequestLauncher = launcher
    }
    
    fun setRestoreRequestLauncher(launcher: (android.app.PendingIntent) -> Unit) {
        restoreRequestLauncher = launcher
    }
    
    fun setPermanentDeleteRequestLauncher(launcher: (android.app.PendingIntent) -> Unit) {
        permanentDeleteRequestLauncher = launcher
    }
    
    fun setScrollbarVisible(visible: Boolean) {
        _scrollbarVisible.value = visible
    }
    
    fun setScrollbarMonth(month: String) {
        _scrollbarMonth.value = month
    }

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    private val _isSearchBarActive = MutableStateFlow(false)
    val isSearchBarActive: StateFlow<Boolean> = _isSearchBarActive.asStateFlow()

    private val _searchFocusRequestId = MutableStateFlow(0L)
    val searchFocusRequestId: StateFlow<Long> = _searchFocusRequestId.asStateFlow()

    private val _topMlLabels = MutableStateFlow<List<String>>(emptyList())
    val topMlLabels: StateFlow<List<String>> = _topMlLabels.asStateFlow()

    fun loadTopMlLabels() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val hidden = _hiddenAlbums.value.toList()
                val allLabels = if (hidden.isEmpty()) {
                    database.mediaLabelDao().getAllLabels()
                } else {
                    database.mediaLabelDao().getAllLabelsExcludingBuckets(hidden)
                }
                val labelCounts = mutableMapOf<String, Int>()
                allLabels.forEach { entity ->
                    entity.labels.split(",").forEach { label ->
                        val cleanLabel = label.trim().lowercase()
                        if (cleanLabel.length >= 3 && cleanLabel.any { it.isLetter() }) {
                            labelCounts[cleanLabel] = (labelCounts[cleanLabel] ?: 0) + 1
                        }
                    }
                }
                val top = labelCounts.entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .map { it.key }
                _topMlLabels.value = top
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setSearchBarActive(active: Boolean) {
        _isSearchBarActive.value = active
    }

    fun activateSearchBarAndFocus() {
        _isSearchBarActive.value = true
        _searchFocusRequestId.value += 1L
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchState: StateFlow<SearchState> = _searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isBlank()) {
                flowOf<SearchState>(SearchState.Idle)
            } else {
                flow<SearchState> {
                    emit(SearchState.Loading)
                    searchMediaFlow(query).collect { rawMedia ->
                        if (rawMedia.isEmpty()) {
                            emit(SearchState.Empty)
                        } else {
                            val matchedAlbums = rawMedia
                                .groupBy { it.bucketId }
                                .filter { it.key.isNotEmpty() && it.value.firstOrNull()?.bucketName?.isNotEmpty() == true }
                                .map { (_, items) ->
                                    SearchEngine.AlbumMatch(
                                        albumName = items.first().bucketName,
                                        items = items,
                                        matchPriority = 1
                                    )
                                }
                                .sortedByDescending { it.items.size }
                                
                            emit(SearchState.Success(SearchEngine.SearchResult(
                                matchedAlbums = matchedAlbums,
                                matchedMedia = rawMedia,
                                query = query
                            )))
                        }
                    }
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchState.Idle)
    
    // Recent searches from DataStore
    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    // Media overlay state
    data class MediaOverlayState(
        val isVisible: Boolean = false,
        val mediaType: String = "photos",
        val albumId: String = "all",
        val selectedIndex: Int = 0,
        val searchQuery: String? = null,
        val selectedItemId: Long? = null,
        val selectedItem: MediaItem? = null,
        val isEditing: Boolean = false,
        val searchFilter: String? = null,
        val launchId: Long = 0L,
        val suppressHeroClose: Boolean = false,
        val heroItemIds: Set<Long>? = null
    )

    private val _overlayState = MutableStateFlow(MediaOverlayState())
    val overlayState: StateFlow<MediaOverlayState> = _overlayState.asStateFlow()

    data class ShareSheetState(
        val isVisible: Boolean = false,
        val items: List<MediaItem> = emptyList(),
        val fromOverlay: Boolean = false,
        val heroItemId: Long? = null
    )

    private val _shareSheetState = MutableStateFlow(ShareSheetState())
    val shareSheetState: StateFlow<ShareSheetState> = _shareSheetState.asStateFlow()

    fun openShareForItems(
        items: List<MediaItem>,
        fromOverlay: Boolean = false,
        heroItemId: Long? = items.firstOrNull()?.id
    ) {
        val shareable = items.filter { it.uri.scheme != "secure" }
        if (shareable.isEmpty()) return
        _shareSheetState.value = ShareSheetState(
            isVisible = true,
            items = shareable,
            fromOverlay = fromOverlay,
            heroItemId = heroItemId
        )
    }

    fun dismissShareSheet() {
        _shareSheetState.value = ShareSheetState()
    }

    suspend fun getMediaItemById(id: Long): MediaItem? = withContext(Dispatchers.IO) {
        if (!::database.isInitialized) return@withContext null
        database.mediaDao().getMediaByIdsChunked(listOf(id)).firstOrNull()?.toMediaItem()
    }

    private val _externalMediaItem = MutableStateFlow<MediaItem?>(null)
    val externalMediaItem: StateFlow<MediaItem?> = _externalMediaItem.asStateFlow()

    // ═════════════════════════════════════════════════════════════════════════════════
    // ROOM AS SINGLE SOURCE OF TRUTH (Phase 3 - ROOM FIRST CLEAN CUT)
    // All media data flows from Room; MediaStore is for syncing only
    // ═════════════════════════════════════════════════════════════════════════════════
    
    private val initLock = Any()

    // Database ready state - triggers reactive reconnection of flows
    private val _databaseReady = MutableStateFlow(false)
    private val _albumsRefreshTrigger = MutableStateFlow(0L)
    private val _albumsLoaded = MutableStateFlow(false)
    val albumsLoaded: StateFlow<Boolean> = _albumsLoaded.asStateFlow()
    
    // ─────────────────────────────────────────────────────────────────────────────────
    // PRIMARY FLOW: Media from Room (sorted by user preference)
    // ─────────────────────────────────────────────────────────────────────────────────
    private var lastSyncCompletedMs = 0L

    private val mediaEntitiesFlow: StateFlow<List<MediaEntity>> = _databaseReady
        .flatMapLatest { ready ->
            if (!ready) {
                flowOf(emptyList())
            } else {
                _sortMode.flatMapLatest { sortMode ->
                    when (sortMode) {
                        SortMode.DATE_DESC -> database.mediaDao().getMediaByDateDesc()
                        SortMode.DATE_ASC -> database.mediaDao().getMediaByDateAsc()
                        SortMode.NAME_ASC -> database.mediaDao().getMediaByNameAsc()
                        SortMode.NAME_DESC -> database.mediaDao().getMediaByNameDesc()
                        SortMode.SIZE_DESC -> database.mediaDao().getMediaBySizeDesc()
                        SortMode.SIZE_ASC -> database.mediaDao().getMediaBySizeAsc()
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    /**
     * Reactive set of favorited media IDs observed separately from Pager construction so heart toggles
     * never tear down or reset Paging 3 scroll position.
     */
    val favoriteIdsSetFlow: StateFlow<Set<Long>> = _databaseReady
        .flatMapLatest { ready ->
            if (!ready) flowOf(emptySet())
            else database.favoriteDao().getAllFavoriteIdsFlow().map { it.toSet() }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    /**
     * Lightweight integer count of favorited items for the Albums tab pill without loading MediaItems.
     */
    val favoritesCountFlow: StateFlow<Int> = combine(_databaseReady, _hiddenAlbums) { ready, hidden ->
        ready to hidden
    }.flatMapLatest { (ready, hidden) ->
        if (!ready) {
            flowOf(0)
        } else if (hidden.isEmpty()) {
            database.favoriteDao().getFavoriteCountFlow()
        } else {
            database.mediaDao().getFavoriteCountExcludingBuckets(hidden.toList())
        }
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val pickerBucketsFlow: StateFlow<List<com.prantiux.pixelgallery.data.BucketInfo>> = _databaseReady
        .flatMapLatest { ready ->
            if (!ready) flowOf(emptyList())
            else kotlinx.coroutines.flow.combine(
                database.mediaDao().getAllBucketsFlow(),
                _hiddenAlbums
            ) { buckets, hidden ->
                if (hidden.isEmpty()) buckets else buckets.filter { it.bucketId !in hidden }
            }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    
    /**
     * PRIMARY UI FLOW: All media as MediaItem (Room-first - fully reactive)
     *  
     * UI screens should observe this instead of sortedMedia.
     * Automatically updates when:
     * - Sort mode changes
     * - MediaStore sync adds/removes media
     * - Favorite status changes
     * - Database is updated
     * - Selected albums changes (Photos View filter)
     */
    val mediaFlow: StateFlow<List<MediaItem>> = _databaseReady
        .flatMapLatest { ready ->
            if (!ready) {
                flowOf(emptyList())
            } else {
                mediaEntitiesFlow
                    .combine(database.favoriteDao().getAllFavoriteIdsFlow()) { entities, favIds ->
                        withContext(Dispatchers.Default) {
                            traceGalleryPerf("mediaFlow.mapEntities") {
                                logPerfIfLarge("mediaFlow.toMediaItems", entities.size)
                                entities.toMediaItems(favIds.toSet()).toList()
                            }
                        }
                    }
                .combine(_excludedFromPhotos) { mediaItems, excludedFromPhotos ->
                    mediaItems to excludedFromPhotos
                }
                .combine(_hiddenAlbums) { (mediaItems, excludedFromPhotos), hiddenAlbums ->
                        withContext(Dispatchers.Default) {
                            if (BuildConfig.DEBUG) {
                                android.util.Log.d("PHOTOS_FILTER", "mediaFlow: Media count before filter: ${mediaItems.size}")
                                android.util.Log.d("PHOTOS_FILTER", "mediaFlow: Excluded albums: ${excludedFromPhotos.size} album(s)")
                            }

                            logPerfIfLarge("mediaFlow.albumFilter", mediaItems.size)

                            val excludedAll = excludedFromPhotos + hiddenAlbums
                            val filtered = if (excludedAll.isEmpty()) {
                                mediaItems
                            } else {
                                mediaItems.filter { it.bucketId !in excludedAll }
                            }

                            if (BuildConfig.DEBUG) {
                                android.util.Log.d("PHOTOS_FILTER", "mediaFlow: Media count after filter: ${filtered.size}")
                            }

                            filtered.toList()
                        }
                    }
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .conflate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    /**
     * Unfiltered device media flow for external system picker (ACTION_GET_CONTENT / ACTION_PICK).
     */
    fun pagedPickerMediaFlow(
        bucketId: String?,
        mediaMode: Int,
        exactMimes: List<String>
    ): kotlinx.coroutines.flow.Flow<PagingData<MediaItem>> {
        val normalizedMimes = exactMimes.map { it.lowercase() }.ifEmpty { listOf("") }
        val hasExactMimes = if (exactMimes.isEmpty()) 0 else 1
        return kotlinx.coroutines.flow.combine(_databaseReady, _hiddenAlbums) { ready, hidden ->
            ready to hidden
        }.flatMapLatest { (ready, hidden) ->
            if (!ready) {
                flowOf(PagingData.empty())
            } else {
                val safeHidden = hidden.toList().ifEmpty { listOf("__none__") }
                val hasHidden = if (hidden.isEmpty()) 0 else 1
                Pager(
                    config = PagingConfig(pageSize = 100, initialLoadSize = 100, enablePlaceholders = false, prefetchDistance = 150),
                    pagingSourceFactory = {
                        database.mediaDao().getPagedPickerMedia(
                            bucketId = bucketId,
                            hasHiddenBuckets = hasHidden,
                            hiddenIds = safeHidden,
                            mediaMode = mediaMode,
                            hasExactMimes = hasExactMimes,
                            exactMimes = normalizedMimes
                        )
                    }
                ).flow.map { pagingData ->
                    pagingData.map { entity -> entity.toMediaItem(isFavorite = false) }
                }
            }
        }
    }

    /**
     * PAGED MEDIA FLOW: Primary UI Flow for Paging 3 (Infinite Scroll)
     */
    private data class PagedMediaState(
        val ready: Boolean,
        val selected: Set<String>?,
        val hidden: Set<String>,
        val sortMode: SortMode,
        val isDay: Boolean
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val pagedMediaFlow: kotlinx.coroutines.flow.Flow<PagingData<MediaGridItem>> = _databaseReady
        .flatMapLatest { ready ->
            if (!ready) {
                flowOf(PagingData.empty())
            } else {
                kotlinx.coroutines.flow.combine(
                    _excludedFromPhotos,
                    _hiddenAlbums,
                    _sortMode,
                    _gridType
                ) { excluded, hidden, sortMode, gridType ->
                    PagedMediaState(true, null, excluded + hidden, sortMode, gridType.isDay)
                }
                .distinctUntilChanged()
                .flatMapLatest { state ->
                    val effectiveSelected = if (state.selected == null) null else state.selected - state.hidden
                    if (effectiveSelected != null && effectiveSelected.isEmpty()) {
                        flowOf(PagingData.empty())
                    } else {
                        Pager(
                            config = PagingConfig(
                                pageSize = 120,
                                initialLoadSize = 180,
                                enablePlaceholders = false,
                                prefetchDistance = 300
                            ),
                            pagingSourceFactory = {
                                if (effectiveSelected == null) {
                                    if (state.hidden.isEmpty()) {
                                        when (state.sortMode) {
                                            SortMode.DATE_DESC -> database.mediaDao().getPagedMediaByDateDesc()
                                            SortMode.DATE_ASC -> database.mediaDao().getPagedMediaByDateAsc()
                                            SortMode.NAME_ASC -> database.mediaDao().getPagedMediaByNameAsc()
                                            SortMode.NAME_DESC -> database.mediaDao().getPagedMediaByNameDesc()
                                            SortMode.SIZE_DESC -> database.mediaDao().getPagedMediaBySizeDesc()
                                            SortMode.SIZE_ASC -> database.mediaDao().getPagedMediaBySizeAsc()
                                        }
                                    } else {
                                        val hiddenList = state.hidden.toList()
                                        when (state.sortMode) {
                                            SortMode.DATE_DESC -> database.mediaDao().getPagedMediaExcludingBucketsDateDesc(hiddenList)
                                            SortMode.DATE_ASC -> database.mediaDao().getPagedMediaExcludingBucketsDateAsc(hiddenList)
                                            SortMode.NAME_ASC -> database.mediaDao().getPagedMediaExcludingBucketsNameAsc(hiddenList)
                                            SortMode.NAME_DESC -> database.mediaDao().getPagedMediaExcludingBucketsNameDesc(hiddenList)
                                            SortMode.SIZE_DESC -> database.mediaDao().getPagedMediaExcludingBucketsSizeDesc(hiddenList)
                                            SortMode.SIZE_ASC -> database.mediaDao().getPagedMediaExcludingBucketsSizeAsc(hiddenList)
                                        }
                                    }
                                } else {
                                    val selectedList = effectiveSelected.toList()
                                    when (state.sortMode) {
                                        SortMode.DATE_DESC -> database.mediaDao().getPagedMediaByBucketIdsDateDesc(selectedList)
                                        SortMode.DATE_ASC -> database.mediaDao().getPagedMediaByBucketIdsDateAsc(selectedList)
                                        SortMode.NAME_ASC -> database.mediaDao().getPagedMediaByBucketIdsNameAsc(selectedList)
                                        SortMode.NAME_DESC -> database.mediaDao().getPagedMediaByBucketIdsNameDesc(selectedList)
                                        SortMode.SIZE_DESC -> database.mediaDao().getPagedMediaByBucketIdsSizeDesc(selectedList)
                                        SortMode.SIZE_ASC -> database.mediaDao().getPagedMediaByBucketIdsSizeAsc(selectedList)
                                    }
                                }
                            }
                        ).flow
                        .map { pagingData ->
                            val showDateHeaders = state.sortMode == SortMode.DATE_DESC || state.sortMode == SortMode.DATE_ASC
                            val mapped: androidx.paging.PagingData<MediaGridItem> = pagingData.map { entity ->
                                MediaGridItem.Media(entity.toMediaItem(isFavorite = false))
                            }
                            if (!showDateHeaders) {
                                mapped
                            } else {
                                mapped.insertSeparators { before: MediaGridItem?, after: MediaGridItem? ->
                                    if (after == null) return@insertSeparators null
                                    val afterMedia = after as? MediaGridItem.Media ?: return@insertSeparators null
                                    val beforeMedia = before as? MediaGridItem.Media

                                    val beforeGroup = beforeMedia?.let { if (state.isDay) it.mediaItem.dateGroupDay else it.mediaItem.dateGroupMonth }
                                    val afterGroup = if (state.isDay) afterMedia.mediaItem.dateGroupDay else afterMedia.mediaItem.dateGroupMonth

                                    if (beforeGroup != afterGroup) {
                                        val displayDate = formatDisplayDate(afterMedia.mediaItem.dateAdded * 1000L, state.isDay)
                                        MediaGridItem.Header(displayDate = displayDate, dateGroupKey = afterGroup)
                                    } else {
                                        null
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }.cachedIn(viewModelScope)

    /**
     * ALL ALBUMS FLOW: Complete album list from Room (UNFILTERED)
     * 
     * Shows ALL albums regardless of Photos View album selection.
     * Used by Settings screen to display full album list with checkboxes.
     * Does NOT apply _selectedAlbums filter.
     */
    val allAlbumsFlow: StateFlow<List<Album>> = combine(_databaseReady, _albumsRefreshTrigger) { ready, _ -> ready }
        .flatMapLatest { ready ->
            if (!ready) {
                flowOf(emptyList())
            } else {
                database.mediaDao().getAllBucketsFlow()
                    .mapLatest { buckets ->
                        withContext(Dispatchers.IO) {
                            traceGalleryPerf("allAlbumsFlow.fromRoom") {
                                val mediaDao = database.mediaDao()
                                val latestCoverByBucket = mediaDao.getLatestCoverPerBucket().associateBy { it.bucketId }
                                buckets.mapIndexedNotNull { index, bucket ->
                                    val topMedia = if (index < 4) {
                                        mediaDao.getTopMediaForBucket(bucket.bucketId, 6)
                                    } else {
                                        listOfNotNull(latestCoverByBucket[bucket.bucketId])
                                    }
                                    if (topMedia.isNotEmpty()) {
                                        Album(
                                            id = bucket.bucketId,
                                            name = bucket.bucketName ?: "Unknown",
                                            coverUri = android.net.Uri.parse(topMedia.first().uri),
                                            itemCount = bucket.count,
                                            bucketDisplayName = bucket.bucketName ?: "Unknown",
                                            topMediaUris = topMedia.map { android.net.Uri.parse(it.uri) },
                                            topMediaItems = topMedia.map { it.toMediaItem() }
                                        )
                                    } else null
                                }.also { mapped ->
                                    if (mapped.isNotEmpty() || (!isSyncing && !_isLoading.value)) {
                                        _albumsLoaded.value = true
                                    }
                                    if (BuildConfig.DEBUG) {
                                        android.util.Log.d(
                                            "ALBUMS_FLOW",
                                            "Emitted ${mapped.size} album(s) from ${buckets.size} buckets (isSyncing=$isSyncing)"
                                        )
                                    }
                                }
                            }
                        }
                    }
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .conflate()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    
    /**
     * ALBUMS FLOW: Filtered album list
     * 
     * Derives from allAlbumsFlow and filters by selectedAlbums.
     */
    val albumsFlow: StateFlow<List<Album>> = allAlbumsFlow
        .combine(_excludedFromPhotos) { albums, excluded ->
            if (excluded.isEmpty()) albums else albums.filterNot { it.id in excluded }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    
    /**
     * CATEGORIZED ALBUMS FLOW: Albums categorized into main/other (Room-first)
     * 
     * Derived from albumsFlow, splits albums into:
     * - mainAlbums: First 4 albums (top albums by item count)
     * - otherAlbums: Remaining albums
     */
    val categorizedAlbumsFlow: StateFlow<CategorizedAlbums> = albumsFlow
        .map { albums ->
            CategorizedAlbums(
                mainAlbums = albums.take(4),
                otherAlbums = albums.drop(4)
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CategorizedAlbums(emptyList(), emptyList())
        )
    
    /**
     * ALL CATEGORIZED ALBUMS FLOW: Complete album list categorized (UNFILTERED)
     * 
     * Derived from allAlbumsFlow (not filtered by _selectedAlbums).
     * Used by Settings screen to show ALL albums with checkboxes.
     * - mainAlbums: First 4 albums (top albums by item count)
     * - otherAlbums: Remaining albums
     */
    val allCategorizedAlbumsFlow: StateFlow<CategorizedAlbums> = allAlbumsFlow
        .map { albums ->
            CategorizedAlbums(
                mainAlbums = albums.take(4),
                otherAlbums = albums.drop(4)
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CategorizedAlbums(emptyList(), emptyList())
        )
    
    /**
     * SEARCH FLOW: Search results from Room (Room-first)
     * 
     * Searches directly in Room database.
     * Updates automatically as search query changes.
     */
    fun searchMediaFlow(query: String): kotlinx.coroutines.flow.Flow<List<MediaItem>> {
        if (query.isBlank() || !_databaseReady.value || !::database.isInitialized) {
            return kotlinx.coroutines.flow.flowOf(emptyList())
        }

        val normalizedQuery = query.lowercase(java.util.Locale.getDefault()).trim()

        // DETECT FILTERS with word-boundary matching
        val dateFilter = detectSearchDateFilter(normalizedQuery)
        val typeFilter = detectSearchMediaTypeFilter(normalizedQuery)
        val sizeFilter = detectSearchSizeFilter(normalizedQuery)
        val cleanQuery = removeKeywords(normalizedQuery)

        val isScreenshotQuery = Regex("\\b(screenshots?|ss|screen\\s*captures?)\\b").containsMatchIn(normalizedQuery)
        val isCameraQuery = Regex("\\b(camera|dcim|shots?)\\b").containsMatchIn(normalizedQuery)
        val isGifQuery = Regex("\\b(gifs?|animations?|animated)\\b").containsMatchIn(normalizedQuery)
        val isFavoriteQuery = Regex("\\bfav(ou)?rites?\\b").containsMatchIn(normalizedQuery)
        val isSelfieQuery = Regex("\\bselfies?\\b").containsMatchIn(normalizedQuery)

        // SELECT BASE STRUCTURAL QUERY (pass empty text filter so ML labels + text can both match on top)
        val structuralFlow: kotlinx.coroutines.flow.Flow<List<MediaEntity>> = when {
            isScreenshotQuery -> database.mediaDao().searchScreenshotsOnly()
            isCameraQuery -> database.mediaDao().searchByCameraOnly()
            isGifQuery -> database.mediaDao().searchByGifOnly()
            typeFilter != null && sizeFilter != null && dateFilter != null -> {
                val (isVideo, _) = parseMediaTypeFilter(typeFilter)
                val (minSize, maxSize, _) = parseSizeFilter(sizeFilter)
                val (startMs, endMs, _) = parseDateFilter(dateFilter)
                database.mediaDao().searchByTypeAndSizeAndDate(
                    query = "",
                    isVideo = isVideo,
                    minSize = minSize,
                    maxSize = maxSize,
                    startMs = startMs,
                    endMs = endMs
                )
            }
            typeFilter != null && dateFilter != null -> {
                val (isVideo, _) = parseMediaTypeFilter(typeFilter)
                val (startMs, endMs, _) = parseDateFilter(dateFilter)
                database.mediaDao().searchByTypeAndDate(
                    query = "",
                    isVideo = isVideo,
                    startMs = startMs,
                    endMs = endMs
                )
            }
            typeFilter != null && sizeFilter != null -> {
                val (isVideo, _) = parseMediaTypeFilter(typeFilter)
                val (minSize, maxSize, _) = parseSizeFilter(sizeFilter)
                database.mediaDao().searchByTypeAndSize(
                    query = "",
                    isVideo = isVideo,
                    minSize = minSize,
                    maxSize = maxSize
                )
            }
            sizeFilter != null && dateFilter != null -> {
                val (minSize, maxSize, _) = parseSizeFilter(sizeFilter)
                val (startMs, endMs, _) = parseDateFilter(dateFilter)
                database.mediaDao().searchBySizeAndDate(
                    query = "",
                    minSize = minSize,
                    maxSize = maxSize,
                    startMs = startMs,
                    endMs = endMs
                )
            }
            typeFilter != null -> {
                val (isVideo, _) = parseMediaTypeFilter(typeFilter)
                database.mediaDao().searchByMediaType(query = "", isVideo = isVideo)
            }
            sizeFilter != null -> {
                val (minSize, maxSize, _) = parseSizeFilter(sizeFilter)
                database.mediaDao().searchBySize(query = "", minSize = minSize, maxSize = maxSize)
            }
            dateFilter != null -> {
                val (startMs, endMs, _) = parseDateFilter(dateFilter)
                database.mediaDao().searchByDateRange(query = "", startMs = startMs, endMs = endMs)
            }
            else -> database.mediaDao().getMediaByDateDesc()
        }

        return kotlinx.coroutines.flow.combine(
            structuralFlow,
            database.mediaLabelDao().observeAllLabels(),
            database.favoriteDao().getAllFavoriteIdsFlow(),
            _hiddenAlbums
        ) { entities, allLabels, favIds, hiddenAlbums ->
            withContext(Dispatchers.Default) {
                logPerfIfLarge("searchMediaFlow.toMediaItems", entities.size)
                var visibleEntities = if (hiddenAlbums.isEmpty()) {
                    entities
                } else {
                    entities.filter { it.bucketId == null || it.bucketId !in hiddenAlbums }
                }
                // Apply secondary date/size/type constraints when structural branch short-circuited on screenshot/camera/gif
                if (isScreenshotQuery || isCameraQuery || isGifQuery) {
                    if (dateFilter != null) {
                        val (startSec, endSec, _) = parseDateFilter(dateFilter)
                        visibleEntities = visibleEntities.filter { it.dateAdded in startSec..endSec }
                    }
                    if (sizeFilter != null) {
                        val (minSize, maxSize, _) = parseSizeFilter(sizeFilter)
                        visibleEntities = visibleEntities.filter { it.size in minSize..maxSize }
                    }
                    if (typeFilter == SearchEngine.MediaTypeFilter.Videos) {
                        visibleEntities = visibleEntities.filter { it.isVideo }
                    } else if (typeFilter == SearchEngine.MediaTypeFilter.Photos) {
                        visibleEntities = visibleEntities.filter { !it.isVideo }
                    }
                }
                val baseItems = visibleEntities.toMediaItems(favIds.toSet())
                val favFiltered = if (isFavoriteQuery) baseItems.filter { it.isFavorite } else baseItems
                val candidateItems = if (isSelfieQuery) {
                    val selfieIds = allLabels.mapNotNull { labelEntity ->
                        val parsed = SearchResultFilter.parseLabelsWithConfidence(labelEntity.labelsWithConfidence)
                        val hasFaceSignal = parsed.any {
                            it.label.lowercase() in setOf("face", "portrait", "person", "smile") && it.confidence >= 0.72f
                        }
                        if (hasFaceSignal) labelEntity.mediaId else null
                    }.toSet()
                    val allowVideos = typeFilter == SearchEngine.MediaTypeFilter.Videos
                    favFiltered.filter { item ->
                        (allowVideos || !item.isVideo) && (
                            item.id in selfieIds ||
                                item.displayName.contains("selfie", ignoreCase = true) ||
                                item.bucketName.contains("selfie", ignoreCase = true) ||
                                item.bucketName.contains("front", ignoreCase = true)
                            )
                    }
                } else {
                    favFiltered
                }
                if (cleanQuery.isBlank()) {
                    candidateItems
                } else {
                    val mlMatches = SearchResultFilter.filterAndRankMedia(
                        query = cleanQuery,
                        matchedLabels = allLabels,
                        mediaItems = candidateItems,
                        hardFilter = true
                    )
                    val textMatches = candidateItems.filter {
                        it.displayName.contains(cleanQuery, ignoreCase = true) ||
                            it.bucketName.contains(cleanQuery, ignoreCase = true)
                    }
                    (mlMatches + textMatches).distinctBy { it.id }
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // HELPER FUNCTIONS FOR SEARCH FILTER DETECTION & PARSING
    // ─────────────────────────────────────────────────────────────────────

    private fun detectSearchDateFilter(query: String): SearchEngine.DateFilter? {
        return when {
            SEARCH_TODAY_REGEX.containsMatchIn(query) -> SearchEngine.DateFilter.Today
            SEARCH_YESTERDAY_REGEX.containsMatchIn(query) -> SearchEngine.DateFilter.Yesterday
            SEARCH_THIS_WEEK_REGEX.containsMatchIn(query) -> SearchEngine.DateFilter.ThisWeek
            SEARCH_LAST_WEEK_REGEX.containsMatchIn(query) -> SearchEngine.DateFilter.LastWeek
            SEARCH_THIS_MONTH_REGEX.containsMatchIn(query) -> SearchEngine.DateFilter.ThisMonth
            SEARCH_LAST_MONTH_REGEX.containsMatchIn(query) -> SearchEngine.DateFilter.LastMonth
            SEARCH_YEAR_REGEX.containsMatchIn(query) -> {
                val year = SEARCH_YEAR_REGEX.find(query)?.value?.toIntOrNull()
                if (year != null) SearchEngine.DateFilter.Year(year) else null
            }
            else -> SEARCH_MONTH_REGEXES.firstOrNull { (regex, _) ->
                regex.containsMatchIn(query)
            }?.second?.let { month -> SearchEngine.DateFilter.Month(month) }
        }
    }

    private fun detectSearchMediaTypeFilter(query: String): SearchEngine.MediaTypeFilter? {
        return when {
            SEARCH_VIDEOS_REGEX.containsMatchIn(query) -> SearchEngine.MediaTypeFilter.Videos
            SEARCH_PHOTOS_REGEX.containsMatchIn(query) -> SearchEngine.MediaTypeFilter.Photos
            SEARCH_GIFS_REGEX.containsMatchIn(query) -> SearchEngine.MediaTypeFilter.Gifs
            SEARCH_SCREENSHOTS_REGEX.containsMatchIn(query) -> SearchEngine.MediaTypeFilter.Screenshots
            SEARCH_CAMERA_REGEX.containsMatchIn(query) -> SearchEngine.MediaTypeFilter.Camera
            else -> null
        }
    }

    private fun detectSearchSizeFilter(query: String): SearchEngine.SizeFilter? {
        return when {
            SEARCH_SMALL_REGEX.containsMatchIn(query) -> SearchEngine.SizeFilter.Small
            SEARCH_MEDIUM_REGEX.containsMatchIn(query) -> SearchEngine.SizeFilter.Medium
            SEARCH_LARGE_REGEX.containsMatchIn(query) -> SearchEngine.SizeFilter.Large
            else -> null
        }
    }

    private fun removeKeywords(query: String): String {
        var cleaned = query
        for (regex in SEARCH_STRIP_KEYWORD_REGEXES) {
            cleaned = cleaned.replace(regex, "")
        }
        return cleaned.trim().replace(SEARCH_WHITESPACE_REGEX, " ")
    }
    
    private fun parseMediaTypeFilter(filter: SearchEngine.MediaTypeFilter): Pair<Boolean, String> {
        return when (filter) {
            SearchEngine.MediaTypeFilter.Photos -> Pair(false, "Photos")
            SearchEngine.MediaTypeFilter.Videos -> Pair(true, "Videos")
            SearchEngine.MediaTypeFilter.Gifs -> Pair(false, "GIFs")
            SearchEngine.MediaTypeFilter.Screenshots -> Pair(false, "Screenshots")
            SearchEngine.MediaTypeFilter.Camera -> Pair(false, "Camera Roll")
            SearchEngine.MediaTypeFilter.Favourites -> Pair(false, "Favourites")
            SearchEngine.MediaTypeFilter.Selfies -> Pair(false, "Selfies")
        }
    }
    
    private fun parseSizeFilter(filter: SearchEngine.SizeFilter): Triple<Long, Long, String> {
        val fiveMB = 5 * 1024 * 1024L
        val hundredMB = 100 * 1024 * 1024L
        
        return when (filter) {
            SearchEngine.SizeFilter.Small -> Triple(0L, fiveMB, "Small (<5MB)")
            SearchEngine.SizeFilter.Medium -> Triple(fiveMB, hundredMB, "Medium (5-100MB)")
            SearchEngine.SizeFilter.Large -> Triple(hundredMB, Long.MAX_VALUE, "Large (>100MB)")
        }
    }
    
    private fun parseDateFilter(filter: SearchEngine.DateFilter): Triple<Long, Long, String> {
        val cal = java.util.Calendar.getInstance()
        val now = System.currentTimeMillis()
        val toSeconds: (Long) -> Long = { ms -> ms / 1000L }
        
        return when (filter) {
            SearchEngine.DateFilter.Today -> {
                cal.apply {
                    timeInMillis = now
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                val endMs = startMs + (24 * 60 * 60 * 1000L) - 1
                Triple(toSeconds(startMs), toSeconds(endMs), "Today")
            }
            SearchEngine.DateFilter.Yesterday -> {
                cal.apply {
                    timeInMillis = now
                    add(java.util.Calendar.DAY_OF_YEAR, -1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                val endMs = startMs + (24 * 60 * 60 * 1000L) - 1
                Triple(toSeconds(startMs), toSeconds(endMs), "Yesterday")
            }
            SearchEngine.DateFilter.ThisWeek -> {
                cal.apply {
                    timeInMillis = now
                    set(java.util.Calendar.DAY_OF_WEEK, firstDayOfWeek)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                val endMs = now
                Triple(toSeconds(startMs), toSeconds(endMs), "This Week")
            }
            SearchEngine.DateFilter.LastWeek -> {
                cal.apply {
                    timeInMillis = now
                    add(java.util.Calendar.WEEK_OF_YEAR, -1)
                    set(java.util.Calendar.DAY_OF_WEEK, firstDayOfWeek)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                val endMs = startMs + (7 * 24 * 60 * 60 * 1000L) - 1
                Triple(toSeconds(startMs), toSeconds(endMs), "Last Week")
            }
            SearchEngine.DateFilter.ThisMonth -> {
                cal.apply {
                    timeInMillis = now
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                val endMs = now
                Triple(toSeconds(startMs), toSeconds(endMs), "This Month")
            }
            SearchEngine.DateFilter.LastMonth -> {
                cal.apply {
                    timeInMillis = now
                    add(java.util.Calendar.MONTH, -1)
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                cal.add(java.util.Calendar.MONTH, 1)
                cal.add(java.util.Calendar.MILLISECOND, -1)
                val endMs = cal.timeInMillis
                Triple(toSeconds(startMs), toSeconds(endMs), "Last Month")
            }
            is SearchEngine.DateFilter.Year -> {
                cal.apply {
                    timeInMillis = now
                    set(java.util.Calendar.YEAR, filter.year)
                    set(java.util.Calendar.DAY_OF_YEAR, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                }
                val startMs = cal.timeInMillis
                cal.add(java.util.Calendar.YEAR, 1)
                cal.add(java.util.Calendar.MILLISECOND, -1)
                val endMs = cal.timeInMillis
                Triple(toSeconds(startMs), toSeconds(endMs), "${filter.year}")
            }
            is SearchEngine.DateFilter.Month -> {
                cal.apply {
                    timeInMillis = now
                    set(java.util.Calendar.MONTH, filter.month)
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                    if (timeInMillis > now) {
                        add(java.util.Calendar.YEAR, -1)
                    }
                }
                val startMs = cal.timeInMillis
                val monthName = java.text.SimpleDateFormat("MMMM", java.util.Locale.getDefault()).format(cal.time)
                cal.add(java.util.Calendar.MONTH, 1)
                cal.add(java.util.Calendar.MILLISECOND, -1)
                val endMs = cal.timeInMillis
                Triple(toSeconds(startMs), toSeconds(endMs), monthName)
            }
        }
    }
    
    /**
     * ALBUM MEDIA FLOW: Media from specific album (Room-first, pure DAO)
     * 
     * Returns only media from the specified bucketId.
     * Updates automatically when album media changes.
     * 
     * Special case: "all" returns all media via mediaFlow.
     */
    fun albumMediaFlow(bucketId: String): kotlinx.coroutines.flow.Flow<List<MediaItem>> {
        // Special case: "all" means all media, not a specific bucket
        if (bucketId == "all") {
            return mediaFlow
        }
        
        return _databaseReady
            .filter { it }
            .take(1)
            .flatMapLatest {
                kotlinx.coroutines.flow.combine(
                    database.mediaDao().getMediaByBucket(bucketId),
                    database.favoriteDao().getAllFavoriteIdsFlow()
                ) { entities, favIds ->
                    withContext(Dispatchers.Default) {
                        logPerfIfLarge("albumMediaFlow.toMediaItems", entities.size)
                        entities
                            .toMediaItems(favIds.toSet())
                            .sortedByDescending { it.dateAdded }
                            .toList()
                    }
                }
            }
            .flowOn(Dispatchers.Default)
            .conflate()
    }

    private val _activeAlbumOverlayId = MutableStateFlow<String?>(null)
    val activeAlbumOverlayId: StateFlow<String?> = _activeAlbumOverlayId.asStateFlow()

    private var activeAlbumOverlayContext: Context? = null

    val activeAlbumOverlayMedia: StateFlow<List<MediaItem>> = _activeAlbumOverlayId
        .flatMapLatest { id ->
            val ctx = activeAlbumOverlayContext
            when {
                id.isNullOrBlank() -> flowOf(emptyList())
                com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator.isSmartAlbum(id) && ctx != null -> {
                    kotlinx.coroutines.flow.combine(
                        _databaseReady,
                        database.mediaLabelDao().observeAllLabels(),
                        database.favoriteDao().getAllFavoriteIdsFlow(),
                        _hiddenAlbums,
                        _smartAlbumsRevision
                    ) { ready, _, _, hidden, _ ->
                        ready to hidden
                    }.flatMapLatest { (ready, hidden) ->
                        if (!ready) {
                            flowOf(emptyList())
                        } else {
                            kotlinx.coroutines.flow.flow {
                                val smartMedia = withContext(Dispatchers.Default) {
                                    com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator.getMediaForSmartAlbum(ctx, id, hidden)
                                        .sortedByDescending { it.dateAdded }
                                }
                                emit(smartMedia)
                            }
                        }
                    }
                }
                com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator.isSmartAlbum(id) -> flowOf(emptyList())
                else -> albumMediaFlow(id)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setActiveAlbumForOverlay(albumId: String?, context: Context? = null) {
        if (context != null) {
            activeAlbumOverlayContext = context.applicationContext
        }
        _activeAlbumOverlayId.value = albumId
    }

    /**
     * PAGED ALBUM MEDIA FLOW: Media from specific album for Paging 3
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun pagedAlbumMediaFlow(context: Context, bucketId: String): kotlinx.coroutines.flow.Flow<PagingData<MediaGridItem>> {
        if (bucketId == "all") {
            return pagedMediaFlow
        }
        
        if (SmartAlbumGenerator.isSmartAlbum(bucketId)) {
            if (!_databaseReady.value || !::database.isInitialized) {
                return flowOf(PagingData.empty())
            }
            return kotlinx.coroutines.flow.combine(
                _gridType,
                database.mediaLabelDao().observeAllLabels(),
                database.favoriteDao().getAllFavoriteIdsFlow(),
                _hiddenAlbums
            ) { _, _, _, hiddenAlbums -> hiddenAlbums }
                .flatMapLatest { hiddenAlbums ->
                    flow {
                        val smartMedia = withContext(Dispatchers.IO) {
                            try {
                                SmartAlbumGenerator.getMediaForSmartAlbum(context, bucketId, hiddenAlbums)
                                    .sortedByDescending { it.dateAdded }
                            } catch (e: Exception) {
                                emptyList()
                            }
                        }

                        val gridItems = smartMedia.map { MediaGridItem.Media(it) }
                        emit(PagingData.from(gridItems))
                    }
                }
        }
        
        return kotlinx.coroutines.flow.combine(
            _databaseReady,
            _gridType
        ) { ready, type ->
            Pair(ready, type)
        }.flatMapLatest { (ready, type) ->
            if (!ready) {
                flowOf(PagingData.empty())
            } else {
                Pager(
                    config = PagingConfig(pageSize = 100, enablePlaceholders = false, prefetchDistance = 200),
                    pagingSourceFactory = { database.mediaDao().getPagedMediaByBucketIdsDateDesc(listOf(bucketId)) }
                ).flow
                .map { pagingData ->
                    pagingData.map { entity ->
                        MediaGridItem.Media(entity.toMediaItem(isFavorite = false))
                    }
                    .insertSeparators { before: MediaGridItem.Media?, after: MediaGridItem.Media? ->
                        if (after == null) return@insertSeparators null
                        
                        val beforeGroup = before?.let { if (type.isDay) it.mediaItem.dateGroupDay else it.mediaItem.dateGroupMonth }
                        val afterGroup = if (type.isDay) after.mediaItem.dateGroupDay else after.mediaItem.dateGroupMonth
                        
                        if (beforeGroup != afterGroup) {
                            val displayDate = formatDisplayDate(after.mediaItem.dateAdded * 1000L, type.isDay)
                            MediaGridItem.Header(displayDate = displayDate, dateGroupKey = afterGroup)
                        } else {
                            null
                        }
                    }
                }
            }
        }.cachedIn(viewModelScope)
    }
    
    /**
     * FAVORITES FLOW: Favorite media from Room via SQL INNER JOIN.
     */
    val favoritesFlow: StateFlow<List<MediaItem>> = combine(_databaseReady, _hiddenAlbums) { ready, hidden ->
        ready to hidden
    }.flatMapLatest { (ready, hidden) ->
        if (!ready) {
            flowOf(emptyList())
        } else {
            val mediaFlow = if (hidden.isEmpty()) {
                database.mediaDao().getFavoriteMedia()
            } else {
                database.mediaDao().getFavoriteMediaExcludingBuckets(hidden.toList())
            }
            mediaFlow.mapLatest { entities ->
                withContext(Dispatchers.Default) {
                    logPerfIfLarge("favoritesFlow.map", entities.size)
                    val favIdSet = entities.mapTo(HashSet(entities.size)) { it.id }
                    entities.toMediaItems(favIdSet)
                }
            }
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // DELETED: groupedMediaFlow to prevent memory spikes. We use pagedMediaFlow with insertSeparators instead.
    // ─────────────────────────────────────────────────────────────────────────────────
    // LOADER STATE: Controlled by first Room emission
    // ─────────────────────────────────────────────────────────────────────────────────
    // LOADER STATE: Handled reactively by Paging and refresh()
    
    // Background sync job for periodic updates (non-blocking)
    private var backgroundSyncJob: Job? = null

    private fun logPerfIfLarge(stage: String, size: Int) {
        if (size >= PERF_LOG_THRESHOLD) {
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(GALLERY_PERF_TAG, "$stage size=$size")
        }
    }

    private fun <T> traceGalleryPerf(section: String, block: () -> T): T {
        return block()
    }

    private fun buildIncrementalBatchSizes(totalSize: Int): List<Int> {
        if (totalSize <= 0) return emptyList()

        val seedBatches = INCREMENTAL_MEDIA_BATCHES
            .filter { it in 1..totalSize }
            .distinct()
            .sorted()

        val baseLast = seedBatches.lastOrNull() ?: 0
        val finalStageBatches = if (totalSize > FINAL_STAGE_SPLIT_START && baseLast >= FINAL_STAGE_SPLIT_START) {
            generateSequence(baseLast + FINAL_STAGE_STEP_SIZE) { previous ->
                previous + FINAL_STAGE_STEP_SIZE
            }
                .takeWhile { it < totalSize }
                .toList()
        } else {
            emptyList()
        }

        return (seedBatches + finalStageBatches + totalSize)
            .filter { it in 1..totalSize }
            .distinct()
            .sorted()
    }

    private fun emitIncrementalMediaBatches(fullList: List<MediaItem>) = flow {
        // Obsolete function. Return the full list immediately.
        emit(fullList)
    }

    private suspend fun ensureDefaultSelectedAlbums() {
        if (!::database.isInitialized || !::settingsDataStore.isInitialized) return
        if (settingsDataStore.selectedAlbumsInitializedFlow.first()) return
        if (!_selectedAlbums.value.isNullOrEmpty()) return
        withContext(Dispatchers.IO) {
            try {
                val distinctBucketIds = database.mediaDao()
                    .getAllBuckets()
                    .map { it.bucketId }
                    .toSet()

                if (distinctBucketIds.isNotEmpty()) {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d("PHOTOS_FILTER", "Applying default selection: ${distinctBucketIds.size} albums")
                    }
                    settingsDataStore.saveSelectedAlbums(distinctBucketIds)
                    _selectedAlbums.value = distinctBucketIds
                } else if (BuildConfig.DEBUG) {
                    android.util.Log.d("PHOTOS_FILTER", "No albums found in Room database")
                }
            } catch (e: Exception) {
                Log.e("PHOTOS_FILTER", "Error applying default album selection", e)
            }
        }
    }

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        synchronized(initLock) {
            if (::database.isInitialized) return

            repository = MediaRepository(appContext)
            albumRepository = AlbumRepository(appContext)
            recentSearchesDataStore = RecentSearchesDataStore(appContext)
            settingsDataStore = SettingsDataStore(appContext)
            database = AppDatabase.getDatabase(appContext)
        }

        // Trigger reactive reconnection of flows
        _databaseReady.value = true

        // Observe WorkManager for ML labeling progress
        observeLabelingProgress(appContext)

        // Update fully selected date groups whenever selection changes (debounced so rapid drag-select doesn't thrash SQLite)
        viewModelScope.launch {
            _selectedItems.collectLatest { selectedIds ->
                if (selectedIds.isEmpty()) {
                    _fullySelectedDateGroups.value = emptySet()
                    return@collectLatest
                }

                delay(100)
                withContext(Dispatchers.IO) {
                    val entities = database.mediaDao().getMediaByIdsChunked(selectedIds.toList())
                    val dayGroups = entities.groupBy { it.dateGroupDay }
                    val monthGroups = entities.groupBy { it.dateGroupMonth }

                    val fullySelected = mutableSetOf<String>()

                    val excludedAll = _hiddenAlbums.value + _excludedFromPhotos.value
                    val selectedBucketSet = entities.mapNotNull { it.bucketId }.toSet()

                    for ((dayKey, items) in dayGroups) {
                        if (dayKey.isEmpty()) continue
                        val visibleInDay = database.mediaDao().getMediaByDateGroupDay(dayKey).count { row ->
                            val isExcluded = row.bucketId != null && row.bucketId in excludedAll
                            !isExcluded || (selectedBucketSet.size == 1 && row.bucketId in selectedBucketSet)
                        }
                        if (visibleInDay > 0 && items.size >= visibleInDay) fullySelected.add(dayKey)
                    }

                    for ((monthKey, items) in monthGroups) {
                        if (monthKey.isEmpty()) continue
                        val visibleInMonth = database.mediaDao().getMediaByDateGroupMonth(monthKey).count { row ->
                            val isExcluded = row.bucketId != null && row.bucketId in excludedAll
                            !isExcluded || (selectedBucketSet.size == 1 && row.bucketId in selectedBucketSet)
                        }
                        if (visibleInMonth > 0 && items.size >= visibleInMonth) fullySelected.add(monthKey)
                    }

                    _fullySelectedDateGroups.value = fullySelected
                }
            }
        }

        // Load recent searches from DataStore (collect in viewModelScope - will cancel when VM is cleared)
        viewModelScope.launch {
            try {
                recentSearchesDataStore.recentSearchesFlow.collect { searches ->
                    _recentSearches.value = searches
                }
            } catch (e: Exception) {
                // Ignore cancellation exceptions
            }
        }

        // Load grid type from DataStore
        viewModelScope.launch {
            try {
                settingsDataStore.gridTypeFlow.collect { type ->
                    _gridType.value = type
                }
            } catch (e: Exception) {
                // Ignore cancellation exceptions
            }
        }

        // Load excluded-from-Photos albums (exclude-list so any new folder is ON by default)
        viewModelScope.launch {
            try {
                combine(
                    settingsDataStore.excludedFromPhotosFlow,
                    settingsDataStore.excludedFromPhotosMigratedFlow
                ) { excluded, migrated ->
                    excluded to migrated
                }.collect { (excluded, migrated) ->
                    if (!migrated) {
                        val legacyInitialized = settingsDataStore.selectedAlbumsInitializedFlow.first()
                        if (legacyInitialized) {
                            val allBuckets = withContext(Dispatchers.IO) {
                                database.mediaDao().getAllBuckets().map { it.bucketId }.toSet()
                            }
                            if (allBuckets.isNotEmpty()) {
                                val legacySelected = settingsDataStore.selectedAlbumsFlow.first()
                                val migratedExcluded = allBuckets - legacySelected
                                _excludedFromPhotos.value = migratedExcluded
                                _selectedAlbums.value = null
                                settingsDataStore.saveExcludedFromPhotos(migratedExcluded)
                            }
                        } else {
                            _excludedFromPhotos.value = emptySet()
                            _selectedAlbums.value = null
                            settingsDataStore.saveExcludedFromPhotos(emptySet())
                        }
                    } else {
                        _excludedFromPhotos.value = excluded
                        _selectedAlbums.value = null
                    }
                }
            } catch (e: Exception) {
                // Ignore cancellation exceptions
            }
        }

        // Load hidden albums from DataStore
        viewModelScope.launch {
            try {
                settingsDataStore.hiddenAlbumsFlow.collect { hidden ->
                    _hiddenAlbums.value = hidden
                }
            } catch (e: Exception) {
                // Ignore cancellation exceptions
            }
        }

        // Load pinch gesture setting from DataStore
        viewModelScope.launch {
            try {
                settingsDataStore.pinchGestureEnabledFlow.collect { enabled ->
                    _pinchGestureEnabled.value = enabled
                }
            } catch (e: Exception) {
                // Ignore cancellation exceptions
            }
        }

        // Start observing MediaStore only once media permissions are granted
        if (com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(appContext)) {
            startObserving(appContext)
        }
    }

    fun setMediaPermissionsGranted(granted: Boolean, context: Context? = null) {
        val wasGranted = _mediaPermissionsGranted.value
        if (wasGranted != granted) {
            _mediaPermissionsGranted.value = granted
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("INIT_SETUP", "Media permissions granted = $granted")
            if (granted && !wasGranted && context != null) {
                val appContext = context.applicationContext
                if (!::repository.isInitialized) {
                    initialize(appContext)
                } else {
                    startObserving(appContext)
                }
                refresh(appContext, showLoader = true)
            }
        } else if (granted && context != null && com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasPartialMediaAccess(context)) {
            refresh(context.applicationContext, showLoader = false, force = true)
        }
    }

    fun isMediaEmpty(): Boolean {
        return mediaFlow.value.isEmpty()
    }

    fun refresh(context: Context, showLoader: Boolean = false, force: Boolean = false) {
        if (!com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(context)) {
            _isLoading.value = false
            return
        }
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("SYNC_ENGINE", "refresh() START: Checking repository initialization")
        if (!::database.isInitialized) {
            initialize(context)
        }

        viewModelScope.launch(Dispatchers.IO) {
            val nowMs = SystemClock.elapsedRealtime()
            if (!showLoader && !force && (nowMs - lastSyncCompletedMs) in 0L..4000L) {
                return@launch
            }

            // Defensive guard: Prevent overlapping loads
            synchronized(refreshStateLock) {
                if (isSyncing) {
                    pendingRefresh = true
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("SYNC_ENGINE", "Sync skipped (already syncing)")
                    return@launch
                }
                isSyncing = true
            }

            var streamedItemCount = 0
            if (showLoader) {
                _isLoading.value = true
            }

            val loadStart = SystemClock.elapsedRealtime()
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("SYNC_ENGINE", "refresh(): Starting delta MediaStore → Room sync")

            try {
                val syncResult = repository.syncMediaStoreDeltaToRoom(database)
                streamedItemCount = syncResult.streamedCount

                if (syncResult.changedOrAddedCount > 0 || syncResult.removedCount > 0) {
                    _smartAlbumsRevision.value += 1L
                    if (com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(context)) {
                        ensureDefaultSelectedAlbums()
                    }
                    if (allAlbumsFlow.value.isEmpty() && syncResult.changedOrAddedCount > 0) {
                        _albumsRefreshTrigger.value += 1L
                    }
                    loadTrashedItems(context, showLoader = false)
                } else if (showLoader || lastSyncCompletedMs == 0L) {
                    loadTrashedItems(context, showLoader = false)
                }

                lastSyncCompletedMs = SystemClock.elapsedRealtime()

                if (BuildConfig.DEBUG) {
                    val queryDuration = SystemClock.elapsedRealtime() - loadStart
                    android.util.Log.d(
                        "SYNC_ENGINE",
                        "Delta sync complete in ${queryDuration}ms (scanned=$streamedItemCount, changed=${syncResult.changedOrAddedCount}, removed=${syncResult.removedCount})"
                    )
                }

                if (syncResult.changedOrAddedCount > 0) {
                    scheduleDeferredLabelingIfNeeded(context)
                }
            } catch (e: Exception) {
                android.util.Log.e("SYNC_ENGINE", "Error in refresh()", e)
            } finally {
                _isLoading.value = false
                synchronized(refreshStateLock) {
                    isSyncing = false
                }
                if (streamedItemCount == 0 && allAlbumsFlow.value.isEmpty()) {
                    _albumsLoaded.value = true
                }

                val triggerPendingRefresh = synchronized(refreshStateLock) {
                    if (pendingRefresh) {
                        pendingRefresh = false
                        true
                    } else {
                        false
                    }
                }

                if (triggerPendingRefresh) {
                    refresh(context, showLoader = false, force = true)
                }
            }
        }
    }

    fun setSortMode(mode: SortMode) {
        _sortMode.value = mode
        // mediaFlow automatically updates via flatMapLatest
        // No applySorting() call needed!
    }

    // ═════════════════════════════════════════════════════════════════════
    // ═════════════════════════════════════════════════════════════════════
    // DEPRECATED: applySorting() removed
    // Room now handles sorting via SQL ORDER BY (mediaFlow flatMapLatest)
    // ═════════════════════════════════════════════════════════════════════

    fun delete(context: Context, item: MediaItem, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.delete(item)
            if (success) {
                refresh(context, showLoader = false)
            }
            onComplete(success)
        }
    }

    fun getDeleteRequest(items: List<MediaItem>) = repository.createDeleteRequest(items)
    
    // Media overlay functions
    fun showMediaOverlay(
        mediaType: String,
        albumId: String,
        selectedIndex: Int,
        searchQuery: String? = null,
        selectedItemId: Long? = null,
        searchFilter: String? = null,
        selectedItem: MediaItem? = null,
        heroItemIds: Set<Long>? = null
    ) {
        _overlayState.value = MediaOverlayState(
            isVisible = true,
            mediaType = mediaType,
            albumId = albumId,
            selectedIndex = selectedIndex,
            searchQuery = searchQuery,
            selectedItemId = selectedItemId,
            selectedItem = selectedItem,
            searchFilter = searchFilter,
            launchId = System.nanoTime(),
            suppressHeroClose = false,
            heroItemIds = heroItemIds
        )
    }

    fun showMediaOverlayWithItem(
        mediaType: String,
        albumId: String,
        item: MediaItem,
        searchQuery: String? = null
    ) {
        // For album/smartalbum types, the overlay resolves the correct item by selectedItemId
        // within the album-specific list. Using a global mediaFlow index causes wrong items to open.
        // For photos/search/favorites, use the correct list index.
        val index = when (mediaType) {
            "album", "albums_preview", "smartalbum" -> {
                if ((mediaType == "album" || mediaType == "albums_preview") && _activeAlbumOverlayId.value == albumId) {
                    activeAlbumOverlayMedia.value.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: 0
                } else {
                    // Use 0 as placeholder; overlay will resolve correct position by selectedItemId
                    0
                }
            }
            "favorites" -> favoritesFlow.value.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: 0
            "secure" -> _secureMediaFlow.value.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: 0
            else -> mediaFlow.value.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: 0
        }
        showMediaOverlay(mediaType, albumId, index, searchQuery, item.id, selectedItem = item)
    }

    fun openExternalMedia(context: Context, uri: Uri, mimeType: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val item = resolveExternalMediaItem(context, uri, mimeType)
            withContext(Dispatchers.Main) {
                _externalMediaItem.value = item
                _overlayState.value = MediaOverlayState(
                    isVisible = true,
                    mediaType = "external",
                    albumId = "all",
                    selectedIndex = 0,
                    selectedItemId = item.id,
                    selectedItem = item,
                    launchId = System.nanoTime(),
                    suppressHeroClose = false
                )
            }
        }
    }

    private suspend fun resolveExternalMediaItem(context: Context, uri: Uri, mimeType: String?): MediaItem = withContext(Dispatchers.IO) {
        // 1. Try to match by MediaStore ID if applicable
        try {
            if (uri.authority == "media") {
                val id = android.content.ContentUris.parseId(uri)
                val found = mediaFlow.value.find { it.id == id }
                    ?: repository.fetchMediaByIds(setOf(id)).firstOrNull()
                if (found != null) return@withContext found
            }
        } catch (e: Exception) {
            // Ignore parse errors for non-numeric/custom URIs
        }

        // 2. Query content resolver
        var displayName: String? = null
        var size = 0L
        var isVideo = false
        var effectiveMime = mimeType ?: context.contentResolver.getType(uri)
        if (effectiveMime == null) {
            val extension = android.webkit.MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            if (!extension.isNullOrEmpty()) {
                effectiveMime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase())
            }
        }
        if (effectiveMime?.startsWith("video") == true) {
            isVideo = true
        }

        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                    val mimeIdx = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.MIME_TYPE)
                    if (mimeIdx >= 0 && effectiveMime == null) {
                        effectiveMime = cursor.getString(mimeIdx)
                        if (effectiveMime?.startsWith("video") == true) isVideo = true
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("MediaViewModel", "Could not query external media details", e)
        }

        val finalDisplayName = displayName.takeIf { !it.isNullOrEmpty() }
            ?: (uri.lastPathSegment ?: if (isVideo) "Video" else "Photo")
        val finalMimeType = effectiveMime.takeIf { !it.isNullOrEmpty() }
            ?: (if (isVideo) "video/*" else "image/*")

        MediaItem(
            id = System.currentTimeMillis(),
            uri = uri,
            displayName = finalDisplayName,
            dateAdded = System.currentTimeMillis() / 1000,
            size = size,
            mimeType = finalMimeType,
            bucketId = "external",
            bucketName = "External",
            isVideo = isVideo
        )
    }

    fun hideMediaOverlay(suppressHeroClose: Boolean = false) {
        _overlayState.value = _overlayState.value.copy(
            isVisible = false,
            isEditing = false,
            suppressHeroClose = suppressHeroClose
        )
    }

    fun updateOverlaySelectedIndex(index: Int, itemId: Long?, item: MediaItem? = null) {
        _overlayState.value = _overlayState.value.copy(
            selectedIndex = index.coerceAtLeast(0),
            selectedItemId = itemId ?: _overlayState.value.selectedItemId,
            selectedItem = item ?: _overlayState.value.selectedItem
        )
    }

    fun showEditor() {
        _overlayState.value = _overlayState.value.copy(
            isEditing = true
        )
    }

    fun hideEditor() {
        _overlayState.value = _overlayState.value.copy(
            isEditing = false
        )
    }

    fun updateOverlayIndex(index: Int) {
        _overlayState.value = _overlayState.value.copy(selectedIndex = index)
    }
    
    // Selection mode functions
    fun enterSelectionMode(itemId: Long) {
        _isSelectionMode.value = true
        _selectedItems.value = setOf(itemId)
    }
    
    fun exitSelectionMode() {
        _isSelectionMode.value = false
        _selectedItems.value = emptySet()
        _isDeleteConfirmationActive.value = false
        _isRestoreConfirmationActive.value = false
    }
    
    fun toggleSelection(itemId: Long) {
        _selectedItems.value = if (_selectedItems.value.contains(itemId)) {
            _selectedItems.value - itemId
        } else {
            _selectedItems.value + itemId
        }
        // Exit selection mode if no items selected
        if (_selectedItems.value.isEmpty()) {
            _isSelectionMode.value = false
        }
    }
    
    fun selectItem(itemId: Long) {
        _selectedItems.value = _selectedItems.value + itemId
    }
    
    fun deselectItem(itemId: Long) {
        _selectedItems.value = _selectedItems.value - itemId
        if (_selectedItems.value.isEmpty()) {
            _isSelectionMode.value = false
        }
    }
    
    fun setSelectedItems(itemIds: Set<Long>) {
        _selectedItems.value = itemIds
        if (_selectedItems.value.isEmpty()) {
            _isSelectionMode.value = false
        }
    }
    
    fun selectAll(itemIds: List<Long>) {
        _selectedItems.value = itemIds.toSet()
    }
    
    fun selectAllMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            val excludedAll = _hiddenAlbums.value + _excludedFromPhotos.value
            val allIds = if (excludedAll.isNotEmpty()) {
                database.mediaDao().getMediaIdsExcludingBuckets(excludedAll.toList())
            } else {
                database.mediaDao().getAllMediaIds()
            }
            if (allIds.isNotEmpty() && allIds.size == _selectedItems.value.size) {
                _selectedItems.value = emptySet()
                _isSelectionMode.value = false
            } else {
                _selectedItems.value = allIds.toSet()
            }
        }
    }
    
    fun selectAllAlbumMedia(albumId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val allIds = database.mediaDao().getMediaIdsByAlbumId(albumId)
            if (allIds.size == _selectedItems.value.size) {
                _selectedItems.value = emptySet()
                _isSelectionMode.value = false
            } else {
                _selectedItems.value = allIds.toSet()
            }
        }
    }
    
    fun selectAllSmartAlbumMedia(albumId: String, context: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val type = com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator.fromId(albumId)
            if (type != null) {
                val media = com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator.getMediaForSmartAlbum(
                    context = context,
                    smartAlbumId = albumId,
                    hiddenAlbumIds = _hiddenAlbums.value
                )
                val allIds = media.map { it.id }
                if (allIds.size == _selectedItems.value.size) {
                    _selectedItems.value = emptySet()
                    _isSelectionMode.value = false
                } else {
                    _selectedItems.value = allIds.toSet()
                }
            }
        }
    }
    
    fun selectAllTrashMedia() {
        val allIds = _trashedItems.value.map { it.id }.toSet()
        if (allIds.isNotEmpty() && allIds.size == _selectedTrashItems.value.size) {
            _selectedTrashItems.value = emptySet()
            _isTrashSelectionMode.value = false
        } else if (allIds.isNotEmpty()) {
            _selectedTrashItems.value = allIds
            _isTrashSelectionMode.value = true
        }
    }
    
    fun selectAllInGroup(itemIds: List<Long>) {
        val currentSelection = _selectedItems.value.toMutableSet()
        currentSelection.addAll(itemIds)
        _selectedItems.value = currentSelection
    }
    
    fun deselectAllInGroup(itemIds: List<Long>) {
        _selectedItems.value = _selectedItems.value - itemIds.toSet()
        if (_selectedItems.value.isEmpty()) {
            _isSelectionMode.value = false
        }
    }

    fun selectAllInDateGroup(dateGroupKey: String, isDay: Boolean, bucketId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val rawItems = if (isDay) {
                database.mediaDao().getMediaByDateGroupDay(dateGroupKey)
            } else {
                database.mediaDao().getMediaByDateGroupMonth(dateGroupKey)
            }
            val excludedFromPhotos = _excludedFromPhotos.value
            val hidden = _hiddenAlbums.value
            val items = if (bucketId != null && bucketId != "all") {
                rawItems.filter { item ->
                    item.bucketId == bucketId && (item.bucketId !in hidden)
                }
            } else {
                rawItems.filter { item ->
                    (item.bucketId == null || (item.bucketId !in excludedFromPhotos && item.bucketId !in hidden))
                }
            }
            val ids = items.map { it.id }.toSet()
            if (ids.isEmpty()) return@launch
            
            withContext(Dispatchers.Main) {
                val currentSelection = _selectedItems.value
                val isFullySelected = currentSelection.containsAll(ids)
                
                if (isFullySelected) {
                    // Deselect
                    _selectedItems.value = currentSelection - ids
                    if (_selectedItems.value.isEmpty()) {
                        _isSelectionMode.value = false
                    }
                } else {
        // Select
                    _selectedItems.value = currentSelection + ids
                    _isSelectionMode.value = true
                }
            }
        }
    }
    
    // Callback for delete operations from overlay
    private var pendingDeleteCallback: ((Boolean) -> Unit)? = null
    private var pendingPermanentDeleteCallback: ((Boolean) -> Unit)? = null
    private var pendingRestoreCallback: ((Boolean) -> Unit)? = null

    fun deleteSelectedItems(context: Context, onComplete: (Boolean) -> Unit = {}) {
        deleteSelectedItems(context, false, onComplete)
    }

    fun deleteSelectedItems(context: Context, skipConfirmation: Boolean = false, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
                    // Use direct MANAGE_MEDIA trash flow instead of OS trash confirmation popup
                    pendingDeleteCallback = onComplete
                    if (skipConfirmation) {
                        confirmCustomTrash(context)
                    } else {
                        _showCustomTrashDialog.value = true
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // For Android 11+, launch the trash request
                    pendingDeleteCallback = onComplete
                    val pendingIntent = getTrashRequest()
                    if (pendingIntent != null && trashRequestLauncher != null) {
                        trashRequestLauncher?.invoke(pendingIntent)
                        // Don't call onComplete here - wait for user confirmation
                    } else {
                        android.util.Log.e("MediaViewModel", "Trash request or launcher is null")
                        onComplete(false)
                    }
                } else {
                    // Android 10 (Q) and older: attempt delete and handle RecoverableSecurityException
                    val selectedIds = _selectedItems.value.toList()
                    val selectedEntities = withContext(Dispatchers.IO) {
                        selectedIds.chunked(900).flatMap { chunk ->
                            database.mediaDao().getMediaByIds(chunk)
                        }
                    }
                    val entityPairs = selectedEntities.map { android.net.Uri.parse(it.uri) to it.id }
                    val uris = entityPairs.map { it.first }
                    val attempt = repository.tryDeleteOrGetRecoverablePendingIntent(context, uris)
                    val deletedSet = attempt.deletedUris.toSet()
                    val deletedNowIds = entityPairs.filter { (uri, _) -> uri in deletedSet }.map { it.second }
                    if (deletedNowIds.isNotEmpty()) {
                        removeMediaFromRoom(deletedNowIds)
                        markLocalMutation()
                    }
                    val remainingPairs = entityPairs.filter { (uri, _) -> uri !in deletedSet }
                    if (attempt.recoverableIntent != null && permanentDeleteRequestLauncher != null && remainingPairs.isNotEmpty()) {
                        pendingDeleteUris = remainingPairs.map { it.first }
                        pendingDeleteIds = remainingPairs.map { it.second }
                        pendingPermanentDeleteCallback = onComplete
                        permanentDeleteRequestLauncher?.invoke(attempt.recoverableIntent)
                        return@launch
                    }
                    if (attempt.allDeleted) {
                        exitSelectionMode()
                    }
                    onComplete(attempt.allDeleted)
                }
            } catch (e: Exception) {
                android.util.Log.e("MediaViewModel", "Error in deleteSelectedItems", e)
                onComplete(false)
            }
        }
    }
    var isDeletingForSecureMove = false

    fun moveSelectedToSecureFolder(
        context: Context,
        secureRepository: com.prantiux.pixelgallery.data.SecureMediaRepository,
        pin: CharArray?,
        explicitIds: List<Long>? = null,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val selectedIds = explicitIds ?: _selectedItems.value.toList()
                if (selectedIds.isEmpty()) {
                    onComplete(false)
                    return@launch
                }
                
                val mediaEntities = withContext(Dispatchers.IO) {
                    database.mediaDao().getMediaByIdsChunked(selectedIds)
                }
                var successCount = 0
                val urisToDelete = mutableListOf<android.net.Uri>()
                val idsToDelete = mutableListOf<Long>()
                val createdSecureFiles = mutableListOf<File>()
                
                withContext(Dispatchers.IO) {
                    for (entity in mediaEntities) {
                        val createdFile = secureRepository.moveToSecureFolder(entity.toMediaItem(), pin)
                        if (createdFile != null) {
                            successCount++
                            createdSecureFiles.add(createdFile)
                            urisToDelete.add(android.net.Uri.parse(entity.uri))
                            idsToDelete.add(entity.id)
                        }
                    }
                }
                com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(pin)
                
                if (successCount > 0) {
                    val directDeleted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context) &&
                        urisToDelete.isNotEmpty()
                    ) {
                        repository.deleteMediaItemsDirectly(context, urisToDelete)
                    } else false

                    if (directDeleted) {
                        removeMediaFromRoom(idsToDelete)
                        markLocalMutation()
                        updateSecureMediaCount(context)
                        val itemWord = if (successCount == 1) "item" else "items"
                        showOperationFeedback(
                            title = "$successCount $itemWord locked",
                            subtitle = "Moved to Secure Folder",
                            undoPayload = com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveIn(
                                createdSecureFiles.toList()
                            )
                        )
                        if (explicitIds == null) exitSelectionMode()
                        onComplete(true)
                        return@launch
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && urisToDelete.isNotEmpty()) {
                        isDeletingForSecureMove = true
                        pendingDeleteUris = urisToDelete
                        pendingDeleteIds = idsToDelete
                        pendingSecureFilesToRollback = createdSecureFiles
                        pendingPermanentDeleteCallback = onComplete
                        val pendingIntent = withContext(Dispatchers.IO) {
                            android.provider.MediaStore.createDeleteRequest(context.contentResolver, urisToDelete)
                        }
                        if (permanentDeleteRequestLauncher != null) {
                            permanentDeleteRequestLauncher?.invoke(pendingIntent)
                            // Don't exit selection mode yet, wait for user confirmation
                            return@launch
                        } else {
                            android.util.Log.e("MediaViewModel", "permanentDeleteRequestLauncher is null")
                            withContext(Dispatchers.IO) {
                                createdSecureFiles.forEach { if (it.exists()) it.delete() }
                            }
                            pendingSecureFilesToRollback = emptyList()
                            pendingPermanentDeleteCallback = null
                            isDeletingForSecureMove = false
                        }
                    } else if (urisToDelete.isNotEmpty()) {
                        // Pre-Android 11: try direct delete and handle Android 10 RecoverableSecurityException
                        val attempt = repository.tryDeleteOrGetRecoverablePendingIntent(context, urisToDelete)
                        val deletedSet = attempt.deletedUris.toSet()
                        val deletedNowIds = urisToDelete.zip(idsToDelete).filter { (uri, _) -> uri in deletedSet }.map { it.second }
                        if (deletedNowIds.isNotEmpty()) {
                            removeMediaFromRoom(deletedNowIds)
                            markLocalMutation()
                        }
                        val remainingPairs = urisToDelete.zip(idsToDelete).filter { (uri, _) -> uri !in deletedSet }
                        val remainingRollback = urisToDelete.zip(createdSecureFiles).filter { (uri, _) -> uri !in deletedSet }.map { it.second }
                        if (attempt.recoverableIntent != null && permanentDeleteRequestLauncher != null && remainingPairs.isNotEmpty()) {
                            isDeletingForSecureMove = true
                            pendingDeleteUris = remainingPairs.map { it.first }
                            pendingDeleteIds = remainingPairs.map { it.second }
                            pendingSecureFilesToRollback = remainingRollback
                            pendingPermanentDeleteCallback = onComplete
                            permanentDeleteRequestLauncher?.invoke(attempt.recoverableIntent)
                            return@launch
                        }
                        if (attempt.allDeleted) {
                            val itemWord = if (successCount == 1) "item" else "items"
                            showOperationFeedback(
                                title = "$successCount $itemWord locked",
                                subtitle = "Moved to Secure Folder",
                                undoPayload = com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveIn(
                                    createdSecureFiles.toList()
                                )
                            )
                            updateSecureMediaCount(context)
                        } else {
                            withContext(Dispatchers.IO) {
                                remainingRollback.forEach { if (it.exists()) it.delete() }
                            }
                        }
                    }
                }
                exitSelectionMode()
                onComplete(successCount > 0)
            } catch (e: Exception) {
                android.util.Log.e("MediaViewModel", "Error moving to secure folder", e)
                onComplete(false)
            }
        }
    }

    fun deleteSelectedSecureItems(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val selectedIds = _selectedItems.value.toList()
            if (selectedIds.isEmpty()) return@launch
            
            val secureRepo = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
            val items = _secureMediaFlow.value.filter { it.id in selectedIds }
            
            var successCount = 0
            for (item in items) {
                if (secureRepo.deleteSecureMedia(item)) {
                    successCount++
                }
            }
            
            withContext(Dispatchers.Main) {
                if (successCount > 0) {
                    val itemWord = if (successCount == 1) "item" else "items"
                    showOperationFeedback(
                        title = "Deleted $successCount $itemWord",
                        subtitle = "Permanently removed from Secure Folder"
                    )
                    loadSecureMedia(context)
                }
                exitSelectionMode()
            }
        }
    }

    fun removeSelectedFromSecureFolder(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val selectedIds = _selectedItems.value.toList()
            if (selectedIds.isEmpty()) return@launch
            
            val secureRepo = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
            val items = _secureMediaFlow.value.filter { it.id in selectedIds }
            val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionPin()
            
            val restoredEntries = mutableListOf<com.prantiux.pixelgallery.ui.components.VaultRestoredRollbackEntry>()
            try {
                for (item in items) {
                    val result = secureRepo.restoreFromSecureFolder(item, pin)
                    if (result != null) {
                        restoredEntries.add(
                            com.prantiux.pixelgallery.ui.components.VaultRestoredRollbackEntry(
                                restoredUri = result.uri,
                                sourceItem = result.sourceItem
                            )
                        )
                    }
                }
            } finally {
                com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(pin)
            }
            
            withContext(Dispatchers.Main) {
                val successCount = restoredEntries.size
                if (successCount > 0) {
                    val itemWord = if (successCount == 1) "item" else "items"
                    showOperationFeedback(
                        title = "$successCount $itemWord restored",
                        subtitle = "Moved out of Secure Folder",
                        undoPayload = com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveOut(
                            restoredEntries
                        )
                    )
                    loadSecureMedia(context)
                    refresh(context, showLoader = false, force = true)
                } else {
                    showOperationFeedback(
                        title = "Couldn't move items out",
                        subtitle = "Unable to restore from Secure Folder",
                        isError = true
                    )
                }
                exitSelectionMode()
            }
        }
    }

    fun deleteSingleSecureItem(context: Context, item: MediaItem, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val secureRepo = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
            val success = secureRepo.deleteSecureMedia(item)
            withContext(Dispatchers.Main) {
                if (success) {
                    showOperationFeedback(
                        title = "Deleted 1 item",
                        subtitle = "Permanently removed from Secure Folder"
                    )
                    loadSecureMedia(context)
                }
                onComplete(success)
            }
        }
    }

    fun removeSingleFromSecureFolder(context: Context, item: MediaItem, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val secureRepo = com.prantiux.pixelgallery.data.SecureMediaRepository(context)
            val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionPin()
            val result = try {
                secureRepo.restoreFromSecureFolder(item, pin)
            } finally {
                com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(pin)
            }
            withContext(Dispatchers.Main) {
                if (result != null) {
                    showOperationFeedback(
                        title = "1 item restored",
                        subtitle = "Moved out of Secure Folder",
                        undoPayload = com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveOut(
                            listOf(
                                com.prantiux.pixelgallery.ui.components.VaultRestoredRollbackEntry(
                                    restoredUri = result.uri,
                                    sourceItem = result.sourceItem
                                )
                            )
                        )
                    )
                    loadSecureMedia(context)
                    refresh(context, showLoader = false, force = true)
                } else {
                    showOperationFeedback(
                        title = "Couldn't move item out",
                        subtitle = "Unable to restore from Secure Folder",
                        isError = true
                    )
                }
                onComplete(result != null)
            }
        }
    }

    private var pendingDirectDeleteIds: List<Long>? = null

    fun deleteSingleMediaItem(
        context: Context,
        item: MediaItem,
        skipConfirmation: Boolean = true,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                pendingDirectDeleteIds = listOf(item.id)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
                    pendingDeleteCallback = onComplete
                    if (skipConfirmation) {
                        confirmCustomTrash(context)
                    } else {
                        _showCustomTrashDialog.value = true
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pendingDeleteCallback = onComplete
                    val pendingIntent = withContext(Dispatchers.IO) {
                        repository.createTrashRequest(listOf(item.uri))
                    }
                    if (pendingIntent != null && trashRequestLauncher != null) {
                        trashRequestLauncher?.invoke(pendingIntent)
                    } else {
                        pendingDirectDeleteIds = null
                        pendingDeleteCallback = null
                        onComplete(false)
                    }
                } else {
                    val attempt = repository.tryDeleteOrGetRecoverablePendingIntent(context, listOf(item.uri))
                    if (attempt.recoverableIntent != null && permanentDeleteRequestLauncher != null) {
                        pendingDirectDeleteIds = null
                        pendingDeleteUris = listOf(item.uri)
                        pendingDeleteIds = listOf(item.id)
                        pendingPermanentDeleteCallback = onComplete
                        permanentDeleteRequestLauncher?.invoke(attempt.recoverableIntent)
                        return@launch
                    }
                    if (attempt.allDeleted) {
                        removeMediaFromRoom(listOf(item.id))
                        markLocalMutation()
                    }
                    pendingDirectDeleteIds = null
                    onComplete(attempt.allDeleted)
                }
            } catch (e: Exception) {
                pendingDirectDeleteIds = null
                android.util.Log.e("MediaViewModel", "Error in deleteSingleMediaItem", e)
                onComplete(false)
            }
        }
    }
    
    // Called to confirm custom trash (MANAGE_MEDIA)
    fun confirmCustomTrash(context: Context) {
        viewModelScope.launch {
            _showCustomTrashDialog.value = false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val directIds = pendingDirectDeleteIds
                val targetIds = directIds ?: _selectedItems.value.toList()
                val uris = withContext(Dispatchers.IO) {
                    database.mediaDao().getMediaByIdsChunked(targetIds).map { android.net.Uri.parse(it.uri) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context) &&
                    uris.isNotEmpty() &&
                    repository.trashMediaItemsDirectly(context, uris)
                ) {
                    onDeleteConfirmed(context)
                    return@launch
                }

                val pendingIntent = getTrashRequest()
                if (pendingIntent != null && trashRequestLauncher != null) {
                    trashRequestLauncher?.invoke(pendingIntent)
                } else {
                    pendingDirectDeleteIds = null
                    pendingDeleteCallback?.invoke(false)
                    pendingDeleteCallback = null
                    if (directIds == null) {
                        exitSelectionMode()
                    }
                }
            } else {
                val wasDirect = pendingDirectDeleteIds != null
                pendingDirectDeleteIds = null
                pendingDeleteCallback?.invoke(false)
                pendingDeleteCallback = null
                if (!wasDirect) {
                    exitSelectionMode()
                }
            }
        }
    }

    fun cancelCustomTrash() {
        _showCustomTrashDialog.value = false
        pendingDirectDeleteIds = null
        val cb = pendingDeleteCallback
        pendingDeleteCallback = null
        try {
            cb?.invoke(false)
        } catch (e: Throwable) {
            android.util.Log.e("MediaViewModel", "Error in pendingDeleteCallback", e)
        }
    }
    
    // Called when user confirms the trash request (System dialog, or silent MANAGE_MEDIA completion)
    fun onDeleteConfirmed(context: Context) {
        viewModelScope.launch {
            val directIds = pendingDirectDeleteIds
            pendingDirectDeleteIds = null
            val deletedIds = directIds ?: _selectedItems.value.toList()
            val itemCount = deletedIds.size
            val trashedUris = if (deletedIds.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    database.mediaDao().getMediaByIdsChunked(deletedIds).map { android.net.Uri.parse(it.uri) }
                }
            } else emptyList()

            val itemType = if (itemCount == 1) "item" else "items"
            if (itemCount > 0) {
                showOperationFeedback(
                    title = "Moved $itemCount $itemType to bin",
                    subtitle = "Recycle Bin",
                    undoPayload = if (trashedUris.isNotEmpty()) {
                        com.prantiux.pixelgallery.ui.components.OperationUndoPayload.RestoreTrashedUris(trashedUris)
                    } else null
                )
            }

            removeMediaFromRoom(deletedIds)
            markLocalMutation()
            loadTrashedItems(context, showLoader = false)

            val cb = pendingDeleteCallback
            pendingDeleteCallback = null
            try {
                cb?.invoke(true)
            } catch (e: Throwable) {
                android.util.Log.e("MediaViewModel", "Error in pendingDeleteCallback", e)
            }

            if (directIds == null) {
                exitSelectionMode()
            }
        }
    }
    
    // Called when user cancels the trash request
    fun onDeleteCancelled() {
        val wasDirect = pendingDirectDeleteIds != null
        pendingDirectDeleteIds = null
        val cb = pendingDeleteCallback
        pendingDeleteCallback = null
        try {
            cb?.invoke(false)
        } catch (e: Throwable) {
            android.util.Log.e("MediaViewModel", "Error in pendingDeleteCallback", e)
        }
        if (!wasDirect) {
            exitSelectionMode()
        }
    }
    
    // Get trash request for Android 11+ (returns PendingIntent to launch)
    suspend fun getTrashRequest(): android.app.PendingIntent? = withContext(Dispatchers.IO) {
        val targetIds = pendingDirectDeleteIds ?: _selectedItems.value.toList()
        val uris = database.mediaDao().getMediaByIdsChunked(targetIds).map { android.net.Uri.parse(it.uri) }
        repository.createTrashRequest(uris)
    }
    
    fun shareSelectedItems(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val selectedIds = _selectedItems.value.toList()
            if (selectedIds.isEmpty()) return@launch
            val items = database.mediaDao().getMediaByIdsChunked(selectedIds)
                .map { it.toMediaItem() }
                .filter { it.uri.scheme != "secure" }

            withContext(Dispatchers.Main) {
                if (items.isNotEmpty()) {
                    openShareForItems(items = items, fromOverlay = false)
                }
            }
        }
    }

    fun hideSelectedFromSmartAlbum(
        context: Context,
        smartAlbumId: String,
        onComplete: (Int) -> Unit = {}
    ) {
        val selectedIds = _selectedItems.value.toList()
        if (selectedIds.isEmpty()) {
            onComplete(0)
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                hideFromSmartAlbumWithSnapshots(context, smartAlbumId, selectedIds)
            }
            exitSelectionMode()
            if (result != null && result.second.isNotEmpty()) {
                _albumVisibilityFeedback.value = null
                _smartLabelVisibilityFeedback.value = SmartLabelVisibilityFeedback(
                    smartAlbumId = smartAlbumId,
                    albumName = result.first,
                    itemCount = result.second.size,
                    previousEntities = result.second,
                    isRestored = false
                )
            }
            onComplete(result?.second?.size ?: 0)
        }
    }

    /**
     * Hide selected items from a smart album by stripping associated labels.
     * Keeps an empty row rather than deleting so background ML indexing does not re-add them.
     */
    suspend fun hideFromSmartAlbum(context: Context, smartAlbumId: String, items: List<Long>) {
        hideFromSmartAlbumWithSnapshots(context, smartAlbumId, items)
    }

    private suspend fun hideFromSmartAlbumWithSnapshots(
        context: Context,
        smartAlbumId: String,
        items: List<Long>
    ): Pair<String, List<com.prantiux.pixelgallery.data.MediaLabelEntity>>? {
        return try {
            val albumType = com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator.fromId(smartAlbumId)
            if (albumType == null) {
                android.util.Log.e("MediaViewModel", "Invalid smart album ID: $smartAlbumId")
                return null
            }

            val labelDao = database.mediaLabelDao()
            val labelsToRemove = albumType.positiveLabels.map { it.lowercase() }.toSet()
            val snapshots = ArrayList<com.prantiux.pixelgallery.data.MediaLabelEntity>(items.size)
            val updates = ArrayList<com.prantiux.pixelgallery.data.MediaLabelEntity>(items.size)

            withContext(Dispatchers.IO) {
                items.forEach { mediaItemId ->
                    val existingEntity = labelDao.getLabelsForMedia(mediaItemId)
                    if (existingEntity != null) {
                        val parsedLabels = com.prantiux.pixelgallery.search.SearchResultFilter
                            .parseLabelsWithConfidence(existingEntity.labelsWithConfidence)
                        val filteredLabels = parsedLabels.filter { it.label !in labelsToRemove }

                        if (filteredLabels.size != parsedLabels.size) {
                            snapshots.add(existingEntity)
                            val updatedEntity = if (filteredLabels.isEmpty()) {
                                // Keep empty row so LEFT JOIN ml.mediaId IS NULL won't re-index hidden items.
                                existingEntity.copy(
                                    labels = "",
                                    labelsWithConfidence = ""
                                )
                            } else {
                                val newLabelsString = filteredLabels.joinToString(",") {
                                    "${it.label}:${String.format(java.util.Locale.US, "%.2f", it.confidence)}"
                                }
                                existingEntity.copy(
                                    labels = filteredLabels.joinToString(",") { it.label },
                                    labelsWithConfidence = newLabelsString
                                )
                            }
                            updates.add(updatedEntity)
                        }
                    }
                }
                if (updates.isNotEmpty()) {
                    database.withTransaction {
                        updates.forEach { labelDao.update(it) }
                    }
                }
            }

            if (snapshots.isNotEmpty()) {
                _smartAlbumsRevision.value += 1L
                refreshIndexingStatus()
            }

            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) {
                android.util.Log.d(
                    "MediaViewModel",
                    "Hidden ${snapshots.size} items from smart album: ${albumType.displayName}"
                )
            }
            albumType.displayName to snapshots
        } catch (e: Exception) {
            android.util.Log.e("MediaViewModel", "Error hiding items from smart album", e)
            null
        }
    }

    fun undoSmartLabelRemoval(feedback: SmartLabelVisibilityFeedback) {
        if (feedback.isRestored || feedback.previousEntities.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                database.mediaLabelDao().insertAll(feedback.previousEntities)
            }
            _smartAlbumsRevision.value += 1L
            refreshIndexingStatus()
            _smartLabelVisibilityFeedback.value = feedback.copy(
                isRestored = true,
                eventId = System.nanoTime()
            )
        }
    }

    fun dismissSmartLabelVisibilityFeedback() {
        _smartLabelVisibilityFeedback.value = null
    }
    
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }
    
    /**
     * Add search query to recent searches (called when user submits/selects search)
     */
    fun addRecentSearch(query: String) {
        viewModelScope.launch {
            if (query.isNotBlank() && ::recentSearchesDataStore.isInitialized) {
                try {
                    recentSearchesDataStore.addRecentSearch(query)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * Remove a specific search from recent searches
     */
    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            if (::recentSearchesDataStore.isInitialized) {
                try {
                    recentSearchesDataStore.removeRecentSearch(query)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * Clear all recent searches
     */
    fun clearRecentSearches() {
        viewModelScope.launch {
            if (::recentSearchesDataStore.isInitialized) {
                try {
                    recentSearchesDataStore.clearAllRecentSearches()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * Clear all recent searches
     */
    fun clearAllRecentSearches() {
        viewModelScope.launch {
            if (::recentSearchesDataStore.isInitialized) {
                try {
                    recentSearchesDataStore.clearAllRecentSearches()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
    
    fun clearSearchQuery() {
        _searchQuery.value = ""
    }
    
    fun getAllMedia(): List<MediaItem> {
        // Room is now the single source of truth - return current mediaFlow value
        return mediaFlow.value
    }
    
    // Recycle Bin functions
    fun loadTrashedItems(context: Context, showLoader: Boolean = _trashedItems.value.isEmpty()) {
        viewModelScope.launch {
            if (showLoader) {
                _isLoadingTrash.value = true
            }
            try {
                _trashedItems.value = repository.loadTrashedItems(context)
            } finally {
                if (showLoader) {
                    _isLoadingTrash.value = false
                }
            }
        }
    }
    
    // Restore single item from trash (from MediaOverlay)
    fun restoreFromTrash(context: Context, item: MediaItem, skipConfirmation: Boolean = false, onComplete: ((Boolean) -> Unit)? = null) {
        pendingRestoreCallback = onComplete
        if (skipConfirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
            pendingRestoreUris = listOf(item.uri)
            pendingItemsForCustomRestore = listOf(item)
            confirmCustomRestore(context)
        } else {
            restoreTrashedItems(context, listOf(item), onComplete)
        }
    }
    
    // Permanently delete single item from trash (from MediaOverlay)
    fun permanentlyDelete(context: Context, item: MediaItem, skipConfirmation: Boolean = false, onComplete: ((Boolean) -> Unit)? = null) {
        pendingPermanentDeleteCallback = onComplete
        if (skipConfirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
            pendingDeleteUris = listOf(item.uri)
            pendingDeleteIds = listOf(item.id)
            pendingItemsForCustomDelete = listOf(item)
            confirmCustomDelete(context)
        } else {
            permanentlyDeleteTrashedItems(context, listOf(item), onComplete)
        }
    }
    
    // Restore multiple items from trash
    private fun restoreTrashedItems(context: Context, items: List<MediaItem>, onComplete: ((Boolean) -> Unit)? = null) {
        pendingRestoreCallback = onComplete
        val uris = items.map { it.uri }
        pendingRestoreUris = uris
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
            pendingItemsForCustomRestore = items
            _showCustomRestoreDialog.value = true
        } else {
            val pendingIntent = repository.createRestoreRequest(uris)
            if (pendingIntent != null) {
                restoreRequestLauncher?.invoke(pendingIntent)
            } else {
                android.util.Log.e("MediaViewModel", "Failed to create restore request")
                pendingRestoreCallback?.invoke(false)
                pendingRestoreCallback = null
            }
        }
    }
    
    // Custom Restore Confirmation (MANAGE_MEDIA)
    fun confirmCustomRestore(context: Context) {
        viewModelScope.launch {
            _showCustomRestoreDialog.value = false
            val uris = pendingItemsForCustomRestore.map { it.uri }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context) &&
                    uris.isNotEmpty() &&
                    repository.untrashMediaItemsDirectly(context, uris)
                ) {
                    pendingItemsForCustomRestore = emptyList()
                    onRestoreConfirmed(context)
                    return@launch
                }

                val pendingIntent = repository.createRestoreRequest(uris)
                if (pendingIntent != null && restoreRequestLauncher != null) {
                    restoreRequestLauncher?.invoke(pendingIntent)
                } else {
                    pendingItemsForCustomRestore = emptyList()
                    pendingRestoreUris = emptyList()
                    pendingRestoreCallback?.invoke(false)
                    pendingRestoreCallback = null
                }
            } else {
                pendingItemsForCustomRestore = emptyList()
                pendingRestoreUris = emptyList()
                pendingRestoreCallback?.invoke(false)
                pendingRestoreCallback = null
            }
        }
    }
    
    fun cancelCustomRestore() {
        _showCustomRestoreDialog.value = false
        pendingItemsForCustomRestore = emptyList()
        pendingRestoreUris = emptyList()
        val cb = pendingRestoreCallback
        pendingRestoreCallback = null
        try {
            cb?.invoke(false)
        } catch (e: Throwable) {
            android.util.Log.e("MediaViewModel", "Error in pendingRestoreCallback", e)
        }
    }
    


    /**
     * Recreates the smart formatting from MediaGrouping.kt
     */
    private val dayMonthFormatter by lazy { java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault()) }
    private val dayMonthYearFormatter by lazy { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.getDefault()) }
    private val monthOnlyFormatter by lazy { java.time.format.DateTimeFormatter.ofPattern("MMMM", java.util.Locale.getDefault()) }
    private val monthYearFormatter by lazy { java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.getDefault()) }

    private fun formatDisplayDate(dateAddedMs: Long, isDay: Boolean): String {
        val zone = java.time.ZoneId.systemDefault()
        val itemDate = java.time.Instant.ofEpochMilli(dateAddedMs).atZone(zone).toLocalDate()
        val today = java.time.LocalDate.now(zone)

        return if (isDay) {
            when {
                itemDate == today -> "Today"
                itemDate == today.minusDays(1) -> "Yesterday"
                itemDate.year == today.year -> itemDate.format(dayMonthFormatter)
                else -> itemDate.format(dayMonthYearFormatter)
            }
        } else {
            if (itemDate.year == today.year) {
                itemDate.format(monthOnlyFormatter)
            } else {
                itemDate.format(monthYearFormatter)
            }
        }
    }

    /**
     * Scrollbar fast SQL GROUP BY helpers (avoids loading all MediaItems into RAM).
     */
    val photosDateGroups: StateFlow<List<com.prantiux.pixelgallery.ui.components.DateGroupInfo>> = _databaseReady
        .flatMapLatest { ready ->
            if (!ready) {
                flowOf(emptyList())
            } else {
                combine(_excludedFromPhotos, _hiddenAlbums, _gridType, _sortMode) { excluded, hidden, type, sortMode ->
                    arrayOf<Any?>(null, excluded + hidden, type, sortMode)
                }.flatMapLatest { tuple ->
                    @Suppress("UNCHECKED_CAST")
                    val selected = tuple[0] as Set<String>?
                    @Suppress("UNCHECKED_CAST")
                    val hidden = tuple[1] as Set<String>
                    val type = tuple[2] as GridType
                    val sortMode = tuple[3] as SortMode
                    if (sortMode != SortMode.DATE_DESC && sortMode != SortMode.DATE_ASC) {
                        return@flatMapLatest flowOf(emptyList())
                    }
                    val effectiveSelected = if (selected == null) null else selected - hidden
                    val sqlFlow = if (effectiveSelected == null) {
                        if (hidden.isEmpty()) {
                            if (type.isDay) database.mediaDao().getDayGroupCountsAll()
                            else database.mediaDao().getMonthGroupCountsAll()
                        } else {
                            val hiddenList = hidden.toList()
                            if (type.isDay) database.mediaDao().getDayGroupCountsExcludingBuckets(hiddenList)
                            else database.mediaDao().getMonthGroupCountsExcludingBuckets(hiddenList)
                        }
                    } else if (effectiveSelected.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        val bucketList = effectiveSelected.toList()
                        if (type.isDay) database.mediaDao().getDayGroupCountsForBuckets(bucketList)
                        else database.mediaDao().getMonthGroupCountsForBuckets(bucketList)
                    }
                    sqlFlow.mapLatest { rows ->
                        val ordered = if (sortMode == SortMode.DATE_ASC) rows.asReversed() else rows
                        ordered.map { row ->
                            com.prantiux.pixelgallery.ui.components.DateGroupInfo(
                                date = row.dateKey,
                                displayDate = formatDisplayDate(row.maxDateAdded * 1000L, type.isDay),
                                itemCount = row.itemCount
                            )
                        }
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getAlbumDateGroups(bucketId: String): kotlinx.coroutines.flow.Flow<List<com.prantiux.pixelgallery.ui.components.DateGroupInfo>> {
        if (bucketId == "all") return photosDateGroups
        if (SmartAlbumGenerator.isSmartAlbum(bucketId)) return flowOf(emptyList())
        return _databaseReady
            .filter { it }
            .take(1)
            .flatMapLatest { _gridType }
            .flatMapLatest { type ->
            val sqlFlow = if (type.isDay) {
                database.mediaDao().getDayGroupCountsForBuckets(listOf(bucketId))
            } else {
                database.mediaDao().getMonthGroupCountsForBuckets(listOf(bucketId))
            }
            sqlFlow.mapLatest { rows ->
                rows.map { row ->
                    com.prantiux.pixelgallery.ui.components.DateGroupInfo(
                        date = row.dateKey,
                        displayDate = formatDisplayDate(row.maxDateAdded * 1000L, type.isDay),
                        itemCount = row.itemCount
                    )
                }
            }
        }
    }
    
    // Permanently delete multiple items from trash
    // private fun permanentlyDeleteTrashedItems(context: Context, items: List<MediaItem>) {
    private fun permanentlyDeleteTrashedItems(context: Context, items: List<MediaItem>, onComplete: ((Boolean) -> Unit)? = null) {
        pendingPermanentDeleteCallback = onComplete
        val uris = items.map { it.uri }
        pendingDeleteUris = uris
        pendingDeleteIds = items.map { it.id }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
            this.pendingItemsForCustomDelete = items
            _showCustomDeleteDialog.value = true
        } else {
            val pendingIntent = repository.createPermanentDeleteRequest(uris)
            if (pendingIntent != null) {
                permanentDeleteRequestLauncher?.invoke(pendingIntent)
            } else {
                android.util.Log.e("MediaViewModel", "Failed to create delete request")
                pendingPermanentDeleteCallback?.invoke(false)
                pendingPermanentDeleteCallback = null
            }
        }
    }
    
    // Custom Permanent Delete Confirmation (MANAGE_MEDIA)
    fun confirmCustomDelete(context: Context) {
        viewModelScope.launch {
            _showCustomDeleteDialog.value = false
            val uris = pendingItemsForCustomDelete.map { it.uri }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context) &&
                    uris.isNotEmpty() &&
                    repository.deleteMediaItemsDirectly(context, uris)
                ) {
                    onPermanentDeleteConfirmed(context)
                    return@launch
                }

                val pendingIntent = repository.createPermanentDeleteRequest(uris)
                if (pendingIntent != null && permanentDeleteRequestLauncher != null) {
                    permanentDeleteRequestLauncher?.invoke(pendingIntent)
                } else {
                    pendingItemsForCustomDelete = emptyList()
                    pendingDeleteUris = emptyList()
                    pendingDeleteIds = emptyList()
                    pendingPermanentDeleteCallback?.invoke(false)
                    pendingPermanentDeleteCallback = null
                }
            } else {
                pendingItemsForCustomDelete = emptyList()
                pendingDeleteUris = emptyList()
                pendingDeleteIds = emptyList()
                pendingPermanentDeleteCallback?.invoke(false)
                pendingPermanentDeleteCallback = null
            }
        }
    }
    
    fun cancelCustomDelete() {
        _showCustomDeleteDialog.value = false
        pendingItemsForCustomDelete = emptyList()
        pendingDeleteUris = emptyList()
        pendingDeleteIds = emptyList()
        val cb = pendingPermanentDeleteCallback
        pendingPermanentDeleteCallback = null
        try {
            cb?.invoke(false)
        } catch (e: Throwable) {
            android.util.Log.e("MediaViewModel", "Error in pendingPermanentDeleteCallback", e)
        }
    }
    
    // Called when user confirms restore in system dialog
    fun onRestoreConfirmed(context: Context) {
        viewModelScope.launch {
            val restoredUris = pendingRestoreUris
            val itemCount = restoredUris.size
            val success = repository.performRestore(context, restoredUris)
            if (success) {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaViewModel", "Successfully restored $itemCount items")

                val restoredUriSet = restoredUris.toSet()
                if (restoredUriSet.isNotEmpty()) {
                    _trashedItems.value = _trashedItems.value.filterNot { it.uri in restoredUriSet }
                }

                val itemType = if (itemCount == 1) "item" else "items"
                showOperationFeedback(
                    title = "Restored $itemCount $itemType",
                    subtitle = "Back in your gallery"
                )
            }
            pendingRestoreUris = emptyList()
            exitTrashSelectionMode()
            pendingRestoreCallback?.invoke(true)
            pendingRestoreCallback = null
            loadTrashedItems(context, showLoader = false)
            refresh(context, showLoader = false)
        }
    }
    
    // Called when user cancels restore
    fun onRestoreCancelled() {
        pendingRestoreUris = emptyList()
        pendingRestoreCallback?.invoke(false)
        pendingRestoreCallback = null
    }
    
    // Called when user confirms permanent delete in system dialog
    fun onPermanentDeleteConfirmed(context: Context) {
        viewModelScope.launch {
            val uris = pendingDeleteUris
            val ids = pendingDeleteIds
            val secureRollbackFiles = pendingSecureFilesToRollback
            val deletedUris = repository.performPermanentDelete(context, uris)
            val deletedUriSet = deletedUris.toSet()
            val deletedIds = uris.zip(ids).filter { (uri, _) -> uri in deletedUriSet }.map { it.second }
            val allSuccess = deletedUris.size == uris.size && uris.isNotEmpty()
            val deletedCount = deletedUris.size

            if (deletedCount > 0 && !isDeletingForSecureMove && !isDeletingForAlbumMove) {
                val itemType = if (deletedCount == 1) "item" else "items"
                showOperationFeedback(
                    title = "Deleted $deletedCount $itemType",
                    subtitle = "Permanently removed"
                )
            } else if (isDeletingForSecureMove) {
                if (secureRollbackFiles.isNotEmpty() && deletedUris.size < uris.size) {
                    val failedFiles = uris.zip(secureRollbackFiles).filter { (uri, _) -> uri !in deletedUriSet }.map { it.second }
                    withContext(Dispatchers.IO) {
                        failedFiles.forEach { file ->
                            try { if (file.exists()) file.delete() } catch (_: Exception) {}
                        }
                    }
                }
                if (deletedCount > 0) {
                    val itemType = if (deletedCount == 1) "item" else "items"
                    val vaultedSucceeded = uris.zip(secureRollbackFiles)
                        .filter { (uri, _) -> uri in deletedUriSet }
                        .map { it.second }
                    showOperationFeedback(
                        title = "$deletedCount $itemType locked",
                        subtitle = "Moved to Secure Folder",
                        undoPayload = if (vaultedSucceeded.isNotEmpty()) {
                            com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoVaultMoveIn(vaultedSucceeded)
                        } else null
                    )
                    updateSecureMediaCount(context)
                }
            } else if (isDeletingForAlbumMove) {
                if (deletedCount > 0) {
                    val itemType = if (deletedCount == 1) "item" else "items"
                    val targetName = pendingAlbumMoveTargetName.ifBlank { "album" }
                    val rollbackEntries = pendingAlbumMoveRollbackEntries.toList()
                    showOperationFeedback(
                        title = "Moved $deletedCount $itemType",
                        subtitle = "To $targetName",
                        undoPayload = if (rollbackEntries.isNotEmpty()) {
                            com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoMovedItems(rollbackEntries)
                        } else null
                    )
                    refresh(context, showLoader = false, force = true)
                }
            }

            if (deletedIds.isNotEmpty()) {
                removeMediaFromRoom(deletedIds)
                markLocalMutation()
            } else if (deletedCount > 0) {
                markLocalMutation()
                refresh(context, showLoader = false, force = true)
            }
            if (deletedUriSet.isNotEmpty()) {
                _trashedItems.value = _trashedItems.value.filterNot { it.uri in deletedUriSet }
            }
            pendingDeleteUris = emptyList()
            pendingDeleteIds = emptyList()
            pendingSecureFilesToRollback = emptyList()
            pendingAlbumMoveCopiedUris = emptyList()
            pendingAlbumMoveRollbackEntries = emptyList()
            pendingAlbumMoveTargetName = ""

            if (!isDeletingForSecureMove && !isDeletingForAlbumMove) {
                if (_isTrashSelectionMode.value) exitTrashSelectionMode() else exitSelectionMode()
            } else {
                exitSelectionMode()
            }
            isDeletingForSecureMove = false
            isDeletingForAlbumMove = false

            pendingPermanentDeleteCallback?.invoke(allSuccess)
            pendingPermanentDeleteCallback = null
            loadTrashedItems(context, showLoader = false)
        }
    }
    
    // Called when user cancels permanent delete
    fun onPermanentDeleteCancelled() {
        pendingDeleteUris = emptyList()
        pendingDeleteIds = emptyList()
        if (isDeletingForSecureMove) {
            val filesToClean = pendingSecureFilesToRollback
            pendingSecureFilesToRollback = emptyList()
            viewModelScope.launch(Dispatchers.IO) {
                filesToClean.forEach { file ->
                    try {
                        if (file.exists()) file.delete()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            exitSelectionMode()
            isDeletingForSecureMove = false
        } else if (isDeletingForAlbumMove) {
            val copiedToClean = pendingAlbumMoveCopiedUris
            pendingAlbumMoveCopiedUris = emptyList()
            pendingAlbumMoveRollbackEntries = emptyList()
            pendingAlbumMoveTargetName = ""
            viewModelScope.launch(Dispatchers.IO) {
                if (::repository.isInitialized) {
                    repository.deleteTemporaryCopiedUris(copiedToClean)
                }
            }
            exitSelectionMode()
            isDeletingForAlbumMove = false
        }
        pendingPermanentDeleteCallback?.invoke(false)
        pendingPermanentDeleteCallback = null
    }
    
    // Trash selection mode
    fun enterTrashSelectionMode(item: MediaItem) {
        _isTrashSelectionMode.value = true
        _selectedTrashItems.value = setOf(item.id)
    }
    
    fun exitTrashSelectionMode() {
        _isTrashSelectionMode.value = false
        _selectedTrashItems.value = emptySet()
        _isDeleteConfirmationActive.value = false
        _isRestoreConfirmationActive.value = false
    }
    
    fun toggleTrashSelection(item: MediaItem) {
        val updated = if (_selectedTrashItems.value.contains(item.id)) {
            _selectedTrashItems.value - item.id
        } else {
            _selectedTrashItems.value + item.id
        }
        _selectedTrashItems.value = updated
        if (updated.isEmpty()) {
            exitTrashSelectionMode()
        }
    }
    
    fun selectTrashGroup(items: List<MediaItem>) {
        _selectedTrashItems.value = _selectedTrashItems.value + items.map { it.id }
    }
    
    fun setSelectedTrashItems(itemIds: Set<Long>) {
        _selectedTrashItems.value = itemIds
        if (itemIds.isEmpty()) {
            _isTrashSelectionMode.value = false
            _isDeleteConfirmationActive.value = false
            _isRestoreConfirmationActive.value = false
        }
    }
    
    fun deselectTrashGroup(items: List<MediaItem>) {
        val updated = _selectedTrashItems.value - items.map { it.id }.toSet()
        _selectedTrashItems.value = updated
        if (updated.isEmpty()) {
            exitTrashSelectionMode()
        }
    }
    
    // Restore selected items from trash (from RecycleBinScreen)
    fun restoreSelectedTrashItems(context: Context, skipConfirmation: Boolean = false) {
        viewModelScope.launch {
            val itemIds = _selectedTrashItems.value.toSet()
            if (itemIds.isNotEmpty()) {
                val items = _trashedItems.value.filter { itemIds.contains(it.id) }
                if (skipConfirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
                    pendingRestoreUris = items.map { it.uri }
                    pendingItemsForCustomRestore = items
                    confirmCustomRestore(context)
                } else {
                    restoreTrashedItems(context, items)
                }
            }
        }
    }
    
    // Delete selected items from trash (from RecycleBinScreen)
    fun deleteSelectedTrashItems(context: Context, skipConfirmation: Boolean = false) {
        viewModelScope.launch {
            val itemIds = _selectedTrashItems.value.toSet()
            if (itemIds.isNotEmpty()) {
                val items = _trashedItems.value.filter { itemIds.contains(it.id) }
                if (skipConfirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
                    pendingDeleteUris = items.map { it.uri }
                    pendingDeleteIds = items.map { it.id }
                    pendingItemsForCustomDelete = items
                    confirmCustomDelete(context)
                } else {
                    permanentlyDeleteTrashedItems(context, items)
                }
            }
        }
    }

    // Empty entire trash (from RecycleBinScreen header)
    fun emptyRecycleBin(context: Context, skipConfirmation: Boolean = true, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val items = _trashedItems.value
            if (items.isNotEmpty()) {
                if (skipConfirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
                    pendingDeleteUris = items.map { it.uri }
                    pendingDeleteIds = items.map { it.id }
                    pendingItemsForCustomDelete = items
                    pendingPermanentDeleteCallback = onComplete
                    confirmCustomDelete(context)
                } else {
                    permanentlyDeleteTrashedItems(context, items, onComplete)
                }
            } else {
                onComplete?.invoke(true)
            }
        }
    }
    
    // Trash overlay functions
    fun showTrashMediaOverlay(
        selectedIndex: Int,
        selectedItemId: Long? = null,
        selectedItem: MediaItem? = null
    ) {
        _overlayState.value = MediaOverlayState(
            isVisible = true,
            mediaType = "trash",
            albumId = "",
            selectedIndex = selectedIndex,
            searchQuery = null,
            selectedItemId = selectedItemId,
            selectedItem = selectedItem,
            launchId = System.nanoTime(),
            suppressHeroClose = false
        )
    }
    
    // Favorites functions - ROOM-FIRST: Only write to database, let Flow streams re-emit
    fun toggleFavorite(mediaId: Long, newState: Boolean) {
        viewModelScope.launch {
            try {
                if (newState) {
                    database.favoriteDao().addFavorite(FavoriteEntity(mediaId))
                } else {
                    database.favoriteDao().removeFavorite(mediaId)
                }
            } catch (e: Exception) {
                android.util.Log.e("FAVORITES_TOGGLE", "DATABASE ERROR: ${e.message}", e)
                e.printStackTrace()
            }
        }
    }

    // Batch remove selected items from favorites (from FavoritesScreen selection mode)
    fun removeSelectedFromFavorites() {
        viewModelScope.launch {
            try {
                val selectedIds = _selectedItems.value.toList()
                if (selectedIds.isNotEmpty()) {
                    database.favoriteDao().removeFavoritesChunked(selectedIds)
                    exitSelectionMode()
                }
            } catch (e: Exception) {
                android.util.Log.e("FAVORITES_REMOVE", "Failed to remove favorites", e)
            }
        }
    }

    // Delete all media in an album without hijacking global multi-select mode
    fun deleteAlbum(
        context: Context,
        albumId: String,
        skipConfirmation: Boolean = true,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (albumId == "all" || SmartAlbumGenerator.isSmartAlbum(albumId)) {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            try {
                val entities = withContext(Dispatchers.IO) {
                    database.mediaDao().getMediaByBucketOnce(albumId)
                }
                val ids = entities.map { it.id }
                if (ids.isEmpty()) {
                    onComplete(false)
                    return@launch
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pendingDirectDeleteIds = ids
                    pendingDeleteCallback = onComplete
                    if (skipConfirmation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)) {
                        confirmCustomTrash(context)
                    } else {
                        val pendingIntent = getTrashRequest()
                        if (pendingIntent != null && trashRequestLauncher != null) {
                            trashRequestLauncher?.invoke(pendingIntent)
                        } else {
                            pendingDirectDeleteIds = null
                            pendingDeleteCallback = null
                            onComplete(false)
                        }
                    }
                } else {
                    val uris = entities.map { android.net.Uri.parse(it.uri) }
                    val attempt = repository.tryDeleteOrGetRecoverablePendingIntent(context, uris)
                    val deletedSet = attempt.deletedUris.toSet()
                    val deletedNowIds = uris.zip(ids).filter { (uri, _) -> uri in deletedSet }.map { it.second }
                    if (deletedNowIds.isNotEmpty()) {
                        removeMediaFromRoom(deletedNowIds)
                        markLocalMutation()
                    }
                    val remainingPairs = uris.zip(ids).filter { (uri, _) -> uri !in deletedSet }
                    if (attempt.recoverableIntent != null && permanentDeleteRequestLauncher != null && remainingPairs.isNotEmpty()) {
                        pendingDeleteUris = remainingPairs.map { it.first }
                        pendingDeleteIds = remainingPairs.map { it.second }
                        pendingPermanentDeleteCallback = onComplete
                        permanentDeleteRequestLauncher?.invoke(attempt.recoverableIntent)
                        return@launch
                    }
                    if (attempt.allDeleted) {
                        val itemWord = if (ids.size == 1) "item" else "items"
                        showOperationFeedback(
                            title = "Deleted ${ids.size} $itemWord",
                            subtitle = "Permanently removed"
                        )
                    }
                    onComplete(attempt.allDeleted)
                }
            } catch (e: Exception) {
                pendingDirectDeleteIds = null
                pendingDeleteCallback = null
                android.util.Log.e("MediaViewModel", "Error deleting album $albumId", e)
                onComplete(false)
            }
        }
    }

    // Toggle whether an album is included in the main Photos tab
    fun toggleShowInPhotosTab(albumId: String) {
        viewModelScope.launch {
            if (!::settingsDataStore.isInitialized) return@launch
            val current = _excludedFromPhotos.value
            val updated = if (albumId in current) current - albumId else current + albumId
            _excludedFromPhotos.value = updated
            settingsDataStore.saveExcludedFromPhotos(updated)
        }
    }

    // Load aggregated storage/date details for an album
    suspend fun getAlbumDetails(albumId: String): com.prantiux.pixelgallery.data.AlbumDetailsInfo? {
        if (!::database.isInitialized) return null
        return withContext(Dispatchers.IO) {
            database.mediaDao().getAlbumDetails(albumId)
        }
    }

    // Toggle favorite album state
    fun toggleFavoriteAlbum(albumId: String) {
        viewModelScope.launch {
            if (::settingsDataStore.isInitialized) {
                settingsDataStore.toggleFavoriteAlbum(albumId)
            }
        }
    }

    // Toggle hidden album state with optional staged exit animation
    fun hideAlbum(albumId: String, albumName: String? = null, animateCardExit: Boolean = true) {
        viewModelScope.launch {
            if (::settingsDataStore.isInitialized) {
                val resolvedName = albumName
                    ?: allAlbumsFlow.value.firstOrNull { it.id == albumId }?.name
                    ?: "Album"
                val targetHidden = albumId !in _hiddenAlbums.value
                commitVisibilityChange(
                    albumId = albumId,
                    targetHidden = targetHidden,
                    albumName = resolvedName,
                    animateCardExit = animateCardExit
                )
            }
        }
    }

    fun setAlbumHidden(
        albumId: String,
        hidden: Boolean,
        albumName: String? = null,
        animateCardExit: Boolean = false
    ) {
        viewModelScope.launch {
            if (::settingsDataStore.isInitialized) {
                val resolvedName = albumName
                    ?: allAlbumsFlow.value.firstOrNull { it.id == albumId }?.name
                    ?: "Album"
                commitVisibilityChange(
                    albumId = albumId,
                    targetHidden = hidden,
                    albumName = resolvedName,
                    animateCardExit = animateCardExit
                )
            }
        }
    }

    private suspend fun commitVisibilityChange(
        albumId: String,
        targetHidden: Boolean,
        albumName: String,
        animateCardExit: Boolean
    ) {
        _smartLabelVisibilityFeedback.value = null
        _albumVisibilityFeedback.value = AlbumVisibilityFeedback(
            albumId = albumId,
            albumName = albumName,
            isHidden = targetHidden
        )
        if (animateCardExit) {
            _pendingVisibilityExitIds.value = _pendingVisibilityExitIds.value + albumId
            try {
                delay(260)
                settingsDataStore.setAlbumHidden(albumId, targetHidden)
            } finally {
                _pendingVisibilityExitIds.value = _pendingVisibilityExitIds.value - albumId
            }
        } else {
            settingsDataStore.setAlbumHidden(albumId, targetHidden)
        }
    }

    fun dismissAlbumVisibilityFeedback() {
        _albumVisibilityFeedback.value = null
    }
    
    // ML Labeling functions
    private var lastSmartAlbumRevisionProgress = -1

    private fun observeLabelingProgress(context: Context) {
        val workManager = WorkManager.getInstance(context)
        viewModelScope.launch {
            workManager.getWorkInfosByTagFlow("image_labeling").collect { workInfoList ->
                val runningWork = workInfoList.firstOrNull { 
                    it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED 
                }
                
                _isLabelingInProgress.value = runningWork != null
                
                // Get progress from running work first, then completed work
                val workToCheck = runningWork ?: workInfoList.firstOrNull { 
                    it.state == WorkInfo.State.SUCCEEDED 
                }
                
                if (workToCheck != null) {
                    // Try to get from progress (for running work)
                    var progress = workToCheck.progress.getInt(ImageLabelWorker.KEY_PROGRESS, 0)
                    var total = workToCheck.progress.getInt(ImageLabelWorker.KEY_TOTAL, 0)
                    
                    // If not in progress, try output data (for completed work)
                    if (total == 0) {
                        progress = workToCheck.outputData.getInt(ImageLabelWorker.KEY_PROGRESS, 0)
                        total = workToCheck.outputData.getInt(ImageLabelWorker.KEY_TOTAL, 0)
                    }
                    
                    if (total > 0) {
                        val previous = _labelingProgress.value
                        _labelingProgress.value = Pair(progress, total)
                        val isFinished = workToCheck.state == WorkInfo.State.SUCCEEDED
                        val advancedEnough = lastSmartAlbumRevisionProgress < 0 ||
                            (progress - lastSmartAlbumRevisionProgress) >= 25
                        if (isFinished || (previous != Pair(progress, total) && advancedEnough)) {
                            lastSmartAlbumRevisionProgress = progress
                            _smartAlbumsRevision.value += 1L
                        }
                    }
                }
            }
        }
    }
    
    fun updateLabelingProgress(processed: Int, total: Int) {
        _labelingProgress.value = Pair(processed, total)
    }
    
    fun setLabelingInProgress(inProgress: Boolean) {
        _isLabelingInProgress.value = inProgress
    }
    
    fun getLabelingProgressPercent(): Float {
        val progress = _labelingProgress.value ?: return 0f
        if (progress.second == 0) return 0f
        return progress.first.toFloat() / progress.second.toFloat()
    }
    
    // Copy to album functions
    fun showCopyToAlbumDialog(itemIds: List<Long>) {
        _itemsToCopy.value = itemIds
        _showCopyToAlbumDialog.value = true
    }
    
    fun hideCopyToAlbumDialog() {
        _showCopyToAlbumDialog.value = false
        _itemsToCopy.value = emptyList()
    }
    
    suspend fun copyToAlbum(context: Context, targetAlbum: Album): Boolean {
        return if (::repository.isInitialized) {
            val itemIds = _itemsToCopy.value
            if (itemIds.isNotEmpty()) {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaViewModel", "Copying ${itemIds.size} items to ${targetAlbum.name}")
                val favIds = database.favoriteDao().getAllFavoriteIds().toSet()
                val items = database.mediaDao().getMediaByIdsChunked(itemIds).toMediaItems(favIds)
                val copyResult = repository.copyMediaToAlbum(items, targetAlbum)
                val success = copyResult.success

                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaViewModel", "Copy operation result: $success")

                if (success) {
                    val itemType = if (items.size == 1) {
                        if (items.first().isVideo) "video" else "image"
                    } else {
                        "items"
                    }
                    showOperationFeedback(
                        title = "Copied ${items.size} $itemType",
                        subtitle = "To ${targetAlbum.name}",
                        undoPayload = if (copyResult.copiedUris.isNotEmpty()) {
                            com.prantiux.pixelgallery.ui.components.OperationUndoPayload.DeleteCopiedUris(copyResult.copiedUris)
                        } else null
                    )
                    markLocalMutation()
                    exitSelectionMode()
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(500)
                        refresh(context, showLoader = false)
                    }
                } else {
                    showOperationFeedback(
                        title = "Couldn't copy items",
                        subtitle = "Failed copying to ${targetAlbum.name}",
                        isError = true
                    )
                }
                success
            } else {
                false
            }
        } else {
            android.util.Log.e("MediaViewModel", "Repository not initialized")
            false
        }
    }
    
    // Move to album functions
    fun showMoveToAlbumDialog(itemIds: List<Long>) {
        _itemsToMove.value = itemIds
        _showMoveToAlbumDialog.value = true
    }
    
    fun hideMoveToAlbumDialog() {
        _showMoveToAlbumDialog.value = false
        _itemsToMove.value = emptyList()
    }
    
    suspend fun moveToAlbum(context: Context, targetAlbum: Album): Boolean {
        return if (::repository.isInitialized) {
            val itemIds = _itemsToMove.value
            if (itemIds.isNotEmpty()) {
                val favIds = database.favoriteDao().getAllFavoriteIds().toSet()
                val items = database.mediaDao().getMediaByIdsChunked(itemIds).toMediaItems(favIds)
                val result = repository.moveMediaToAlbum(items, targetAlbum)

                if (result.updatedInPlace.isNotEmpty() || result.copiedAndDeletedIds.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        database.withTransaction {
                            result.updatedInPlace.forEach { update ->
                                database.mediaDao().updateMediaLocation(
                                    id = update.id,
                                    bucketId = update.bucketId,
                                    bucketName = update.bucketName,
                                    path = update.path
                                )
                            }
                            if (result.copiedAndDeletedIds.isNotEmpty()) {
                                database.mediaDao().deleteByIdsChunked(result.copiedAndDeletedIds)
                                database.favoriteDao().removeFavoritesChunked(result.copiedAndDeletedIds)
                                database.mediaLabelDao().deleteLabelsForMediaIdsChunked(result.copiedAndDeletedIds)
                            }
                        }
                    }
                    if (result.copiedAndDeletedIds.isNotEmpty()) {
                        _smartAlbumsRevision.value += 1L
                        refresh(context, showLoader = false, force = true)
                    }
                    markLocalMutation()
                }

                if (result.pendingDeletionPairs.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val sourceUris = result.pendingDeletionPairs.map { it.first.uri }
                    val sourceIds = result.pendingDeletionPairs.map { it.first.id }
                    val copiedUris = result.pendingDeletionPairs.map { it.second }
                    val launcher = permanentDeleteRequestLauncher
                    val pendingIntent = withContext(Dispatchers.IO) {
                        repository.createPermanentDeleteRequest(sourceUris)
                    }
                    if (pendingIntent != null && launcher != null) {
                        isDeletingForAlbumMove = true
                        pendingDeleteUris = sourceUris
                        pendingDeleteIds = sourceIds
                        pendingAlbumMoveCopiedUris = copiedUris
                        pendingAlbumMoveRollbackEntries = result.pendingDeletionPairs.map { (srcItem, destUri) ->
                            val rel = srcItem.path.removePrefix("/storage/emulated/0/").substringBeforeLast('/', "")
                            com.prantiux.pixelgallery.ui.components.MovedRollbackEntry(
                                destUri = destUri,
                                sourceAlbumId = srcItem.bucketId,
                                sourceAlbumName = srcItem.bucketName,
                                sourceRelativePath = if (rel.isNotBlank() && rel != srcItem.path) "$rel/" else null
                            )
                        }
                        pendingAlbumMoveTargetName = targetAlbum.name
                        hideMoveToAlbumDialog()
                        launcher.invoke(pendingIntent)
                        return true
                    } else {
                        withContext(Dispatchers.IO) {
                            copiedUris.forEach { uri ->
                                try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                            }
                        }
                        showOperationFeedback(
                            title = "Couldn't move items",
                            subtitle = "Enable Media management access in Settings or try again",
                            isError = true
                        )
                        hideMoveToAlbumDialog()
                        return false
                    }
                }

                val movedCount = result.updatedInPlace.size + result.copiedAndDeletedIds.size
                if (result.success) {
                    val itemType = if (movedCount == 1) {
                        if (items.firstOrNull()?.isVideo == true) "video" else "image"
                    } else {
                        "items"
                    }
                    showOperationFeedback(
                        title = "Moved $movedCount $itemType",
                        subtitle = "To ${targetAlbum.name}",
                        undoPayload = if (result.rollbackEntries.isNotEmpty()) {
                            com.prantiux.pixelgallery.ui.components.OperationUndoPayload.UndoMovedItems(result.rollbackEntries)
                        } else null
                    )
                    exitSelectionMode()
                    hideMoveToAlbumDialog()
                    true
                } else {
                    if (movedCount > 0) {
                        exitSelectionMode()
                    }
                    showOperationFeedback(
                        title = "Couldn't move items",
                        subtitle = "Failed moving to ${targetAlbum.name}",
                        isError = true
                    )
                    hideMoveToAlbumDialog()
                    false
                }
            } else {
                android.util.Log.w("MediaViewModel", "No items to move")
                false
            }
        } else {
            android.util.Log.e("MediaViewModel", "Repository not initialized")
            false
        }
    }
    
    // Grid type functions
    fun setGridType(type: GridType) {
        _gridType.value = type
        // Save to DataStore
        viewModelScope.launch {
            if (::settingsDataStore.isInitialized) {
                try {
                    settingsDataStore.saveGridType(type)
                } catch (e: Exception) {
                    // Ignore errors
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════
    // REFACTORED METHODS: Generate albums from cached media
    // ═══════════════════════════════════════════════════════════════════
    
    /**
     * Generate albums from cached media list (no MediaStore query)
     * 
     * This method groups media by bucketId and creates Album objects.
     * Used by refresh() to populate _albums StateFlow from cached data.
     * 
     * @param media Combined list of images and videos from cache
     * @return List of albums sorted by item count (descending)
     */
    private fun generateAlbumsFromCache(media: List<MediaItem>): List<Album> {
        if (media.isEmpty()) return emptyList()
        
        return media
            .groupBy { it.bucketId }
            .map { (bucketId, items) ->
                Album(
                    id = bucketId,
                    name = items.first().bucketName,
                    coverUri = items.firstOrNull()?.uri,
                    itemCount = items.size,
                    bucketDisplayName = items.first().bucketName,
                    topMediaUris = items.take(6).map { it.uri },
                    topMediaItems = items.take(6)
                )
            }
            .sortedByDescending { it.itemCount }
    }
    
    /**
     * Categorize albums into main (top 4) and other sections
     * 
     * @param albums List of albums generated from cache
     * @return CategorizedAlbums with mainAlbums and otherAlbums
     */
    private fun categorizeAlbumsFromCache(albums: List<Album>): CategorizedAlbums {
        // Top 4 albums go to main section
        val mainAlbums = albums.take(4)
        
        // Remaining albums go to other section
        val otherAlbums = albums.drop(4)
        
        return CategorizedAlbums(
            mainAlbums = mainAlbums,
            otherAlbums = otherAlbums
        )
    }
    
    /**
     * Start background sync to detect MediaStore changes
     * 
     * This is non-blocking and runs periodically to check for new media.
     * Updates StateFlows only if changes are detected.
     * 
     * TODO: Implement incremental updates instead of full refresh
     */
    private fun startBackgroundSync(context: Context) {
        // Cancel previous sync job if running
        backgroundSyncJob?.cancel()
        
        // Optional: Start periodic background sync
        // For now, we rely on user manually refreshing or observing ContentObserver
        // Future enhancement: Implement ContentObserver for automatic updates
        
        // backgroundSyncJob = viewModelScope.launch {
        //     while (isActive) {
        //         delay(30_000) // Check every 30 seconds
        //         // Compare with MediaStore and update if changed
        //     }
        // }
    }

    /**
     * Start observing MediaStore for changes
     * 
     * When photos/videos are added by other apps (e.g., camera),
     * this automatically triggers a refresh of the gallery.
     * 
     * @param context Context for ContentObserver registration
     */
    fun startObserving(context: Context) {
        synchronized(initLock) {
            if (mediaContentObserver != null) return
            mediaContentObserver = MediaContentObserver(context.applicationContext) { urisToProcess ->
                // ROOM-FIRST: ContentObserver triggers MediaStore → Room sync
                // Room flows auto-emit → UI updates automatically
                val now = SystemClock.elapsedRealtime()
                if (now < suppressObserverUntilMs) {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("SYNC_ENGINE", "MediaStore change detected, sync suppressed")
                    return@MediaContentObserver
                }
                
                val parsedIds = urisToProcess.mapNotNull { uri ->
                    try {
                        android.content.ContentUris.parseId(uri)
                    } catch (e: Exception) {
                        null
                    }
                }.toSet()

                if (parsedIds.isNotEmpty() && parsedIds.size == urisToProcess.size && parsedIds.size <= 25) {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) {
                        android.util.Log.d("SYNC_ENGINE", "MediaStore change: running incremental sync for ${parsedIds.size} items: $parsedIds")
                    }
                    syncMediaByIds(context, parsedIds)
                } else {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) {
                        android.util.Log.d("SYNC_ENGINE", "MediaStore change detected, triggering full sync (uris count: ${urisToProcess.size})")
                    }
                    lastSyncCompletedMs = 0L
                    refresh(context, showLoader = false)
                    scheduleDeferredLabelingIfNeeded(context)
                }
            }
            mediaContentObserver?.register(viewModelScope)
        }
    }
    /**
     * Incremental sync for specific media items
     * Fast-path: queries only the specified IDs from MediaStore, upserts into Room,
     * and purges deleted IDs without rescanning the entire database.
     */
    fun syncMediaByIds(context: Context, ids: Set<Long>) {
        if (!::database.isInitialized) {
            initialize(context)
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val mediaItems = repository.fetchMediaByIds(ids)
                val zoneId = java.time.ZoneId.systemDefault()
                val dayFormatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd", java.util.Locale.getDefault())
                val monthFormatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM", java.util.Locale.getDefault())

                val entities = mediaItems.map { item ->
                    val instant = java.time.Instant.ofEpochSecond(item.dateAdded)
                    val zonedDateTime = instant.atZone(zoneId)
                    val dayStr = dayFormatter.format(zonedDateTime)
                    val monthStr = monthFormatter.format(zonedDateTime)

                    MediaEntity(
                        id = item.id,
                        uri = item.uri.toString(),
                        displayName = item.displayName,
                        dateAdded = item.dateAdded,
                        bucketId = item.bucketId,
                        bucketName = item.bucketName,
                        mimeType = item.mimeType,
                        width = item.width,
                        height = item.height,
                        size = item.size,
                        duration = if (item.isVideo) item.duration else null,
                        isVideo = item.isVideo,
                        path = item.path,
                        dateGroupDay = dayStr,
                        dateGroupMonth = monthStr
                    )
                }

                val foundIds = entities.map { it.id }.toSet()
                val missingIds = ids.filterNot { it in foundIds }

                database.withTransaction {
                    if (entities.isNotEmpty()) {
                        database.mediaDao().upsertAll(entities)
                    }
                    if (missingIds.isNotEmpty()) {
                        database.mediaDao().deleteByIdsChunked(missingIds)
                        database.favoriteDao().removeFavoritesChunked(missingIds)
                        database.mediaLabelDao().deleteLabelsForMediaIdsChunked(missingIds)
                        _smartAlbumsRevision.value += 1L
                    }
                }

                if (entities.isNotEmpty()) {
                    scheduleDeferredLabelingIfNeeded(context)
                }
            } catch (e: Exception) {
                android.util.Log.e("SYNC_ENGINE", "Error in incremental sync, falling back to full refresh", e)
                lastSyncCompletedMs = 0L
                refresh(context, showLoader = false)
            }
        }
    }

    /**
     * Schedule deferred ML labeling only if unlabeled images exist.
     */
    fun scheduleDeferredLabelingIfNeeded(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val unlabeledCount = database.mediaDao().getUnlabeledImageCount()
                if (unlabeledCount > 0) {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaViewModel", "ML: Deferred labeling scheduled ($unlabeledCount unlabeled images)")
                    com.prantiux.pixelgallery.ml.ImageLabelScheduler.scheduleDeferredLabeling(context)
                } else {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaViewModel", "ML: No labeling needed (all images labeled)")
                }
            } catch (e: Exception) {
                android.util.Log.e("MediaViewModel", "Error checking labeling status", e)
            }
        }
    }
    
    /**
     * Stop observing MediaStore changes
     * 
     * Called when ViewModel is cleared to prevent memory leaks.
     */
    fun stopObserving() {
        mediaContentObserver?.unregister()
        mediaContentObserver = null
    }

    private fun markLocalMutation() {
        suppressObserverUntilMs = SystemClock.elapsedRealtime() + 1500L
    }

    private suspend fun removeMediaFromRoom(ids: List<Long>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            database.mediaDao().deleteByIdsChunked(ids)
            database.favoriteDao().removeFavoritesChunked(ids)
            database.mediaLabelDao().deleteLabelsForMediaIdsChunked(ids)
            _smartAlbumsRevision.value += 1L
        }
    }

    /**
     * Clean up resources when ViewModel is destroyed
     * 
     * Unregisters the MediaStore ContentObserver to prevent memory leaks.
     */
    override fun onCleared() {
        stopObserving()
        super.onCleared()
    }


}
