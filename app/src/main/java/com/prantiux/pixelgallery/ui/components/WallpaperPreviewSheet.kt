package com.prantiux.pixelgallery.ui.components

import android.app.WallpaperManager
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.WallpaperUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WallpaperTargetOption(
    val label: String,
    val flags: Int
) {
    HOME("Home", WallpaperManager.FLAG_SYSTEM),
    LOCK("Lock", WallpaperManager.FLAG_LOCK),
    BOTH("Both", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WallpaperPreviewSheet(
    uri: Uri,
    mimeType: String,
    onDismiss: () -> Unit,
    onApplied: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val displayMetrics = context.resources.displayMetrics
    val screenAspectRatio = remember(displayMetrics.widthPixels, displayMetrics.heightPixels) {
        if (displayMetrics.heightPixels > 0) {
            (displayMetrics.widthPixels.toFloat() / displayMetrics.heightPixels.toFloat()).coerceIn(0.42f, 0.72f)
        } else {
            9f / 19.5f
        }
    }

    var selectedTarget by remember { mutableStateOf(WallpaperTargetOption.BOTH) }
    var previewAsLockScreen by remember { mutableStateOf(true) }
    var isApplying by remember { mutableStateOf(false) }

    var zoomScale by remember(uri) { mutableFloatStateOf(1f) }
    var panNormX by remember(uri) { mutableFloatStateOf(0f) }
    var panNormY by remember(uri) { mutableFloatStateOf(0f) }

    val timeLabel = remember {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())
    }
    val dateLabel = remember {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isApplying) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(MaterialShapes.Cookie6Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    FontIcon(
                        unicode = FontIcons.Wallpaper,
                        contentDescription = null,
                        size = 22.sp,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Set as wallpaper",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pinch or drag preview to adjust framing",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick Lock / Home visual preview toggle
                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        previewAsLockScreen = !previewAsLockScreen
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        FontIcon(
                            unicode = if (previewAsLockScreen) FontIcons.Lock else FontIcons.GridView,
                            contentDescription = null,
                            size = 15.sp,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (previewAsLockScreen) "Lock UI" else "Home UI",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interactive phone-screen preview
            BoxWithConstraints(
                modifier = Modifier
                    .height(290.dp)
                    .aspectRatio(screenAspectRatio)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black)
                    .border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(28.dp)
                    )
            ) {
                val density = LocalDensity.current
                val boxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val boxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(uri) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newZoom = (zoomScale * zoom).coerceIn(1f, 4f)
                                val maxOffsetX = (boxWidthPx * (newZoom - 1f) / 2f) + (boxWidthPx * 0.25f)
                                val maxOffsetY = (boxHeightPx * (newZoom - 1f) / 2f) + (boxHeightPx * 0.25f)
                                val curPxX = panNormX * maxOffsetX
                                val curPxY = panNormY * maxOffsetY
                                zoomScale = newZoom
                                panNormX = ((curPxX + pan.x) / maxOffsetX).coerceIn(-1f, 1f)
                                panNormY = ((curPxY + pan.y) / maxOffsetY).coerceIn(-1f, 1f)
                            }
                        }
                ) {
                    val tx = panNormX * (boxWidthPx * (zoomScale - 1f) / 2f)
                    val ty = panNormY * (boxHeightPx * (zoomScale - 1f) / 2f)

                    AsyncImage(
                        model = uri,
                        contentDescription = "Wallpaper preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = tx
                                translationY = ty
                            }
                    )

                    // Subtle top & bottom readability vignette for preview overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.28f)
                                    )
                                )
                            )
                    )

                    if (previewAsLockScreen) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = timeLabel,
                                color = Color.White,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Light,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = dateLabel,
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        // Home screen dock hint
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 18.dp, start = 16.dp, end = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.72f))
                                )
                            }
                        }
                    }

                    // Bottom pill gesture bar
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                            .width(46.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Expressive split target selector: Home / Lock / Both
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WallpaperTargetOption.entries.forEachIndexed { index, option ->
                    val isSelected = selectedTarget == option
                    val isFirst = index == 0
                    val isLast = index == WallpaperTargetOption.entries.lastIndex

                    val topStart by animateDpAsState(
                        targetValue = if (isSelected || isFirst) 26.dp else 6.dp,
                        animationSpec = tween(220),
                        label = "wpTargetTS$index"
                    )
                    val bottomStart by animateDpAsState(
                        targetValue = if (isSelected || isFirst) 26.dp else 6.dp,
                        animationSpec = tween(220),
                        label = "wpTargetBS$index"
                    )
                    val topEnd by animateDpAsState(
                        targetValue = if (isSelected || isLast) 26.dp else 6.dp,
                        animationSpec = tween(220),
                        label = "wpTargetTE$index"
                    )
                    val bottomEnd by animateDpAsState(
                        targetValue = if (isSelected || isLast) 26.dp else 6.dp,
                        animationSpec = tween(220),
                        label = "wpTargetBE$index"
                    )
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = tween(200),
                        label = "wpTargetColor$index"
                    )

                    Surface(
                        onClick = {
                            if (!isApplying && !isSelected) {
                                view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                                selectedTarget = option
                                previewAsLockScreen = option != WallpaperTargetOption.HOME
                            }
                        },
                        shape = RoundedCornerShape(
                            topStart = topStart,
                            topEnd = topEnd,
                            bottomStart = bottomStart,
                            bottomEnd = bottomEnd
                        ),
                        color = containerColor,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isSelected) {
                                FontIcon(
                                    unicode = FontIcons.Check,
                                    contentDescription = null,
                                    size = 16.sp,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Apply + System Setter actions (70% / 30%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (isApplying) return@Button
                        isApplying = true
                        scope.launch {
                            val ok = WallpaperUtils.applyFramedWallpaper(
                                context = context,
                                uri = uri,
                                targetFlags = selectedTarget.flags,
                                panNormalizedX = panNormX,
                                panNormalizedY = panNormY,
                                zoomScale = zoomScale,
                                viewportAspectRatio = screenAspectRatio
                            )
                            isApplying = false
                            if (ok) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                onApplied(selectedTarget.label)
                                onDismiss()
                            } else {
                                onError("Could not apply wallpaper")
                            }
                        }
                    },
                    enabled = !isApplying,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(0.68f)
                        .height(50.dp)
                ) {
                    if (isApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Applying…")
                    } else {
                        FontIcon(
                            unicode = FontIcons.Check,
                            contentDescription = null,
                            size = 18.sp,
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Apply wallpaper",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (isApplying) return@OutlinedButton
                        val launched = WallpaperUtils.tryLaunchOfficialSystemWallpaper(
                            context = context,
                            uri = uri,
                            mimeType = mimeType
                        ) || WallpaperUtils.launchWallpaperChooserFallback(
                            context = context,
                            uri = uri,
                            mimeType = mimeType
                        )
                        if (launched) {
                            onDismiss()
                        } else {
                            onError("No system wallpaper app found")
                        }
                    },
                    enabled = !isApplying,
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(0.32f)
                        .height(50.dp)
                ) {
                    Text(
                        text = "System",
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
