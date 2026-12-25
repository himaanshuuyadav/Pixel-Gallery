@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalAnimationApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.prantiux.pixelgallery.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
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
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.flow.first
import com.prantiux.pixelgallery.ui.animation.AnimatedRootContent
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.MenuToCloseIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.dialogs.CopyToAlbumDialog
import com.prantiux.pixelgallery.ui.dialogs.MoveToAlbumDialog
import com.prantiux.pixelgallery.smartalbum.SmartAlbumGenerator
import com.prantiux.pixelgallery.ui.components.ExpressiveQuickActionTiles
import com.prantiux.pixelgallery.ui.components.QuickActionTileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.math.roundToInt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import com.prantiux.pixelgallery.ui.animation.bounceScale
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView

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
    object GalleryViewSetting : Screen("gallery_view_setting", "Photos view")
    object PreviewsSetting : Screen("previews_setting", "Previews")
    object ViewingSetting : Screen("viewing_setting", "Viewing")
    object HiddenAlbums : Screen("hidden_albums", "Hidden Albums")
    object ChangePin : Screen("secure_folder_change_pin", "Change PIN")
}

private object HierarchicalNavMotion {
    private val hierarchicalRoutes = setOf(
        Screen.Settings.route,
        Screen.AllAlbums.route,
        Screen.RecycleBin.route,
        Screen.Favorites.route,
        Screen.SecureFolderSetup.route,
        Screen.SecureFolder.route,
        Screen.GalleryViewSetting.route,
        Screen.PreviewsSetting.route,
        Screen.ViewingSetting.route,
        Screen.AlbumDetail.route,
        Screen.SmartAlbumView.route,
        Screen.HiddenAlbums.route,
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
        
        if (!isInitialDeep && !isTargetDeep) {
            EnterTransition.None
        } else {
            val animationSpec = spring<IntOffset>(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )

            val slide = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = animationSpec
            )
            
            if (isInitialDeep && isTargetDeep) slide else slide + fadeIn()
        }
    }

    val exitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        val isInitialDeep = isHierarchicalRoute(initialRoute)

        if (!isInitialDeep && !isTargetDeep) {
            ExitTransition.None
        } else {
            val animationSpec = spring<IntOffset>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            )

            val slide = slideOutHorizontally(
                targetOffsetX = { -it / 3 },
                animationSpec = animationSpec
            )
            
            if (isInitialDeep && isTargetDeep) slide else slide + fadeOut()
        }
    }

    val popEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isInitialDeep = isHierarchicalRoute(initialRoute)
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        
        if (!isInitialDeep && !isTargetDeep) {
            EnterTransition.None
        } else {
            val slide = slideInHorizontally(
                initialOffsetX = { -it / 3 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
            
            if (isInitialDeep && isTargetDeep) slide else slide + fadeIn()
        }
    }

    val popExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        val initialRoute = initialState.destination.route
        val targetRoute = targetState.destination.route
        val isInitialDeep = isHierarchicalRoute(initialRoute)
        val isTargetDeep = isHierarchicalRoute(targetRoute)
        
        if (!isInitialDeep && !isTargetDeep) {
            ExitTransition.None
        } else {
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NavigationBarBackground(backgroundColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface) {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBarsIgnoringVisibility)
            .background(backgroundColor)
    )
}

@Composable
private fun DeleteConfirmationHeaderContent(
    confirmationProgress: Float,
    itemCount: Int,
    isRecycleBin: Boolean,
    isRestore: Boolean = false
) {
    val titleText = if (isRestore) {
        if (itemCount <= 1) "Restore item?" else "Restore $itemCount items?"
    } else if (isRecycleBin) {
        if (itemCount <= 1) "Permanently delete item?" else "Permanently delete $itemCount items?"
    } else {
        if (itemCount <= 1) "Move to Recycle Bin?" else "Move $itemCount items to Recycle Bin?"
    }

    val subtitleText = if (isRestore) {
        if (itemCount <= 1) "This item will be restored to your gallery." else "$itemCount items will be restored to your gallery."
    } else if (isRecycleBin) {
        if (itemCount <= 1) "This item will be permanently removed." else "$itemCount items will be permanently removed."
    } else {
        if (itemCount <= 1) "This item will be moved to the Recycle Bin." else "$itemCount items will be moved to the Recycle Bin."
    }

    val headerIcon = if (isRestore) FontIcons.Refresh else if (isRecycleBin) FontIcons.DeleteForever else FontIcons.Delete

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 18.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FontIcon(
            unicode = headerIcon,
            contentDescription = null,
            size = 32.sp,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(bottom = 10.dp)
                .graphicsLayer {
                    scaleX = 0.75f + 0.25f * confirmationProgress
                    scaleY = 0.75f + 0.25f * confirmationProgress
                    alpha = confirmationProgress
                    translationY = (1f - confirmationProgress) * 20.dp.toPx()
                }
        )

        Text(
            text = titleText,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = confirmationProgress
                    translationY = (1f - confirmationProgress) * 16.dp.toPx()
                }
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = confirmationProgress
                    translationY = (1f - confirmationProgress) * 12.dp.toPx()
                }
        )
    }
}

