package com.prantiux.pixelgallery.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.prantiux.pixelgallery.model.Album
import com.prantiux.pixelgallery.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import java.io.IOException

private const val GALLERY_PERF_TAG = "GalleryPerf"
private const val MEDIASTORE_INITIAL_BATCH_SIZE = 100
private const val MEDIASTORE_STREAM_BATCH_SIZE = 500

data class MovedMediaUpdate(
    val id: Long,
    val bucketId: String,
    val bucketName: String,
    val path: String
)

data class CopyResult(
    val success: Boolean,
    val copiedUris: List<Uri> = emptyList()
)

// Result class for move operations
data class MoveResult(
    val success: Boolean,
    val message: String = "",
    val updatedInPlace: List<MovedMediaUpdate> = emptyList(),
    val copiedAndDeletedIds: List<Long> = emptyList(),
    val pendingDeletionPairs: List<Pair<MediaItem, Uri>> = emptyList(),
    val rollbackEntries: List<com.prantiux.pixelgallery.ui.components.MovedRollbackEntry> = emptyList(),
    val failedItems: List<String> = emptyList()
)

data class DeleteAttemptResult(
    val deletedUris: List<Uri>,
    val allDeleted: Boolean,
    val recoverableIntent: android.app.PendingIntent?
)

data class MediaDeltaSyncResult(
    val streamedCount: Int,
    val changedOrAddedCount: Int,
    val removedCount: Int
)

class MediaRepository(private val context: Context) {

    companion object {
        private val roomSyncMutex = Mutex()
    }

    /**
     * Synchronizes MediaStore contents into Room using a lightweight signature diff.
     * Shared by both foreground ViewModel refresh and background ImageLabelWorker runs.
     */
    suspend fun syncMediaStoreDeltaToRoom(
        database: AppDatabase,
        onEmptyCacheFastPath: (suspend () -> Unit)? = null
    ): MediaDeltaSyncResult = roomSyncMutex.withLock {
        val streamedIds = LinkedHashSet<Long>()
        var streamedItemCount = 0

        val existingSignatures = database.mediaDao()
            .getAllSyncSignatures()
            .associateBy { it.id }

        val isInitialPopulate = existingSignatures.isEmpty()
        if (isInitialPopulate && onEmptyCacheFastPath != null) {
            onEmptyCacheFastPath()
        }

        val zoneId = java.time.ZoneId.systemDefault()
        val dayFormatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd", java.util.Locale.getDefault())
        val monthFormatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM", java.util.Locale.getDefault())
        val changedOrNewEntities = ArrayList<MediaEntity>()
        var totalChangedOrAdded = 0

        streamAllMediaBatches().collect { mediaBatch ->
            streamedItemCount += mediaBatch.size
            for (item in mediaBatch) {
                streamedIds.add(item.id)
                val existing = existingSignatures[item.id]
                val changed = existing == null ||
                    existing.dateAdded != item.dateAdded ||
                    existing.size != item.size ||
                    existing.bucketId != item.bucketId ||
                    existing.displayName != item.displayName ||
                    existing.dateGroupDay.isEmpty()

                if (changed) {
                    val instant = java.time.Instant.ofEpochSecond(item.dateAdded)
                    val zonedDateTime = instant.atZone(zoneId)
                    changedOrNewEntities.add(
                        MediaEntity(
                            id = item.id,
                            uri = item.uri.toString(),
                            displayName = item.displayName,
                            dateAdded = item.dateAdded,
                            bucketId = item.bucketId,
                            bucketName = item.bucketName,
                            mimeType = item.mimeType,
                            width = item.width,
                            height = item.height,
                            size = item.size,
                            duration = if (item.isVideo) item.duration else null,
                            isVideo = item.isVideo,
                            path = item.path,
                            dateGroupDay = dayFormatter.format(zonedDateTime),
                            dateGroupMonth = monthFormatter.format(zonedDateTime)
                        )
                    )
                    totalChangedOrAdded++
                }
            }

            // Stream initial DB population in 400-row transactions so the Room Paging UI renders progressively
            if (isInitialPopulate && changedOrNewEntities.size >= 400) {
                val batchSnapshot = changedOrNewEntities.toList()
                changedOrNewEntities.clear()
                database.withTransaction {
                    database.mediaDao().upsertAll(batchSnapshot)
                }
            }
        }

        val missingIds = existingSignatures.keys.filterNot { it in streamedIds }

        if (changedOrNewEntities.isNotEmpty() || missingIds.isNotEmpty()) {
            database.withTransaction {
                if (changedOrNewEntities.isNotEmpty()) {
                    changedOrNewEntities.chunked(900).forEach { chunk ->
                        database.mediaDao().upsertAll(chunk)
                    }
                }
                if (missingIds.isNotEmpty()) {
                    database.mediaDao().deleteByIdsChunked(missingIds)
                    database.favoriteDao().removeFavoritesChunked(missingIds)
                    database.mediaLabelDao().deleteLabelsForMediaIdsChunked(missingIds)
                }
            }
        }

        MediaDeltaSyncResult(
            streamedCount = streamedItemCount,
            changedOrAddedCount = totalChangedOrAdded,
            removedCount = missingIds.size
        )
    }

