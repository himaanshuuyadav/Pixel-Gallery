package com.prantiux.pixelgallery.ui.screens.settings

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.prantiux.pixelgallery.ui.components.SubPageScaffold
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewsSettingScreen(
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    onBackClick: () -> Unit = {}
) {
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val showBadge by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val autoPlayVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    var showQualityDialog by remember { mutableStateOf(false) }
    var showCornerTypeDialog by remember { mutableStateOf(false) }
    var badgeTypeExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(showBadge) {
        if (!showBadge) {
            badgeTypeExpanded = false
        }
    }
    
    // Animate badge type expansion
    val badgeTypeRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (badgeTypeExpanded) 180f else 0f,
        animationSpec = androidx.compose.animation.core.tween(300),
        label = "badgeTypeRotation"
    )
    
    SubPageScaffold(
        title = "Previews",
        subtitle = "Customize thumbnail appearance",
        onNavigateBack = onBackClick
    ) {
        // Thumbnail tweaks category header
        item {
            CategoryHeader("Thumbnail tweaks", topPadding = 0.dp)
        }
        
        // Quality setting
        item {
            GroupedSettingItem(
                title = "Quality",
                subtitle = thumbnailQuality,
                iconUnicode = FontIcons.Image,
                position = SettingPosition.TOP,
                onClick = { showQualityDialog = true }
            )
        }
        
        // Corner type setting
        item {
            GroupedSettingItem(
                title = "Corner type",
                subtitle = cornerType,
                iconUnicode = FontIcons.GridView,
                position = SettingPosition.BOTTOM,
                onClick = { showCornerTypeDialog = true }
            )
        }
        
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        
        // Video thumbnails category header
        item {
            CategoryHeader("Video thumbnails")
        }
        
        // Badge toggle
        item {
            GroupedSettingToggle(
                title = "Badge",
                subtitle = "Show badge on video thumbnails",
                iconUnicode = FontIcons.VideoLibrary,
                checked = showBadge,
                onCheckedChange = { 
                    scope.launch {
                        settingsDataStore.saveShowBadge(it)
                    }
                },
                position = SettingPosition.TOP
            )
        }
        
        // Badge type setting with dropdown
        item {
            Surface(
                onClick = { if (showBadge) badgeTypeExpanded = !badgeTypeExpanded },
                enabled = showBadge,
                shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                    com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
                ),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FontIcon(
                        unicode = FontIcons.Edit,
                        contentDescription = null,
                        size = 24.sp,
                        tint = if (showBadge) MaterialTheme.colorScheme.primary 
                               else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Badge type",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showBadge) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                        Text(
                            text = badgeType,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (showBadge) MaterialTheme.colorScheme.onSurfaceVariant
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }
                    FontIcon(
                        unicode = FontIcons.KeyboardArrowDown,
                        contentDescription = null,
                        size = 24.sp,
                        tint = if (showBadge) MaterialTheme.colorScheme.onSurfaceVariant
                               else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.graphicsLayer { rotationZ = badgeTypeRotation }
                    )
                }
            }
        }
        
        // Expandable badge type options with animation
        item {
            AnimatedVisibility(
                visible = badgeTypeExpanded && showBadge,
                enter = expandVertically(animationSpec = tween(300)) + fadeIn(),
                exit = shrinkVertically(animationSpec = tween(300)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BadgeTypeExpandableOption(
                        label = "Duration with icon",
                        badgePreviewType = "Duration with icon",
                        isSelected = badgeType == "Duration with icon",
                        onClick = {
                            scope.launch {
                                settingsDataStore.saveBadgeType("Duration with icon")
                            }
                        },
                        position = SettingPosition.MIDDLE
                    )
                    BadgeTypeExpandableOption(
                        label = "Duration only",
                        badgePreviewType = "Duration only",
                        isSelected = badgeType == "Duration only",
                        onClick = {
                            scope.launch {
                                settingsDataStore.saveBadgeType("Duration only")
                            }
                        },
                        position = SettingPosition.MIDDLE
                    )
                    BadgeTypeExpandableOption(
                        label = "Icon only",
                        badgePreviewType = "Icon only",
                        isSelected = badgeType == "Icon only",
                        onClick = {
                            scope.launch {
                                settingsDataStore.saveBadgeType("Icon only")
                            }
                        },
                        position = SettingPosition.MIDDLE
                    )
                }
            }
        }
        
        // Auto play videos toggle
        item {
            GroupedSettingToggle(
                title = "Auto play videos in grid",
                subtitle = "Play short previews automatically",
                iconUnicode = FontIcons.PlayArrow,
                checked = autoPlayVideos,
                onCheckedChange = { 
                    scope.launch {
                        settingsDataStore.saveAutoPlayGridVideos(it)
                    }
                },
                position = SettingPosition.BOTTOM
            )
        }
    }
    
    // Quality selection dialog
    if (showQualityDialog) {
        SelectionBottomSheet(
            title = "Thumbnail quality",
            iconUnicode = FontIcons.Image,
            options = listOf("Automatic", "Standard", "High"),
            currentSelection = thumbnailQuality,
            onOptionSelected = {
                scope.launch {
                    settingsDataStore.saveThumbnailQuality(it)
                }
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }
    
    // Corner type selection dialog
    if (showCornerTypeDialog) {
        SelectionBottomSheet(
            title = "Corner type",
            iconUnicode = FontIcons.GridView,
            options = listOf("Rounded", "Sharp"),
            currentSelection = cornerType,
            onOptionSelected = {
                scope.launch {
                    settingsDataStore.saveCornerType(it)
                }
                showCornerTypeDialog = false
            },
            onDismiss = { showCornerTypeDialog = false }
        )
    }
}

@Composable
private fun BadgeTypeExpandableOption(
    label: String,
    badgePreviewType: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    position: SettingPosition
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

    val handleSelect = {
        if (!isSelected) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onClick()
    }
    
    Surface(
        onClick = handleSelect,
        shape = shape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Badge preview using actual pill shape
            Box(
                modifier = Modifier
                    .size(width = 80.dp, height = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                BadgePreviewExpanded(badgeType = badgePreviewType)
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            
            // Custom radio button matching grid type style
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary 
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    )
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary 
                        else MaterialTheme.colorScheme.surface,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgePreviewExpanded(badgeType: String) {
    // Use exact same pill shape as actual video thumbnails
    Row(
        modifier = Modifier
            .background(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(50) // Pill shape - same as VideoDurationPill
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (badgeType) {
            "Duration with icon" -> Arrangement.spacedBy(3.dp)
            "Icon only" -> Arrangement.Center
            "Duration only" -> Arrangement.Center
            else -> Arrangement.spacedBy(3.dp)
        }
    ) {
        when (badgeType) {
            "Duration with icon" -> {
                FontIcon(
                    unicode = FontIcons.PlayArrow,
                    contentDescription = null,
                    size = 14.sp,
                    tint = Color.White
                )
                Text(
                    text = "4:30",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
            "Icon only" -> {
                FontIcon(
                    unicode = FontIcons.PlayArrow,
                    contentDescription = null,
                    size = 14.sp,
                    tint = Color.White
                )
            }
            "Duration only" -> {
                Text(
                    text = "4:30",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}
