package com.prantiux.pixelgallery

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.core.view.WindowCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import android.net.Uri
import android.os.SystemClock
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.prantiux.pixelgallery.navigation.AppNavigation
import com.prantiux.pixelgallery.ui.screens.MediaPickerScreen
import com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "MainActivity"

sealed interface LaunchMode {
    object Normal : LaunchMode
    data class ViewExternal(val uri: Uri, val mimeType: String?) : LaunchMode
    data class Picker(
        val allowMultiple: Boolean,
        val mimeTypeFilter: String?,
        val extraMimeTypes: Array<String>? = null
    ) : LaunchMode {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false
            other as Picker
            if (allowMultiple != other.allowMultiple) return false
            if (mimeTypeFilter != other.mimeTypeFilter) return false
            if (extraMimeTypes != null) {
                if (other.extraMimeTypes == null) return false
                if (!extraMimeTypes.contentEquals(other.extraMimeTypes)) return false
            } else if (other.extraMimeTypes != null) return false
            return true
        }

        override fun hashCode(): Int {
            var result = allowMultiple.hashCode()
            result = 31 * result + (mimeTypeFilter?.hashCode() ?: 0)
            result = 31 * result + (extraMimeTypes?.contentHashCode() ?: 0)
            return result
        }
    }
}

class MainActivity : FragmentActivity() {
    private val viewModel: MediaViewModel by viewModels()
    private var uiReady by mutableStateOf(false)
    private var isAppUnlocked by mutableStateOf(false)
    private var deferredStartupScheduled = false
    private var launchMode by mutableStateOf<LaunchMode>(LaunchMode.Normal)
    
