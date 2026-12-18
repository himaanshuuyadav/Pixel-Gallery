package com.prantiux.pixelgallery.ui.utils

import android.util.Log
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.prantiux.pixelgallery.model.MediaGridItem
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Returns the shared-element key for a grid tile and its matching overlay page,
 * scoped by screen/album so hidden screens on the backstack cannot collide.
 */
fun gridHeroSharedKey(
    mediaType: String,
    albumId: String,
    itemId: Long,
    searchQuery: String? = null,
    searchFilter: String? = null
): String? = when (mediaType) {
    "photos" -> "photos_grid_$itemId"
    "album" -> if (albumId.isNotBlank() && albumId != "all") {
        "album_${albumId}_grid_$itemId"
    } else {
        null
    }
    "albums_preview" -> if (albumId.isNotBlank()) {
        "albums_preview_${albumId}_grid_$itemId"
    } else {
        null
    }
    "smartalbum" -> if (albumId.isNotBlank()) {
        "smartalbum_${albumId}_grid_$itemId"
    } else {
        null
    }
    "favorites" -> "favorites_grid_$itemId"
    "search" -> "search_${searchQuery.orEmpty()}_${searchFilter.orEmpty()}_grid_$itemId"
    "trash" -> "trash_grid_$itemId"
    "secure" -> "secure_grid_$itemId"
    else -> null
}

/**
 * Returns true if the current overlay uses grid-to-overlay hero shared element transitions.
 */
fun isGridHeroOverlay(overlayState: MediaViewModel.MediaOverlayState): Boolean {
    if (overlayState.suppressHeroClose) return false
    val allowedHeroIds = overlayState.heroItemIds
    if (allowedHeroIds != null &&
        overlayState.selectedItemId != null &&
        overlayState.selectedItemId !in allowedHeroIds
    ) {
        return false
    }
    return when (overlayState.mediaType) {
        "photos" -> true
        "album" -> overlayState.albumId.isNotBlank() && overlayState.albumId != "all"
        "albums_preview" -> overlayState.albumId.isNotBlank()
        "smartalbum" -> overlayState.albumId.isNotBlank()
        "favorites" -> true
        "search" -> true
        "trash" -> true
        "secure" -> true
        else -> false
    }
}

@Stable
class GridHeroLaunchState(
    private val isMatchingOverlay: Boolean,
    private val selectedItemId: Long?,
    private val launchItemId: Long?,
    private val isLaunchSettled: Boolean,
    private val closingItemId: Long?
) {
    fun isCurrentOverlayItem(itemId: Long): Boolean =
        isMatchingOverlay && selectedItemId == itemId

    fun keepGridHeroForOpen(itemId: Long): Boolean =
        isCurrentOverlayItem(itemId) && !isLaunchSettled && itemId == launchItemId

    fun attachSharedHero(itemId: Long): Boolean = when {
        // While the matching overlay is open, only keep the launched hero tile attached until opening settles.
        // Once settled, detach all grid shared elements so horizontal swipes never match grid tiles mid-flight.
        isMatchingOverlay -> keepGridHeroForOpen(itemId)
        // While closing back to the grid, attach ONLY the currently viewed item so offscreen pager neighbors cannot collide.
        closingItemId != null -> itemId == closingItemId
        else -> true
    }

    fun isSharedElementVisible(itemId: Long): Boolean =
        !isCurrentOverlayItem(itemId)

    fun isHiddenForOverlay(itemId: Long): Boolean =
        isCurrentOverlayItem(itemId) && !keepGridHeroForOpen(itemId)

    fun isHeroBadgesHidden(itemId: Long): Boolean =
        isCurrentOverlayItem(itemId)

    fun elevateHeroBadgesInOverlay(itemId: Long): Boolean =
        keepGridHeroForOpen(itemId) || (!isMatchingOverlay && closingItemId == itemId)
}

