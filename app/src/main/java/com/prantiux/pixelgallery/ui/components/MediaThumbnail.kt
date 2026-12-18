@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)

package com.prantiux.pixelgallery.ui.components

import android.util.LruCache
import android.view.TextureView
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import com.prantiux.pixelgallery.image.MediaThumbnailRequest
import com.prantiux.pixelgallery.media.MediaCapabilitiesDetector
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.GridVideoPlayerPool
import com.prantiux.pixelgallery.ui.utils.LocalSharedTransitionScope
import com.prantiux.pixelgallery.ui.utils.PhotoGridBoundsTransform

object ThumbnailMemoryKeyRegistry {
    private val keys = LruCache<Long, String>(1024)

    fun put(itemId: Long, cacheKey: String) {
        synchronized(keys) {
            keys.put(itemId, cacheKey)
        }
    }

    fun get(itemId: Long): String? = synchronized(keys) { keys.get(itemId) }
}

/**
 * Isolated in-session memory-cache key registry strictly for unlocked Secure Folder items.
 * Cleared on vault lock/exit and never mixed with normal media cache keys or disk cache.
 */
object SecureThumbnailMemoryKeyRegistry {
    private val keys = LruCache<Long, String>(256)

    fun put(itemId: Long, cacheKey: String) {
        if (!cacheKey.startsWith("secure_")) return
        synchronized(keys) {
            keys.put(itemId, cacheKey)
        }
    }

    fun get(itemId: Long): String? = synchronized(keys) { keys.get(itemId) }

    fun clear() {
        synchronized(keys) {
            keys.evictAll()
        }
    }
}

private val PillShape50 = RoundedCornerShape(50)
private val DurationIconPillShape = RoundedCornerShape(
    topStartPercent = 50,
    bottomStartPercent = 50,
    topEndPercent = 15,
    bottomEndPercent = 15
)
private val DurationTextPillShape = RoundedCornerShape(
    topStartPercent = 15,
    bottomStartPercent = 15,
    topEndPercent = 50,
    bottomEndPercent = 50
)
private val SelectionCornerLarge = RoundedCornerShape(24.dp)
private val SelectionCornerMedium = RoundedCornerShape(16.dp)
private val SelectionCornerSmall = RoundedCornerShape(12.dp)
private val SelectionCornerTiny = RoundedCornerShape(8.dp)
private val PillBackgroundColor = Color.Black.copy(alpha = 0.65f)

private fun bucketThumbnailPx(rawPx: Int): Int {
    return when {
        rawPx <= 192 -> 192
        rawPx <= 256 -> 256
        rawPx <= 384 -> 384
        else -> 512
    }
}

/**
 * CANONICAL MEDIA THUMBNAIL COMPONENT
 *
 * Single high-throughput tile component used across all media grids.
 */
