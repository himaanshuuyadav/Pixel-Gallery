package com.prantiux.pixelgallery.ui.utils

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap

private val DAY_3_RADII = Pair(8.dp, 4.dp)
private val DAY_4_RADII = Pair(6.dp, 3.dp)
private val MONTH_6_RADII = Pair(4.dp, 2.dp)
private val MONTH_9_RADII = Pair(2.dp, 1.dp)
private val SharpCornerShape = RoundedCornerShape(0.dp)
private val CachedGridShapes = ConcurrentHashMap<Long, RoundedCornerShape>()

private fun cachedCornerShape(
    topStart: Dp,
    topEnd: Dp,
    bottomStart: Dp,
    bottomEnd: Dp
): RoundedCornerShape {
    val key = ((topStart.value.toInt() and 0xFF).toLong() shl 24) or
        ((topEnd.value.toInt() and 0xFF).toLong() shl 16) or
        ((bottomStart.value.toInt() and 0xFF).toLong() shl 8) or
        (bottomEnd.value.toInt() and 0xFF).toLong()
    return CachedGridShapes.getOrPut(key) {
        RoundedCornerShape(
            topStart = topStart,
            topEnd = topEnd,
            bottomStart = bottomStart,
            bottomEnd = bottomEnd
        )
    }
}

/**
 * Calculates the local index and total items for a media item within its date group,
 * given its global index in the flattened list (Headers + Media).
 */
fun getLocalPositionInDateGroup(
    globalIndex: Int,
    dateGroups: List<com.prantiux.pixelgallery.ui.components.DateGroupInfo>,
    contentOffsetIndex: Int = 1
): Pair<Int, Int>? {
    var currentIndex = contentOffsetIndex
    for (group in dateGroups) {
        if (globalIndex == currentIndex) return null // Header

        val groupStart = currentIndex + 1
        val groupEnd = currentIndex + group.itemCount

        if (globalIndex in groupStart..groupEnd) {
            return Pair(globalIndex - groupStart, group.itemCount)
        }

        currentIndex += group.itemCount + 1
    }
    return null
}

/**
 * Binary-search lookup for computing item local index, header index, and group size in O(log G)
 * instead of O(G) or backward linear scans inside scrolling LazyVerticalGrid items.
 */
class DateGroupIndexLookup(
    dateGroups: List<com.prantiux.pixelgallery.ui.components.DateGroupInfo>,
    contentOffsetIndex: Int = 1
) {
    private val starts = IntArray(dateGroups.size)
    private val counts = IntArray(dateGroups.size)
    private val titles = Array(dateGroups.size) { "" }
    private val keys = Array(dateGroups.size) { "" }

    val groupCount: Int get() = starts.size

    init {
        var currentIndex = contentOffsetIndex
        for (i in dateGroups.indices) {
            starts[i] = currentIndex + 1
            val count = dateGroups[i].itemCount
            counts[i] = count
            titles[i] = dateGroups[i].displayDate
            keys[i] = dateGroups[i].date
            currentIndex += count + 1
        }
    }

    fun getLocalPosition(globalIndex: Int): Pair<Int, Int>? {
        if (starts.isEmpty()) return null
        var low = 0
        var high = starts.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val groupStart = starts[mid]
            val headerIndex = groupStart - 1
            val groupEnd = groupStart + counts[mid] - 1
            when {
                globalIndex < headerIndex -> high = mid - 1
                globalIndex == headerIndex -> return null
                globalIndex <= groupEnd -> return Pair(globalIndex - groupStart, counts[mid])
                else -> low = mid + 1
            }
        }
        return null
    }

    /**
     * Finds the group index owning [globalIndex] (whether [globalIndex] is the header itself or a child media item).
     * Returns -1 if [globalIndex] precedes the first group or groups are empty.
     */
    fun getOwningGroupIndex(globalIndex: Int): Int {
        if (starts.isEmpty() || globalIndex < starts[0] - 1) return -1
        var low = 0
        var high = starts.size - 1
        var best = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val headerIndex = starts[mid] - 1
            if (headerIndex <= globalIndex) {
                best = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return best
    }

    fun headerIndexAt(groupIndex: Int): Int = starts[groupIndex] - 1
    fun itemCountAt(groupIndex: Int): Int = counts[groupIndex]
    fun displayDateAt(groupIndex: Int): String = titles[groupIndex]
    fun dateKeyAt(groupIndex: Int): String = keys[groupIndex]

    fun pagingIndexForMediaIndex(mediaIndex: Int): Int? {
        if (mediaIndex < 0) return null
        var remaining = mediaIndex
        for (i in counts.indices) {
            val count = counts[i]
            if (remaining < count) {
                return starts[i] + remaining
            }
            remaining -= count
        }
        return null
    }
}

