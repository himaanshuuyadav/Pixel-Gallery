@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.prantiux.pixelgallery.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.data.DeviceAuthHelper
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.ui.components.EchoLoadingIndicator
import com.prantiux.pixelgallery.ui.components.rememberReducedMotion
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.overlay.MorphPolygonShape
import com.prantiux.pixelgallery.ui.theme.expressiveHeadingFont
import com.prantiux.pixelgallery.ui.utils.PermissionUtils
import com.prantiux.pixelgallery.ui.utils.bounceClick
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ONBOARDING_PAGE_COUNT = 5
private const val PERMISSION_PAGE_INDEX = 3
private const val READY_PAGE_INDEX = 4

@Composable
fun OnboardingScreen(
    onMediaAccessPreload: () -> Unit = {},
    onPermissionGranted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val lifecycleOwner = LocalLifecycleOwner.current
    val settingsDataStore = remember(context) { SettingsDataStore(context.applicationContext) }
    val appLockEnabled by settingsDataStore.appLockEnabledFlow.collectAsState(initial = false)

    val requiredPermissions = remember { PermissionUtils.getRequiredMediaPermissions() }

    var mediaGranted by remember {
        mutableStateOf(PermissionUtils.hasMediaPermission(context))
    }
    var manageMediaGranted by remember {
        mutableStateOf(PermissionUtils.hasManageMediaPermission(context))
    }
    var isCheckingPermission by remember { mutableStateOf(false) }
    var showSettingsPrompt by remember { mutableStateOf(false) }
    var grantNotified by remember { mutableStateOf(false) }
    var preloadTriggered by remember { mutableStateOf(false) }

    // Start syncing Room database and prewarming albums/paging as soon as media permission is allowed
    LaunchedEffect(mediaGranted) {
        if (mediaGranted && !preloadTriggered) {
            preloadTriggered = true
            onMediaAccessPreload()
        }
    }

    val notifyPermissionGranted: () -> Unit = {
        if (!grantNotified && PermissionUtils.hasMediaPermission(context)) {
            grantNotified = true
            onPermissionGranted()
        }
    }

    // If all permissions were already granted before launching Onboarding, continue immediately
    LaunchedEffect(Unit) {
        if (mediaGranted && manageMediaGranted) {
            notifyPermissionGranted()
        }
    }

    // If runtime media access was already granted (e.g. upgrading and missing MANAGE_MEDIA),
    // open directly on the Permissions page instead of replaying the welcome deck.
    val initialPage = remember {
        if (PermissionUtils.hasMediaPermission(context)) PERMISSION_PAGE_INDEX else 0
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { ONBOARDING_PAGE_COUNT }
    )
    val pagerSkipAlpha = remember { Animatable(1f) }
    var isSkipping by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = PermissionUtils.isMediaPermissionGranted(results)
        mediaGranted = granted
        isCheckingPermission = false
        showSettingsPrompt = !granted
        manageMediaGranted = PermissionUtils.hasManageMediaPermission(context)
        if (granted && manageMediaGranted) {
            scope.launch {
                pagerState.animateScrollToPage(READY_PAGE_INDEX)
            }
        }
    }

    // Live-sync permissions when returning from system Settings or runtime permission prompts
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val hasMedia = PermissionUtils.hasMediaPermission(context)
                val hasManage = PermissionUtils.hasManageMediaPermission(context)
                val justGrantedManageMedia = !manageMediaGranted && hasManage
                mediaGranted = hasMedia
                manageMediaGranted = hasManage
                if (hasMedia) {
                    showSettingsPrompt = false
                    isCheckingPermission = false
                }
                if (pagerState.currentPage == PERMISSION_PAGE_INDEX && hasMedia && justGrantedManageMedia) {
                    scope.launch {
                        pagerState.animateScrollToPage(READY_PAGE_INDEX)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back gesture steps cleanly backward through pages instead of leaving onboarding abruptly
    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }
                    }
                }
            },
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar: right-aligned Skip button on feature pages (jumps directly to Permissions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(48.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = pagerState.currentPage < PERMISSION_PAGE_INDEX,
                    enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.9f)
                ) {
                    TextButton(
                        onClick = {
                            if (isSkipping) return@TextButton
                            isSkipping = true
                            scope.launch {
                                if (reducedMotion) {
                                    pagerState.scrollToPage(PERMISSION_PAGE_INDEX)
                                } else {
                                    pagerSkipAlpha.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                                    )
                                    pagerState.scrollToPage(PERMISSION_PAGE_INDEX)
                                    pagerSkipAlpha.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                                    )
                                }
                                isSkipping = false
                            }
                        },
                        enabled = !isSkipping,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Main horizontal pager (blocks swiping past Permissions until required media access is granted)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer { alpha = pagerSkipAlpha.value },
                userScrollEnabled = (pagerState.currentPage != PERMISSION_PAGE_INDEX || mediaGranted) && !isSkipping
            ) { page ->
                val rawOffset = pagerState.getOffsetDistanceInPages(page)
                val absOffset = abs(rawOffset).coerceIn(0f, 1f)
                val pageAlpha = (1f - absOffset * 0.45f).coerceIn(0f, 1f)
                val pageScale = 1f - absOffset * 0.04f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = pageAlpha
                            scaleX = pageScale
                            scaleY = pageScale
                        }
                ) {
                    when (page) {
                        0 -> WelcomeOnboardingPage(
                            pageOffset = rawOffset,
                            isActive = pagerState.currentPage == 0,
                            reducedMotion = reducedMotion
                        )
                        1 -> LibrarySearchOnboardingPage(
                            isActive = pagerState.currentPage == 1,
                            reducedMotion = reducedMotion
                        )
                        2 -> EditorVaultOnboardingPage(
                            isActive = pagerState.currentPage == 2,
                            reducedMotion = reducedMotion,
                            appLockEnabled = appLockEnabled,
                            onToggleAppLock = { enabled ->
                                if (enabled) {
                                    if (DeviceAuthHelper.canAuthenticate(context)) {
                                        scope.launch { settingsDataStore.saveAppLockEnabled(true) }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Set up a device screen lock or fingerprint first",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else {
                                    scope.launch { settingsDataStore.saveAppLockEnabled(false) }
                                }
                            }
                        )
                        PERMISSION_PAGE_INDEX -> PermissionsOnboardingPage(
                            mediaGranted = mediaGranted,
                            manageMediaGranted = manageMediaGranted,
                            isCheckingPermission = isCheckingPermission,
                            showSettingsPrompt = showSettingsPrompt,
                            reducedMotion = reducedMotion,
                            onRequestMediaPermission = {
                                AppLockCoordinator.suppressNextBackgroundLock = true
                                isCheckingPermission = true
                                permissionLauncher.launch(requiredPermissions.toTypedArray())
                            },
                            onOpenAppSettings = {
                                AppLockCoordinator.suppressNextBackgroundLock = true
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                            onRequestManageMedia = {
                                AppLockCoordinator.suppressNextBackgroundLock = true
                                PermissionUtils.openManageMediaSettings(context)
                            }
                        )
                        READY_PAGE_INDEX -> ReadyOnboardingPage(
                            isActive = pagerState.settledPage == READY_PAGE_INDEX ||
                                pagerState.currentPage == READY_PAGE_INDEX,
                            reducedMotion = reducedMotion
                        )
                    }
                }
            }

            // Bottom Navigation Chrome: Back + Animated Dots + Primary Pill CTA (or full-width Get Started)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                AnimatedContent(
                    targetState = pagerState.currentPage == READY_PAGE_INDEX,
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInVertically { it / 3 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically { it / 3 })
                    },
                    label = "OnboardingBottomChrome"
                ) { isFinalPage ->
                    if (isFinalPage) {
                        Button(
                            onClick = {
                                if (mediaGranted) {
                                    notifyPermissionGranted()
                                } else {
                                    scope.launch {
                                        pagerState.animateScrollToPage(PERMISSION_PAGE_INDEX)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .bounceClick(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = "Get started",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Back button placeholder maintains horizontal alignment
                            Box(
                                modifier = Modifier.widthIn(min = 76.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = pagerState.currentPage > 0,
                                    enter = fadeIn(tween(200)),
                                    exit = fadeOut(tween(150))
                                ) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                            }
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = "Back",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            OnboardingPageIndicator(
                                pageCount = ONBOARDING_PAGE_COUNT,
                                currentPage = pagerState.currentPage
                            )

                            val nextLabel = when {
                                pagerState.currentPage == PERMISSION_PAGE_INDEX && !mediaGranted -> "Allow access"
                                else -> "Next"
                            }
                            Button(
                                onClick = {
                                    if (pagerState.currentPage == PERMISSION_PAGE_INDEX && !mediaGranted) {
                                        AppLockCoordinator.suppressNextBackgroundLock = true
                                        isCheckingPermission = true
                                        permissionLauncher.launch(requiredPermissions.toTypedArray())
                                    } else {
                                        scope.launch {
                                            val next = (pagerState.currentPage + 1)
                                                .coerceAtMost(ONBOARDING_PAGE_COUNT - 1)
                                            pagerState.animateScrollToPage(next)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 96.dp, minHeight = 52.dp)
                                    .height(52.dp)
                                    .bounceClick(),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                AnimatedContent(
                                    targetState = nextLabel,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                                    label = "NextLabel"
                                ) { label ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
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

/**
 * Reusable Material 3 Expressive scalloped/cookie badge that smoothly morphs between two
 * [RoundedPolygon] shapes with slow rotation and gentle scale breathing.
 */
@Composable
internal fun ExpressiveMorphingCrest(
    startPolygon: RoundedPolygon,
    endPolygon: RoundedPolygon,
    containerColor: Color,
    size: Dp,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    morphDurationMs: Int = 3800,
    rotationDurationMs: Int = 24000,
    content: @Composable BoxScope.() -> Unit
) {
    val morph = remember(startPolygon, endPolygon) { Morph(startPolygon, endPolygon) }
    val infiniteTransition = rememberInfiniteTransition(label = "ExpressiveCrestMotion")

    val morphProgress by if (reducedMotion) {
        remember { mutableStateOf(0.25f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = morphDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "CrestMorph"
        )
    }

    val rotation by if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = rotationDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "CrestRotation"
        )
    }

    val breathe by if (reducedMotion) {
        remember { mutableStateOf(1f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "CrestBreathe"
        )
    }

    val animatedColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(280),
        label = "CrestBgColor"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = breathe
                    scaleY = breathe
                }
                .background(
                    color = animatedColor,
                    shape = MorphPolygonShape(morph, { morphProgress })
                )
        )
        content()
    }
}

@Composable
private fun OnboardingPageIndicator(
    pageCount: Int,
    currentPage: Int
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 26.dp else 7.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "IndicatorWidth$index"
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
                animationSpec = tween(220),
                label = "IndicatorColor$index"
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
private fun OnboardingPageScaffold(
    visualStage: @Composable (maxStageHeight: Dp) -> Unit,
    title: String,
    subtitle: String,
    badgeContent: (@Composable () -> Unit)? = null,
    extraContent: (@Composable () -> Unit)? = null
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        val compactHeight = maxHeight < 620.dp
        val visualMaxHeight = (maxHeight * if (extraContent != null) 0.43f else 0.56f)
            .coerceIn(190.dp, 400.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (compactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(visualMaxHeight),
                contentAlignment = Alignment.Center
            ) {
                visualStage(visualMaxHeight)
            }

            if (badgeContent != null) {
                Spacer(modifier = Modifier.height(14.dp))
                badgeContent()
            }

            if (extraContent != null) {
                Spacer(modifier = Modifier.height(14.dp))
                extraContent()
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                fontFamily = expressiveHeadingFont,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 330.dp)
            )
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Page 0: Welcome — Spaced Fanned Gallery Deck + Monochrome App Icon Crest
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun WelcomeOnboardingPage(
    pageOffset: Float,
    isActive: Boolean,
    reducedMotion: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "WelcomeFloat")
    val floatY by if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "FloatY"
        )
    }
    val entranceScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "WelcomeScale"
    )

    OnboardingPageScaffold(
        title = "Welcome to Pixel Gallery",
        subtitle = "Keep every photo and video organized, editable, and private—right on your device.",
        visualStage = { maxH ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = entranceScale
                        scaleY = entranceScale
                    },
                contentAlignment = Alignment.Center
            ) {
                // Keep all 3 fanned cards overlapping gently like a deck while ensuring side card content stays legible
                val availableW = maxWidth
                val cardW = (availableW * 0.42f).coerceIn(118.dp, 148.dp).coerceAtMost(maxH * 0.48f)
                val cardH = (cardW * 1.38f).coerceAtMost(maxH * 0.88f)
                val fanSpread = ((availableW - cardW) * 0.47f).coerceIn(74.dp, 102.dp)

                // Left Card: Offline AI Search & Coastal Shot
                HeroDeckCard(
                    tag = "Search",
                    title = "Instant Recall",
                    meta = "Objects • Places",
                    icon = FontIcons.Search,
                    cardWidth = cardW,
                    cardHeight = cardH,
                    modifier = Modifier
                        .zIndex(1f)
                        .graphicsLayer {
                            translationX = -fanSpread.toPx() - pageOffset * 40.dp.toPx()
                            translationY = 18.dp.toPx() - floatY * 0.7f * density
                            rotationZ = -11f
                        }
                ) {
                    GalleryArtCoastalSearchScene(
                        skyTop = MaterialTheme.colorScheme.secondaryContainer,
                        skyHorizon = MaterialTheme.colorScheme.tertiaryContainer,
                        sunColor = MaterialTheme.colorScheme.tertiary,
                        waterColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                        lensRim = MaterialTheme.colorScheme.surface,
                        sparkleTint = MaterialTheme.colorScheme.primary
                    )
                }

                // Right Card: Before/After Studio Grade & Vault
                HeroDeckCard(
                    tag = "Studio",
                    title = "Edit & Vault",
                    meta = "Filters • AES-256",
                    icon = FontIcons.AutoFixHigh,
                    cardWidth = cardW,
                    cardHeight = cardH,
                    modifier = Modifier
                        .zIndex(2f)
                        .graphicsLayer {
                            translationX = fanSpread.toPx() + pageOffset * 40.dp.toPx()
                            translationY = 20.dp.toPx() + floatY * 0.65f * density
                            rotationZ = 11f
                        }
                ) {
                    GalleryArtBeforeAfterSplit(
                        rawSky = MaterialTheme.colorScheme.surfaceContainerHighest,
                        rawHill = MaterialTheme.colorScheme.outlineVariant,
                        gradedSkyTop = MaterialTheme.colorScheme.primaryContainer,
                        gradedSkyBottom = MaterialTheme.colorScheme.tertiaryContainer,
                        gradedSun = MaterialTheme.colorScheme.tertiary,
                        gradedHill = MaterialTheme.colorScheme.primary,
                        sliderColor = MaterialTheme.colorScheme.surface
                    )
                }

                // Center Hero Card: Flagship Twilight Lake Photograph
                HeroDeckCard(
                    tag = "Gallery",
                    title = "Pure Clarity",
                    meta = "48 MP • Ultra HDR",
                    icon = FontIcons.CameraAlt,
                    cardWidth = cardW,
                    cardHeight = cardH,
                    elevated = true,
                    modifier = Modifier
                        .zIndex(3f)
                        .graphicsLayer {
                            translationX = -pageOffset * 16.dp.toPx()
                            translationY = -10.dp.toPx() + floatY * density
                        }
                ) {
                    GalleryArtTwilightLakePhoto(
                        skyTop = MaterialTheme.colorScheme.primaryContainer,
                        skyGlow = MaterialTheme.colorScheme.tertiaryContainer,
                        sunColor = MaterialTheme.colorScheme.tertiary,
                        ridgeFar = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                        ridgeNear = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        waterColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        reticleColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f)
                    )
                }
            }
        },
        badgeContent = {
            ExpressiveMorphingCrest(
                startPolygon = MaterialShapes.Cookie7Sided,
                endPolygon = MaterialShapes.Flower,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                size = 86.dp,
                reducedMotion = reducedMotion,
                morphDurationMs = 3600,
                rotationDurationMs = 24000
            ) {
                // Monochrome adaptive app icon fills ~42% of its 108dp viewport, so size cleanly fills crest
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                    contentDescription = "Pixel Gallery icon",
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                    modifier = Modifier.size(82.dp)
                )
            }
        }
    )
}

@Composable
private fun HeroDeckCard(
    tag: String,
    title: String,
    meta: String,
    icon: String,
    cardWidth: Dp,
    cardHeight: Dp,
    elevated: Boolean = false,
    modifier: Modifier = Modifier,
    artwork: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.size(width = cardWidth, height = cardHeight),
        shape = RoundedCornerShape(22.dp),
        color = if (elevated) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        tonalElevation = if (elevated) 6.dp else 2.dp,
        shadowElevation = if (elevated) 10.dp else 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (elevated) 0.72f else 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    FontIcon(
                        unicode = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        size = 11.sp
                    )
                }
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                artwork()
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp
            )
        }
    }
}