@Composable
fun MediaThumbnail(
    item: MediaItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showFavorite: Boolean = true,
    badgeType: String = "Duration with icon",
    badgeEnabled: Boolean = true,
    thumbnailQuality: String = "Automatic",
    isPlaying: Boolean = false,
    onVideoPlaybackComplete: (() -> Unit)? = null,
    thumbnailSizeDp: Dp? = null,
    sharedElementKey: String? = null,
    isSharedElementVisible: Boolean = true,
    isHiddenForOverlay: Boolean = false,
    areTileBadgesHidden: Boolean = false,
    elevateTileBadgesInOverlay: Boolean = false
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val fallbackScreenWidthDp = LocalConfiguration.current.screenWidthDp
    val thumbnailWidth = thumbnailSizeDp ?: (fallbackScreenWidthDp.dp / 4)

    val targetScaleValue = when {
        !isSelected -> 1f
        thumbnailWidth >= 80.dp -> 0.80f
        thumbnailWidth >= 65.dp -> 0.83f
        thumbnailWidth >= 52.dp -> 0.86f
        else -> 0.88f
    }
    val selectionScale by animateFloatAsState(
        targetValue = targetScaleValue,
        animationSpec = if (isSelected) {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium
            )
        } else {
            tween(durationMillis = 220, easing = FastOutSlowInEasing)
        },
        label = "selectionScale"
    )

    val innerShape = if (isSelected) {
        when {
            thumbnailWidth >= 80.dp -> SelectionCornerLarge
            thumbnailWidth >= 65.dp -> SelectionCornerMedium
            thumbnailWidth >= 52.dp -> SelectionCornerSmall
            else -> SelectionCornerTiny
        }
    } else {
        shape
    }

    val checkSize = when {
        thumbnailWidth >= 80.dp -> 24.dp
        thumbnailWidth >= 65.dp -> 20.dp
        thumbnailWidth >= 52.dp -> 17.dp
        else -> 14.dp
    }
    val checkPadding = when {
        thumbnailWidth >= 80.dp -> 8.dp
        thumbnailWidth >= 65.dp -> 5.dp
        thumbnailWidth >= 52.dp -> 4.dp
        else -> 3.dp
    }
    val overlayPadding = when {
        thumbnailWidth >= 80.dp -> 6.dp
        thumbnailWidth >= 65.dp -> 5.dp
        thumbnailWidth >= 52.dp -> 4.dp
        else -> 3.dp
    }

    val bucketPx = remember(thumbnailQuality, thumbnailWidth, density) {
        val tilePx = (thumbnailWidth.value * density).toInt().coerceAtLeast(96)
        val raw = when (thumbnailQuality) {
            "High" -> (tilePx * 1.5f).toInt().coerceIn(256, 512)
            "Standard" -> tilePx.coerceIn(192, 384)
            else -> tilePx.coerceIn(192, 448)
        }
        bucketThumbnailPx(raw)
    }

    val isSecure = item.uri.scheme == "secure"
    val useMediaStoreThumbnail = !isSecure && item.uri.scheme == "content"
    val cacheKey = remember(item.id, item.size, bucketPx, isSecure) {
        if (isSecure) {
            "secure_${com.prantiux.pixelgallery.data.SecureMediaRepository.getSessionEpoch()}_${item.uri}_${item.size}_${bucketPx}"
        } else {
            "${item.uri}_${item.size}_${bucketPx}_thumb_v3"
        }
    }

    val thumbnailModel = remember(item.uri, item.isVideo, useMediaStoreThumbnail) {
        if (useMediaStoreThumbnail) {
            MediaThumbnailRequest(item.uri, item.isVideo)
        } else {
            item.uri
        }
    }

    val imageRequest = remember(thumbnailModel, bucketPx, cacheKey, isSecure, context) {
        ImageRequest.Builder(context)
            .data(thumbnailModel)
            .size(Size(bucketPx, bucketPx))
            .apply {
                if (isSecure) {
                    SecureThumbnailMemoryKeyRegistry.put(item.id, cacheKey)
                    memoryCachePolicy(CachePolicy.ENABLED)
                    memoryCacheKey(cacheKey)
                    diskCachePolicy(CachePolicy.DISABLED)
                    networkCachePolicy(CachePolicy.DISABLED)
                } else {
                    ThumbnailMemoryKeyRegistry.put(item.id, cacheKey)
                    memoryCacheKey(cacheKey)
                    diskCacheKey(cacheKey)
                }
            }
            .build()
    }

    val placeholderColor = MaterialTheme.colorScheme.surfaceVariant
    val placeholderPainter = remember(placeholderColor) { ColorPainter(placeholderColor) }
    val sharedScope = LocalSharedTransitionScope.current
    val sharedElementModifier = if (sharedElementKey != null && sharedScope != null) {
        with(sharedScope) {
            Modifier.sharedElementWithCallerManagedVisibility(
                sharedContentState = rememberSharedContentState(key = sharedElementKey),
                visible = isSharedElementVisible,
                boundsTransform = PhotoGridBoundsTransform,
                clipInOverlayDuringTransition = OverlayClip(shape)
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(
                if (isHiddenForOverlay) Modifier.graphicsLayer { alpha = 0f } else Modifier
            )
            .then(
                if (isSelected) {
                    Modifier.background(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), shape = shape)
                } else {
                    Modifier
                }
            )
    ) {
        var isVideoRendered by remember(isPlaying, item.id) { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = selectionScale
                    scaleY = selectionScale
                }
                .then(if (isSelectionMode && !isSelected) Modifier.alpha(0.6f) else Modifier)
                .clip(innerShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.displayName,
                modifier = Modifier
                    .fillMaxSize()
                    .then(sharedElementModifier)
                    .graphicsLayer { alpha = if (isVideoRendered) 0f else 1f },
                contentScale = ContentScale.Crop,
                placeholder = placeholderPainter,
                error = placeholderPainter,
                fallback = placeholderPainter
            )

            if (isPlaying && item.isVideo) {
                var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

                DisposableEffect(item.uri, textureViewRef) {
                    val tv = textureViewRef
                    if (tv != null) {
                        GridVideoPlayerPool.attachAndPlay(
                            context = context,
                            uri = item.uri,
                            textureView = tv,
                            onFirstFrame = { isVideoRendered = true },
                            onPlaybackEnded = { onVideoPlaybackComplete?.invoke() }
                        )
                    }
                    onDispose {
                        isVideoRendered = false
                        GridVideoPlayerPool.detach(tv)
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            clipToOutline = true
                            textureViewRef = this
                        }
                    },
                    onRelease = { tv ->
                        GridVideoPlayerPool.detach(tv)
                        if (textureViewRef === tv) {
                            textureViewRef = null
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        val badgeInset = if (isSelected) overlayPadding + 6.dp else overlayPadding
        val compactBadgeLabel = remember(item.id, item.mimeType, item.width, item.height, item.isVideo) {
            val quickBadges = MediaCapabilitiesDetector.detectQuickBadges(item)
            when {
                quickBadges.isRaw -> "RAW"
                quickBadges.isBurst -> "BURST"
                quickBadges.is4k -> "4K"
                else -> null
            }
        }
        val showDurationBadge = item.isVideo && badgeEnabled
        val showCompactBadge = compactBadgeLabel != null && badgeEnabled && !isSelectionMode && thumbnailWidth >= 68.dp
        val showFavoriteBadge = item.isFavorite && showFavorite && !isSelectionMode

        if (showDurationBadge || showCompactBadge || showFavoriteBadge) {
            val tileBadgesAlpha by animateFloatAsState(
                targetValue = if (areTileBadgesHidden) 0f else 1f,
                animationSpec = if (areTileBadgesHidden) {
                    tween(
                        durationMillis = 150,
                        delayMillis = 0,
                        easing = FastOutLinearInEasing
                    )
                } else {
                    tween(
                        durationMillis = 130,
                        delayMillis = 150,
                        easing = FastOutSlowInEasing
                    )
                },
                label = "tileBadgesAlpha"
            )
            val latestElevateBadges by rememberUpdatedState(elevateTileBadgesInOverlay)
            val latestBadgesAlpha by rememberUpdatedState(tileBadgesAlpha)
            val badgesOverlayModifier = if (sharedScope != null) {
                val renderInOverlay = remember(sharedScope) {
                    { latestElevateBadges && (latestBadgesAlpha > 0.001f || sharedScope.isTransitionActive) }
                }
                with(sharedScope) {
                    Modifier.renderInSharedTransitionScopeOverlay(
                        zIndexInOverlay = 2f,
                        renderInOverlay = renderInOverlay
                    )
                }
            } else {
                Modifier
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(badgesOverlayModifier)
                    .graphicsLayer { alpha = tileBadgesAlpha }
            ) {
                if (showDurationBadge) {
                    VideoDurationPill(
                        duration = item.duration,
                        badgeType = badgeType,
                        thumbnailWidth = thumbnailWidth,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(badgeInset)
                    )
                }

                if (showCompactBadge && compactBadgeLabel != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(badgeInset)
                            .background(
                                color = PillBackgroundColor,
                                shape = PillShape50
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = compactBadgeLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (thumbnailWidth >= 100.dp) 9.sp else 8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (showFavoriteBadge) {
                    FavoriteStarBadge(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(badgeInset)
                    )
                }
            }
        }

        if (isSelectionMode) {
            SelectionCheckmark(
                isSelected = isSelected,
                size = checkSize,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(checkPadding)
            )
        }
    }
}

/**
 * Video Duration Pill - Canonical Implementation
 */
@Composable
fun VideoDurationPill(
    duration: Long,
    modifier: Modifier = Modifier,
    badgeType: String = "Duration with icon",
    thumbnailWidth: Dp = 100.dp
) {
    val paddingHorizontal = when {
        thumbnailWidth >= 100.dp -> 6.dp
        thumbnailWidth >= 80.dp -> 5.dp
        thumbnailWidth >= 65.dp -> 4.dp
        thumbnailWidth >= 52.dp -> 3.dp
        else -> 2.dp
    }
    val paddingVertical = when {
        thumbnailWidth >= 100.dp -> 3.dp
        thumbnailWidth >= 80.dp -> 2.5.dp
        thumbnailWidth >= 65.dp -> 2.dp
        else -> 1.5.dp
    }
    val iconSize = when {
        thumbnailWidth >= 100.dp -> 13.sp
        thumbnailWidth >= 80.dp -> 11.sp
        thumbnailWidth >= 65.dp -> 9.sp
        thumbnailWidth >= 52.dp -> 8.sp
        else -> 7.sp
    }
    val fontSize = when {
        thumbnailWidth >= 100.dp -> 11.sp
        thumbnailWidth >= 80.dp -> 9.sp
        thumbnailWidth >= 65.dp -> 8.sp
        thumbnailWidth >= 52.dp -> 7.sp
        else -> 6.sp
    }
    val formattedDuration = remember(duration) { formatDuration(duration) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        when (badgeType) {
            "Duration with icon" -> {
                val pillHeight = when {
                    thumbnailWidth >= 100.dp -> 20.dp
                    thumbnailWidth >= 80.dp -> 17.dp
                    thumbnailWidth >= 65.dp -> 15.dp
                    thumbnailWidth >= 52.dp -> 13.dp
                    else -> 11.dp
                }
                val iconPillWidth = when {
                    thumbnailWidth >= 100.dp -> 24.dp
                    thumbnailWidth >= 80.dp -> 20.dp
                    thumbnailWidth >= 65.dp -> 17.dp
                    thumbnailWidth >= 52.dp -> 15.dp
                    else -> 13.dp
                }

                Box(
                    modifier = Modifier
                        .height(pillHeight)
                        .width(iconPillWidth)
                        .background(color = PillBackgroundColor, shape = DurationIconPillShape),
                    contentAlignment = Alignment.Center
                ) {
                    FontIcon(
                        unicode = FontIcons.PlayArrow,
                        contentDescription = "Video",
                        size = iconSize,
                        tint = Color.White,
                        filled = true
                    )
                }

                Box(
                    modifier = Modifier
                        .height(pillHeight)
                        .background(color = PillBackgroundColor, shape = DurationTextPillShape)
                        .padding(horizontal = paddingHorizontal + 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formattedDuration,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = fontSize,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
            "Icon only" -> {
                Box(
                    modifier = Modifier
                        .background(color = PillBackgroundColor, shape = PillShape50)
                        .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
                    contentAlignment = Alignment.Center
                ) {
                    FontIcon(
                        unicode = FontIcons.PlayArrow,
                        contentDescription = "Video",
                        size = iconSize,
                        tint = Color.White,
                        filled = true
                    )
                }
            }
            "Duration only" -> {
                Box(
                    modifier = Modifier
                        .background(color = PillBackgroundColor, shape = PillShape50)
                        .padding(horizontal = paddingHorizontal, vertical = paddingVertical),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formattedDuration,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = fontSize,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun FavoriteStarBadge(
    modifier: Modifier = Modifier
) {
    FontIcon(
        unicode = FontIcons.Favorite,
        contentDescription = "Favorited",
        size = 16.sp,
        tint = MaterialTheme.colorScheme.primary,
        filled = true,
        modifier = modifier
    )
}

@Composable
fun SelectionCheckmark(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val iconSize = (size.value * 0.65f).sp
    Box(
        modifier = modifier
            .size(size)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary
                else Color.Black.copy(alpha = 0.28f),
                CircleShape
            )
            .border(
                width = (size.value * 0.085f).dp,
                color = if (isSelected) MaterialTheme.colorScheme.surface.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.9f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            FontIcon(
                unicode = FontIcons.Done,
                contentDescription = "Selected",
                size = iconSize,
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

/**
 * Duration Formatter - allocation-light formatting for HH:MM:SS or MM:SS.
 */
fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L

    return buildString(8) {
        if (hours > 0L) {
            append(hours)
            append(':')
            if (minutes < 10L) append('0')
        }
        append(minutes)
        append(':')
        if (seconds < 10L) append('0')
        append(seconds)
    }
}
