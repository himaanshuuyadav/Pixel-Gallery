package com.prantiux.pixelgallery.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.prantiux.pixelgallery.data.NavBarStyle
import com.prantiux.pixelgallery.data.SecureMediaRepository
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.screens.findActivity
import com.prantiux.pixelgallery.ui.theme.ExpressiveListShape
import com.prantiux.pixelgallery.ui.theme.ListItemPosition
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.viewmodel.GridType
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsModalSheet(
    title: String,
    subtitle: String? = null,
    iconUnicode: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FontIcon(
                        unicode = iconUnicode,
                        contentDescription = null,
                        size = 26.sp,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            content()

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun SheetSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, bottom = 10.dp)
    )
}

/**
 * Single-row Material 3 Expressive connected/split pill selector:
 * - Active segment morphs to a full pill shape ([RoundedCornerShape(28.dp)]).
 * - Unselected segments keep pill-rounded outer group edges and tight 6.dp inner seams.
 */
@Composable
internal fun <T> SplitPillOptionRow(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 48.dp,
    itemContent: @Composable RowScope.(item: T, isSelected: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = selectedItem == item
            val isFirst = index == 0
            val isLast = index == items.lastIndex

            val topStart by animateDpAsState(
                targetValue = if (isSelected || isFirst) 28.dp else 6.dp,
                animationSpec = tween(220),
                label = "SplitTopStart$index"
            )
            val bottomStart by animateDpAsState(
                targetValue = if (isSelected || isFirst) 28.dp else 6.dp,
                animationSpec = tween(220),
                label = "SplitBottomStart$index"
            )
            val topEnd by animateDpAsState(
                targetValue = if (isSelected || isLast) 28.dp else 6.dp,
                animationSpec = tween(220),
                label = "SplitTopEnd$index"
            )
            val bottomEnd by animateDpAsState(
                targetValue = if (isSelected || isLast) 28.dp else 6.dp,
                animationSpec = tween(220),
                label = "SplitBottomEnd$index"
            )
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = tween(200),
                label = "SplitColor$index"
            )

            Surface(
                onClick = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onItemSelected(item)
                },
                shape = RoundedCornerShape(
                    topStart = topStart,
                    topEnd = topEnd,
                    bottomStart = bottomStart,
                    bottomEnd = bottomEnd
                ),
                color = containerColor,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = minHeight)
                    .bounceClick()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = minHeight)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemContent(item, isSelected)
                }
            }
        }
    }
}

