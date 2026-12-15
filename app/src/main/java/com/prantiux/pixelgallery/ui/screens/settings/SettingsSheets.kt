package com.prantiux.pixelgallery.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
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
import com.prantiux.pixelgallery.ui.components.ExpressiveLoadingIndicator
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.screens.findActivity
import com.prantiux.pixelgallery.ui.theme.ExpressiveListShape
import com.prantiux.pixelgallery.ui.theme.ListItemPosition
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.viewmodel.GridType
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ThemeBottomSheet(
    settingsDataStore: SettingsDataStore,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val selectedTheme by settingsDataStore.appThemeFlow.collectAsState(initial = "System Default")
    val dynamicColorEnabled by settingsDataStore.dynamicColorFlow.collectAsState(initial = true)
    val selectedPaletteId by settingsDataStore.colorPaletteFlow.collectAsState(initial = "PIXEL_COBALT")
    val selectedPalette = remember(selectedPaletteId) {
        com.prantiux.pixelgallery.ui.theme.AppColorPalette.fromId(selectedPaletteId)
    }
    val amoledModeEnabled by settingsDataStore.amoledModeFlow.collectAsState(initial = false)
    val isSystemDark = isSystemInDarkTheme()
    val isSamsungDevice = remember {
        android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)
    }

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

        Column(modifier = Modifier.fillMaxWidth()) {
            GroupedSettingToggle(
                title = "Dynamic color",
                subtitle = if (isSamsungDevice && dynamicColorEnabled) {
                    "Requires Color palette on in Samsung Wallpaper & style"
                } else {
                    "Material You wallpaper accent colors"
                },
                iconUnicode = FontIcons.ColorLens,
                checked = dynamicColorEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { settingsDataStore.saveDynamicColor(enabled) }
                },
                position = SettingPosition.TOP
            )

            AnimatedVisibility(
                visible = !dynamicColorEnabled,
                enter = expandVertically(animationSpec = tween(260)) + fadeIn(animationSpec = tween(220)),
                exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(180))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = ExpressiveListShape(ListItemPosition.MIDDLE),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Color palette",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = selectedPalette.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.prantiux.pixelgallery.ui.theme.AppColorPalette.entries.forEach { palette ->
                                    val isSelected = palette == selectedPalette
                                    val swatchPrimary = if (isDarkActive) palette.darkPrimary else palette.lightPrimary
                                    val swatchContainer = if (isDarkActive) palette.darkContainer else palette.lightContainer
                                    val swatchShape = if (isSelected) {
                                        MaterialShapes.Cookie7Sided.toShape()
                                    } else {
                                        CircleShape
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                if (!isSelected) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    scope.launch {
                                                        settingsDataStore.saveColorPalette(palette.id)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Surface(
                                            shape = swatchShape,
                                            color = swatchContainer,
                                            border = if (isSelected) {
                                                BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)
                                            } else {
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchPrimary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        FontIcon(
                                                            unicode = FontIcons.Check,
                                                            contentDescription = palette.displayName,
                                                            size = 15.sp,
                                                            tint = if (isDarkActive && palette != com.prantiux.pixelgallery.ui.theme.AppColorPalette.PIXEL_COBALT) {
                                                                androidx.compose.ui.graphics.Color(0xFF141518)
                                                            } else if (isDarkActive) {
                                                                androidx.compose.ui.graphics.Color(0xFF062E6F)
                                                            } else {
                                                                androidx.compose.ui.graphics.Color.White
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = palette.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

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
            AnimatedContent(
                targetState = when {
                    showNoDeviceLockDialog -> "no_lock"
                    showResetConfirmDialog -> "reset_confirm"
                    else -> "menu"
                },
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "SecureFolderSheetState"
            ) { sheetStep ->
                when (sheetStep) {
                    "reset_confirm" -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Reset Secure Folder?",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = "This will permanently delete all encrypted photos and videos inside Secure Folder and erase your lock settings. This cannot be undone.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = { showResetConfirmDialog = false },
                                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bounceClick()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Cancel",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        showResetConfirmDialog = false
                                        authenticateAndReset()
                                    },
                                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bounceClick()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Reset & Erase",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onError
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "no_lock" -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No Device Lock Set",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "No fingerprint or screen lock is enrolled. Enroll a device lock in Android Settings or confirm erasing all Secure Folder data now.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        showNoDeviceLockDialog = false
                                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                                    },
                                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bounceClick()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Device Settings",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        showNoDeviceLockDialog = false
                                        performReset()
                                    },
                                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .bounceClick()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Erase Data",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onError
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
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
            }
        }
    }
}

