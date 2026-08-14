@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class)

package com.prantiux.pixelgallery.navigation

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.NavigationItemIconPosition
import com.prantiux.pixelgallery.ui.shapes.SmoothCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.prantiux.pixelgallery.ui.screens.*
import com.prantiux.pixelgallery.ui.overlay.MediaOverlay
import android.Manifest
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.prantiux.pixelgallery.ui.animation.AnimatedRootContent
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.dialogs.CopyToAlbumDialog
import com.prantiux.pixelgallery.ui.dialogs.MoveToAlbumDialog
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.math.roundToInt

data class NavItem(
    val route: String,
    val title: String,
    val iconUnicode: String
)

sealed class Screen(val route: String, val title: String, val iconUnicode: String? = null) {
    object Photos : Screen("photos", "Photos", FontIcons.Home)
    object Albums : Screen("albums", "Albums", FontIcons.Person)
    object Search : Screen("search", "Search", FontIcons.Search)
    object Settings : Screen("settings", "Settings", FontIcons.Settings)
    object AlbumDetail : Screen("album/{albumId}", "Album") {
        fun createRoute(albumId: String) = "album/$albumId"
    }
    
    object SmartAlbumView : Screen("smartalbum/{albumId}", "Smart Album") {
        fun createRoute(albumId: String) = "smartalbum/$albumId"
    }
    object AllAlbums : Screen("all_albums", "All Albums")
    object RecycleBin : Screen("recycle_bin", "Recycle Bin")
    object Favorites : Screen("favorites", "Favourites")
    object SecureFolderSetup : Screen("secure_folder_setup", "Secure Folder Setup")
    object SecureFolder : Screen("secure_folder", "Secure Folder")
    object GridTypeSetting : Screen("grid_type_setting", "Layout")
    object GalleryViewSetting : Screen("gallery_view_setting", "Photos view")
    object ThemeSetting : Screen("theme_setting", "Theme")
    object PreviewsSetting : Screen("previews_setting", "Previews")
    object ViewingSetting : Screen("viewing_setting", "Viewing")
    object DebugSetting : Screen("debug_setting", "Debug")
    object SecureFolderSettings : Screen("secure_folder_settings", "Secure Folder Settings")
    object ChangePin : Screen("secure_folder_change_pin", "Change PIN")
}

private const val OVERLAY_DEBUG_TAG = "OverlayDebug"

private object HierarchicalNavMotion {
    private val hierarchicalRoutes = setOf(
        Screen.Settings.route,
        Screen.AllAlbums.route,
        Screen.RecycleBin.route,
        Screen.Favorites.route,
        Screen.SecureFolderSetup.route,
        Screen.SecureFolder.route,
        Screen.GridTypeSetting.route,
        Screen.GalleryViewSetting.route,
        Screen.ThemeSetting.route,
        Screen.PreviewsSetting.route,
        Screen.ViewingSetting.route,
        Screen.DebugSetting.route,
        Screen.AlbumDetail.route,
        Screen.SmartAlbumView.route,
        "settings/navigation",
        Screen.SecureFolderSettings.route,
        Screen.ChangePin.route
    )

    private fun isHierarchicalRoute(route: String?): Boolean {
        if (route == null) return false
        return route in hierarchicalRoutes ||
            route.startsWith("album/") ||
            route.startsWith("smartalbum/")
    }

    private val navItems = listOf(
        Screen.Photos.route,
        Screen.Search.route,
        Screen.Albums.route
    )

    val enterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isInitialDeep = isHierarchicalRoute(initialRoute)
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        
        val animationSpec = spring<IntOffset>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        )

        val slide = if (isTargetDeep) {
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = animationSpec
            )
        } else {
            val initialIndex = navItems.indexOfFirst { it == initialRoute }
            val targetIndex = navItems.indexOfFirst { it == targetRoute }

            if (targetIndex > initialIndex) {
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = animationSpec
                )
            } else {
                slideInHorizontally(
                    initialOffsetX = { -it },
                    animationSpec = animationSpec
                )
            }
        }
        
        if (isInitialDeep && isTargetDeep) slide else slide + fadeIn()
    }

    val exitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        val isInitialDeep = isHierarchicalRoute(initialRoute)

        val animationSpec = spring<IntOffset>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        )

        val slide = if (isTargetDeep || (isInitialDeep && !isTargetDeep)) {
            slideOutHorizontally(
                targetOffsetX = { -it / 3 },
                animationSpec = animationSpec
            )
        } else {
            val initialIndex = navItems.indexOfFirst { it == initialRoute }
            val targetIndex = navItems.indexOfFirst { it == targetRoute }

            if (targetIndex > initialIndex) {
                slideOutHorizontally(
                    targetOffsetX = { -it / 3 },
                    animationSpec = animationSpec
                )
            } else {
                slideOutHorizontally(
                    targetOffsetX = { it / 3 },
                    animationSpec = animationSpec
                )
            }
        }
        
        if (isInitialDeep && isTargetDeep) slide else slide + fadeOut()
    }

    val popEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isInitialDeep = isHierarchicalRoute(initialRoute)
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        
        val slide = slideInHorizontally(
            initialOffsetX = { -it / 3 },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
        
        if (isInitialDeep && isTargetDeep) slide else slide + fadeIn()
    }

    val popExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isInitialDeep = isHierarchicalRoute(initialRoute)
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        
        val slide = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
        
        if (isInitialDeep && isTargetDeep) slide else slide + fadeOut()
    }
}

// Tab switching and startup animations have been removed.
// - Startup: AnimatedRootContent renders content immediately

/**
 * Draws a solid background behind the system navigation bar.
 * 
 * WHY THIS WORKS:
 * - WindowInsets.navigationBars provides the exact height of the system navigation bar
 * - windowInsetsBottomHeight creates a Spacer with that exact height
 * - Background modifier fills that space with solid color
 * - Works on all Android versions (not specific to Android 15+)
 * 
 * IMPORTANT:
 * - Must be placed BEHIND all other content in the root container
 * - Uses MaterialTheme.colorScheme.surface for background
 * - Logs dimensions for debugging
 */
@Composable
fun NavigationBarBackground() {
    val backgroundColor = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current
    val navBarHeight = WindowInsets.navigationBars.getBottom(density)
    
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBars)
            .background(backgroundColor)
    )
}

