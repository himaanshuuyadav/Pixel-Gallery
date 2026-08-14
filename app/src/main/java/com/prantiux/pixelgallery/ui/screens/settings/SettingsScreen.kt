package com.prantiux.pixelgallery.ui.screens.settings

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.components.ConsistentHeader
import com.prantiux.pixelgallery.ui.components.SubPageScaffold
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import coil.imageLoader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    viewModel: com.prantiux.pixelgallery.viewmodel.MediaViewModel,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    onNavigateToGridType: () -> Unit = {},
    onNavigateToGalleryView: () -> Unit = {},
    onNavigateToTheme: () -> Unit = {},
    onNavigateToPreviews: () -> Unit = {},
    onNavigateToViewing: () -> Unit = {},
    onNavigateToStorage: () -> Unit = {},
    onNavigateToHidden: () -> Unit = {},
    onNavigateToNavigation: () -> Unit = {},
    onNavigateToDebug: () -> Unit = {},
    onNavigateToSecureFolderSettings: () -> Unit = {},
    onBackClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appLockEnabled by settingsDataStore.appLockEnabledFlow.collectAsState(initial = false)

    // Subtitles are now descriptive lists like Expressive
    
    SubPageScaffold(
        title = "Settings",
        subtitle = "Customize your gallery experience",
        onNavigateBack = onBackClick
    ) {
        // Appearance & Behavior Section
        item {
            CategoryHeader("Appearance & Behavior", topPadding = 0.dp)
        }
        item {
            SettingsGroup {
                GroupedSettingItem(
                    title = "Layout",
                    subtitle = "Grid size, spacing, card style",
                    iconUnicode = FontIcons.GridView,
                    position = SettingPosition.TOP,
                    onClick = onNavigateToGridType
                )
                GroupedSettingItem(
                    title = "Photos view",
                    subtitle = "Included folders, hidden albums, sorting",
                    iconUnicode = FontIcons.Folder,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToGalleryView
                )
                GroupedSettingItem(
                    title = "Theme",
                    subtitle = "Dark mode, accent colors, pure black",
                    iconUnicode = FontIcons.Palette,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToTheme
                )
                GroupedSettingItem(
                    title = "Previews",
                    subtitle = "Autoplay videos, thumbnail quality, EXIF info",
                    iconUnicode = FontIcons.Image,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToPreviews
                )
                GroupedSettingItem(
                    title = "Viewing",
                    subtitle = "Gestures, playback, brightness, rotation",
                    iconUnicode = FontIcons.ZoomIn,
                    position = SettingPosition.MIDDLE,
                    onClick = onNavigateToViewing
                )
                GroupedSettingItem(
                    title = "Navigation & Launch",
                    subtitle = "App navigation style, default launch screen",
                    iconUnicode = FontIcons.Tab,
                    position = SettingPosition.BOTTOM,
                    onClick = onNavigateToNavigation
                )
            }
        }
        
        // Privacy & Security Section
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        item {
            CategoryHeader("Privacy & Security")
        }
        item {
            SettingsGroup {
                GroupedSettingToggle(
                    title = "App lock",
                    subtitle = "Require authentication to open gallery",
                    iconUnicode = FontIcons.Lock,
                    checked = appLockEnabled,
                    onCheckedChange = { 
                        coroutineScope.launch { settingsDataStore.saveAppLockEnabled(it) } 
                    },
                    position = SettingPosition.TOP
                )

                GroupedSettingItem(
                    title = "Clear cache",
                    subtitle = "Free up space by deleting image thumbnails",
                    iconUnicode = FontIcons.CleaningServices,
                    position = SettingPosition.MIDDLE,
                    onClick = {
                        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            context.imageLoader.diskCache?.clear()
                            context.imageLoader.memoryCache?.clear()
                        }
                    }
                )

                GroupedSettingItem(
                    title = "Secure Folder",
                    subtitle = "Change PIN or reset secure data",
                    iconUnicode = FontIcons.Lock,
                    position = SettingPosition.BOTTOM,
                    onClick = onNavigateToSecureFolderSettings
                )
            }
        }
        
        // About Section
        item {
            Spacer(modifier = Modifier.height(16.dp))
            AboutSettings(onNavigateToDebug = onNavigateToDebug)
            Spacer(modifier = Modifier.height(16.dp))
        }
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
            Switch(
                checked = checked,
                onCheckedChange = { handleCheckedChange(it) },
                enabled = enabled,
                thumbContent = if (checked) {
                    {
                        FontIcon(
                            unicode = FontIcons.Check,
                            contentDescription = null,
                            size = 16.sp
                        )
                    }
                } else {
                    {
                        FontIcon(
                            unicode = FontIcons.Close,
                            contentDescription = null,
                            size = 16.sp
                        )
                    }
                }
            )
        }
    }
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FontIcon(
                    unicode = iconUnicode,
                    contentDescription = null,
                    size = 40.sp,
                    tint = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Column {
                        options.forEachIndexed { index, option ->
                            val position = when (index) {
                                0 -> if (options.size == 1) SettingPosition.SINGLE else SettingPosition.TOP
                                options.size - 1 -> SettingPosition.BOTTOM
                                else -> SettingPosition.MIDDLE
                            }
                            
                            val isSelected = currentSelection == option
                            val haptic = LocalHapticFeedback.current
                            val shape = when (position) {
                                SettingPosition.TOP -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                                SettingPosition.BOTTOM -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                                SettingPosition.SINGLE -> RoundedCornerShape(16.dp)
                                else -> RoundedCornerShape(0.dp)
                            }
                            
                            Surface(
                                onClick = {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onOptionSelected(option)
                                },
                                shape = shape,
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 16.dp),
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
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            
                            if (index < options.size - 1) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 56.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
