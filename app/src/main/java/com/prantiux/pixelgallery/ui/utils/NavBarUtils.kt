package com.prantiux.pixelgallery.ui.utils

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.prantiux.pixelgallery.data.NavBarStyle
import com.prantiux.pixelgallery.data.SettingsDataStore

/**
 * Calculate the total bottom padding required to place UI elements exactly 16dp
 * above the active navigation bar, ensuring a consistent gap across all 3 styles.
 */
@Composable
fun calculateNavBarPadding(): Dp {
    val context = LocalContext.current
    val settingsDataStore = remember(context) { SettingsDataStore(context) }
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(initial = NavBarStyle.EXPRESSIVE_FLOATING)
    
    val density = LocalDensity.current
    val navBarInsetPadding = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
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