@Composable
internal fun LayoutBottomSheet(
    viewModel: MediaViewModel,
    settingsDataStore: SettingsDataStore,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentGridType by viewModel.gridType.collectAsState()
    val stickyDateHeaders by settingsDataStore.stickyDateHeadersFlow.collectAsState(initial = true)
    val hideEmptyAlbums by settingsDataStore.hideEmptyAlbumsFlow.collectAsState(initial = false)

    val gridPresets = remember {
        listOf(
            Triple(GridType.DAY_3, "Day", "3 col"),
            Triple(GridType.DAY_4, "Day", "4 col"),
            Triple(GridType.MONTH_6, "Month", "6 col"),
            Triple(GridType.MONTH_9, "Month", "9 col")
        )
    }

    SettingsModalSheet(
        title = "Layout",
        subtitle = "Grid grouping, columns, and album visibility",
        iconUnicode = FontIcons.GridView,
        onDismiss = onDismiss
    ) {
        SheetSectionLabel("Grid preset")

        val selectedPreset = gridPresets.firstOrNull { it.first == currentGridType } ?: gridPresets[1]
        SplitPillOptionRow(
            items = gridPresets,
            selectedItem = selectedPreset,
            onItemSelected = { (preset, _, _) ->
                viewModel.setGridType(preset)
            },
            minHeight = 52.dp
        ) { (_, groupLabel, colLabel), isSelected ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = groupLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = colLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        SheetSectionLabel("Behavior")

        SettingsGroup {
            GroupedSettingToggle(
                title = "Sticky date headers",
                subtitle = "Keep date headers visible when scrolling Photos",
                iconUnicode = FontIcons.PushPin,
                checked = stickyDateHeaders,
                onCheckedChange = { enabled ->
                    scope.launch { settingsDataStore.saveStickyDateHeaders(enabled) }
                },
                position = SettingPosition.TOP
            )
            GroupedSettingToggle(
                title = "Hide empty albums",
                subtitle = "Don't show albums with no items",
                iconUnicode = FontIcons.VisibilityOff,
                checked = hideEmptyAlbums,
                onCheckedChange = { enabled ->
                    scope.launch { settingsDataStore.saveHideEmptyAlbums(enabled) }
                },
                position = SettingPosition.BOTTOM
            )
        }
    }
}

@Composable
internal fun ThemeBottomSheet(
    settingsDataStore: SettingsDataStore,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val selectedTheme by settingsDataStore.appThemeFlow.collectAsState(initial = "System Default")
    val dynamicColorEnabled by settingsDataStore.dynamicColorFlow.collectAsState(initial = true)
    val amoledModeEnabled by settingsDataStore.amoledModeFlow.collectAsState(initial = false)
    val isSystemDark = isSystemInDarkTheme()

    val isDarkActive = selectedTheme == "Dark" || (selectedTheme == "System Default" && isSystemDark)

    val themeOptions = remember {
        listOf(
            Triple("System Default", "System", FontIcons.SettingsBrightness),
            Triple("Light", "Light", FontIcons.LightMode),
            Triple("Dark", "Dark", FontIcons.DarkMode)
        )
    }

    SettingsModalSheet(
        title = "Theme",
        subtitle = "Color palette, Material You, and pure black mode",
        iconUnicode = FontIcons.Palette,
        onDismiss = onDismiss
    ) {
        SheetSectionLabel("App theme")

        val currentThemeItem = themeOptions.firstOrNull { it.first == selectedTheme } ?: themeOptions.first()
        SplitPillOptionRow(
            items = themeOptions,
            selectedItem = currentThemeItem,
            onItemSelected = { (value, _, _) ->
                scope.launch { settingsDataStore.saveAppTheme(value) }
            },
            minHeight = 60.dp
        ) { (_, shortLabel, icon), isSelected ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FontIcon(
                    unicode = icon,
                    contentDescription = null,
                    size = 20.sp,
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    filled = isSelected
                )
                Text(
                    text = shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        SheetSectionLabel("Color options")

        SettingsGroup {
            GroupedSettingToggle(
                title = "Dynamic color",
                subtitle = "Material You wallpaper accent colors",
                iconUnicode = FontIcons.ColorLens,
                checked = dynamicColorEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { settingsDataStore.saveDynamicColor(enabled) }
                },
                position = SettingPosition.TOP
            )
            GroupedSettingToggle(
                title = "AMOLED mode",
                subtitle = if (isDarkActive) {
                    "Pure black background in dark theme"
                } else {
                    "Available when dark theme is active"
                },
                iconUnicode = FontIcons.Brightness2,
                checked = amoledModeEnabled,
                enabled = isDarkActive,
                onCheckedChange = { enabled ->
                    scope.launch { settingsDataStore.saveAmoledMode(enabled) }
                },
                position = SettingPosition.BOTTOM
            )
        }
    }
}

@Composable
internal fun NavigationLaunchBottomSheet(
    settingsDataStore: SettingsDataStore,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(initial = NavBarStyle.EXPRESSIVE_FLOATING)
    val defaultTab by settingsDataStore.defaultTabFlow.collectAsState(initial = "Photos")

    val navStyleOptions = remember {
        listOf(
            NavBarStyle.EXPRESSIVE_FLOATING to "Expressive",
            NavBarStyle.PIXEL_FLOATING to "Pixel",
            NavBarStyle.STANDARD_BOTTOM_BAR to "Standard"
        )
    }
    val selectedNavOption = navStyleOptions.firstOrNull { it.first == navBarStyle } ?: navStyleOptions.first()

    val launchTabOptions = remember {
        listOf("Photos", "Albums", "Search", "Last used")
    }

    SettingsModalSheet(
        title = "Navigation & Launch",
        subtitle = "Customize bottom bar style and initial screen",
        iconUnicode = FontIcons.Tab,
        onDismiss = onDismiss
    ) {
        SheetSectionLabel("Navigation bar style")
        SplitPillOptionRow(
            items = navStyleOptions,
            selectedItem = selectedNavOption,
            onItemSelected = { (style, _) ->
                scope.launch { settingsDataStore.saveNavBarStyle(style) }
            },
            minHeight = 48.dp
        ) { (_, label), isSelected ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        SheetSectionLabel("Default launch screen")
        SplitPillOptionRow(
            items = launchTabOptions,
            selectedItem = defaultTab,
            onItemSelected = { selectedTab ->
                scope.launch { settingsDataStore.saveDefaultTab(selectedTab) }
            },
            minHeight = 46.dp
        ) { tabLabel, isSelected ->
            Text(
                text = tabLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun SecureFolderBottomSheet(
    settingsDataStore: SettingsDataStore,
    onNavigateToChangePin: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isSetupCompleted by settingsDataStore.secureFolderSetupCompletedFlow.collectAsState(initial = false)
    val useCustomPin by settingsDataStore.secureFolderUseCustomPinFlow.collectAsState(initial = false)
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showNoDeviceLockDialog by remember { mutableStateOf(false) }

    val performReset: () -> Unit = {
        coroutineScope.launch {
            SecureMediaRepository.clearSessionPin()
            val secureRepo = SecureMediaRepository(context)
            secureRepo.clearAllSecureData()
            settingsDataStore.clearSecureFolderSetup()
            onDismiss()
        }
    }

    val authenticateAndReset: () -> Unit = {
        val activity = context.findActivity() as? FragmentActivity
        if (activity != null && com.prantiux.pixelgallery.data.DeviceAuthHelper.canAuthenticate(context)) {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    performReset()
                }
            })
            val promptInfo = com.prantiux.pixelgallery.data.DeviceAuthHelper.buildPromptInfo(
                title = "Reset Secure Folder",
                subtitle = "Authenticate to reset setup and delete all secure data"
            )
            prompt.authenticate(promptInfo)
        } else {
            showNoDeviceLockDialog = true
        }
    }

    SettingsModalSheet(
        title = "Secure Folder",
        subtitle = if (!isSetupCompleted) {
            "Not set up yet"
        } else if (useCustomPin) {
            "Protected with a custom PIN"
        } else {
            "Protected with device lock & biometrics"
        },
        iconUnicode = FontIcons.Lock,
        onDismiss = onDismiss
    ) {
        if (!isSetupCompleted) {
            Surface(
                shape = ExpressiveListShape(ListItemPosition.SINGLE),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Open the Albums tab and tap Secure Folder to set up your encrypted vault.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Got it")
            }
        } else {
            SettingsGroup {
                if (useCustomPin) {
                    GroupedSettingItem(
                        title = "Change PIN",
                        subtitle = "Update your custom Secure Folder PIN",
                        iconUnicode = FontIcons.Lock,
                        position = SettingPosition.TOP,
                        onClick = {
                            onDismiss()
                            onNavigateToChangePin()
                        }
                    )
                }

                val resetPosition = if (useCustomPin) ListItemPosition.BOTTOM else ListItemPosition.SINGLE
                val resetInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { showResetConfirmDialog = true },
                    interactionSource = resetInteraction,
                    shape = ExpressiveListShape(resetPosition),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .bounceClick()
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FontIcon(
                            unicode = FontIcons.Delete,
                            contentDescription = null,
                            size = 24.sp,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reset Secure Folder",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = if (useCustomPin) {
                                    "Forgot PIN or erase all secure data via biometrics"
                                } else {
                                    "Delete all encrypted media and reset setup"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset Secure Folder?") },
            text = {
                Text("This will permanently delete all encrypted photos and videos inside Secure Folder and erase your lock settings. This action cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirmDialog = false
                        authenticateAndReset()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNoDeviceLockDialog) {
        AlertDialog(
            onDismissRequest = { showNoDeviceLockDialog = false },
            title = { Text("No Device Lock Set") },
            text = {
                Text("No fingerprint or device screen lock is enrolled. Enroll a device lock in Settings or confirm erasing all Secure Folder data now.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNoDeviceLockDialog = false
                        performReset()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reset & Erase Data")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNoDeviceLockDialog = false
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                    }
                ) {
                    Text("Device Settings")
                }
            }
        )
    }
}
