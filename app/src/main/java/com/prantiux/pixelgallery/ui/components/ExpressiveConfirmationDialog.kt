package com.prantiux.pixelgallery.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.ui.animation.bounceScale
import com.prantiux.pixelgallery.ui.icons.FontIcon

/**
 * Reusable Expressive Confirmation Dialog anchored floating at the bottom center.
 * Features smooth spring animations, background dimming scrim, reactive split buttons,
 * and seamless mirror-continuous enter/exit transitions.
 */
@Composable
fun ExpressiveConfirmationDialog(
    visible: Boolean,
    title: String,
    subtitle: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancelText: String = stringResource(R.string.cancel),
    confirmButtonColor: Color = MaterialTheme.colorScheme.primary,
    confirmTextColor: Color = MaterialTheme.colorScheme.onPrimary,
    iconUnicode: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    view: View? = null,
    fullWidth: Boolean = false
) {
    val confirmationProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "expressiveDialogProgress"
    )

    if (confirmationProgress <= 0.001f && !visible) {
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

    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = if (navBarInset > 0.dp) 16.dp else 24.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(99f)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f * confirmationProgress))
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
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarInset + bottomMargin)
                .then(
                    if (fullWidth) Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                    else Modifier.width(296.dp)
                )
                .wrapContentHeight()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Consume clicks inside the dialog so they don't dismiss
                )
                .graphicsLayer {
                    translationY = (1f - confirmationProgress) * 72.dp.toPx()
                    scaleX = 0.85f + 0.15f * confirmationProgress
                    scaleY = 0.85f + 0.15f * confirmationProgress
                    alpha = confirmationProgress.coerceIn(0f, 1f)
                },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 8.dp,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (iconUnicode != null) {
                    FontIcon(
                        unicode = iconUnicode,
                        contentDescription = null,
                        size = 32.sp,
                        tint = iconTint,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .graphicsLayer {
                                scaleX = 0.75f + 0.25f * confirmationProgress
                                scaleY = 0.75f + 0.25f * confirmationProgress
                                alpha = confirmationProgress
                                translationY = (1f - confirmationProgress) * 20.dp.toPx()
                            }
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = confirmationProgress
                            translationY = (1f - confirmationProgress) * 16.dp.toPx()
                        }
                )

                if (subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = confirmationProgress
                                translationY = (1f - confirmationProgress) * 12.dp.toPx()
                            }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Split buttons
                val cancelInteraction = remember { MutableInteractionSource() }
                val isCancelPressed by cancelInteraction.collectIsPressedAsState()

                val confirmInteraction = remember { MutableInteractionSource() }
                val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

                val cancelTopEnd by animateDpAsState(
                    targetValue = if (isCancelPressed) 24.dp else 4.dp,
                    animationSpec = tween(100),
                    label = "expDialogCancelTE"
                )
                val cancelBottomEnd by animateDpAsState(
                    targetValue = if (isCancelPressed) 24.dp else 4.dp,
                    animationSpec = tween(100),
                    label = "expDialogCancelBE"
                )

                val confirmTopStart by animateDpAsState(
                    targetValue = if (isConfirmPressed) 24.dp else 4.dp,
                    animationSpec = tween(100),
                    label = "expDialogConfirmTS"
                )
                val confirmBottomStart by animateDpAsState(
                    targetValue = if (isConfirmPressed) 24.dp else 4.dp,
                    animationSpec = tween(100),
                    label = "expDialogConfirmBS"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Cancel Button
                    Surface(
                        onClick = {
                            performHaptic(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                            onDismiss()
                        },
                        enabled = visible && confirmationProgress >= 0.7f,
                        interactionSource = cancelInteraction,
                        shape = RoundedCornerShape(
                            topStart = 24.dp,
                            bottomStart = 24.dp,
                            topEnd = cancelTopEnd,
                            bottomEnd = cancelBottomEnd
                        ),
                        color = Color.Transparent,
                        border = BorderStroke(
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
                                text = cancelText,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Confirm Button
                    Surface(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                performHaptic(HapticFeedbackConstants.CONFIRM)
                            } else {
                                performHaptic(HapticFeedbackConstants.LONG_PRESS)
                            }
                            onConfirm()
                        },
                        enabled = visible && confirmationProgress >= 0.7f,
                        interactionSource = confirmInteraction,
                        shape = RoundedCornerShape(
                            topStart = confirmTopStart,
                            bottomStart = confirmBottomStart,
                            topEnd = 24.dp,
                            bottomEnd = 24.dp
                        ),
                        color = confirmButtonColor,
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
                                fontSize = 14.sp,
                                color = confirmTextColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
