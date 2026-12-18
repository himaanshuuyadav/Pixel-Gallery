package com.prantiux.pixelgallery.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Gainmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import com.prantiux.pixelgallery.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

data class QuickMediaBadges(
    val isRaw: Boolean = false,
    val is4k: Boolean = false,
    val isBurst: Boolean = false,
    val isLikelyMotion: Boolean = false
)

data class PhotoCapabilities(
    val isRaw: Boolean = false,
    val isUltraHdr: Boolean = false,
    val isBurst: Boolean = false,
    val is4k: Boolean = false,
    val hasMotionPhoto: Boolean = false,
    val motionVideoFile: File? = null
)

object MediaCapabilitiesDetector {

    private val RAW_EXTENSIONS = setOf(
        "dng", "arw", "cr2", "cr3", "nef", "raf", "rw2", "orf", "pef", "srw"
    )

    private val FTYP_MARKER = byteArrayOf('f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
    private val capabilitiesCache = LruCache<String, PhotoCapabilities>(128)
    // Persistent lightweight flags (no File handles) so Ultra HDR / motion-photo badges appear synchronously on Frame 0.
    private val metadataFlagsCache = LruCache<String, PhotoCapabilities>(512)

    fun cacheKeyFor(item: MediaItem): String = "${item.id}_${item.size}"

    fun getCachedCapabilities(item: MediaItem): PhotoCapabilities? {
        val key = cacheKeyFor(item)
        capabilitiesCache.get(key)?.let { cached ->
            val motionFile = cached.motionVideoFile
            if (motionFile == null || (motionFile.exists() && motionFile.length() > 0L)) {
                return cached
            }
        }
        return metadataFlagsCache.get(key)
    }

    fun detectQuickBadges(item: MediaItem): QuickMediaBadges {
        val name = item.displayName
        val ext = name.substringAfterLast('.', "").lowercase()
        val isRaw = !item.isVideo && (
            ext in RAW_EXTENSIONS ||
                item.mimeType.contains("dng", ignoreCase = true) ||
                item.mimeType.contains("raw", ignoreCase = true)
            )
        val is4k = item.isVideo && (item.width >= 3840 || item.height >= 2160)
        val isBurst = name.contains("BURST", ignoreCase = true)
        val isLikelyMotion = !item.isVideo && (
            name.contains(".MP.", ignoreCase = true) ||
                name.contains("_MP.", ignoreCase = true) ||
                name.startsWith("MVIMG_", ignoreCase = true)
            )
        return QuickMediaBadges(
            isRaw = isRaw,
            is4k = is4k,
            isBurst = isBurst,
            isLikelyMotion = isLikelyMotion
        )
    }

    suspend fun inspectMediaCapabilities(context: Context, item: MediaItem): PhotoCapabilities =
        withContext(Dispatchers.IO) {
            val cacheKey = cacheKeyFor(item)
            capabilitiesCache.get(cacheKey)?.let { cached ->
                val motionFile = cached.motionVideoFile
                if (motionFile == null || (motionFile.exists() && motionFile.length() > 0L)) {
                    return@withContext cached
                }
            }

            val quick = detectQuickBadges(item)
            if (item.isVideo || item.uri.scheme == "secure") {
                val quickCaps = PhotoCapabilities(
                    isRaw = quick.isRaw,
                    isBurst = quick.isBurst,
                    is4k = quick.is4k,
                    hasMotionPhoto = false
                )
                capabilitiesCache.put(cacheKey, quickCaps)
                metadataFlagsCache.put(cacheKey, quickCaps)
                return@withContext quickCaps
            }

            var isUltraHdr = false
            var motionFile: File? = null

            try {
                // Read JPEG header/XMP prefix (up to 256 KB) to inspect XMP tags fast without loading full file
                val headerBytes = context.contentResolver.openInputStream(item.uri)?.use { stream ->
                    readUpTo(stream, 262_144)
                }

                if (headerBytes != null && headerBytes.isNotEmpty()) {
                    val headerText = String(headerBytes, StandardCharsets.ISO_8859_1)
                    isUltraHdr = headerText.contains("hdrgm:Version", ignoreCase = true) ||
                        headerText.contains("GainMap", ignoreCase = true)

                    val hasMotionHint = quick.isLikelyMotion ||
                        headerText.contains("MotionPhoto", ignoreCase = true) ||
                        headerText.contains("MicroVideo", ignoreCase = true)

                    if (hasMotionHint) {
                        val totalSize = resolveFileSize(context, item)
                        val offsetFromEnd = parseMotionVideoLengthFromXmp(headerText)
                        motionFile = extractMotionVideo(
                            context = context,
                            item = item,
                            totalSize = totalSize,
                            explicitLengthFromEnd = offsetFromEnd
                        )
                    }
                }
            } catch (_: Exception) {
            }

            val result = PhotoCapabilities(
                isRaw = quick.isRaw,
                isUltraHdr = isUltraHdr,
                isBurst = quick.isBurst,
                is4k = quick.is4k,
                hasMotionPhoto = motionFile != null,
                motionVideoFile = motionFile
            )
            capabilitiesCache.put(cacheKey, result)
            metadataFlagsCache.put(cacheKey, result.copy(motionVideoFile = null))
            result
        }

    fun clearMotionPreviewCache(context: Context) {
        capabilitiesCache.evictAll()
        try {
            File(context.cacheDir, "motion_preview").listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
        }
    }

    /**
     * Preserves Android 14+ Ultra HDR gainmap onto an exported JPEG bitmap when the source contains one.
     */
    fun attachPreservedGainmapIfSupported(
        context: Context,
        sourceUri: Uri,
        exportBitmap: Bitmap
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        try {
            val orientation = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                androidx.exifinterface.media.ExifInterface(stream).getAttributeInt(
                    androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
                )
            } ?: androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL

            val opts = BitmapFactory.Options().apply {
                inSampleSize = 2
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val srcBitmap = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return

            try {
                val srcGainmap = srcBitmap.gainmap ?: return
                val rawGm = srcGainmap.gainmapContents
                val orientedGm = orientGainmapBitmap(rawGm, orientation)
                val targetW = (exportBitmap.width / 2).coerceAtLeast(1)
                val targetH = (exportBitmap.height / 2).coerceAtLeast(1)
                val scaledContents = if (orientedGm.width != targetW || orientedGm.height != targetH) {
                    val scaled = Bitmap.createScaledBitmap(orientedGm, targetW, targetH, true)
                    if (orientedGm !== rawGm) orientedGm.recycle()
                    scaled
                } else if (orientedGm === rawGm) {
                    rawGm.copy(rawGm.config ?: Bitmap.Config.ALPHA_8, false)
                } else {
                    orientedGm
                }

                val newGainmap = Gainmap(scaledContents).apply {
                    val rMin = srcGainmap.ratioMin
                    val rMax = srcGainmap.ratioMax
                    setRatioMin(rMin[0], rMin[1], rMin[2])
                    setRatioMax(rMax[0], rMax[1], rMax[2])
                    val gamma = srcGainmap.gamma
                    setGamma(gamma[0], gamma[1], gamma[2])
                    val eSdr = srcGainmap.epsilonSdr
                    setEpsilonSdr(eSdr[0], eSdr[1], eSdr[2])
                    val eHdr = srcGainmap.epsilonHdr
                    setEpsilonHdr(eHdr[0], eHdr[1], eHdr[2])
                    minDisplayRatioForHdrTransition = srcGainmap.minDisplayRatioForHdrTransition
                    displayRatioForFullHdr = srcGainmap.displayRatioForFullHdr
                }
                exportBitmap.gainmap = newGainmap
            } finally {
                srcBitmap.recycle()
            }
        } catch (_: Exception) {
        }
    }

    private fun orientGainmapBitmap(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = android.graphics.Matrix()
        when (orientation) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun resolveFileSize(context: Context, item: MediaItem): Long {
        if (item.size > 0L) return item.size
        return try {
            context.contentResolver.openAssetFileDescriptor(item.uri, "r")?.use { it.length } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }

    private fun parseMotionVideoLengthFromXmp(xmp: String): Long? {
        // Legacy Google Camera XMP: GCamera:MicroVideoOffset="1234567"
        Regex("""GCamera:MicroVideoOffset="(\d+)"""").find(xmp)?.groupValues?.getOrNull(1)
            ?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }

        // Container XMP MotionPhoto format: Item:Mime="video/mp4" ... Item:Length="1234567"
        val containerPatterns = listOf(
            Regex("""Item:Mime="video/mp4"[^>]*?Item:Length="(\d+)""""),
            Regex("""Item:Length="(\d+)"[^>]*?Item:Mime="video/mp4"""")
        )
        for (pattern in containerPatterns) {
            pattern.find(xmp)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
                ?.let { return it }
        }
        return null
    }

    private fun extractMotionVideo(
        context: Context,
        item: MediaItem,
        totalSize: Long,
        explicitLengthFromEnd: Long?
    ): File? {
        val cacheDir = File(context.cacheDir, "motion_preview").apply {
            if (!exists()) mkdirs()
        }
        val outFile = File(cacheDir, "motion_${item.id}.mp4")
        if (outFile.exists() && outFile.length() > 0L) {
            return outFile
        }
        val existingFiles = cacheDir.listFiles()
            ?.filter { it.isFile && it.name != outFile.name }
            ?.sortedBy { it.lastModified() }
            .orEmpty()
        if (existingFiles.size > 8) {
            existingFiles.take(existingFiles.size - 8).forEach { it.delete() }
        }

        // Fast exact slice when XMP length and total size are known
        if (explicitLengthFromEnd != null && totalSize > explicitLengthFromEnd && explicitLengthFromEnd in 1024L..64_000_000L) {
            val startOffset = totalSize - explicitLengthFromEnd
            val copied = context.contentResolver.openInputStream(item.uri)?.use { input ->
                skipExact(input, startOffset)
                FileOutputStream(outFile).use { fos ->
                    input.copyTo(fos)
                }
                true
            } ?: false
            if (copied && outFile.exists() && outFile.length() > 1024L) {
                return outFile
            }
        }

        // Fallback: stream up to last 12 MB using a 64 KB sliding chunk reader (avoids large heap buffer allocations)
        if (totalSize in 2048L..128_000_000L) {
            val scanWindow = minOf(totalSize, 12_000_000L)
            val tailStart = totalSize - scanWindow
            val mp4AbsoluteStart = context.contentResolver.openInputStream(item.uri)?.use { input ->
                skipExact(input, tailStart)
                findMp4BoxStartStreaming(input, tailStart, scanWindow)
            } ?: -1L

            if (mp4AbsoluteStart >= 0L && (totalSize - mp4AbsoluteStart) > 1024L) {
                val copied = context.contentResolver.openInputStream(item.uri)?.use { input ->
                    skipExact(input, mp4AbsoluteStart)
                    FileOutputStream(outFile).use { fos ->
                        input.copyTo(fos, bufferSize = 16_384)
                    }
                    true
                } ?: false
                if (copied && outFile.exists() && outFile.length() > 1024L) {
                    return outFile
                }
            }
        }

        return null
    }

    private fun findMp4BoxStartStreaming(input: InputStream, startOffset: Long, maxBytesToScan: Long): Long {
        val chunkSize = 65_536
        val overlap = 12
        val window = ByteArray(overlap + chunkSize)
        var carry = 0
        var totalRead = 0L
        while (totalRead < maxBytesToScan) {
            val remaining = (maxBytesToScan - totalRead).coerceAtMost(chunkSize.toLong()).toInt()
            val n = input.read(window, carry, remaining)
            if (n <= 0) break
            val available = carry + n
            val matchIndex = findMp4BoxStart(window, available)
            if (matchIndex >= 0) {
                return startOffset + totalRead - carry + matchIndex
            }
            totalRead += n
            if (available >= overlap) {
                System.arraycopy(window, available - overlap, window, 0, overlap)
                carry = overlap
            } else {
                System.arraycopy(window, 0, window, 0, available)
                carry = available
            }
        }
        return -1L
    }

    private fun findMp4BoxStart(bytes: ByteArray, length: Int = bytes.size): Int {
        for (i in 4 until length - 8) {
            if (bytes[i] == FTYP_MARKER[0] &&
                bytes[i + 1] == FTYP_MARKER[1] &&
                bytes[i + 2] == FTYP_MARKER[2] &&
                bytes[i + 3] == FTYP_MARKER[3]
            ) {
                val boxSize = ((bytes[i - 4].toInt() and 0xFF) shl 24) or
                    ((bytes[i - 3].toInt() and 0xFF) shl 16) or
                    ((bytes[i - 2].toInt() and 0xFF) shl 8) or
                    (bytes[i - 1].toInt() and 0xFF)
                if (boxSize in 16..64) {
                    return i - 4
                }
            }
        }
        return -1
    }

    private fun skipExact(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                if (input.read() == -1) break
                remaining--
            }
        }
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(minOf(maxBytes, 65_536))
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val n = input.read(buffer, 0, toRead)
            if (n <= 0) break
            out.write(buffer, 0, n)
            total += n
        }
        return out.toByteArray()
    }
}
