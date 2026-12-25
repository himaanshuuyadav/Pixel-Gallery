package com.prantiux.pixelgallery.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.data.SecureMediaRepository
import com.prantiux.pixelgallery.data.SecureVaultCrypto
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.ui.components.CustomPinPad
import com.prantiux.pixelgallery.ui.components.ExpressiveConfirmationDialog
import com.prantiux.pixelgallery.ui.components.ExpressiveSubHeader
import com.prantiux.pixelgallery.ui.components.OperationFeedbackHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import com.prantiux.pixelgallery.ui.components.SelectableMediaItem
import com.prantiux.pixelgallery.ui.components.SelectionCountBar
import com.prantiux.pixelgallery.ui.components.SubPageScaffoldGrid
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme
import com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding
import com.prantiux.pixelgallery.ui.utils.dragToSelect
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SecureFolderScreen(
    viewModel: MediaViewModel,
    onNavigateBack: () -> Unit,
    settingsDataStore: SettingsDataStore
) {
    PixelGalleryTheme(darkTheme = true, amoledMode = true) {
        val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { SecureMediaRepository(context) }
    
    val useCustomPin by settingsDataStore.secureFolderUseCustomPinFlow.collectAsState(initial = null)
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
    
    var isUnlocked by remember { mutableStateOf(false) }

    // Auth State
    var authAttempted by remember { mutableStateOf(false) }
    var isDeviceAuthPromptActive by remember { mutableStateOf(false) }
    var deviceAuthUnavailable by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf(false) }
    var showNoDeviceLockResetDialog by remember { mutableStateOf(false) }

    val lockAndScrubVault: () -> Unit = remember(context, repository, viewModel) {
        {
            isUnlocked = false
            authAttempted = false
            SecureMediaRepository.clearSessionPin()
            repository.clearTempPlaybackCache()
            context.imageLoader.memoryCache?.let { memCache ->
                memCache.keys.filter { it.key.startsWith("secure_") }.forEach { memCache.remove(it) }
            }
            com.prantiux.pixelgallery.ui.components.SecureThumbnailMemoryKeyRegistry.clear()
            viewModel.exitSelectionMode()
            if (viewModel.overlayState.value.mediaType == "secure") {
                viewModel.hideMediaOverlay()
            }
        }
    }

    // Auto-Lock on Background AND scrub secrets/caches when leaving Secure Folder
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !isDeviceAuthPromptActive) {
                lockAndScrubVault()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            lockAndScrubVault()
        }
    }
    
    // Prevent Screenshots
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        AppLockCoordinator.enterSecureScreen(activity)
        onDispose {
            AppLockCoordinator.exitSecureScreen(activity)
        }
    }

    // Trigger Android Biometric Prompt if needed
    LaunchedEffect(useCustomPin, authAttempted) {
        if (useCustomPin == false && !authAttempted && !isUnlocked) {
            authAttempted = true
            val activity = context.findActivity() as? androidx.fragment.app.FragmentActivity
            if (activity == null || !com.prantiux.pixelgallery.data.DeviceAuthHelper.canAuthenticate(context)) {
                deviceAuthUnavailable = true
                return@LaunchedEffect
            }
            deviceAuthUnavailable = false
            val executor = ContextCompat.getMainExecutor(context)
            
            val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    isDeviceAuthPromptActive = false
                    isUnlocked = true
                    viewModel.loadSecureMedia(context)
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    isDeviceAuthPromptActive = false
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        onNavigateBack()
                    }
                }
                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                }
            })
            
            val promptInfo = com.prantiux.pixelgallery.data.DeviceAuthHelper.buildPromptInfo(
                title = "Secure Folder",
                subtitle = "Authenticate to view hidden files"
            )
            isDeviceAuthPromptActive = true
            try {
                prompt.authenticate(promptInfo)
            } catch (_: Exception) {
                isDeviceAuthPromptActive = false
            }
        }
    }

    if (!isUnlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 72.dp + WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()),
                contentAlignment = Alignment.Center
            ) {
                if (useCustomPin == null) {
                    EchoLoadingIndicator()
                } else if (useCustomPin == true) {
                    // Custom PIN Unlock Screen
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            FontIcon(
                                unicode = FontIcons.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Text(
                            "Enter PIN", 
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            "Unlock your Secure Folder",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        
                        Spacer(modifier = Modifier.height(48.dp))
                        
                        CustomPinPad(
                            onPinComplete = { pin ->
                                coroutineScope.launch {
                                    val chars = pin.toCharArray()
                                    try {
                                        val (valid, needsUpgrade) = withContext(Dispatchers.Default) {
                                            SecureVaultCrypto.verifyPin(chars, savedVerifier, legacyPinHash)
                                        }
                                        if (valid) {
                                            if (needsUpgrade) {
                                                val newVerifier = withContext(Dispatchers.Default) {
                                                    SecureVaultCrypto.createEncryptedPinVerifier(chars)
                                                }
                                                settingsDataStore.upgradeSecureFolderPinVerifier(newVerifier)
                                            }
                                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            } else {
                                                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                            }
                                            SecureMediaRepository.setSessionPin(chars)
                                            isUnlocked = true
                                            pinError = false
                                            settingsDataStore.resetFailedAttempts()
                                            viewModel.loadSecureMedia(context)
                                        } else {
                                            pinError = true
                                            settingsDataStore.recordFailedAttempt()
                                        }
                                    } finally {
                                        SecureVaultCrypto.zeroChars(chars)
                                    }
                                }
                            },
                            onErrorCleared = { pinError = false },
                            isError = pinError,
                            errorMessage = if (isLockedOut) "Locked out. Try again in ${remainingSeconds}s" else if (pinError) "Incorrect PIN" else null,
                            isDisabled = isLockedOut
                        )
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Text(
                            text = "Forgot PIN?",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clickable {
                                    val activity = context.findActivity() as? androidx.fragment.app.FragmentActivity ?: return@clickable
                                    if (com.prantiux.pixelgallery.data.DeviceAuthHelper.canAuthenticate(context)) {
                                        val executor = ContextCompat.getMainExecutor(context)
                                        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                                super.onAuthenticationSucceeded(result)
                                                isDeviceAuthPromptActive = false
                                                coroutineScope.launch {
                                                    // Reset secure folder pin setup and clear unrecoverable data
                                                    val repo = SecureMediaRepository(context)
                                                    SecureMediaRepository.clearSessionPin()
                                                    repo.clearAllSecureData()
                                                    settingsDataStore.clearSecureFolderSetup()
                                                    onNavigateBack() // Go back to where they came from
                                                }
                                            }
                                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                                super.onAuthenticationError(errorCode, errString)
                                                isDeviceAuthPromptActive = false
                                            }
                                        })
                                        
                                        val promptInfo = com.prantiux.pixelgallery.data.DeviceAuthHelper.buildPromptInfo(
                                            title = "Reset Secure Folder PIN",
                                            subtitle = "Authenticate to reset your custom PIN"
                                        )
                                        isDeviceAuthPromptActive = true
                                        prompt.authenticate(promptInfo)
                                    } else {
                                        showNoDeviceLockResetDialog = true
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    // Device-lock branch: show explicit UI when awaiting or missing device auth
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            FontIcon(
                                unicode = FontIcons.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = if (deviceAuthUnavailable) "Device lock required" else "Secure Folder Locked",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (deviceAuthUnavailable) {
                                "Enable a screen lock in Android Settings to unlock, or reset Secure Folder."
                            } else {
                                "Authenticate with your device screen lock to view hidden files."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        if (!deviceAuthUnavailable) {
                            Button(onClick = { authAttempted = false }) {
                                Text("Unlock")
                            }
                        } else {
                            OutlinedButton(onClick = { showNoDeviceLockResetDialog = true }) {
                                Text("Reset Secure Folder")
                            }
                        }
                    }
                }
            }
            ExpressiveSubHeader(
                title = "Secure Folder",
                onNavigateBack = onNavigateBack,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            ExpressiveConfirmationDialog(
                visible = showNoDeviceLockResetDialog,
                title = "No Device Lock Set",
                subtitle = "No screen lock or biometrics configured. Resetting Secure Folder permanently erases all encrypted files.",
                confirmText = "Reset & Erase",
                confirmButtonColor = MaterialTheme.colorScheme.error,
                confirmTextColor = MaterialTheme.colorScheme.onError,
                iconUnicode = FontIcons.DeleteForever,
                iconTint = MaterialTheme.colorScheme.error,
                onConfirm = {
                    showNoDeviceLockResetDialog = false
                    coroutineScope.launch {
                        SecureMediaRepository.clearSessionPin()
                        repository.clearAllSecureData()
                        settingsDataStore.clearSecureFolderSetup()
                        onNavigateBack()
                    }
                },
                onDismiss = { showNoDeviceLockResetDialog = false }
            )
        }
    } else {
        // Unlocked Secure Grid View
        SecureFolderGrid(viewModel, onNavigateBack, settingsDataStore)
    }
}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecureFolderGrid(
    viewModel: MediaViewModel,
    onNavigateBack: () -> Unit,
    settingsDataStore: SettingsDataStore
) {
    val secureItems by viewModel.secureMediaFlow.collectAsState()
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val navBarStyle by settingsDataStore.navBarStyleFlow.collectAsState(
        initial = com.prantiux.pixelgallery.data.NavBarStyle.EXPRESSIVE_FLOATING
    )
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val navBarHeight = com.prantiux.pixelgallery.ui.utils.calculateNavBarPadding()
    val subPageNavBarHeight = com.prantiux.pixelgallery.ui.utils.calculateSubPageNavBarPadding()
    val effectiveSelectionPadding = if (isSelectionMode) navBarHeight else subPageNavBarHeight
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = isSelectionMode) {
        viewModel.exitSelectionMode()
    }
    
    val cornerType by settingsDataStore.cornerTypeFlow.collectAsState(initial = "Rounded")
    val badgeType by settingsDataStore.badgeTypeFlow.collectAsState(initial = "Duration with icon")
    val badgeEnabled by settingsDataStore.showBadgeFlow.collectAsState(initial = true)
    val thumbnailQuality by settingsDataStore.thumbnailQualityFlow.collectAsState(initial = "Automatic")
    val autoPlayGridVideos by settingsDataStore.autoPlayGridVideosFlow.collectAsState(initial = false)
    val overlayState by viewModel.overlayState.collectAsState()
    val isMatchingSecureOverlay = overlayState.isVisible && overlayState.mediaType == "secure"
    val heroLaunchState = com.prantiux.pixelgallery.ui.utils.rememberGridHeroLaunchState(
        overlayState = overlayState,
        isMatchingOverlay = isMatchingSecureOverlay
    )
    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusBarsIgnoringTopDp = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(density).toDp() }
    val scrollTopClearancePx = with(density) { (statusBarsIgnoringTopDp + 88.dp).toPx().toInt() }
    val scrollBottomClearancePx = with(density) { effectiveSelectionPadding.toPx().toInt() }

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    com.prantiux.pixelgallery.ui.utils.ListGridOverlayScrollSyncEffect(
        isMatchingOverlay = isMatchingSecureOverlay,
        overlayState = overlayState,
        items = secureItems,
        gridState = gridState,
        headerItemCount = 1,
        topClearancePx = scrollTopClearancePx,
        bottomClearancePx = scrollBottomClearancePx
    )
    
    val autoPlayState = com.prantiux.pixelgallery.ui.utils.rememberAutoPlayVideoState(
        gridState = gridState,
        isSelectionMode = isSelectionMode,
        autoPlayEnabled = autoPlayGridVideos,
        itemCount = secureItems.size + 1, // +1 for SubPageScaffoldGrid spacer
        getItemIsVideo = { index ->
            val itemIndex = index - 1
            if (itemIndex in secureItems.indices) {
                secureItems[itemIndex].isVideo
            } else false
        },
        getItemId = { index ->
            val itemIndex = index - 1
            if (itemIndex in secureItems.indices) {
                secureItems[itemIndex].id
            } else null
        }
    )
    
    val autoScrollSpeed = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { autoScrollSpeed.floatValue != 0f }.collect { scrolling ->
            if (scrolling) {
                while (isActive && autoScrollSpeed.floatValue != 0f) {
                    gridState.scrollBy(autoScrollSpeed.floatValue)
                    delay(10)
                }
            }
        }
    }
    
    Box(modifier = Modifier.fillMaxSize()) {
        SubPageScaffoldGrid(
            title = stringResource(R.string.secure_folder),
            subtitle = if (secureItems.isEmpty()) null else "${secureItems.size} ${if (secureItems.size == 1) "item" else "items"}",
            onNavigateBack = onNavigateBack,
            columns = 3,
            gridState = gridState,
            gridModifier = Modifier.dragToSelect(
                gridState = gridState,
                isSelectionMode = isSelectionMode,
                selectedItems = selectedItems,
                onEnterSelectionMode = { id -> viewModel.enterSelectionMode(id) },
                onSelectionChange = { newSelection -> viewModel.setSelectedItems(newSelection) },
                getItemIdAtLayoutIndex = { layoutIndex ->
                    val itemIndex = layoutIndex - 1 // offset for SubPageScaffoldGrid's top spacer
                    if (itemIndex >= 0 && itemIndex < secureItems.size) {
                        secureItems[itemIndex].id
                    } else null
                },
                haptic = LocalHapticFeedback.current,
                autoScrollSpeed = autoScrollSpeed
            ),
            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 16.dp, bottom = if (isSelectionMode) navBarHeight + 16.dp else subPageNavBarHeight),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (secureItems.isEmpty()) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    PremiumEmptyState(
                        icon = FontIcons.Lock,
                        title = stringResource(R.string.empty_secure_title),
                        subtitle = stringResource(R.string.empty_secure_subtitle),
                        variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.SECURE_VAULT,
                        modifier = Modifier.padding(vertical = 64.dp)
                    )
                }
            } else {
                itemsIndexed(secureItems, key = { _, item -> item.id }) { index, item ->
                    val gridShape = com.prantiux.pixelgallery.ui.utils.getGridItemCornerShape(
                        index = index,
                        totalItems = secureItems.size,
                        columns = 3,
                        cornerType = cornerType
                    )
                    SelectableMediaItem(
                        item = item,
                        isSelectionMode = isSelectionMode,
                        selectedItems = selectedItems,
                        viewModel = viewModel,
                        view = view,
                        shape = gridShape,
                        mediaType = "secure",
                        albumId = "",
                        index = index,
                        showFavorite = false, // No favorites in secure folder
                        badgeType = badgeType,
                        badgeEnabled = badgeEnabled,
                        thumbnailQuality = thumbnailQuality,
                        isPlaying = (autoPlayState.playingMediaId == item.id),
                        onVideoPlaybackComplete = { autoPlayState.onPlaybackComplete(item.id) },
                        heroLaunchState = heroLaunchState
                    )
                }
            }
        }
        
        // Selection Count Bar - overlay above navigation bar
        val deleteSuccessMessage by viewModel.deleteSuccessMessage.collectAsState()
        val isDeleteConfirmationActive by viewModel.isDeleteConfirmationActive.collectAsState()

        SelectionCountBar(
            isVisible = (isSelectionMode || deleteSuccessMessage != null) && !isDeleteConfirmationActive,
            selectedCount = selectedItems.size,
            navBarStyle = navBarStyle,
            onCancelSelection = { viewModel.exitSelectionMode() },
            onSelectAll = { 
                viewModel.setSelectedItems(secureItems.map { it.id }.toSet()) 
            },
            successMessage = deleteSuccessMessage,
            isSecureFolder = true,
            view = view,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = effectiveSelectionPadding) // Connects directly to nav bar
        )
        
        // Expressive Important Warning Bottom Sheet
        val hasSeenWarning by settingsDataStore.secureFolderWarningSeenFlow.collectAsState(initial = null)
        if (hasSeenWarning == false) {
            @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
            ModalBottomSheet(
                onDismissRequest = { /* Require explicit acknowledge */ },
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FontIcon(
                                unicode = FontIcons.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                size = 28.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Keep your vault safe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Items in Secure Folder are encrypted offline on this device. Uninstalling Pixel Gallery or clearing app data will permanently erase them.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                settingsDataStore.saveSecureFolderWarningSeen()
                            }
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "I understand",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
