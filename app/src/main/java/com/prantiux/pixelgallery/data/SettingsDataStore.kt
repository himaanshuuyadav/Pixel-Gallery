package com.prantiux.pixelgallery.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prantiux.pixelgallery.viewmodel.GridType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class NavBarStyle {
    EXPRESSIVE_FLOATING,
    PIXEL_FLOATING,
    STANDARD_BOTTOM_BAR
}

// DataStore instance
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {
    companion object {
        private val GRID_TYPE_KEY = stringPreferencesKey("grid_type")
        private val SELECTED_ALBUMS_KEY = stringSetPreferencesKey("selected_albums")
        private val SELECTED_ALBUMS_INITIALIZED_KEY = booleanPreferencesKey("selected_albums_initialized")
        private val EXCLUDED_FROM_PHOTOS_KEY = stringSetPreferencesKey("excluded_from_photos_albums")
        private val EXCLUDED_FROM_PHOTOS_MIGRATED_KEY = booleanPreferencesKey("excluded_from_photos_migrated")
        private val PINCH_GESTURE_ENABLED_KEY = booleanPreferencesKey("pinch_gesture_enabled")
        private val STICKY_DATE_HEADERS_KEY = booleanPreferencesKey("sticky_date_headers")
        private val AUTO_PLAY_GRID_VIDEOS_KEY = booleanPreferencesKey("auto_play_grid_videos")
        private val HIDE_EMPTY_ALBUMS_KEY = booleanPreferencesKey("hide_empty_albums")
        private val DEFAULT_TAB_KEY = stringPreferencesKey("default_tab")
        private val LAST_USED_TAB_KEY = stringPreferencesKey("last_used_tab")
        private val THUMBNAIL_QUALITY_KEY = stringPreferencesKey("thumbnail_quality")
        private val CORNER_TYPE_KEY = stringPreferencesKey("corner_type")
        private val BADGE_TYPE_KEY = stringPreferencesKey("badge_type")
        private val APP_THEME_KEY = stringPreferencesKey("app_theme")
        private val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
        private val COLOR_PALETTE_KEY = stringPreferencesKey("color_palette")
        private val AMOLED_MODE_KEY = booleanPreferencesKey("amoled_mode")
        private val ALL_ALBUMS_VIEW_MODE_KEY = booleanPreferencesKey("all_albums_list_mode")
        private val SHOW_BADGE_KEY = booleanPreferencesKey("show_badge")
        private val SWIPE_DOWN_TO_CLOSE_KEY = booleanPreferencesKey("swipe_down_to_close")
        private val SWIPE_UP_TO_DETAILS_KEY = booleanPreferencesKey("swipe_up_to_details")
        private val DOUBLE_TAP_TO_ZOOM_KEY = booleanPreferencesKey("double_tap_to_zoom")
        private val DOUBLE_TAP_ZOOM_LEVEL_KEY = stringPreferencesKey("double_tap_zoom_level")
        private val INITIAL_SYNC_COMPLETED_KEY = booleanPreferencesKey("initial_sync_completed")
        // Security settings
        private val APP_LOCK_ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")
        private val APP_LOCK_TIMEOUT_KEY = stringPreferencesKey("app_lock_timeout")
        
        // Secure Folder Settings
        private val SECURE_FOLDER_SETUP_COMPLETED_KEY = booleanPreferencesKey("secure_folder_setup_completed")
        private val SECURE_FOLDER_USE_CUSTOM_PIN_KEY = booleanPreferencesKey("secure_folder_use_custom_pin")
        private val SECURE_FOLDER_PIN_HASH_KEY = stringPreferencesKey("secure_folder_pin_hash")
        private val SECURE_FOLDER_PIN_VERIFIER_KEY = stringPreferencesKey("secure_folder_pin_verifier")
        private val SECURE_FOLDER_WARNING_SEEN_KEY = booleanPreferencesKey("secure_folder_warning_seen")
        private val SECURE_FOLDER_FAILED_ATTEMPTS = intPreferencesKey("secure_folder_failed_attempts")
        private val SECURE_FOLDER_LOCKOUT_UNTIL = longPreferencesKey("secure_folder_lockout_until")

        // Playback settings
        private val AUTO_PLAY_VIDEOS_KEY = booleanPreferencesKey("auto_play_videos")
        private val RESUME_PLAYBACK_KEY = booleanPreferencesKey("resume_playback")
        private val LOOP_VIDEOS_KEY = booleanPreferencesKey("loop_videos")
        private val KEEP_SCREEN_ON_KEY = booleanPreferencesKey("keep_screen_on")
        private val MUTE_BY_DEFAULT_KEY = booleanPreferencesKey("mute_by_default")
        private val ALBUM_ORDER_MODE_KEY = stringPreferencesKey("album_order_mode")
        private val MAIN_ALBUM_ORDER_KEY = stringPreferencesKey("main_album_order")
        private val OTHER_ALBUM_ORDER_KEY = stringPreferencesKey("other_album_order")
        private val NAV_BAR_STYLE_KEY = stringPreferencesKey("nav_bar_style")
        private val HIDDEN_ALBUMS_KEY = stringSetPreferencesKey("hidden_albums")
        private val FAVORITE_ALBUMS_KEY = stringSetPreferencesKey("favorite_albums")
        private val AUTO_CHECK_UPDATES_KEY = booleanPreferencesKey("auto_check_updates")
    }

    private inline fun <T> preferenceFlow(
        crossinline transform: (Preferences) -> T
    ): Flow<T> = context.settingsDataStore.data
        .map { transform(it) }
        .distinctUntilChanged()
    
    /**
     * Get grid type as Flow
     */
    val gridTypeFlow: Flow<GridType> = preferenceFlow { preferences ->
        val gridTypeString = preferences[GRID_TYPE_KEY] ?: GridType.DAY_4.name
        try {
            GridType.valueOf(gridTypeString)
        } catch (e: Exception) {
            GridType.DAY_4
        }
    }
    
    /**
     * Save grid type preference
     */
    suspend fun saveGridType(gridType: GridType) {
        context.settingsDataStore.edit { preferences ->
            preferences[GRID_TYPE_KEY] = gridType.name
        }
    }
    
    /**
     * Get selected albums as Flow
     */
    val selectedAlbumsFlow: Flow<Set<String>> = preferenceFlow { preferences ->
        preferences[SELECTED_ALBUMS_KEY] ?: emptySet()
    }

    val selectedAlbumsInitializedFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[SELECTED_ALBUMS_INITIALIZED_KEY]
            ?: (preferences[SELECTED_ALBUMS_KEY]?.isNotEmpty() == true)
    }
    
    /**
     * Save selected albums preference
     */
    suspend fun saveSelectedAlbums(albumIds: Set<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[SELECTED_ALBUMS_KEY] = albumIds
            preferences[SELECTED_ALBUMS_INITIALIZED_KEY] = true
        }
    }

    /**
     * Albums explicitly excluded from the main Photos tab (exclude-list so new folders default ON)
     */
    val excludedFromPhotosFlow: Flow<Set<String>> = preferenceFlow { preferences ->
        preferences[EXCLUDED_FROM_PHOTOS_KEY] ?: emptySet()
    }

    val excludedFromPhotosMigratedFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[EXCLUDED_FROM_PHOTOS_MIGRATED_KEY] ?: false
    }

    suspend fun saveExcludedFromPhotos(excludedIds: Set<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[EXCLUDED_FROM_PHOTOS_KEY] = excludedIds
            preferences[EXCLUDED_FROM_PHOTOS_MIGRATED_KEY] = true
        }
    }
    
    // --- Secure Folder Settings ---
    val secureFolderSetupCompletedFlow: Flow<Boolean> = preferenceFlow { it[SECURE_FOLDER_SETUP_COMPLETED_KEY] ?: false }
    val secureFolderUseCustomPinFlow: Flow<Boolean> = preferenceFlow { it[SECURE_FOLDER_USE_CUSTOM_PIN_KEY] ?: false }
    val secureFolderPinHashFlow: Flow<String?> = preferenceFlow { it[SECURE_FOLDER_PIN_HASH_KEY] }
    val secureFolderPinVerifierFlow: Flow<String?> = preferenceFlow { it[SECURE_FOLDER_PIN_VERIFIER_KEY] }
    val secureFolderWarningSeenFlow: Flow<Boolean> = preferenceFlow { it[SECURE_FOLDER_WARNING_SEEN_KEY] ?: false }
    val secureFolderLockoutUntilFlow: Flow<Long> = preferenceFlow { it[SECURE_FOLDER_LOCKOUT_UNTIL] ?: 0L }

    suspend fun saveSecureFolderWarningSeen() {
        context.settingsDataStore.edit { preferences ->
            preferences[SECURE_FOLDER_WARNING_SEEN_KEY] = true
        }
    }

    suspend fun recordFailedAttempt() {
        context.settingsDataStore.edit { preferences ->
            val attempts = (preferences[SECURE_FOLDER_FAILED_ATTEMPTS] ?: 0) + 1
            preferences[SECURE_FOLDER_FAILED_ATTEMPTS] = attempts
            
            if (attempts >= 5) {
                // Exponential backoff: 30s, 1m, 2m, 4m...
                val multiplier = Math.pow(2.0, (attempts - 5).toDouble()).toLong()
                val lockoutDuration = 30_000L * multiplier
                preferences[SECURE_FOLDER_LOCKOUT_UNTIL] = System.currentTimeMillis() + lockoutDuration
            }
        }
    }

    suspend fun resetFailedAttempts() {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(SECURE_FOLDER_FAILED_ATTEMPTS)
            preferences.remove(SECURE_FOLDER_LOCKOUT_UNTIL)
        }
    }

    suspend fun saveSecureFolderSetup(useCustomPin: Boolean, pinVerifier: String?) {
        context.settingsDataStore.edit { preferences ->
            preferences[SECURE_FOLDER_SETUP_COMPLETED_KEY] = true
            preferences[SECURE_FOLDER_USE_CUSTOM_PIN_KEY] = useCustomPin
            preferences.remove(SECURE_FOLDER_PIN_HASH_KEY)
            if (pinVerifier != null) {
                preferences[SECURE_FOLDER_PIN_VERIFIER_KEY] = pinVerifier
            } else {
                preferences.remove(SECURE_FOLDER_PIN_VERIFIER_KEY)
            }
        }
    }

    suspend fun upgradeSecureFolderPinVerifier(pinVerifier: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[SECURE_FOLDER_PIN_VERIFIER_KEY] = pinVerifier
            preferences.remove(SECURE_FOLDER_PIN_HASH_KEY)
        }
    }
    
    suspend fun clearSecureFolderSetup() {
        context.settingsDataStore.edit { preferences ->
            preferences[SECURE_FOLDER_SETUP_COMPLETED_KEY] = false
            preferences.remove(SECURE_FOLDER_USE_CUSTOM_PIN_KEY)
            preferences.remove(SECURE_FOLDER_PIN_HASH_KEY)
            preferences.remove(SECURE_FOLDER_PIN_VERIFIER_KEY)
            preferences.remove(SECURE_FOLDER_WARNING_SEEN_KEY)
            preferences.remove(SECURE_FOLDER_FAILED_ATTEMPTS)
            preferences.remove(SECURE_FOLDER_LOCKOUT_UNTIL)
        }
    }

    /**
     * Get pinch gesture enabled state as Flow
     */
    val pinchGestureEnabledFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[PINCH_GESTURE_ENABLED_KEY] ?: true
    }
    
    /**
     * Save pinch gesture enabled preference
     */
    suspend fun savePinchGestureEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[PINCH_GESTURE_ENABLED_KEY] = enabled
        }
    }
    
    /**
     * Get sticky date headers state as Flow
     */
    val stickyDateHeadersFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[STICKY_DATE_HEADERS_KEY] ?: true
    }
    
    /**
     * Save sticky date headers preference
     */
    suspend fun saveStickyDateHeaders(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[STICKY_DATE_HEADERS_KEY] = enabled
        }
    }
    
    /**
     * Get auto play grid videos state as Flow
     */
    val autoPlayGridVideosFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[AUTO_PLAY_GRID_VIDEOS_KEY] ?: false
    }
    
    /**
     * Save auto play grid videos preference
     */
    suspend fun saveAutoPlayGridVideos(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[AUTO_PLAY_GRID_VIDEOS_KEY] = enabled
        }
    }
    
    /**
     * Get hide empty albums state as Flow
     */
    val hideEmptyAlbumsFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[HIDE_EMPTY_ALBUMS_KEY] ?: false
    }
    
    /**
     * Save hide empty albums preference
     */
    suspend fun saveHideEmptyAlbums(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[HIDE_EMPTY_ALBUMS_KEY] = enabled
        }
    }
    
    /**
     * Get default tab as Flow
     */
    val defaultTabFlow: Flow<String> = preferenceFlow { preferences ->
        val raw = preferences[DEFAULT_TAB_KEY] ?: "Photos"
        if (raw == "Gallery") "Photos" else raw
    }

    /**
     * Get initial sync completed state as Flow
     */
    val initialSyncCompletedFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[INITIAL_SYNC_COMPLETED_KEY] ?: false
    }
    
    /**
     * Save default tab preference
     */
    suspend fun saveDefaultTab(tab: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[DEFAULT_TAB_KEY] = tab
        }
    }

    /**
     * Save initial sync completed flag
     */
    suspend fun setInitialSyncCompleted(value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[INITIAL_SYNC_COMPLETED_KEY] = value
        }
    }
    
    /**
     * Get app lock state as Flow
     */
    val appLockEnabledFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[APP_LOCK_ENABLED_KEY] ?: false
    }
    
    /**
     * Save app lock preference
     */
    suspend fun saveAppLockEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[APP_LOCK_ENABLED_KEY] = enabled
        }
    }

    val appLockTimeoutFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[APP_LOCK_TIMEOUT_KEY] ?: "Immediate"
    }

    suspend fun saveAppLockTimeout(timeout: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[APP_LOCK_TIMEOUT_KEY] = timeout
        }
    }
    
    /**
     * Get last used tab as Flow
     */
    val lastUsedTabFlow: Flow<String> = preferenceFlow { preferences ->
        val raw = preferences[LAST_USED_TAB_KEY] ?: "Photos"
        if (raw == "Gallery") "Photos" else raw
    }
    
    /**
     * Save last used tab preference
     */
    suspend fun saveLastUsedTab(tab: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[LAST_USED_TAB_KEY] = tab
        }
    }
    
    /**
     * Get thumbnail quality as Flow
     */
    val thumbnailQualityFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[THUMBNAIL_QUALITY_KEY] ?: "Automatic"
    }
    
    /**
     * Save thumbnail quality preference
     */
    suspend fun saveThumbnailQuality(quality: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[THUMBNAIL_QUALITY_KEY] = quality
        }
    }
    
    /**
     * Get corner type as Flow
     */
    val cornerTypeFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[CORNER_TYPE_KEY] ?: "Rounded"
    }
    
    /**
     * Save corner type preference
     */
    suspend fun saveCornerType(cornerType: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[CORNER_TYPE_KEY] = cornerType
        }
    }
    
    /**
     * Get badge type as Flow
     */
    val badgeTypeFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[BADGE_TYPE_KEY] ?: "Duration with icon"
    }
    
    /**
     * Save badge type preference
     */
    suspend fun saveBadgeType(badgeType: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[BADGE_TYPE_KEY] = badgeType
        }
    }
    
    /**
     * Get app theme as Flow
     */
    val appThemeFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[APP_THEME_KEY] ?: "System Default"
    }
    
    /**
     * Save app theme preference
     */
    suspend fun saveAppTheme(theme: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[APP_THEME_KEY] = theme
        }
    }
    
    /**
     * Get dynamic color state as Flow
     */
    val dynamicColorFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[DYNAMIC_COLOR_KEY] ?: true
    }
    
    /**
     * Save dynamic color preference
     */
    suspend fun saveDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[DYNAMIC_COLOR_KEY] = enabled
        }
    }

    /**
     * Get selected curated color palette ID (used when dynamic color is off)
     */
    val colorPaletteFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[COLOR_PALETTE_KEY] ?: "PIXEL_COBALT"
    }

    suspend fun saveColorPalette(paletteId: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[COLOR_PALETTE_KEY] = paletteId
        }
    }

    /**
     * Get All Albums layout mode (false = grid, true = list)
     */
    val allAlbumsListModeFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[ALL_ALBUMS_VIEW_MODE_KEY] ?: false
    }

    suspend fun saveAllAlbumsListMode(isListMode: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[ALL_ALBUMS_VIEW_MODE_KEY] = isListMode
        }
    }
    
    /**
     * Get AMOLED mode state as Flow
     */
    val amoledModeFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[AMOLED_MODE_KEY] ?: false
    }
    
    /**
     * Save AMOLED mode preference
     */
    suspend fun saveAmoledMode(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[AMOLED_MODE_KEY] = enabled
        }
    }
    
    /**
     * Get show badge state as Flow
     */
    val showBadgeFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[SHOW_BADGE_KEY] ?: true
    }
    
    /**
     * Save show badge preference
     */
    suspend fun saveShowBadge(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[SHOW_BADGE_KEY] = enabled
        }
    }

    /**
     * Get swipe down to close state as Flow
     */
    val swipeDownToCloseFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[SWIPE_DOWN_TO_CLOSE_KEY] ?: true
    }
    
    /**
     * Save swipe down to close preference
     */
    suspend fun saveSwipeDownToClose(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[SWIPE_DOWN_TO_CLOSE_KEY] = enabled
        }
    }
    
    /**
     * Get swipe up to details state as Flow
     */
    val swipeUpToDetailsFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[SWIPE_UP_TO_DETAILS_KEY] ?: true
    }
    
    /**
     * Save swipe up to details preference
     */
    suspend fun saveSwipeUpToDetails(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[SWIPE_UP_TO_DETAILS_KEY] = enabled
        }
    }
    
    /**
     * Get double tap to zoom state as Flow
     */
    val doubleTapToZoomFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[DOUBLE_TAP_TO_ZOOM_KEY] ?: true
    }
    
    /**
     * Save double tap to zoom preference
     */
    suspend fun saveDoubleTapToZoom(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[DOUBLE_TAP_TO_ZOOM_KEY] = enabled
        }
    }
    
    /**
     * Get double tap zoom level as Flow
     */
    val doubleTapZoomLevelFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[DOUBLE_TAP_ZOOM_LEVEL_KEY] ?: "2x"
    }
    
    /**
     * Save double tap zoom level preference
     */
    suspend fun saveDoubleTapZoomLevel(level: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[DOUBLE_TAP_ZOOM_LEVEL_KEY] = level
        }
    }
    
    // Playback settings
    
    /**
     * Get auto-play videos state as Flow
     */
    val autoPlayVideosFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[AUTO_PLAY_VIDEOS_KEY] ?: true
    }
    
    /**
     * Save auto-play videos preference
     */
    suspend fun saveAutoPlayVideos(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[AUTO_PLAY_VIDEOS_KEY] = enabled
        }
    }
    
    /**
     * Get resume playback state as Flow
     */
    val resumePlaybackFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[RESUME_PLAYBACK_KEY] ?: true
    }
    
    /**
     * Save resume playback preference
     */
    suspend fun saveResumePlayback(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[RESUME_PLAYBACK_KEY] = enabled
        }
    }
    
    /**
     * Get loop videos state as Flow
     */
    val loopVideosFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[LOOP_VIDEOS_KEY] ?: false
    }
    
    /**
     * Save loop videos preference
     */
    suspend fun saveLoopVideos(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[LOOP_VIDEOS_KEY] = enabled
        }
    }
    
    /**
     * Get keep screen on state as Flow
     */
    val keepScreenOnFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[KEEP_SCREEN_ON_KEY] ?: true
    }
    
    /**
     * Save keep screen on preference
     */
    suspend fun saveKeepScreenOn(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEEP_SCREEN_ON_KEY] = enabled
        }
    }
    
    /**
     * Get mute by default state as Flow
     */
    val muteByDefaultFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[MUTE_BY_DEFAULT_KEY] ?: true
    }
    
    /**
     * Save mute by default preference
     */
    suspend fun saveMuteByDefault(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[MUTE_BY_DEFAULT_KEY] = enabled
        }
    }

    /**
     * Get album ordering mode as Flow.
     */
    val albumOrderModeFlow: Flow<String> = preferenceFlow { preferences ->
        preferences[ALBUM_ORDER_MODE_KEY] ?: "Based on no. of images"
    }

    /**
     * Save album ordering mode preference.
     */
    suspend fun saveAlbumOrderMode(mode: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[ALBUM_ORDER_MODE_KEY] = mode
        }
    }

    /**
     * Get nav bar style as Flow
     */
    val navBarStyleFlow: Flow<NavBarStyle> = preferenceFlow { preferences ->
        val styleString = preferences[NAV_BAR_STYLE_KEY] ?: NavBarStyle.EXPRESSIVE_FLOATING.name
        try {
            NavBarStyle.valueOf(styleString)
        } catch (e: Exception) {
            NavBarStyle.EXPRESSIVE_FLOATING
        }
    }

    /**
     * Save nav bar style preference
     */
    suspend fun saveNavBarStyle(style: NavBarStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[NAV_BAR_STYLE_KEY] = style.name
        }
    }

    /**
     * Get saved main album order as Flow.
     */
    val mainAlbumOrderFlow: Flow<List<String>> = preferenceFlow { preferences ->
        decodeOrderedIds(preferences[MAIN_ALBUM_ORDER_KEY])
    }

    /**
     * Save main album order.
     */
    suspend fun saveMainAlbumOrder(albumIds: List<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[MAIN_ALBUM_ORDER_KEY] = encodeOrderedIds(albumIds)
        }
    }

    /**
     * Get saved other album order as Flow.
     */
    val otherAlbumOrderFlow: Flow<List<String>> = preferenceFlow { preferences ->
        decodeOrderedIds(preferences[OTHER_ALBUM_ORDER_KEY])
    }

    /**
     * Save other album order.
     */
    suspend fun saveOtherAlbumOrder(albumIds: List<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[OTHER_ALBUM_ORDER_KEY] = encodeOrderedIds(albumIds)
        }
    }

    /**
     * Save both album sections in one transaction.
     */
    suspend fun saveAlbumOrders(mainAlbumIds: List<String>, otherAlbumIds: List<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[MAIN_ALBUM_ORDER_KEY] = encodeOrderedIds(mainAlbumIds)
            preferences[OTHER_ALBUM_ORDER_KEY] = encodeOrderedIds(otherAlbumIds)
        }
    }

    /**
     * Get hidden album IDs as Flow
     */
    val hiddenAlbumsFlow: Flow<Set<String>> = preferenceFlow { preferences ->
        preferences[HIDDEN_ALBUMS_KEY] ?: emptySet()
    }

    suspend fun saveHiddenAlbums(albumIds: Set<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[HIDDEN_ALBUMS_KEY] = albumIds
        }
    }

    suspend fun toggleHiddenAlbum(albumId: String): Boolean {
        var nowHidden = false
        context.settingsDataStore.edit { preferences ->
            val current = preferences[HIDDEN_ALBUMS_KEY] ?: emptySet()
            if (albumId in current) {
                preferences[HIDDEN_ALBUMS_KEY] = current - albumId
                nowHidden = false
            } else {
                preferences[HIDDEN_ALBUMS_KEY] = current + albumId
                nowHidden = true
            }
        }
        return nowHidden
    }

    suspend fun setAlbumHidden(albumId: String, hidden: Boolean) {
        context.settingsDataStore.edit { preferences ->
            val current = preferences[HIDDEN_ALBUMS_KEY] ?: emptySet()
            preferences[HIDDEN_ALBUMS_KEY] = if (hidden) current + albumId else current - albumId
        }
    }

    /**
     * Get favorite album IDs as Flow
     */
    val favoriteAlbumsFlow: Flow<Set<String>> = preferenceFlow { preferences ->
        preferences[FAVORITE_ALBUMS_KEY] ?: emptySet()
    }

    suspend fun saveFavoriteAlbums(albumIds: Set<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[FAVORITE_ALBUMS_KEY] = albumIds
        }
    }

    suspend fun toggleFavoriteAlbum(albumId: String) {
        context.settingsDataStore.edit { preferences ->
            val current = preferences[FAVORITE_ALBUMS_KEY] ?: emptySet()
            if (albumId in current) {
                preferences[FAVORITE_ALBUMS_KEY] = current - albumId
            } else {
                preferences[FAVORITE_ALBUMS_KEY] = current + albumId
            }
        }
    }

    val autoCheckUpdatesFlow: Flow<Boolean> = preferenceFlow { preferences ->
        preferences[AUTO_CHECK_UPDATES_KEY] ?: true
    }

    suspend fun saveAutoCheckUpdates(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[AUTO_CHECK_UPDATES_KEY] = enabled
        }
    }

    private fun encodeOrderedIds(ids: List<String>): String {
        return ids.joinToString(separator = ",")
    }

    private fun decodeOrderedIds(encoded: String?): List<String> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
}
