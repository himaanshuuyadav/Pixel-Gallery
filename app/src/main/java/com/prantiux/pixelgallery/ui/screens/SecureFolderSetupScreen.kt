@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalAnimationApi::class)

package com.prantiux.pixelgallery.ui.screens

import android.content.Intent
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.data.DeviceAuthHelper
import com.prantiux.pixelgallery.data.SecureVaultCrypto
import com.prantiux.pixelgallery.ui.components.CustomPinPad
import com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator
import com.prantiux.pixelgallery.ui.components.rememberReducedMotion
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.theme.ExpressiveListShape
import com.prantiux.pixelgallery.ui.theme.ListItemPosition
import com.prantiux.pixelgallery.ui.theme.expressiveHeadingFont
import com.prantiux.pixelgallery.ui.utils.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class SetupStep {
    INTRO, CHOOSE_LOCK, ENTER_PIN, CONFIRM_PIN, PIN_WARNING, PROCESSING, DONE
}

@Composable
fun SecureFolderSetupScreen(
    onSetupComplete: (useCustomPin: Boolean, pinHash: String?) -> Unit,
    onNavigateBack: () -> Unit
) {
    var currentStep by remember { mutableStateOf(SetupStep.INTRO) }
    var selectedLockType by remember { mutableStateOf<String?>(null) }
    var firstPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val lifecycleOwner = LocalLifecycleOwner.current

    var canUseDeviceLock by remember { mutableStateOf(DeviceAuthHelper.canAuthenticate(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canUseDeviceLock = DeviceAuthHelper.canAuthenticate(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        AppLockCoordinator.enterSecureScreen(activity)
        onDispose {
            firstPin = ""
            AppLockCoordinator.exitSecureScreen(activity)
        }
    }

    val handleBackStep: () -> Unit = {
        when (currentStep) {
            SetupStep.INTRO -> onNavigateBack()
            SetupStep.CHOOSE_LOCK -> currentStep = SetupStep.INTRO
            SetupStep.ENTER_PIN -> {
                firstPin = ""
                currentStep = SetupStep.CHOOSE_LOCK
            }
            SetupStep.CONFIRM_PIN -> {
                firstPin = ""
                pinError = false
                currentStep = SetupStep.ENTER_PIN
            }
            SetupStep.PIN_WARNING -> {
                currentStep = SetupStep.CONFIRM_PIN
            }
            SetupStep.PROCESSING, SetupStep.DONE -> Unit
        }
    }

    BackHandler(enabled = currentStep != SetupStep.PROCESSING && currentStep != SetupStep.DONE) {
        handleBackStep()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } },
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar: navigation action + step progress pills (hidden while encrypting/celebrating)
            val showHeaderChrome = currentStep != SetupStep.PROCESSING && currentStep != SetupStep.DONE
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showHeaderChrome) {
                    TextButton(
                        onClick = handleBackStep,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = if (currentStep == SetupStep.INTRO) "Cancel" else "Back",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val totalDots = if (selectedLockType == "CUSTOM" || currentStep.ordinal >= SetupStep.ENTER_PIN.ordinal) 5 else 3
                    val activeDot = when (currentStep) {
                        SetupStep.INTRO -> 0
                        SetupStep.CHOOSE_LOCK -> 1
                        SetupStep.ENTER_PIN -> 2
                        SetupStep.CONFIRM_PIN -> 3
                        SetupStep.PIN_WARNING -> 4
                        else -> totalDots - 1
                    }
                    SetupStepIndicator(totalSteps = totalDots, currentStep = activeDot)

                    Spacer(modifier = Modifier.width(64.dp))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState.ordinal >= initialState.ordinal) {
                            (slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn(tween(240))).togetherWith(
                                slideOutHorizontally(targetOffsetX = { -it / 2 }) + fadeOut(tween(180))
                            )
                        } else {
                            (slideInHorizontally(initialOffsetX = { -it / 2 }) + fadeIn(tween(240))).togetherWith(
                                slideOutHorizontally(targetOffsetX = { it / 2 }) + fadeOut(tween(180))
                            )
                        }
                    },
                    label = "setup_step_transition"
                ) { step ->
                    when (step) {
                        SetupStep.INTRO -> VaultIntroStep(
                            reducedMotion = reducedMotion,
                            onNext = { currentStep = SetupStep.CHOOSE_LOCK },
                            onCancel = onNavigateBack
                        )
                        SetupStep.CHOOSE_LOCK -> VaultChooseLockStep(
                            canUseDeviceLock = canUseDeviceLock,
                            reducedMotion = reducedMotion,
                            onOpenDeviceSecuritySettings = {
                                AppLockCoordinator.suppressNextBackgroundLock = true
                                try {
                                    context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Open Settings > Security to set up a device lock",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            onLockSelected = { type ->
                                selectedLockType = type
                                currentStep = if (type == "CUSTOM") {
                                    SetupStep.ENTER_PIN
                                } else {
                                    SetupStep.PROCESSING
                                }
                            }
                        )
                        SetupStep.ENTER_PIN -> VaultEnterPinStep(
                            title = "Create Vault PIN",
                            subtitle = "Choose a 4-digit PIN dedicated to Secure Folder",
                            reducedMotion = reducedMotion,
                            onPinComplete = {
                                firstPin = it
                                currentStep = SetupStep.CONFIRM_PIN
                            }
                        )
                        SetupStep.CONFIRM_PIN -> VaultEnterPinStep(
                            title = "Confirm Vault PIN",
                            subtitle = "Re-enter your 4-digit PIN to verify",
                            isError = pinError,
                            errorMessage = if (pinError) "PINs do not match" else null,
                            reducedMotion = reducedMotion,
                            onPinComplete = { confirmPin ->
                                if (confirmPin == firstPin) {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    } else {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    }
                                    pinError = false
                                    currentStep = SetupStep.PIN_WARNING
                                } else {
                                    pinError = true
                                }
                            },
                            onErrorCleared = { pinError = false }
                        )
                        SetupStep.PIN_WARNING -> VaultPinWarningStep(
                            reducedMotion = reducedMotion,
                            onConfirm = {
                                currentStep = SetupStep.PROCESSING
                            }
                        )
                        SetupStep.PROCESSING -> {
                            LaunchedEffect(Unit) {
                                delay(1200)
                                currentStep = SetupStep.DONE
                            }
                            VaultProcessingStep()
                        }
                        SetupStep.DONE -> {
                            LaunchedEffect(Unit) {
                                val useCustomPin = selectedLockType == "CUSTOM"
                                val pinVerifier = if (useCustomPin) {
                                    withContext(Dispatchers.Default) {
                                        val chars = firstPin.toCharArray()
                                        firstPin = ""
                                        try {
                                            SecureVaultCrypto.createEncryptedPinVerifier(chars)
                                        } finally {
                                            SecureVaultCrypto.zeroChars(chars)
                                        }
                                    }
                                } else null
                                delay(1250)
                                onSetupComplete(useCustomPin, pinVerifier)
                            }
                            VaultDoneStep(reducedMotion = reducedMotion)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStepIndicator(
    totalSteps: Int,
    currentStep: Int
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalSteps) { index ->
            val selected = index == currentStep
            val width by animateDpAsState(
                targetValue = if (selected) 24.dp else 7.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "VaultStepWidth$index"
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else if (index < currentStep) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
                animationSpec = tween(220),
                label = "VaultStepColor$index"
            )
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun VaultIntroStep(
    reducedMotion: Boolean,
    onNext: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ExpressiveMorphingCrest(
                startPolygon = MaterialShapes.Cookie9Sided,
                endPolygon = MaterialShapes.Cookie12Sided,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                size = 112.dp,
                reducedMotion = reducedMotion,
                morphDurationMs = 3600,
                rotationDurationMs = 24000
            ) {
                FontIcon(
                    unicode = FontIcons.Lock,
                    contentDescription = "Secure Folder",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 44.sp,
                    filled = true
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Set up Secure Folder",
                fontFamily = expressiveHeadingFont,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Lock away sensitive photos and videos inside an offline encrypted vault on your device.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 330.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadyTipPill(
                    icon = FontIcons.Lock,
                    text = "Files are encrypted with Android Keystore AES-256"
                )
                ReadyTipPill(
                    icon = FontIcons.VisibilityOff,
                    text = "Hidden from gallery grids, search, and other apps"
                )
                ReadyTipPill(
                    icon = FontIcons.PrivacyTip,
                    text = "Protected from screenshots and app switcher previews"
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onNext,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .bounceClick()
            ) {
                Text(
                    text = "Continue",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            TextButton(
                onClick = onCancel,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(
                    text = "Not now",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun VaultChooseLockStep(
    canUseDeviceLock: Boolean,
    reducedMotion: Boolean,
    onOpenDeviceSecuritySettings: () -> Unit,
    onLockSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ExpressiveMorphingCrest(
            startPolygon = MaterialShapes.Cookie7Sided,
            endPolygon = MaterialShapes.Flower,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            size = 90.dp,
            reducedMotion = reducedMotion,
            morphDurationMs = 3800,
            rotationDurationMs = 24000
        ) {
            FontIcon(
                unicode = FontIcons.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                size = 34.sp
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Choose your lock",
            fontFamily = expressiveHeadingFont,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "How should Pixel Gallery verify you before opening Secure Folder?",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 330.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LockOptionCard(
                icon = FontIcons.Lock,
                title = "Device Lock",
                badge = if (canUseDeviceLock) "Recommended" else "Screen lock needed",
                description = if (canUseDeviceLock) {
                    "Unlock instantly with your fingerprint, face, or device screen lock."
                } else {
                    "Set up a fingerprint or screen lock in Android Settings first, or choose a Custom PIN below."
                },
                position = ListItemPosition.TOP,
                highlighted = canUseDeviceLock,
                onClick = {
                    if (canUseDeviceLock) {
                        onLockSelected("ANDROID")
                    } else {
                        onOpenDeviceSecuritySettings()
                    }
                }
            )

            LockOptionCard(
                icon = FontIcons.Numbers,
                title = "Custom 4-digit PIN",
                badge = "Vault-only",
                description = "Create a dedicated PIN just for Secure Folder.",
                position = ListItemPosition.BOTTOM,
                highlighted = !canUseDeviceLock,
                onClick = { onLockSelected("CUSTOM") }
            )
        }
    }
}

@Composable
private fun LockOptionCard(
    icon: String,
    title: String,
    badge: String,
    description: String,
    position: ListItemPosition,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ExpressiveListShape(position),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (highlighted) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                FontIcon(
                    unicode = icon,
                    contentDescription = null,
                    tint = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    size = 20.sp
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        modifier = Modifier.wrapContentWidth()
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (highlighted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }

            FontIcon(
                unicode = FontIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                size = 22.sp
            )
        }
    }
}

@Composable
private fun VaultEnterPinStep(
    title: String,
    subtitle: String,
    reducedMotion: Boolean,
    isError: Boolean = false,
    errorMessage: String? = null,
    onPinComplete: (String) -> Unit,
    onErrorCleared: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ExpressiveMorphingCrest(
            startPolygon = MaterialShapes.Cookie9Sided,
            endPolygon = MaterialShapes.SoftBurst,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            size = 72.dp,
            reducedMotion = reducedMotion,
            morphDurationMs = 3400,
            rotationDurationMs = 20000
        ) {
            FontIcon(
                unicode = FontIcons.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 28.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            fontFamily = expressiveHeadingFont,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        CustomPinPad(
            onPinComplete = onPinComplete,
            onErrorCleared = onErrorCleared,
            isError = isError,
            errorMessage = errorMessage
        )
    }
}

@Composable
private fun VaultPinWarningStep(
    reducedMotion: Boolean,
    onConfirm: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ExpressiveMorphingCrest(
                startPolygon = MaterialShapes.Cookie9Sided,
                endPolygon = MaterialShapes.SoftBurst,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                size = 96.dp,
                reducedMotion = reducedMotion,
                morphDurationMs = 3600,
                rotationDurationMs = 22000
            ) {
                FontIcon(
                    unicode = FontIcons.PrivacyTip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    size = 38.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Remember your PIN",
                fontFamily = expressiveHeadingFont,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Your vault PIN is stored strictly offline on this device for maximum privacy.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 330.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadyTipPill(
                    icon = FontIcons.Lock,
                    text = "Custom PINs cannot be recovered if forgotten"
                )
                ReadyTipPill(
                    icon = FontIcons.DeleteForever,
                    text = "Resetting a forgotten PIN requires erasing vault contents"
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .bounceClick()
            ) {
                Text(
                    text = "I understand, continue",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun VaultProcessingStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        EchoLoadingIndicator(
            size = 64.dp,
            label = "Setting up your Secure Folder..."
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Preparing on-device encryption keys",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VaultDoneStep(reducedMotion: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CelebrationCheckSealStage(
            isActive = true,
            reducedMotion = reducedMotion,
            crestOffsetY = (-8).dp,
            sealSize = 136.dp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Secure Folder is ready",
            fontFamily = expressiveHeadingFont,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Move photos or videos anytime using the Vault action.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 310.dp)
        )
    }
}
