package com.prantiux.pixelgallery.ui.screens.settings

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.components.SubPageScaffold
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewingSettingScreen(
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    onBackClick: () -> Unit = {}
) {
    // Gesture States
    val swipeDownToClose by settingsDataStore.swipeDownToCloseFlow.collectAsState(initial = true)
    val swipeUpToDetails by settingsDataStore.swipeUpToDetailsFlow.collectAsState(initial = true)
    val doubleTapToZoom by settingsDataStore.doubleTapToZoomFlow.collectAsState(initial = true)
    val doubleTapZoomLevel by settingsDataStore.doubleTapZoomLevelFlow.collectAsState(initial = "2x")
    var zoomLevelExpanded by remember { mutableStateOf(false) }
    val gestureChangeEnabled by settingsDataStore.pinchGestureEnabledFlow.collectAsState(initial = true)
    
    // Playback States
    val autoPlayVideos by settingsDataStore.autoPlayVideosFlow.collectAsState(initial = true)
    val resumePlayback by settingsDataStore.resumePlaybackFlow.collectAsState(initial = true)
    val loopVideos by settingsDataStore.loopVideosFlow.collectAsState(initial = false)
    val keepScreenOn by settingsDataStore.keepScreenOnFlow.collectAsState(initial = true)
    val muteByDefault by settingsDataStore.muteByDefaultFlow.collectAsState(initial = true)
    
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(doubleTapToZoom) {
        if (!doubleTapToZoom) {
            zoomLevelExpanded = false
        }
    }
    
    // Animate zoom level expansion
    val zoomLevelRotation by animateFloatAsState(
        targetValue = if (zoomLevelExpanded) 180f else 0f,
        animationSpec = tween(300),
        label = "zoomLevelRotation"
    )
    
    SubPageScaffold(
        title = "Viewing experience",
        subtitle = "Gestures, video playback, audio",
        onNavigateBack = onBackClick
    ) {
        // ----- GESTURES CATEGORY -----
        item {
            CategoryHeader("Gestures", topPadding = 0.dp)
        }
        
        item {
            GroupedSettingToggle(
                title = "Swipe down to close",
                subtitle = "Close media viewer with downward swipe",
                iconUnicode = FontIcons.SwipeDown,
                checked = swipeDownToClose,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveSwipeDownToClose(it) }
                },
                position = SettingPosition.TOP
            )
        }
        
        item {
            GroupedSettingToggle(
                title = "Swipe up to details",
                subtitle = "Show image details with upward swipe",
                iconUnicode = FontIcons.Info,
                checked = swipeUpToDetails,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveSwipeUpToDetails(it) }
                },
                position = SettingPosition.MIDDLE
            )
        }

        item {
            GroupedSettingToggle(
                title = "Gestures over grid",
                subtitle = "Pinch to zoom and switch layout",
                iconUnicode = FontIcons.GridView,
                checked = gestureChangeEnabled,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.savePinchGestureEnabled(it) }
                },
                position = SettingPosition.MIDDLE
            )
        }
        
        item {
            GroupedSettingToggle(
                title = "Double-tap to zoom",
                subtitle = "Enable double-tap gesture for zooming",
                iconUnicode = FontIcons.ZoomIn,
                checked = doubleTapToZoom,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveDoubleTapToZoom(it) }
                },
                position = SettingPosition.MIDDLE
            )
        }
        
        // Double-tap zoom level with dropdown
        item {
            Surface(
                onClick = { if (doubleTapToZoom) zoomLevelExpanded = !zoomLevelExpanded },
                enabled = doubleTapToZoom,
                shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                    if (zoomLevelExpanded && doubleTapToZoom) {
                        com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
                    } else {
                        com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
                    }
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
                        unicode = FontIcons.Image,
                        contentDescription = null,
                        size = 24.sp,
                        tint = if (doubleTapToZoom) MaterialTheme.colorScheme.primary 
                               else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Double-tap zoom level",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (doubleTapToZoom) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                        Text(
                            text = doubleTapZoomLevel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (doubleTapToZoom) MaterialTheme.colorScheme.onSurfaceVariant
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }
                    FontIcon(
                        unicode = FontIcons.KeyboardArrowDown,
                        contentDescription = null,
                        size = 24.sp,
                        tint = if (doubleTapToZoom) MaterialTheme.colorScheme.onSurfaceVariant
                               else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.graphicsLayer { rotationZ = zoomLevelRotation }
                    )
                }
            }
        }
        
        // Expandable zoom level options with slider
        item {
            AnimatedVisibility(
                visible = zoomLevelExpanded && doubleTapToZoom,
                enter = expandVertically(animationSpec = tween(300)) + fadeIn(),
                exit = shrinkVertically(animationSpec = tween(300)) + fadeOut()
            ) {
                Surface(
                    shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                        com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
                    ),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        var sliderPosition by remember(doubleTapZoomLevel) { 
                            mutableFloatStateOf(when (doubleTapZoomLevel) {
                                "2x" -> 0f
                                "3x" -> 1f
                                "4x" -> 2f
                                "Fit" -> 3f
                                else -> 0f
                            })
                        }
                        var lastHapticStep by remember(doubleTapZoomLevel) { mutableIntStateOf(-1) }
                        val previewLevel = when {
                            sliderPosition < 0.5f -> "2x"
                            sliderPosition < 1.5f -> "3x"
                            sliderPosition < 2.5f -> "4x"
                            else -> "Fit"
                        }

                        // Slider for zoom level
                        Text(
                            text = "Zoom level: $previewLevel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Slider(
                            value = sliderPosition,
                            onValueChange = { 
                                val step = when {
                                    it < 0.5f -> 0
                                    it < 1.5f -> 1
                                    it < 2.5f -> 2
                                    else -> 3
                                }
                                if (step != lastHapticStep) {
                                    lastHapticStep = step
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                sliderPosition = it
                            },
                            onValueChangeFinished = {
                                scope.launch { settingsDataStore.saveDoubleTapZoomLevel(previewLevel) }
                            },
                            valueRange = 0f..3f,
                            steps = 2,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        // Labels under slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "2x", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "3x", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "4x", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "Fit", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        
        // ----- PLAYBACK CATEGORY -----
        item {
            CategoryHeader("Video playback")
        }
        
        item {
            GroupedSettingToggle(
                title = "Auto-play in viewer",
                subtitle = "Start playing videos automatically",
                iconUnicode = FontIcons.PlayArrow,
                checked = autoPlayVideos,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveAutoPlayVideos(it) }
                },
                position = SettingPosition.TOP
            )
        }
        
        item {
            GroupedSettingToggle(
                title = "Resume playback",
                subtitle = "Continue from last position",
                iconUnicode = FontIcons.History,
                checked = resumePlayback,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveResumePlayback(it) }
                },
                position = SettingPosition.MIDDLE
            )
        }
        
        item {
            GroupedSettingToggle(
                title = "Loop videos",
                subtitle = "Replay videos automatically",
                iconUnicode = FontIcons.Refresh,
                checked = loopVideos,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveLoopVideos(it) }
                },
                position = SettingPosition.MIDDLE
            )
        }
        
        item {
            GroupedSettingToggle(
                title = "Keep screen on",
                subtitle = "Prevent screen timeout during playback",
                iconUnicode = FontIcons.LightMode,
                checked = keepScreenOn,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveKeepScreenOn(it) }
                },
                position = SettingPosition.BOTTOM
            )
        }
        
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        
        // ----- AUDIO CATEGORY -----
        item {
            CategoryHeader("Audio")
        }
        
        item {
            GroupedSettingToggle(
                title = "Mute by default",
                subtitle = "Start videos with audio muted",
                iconUnicode = FontIcons.VolumeOff,
                checked = muteByDefault,
                onCheckedChange = { 
                    scope.launch { settingsDataStore.saveMuteByDefault(it) }
                },
                position = SettingPosition.SINGLE
            )
        }
    }
}