    // Activity result launcher for trash request (Android 11+)
    private val trashRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // User confirmed, items moved to trash
            viewModel.onDeleteConfirmed(this)
        } else {
            // User cancelled
            viewModel.onDeleteCancelled()
        }
    }
    
    // Activity result launcher for restore from trash
    private val restoreRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // User confirmed, restore items
            viewModel.onRestoreConfirmed(this)
        } else {
            // User cancelled
            viewModel.onRestoreCancelled()
        }
    }
    
    // Activity result launcher for permanent delete from trash
    private val permanentDeleteRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // User confirmed, permanently delete items
            viewModel.onPermanentDeleteConfirmed(this)
        } else {
            // User cancelled
            viewModel.onPermanentDeleteCancelled()
        }
    }

    // Activity result launcher for ACCESS_MEDIA_LOCATION (Android 10+)
    private val mediaLocationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) {
            Log.d(TAG, "ACCESS_MEDIA_LOCATION granted: $isGranted")
        }
    }

    override fun onResume() {
        super.onResume()
        // Ensure gallery stays up-to-date with any changes (e.g. photos taken) that happened while the app was in the background.
        if (isAppUnlocked &&
            com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(this) &&
            viewModel.mediaPermissionsGranted.value
        ) {
            viewModel.refresh(this, showLoader = false)
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            com.prantiux.pixelgallery.ui.utils.GridVideoPlaybackCoordinator.setOverlayActive(false)
            com.prantiux.pixelgallery.ui.utils.GridVideoPlayerPool.release()
        }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !uiReady }
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            splashScreenViewProvider.view
                .animate()
                .alpha(0f)
                .setDuration(120L)
                .setListener(object : AnimatorListenerAdapter() {
                    private var removed = false
                    override fun onAnimationEnd(animation: Animator) {
                        if (!removed) {
                            removed = true
                            try {
                                splashScreenViewProvider.remove()
                            } catch (_: Exception) {
                            }
                        }
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        onAnimationEnd(animation)
                    }
                })
                .start()
        }
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setTaskDescription(
                android.app.ActivityManager.TaskDescription.Builder()
                    .setLabel(getString(R.string.app_name))
                    .build()
            )
        } else {
            @Suppress("DEPRECATION")
            setTaskDescription(android.app.ActivityManager.TaskDescription(getString(R.string.app_name)))
        }
        launchMode = parseLaunchMode(intent)
        
        // We need edge-to-edge for proper content padding with statusBarsPadding()
        // BUT we want solid bar colors, not transparent
        WindowCompat.setDecorFitsSystemWindows(window, false)
        
        // CRITICAL: For solid system bar colors on Android 10+, we must set them AFTER edge-to-edge
        // and ensure contrast enforcement is disabled
        
        // Modern approach: Use WindowInsetsController for system bar colors (non-deprecated)
        val navBarColor = android.graphics.Color.BLACK
        val statusBarColor = android.graphics.Color.BLACK
        
        // Set colors - suppress deprecation warning as these APIs are still needed for compatibility
        // Note: These are deprecated in Java but still the standard way to set colors on all API levels
        @Suppress("DEPRECATION")
        window.statusBarColor = statusBarColor
        @Suppress("DEPRECATION")
        window.navigationBarColor = navBarColor
        
        // Disable navigation bar contrast enforcement on Android Q+
        // This is CRITICAL - contrast enforcement can override our solid color with scrim
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        
        // IMPORTANT: Also clear any window flags that might cause transparency
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // Ensure the window draws system bar backgrounds
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            // Clear any translucent flags (deprecated but necessary for older devices)
            @Suppress("DEPRECATION")
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
            @Suppress("DEPRECATION")
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
        }
        
        // Set light/dark status bar icons based on status bar color
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = false // Light icons for dark status bar
        insetsController.isAppearanceLightNavigationBars = false // Light icons for dark nav bar
        
        setContent {
            var showAppContent by rememberSaveable { mutableStateOf(false) }

            val settingsDataStore = remember { com.prantiux.pixelgallery.data.SettingsDataStore(this@MainActivity) }
            val appLockEnabled by settingsDataStore.appLockEnabledFlow.collectAsState(initial = false)
            val appLockTimeout by settingsDataStore.appLockTimeoutFlow.collectAsState(initial = "Immediate")

            var resolvedDefaultTab by rememberSaveable { mutableStateOf<String?>(null) }
            var resolvedLastUsedTab by rememberSaveable { mutableStateOf<String?>(null) }
            var initialAppLockChecked by rememberSaveable { mutableStateOf(false) }
            var authSuccessful by rememberSaveable { mutableStateOf(false) }
            var authAttempted by rememberSaveable { mutableStateOf(false) }
            var backgroundedAtElapsedMs by rememberSaveable { mutableLongStateOf(0L) }

            LaunchedEffect(showAppContent) {
                isAppUnlocked = showAppContent
            }

            val triggerBiometricAppLock: () -> Unit = remember {
                {
                    if (!com.prantiux.pixelgallery.data.DeviceAuthHelper.canAuthenticate(this@MainActivity)) {
                        authSuccessful = true
                        authAttempted = false
                        uiReady = true
                        showAppContent = true
                    } else if (!authAttempted) {
                        authAttempted = true
                        try {
                            val executor = ContextCompat.getMainExecutor(this@MainActivity)
                            val biometricPrompt = BiometricPrompt(
                                this@MainActivity,
                                executor,
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                        super.onAuthenticationError(errorCode, errString)
                                        authAttempted = false
                                        finish()
                                    }

                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        super.onAuthenticationSucceeded(result)
                                        authSuccessful = true
                                        authAttempted = false
                                        uiReady = true
                                        showAppContent = true
                                    }
                                }
                            )
                            val promptInfo = com.prantiux.pixelgallery.data.DeviceAuthHelper.buildPromptInfo(
                                title = "App Lock",
                                subtitle = "Authenticate to access Pixel Gallery"
                            )
                            biometricPrompt.authenticate(promptInfo)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error launching BiometricPrompt", e)
                            // Fail closed: keep App Lock engaged so user must retry authentication
                            authAttempted = false
                            authSuccessful = false
                            showAppContent = false
                        }
                    }
                }
            }

            LaunchedEffect(appLockEnabled) {
                com.prantiux.pixelgallery.data.AppLockCoordinator.setAppLockEnabled(
                    this@MainActivity,
                    appLockEnabled
                )
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, appLockEnabled, appLockTimeout, initialAppLockChecked, authSuccessful) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            // Clear suppression consumed across translucent dialogs (ON_PAUSE -> ON_RESUME without ON_STOP)
                            if (com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock && backgroundedAtElapsedMs == 0L) {
                                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                            }
                        }
                        Lifecycle.Event.ON_START -> {
                            if (com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock) {
                                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                                backgroundedAtElapsedMs = 0L
                                return@LifecycleEventObserver
                            }
                            if (appLockEnabled && initialAppLockChecked && authSuccessful && backgroundedAtElapsedMs > 0L) {
                                val elapsed = SystemClock.elapsedRealtime() - backgroundedAtElapsedMs
                                val timeoutMs = when (appLockTimeout) {
                                    "1 min" -> 60_000L
                                    "5 min" -> 300_000L
                                    else -> 0L
                                }
                                if (elapsed >= timeoutMs) {
                                    authSuccessful = false
                                    authAttempted = false
                                    showAppContent = false
                                    backgroundedAtElapsedMs = 0L
                                    uiReady = true
                                    triggerBiometricAppLock()
                                } else {
                                    backgroundedAtElapsedMs = 0L
                                }
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(Unit) {
                if (!initialAppLockChecked) {
                    val (locked, defTab, lastTab) = withContext(Dispatchers.IO) {
                        coroutineScope {
                            val lockDeferred = async {
                                withTimeoutOrNull(1000L) {
                                    settingsDataStore.appLockEnabledFlow.first()
                                } ?: false
                            }
                            val defDeferred = async {
                                withTimeoutOrNull(1000L) {
                                    settingsDataStore.defaultTabFlow.first()
                                } ?: "Photos"
                            }
                            val lastDeferred = async {
                                withTimeoutOrNull(1000L) {
                                    settingsDataStore.lastUsedTabFlow.first()
                                } ?: "Photos"
                            }
                            Triple(lockDeferred.await(), defDeferred.await(), lastDeferred.await())
                        }
                    }

                    resolvedDefaultTab = defTab
                    resolvedLastUsedTab = lastTab
                    initialAppLockChecked = true

                    // Always dismiss the system splash screen before prompting or mounting content
                    // so BiometricPrompt never stalls behind an undrawn splash surface.
                    uiReady = true

                    if (locked && !authSuccessful && !authAttempted) {
                        triggerBiometricAppLock()
                    } else {
                        authSuccessful = true
                        showAppContent = true
                    }
                } else {
                    uiReady = true
                }
            }

            LaunchedEffect(showAppContent) {
                if (showAppContent) {
                    scheduleDeferredStartupWork()
                }
            }
            val appTheme by settingsDataStore.appThemeFlow.collectAsState(initial = "System Default")
            val dynamicColor by settingsDataStore.dynamicColorFlow.collectAsState(initial = true)
            val colorPaletteId by settingsDataStore.colorPaletteFlow.collectAsState(initial = "PIXEL_COBALT")
            val colorPalette = remember(colorPaletteId) {
                com.prantiux.pixelgallery.ui.theme.AppColorPalette.fromId(colorPaletteId)
            }
            val amoledMode by settingsDataStore.amoledModeFlow.collectAsState(initial = false)
            val defaultTab = resolvedDefaultTab ?: "Photos"
            val lastUsedTab = resolvedLastUsedTab ?: "Photos"
            
            // Determine dark theme based on settings
            val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = when (appTheme) {
                "Light" -> false
                "Dark" -> true
                else -> isSystemDark
            }
            
            // Update navigation bar color based on theme
            // Use SideEffect to ensure it runs on every recomposition
            SideEffect {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                val navBarColor = if (darkTheme) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                
                // On Android 15+, window.navigationBarColor may be ignored in edge-to-edge
                // The actual color comes from NavigationBarBackground composable
                // But we still need to set appearance for system icons
                @Suppress("DEPRECATION")
                window.navigationBarColor = navBarColor
                
                // CRITICAL: Set the appearance (light/dark icons) for proper contrast
                insetsController.isAppearanceLightNavigationBars = !darkTheme
                
                // Disable contrast enforcement to ensure solid color
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }
            
            var handledExternalUri by rememberSaveable { mutableStateOf<String?>(null) }
            LaunchedEffect(launchMode, showAppContent) {
                if (showAppContent) {
                    val mode = launchMode
                    if (mode is LaunchMode.ViewExternal) {
                        val uriStr = mode.uri.toString()
                        if (handledExternalUri != uriStr) {
                            handledExternalUri = uriStr
                            viewModel.openExternalMedia(this@MainActivity, mode.uri, mode.mimeType)
                        }
                    } else {
                        handledExternalUri = null
                    }
                }
            }

            PixelGalleryTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                colorPalette = colorPalette,
                amoledMode = amoledMode
            ) {
                if (showAppContent) {
                    when (val mode = launchMode) {
                        is LaunchMode.Picker -> {
                            MediaPickerScreen(
                                viewModel = viewModel,
                                allowMultiple = mode.allowMultiple,
                                mimeTypeFilter = mode.mimeTypeFilter,
                                extraMimeTypes = mode.extraMimeTypes,
                                onMediaSelected = { uris -> handlePickerResult(uris) },
                                onCancel = { handlePickerCancel() }
                            )
                        }
                        else -> {
                            AppNavigation(
                                viewModel = viewModel,
                                settingsDataStore = settingsDataStore,
                                defaultTab = defaultTab,
                                lastUsedTab = lastUsedTab,
                                onTabChanged = { tab ->
                                    lifecycleScope.launch {
                                        settingsDataStore.saveLastUsedTab(tab)
                                    }
                                },
                                onExternalViewDismissed = {
                                    if (launchMode is LaunchMode.ViewExternal) {
                                        finish()
                                    }
                                }
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }
    }

    private fun scheduleDeferredStartupWork() {
        if (deferredStartupScheduled) return
        deferredStartupScheduled = true

        attachDeferredActivityLaunchers()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            com.prantiux.pixelgallery.ui.utils.PermissionUtils.hasMediaPermission(this) &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_MEDIA_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            mediaLocationPermissionLauncher.launch(android.Manifest.permission.ACCESS_MEDIA_LOCATION)
        }

        lifecycleScope.launch(Dispatchers.Default) {
            viewModel.initialize(this@MainActivity)
        }



        lifecycleScope.launch {
            // Delay ML processing by 30 seconds to ensure the app is fully loaded and smooth
            delay(30000)
            withContext(Dispatchers.IO) {
                com.prantiux.pixelgallery.ml.ImageLabelScheduler.schedulePeriodicLabeling(this@MainActivity)
            }
        }
    }

    private fun attachDeferredActivityLaunchers() {
        viewModel.setTrashRequestLauncher { pendingIntent ->
            try {
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                trashRequestLauncher.launch(intentSenderRequest)
            } catch (e: Exception) {
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                android.util.Log.e("MainActivity", "Error launching trash request", e)
                viewModel.onDeleteCancelled()
            }
        }

        viewModel.setRestoreRequestLauncher { pendingIntent ->
            try {
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                restoreRequestLauncher.launch(intentSenderRequest)
            } catch (e: Exception) {
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                android.util.Log.e("MainActivity", "Error launching restore request", e)
                viewModel.onRestoreCancelled()
            }
        }

        viewModel.setPermanentDeleteRequestLauncher { pendingIntent ->
            try {
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                permanentDeleteRequestLauncher.launch(intentSenderRequest)
            } catch (e: Exception) {
                com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                android.util.Log.e("MainActivity", "Error launching permanent delete request", e)
                viewModel.onPermanentDeleteCancelled()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchMode = parseLaunchMode(intent)
        lifecycleScope.launch(Dispatchers.IO) {
            viewModel.initialize(applicationContext)
        }
    }

    private fun parseLaunchMode(intent: Intent?): LaunchMode {
        if (intent == null) return LaunchMode.Normal
        val action = intent.action
        if (action == Intent.ACTION_VIEW) {
            val uri = intent.data
            if (uri != null) {
                val mimeType = intent.type ?: try { contentResolver.getType(uri) } catch (e: Exception) { null }
                return LaunchMode.ViewExternal(uri, mimeType)
            }
        } else if (action == Intent.ACTION_GET_CONTENT || action == Intent.ACTION_PICK) {
            val allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
            val mimeType = intent.type
            val extraMimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
            return LaunchMode.Picker(
                allowMultiple = allowMultiple,
                mimeTypeFilter = mimeType,
                extraMimeTypes = extraMimeTypes
            )
        }
        return LaunchMode.Normal
    }

    private fun handlePickerResult(uris: List<Uri>) {
        if (uris.isEmpty()) {
            setResult(Activity.RESULT_CANCELED)
        } else {
            val resultIntent = Intent().apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                data = uris.first()
                val clipData = android.content.ClipData.newUri(
                    contentResolver,
                    "Pixel Gallery",
                    uris.first()
                )
                for (i in 1 until uris.size) {
                    clipData.addItem(android.content.ClipData.Item(uris[i]))
                }
                setClipData(clipData)
            }
            setResult(Activity.RESULT_OK, resultIntent)
        }
        finish()
    }

    private fun handlePickerCancel() {
        setResult(Activity.RESULT_CANCELED)
        finish()
    }
}

