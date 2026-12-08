package com.prantiux.pixelgallery.ui.utils

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

object GridVideoPlaybackCoordinator {
    private val _isOverlayActive = MutableStateFlow(false)
    val isOverlayActive: StateFlow<Boolean> = _isOverlayActive.asStateFlow()

    fun setOverlayActive(active: Boolean) {
        _isOverlayActive.value = active
    }
}

@Composable
fun rememberAutoPlayVideoState(
    gridState: LazyGridState,
    isSelectionMode: Boolean = false,
    autoPlayEnabled: Boolean = true,
    itemCount: Int,
    getItemIsVideo: (index: Int) -> Boolean,
    getItemId: (index: Int) -> Long?
): AutoPlayVideoState {
    var playingMediaId by remember { mutableStateOf<Long?>(null) }
    var visibleVideoIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    val isOverlayActive by GridVideoPlaybackCoordinator.isOverlayActive.collectAsState()
    val effectiveAutoPlay = autoPlayEnabled && !isOverlayActive

    LaunchedEffect(gridState, isSelectionMode, effectiveAutoPlay, itemCount) {
        if (!effectiveAutoPlay) {
            playingMediaId = null
            visibleVideoIds = emptyList()
            return@LaunchedEffect
        }

        snapshotFlow {
            if (gridState.isScrollInProgress || isSelectionMode) null
            else gridState.layoutInfo
        }.collectLatest { layoutInfo ->
            if (layoutInfo == null) {
                playingMediaId = null
                visibleVideoIds = emptyList()
                return@collectLatest
            }

            // Wait to ensure scrolling has definitively stopped
            delay(250)

            val topBound = layoutInfo.beforeContentPadding
            val bottomBound = layoutInfo.viewportSize.height - layoutInfo.afterContentPadding

            // 1. Find all visible videos, sort them by top-to-bottom position
            val visibleVideos = layoutInfo.visibleItemsInfo.filter { itemInfo ->
                val itemTop = itemInfo.offset.y
                val itemBottom = itemTop + itemInfo.size.height
                val itemHeight = itemInfo.size.height

                val visibleTop = kotlin.math.max(topBound, itemTop)
                val visibleBottom = kotlin.math.min(bottomBound, itemBottom)
                val visibleHeight = kotlin.math.max(0, visibleBottom - visibleTop)

                // Require at least 70% of the video to be un-obscured
                val isMostlyVisible = visibleHeight >= itemHeight * 0.7f

                if (isMostlyVisible) {
                    val pagingIndex = itemInfo.index
                    getItemIsVideo(pagingIndex)
                } else false
            }.sortedBy { it.offset.y }

            val newVisibleVideoIds = visibleVideos.mapNotNull { itemInfo ->
                getItemId(itemInfo.index)
            }

            visibleVideoIds = newVisibleVideoIds
            if (playingMediaId !in newVisibleVideoIds) {
                playingMediaId = newVisibleVideoIds.firstOrNull()
            }
        }
    }

    return remember(playingMediaId, visibleVideoIds) {
        AutoPlayVideoState(
            playingMediaId = playingMediaId,
            visibleVideoIds = visibleVideoIds,
            onPlaybackComplete = { completedId ->
                val currentIndex = visibleVideoIds.indexOf(completedId)
                if (currentIndex != -1 && visibleVideoIds.isNotEmpty()) {
                    val nextIndex = (currentIndex + 1) % visibleVideoIds.size
                    playingMediaId = visibleVideoIds[nextIndex]
                }
            }
        )
    }
}

class AutoPlayVideoState(
    val playingMediaId: Long?,
    val visibleVideoIds: List<Long>,
    val onPlaybackComplete: (Long) -> Unit
)
