package com.prantiux.pixelgallery.ui.screens.settings

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.components.SubPageScaffold
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import coil.imageLoader
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R

import android.widget.Toast
import androidx.biometric.BiometricManager
import com.prantiux.pixelgallery.data.NavBarStyle
import com.prantiux.pixelgallery.viewmodel.GridType
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    viewModel: com.prantiux.pixelgallery.viewmodel.MediaViewModel,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    onNavigateToGalleryView: () -> Unit = {},
    onNavigateToPreviews: () -> Unit = {},
    onNavigateToViewing: () -> Unit = {},
    onNavigateToHidden: () -> Unit = {},
    onNavigateToChangePin: () -> Unit = {},
    onBackClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appLockEnabled by settingsDataStore.appLockEnabledFlow.collectAsState(initial = false)
    val appLockTimeout by settingsDataStore.appLockTimeoutFlow.collectAsState(initial = "Immediate")
    val gridType by viewModel.gridType.collectAsState()
    val appTheme by settingsDataStore.appThemeFlow.collectAsState(initial = "System Default")
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(initial = NavBarStyle.EXPRESSIVE_FLOATING)
    val defaultTab by settingsDataStore.defaultTabFlow.collectAsState(initial = "Photos")
    val secureFolderSetupCompleted by settingsDataStore.secureFolderSetupCompletedFlow.collectAsState(initial = false)
    var showLayoutSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showNavigationSheet by remember { mutableStateOf(false) }
    var showSecureFolderSheet by remember { mutableStateOf(false) }
    var showAppLockTimeoutSheet by remember { mutableStateOf(false) }
    var showIndexingSheet by remember { mutableStateOf(false) }
    val indexingStatus by viewModel.indexingStatus.collectAsState()
    val isLabelingInProgress by viewModel.isLabelingInProgress.collectAsState()
    val labelingProgress by viewModel.labelingProgress.collectAsState()
    var cacheSizeBytes by remember { mutableLongStateOf(0L) }
    val autoCheckUpdates by settingsDataStore.autoCheckUpdatesFlow.collectAsState(initial = true)
    val updateManager = remember(context) {
        com.prantiux.pixelgallery.data.update.GitHubUpdateManager(context)
    }
    var isCheckingForUpdate by remember { mutableStateOf(false) }
    var isLoadingChangelog by remember { mutableStateOf(false) }
    var availableUpdateTag by remember { mutableStateOf<String?>(null) }
    var updateSheetState by remember {
        mutableStateOf<com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState?>(null)
    }
    var changelogReleases by remember {
        mutableStateOf<List<com.prantiux.pixelgallery.data.update.GitHubRelease>?>(null)
    }
    val currentVersionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    val performUpdateCheck: () -> Unit = {
        if (!isCheckingForUpdate) {
            coroutineScope.launch {
                isCheckingForUpdate = true
                updateSheetState = com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.Checking
                try {
                    updateSheetState = when (val result = updateManager.checkForUpdates()) {
                        is com.prantiux.pixelgallery.data.update.UpdateResult.NewUpdate -> {
                            availableUpdateTag = result.release.tagName
                            com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.UpdateAvailable(result.release)
                        }
                        is com.prantiux.pixelgallery.data.update.UpdateResult.NoUpdate -> {
                            availableUpdateTag = null
                            com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.UpToDate(currentVersionName)
                        }
                        is com.prantiux.pixelgallery.data.update.UpdateResult.NoReleasesYet -> {
                            com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.NoReleasesYet
                        }
                        is com.prantiux.pixelgallery.data.update.UpdateResult.Error -> {
                            com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.Error(
                                context.getString(R.string.update_error_subtitle)
                            )
                        }
                    }
                } finally {
                    isCheckingForUpdate = false
                }
            }
        }
    }

    val openChangelog: () -> Unit = {
        if (!isLoadingChangelog) {
            coroutineScope.launch {
                isLoadingChangelog = true
                try {
                    val releases = updateManager.fetchAllReleases()
                    if (releases == null) {
                        updateSheetState = com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.Error(
                            context.getString(R.string.update_changelog_failed)
                        )
                    } else {
                        changelogReleases = releases
                    }
                } finally {
                    isLoadingChangelog = false
                }
            }
        }
    }
    var canManageMedia by remember {
        mutableStateOf(
            com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasManageMediaPermission(context)
        )
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                canManageMedia = com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasManageMediaPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun calculateTempCacheBytes(): Long {
        val imageCacheSize = context.imageLoader.diskCache?.size ?: 0L
        val sharePreparedSize = File(context.cacheDir, "share_prepared").walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val securePlaybackSize = File(context.cacheDir, "secure_playback").walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val motionPreviewSize = File(context.cacheDir, "motion_preview").walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val appUpdatesSize = File(context.cacheDir, "app_updates").walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return imageCacheSize + sharePreparedSize + securePlaybackSize + motionPreviewSize + appUpdatesSize
    }

    LaunchedEffect(Unit) {
        cacheSizeBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            calculateTempCacheBytes()
        }
    }

    LaunchedEffect(isLabelingInProgress, labelingProgress?.first) {
        viewModel.refreshIndexingStatus()
    }
    
    SubPageScaffold(
        title = stringResource(R.string.settings),
        subtitle = null,
        onNavigateBack = onBackClick
    ) {
        // Appearance & Behavior Section
        item {
            CategoryHeader(stringResource(R.string.appearance_and_behavior), topPadding = 0.dp)
        }
        item {
            SettingsGroup {
                val layoutSummary = when (gridType) {
                    GridType.DAY_3 -> "Day • 3 columns"
                    GridType.DAY_4 -> "Day • 4 columns"
                    GridType.MONTH_6 -> "Month • 6 columns"
                    GridType.MONTH_9 -> "Month • 9 columns"
                }
                GroupedSettingItem(
                    title = stringResource(R.string.layout),
                    subtitle = layoutSummary,
                    iconUnicode = FontIcons.GridView,
                    position = SettingPosition.TOP,
                    onClick = { showLayoutSheet = true }
                )
                GroupedSettingItem(
                    title = stringResource(R.string.photos_view),
                    subtitle = stringResource(R.string.photos_view_subtitle),
                    iconUnicode = FontIcons.Folder,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToGalleryView
                )
                GroupedSettingItem(
                    title = stringResource(R.string.theme),
                    subtitle = appTheme,
                    iconUnicode = FontIcons.Palette,
                    position = SettingPosition.MIDDLE,
                    onClick = { showThemeSheet = true }
                )
                GroupedSettingItem(
                    title = stringResource(R.string.previews),
                    subtitle = stringResource(R.string.previews_subtitle),
                    iconUnicode = FontIcons.Image,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToPreviews
                )
                GroupedSettingItem(
                    title = stringResource(R.string.viewing),
                    subtitle = stringResource(R.string.viewing_subtitle),
                    iconUnicode = FontIcons.ZoomIn,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToViewing
                )
                val navStyleLabel = when (navBarStyle) {
                    NavBarStyle.EXPRESSIVE_FLOATING -> "Expressive bar"
                    NavBarStyle.PIXEL_FLOATING -> "Pixel bar"
                    NavBarStyle.STANDARD_BOTTOM_BAR -> "Standard bar"
                }
                GroupedSettingItem(
                    title = stringResource(R.string.navigation_and_launch),
                    subtitle = "$navStyleLabel • Start in $defaultTab",
                    iconUnicode = FontIcons.Tab,
                    position = SettingPosition.BOTTOM,
                    onClick = { showNavigationSheet = true }
                )
            }
        }
        
        // Privacy & Security Section
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        item {
            CategoryHeader(stringResource(R.string.privacy_and_security))
        }
        item {
            SettingsGroup {
                GroupedSettingToggle(
                    title = stringResource(R.string.app_lock),
                    subtitle = stringResource(R.string.app_lock_subtitle),
                    iconUnicode = FontIcons.Lock,
                    checked = appLockEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (com.prantiux.pixelgallery.data.DeviceAuthHelper.canAuthenticate(context)) {
                                coroutineScope.launch { settingsDataStore.saveAppLockEnabled(true) }
                            } else {
                                Toast.makeText(
                                    context,
                                    "Set up a device screen lock or fingerprint first",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            coroutineScope.launch { settingsDataStore.saveAppLockEnabled(false) }
                        }
                    },
                    position = SettingPosition.TOP
                )

                if (appLockEnabled) {
                    GroupedSettingItem(
                        title = "Lock after",
                        subtitle = appLockTimeout,
                        iconUnicode = FontIcons.Timer,
                        position = SettingPosition.MIDDLE,
                        onClick = { showAppLockTimeoutSheet = true }
                    )
                }

                val liveProcessed = maxOf(labelingProgress?.first ?: 0, indexingStatus.first)
                val liveTotal = maxOf(labelingProgress?.second ?: 0, indexingStatus.second)
                val indexSubtitle = if (liveTotal == 0) {
                    stringResource(R.string.indexing_default_subtitle)
                } else if (liveProcessed >= liveTotal && !isLabelingInProgress) {
                    stringResource(R.string.indexing_complete, liveTotal)
                } else {
                    stringResource(R.string.indexing_in_progress, liveProcessed, liveTotal)
                }

                GroupedSettingItem(
                    title = stringResource(R.string.smart_search_indexing),
                    subtitle = indexSubtitle,
                    iconUnicode = FontIcons.Search,
                    position = SettingPosition.MIDDLE,
                    onClick = {
                        viewModel.refreshIndexingStatus()
                        showIndexingSheet = true
                    }
                )

                GroupedSettingItem(
                    title = stringResource(R.string.hidden_albums),
                    subtitle = stringResource(R.string.hidden_albums_subtitle),
                    iconUnicode = FontIcons.VisibilityOff,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToHidden
                )

                val cacheSubtitle = if (cacheSizeBytes > 0L) {
                    val formatted = android.text.format.Formatter.formatShortFileSize(context, cacheSizeBytes)
                    "$formatted cached thumbnails & temp files"
                } else {
                    stringResource(R.string.clear_cache_subtitle)
                }
                GroupedSettingItem(
                    title = stringResource(R.string.clear_cache),
                    subtitle = cacheSubtitle,
                    iconUnicode = FontIcons.CleaningServices,
                    position = SettingPosition.MIDDLE,
                    onClick = {
                        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            context.imageLoader.diskCache?.clear()
                            context.imageLoader.memoryCache?.clear()
                            File(context.cacheDir, "share_prepared").deleteRecursively()
                            File(context.cacheDir, "secure_share").deleteRecursively()
                            File(context.cacheDir, "secure_playback").deleteRecursively()
                            File(context.cacheDir, "motion_preview").deleteRecursively()
                            File(context.cacheDir, "app_updates").deleteRecursively()
                            val updatedSize = calculateTempCacheBytes()
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                cacheSizeBytes = updatedSize
                                Toast.makeText(context, context.getString(R.string.cache_cleared_toast), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )

                GroupedSettingItem(
                    title = stringResource(R.string.secure_folder),
                    subtitle = if (secureFolderSetupCompleted) {
                        stringResource(R.string.secure_folder_settings_subtitle)
                    } else {
                        "Not set up yet"
                    },
                    iconUnicode = FontIcons.Lock,
                    position = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SettingPosition.MIDDLE else SettingPosition.BOTTOM,
                    onClick = { showSecureFolderSheet = true }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    GroupedSettingItem(
                        title = "Media management access",
                        subtitle = if (canManageMedia) {
                            "Allowed — modify & delete media without system popups"
                        } else {
                            "Not allowed — tap to open Media management settings"
                        },
                        iconUnicode = FontIcons.Settings,
                        position = SettingPosition.BOTTOM,
                        onClick = {
                            com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                            if (!com.prantiux.pixelgallery.ui.utils.PermissionUtils.openManageMediaSettings(context)) {
                                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                                Toast.makeText(
                                    context,
                                    "Open Settings > Apps > Special app access > Media management apps",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    )
                }
            }
        }
        
        // About Section
        item {
            Spacer(modifier = Modifier.height(16.dp))
            AboutSettings(
                autoCheckUpdates = autoCheckUpdates,
                onAutoCheckUpdatesChange = { enabled ->
                    coroutineScope.launch { settingsDataStore.saveAutoCheckUpdates(enabled) }
                },
                isCheckingForUpdate = isCheckingForUpdate,
                isLoadingChangelog = isLoadingChangelog,
                availableUpdateTag = availableUpdateTag,
                onCheckForUpdate = performUpdateCheck,
                onViewChangelog = openChangelog
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showLayoutSheet) {
        LayoutBottomSheet(
            viewModel = viewModel,
            settingsDataStore = settingsDataStore,
            onDismiss = { showLayoutSheet = false }
        )
    }

    if (showThemeSheet) {
        ThemeBottomSheet(
            settingsDataStore = settingsDataStore,
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showNavigationSheet) {
        NavigationLaunchBottomSheet(
            settingsDataStore = settingsDataStore,
            onDismiss = { showNavigationSheet = false }
        )
    }

    if (showSecureFolderSheet) {
        SecureFolderBottomSheet(
            settingsDataStore = settingsDataStore,
            onNavigateToChangePin = onNavigateToChangePin,
            onDismiss = { showSecureFolderSheet = false }
        )
    }

    if (showAppLockTimeoutSheet) {
        SelectionBottomSheet(
            title = "Lock after",
            iconUnicode = FontIcons.Timer,
            options = listOf("Immediate", "1 min", "5 min"),
            currentSelection = appLockTimeout,
            onOptionSelected = { selected ->
                coroutineScope.launch { settingsDataStore.saveAppLockTimeout(selected) }
                showAppLockTimeoutSheet = false
            },
            onDismiss = { showAppLockTimeoutSheet = false }
        )
    }

    updateSheetState?.let { state ->
        com.prantiux.pixelgallery.ui.components.UpdateCheckBottomSheet(
            state = state,
            currentVersion = currentVersionName,
            onRetry = performUpdateCheck,
            onViewChangelog = openChangelog,
            onDismiss = { updateSheetState = null }
        )
    }

    changelogReleases?.let { releases ->
        com.prantiux.pixelgallery.ui.components.ChangelogBottomSheet(
            releases = releases,
            currentVersion = currentVersionName,
            onDismiss = { changelogReleases = null },
            onOpenUpdateSheet = { release ->
                availableUpdateTag = release.tagName
                updateSheetState = com.prantiux.pixelgallery.ui.components.UpdateCheckSheetState.UpdateAvailable(release)
            }
        )
    }

    if (showIndexingSheet) {
        val sheetProcessed = maxOf(labelingProgress?.first ?: 0, indexingStatus.first)
        val sheetTotal = maxOf(labelingProgress?.second ?: 0, indexingStatus.second)
        SmartSearchIndexingBottomSheet(
            processedCount = sheetProcessed,
            totalCount = sheetTotal,
            isIndexing = isLabelingInProgress,
            onIndexRemainingClick = {
                viewModel.triggerManualIndexing(context)
                Toast.makeText(
                    context,
                    context.getString(R.string.indexing_started_toast),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onRebuildIndexClick = {
                viewModel.rebuildSearchIndex(context)
                Toast.makeText(
                    context,
                    context.getString(R.string.indexing_started_toast),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showIndexingSheet = false }
        )
    }

}

enum class SettingPosition {
    TOP, MIDDLE, BOTTOM, SINGLE
}

@Composable
internal fun CategoryHeader(title: String, topPadding: androidx.compose.ui.unit.Dp = 28.dp) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = topPadding, bottom = 12.dp)
    )
}

@Composable
internal fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        content()
    }
}

@Composable
internal fun GroupedSettingItem(
    title: String,
    subtitle: String = "",
    iconUnicode: String,
    position: SettingPosition,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
        when (position) {
            SettingPosition.TOP -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.TOP
            SettingPosition.MIDDLE -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
            SettingPosition.BOTTOM -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
            SettingPosition.SINGLE -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.SINGLE
        }
    )
    
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .bounceClick()
            .fillMaxWidth()
    ) {
        val isPressed by interactionSource.collectIsPressedAsState()
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FontIcon(
                unicode = iconUnicode,
                contentDescription = null,
                size = 24.sp,
                tint = if (enabled) MaterialTheme.colorScheme.primary 
                       else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                filled = isPressed
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface 
                           else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                               else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    )
                }
            }
            FontIcon(
                unicode = FontIcons.KeyboardArrowRight,
                contentDescription = null,
                size = 24.sp,
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant 
                       else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            )
        }
    }
}