/**
 * Synchronously tracks per-launch shared-element state so the opening hero stays attached
 * on frame 0 and only detaches once the opening transition has become active and finished.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun rememberGridHeroLaunchState(
    overlayState: MediaViewModel.MediaOverlayState,
    isMatchingOverlay: Boolean,
    logTag: String = "PhotosTransition"
): GridHeroLaunchState {
    val sharedScope = LocalSharedTransitionScope.current
    var settledLaunchId by remember { mutableLongStateOf(0L) }
    var activeClosingItemId by remember { mutableStateOf<Long?>(null) }
    var activeClosingLaunchId by remember { mutableLongStateOf(0L) }
    val wasMatchingOverlay = remember { mutableStateOf(false) }

    val launchItemId = remember(overlayState.launchId, isMatchingOverlay) {
        if (isMatchingOverlay) overlayState.selectedItemId else null
    }
    val isLaunchSettled = overlayState.launchId != 0L && settledLaunchId == overlayState.launchId

    // Synchronously lock closingItemId on the exact frame isMatchingOverlay transitions true -> false
    // so only the currently viewed tile participates in the close transition.
    if (isMatchingOverlay) {
        wasMatchingOverlay.value = true
        if (overlayState.selectedItemId != null) {
            activeClosingItemId = overlayState.selectedItemId
            activeClosingLaunchId = overlayState.launchId
        }
    } else if (wasMatchingOverlay.value) {
        wasMatchingOverlay.value = false
    }

    LaunchedEffect(isMatchingOverlay, overlayState.launchId, sharedScope) {
        val launchId = overlayState.launchId
        if (isMatchingOverlay && launchId != 0L && sharedScope != null) {
            val becameActive = withTimeoutOrNull(1000L) {
                snapshotFlow { sharedScope.isTransitionActive }.first { it }
                true
            } ?: false
            if (becameActive) {
                Log.d(logTag, "Opening transition started for launchId=$launchId itemId=$launchItemId")
                snapshotFlow { !sharedScope.isTransitionActive }.first { it }
                settledLaunchId = launchId
                Log.d(logTag, "Opening transition settled for launchId=$launchId itemId=$launchItemId")
            } else {
                Log.d(logTag, "Opening transition never became active for launchId=$launchId; keeping unsettled")
            }
        }
    }

    LaunchedEffect(isMatchingOverlay, activeClosingLaunchId, sharedScope) {
        if (!isMatchingOverlay && activeClosingItemId != null) {
            val myClosingLaunchId = activeClosingLaunchId
            if (sharedScope != null) {
                val becameActive = withTimeoutOrNull(250L) {
                    snapshotFlow { sharedScope.isTransitionActive }.first { it }
                    true
                } ?: false
                if (becameActive) {
                    snapshotFlow { !sharedScope.isTransitionActive }.first { it }
                }
            }
            if (!isMatchingOverlay && activeClosingLaunchId == myClosingLaunchId) {
                activeClosingItemId = null
            }
        }
    }

    return remember(isMatchingOverlay, overlayState.selectedItemId, launchItemId, isLaunchSettled, activeClosingItemId) {
        GridHeroLaunchState(
            isMatchingOverlay = isMatchingOverlay,
            selectedItemId = overlayState.selectedItemId,
            launchItemId = launchItemId,
            isLaunchSettled = isLaunchSettled,
            closingItemId = if (!isMatchingOverlay) activeClosingItemId else null
        )
    }
}

/**
 * Keeps a paged media grid scrolled to the overlay's currently viewed item ONLY when offscreen,
 * accounting for date headers and unloaded Paging 3 pages.
 */
@Composable
fun GridOverlayScrollSyncEffect(
    isMatchingOverlay: Boolean,
    overlayState: MediaViewModel.MediaOverlayState,
    pagedItems: LazyPagingItems<MediaGridItem>,
    gridState: LazyGridState,
    dateGroupLookup: DateGroupIndexLookup? = null,
    hasDateHeaders: Boolean = false,
    headerItemCount: Int = 1,
    topClearancePx: Int,
    bottomClearancePx: Int
) {
    val overlayTargetId = if (isMatchingOverlay) overlayState.selectedItemId else null
    val overlayTargetMediaIndex = if (isMatchingOverlay) overlayState.selectedIndex else -1

    LaunchedEffect(
        overlayTargetId,
        overlayTargetMediaIndex,
        dateGroupLookup,
        hasDateHeaders,
        headerItemCount,
        topClearancePx,
        bottomClearancePx
    ) {
        val targetId = overlayTargetId ?: return@LaunchedEffect
        if (pagedItems.itemCount == 0) return@LaunchedEffect

        fun findInRange(start: Int, endInclusive: Int): Int {
            val clampedStart = start.coerceAtLeast(0)
            val clampedEnd = endInclusive.coerceAtMost(pagedItems.itemCount - 1)
            for (i in clampedStart..clampedEnd) {
                val entry = pagedItems.peek(i)
                if (entry is MediaGridItem.Media && entry.mediaItem.id == targetId) {
                    return i
                }
            }
            return -1
        }

        val estimatedPagingIndex = if (hasDateHeaders && dateGroupLookup != null && dateGroupLookup.groupCount > 0) {
            dateGroupLookup.pagingIndexForMediaIndex(overlayTargetMediaIndex) ?: overlayTargetMediaIndex
        } else {
            overlayTargetMediaIndex
        }.coerceAtLeast(0)

        var pagingIndex = findInRange(estimatedPagingIndex - 24, estimatedPagingIndex + 24)
        if (pagingIndex < 0) {
            pagingIndex = findInRange(0, pagedItems.itemCount - 1)
        }

        // Trigger forward Paging 3 loads if the user swiped past currently loaded pages.
        var loadSteps = 0
        while (pagingIndex < 0 && isActive && loadSteps < 60) {
            val appendState = pagedItems.loadState.append
            if (appendState.endOfPaginationReached || appendState is LoadState.Error) break
            val prevCount = pagedItems.itemCount
            if (prevCount == 0) break
            // Reading the last loaded item via get() notifies Paging 3 prefetchDistance to append next page.
            pagedItems[prevCount - 1]
            val changed = withTimeoutOrNull(1500L) {
                snapshotFlow {
                    pagedItems.itemCount > prevCount || pagedItems.loadState.append !is LoadState.Loading
                }.first { it }
            } ?: false
            if (!changed) break
            if (pagedItems.itemCount > prevCount) {
                pagingIndex = findInRange(prevCount, pagedItems.itemCount - 1)
            } else {
                break
            }
            loadSteps++
        }

        if (pagingIndex < 0) return@LaunchedEffect

        scrollGridItemIntoViewIfNeeded(
            gridState = gridState,
            targetLayoutIndex = pagingIndex + headerItemCount,
            topClearancePx = topClearancePx,
            bottomClearancePx = bottomClearancePx,
            isMediaLayoutIndex = { layoutIndex ->
                val pIdx = layoutIndex - headerItemCount
                pIdx in 0 until pagedItems.itemCount && pagedItems.peek(pIdx) is MediaGridItem.Media
            }
        )
    }
}

