package com.prantiux.pixelgallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import java.io.File
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating Material 3 Expressive vector-animated feedback card shown when an album
 * is hidden or unhidden, clearly indicating where the album moved and letting the user undo.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumVisibilityFeedbackHost(
    feedback: MediaViewModel.AlbumVisibilityFeedback?,
    bottomPadding: Dp,
    canOpenHiddenAlbums: Boolean,
    onOpenHiddenAlbums: () -> Unit,
    onUndo: (MediaViewModel.AlbumVisibilityFeedback) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canNavigate = (feedback?.isHidden == true) && canOpenHiddenAlbums
    ExpressiveFeedbackCardHost(
        eventKey = feedback?.eventId,
        bottomPadding = bottomPadding,
        isNegativeAction = feedback?.isHidden ?: true,
        title = feedback?.let {
            if (it.isHidden) "${it.albumName} hidden" else "${it.albumName} unhidden"
        }.orEmpty(),
        subtitleIcon = if (feedback?.isHidden == true) FontIcons.VisibilityOff else FontIcons.Visibility,
        subtitle = feedback?.let {
            if (it.isHidden) "In Settings › Hidden Albums" else "Restored to Albums & Photos"
        }.orEmpty(),
        showUndo = feedback != null,
        onCardClick = if (canNavigate) {
            {
                onDismiss()
                onOpenHiddenAlbums()
            }
        } else {
            null
        },
        onUndo = { feedback?.let(onUndo) },
        onDismiss = onDismiss,
        modifier = modifier
    )
}