@Composable
internal fun GroupedSettingToggle(
    title: String,
    subtitle: String,
    iconUnicode: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    position: SettingPosition,
    enabled: Boolean = true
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
        if (enabled && newValue != checked) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        if (enabled) {
            onCheckedChange(newValue)
        }
    }
    
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Surface(
        onClick = { handleCheckedChange(!checked) },
        interactionSource = interactionSource,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .bounceClick()
            .fillMaxWidth()
    ) {
        val isPressed by interactionSource.collectIsPressedAsState()
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FontIcon(
                unicode = iconUnicode,
                contentDescription = null,
                size = 24.sp,
                tint = if (enabled) MaterialTheme.colorScheme.primary 
                       else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                filled = checked || isPressed
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface 
                           else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant 
                           else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            ExpressiveSwitch(
                checked = checked,
                onCheckedChange = handleCheckedChange,
                enabled = enabled
            )
        }
    }
}

@Composable
internal fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            FontIcon(
                unicode = if (checked) FontIcons.Check else FontIcons.Close,
                contentDescription = null,
                size = 16.sp
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionBottomSheet(
    title: String,
    iconUnicode: String,
    options: List<String>,
    currentSelection: String,
    onOptionSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsModalSheet(
        title = title,
        iconUnicode = iconUnicode,
        onDismiss = onDismiss
    ) {
        val haptic = LocalHapticFeedback.current
        if (options.size <= 4) {
            SplitPillOptionRow(
                items = options,
                selectedItem = currentSelection,
                onItemSelected = onOptionSelected,
                minHeight = 50.dp
            ) { option, isSelected ->
                Text(
                    text = option,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            SettingsGroup {
                options.forEachIndexed { index, option ->
                    val listPos = when {
                        index == 0 -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.TOP
                        index == options.lastIndex -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
                        else -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
                    }
                    val isSelected = currentSelection == option
                    val shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(listPos)

                    Surface(
                        onClick = {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onOptionSelected(option)
                        },
                        shape = shape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .bounceClick()
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onOptionSelected(option)
                                }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartSearchIndexingBottomSheet(
    processedCount: Int,
    totalCount: Int,
    isIndexing: Boolean,
    onIndexRemainingClick: () -> Unit,
    onRebuildIndexClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val safeTotal = totalCount.coerceAtLeast(0)
    val safeProcessed = processedCount.coerceIn(0, safeTotal.coerceAtLeast(1))
    val remaining = (safeTotal - safeProcessed).coerceAtLeast(0)
    val fraction = if (safeTotal > 0) safeProcessed.toFloat() / safeTotal.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "settings_indexing_progress"
    )
    val percent = ((animatedProgress * 100f).toInt()).coerceIn(0, 100)
    val isComplete = safeTotal > 0 && remaining == 0 && !isIndexing

    val statusText = when {
        isIndexing && safeProcessed == 0 -> "Preparing on-device indexer"
        isIndexing -> "Indexing in progress"
        isComplete -> "Up to date"
        safeTotal == 0 -> "No photos found"
        else -> "Paused • $remaining left"
    }

    SettingsModalSheet(
        title = stringResource(R.string.smart_search_indexing),
        iconUnicode = FontIcons.Search,
        onDismiss = onDismiss
    ) {
        Surface(
            shape = CircleShape,
            color = if (isComplete) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            }
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isComplete) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                com.prantiux.pixelgallery.ui.theme.ListItemPosition.SINGLE
            ),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (safeTotal > 0) {
                            "$safeProcessed of $safeTotal photos"
                        } else {
                            "No images indexed yet"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (safeTotal > 0) {
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (isIndexing && safeProcessed == 0) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }

                Text(
                    text = "Visual labels and smart albums are analyzed 100% offline on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onIndexRemainingClick,
            enabled = !isIndexing && safeTotal > 0,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isIndexing) {
                com.prantiux.pixelgallery.ui.components.ExpressiveLoadingIndicator(size = 18.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Indexing on-device…")
            } else if (remaining > 0) {
                Text("Index remaining ($remaining)")
            } else {
                Text("Scan for unlabeled photos")
            }
        }

        if (safeProcessed > 0 && !isIndexing) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRebuildIndexClick,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Rebuild full index")
            }
        }
    }
}
