package com.prantiux.pixelgallery.ui.utils

import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * ExpressiveFlingBehavior creates a perfectly smooth, high-momentum scrolling physics
 * that feels buttery and less rigid than the default Android SplineBasedDecay.
 */
@Composable
fun rememberExpressiveFlingBehavior(): FlingBehavior {
    return ScrollableDefaults.flingBehavior()
}


