package com.prantiux.pixelgallery.ui.utils

import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.service.chooser.ChooserAction
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.share.ShareActionReceiver
import com.prantiux.pixelgallery.share.ShareTransformActivity
import com.prantiux.pixelgallery.ui.screens.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ShareMediaEntry(
    val uri: Uri,
    val mimeType: String = "",
    val displayName: String = "",
    val sizeBytes: Long = 0L
)

data class ShareAppTarget(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable
)

internal enum class ShareCustomActionKind {
    HIDE_LOCATION,
    SMALLER_SIZE,
    COPY
}

fun MediaItem.toShareMediaEntry(): ShareMediaEntry = ShareMediaEntry(
    uri = uri,
    mimeType = mimeType,
    displayName = displayName,
    sizeBytes = size
)

object ShareUtils {

    private const val MAX_CUSTOM_ACTIONS = 3
    private const val RESIZED_MAX_DIM_PX = 1600
    private const val SHARE_PREPARED_DIR = "share_prepared"
    private const val STALE_CACHE_MS = 60 * 60 * 1000L

    private val SENSITIVE_EXIF_TAGS = listOf(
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
        ExifInterface.TAG_GPS_H_POSITIONING_ERROR,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_CAMERA_OWNER_NAME,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_LENS_SERIAL_NUMBER,
        ExifInterface.TAG_IMAGE_UNIQUE_ID,
        ExifInterface.TAG_USER_COMMENT
    )

    internal fun resolveSharedMimeType(mimeTypes: List<String>): Pair<String, Array<String>?> {
        val cleaned = mimeTypes
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && it != "*/*" }
        if (cleaned.isEmpty()) return "*/*" to null

        val distinct = cleaned.distinct()
        if (distinct.size == 1) return distinct.first() to null

        val allImages = cleaned.all { it.startsWith("image/") }
        if (allImages) return "image/*" to null

        val allVideos = cleaned.all { it.startsWith("video/") }
        if (allVideos) return "video/*" to null

        val groups = buildList {
            if (cleaned.any { it.startsWith("image/") }) add("image/*")
            if (cleaned.any { it.startsWith("video/") }) add("video/*")
        }.toTypedArray()