    fun streamAllMediaBatches(batchSize: Int = MEDIASTORE_STREAM_BATCH_SIZE): Flow<List<MediaItem>> = flow {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.BUCKET_ID,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.WIDTH,
            MediaStore.Files.FileColumns.HEIGHT,
            MediaStore.Video.Media.DURATION,
            "datetaken"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.MediaColumns.DATA)
        }

        val mediaTypeSelection = "(${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?)"
        val visibilitySelection = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                "${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            else -> null
        }

        val selection = if (visibilitySelection != null) {
            "$mediaTypeSelection AND $visibilitySelection"
        } else {
            mediaTypeSelection
        }

        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )

        val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"

        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_ID)
            val bucketNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
            val mediaTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.HEIGHT)
            val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            val dateTakenColumn = cursor.getColumnIndex("datetaken")
            val relativePathColumn = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val dataColumn = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
            } else {
                -1
            }

            val batch = ArrayList<MediaItem>(batchSize)
            var currentBatchTarget = MEDIASTORE_INITIAL_BATCH_SIZE
            var processedCount = 0

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val rawDateAdded = cursor.getLong(dateColumn)
                val dateTaken = if (dateTakenColumn >= 0) cursor.getLong(dateTakenColumn) else 0L
                val dateAdded = if (dateTaken > 0) dateTaken / 1000 else rawDateAdded
                val size = cursor.getLong(sizeColumn)
                val mimeType = cursor.getString(mimeColumn)
                val bucketId = cursor.getString(bucketIdColumn) ?: "unknown"
                val bucketName = cursor.getString(bucketNameColumn) ?: "Unknown"
                val mediaType = cursor.getInt(mediaTypeColumn)
                val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val width = cursor.getInt(widthColumn)
                val height = cursor.getInt(heightColumn)
                val duration = if (durationColumn >= 0 && isVideo) cursor.getLong(durationColumn) else 0L
                val relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) else null
                val legacyPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val path = buildMediaPath(relativePath, legacyPath, name)

                val contentUri = if (isVideo) {
                    val videoCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                    } else {
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    }
                    ContentUris.withAppendedId(videoCollection, id)
                } else {
                    val imageCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                    } else {
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    }
                    ContentUris.withAppendedId(imageCollection, id)
                }

                batch.add(
                    MediaItem(
                        id = id,
                        uri = contentUri,
                        displayName = name,
                        dateAdded = dateAdded,
                        size = size,
                        mimeType = mimeType,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        isVideo = isVideo,
                        duration = duration,
                        width = width,
                        height = height,
                        path = path,
                        latitude = null,
                        longitude = null
                    )
                )

                processedCount++

                if (batch.size >= currentBatchTarget) {
                    emit(batch.toList())
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(GALLERY_PERF_TAG, "MediaStore streaming batch emitted size=$processedCount")
                    batch.clear()
                    currentBatchTarget = batchSize
                }
            }

            if (batch.isNotEmpty()) {
                emit(batch.toList())
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(GALLERY_PERF_TAG, "MediaStore streaming batch emitted size=$processedCount")
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun fetchInitialFastBatch(limit: Int = 250): List<MediaItem> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.BUCKET_ID,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.WIDTH,
            MediaStore.Files.FileColumns.HEIGHT,
            MediaStore.Video.Media.DURATION,
            "datetaken"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.MediaColumns.DATA)
        }

        val mediaTypeSelection = "(${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?)"
        val visibilitySelection = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                "${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            else -> null
        }

        val selection = if (visibilitySelection != null) {
            "$mediaTypeSelection AND $visibilitySelection"
        } else {
            mediaTypeSelection
        }

        val selectionArgs = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )

        val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
        val batch = ArrayList<MediaItem>(limit)

        try {
            val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val queryArgs = android.os.Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                    putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sortOrder)
                    // Use limit to heavily optimize the initial query
                    putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
                }
                context.contentResolver.query(collection, projection.toTypedArray(), queryArgs, null)
            } else {
                context.contentResolver.query(
                    collection,
                    projection.toTypedArray(),
                    selection,
                    selectionArgs,
                    "$sortOrder LIMIT $limit"
                )
            }

            cursor?.use { c ->
                val idColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dateColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
                val sizeColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val mimeColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val bucketIdColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_ID)
                val bucketNameColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                val mediaTypeColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val widthColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.WIDTH)
                val heightColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.HEIGHT)
                val durationColumn = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                val dateTakenColumn = c.getColumnIndex("datetaken")
                val relativePathColumn = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                val dataColumn = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                } else {
                    -1
                }

                while (c.moveToNext() && batch.size < limit) {
                    val id = c.getLong(idColumn)
                    val name = c.getString(nameColumn) ?: ""
                    val rawDateAdded = c.getLong(dateColumn)
                    val dateTaken = if (dateTakenColumn >= 0) c.getLong(dateTakenColumn) else 0L
                    val dateAdded = if (dateTaken > 0) dateTaken / 1000 else rawDateAdded
                    val size = c.getLong(sizeColumn)
                    val mimeType = c.getString(mimeColumn) ?: ""
                    val bucketId = c.getString(bucketIdColumn) ?: "unknown"
                    val bucketName = c.getString(bucketNameColumn) ?: "Unknown"
                    val mediaType = c.getInt(mediaTypeColumn)
                    val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val width = c.getInt(widthColumn)
                    val height = c.getInt(heightColumn)
                    val duration = if (durationColumn >= 0 && isVideo) c.getLong(durationColumn) else 0L
                    val relativePath = if (relativePathColumn >= 0) c.getString(relativePathColumn) else null
                    val legacyPath = if (dataColumn >= 0) c.getString(dataColumn) else null
                    val path = buildMediaPath(relativePath, legacyPath, name)

                    val contentUri = if (isVideo) {
                        val videoCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                        } else {
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        }
                        ContentUris.withAppendedId(videoCollection, id)
                    } else {
                        val imageCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                        } else {
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        }
                        ContentUris.withAppendedId(imageCollection, id)
                    }

                    batch.add(
                        MediaItem(
                            id = id,
                            uri = contentUri,
                            displayName = name,
                            dateAdded = dateAdded,
                            size = size,
                            mimeType = mimeType,
                            bucketId = bucketId,
                            bucketName = bucketName,
                            isVideo = isVideo,
                            duration = duration,
                            width = width,
                            height = height,
                            path = path,
                            latitude = null,
                            longitude = null
                        )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(GALLERY_PERF_TAG, "Error fetching fast batch", e)
        }
        return@withContext batch
    }

    suspend fun getMediaItemByUri(uri: Uri): MediaItem? = withContext(Dispatchers.IO) {
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.BUCKET_ID,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.WIDTH,
            MediaStore.Files.FileColumns.HEIGHT,
            MediaStore.Video.Media.DURATION,
            "datetaken"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.MediaColumns.DATA)
        }

        try {
            context.contentResolver.query(
                uri,
                projection.toTypedArray(),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
                    val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                    val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_ID)
                    val bucketNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                    val mediaTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.WIDTH)
                    val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.HEIGHT)
                    val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                    val dateTakenColumn = cursor.getColumnIndex("datetaken")
                    val relativePathColumn = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    val dataColumn = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    } else {
                        -1
                    }

                    val id = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn) ?: ""
                    val rawDateAdded = cursor.getLong(dateColumn)
                    val dateTaken = if (dateTakenColumn >= 0) cursor.getLong(dateTakenColumn) else 0L
                    val dateAdded = if (dateTaken > 0) dateTaken / 1000 else rawDateAdded
                    val size = cursor.getLong(sizeColumn)
                    val mimeType = cursor.getString(mimeColumn) ?: ""
                    val bucketId = cursor.getString(bucketIdColumn) ?: "unknown"
                    val bucketName = cursor.getString(bucketNameColumn) ?: "Unknown"
                    val mediaType = cursor.getInt(mediaTypeColumn)
                    val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val width = cursor.getInt(widthColumn)
                    val height = cursor.getInt(heightColumn)
                    val duration = if (durationColumn >= 0 && isVideo) cursor.getLong(durationColumn) else 0L
                    val relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) else null
                    val legacyPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                    val path = buildMediaPath(relativePath, legacyPath, name)

                    return@use MediaItem(
                        id = id,
                        uri = uri,
                        displayName = name,
                        dateAdded = dateAdded,
                        size = size,
                        mimeType = mimeType,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        isVideo = isVideo,
                        duration = duration,
                        width = width,
                        height = height,
                        path = path,
                        latitude = null,
                        longitude = null
                    )
                }
            }
        } catch (e: Exception) {
            // Ignore errors for invalid URIs
        }
        return@withContext null
    }

    suspend fun fetchMediaByIds(ids: Set<Long>): List<MediaItem> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val collection = MediaStore.Files.getContentUri("external")
        val projection = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.BUCKET_ID,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.WIDTH,
            MediaStore.Files.FileColumns.HEIGHT,
            MediaStore.Video.Media.DURATION,
            "datetaken"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.MediaColumns.DATA)
        }

        val results = ArrayList<MediaItem>(ids.size)
        try {
            ids.toList().chunked(900).forEach { idChunk ->
                val inClause = idChunk.joinToString(",") { "?" }
                val idSelection = "${MediaStore.Files.FileColumns._ID} IN ($inClause)"
                val mediaTypeSelection = "(${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?)"
                val visibilitySelection = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                        "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
                    }
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                        "${MediaStore.MediaColumns.IS_PENDING} = 0"
                    }
                    else -> null
                }

                val selection = if (visibilitySelection != null) {
                    "$idSelection AND $mediaTypeSelection AND $visibilitySelection"
                } else {
                    "$idSelection AND $mediaTypeSelection"
                }

                val selectionArgs = (idChunk.map { it.toString() } + listOf(
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
                )).toTypedArray()

                context.contentResolver.query(
                    collection,
                    projection.toTypedArray(),
                    selection,
                    selectionArgs,
                    null
                )?.use { c ->
                    val idColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val dateColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
                    val sizeColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val mimeColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                    val bucketIdColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_ID)
                    val bucketNameColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                    val mediaTypeColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val widthColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.WIDTH)
                    val heightColumn = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.HEIGHT)
                    val durationColumn = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                    val dateTakenColumn = c.getColumnIndex("datetaken")
                    val relativePathColumn = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    val dataColumn = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    } else {
                        -1
                    }

                    while (c.moveToNext()) {
                        val id = c.getLong(idColumn)
                        val name = c.getString(nameColumn) ?: ""
                        val rawDateAdded = c.getLong(dateColumn)
                        val dateTaken = if (dateTakenColumn >= 0) c.getLong(dateTakenColumn) else 0L
                        val dateAdded = if (dateTaken > 0) dateTaken / 1000 else rawDateAdded
                        val size = c.getLong(sizeColumn)
                        val mimeType = c.getString(mimeColumn) ?: ""
                        val bucketId = c.getString(bucketIdColumn) ?: "unknown"
                        val bucketName = c.getString(bucketNameColumn) ?: "Unknown"
                        val mediaType = c.getInt(mediaTypeColumn)
                        val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                        val width = c.getInt(widthColumn)
                        val height = c.getInt(heightColumn)
                        val duration = if (durationColumn >= 0 && isVideo) c.getLong(durationColumn) else 0L
                        val relativePath = if (relativePathColumn >= 0) c.getString(relativePathColumn) else null
                        val legacyPath = if (dataColumn >= 0) c.getString(dataColumn) else null
                        val path = buildMediaPath(relativePath, legacyPath, name)

                        val contentUri = if (isVideo) {
                            val videoCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                            } else {
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            }
                            ContentUris.withAppendedId(videoCollection, id)
                        } else {
                            val imageCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                            } else {
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            }
                            ContentUris.withAppendedId(imageCollection, id)
                        }

                        results.add(
                            MediaItem(
                                id = id,
                                uri = contentUri,
                                displayName = name,
                                dateAdded = dateAdded,
                                size = size,
                                mimeType = mimeType,
                                bucketId = bucketId,
                                bucketName = bucketName,
                                isVideo = isVideo,
                                duration = duration,
                                width = width,
                                height = height,
                                path = path,
                                latitude = null,
                                longitude = null
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error fetching media by IDs", e)
        }
        results
    }


    /**
     * Extract GPS coordinates from image EXIF data
     * MediaStore GPS columns are deprecated and return null on Android 10+
     */
    private fun getGpsCoordinates(uri: Uri): Pair<Double?, Double?> {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                val latLong = exif.latLong
                
                if (latLong != null) {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "✓✓ EXIF GPS found: (${latLong[0]}, ${latLong[1]})")
                    Pair(latLong[0], latLong[1])
                } else {
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "✗ No EXIF GPS data")
                    Pair(null, null)
                }
            } ?: Pair(null, null)
        } catch (e: IOException) {
            android.util.Log.e("MediaRepository", "Error reading EXIF: ${e.message}")
            Pair(null, null)
        }
    }

    private fun buildMediaPath(relativePath: String?, legacyPath: String?, displayName: String): String {
        if (!legacyPath.isNullOrBlank()) {
            return legacyPath
        }
        if (relativePath.isNullOrBlank()) {
            return ""
        }
        val basePath = Environment.getExternalStorageDirectory().path.trimEnd('/')
        val normalizedRelative = if (relativePath.endsWith("/")) relativePath else "$relativePath/"
        return "$basePath/$normalizedRelative$displayName"
    }

    suspend fun loadImages(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.Images.Media.DATA)
        }

        val selection = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                "${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            else -> null
        }

        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val dataColumn = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Images.Media.DATA)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val dateAdded = cursor.getLong(dateColumn)
                val size = cursor.getLong(sizeColumn)
                val mimeType = cursor.getString(mimeColumn)
                val bucketId = cursor.getString(bucketIdColumn) ?: "unknown"
                val bucketName = cursor.getString(bucketNameColumn) ?: "Unknown"
                val width = cursor.getInt(widthColumn)
                val height = cursor.getInt(heightColumn)
                val relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) else null
                val legacyPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val path = buildMediaPath(relativePath, legacyPath, name)
                
                val contentUri = ContentUris.withAppendedId(collection, id)
                
                // GPS reading removed to improve gallery load performance
                // GPS data can be read on-demand when viewing individual images

                items.add(
                    MediaItem(
                        id = id,
                        uri = contentUri,
                        latitude = null,
                        longitude = null,
                        displayName = name,
                        dateAdded = dateAdded,
                        size = size,
                        mimeType = mimeType,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        isVideo = false,
                        width = width,
                        height = height,
                        path = path
                    )
                )
            }
        }
        items
    }

    suspend fun loadVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            projection.add(MediaStore.Video.Media.DATA)
        }

        val selection = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                "${MediaStore.MediaColumns.IS_PENDING} = 0"
            }
            else -> null
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val bucketIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val relativePathColumn = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val dataColumn = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.DATA)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn)
                val dateAdded = cursor.getLong(dateColumn)
                val size = cursor.getLong(sizeColumn)
                val mimeType = cursor.getString(mimeColumn)
                val bucketId = cursor.getString(bucketIdColumn) ?: "unknown"
                val bucketName = cursor.getString(bucketNameColumn) ?: "Unknown"
                val duration = cursor.getLong(durationColumn)
                val width = cursor.getInt(widthColumn)
                val height = cursor.getInt(heightColumn)
                val relativePath = if (relativePathColumn >= 0) cursor.getString(relativePathColumn) else null
                val legacyPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                val path = buildMediaPath(relativePath, legacyPath, name)
                
                val contentUri = ContentUris.withAppendedId(collection, id)
                
                // GPS reading removed to improve gallery load performance
                // GPS data can be read on-demand when viewing individual videos

                items.add(
                    MediaItem(
                        id = id,
                        uri = contentUri,
                        displayName = name,
                        dateAdded = dateAdded,
                        size = size,
                        mimeType = mimeType,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        isVideo = true,
                        duration = duration,
                        width = width,
                        height = height,
                        path = path,
                        latitude = null,
                        longitude = null
                    )
                )
            }
        }
        items
    }

    suspend fun loadAlbums(): List<Album> = withContext(Dispatchers.IO) {
        val images = loadImages()
        val videos = loadVideos()
        val allMedia = images + videos
        val bucketMap = allMedia.groupBy { it.bucketId }
        
        bucketMap.map { (bucketId, items) ->
            Album(
                id = bucketId,
                name = items.first().bucketName,
                coverUri = items.firstOrNull()?.uri,
                itemCount = items.size
            )
        }.sortedByDescending { it.itemCount }
    }

    suspend fun delete(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // On Android R+, use createDeleteRequest for scoped storage
                val uris = listOf(item.uri)
                val pendingIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    uris
                )
                // The pending intent needs to be launched by the activity
                // Return false here to indicate that UI needs to handle the intent
                false
            } else {
                // On older versions, directly delete
                val deleted = context.contentResolver.delete(item.uri, null, null)
                deleted > 0
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun createDeleteRequest(items: List<MediaItem>): android.app.PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(
                context.contentResolver,
                items.map { it.uri }
            )
        } else {
            null
        }
    }
    
    // Create delete request from URIs
    fun createDeleteRequestFromUris(uris: List<Uri>): android.app.PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Creating delete request for ${uris.size} items")
                MediaStore.createDeleteRequest(context.contentResolver, uris)
            } catch (e: Exception) {
                android.util.Log.e("MediaRepository", "Failed to create delete request", e)
                null
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // For Android 10, try to get RecoverableSecurityException
            try {
                uris.forEach { uri ->
                    context.contentResolver.delete(uri, null, null)
                }
                null // Successfully deleted
            } catch (e: android.app.RecoverableSecurityException) {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "RecoverableSecurityException caught, returning action intent")
                e.userAction.actionIntent
            } catch (e: Exception) {
                android.util.Log.e("MediaRepository", "Failed to delete on Android 10", e)
                null
            }
        } else {
            null
        }
    }
    
    // Create trash request for Android 11+ (shows system dialog)
    fun createTrashRequest(uris: List<Uri>): android.app.PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Creating trash request for ${uris.size} items: $uris")
                val pendingIntent = MediaStore.createTrashRequest(
                    context.contentResolver,
                    uris,
                    true  // true = move to trash, false = restore from trash
                )
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Trash request created successfully")
                pendingIntent
            } catch (e: Exception) {
                android.util.Log.e("MediaRepository", "Error creating trash request", e)
                null
            }
        } else {
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Trash request not supported on Android < 11")
            null
        }
    }
    
    // Trash items silently without system dialog (Requires MANAGE_MEDIA)
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    suspend fun trashMediaItemsDirectly(context: Context, uris: List<Uri>): Boolean = withContext(Dispatchers.IO) {
        try {
            var allTrashed = true
            val values = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.IS_TRASHED, 1)
            }
            uris.forEach { uri ->
                val updated = context.contentResolver.update(uri, values, null, null)
                if (updated == 0) allTrashed = false
            }
            allTrashed
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error trashing items directly", e)
            false
        }
    }

    // Restore trashed items silently without system dialog (Requires MANAGE_MEDIA on API 31+)
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    suspend fun untrashMediaItemsDirectly(context: Context, uris: List<Uri>): Boolean = withContext(Dispatchers.IO) {
        try {
            var allRestored = true
            val values = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.IS_TRASHED, 0)
            }
            val extras = android.os.Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            }
            uris.forEach { uri ->
                val updated = context.contentResolver.update(uri, values, extras)
                if (updated == 0) allRestored = false
            }
            allRestored
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error untrashing items directly", e)
            false
        }
    }

    // Delete items silently without system dialog (Requires MANAGE_EXTERNAL_STORAGE or MANAGE_MEDIA on API 30+)
    suspend fun deleteMediaItemsDirectly(context: Context, uris: List<Uri>): Boolean = withContext(Dispatchers.IO) {
        try {
            var allDeleted = true
            val extras = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.os.Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
                }
            } else {
                null
            }
            uris.forEach { uri ->
                val deleted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.contentResolver.delete(uri, extras)
                } else {
                    context.contentResolver.delete(uri, null, null)
                }
                if (deleted == 0) allDeleted = false
            }
            allDeleted
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error deleting items directly", e)
            false
        }
    }
    
    suspend fun tryDeleteOrGetRecoverablePendingIntent(
        context: Context,
        uris: List<Uri>
    ): DeleteAttemptResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val deleted = performPermanentDelete(context, uris)
            return@withContext DeleteAttemptResult(
                deletedUris = deleted,
                allDeleted = deleted.size == uris.size,
                recoverableIntent = null
            )
        }
        val deletedUris = mutableListOf<Uri>()
        var allDeleted = true
        try {
            for (uri in uris) {
                val deleted = context.contentResolver.delete(uri, null, null)
                if (deleted > 0) {
                    deletedUris.add(uri)
                } else {
                    allDeleted = false
                }
            }
            DeleteAttemptResult(deletedUris, allDeleted, null)
        } catch (e: android.app.RecoverableSecurityException) {
            DeleteAttemptResult(deletedUris, false, e.userAction.actionIntent)
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error deleting on Android 10", e)
            DeleteAttemptResult(deletedUris, false, null)
        }
    }

    suspend fun deleteMediaItems(context: Context, uris: List<Uri>): Boolean = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // For Android 11+, we need to use createTrashRequest which returns a PendingIntent
                // The caller needs to launch this intent for user confirmation
                // This method should not be called directly for Android 11+
                // Instead, use createTrashRequest() and handle the intent in the activity
                android.util.Log.w("MediaRepository", "deleteMediaItems should not be called directly on Android 11+. Use createTrashRequest() instead.")
                false
            } else {
                // For older versions, direct deletion
                var allDeleted = true
                uris.forEach { uri ->
                    val deleted = context.contentResolver.delete(uri, null, null)
                    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Delete (old) URI: $uri, Deleted: $deleted")
                    if (deleted == 0) allDeleted = false
                }
                allDeleted
            }
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Fatal error in deleteMediaItems", e)
            false
        }
    }
    
    fun shareMediaItems(
        context: Context,
        uris: List<Uri>
    ) {
        val entries = uris.map { uri ->
            com.prantiux.pixelgallery.ui.utils.ShareMediaEntry(
                uri = uri,
                mimeType = context.contentResolver.getType(uri).orEmpty()
            )
        }
        com.prantiux.pixelgallery.ui.utils.ShareUtils.shareMediaItems(
            context = context,
            selectedItems = entries
        )
    }
    
    // Recycle Bin functions
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    suspend fun loadTrashedItems(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Trash not supported on this Android version")
            return@withContext emptyList()
        }
        
        val items = mutableListOf<MediaItem>()
        val currentTime = System.currentTimeMillis() / 1000 // Current time in seconds
        
        // Use MediaStore.Files to query ALL trashed media (images + videos)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.DURATION,
            MediaStore.Files.FileColumns.IS_TRASHED,
            MediaStore.Files.FileColumns.IS_PENDING,
            MediaStore.Files.FileColumns.DATE_EXPIRES
        )
        
        val bundle = android.os.Bundle().apply {
            // Match ONLY trashed items
            putInt("android:query-arg-match-trashed", 1)
            
            // Filter: IS_PENDING = 0 AND DATE_EXPIRES > currentTime AND (MEDIA_TYPE = IMAGE OR VIDEO)
            val selection = "${MediaStore.Files.FileColumns.IS_PENDING} = ? AND " +
                    "${MediaStore.Files.FileColumns.DATE_EXPIRES} > ? AND " +
                    "(${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?)"
            
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(
                android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(
                    "0", // IS_PENDING = 0
                    currentTime.toString(), // DATE_EXPIRES > currentTime
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
                )
            )
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaStore.Files.FileColumns.DATE_EXPIRES} DESC")
        }
        
        try {
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                bundle,
                null
            )?.use { cursor ->
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "Trashed items query returned ${cursor.count} results")
                
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val mimeTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val mediaTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DURATION)
                val dateExpiresColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_EXPIRES)
                var trashedImageCount = 0
                var trashedVideoCount = 0
                
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val mediaType = cursor.getInt(mediaTypeColumn)
                    val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val dateExpires = cursor.getLong(dateExpiresColumn)
                    
                    // Build appropriate URI based on media type
                    val uri = if (isVideo) {
                        val vol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                        } else {
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        }
                        android.content.ContentUris.withAppendedId(vol, id)
                    } else {
                        val vol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                        } else {
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        }
                        android.content.ContentUris.withAppendedId(vol, id)
                    }
                    
                    val displayName = cursor.getString(nameColumn) ?: "Unknown"

                    if (isVideo) {
                        trashedVideoCount++
                    } else {
                        trashedImageCount++
                    }
                    
                    items.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            displayName = displayName,
                            dateAdded = cursor.getLong(dateColumn),
                            size = cursor.getLong(sizeColumn),
                            mimeType = cursor.getString(mimeTypeColumn) ?: "",
                            isVideo = isVideo,
                            duration = if (isVideo) cursor.getLong(durationColumn) else 0,
                            bucketId = "",
                            bucketName = "",
                            dateExpires = dateExpires
                        )
                    )
                }

                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d(
                    "MediaRepository",
                    "Trashed items summary: total=${items.size}, images=$trashedImageCount, videos=$trashedVideoCount"
                )
                
                if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("MediaRepository", "=== FINAL: ${items.size} valid trashed items (matching Google Files) ===")
            }
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error loading trashed items", e)
        }
        
        items.sortedByDescending { it.dateExpires }
    }
    
    // Create MediaStore write request for restoring items from trash
    fun createRestoreRequest(uris: List<android.net.Uri>): android.app.PendingIntent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }
        
        return try {
            // createTrashRequest with false = UNTRASH (restore)
            MediaStore.createTrashRequest(context.contentResolver, uris, false)
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error creating restore request", e)
            null
        }
    }
    
    // Create MediaStore delete request for permanent deletion from trash
    fun createPermanentDeleteRequest(uris: List<android.net.Uri>): android.app.PendingIntent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }
        
        return try {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "Error creating delete request", e)
            null
        }
    }
    
    // Actually restore items after user grants permission
    suspend fun performRestore(context: Context, uris: List<android.net.Uri>): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // The OS already performed the untrash operation when the user approved the createTrashRequest dialog
            return@withContext true
        }
        
        var allSuccess = true
        uris.forEach { uri ->
            try {
                val values = android.content.ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_TRASHED, 0)
                    putNull(MediaStore.MediaColumns.DATE_EXPIRES)
                }
                val updated = context.contentResolver.update(uri, values, null, null)
                if (updated <= 0) {
                    allSuccess = false
                    android.util.Log.e("MediaRepository", "Failed to restore: $uri")
                }
            } catch (e: Exception) {
                allSuccess = false
                android.util.Log.e("MediaRepository", "Error restoring: $uri", e)
            }
        }
        allSuccess
    }
    
    // Actually delete items after user grants permission; returns the list of URIs deleted cleanly.
    suspend fun performPermanentDelete(context: Context, uris: List<android.net.Uri>): List<android.net.Uri> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // The OS already deleted the items when the user approved the createDeleteRequest dialog
            return@withContext uris
        }

        val deletedUris = mutableListOf<android.net.Uri>()
        uris.forEach { uri ->
            try {
                val deleted = context.contentResolver.delete(uri, null, null)
                if (deleted > 0) {
                    deletedUris.add(uri)
                } else {
                    android.util.Log.e("MediaRepository", "Failed to delete: $uri")
                }
            } catch (e: Exception) {
                android.util.Log.e("MediaRepository", "Error deleting: $uri", e)
            }
        }
        deletedUris
    }
    
    private fun resolveTargetRelativePath(targetAlbum: Album): String {
        if (targetAlbum.topMediaItems.isNotEmpty()) {
            val samplePath = targetAlbum.topMediaItems.first().path
            val directory = java.io.File(samplePath).parent
            return when {
                directory == null -> "Pictures/${targetAlbum.name}"
                directory.contains("/storage/emulated/0/") -> directory.substringAfter("/storage/emulated/0/")
                directory.contains("/sdcard/") -> directory.substringAfter("/sdcard/")
                Regex("^/storage/[^/]+/(.+)$").containsMatchIn(directory) -> {
                    Regex("^/storage/[^/]+/(.+)$").find(directory)?.groupValues?.get(1) ?: "Pictures/${targetAlbum.name}"
                }
                else -> directory.substringAfterLast("/")
            }
        }
        return when {
            targetAlbum.name.contains("Camera", ignoreCase = true) -> "DCIM/Camera"
            targetAlbum.name.contains("Screenshots", ignoreCase = true) -> "Pictures/Screenshots"
            else -> "Pictures/${targetAlbum.name}"
        }
    }

    private fun copySingleMediaItemToAlbum(
        item: MediaItem,
        targetAlbum: Album,
        targetRelativePath: String?
    ): Uri? {
        var originalDateAdded = item.dateAdded
        var originalDateModified = item.dateAdded
        var originalDateTaken = item.dateAdded * 1000L

        try {
            val projection = arrayOf(
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.DATE_TAKEN
            )
            context.contentResolver.query(item.uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    originalDateAdded = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED))
                    originalDateModified = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED))
                    val dateTakenIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
                    if (dateTakenIndex >= 0) {
                        originalDateTaken = cursor.getLong(dateTakenIndex)
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("MediaRepository", "Failed to read original timestamps, using defaults", e)
        }

        val volumeHintPath = targetAlbum.topMediaItems.firstOrNull()?.path ?: item.path
        val volumeName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val seg = volumeHintPath.removePrefix("/storage/").substringBefore("/")
            if (seg.isNotBlank() && seg != "emulated" && volumeHintPath.startsWith("/storage/") && !volumeHintPath.startsWith("/storage/emulated/")) {
                seg.lowercase()
            } else {
                MediaStore.VOLUME_EXTERNAL_PRIMARY
            }
        } else {
            ""
        }

        val safeRelPathNormalized = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (targetRelativePath ?: "Pictures/${targetAlbum.name}").let {
                if (it.endsWith("/")) it else "$it/"
            }
        } else null

        val isDownloadsTarget = safeRelPathNormalized != null &&
            (safeRelPathNormalized.startsWith("Download/", ignoreCase = true) ||
             safeRelPathNormalized.equals("Download/", ignoreCase = true) ||
             safeRelPathNormalized.startsWith("Downloads/", ignoreCase = true))

        val contentUri = if (isDownloadsTarget && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.getContentUri(volumeName)
        } else if (item.isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(volumeName)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(volumeName)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }

        val legacyTargetDir = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            targetAlbum.topMediaItems.firstOrNull()?.path?.let { java.io.File(it).parent }
                ?: java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), targetAlbum.name).absolutePath
        } else {
            null
        }
        val legacyTargetFile = legacyTargetDir?.let { dir ->
            java.io.File(dir).apply { mkdirs() }
            java.io.File(dir, item.displayName)
        }

        val safeRelPathForInsert = if (isDownloadsTarget && safeRelPathNormalized!!.startsWith("Downloads/", ignoreCase = true)) {
            "Download/" + safeRelPathNormalized.substringAfter("/")
        } else {
            safeRelPathNormalized
        }

        val values = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.DATE_MODIFIED, originalDateModified)
            put(MediaStore.MediaColumns.DATE_TAKEN, originalDateTaken)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, safeRelPathForInsert ?: "Pictures/${targetAlbum.name}/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                put(MediaStore.MediaColumns.DATE_ADDED, originalDateAdded)
                if (legacyTargetFile != null) {
                    put(MediaStore.MediaColumns.DATA, legacyTargetFile.absolutePath)
                }
            }
        }

        val newUri = try {
            context.contentResolver.insert(contentUri, values)
        } catch (e: Exception) {
            // Retry with a unique display name if MediaStore rejected a duplicate or path quirk
            val stem = item.displayName.substringBeforeLast('.', item.displayName)
            val ext = item.displayName.substringAfterLast('.', "")
            val fallbackName = if (ext.isNotEmpty() && stem != item.displayName) {
                "${stem}_${System.currentTimeMillis() % 10000}.$ext"
            } else {
                "${item.displayName}_${System.currentTimeMillis() % 10000}"
            }
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fallbackName)
            try {
                context.contentResolver.insert(contentUri, values)
            } catch (_: Exception) {
                null
            }
        } ?: return null
        return try {
            var copied = false
            context.contentResolver.openInputStream(item.uri)?.use { inputStream ->
                context.contentResolver.openOutputStream(newUri)?.use { outputStream ->
                    inputStream.copyTo(outputStream)
                    copied = true
                }
            }
            if (!copied) {
                try { context.contentResolver.delete(newUri, null, null) } catch (_: Exception) {}
                return null
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                values.put(MediaStore.MediaColumns.DATE_MODIFIED, originalDateModified)
                context.contentResolver.update(newUri, values, null, null)
            } else if (legacyTargetFile != null && legacyTargetFile.exists()) {
                try {
                    android.media.MediaScannerConnection.scanFile(
                        context,
                        arrayOf(legacyTargetFile.absolutePath),
                        arrayOf(item.mimeType),
                        null
                    )
                } catch (_: Exception) {}
            }
            newUri
        } catch (e: Exception) {
            try { context.contentResolver.delete(newUri, null, null) } catch (_: Exception) {}
            throw e
        }
    }

    /**
     * Copy media items to a target album directory
     * Uses MediaStore to create new entries in the target album's directory
     */
    suspend fun copyMediaToAlbum(
        mediaItems: List<MediaItem>,
        targetAlbum: Album
    ): CopyResult = withContext(Dispatchers.IO) {
        var allSuccess = true
        val copiedUris = mutableListOf<Uri>()
        val targetRelativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolveTargetRelativePath(targetAlbum)
        } else {
            null
        }

        mediaItems.forEach { item ->
            try {
                val created = copySingleMediaItemToAlbum(item, targetAlbum, targetRelativePath)
                if (created != null) {
                    copiedUris.add(created)
                } else {
                    allSuccess = false
                }
            } catch (e: Exception) {
                allSuccess = false
                android.util.Log.e("MediaRepository", "Error copying ${item.displayName}", e)
            }
        }
        CopyResult(
            success = allSuccess && copiedUris.isNotEmpty(),
            copiedUris = copiedUris
        )
    }

    private fun queryUpdatedMediaLocation(uri: Uri, targetAlbum: Album, fallbackPath: String): MovedMediaUpdate? {
        val id = try { ContentUris.parseId(uri) } catch (_: Exception) { return null }
        var resolvedBucketId = targetAlbum.id
        var resolvedBucketName = targetAlbum.name
        var resolvedPath = fallbackPath

        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DISPLAY_NAME
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.DATA
            )
        }
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val bIdIdx = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
                    val bNameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                    if (bIdIdx >= 0 && !cursor.isNull(bIdIdx)) {
                        resolvedBucketId = cursor.getString(bIdIdx)
                    }
                    if (bNameIdx >= 0 && !cursor.isNull(bNameIdx)) {
                        resolvedBucketName = cursor.getString(bNameIdx)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val relIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        val rel = if (relIdx >= 0) cursor.getString(relIdx) else null
                        val disp = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        if (!rel.isNullOrBlank() && !disp.isNullOrBlank()) {
                            resolvedPath = "/storage/emulated/0/$rel$disp"
                        }
                    } else {
                        val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                        val data = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                        if (!data.isNullOrBlank()) {
                            resolvedPath = data
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return MovedMediaUpdate(id, resolvedBucketId, resolvedBucketName, resolvedPath)
    }

    /**
     * Move media items to a target album directory
     * Uses file system move + MediaStore path update (no deletion/permission needed)
     */
    suspend fun moveMediaToAlbum(
        mediaItems: List<MediaItem>,
        targetAlbum: Album
    ): MoveResult = withContext(Dispatchers.IO) {
        val targetRelativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolveTargetRelativePath(targetAlbum)
        } else {
            null
        }

        var allSuccess = true
        val updatedInPlace = mutableListOf<MovedMediaUpdate>()
        val copiedAndDeletedIds = mutableListOf<Long>()
        val pendingDeletionPairs = mutableListOf<Pair<MediaItem, Uri>>()
        val rollbackEntries = mutableListOf<com.prantiux.pixelgallery.ui.components.MovedRollbackEntry>()
        val failedItems = mutableListOf<String>()
        val canSilentDelete = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)

        fun sourceRelativePathFor(item: MediaItem): String? {
            if (item.path.isBlank()) return null
            val rel = item.path.removePrefix("/storage/emulated/0/").substringBeforeLast('/', "")
            if (rel.isBlank() || rel == item.path) return null
            return "$rel/"
        }

        mediaItems.forEach { item ->
            try {
                if (item.bucketId == targetAlbum.id) {
                    // Already in target album; treat as clean no-op without duplicating
                    updatedInPlace.add(MovedMediaUpdate(item.id, targetAlbum.id, targetAlbum.name, item.path))
                    return@forEach
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val rawRelPath = (targetRelativePath ?: "Pictures/${targetAlbum.name}").let {
                        if (it.endsWith("/")) it else "$it/"
                    }
                    val destRelativePath = if (rawRelPath.startsWith("Downloads/", ignoreCase = true)) {
                        "Download/" + rawRelPath.substringAfter("/")
                    } else {
                        rawRelPath
                    }

                    // 1. Try Scoped Storage RELATIVE_PATH update first (fast in-place move when allowed)
                    var movedViaMediaStore = false
                    try {
                        val updateValues = android.content.ContentValues().apply {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, destRelativePath)
                        }
                        movedViaMediaStore = context.contentResolver.update(item.uri, updateValues, null, null) > 0
                    } catch (e: Exception) {
                        android.util.Log.w("MediaRepository", "MediaStore RELATIVE_PATH update needs fallback: ${e.message}")
                    }

                    if (movedViaMediaStore) {
                        queryUpdatedMediaLocation(
                            item.uri,
                            targetAlbum,
                            "/storage/emulated/0/$destRelativePath${item.displayName}"
                        )?.let { updatedInPlace.add(it) }
                        rollbackEntries.add(
                            com.prantiux.pixelgallery.ui.components.MovedRollbackEntry(
                                destUri = item.uri,
                                sourceAlbumId = item.bucketId,
                                sourceAlbumName = item.bucketName,
                                sourceRelativePath = sourceRelativePathFor(item)
                            )
                        )
                    } else {
                        // 2. Fallback: copy into target MediaStore collection and delete source
                        val copiedUri = copySingleMediaItemToAlbum(item, targetAlbum, destRelativePath)
                        if (copiedUri != null) {
                            val deleted = if (canSilentDelete) {
                                deleteMediaItemsDirectly(context, listOf(item.uri))
                            } else {
                                try {
                                    context.contentResolver.delete(item.uri, null, null) > 0
                                } catch (_: Exception) {
                                    false
                                }
                            }
                            if (deleted) {
                                copiedAndDeletedIds.add(item.id)
                                rollbackEntries.add(
                                    com.prantiux.pixelgallery.ui.components.MovedRollbackEntry(
                                        destUri = copiedUri,
                                        sourceAlbumId = item.bucketId,
                                        sourceAlbumName = item.bucketName,
                                        sourceRelativePath = sourceRelativePathFor(item)
                                    )
                                )
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                // Hand off source URI to MediaStore.createDeleteRequest confirmation flow
                                pendingDeletionPairs.add(item to copiedUri)
                            } else {
                                try { context.contentResolver.delete(copiedUri, null, null) } catch (_: Exception) {}
                                allSuccess = false
                                failedItems.add(item.displayName)
                            }
                        } else {
                            allSuccess = false
                            failedItems.add(item.displayName)
                        }
                    }
                } else {
                    // Legacy (< Android 10): direct filesystem move + MediaStore DATA update
                    val targetDir = if (targetAlbum.topMediaItems.isNotEmpty()) {
                        java.io.File(targetAlbum.topMediaItems.first().path).parent
                    } else {
                        java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), targetAlbum.name)
                            .apply { mkdirs() }
                            .absolutePath
                    }
                    val newFilePath = targetDir?.let { "$it/${item.displayName}" }
                    if (newFilePath == null) {
                        allSuccess = false
                        failedItems.add(item.displayName)
                        return@forEach
                    }

                    val sourcePath = java.io.File(item.path)
                    val targetPath = java.io.File(newFilePath)
                    targetPath.parentFile?.mkdirs()

                    val fileMoved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        try {
                            java.nio.file.Files.move(
                                java.nio.file.Paths.get(sourcePath.absolutePath),
                                java.nio.file.Paths.get(targetPath.absolutePath),
                                java.nio.file.StandardCopyOption.REPLACE_EXISTING
                            )
                            true
                        } catch (e: Exception) {
                            sourcePath.renameTo(targetPath)
                        }
                    } else {
                        sourcePath.renameTo(targetPath)
                    }

                    if (!fileMoved) {
                        allSuccess = false
                        failedItems.add(item.displayName)
                        return@forEach
                    }

                    val values = android.content.ContentValues().apply {
                        put(MediaStore.MediaColumns.DATA, newFilePath)
                        put(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME, targetAlbum.name)
                    }
                    val updated = context.contentResolver.update(item.uri, values, null, null)
                    if (updated > 0) {
                        try {
                            android.media.MediaScannerConnection.scanFile(
                                context,
                                arrayOf(newFilePath),
                                arrayOf(item.mimeType)
                            ) { _, _ -> }
                        } catch (_: Exception) {}
                        updatedInPlace.add(
                            queryUpdatedMediaLocation(item.uri, targetAlbum, newFilePath)
                                ?: MovedMediaUpdate(item.id, targetAlbum.id, targetAlbum.name, newFilePath)
                        )
                    } else {
                        try { targetPath.renameTo(sourcePath) } catch (_: Exception) {}
                        allSuccess = false
                        failedItems.add(item.displayName)
                    }
                }
            } catch (e: Exception) {
                allSuccess = false
                failedItems.add(item.displayName)
                android.util.Log.e("MediaRepository", "Error moving ${item.displayName}", e)
            }
        }

        MoveResult(
            success = allSuccess && (updatedInPlace.isNotEmpty() || copiedAndDeletedIds.isNotEmpty() || pendingDeletionPairs.isNotEmpty()),
            message = if (allSuccess) "All files moved" else "Some files failed to move",
            updatedInPlace = updatedInPlace,
            copiedAndDeletedIds = copiedAndDeletedIds,
            pendingDeletionPairs = pendingDeletionPairs,
            rollbackEntries = rollbackEntries,
            failedItems = failedItems
        )
    }

    suspend fun moveEntriesBackToOriginals(
        entries: List<com.prantiux.pixelgallery.ui.components.MovedRollbackEntry>
    ): Int = withContext(Dispatchers.IO) {
        if (entries.isEmpty()) return@withContext 0
        var movedBack = 0
        val canSilentDelete = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            com.prantiux.pixelgallery.ui.utils.PermissionUtils.canSilentlyManageMedia(context)

        entries.forEach { entry ->
            try {
                val targetRel = entry.sourceRelativePath
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !targetRel.isNullOrBlank()) {
                    val values = android.content.ContentValues().apply {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, targetRel)
                    }
                    val updated = try {
                        context.contentResolver.update(entry.destUri, values, null, null) > 0
                    } catch (_: Exception) {
                        false
                    }
                    if (updated) {
                        movedBack++
                        return@forEach
                    }

                    // Fallback copy back to source relative path + delete destUri
                    val queried = querySingleMediaByUri(entry.destUri)
                    if (queried != null) {
                        val stubAlbum = Album(
                            id = entry.sourceAlbumId,
                            name = entry.sourceAlbumName,
                            coverUri = entry.destUri,
                            itemCount = 0
                        )
                        val restoredUri = copySingleMediaItemToAlbum(queried, stubAlbum, targetRel)
                        if (restoredUri != null) {
                            val removed = if (canSilentDelete) {
                                deleteMediaItemsDirectly(context, listOf(entry.destUri))
                            } else {
                                try {
                                    context.contentResolver.delete(entry.destUri, null, null) > 0
                                } catch (_: Exception) {
                                    false
                                }
                            }
                            if (removed) {
                                movedBack++
                            } else {
                                try { context.contentResolver.delete(restoredUri, null, null) } catch (_: Exception) {}
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        movedBack
    }

    private fun querySingleMediaByUri(uri: Uri): MediaItem? {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.DURATION
        )
        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)) ?: "file"
                    val mime = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)) ?: "image/*"
                    val size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE))
                    val dateAdded = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED))
                    val bucketId = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)) ?: ""
                    val bucketName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)) ?: ""
                    val durIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = name,
                        dateAdded = dateAdded,
                        size = size,
                        mimeType = mime,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        isVideo = mime.startsWith("video/", ignoreCase = true),
                        duration = duration
                    )
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteTemporaryCopiedUris(uris: List<Uri>) = withContext(Dispatchers.IO) {
        uris.forEach { copiedUri ->
            try {
                context.contentResolver.delete(copiedUri, null, null)
            } catch (_: Exception) {}
        }
    }
}
