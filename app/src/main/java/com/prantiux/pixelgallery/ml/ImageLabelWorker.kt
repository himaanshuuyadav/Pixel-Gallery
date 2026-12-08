package com.prantiux.pixelgallery.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import android.util.Size
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.prantiux.pixelgallery.data.AppDatabase
import com.prantiux.pixelgallery.data.MediaLabelEntity
import com.prantiux.pixelgallery.data.toMediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException

/**
 * Background worker for processing images with ML Kit Image Labeling
 * 
 * Features:
 * - Runs only when device is charging
 * - Processes images in batches (10-20 per run)
 * - Skips already-processed images
 * - Uses downscaled bitmaps (224x224) for efficiency
 * - 100% on-device, no cloud APIs
 */
class ImageLabelWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "ImageLabelWorker"
        private const val TARGET_IMAGE_SIZE = 512 // Downscale cleanly for both labeling and OCR
        private const val OCR_SYNTHETIC_CONFIDENCE = 0.88f
        private const val OCR_WORD_CONFIDENCE = 0.90f
        private val OCR_TOKEN_REGEX = Regex("[\\p{L}\\p{N}]{3,24}")
        const val KEY_PROGRESS = "progress"
        const val KEY_TOTAL = "total"
        private const val PROGRESS_UPDATE_INTERVAL = 5 // Update progress every 5 images
        private const val BATCH_LIMIT = 50 // Only process 50 images per run to avoid CPU starvation
    }

    override suspend fun doWork(): Result {
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "═══════════════════════════════════════")
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "🤖 ML IMAGE LABELING WORKER STARTED")
        if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "═══════════════════════════════════════")
        
        return try {
            val database = AppDatabase.getDatabase(applicationContext)
            val labelDao = database.mediaLabelDao()
            // Get all images from Room (Room-first)
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "📸 Loading images from Room...")
            val allImages = database.mediaDao().getAllImagesOnce().map { it.toMediaItem() }
            val totalImages = allImages.size
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "📊 Total images found: $totalImages")
            
            // Get already processed IDs
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "🔍 Checking already processed images...")
            val processedIds = labelDao.getAllProcessedIds().toSet()
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "✅ Already labeled: ${processedIds.size} images")
            
            // Filter unprocessed images
            val unprocessedImages = allImages.filter { it.id !in processedIds }
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "⏳ Remaining to process: ${unprocessedImages.size} images")
            
            if (unprocessedImages.isEmpty()) {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "")
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "═══════════════════════════════════════")
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "🎉 ALL IMAGES ALREADY LABELED!")
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "📊 Total: $totalImages / $totalImages (100%)")
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "═══════════════════════════════════════")
                return Result.success(workDataOf(
                    KEY_PROGRESS to totalImages,
                    KEY_TOTAL to totalImages
                ))
            }
            
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "")
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "📦 Processing ALL ${unprocessedImages.size} images continuously...")
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(TAG, "───────────────────────────────────────")
            
            // Process at most BATCH_LIMIT images to avoid CPU starvation
            val batch = unprocessedImages.take(BATCH_LIMIT)
            
            val options = ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.6f)
                .build()
            val labeler = ImageLabeling.getClient(options)
            val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

            var successCount = 0
            val pendingInserts = ArrayList<MediaLabelEntity>(PROGRESS_UPDATE_INTERVAL)

            try {
                batch.forEachIndexed { index, mediaItem ->
                    if (isStopped) return@forEachIndexed
                    val currentNum = index + 1
                    val totalCount = batch.size
                    var bitmap: Bitmap? = null
                    try {
                        bitmap = loadDownscaledBitmap(mediaItem.uri.toString(), TARGET_IMAGE_SIZE)

                        if (bitmap != null) {
                            val image = InputImage.fromBitmap(bitmap, 0)
                            val labels = labeler.process(image).await()
                            val ocrTokens = try {
                                val ocrResult = textRecognizer.process(image).await()
                                OCR_TOKEN_REGEX.findAll(ocrResult.text)
                                    .map { it.value.lowercase().replace(",", "").replace(":", "") }
                                    .distinct()
                                    .take(40)
                                    .toList()
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                emptyList()
                            }

                            val merged = LinkedHashMap<String, Float>()
                            labels.forEach { label ->
                                val clean = label.text.lowercase().replace(",", "").replace(":", "").trim()
                                if (clean.isNotEmpty()) {
                                    val prev = merged[clean] ?: 0f
                                    if (label.confidence > prev) merged[clean] = label.confidence
                                }
                            }
                            if (ocrTokens.size >= 4) {
                                merged.putIfAbsent("document", OCR_SYNTHETIC_CONFIDENCE)
                                merged.putIfAbsent("text", OCR_SYNTHETIC_CONFIDENCE)
                            }
                            ocrTokens.forEach { token ->
                                val prev = merged[token] ?: 0f
                                if (OCR_WORD_CONFIDENCE > prev) {
                                    merged[token] = OCR_WORD_CONFIDENCE
                                }
                            }

                            pendingInserts.add(
                                MediaLabelEntity(
                                    mediaId = mediaItem.id,
                                    labels = merged.keys.joinToString(","),
                                    labelsWithConfidence = merged.entries.joinToString(",") { (lbl, conf) ->
                                        "$lbl:$conf"
                                    }
                                )
                            )
                            successCount++
                        } else {
                            Log.w(TAG, "Failed to load bitmap for ${mediaItem.id}; marking processed to avoid retry loop")
                            pendingInserts.add(
                                MediaLabelEntity(
                                    mediaId = mediaItem.id,
                                    labels = "",
                                    labelsWithConfidence = ""
                                )
                            )
                            successCount++
                        }

                        if (pendingInserts.size >= PROGRESS_UPDATE_INTERVAL || currentNum == totalCount) {
                            labelDao.insertAll(pendingInserts.toList())
                            pendingInserts.clear()
                            val currentProcessed = processedIds.size + successCount
                            setProgress(
                                workDataOf(
                                    KEY_PROGRESS to currentProcessed,
                                    KEY_TOTAL to totalImages
                                )
                            )
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        Log.e(TAG, "Error labeling ${mediaItem.id}: ${e.message}")
                        pendingInserts.add(
                            MediaLabelEntity(
                                mediaId = mediaItem.id,
                                labels = "",
                                labelsWithConfidence = ""
                            )
                        )
                        successCount++
                    } finally {
                        bitmap?.let { if (!it.isRecycled) it.recycle() }
                    }

                    kotlinx.coroutines.delay(50)
                }

                if (pendingInserts.isNotEmpty()) {
                    labelDao.insertAll(pendingInserts)
                    pendingInserts.clear()
                }
            } finally {
                try { labeler.close() } catch (_: Exception) {}
                try { textRecognizer.close() } catch (_: Exception) {}
            }

            val processedCount = processedIds.size + successCount

            // Chain the next batch safely after current worker completes using APPEND_OR_REPLACE
            if (!isStopped && unprocessedImages.size > batch.size && ImageLabelScheduler.isCharging(applicationContext)) {
                ImageLabelScheduler.scheduleDeferredLabeling(
                    applicationContext,
                    delaySeconds = 5L,
                    appendChain = true
                )
            }

            Result.success(
                workDataOf(
                    KEY_PROGRESS to processedCount,
                    KEY_TOTAL to totalImages
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Worker failed", e)
            Result.failure()
        }
    }

    /**
     * Load bitmap downscaled to target size for efficient ML processing.
     * Prefers ContentResolver.loadThumbnail on API 29+ (respects EXIF orientation).
     */
    private fun loadDownscaledBitmap(uriString: String, targetSize: Int): Bitmap? {
        return try {
            val uri = android.net.Uri.parse(uriString)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    return applicationContext.contentResolver.loadThumbnail(
                        uri,
                        Size(targetSize, targetSize),
                        null
                    )
                } catch (_: Exception) {
                    // Fall back to stream decode when thumbnail provider rejects a format
                }
            }

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }

            val width = options.outWidth
            val height = options.outHeight
            var inSampleSize = 1
            if (height > targetSize || width > targetSize) {
                val halfHeight = height / 2
                val halfWidth = width / 2
                while ((halfHeight / inSampleSize) >= targetSize || (halfWidth / inSampleSize) >= targetSize) {
                    inSampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inJustDecodeBounds = false
            }
            val rawBitmap = applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val orientation = try {
                applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
                    androidx.exifinterface.media.ExifInterface(stream).getAttributeInt(
                        androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                        androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            }
            applyExifOrientation(rawBitmap, orientation)
        } catch (e: IOException) {
            Log.e(TAG, "Error loading bitmap", e)
            null
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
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
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
