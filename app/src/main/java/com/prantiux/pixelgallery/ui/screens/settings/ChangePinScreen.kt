package com.prantiux.pixelgallery.ui.screens.settings

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.ui.components.CustomPinPad
import com.prantiux.pixelgallery.ui.components.SubPageScaffold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.data.SecureMediaRepository
import com.prantiux.pixelgallery.data.SecureVaultCrypto
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.screens.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ChangePinStep {
    VERIFY_CURRENT, ENTER_NEW, CONFIRM_NEW, PROCESSING, SUCCESS
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChangePinScreen(
    settingsDataStore: SettingsDataStore,
    onNavigateBack: () -> Unit
) {
    var currentStep by remember { mutableStateOf(ChangePinStep.VERIFY_CURRENT) }
    val savedVerifier by settingsDataStore.secureFolderPinVerifierFlow.collectAsState(initial = null)
    val legacyPinHash by settingsDataStore.secureFolderPinHashFlow.collectAsState(initial = null)
    val lockoutUntil by settingsDataStore.secureFolderLockoutUntilFlow.collectAsState(initial = 0L)
    
    var currentTime by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockoutUntil) {
        while (System.currentTimeMillis() < lockoutUntil) {
            currentTime = System.currentTimeMillis()
            delay(1000)
        }
        currentTime = System.currentTimeMillis()
    }
    val isLockedOut = currentTime < lockoutUntil
    val remainingSeconds = ((lockoutUntil - currentTime) / 1000).coerceAtLeast(0)
    
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Prevent screenshots/Recents thumbnails while entering or changing PIN
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        AppLockCoordinator.enterSecureScreen(activity)
        onDispose {
            oldPin = ""
            newPin = ""
            AppLockCoordinator.exitSecureScreen(activity)
        }
    }

    SubPageScaffold(
        title = "Change PIN",
        onNavigateBack = onNavigateBack
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState.ordinal > initialState.ordinal) {
                            (slideInHorizontally(initialOffsetX = { it }) + fadeIn()).togetherWith(
                                slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
                            )
                        } else {
                            (slideInHorizontally(initialOffsetX = { -it }) + fadeIn()).togetherWith(
                                slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                            )
                        }
                    },
                    label = "change_pin_step_transition"
                ) { step ->
                    when (step) {
                        ChangePinStep.VERIFY_CURRENT -> {
                            PinStep(
                                title = "Enter Current PIN",
                                isError = pinError,
                                errorMessage = if (isLockedOut) "Locked out. Try again in ${remainingSeconds}s" else errorMessage,
                                isDisabled = isLockedOut,
                                onErrorCleared = {
                                    pinError = false
                                    errorMessage = null
                                },
                                onPinComplete = { enteredPin ->
                                    coroutineScope.launch {
                                        val chars = enteredPin.toCharArray()
                                        val (valid, _) = try {
                                            withContext(Dispatchers.Default) {
                                                SecureVaultCrypto.verifyPin(chars, savedVerifier, legacyPinHash)
                                            }
                                        } finally {
                                            SecureVaultCrypto.zeroChars(chars)
                                        }
                                        if (valid) {
                                            oldPin = enteredPin
                                            pinError = false
                                            errorMessage = null
                                            settingsDataStore.resetFailedAttempts()
                                            currentStep = ChangePinStep.ENTER_NEW
                                        } else {
                                            pinError = true
                                            errorMessage = "Incorrect PIN"
                                            settingsDataStore.recordFailedAttempt()
                                        }
                                    }
                                }
                            )
                        }
                        ChangePinStep.ENTER_NEW -> {
                            PinStep(
                                title = "Enter New PIN",
                                onErrorCleared = {
                                    pinError = false
                                    errorMessage = null
                                },
                                onPinComplete = { enteredPin ->
                                    newPin = enteredPin
                                    currentStep = ChangePinStep.CONFIRM_NEW
                                }
                            )
                        }
                        ChangePinStep.CONFIRM_NEW -> {
                            PinStep(
                                title = "Confirm New PIN",
                                isError = pinError,
                                errorMessage = errorMessage,
                                onErrorCleared = {
                                    pinError = false
                                    errorMessage = null
                                },
                                onPinComplete = { confirmPin ->
                                    if (confirmPin == newPin) {
                                        pinError = false
                                        errorMessage = null
                                        currentStep = ChangePinStep.PROCESSING
                                    } else {
                                        pinError = true
                                        errorMessage = "PINs do not match"
                                    }
                                }
                            )
                        }
                        ChangePinStep.PROCESSING -> {
                            androidx.activity.compose.BackHandler(enabled = true) {}
                            LaunchedEffect(Unit) {
                                val oldChars = oldPin.toCharArray()
                                val newChars = newPin.toCharArray()
                                oldPin = ""
                                newPin = ""
                                try {
                                    val repo = SecureMediaRepository(context)
                                    val success = repo.changeCustomPin(oldChars, newChars)
                                    if (success) {
                                        val newVerifier = withContext(Dispatchers.Default) {
                                            SecureVaultCrypto.createEncryptedPinVerifier(newChars)
                                        }
                                        settingsDataStore.saveSecureFolderSetup(useCustomPin = true, pinVerifier = newVerifier)
                                        SecureMediaRepository.clearSessionPin()
                                        currentStep = ChangePinStep.SUCCESS
                                    } else {
                                        Toast.makeText(context, "Failed to re-encrypt files", Toast.LENGTH_LONG).show()
                                        onNavigateBack()
                                    }
                                } finally {
                                    SecureVaultCrypto.zeroChars(oldChars)
                                    SecureVaultCrypto.zeroChars(newChars)
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = "Re-encrypting files...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Please don't close the app",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ChangePinStep.SUCCESS -> {
                            LaunchedEffect(Unit) {
                                delay(1500)
                                onNavigateBack()
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, androidx.compose.foundation.shape.CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    FontIcon(
                                        unicode = FontIcons.Check,
                                        contentDescription = "Success",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = "PIN Changed",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinStep(
    title: String,
    isError: Boolean = false,
    errorMessage: String? = null,
    isDisabled: Boolean = false,
    onErrorCleared: () -> Unit = {},
    onPinComplete: (String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(32.dp))
        CustomPinPad(
            onPinComplete = onPinComplete,
            onErrorCleared = onErrorCleared,
            isError = isError,
            errorMessage = errorMessage,
            isDisabled = isDisabled
        )
    }
}
