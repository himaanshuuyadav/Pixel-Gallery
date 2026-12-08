package com.prantiux.pixelgallery.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.theme.expressiveHeadingFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive / Google-style animated vector state shown in SearchScreen
 * while on-device ML indexing is building Smart Albums or before categories reach threshold.
 * Indexing progress details are kept inside Settings cleanly.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchIndexingHero(
    isIndexingActive: Boolean,
    quickBrowseFilters: List<String>,
    onQuickBrowseClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val motion = rememberExpressiveMotionValues(reducedMotion = reducedMotion)

    val lensCycle = if (reducedMotion) {
        0f
    } else {
        val lensTransition = rememberInfiniteTransition(label = "search_lens_orbit")
        val cycle by lensTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "lens_orbit"
        )
        cycle
    }

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ExpressiveShapeStage(
            backdropStart = MaterialShapes.Cookie9Sided,
            backdropEnd = MaterialShapes.Clover8Leaf,
            accentStart = MaterialShapes.SoftBurst,
            accentEnd = MaterialShapes.Gem,
            motion = motion,
            stageSize = 216.dp
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                val bobPx = motion.bobOffset * 5.dp.toPx()

                drawPhotoDeckVectors(
                    centerX = centerX,
                    centerY = centerY,
                    bobPx = bobPx,
                    primary = primary,
                    primaryContainer = primaryContainer,
                    secondaryContainer = secondaryContainer,
                    tertiary = tertiary,
                    surfaceHigh = surfaceHigh,
                    surfaceHighest = surfaceHighest,
                    outlineVariant = outlineVariant
                )

                val lensOffsetX = if (isIndexingActive && !reducedMotion) cos(lensCycle) * 18.dp.toPx() else 6.dp.toPx()
                val lensOffsetY = if (isIndexingActive && !reducedMotion) sin(lensCycle * 2f) * 8.dp.toPx() else 6.dp.toPx()
                val lensCenter = Offset(centerX + lensOffsetX, centerY + lensOffsetY)
                val lensRadius = 21.dp.toPx()

                drawCircle(
                    color = primaryContainer.copy(alpha = 0.45f),
                    radius = lensRadius,
                    center = lensCenter
                )
                drawCircle(
                    color = primary,
                    radius = lensRadius,
                    center = lensCenter,
                    style = Stroke(width = 4.dp.toPx())
                )
                val handleStart = Offset(
                    lensCenter.x + lensRadius * 0.71f,
                    lensCenter.y + lensRadius * 0.71f
                )
                drawLine(
                    color = primary,
                    start = handleStart,
                    end = Offset(handleStart.x + 15.dp.toPx(), handleStart.y + 15.dp.toPx()),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val sparkleAlpha = if (isIndexingActive) 1f else 0.75f
                drawFourPointSparkle(
                    center = Offset(centerX - 66.dp.toPx(), centerY - 48.dp.toPx()),
                    radius = 12.dp.toPx() * motion.sparklePulse,
                    color = primary.copy(alpha = sparkleAlpha)
                )
                drawFourPointSparkle(
                    center = Offset(centerX + 64.dp.toPx(), centerY - 40.dp.toPx()),
                    radius = 9.dp.toPx() * (1.8f - motion.sparklePulse),
                    color = tertiary.copy(alpha = sparkleAlpha)
                )
                drawFourPointSparkle(
                    center = Offset(centerX - 54.dp.toPx(), centerY + 54.dp.toPx()),
                    radius = 7.dp.toPx() * motion.sparklePulse,
                    color = onPrimaryContainer.copy(alpha = 0.65f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (isIndexingActive) "Organizing your photos" else "Ready to search",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = expressiveHeadingFont,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (isIndexingActive) {
                "Smart albums will appear here automatically as on-device indexing groups your library."
            } else {
                "Smart albums need 5+ matching photos to appear. You can still browse or search anytime."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 310.dp)
        )

        if (quickBrowseFilters.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Browse right now",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickBrowseFilters.forEach { filter ->
                    QuickBrowseChip(filter = filter, onClick = { onQuickBrowseClick(filter) })
                }
            }
        }
    }
}

/**
 * Horizontal pill strip for quick browsing when Smart Albums are already visible.
 */
@Composable
fun QuickBrowseStrip(
    filters: List<String>,
    onQuickBrowseClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (filters.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(filters, key = { it }) { filter ->
            QuickBrowseChip(filter = filter, onClick = { onQuickBrowseClick(filter) })
        }
    }
}

@Composable
private fun QuickBrowseChip(
    filter: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FontIcon(
                unicode = FontIcons.Search,
                contentDescription = null,
                size = 14.sp,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = filter,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}
