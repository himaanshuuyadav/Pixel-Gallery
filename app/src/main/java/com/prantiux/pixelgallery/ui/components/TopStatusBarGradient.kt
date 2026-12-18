package com.prantiux.pixelgallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopStatusBarGradient(
    modifier: Modifier = Modifier
) {
    val gradientColor = androidx.compose.material3.MaterialTheme.colorScheme.surface

    val statusBarInset = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val topExtendedHeight = statusBarInset + 40.dp
    val density = LocalDensity.current
    val topTotalHeightPx = with(density) { topExtendedHeight.toPx() }
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(topExtendedHeight)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        gradientColor,
                        gradientColor.copy(alpha = 0.95f),
                        gradientColor.copy(alpha = 0.75f),
                        gradientColor.copy(alpha = 0.45f),
                        gradientColor.copy(alpha = 0.2f),
                        gradientColor.copy(alpha = 0.05f),
                        gradientColor.copy(alpha = 0f)
                    ),
                    startY = 0f,
                    endY = topTotalHeightPx
                )
            )
    )
}