fun cornerRadiiForGridType(gridType: com.prantiux.pixelgallery.viewmodel.GridType): Pair<Dp, Dp> {
    return when (gridType) {
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_3 -> DAY_3_RADII
        com.prantiux.pixelgallery.viewmodel.GridType.DAY_4 -> DAY_4_RADII
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_6 -> MONTH_6_RADII
        com.prantiux.pixelgallery.viewmodel.GridType.MONTH_9 -> MONTH_9_RADII
    }
}

fun getGridItemCornerShape(
    index: Int,
    totalItems: Int,
    columns: Int = 3,
    defaultRadius: Dp = 4.dp,
    accentRadius: Dp = 8.dp,
    cornerType: String = "Rounded"
): RoundedCornerShape {
    if (cornerType == "Sharp") return SharpCornerShape

    val row = index / columns
    val col = index % columns
    val totalRows = (totalItems + columns - 1) / columns
    val lastRowItemCount = if (totalItems % columns == 0) columns else totalItems % columns

    val isFirstRow = row == 0
    val isLastRow = row == totalRows - 1
    val isFirstColumn = col == 0
    val isLastColumn = col == columns - 1
    val isLastItemInRow = isLastRow && col == lastRowItemCount - 1

    if (totalItems == 1) {
        return cachedCornerShape(accentRadius, accentRadius, accentRadius, accentRadius)
    }

    if (totalRows == 1) {
        return when {
            isFirstColumn && lastRowItemCount == 1 ->
                cachedCornerShape(accentRadius, accentRadius, accentRadius, accentRadius)
            isFirstColumn ->
                cachedCornerShape(accentRadius, defaultRadius, accentRadius, defaultRadius)
            isLastItemInRow ->
                cachedCornerShape(defaultRadius, accentRadius, defaultRadius, accentRadius)
            else ->
                cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, defaultRadius)
        }
    }

    if (isLastRow && lastRowItemCount == 1) {
        return cachedCornerShape(defaultRadius, defaultRadius, accentRadius, accentRadius)
    }

    if (isFirstRow) {
        return when {
            isFirstColumn -> cachedCornerShape(accentRadius, defaultRadius, defaultRadius, defaultRadius)
            isLastColumn -> cachedCornerShape(defaultRadius, accentRadius, defaultRadius, defaultRadius)
            else -> cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, defaultRadius)
        }
    }

    if (isLastRow) {
        return when {
            isFirstColumn -> cachedCornerShape(defaultRadius, defaultRadius, accentRadius, defaultRadius)
            isLastItemInRow -> cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, accentRadius)
            else -> cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, defaultRadius)
        }
    }

    return cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, defaultRadius)
}

fun getAlbumPreviewCornerShape(
    index: Int,
    defaultRadius: Dp = 4.dp,
    accentRadius: Dp = 8.dp
): RoundedCornerShape {
    return when (index) {
        0 -> cachedCornerShape(accentRadius, defaultRadius, defaultRadius, defaultRadius)
        2 -> cachedCornerShape(defaultRadius, accentRadius, defaultRadius, defaultRadius)
        3 -> cachedCornerShape(defaultRadius, defaultRadius, accentRadius, defaultRadius)
        5 -> cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, accentRadius)
        else -> cachedCornerShape(defaultRadius, defaultRadius, defaultRadius, defaultRadius)
    }
}
