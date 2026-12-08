package com.prantiux.pixelgallery.search

import android.net.Uri
import com.prantiux.pixelgallery.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchEngineTest {

    private fun item(
        id: Long,
        name: String,
        bucket: String = "Camera",
        isVideo: Boolean = false,
        mimeType: String = if (isVideo) "video/mp4" else "image/jpeg",
        size: Long = 2_000_000L,
        dateAddedSec: Long = System.currentTimeMillis() / 1000L,
        isFavorite: Boolean = false
    ): MediaItem = MediaItem(
        id = id,
        uri = Uri.parse("content://media/external/file/$id"),
        displayName = name,
        bucketId = bucket.lowercase(),
        bucketName = bucket,
        dateAdded = dateAddedSec,
        size = size,
        mimeType = mimeType,
        duration = if (isVideo) 12_000L else 0L,
        isVideo = isVideo,
        isFavorite = isFavorite
    )

    @Test
    fun blankQuery_returnsEmptyResults() {
        val media = listOf(item(1, "beach.jpg"))
        val result = SearchEngine.search("   ", media)
        assertTrue(result.matchedAlbums.isEmpty())
        assertTrue(result.matchedMedia.isEmpty())
    }

    @Test
    fun typeFilters_videosScreenshotsGifsFavouritesSelfies_workAccurately() {
        val media = listOf(
            item(1, "PXL_video.mp4", bucket = "Camera", isVideo = true),
            item(2, "Screenshot_2026.png", bucket = "Screenshots"),
            item(3, "funny.gif", bucket = "Downloads", mimeType = "image/gif"),
            item(4, "sunset.jpg", bucket = "Camera", isFavorite = true),
            item(5, "selfie_front.jpg", bucket = "Camera")
        )

        assertEquals(listOf(1L), SearchEngine.search("videos", media).matchedMedia.map { it.id })
        assertEquals(listOf(2L), SearchEngine.search("screenshots", media).matchedMedia.map { it.id })
        assertEquals(listOf(3L), SearchEngine.search("gif", media).matchedMedia.map { it.id })
        assertEquals(listOf(4L), SearchEngine.search("favourites", media).matchedMedia.map { it.id })
        assertEquals(listOf(5L), SearchEngine.search("selfies", media).matchedMedia.map { it.id })
    }

    @Test
    fun yearAndSizeAndFilename_combineProperly() {
        val cal2024 = Calendar.getInstance().apply { set(2024, Calendar.MARCH, 15, 10, 0, 0) }
        val cal2025 = Calendar.getInstance().apply { set(2025, Calendar.JUNE, 20, 10, 0, 0) }
        val media = listOf(
            item(1, "trip_goa.mp4", isVideo = true, size = 150_000_000L, dateAddedSec = cal2024.timeInMillis / 1000L),
            item(2, "trip_goa.mp4", isVideo = true, size = 150_000_000L, dateAddedSec = cal2025.timeInMillis / 1000L),
            item(3, "trip_small.mp4", isVideo = true, size = 1_000_000L, dateAddedSec = cal2024.timeInMillis / 1000L)
        )

        val result = SearchEngine.search("large videos 2024 goa", media)
        assertEquals(listOf(1L), result.matchedMedia.map { it.id })
    }

    @Test
    fun albumNameMatch_ranksMatchedAlbum() {
        val media = listOf(
            item(1, "img_1.jpg", bucket = "Vacation"),
            item(2, "img_2.jpg", bucket = "Work")
        )
        val result = SearchEngine.search("vacation", media)
        assertEquals(listOf("Vacation"), result.matchedAlbums.map { it.albumName })
        assertEquals(listOf(1L), result.matchedMedia.map { it.id })
    }
}