private enum class ClearCachePhase {
    CONFIRM,
    CLEANING,
    CLEANED
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalCoilApi::class)
@Composable
internal fun ClearCacheBottomSheet(
    initialSizeBytes: Long,
    onCacheCleared: (updatedSizeBytes: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(ClearCachePhase.CONFIRM) }
    var freedBytes by remember { mutableStateOf(initialSizeBytes) }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            phase != ClearCachePhase.CLEANING || targetValue != SheetValue.Hidden
        }
    )

    val formattedInitialSize = remember(initialSizeBytes) {
        android.text.format.Formatter.formatShortFileSize(context, initialSizeBytes.coerceAtLeast(0L))
    }
    val formattedFreedSize = remember(freedBytes) {
        android.text.format.Formatter.formatShortFileSize(context, freedBytes.coerceAtLeast(0L))
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (phase != ClearCachePhase.CLEANING) {
                onDismiss()
            }
        },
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
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240)))
                    .togetherWith(fadeOut(tween(180)))
            },
            label = "ClearCachePhase"
        ) { currentPhase ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (currentPhase) {
                    ClearCachePhase.CONFIRM -> {
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FontIcon(
                                    unicode = FontIcons.CleaningServices,
                                    contentDescription = null,
                                    size = 28.sp,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Clear app cache?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = if (initialSizeBytes > 0L) {
                                "$formattedInitialSize of cached thumbnails, share exports, and temporary files can be freed."
                            } else {
                                "Temporary thumbnails, prepared share copies, and cached files will be cleared."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Cache footprint",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = if (initialSizeBytes > 0L) formattedInitialSize else "0 B",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(
                                    topStart = 28.dp,
                                    bottomStart = 28.dp,
                                    topEnd = 10.dp,
                                    bottomEnd = 10.dp
                                ),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .bounceClick()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    phase = ClearCachePhase.CLEANING
                                    scope.launch {
                                        val remainingSize = withContext(Dispatchers.IO) {
                                            val startTime = System.currentTimeMillis()
                                            context.imageLoader.diskCache?.clear()
                                            File(context.cacheDir, "share_prepared").deleteRecursively()
                                            File(context.cacheDir, "secure_share").deleteRecursively()
                                            File(context.cacheDir, "secure_playback").deleteRecursively()
                                            File(context.cacheDir, "motion_preview").deleteRecursively()
                                            File(context.cacheDir, "app_updates").deleteRecursively()
                                            val updated = (context.imageLoader.diskCache?.size ?: 0L) +
                                                File(context.cacheDir, "share_prepared").walkTopDown().filter { it.isFile }.sumOf { it.length() } +
                                                File(context.cacheDir, "secure_playback").walkTopDown().filter { it.isFile }.sumOf { it.length() } +
                                                File(context.cacheDir, "motion_preview").walkTopDown().filter { it.isFile }.sumOf { it.length() } +
                                                File(context.cacheDir, "app_updates").walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                            val elapsed = System.currentTimeMillis() - startTime
                                            if (elapsed < 850L) {
                                                delay(850L - elapsed)
                                            }
                                            updated
                                        }
                                        context.imageLoader.memoryCache?.clear()
                                        freedBytes = (initialSizeBytes - remainingSize).coerceAtLeast(0L)
                                        onCacheCleared(remainingSize)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        phase = ClearCachePhase.CLEANED
                                    }
                                },
                                shape = RoundedCornerShape(
                                    topStart = 10.dp,
                                    bottomStart = 10.dp,
                                    topEnd = 28.dp,
                                    bottomEnd = 28.dp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .bounceClick()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Clear cache",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }

                    ClearCachePhase.CLEANING -> {
                        Surface(
                            modifier = Modifier.size(80.dp),
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ExpressiveLoadingIndicator(size = 48.dp)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Cleaning cache...",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Removing cached thumbnails & temporary files",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    ClearCachePhase.CLEANED -> {
                        Surface(
                            modifier = Modifier.size(72.dp),
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                FontIcon(
                                    unicode = FontIcons.Check,
                                    contentDescription = null,
                                    size = 32.sp,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Cache cleaned",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = if (freedBytes > 0L) {
                                "Freed $formattedFreedSize of temporary storage."
                            } else {
                                "All temporary cache directories are already clean."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        Button(
                            onClick = onDismiss,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .bounceClick()
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
