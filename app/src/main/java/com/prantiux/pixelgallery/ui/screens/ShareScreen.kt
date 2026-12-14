@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)

package com.prantiux.pixelgallery.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.ShareAppTarget
import com.prantiux.pixelgallery.ui.utils.ShareMediaEntry
import com.prantiux.pixelgallery.ui.utils.ShareUtils
import com.prantiux.pixelgallery.ui.utils.bounceClick
import com.prantiux.pixelgallery.ui.utils.toShareMediaEntry
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private data class ShareInlineFeedback(
    val id: Long,
    val message: String,
    val isError: Boolean = false
)

@Composable
fun ShareScreen(
    shareState: MediaViewModel.ShareSheetState,
    onDismiss: () -> Unit,
    onOpenEdit: (MediaItem) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val allItems = shareState.items
    if (allItems.isEmpty()) return

    var selectedIds by remember(allItems) { mutableStateOf(allItems.map { it.id }.toSet()) }
    var allAppsExpanded by remember(allItems) { mutableStateOf(false) }

    BackHandler {
        if (allAppsExpanded) {
            allAppsExpanded = false
        } else {
            onDismiss()
        }
    }

    val selectedItems = remember(allItems, selectedIds) {
        allItems.filter { it.id in selectedIds }
    }
    val selectedEntries = remember(selectedItems) {
        selectedItems.map { it.toShareMediaEntry() }
    }
    val allEntriesForTargets = remember(allItems) {
        allItems.map { it.toShareMediaEntry() }
    }
    val hasAnyImage = remember(selectedItems) {
        selectedItems.any { !it.isVideo }
    }

    var isLocationHidden by remember(allItems) { mutableStateOf(false) }
    var isSmallerSize by remember(allItems) { mutableStateOf(false) }
    var isTransforming by remember(allItems) { mutableStateOf(false) }
    var isCopied by remember(allItems) { mutableStateOf(false) }
    var copiedEventId by remember { mutableLongStateOf(0L) }
    var activeEntries by remember(allItems) { mutableStateOf(selectedEntries) }
    var feedback by remember(allItems) { mutableStateOf<ShareInlineFeedback?>(null) }
    var appTargets by remember(allItems) { mutableStateOf<List<ShareAppTarget>>(emptyList()) }
    var targetsLoaded by remember(allItems) { mutableStateOf(false) }

    val showFeedback: (String, Boolean) -> Unit = { msg, isErr ->
        feedback = ShareInlineFeedback(
            id = System.nanoTime(),
            message = msg,
            isError = isErr
        )
    }

    val toggleItemSelection: (MediaItem) -> Unit = { item ->
        if (allItems.size > 1) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (item.id in selectedIds) {
                if (selectedIds.size <= 1) {
                    showFeedback("Keep at least 1 item selected", false)
                } else {
                    selectedIds = selectedIds - item.id
                }
            } else {
                selectedIds = selectedIds + item.id
            }
        }
    }

    LaunchedEffect(feedback?.id) {
        val current = feedback ?: return@LaunchedEffect
        delay(2200L)
        if (feedback?.id == current.id) {
            feedback = null
        }
    }

    LaunchedEffect(copiedEventId) {
        if (copiedEventId > 0L) {
            val capturedId = copiedEventId
            delay(1800L)
            if (copiedEventId == capturedId) {
                isCopied = false
            }
        }
    }

    LaunchedEffect(allEntriesForTargets) {
        targetsLoaded = false
        appTargets = ShareUtils.queryShareAppTargets(context, allEntriesForTargets, maxTargets = 28)
        targetsLoaded = true
    }

    LaunchedEffect(selectedEntries, isLocationHidden, isSmallerSize) {
        if (!isLocationHidden && !isSmallerSize) {
            activeEntries = selectedEntries
            isTransforming = false
            return@LaunchedEffect
        }
        isTransforming = true
        val transformed = when {
            isSmallerSize -> ShareUtils.resizeImagesForSharing(context, selectedEntries)
            isLocationHidden -> ShareUtils.stripLocationMetadata(context, selectedEntries)
            else -> selectedEntries
        }
        activeEntries = transformed
        isTransforming = false
    }

    val activeByNameOrUri = remember(selectedItems, activeEntries) {
        selectedItems.mapIndexed { idx, media ->
            media.id to activeEntries.getOrNull(idx)
        }.toMap()
    }

    val totalSizeBytes = remember(activeEntries) {
        activeEntries.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }
    val formattedSize = remember(totalSizeBytes) {
        ShareUtils.formatReadableBytes(totalSizeBytes)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    FontIcon(
                        unicode = FontIcons.Close,
                        contentDescription = "Close share",
                        size = 24.sp,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = if (selectedItems.size == 1) "Share 1 item" else "Share ${selectedItems.size} items",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                if (formattedSize.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSmallerSize || isLocationHidden) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        AnimatedContent(
                            targetState = formattedSize,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "ShareSizeBadge"
                        ) { sizeText ->
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSmallerSize || isLocationHidden) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Inline expressive feedback pill (non-blocking)
            AnimatedVisibility(
                visible = feedback != null,
                enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { -it / 2 }),
                exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { -it / 2 }),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp)
            ) {
                feedback?.let { fb ->
                    Surface(
                        shape = CircleShape,
                        color = if (fb.isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            FontIcon(
                                unicode = if (fb.isError) FontIcons.Close else FontIcons.CheckCircle,
                                contentDescription = null,
                                size = 16.sp,
                                tint = if (fb.isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                filled = !fb.isError
                            )
                            Text(
                                text = fb.message,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (fb.isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                    }
                }
            }

            // Upper preview hero stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (allItems.size == 1) {
                    val item = allItems.first()
                    ShareMediaPreviewCard(
                        item = item,
                        isSelected = true,
                        canToggleSelection = false,
                        transformedEntry = activeByNameOrUri[item.id],
                        isLocationHidden = isLocationHidden,
                        isSmallerSize = isSmallerSize,
                        onToggleSelect = {},
                        enableSharedElement = shareState.fromOverlay && shareState.heroItemId == item.id,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        modifier = Modifier
                            .padding(horizontal = 24.dp, vertical = 4.dp)
                    )
                } else {
                    val initialPage = remember(allItems, shareState.heroItemId) {
                        allItems.indexOfFirst { it.id == shareState.heroItemId }.coerceAtLeast(0)
                    }
                    val pagerState = rememberPagerState(
                        initialPage = initialPage,
                        pageCount = { allItems.size }
                    )
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 42.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val item = allItems[page]
                        val isChecked = item.id in selectedIds
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ShareMediaPreviewCard(
                                item = item,
                                isSelected = isChecked,
                                canToggleSelection = true,
                                transformedEntry = activeByNameOrUri[item.id],
                                isLocationHidden = isLocationHidden && isChecked,
                                isSmallerSize = isSmallerSize && isChecked,
                                indexBadge = "${page + 1}/${allItems.size}",
                                onToggleSelect = { toggleItemSelection(item) },
                                enableSharedElement = shareState.fromOverlay && shareState.heroItemId == item.id,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                    }
                }
            }

            // Stateful quick action pills strip (always remains clickable above the bottom sheet)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasAnyImage) {
                    ShareOptionChip(
                        label = if (isLocationHidden) "Location hidden" else "Hide location",
                        selected = isLocationHidden,
                        loading = isTransforming && isLocationHidden && !isSmallerSize,
                        iconResId = R.drawable.ic_share_hide_location,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val next = !isLocationHidden
                            isLocationHidden = next
                            showFeedback(
                                if (next) "Location metadata stripped from copy" else "Original metadata restored",
                                false
                            )
                        }
                    )

                    ShareOptionChip(
                        label = "Smaller size",
                        selected = isSmallerSize,
                        loading = isTransforming && isSmallerSize,
                        iconResId = R.drawable.ic_share_resize,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val next = !isSmallerSize
                            isSmallerSize = next
                            showFeedback(
                                if (next) "Resized for faster sharing" else "Full resolution restored",
                                false
                            )
                        }
                    )
                }

                ShareOptionChip(
                    label = if (isCopied) "Copied" else "Copy",
                    selected = isCopied,
                    loading = false,
                    iconResId = R.drawable.ic_share_copy,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        val success = ShareUtils.copyEntriesToClipboard(context, activeEntries)
                        if (success) {
                            isCopied = true
                            copiedEventId = System.nanoTime()
                            val msg = if (activeEntries.size == 1) {
                                "Copied to clipboard"
                            } else {
                                "Copied ${activeEntries.size} items to clipboard"
                            }
                            showFeedback(msg, false)
                        } else {
                            showFeedback("Couldn't copy item to clipboard", true)
                        }
                    }
                )

                if (selectedItems.size == 1 && !selectedItems.first().isVideo) {
                    ShareOptionChip(
                        label = "Edit",
                        selected = false,
                        loading = false,
                        iconUnicode = FontIcons.Edit,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onOpenEdit(selectedItems.first())
                        }
                    )
                }
            }

            // Docked expressive share targets sheet (leaves upper preview & action pills clickable)
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(240))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (allAppsExpanded) "All share apps" else "Share to apps",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (allAppsExpanded) {
                                Surface(
                                    onClick = { allAppsExpanded = false },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.bounceClick()
                                ) {
                                    Text(
                                        text = "Less",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    if (!isTransforming) {
                                        val launched = ShareUtils.shareMediaItems(
                                            context = context,
                                            selectedItems = activeEntries,
                                            isLocationHidden = isLocationHidden,
                                            isResized = isSmallerSize,
                                            includeCustomActions = false
                                        )
                                        if (!launched) {
                                            showFeedback("Unable to open system share sheet", true)
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.bounceClick()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FontIcon(
                                        unicode = FontIcons.Share,
                                        contentDescription = null,
                                        size = 15.sp,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "System sheet",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!targetsLoaded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            repeat(4) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                }
                            }
                        }
                    } else if (allAppsExpanded) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                        ) {
                            gridItems(
                                items = appTargets,
                                key = { "${it.packageName}/${it.activityName}" }
                            ) { target ->
                                ShareAppTile(
                                    target = target,
                                    enabled = !isTransforming,
                                    onClick = {
                                        val ok = ShareUtils.launchShareTarget(
                                            context = context,
                                            target = target,
                                            selectedItems = activeEntries,
                                            isLocationHidden = isLocationHidden,
                                            isResized = isSmallerSize
                                        )
                                        if (!ok) {
                                            showFeedback("Unable to share to ${target.label}", true)
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        val displaySlots = appTargets.take(7)
                        val firstRow = displaySlots.take(4)
                        val secondRow = displaySlots.drop(4)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            firstRow.forEach { target ->
                                ShareAppTile(
                                    target = target,
                                    enabled = !isTransforming,
                                    onClick = {
                                        val ok = ShareUtils.launchShareTarget(
                                            context = context,
                                            target = target,
                                            selectedItems = activeEntries,
                                            isLocationHidden = isLocationHidden,
                                            isResized = isSmallerSize
                                        )
                                        if (!ok) {
                                            showFeedback("Unable to share to ${target.label}", true)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (firstRow.size < 4) {
                                ShareMoreAppsTile(
                                    enabled = !isTransforming,
                                    onClick = {
                                        if (appTargets.size > 7) {
                                            allAppsExpanded = true
                                        } else {
                                            ShareUtils.shareMediaItems(
                                                context = context,
                                                selectedItems = activeEntries,
                                                isLocationHidden = isLocationHidden,
                                                isResized = isSmallerSize,
                                                includeCustomActions = false
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                repeat((3 - firstRow.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        if (firstRow.size == 4) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                secondRow.forEach { target ->
                                    ShareAppTile(
                                        target = target,
                                        enabled = !isTransforming,
                                        onClick = {
                                            val ok = ShareUtils.launchShareTarget(
                                                context = context,
                                                target = target,
                                                selectedItems = activeEntries,
                                                isLocationHidden = isLocationHidden,
                                                isResized = isSmallerSize
                                            )
                                            if (!ok) {
                                                showFeedback("Unable to share to ${target.label}", true)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                ShareMoreAppsTile(
                                    enabled = !isTransforming,
                                    onClick = {
                                        if (appTargets.size > 7) {
                                            allAppsExpanded = true
                                        } else {
                                            ShareUtils.shareMediaItems(
                                                context = context,
                                                selectedItems = activeEntries,
                                                isLocationHidden = isLocationHidden,
                                                isResized = isSmallerSize,
                                                includeCustomActions = false
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                repeat((3 - secondRow.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareMediaPreviewCard(
    item: MediaItem,
    isSelected: Boolean,
    canToggleSelection: Boolean,
    transformedEntry: ShareMediaEntry?,
    isLocationHidden: Boolean,
    isSmallerSize: Boolean,
    indexBadge: String? = null,
    onToggleSelect: () -> Unit,
    enableSharedElement: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val aspect = remember(item.width, item.height) {
        if (item.width > 0 && item.height > 0) {
            (item.width.toFloat() / item.height.toFloat()).coerceIn(0.62f, 1.55f)
        } else {
            0.85f
        }
    }
    val heroShape = RoundedCornerShape(22.dp)
    val sharedModifier = if (enableSharedElement && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "share_hero_${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                clipInOverlayDuringTransition = OverlayClip(heroShape)
            )
        }
    } else {
        Modifier
    }

    val modelUri = transformedEntry?.uri ?: item.uri
    val imageRequest = remember(modelUri, item.size, item.isVideo) {
        ImageRequest.Builder(context)
            .data(modelUri)
            .apply {
                if (item.isVideo) {
                    videoFrameMillis(0)
                }
                if (modelUri == item.uri) {
                    placeholderMemoryCacheKey("${item.uri}_${item.size}_thumb")
                }
            }
            .crossfade(false)
            .build()
    }

    Surface(
        shape = heroShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        modifier = modifier
            .then(sharedModifier)
            .aspectRatio(aspect)
            .widthIn(max = 340.dp)
            .then(
                if (canToggleSelection) {
                    Modifier.clickable { onToggleSelect() }
                } else Modifier
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isSelected) 1f else 0.45f)
            )

            // Top-left interactive selection badge
            Surface(
                onClick = onToggleSelect,
                enabled = canToggleSelection,
                shape = CircleShape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
                } else {
                    Color.Black.copy(alpha = 0.55f)
                },
                border = if (!isSelected) {
                    BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f))
                } else null,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(26.dp)
                ) {
                    if (isSelected) {
                        FontIcon(
                            unicode = FontIcons.Check,
                            contentDescription = "Selected",
                            size = 15.sp,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Active transform / index badges top-right
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLocationHidden && !item.isVideo) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "No EXIF",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (isSmallerSize && !item.isVideo) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "Smaller",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (!indexBadge.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = indexBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (item.isVideo) {
                val secs = (item.duration / 1000L).coerceAtLeast(0L)
                val mins = secs / 60L
                val remSecs = secs % 60L
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FontIcon(
                            unicode = FontIcons.PlayArrow,
                            contentDescription = null,
                            size = 14.sp,
                            tint = Color.White
                        )
                        Text(
                            text = String.format(Locale.US, "%d:%02d", mins, remSecs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareOptionChip(
    label: String,
    selected: Boolean,
    loading: Boolean,
    iconResId: Int? = null,
    iconUnicode: String? = null,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(180),
        label = "ShareChipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(180),
        label = "ShareChipFg"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else null,
        modifier = Modifier.bounceClick()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                loading -> {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                selected -> {
                    FontIcon(
                        unicode = FontIcons.CheckCircle,
                        contentDescription = null,
                        size = 18.sp,
                        tint = contentColor,
                        filled = true
                    )
                }
                iconResId != null -> {
                    Icon(
                        painter = painterResource(iconResId),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                iconUnicode != null -> {
                    FontIcon(
                        unicode = iconUnicode,
                        contentDescription = null,
                        size = 18.sp,
                        tint = contentColor
                    )
                }
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ShareAppTile(
    target: ShareAppTarget,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconSizePx = with(LocalDensity.current) { 48.dp.roundToPx() }
    val bitmap = remember(target.packageName, target.activityName, iconSizePx) {
        target.icon.toBitmap(width = iconSizePx, height = iconSizePx).asImageBitmap()
    }
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            onClick = { if (enabled) onClick() },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .size(56.dp)
                .bounceClick()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    bitmap = bitmap,
                    contentDescription = target.label,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = target.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ShareMoreAppsTile(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            onClick = { if (enabled) onClick() },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .size(56.dp)
                .bounceClick()
        ) {
            Box(contentAlignment = Alignment.Center) {
                FontIcon(
                    unicode = FontIcons.MoreHoriz,
                    contentDescription = "More share apps",
                    size = 24.sp,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "More",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