/**
 * Floating Material 3 Expressive vector-animated feedback card shown when media items
 * are hidden from or restored to a Smart Album label, with direct Undo support.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SmartLabelVisibilityFeedbackHost(
    feedback: MediaViewModel.SmartLabelVisibilityFeedback?,
    bottomPadding: Dp,
    onUndo: (MediaViewModel.SmartLabelVisibilityFeedback) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countLabel = feedback?.let {
        "${it.itemCount} ${if (it.itemCount == 1) "photo" else "photos"}"
    }.orEmpty()
    ExpressiveFeedbackCardHost(
        eventKey = feedback?.eventId,
        bottomPadding = bottomPadding,
        isNegativeAction = !(feedback?.isRestored ?: false),
        title = feedback?.let {
            if (!it.isRestored) "Removed $countLabel" else "Restored $countLabel"
        }.orEmpty(),
        subtitleIcon = if (feedback?.isRestored == true) FontIcons.Visibility else FontIcons.VisibilityOff,
        subtitle = feedback?.let {
            if (!it.isRestored) "Hidden from ${it.albumName}" else "Added back to ${it.albumName}"
        }.orEmpty(),
        showUndo = feedback != null && !feedback.isRestored,
        onCardClick = null,
        onUndo = { feedback?.let(onUndo) },
        onDismiss = onDismiss,
        modifier = modifier
    )
}

data class MetadataFeedback(
    val eventId: Long,
    val title: String,
    val subtitle: String
)

/**
 * Floating Material 3 Expressive vector-animated feedback card shown when media metadata
 * (file name, date/time, description, or GPS location) is updated.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetadataSavedFeedbackHost(
    feedback: MetadataFeedback?,
    bottomPadding: Dp,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExpressiveFeedbackCardHost(
        eventKey = feedback?.eventId,
        bottomPadding = bottomPadding,
        isNegativeAction = false,
        title = feedback?.title.orEmpty(),
        subtitleIcon = FontIcons.CheckCircle,
        subtitle = feedback?.subtitle.orEmpty(),
        showUndo = false,
        onCardClick = null,
        onUndo = {},
        onDismiss = onDismiss,
        badge = { eventId -> MetadataSavedVectorBadge(eventId = eventId) },
        modifier = modifier
    )
}

data class MovedRollbackEntry(
    val destUri: Uri,
    val sourceAlbumId: String,
    val sourceAlbumName: String,
    val sourceRelativePath: String?
)

data class VaultRestoredRollbackEntry(
    val restoredUri: Uri,
    val sourceItem: MediaItem
)

sealed interface OperationUndoPayload {
    data class RestoreTrashedUris(val uris: List<Uri>) : OperationUndoPayload
    data class DeleteCopiedUris(val uris: List<Uri>) : OperationUndoPayload
    data class UndoMovedItems(val entries: List<MovedRollbackEntry>) : OperationUndoPayload
    data class UndoVaultMoveIn(val vaultedFiles: List<File>) : OperationUndoPayload
    data class UndoVaultMoveOut(val restoredEntries: List<VaultRestoredRollbackEntry>) : OperationUndoPayload
}

data class OperationFeedback(
    val eventId: Long,
    val title: String,
    val subtitle: String,
    val isError: Boolean = false,
    val undoPayload: OperationUndoPayload? = null
)

/**
 * Floating Material 3 Expressive feedback card shown after Copy, Move, Trash, and Secure Vault actions.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OperationFeedbackHost(
    feedback: OperationFeedback?,
    bottomPadding: Dp,
    onUndo: (OperationUndoPayload) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isError = feedback?.isError == true
    ExpressiveFeedbackCardHost(
        eventKey = feedback?.eventId,
        bottomPadding = bottomPadding,
        isNegativeAction = isError,
        title = feedback?.title.orEmpty(),
        subtitleIcon = if (isError) FontIcons.Close else FontIcons.CheckCircle,
        subtitle = feedback?.subtitle.orEmpty(),
        showUndo = !isError && feedback?.undoPayload != null,
        onCardClick = null,
        onUndo = { feedback?.undoPayload?.let(onUndo) },
        onDismiss = onDismiss,
        badge = { eventId ->
            if (isError) {
                Surface(
                    shape = MaterialShapes.Cookie6Sided.toShape(),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FontIcon(
                            unicode = FontIcons.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            size = 24.sp
                        )
                    }
                }
            } else {
                MetadataSavedVectorBadge(eventId = eventId)
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveFeedbackCardHost(
    eventKey: Long?,
    bottomPadding: Dp,
    isNegativeAction: Boolean,
    title: String,
    subtitleIcon: String,
    subtitle: String,
    showUndo: Boolean,
    onCardClick: (() -> Unit)?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    badge: @Composable (Long) -> Unit = { activeEventId ->
        AlbumVisibilityVectorBadge(
            isHidden = isNegativeAction,
            eventId = activeEventId
        )
    },
    modifier: Modifier = Modifier
) {
    LaunchedEffect(eventKey) {
        if (eventKey != null) {
            delay(3800)
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = eventKey != null,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(220)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(200)
            ) + fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180))
        ) {
            val activeEventId = eventKey ?: return@AnimatedVisibility
            val containerShape = RoundedCornerShape(26.dp)

            Surface(
                shape = containerShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clickable(enabled = onCardClick != null) { onCardClick?.invoke() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    badge(activeEventId)

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            FontIcon(
                                unicode = subtitleIcon,
                                contentDescription = null,
                                size = 14.sp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (showUndo) {
                        Spacer(modifier = Modifier.width(8.dp))

                        FilledTonalButton(
                            onClick = onUndo,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = "Undo",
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumVisibilityVectorBadge(
    isHidden: Boolean,
    eventId: Long
) {
    val reducedMotion = rememberReducedMotion()
    val progress = remember(eventId) { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(eventId, reducedMotion) {
        if (!reducedMotion) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = progress.value
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceColor = MaterialTheme.colorScheme.surface

    val badgeColor = if (isHidden) primaryContainer else secondaryContainer
    val backdropRotation = if (isHidden) -12f * p else 14f * p

    Box(
        modifier = Modifier.size(54.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .size(50.dp)
                .graphicsLayer {
                    rotationZ = backdropRotation
                    val popScale = if (p < 0.5f) 0.9f + 0.16f * (p / 0.5f) else 1.06f - 0.06f * ((p - 0.5f) / 0.5f)
                    scaleX = popScale
                    scaleY = popScale
                },
            shape = MaterialShapes.Cookie6Sided.toShape(),
            color = badgeColor
        ) {}

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            if (isHidden) {
                // Phase 1: Mini album card slides down behind a pocket veil
                val tuckProgress = (p / 0.7f).coerceIn(0f, 1f)
                val slashProgress = ((p - 0.25f) / 0.65f).coerceIn(0f, 1f)
                val pocketTop = cy + 3.dp.toPx()

                clipRect(top = 0f, bottom = pocketTop + 6.dp.toPx()) {
                    val cardScale = 1f - 0.16f * tuckProgress
                    val cardW = 24.dp.toPx() * cardScale
                    val cardH = 19.dp.toPx() * cardScale
                    val cardTop = (cy - 13.dp.toPx()) + 12.dp.toPx() * tuckProgress
                    val cardLeft = cx - cardW / 2f

                    drawRoundRect(
                        color = surfaceColor.copy(alpha = 1f - 0.35f * tuckProgress),
                        topLeft = Offset(cardLeft, cardTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = primary.copy(alpha = 0.85f * (1f - 0.35f * tuckProgress)),
                        topLeft = Offset(cardLeft, cardTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    // Mini mountain inside album card
                    val mountain = Path().apply {
                        moveTo(cardLeft + 3.dp.toPx(), cardTop + cardH - 3.dp.toPx())
                        lineTo(cardLeft + cardW * 0.42f, cardTop + cardH * 0.46f)
                        lineTo(cardLeft + cardW * 0.68f, cardTop + cardH * 0.7f)
                        lineTo(cardLeft + cardW - 3.dp.toPx(), cardTop + cardH - 3.dp.toPx())
                        close()
                    }
                    drawPath(path = mountain, color = primary.copy(alpha = 0.45f * (1f - 0.3f * tuckProgress)))
                }

                // Pocket lip
                drawLine(
                    color = primary.copy(alpha = 0.65f),
                    start = Offset(cx - 14.dp.toPx(), pocketTop + 3.dp.toPx()),
                    end = Offset(cx + 14.dp.toPx(), pocketTop + 3.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Eye + animated slash overlay
                val eyeCy = cy + 1.dp.toPx()
                val eyeW = 20.dp.toPx()
                val lidDrop = 2.dp.toPx() * slashProgress
                val eyePath = Path().apply {
                    moveTo(cx - eyeW / 2f, eyeCy)
                    quadraticTo(cx, eyeCy - 8.5.dp.toPx() + lidDrop, cx + eyeW / 2f, eyeCy)
                    quadraticTo(cx, eyeCy + 8.5.dp.toPx() - lidDrop, cx - eyeW / 2f, eyeCy)
                }
                drawPath(
                    path = eyePath,
                    color = primary,
                    style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
                )
                drawCircle(
                    color = primary,
                    radius = (2.6.dp.toPx()) * (1f - 0.35f * slashProgress),
                    center = Offset(cx, eyeCy)
                )

                if (slashProgress > 0.02f) {
                    val sStart = Offset(cx - 9.dp.toPx(), eyeCy - 9.dp.toPx())
                    val sEnd = Offset(
                        sStart.x + 18.dp.toPx() * slashProgress,
                        sStart.y + 18.dp.toPx() * slashProgress
                    )
                    drawLine(
                        color = primaryContainer,
                        start = Offset(sStart.x - 1.dp.toPx(), sStart.y + 1.dp.toPx()),
                        end = Offset(sEnd.x - 1.dp.toPx(), sEnd.y + 1.dp.toPx()),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = primary,
                        start = sStart,
                        end = sEnd,
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Accent sparkle dots once tucked
                if (p > 0.55f) {
                    val sparkleAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    val burst = (1f - sparkleAlpha) * 3.dp.toPx()
                    drawCircle(
                        color = tertiary.copy(alpha = sparkleAlpha),
                        radius = 2.dp.toPx(),
                        center = Offset(cx - 15.dp.toPx() + burst, cy - 11.dp.toPx())
                    )
                    drawCircle(
                        color = primary.copy(alpha = sparkleAlpha * 0.85f),
                        radius = 1.6.dp.toPx(),
                        center = Offset(cx + 15.dp.toPx() - burst, cy - 10.dp.toPx())
                    )
                }
            } else {
                // UNHIDE animation: Slash clears, eye opens, album card springs forward
                val openProgress = (p / 0.85f).coerceIn(0f, 1f)
                val riseProgress = ((p - 0.1f) / 0.8f).coerceIn(0f, 1f)

                val cardScale = 0.78f + 0.22f * riseProgress
                val cardW = 24.dp.toPx() * cardScale
                val cardH = 19.dp.toPx() * cardScale
                val cardTop = (cy - 4.dp.toPx()) - 7.dp.toPx() * riseProgress
                val cardLeft = cx - cardW / 2f

                rotate(degrees = -4f * (1f - riseProgress), pivot = Offset(cx, cy)) {
                    drawRoundRect(
                        color = surfaceColor,
                        topLeft = Offset(cardLeft, cardTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(cardLeft, cardTop),
                        size = Size(cardW, cardH),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    val mountain = Path().apply {
                        moveTo(cardLeft + 3.dp.toPx(), cardTop + cardH - 3.dp.toPx())
                        lineTo(cardLeft + cardW * 0.4f, cardTop + cardH * 0.45f)
                        lineTo(cardLeft + cardW * 0.68f, cardTop + cardH * 0.7f)
                        lineTo(cardLeft + cardW - 3.dp.toPx(), cardTop + cardH - 3.dp.toPx())
                        close()
                    }
                    drawPath(path = mountain, color = primary.copy(alpha = 0.55f))
                }

                // Opening eye badge in bottom-right of icon
                val eyeCx = cx + 6.dp.toPx()
                val eyeCy = cy + 8.dp.toPx()
                drawCircle(
                    color = primary,
                    radius = 7.5.dp.toPx(),
                    center = Offset(eyeCx, eyeCy)
                )
                val eyeOpenAmp = (1.5.dp.toPx() + 3.dp.toPx() * openProgress)
                val miniEye = Path().apply {
                    moveTo(eyeCx - 5.dp.toPx(), eyeCy)
                    quadraticTo(eyeCx, eyeCy - eyeOpenAmp, eyeCx + 5.dp.toPx(), eyeCy)
                    quadraticTo(eyeCx, eyeCy + eyeOpenAmp, eyeCx - 5.dp.toPx(), eyeCy)
                }
                drawPath(
                    path = miniEye,
                    color = onPrimary,
                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                )
                drawCircle(
                    color = onPrimary,
                    radius = 1.4.dp.toPx() * openProgress.coerceAtLeast(0.4f),
                    center = Offset(eyeCx, eyeCy)
                )

                // Celebratory burst rays when restored
                if (p > 0.35f) {
                    val rayProgress = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    val rayAlpha = (1f - rayProgress * 0.35f).coerceIn(0f, 1f)
                    listOf(-120.0, -90.0, -60.0).forEach { deg ->
                        val rad = deg * PI / 180.0
                        val r0 = (14.dp.toPx() + 3.dp.toPx() * rayProgress)
                        val r1 = r0 + 4.dp.toPx()
                        drawLine(
                            color = tertiary.copy(alpha = rayAlpha),
                            start = Offset(cx + (cos(rad) * r0).toFloat(), cy + (sin(rad) * r0).toFloat()),
                            end = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MetadataSavedVectorBadge(eventId: Long) {
    val reducedMotion = rememberReducedMotion()
    val progress = remember(eventId) { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(eventId, reducedMotion) {
        if (!reducedMotion) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }
    }

    val p = progress.value
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = Modifier.size(54.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .size(50.dp)
                .graphicsLayer {
                    rotationZ = 18f * p
                    val popScale = if (p < 0.5f) 0.88f + 0.18f * (p / 0.5f) else 1.06f - 0.06f * ((p - 0.5f) / 0.5f)
                    scaleX = popScale
                    scaleY = popScale
                },
            shape = MaterialShapes.Cookie6Sided.toShape(),
            color = primaryContainer
        ) {}

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val checkProgress = (p / 0.72f).coerceIn(0f, 1f)

            // Draw two-segment checkmark progressively
            val p1 = Offset(cx - 8.dp.toPx(), cy + 0.5.dp.toPx())
            val p2 = Offset(cx - 2.dp.toPx(), cy + 6.5.dp.toPx())
            val p3 = Offset(cx + 9.dp.toPx(), cy - 5.5.dp.toPx())

            val firstSeg = (checkProgress / 0.4f).coerceIn(0f, 1f)
            val secondSeg = ((checkProgress - 0.4f) / 0.6f).coerceIn(0f, 1f)

            if (firstSeg > 0f) {
                drawLine(
                    color = primary,
                    start = p1,
                    end = Offset(
                        p1.x + (p2.x - p1.x) * firstSeg,
                        p1.y + (p2.y - p1.y) * firstSeg
                    ),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (secondSeg > 0f) {
                drawLine(
                    color = primary,
                    start = p2,
                    end = Offset(
                        p2.x + (p3.x - p2.x) * secondSeg,
                        p2.y + (p3.y - p2.y) * secondSeg
                    ),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            if (p > 0.45f) {
                val rayProgress = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                val rayAlpha = (1f - rayProgress * 0.3f).coerceIn(0f, 1f)
                listOf(-130.0, -90.0, -50.0).forEach { deg ->
                    val rad = deg * PI / 180.0
                    val r0 = 15.dp.toPx() + 3.dp.toPx() * rayProgress
                    val r1 = r0 + 3.5.dp.toPx()
                    drawLine(
                        color = tertiary.copy(alpha = rayAlpha),
                        start = Offset(cx + (cos(rad) * r0).toFloat(), cy + (sin(rad) * r0).toFloat()),
                        end = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
