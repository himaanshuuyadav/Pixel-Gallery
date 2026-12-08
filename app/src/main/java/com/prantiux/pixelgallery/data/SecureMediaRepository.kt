package com.prantiux.pixelgallery.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.prantiux.pixelgallery.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

class SecureMediaRepository(private val context: Context) {

    private val secureDir = File(context.filesDir, "secure_media").apply {
        if (!exists()) mkdirs()
    }

    fun getSecureMediaCount(): Int {
        return secureDir.listFiles()?.count { !it.name.endsWith(".tmp") && !it.name.endsWith(".bak") } ?: 0
    }

    companion object {
        @Volatile
        private var sessionPinChars: CharArray? = null

        fun setSessionPin(pin: CharArray) {
            val copy = pin.copyOf()
            val prev = sessionPinChars
            sessionPinChars = copy
            SecureVaultCrypto.zeroChars(prev)
        }

        fun getSessionPin(): CharArray? {
            return sessionPinChars?.copyOf()
        }

        fun clearSessionPin() {
            val prev = sessionPinChars
            sessionPinChars = null
            SecureVaultCrypto.zeroChars(prev)
        }

        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "webm", "3gp", "mov", "m4v", "avi", "flv", "wmv", "ts", "mts", "m2ts"
        )
    }

    /**
     * Moves a file from the public MediaStore into the Secure Folder, encrypting it in the process.
     * If [pin] is provided, it uses salted PBKDF2 Custom PIN encryption. Otherwise, it uses AndroidKeyStore AES-GCM.
     */
    suspend fun moveToSecureFolder(item: MediaItem, pin: CharArray? = null): File? = withContext(Dispatchers.IO) {
        var secureFile: File? = null
        try {
            var relativePath: String? = null
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                context.contentResolver.query(item.uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        relativePath = cursor.getString(0)
                    }
                }
            }
            if (relativePath == null) {
                val baseDir = if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                relativePath = "$baseDir/${item.bucketName}/"
            }

            val encodedPath = android.util.Base64.encodeToString(relativePath!!.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
            val uniqueTag = "${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
            val safeDisplayName = if (encodedPath.length + item.displayName.length > 180) {
                val ext = item.displayName.substringAfterLast(".", "")
                val stem = item.displayName.substringBeforeLast(".")
                val maxStem = (180 - encodedPath.length - ext.length - 1).coerceAtLeast(12)
                if (ext.isNotEmpty() && ext.length <= 12) "${stem.take(maxStem)}.$ext" else item.displayName.take(48)
            } else {
                item.displayName
            }
            val secureFileName = "${item.dateAdded}---${encodedPath}---${uniqueTag}---${safeDisplayName}"
            secureFile = File(secureDir, secureFileName)

            val copied = context.contentResolver.openInputStream(item.uri)?.use { inputStream ->
                FileOutputStream(secureFile).use { outputStream ->
                    SecureVaultCrypto.openEncryptingStream(outputStream, pin).use { cipherOut ->
                        inputStream.copyTo(cipherOut)
                    }
                }
                true
            } ?: false

            if (copied) {
                secureFile
            } else {
                secureFile?.let { if (it.exists()) it.delete() }
                null
            }
        } catch (e: Exception) {
            secureFile?.let { try { if (it.exists()) it.delete() } catch (_: Exception) {} }
            e.printStackTrace()
            null
        }
    }

    /**
     * Returns a list of MediaItems representing the contents of the Secure Folder.
     */
    suspend fun getSecureMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        secureDir.listFiles()
            ?.filter { !it.name.endsWith(".tmp") && !it.name.endsWith(".bak") }
            ?.map { file ->
                val isNewFormat = file.name.contains("---")
                val originalName: String
                val dateAdded: Long

                if (isNewFormat) {
                    val parts = file.name.split("---", limit = 4)
                    dateAdded = parts.getOrNull(0)?.toLongOrNull() ?: (System.currentTimeMillis() / 1000)
                    originalName = parts.getOrNull(3) ?: file.name
                } else {
                    val timestamp = file.name.substringBefore("_").toLongOrNull() ?: System.currentTimeMillis()
                    originalName = file.name.substringAfter("_")
                    dateAdded = timestamp / 1000
                }

                val ext = originalName.substringAfterLast('.', "").lowercase()
                val detectedMime = if (ext.isNotEmpty()) {
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                } else null
                val isVideo = ext in VIDEO_EXTENSIONS || detectedMime?.startsWith("video/") == true
                val mimeType = detectedMime ?: if (isVideo) "video/*" else "image/*"

                MediaItem(
                    id = SecureVaultCrypto.stableIdForFileName(file.name),
                    uri = Uri.parse("secure://${file.absolutePath}"), // Custom scheme for SecureMediaFetcher
                    displayName = originalName,
                    dateAdded = dateAdded,
                    size = file.length(),
                    mimeType = mimeType,
                    bucketId = "SECURE_FOLDER",
                    bucketName = "Secure Folder",
                    isVideo = isVideo,
                    path = file.absolutePath
                )
            }
            ?.sortedByDescending { it.dateAdded } ?: emptyList()
    }

    /**
     * Retrieves the raw decrypted InputStream, verifying headers and full 12-byte IV reads.
     */
    fun getDecryptedStream(file: File, pin: CharArray? = null): InputStream {
        return SecureVaultCrypto.openDecryptingStream(FileInputStream(file), pin)
    }

    /**
     * Decrypts the file directly into a Bitmap in memory after verifying the full GCM auth tag.
     */
    suspend fun decryptToBitmap(file: File, pin: CharArray? = null): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bytes = SecureVaultCrypto.readFullyAndVerifyGcm(getDecryptedStream(file, pin))
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Restores an encrypted file from the Secure Folder back to the public MediaStore.
     */
    suspend fun restoreFromSecureFolder(item: MediaItem, pin: CharArray? = null): Boolean = withContext(Dispatchers.IO) {
        try {
            val secureFile = File(item.path)
            if (!secureFile.exists()) {
                android.util.Log.e("SecureMediaRepo", "Restore failed: file does not exist ${item.path}")
                return@withContext false
            }

            val isNewFormat = secureFile.name.contains("---")
            val originalRelativePath = if (isNewFormat) {
                try {
                    val encodedPath = secureFile.name.split("---", limit = 4).getOrNull(1)
                    encodedPath?.let { String(android.util.Base64.decode(it, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)) }
                } catch (e: Exception) {
                    android.util.Log.e("SecureMediaRepo", "Failed to decode relative path", e)
                    null
                }
            } else {
                null
            }
            val originalDateAdded = if (isNewFormat) {
                secureFile.name.split("---", limit = 4).getOrNull(0)?.toLongOrNull() ?: (System.currentTimeMillis() / 1000)
            } else {
                val timestamp = secureFile.name.substringBefore("_").toLongOrNull()
                if (timestamp != null) timestamp / 1000 else (System.currentTimeMillis() / 1000)
            }
            
            android.util.Log.d("SecureMediaRepo", "Restoring to path: $originalRelativePath, date: $originalDateAdded")

            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                put(MediaStore.MediaColumns.DATE_ADDED, originalDateAdded)
                put(MediaStore.MediaColumns.DATE_MODIFIED, originalDateAdded)
                
                // Set DATE_TAKEN (in milliseconds) so gallery apps sort it correctly
                val dateTakenMs = originalDateAdded * 1000
                if (item.isVideo) {
                    put(MediaStore.Video.Media.DATE_TAKEN, dateTakenMs)
                } else {
                    put(MediaStore.Images.Media.DATE_TAKEN, dateTakenMs)
                }
                
                if (originalRelativePath != null) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, originalRelativePath)
                } else {
                    if (item.isVideo) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Restored/")
                    } else {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Restored/")
                    }
                }
                
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val collection = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
                originalRelativePath?.startsWith(Environment.DIRECTORY_DOWNLOADS, ignoreCase = true) == true) {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            } else if (item.isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            var uri: android.net.Uri? = null
            try {
                uri = context.contentResolver.insert(collection, contentValues)
            } catch (e: Exception) {
                android.util.Log.e("SecureMediaRepo", "Insert failed with exception: ${e.message}, trying fallback to Restored folder")
            }

            if (uri == null) {
                android.util.Log.e("SecureMediaRepo", "Insert failed with original path, trying fallback to Restored folder")
                // Fallback
                val fallbackCollection = if (item.isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                if (item.isVideo) {
                    contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Restored/")
                } else {
                    contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Restored/")
                }
                
                try {
                    uri = context.contentResolver.insert(fallbackCollection, contentValues)
                } catch (e: Exception) {
                    android.util.Log.e("SecureMediaRepo", "Fallback insert also failed: ${e.message}")
                }
            }
            
            if (uri != null) {
                val restoredOk = try {
                    val wroteStream = context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        getDecryptedStream(secureFile, pin).use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                        true
                    } ?: false

                    if (!wroteStream) {
                        try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                        false
                    } else {
                        if (!item.isVideo) {
                            try {
                                context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                                    val exif = androidx.exifinterface.media.ExifInterface(pfd.fileDescriptor)
                                    val date = java.util.Date(originalDateAdded * 1000)

                                    val sdf = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
                                    val dateString = sdf.format(date)
                                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL, dateString)
                                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME, dateString)
                                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_DIGITIZED, dateString)

                                    val offsetSdf = java.text.SimpleDateFormat("XXX", java.util.Locale.US)
                                    val offsetString = offsetSdf.format(date)
                                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME, offsetString)
                                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offsetString)
                                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME_DIGITIZED, offsetString)

                                    exif.saveAttributes()
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("SecureMediaRepo", "Failed to write EXIF dates", e)
                            }
                        }

                        val updateValues = ContentValues().apply {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                put(MediaStore.MediaColumns.IS_PENDING, 0)
                            }
                            put(MediaStore.MediaColumns.DATE_ADDED, originalDateAdded)
                            put(MediaStore.MediaColumns.DATE_MODIFIED, originalDateAdded)
                            val dateTakenMs = originalDateAdded * 1000
                            if (item.isVideo) {
                                put(MediaStore.Video.Media.DATE_TAKEN, dateTakenMs)
                            } else {
                                put(MediaStore.Images.Media.DATE_TAKEN, dateTakenMs)
                            }
                        }
                        context.contentResolver.update(uri, updateValues, null, null)

                        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
                            val filePath = try {
                                context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                                    if (c.moveToFirst()) c.getString(0) else null
                                }
                            } catch (_: Exception) { null }
                            if (!filePath.isNullOrBlank()) {
                                android.media.MediaScannerConnection.scanFile(context, arrayOf(filePath), arrayOf(item.mimeType), null)
                            }
                        }
                        true
                    }
                } catch (e: Exception) {
                    try { context.contentResolver.delete(uri, null, null) } catch (_: Exception) {}
                    throw e
                }

                if (restoredOk) {
                    secureFile.delete()
                    android.util.Log.d("SecureMediaRepo", "Restore successful!")
                    true
                } else {
                    android.util.Log.e("SecureMediaRepo", "Restore aborted: could not open output stream")
                    false
                }
            } else {
                android.util.Log.e("SecureMediaRepo", "Restore failed: uri is null even after fallback")
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Failed: System rejected restoring file", android.widget.Toast.LENGTH_LONG).show()
                }
                false
            }
        } catch (e: Exception) {
            android.util.Log.e("SecureMediaRepo", "Restore failed with exception", e)
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(context, "Error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
            false
        }
    }

    /**
     * Deletes a single encrypted file from the Secure Folder.
     */
    suspend fun deleteSecureMedia(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        try {
            val secureFile = File(item.path)
            if (secureFile.exists()) {
                secureFile.delete()
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    /**
     * Re-encrypts all custom PIN secured files with a new PIN using fresh random salts.
     */
    suspend fun changeCustomPin(oldPin: CharArray, newPin: CharArray): Boolean = withContext(Dispatchers.IO) {
        val stagedPairs = mutableListOf<Pair<File, File>>() // (origFile, tempFile)
        val swappedBackups = mutableListOf<Pair<File, File>>() // (origFile, bakFile)
        try {
            val allFiles = secureDir.listFiles() ?: return@withContext true
            allFiles.filter { it.name.endsWith(".tmp") || it.name.endsWith(".bak") }.forEach { it.delete() }
            val secureFiles = allFiles.filter { !it.name.endsWith(".tmp") && !it.name.endsWith(".bak") }

            // Phase 1: decrypt with oldPin & write ALL re-encrypted .tmp files before touching any original
            for (file in secureFiles) {
                val tempFile = File(secureDir, file.name + ".tmp")
                getDecryptedStream(file, oldPin).use { decryptedStream ->
                    FileOutputStream(tempFile).use { outputStream ->
                        SecureVaultCrypto.openEncryptingStream(outputStream, newPin).use { cipherOut ->
                            decryptedStream.copyTo(cipherOut)
                        }
                    }
                }
                stagedPairs.add(file to tempFile)
            }

            // Phase 2: swap originals -> .bak and .tmp -> originals, rolling back completely if any rename fails
            for ((file, tempFile) in stagedPairs) {
                val bakFile = File(secureDir, file.name + ".bak")
                if (!file.renameTo(bakFile)) {
                    throw IllegalStateException("Failed to stage backup for ${file.name}")
                }
                swappedBackups.add(file to bakFile)
                if (!tempFile.renameTo(file)) {
                    throw IllegalStateException("Failed to commit re-encrypted ${file.name}")
                }
            }

            // Clean backups once all files are safely committed
            swappedBackups.forEach { (_, bakFile) -> bakFile.delete() }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            // Roll back any committed swaps to original files
            swappedBackups.asReversed().forEach { (origFile, bakFile) ->
                try {
                    if (origFile.exists()) origFile.delete()
                    if (bakFile.exists()) bakFile.renameTo(origFile)
                } catch (_: Exception) {}
            }
            stagedPairs.forEach { (_, tempFile) ->
                try { if (tempFile.exists()) tempFile.delete() } catch (_: Exception) {}
            }
            false
        }
    }

    /**
     * Deletes all encrypted files from the secure folder.
     * WARNING: This is irreversible. Used for resetting the Secure Folder.
     */
    suspend fun clearAllSecureData() = withContext(Dispatchers.IO) {
        secureDir.listFiles()?.forEach { file ->
            try {
                file.delete()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        clearShareCache()
        clearTempPlaybackCache()
    }

    // --- Secure Media Sharing ---
    suspend fun decryptToCacheForSharing(
        item: MediaItem,
        pin: CharArray?,
        clearExisting: Boolean = true
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val shareCacheDir = File(context.cacheDir, "secure_share").apply {
                if (!exists()) mkdirs()
            }

            if (clearExisting) {
                shareCacheDir.listFiles()?.forEach { it.delete() }
            }

            val encryptedFile = File(item.path)
            if (!encryptedFile.exists()) return@withContext null

            val ext = item.displayName.substringAfterLast('.', "").ifBlank {
                if (item.isVideo) "mp4" else "jpg"
            }
            val decryptedFileName = "share_${System.currentTimeMillis()}_${item.id}.$ext"
            val decryptedFile = File(shareCacheDir, decryptedFileName)

            var success = false
            try {
                getDecryptedStream(encryptedFile, pin).use { cis ->
                    FileOutputStream(decryptedFile).use { fos ->
                        cis.copyTo(fos)
                    }
                }
                success = true
            } catch (e: Exception) {
                e.printStackTrace()
                success = false
            }

            if (success) {
                return@withContext FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    decryptedFile
                )
            } else {
                decryptedFile.delete()
                return@withContext null
            }
        } catch (e: Exception) {
            Log.e("SecureMediaRepo", "Error decrypting for share: ${e.message}", e)
            return@withContext null
        }
    }

    fun clearShareCache() {
        try {
            File(context.cacheDir, "secure_share").listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.e("SecureMediaRepo", "Error clearing share cache: ${e.message}", e)
        }
    }

    // --- Secure Video Temp Playback Cache ---
    suspend fun decryptToTempPlaybackFile(item: MediaItem, pin: CharArray?): File? = withContext(Dispatchers.IO) {
        try {
            val playbackDir = File(context.cacheDir, "secure_playback").apply {
                if (!exists()) mkdirs()
            }
            playbackDir.listFiles()?.forEach { it.delete() }

            val encryptedFile = File(item.path)
            if (!encryptedFile.exists()) return@withContext null

            val ext = item.displayName.substringAfterLast('.', "mp4").ifBlank { "mp4" }
            val tempFile = File(playbackDir, "play_${System.currentTimeMillis()}.$ext")

            getDecryptedStream(encryptedFile, pin).use { cis ->
                FileOutputStream(tempFile).use { fos ->
                    cis.copyTo(fos)
                }
            }
            tempFile
        } catch (e: Exception) {
            Log.e("SecureMediaRepo", "Error decrypting video for playback: ${e.message}", e)
            null
        }
    }

    fun clearTempPlaybackCache() {
        try {
            File(context.cacheDir, "secure_playback").listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.e("SecureMediaRepo", "Error clearing temp playback cache: ${e.message}", e)
        }
    }
}
