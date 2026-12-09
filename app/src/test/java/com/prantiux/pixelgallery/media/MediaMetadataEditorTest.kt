package com.prantiux.pixelgallery.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class MediaMetadataEditorTest {

    @Test
    fun splitFileName_splitsStemAndExtensionCleanly() {
        assertEquals("IMG_2026" to ".jpg", MediaMetadataEditor.splitFileName("IMG_2026.jpg"))
        assertEquals("archive.tar" to ".gz", MediaMetadataEditor.splitFileName("archive.tar.gz"))
        assertEquals("README" to "", MediaMetadataEditor.splitFileName("README"))
        assertEquals(".nomedia" to "", MediaMetadataEditor.splitFileName(".nomedia"))
    }

    @Test
    fun buildUpdatedDisplayName_sanitizesAndPreservesOriginalExtension() {
        assertEquals(
            "vacation_photo.jpg",
            MediaMetadataEditor.buildUpdatedDisplayName("vacation_photo", "IMG_001.jpg")
        )
        assertEquals(
            "vacation_photo.jpg",
            MediaMetadataEditor.buildUpdatedDisplayName("vacation_photo.jpg", "IMG_001.jpg")
        )
        assertEquals(
            "clean name.png",
            MediaMetadataEditor.buildUpdatedDisplayName("  clean/name:*?  ".replace("/", " "), "shot.png")
        )
        assertNull(MediaMetadataEditor.buildUpdatedDisplayName("   ", "IMG_001.jpg"))
        assertNull(MediaMetadataEditor.buildUpdatedDisplayName("/***", "IMG_001.jpg"))
    }

    @Test
    fun parseCoordinates_validatesBoundsAndFormats() {
        assertEquals(28.6139 to 77.2090, MediaMetadataEditor.parseCoordinates("28.6139", " 77.2090 "))
        assertEquals(-90.0 to 180.0, MediaMetadataEditor.parseCoordinates("-90", "180"))
        assertNull(MediaMetadataEditor.parseCoordinates("90.1", "77.0"))
        assertNull(MediaMetadataEditor.parseCoordinates("28.6", "-180.5"))
        assertNull(MediaMetadataEditor.parseCoordinates("abc", "77.0"))
        assertNull(MediaMetadataEditor.parseCoordinates("NaN", "0.0"))
    }

    @Test
    fun exifDateTime_roundTripsEpochMillisWithOffset() {
        val utc = TimeZone.getTimeZone("UTC")
        val targetMs = 1_765_200_000_000L // 2025-12-08T13:20:00Z
        val (dateStr, offsetStr) = MediaMetadataEditor.formatExifDateTime(targetMs, utc)
        assertEquals("+00:00", offsetStr)
        val parsed = MediaMetadataEditor.parseExifDateTimeMs(dateStr, offsetStr)
        assertEquals(targetMs, parsed)
    }
}
