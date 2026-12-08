package com.prantiux.pixelgallery.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure JVM unit tests for grid thumbnail duration formatting.
 */
class DurationFormatterTest {

    @Test
    fun formatDuration_seconds_onlyShowsMinutesAndSeconds() {
        val result = formatDuration(65000L) // 1:05
        assertEquals("1:05", result)
    }

    @Test
    fun formatDuration_minutes_showsZeroPaddedSeconds() {
        val result = formatDuration(125000L) // 2:05
        assertEquals("2:05", result)
    }

    @Test
    fun formatDuration_hours_showsFullFormat() {
        val result = formatDuration(3665000L) // 1:01:05
        assertEquals("1:01:05", result)
    }

    @Test
    fun formatDuration_zeroSeconds_showsZeroZero() {
        val result = formatDuration(60000L) // 1:00
        assertEquals("1:00", result)
    }
}