@Composable
fun PixelStyleFloatingNavBar(
    items: List<NavItem>,
    selectedRoute: String,
    onItemSelected: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    animateIcons: Boolean = true
) {
    // Get system navigation bar inset
    val navBarInsetPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = if (navBarInsetPadding > 0.dp) 8.dp else 24.dp
    // Outer padding here acts like margin so the pill truly floats
    Box(
        modifier = modifier
            .padding(start = 24.dp, end = 24.dp, bottom = navBarInsetPadding + bottomMargin)
    ) {
        val topCorner by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (isSelectionMode) 12.dp else 26.dp,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
            ),
            label = "PixelNavBarTopCorner"
        )
        
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            shape = SmoothCornerShape(
                cornerRadiusTL = topCorner, cornerRadiusTR = topCorner,
                cornerRadiusBL = 26.dp, cornerRadiusBR = 26.dp,
                smoothnessAsPercent = 60
            ),
            color = MaterialTheme.colorScheme.surfaceContainer, // Make pill fully opaque
            tonalElevation = 0.dp,
            shadowElevation = 8.dp // Increased shadow for better depth
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = items,
                    label = "PixelNavBarItems",
                    transitionSpec = {
                        if (animateIcons) {
                            (androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) + 
                             androidx.compose.animation.scaleIn(initialScale = 0.85f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessLow)))
                                .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(150)))
                                .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
                        } else {
                            androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.snap())
                                .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.snap()))
                                .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
                        }
                    }
                ) { targetItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        targetItems.forEach { item ->
                            PixelNavBarItem(
                                item = item,
                                selected = selectedRoute == item.route,
                                onClick = { onItemSelected(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveStyleFloatingNavBar(
    items: List<NavItem>,
    selectedRoute: String,
    onItemSelected: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
    animateIcons: Boolean = true,
    isSelectionMode: Boolean = false
) {
    val navBarInsetPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = if (navBarInsetPadding > 0.dp) 8.dp else 24.dp
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = navBarInsetPadding + bottomMargin),
        contentAlignment = Alignment.BottomCenter
    ) {
        val topCorner by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (isSelectionMode) 12.dp else 30.dp,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
            ),
            label = "ExpressiveNavBarTopCorner"
        )
        
        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier
                .animateContentSize(
                    animationSpec = if (animateIcons) {
                        androidx.compose.animation.core.spring(
                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                        )
                    } else {
                        androidx.compose.animation.core.snap()
                    }
                )
                .height(60.dp),
            shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = 30.dp, bottomEnd = 30.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = items,
                label = "ExpressiveNavBarItems",
                transitionSpec = {
                    if (animateIcons) {
                        (androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) + 
                         androidx.compose.animation.scaleIn(initialScale = 0.85f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessLow)))
                            .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(150)))
                            .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
                    } else {
                        androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.snap())
                            .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.snap()))
                            .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
                    }
                }
            ) { targetItems ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    targetItems.forEach { screen ->
                        val selected = selectedRoute == screen.route
                        
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.15f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "iconScale"
                        )
                        
                        ShortNavigationBarItem(
                            selected = selected,
                            onClick = { onItemSelected(screen) },
                            icon = {
                                Box(
                                    modifier = Modifier.height(36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    FontIcon(
                                        unicode = screen.iconUnicode,
                                        contentDescription = screen.title,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            },
                                        filled = selected
                                    )
                                }
                            },
                            label = {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = selected,
                                    enter = fadeIn() + slideInHorizontally(
                                        initialOffsetX = { -15 },
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    ) + expandHorizontally(expandFrom = Alignment.Start),
                                    exit = fadeOut() + slideOutHorizontally(
                                        targetOffsetX = { -15 }) + shrinkHorizontally(
                                        shrinkTowards = Alignment.Start
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.height(36.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = screen.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(start = 2.dp, end = 4.dp)
                                        )
                                    }
                                }
                            },
                            iconPosition = NavigationItemIconPosition.Start,
                            colors = ShortNavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PixelNavBarItem(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    
    // Spring animation specs for smooth, Pixel-like motion
    val springSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )
    
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.0f else 0.95f,
        animationSpec = springSpec,
        label = "iconScale"
    )
    
    val iconColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iconColor"
    )
    
    val textColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "textColor"
    )
    
    val capsuleAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = springSpec,
        label = "capsuleAlpha"
    )
    
    val capsuleScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.8f,
        animationSpec = springSpec,
        label = "capsuleScale"
    )
    
    Column(
        modifier = Modifier
            .bounceClick(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.height(32.dp),
            contentAlignment = Alignment.Center
        ) {
            // Soft capsule background for selected item - animates smoothly
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 32.dp)
                    .graphicsLayer {
                        scaleX = capsuleScale
                        scaleY = capsuleScale
                        alpha = capsuleAlpha
                    }
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = SmoothCornerShape(16.dp, 60)
                    )
            )
            
            // Icon with smooth scale animation
            FontIcon(
                unicode = item.iconUnicode,
                contentDescription = item.title,
                tint = iconColor,
                size = 24.sp,
                filled = selected,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        // Label with smooth color transition
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = textColor
        )
    }
}

@Composable
fun TabPredictiveBackHandler(
    enabled: Boolean,
    activeTabIndex: Int,
    defaultTabIndex: Int,
    screenWidthPx: Float,
    tabOffsets: List<androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>>,
    tabAlphas: List<androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>>,
    onCommit: () -> Unit
) {
    androidx.activity.compose.PredictiveBackHandler(enabled = enabled) { progress ->
        try {
            progress.collect { backEvent ->
                val p = backEvent.progress
                val moveOffset = screenWidthPx * p * 0.4f
                val movingRight = defaultTabIndex > activeTabIndex
                
                // Push current tab away slightly
                tabOffsets[activeTabIndex].snapTo(if (movingRight) -moveOffset else moveOffset)
                tabAlphas[activeTabIndex].snapTo(1f - (p * 0.3f))
                
                // Pull default tab in from the background
                val targetOffset = if (movingRight) screenWidthPx / 3f else -screenWidthPx / 3f
                tabOffsets[defaultTabIndex].snapTo(targetOffset * (1f - p))
                tabAlphas[defaultTabIndex].snapTo(p * 0.8f)
            }
            // Gesture committed - pop back to default tab
            onCommit()
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            // Gesture cancelled - spring back to current tab
            val movingRight = defaultTabIndex > activeTabIndex
            
            kotlinx.coroutines.coroutineScope {
                launch {
                    tabOffsets[activeTabIndex].animateTo(
                        0f, 
                        androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessLow)
                    )
                }
                launch { tabAlphas[activeTabIndex].animateTo(1f) }
                
                launch {
                    tabOffsets[defaultTabIndex].animateTo(
                        if (movingRight) -screenWidthPx / 3f else screenWidthPx / 3f,
                        androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessLow)
                    )
                }
                launch { tabAlphas[defaultTabIndex].animateTo(0f) }
            }
        }
    }
}