        return "*/*" to groups.takeIf { it.isNotEmpty() }
    }

    internal fun selectCustomActionKinds(
        itemCount: Int,
        imageCount: Int,
        isLocationHidden: Boolean,
        isResized: Boolean
    ): List<ShareCustomActionKind> {
        if (itemCount <= 0) return emptyList()

        val actions = mutableListOf<ShareCustomActionKind>()
        if (imageCount > 0 && !isLocationHidden && !isResized) {
            actions.add(ShareCustomActionKind.HIDE_LOCATION)
        }
        if (imageCount > 0 && !isResized) {
            actions.add(ShareCustomActionKind.SMALLER_SIZE)
        }
        actions.add(ShareCustomActionKind.COPY)
        return actions.take(MAX_CUSTOM_ACTIONS)
    }

    fun shareMediaItems(
        context: Context,
        selectedItems: List<ShareMediaEntry>,
        isLocationHidden: Boolean = false,
        isResized: Boolean = false,
        includeCustomActions: Boolean = true
    ): Boolean {
        if (selectedItems.isEmpty()) return false

        return try {
            val normalizedSelected = selectedItems.map { entry ->
                val shareableUri = WallpaperUtils.prepareShareableWallpaperUri(context, entry.uri)
                val resolvedMime = entry.mimeType.ifBlank {
                    context.contentResolver.getType(shareableUri).orEmpty()
                }
                entry.copy(uri = shareableUri, mimeType = resolvedMime)
            }

            val (primaryMime, extraMimeTypes) = resolveSharedMimeType(normalizedSelected.map { it.mimeType })
            val uris = normalizedSelected.map { it.uri }

            val sendIntent = Intent().apply {
                action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
                if (uris.size == 1) {
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                } else {
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                }
                type = primaryMime
                if (!extraMimeTypes.isNullOrEmpty()) {
                    putExtra(Intent.EXTRA_MIME_TYPES, extraMimeTypes)
                }
                putExtra(
                    Intent.EXTRA_TITLE,
                    buildChooserTitle(
                        itemCount = normalizedSelected.size,
                        firstDisplayName = normalizedSelected.first().displayName,
                        totalBytes = normalizedSelected.sumOf { it.sizeBytes.coerceAtLeast(0L) },
                        isLocationHidden = isLocationHidden,
                        isResized = isResized
                    )
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val dataClip = ClipData.newRawUri("Media", uris.first()).apply {
                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
                clipData = dataClip
            }

            val richChooser = Intent.createChooser(sendIntent, null).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = sendIntent.clipData
            }

            if (includeCustomActions && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && normalizedSelected.size <= 50) {
                runCatching {
                    buildChooserActions(
                        context = context,
                        selectedItems = normalizedSelected,
                        isLocationHidden = isLocationHidden,
                        isResized = isResized
                    )
                }.onSuccess { customActions ->
                    if (customActions.isNotEmpty()) {
                        richChooser.putExtra(Intent.EXTRA_CHOOSER_CUSTOM_ACTIONS, customActions)
                    }
                }.onFailure { t ->
                    android.util.Log.e("ShareUtils", "Failed to build chooser actions", t)
                }
            }

            val activity = context.findActivity()
            val launcherContext = activity ?: context
            if (activity == null) {
                richChooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AppLockCoordinator.suppressNextBackgroundLock = true
            try {
                launcherContext.startActivity(richChooser)
                true
            } catch (t: Throwable) {
                android.util.Log.e("ShareUtils", "Rich chooser launch failed, falling back to basic chooser", t)
                val basicChooser = Intent.createChooser(sendIntent, "Share via").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    launcherContext.startActivity(basicChooser)
                    true
                } catch (fallbackErr: Throwable) {
                    android.util.Log.e("ShareUtils", "Basic chooser launch failed", fallbackErr)
                    AppLockCoordinator.suppressNextBackgroundLock = false
                    false
                }
            }
        } catch (t: Throwable) {
            android.util.Log.e("ShareUtils", "Unexpected error preparing share intent", t)
            AppLockCoordinator.suppressNextBackgroundLock = false
            false
        }
    }

    suspend fun prepareShareableEntries(
        context: Context,
        entries: List<ShareMediaEntry>
    ): List<ShareMediaEntry> = withContext(Dispatchers.IO) {
        entries.map { entry ->
            val shareableUri = WallpaperUtils.prepareShareableWallpaperUri(context, entry.uri)
            val resolvedMime = entry.mimeType.ifBlank {
                context.contentResolver.getType(shareableUri).orEmpty()
            }
            entry.copy(uri = shareableUri, mimeType = resolvedMime)
        }
    }

    private val EXCLUDED_SHARE_PACKAGES = setOf(
        "com.google.android.apps.walletnfcrel",
        "com.google.android.apps.nbu.paisa.user",
        "com.google.android.apps.nbu.paisa.merchant",
        "com.samsung.android.spay",
        "com.phonepe.app",
        "net.one97.paytm"
    )

    suspend fun queryShareAppTargets(
        context: Context,
        entries: List<ShareMediaEntry>,
        maxTargets: Int = 28
    ): List<ShareAppTarget> = withContext(Dispatchers.IO) {
        if (entries.isEmpty()) return@withContext emptyList()
        val (primaryMime, _) = resolveSharedMimeType(entries.map { it.mimeType })
        val action = if (entries.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
        val probeIntent = Intent(action).apply {
            type = primaryMime
        }
        val pm = context.packageManager
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(probeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        val priorityPackages = listOf(
            "com.google.android.gms",
            "com.whatsapp",
            "com.google.android.gm",
            "com.instagram.android",
            "org.telegram.messenger",
            "com.android.bluetooth"
        )

        resolved
            .asSequence()
            .filter { info ->
                val pkg = info.activityInfo?.packageName
                pkg != null &&
                    pkg != context.packageName &&
                    pkg !in EXCLUDED_SHARE_PACKAGES &&
                    info.activityInfo.exported
            }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .sortedWith(
                compareBy<android.content.pm.ResolveInfo> { info ->
                    val pkg = info.activityInfo.packageName
                    val idx = priorityPackages.indexOf(pkg)
                    if (idx >= 0) idx else priorityPackages.size
                }.thenBy { it.loadLabel(pm).toString().lowercase(Locale.getDefault()) }
            )
            .take(maxTargets)
            .mapNotNull { info ->
                runCatching {
                    ShareAppTarget(
                        packageName = info.activityInfo.packageName,
                        activityName = info.activityInfo.name,
                        label = info.loadLabel(pm).toString(),
                        icon = info.loadIcon(pm)
                    )
                }.getOrNull()
            }
            .toList()
    }

    fun launchShareTarget(
        context: Context,
        target: ShareAppTarget,
        selectedItems: List<ShareMediaEntry>,
        isLocationHidden: Boolean = false,
        isResized: Boolean = false
    ): Boolean {
        if (selectedItems.isEmpty()) return false
        return try {
            val normalizedSelected = selectedItems.map { entry ->
                val shareableUri = WallpaperUtils.prepareShareableWallpaperUri(context, entry.uri)
                val resolvedMime = entry.mimeType.ifBlank {
                    context.contentResolver.getType(shareableUri).orEmpty()
                }
                entry.copy(uri = shareableUri, mimeType = resolvedMime)
            }
            val (primaryMime, extraMimeTypes) = resolveSharedMimeType(normalizedSelected.map { it.mimeType })
            val uris = normalizedSelected.map { it.uri }
            val sendIntent = Intent().apply {
                action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
                if (uris.size == 1) {
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                } else {
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                }
                type = primaryMime
                if (!extraMimeTypes.isNullOrEmpty()) {
                    putExtra(Intent.EXTRA_MIME_TYPES, extraMimeTypes)
                }
                putExtra(
                    Intent.EXTRA_TITLE,
                    buildChooserTitle(
                        itemCount = normalizedSelected.size,
                        firstDisplayName = normalizedSelected.first().displayName,
                        totalBytes = normalizedSelected.sumOf { it.sizeBytes.coerceAtLeast(0L) },
                        isLocationHidden = isLocationHidden,
                        isResized = isResized
                    )
                )
                component = ComponentName(target.packageName, target.activityName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val dataClip = ClipData.newRawUri("Media", uris.first()).apply {
                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
                clipData = dataClip
            }
            uris.forEach { uri ->
                runCatching {
                    context.grantUriPermission(
                        target.packageName,
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val activity = context.findActivity()
            val launcherContext = activity ?: context
            if (activity == null) {
                sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AppLockCoordinator.suppressNextBackgroundLock = true
            launcherContext.startActivity(sendIntent)
            true
        } catch (t: Throwable) {
            android.util.Log.e("ShareUtils", "Direct app target share failed, falling back to system chooser", t)
            shareMediaItems(
                context = context,
                selectedItems = selectedItems,
                isLocationHidden = isLocationHidden,
                isResized = isResized,
                includeCustomActions = false
            )
        }
    }

    fun copyEntriesToClipboard(
        context: Context,
        entries: List<ShareMediaEntry>
    ): Boolean {
        if (entries.isEmpty()) return false
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val uris = entries.map { entry ->
                WallpaperUtils.prepareShareableWallpaperUri(context, entry.uri)
            }
            val clip = ClipData.newUri(context.contentResolver, "Media", uris.first()).apply {
                uris.drop(1).forEach { addItem(ClipData.Item(it)) }
            }
            clipboard.setPrimaryClip(clip)
            true
        } catch (t: Throwable) {
            android.util.Log.e("ShareUtils", "Clipboard copy failed", t)
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    internal fun buildChooserActions(
        context: Context,
        selectedItems: List<ShareMediaEntry>,
        isLocationHidden: Boolean,
        isResized: Boolean
    ): Array<ChooserAction> {
        val imageCount = selectedItems.count { !it.mimeType.startsWith("video/", ignoreCase = true) }
        val kinds = selectCustomActionKinds(
            itemCount = selectedItems.size,
            imageCount = imageCount,
            isLocationHidden = isLocationHidden,
            isResized = isResized
        )
        if (kinds.isEmpty()) return emptyArray()

        val uris = ArrayList(selectedItems.map { it.uri })
        val mimes = ArrayList(selectedItems.map { it.mimeType })
        val names = ArrayList(selectedItems.map { it.displayName })

        return kinds.mapNotNull { kind ->
            when (kind) {
                ShareCustomActionKind.HIDE_LOCATION -> {
                    val intent = Intent(context, ShareTransformActivity::class.java).apply {
                        action = ShareTransformActivity.ACTION_HIDE_LOCATION
                        putParcelableArrayListExtra(ShareTransformActivity.EXTRA_URIS, uris)
                        putStringArrayListExtra(ShareTransformActivity.EXTRA_MIME_TYPES_LIST, mimes)
                        putStringArrayListExtra(ShareTransformActivity.EXTRA_NAMES_LIST, names)
                        putExtra(ShareTransformActivity.EXTRA_ALREADY_RESIZED, isResized)
                    }
                    val pi = PendingIntent.getActivity(
                        context,
                        1001,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    ChooserAction.Builder(
                        Icon.createWithResource(context, R.drawable.ic_share_hide_location),
                        "Hide location",
                        pi
                    ).build()
                }
                ShareCustomActionKind.SMALLER_SIZE -> {
                    val intent = Intent(context, ShareTransformActivity::class.java).apply {
                        action = ShareTransformActivity.ACTION_RESIZE_IMAGES
                        putParcelableArrayListExtra(ShareTransformActivity.EXTRA_URIS, uris)
                        putStringArrayListExtra(ShareTransformActivity.EXTRA_MIME_TYPES_LIST, mimes)
                        putStringArrayListExtra(ShareTransformActivity.EXTRA_NAMES_LIST, names)
                        putExtra(ShareTransformActivity.EXTRA_ALREADY_STRIPPED, isLocationHidden)
                    }
                    val pi = PendingIntent.getActivity(
                        context,
                        1003,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    ChooserAction.Builder(
                        Icon.createWithResource(context, R.drawable.ic_share_resize),
                        "Smaller size",
                        pi
                    ).build()
                }
                ShareCustomActionKind.COPY -> {
                    val intent = Intent(context, ShareActionReceiver::class.java).apply {
                        action = ShareActionReceiver.ACTION_COPY_MEDIA
                        putParcelableArrayListExtra(ShareActionReceiver.EXTRA_URIS, uris)
                    }
                    val pi = PendingIntent.getBroadcast(
                        context,
                        1004,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    ChooserAction.Builder(
                        Icon.createWithResource(context, R.drawable.ic_share_copy),
                        "Copy",
                        pi
                    ).build()
                }
            }
        }.toTypedArray()
    }

    internal fun formatReadableBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${(bytes / 1024.0).toInt().coerceAtLeast(1)} KB"
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    internal fun buildChooserTitle(
        itemCount: Int,
        firstDisplayName: String,
        totalBytes: Long,
        isLocationHidden: Boolean,
        isResized: Boolean
    ): String {
        val label = if (itemCount == 1) {
            firstDisplayName.ifBlank { "1 item" }
        } else {
            "$itemCount items"
        }
        val sizePart = formatReadableBytes(totalBytes)
        val baseTitle = if (sizePart.isNotEmpty()) "$label • $sizePart" else label
        return when {
            isResized -> "Smaller • $baseTitle"
            isLocationHidden -> "Location hidden • $baseTitle"
            else -> baseTitle
        }
    }

    suspend fun stripLocationMetadata(
        context: Context,
        entries: List<ShareMediaEntry>
    ): List<ShareMediaEntry> = withContext(Dispatchers.IO) {
        val outDir = prepareCleanDirectory(context)
        entries.mapIndexed { index, entry ->
            val mime = entry.mimeType.ifBlank { context.contentResolver.getType(entry.uri).orEmpty() }
            if (mime.startsWith("video/", ignoreCase = true)) {
                return@mapIndexed entry
            }
            stripSingleImageExif(context, entry, mime, outDir, index) ?: entry
        }
    }

    suspend fun resizeImagesForSharing(
        context: Context,
        entries: List<ShareMediaEntry>,
        stripLocationIfNotResized: Boolean = false
    ): List<ShareMediaEntry> = withContext(Dispatchers.IO) {
        val outDir = prepareCleanDirectory(context)
        entries.mapIndexed { index, entry ->
            val mime = entry.mimeType.ifBlank { context.contentResolver.getType(entry.uri).orEmpty() }
            if (mime.startsWith("video/", ignoreCase = true)) {
                return@mapIndexed entry
            }
            resizeSingleImage(context, entry, mime, outDir, index, stripLocationIfNotResized) ?: entry
        }
    }

    private fun prepareCleanDirectory(context: Context): File {
        val dir = File(context.cacheDir, SHARE_PREPARED_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - STALE_CACHE_MS
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) {
                file.delete()
            }
        }
        return dir
    }

    private fun stripSingleImageExif(
        context: Context,
        entry: ShareMediaEntry,
        mime: String,
        outDir: File,
        index: Int
    ): ShareMediaEntry? {
        val ext = guessExtension(mime, entry.displayName)
        val safeBase = sanitizeBaseName(entry.displayName, index)
        val destFile = File(outDir, "${System.currentTimeMillis()}_${index}_${safeBase}_noloc.$ext")

        return try {
            context.contentResolver.openInputStream(entry.uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            try {
                val exif = ExifInterface(destFile)
                for (tag in SENSITIVE_EXIF_TAGS) {
                    exif.setAttribute(tag, null)
                }
                exif.saveAttributes()
                val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
                entry.copy(uri = contentUri, mimeType = mime, sizeBytes = destFile.length())
            } catch (_: Exception) {
                // Formats like HEIC/RAW where ExifInterface cannot rewrite in-place:
                // cleanly re-encode upright bitmap to JPEG without any EXIF metadata.
                destFile.delete()
                reencodeWithoutMetadata(context, entry, outDir, index, maxDim = null, quality = 95)
            }
        } catch (_: Exception) {
            destFile.delete()
            null
        }
    }

    private fun resizeSingleImage(
        context: Context,
        entry: ShareMediaEntry,
        mime: String,
        outDir: File,
        index: Int,
        stripLocationIfNotResized: Boolean
    ): ShareMediaEntry? {
        val originalBytes = if (entry.sizeBytes > 0L) {
            entry.sizeBytes
        } else {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(entry.uri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)
        }

        val medium = reencodeWithoutMetadata(
            context = context,
            entry = entry,
            outDir = outDir,
            index = index,
            maxDim = RESIZED_MAX_DIM_PX,
            quality = 82
        )
        if (medium != null && (originalBytes <= 0L || medium.sizeBytes < originalBytes)) {
            return medium
        }
        medium?.uri?.lastPathSegment?.let { File(outDir, it).delete() }

        val lighter = reencodeWithoutMetadata(
            context = context,
            entry = entry,
            outDir = outDir,
            index = index,
            maxDim = RESIZED_MAX_DIM_PX,
            quality = 62
        )
        if (lighter != null && (originalBytes <= 0L || lighter.sizeBytes < originalBytes)) {
            return lighter
        }
        lighter?.uri?.lastPathSegment?.let { File(outDir, it).delete() }

        // Already smaller than any re-encode; preserve original unless Hide Location requires stripping
        return if (stripLocationIfNotResized) {
            stripSingleImageExif(context, entry, mime, outDir, index) ?: entry
        } else {
            entry
        }
    }

    private fun reencodeWithoutMetadata(
        context: Context,
        entry: ShareMediaEntry,
        outDir: File,
        index: Int,
        maxDim: Int?,
        quality: Int
    ): ShareMediaEntry? {
        var bitmap: Bitmap? = null
        val safeBase = sanitizeBaseName(entry.displayName, index)
        val destFile = File(outDir, "${System.currentTimeMillis()}_${index}_${safeBase}.jpg")
        return try {
            bitmap = decodeUprightBitmap(context.contentResolver, entry.uri, maxDim) ?: return null
            FileOutputStream(destFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
            val newName = if (entry.displayName.isNotBlank()) {
                entry.displayName.substringBeforeLast('.') + ".jpg"
            } else {
                ""
            }
            entry.copy(
                uri = contentUri,
                mimeType = "image/jpeg",
                displayName = newName,
                sizeBytes = destFile.length()
            )
        } catch (_: Exception) {
            destFile.delete()
            null
        } finally {
            try {
                if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeUprightBitmap(
        resolver: ContentResolver,
        uri: Uri,
        maxDim: Int?
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(resolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    if (maxDim != null) {
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxDim || h > maxDim) {
                            val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                            decoder.setTargetSize(
                                (w * scale).toInt().coerceAtLeast(1),
                                (h * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sampleSize = 1
        if (maxDim != null && bounds.outWidth > 0 && bounds.outHeight > 0) {
            while ((bounds.outWidth / sampleSize) > maxDim || (bounds.outHeight / sampleSize) > maxDim) {
                sampleSize *= 2
            }
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null

        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        return applyExifOrientation(raw, orientation)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun guessExtension(mime: String, displayName: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName in setOf("jpg", "jpeg", "png", "webp", "heic", "heif")) return fromName
        return when (mime.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            else -> "jpg"
        }
    }

    private fun sanitizeBaseName(displayName: String, index: Int): String {
        val raw = displayName.substringBeforeLast('.', "photo_$index")
        val cleaned = raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32)
        return cleaned.ifBlank { "photo_$index" }
    }
}
