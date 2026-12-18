package com.prantiux.pixelgallery.ui.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.prantiux.pixelgallery.data.NavBarStyle
import com.prantiux.pixelgallery.data.SettingsDataStore

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Updates status bar color and light/dark status bar icon contrast.
 * Composites semi-transparent header colors over [MaterialTheme.colorScheme.surface]
 * before computing luminance, and supports disabling updates on inactive tabs.
 */
@Composable
fun SetStatusBarColor(color: Color, enabled: Boolean = true) {
    if (!enabled) return
    val view = LocalView.current
    val surfaceColor = MaterialTheme.colorScheme.surface

    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        val effectiveColor = if (color.alpha < 1f) color.compositeOver(surfaceColor) else color
        val colorArgb = effectiveColor.toArgb()

        @Suppress("DEPRECATION")
        window.statusBarColor = color.toArgb()

        val isLightStatusBar = ColorUtils.calculateLuminance(colorArgb) > 0.55
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = isLightStatusBar
    }
}

/**
 * Calculate the total bottom padding required to place UI elements exactly 16dp
 * above the active navigation bar, ensuring a consistent gap across all 3 styles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun calculateNavBarPadding(): Dp {
    val context = LocalContext.current
    val settingsDataStore = remember(context) { SettingsDataStore(context) }
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(initial = NavBarStyle.EXPRESSIVE_FLOATING)
    
    val density = LocalDensity.current
    val navBarInsetPadding = with(density) {
        WindowInsets.navigationBarsIgnoringVisibility.getBottom(density).toDp()
    }
    
    val bottomMargin = if (navBarInsetPadding > 0.dp) 8.dp else 24.dp
    
    val navBarTopPosition = when (navBarStyle) {
        NavBarStyle.PIXEL_FLOATING -> {
            // 72dp pill + inset + margin
            72.dp + navBarInsetPadding + bottomMargin
        }
        NavBarStyle.EXPRESSIVE_FLOATING -> {
            // 60dp pill + inset + margin
            // Subtract 8dp because HorizontalFloatingToolbar seems to have an internal visual margin
            // making it sit lower, or we just need it tighter to match the Pixel bar's visual gap
            60.dp + navBarInsetPadding + bottomMargin - 8.dp
        }
        NavBarStyle.STANDARD_BOTTOM_BAR -> {
            // Material3 NavigationBar is 80dp tall + system nav bar
            80.dp + navBarInsetPadding
        }
    }
    
    // Add exact 8dp gap above the navigation bar (matching original Pixel style gap)
    return navBarTopPosition + 8.dp
}

/**
 * Calculate bottom padding for selection bars on sub-pages where the main navigation bar is hidden.
 * Ensures the selection bar floats neatly above the system navigation bar with 16dp spacing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun calculateSubPageNavBarPadding(): Dp {
    val density = LocalDensity.current
    val navBarInsetPadding = with(density) {
        WindowInsets.navigationBarsIgnoringVisibility.getBottom(density).toDp()
    }
    return navBarInsetPadding + 16.dp
}