/**
 * Keeps a list-backed media grid scrolled to the overlay's currently viewed item ONLY when offscreen.
 */
@Composable
fun ListGridOverlayScrollSyncEffect(
    isMatchingOverlay: Boolean,
    overlayState: MediaViewModel.MediaOverlayState,
    items: List<MediaItem>,
    gridState: LazyGridState,
    headerItemCount: Int = 0,
    topClearancePx: Int,
    bottomClearancePx: Int,
    getLayoutIndexForItemId: ((Long) -> Int?)? = null
) {
    val overlayTargetId = if (isMatchingOverlay) overlayState.selectedItemId else null
    val overlayTargetMediaIndex = if (isMatchingOverlay) overlayState.selectedIndex else -1

    LaunchedEffect(
        overlayTargetId,
        overlayTargetMediaIndex,
        items.size,
        headerItemCount,
        topClearancePx,
        bottomClearancePx
    ) {
        val targetId = overlayTargetId ?: return@LaunchedEffect
        if (items.isEmpty()) return@LaunchedEffect
        val targetLayoutIndex = if (getLayoutIndexForItemId != null) {
            getLayoutIndexForItemId(targetId)
        } else {
            val mediaIndex = if (overlayTargetMediaIndex in items.indices && items[overlayTargetMediaIndex].id == targetId) {
                overlayTargetMediaIndex
            } else {
                items.indexOfFirst { it.id == targetId }
            }
            if (mediaIndex >= 0) headerItemCount + mediaIndex else null
        } ?: return@LaunchedEffect

        scrollGridItemIntoViewIfNeeded(
            gridState = gridState,
            targetLayoutIndex = targetLayoutIndex,
            topClearancePx = topClearancePx,
            bottomClearancePx = bottomClearancePx,
            isMediaLayoutIndex = { layoutIndex ->
                if (getLayoutIndexForItemId != null) {
                    layoutIndex >= headerItemCount
                } else {
                    (layoutIndex - headerItemCount) in items.indices
                }
            }
        )
    }
}

private suspend fun scrollGridItemIntoViewIfNeeded(
    gridState: LazyGridState,
    targetLayoutIndex: Int,
    topClearancePx: Int,
    bottomClearancePx: Int,
    isMediaLayoutIndex: (Int) -> Boolean
) {
    val layoutInfo = gridState.layoutInfo
    val usableTop = layoutInfo.viewportStartOffset + topClearancePx
    val usableBottom = (layoutInfo.viewportEndOffset - bottomClearancePx).coerceAtLeast(usableTop)
    val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetLayoutIndex }
    val isOnscreen = if (visibleItem != null && visibleItem.size.height > 0) {
        val visibleTop = maxOf(usableTop, visibleItem.offset.y)
        val visibleBottom = minOf(usableBottom, visibleItem.offset.y + visibleItem.size.height)
        val visibleHeight = (visibleBottom - visibleTop).coerceAtLeast(0)
        visibleHeight >= (visibleItem.size.height * 0.5f).toInt()
    } else {
        false
    }

    if (!isOnscreen) {
        val sampleTileHeight = layoutInfo.visibleItemsInfo
            .firstOrNull { info -> isMediaLayoutIndex(info.index) && info.size.height > 0 }
            ?.size?.height ?: 0
        val centeredOffset = (((usableBottom - usableTop) - sampleTileHeight) / 2).coerceAtLeast(0)
        gridState.scrollToItem(
            index = targetLayoutIndex,
            scrollOffset = -centeredOffset
        )
    }
}
