package com.prantiux.pixelgallery.ml

/**
 * Pure, testable heuristics and constants governing on-device ML indexing.
 */
object MlIndexingPolicy {

    const val LABEL_IMAGE_SIZE = 256
    const val OCR_IMAGE_SIZE = 512
    const val DB_FLUSH_INTERVAL = 25
    const val SESSION_CHUNK_LIMIT = 50
    const val MAX_CHARGING_SESSION_ITEMS = 500
    const val MAX_MANUAL_SESSION_ITEMS = 300
    const val MAX_SESSION_DURATION_MS = 8L * 60L * 1000L

    const val OCR_SYNTHETIC_CONFIDENCE = 0.88f
    const val OCR_WORD_CONFIDENCE = 0.90f
    const val MAX_OCR_TOKENS = 40

    private val OCR_TOKEN_REGEX = Regex("[\\p{L}\\p{N}]{3,24}")

    private val TEXT_PATH_HINTS = listOf(
        "screenshot",
        "screen_shot",
        "screen capture",
        "screencapture",
        "document",
        "receipt",
        "invoice",
        "scan",
        "whatsapp",
        "telegram",
        "download",
        "notes",
        "bill",
        "ticket",
        "whiteboard"
    )

    private val TEXT_VISUAL_LABELS = setOf(
        "text",
        "document",
        "paper",
        "screenshot",
        "receipt",
        "menu",
        "poster",
        "signage",
        "sign",
        "book",
        "page",
        "newspaper",
        "magazine",
        "letter",
        "envelope",
        "handwriting",
        "writing",
        "font",
        "whiteboard",
        "blackboard",
        "computer",
        "laptop",
        "monitor",
        "screen",
        "tablet",
        "mobile phone",
        "phone",
        "card",
        "ticket",
        "barcode",
        "invoice",
        "calendar",
        "notebook",
        "web page",
        "label",
        "comics",
        "illustration"
    )

    /**
     * Decide whether an image warrants running the heavier 512px TextRecognizer pass
     * after the fast 256px ImageLabeler pass.
     */
    fun shouldRunOcrForImage(
        bucketName: String?,
        displayName: String,
        path: String,
        width: Int,
        height: Int,
        detectedLabels: Collection<String>
    ): Boolean {
        val bucketLower = bucketName?.lowercase().orEmpty()
        val nameLower = displayName.lowercase()
        val pathLower = path.lowercase()

        if (TEXT_PATH_HINTS.any { hint ->
                bucketLower.contains(hint) || nameLower.contains(hint) || pathLower.contains(hint)
            }
        ) {
            return true
        }

        if (detectedLabels.any { raw ->
                val clean = raw.lowercase().trim()
                clean in TEXT_VISUAL_LABELS || TEXT_VISUAL_LABELS.any { keyword -> clean.contains(keyword) }
            }
        ) {
            return true
        }

        // Long scrolling screenshots or tall scanned receipts
        if (width > 0 && height > 0) {
            val maxDim = maxOf(width, height).toFloat()
            val minDim = minOf(width, height).toFloat()
            if (maxDim >= 800f && (maxDim / minDim) >= 2.35f) {
                return true
            }
        }

        return false
    }

    fun extractOcrTokens(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        return OCR_TOKEN_REGEX.findAll(rawText)
            .map { it.value.lowercase().replace(",", "").replace(":", "").trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_OCR_TOKENS)
            .toList()
    }

    /**
     * Merge visual ImageLabeler outputs and optional OCR tokens into Room column strings
     * (`labels`, `labelsWithConfidence`).
     */
    fun mergeLabelsAndOcr(
        visualLabels: List<Pair<String, Float>>,
        ocrTokens: List<String>
    ): Pair<String, String> {
        val merged = LinkedHashMap<String, Float>()
        visualLabels.forEach { (rawLabel, confidence) ->
            val clean = rawLabel.lowercase().replace(",", "").replace(":", "").trim()
            if (clean.isNotEmpty()) {
                val prev = merged[clean] ?: 0f
                if (confidence > prev) {
                    merged[clean] = confidence
                }
            }
        }

        if (ocrTokens.size >= 4) {
            merged.putIfAbsent("document", OCR_SYNTHETIC_CONFIDENCE)
            merged.putIfAbsent("text", OCR_SYNTHETIC_CONFIDENCE)
        }

        ocrTokens.forEach { token ->
            val clean = token.lowercase().replace(",", "").replace(":", "").trim()
            if (clean.isNotEmpty()) {
                val prev = merged[clean] ?: 0f
                if (OCR_WORD_CONFIDENCE > prev) {
                    merged[clean] = OCR_WORD_CONFIDENCE
                }
            }
        }

        val labels = merged.keys.joinToString(",")
        val labelsWithConfidence = merged.entries.joinToString(",") { (lbl, conf) -> "$lbl:$conf" }
        return labels to labelsWithConfidence
    }

    /**
     * Compute inter-frame yield delay (ms) so charging/background runs at top speed
     * while foreground UI activity or thermal stress backs off smoothly.
     */
    fun computeAdaptiveDelayMs(
        isCharging: Boolean,
        isAppInForeground: Boolean,
        isThermalThrottled: Boolean
    ): Long {
        return when {
            isThermalThrottled -> 250L
            isAppInForeground && !isCharging -> 60L
            isAppInForeground && isCharging -> 20L
            !isCharging -> 15L
            else -> 0L
        }
    }
}
