package com.prantiux.pixelgallery.media

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.prantiux.pixelgallery.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class EditableMediaMetadata(
    val displayName: String,
    val mimeType: String,
    val dateTakenMs: Long,
    val description: String,
    val artist: String = "",
    val copyright: String = "",
    val latitude: Double?,
    val longitude: Double?,
    val supportsExifEdit: Boolean
)

sealed class GpsEditAction {
    data object Keep : GpsEditAction()
    data object Remove : GpsEditAction()
    data class Update(val latitude: Double, val longitude: Double) : GpsEditAction()
}

data class MediaMetadataDraft(
    val stemName: String,
    val dateTakenMs: Long,
    val description: String,
    val artist: String = "",
    val copyright: String = "",
    val gpsAction: GpsEditAction
)

sealed class MetadataSaveResult {
    data class Success(
        val updatedDisplayName: String,
        val updatedDateTakenMs: Long,
        val updatedDescription: String,
        val updatedArtist: String = "",
        val updatedCopyright: String = "",
        val updatedLatLong: Pair<Double, Double>?,
        val partialNote: String? = null
    ) : MetadataSaveResult()

    data class PermissionRequired(val intentSender: IntentSender) : MetadataSaveResult()
    data class Error(val message: String) : MetadataSaveResult()
}

object MediaMetadataEditor {

