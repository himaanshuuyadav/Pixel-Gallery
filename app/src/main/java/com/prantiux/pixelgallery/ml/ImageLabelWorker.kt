package com.prantiux.pixelgallery.ml

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.prantiux.pixelgallery.BuildConfig
import com.prantiux.pixelgallery.data.AppDatabase
import com.prantiux.pixelgallery.data.MediaEntity
import com.prantiux.pixelgallery.data.MediaLabelEntity
import com.prantiux.pixelgallery.data.MediaRepository
import com.prantiux.pixelgallery.ui.utils.PermissionUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Optimized on-device ML Kit worker for image labeling and gated OCR text indexing.
 *
 * Key properties:
 * - Queries only unlabeled images via SQL LEFT JOIN ordered newest-first.
 * - Runs ImageLabeler at 256px across continuous session chunks with persistent ML Kit clients.
 * - Gates heavier 512px TextRecognizer (OCR) to screenshots, document paths, and text-like visual labels.
 * - Pipelines 1-frame-ahead I/O decoding using a bounded Channel(capacity = 2) on THREAD_PRIORITY_BACKGROUND.
 * - Respects thermal throttling and foreground UI load; syncs new MediaStore photos when running while closed.
 */
class ImageLabelWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private data class DecodedLabelFrame(
        val media: MediaEntity,
        val labelBitmap: Bitmap?
    )

    companion object {
        private const val TAG = "ImageLabelWorker"
        const val KEY_PROGRESS = "progress"
        const val KEY_TOTAL = "total"
        const val KEY_USER_INITIATED = "user_initiated"
    }

    override suspend fun doWork(): Result {
        val sessionStartMs = SystemClock.elapsedRealtime()
        val userInitiated = inputData.getBoolean(KEY_USER_INITIATED, false)

        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Starting ML indexing session (userInitiated=$userInitiated)")
        }

        return try {
            val database = AppDatabase.getDatabase(applicationContext)
            val mediaDao = database.mediaDao()
            val labelDao = database.mediaLabelDao()

            // If woken up in background while app was closed, discover brand-new MediaStore photos first.
            if (!userInitiated && !isStopped && !isAppInForeground() &&
                PermissionUtils.hasMediaPermission(applicationContext)
            ) {
                try {
                    withContext(Dispatchers.IO) {
                        MediaRepository(applicationContext).syncMediaStoreDeltaToRoom(database)
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Background MediaStore delta sync skipped: ${e.message}")
                }
            }

            val totalImages = mediaDao.getImageCount()
            val initialRemaining = mediaDao.getUnlabeledImageCount()
            val initialLabeled = (totalImages - initialRemaining).coerceIn(0, totalImages)

            if (initialRemaining == 0) {
                if (BuildConfig.DEBUG) Log.d(TAG, "All $totalImages images already labeled")
                return Result.success(
                    workDataOf(
                        KEY_PROGRESS to totalImages,
                        KEY_TOTAL to totalImages
                    )
                )
            }

            val maxSessionItems = if (userInitiated) {
                MlIndexingPolicy.MAX_MANUAL_SESSION_ITEMS
            } else {
                MlIndexingPolicy.MAX_CHARGING_SESSION_ITEMS
            }

            val labelerOptions = ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.6f)
                .build()
            val labeler = ImageLabeling.getClient(labelerOptions)
            var textRecognizer: TextRecognizer? = null

            var processedThisSession = 0
            val pendingInserts = ArrayList<MediaLabelEntity>(MlIndexingPolicy.DB_FLUSH_INTERVAL)

            suspend fun flushPending(force: Boolean) {
                if (pendingInserts.isEmpty()) return
                if (!force && pendingInserts.size < MlIndexingPolicy.DB_FLUSH_INTERVAL) return
                labelDao.insertAll(pendingInserts.toList())
                pendingInserts.clear()
                val currentProcessed = (initialLabeled + processedThisSession).coerceAtMost(totalImages)
                setProgress(
                    workDataOf(
                        KEY_PROGRESS to currentProcessed,
                        KEY_TOTAL to totalImages
                    )
                )
            }

            try {
                while (!isStopped && processedThisSession < maxSessionItems) {
                    if (!userInitiated && !ImageLabelScheduler.isCharging(applicationContext)) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Device unplugged during background session; stopping cleanly")
                        break
                    }
                    if ((SystemClock.elapsedRealtime() - sessionStartMs) >= MlIndexingPolicy.MAX_SESSION_DURATION_MS) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Approaching WorkManager execution window; handing off")
                        break
                    }

                    val chunkLimit = minOf(
                        MlIndexingPolicy.SESSION_CHUNK_LIMIT,
                        maxSessionItems - processedThisSession
                    )
                    val chunk = mediaDao.getUnlabeledImagesBatch(chunkLimit)
                    if (chunk.isEmpty()) break

                    val chunkCharging = if (userInitiated) false else ImageLabelScheduler.isCharging(applicationContext)
                    val chunkForeground = isAppInForeground()
                    val chunkThrottled = isThermalThrottled()
                    val chunkAdaptiveDelayMs = MlIndexingPolicy.computeAdaptiveDelayMs(
                        isCharging = chunkCharging || userInitiated,
                        isAppInForeground = chunkForeground,
                        isThermalThrottled = chunkThrottled
                    )

                    coroutineScope {
                        val frameChannel = Channel<DecodedLabelFrame>(capacity = 2)

                        val producerJob = launch(Dispatchers.IO) {
                            val previousPriority = Process.getThreadPriority(Process.myTid())
                            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                            try {
                                for (media in chunk) {
                                    if (isStopped) break
                                    val bitmap = loadDownscaledBitmap(media.uri, MlIndexingPolicy.LABEL_IMAGE_SIZE)
                                    frameChannel.send(DecodedLabelFrame(media, bitmap))
                                }
                            } finally {
                                Process.setThreadPriority(previousPriority)
                                frameChannel.close()
                            }
                        }

                        try {
                            withContext(Dispatchers.Default) {
                                val previousPriority = Process.getThreadPriority(Process.myTid())
                                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                                try {
                                    for (frame in frameChannel) {
                                        var labelBitmap = frame.labelBitmap
                                        var ocrBitmap: Bitmap? = null
                                        try {
                                            if (labelBitmap != null) {
                                                val visualImage = InputImage.fromBitmap(labelBitmap, 0)
                                                val visualResults = labeler.process(visualImage).await()
                                                val visualPairs = visualResults.map { it.text to it.confidence }

                                                val needsOcr = MlIndexingPolicy.shouldRunOcrForImage(
                                                    bucketName = frame.media.bucketName,
                                                    displayName = frame.media.displayName,
                                                    path = frame.media.path,
                                                    width = frame.media.width,
                                                    height = frame.media.height,
                                                    detectedLabels = visualPairs.map { it.first }
                                                )

                                                val ocrTokens = if (needsOcr && !isStopped) {
                                                    val recognizer = textRecognizer ?: TextRecognition
                                                        .getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                                                        .also { textRecognizer = it }

                                                    ocrBitmap = withContext(Dispatchers.IO) {
                                                        loadDownscaledBitmap(
                                                            frame.media.uri,
                                                            MlIndexingPolicy.OCR_IMAGE_SIZE
                                                        )
                                                    }
                                                    val inputBitmapForOcr = ocrBitmap ?: labelBitmap
                                                    if (ocrBitmap != null && !labelBitmap.isRecycled) {
                                                        labelBitmap.recycle()
                                                        labelBitmap = null
                                                    }
                                                    try {
                                                        val ocrResult = recognizer
                                                            .process(InputImage.fromBitmap(inputBitmapForOcr, 0))
                                                            .await()
                                                        MlIndexingPolicy.extractOcrTokens(ocrResult.text)
                                                    } catch (e: Exception) {
                                                        if (e is CancellationException) throw e
                                                        emptyList()
                                                    }
                                                } else {
                                                    emptyList()
                                                }

                                                val (labelsCsv, labelsWithConfidenceCsv) =
                                                    MlIndexingPolicy.mergeLabelsAndOcr(visualPairs, ocrTokens)

                                                pendingInserts.add(
                                                    MediaLabelEntity(
                                                        mediaId = frame.media.id,
                                                        labels = labelsCsv,
                                                        labelsWithConfidence = labelsWithConfidenceCsv
                                                    )
                                                )
                                            } else {
                                                Log.w(TAG, "Failed to decode bitmap for ${frame.media.id}; marking processed")
                                                pendingInserts.add(
                                                    MediaLabelEntity(
                                                        mediaId = frame.media.id,
                                                        labels = "",
                                                        labelsWithConfidence = ""
                                                    )
                                                )
                                            }
                                            processedThisSession++
                                        } catch (e: Exception) {
                                            if (e is CancellationException) throw e
                                            Log.e(TAG, "Error labeling ${frame.media.id}: ${e.message}")
                                            pendingInserts.add(
                                                MediaLabelEntity(
                                                    mediaId = frame.media.id,
                                                    labels = "",
                                                    labelsWithConfidence = ""
                                                )
                                            )
                                            processedThisSession++
                                        } finally {
                                            labelBitmap?.let { if (!it.isRecycled) it.recycle() }
                                            ocrBitmap?.let { if (!it.isRecycled) it.recycle() }
                                        }

                                        flushPending(force = false)

                                        if (isStopped) break
                                        // Sample power/foreground state every 16 frames instead of per image
                                        val shouldRecheckEnv = processedThisSession % 16 == 0
                                        val currentCharging = if (shouldRecheckEnv && !userInitiated) {
                                            ImageLabelScheduler.isCharging(applicationContext)
                                        } else true
                                        if (!userInitiated && !currentCharging) break

                                        val delayMs = if (shouldRecheckEnv) {
                                            MlIndexingPolicy.computeAdaptiveDelayMs(
                                                isCharging = currentCharging || userInitiated,
                                                isAppInForeground = isAppInForeground(),
                                                isThermalThrottled = isThermalThrottled()
                                            )
                                        } else chunkAdaptiveDelayMs
                                        if (delayMs > 0L) {
                                            delay(delayMs)
                                        }
                                    }
                                } finally {
                                    Process.setThreadPriority(previousPriority)
                                }
                            }
                        } finally {
                            producerJob.cancel()
                            while (true) {
                                val leftover = frameChannel.tryReceive().getOrNull() ?: break
                                leftover.labelBitmap?.let { if (!it.isRecycled) it.recycle() }
                            }
                        }
                    }

                    // Ensure chunk rows are committed before fetching the next unlabeled LEFT JOIN batch
                    flushPending(force = true)
                }

                flushPending(force = true)
            } finally {
                try { labeler.close() } catch (_: Exception) {}
                try { textRecognizer?.close() } catch (_: Exception) {}
            }

            val remainingAfterSession = mediaDao.getUnlabeledImageCount()
            val finalProcessed = (totalImages - remainingAfterSession).coerceIn(0, totalImages)

            if (!isStopped && remainingAfterSession > 0) {
                if (userInitiated) {
                    ImageLabelScheduler.enqueueManualLabeling(
                        applicationContext,
                        delaySeconds = 1L,
                        appendChain = true
                    )
                } else if (ImageLabelScheduler.isCharging(applicationContext)) {
                    ImageLabelScheduler.scheduleDeferredLabeling(
                        applicationContext,
                        delaySeconds = 5L,
                        appendChain = true
                    )
                }
            }

            if (BuildConfig.DEBUG) {
                val elapsed = SystemClock.elapsedRealtime() - sessionStartMs
                Log.d(
                    TAG,
                    "Session finished in ${elapsed}ms: processedThisSession=$processedThisSession, total=$finalProcessed/$totalImages"
                )
            }

            Result.success(
                workDataOf(
                    KEY_PROGRESS to finalProcessed,
                    KEY_TOTAL to totalImages
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Worker failed", e)
            Result.failure()
        }
    }

    private fun isAppInForeground(): Boolean {
        return try {
            val info = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(info)
            val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val screenOn = powerManager?.isInteractive != false
            screenOn && info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        } catch (_: Exception) {
            false
        }
    }

    private fun isThermalThrottled(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val status = powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
            status >= PowerManager.THERMAL_STATUS_MODERATE
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Load bitmap downscaled to [targetSize] for ML processing.
     * Uses ContentResolver.loadThumbnail on API 29+, ImageDecoder single-pass on API 28+,
     * and RGB_565 BitmapFactory + EXIF fallback on older or unsupported sources.
     */
    private fun loadDownscaledBitmap(uriString: String, targetSize: Int): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    return applicationContext.contentResolver.loadThumbnail(
                        uri,
                        Size(targetSize, targetSize),
                        null
                    )
                } catch (_: Exception) {
                    // Fall back when thumbnail provider declines a format
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val source = ImageDecoder.createSource(applicationContext.contentResolver, uri)
                    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = false
                        val srcW = info.size.width
                        val srcH = info.size.height
                        if (srcW > targetSize || srcH > targetSize) {
                            val scale = targetSize.toFloat() / maxOf(srcW, srcH).toFloat()
                            val dstW = (srcW * scale).toInt().coerceAtLeast(1)
                            val dstH = (srcH * scale).toInt().coerceAtLeast(1)
                            decoder.setTargetSize(dstW, dstH)
                        }
                    }
                } catch (_: Exception) {
                    // Fall back to BitmapFactory on formats rejected by ImageDecoder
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
                this.inPreferredConfig = Bitmap.Config.RGB_565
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
