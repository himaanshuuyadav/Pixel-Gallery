package com.prantiux.pixelgallery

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
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.withFrameNanos
import androidx.core.view.WindowCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.prantiux.pixelgallery.navigation.AppNavigation
import com.prantiux.pixelgallery.ui.theme.PixelGalleryTheme
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MainActivity"

class MainActivity : FragmentActivity() {
    private val viewModel: MediaViewModel by viewModels()
    private var uiReady by mutableStateOf(false)
    private var deferredStartupScheduled = false
    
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

    override fun onResume() {
        super.onResume()
        // Ensure gallery stays up-to-date with any changes (e.g. photos taken) that happened while the app was in the background.
        if (uiReady) {
            viewModel.refresh(this, showLoader = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !uiReady }
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            splashScreenViewProvider.view
                .animate()
                .alpha(0f)
                .setDuration(120L)
                .withEndAction {
                    splashScreenViewProvider.remove()
                }
                .start()
        }
        super.onCreate(savedInstanceState)
        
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
            var startupReady by remember { mutableStateOf(false) }
            var showAppContent by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                withFrameNanos { }

                startupReady = true
                scheduleDeferredStartupWork()
            }

            val settingsDataStore = remember { com.prantiux.pixelgallery.data.SettingsDataStore(this@MainActivity) }
            val appLockEnabledState = settingsDataStore.appLockEnabledFlow.collectAsState(initial = null)
            val appLockEnabled = appLockEnabledState.value
            
            var authSuccessful by remember { mutableStateOf(false) }
            var authAttempted by remember { mutableStateOf(false) }

            LaunchedEffect(startupReady, appLockEnabled) {
                if (!startupReady || appLockEnabled == null) return@LaunchedEffect
                
                if (appLockEnabled == true && !authSuccessful && !authAttempted) {
                    authAttempted = true
                    val executor = ContextCompat.getMainExecutor(this@MainActivity)
                    val biometricPrompt = BiometricPrompt(this@MainActivity, executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                super.onAuthenticationError(errorCode, errString)
                                finish()
                            }

                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                super.onAuthenticationSucceeded(result)
                                authSuccessful = true
                                uiReady = true
                                showAppContent = true
                            }

                            override fun onAuthenticationFailed() {
                                super.onAuthenticationFailed()
                            }
                        })

                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("App Lock")
                        .setSubtitle("Authenticate to access Pixel Gallery")
                        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                        .build()

                    biometricPrompt.authenticate(promptInfo)
                } else if (appLockEnabled == false || authSuccessful) {
                    // Wait one more frame so AppNavigation content is committed before splash exit.
                    withFrameNanos { }
                    uiReady = true
                    showAppContent = true
                }
            }
            var appTheme by remember { mutableStateOf("System Default") }
            var dynamicColor by remember { mutableStateOf(true) }
            var amoledMode by remember { mutableStateOf(false) }
            var defaultTab by remember { mutableStateOf("Gallery") }
            var lastUsedTab by remember { mutableStateOf("Gallery") }
            
            // Load theme settings
            LaunchedEffect(startupReady) {
                if (!startupReady) return@LaunchedEffect
                lifecycleScope.launch {
                    settingsDataStore.appThemeFlow.collect { theme ->
                        appTheme = theme
                    }
                }
            }
            
            LaunchedEffect(startupReady) {
                if (!startupReady) return@LaunchedEffect
                lifecycleScope.launch {
                    settingsDataStore.dynamicColorFlow.collect { enabled ->
                        dynamicColor = enabled
                    }
                }
            }
            
            LaunchedEffect(startupReady) {
                if (!startupReady) return@LaunchedEffect
                lifecycleScope.launch {
                    settingsDataStore.amoledModeFlow.collect { enabled ->
                        amoledMode = enabled
                    }
                }
            }
            
            LaunchedEffect(startupReady) {
                if (!startupReady) return@LaunchedEffect
                lifecycleScope.launch {
                    settingsDataStore.defaultTabFlow.collect { tab ->
                        defaultTab = tab
                    }
                }
            }
            
            LaunchedEffect(startupReady) {
                if (!startupReady) return@LaunchedEffect
                lifecycleScope.launch {
                    settingsDataStore.lastUsedTabFlow.collect { tab ->
                        lastUsedTab = tab
                    }
                }
            }
            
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
            
            PixelGalleryTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                amoledMode = amoledMode
            ) {
                if (startupReady) {
                    AppNavigation(
                        viewModel = viewModel,
                        settingsDataStore = settingsDataStore,
                        defaultTab = defaultTab,
                        lastUsedTab = lastUsedTab,
                        onTabChanged = { tab ->
                            lastUsedTab = tab
                            lifecycleScope.launch {
                                settingsDataStore.saveLastUsedTab(tab)
                            }
                        }
                    )
                }
            }
        }
    }

    private fun scheduleDeferredStartupWork() {
        if (deferredStartupScheduled) return
        deferredStartupScheduled = true

        attachDeferredActivityLaunchers()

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

        com.prantiux.pixelgallery.ml.ImageLabelScheduler.getLabelingWorkInfo(this).observe(this) { workInfoList ->
            val workInfo = workInfoList?.firstOrNull()
            if (workInfo != null) {
                val isRunning = workInfo.state == androidx.work.WorkInfo.State.RUNNING
                viewModel.setLabelingInProgress(isRunning)

                if (isRunning) {
                    val progress = workInfo.progress.getInt(
                        com.prantiux.pixelgallery.ml.ImageLabelWorker.KEY_PROGRESS,
                        0
                    )
                    val total = workInfo.progress.getInt(
                        com.prantiux.pixelgallery.ml.ImageLabelWorker.KEY_TOTAL,
                        0
                    )
                    if (total > 0) {
                        viewModel.updateLabelingProgress(progress, total)
                    }
                }
            }
        }
    }

    private fun attachDeferredActivityLaunchers() {
        viewModel.setTrashRequestLauncher { pendingIntent ->
            try {
                val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                trashRequestLauncher.launch(intentSenderRequest)
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Error launching trash request", e)
                viewModel.onDeleteCancelled()
            }
        }

        viewModel.setRestoreRequestLauncher { pendingIntent ->
            try {
                val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                restoreRequestLauncher.launch(intentSenderRequest)
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Error launching restore request", e)
                viewModel.onRestoreCancelled()
            }
        }

        viewModel.setPermanentDeleteRequestLauncher { pendingIntent ->
            try {
                val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                permanentDeleteRequestLauncher.launch(intentSenderRequest)
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Error launching permanent delete request", e)
                viewModel.onPermanentDeleteCancelled()
            }
        }
    }

}