    private val WRITABLE_EXIF_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    private val GPS_EXIF_TAGS = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_AREA_INFORMATION,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_GPS_SPEED_REF,
        ExifInterface.TAG_GPS_TRACK,
        ExifInterface.TAG_GPS_TRACK_REF,
        ExifInterface.TAG_GPS_IMG_DIRECTION,
        ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
        ExifInterface.TAG_GPS_DEST_LATITUDE,
        ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
        ExifInterface.TAG_GPS_DEST_LONGITUDE,
        ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
        ExifInterface.TAG_GPS_DEST_BEARING,
        ExifInterface.TAG_GPS_DEST_BEARING_REF,
        ExifInterface.TAG_GPS_DEST_DISTANCE,
        ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
        ExifInterface.TAG_GPS_DIFFERENTIAL,
        ExifInterface.TAG_GPS_H_POSITIONING_ERROR
    )

    fun supportsExifEdit(mediaItem: MediaItem, mimeType: String = mediaItem.mimeType): Boolean {
        return !mediaItem.isVideo && mimeType.lowercase(Locale.US) in WRITABLE_EXIF_MIME_TYPES
    }

    fun splitFileName(displayName: String): Pair<String, String> {
        val lastDot = displayName.lastIndexOf('.')
        if (lastDot <= 0 || lastDot == displayName.lastIndex) {
            return displayName to ""
        }
        return displayName.substring(0, lastDot) to displayName.substring(lastDot)
    }

    fun buildUpdatedDisplayName(rawStem: String, originalDisplayName: String): String? {
        val (_, ext) = splitFileName(originalDisplayName)
        val cleaned = rawStem
            .trim()
            .replace(Regex("""[/\\:*?"<>|\u0000]"""), "")
            .trim()
        if (cleaned.isEmpty()) return null
        val stemWithoutDuplicateExt = if (ext.isNotEmpty() && cleaned.endsWith(ext, ignoreCase = true)) {
            cleaned.dropLast(ext.length).trim()
        } else {
            cleaned
        }
        if (stemWithoutDuplicateExt.isEmpty()) return null
        return "$stemWithoutDuplicateExt$ext"
    }

    fun parseCoordinates(latText: String, lonText: String): Pair<Double, Double>? {
        val lat = latText.trim().toDoubleOrNull() ?: return null
        val lon = lonText.trim().toDoubleOrNull() ?: return null
        if (!lat.isFinite() || !lon.isFinite()) return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    fun formatExifDateTime(
        epochMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<String, String> {
        val formatter = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
            this.timeZone = timeZone
        }
        val dateText = formatter.format(Date(epochMs))
        val offsetMillis = timeZone.getOffset(epochMs)
        val sign = if (offsetMillis >= 0) "+" else "-"
        val totalMinutes = abs(offsetMillis) / 60_000
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val offsetText = String.format(Locale.US, "%s%02d:%02d", sign, hours, minutes)
        return dateText to offsetText
    }

    fun parseExifDateTimeMs(dateTimeStr: String?, offsetStr: String?): Long? {
        val raw = dateTimeStr?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            val tz = offsetStr?.trim()
                ?.takeIf { it.matches(Regex("""[+-]\d{2}:\d{2}""")) }
                ?.let { TimeZone.getTimeZone("GMT$it") }
                ?: TimeZone.getDefault()
            SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                timeZone = tz
                isLenient = false
            }.parse(raw)?.time
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readEditableMetadata(
        context: Context,
        mediaItem: MediaItem
    ): EditableMediaMetadata = withContext(Dispatchers.IO) {
        var resolvedName = mediaItem.displayName
        var resolvedMime = mediaItem.mimeType
        var mediaStoreDateTaken: Long? = null

        try {
            val projection = arrayOf(
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATE_TAKEN
            )
            context.contentResolver.query(mediaItem.uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    val takenIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { resolvedName = it }
                    }
                    if (mimeIdx >= 0) {
                        cursor.getString(mimeIdx)?.takeIf { it.isNotBlank() }?.let { resolvedMime = it }
                    }
                    if (takenIdx >= 0 && !cursor.isNull(takenIdx)) {
                        val ms = cursor.getLong(takenIdx)
                        if (ms > 0L) mediaStoreDateTaken = ms
                    }
                }
            }
        } catch (_: Exception) {
        }

        var description = ""
        var artist = ""
        var copyright = ""
        var exifDateTaken: Long? = null
        var latLong: Pair<Double, Double>? = if (mediaItem.latitude != null && mediaItem.longitude != null) {
            mediaItem.latitude to mediaItem.longitude
        } else null

        if (!mediaItem.isVideo) {
            try {
                context.contentResolver.openInputStream(mediaItem.uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val imgDesc = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION)?.trim().orEmpty()
                    val userComment = exif.getAttribute(ExifInterface.TAG_USER_COMMENT)?.trim().orEmpty()
                    description = imgDesc.ifEmpty { userComment }
                    artist = exif.getAttribute(ExifInterface.TAG_ARTIST)?.trim().orEmpty()
                    copyright = exif.getAttribute(ExifInterface.TAG_COPYRIGHT)?.trim().orEmpty()
                    exifDateTaken = parseExifDateTimeMs(
                        exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                            ?: exif.getAttribute(ExifInterface.TAG_DATETIME),
                        exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
                            ?: exif.getAttribute(ExifInterface.TAG_OFFSET_TIME)
                    )
                    exif.latLong?.let { coords ->
                        latLong = coords[0] to coords[1]
                    }
                }
            } catch (_: Exception) {
            }
        }

        val effectiveDateMs = exifDateTaken
            ?: mediaStoreDateTaken
            ?: (mediaItem.dateAdded * 1000L)

        EditableMediaMetadata(
            displayName = resolvedName,
            mimeType = resolvedMime,
            dateTakenMs = effectiveDateMs,
            description = description,
            artist = artist,
            copyright = copyright,
            latitude = latLong?.first,
            longitude = latLong?.second,
            supportsExifEdit = supportsExifEdit(mediaItem, resolvedMime)
        )
    }

    suspend fun saveMetadataChanges(
        context: Context,
        mediaItem: MediaItem,
        currentMetadata: EditableMediaMetadata,
        draft: MediaMetadataDraft
    ): MetadataSaveResult = withContext(Dispatchers.IO) {
        val targetDisplayName = buildUpdatedDisplayName(draft.stemName, currentMetadata.displayName)
            ?: return@withContext MetadataSaveResult.Error("File name cannot be empty")

        val nameChanged = targetDisplayName != currentMetadata.displayName
        val dateChanged = abs(draft.dateTakenMs - currentMetadata.dateTakenMs) >= 1000L
        val cleanDescription = draft.description.trim()
        val descriptionChanged = cleanDescription != currentMetadata.description.trim()
        val cleanArtist = draft.artist.trim()
        val artistChanged = cleanArtist != currentMetadata.artist.trim()
        val cleanCopyright = draft.copyright.trim()
        val copyrightChanged = cleanCopyright != currentMetadata.copyright.trim()
        val gpsChanged = draft.gpsAction !is GpsEditAction.Keep

        val supportsExif = currentMetadata.supportsExifEdit
        val needsExifWrite = supportsExif &&
            (dateChanged || descriptionChanged || artistChanged || copyrightChanged || gpsChanged)
        var partialNote: String? = null

        try {
            if (needsExifWrite) {
                val pfd = context.contentResolver.openFileDescriptor(mediaItem.uri, "rw")
                if (pfd == null) {
                    return@withContext MetadataSaveResult.Error("Unable to open file for writing")
                }
                pfd.use { descriptor ->
                    val exif = ExifInterface(descriptor.fileDescriptor)
                    if (dateChanged) {
                        val (exifDate, exifOffset) = formatExifDateTime(draft.dateTakenMs)
                        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifDate)
                        exif.setAttribute(ExifInterface.TAG_DATETIME, exifDate)
                        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, exifDate)
                        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME, exifOffset)
                        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, exifOffset)
                        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED, exifOffset)
                    }
                    if (descriptionChanged) {
                        val attrValue = cleanDescription.ifEmpty { null }
                        exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, attrValue)
                        exif.setAttribute(ExifInterface.TAG_USER_COMMENT, attrValue)
                    }
                    if (artistChanged) {
                        exif.setAttribute(ExifInterface.TAG_ARTIST, cleanArtist.ifEmpty { null })
                    }
                    if (copyrightChanged) {
                        exif.setAttribute(ExifInterface.TAG_COPYRIGHT, cleanCopyright.ifEmpty { null })
                    }
                    when (val gps = draft.gpsAction) {
                        is GpsEditAction.Keep -> Unit
                        is GpsEditAction.Remove -> {
                            GPS_EXIF_TAGS.forEach { tag -> exif.setAttribute(tag, null) }
                        }
                        is GpsEditAction.Update -> {
                            exif.setLatLong(gps.latitude, gps.longitude)
                        }
                    }
                    exif.saveAttributes()
                }
            }

            if (nameChanged || dateChanged || needsExifWrite) {
                val values = ContentValues().apply {
                    if (nameChanged) {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, targetDisplayName)
                    }
                    if (dateChanged) {
                        put(MediaStore.MediaColumns.DATE_TAKEN, draft.dateTakenMs)
                    }
                    put(MediaStore.MediaColumns.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
                }
                val updatedRows = context.contentResolver.update(mediaItem.uri, values, null, null)
                if (updatedRows <= 0 && (nameChanged || dateChanged)) {
                    partialNote = "MediaStore entry updated with system constraints"
                }
            }

            if (needsExifWrite && mediaItem.path.isNotBlank()) {
                val resolvedPath = try {
                    var pathFromStore = mediaItem.path
                    context.contentResolver.query(
                        mediaItem.uri,
                        arrayOf(MediaStore.MediaColumns.DATA),
                        null,
                        null,
                        null
                    )?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                            if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { pathFromStore = it }
                        }
                    }
                    pathFromStore
                } catch (_: Exception) {
                    mediaItem.path
                }
                try {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(resolvedPath),
                        arrayOf(currentMetadata.mimeType),
                        null
                    )
                } catch (_: Exception) {
                }
            }

            val updatedLatLong = when (val gps = draft.gpsAction) {
                is GpsEditAction.Keep -> if (currentMetadata.latitude != null && currentMetadata.longitude != null) {
                    currentMetadata.latitude to currentMetadata.longitude
                } else null
                is GpsEditAction.Remove -> null
                is GpsEditAction.Update -> gps.latitude to gps.longitude
            }

            MetadataSaveResult.Success(
                updatedDisplayName = targetDisplayName,
                updatedDateTakenMs = draft.dateTakenMs,
                updatedDescription = cleanDescription,
                updatedArtist = cleanArtist,
                updatedCopyright = cleanCopyright,
                updatedLatLong = updatedLatLong,
                partialNote = partialNote
            )
        } catch (e: RecoverableSecurityException) {
            val sender = createWriteRequestSender(context, mediaItem.uri)
                ?: e.userAction.actionIntent.intentSender
            MetadataSaveResult.PermissionRequired(sender)
        } catch (_: SecurityException) {
            val sender = createWriteRequestSender(context, mediaItem.uri)
            if (sender != null) {
                MetadataSaveResult.PermissionRequired(sender)
            } else {
                MetadataSaveResult.Error("Permission denied to modify this file")
            }
        } catch (e: IOException) {
            MetadataSaveResult.Error(e.message ?: "Failed to write file metadata")
        } catch (e: Exception) {
            MetadataSaveResult.Error(e.message ?: "Failed to update metadata")
        }
    }

    private fun createWriteRequestSender(context: Context, uri: Uri): IntentSender? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }
}