/**
 * Screen-matched Photo Art #1: Scenic twilight lake reflection + camera focus reticle.
 */
@Composable
private fun GalleryArtTwilightLakePhoto(
    skyTop: Color,
    skyGlow: Color,
    sunColor: Color,
    ridgeFar: Color,
    ridgeNear: Color,
    waterColor: Color,
    reticleColor: Color,
    showReticle: Boolean = true
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val horizonY = size.height * 0.62f

        // Atmospheric twilight sky
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(skyTop, skyGlow),
                startY = 0f,
                endY = horizonY
            ),
            size = Size(size.width, horizonY)
        )

        // Glowing setting sun halo
        val sunCenter = Offset(size.width * 0.64f, size.height * 0.38f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(sunColor.copy(alpha = 0.45f), Color.Transparent),
                center = sunCenter,
                radius = size.minDimension * 0.34f
            ),
            radius = size.minDimension * 0.34f,
            center = sunCenter
        )
        drawCircle(
            color = sunColor,
            radius = size.minDimension * 0.14f,
            center = sunCenter
        )

        // Far layered silhouette ridge
        val farPath = Path().apply {
            moveTo(0f, horizonY)
            lineTo(0f, size.height * 0.48f)
            quadraticTo(size.width * 0.25f, size.height * 0.36f, size.width * 0.52f, size.height * 0.52f)
            quadraticTo(size.width * 0.78f, size.height * 0.44f, size.width, size.height * 0.50f)
            lineTo(size.width, horizonY)
            close()
        }
        drawPath(farPath, color = ridgeFar)

        // Foreground headland silhouette
        val nearPath = Path().apply {
            moveTo(0f, horizonY)
            lineTo(0f, size.height * 0.55f)
            quadraticTo(size.width * 0.28f, size.height * 0.48f, size.width * 0.58f, horizonY)
            close()
        }
        drawPath(nearPath, color = ridgeNear)

        // Calm lake reflection below horizon
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(ridgeFar.copy(alpha = 0.45f), waterColor),
                startY = horizonY,
                endY = size.height
            ),
            topLeft = Offset(0f, horizonY),
            size = Size(size.width, size.height - horizonY)
        )

        // Soft sun reflection ripples across water
        val rippleWidths = listOf(0.28f, 0.2f, 0.14f)
        rippleWidths.forEachIndexed { idx, wRatio ->
            val ry = horizonY + (idx + 1) * (size.height - horizonY) * 0.22f
            val rw = size.width * wRatio
            drawLine(
                color = sunColor.copy(alpha = 0.65f - idx * 0.16f),
                start = Offset(sunCenter.x - rw * 0.5f, ry),
                end = Offset(sunCenter.x + rw * 0.5f, ry),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (showReticle) {
            val pad = size.minDimension * 0.11f
            val bracket = size.minDimension * 0.13f
            val strokeW = 1.6.dp.toPx()
            drawLine(reticleColor, Offset(pad, pad + bracket), Offset(pad, pad), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(pad, pad), Offset(pad + bracket, pad), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(size.width - pad - bracket, pad), Offset(size.width - pad, pad), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bracket), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(pad, size.height - pad - bracket), Offset(pad, size.height - pad), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(pad, size.height - pad), Offset(pad + bracket, size.height - pad), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(size.width - pad - bracket, size.height - pad), Offset(size.width - pad, size.height - pad), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(reticleColor, Offset(size.width - pad, size.height - pad - bracket), Offset(size.width - pad, size.height - pad), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
    }
}

/**
 * Screen-matched Photo Art #2: Warm coastal sunset ocean + frosted AI search magnifier overlay.
 */
@Composable
private fun GalleryArtCoastalSearchScene(
    skyTop: Color,
    skyHorizon: Color,
    sunColor: Color,
    waterColor: Color,
    lensRim: Color,
    sparkleTint: Color,
    showLens: Boolean = true
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val seaY = size.height * 0.58f
        drawRect(
            brush = Brush.verticalGradient(listOf(skyTop, skyHorizon), 0f, seaY),
            size = Size(size.width, seaY)
        )
        drawCircle(
            color = sunColor.copy(alpha = 0.88f),
            radius = size.minDimension * 0.16f,
            center = Offset(size.width * 0.34f, size.height * 0.36f)
        )

        // Stylized ocean waves
        drawRect(
            brush = Brush.verticalGradient(listOf(waterColor, waterColor.copy(alpha = 0.65f)), seaY, size.height),
            topLeft = Offset(0f, seaY),
            size = Size(size.width, size.height - seaY)
        )
        val wavePath = Path().apply {
            moveTo(0f, seaY + size.height * 0.1f)
            quadraticTo(size.width * 0.32f, seaY + size.height * 0.04f, size.width * 0.62f, seaY + size.height * 0.12f)
            quadraticTo(size.width * 0.85f, seaY + size.height * 0.16f, size.width, seaY + size.height * 0.09f)
        }
        drawPath(
            path = wavePath,
            color = lensRim.copy(alpha = 0.45f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )

        if (showLens) {
            // Frosted AI magnifying lens near bottom-right corner
            val lcx = size.width * 0.68f
            val lcy = size.height * 0.66f
            val lr = size.minDimension * 0.21f
            drawLine(
                color = lensRim,
                start = Offset(lcx + lr * 0.68f, lcy + lr * 0.68f),
                end = Offset(lcx + lr * 1.25f, lcy + lr * 1.25f),
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = lensRim.copy(alpha = 0.28f), radius = lr, center = Offset(lcx, lcy))
            drawCircle(
                color = lensRim,
                radius = lr,
                center = Offset(lcx, lcy),
                style = Stroke(width = 2.4.dp.toPx())
            )
            // Tiny 4-point AI star inside lens
            val sr = lr * 0.42f
            val inner = sr * 0.25f
            val star = Path().apply {
                moveTo(lcx, lcy - sr)
                quadraticTo(lcx + inner, lcy - inner, lcx + sr, lcy)
                quadraticTo(lcx + inner, lcy + inner, lcx, lcy + sr)
                quadraticTo(lcx - inner, lcy + inner, lcx - sr, lcy)
                quadraticTo(lcx - inner, lcy - inner, lcx, lcy - sr)
                close()
            }
            drawPath(star, color = sparkleTint)
        }
    }
}

/**
 * Screen-matched Photo Art #3: Before/After split color-graded scene with slider handle.
 */
@Composable
private fun GalleryArtBeforeAfterSplit(
    rawSky: Color,
    rawHill: Color,
    gradedSkyTop: Color,
    gradedSkyBottom: Color,
    gradedSun: Color,
    gradedHill: Color,
    sliderColor: Color,
    splitFraction: Float = 0.48f
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val splitX = size.width * splitFraction
        val hillPath = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, size.height * 0.56f)
            quadraticTo(size.width * 0.34f, size.height * 0.38f, size.width * 0.66f, size.height * 0.6f)
            quadraticTo(size.width * 0.85f, size.height * 0.52f, size.width, size.height * 0.58f)
            lineTo(size.width, size.height)
            close()
        }

        // Left half: Original muted / flat profile
        clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
            drawRect(color = rawSky)
            drawCircle(
                color = rawHill.copy(alpha = 0.55f),
                radius = size.minDimension * 0.14f,
                center = Offset(size.width * 0.68f, size.height * 0.3f)
            )
            drawPath(hillPath, color = rawHill)
        }

        // Right half: Studio-graded vibrant Ultra HDR scene
        clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
            drawRect(brush = Brush.verticalGradient(listOf(gradedSkyTop, gradedSkyBottom)))
            drawCircle(
                color = gradedSun,
                radius = size.minDimension * 0.15f,
                center = Offset(size.width * 0.68f, size.height * 0.3f)
            )
            drawPath(hillPath, color = gradedHill)
        }

        // Crisp vertical split divider + central knob
        drawLine(
            color = sliderColor,
            start = Offset(splitX, 0f),
            end = Offset(splitX, size.height),
            strokeWidth = 2.dp.toPx()
        )
        drawCircle(
            color = sliderColor,
            radius = 7.dp.toPx(),
            center = Offset(splitX, size.height * 0.5f)
        )
        drawCircle(
            color = gradedHill,
            radius = 3.dp.toPx(),
            center = Offset(splitX, size.height * 0.5f)
        )
    }
}