@Composable
fun AppNavigation(
    viewModel: MediaViewModel,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    defaultTab: String,
    lastUsedTab: String,
    onTabChanged: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    
    // ════════════════════════════════════════════════════════════════════════════════════
    // PERMISSION GATING: Check if media permissions are granted on first composition
    // ════════════════════════════════════════════════════════════════════════════════════
    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    
    var permissionsGranted by remember {
        val allGranted = requiredPermissions.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("ONBOARDING", "Permission check at startup: $allGranted")
        mutableStateOf(allGranted)
    }

    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    
    // If permissions not granted, show onboarding screen
    if (!permissionsGranted) {
        OnboardingScreen(
            onPermissionGranted = {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("ONBOARDING", "Permission granted from OnboardingScreen, proceeding to gallery")
                permissionsGranted = true
            }
        )
        return
    }
    
    // Permissions granted: proceed with normal navigation
    val albumRepository = remember { com.prantiux.pixelgallery.data.AlbumRepository(context) }
    val videoPositionDataStore = remember { com.prantiux.pixelgallery.data.VideoPositionDataStore(context) }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val isTrashSelectionMode by viewModel.isTrashSelectionMode.collectAsState()
    val anySelectionMode = isSelectionMode || isTrashSelectionMode
    val haptic = LocalHapticFeedback.current
    
    // Determine start destination based on default tab setting
    val startDestination = remember(defaultTab, lastUsedTab) {
        val tab = if (defaultTab == "Last used") {
            // Don't open Settings tab on launch, default to Photos
            if (lastUsedTab == "Settings") "Photos" else lastUsedTab
        } else {
            defaultTab
        }
        
        when (tab) {
            "Albums" -> Screen.Albums.route
            "Search" -> Screen.Search.route
            else -> Screen.Photos.route
        }
    }

    val activeRoute = currentRoute ?: startDestination
    val isTabRoute = activeRoute in listOf(
        Screen.Photos.route,
        Screen.Albums.route,
        Screen.Search.route
    )

    var previousRoute by remember { mutableStateOf<String?>(null) }
    
    // Track current tab changes
    androidx.compose.runtime.LaunchedEffect(currentRoute) {
        if (currentRoute == previousRoute) return@LaunchedEffect
        if (currentRoute != null) {
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("TabSwitch", "$previousRoute → $currentRoute")
            previousRoute = currentRoute
        }
        when (currentRoute) {
            Screen.Photos.route -> onTabChanged("Photos")
            Screen.Albums.route -> onTabChanged("Albums")
            Screen.Search.route -> onTabChanged("Search")
            // Settings is no longer a tab, accessed from header icon only
        }
    }

    // Bottom navigation items - Settings removed (open from header only)
    val bottomNavItems = listOf(
        NavItem(Screen.Photos.route, "Photos", FontIcons.Home),
        NavItem(Screen.Albums.route, "Albums", FontIcons.Person),
        NavItem(Screen.Search.route, "Search", FontIcons.Search)
    )
    
    val selectionModeItems = listOf(
        NavItem("copy", "Copy to", FontIcons.Copy),
        NavItem("share", "Share", FontIcons.Share),
        NavItem("delete", "Delete", FontIcons.Delete),
        NavItem("more", "More", FontIcons.MoreVert)
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        AnimatedRootContent(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
            // Global navigation bar background - MUST be first to render behind all content
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                NavigationBarBackground()
            }
            
            // Media overlay state
            val overlayState by viewModel.overlayState.collectAsState()
            val isOverlayVisible = overlayState.isVisible
            var finalOverlayMediaItems by remember {
                mutableStateOf<List<com.prantiux.pixelgallery.model.MediaItem>>(emptyList())
            }


            androidx.compose.runtime.LaunchedEffect(isOverlayVisible) {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) {
                    Log.d(OVERLAY_DEBUG_TAG, "Overlay visible: $isOverlayVisible")
                }
            }

            var lastValidTabIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            
            val currentCalculatedIndex = when (activeRoute) {
                Screen.Photos.route -> { lastValidTabIndex = 0; 0 }
                Screen.Albums.route -> { lastValidTabIndex = 1; 1 }
                Screen.Search.route -> { lastValidTabIndex = 2; 2 }
                else -> lastValidTabIndex
            }
            
            var activeTabIndex by remember { androidx.compose.runtime.mutableIntStateOf(currentCalculatedIndex) }
            var previousTabIndex by remember { androidx.compose.runtime.mutableIntStateOf(currentCalculatedIndex) }
            
            if (currentCalculatedIndex != activeTabIndex) {
                previousTabIndex = activeTabIndex
                activeTabIndex = currentCalculatedIndex
            }

            val screenWidthPx = with(LocalDensity.current) { 
                androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.toPx() 
            }
            
            // Track tab offsets and alphas
            val tabOffsets = remember { List(3) { androidx.compose.animation.core.Animatable(if (it == activeTabIndex) 0f else screenWidthPx) } }
            val tabAlphas = remember { List(3) { androidx.compose.animation.core.Animatable(if (it == activeTabIndex) 1f else 0f) } }
            
            val defaultTabRoute = when (defaultTab) {
                "Albums" -> Screen.Albums.route
                "Search" -> Screen.Search.route
                else -> Screen.Photos.route
            }
            
            val defaultTabIndex = when (defaultTabRoute) {
                Screen.Albums.route -> 1
                Screen.Search.route -> 2
                else -> 0
            }
            
            val isCurrentRouteTab = activeRoute == Screen.Photos.route || activeRoute == Screen.Albums.route || activeRoute == Screen.Search.route
            
            // PredictiveBackHandler has been moved into individual NavHost composables
            
            androidx.compose.runtime.LaunchedEffect(activeTabIndex) {
                if (activeTabIndex == previousTabIndex) return@LaunchedEffect
                
                val movingRight = activeTabIndex > previousTabIndex
                
                // Snap incoming tab to starting position
                val incomingStartOffset = if (movingRight) screenWidthPx else -screenWidthPx
                tabOffsets[activeTabIndex].snapTo(incomingStartOffset)
                
                val animationSpec = androidx.compose.animation.core.spring<Float>(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                )
                
                val fadeSpec = androidx.compose.animation.core.tween<Float>(durationMillis = 300)
                
                // Animate all tabs
                for (i in 0..2) {
                    launch {
                        if (i == activeTabIndex) {
                            launch { tabAlphas[i].animateTo(1f, fadeSpec) }
                            tabOffsets[i].animateTo(0f, animationSpec)
                        } else if (i == previousTabIndex) {
                            val targetOffset = if (movingRight) -screenWidthPx / 3f else screenWidthPx / 3f
                            launch { tabAlphas[i].animateTo(0f, fadeSpec) }
                            tabOffsets[i].animateTo(targetOffset, animationSpec)
                        } else {
                            tabAlphas[i].snapTo(0f)
                        }
                    }
                }
            }
            
            val photosAlpha = tabAlphas[0].value
            val photosOffsetX = tabOffsets[0].value
            
            val albumsAlpha = tabAlphas[1].value
            val albumsOffsetX = tabOffsets[1].value
            
            val searchAlpha = tabAlphas[2].value
            val searchOffsetX = tabOffsets[2].value

            // Media overlay data collection - only when visible (performance)
            if (isOverlayVisible) {
                val sortedMediaForOverlay by viewModel.mediaFlow.collectAsState()
                                val albumMediaForOverlay by viewModel.albumMediaFlow(overlayState.albumId).collectAsState(initial = emptyList())
                val searchQuery = overlayState.searchQuery ?: ""
                val searchResults by viewModel.searchMediaFlow(searchQuery).collectAsState(initial = emptyList())
                val favoriteItems by viewModel.favoritesFlow.collectAsState()
                val trashedItems by viewModel.trashedItems.collectAsState()
                val secureItems by viewModel.secureMediaFlow.collectAsState()
                val overlayContext = androidx.compose.ui.platform.LocalContext.current
                val isAlbumOverlay = overlayState.mediaType == "album" || overlayState.mediaType == "smartalbum"
                val isSmartAlbumOverlay = isAlbumOverlay && SmartAlbumGenerator.isSmartAlbum(overlayState.albumId)
                var smartAlbumOverlayMedia by remember { mutableStateOf<List<com.prantiux.pixelgallery.model.MediaItem>?>(null) }

                val overlayMediaItems = remember(
                    overlayState.mediaType,
                    overlayState.albumId,
                    sortedMediaForOverlay,
                    albumMediaForOverlay,
                    searchResults,
                    favoriteItems,
                    trashedItems,
                    secureItems,
                    isSmartAlbumOverlay
                ) {
                    if (isSmartAlbumOverlay) {
                        emptyList()
                    } else {
                        when (overlayState.mediaType) {
                            "album", "smartalbum" -> albumMediaForOverlay
                            "search" -> searchResults
                            "favorites" -> favoriteItems
                            "trash" -> trashedItems
                            "secure" -> secureItems
                            else -> sortedMediaForOverlay
                        }
                    }
                }

                androidx.compose.runtime.LaunchedEffect(
                    isOverlayVisible,
                    overlayState.mediaType,
                    overlayState.albumId
                ) {
                    if (!isOverlayVisible) return@LaunchedEffect
                    if (isSmartAlbumOverlay) {
                        val sortedSmartMedia = withContext(Dispatchers.Default) {
                            SmartAlbumGenerator.getMediaForSmartAlbum(
                                overlayContext,
                                overlayState.albumId
                            ).sortedByDescending { it.dateAdded }
                        }
                        smartAlbumOverlayMedia = sortedSmartMedia
                    }
                }

                finalOverlayMediaItems = remember(
                    overlayMediaItems,
                    smartAlbumOverlayMedia,
                    overlayState.mediaType,
                    overlayState.albumId,
                    isSmartAlbumOverlay
                ) {
                    if (isSmartAlbumOverlay) {
                        smartAlbumOverlayMedia ?: emptyList()
                    } else {
                        overlayMediaItems
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(photosAlpha)
                                .graphicsLayer {
                                    translationX = photosOffsetX
                                }
                                .zIndex(if (activeRoute == Screen.Photos.route) 1f else 0f)
                        ) {
                            PhotosScreen(
                                viewModel = viewModel,
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(albumsAlpha)
                                .graphicsLayer {
                                    translationX = albumsOffsetX
                                }
                                .zIndex(if (activeRoute == Screen.Albums.route) 1f else 0f)
                        ) {
                            AlbumsScreen(
                                onNavigateToAlbum = { albumId ->
                                    navController.navigate(Screen.AlbumDetail.createRoute(albumId))
                                },
                                onNavigateToAllAlbums = {
                                    navController.navigate(Screen.AllAlbums.route)
                                },
                                onNavigateToRecycleBin = {
                                    navController.navigate(Screen.RecycleBin.route)
                                },
                                onNavigateToFavorites = {
                                    navController.navigate(Screen.Favorites.route)
                                },
                                onNavigateToSecureFolder = {
                                    navController.navigate(Screen.SecureFolder.route)
                                },
                                onNavigateToSecureFolderSetup = {
                                    navController.navigate(Screen.SecureFolderSetup.route)
                                },
                                onNavigateToSettings = {
                                    navController.navigate(Screen.Settings.route)
                                },
                                viewModel = viewModel
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(searchAlpha)
                                .graphicsLayer {
                                    translationX = searchOffsetX
                                }
                                .zIndex(if (activeRoute == Screen.Search.route) 1f else 0f)
                        ) {
                            SearchScreen(
                                viewModel = viewModel,
                                navController = navController,
                                settingsDataStore = settingsDataStore
                            )
                        }
                    }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                ) {
                    NavHost(
                                navController = navController,
                                startDestination = startDestination,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = HierarchicalNavMotion.enterTransition,
                                exitTransition = HierarchicalNavMotion.exitTransition,
                                popEnterTransition = HierarchicalNavMotion.popEnterTransition,
                                popExitTransition = HierarchicalNavMotion.popExitTransition
                            ) {
                        composable(
                            route = Screen.Photos.route
                        ) {
                            Box(modifier = Modifier.fillMaxSize())
                        }

                        composable(
                            route = Screen.Albums.route
                        ) {
                            TabPredictiveBackHandler(
                                enabled = activeTabIndex != defaultTabIndex,
                                activeTabIndex = activeTabIndex,
                                defaultTabIndex = defaultTabIndex,
                                screenWidthPx = screenWidthPx,
                                tabOffsets = tabOffsets,
                                tabAlphas = tabAlphas,
                                onCommit = { navController.popBackStack() }
                            )
                            Box(modifier = Modifier.fillMaxSize())
                        }

                        composable(
                            route = Screen.Search.route
                        ) {
                            val searchQuery by viewModel.searchQuery.collectAsState()
                            val isSearchBarActive by viewModel.isSearchBarActive.collectAsState()
                            
                            val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                            val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                            
                            val searchBackHandled = isSearchBarActive || searchQuery.isNotEmpty()
                            
                            androidx.activity.compose.BackHandler(enabled = searchBackHandled) {
                                if (searchQuery.isNotEmpty()) {
                                    viewModel.clearSearchQuery()
                                    viewModel.setSearchBarActive(false)
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                } else if (isSearchBarActive) {
                                    viewModel.setSearchBarActive(false)
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            }

                            TabPredictiveBackHandler(
                                enabled = activeTabIndex != defaultTabIndex && !searchBackHandled,
                                activeTabIndex = activeTabIndex,
                                defaultTabIndex = defaultTabIndex,
                                screenWidthPx = screenWidthPx,
                                tabOffsets = tabOffsets,
                                tabAlphas = tabAlphas,
                                onCommit = { navController.popBackStack() }
                            )
                            Box(modifier = Modifier.fillMaxSize())
                        }

                        composable(
                            route = Screen.AllAlbums.route
                        ) {
                            AllAlbumsScreen(
                                onNavigateToAlbum = { albumId ->
                                    navController.navigate(Screen.AlbumDetail.createRoute(albumId))
                                },
                                onNavigateBack = { navController.popBackStack() },
                                viewModel = viewModel
                            )
                        }

                    composable(
                        route = Screen.RecycleBin.route
                    ) {
                            RecycleBinScreen(
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() },
                            settingsDataStore = settingsDataStore,
                            videoPositionDataStore = videoPositionDataStore
                        )
                    }
                    
                        composable(
                            route = Screen.Favorites.route
                        ) {
                            FavoritesScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                settingsDataStore = settingsDataStore
                            )
                        }

                    composable(
                        route = Screen.Settings.route
                    ) {
                            com.prantiux.pixelgallery.ui.screens.settings.SettingsScreen(
                            viewModel = viewModel,
                            settingsDataStore = settingsDataStore,
                            onNavigateToGridType = { navController.navigate(Screen.GridTypeSetting.route) },
                            onNavigateToGalleryView = { navController.navigate(Screen.GalleryViewSetting.route) },
                            onNavigateToTheme = { navController.navigate(Screen.ThemeSetting.route) },
                            onNavigateToPreviews = { navController.navigate(Screen.PreviewsSetting.route) },
                            onNavigateToViewing = { navController.navigate(Screen.ViewingSetting.route) },
                            onNavigateToNavigation = { navController.navigate("settings/navigation") },
                            onNavigateToDebug = { navController.navigate(Screen.DebugSetting.route) },
                            onNavigateToSecureFolderSettings = { navController.navigate(Screen.SecureFolderSettings.route) },
                            onBackClick = { navController.popBackStack() }
                        )
                    }
                    
                    composable(
                        route = Screen.SecureFolderSettings.route
                    ) {
                        com.prantiux.pixelgallery.ui.screens.settings.SecureFolderSettingsScreen(
                            settingsDataStore = settingsDataStore,
                            onNavigateToChangePin = { navController.navigate(Screen.ChangePin.route) },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.ChangePin.route
                    ) {
                        com.prantiux.pixelgallery.ui.screens.settings.ChangePinScreen(
                            settingsDataStore = settingsDataStore,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    
                    composable(
                        route = "settings/navigation"
                    ) {
                        com.prantiux.pixelgallery.ui.screens.settings.NavigationSettingsScreen(
                            settingsDataStore = settingsDataStore,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                    
                    composable(
                        route = Screen.GridTypeSetting.route
                    ) {
                            com.prantiux.pixelgallery.ui.screens.settings.LayoutSettingScreen(
                            viewModel = viewModel,
                            settingsDataStore = settingsDataStore,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.GalleryViewSetting.route
                    ) {
                            com.prantiux.pixelgallery.ui.screens.settings.GalleryViewSettingScreen(
                            viewModel = viewModel,
                            settingsDataStore = settingsDataStore,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.ThemeSetting.route
                    ) {
                            com.prantiux.pixelgallery.ui.screens.settings.ThemeSettingScreen(
                            settingsDataStore = settingsDataStore,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.PreviewsSetting.route
                    ) {
                            com.prantiux.pixelgallery.ui.screens.settings.PreviewsSettingScreen(
                            settingsDataStore = settingsDataStore,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.ViewingSetting.route
                    ) {
                            com.prantiux.pixelgallery.ui.screens.settings.ViewingSettingScreen(
                            settingsDataStore = settingsDataStore,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.DebugSetting.route
                    ) {
                        com.prantiux.pixelgallery.ui.screens.settings.DebugSettingScreen(
                            onBackClick = { navController.popBackStack() },
                            viewModel = viewModel
                        )
                    }

                    composable(
                        route = Screen.AlbumDetail.route,
                        arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val albumId = backStackEntry.arguments?.getString("albumId") ?: ""
                            AlbumDetailScreen(
                            viewModel = viewModel,
                            albumId = albumId,
                            onNavigateBack = { navController.popBackStack() },
                            onNavigateToViewer = { },
                            settingsDataStore = settingsDataStore
                        )
                    }
                    
                        composable(
                            route = Screen.SmartAlbumView.route,
                            arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val albumId = backStackEntry.arguments?.getString("albumId") ?: ""
                            SmartAlbumViewScreen(
                                viewModel = viewModel,
                                albumId = albumId,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToViewer = { },
                                settingsDataStore = settingsDataStore
                            )
                        }

                        composable(Screen.SecureFolderSetup.route) {
                            val scope = rememberCoroutineScope()
                            com.prantiux.pixelgallery.ui.screens.SecureFolderSetupScreen(
                                onSetupComplete = { useCustomPin, pinHash ->
                                    scope.launch {
                                        settingsDataStore.saveSecureFolderSetup(useCustomPin, pinHash)
                                        navController.popBackStack()
                                        navController.navigate(Screen.SecureFolder.route) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(Screen.SecureFolder.route) {
                            com.prantiux.pixelgallery.ui.screens.SecureFolderScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                settingsDataStore = settingsDataStore
                            )
                        }
                    }
                }
            }

            if (isOverlayVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                )
            }

            AnimatedVisibility(
                visible = isOverlayVisible,
                enter = fadeIn(animationSpec = tween(200, easing = LinearOutSlowInEasing)) +
                        scaleIn(initialScale = 0.85f, animationSpec = tween(200, easing = FastOutSlowInEasing)),
                exit = fadeOut(animationSpec = tween(150, easing = FastOutLinearInEasing)) +
                       scaleOut(targetScale = 0.85f, animationSpec = tween(150, easing = FastOutLinearInEasing)),
                modifier = Modifier.fillMaxSize().zIndex(100f)
            ) {
                com.prantiux.pixelgallery.ui.overlay.MediaOverlay(
                    viewModel = viewModel,
                    overlayState = overlayState,
                    mediaItems = finalOverlayMediaItems,
                    settingsDataStore = settingsDataStore,
                    videoPositionDataStore = videoPositionDataStore,
                    onDismiss = { viewModel.hideMediaOverlay() }
                )
            }

            // Animate navbar hide/show when overlay is visible or scrollbar is being dragged
            val isScrollbarDragging by viewModel.isScrollbarDragging.collectAsState()
            
            // Copy to Album Dialog
            val showCopyDialog by viewModel.showCopyToAlbumDialog.collectAsState()
            if (showCopyDialog) {
                CopyToAlbumDialog(
                    viewModel = viewModel,
                    albumRepository = albumRepository,
                    onDismiss = { viewModel.hideCopyToAlbumDialog() }
                )
            }
            
            // Move to Album Dialog
            val showMoveDialog by viewModel.showMoveToAlbumDialog.collectAsState()
            if (showMoveDialog) {
                MoveToAlbumDialog(
                    viewModel = viewModel,
                    albumRepository = albumRepository,
                    onDismiss = { viewModel.hideMoveToAlbumDialog() }
                )
            }
            
            // Secure Folder Dialogs
            val isSecureFolderSetup by settingsDataStore.secureFolderSetupCompletedFlow.collectAsState(initial = false)
            val secureFolderUseCustomPin by settingsDataStore.secureFolderUseCustomPinFlow.collectAsState(initial = false)
            var showPinPromptForSecureMove by remember { mutableStateOf(false) }
            var showSetupRequiredDialog by remember { mutableStateOf(false) }
            val secureMediaRepository = remember { com.prantiux.pixelgallery.data.SecureMediaRepository(context) }
            
            if (showPinPromptForSecureMove) {
                com.prantiux.pixelgallery.ui.components.PinPromptDialog(
                    onConfirm = { pin ->
                        showPinPromptForSecureMove = false
                        viewModel.moveSelectedToSecureFolder(context, secureMediaRepository, pin) { success ->
                            if (!success) {
                                android.widget.Toast.makeText(context, "Failed to move items", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDismiss = { showPinPromptForSecureMove = false }
                )
            }
        
            if (showSetupRequiredDialog) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showSetupRequiredDialog = false },
                    title = { androidx.compose.material3.Text("Setup Required") },
                    text = { androidx.compose.material3.Text("You need to set up the Secure Folder before you can move items into it. Please set it up via the Albums tab.") },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { showSetupRequiredDialog = false }) {
                            androidx.compose.material3.Text("OK")
                        }
                    }
                )
            }
            
            val showNavBar = (!isOverlayVisible && !isScrollbarDragging && isTabRoute) || anySelectionMode
            var isDelayed by remember { mutableStateOf(showNavBar) }
            
            androidx.compose.runtime.LaunchedEffect(showNavBar) {
                if (showNavBar) {
                    // Delay to let screen slide-out animation finish first
                    // We bypass this delay entirely when anySelectionMode is true
                    kotlinx.coroutines.delay(250)
                    isDelayed = true
                } else {
                    // Hide instantly so it doesn't get in the way
                    isDelayed = false
                }
            }

            // Bypass LaunchedEffect for selection mode to achieve frame-perfect sync
            val effectiveShowNavBar = if (anySelectionMode) showNavBar else isDelayed

            val navBarAnimProgress by animateFloatAsState(
                targetValue = if (effectiveShowNavBar) 1f else 0f,
                animationSpec = if (effectiveShowNavBar) {
                    if (anySelectionMode) {
                        androidx.compose.animation.core.spring(
                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                        )
                    } else {
                        androidx.compose.animation.core.spring(
                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                        )
                    }
                } else {
                    androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                    )
                },
                label = "navBarAnimation"
            )
            
            // ALWAYS in composition to prevent jank, hidden via navBarAnimProgress (translationY)
            run {
                // Get system navigation bar inset to properly position the floating bar
                val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val bottomPadding = if (navBarInset > 0.dp) 8.dp else 24.dp
                
                val selectedItems by viewModel.selectedItems.collectAsState()
                val context = androidx.compose.ui.platform.LocalContext.current
                var showMoreMenu by remember { mutableStateOf(false) }
                
                // Theme-aware gradient color
                val isDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
                val gradientColor = if (isDarkTheme) {
                    androidx.compose.ui.graphics.Color.Black
                } else {
                    androidx.compose.ui.graphics.Color.White
                }

                // Gradient background behind navigation bar
                // Only show when app navigation bar is visible (not in media overlay)
                // Solid color from system nav to bottom 50% height, then smooth gradient to transparent
                // Extended to go slightly above the app navigation bar
                if (!isOverlayVisible) {
                    val navBarHeight = 72.dp
                    val extendedHeight = navBarInset + navBarHeight + bottomPadding + 14.dp // Extension above
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    
                    // 50% solid from bottom, 50% smooth gradient to transparent
                    val solidHeight = extendedHeight * 0.5f
                    val gradientStartY = with(density) { (extendedHeight - solidHeight).toPx() }
                    val totalHeightPx = with(density) { extendedHeight.toPx() }
                    
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(extendedHeight)
                            .graphicsLayer {
                                alpha = navBarAnimProgress // Fade with navbar
                            }
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        androidx.compose.ui.graphics.Color.Transparent,
                                        gradientColor.copy(alpha = 0.3f),
                                        gradientColor.copy(alpha = 0.6f),
                                        gradientColor.copy(alpha = 0.85f),
                                        gradientColor,
                                        gradientColor
                                    ),
                                    startY = 0f,
                                    endY = totalHeightPx
                                )
                            )
                    )

                    // Gradient background behind status bar for screens that don't draw their own
                    if (currentRoute != Screen.Photos.route && currentRoute != Screen.Albums.route && currentRoute?.startsWith("album/") != true && currentRoute?.startsWith("smartalbum/") != true) {
                        com.prantiux.pixelgallery.ui.components.TopStatusBarGradient(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .graphicsLayer {
                                    alpha = navBarAnimProgress // Fade with navbar
                                }
                        )
                    }
                }

                // Render the navbar based on selected style
                val navBarItems = if (anySelectionMode) {
                    if (currentRoute == Screen.RecycleBin.route) {
                        listOf(
                            NavItem("restore", "Restore", FontIcons.Refresh),
                            NavItem("delete", "Permanently Delete", FontIcons.Delete)
                        )
                    } else if (currentRoute == Screen.SecureFolder.route) {
                        listOf(
                            NavItem("copy", "Copy to", FontIcons.Copy),
                            NavItem("share", "Share", FontIcons.Share),
                            NavItem("delete", "Delete", FontIcons.Delete),
                            NavItem("more", "More", FontIcons.MoreVert)
                        )
                    } else {
                        listOf(
                            NavItem("copy", "Copy to", FontIcons.Copy),
                            NavItem("share", "Share", FontIcons.Share),
                            NavItem("delete", "Delete", FontIcons.Delete),
                            NavItem("more", "More", FontIcons.MoreVert)
                        )
                    }
                } else {
                    bottomNavItems
                }
                
                if (navBarStyle == com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING) {
                    ExpressiveStyleFloatingNavBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = (1f - navBarAnimProgress) * 200f
                                alpha = navBarAnimProgress
                            },
                        items = navBarItems,
                        selectedRoute = activeRoute,
                        animateIcons = navBarAnimProgress > 0.1f,
                        isSelectionMode = anySelectionMode,
                        onItemSelected = { item ->
                            if (anySelectionMode || item.route == "more") {
                                // Handle selection mode actions for any screen
                                when (item.route) {
                                    "copy" -> {
                                        if (currentRoute == Screen.SecureFolder.route) {
                                            android.widget.Toast.makeText(context, "Copy not supported for secure items yet", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.showCopyToAlbumDialog(selectedItems.toList())
                                        }
                                    }
                                    "share" -> {
                                        if (currentRoute == Screen.SecureFolder.route) {
                                            val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.currentSessionPin
                                            viewModel.shareSelectedItems(context, isSecure = true, pin = pin)
                                        } else {
                                            viewModel.shareSelectedItems(context)
                                        }
                                    }
                                    "delete" -> { 
                                        if (currentRoute == Screen.RecycleBin.route) {
                                            viewModel.deleteSelectedTrashItems(context)
                                        } else if (currentRoute == Screen.SecureFolder.route) {
                                            viewModel.deleteSelectedSecureItems(context)
                                        } else {
                                            // Directly trigger delete - will show system dialog on Android 11+
                                            viewModel.deleteSelectedItems(context) { success ->
                                                // Handle result for older Android versions
                                            }
                                        }
                                    }
                                    "restore" -> { viewModel.restoreSelectedTrashItems(context) }
                                    "remove_secure" -> { viewModel.removeSelectedFromSecureFolder(context) }
                                    "more" -> { showMoreMenu = true }
                                }
                            } else {
                                when (item.route) {
                                    Screen.Photos.route -> {
                                        if (activeRoute != Screen.Photos.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Photos.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                    Screen.Albums.route -> {
                                        if (activeRoute != Screen.Albums.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Albums.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                    Screen.Search.route -> {
                                        if (activeRoute != Screen.Search.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Search.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )
                } else if (navBarStyle == com.prantiux.pixelgallery.data.NavBarStyle.STANDARD_BOTTOM_BAR) {
                    StandardBottomNavBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = (1f - navBarAnimProgress) * 200f
                                alpha = navBarAnimProgress
                            },
                        items = navBarItems,
                        selectedRoute = activeRoute,
                        animateIcons = navBarAnimProgress > 0.1f,
                        onItemSelected = { item ->
                            if (anySelectionMode || item.route == "more") {
                                // Handle selection mode actions for any screen
                                when (item.route) {
                                    "copy" -> {
                                        if (currentRoute == Screen.SecureFolder.route) {
                                            android.widget.Toast.makeText(context, "Copy not supported for secure items yet", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.showCopyToAlbumDialog(selectedItems.toList())
                                        }
                                    }
                                    "share" -> {
                                        if (currentRoute == Screen.SecureFolder.route) {
                                            val pin = com.prantiux.pixelgallery.data.SecureMediaRepository.currentSessionPin
                                            viewModel.shareSelectedItems(context, isSecure = true, pin = pin)
                                        } else {
                                            viewModel.shareSelectedItems(context)
                                        }
                                    }
                                    "delete" -> { 
                                        if (currentRoute == Screen.RecycleBin.route) {
                                            viewModel.deleteSelectedTrashItems(context)
                                        } else if (currentRoute == Screen.SecureFolder.route) {
                                            viewModel.deleteSelectedSecureItems(context)
                                        } else {
                                            // Directly trigger delete - will show system dialog on Android 11+
                                            viewModel.deleteSelectedItems(context) { success ->
                                                // Handle result for older Android versions
                                            }
                                        }
                                    }
                                    "restore" -> { viewModel.restoreSelectedTrashItems(context) }
                                    "more" -> { showMoreMenu = true }
                                }
                            } else {
                                when (item.route) {
                                    Screen.Photos.route -> {
                                        if (activeRoute != Screen.Photos.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Photos.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                    Screen.Albums.route -> {
                                        if (activeRoute != Screen.Albums.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Albums.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                    Screen.Search.route -> {
                                        if (activeRoute != Screen.Search.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Search.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )
                } else {
                    PixelStyleFloatingNavBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = (1f - navBarAnimProgress) * 200f
                                alpha = navBarAnimProgress
                            },
                        isSelectionMode = anySelectionMode,
                        items = navBarItems,
                        selectedRoute = activeRoute,
                        animateIcons = navBarAnimProgress > 0.1f,
                        onItemSelected = { item ->
                            if (anySelectionMode || item.route == "more") {
                                // Handle selection mode actions for any screen
                                when (item.route) {
                                    "copy" -> { viewModel.showCopyToAlbumDialog(selectedItems.toList()) }
                                    "share" -> { viewModel.shareSelectedItems(context) }
                                    "delete" -> { 
                                        if (currentRoute == Screen.RecycleBin.route) {
                                            viewModel.deleteSelectedTrashItems(context)
                                        } else {
                                            // Directly trigger delete - will show system dialog on Android 11+
                                            viewModel.deleteSelectedItems(context) { success ->
                                                // Handle result for older Android versions
                                            }
                                        }
                                    }
                                    "restore" -> { viewModel.restoreSelectedTrashItems(context) }
                                    "more" -> { showMoreMenu = true }
                                }
                            } else {
                                when (item.route) {
                                    Screen.Photos.route -> {
                                        if (activeRoute != Screen.Photos.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Photos.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                    Screen.Albums.route -> {
                                        if (activeRoute != Screen.Albums.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Albums.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                    Screen.Search.route -> {
                                        if (activeRoute != Screen.Search.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            navController.navigate(Screen.Search.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                                popUpTo(startDestination) { saveState = true }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
                
                // More options dropdown for selection mode
                // Show on all screens when More button is clicked
                if (showMoreMenu) {
                    // Extract albumId from current route if we're in an album screen
                    val currentAlbumId = remember(navBackStackEntry) {
                        navBackStackEntry?.arguments?.getString("albumId")
                    }
                    
                    // Check if we're in a smart album
                    val isInSmartAlbum = currentAlbumId?.let { 
                        SmartAlbumGenerator.isSmartAlbum(it) 
                    } ?: false
                    
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = navBarInset + 80.dp, end = 16.dp)
                    ) {
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.widthIn(min = 220.dp),
                            tonalElevation = 8.dp,
                            shadowElevation = 8.dp,
                            shape = SmoothCornerShape(20.dp, 60)
                        ) {
                            // Set as wallpaper
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Surface(
                                            shape = MaterialShapes.Cookie7Sided.toShape(),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                FontIcon(
                                                    unicode = FontIcons.Image,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    size = 20.sp
                                                )
                                            }
                                        }
                                        Text(
                                            "Set as wallpaper",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    selectedItems.firstOrNull()?.let { itemId ->
                                        viewModel.setAsWallpaper(context, itemId)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            // Move to album
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Surface(
                                            shape = MaterialShapes.Cookie7Sided.toShape(),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                FontIcon(
                                                    unicode = FontIcons.Move,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    size = 20.sp
                                                )
                                            }
                                        }
                                        Text(
                                            "Move to album",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    // Show move to album dialog
                                    viewModel.showMoveToAlbumDialog(selectedItems.toList())
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            
                            // Move to/from Secure Folder
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Surface(
                                            shape = MaterialShapes.Cookie7Sided.toShape(),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                FontIcon(
                                                    unicode = if (currentRoute == Screen.SecureFolder.route) FontIcons.Restore else FontIcons.Lock,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                                    size = 20.sp
                                                )
                                            }
                                        }
                                        Text(
                                            if (currentRoute == Screen.SecureFolder.route) "Move out of Secure Folder" else "Move to Secure Folder",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    if (currentRoute == Screen.SecureFolder.route) {
                                        viewModel.removeSelectedFromSecureFolder(context)
                                    } else {
                                        if (!isSecureFolderSetup) {
                                            showSetupRequiredDialog = true
                                        } else if (secureFolderUseCustomPin) {
                                            showPinPromptForSecureMove = true
                                        } else {
                                            viewModel.moveSelectedToSecureFolder(context, secureMediaRepository, null) { success ->
                                                if (!success) {
                                                    android.widget.Toast.makeText(context, "Failed to move items", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            
                            // Hide from this label (only for smart albums)
                            if (isInSmartAlbum) {
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Surface(
                                                shape = MaterialShapes.Cookie7Sided.toShape(),
                                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.fillMaxSize()
                                                ) {
                                                    FontIcon(
                                                        unicode = FontIcons.VisibilityOff,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        size = 20.sp
                                                    )
                                                }
                                            }
                                            Text(
                                                "Hide from this label",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        // Hide selected items from this smart album
                                        currentAlbumId?.let { albumId ->
                                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                                viewModel.hideFromSmartAlbum(context, albumId, selectedItems.toList())
                                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                    viewModel.exitSelectionMode()
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "Hidden ${selectedItems.size} ${if (selectedItems.size == 1) "item" else "items"} from this label",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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

@Composable
fun StandardBottomNavBar(
    modifier: Modifier = Modifier,
    items: List<NavItem>,
    selectedRoute: String,
    onItemSelected: (NavItem) -> Unit,
    animateIcons: Boolean = true
) {
    androidx.compose.animation.AnimatedContent(
        targetState = items,
        label = "StandardNavBarItems",
        transitionSpec = {
            if (animateIcons) {
                (androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) + 
                 androidx.compose.animation.slideInVertically(initialOffsetY = { 20 }, animationSpec = androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessLow)))
                    .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(150)) + androidx.compose.animation.slideOutVertically(targetOffsetY = { -20 }, animationSpec = androidx.compose.animation.core.tween(150)))
                    .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
            } else {
                androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.snap())
                    .togetherWith(androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.snap()))
                    .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
            }
        },
        modifier = modifier
    ) { targetItems ->
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 3.dp
        ) {
            targetItems.forEach { item ->
                val selected = selectedRoute == item.route
                NavigationBarItem(
                    icon = {
                        com.prantiux.pixelgallery.ui.icons.FontIcon(
                            unicode = item.iconUnicode.ifEmpty { com.prantiux.pixelgallery.ui.icons.FontIcons.Home },
                            contentDescription = item.title,
                            size = 24.sp,
                            filled = selected
                        )
                    },
                    label = { Text(item.title) },
                    selected = selected,
                    onClick = { onItemSelected(item) }
                )
            }
        }
    }
}
