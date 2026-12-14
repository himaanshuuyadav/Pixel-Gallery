@file:OptIn(ExperimentalMaterial3Api::class)

package com.prantiux.pixelgallery.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.NavBarStyle
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons

/**
 * Selection Count Bar - Reusable Component
 * 
 * A bar that slides up from the bottom when selection mode is active.
 * Shows the number of selected items and provides a cancel button to clear selection.
 * 
 * Features:
 * - Smooth spring animations
 * - Animated appearance from bottom with slide and fade
 * - Width and shape dynamically matches the active NavBarStyle
 * - Selected count on the left
 * - Cancel button on the right
 * 
 * Usage:
 * ```
 * SelectionCountBar(
 *     isVisible = isSelectionMode,
 *     selectedCount = selectedItems.size,
 *     navBarStyle = navBarStyle,
 *     onCancelSelection = { viewModel.exitSelectionMode() },
 *     view = view
 * )
 * ```
 */
@Composable
fun SelectionCountBar(
    isVisible: Boolean,
    selectedCount: Int,
    navBarStyle: NavBarStyle,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit = {},
    modifier: Modifier = Modifier,
    successMessage: String? = null,
    isRecycleBin: Boolean = false,
    isSecureFolder: Boolean = false,
    view: View? = null
) {
    // Animated visibility with custom enter/exit transitions - slides up from bottom
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            initialOffsetY = { it }, // Slide up from bottom
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        ) + fadeIn(
            animationSpec = tween(300, easing = FastOutSlowInEasing)
        ) + expandHorizontally(
            expandFrom = Alignment.CenterHorizontally,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { it }, // Slide down to bottom
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ) + fadeOut(
            animationSpec = tween(200, easing = FastOutLinearInEasing)
        ) + shrinkHorizontally(
            shrinkTowards = Alignment.CenterHorizontally,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ),
        modifier = modifier
    ) {
        SelectionCountBarContent(
            selectedCount = selectedCount,
            navBarStyle = navBarStyle,
            onCancelSelection = {
                view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                onCancelSelection()
            },
            onSelectAll = {
                view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onSelectAll()
            },
            successMessage = successMessage,
            isRecycleBin = isRecycleBin,
            isSecureFolder = isSecureFolder
        )
    }
}

/**
 * Internal content of the selection count bar
 */