/**
 * Screen-matched Mini Tile Art #4: Scanned Document / Smart Album receipt card preview.
 */
@Composable
private fun GalleryArtDocScanTile(
    deskBg: Color,
    paperColor: Color,
    inkPrimary: Color,
    inkSecondary: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(color = deskBg)
        val padW = size.width * 0.2f
        val padH = size.height * 0.14f
        drawRoundRect(
            color = paperColor,
            topLeft = Offset(padW, padH),
            size = Size(size.width - padW * 2f, size.height - padH * 2f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        val left = padW + size.width * 0.09f
        val rightWide = size.width - left
        drawLine(inkPrimary, Offset(left, size.height * 0.3f), Offset(left + (rightWide - left) * 0.55f, size.height * 0.3f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(inkSecondary, Offset(left, size.height * 0.44f), Offset(rightWide, size.height * 0.44f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(inkSecondary, Offset(left, size.height * 0.55f), Offset(rightWide * 0.9f, size.height * 0.55f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(inkSecondary, Offset(left, size.height * 0.66f), Offset(left + (rightWide - left) * 0.7f, size.height * 0.66f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}

/**
 * Screen-matched Mini Tile Art #5: Crescent moon & starry sky over night dunes.
 */
@Composable
private fun GalleryArtNightDunesTile(
    nightTop: Color,
    nightBottom: Color,
    moonColor: Color,
    duneColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(brush = Brush.verticalGradient(listOf(nightTop, nightBottom)))
        val mc = Offset(size.width * 0.7f, size.height * 0.28f)
        val mr = size.minDimension * 0.14f
        drawCircle(color = moonColor, radius = mr, center = mc)
        drawCircle(color = nightTop, radius = mr * 0.85f, center = Offset(mc.x - mr * 0.35f, mc.y - mr * 0.2f))

        // Crisp star specks
        listOf(
            Offset(0.22f, 0.22f),
            Offset(0.45f, 0.18f),
            Offset(0.32f, 0.42f),
            Offset(0.82f, 0.46f)
        ).forEach { pt ->
            drawCircle(color = moonColor.copy(alpha = 0.8f), radius = 1.4.dp.toPx(), center = Offset(size.width * pt.x, size.height * pt.y))
        }

        val dune = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, size.height * 0.68f)
            quadraticTo(size.width * 0.42f, size.height * 0.52f, size.width, size.height * 0.72f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(dune, color = duneColor)
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Page 1: Smart Search & Organized Albums — Animated Phone Preview
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun LibrarySearchOnboardingPage(
    isActive: Boolean,
    reducedMotion: Boolean
) {
    var demoStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(isActive, reducedMotion) {
        if (!isActive || reducedMotion) return@LaunchedEffect
        while (true) {
            delay(2300)
            demoStep = (demoStep + 1) % 3
        }
    }

    val captions = remember {
        listOf(
            "Pinch to switch Day & Month grid",
            "Explore Smart Albums automatically",
            "Search objects, dates, or places offline"
        )
    }

    OnboardingPageScaffold(
        title = "Find any moment fast",
        subtitle = "Browse your timeline, explore Smart Albums, and search offline by objects, places, or dates.",
        visualStage = { maxH ->
            val phoneH = (maxH * 0.94f).coerceIn(180.dp, 340.dp)
            val phoneW = phoneH * 0.53f
            PhonePreviewFrame(width = phoneW, height = phoneH) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    // Mini Search Bar synced with demoStep
                    Surface(
                        shape = CircleShape,
                        color = if (demoStep == 2) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (demoStep == 2) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FontIcon(
                                unicode = FontIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 12.sp
                            )
                            Text(
                                text = when (demoStep) {
                                    2 -> "\"Sunset\" • 24 items"
                                    1 -> "Smart Albums"
                                    else -> "Photos"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Animated 2x2 Mini Media Grid using screen-matched photo scenes
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniGridTile(
                                highlighted = demoStep == 2,
                                badge = if (demoStep == 1) "Nature" else null,
                                modifier = Modifier.weight(1f),
                                bg = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                GalleryArtTwilightLakePhoto(
                                    skyTop = MaterialTheme.colorScheme.primaryContainer,
                                    skyGlow = MaterialTheme.colorScheme.tertiaryContainer,
                                    sunColor = MaterialTheme.colorScheme.tertiary,
                                    ridgeFar = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                                    ridgeNear = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                    waterColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    reticleColor = Color.Transparent,
                                    showReticle = false
                                )
                            }
                            MiniGridTile(
                                highlighted = demoStep == 0,
                                badge = if (demoStep == 0) "0:14" else null,
                                modifier = Modifier.weight(1f),
                                bg = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                GalleryArtCoastalSearchScene(
                                    skyTop = MaterialTheme.colorScheme.secondaryContainer,
                                    skyHorizon = MaterialTheme.colorScheme.tertiaryContainer,
                                    sunColor = MaterialTheme.colorScheme.tertiary,
                                    waterColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                    lensRim = MaterialTheme.colorScheme.surface,
                                    sparkleTint = MaterialTheme.colorScheme.primary,
                                    showLens = false
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniGridTile(
                                highlighted = demoStep == 1,
                                badge = if (demoStep == 1) "Docs" else null,
                                modifier = Modifier.weight(1f),
                                bg = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                GalleryArtDocScanTile(
                                    deskBg = MaterialTheme.colorScheme.secondaryContainer,
                                    paperColor = MaterialTheme.colorScheme.surface,
                                    inkPrimary = MaterialTheme.colorScheme.primary,
                                    inkSecondary = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            MiniGridTile(
                                highlighted = demoStep == 2,
                                badge = if (demoStep == 2) "Dusk" else null,
                                modifier = Modifier.weight(1f),
                                bg = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                GalleryArtNightDunesTile(
                                    nightTop = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    nightBottom = MaterialTheme.colorScheme.secondaryContainer,
                                    moonColor = MaterialTheme.colorScheme.tertiary,
                                    duneColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Mini Expressive Floating Bottom Nav synced with demoStep
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniNavChip(icon = FontIcons.Home, selected = demoStep == 0)
                            MiniNavChip(icon = FontIcons.Person, selected = demoStep == 1)
                            MiniNavChip(icon = FontIcons.Search, selected = demoStep == 2)
                        }
                    }
                }
            }
        },
        extraContent = {
            DemoCaptionPill(
                stepCount = 3,
                activeStep = demoStep,
                caption = captions[demoStep]
            )
        }
    )
}

/* ──────────────────────────────────────────────────────────────────────────
 * Page 2: Built-in Editor & Encrypted Vault + Working App Lock Toggle
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun EditorVaultOnboardingPage(
    isActive: Boolean,
    reducedMotion: Boolean,
    appLockEnabled: Boolean,
    onToggleAppLock: (Boolean) -> Unit
) {
    var demoStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive, reducedMotion) {
        if (!isActive || reducedMotion) return@LaunchedEffect
        while (true) {
            delay(2300)
            demoStep = (demoStep + 1) % 3
        }
    }

    val captions = remember {
        listOf(
            "Crop, straighten & fine-tune lighting",
            "Apply filters & markup non-destructively",
            "Protect gallery & Vault with App Lock"
        )
    }

    OnboardingPageScaffold(
        title = "Edit & protect locally",
        subtitle = "Adjust lighting, crop, filters, and markup with Ultra HDR intact, or lock your gallery & Private Vault.",
        visualStage = { maxH ->
            val phoneH = (maxH * 0.94f).coerceIn(180.dp, 340.dp)
            val phoneW = phoneH * 0.53f
            PhonePreviewFrame(width = phoneW, height = phoneH) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (demoStep == 2) "App Lock & Vault" else "Studio Editor",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = if (demoStep == 2) "AES-256" else "Replace",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Center Editor / Vault Stage
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = demoStep == 2,
                            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
                            label = "EditorVaultStage"
                        ) { isVault ->
                            if (isVault) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExpressiveMorphingCrest(
                                        startPolygon = MaterialShapes.Cookie9Sided,
                                        endPolygon = MaterialShapes.SoftBurst,
                                        containerColor = if (appLockEnabled) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        size = 56.dp,
                                        reducedMotion = reducedMotion,
                                        morphDurationMs = 3400,
                                        rotationDurationMs = 18000
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Lock,
                                            contentDescription = null,
                                            tint = if (appLockEnabled) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            size = 22.sp
                                        )
                                    }
                                    Text(
                                        text = if (appLockEnabled) "App Lock On" else "Biometric & PIN",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else {
                                // Studio Editor Preview: Crop grid + handles (step 0) or Filter split + markup stroke (step 1)
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (demoStep == 0) {
                                        GalleryArtTwilightLakePhoto(
                                            skyTop = MaterialTheme.colorScheme.primaryContainer,
                                            skyGlow = MaterialTheme.colorScheme.tertiaryContainer,
                                            sunColor = MaterialTheme.colorScheme.tertiary,
                                            ridgeFar = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                                            ridgeNear = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                            waterColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            reticleColor = Color.Transparent,
                                            showReticle = false
                                        )
                                        // 3x3 crop rule-of-thirds overlay + corner L handles
                                        val handleColor = Color.White
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val inset = 12.dp.toPx()
                                            val left = inset
                                            val top = inset
                                            val right = size.width - inset
                                            val bottom = size.height - inset
                                            val cw = right - left
                                            val ch = bottom - top

                                            drawRect(
                                                color = Color.Black.copy(alpha = 0.34f),
                                                topLeft = Offset.Zero,
                                                size = Size(size.width, top)
                                            )
                                            drawRect(
                                                color = Color.Black.copy(alpha = 0.34f),
                                                topLeft = Offset(0f, bottom),
                                                size = Size(size.width, size.height - bottom)
                                            )

                                            drawRect(
                                                color = handleColor.copy(alpha = 0.85f),
                                                topLeft = Offset(left, top),
                                                size = Size(cw, ch),
                                                style = Stroke(width = 1.2.dp.toPx())
                                            )
                                            // Rule of thirds lines
                                            drawLine(handleColor.copy(alpha = 0.45f), Offset(left + cw / 3f, top), Offset(left + cw / 3f, bottom), strokeWidth = 0.8.dp.toPx())
                                            drawLine(handleColor.copy(alpha = 0.45f), Offset(left + cw * 2f / 3f, top), Offset(left + cw * 2f / 3f, bottom), strokeWidth = 0.8.dp.toPx())
                                            drawLine(handleColor.copy(alpha = 0.45f), Offset(left, top + ch / 3f), Offset(right, top + ch / 3f), strokeWidth = 0.8.dp.toPx())
                                            drawLine(handleColor.copy(alpha = 0.45f), Offset(left, top + ch * 2f / 3f), Offset(right, top + ch * 2f / 3f), strokeWidth = 0.8.dp.toPx())

                                            // Bold white corner L-handles
                                            val arm = 8.dp.toPx()
                                            val hw = 2.5.dp.toPx()
                                            drawLine(handleColor, Offset(left, top + arm), Offset(left, top), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(left, top), Offset(left + arm, top), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(right - arm, top), Offset(right, top), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(right, top), Offset(right, top + arm), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(left, bottom - arm), Offset(left, bottom), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(left, bottom), Offset(left + arm, bottom), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(right - arm, bottom), Offset(right, bottom), strokeWidth = hw, cap = StrokeCap.Round)
                                            drawLine(handleColor, Offset(right, bottom - arm), Offset(right, bottom), strokeWidth = hw, cap = StrokeCap.Round)
                                        }
                                    } else {
                                        GalleryArtBeforeAfterSplit(
                                            rawSky = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            rawHill = MaterialTheme.colorScheme.outlineVariant,
                                            gradedSkyTop = MaterialTheme.colorScheme.primaryContainer,
                                            gradedSkyBottom = MaterialTheme.colorScheme.tertiaryContainer,
                                            gradedSun = MaterialTheme.colorScheme.tertiary,
                                            gradedHill = MaterialTheme.colorScheme.primary,
                                            sliderColor = Color.White,
                                            splitFraction = 0.42f
                                        )
                                        val brushInk = MaterialTheme.colorScheme.tertiary
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            // Sweeping markup pen stroke over graded side
                                            val markup = Path().apply {
                                                moveTo(size.width * 0.54f, size.height * 0.48f)
                                                cubicTo(
                                                    size.width * 0.66f, size.height * 0.32f,
                                                    size.width * 0.78f, size.height * 0.62f,
                                                    size.width * 0.9f, size.height * 0.42f
                                                )
                                            }
                                            drawPath(
                                                path = markup,
                                                color = brushInk,
                                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Mini Tool Bar inside mockup
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MiniNavChip(icon = FontIcons.Crop, selected = demoStep == 0)
                        MiniNavChip(icon = FontIcons.AutoFixHigh, selected = demoStep == 1)
                        MiniNavChip(icon = FontIcons.Lock, selected = demoStep == 2)
                    }
                }
            }
        },
        extraContent = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DemoCaptionPill(
                    stepCount = 3,
                    activeStep = demoStep,
                    caption = captions[demoStep]
                )

                // Working App Lock toggle connected directly to SettingsDataStore
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (appLockEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onToggleAppLock(!appLockEnabled)
                                demoStep = 2
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FontIcon(
                            unicode = FontIcons.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            size = 18.sp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Lock",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (appLockEnabled) {
                                    "Enabled • Locks Pixel Gallery with biometrics/PIN"
                                } else {
                                    "Lock Pixel Gallery & Vault access with biometrics"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        com.prantiux.pixelgallery.ui.screens.settings.ExpressiveSwitch(
                            checked = appLockEnabled,
                            onCheckedChange = { enabled ->
                                onToggleAppLock(enabled)
                                demoStep = 2
                            }
                        )
                    }
                }
            }
        }
    )
}

/* ──────────────────────────────────────────────────────────────────────────
 * Page 3: Necessary Permissions (Photos & Videos + MANAGE_MEDIA)
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun PermissionsOnboardingPage(
    mediaGranted: Boolean,
    manageMediaGranted: Boolean,
    isCheckingPermission: Boolean,
    showSettingsPrompt: Boolean,
    reducedMotion: Boolean,
    onRequestMediaPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestManageMedia: () -> Unit
) {
    val allGranted = mediaGranted && manageMediaGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Expressive Morphing & Rotating Shield Crest
        ExpressiveMorphingCrest(
            startPolygon = MaterialShapes.Cookie9Sided,
            endPolygon = MaterialShapes.Cookie12Sided,
            containerColor = if (allGranted) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            size = 96.dp,
            reducedMotion = reducedMotion,
            morphDurationMs = 3800,
            rotationDurationMs = 26000
        ) {
            FontIcon(
                unicode = if (allGranted) FontIcons.Check else FontIcons.PrivacyTip,
                contentDescription = null,
                tint = if (allGranted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                size = 34.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Necessary permissions",
            fontFamily = expressiveHeadingFont,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Allow photo access to load your library, and turn on media management to replace, trash, or delete using Pixel Gallery's own confirmations.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 330.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        if (isCheckingPermission) {
            EchoLoadingIndicator(
                modifier = Modifier.size(56.dp),
                size = 44.dp,
                label = "Checking permissions..."
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OnboardingPermissionCard(
                icon = FontIcons.Image,
                title = "Photos & videos",
                badge = "Required",
                description = "Display your gallery, read EXIF details, and edit images locally.",
                isGranted = mediaGranted,
                buttonLabel = "Grant",
                onActionClick = onRequestMediaPermission
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                OnboardingPermissionCard(
                    icon = FontIcons.AutoFixHigh,
                    title = "Media management",
                    badge = "Recommended",
                    description = "Skip repetitive Android system confirmation popups on delete and edits.",
                    isGranted = manageMediaGranted,
                    buttonLabel = "Allow",
                    onActionClick = onRequestManageMedia
                )
            }
        }

        AnimatedVisibility(visible = showSettingsPrompt && !mediaGranted) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Media permission is required to browse your gallery.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Open App Settings",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionCard(
    icon: String,
    title: String,
    badge: String,
    description: String,
    isGranted: Boolean,
    buttonLabel: String,
    onActionClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(250),
        label = "PermCardBg"
    )
    Surface(
        onClick = { if (!isGranted) onActionClick() },
        enabled = !isGranted,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (isGranted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = if (isGranted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                FontIcon(
                    unicode = if (isGranted) FontIcons.Check else icon,
                    contentDescription = null,
                    tint = if (isGranted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    size = 18.sp
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // FlowRow lets title + badge wrap cleanly to a neat second row instead of slicing badge text mid-word
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.wrapContentWidth()
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    lineHeight = 17.sp
                )
            }

            if (isGranted) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.wrapContentWidth()
                ) {
                    Text(
                        text = "Allowed",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                Surface(
                    onClick = onActionClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                        .wrapContentWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Page 4: Ready — Large Morphing Seal + One-Shot Burst Particles Behind Crest
 * ────────────────────────────────────────────────────────────────────────── */
private enum class CelebrationParticleKind {
    SPARKLE,
    RIBBON,
    RING,
    DOT
}

private data class CelebrationParticleSpec(
    val angleRad: Float,
    val maxTravelDp: Float,
    val sizeDp: Float,
    val spinDeg: Float,
    val kind: CelebrationParticleKind,
    val colorSlot: Int,
    val delayFraction: Float
)

@Composable
internal fun CelebrationCheckSealStage(
    isActive: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    crestOffsetY: Dp = (-12).dp,
    sealSize: Dp = 136.dp
) {
    val sealScale = remember { Animatable(if (reducedMotion) 1f else 0.68f) }
    val checkProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val particleProgress = remember { Animatable(0f) }

    LaunchedEffect(isActive, reducedMotion) {
        if (!isActive) {
            if (!reducedMotion) {
                particleProgress.snapTo(0f)
            }
            return@LaunchedEffect
        }
        if (reducedMotion) {
            sealScale.snapTo(1f)
            checkProgress.snapTo(1f)
            particleProgress.snapTo(0f)
        } else {
            sealScale.snapTo(0.68f)
            checkProgress.snapTo(0f)
            particleProgress.snapTo(0f)
            launch {
                sealScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                delay(100)
                particleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2500, easing = LinearEasing)
                )
            }
            delay(130)
            checkProgress.animateTo(1f, animationSpec = tween(440, easing = FastOutSlowInEasing))
        }
    }

    val particles = remember {
        val count = 26
        List(count) { idx ->
            val goldenStep = (idx * 2.399963f) + 0.25f
            val angle = (idx.toFloat() / count) * (2f * PI.toFloat()) + sin(goldenStep) * 0.14f
            CelebrationParticleSpec(
                angleRad = angle,
                maxTravelDp = 76f + (idx % 5) * 14f,
                sizeDp = when (idx % 4) {
                    0 -> 11f
                    1 -> 9f
                    2 -> 7.5f
                    else -> 6f
                },
                spinDeg = if (idx % 2 == 0) 240f + (idx % 4) * 50f else -(220f + (idx % 3) * 60f),
                kind = CelebrationParticleKind.entries[idx % CelebrationParticleKind.entries.size],
                colorSlot = idx % 4,
                delayFraction = (idx % 3) * 0.03f
            )
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(188.dp),
        contentAlignment = Alignment.Center
    ) {
        // One-shot particles bursting FROM BEHIND the raised morphing seal, then fading away cleanly
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rawT = particleProgress.value
            if (reducedMotion || rawT <= 0f || rawT >= 1f) return@Canvas

            val cx = size.width / 2f
            val cy = size.height / 2f + crestOffsetY.toPx()
            val startOffsetPx = 38.dp.toPx()

            particles.forEach { spec ->
                val localT = ((rawT - spec.delayFraction) / (1f - spec.delayFraction)).coerceIn(0f, 1f)
                if (localT <= 0f) return@forEach

                val easeOut = 1f - (1f - localT).pow(3)
                val travelPx = startOffsetPx + spec.maxTravelDp.dp.toPx() * easeOut
                val gravityPx = 14.dp.toPx() * localT * localT
                val px = cx + cos(spec.angleRad) * travelPx
                val py = cy + sin(spec.angleRad) * travelPx + gravityPx

                val fadeInAlpha = (localT / 0.12f).coerceIn(0f, 1f)
                val fadeOutAlpha = if (localT < 0.55f) 1f else (1f - (localT - 0.55f) / 0.45f).coerceIn(0f, 1f)
                val alpha = (fadeInAlpha * fadeOutAlpha).coerceIn(0f, 1f)
                if (alpha <= 0.01f) return@forEach

                val popScale = if (localT < 0.25f) 0.5f + 0.5f * (localT / 0.25f) else 1f - 0.25f * ((localT - 0.25f) / 0.75f)
                val pSizePx = spec.sizeDp.dp.toPx() * popScale
                val spin = spec.spinDeg * easeOut

                val baseColor = when (spec.colorSlot) {
                    0 -> primary
                    1 -> tertiary
                    2 -> secondary
                    else -> primaryContainer
                }.copy(alpha = alpha * 0.92f)

                when (spec.kind) {
                    CelebrationParticleKind.SPARKLE -> {
                        rotate(degrees = spin, pivot = Offset(px, py)) {
                            val r = pSizePx * 0.65f
                            val inner = r * 0.26f
                            val starPath = Path().apply {
                                moveTo(px, py - r)
                                quadraticTo(px + inner * 0.4f, py - inner * 0.4f, px + r, py)
                                quadraticTo(px + inner * 0.4f, py + inner * 0.4f, px, py + r)
                                quadraticTo(px - inner * 0.4f, py + inner * 0.4f, px - r, py)
                                quadraticTo(px - inner * 0.4f, py - inner * 0.4f, px, py - r)
                                close()
                            }
                            drawPath(path = starPath, color = baseColor)
                        }
                    }
                    CelebrationParticleKind.RIBBON -> {
                        rotate(degrees = spin, pivot = Offset(px, py)) {
                            val w = pSizePx * 1.15f
                            val h = pSizePx * 0.44f
                            drawRoundRect(
                                color = baseColor,
                                topLeft = Offset(px - w / 2f, py - h / 2f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(h / 2f, h / 2f)
                            )
                        }
                    }
                    CelebrationParticleKind.RING -> {
                        drawCircle(
                            color = baseColor,
                            radius = pSizePx * 0.48f,
                            center = Offset(px, py),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                    CelebrationParticleKind.DOT -> {
                        drawCircle(
                            color = baseColor,
                            radius = pSizePx * 0.42f,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }

        ExpressiveMorphingCrest(
            startPolygon = MaterialShapes.Cookie12Sided,
            endPolygon = MaterialShapes.VerySunny,
            containerColor = primaryContainer,
            size = sealSize,
            reducedMotion = reducedMotion,
            morphDurationMs = 3600,
            rotationDurationMs = 24000,
            modifier = Modifier
                .offset(y = crestOffsetY)
                .graphicsLayer {
                    scaleX = sealScale.value
                    scaleY = sealScale.value
                }
        ) {
            Canvas(modifier = Modifier.size(sealSize * 0.43f)) {
                val p1 = Offset(size.width * 0.2f, size.height * 0.54f)
                val p2 = Offset(size.width * 0.42f, size.height * 0.76f)
                val p3 = Offset(size.width * 0.82f, size.height * 0.26f)
                val path = Path()
                val t = checkProgress.value.coerceIn(0f, 1f)
                if (t > 0f) {
                    path.moveTo(p1.x, p1.y)
                    val firstLeg = (t / 0.4f).coerceIn(0f, 1f)
                    path.lineTo(
                        p1.x + (p2.x - p1.x) * firstLeg,
                        p1.y + (p2.y - p1.y) * firstLeg
                    )
                    if (t > 0.4f) {
                        val secondLeg = ((t - 0.4f) / 0.6f).coerceIn(0f, 1f)
                        path.lineTo(
                            p2.x + (p3.x - p2.x) * secondLeg,
                            p2.y + (p3.y - p2.y) * secondLeg
                        )
                    }
                    drawPath(
                        path = path,
                        color = onPrimaryContainer,
                        style = Stroke(
                            width = 5.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadyOnboardingPage(
    isActive: Boolean,
    reducedMotion: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CelebrationCheckSealStage(
            isActive = isActive,
            reducedMotion = reducedMotion,
            crestOffsetY = (-12).dp,
            sealSize = 136.dp
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Three compact Pixel Gallery quick tips
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReadyTipPill(
                icon = FontIcons.MotionPhotosPlay,
                text = "Play Motion Photos live and export crisp still frames from any video"
            )
            ReadyTipPill(
                icon = FontIcons.Favorite,
                text = "Favourite, hide, or organize albums from the 3-dot menu"
            )
            ReadyTipPill(
                icon = FontIcons.Settings,
                text = "Customize theme, Vault PIN & App Lock in Settings"
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "You're all set",
            fontFamily = expressiveHeadingFont,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Your library is ready to explore.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FontIcon(
                unicode = FontIcons.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                size = 14.sp
            )
            Text(
                text = "100% offline • Zero cloud uploads",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ReadyTipPill(
    icon: String,
    text: String
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                FontIcon(
                    unicode = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 15.sp
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Shared Preview Mockup Primitives
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun PhonePreviewFrame(
    width: Dp,
    height: Dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.size(width = width, height = height),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal simulated status bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "9:41",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(7.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), CircleShape)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun MiniGridTile(
    highlighted: Boolean,
    badge: String?,
    bg: Color,
    modifier: Modifier = Modifier,
    artwork: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = tween(250),
        label = "TileBorder"
    )
    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(if (highlighted) 1.5.dp else 0.75.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            artwork()
            if (badge != null) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniNavChip(
    icon: String,
    selected: Boolean
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "MiniNavBg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "MiniNavTint"
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        FontIcon(
            unicode = icon,
            contentDescription = null,
            tint = tint,
            size = 13.sp
        )
    }
}

@Composable
private fun DemoCaptionPill(
    stepCount: Int,
    activeStep: Int,
    caption: String
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(stepCount) { idx ->
                    Box(
                        modifier = Modifier
                            .size(if (idx == activeStep) 7.dp else 5.dp)
                            .background(
                                color = if (idx == activeStep) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape
                            )
                    )
                }
            }
            AnimatedContent(
                targetState = caption,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "CaptionText"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
