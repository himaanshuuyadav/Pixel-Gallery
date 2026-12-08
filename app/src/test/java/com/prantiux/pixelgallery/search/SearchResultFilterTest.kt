package com.prantiux.pixelgallery.search

import android.net.Uri
import com.prantiux.pixelgallery.data.MediaLabelEntity
import com.prantiux.pixelgallery.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchResultFilterTest {

    private fun mediaItem(id: Long): MediaItem = MediaItem(
        id = id,
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = "IMG_$id.jpg",
        bucketId = "cam",
        bucketName = "Camera",
        dateAdded = 1700000000L,
        size = 1024L,
        mimeType = "image/jpeg"
    )

    @Test
    fun parseLabelsWithConfidence_parsesValidEntriesOnly() {
        val parsed = SearchResultFilter.parseLabelsWithConfidence("dog:0.95, invalid, cat:0.78, :0.5")
        assertEquals(2, parsed.size)
        assertEquals("dog", parsed[0].label)
        assertEquals(0.95f, parsed[0].confidence, 0.001f)
        assertEquals("cat", parsed[1].label)
        assertEquals(0.78f, parsed[1].confidence, 0.001f)
    }

    @Test
    fun filterAndRank_usesWholeWordBoundary_notPartialSubstring() {
        val items = listOf(mediaItem(1L), mediaItem(2L))
        val labels = listOf(
            MediaLabelEntity(1L, "cat,pet", "cat:0.92,pet:0.85"),
            MediaLabelEntity(2L, "caterpillar,insect", "caterpillar:0.95,insect:0.80")
        )

        val matched = SearchResultFilter.filterAndRankMedia(
            query = "cat",
            matchedLabels = labels,
            mediaItems = items,
            hardFilter = true
        )
        assertEquals(listOf(1L), matched.map { it.id })
    }

    @Test
    fun filterAndRank_suppressesWeakAnimalMatch_whenStrongPersonSignalPresent() {
        val items = listOf(mediaItem(1L), mediaItem(2L))
        val labels = listOf(
            // Weak "cat" (0.76 < STRONG_SIGNAL_THRESHOLD 0.85) with strong person signal -> penalized
            MediaLabelEntity(1L, "person,cat", "person:0.92,cat:0.74"),
            // Strong "cat" (0.91) -> ranks first; item 1 is hard-filtered (< WEAK_MATCH_THRESHOLD 0.75)
            MediaLabelEntity(2L, "cat,pet", "cat:0.91,pet:0.82")
        )

        val matched = SearchResultFilter.filterAndRankMedia(
            query = "cat",
            matchedLabels = labels,
            mediaItems = items,
            hardFilter = true
        )
        assertEquals(listOf(2L), matched.map { it.id })
    }

    @Test
    fun filterAndRank_lowConfidenceExcludedWhenHardFilterEnabled() {
        val items = listOf(mediaItem(1L))
        val labels = listOf(MediaLabelEntity(1L, "food", "food:0.55"))

        val hard = SearchResultFilter.filterAndRankMedia("food", labels, items, hardFilter = true)
        val soft = SearchResultFilter.filterAndRankMedia("food", labels, items, hardFilter = false)

        assertTrue(hard.isEmpty())
        assertEquals(1, soft.size)
    }
}
