package com.prantiux.pixelgallery.ui.utils

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareUtilsTest {

    @Test
    fun resolveSharedMimeType_detectsExactSingleHomogeneousAndMixedTypes() {
        val singleJpeg = ShareUtils.resolveSharedMimeType(listOf("image/jpeg"))
        assertEquals("image/jpeg", singleJpeg.first)
        assertNull(singleJpeg.second)

        val multiImages = ShareUtils.resolveSharedMimeType(listOf("image/jpeg", "image/png", "image/webp"))
        assertEquals("image/*", multiImages.first)
        assertNull(multiImages.second)

        val multiVideos = ShareUtils.resolveSharedMimeType(listOf("video/mp4", "video/webm"))
        assertEquals("video/*", multiVideos.first)
        assertNull(multiVideos.second)

        val mixedMedia = ShareUtils.resolveSharedMimeType(listOf("image/jpeg", "video/mp4"))
        assertEquals("*/*", mixedMedia.first)
        assertArrayEquals(arrayOf("image/*", "video/*"), mixedMedia.second)

        val blankFallback = ShareUtils.resolveSharedMimeType(listOf("", "*/*"))
        assertEquals("*/*", blankFallback.first)
        assertNull(blankFallback.second)
    }

    @Test
    fun selectCustomActionKinds_omitsEditAndShowsPrivacyResizeCopyActions() {
        val singlePhoto = ShareUtils.selectCustomActionKinds(
            itemCount = 1,
            imageCount = 1,
            isLocationHidden = false,
            isResized = false
        )
        assertEquals(
            listOf(
                ShareCustomActionKind.HIDE_LOCATION,
                ShareCustomActionKind.SMALLER_SIZE,
                ShareCustomActionKind.COPY
            ),
            singlePhoto
        )

        val multiImages = ShareUtils.selectCustomActionKinds(
            itemCount = 3,
            imageCount = 3,
            isLocationHidden = false,
            isResized = false
        )
        assertEquals(
            listOf(
                ShareCustomActionKind.HIDE_LOCATION,
                ShareCustomActionKind.SMALLER_SIZE,
                ShareCustomActionKind.COPY
            ),
            multiImages
        )

        assertEquals(
            listOf(ShareCustomActionKind.COPY),
            ShareUtils.selectCustomActionKinds(
                itemCount = 1,
                imageCount = 0,
                isLocationHidden = false,
                isResized = false
            )
        )

        assertEquals(
            listOf(ShareCustomActionKind.SMALLER_SIZE, ShareCustomActionKind.COPY),
            ShareUtils.selectCustomActionKinds(
                itemCount = 1,
                imageCount = 1,
                isLocationHidden = true,
                isResized = false
            )
        )

        assertEquals(
            listOf(ShareCustomActionKind.COPY),
            ShareUtils.selectCustomActionKinds(
                itemCount = 2,
                imageCount = 2,
                isLocationHidden = true,
                isResized = true
            )
        )
    }

    @Test
    fun formatReadableBytesAndChooserTitle_formatsSizesAndStatesCleanly() {
        assertEquals("512 B", ShareUtils.formatReadableBytes(512L))
        assertEquals("340 KB", ShareUtils.formatReadableBytes(340L * 1024L))
        assertEquals("4.2 MB", ShareUtils.formatReadableBytes(4_404_019L))

        val single = ShareUtils.buildChooserTitle(
            itemCount = 1,
            firstDisplayName = "IMG_1024.jpg",
            totalBytes = 4_404_019L,
            isLocationHidden = false,
            isResized = false
        )
        assertEquals("IMG_1024.jpg • 4.2 MB", single)

        val stripped = ShareUtils.buildChooserTitle(
            itemCount = 1,
            firstDisplayName = "IMG_1024.jpg",
            totalBytes = 4_404_019L,
            isLocationHidden = true,
            isResized = false
        )
        assertEquals("Location hidden • IMG_1024.jpg • 4.2 MB", stripped)

        val resizedMulti = ShareUtils.buildChooserTitle(
            itemCount = 3,
            firstDisplayName = "IMG_1.jpg",
            totalBytes = 900L * 1024L,
            isLocationHidden = true,
            isResized = true
        )
        assertEquals("Smaller • 3 items • 900 KB", resizedMulti)
    }
}