@Composable
private fun DeleteConfirmationSplitButtons(
    confirmationProgress: Float,
    confirmText: String = stringResource(R.string.delete),
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val cancelInteraction = remember { MutableInteractionSource() }
    val isCancelPressed by cancelInteraction.collectIsPressedAsState()

    val confirmInteraction = remember { MutableInteractionSource() }
    val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

    val cancelTopEnd by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isCancelPressed) 24.dp else 4.dp,
        animationSpec = tween(100),
        label = "cancelTE"
    )
    val cancelBottomEnd by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isCancelPressed) 24.dp else 4.dp,
        animationSpec = tween(100),
        label = "cancelBE"
    )

    val confirmTopStart by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isConfirmPressed) 24.dp else 4.dp,
        animationSpec = tween(100),
        label = "confirmTS"
    )
    val confirmBottomStart by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isConfirmPressed) 24.dp else 4.dp,
        animationSpec = tween(100),
        label = "confirmBS"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Cancel Button (left half of split)
        Surface(
            onClick = onCancel,
            enabled = confirmationProgress >= 0.7f,
            interactionSource = cancelInteraction,
            shape = RoundedCornerShape(
                topStart = 24.dp,
                bottomStart = 24.dp,
                topEnd = cancelTopEnd,
                bottomEnd = cancelBottomEnd
            ),
            color = Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = (1f - confirmationProgress) * 48.dp.toPx()
                    scaleX = 0.75f + 0.25f * confirmationProgress
                    scaleY = 0.75f + 0.25f * confirmationProgress
                    transformOrigin = TransformOrigin(1f, 0.5f)
                    alpha = confirmationProgress.coerceIn(0f, 1f)
                }
                .bounceScale(0.95f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.cancel),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Confirm / Delete Button (right half of split)
        Surface(
            onClick = onConfirm,
            enabled = confirmationProgress >= 0.7f,
            interactionSource = confirmInteraction,
            shape = RoundedCornerShape(
                topStart = confirmTopStart,
                bottomStart = confirmBottomStart,
                topEnd = 24.dp,
                bottomEnd = 24.dp
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = -(1f - confirmationProgress) * 48.dp.toPx()
                    scaleX = 0.75f + 0.25f * confirmationProgress
                    scaleY = 0.75f + 0.25f * confirmationProgress
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    alpha = confirmationProgress.coerceIn(0f, 1f)
                }
                .bounceScale(0.95f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = confirmText,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun PixelStyleFloatingNavBar(
    items: List<NavItem>,
    selectedRoute: String,
    onItemSelected: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    animateIcons: Boolean = true,
    confirmationProgress: Float = 0f,
    itemCount: Int = 0,
    isRecycleBin: Boolean = false,
    isRestore: Boolean = false,
    confirmText: String = stringResource(R.string.delete),
    onCancelDelete: () -> Unit = {},
    onConfirmDelete: () -> Unit = {}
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
            targetValue = if (confirmationProgress > 0.01f) 28.dp else (if (isSelectionMode) 12.dp else 26.dp),
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = 0.75f,
                stiffness = 420f
            ),
            label = "PixelNavBarTopCorner"
        )
        
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SmoothCornerShape(
                cornerRadiusTL = topCorner, cornerRadiusTR = topCorner,
                cornerRadiusBL = 26.dp, cornerRadiusBR = 26.dp,
                smoothnessAsPercent = 60
            ),
            color = MaterialTheme.colorScheme.surfaceContainer, // Make pill fully opaque
            tonalElevation = 0.dp,
            shadowElevation = 8.dp // Increased shadow for better depth
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Consume clicks inside the bar
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Expandable Confirmation Content (Icon & Text)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val animatedHeight = (placeable.height * confirmationProgress.coerceIn(0f, 1f)).roundToInt()
                            layout(placeable.width, animatedHeight) {
                                val yOffset = animatedHeight - placeable.height
                                placeable.placeRelative(0, yOffset)
                            }
                        }
                ) {
                    if (confirmationProgress > 0.0001f) {
                        DeleteConfirmationHeaderContent(
                            confirmationProgress = confirmationProgress,
                            itemCount = itemCount,
                            isRecycleBin = isRecycleBin,
                            isRestore = isRestore
                        )
                    }
                }

                // Action Row (Height: 72dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val leftIconsModifier = Modifier.graphicsLayer {
                        translationX = -confirmationProgress * 90.dp.toPx()
                        scaleX = 1f - 0.15f * confirmationProgress
                        scaleY = 1f - 0.15f * confirmationProgress
                        alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                    }
                    val rightIconsModifier = Modifier.graphicsLayer {
                        translationX = confirmationProgress * 90.dp.toPx()
                        scaleX = 1f - 0.15f * confirmationProgress
                        scaleY = 1f - 0.15f * confirmationProgress
                        alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                    }

                    AnimatedContent(
                        targetState = items,
                        label = "PixelNavBarItems",
                        transitionSpec = {
                            if (animateIcons) {
                                (fadeIn(animationSpec = tween(200)) + 
                                 scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)))
                                    .togetherWith(fadeOut(animationSpec = tween(150)))
                                    .using(SizeTransform(clip = false) { _, _ -> snap() })
                            } else {
                                fadeIn(animationSpec = snap())
                                    .togetherWith(fadeOut(animationSpec = snap()))
                                    .using(SizeTransform(clip = false) { _, _ -> snap() })
                            }
                        }
                    ) { targetItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            targetItems.forEachIndexed { index, item ->
                                val isLeft = index < targetItems.size / 2
                                val iconModifier = if (confirmationProgress > 0.001f) {
                                    if (isLeft) leftIconsModifier else rightIconsModifier
                                } else Modifier

                                Box(modifier = iconModifier) {
                                    PixelNavBarItem(
                                        item = item,
                                        selected = selectedRoute == item.route,
                                        onClick = {
                                            if (confirmationProgress == 0f) {
                                                onItemSelected(item)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Layer 2: Split Buttons emerging from center
                    if (confirmationProgress > 0.001f) {
                        DeleteConfirmationSplitButtons(
                            confirmationProgress = confirmationProgress,
                            confirmText = confirmText,
                            onCancel = onCancelDelete,
                            onConfirm = onConfirmDelete
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveDeleteConfirmationHeader(
    confirmationProgress: Float,
    itemCount: Int,
    isRecycleBin: Boolean,
    isRestore: Boolean = false
) {
    val titleText = if (isRestore) {
        if (itemCount <= 1) "Restore item?" else "Restore $itemCount items?"
    } else if (isRecycleBin) {
        if (itemCount <= 1) "Permanently delete item?" else "Permanently delete $itemCount items?"
    } else {
        if (itemCount <= 1) "Move to Bin?" else "Move $itemCount items to Bin?"
    }

    val subtitleText = if (isRestore) {
        if (itemCount <= 1) "Item will be restored." else "$itemCount items will be restored."
    } else if (isRecycleBin) {
        if (itemCount <= 1) "Item will be permanently removed." else "$itemCount items will be permanently removed."
    } else {
        if (itemCount <= 1) "Item will be moved to Recycle Bin." else "$itemCount items will be moved to Recycle Bin."
    }

    val headerIcon = if (isRestore) FontIcons.Refresh else if (isRecycleBin) FontIcons.DeleteForever else FontIcons.Delete

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(top = 12.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FontIcon(
            unicode = headerIcon,
            contentDescription = null,
            size = 28.sp,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .graphicsLayer {
                    scaleX = 0.8f + 0.2f * confirmationProgress
                    scaleY = 0.8f + 0.2f * confirmationProgress
                    alpha = confirmationProgress
                    translationY = (1f - confirmationProgress) * 16.dp.toPx()
                }
        )

        Text(
            text = titleText,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = confirmationProgress
                    translationY = (1f - confirmationProgress) * 12.dp.toPx()
                }
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = confirmationProgress
                    translationY = (1f - confirmationProgress) * 8.dp.toPx()
                }
        )
    }
}

@Composable
private fun ExpressiveDeleteConfirmationSplitButtons(
    confirmationProgress: Float,
    confirmText: String = stringResource(R.string.delete),
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val cancelInteraction = remember { MutableInteractionSource() }
    val isCancelPressed by cancelInteraction.collectIsPressedAsState()

    val confirmInteraction = remember { MutableInteractionSource() }
    val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

    val cancelTopEnd by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isCancelPressed) 20.dp else 4.dp,
        animationSpec = tween(100),
        label = "expCancelTE"
    )
    val cancelBottomEnd by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isCancelPressed) 20.dp else 4.dp,
        animationSpec = tween(100),
        label = "expCancelBE"
    )

    val confirmTopStart by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isConfirmPressed) 20.dp else 4.dp,
        animationSpec = tween(100),
        label = "expConfirmTS"
    )
    val confirmBottomStart by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isConfirmPressed) 20.dp else 4.dp,
        animationSpec = tween(100),
        label = "expConfirmBS"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Cancel Button
        Surface(
            onClick = onCancel,
            enabled = confirmationProgress >= 0.7f,
            interactionSource = cancelInteraction,
            shape = RoundedCornerShape(
                topStart = 20.dp,
                bottomStart = 20.dp,
                topEnd = cancelTopEnd,
                bottomEnd = cancelBottomEnd
            ),
            color = Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = (1f - confirmationProgress) * 36.dp.toPx()
                    scaleX = 0.8f + 0.2f * confirmationProgress
                    scaleY = 0.8f + 0.2f * confirmationProgress
                    transformOrigin = TransformOrigin(1f, 0.5f)
                    alpha = confirmationProgress.coerceIn(0f, 1f)
                }
                .bounceScale(0.95f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.cancel),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Delete Button
        Surface(
            onClick = onConfirm,
            enabled = confirmationProgress >= 0.7f,
            interactionSource = confirmInteraction,
            shape = RoundedCornerShape(
                topStart = confirmTopStart,
                bottomStart = confirmBottomStart,
                topEnd = 20.dp,
                bottomEnd = 20.dp
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = -(1f - confirmationProgress) * 36.dp.toPx()
                    scaleX = 0.8f + 0.2f * confirmationProgress
                    scaleY = 0.8f + 0.2f * confirmationProgress
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    alpha = confirmationProgress.coerceIn(0f, 1f)
                }
                .bounceScale(0.95f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = confirmText,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Medium
                )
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
    isSelectionMode: Boolean = false,
    confirmationProgress: Float = 0f,
    itemCount: Int = 0,
    isRecycleBin: Boolean = false,
    isRestore: Boolean = false,
    confirmText: String = stringResource(R.string.delete),
    onCancelDelete: () -> Unit = {},
    onConfirmDelete: () -> Unit = {}
) {
    val navBarInsetPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = if (navBarInsetPadding > 0.dp) 8.dp else 24.dp
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = navBarInsetPadding + bottomMargin),
        contentAlignment = Alignment.BottomCenter
    ) {
        val defaultTopCorner by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (isSelectionMode) 12.dp else 30.dp,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = 0.75f,
                stiffness = 420f
            ),
            label = "ExpressiveNavBarDefaultTopCorner"
        )
        val topCorner = androidx.compose.ui.unit.lerp(defaultTopCorner, 28.dp, confirmationProgress.coerceIn(0f, 1f))

        // Width directly matches SelectionCountBar: 152.dp for 2 icons (Recycle Bin / Secure Folder), 296.dp for all other screens
        // When confirmation popup is active, smoothly expand width to 296.dp (matching Photos tab popup) so full text fits comfortably
        val defaultBarWidth by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (isRecycleBin) 152.dp else 296.dp,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = 0.75f,
                stiffness = 420f
            ),
            label = "ExpressiveNavBarDefaultWidth"
        )
        val barWidth = androidx.compose.ui.unit.lerp(defaultBarWidth, 296.dp, confirmationProgress.coerceIn(0f, 1f))

        Surface(
            modifier = Modifier
                .width(barWidth)
                .wrapContentHeight(),
            shape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = 30.dp, bottomEnd = 30.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Consume clicks inside the bar
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Expandable Confirmation Content (Icon & Text)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val animatedHeight = (placeable.height * confirmationProgress.coerceIn(0f, 1f)).roundToInt()
                            layout(placeable.width, animatedHeight) {
                                val yOffset = animatedHeight - placeable.height
                                placeable.placeRelative(0, yOffset)
                            }
                        }
                ) {
                    if (confirmationProgress > 0.0001f) {
                        ExpressiveDeleteConfirmationHeader(
                            confirmationProgress = confirmationProgress,
                            itemCount = itemCount,
                            isRecycleBin = isRecycleBin,
                            isRestore = isRestore
                        )
                    }
                }

                // Action Row (Height: 60dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val leftIconsModifier = Modifier.graphicsLayer {
                        translationX = -confirmationProgress * 90.dp.toPx()
                        scaleX = 1f - 0.15f * confirmationProgress
                        scaleY = 1f - 0.15f * confirmationProgress
                        alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                    }
                    val rightIconsModifier = Modifier.graphicsLayer {
                        translationX = confirmationProgress * 90.dp.toPx()
                        scaleX = 1f - 0.15f * confirmationProgress
                        scaleY = 1f - 0.15f * confirmationProgress
                        alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                    }

                    AnimatedContent(
                        targetState = items,
                        label = "ExpressiveNavBarItems",
                        transitionSpec = {
                            if (animateIcons) {
                                (fadeIn(animationSpec = tween(200)) + 
                                 scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)))
                                    .togetherWith(fadeOut(animationSpec = tween(150)))
                                    .using(SizeTransform(clip = false) { _, _ -> snap() })
                            } else {
                                fadeIn(animationSpec = snap())
                                    .togetherWith(fadeOut(animationSpec = snap()))
                                    .using(SizeTransform(clip = false) { _, _ -> snap() })
                            }
                        }
                    ) { targetItems ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            targetItems.forEachIndexed { index, screen ->
                                val isLeft = index < targetItems.size / 2
                                val iconModifier = if (confirmationProgress > 0.001f) {
                                    if (isLeft) leftIconsModifier else rightIconsModifier
                                } else Modifier

                                val selected = selectedRoute == screen.route

                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.15f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    ),
                                    label = "iconScale"
                                )

                                val indicatorBg by androidx.compose.animation.animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
                                    label = "expressiveNavIndicator"
                                )
                                val contentTint by androidx.compose.animation.animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "expressiveNavTint"
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .then(iconModifier)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(indicatorBg)
                                        .clickable(
                                            enabled = confirmationProgress == 0f,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onItemSelected(screen) }
                                        )
                                        .padding(horizontal = 14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(28.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (screen.route == "more") {
                                            MenuToCloseIcon(
                                                isClose = selected,
                                                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                    }
                                            )
                                        } else {
                                            androidx.compose.runtime.CompositionLocalProvider(
                                                LocalContentColor provides contentTint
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
                                        }
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = selected && !isSelectionMode,
                                        enter = fadeIn() + slideInHorizontally(
                                            initialOffsetX = { -15 },
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow
                                            )
                                        ) + expandHorizontally(expandFrom = Alignment.Start),
                                        exit = fadeOut() + slideOutHorizontally(
                                            targetOffsetX = { -15 }
                                        ) + shrinkHorizontally(
                                            shrinkTowards = Alignment.Start
                                        )
                                    ) {
                                        Text(
                                            text = screen.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Layer 2: Split Buttons emerging from center tailored for Expressive floating bar
                    if (confirmationProgress > 0.001f) {
                        ExpressiveDeleteConfirmationSplitButtons(
                            confirmationProgress = confirmationProgress,
                            confirmText = confirmText,
                            onCancel = onCancelDelete,
                            onConfirm = onConfirmDelete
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
            if (item.route == "more") {
                MenuToCloseIcon(
                    isClose = selected,
                    tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                )
            } else {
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
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        // Label with smooth color transition
        Text(
            text = if (item.route == "more" && selected) "Close" else item.title,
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
    isPredictiveBackTransitioning: androidx.compose.runtime.MutableState<Boolean>,
    isPredictiveBackActive: androidx.compose.runtime.MutableState<Boolean>,
    onCommit: () -> Unit
) {
    androidx.activity.compose.PredictiveBackHandler(enabled = enabled) { progress ->
        // Tab sequence order is strictly: Photos (0) -> Albums (1) -> Search (2).
        // Default tab is typically Photos (0).
        // When activeTabIndex > defaultTabIndex (e.g. from Albums/Search to Photos),
        // the current screen ALWAYS slides out to the right (+screenWidthPx) and
        // the default tab enters from the left (-screenWidthPx / 3f),
        // regardless of whether the user initiated the swipe from the left or right edge.
        val swipeDir = if (activeTabIndex > defaultTabIndex) 1f else -1f

        try {
            // Prime destination tab at initial 1/3 parallax offset and mark gesture active
            tabOffsets[defaultTabIndex].snapTo(-swipeDir * (screenWidthPx / 3f))
            tabAlphas[defaultTabIndex].snapTo(0.5f)
            isPredictiveBackActive.value = true

            progress.collect { backEvent ->
                val p = backEvent.progress

                // Android predictive back progress typically reaches ~0.35 - 0.5 upon max pull/hold.
                // Accelerating by 2.2x and applying FastOutSlowInEasing ensures that when the user
                // pulls and holds the gesture, the Photos tab is completely visible (translation 0, opacity 1)
                // and the current tab is fully slid out of view, matching Zenith's smooth behavior.
                val progressFraction = (p * 2.2f).coerceIn(0f, 1f)
                val t = androidx.compose.animation.core.FastOutSlowInEasing.transform(progressFraction)

                // 1. Current active tab: slides out in swipeDir with smooth fade
                val currentTranslation = swipeDir * screenWidthPx * t
                val currentAlpha = 1f - (t * 0.4f)
                tabOffsets[activeTabIndex].snapTo(currentTranslation)
                tabAlphas[activeTabIndex].snapTo(currentAlpha)

                // 2. Default tab (coming back screen): enters from -1/3 parallax behind to 0
                val incomingTranslation = -swipeDir * (screenWidthPx / 3f) * (1f - t)
                val incomingAlpha = 0.5f + (t * 0.5f)
                tabOffsets[defaultTabIndex].snapTo(incomingTranslation)
                tabAlphas[defaultTabIndex].snapTo(incomingAlpha)
            }

            // Gesture COMMITTED (user released finger):
            isPredictiveBackTransitioning.value = true

            val springSpec = androidx.compose.animation.core.spring<Float>(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
            )
            val fadeSpec = androidx.compose.animation.core.tween<Float>(durationMillis = 200)

            // Complete spring animation to final targets (matches Zenith's spring motion)
            kotlinx.coroutines.coroutineScope {
                launch {
                    tabOffsets[activeTabIndex].animateTo(swipeDir * screenWidthPx, springSpec)
                }
                launch {
                    tabAlphas[activeTabIndex].animateTo(0f, fadeSpec)
                }
                launch {
                    tabOffsets[defaultTabIndex].animateTo(0f, springSpec)
                }
                launch {
                    tabAlphas[defaultTabIndex].animateTo(1f, fadeSpec)
                }
            }

            // Pop back to default tab
            onCommit()
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            // Gesture CANCELLED (user dragged back to edge):
            // Spring current screen back to rest and destination screen away
            kotlinx.coroutines.coroutineScope {
                val cancelSpringSpec = androidx.compose.animation.core.spring<Float>(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                )
                launch {
                    tabOffsets[activeTabIndex].animateTo(0f, cancelSpringSpec)
                }
                launch {
                    tabAlphas[activeTabIndex].animateTo(1f, androidx.compose.animation.core.tween(150))
                }
                launch {
                    tabOffsets[defaultTabIndex].animateTo(-swipeDir * (screenWidthPx / 3f), cancelSpringSpec)
                }
                launch {
                    tabAlphas[defaultTabIndex].animateTo(0f, androidx.compose.animation.core.tween(150))
                }
            }
            // Ensure destination tab is cleanly reset off-screen
            tabOffsets[defaultTabIndex].snapTo(-swipeDir * screenWidthPx)
            tabAlphas[defaultTabIndex].snapTo(0f)
        } finally {
            isPredictiveBackActive.value = false
        }
    }
}

@Composable
fun AppNavigation(
    viewModel: MediaViewModel,
    settingsDataStore: com.prantiux.pixelgallery.data.SettingsDataStore,
    defaultTab: String,
    lastUsedTab: String,
    onTabChanged: (String) -> Unit,
    onExternalViewDismissed: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    
    // ════════════════════════════════════════════════════════════════════════════════════
    // PERMISSION GATING: Check if media permissions are granted on first composition
    // ════════════════════════════════════════════════════════════════════════════════════
    val requiredPermissions = remember { com.prantiux.pixelgallery.ui.utils.PermissionUtils.getRequiredMediaPermissions() }

    
    var permissionsGranted by remember {
        val allGranted = com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(context)

        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("ONBOARDING", "Permission check at startup: $allGranted")
        mutableStateOf(allGranted)
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val hasPerm = com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(context)
                // Only react to permission revocation here; OnboardingScreen calls onPermissionGranted
                // after both runtime media access and optional MANAGE_MEDIA step finish.
                if (!hasPerm && permissionsGranted) {
                    permissionsGranted = false
                    viewModel.setMediaPermissionsGranted(false, context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    
    var preloadStarted by remember { mutableStateOf(permissionsGranted) }
    val showGalleryShell = permissionsGranted || preloadStarted
    var hasCheckedUpdatesThisSession by rememberSaveable { mutableStateOf(false) }
    var startupUpdateRelease by remember {
        mutableStateOf<com.prantiux.pixelgallery.data.update.GitHubRelease?>(null)
    }
    val currentVersionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    LaunchedEffect(permissionsGranted) {
        // Play Store build: updates are managed by Google Play rather than GitHub APK downloads.
        if (permissionsGranted && !hasCheckedUpdatesThisSession) {
            hasCheckedUpdatesThisSession = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (showGalleryShell) {
            // Permissions granted (or preloading behind Onboarding): compose gallery UI immediately
            val albumRepository = remember { com.prantiux.pixelgallery.data.AlbumRepository(context) }
    val videoPositionDataStore = remember { com.prantiux.pixelgallery.data.VideoPositionDataStore(context) }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val isTrashSelectionMode by viewModel.isTrashSelectionMode.collectAsState()
    val anySelectionMode = isSelectionMode || isTrashSelectionMode
    val haptic = LocalHapticFeedback.current
    
    // Determine start destination once per session so changing Default Launch Tab in Settings
    // takes effect on next launch without rebuilding NavHost and popping Settings.
    val startDestination = rememberSaveable {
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
        NavItem(Screen.Photos.route, stringResource(R.string.photos), FontIcons.Home),
        NavItem(Screen.Albums.route, stringResource(R.string.albums), FontIcons.Person),
        NavItem(Screen.Search.route, stringResource(R.string.search), FontIcons.Search)
    )
    
    val selectionModeItems = listOf(
        NavItem("copy", stringResource(R.string.copy_to), FontIcons.Copy),
        NavItem("share", stringResource(R.string.share), FontIcons.Share),
        NavItem("delete", stringResource(R.string.delete), FontIcons.Delete),
        NavItem("more", "More", FontIcons.Menu)
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        AnimatedRootContent(modifier = Modifier.fillMaxSize()) {
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                val rootSharedTransitionScope = this
                CompositionLocalProvider(
                    com.prantiux.pixelgallery.ui.utils.LocalSharedTransitionScope provides rootSharedTransitionScope
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
            // Global navigation bar background - MUST be first to render behind all content
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                NavigationBarBackground(
                    backgroundColor = if (currentRoute == Screen.SecureFolder.route) {
                        androidx.compose.ui.graphics.Color.Black
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            }
            
            // Media overlay & share sheet state
            val overlayState by viewModel.overlayState.collectAsState()
            val isOverlayVisible = overlayState.isVisible
            val shareSheetState by viewModel.shareSheetState.collectAsState()
            var finalOverlayMediaItems by remember {
                mutableStateOf<List<com.prantiux.pixelgallery.model.MediaItem>>(emptyList())
            }

            val targetTabIndex = when (activeRoute) {
                Screen.Photos.route -> 0
                Screen.Albums.route -> 1
                Screen.Search.route -> 2
                else -> null
            }

            var activeTabIndex by remember { androidx.compose.runtime.mutableIntStateOf(targetTabIndex ?: 0) }
            var previousTabIndex by remember { androidx.compose.runtime.mutableIntStateOf(targetTabIndex ?: 0) }

            androidx.compose.runtime.LaunchedEffect(targetTabIndex) {
                val nextIndex = targetTabIndex ?: return@LaunchedEffect
                if (nextIndex != activeTabIndex) {
                    previousTabIndex = activeTabIndex
                    activeTabIndex = nextIndex
                }
            }

            val screenWidthPx = with(LocalDensity.current) { 
                androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.toPx() 
            }
            
            // Track tab offsets and alphas (full bleed, matching Zenith's slide and fade transitions)
            val tabOffsets = remember { List(3) { androidx.compose.animation.core.Animatable(if (it == activeTabIndex) 0f else screenWidthPx) } }
            val tabAlphas = remember { List(3) { androidx.compose.animation.core.Animatable(if (it == activeTabIndex) 1f else 0f) } }
            val isPredictiveBackTransitioning = remember { mutableStateOf(false) }
            val isPredictiveBackActive = remember { mutableStateOf(false) }
            
            val defaultTabRoute = startDestination
            
            val defaultTabIndex = when (defaultTabRoute) {
                Screen.Albums.route -> 1
                Screen.Search.route -> 2
                else -> 0
            }
            
            val isCurrentRouteTab = activeRoute == Screen.Photos.route || activeRoute == Screen.Albums.route || activeRoute == Screen.Search.route
            
            // PredictiveBackHandler has been moved into individual NavHost composables
            
            androidx.compose.runtime.LaunchedEffect(activeTabIndex) {
                if (activeTabIndex == previousTabIndex) return@LaunchedEffect
                
                // If arriving from a completed predictive back gesture, tabs are ALREADY resting in target positions!
                // Prevent snapping to -screenWidthPx which causes the blank tab leak!
                if (isPredictiveBackTransitioning.value) {
                    isPredictiveBackTransitioning.value = false
                    for (i in 0..2) {
                        if (i == activeTabIndex) {
                            tabOffsets[i].snapTo(0f)
                            tabAlphas[i].snapTo(1f)
                        } else {
                            tabOffsets[i].snapTo(screenWidthPx)
                            tabAlphas[i].snapTo(0f)
                        }
                    }
                    return@LaunchedEffect
                }
                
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
            
            // Media overlay data collection - only collect the active source when overlay is visible
            var isOverlayUsingFallbackList by remember {
                mutableStateOf(false)
            }
            if (isOverlayVisible) {
                val overlayContext = androidx.compose.ui.platform.LocalContext.current
                val isAlbumOverlay = overlayState.mediaType == "album" ||
                    overlayState.mediaType == "albums_preview" ||
                    overlayState.mediaType == "smartalbum"
                val activePreloadedAlbumId by viewModel.activeAlbumOverlayId.collectAsState()
                val hasPreloadedAlbum = isAlbumOverlay && activePreloadedAlbumId == overlayState.albumId
                val isSmartAlbumOverlay = isAlbumOverlay && SmartAlbumGenerator.isSmartAlbum(overlayState.albumId)
                var smartAlbumOverlayMedia by remember { mutableStateOf<List<com.prantiux.pixelgallery.model.MediaItem>?>(null) }

                var frozenFavoriteItems by remember(isOverlayVisible, overlayState.mediaType) {
                    mutableStateOf<List<com.prantiux.pixelgallery.model.MediaItem>?>(null)
                }

                val overlayMediaItems: List<com.prantiux.pixelgallery.model.MediaItem> = when {
                    hasPreloadedAlbum -> {
                        val cachedAlbumMedia by viewModel.activeAlbumOverlayMedia.collectAsState()
                        cachedAlbumMedia
                    }
                    isSmartAlbumOverlay -> emptyList()
                    isAlbumOverlay -> {
                        val albumOverlayFlow = remember(overlayState.albumId) {
                            viewModel.albumMediaFlow(overlayState.albumId)
                        }
                        val albumMediaForOverlay by albumOverlayFlow.collectAsState(initial = emptyList())
                        albumMediaForOverlay
                    }
                    overlayState.mediaType == "search" -> {
                        val searchQuery = overlayState.searchQuery ?: ""
                        val currentSearchState by viewModel.searchState.collectAsState()
                        val preloadedSearchResults = (currentSearchState as? com.prantiux.pixelgallery.viewmodel.SearchState.Success)
                            ?.results
                            ?.takeIf { it.query == searchQuery }
                            ?.matchedMedia
                        val searchResults = if (preloadedSearchResults != null) {
                            preloadedSearchResults
                        } else {
                            val searchOverlayFlow = remember(searchQuery) {
                                viewModel.searchMediaFlow(searchQuery)
                            }
                            val collectedSearch by searchOverlayFlow.collectAsState(initial = emptyList())
                            collectedSearch
                        }
                        remember(searchResults, overlayState.searchFilter) {
                            when (overlayState.searchFilter) {
                                "Images" -> searchResults.filter { !it.isVideo }
                                "Videos" -> searchResults.filter { it.isVideo }
                                "Albums" -> emptyList()
                                else -> searchResults
                            }
                        }
                    }
                    overlayState.mediaType == "favorites" -> {
                        val favoriteItems by viewModel.favoritesFlow.collectAsState()
                        androidx.compose.runtime.LaunchedEffect(isOverlayVisible, overlayState.mediaType, favoriteItems) {
                            val currentFrozen = frozenFavoriteItems
                            if (currentFrozen == null) {
                                if (favoriteItems.isNotEmpty()) {
                                    frozenFavoriteItems = favoriteItems
                                }
                            } else {
                                val favIdSet = favoriteItems.map { it.id }.toSet()
                                frozenFavoriteItems = currentFrozen.map { it.copy(isFavorite = it.id in favIdSet) }
                            }
                        }
                        frozenFavoriteItems ?: favoriteItems
                    }
                    overlayState.mediaType == "trash" -> {
                        val trashedItems by viewModel.trashedItems.collectAsState()
                        trashedItems
                    }
                    overlayState.mediaType == "secure" -> {
                        val secureItems by viewModel.secureMediaFlow.collectAsState()
                        secureItems
                    }
                    overlayState.mediaType == "external" -> {
                        val externalMediaItem by viewModel.externalMediaItem.collectAsState()
                        remember(externalMediaItem) { listOfNotNull(externalMediaItem) }
                    }
                    else -> {
                        val sortedMediaForOverlay by viewModel.mediaFlow.collectAsState()
                        sortedMediaForOverlay
                    }
                }

                val hiddenAlbumsForOverlay by viewModel.hiddenAlbumsFlow.collectAsState()
                val smartAlbumsRevisionForOverlay by viewModel.smartAlbumsRevision.collectAsState()
                LaunchedEffect(
                    isOverlayVisible,
                    overlayState.mediaType,
                    overlayState.albumId,
                    hasPreloadedAlbum,
                    hiddenAlbumsForOverlay,
                    smartAlbumsRevisionForOverlay
                ) {
                    if (!isOverlayVisible) return@LaunchedEffect
                    if (isSmartAlbumOverlay && !hasPreloadedAlbum) {
                        val sortedSmartMedia = withContext(Dispatchers.Default) {
                            SmartAlbumGenerator.getMediaForSmartAlbum(
                                overlayContext,
                                overlayState.albumId,
                                hiddenAlbumsForOverlay
                            ).sortedByDescending { it.dateAdded }
                        }
                        smartAlbumOverlayMedia = sortedSmartMedia
                    }
                }

                val resolvedList = if (isSmartAlbumOverlay && !hasPreloadedAlbum) {
                    smartAlbumOverlayMedia ?: emptyList()
                } else {
                    overlayMediaItems
                }
                val usingFallback = resolvedList.isEmpty() &&
                    (overlayState.mediaType == "photos" ||
                        overlayState.mediaType == "album" ||
                        overlayState.mediaType == "albums_preview" ||
                        overlayState.mediaType == "smartalbum" ||
                        overlayState.mediaType == "search" ||
                        overlayState.mediaType == "favorites") &&
                    overlayState.selectedItem != null
                isOverlayUsingFallbackList = usingFallback
                finalOverlayMediaItems = if (usingFallback) {
                    listOfNotNull(overlayState.selectedItem)
                } else {
                    resolvedList
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                ) {
                        var visitedTabIndices by rememberSaveable { mutableStateOf(setOf(defaultTabIndex)) }
                        LaunchedEffect(activeTabIndex) {
                            if (activeTabIndex !in visitedTabIndices) {
                                visitedTabIndices = visitedTabIndices + activeTabIndex
                            }
                        }

                        if (0 in visitedTabIndices) {
                        val photosZIndex = when {
                            activeTabIndex == 0 -> 2f
                            isPredictiveBackActive.value && defaultTabIndex == 0 -> 1f
                            else -> 0f
                        }
                        val photosInteractive = permissionsGranted && activeTabIndex == 0 && !isPredictiveBackActive.value
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(photosZIndex)
                                .graphicsLayer {
                                    alpha = tabAlphas[0].value
                                    translationX = tabOffsets[0].value
                                }
                                .background(MaterialTheme.colorScheme.background)
                                .pointerInput(photosInteractive) {
                                    if (!photosInteractive) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                        ) {
                            PhotosScreen(
                                viewModel = viewModel,
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                                isActiveTab = permissionsGranted && activeRoute == Screen.Photos.route
                            )
                        }
                        }

                        if (1 in visitedTabIndices) {
                        val albumsZIndex = when {
                            activeTabIndex == 1 -> 2f
                            isPredictiveBackActive.value && defaultTabIndex == 1 -> 1f
                            else -> 0f
                        }
                        val albumsInteractive = permissionsGranted && activeTabIndex == 1 && !isPredictiveBackActive.value
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(albumsZIndex)
                                .graphicsLayer {
                                    alpha = tabAlphas[1].value
                                    translationX = tabOffsets[1].value
                                }
                                .background(MaterialTheme.colorScheme.background)
                                .pointerInput(albumsInteractive) {
                                    if (!albumsInteractive) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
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
                                viewModel = viewModel,
                                isActiveTab = permissionsGranted && activeRoute == Screen.Albums.route
                            )
                        }
                        }

                        if (2 in visitedTabIndices) {
                        val searchZIndex = when {
                            activeTabIndex == 2 -> 2f
                            isPredictiveBackActive.value && defaultTabIndex == 2 -> 1f
                            else -> 0f
                        }
                        val searchInteractive = permissionsGranted && activeTabIndex == 2 && !isPredictiveBackActive.value
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(searchZIndex)
                                .graphicsLayer {
                                    alpha = tabAlphas[2].value
                                    translationX = tabOffsets[2].value
                                }
                                .background(MaterialTheme.colorScheme.background)
                                .pointerInput(searchInteractive) {
                                    if (!searchInteractive) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                }
                        ) {
                            SearchScreen(
                                viewModel = viewModel,
                                navController = navController,
                                settingsDataStore = settingsDataStore,
                                isActiveTab = permissionsGranted && activeRoute == Screen.Search.route
                            )
                        }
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
                            TabPredictiveBackHandler(
                                enabled = permissionsGranted && activeTabIndex != defaultTabIndex && !isSelectionMode,
                                activeTabIndex = activeTabIndex,
                                defaultTabIndex = defaultTabIndex,
                                screenWidthPx = screenWidthPx,
                                tabOffsets = tabOffsets,
                                tabAlphas = tabAlphas,
                                isPredictiveBackTransitioning = isPredictiveBackTransitioning,
                                isPredictiveBackActive = isPredictiveBackActive,
                                onCommit = { navController.popBackStack() }
                            )
                            Box(modifier = Modifier.fillMaxSize())
                        }

                        composable(
                            route = Screen.Albums.route
                        ) {
                            TabPredictiveBackHandler(
                                enabled = permissionsGranted && activeTabIndex != defaultTabIndex && !isSelectionMode,
                                activeTabIndex = activeTabIndex,
                                defaultTabIndex = defaultTabIndex,
                                screenWidthPx = screenWidthPx,
                                tabOffsets = tabOffsets,
                                tabAlphas = tabAlphas,
                                isPredictiveBackTransitioning = isPredictiveBackTransitioning,
                                isPredictiveBackActive = isPredictiveBackActive,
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
                            
                            val searchBackHandled = permissionsGranted && (isSearchBarActive || searchQuery.isNotEmpty()) && !isSelectionMode
                            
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
                                enabled = permissionsGranted && activeTabIndex != defaultTabIndex && !searchBackHandled && !isSelectionMode,
                                activeTabIndex = activeTabIndex,
                                defaultTabIndex = defaultTabIndex,
                                screenWidthPx = screenWidthPx,
                                tabOffsets = tabOffsets,
                                tabAlphas = tabAlphas,
                                isPredictiveBackTransitioning = isPredictiveBackTransitioning,
                                isPredictiveBackActive = isPredictiveBackActive,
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
                                onNavigateToAlbum = { albumId -> navController.navigate(Screen.AlbumDetail.createRoute(albumId)) },
                                settingsDataStore = settingsDataStore
                            )
                        }

                    composable(
                        route = Screen.Settings.route
                    ) {
                        com.prantiux.pixelgallery.ui.screens.settings.SettingsScreen(
                            viewModel = viewModel,
                            settingsDataStore = settingsDataStore,
                            onNavigateToGalleryView = { navController.navigate(Screen.GalleryViewSetting.route) },
                            onNavigateToPreviews = { navController.navigate(Screen.PreviewsSetting.route) },
                            onNavigateToViewing = { navController.navigate(Screen.ViewingSetting.route) },
                            onNavigateToHidden = { navController.navigate(Screen.HiddenAlbums.route) },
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
                        route = Screen.HiddenAlbums.route
                    ) {
                        com.prantiux.pixelgallery.ui.screens.settings.HiddenAlbumsScreen(
                            viewModel = viewModel,
                            settingsDataStore = settingsDataStore,
                            onNavigateToAlbum = { albumId -> navController.navigate(Screen.AlbumDetail.createRoute(albumId)) },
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

            androidx.compose.runtime.LaunchedEffect(isOverlayVisible, shareSheetState.isVisible) {
                com.prantiux.pixelgallery.ui.utils.GridVideoPlaybackCoordinator.setOverlayActive(
                    isOverlayVisible || shareSheetState.isVisible
                )
            }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose {
                    com.prantiux.pixelgallery.ui.utils.GridVideoPlaybackCoordinator.setOverlayActive(false)
                }
            }

            if (isOverlayVisible || shareSheetState.isVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(99f)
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

            val usePhotosHeroTransition = com.prantiux.pixelgallery.ui.utils.isGridHeroOverlay(overlayState)

            Box(modifier = Modifier.fillMaxSize().zIndex(100f)) {
                AnimatedVisibility(
                    visible = isOverlayVisible,
                    enter = if (usePhotosHeroTransition) {
                        fadeIn(animationSpec = tween(durationMillis = 240))
                    } else {
                        fadeIn(
                            animationSpec = tween(
                                durationMillis = 240,
                                easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
                            )
                        ) + scaleIn(
                            initialScale = 0.92f,
                            animationSpec = tween(
                                durationMillis = 260,
                                easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
                            )
                        )
                    },
                    exit = if (usePhotosHeroTransition) {
                        fadeOut(animationSpec = tween(durationMillis = 300))
                    } else {
                        fadeOut(
                            animationSpec = tween(
                                durationMillis = 180,
                                easing = FastOutLinearInEasing
                            )
                        ) + scaleOut(
                            targetScale = 0.94f,
                            animationSpec = tween(
                                durationMillis = 180,
                                easing = FastOutLinearInEasing
                            )
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    com.prantiux.pixelgallery.ui.overlay.MediaOverlay(
                        viewModel = viewModel,
                        overlayState = overlayState,
                        mediaItems = finalOverlayMediaItems,
                        settingsDataStore = settingsDataStore,
                        videoPositionDataStore = videoPositionDataStore,
                        onDismiss = {
                            val wasExternal = overlayState.mediaType == "external"
                            viewModel.hideMediaOverlay(suppressHeroClose = viewModel.overlayState.value.suppressHeroClose)
                            if (wasExternal) {
                                onExternalViewDismissed()
                            }
                        },
                        isFallbackList = isOverlayUsingFallbackList,
                        sharedTransitionScope = rootSharedTransitionScope,
                        animatedVisibilityScope = this,
                        isShareSheetVisible = shareSheetState.isVisible
                    )
                }

                AnimatedVisibility(
                    visible = shareSheetState.isVisible,
                    enter = if (shareSheetState.fromOverlay) {
                        fadeIn(animationSpec = tween(220))
                    } else {
                        slideInVertically(
                            initialOffsetY = { it / 6 },
                            animationSpec = tween(260)
                        ) + fadeIn(animationSpec = tween(220))
                    },
                    exit = if (shareSheetState.fromOverlay) {
                        fadeOut(animationSpec = tween(190))
                    } else {
                        slideOutVertically(
                            targetOffsetY = { it / 6 },
                            animationSpec = tween(220)
                        ) + fadeOut(animationSpec = tween(180))
                    },
                    modifier = Modifier.fillMaxSize().zIndex(110f)
                ) {
                    com.prantiux.pixelgallery.ui.screens.ShareScreen(
                        shareState = shareSheetState,
                        onDismiss = { viewModel.dismissShareSheet() },
                        onOpenEdit = { item ->
                            val intent = android.content.Intent(
                                context,
                                com.prantiux.pixelgallery.ui.screens.edit.editor.EditActivity::class.java
                            ).apply {
                                data = item.uri
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val options = androidx.core.app.ActivityOptionsCompat.makeCustomAnimation(
                                context,
                                com.prantiux.pixelgallery.R.anim.editor_enter,
                                com.prantiux.pixelgallery.R.anim.gallery_exit
                            )
                            com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                            context.startActivity(intent, options.toBundle())
                            viewModel.dismissShareSheet()
                        },
                        sharedTransitionScope = rootSharedTransitionScope,
                        animatedVisibilityScope = this
                    )
                }
            }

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
            var showSetupRequiredDialog by remember { mutableStateOf(false) }
            val secureMediaRepository = remember { com.prantiux.pixelgallery.data.SecureMediaRepository(context) }

            com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog(
                visible = showSetupRequiredDialog,
                title = "Set up Secure Folder?",
                subtitle = "Set up your offline encrypted vault before moving photos and videos into Secure Folder.",
                confirmText = "Set up now",
                iconUnicode = FontIcons.Lock,
                iconTint = MaterialTheme.colorScheme.primary,
                onConfirm = {
                    showSetupRequiredDialog = false
                    viewModel.exitSelectionMode()
                    navController.navigate(Screen.SecureFolderSetup.route) {
                        launchSingleTop = true
                    }
                },
                onDismiss = { showSetupRequiredDialog = false }
            )
            
            val showNavBar = !shareSheetState.isVisible && ((!isOverlayVisible && isTabRoute) || anySelectionMode)
            val effectiveShowNavBar = showNavBar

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
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    )
                },
                label = "navBarAnimation"
            )

            // Non-bouncy background progress with synced show/hide timing
            val navBarBgProgress by animateFloatAsState(
                targetValue = if (effectiveShowNavBar) 1f else 0f,
                animationSpec = if (effectiveShowNavBar) {
                    androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                    )
                } else {
                    androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    )
                },
                label = "navBarBgAnimation"
            )
            
            val themeWrapper: @Composable (@Composable () -> Unit) -> Unit = { content ->
                if (currentRoute == Screen.SecureFolder.route) {
                    com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme(darkTheme = true, amoledMode = true) {
                        content()
                    }
                } else {
                    content()
                }
            }
            
            // ALWAYS in composition to prevent jank, hidden via navBarAnimProgress (translationY)
            themeWrapper {
                // Get system navigation bar inset ignoring visibility so overlay bars toggling never shifts layout
                val navBarInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                val bottomPadding = if (navBarInset > 0.dp) 8.dp else 24.dp
                
                val selectedItems by viewModel.selectedItems.collectAsState()
                val selectedTrashItems by viewModel.selectedTrashItems.collectAsState()
                val context = androidx.compose.ui.platform.LocalContext.current
                val view = LocalView.current
                var showMoreMenu by remember { mutableStateOf(false) }
                LaunchedEffect(anySelectionMode) {
                    if (!anySelectionMode) {
                        showMoreMenu = false
                    }
                }

                val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()
                val isRestoreConfirmationActive by viewModel.isRestoreConfirmationActive.collectAsState()
                val showCustomTrashDialog by viewModel.showCustomTrashDialog.collectAsState()
                val showCustomDeleteDialog by viewModel.showCustomDeleteDialog.collectAsState()
                val showCustomRestoreDialog by viewModel.showCustomRestoreDialog.collectAsState()

                val isConfirmingDelete = (anySelectionMode && isDeleteConfirmationActive) ||
                        (anySelectionMode && (showCustomTrashDialog || showCustomDeleteDialog))

                val isConfirmingRestore = (anySelectionMode && isRestoreConfirmationActive) ||
                        (anySelectionMode && showCustomRestoreDialog)

                val isConfirmingAction = isConfirmingDelete || isConfirmingRestore

                val confirmationProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (isConfirmingAction) 1f else 0f,
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 420f),
                    label = "navConfirmationProgress"
                )

                val isRecycleBin = currentRoute == Screen.RecycleBin.route
                val isSecureFolder = currentRoute == Screen.SecureFolder.route
                val confirmationItemCount = if (isRecycleBin) selectedTrashItems.size else selectedItems.size
                val confirmButtonText = if (isConfirmingRestore) stringResource(R.string.restore) else stringResource(R.string.delete)

                val onCancelAction: () -> Unit = {
                    showMoreMenu = false
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    viewModel.setDeleteConfirmationActive(false)
                    viewModel.setRestoreConfirmationActive(false)
                    if (showCustomTrashDialog) {
                        viewModel.cancelCustomTrash()
                    }
                    if (showCustomDeleteDialog) {
                        viewModel.cancelCustomDelete()
                    }
                    if (showCustomRestoreDialog) {
                        viewModel.cancelCustomRestore()
                    }
                }

                val onConfirmAction: () -> Unit = {
                    showMoreMenu = false
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    viewModel.setDeleteConfirmationActive(false)
                    viewModel.setRestoreConfirmationActive(false)
                    if (isConfirmingRestore) {
                        if (showCustomRestoreDialog) {
                            viewModel.confirmCustomRestore(context)
                        } else {
                            viewModel.restoreSelectedTrashItems(context, skipConfirmation = true)
                        }
                    } else {
                        when {
                            isRecycleBin -> {
                                viewModel.deleteSelectedTrashItems(context, skipConfirmation = true)
                            }
                            isSecureFolder -> {
                                viewModel.deleteSelectedSecureItems(context)
                            }
                            else -> {
                                if (showCustomTrashDialog) {
                                    viewModel.confirmCustomTrash(context)
                                } else {
                                    viewModel.deleteSelectedItems(context, skipConfirmation = true)
                                }
                            }
                        }
                    }
                }

                BackHandler(enabled = anySelectionMode && isConfirmingAction) {
                    onCancelAction()
                }
                
                // Theme-aware gradient color
                val gradientColor = androidx.compose.material3.MaterialTheme.colorScheme.surface

                // Gradient background behind navigation bar
                // Keep synced in composition with navBarBgProgress (smooth alpha only, no bounce)
                // Solid color from system nav to bottom 50% height, then smooth gradient to transparent
                // Extended to go slightly above the app navigation bar
                if (navBarBgProgress > 0.001f) {
                    val navBarHeight = if (navBarStyle == com.prantiux.pixelgallery.data.NavBarStyle.STANDARD_BOTTOM_BAR) {
                        80.dp
                    } else {
                        72.dp
                    }
                    val extendedHeight = navBarInset + navBarHeight + bottomPadding + 14.dp // Extension above
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val totalHeightPx = with(density) { extendedHeight.toPx() }
                    
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(extendedHeight)
                            .zIndex(55f)
                            .graphicsLayer {
                                alpha = navBarBgProgress // Sync timing with navbar without bouncing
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
                }

                if (!isOverlayVisible) {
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

                // Scrim overlay behind navbar when delete or restore confirmation is active
                if (confirmationProgress > 0.001f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(84f)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f * confirmationProgress))
                            .clickable(
                                enabled = isConfirmingAction,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onCancelAction
                            )
                    )
                }

                // Render the navbar based on selected style
                val navBarItems = if (anySelectionMode) {
                    if (currentRoute == Screen.RecycleBin.route) {
                        listOf(
                            NavItem("restore", stringResource(R.string.restore), FontIcons.Refresh),
                            NavItem("delete", stringResource(R.string.permanently_delete), FontIcons.DeleteForever)
                        )
                    } else if (currentRoute == Screen.SecureFolder.route) {
                        listOf(
                            NavItem("remove_secure", stringResource(R.string.move), FontIcons.Refresh),
                            NavItem("delete", stringResource(R.string.permanently_delete), FontIcons.DeleteForever)
                        )
                    } else if (currentRoute == Screen.Favorites.route) {
                        listOf(
                            NavItem("unfavorite", stringResource(R.string.remove), FontIcons.Favorite),
                            NavItem("share", stringResource(R.string.share), FontIcons.Share),
                            NavItem("delete", stringResource(R.string.delete), FontIcons.Delete),
                            NavItem("more", "More", FontIcons.Menu)
                        )
                    } else {
                        listOf(
                            NavItem("copy", stringResource(R.string.copy_to), FontIcons.Copy),
                            NavItem("share", stringResource(R.string.share), FontIcons.Share),
                            NavItem("delete", stringResource(R.string.delete), FontIcons.Delete),
                            NavItem("more", "More", FontIcons.Menu)
                        )
                    }
                } else {
                    bottomNavItems
                }

                val handleSelectionAction: (NavItem) -> Unit = { item ->
                    when (item.route) {
                        "copy" -> {
                            showMoreMenu = false
                            if (currentRoute == Screen.SecureFolder.route) {
                                android.widget.Toast.makeText(context, "Copy not supported for secure items yet", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.showCopyToAlbumDialog(selectedItems.toList())
                            }
                        }
                        "share" -> {
                            showMoreMenu = false
                            if (currentRoute != Screen.SecureFolder.route) {
                                viewModel.shareSelectedItems(context)
                            }
                        }
                        "delete" -> {
                            showMoreMenu = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setDeleteConfirmationActive(true)
                        }
                        "unfavorite" -> {
                            showMoreMenu = false
                            viewModel.removeSelectedFromFavorites()
                        }
                        "restore" -> {
                            showMoreMenu = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setRestoreConfirmationActive(true)
                        }
                        "remove_secure" -> {
                            showMoreMenu = false
                            viewModel.removeSelectedFromSecureFolder(context)
                        }
                        "more" -> { showMoreMenu = !showMoreMenu }
                    }
                }

                var lastSearchTabTapMs by remember { mutableStateOf(0L) }
                val handleTabNavigation: (NavItem) -> Unit = { item ->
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
                            val now = android.os.SystemClock.uptimeMillis()
                            val isDoubleTap = (now - lastSearchTabTapMs) <= 450L
                            lastSearchTabTapMs = now
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (activeRoute != Screen.Search.route) {
                                navController.navigate(Screen.Search.route) {
                                    launchSingleTop = true
                                    restoreState = true
                                    popUpTo(startDestination) { saveState = true }
                                }
                                if (isDoubleTap) {
                                    viewModel.activateSearchBarAndFocus()
                                }
                            } else {
                                // Re-tapping active Search tab activates the search input immediately
                                viewModel.activateSearchBarAndFocus()
                            }
                        }
                    }
                }

                if (navBarStyle == com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING) {
                    ExpressiveStyleFloatingNavBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .zIndex(85f)
                            .graphicsLayer {
                                translationY = (1f - navBarAnimProgress) * 200f
                                alpha = navBarAnimProgress
                            },
                        items = navBarItems,
                        selectedRoute = if (showMoreMenu) "more" else activeRoute,
                        animateIcons = navBarAnimProgress > 0.1f,
                        isSelectionMode = anySelectionMode,
                        confirmationProgress = confirmationProgress,
                        itemCount = confirmationItemCount,
                        isRecycleBin = isRecycleBin || isSecureFolder,
                        isRestore = isConfirmingRestore,
                        confirmText = confirmButtonText,
                        onCancelDelete = onCancelAction,
                        onConfirmDelete = onConfirmAction,
                        onItemSelected = { item ->
                            if (anySelectionMode || item.route == "more") {
                                handleSelectionAction(item)
                            } else {
                                handleTabNavigation(item)
                            }
                        }
                    )
                } else if (navBarStyle == com.prantiux.pixelgallery.data.NavBarStyle.STANDARD_BOTTOM_BAR) {
                    StandardBottomNavBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .zIndex(85f)
                            .graphicsLayer {
                                translationY = (1f - navBarAnimProgress) * 200f
                                alpha = navBarAnimProgress
                            },
                        items = navBarItems,
                        selectedRoute = if (showMoreMenu) "more" else activeRoute,
                        animateIcons = navBarAnimProgress > 0.1f,
                        isSelectionMode = anySelectionMode,
                        confirmationProgress = confirmationProgress,
                        itemCount = confirmationItemCount,
                        isRecycleBin = isRecycleBin || isSecureFolder,
                        isRestore = isConfirmingRestore,
                        confirmText = confirmButtonText,
                        onCancelDelete = onCancelAction,
                        onConfirmDelete = onConfirmAction,
                        onItemSelected = { item ->
                            if (anySelectionMode || item.route == "more") {
                                handleSelectionAction(item)
                            } else {
                                handleTabNavigation(item)
                            }
                        }
                    )
                } else {
                    PixelStyleFloatingNavBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .zIndex(85f)
                            .graphicsLayer {
                                translationY = (1f - navBarAnimProgress) * 200f
                                alpha = navBarAnimProgress
                            },
                        isSelectionMode = anySelectionMode,
                        items = navBarItems,
                        selectedRoute = if (showMoreMenu) "more" else activeRoute,
                        animateIcons = navBarAnimProgress > 0.1f,
                        confirmationProgress = confirmationProgress,
                        itemCount = confirmationItemCount,
                        isRecycleBin = isRecycleBin || isSecureFolder,
                        isRestore = isConfirmingRestore,
                        confirmText = confirmButtonText,
                        onCancelDelete = onCancelAction,
                        onConfirmDelete = onConfirmAction,
                        onItemSelected = { item ->
                            if (anySelectionMode || item.route == "more") {
                                handleSelectionAction(item)
                            } else {
                                handleTabNavigation(item)
                            }
                        }
                    )
                }
                
                // Expressive Quick Action Tiles for selection mode
                val currentAlbumId = remember(navBackStackEntry) {
                    navBackStackEntry?.arguments?.getString("albumId")
                }
                val isInSmartAlbum = currentAlbumId?.let { 
                    SmartAlbumGenerator.isSmartAlbum(it) 
                } ?: false

                val unifiedTileBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                val unifiedTileFg = MaterialTheme.colorScheme.onPrimaryContainer
                var singleSelectedMedia by remember { mutableStateOf<com.prantiux.pixelgallery.model.MediaItem?>(null) }
                LaunchedEffect(anySelectionMode, selectedItems, currentRoute) {
                    if (anySelectionMode && selectedItems.size == 1 &&
                        currentRoute != Screen.SecureFolder.route &&
                        currentRoute != Screen.RecycleBin.route
                    ) {
                        singleSelectedMedia = viewModel.getMediaItemById(selectedItems.first())
                    } else {
                        singleSelectedMedia = null
                    }
                }
                val selectionWallpaperTitle = stringResource(R.string.set_as_wallpaper)

                val selectionMoreActions = remember(
                    currentRoute,
                    isInSmartAlbum,
                    selectedItems,
                    singleSelectedMedia,
                    isSecureFolderSetup,
                    unifiedTileBg,
                    unifiedTileFg,
                    selectionWallpaperTitle
                ) {
                    buildList {
                        if (currentRoute != Screen.SecureFolder.route) {
                            add(
                                QuickActionTileItem(
                                    id = "move_to_album",
                                    title = "Move to album",
                                    iconUnicode = FontIcons.Move,
                                    containerColor = unifiedTileBg,
                                    contentColor = unifiedTileFg,
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.showMoveToAlbumDialog(selectedItems.toList())
                                    }
                                )
                            )
                        }
                        if (singleSelectedMedia != null && !singleSelectedMedia!!.isVideo &&
                            currentRoute != Screen.SecureFolder.route &&
                            currentRoute != Screen.RecycleBin.route
                        ) {
                            val targetMedia = singleSelectedMedia!!
                            add(
                                QuickActionTileItem(
                                    id = "set_as_wallpaper",
                                    title = selectionWallpaperTitle,
                                    iconUnicode = FontIcons.Wallpaper,
                                    containerColor = unifiedTileBg,
                                    contentColor = unifiedTileFg,
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.openWallpaperSetter(
                                            context = context,
                                            uri = targetMedia.uri,
                                            mimeType = targetMedia.mimeType
                                        )
                                    }
                                )
                            )
                        }
                        add(
                            QuickActionTileItem(
                                id = "secure_folder",
                                title = if (currentRoute == Screen.SecureFolder.route) "Move out" else "Move to Secure Folder",
                                iconUnicode = if (currentRoute == Screen.SecureFolder.route) FontIcons.Restore else FontIcons.Lock,
                                containerColor = unifiedTileBg,
                                contentColor = unifiedTileFg,
                                onClick = {
                                    showMoreMenu = false
                                    if (currentRoute == Screen.SecureFolder.route) {
                                        viewModel.removeSelectedFromSecureFolder(context)
                                    } else {
                                        if (!isSecureFolderSetup) {
                                            showSetupRequiredDialog = true
                                        } else {
                                            val activePin = com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionPin()
                                            viewModel.moveSelectedToSecureFolder(context, secureMediaRepository, activePin) { success ->
                                                com.prantiux.pixelgallery.data.SecureVaultCrypto.zeroChars(activePin)
                                                if (!success) {
                                                    viewModel.showOperationFeedback("Couldn't move items to Secure Folder", isError = true)
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        )
                        if (isInSmartAlbum) {
                            add(
                                QuickActionTileItem(
                                    id = "hide_from_label",
                                    title = "Hide from label",
                                    iconUnicode = FontIcons.VisibilityOff,
                                    containerColor = unifiedTileBg,
                                    contentColor = unifiedTileFg,
                                    onClick = {
                                        showMoreMenu = false
                                        currentAlbumId?.let { albumId ->
                                            viewModel.hideSelectedFromSmartAlbum(context, albumId)
                                        }
                                    }
                                )
                            )
                        }
                    }
                }

                val tilesBottomPadding = when (navBarStyle) {
                    com.prantiux.pixelgallery.data.NavBarStyle.STANDARD_BOTTOM_BAR -> navBarInset + 80.dp + 12.dp
                    com.prantiux.pixelgallery.data.NavBarStyle.PIXEL_FLOATING -> navBarInset + bottomPadding + 72.dp + 12.dp
                    else -> navBarInset + bottomPadding + 68.dp + 12.dp
                }

                val tilesContainerModifier = when (navBarStyle) {
                    com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING -> {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = tilesBottomPadding)
                            .width(296.dp)
                    }
                    com.prantiux.pixelgallery.data.NavBarStyle.PIXEL_FLOATING -> {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = tilesBottomPadding)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    }
                    else -> { // STANDARD_BOTTOM_BAR
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = tilesBottomPadding)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    }
                }

                ExpressiveQuickActionTiles(
                    visible = anySelectionMode && showMoreMenu && !isConfirmingAction,
                    actions = selectionMoreActions,
                    onDismiss = { showMoreMenu = false },
                    containerModifier = tilesContainerModifier,
                    view = view
                )
            }

            val albumVisibilityFeedback by viewModel.albumVisibilityFeedback.collectAsState()
            val smartLabelVisibilityFeedback by viewModel.smartLabelVisibilityFeedback.collectAsState()
            val operationFeedback by viewModel.operationFeedback.collectAsState()
            val feedbackBottomPadding = when {
                anySelectionMode -> com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding() + 68.dp
                effectiveShowNavBar -> com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding() + 8.dp
                else -> WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp
            }
            com.prantiux.pixelgallery.ui.components.AlbumVisibilityFeedbackHost(
                feedback = albumVisibilityFeedback,
                bottomPadding = feedbackBottomPadding,
                canOpenHiddenAlbums = activeRoute != Screen.HiddenAlbums.route,
                onOpenHiddenAlbums = {
                    navController.navigate(Screen.HiddenAlbums.route) {
                        launchSingleTop = true
                    }
                },
                onUndo = { item ->
                    viewModel.setAlbumHidden(
                        albumId = item.albumId,
                        hidden = !item.isHidden,
                        albumName = item.albumName
                    )
                },
                onDismiss = { viewModel.dismissAlbumVisibilityFeedback() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(60f)
            )
            com.prantiux.pixelgallery.ui.components.SmartLabelVisibilityFeedbackHost(
                feedback = smartLabelVisibilityFeedback,
                bottomPadding = feedbackBottomPadding,
                onUndo = { item ->
                    viewModel.undoSmartLabelRemoval(item)
                },
                onDismiss = { viewModel.dismissSmartLabelVisibilityFeedback() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(61f)
            )
            com.prantiux.pixelgallery.ui.components.OperationFeedbackHost(
                feedback = operationFeedback,
                bottomPadding = feedbackBottomPadding,
                onUndo = { payload ->
                    viewModel.undoOperationFeedback(context, payload)
                },
                onDismiss = { viewModel.dismissOperationFeedback() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(62f)
            )
                }
            }
        }
    }
}
        }

        AnimatedVisibility(
            visible = !permissionsGranted,
            enter = EnterTransition.None,
            exit = fadeOut(animationSpec = tween(220)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(100f)
        ) {
            OnboardingScreen(
                onMediaAccessPreload = {
                    preloadStarted = true
                    viewModel.setMediaPermissionsGranted(true, context)
                },
                onPermissionGranted = {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("ONBOARDING", "Permission granted from OnboardingScreen, proceeding to gallery")
                    viewModel.setMediaPermissionsGranted(true, context)
                    permissionsGranted = true
                }
            )
        }

        if (permissionsGranted) {
            val wallpaperRequest by viewModel.wallpaperPreviewRequest.collectAsState()
            wallpaperRequest?.let { request ->
                com.prantiux.pixelgallery.ui.components.WallpaperPreviewSheet(
                    uri = request.uri,
                    mimeType = request.mimeType,
                    onDismiss = { viewModel.dismissWallpaperPreview() },
                    onApplied = { targetLabel ->
                        viewModel.showOperationFeedback(
                            title = "Wallpaper updated",
                            subtitle = "Applied to $targetLabel"
                        )
                    },
                    onError = { message ->
                        viewModel.showOperationFeedback(
                            title = message,
                            isError = true
                        )
                    }
                )
            }
            startupUpdateRelease?.let { release ->
                com.prantiux.pixelgallery.ui.components.UpdateBottomSheet(
                    release = release,
                    currentVersion = currentVersionName,
                    onDismiss = { startupUpdateRelease = null }
                )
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
    animateIcons: Boolean = true,
    isSelectionMode: Boolean = false,
    confirmationProgress: Float = 0f,
    itemCount: Int = 0,
    isRecycleBin: Boolean = false,
    isRestore: Boolean = false,
    confirmText: String = stringResource(R.string.delete),
    onCancelDelete: () -> Unit = {},
    onConfirmDelete: () -> Unit = {}
) {
    val barTopCornerRadius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (confirmationProgress > 0.01f) 28.dp else 0.dp,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.75f,
            stiffness = 420f
        ),
        label = "StandardNavBarTopCorner"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(
            topStart = barTopCornerRadius,
            topEnd = barTopCornerRadius,
            bottomStart = 0.dp,
            bottomEnd = 0.dp
        ),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Consume clicks inside the bar
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Expandable Confirmation Content (Icon & Text)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val animatedHeight = (placeable.height * confirmationProgress.coerceIn(0f, 1f)).roundToInt()
                        layout(placeable.width, animatedHeight) {
                            val yOffset = animatedHeight - placeable.height
                            placeable.placeRelative(0, yOffset)
                        }
                    }
            ) {
                if (confirmationProgress > 0.0001f) {
                    DeleteConfirmationHeaderContent(
                        confirmationProgress = confirmationProgress,
                        itemCount = itemCount,
                        isRecycleBin = isRecycleBin,
                        isRestore = isRestore
                    )
                }
            }

            // Bottom Action Row (Height: 80dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                contentAlignment = Alignment.Center
            ) {
                val leftIconsModifier = Modifier.graphicsLayer {
                    translationX = -confirmationProgress * 90.dp.toPx()
                    scaleX = 1f - 0.15f * confirmationProgress
                    scaleY = 1f - 0.15f * confirmationProgress
                    alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                }
                val rightIconsModifier = Modifier.graphicsLayer {
                    translationX = confirmationProgress * 90.dp.toPx()
                    scaleX = 1f - 0.15f * confirmationProgress
                    scaleY = 1f - 0.15f * confirmationProgress
                    alpha = (1f - confirmationProgress * 1.8f).coerceIn(0f, 1f)
                }

                AnimatedContent(
                    targetState = items,
                    label = "StandardNavBarItems",
                    transitionSpec = {
                        if (animateIcons) {
                            (fadeIn(animationSpec = tween(200)) + 
                             slideInVertically(initialOffsetY = { 20 }, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)))
                                .togetherWith(fadeOut(animationSpec = tween(150)) + slideOutVertically(targetOffsetY = { -20 }, animationSpec = tween(150)))
                                .using(SizeTransform(clip = false) { _, _ -> snap() })
                        } else {
                            fadeIn(animationSpec = snap())
                                .togetherWith(fadeOut(animationSpec = snap()))
                                .using(SizeTransform(clip = false) { _, _ -> snap() })
                        }
                    }
                ) { targetItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        targetItems.forEachIndexed { index, item ->
                            val isLeft = index < targetItems.size / 2
                            val iconModifier = if (confirmationProgress > 0.001f) {
                                if (isLeft) leftIconsModifier else rightIconsModifier
                            } else Modifier

                            val selected = selectedRoute == item.route
                            NavigationBarItem(
                                icon = {
                                    if (item.route == "more") {
                                        MenuToCloseIcon(
                                            isClose = selected,
                                            tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else {
                                        com.prantiux.pixelgallery.ui.icons.FontIcon(
                                            unicode = item.iconUnicode.ifEmpty { com.prantiux.pixelgallery.ui.icons.FontIcons.Home },
                                            contentDescription = item.title,
                                            size = 24.sp,
                                            filled = selected
                                        )
                                    }
                                },
                                label = { Text(if (item.route == "more" && selected) "Close" else item.title) },
                                selected = selected,
                                onClick = {
                                    if (confirmationProgress == 0f) {
                                        onItemSelected(item)
                                    }
                                },
                                modifier = iconModifier
                            )
                        }
                    }
                }

                // Layer 2: Split Buttons emerging from center
                if (confirmationProgress > 0.001f) {
                    DeleteConfirmationSplitButtons(
                        confirmationProgress = confirmationProgress,
                        confirmText = confirmText,
                        onCancel = onCancelDelete,
                        onConfirm = onConfirmDelete
                    )
                }
            }
        }
    }
}
