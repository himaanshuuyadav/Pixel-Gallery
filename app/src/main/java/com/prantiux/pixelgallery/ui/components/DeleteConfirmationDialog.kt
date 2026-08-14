package com.prantiux.pixelgallery.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.animation.bounceScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DeleteConfirmationDialog(
    itemCount: Int,
    isPermanent: Boolean = false,
    isRestore: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    view: View? = null
) {
    var isVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isVisible) 0.5f else 0f,
        animationSpec = tween(250),
        label = "scrimAlpha"
    )

    LaunchedEffect(Unit) {
        isVisible = true
    }
    
    val handleDismiss: () -> Unit = {
        scope.launch {
            isVisible = false
            delay(250)
            onDismiss()
        }
    }
    
    val handleConfirm: () -> Unit = {
        scope.launch {
            isVisible = false
            delay(250)
            onConfirm()
        }
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindowProvider = androidx.compose.ui.platform.LocalView.current.parent as? DialogWindowProvider
        LaunchedEffect(dialogWindowProvider) {
            dialogWindowProvider?.window?.setDimAmount(0f)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                        handleDismiss()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = isVisible,
                enter = scaleIn(spring(dampingRatio = 0.7f, stiffness = 400f), initialScale = 0.8f) + fadeIn(tween(200)),
                exit = scaleOut(tween(250, easing = FastOutSlowInEasing), targetScale = 0.9f) + fadeOut(tween(250)),
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(0.9f)
            ) {
                Surface(
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Consume clicks so they don't dismiss the dialog
                    ),
                    shape = RoundedCornerShape(28.dp),
                    color = AlertDialogDefaults.containerColor,
                    tonalElevation = AlertDialogDefaults.TonalElevation
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        var iconAppeared by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            delay(150)
                            iconAppeared = true
                        }
                        
                        val iconScale by animateFloatAsState(
                            targetValue = if (iconAppeared) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
                            label = "iconScale"
                        )
                        
                        FontIcon(
                            unicode = if (isRestore) FontIcons.History else FontIcons.Delete,
                            contentDescription = null,
                            size = 32.sp,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(bottom = 16.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    
                        Text(
                            text = if (isRestore) "Restore items?" else if (isPermanent) "Delete permanently?" else "Move to Recycle Bin?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = AlertDialogDefaults.titleContentColor,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = if (isRestore) {
                                if (itemCount == 1) "This item will be restored to your gallery."
                                else "$itemCount items will be restored to your gallery."
                            } else if (isPermanent) {
                                if (itemCount == 1) "This item will be permanently deleted and cannot be recovered."
                                else "$itemCount items will be permanently deleted and cannot be recovered."
                            } else {
                                if (itemCount == 1) "This item will be moved to the Recycle Bin."
                                else "$itemCount items will be moved to the Recycle Bin."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertDialogDefaults.textContentColor,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // Split buttons
                        val cancelInteraction = remember { MutableInteractionSource() }
                        val isCancelPressed by cancelInteraction.collectIsPressedAsState()
                        
                        val confirmInteraction = remember { MutableInteractionSource() }
                        val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

                        val cancelTopEnd by animateDpAsState(targetValue = if (isCancelPressed) 24.dp else 4.dp, label = "cancelTE")
                        val cancelBottomEnd by animateDpAsState(targetValue = if (isCancelPressed) 24.dp else 4.dp, label = "cancelBE")

                        val confirmTopStart by animateDpAsState(targetValue = if (isConfirmPressed) 24.dp else 4.dp, label = "confirmTS")
                        val confirmBottomStart by animateDpAsState(targetValue = if (isConfirmPressed) 24.dp else 4.dp, label = "confirmBS")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Cancel Button
                            Surface(
                                onClick = {
                                    view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                    handleDismiss()
                                },
                                interactionSource = cancelInteraction,
                                shape = RoundedCornerShape(
                                    topStart = 24.dp, bottomStart = 24.dp,
                                    topEnd = cancelTopEnd, bottomEnd = cancelBottomEnd
                                ),
                                color = Color.Transparent,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .bounceScale(0.95f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                                }
                            }
                            
                            // Confirm Button
                            Surface(
                                onClick = {
                                    view?.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                    handleConfirm()
                                },
                                interactionSource = confirmInteraction,
                                shape = RoundedCornerShape(
                                    topStart = confirmTopStart, bottomStart = confirmBottomStart,
                                    topEnd = 24.dp, bottomEnd = 24.dp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .bounceScale(0.95f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(if (isRestore) "Restore" else "Delete", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
