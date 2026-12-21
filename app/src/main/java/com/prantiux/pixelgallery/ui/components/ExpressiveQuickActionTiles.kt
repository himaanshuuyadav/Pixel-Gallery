package com.prantiux.pixelgallery.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.prantiux.pixelgallery.ui.animation.bounceScale
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.shapes.SmoothCornerShape

/**
 * Tile action model for ExpressiveQuickActionTiles
 */
data class QuickActionTileItem(
    val id: String,
    val title: String,
    val iconUnicode: String,
    val containerColor: Color,
    val contentColor: Color,
    val onClick: () -> Unit
)

/**
 * Reusable Expressive Quick Action Tiles floating box.
 * Floats directly above the bottom navigation/tool bar with spring physics,
 * matching the width of the active bottom bar.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveQuickActionTiles(
    visible: Boolean,
    actions: List<QuickActionTileItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier.zIndex(80f),
    containerModifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    secondaryActions: List<QuickActionTileItem> = emptyList(),
    view: View? = null
) {
    val animProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
        label = "quickActionTilesProgress"
    )

    if (animProgress <= 0.001f && !visible) {
        return
    }

    val currentView = view ?: LocalView.current
    val performHaptic = { feedbackConstant: Int ->
        try {
            currentView.performHapticFeedback(feedbackConstant)
        } catch (_: Exception) {}
    }

    BackHandler(enabled = visible) {
        performHaptic(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        onDismiss()
    }

    val containerLuminance = androidx.core.graphics.ColorUtils.calculateLuminance(
        android.graphics.Color.argb(
            (containerColor.alpha * 255).toInt(),
            (containerColor.red * 255).toInt(),
            (containerColor.green * 255).toInt(),
            (containerColor.blue * 255).toInt()
        )
    )
    val isAmoledDark = containerLuminance < 0.02
    val isBrightLight = containerLuminance > 0.95

    val tileColor = when {
        isAmoledDark -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        isBrightLight -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val tileTextColor = MaterialTheme.colorScheme.onSurface

    val containerBorder = BorderStroke(
        1.dp,
        when {
            isAmoledDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            isBrightLight -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        }
    )

    val scrimColor = MaterialTheme.colorScheme.scrim.copy(
        alpha = if (isAmoledDark) 0.38f * animProgress else 0.25f * animProgress
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    performHaptic(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                    onDismiss()
                }
            )
    ) {
        Surface(
            modifier = containerModifier
                .graphicsLayer {
                    translationY = (1f - animProgress) * 24.dp.toPx()
                    scaleX = 0.90f + 0.10f * animProgress
                    scaleY = 0.90f + 0.10f * animProgress
                    alpha = animProgress.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Consume clicks inside the floating box
                ),
            shape = SmoothCornerShape(24.dp, 60),
            color = containerColor,
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
            border = containerBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    actions.forEach { action ->
                        Surface(
                            onClick = {
                                performHaptic(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                action.onClick()
                            },
                            enabled = visible && animProgress >= 0.7f,
                            shape = RoundedCornerShape(16.dp),
                            color = tileColor,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .bounceScale(0.96f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = MaterialShapes.Cookie7Sided.toShape(),
                                    color = action.containerColor,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        FontIcon(
                                            unicode = action.iconUnicode,
                                            contentDescription = action.title,
                                            tint = action.contentColor,
                                            size = 18.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = action.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        lineHeight = 12.sp
                                    ),
                                    fontWeight = FontWeight.Medium,
                                    color = tileTextColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                if (secondaryActions.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        secondaryActions.forEach { action ->
                            Surface(
                                onClick = {
                                    performHaptic(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                    action.onClick()
                                },
                                enabled = visible && animProgress >= 0.7f,
                                shape = RoundedCornerShape(16.dp),
                                color = tileColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .bounceScale(0.98f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = MaterialShapes.Cookie7Sided.toShape(),
                                        color = action.containerColor,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            FontIcon(
                                                unicode = action.iconUnicode,
                                                contentDescription = action.title,
                                                tint = action.contentColor,
                                                size = 17.sp
                                            )
                                        }
                                    }
                                    Text(
                                        text = action.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = tileTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FontIcon(
                                        unicode = com.prantiux.pixelgallery.ui.icons.FontIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = tileTextColor.copy(alpha = 0.55f),
                                        size = 18.sp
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
