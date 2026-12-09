package com.prantiux.pixelgallery.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MlIndexingPolicyTest {

    @Test
    fun shouldRunOcr_skipsTypicalCameraSceneWithoutTextLabels() {
        val result = MlIndexingPolicy.shouldRunOcrForImage(
            bucketName = "Camera",
            displayName = "PXL_20261208_100512345.jpg",
            path = "/storage/emulated/0/DCIM/Camera/PXL_20261208_100512345.jpg",
            width = 3000,
            height = 4000,
            detectedLabels = listOf("Sky", "Mountain", "Nature", "Landscape")
        )
        assertFalse(result)
    }

    @Test
    fun shouldRunOcr_triggersForScreenshotsAndDocumentPaths() {
        assertTrue(
            MlIndexingPolicy.shouldRunOcrForImage(
                bucketName = "Screenshots",
                displayName = "Screenshot_20261208.png",
                path = "/storage/emulated/0/Pictures/Screenshots/Screenshot_20261208.png",
                width = 1080,
                height = 2400,
                detectedLabels = emptyList()
            )
        )
        assertTrue(
            MlIndexingPolicy.shouldRunOcrForImage(
                bucketName = "WhatsApp Images",
                displayName = "IMG-20261208-WA0001.jpg",
                path = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/IMG-20261208-WA0001.jpg",
                width = 1200,
                height = 1600,
                detectedLabels = listOf("Food")
            )
        )
    }

    @Test
    fun shouldRunOcr_triggersForTextAndDocumentVisualLabels() {
        assertTrue(
            MlIndexingPolicy.shouldRunOcrForImage(
                bucketName = "Camera",
                displayName = "PXL_20261208.jpg",
                path = "/storage/emulated/0/DCIM/Camera/PXL_20261208.jpg",
                width = 3000,
                height = 4000,
                detectedLabels = listOf("Paper", "Receipt")
            )
        )
    }

    @Test
    fun extractOcrTokens_dedupesFiltersAndCapsAt40() {
        val raw = (1..55).joinToString(" ") { idx -> "word$idx" } + " a bb word1"
        val tokens = MlIndexingPolicy.extractOcrTokens(raw)
        assertEquals(MlIndexingPolicy.MAX_OCR_TOKENS, tokens.size)
        assertTrue(tokens.contains("word1"))
        assertFalse(tokens.contains("bb"))
    }

    @Test
    fun mergeLabelsAndOcr_addsDocumentAndTextWhenAtLeast4Tokens() {
        val (labels, withConfidence) = MlIndexingPolicy.mergeLabelsAndOcr(
            visualLabels = listOf("Paper" to 0.72f),
            ocrTokens = listOf("invoice", "total", "amount", "paid")
        )
        val labelList = labels.split(",")
        assertTrue(labelList.containsAll(listOf("paper", "document", "text", "invoice", "paid")))
        assertTrue(withConfidence.contains("document:${MlIndexingPolicy.OCR_SYNTHETIC_CONFIDENCE}"))
        assertTrue(withConfidence.contains("invoice:${MlIndexingPolicy.OCR_WORD_CONFIDENCE}"))
    }

    @Test
    fun computeAdaptiveDelayMs_prioritizesThermalSafetyThenUiSmoothness() {
        assertEquals(
            0L,
            MlIndexingPolicy.computeAdaptiveDelayMs(
                isCharging = true,
                isAppInForeground = false,
                isThermalThrottled = false
            )
        )
        assertEquals(
            20L,
            MlIndexingPolicy.computeAdaptiveDelayMs(
                isCharging = true,
                isAppInForeground = true,
                isThermalThrottled = false
            )
        )
        assertEquals(
            60L,
            MlIndexingPolicy.computeAdaptiveDelayMs(
                isCharging = false,
                isAppInForeground = true,
                isThermalThrottled = false
            )
        )
        assertEquals(
            250L,
            MlIndexingPolicy.computeAdaptiveDelayMs(
                isCharging = true,
                isAppInForeground = false,
                isThermalThrottled = true
            )
        )
    }
}