@Composable
private fun SelectionCountBarContent(
    selectedCount: Int,
    navBarStyle: NavBarStyle,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit,
    successMessage: String?,
    isRecycleBin: Boolean,
    isSecureFolder: Boolean
) {
    // Animate the count change with a subtle scale effect
    val countAnimatable = remember { Animatable(selectedCount.toFloat()) }
    
    LaunchedEffect(selectedCount) {
        countAnimatable.animateTo(
            targetValue = selectedCount.toFloat(),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }
    
    // Container padding matches nav bar styling
    val containerPadding = if (navBarStyle == NavBarStyle.STANDARD_BOTTOM_BAR) {
        PaddingValues(horizontal = 0.dp, vertical = 0.dp)
    } else if (navBarStyle == NavBarStyle.PIXEL_FLOATING) {
        PaddingValues(horizontal = 24.dp, vertical = 0.dp)
    } else {
        PaddingValues(horizontal = 0.dp, vertical = 8.dp) // Expressive floats more freely
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(containerPadding),
        contentAlignment = Alignment.Center
    ) {
        // Shape matches nav bar styling
        val barShape = if (navBarStyle == NavBarStyle.STANDARD_BOTTOM_BAR) {
            RectangleShape
        } else if (navBarStyle == NavBarStyle.PIXEL_FLOATING) {
            RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
        } else {
            RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
        }

        val hasSuccessMessage = successMessage != null
        val targetSurfaceWidth = when {
            hasSuccessMessage -> 340.dp
            navBarStyle == NavBarStyle.EXPRESSIVE_FLOATING && (isRecycleBin || isSecureFolder) -> 152.dp
            navBarStyle == NavBarStyle.EXPRESSIVE_FLOATING -> 296.dp
            else -> 360.dp
        }
        val animatedWidth by animateDpAsState(
            targetValue = targetSurfaceWidth,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
            label = "SelectionCountBarWidth"
        )

        Surface(
            modifier = if (navBarStyle == NavBarStyle.EXPRESSIVE_FLOATING || hasSuccessMessage) {
                Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = animatedWidth)
                    .then(if (hasSuccessMessage) Modifier.wrapContentWidth() else Modifier.width(animatedWidth))
                    .defaultMinSize(minHeight = 58.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            },
            shape = barShape,
            color = MaterialTheme.colorScheme.surfaceContainer, // Match navigation bar color
            tonalElevation = 0.dp,
            shadowElevation = if (navBarStyle == NavBarStyle.STANDARD_BOTTOM_BAR) 8.dp else 4.dp
        ) {
            Row(
                modifier = if (navBarStyle == NavBarStyle.EXPRESSIVE_FLOATING || hasSuccessMessage) {
                    Modifier
                        .then(if (hasSuccessMessage) Modifier.wrapContentWidth() else Modifier.fillMaxWidth())
                        .padding(
                            horizontal = when {
                                hasSuccessMessage -> 14.dp
                                isRecycleBin || isSecureFolder -> 8.dp
                                else -> 16.dp
                            },
                            vertical = 6.dp
                        )
                } else {
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dynamic sizing for Recycle Bin / Secure Folder Expressive mode based on digit count
                val digitCount = selectedCount.toString().length
                val isCompactMode = (isRecycleBin || isSecureFolder) && navBarStyle == NavBarStyle.EXPRESSIVE_FLOATING && !hasSuccessMessage
                
                val iconContainerSize = if (isCompactMode) {
                    when (digitCount) {
                        1 -> 36.dp
                        2 -> 32.dp
                        3 -> 28.dp
                        else -> 24.dp
                    }
                } else {
                    36.dp
                }
                
                val iconFontSize = if (isCompactMode) {
                    when (digitCount) {
                        1 -> 20.sp
                        2 -> 18.sp
                        3 -> 16.sp
                        else -> 14.sp
                    }
                } else {
                    20.sp
                }

                // Left side: Selected count or success message
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactMode) 4.dp else 10.dp),
                    modifier = if (hasSuccessMessage) Modifier.wrapContentWidth() else Modifier.weight(1f)
                ) {
                    // Icon (Checkmark for selection, Check circle for success) inside a 48dp touch target
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (hasSuccessMessage) 40.dp else 48.dp)
                            .then(
                                if (successMessage == null) {
                                    Modifier.clickable {
                                        onSelectAll()
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (successMessage != null)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            modifier = Modifier.size(iconContainerSize)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                FontIcon(
                                    unicode = if (successMessage != null)
                                        FontIcons.Check
                                    else
                                        FontIcons.Done,
                                    contentDescription = if (successMessage == null) {
                                        stringResource(R.string.select_all)
                                    } else {
                                        null
                                    },
                                    tint = if (successMessage != null)
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    else
                                        MaterialTheme.colorScheme.primary,
                                    size = iconFontSize
                                )
                            }
                        }
                    }
                    
                    // Text with animation
                    val displayText = if (successMessage != null) {
                        successMessage
                    } else if (isCompactMode) {
                        "$selectedCount"
                    } else {
                        pluralStringResource(R.plurals.selected_count, selectedCount, selectedCount)
                    }
                    
                    Text(
                        text = displayText,
                        style = if (hasSuccessMessage) {
                            MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        } else {
                            MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold
                            )
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (hasSuccessMessage) 2 else 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = if (hasSuccessMessage) Modifier.padding(end = 6.dp) else Modifier
                    )
                }
                
                // Right side: Action Menu and Cancel button
                if (successMessage == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {

                        TextButton(
                            onClick = onCancelSelection,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.cancel),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
