package com.prantiux.pixelgallery.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.ui.shapes.SmoothCornerShape
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState

@Composable
fun CustomPinPad(
    modifier: Modifier = Modifier,
    pinLength: Int = 4,
    onPinComplete: (String) -> Unit,
    onErrorCleared: () -> Unit = {},
    isError: Boolean = false,
    errorMessage: String? = null,
    isDisabled: Boolean = false
) {
    var pin by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    
    // Shake animation for error
    val shakeOffset = remember { Animatable(0f) }
    val view = LocalView.current
    
    LaunchedEffect(isError) {
        if (isError) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            pin = "" // Clear pin on error
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 400
                    0f at 0
                    -20f at 50
                    20f at 100
                    -20f at 150
                    20f at 200
                    -10f at 250
                    10f at 300
                    0f at 400
                }
            )
        }
    }
    
    LaunchedEffect(pin) {
        if (pin.length == pinLength) {
            onPinComplete(pin)
        }
    }

    val haptic = LocalHapticFeedback.current

    val handleInput: (String) -> Unit = { char ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (isError) {
            onErrorCleared()
        }
        if (pin.length < pinLength && !isDisabled) {
            pin += char
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // PIN Dots
        Row(
            modifier = Modifier
                .offset(x = shakeOffset.value.dp)
                .padding(vertical = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            repeat(pinLength) { index ->
                val isFilled = index < pin.length
                val color by animateColorAsState(
                    targetValue = if (isError) MaterialTheme.colorScheme.error 
                                  else if (isFilled) MaterialTheme.colorScheme.primary 
                                  else MaterialTheme.colorScheme.surfaceVariant,
                    label = "dot_color"
                )
                
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        
        if (isError && errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        } else {
            Spacer(modifier = Modifier.height(36.dp))
        }

        // Numpad
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PinButton("1", { handleInput("1") }, isDisabled)
                PinButton("2", { handleInput("2") }, isDisabled)
                PinButton("3", { handleInput("3") }, isDisabled)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PinButton("4", { handleInput("4") }, isDisabled)
                PinButton("5", { handleInput("5") }, isDisabled)
                PinButton("6", { handleInput("6") }, isDisabled)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PinButton("7", { handleInput("7") }, isDisabled)
                PinButton("8", { handleInput("8") }, isDisabled)
                PinButton("9", { handleInput("9") }, isDisabled)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.size(72.dp))
                PinButton("0", { handleInput("0") }, isDisabled)
                PinKeyButton(
                    text = null,
                    icon = FontIcons.BackSpace,
                    isDisabled = isDisabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isError) onErrorCleared()
                        if (pin.isNotEmpty() && !isDisabled) {
                            pin = pin.dropLast(1)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PinButton(
    number: String,
    onClick: () -> Unit,
    isDisabled: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    val cornerRadius by animateDpAsState(targetValue = if (isPressed && !isDisabled) 16.dp else 36.dp, label = "radius")
    val bgColor by animateColorAsState(
        targetValue = if (isPressed && !isDisabled) MaterialTheme.colorScheme.primaryContainer 
                      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDisabled) 0.3f else 0.5f),
        label = "bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isDisabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) else MaterialTheme.colorScheme.onSurface,
        label = "content"
    )
    
    Surface(
        onClick = onClick,
        enabled = !isDisabled,
        modifier = Modifier
            .size(72.dp)
            .bounceClick(),
        shape = SmoothCornerShape(cornerRadius, 60),
        color = bgColor,
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = number,
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun PinKeyButton(
    text: String?,
    icon: String?,
    onClick: () -> Unit,
    isDisabled: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    val cornerRadius by animateDpAsState(targetValue = if (isPressed && !isDisabled) 16.dp else 36.dp, label = "radius")
    val bgColor by animateColorAsState(
        targetValue = if (isPressed && !isDisabled) MaterialTheme.colorScheme.primary 
                      else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDisabled) 0.3f else 1f),
        label = "bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isPressed && !isDisabled) MaterialTheme.colorScheme.onPrimary 
                      else MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDisabled) 0.3f else 1f),
        label = "content"
    )
    
    Surface(
        onClick = onClick,
        enabled = !isDisabled,
        modifier = Modifier
            .size(72.dp)
            .bounceClick(),
        shape = SmoothCornerShape(cornerRadius, 60),
        color = bgColor,
        interactionSource = interactionSource
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) {
                FontIcon(
                    unicode = icon,
                    contentDescription = "Backspace",
                    tint = contentColor
                )
            } else if (text != null) {
                Text(
                    text = text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium,
                    color = contentColor
                )
            }
        }
    }
}

