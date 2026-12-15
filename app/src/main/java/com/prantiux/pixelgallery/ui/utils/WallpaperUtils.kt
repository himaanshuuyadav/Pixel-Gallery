package com.prantiux.pixelgallery.ui.utils

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.ui.screens.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class ExternalWallpaperApp(
    val resolveInfo: ResolveInfo,
    val action: String
)

internal data class WallpaperCandidateMeta(
    val packageName: String,
    val action: String,
    val isSystemApp: Boolean
)

object WallpaperUtils {

    internal const val ACTION_CROP_AND_SET_WALLPAPER = "android.service.wallpaper.CROP_AND_SET_WALLPAPER"

    /**
     * Modern "Wallpaper & style" apps that provide a native Home/Lock preview UX.
     */
    private val MODERN_SYSTEM_WALLPAPER_PACKAGES = listOf(
        "com.google.android.apps.wallpaper",
        "com.android.wallpaper",
        "com.samsung.android.app.dressroom"
    )

    private val LEGACY_SYSTEM_WALLPAPER_PACKAGES = listOf(
        "com.android.wallpapercropper",
        "com.sec.android.app.wallpapercropper"
    )

    /**
     * Official system wallpaper picker packages ordered by preference.
     * Modern "Wallpaper & style" packages always take priority over legacy bitmap croppers.
     */
    private val PREFERRED_SYSTEM_WALLPAPER_PACKAGES =
        MODERN_SYSTEM_WALLPAPER_PACKAGES + LEGACY_SYSTEM_WALLPAPER_PACKAGES

    private val MODERN_SYSTEM_WALLPAPER_SET = MODERN_SYSTEM_WALLPAPER_PACKAGES.toSet()

    private val DEPRIORITIZED_GALLERY_PACKAGES = setOf(
        "com.google.android.apps.photos"
    )

    /**
     * Converts `file://` URIs into a FileProvider `content://` URI so external wallpaper
     * activities never fail with FileUriExposedException or permission rejections.
     */
    fun prepareShareableWallpaperUri(context: Context, uri: Uri): Uri {
        if (!uri.scheme.equals("file", ignoreCase = true)) return uri
        val sourcePath = uri.path ?: return uri
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists() || !sourceFile.isFile) return uri

        val shareDir = File(context.cacheDir, "wallpaper_share").apply { mkdirs() }
        shareDir.listFiles()?.forEach { oldFile ->
            if (System.currentTimeMillis() - oldFile.lastModified() > 60 * 60 * 1000L) {
                oldFile.delete()
            }
        }
        val destFile = File(shareDir, sourceFile.name)
        sourceFile.copyTo(destFile, overwrite = true)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
    }

    /**
     * Launches a modern OEM "Wallpaper & style" picker (e.g. Pixel's Wallpaper & style) directly.
     * Returns false on devices where only legacy croppers (such as `wallpapercropper`) match,
     * allowing Pixel Gallery to present its M3 Expressive Wallpaper Preview Sheet instead.
     */
    fun tryLaunchModernSystemWallpaper(
        context: Context,
        uri: Uri,
        mimeType: String
    ): Boolean {
        val shareableUri = prepareShareableWallpaperUri(context, uri)
        val resolvedMime = mimeType.ifBlank {
            context.contentResolver.getType(shareableUri) ?: "image/*"
        }
        val candidates = getWallpaperCapableApps(context, shareableUri, resolvedMime)
        val metas = candidates.map { candidate ->
            val pkg = candidate.resolveInfo.activityInfo?.packageName.orEmpty()
            val appInfo = candidate.resolveInfo.activityInfo?.applicationInfo
            val isSystem = appInfo != null && (
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                )
            WallpaperCandidateMeta(
                packageName = pkg,
                action = candidate.action,
                isSystemApp = isSystem
            )
        }

        val modernIdx = selectModernSystemPackageIndex(metas)
        if (modernIdx >= 0 && launchExternalWallpaperApp(context, candidates[modernIdx], shareableUri, resolvedMime)) {
            return true
        }

        val cropIntent = try {
            WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(shareableUri).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            null
        }
        if (cropIntent != null) {
            val resolved = context.packageManager.resolveActivity(cropIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?: context.packageManager.resolveActivity(cropIntent, 0)
            val resolvedPkg = resolved?.activityInfo?.packageName
            if (resolvedPkg != null &&
                resolvedPkg in MODERN_SYSTEM_WALLPAPER_SET &&
                launchActivitySuppressingAppLock(context, cropIntent)
            ) {
                return true
            }
        }

        return false
    }

    internal fun selectModernSystemPackageIndex(candidates: List<WallpaperCandidateMeta>): Int {
        for (modernPkg in MODERN_SYSTEM_WALLPAPER_PACKAGES) {
            val cropIdx = candidates.indexOfFirst {
                it.packageName == modernPkg && it.action == ACTION_CROP_AND_SET_WALLPAPER
            }
            if (cropIdx >= 0) return cropIdx
            val anyIdx = candidates.indexOfFirst { it.packageName == modernPkg }
            if (anyIdx >= 0) return anyIdx
        }
        return -1
    }

    /**
     * Applies the user-framed wallpaper bitmap to Home, Lock, or Both screens via WallpaperManager.
     */
    suspend fun applyFramedWallpaper(
        context: Context,
        uri: Uri,
        targetFlags: Int,
        panNormalizedX: Float,
        panNormalizedY: Float,
        zoomScale: Float,
        viewportAspectRatio: Float
    ): Boolean = withContext(Dispatchers.IO) {
        var sourceBitmap: Bitmap? = null
        var croppedBitmap: Bitmap? = null
        var finalBitmap: Bitmap? = null
        try {
            val displayMetrics = context.resources.displayMetrics
            val targetWidth = displayMetrics.widthPixels.coerceAtLeast(720)
            val targetHeight = displayMetrics.heightPixels.coerceAtLeast(1280)

            sourceBitmap = decodeOrientedBitmap(context, uri, maxDim = maxOf(targetWidth, targetHeight) * 2)
                ?: return@withContext false

            val imgW = sourceBitmap.width.toFloat()
            val imgH = sourceBitmap.height.toFloat()
            if (imgW <= 0f || imgH <= 0f) return@withContext false

            val safeAspect = viewportAspectRatio.coerceIn(0.25f, 2f)
            val imgAspect = imgW / imgH

            // Base crop size covering the viewport before extra zoom
            val baseCropW: Float
            val baseCropH: Float
            if (imgAspect > safeAspect) {
                baseCropH = imgH
                baseCropW = imgH * safeAspect
            } else {
                baseCropW = imgW
                baseCropH = imgW / safeAspect
            }

            val safeZoom = zoomScale.coerceIn(1f, 5f)
            val cropW = (baseCropW / safeZoom).coerceIn(1f, imgW)
            val cropH = (baseCropH / safeZoom).coerceIn(1f, imgH)

            val maxShiftX = ((imgW - cropW) / 2f).coerceAtLeast(0f)
            val maxShiftY = ((imgH - cropH) / 2f).coerceAtLeast(0f)
            val centerX = (imgW / 2f) - panNormalizedX.coerceIn(-1f, 1f) * maxShiftX
            val centerY = (imgH / 2f) - panNormalizedY.coerceIn(-1f, 1f) * maxShiftY

            val left = (centerX - cropW / 2f).roundToInt().coerceIn(0, (imgW - cropW).roundToInt().coerceAtLeast(0))
            val top = (centerY - cropH / 2f).roundToInt().coerceIn(0, (imgH - cropH).roundToInt().coerceAtLeast(0))
            val widthInt = cropW.roundToInt().coerceIn(1, sourceBitmap.width - left)
            val heightInt = cropH.roundToInt().coerceIn(1, sourceBitmap.height - top)

            croppedBitmap = Bitmap.createBitmap(sourceBitmap, left, top, widthInt, heightInt)
            finalBitmap = if (croppedBitmap.width != targetWidth || croppedBitmap.height != targetHeight) {
                Bitmap.createScaledBitmap(croppedBitmap, targetWidth, targetHeight, true)
            } else {
                croppedBitmap
            }

            WallpaperManager.getInstance(context).setBitmap(finalBitmap, null, true, targetFlags)
            true
        } catch (e: Exception) {
            android.util.Log.e("WallpaperUtils", "Failed to apply wallpaper", e)
            false
        } finally {
            if (finalBitmap != null && finalBitmap !== croppedBitmap && finalBitmap !== sourceBitmap) {
                finalBitmap.recycle()
            }
            if (croppedBitmap != null && croppedBitmap !== sourceBitmap) {
                croppedBitmap.recycle()
            }
            if (sourceBitmap != null && !sourceBitmap.isRecycled) {
                sourceBitmap.recycle()
            }
        }
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > maxDim && maxDim > 0) {
                        val scale = maxDim.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsBounds)
                }
                var sampleSize = 1
                while ((optsBounds.outWidth / sampleSize) > maxDim || (optsBounds.outHeight / sampleSize) > maxDim) {
                    sampleSize *= 2
                }
                val optsDecode = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsDecode)
                } ?: return null

                val orientation = context.contentResolver.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val matrix = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                }
                if (matrix.isIdentity) raw else {
                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                    if (rotated !== raw) raw.recycle()
                    rotated
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Directly launches the device's official system wallpaper UI (e.g. Pixel "Wallpaper & style"
     * on Pixel OS, or the OEM system wallpaper cropper elsewhere) with no chooser/bottom sheet.
     */
    fun tryLaunchOfficialSystemWallpaper(
        context: Context,
        uri: Uri,
        mimeType: String
    ): Boolean {
        val shareableUri = prepareShareableWallpaperUri(context, uri)
        val resolvedMime = mimeType.ifBlank {
            context.contentResolver.getType(shareableUri) ?: "image/*"
        }
        val candidates = getWallpaperCapableApps(context, shareableUri, resolvedMime)
        val metas = candidates.map { candidate ->
            val appInfo = candidate.resolveInfo.activityInfo?.applicationInfo
            val isSystem = appInfo != null && (
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                )
            WallpaperCandidateMeta(
                packageName = candidate.resolveInfo.activityInfo?.packageName.orEmpty(),
                action = candidate.action,
                isSystemApp = isSystem
            )
        }

        // 1. Known official system wallpaper pickers (Pixel "Wallpaper & style", AOSP, One UI).
        val preferredIndex = selectPreferredSystemPackageIndex(metas)
        if (preferredIndex >= 0 && launchExternalWallpaperApp(context, candidates[preferredIndex], shareableUri, resolvedMime)) {
            return true
        }

        // 2. Android framework official crop-and-set wallpaper intent (without Intent.createChooser).
        val wallpaperManager = WallpaperManager.getInstance(context)
        val cropIntent = try {
            wallpaperManager.getCropAndSetWallpaperIntent(shareableUri).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            null
        }
        if (cropIntent != null) {
            val resolved = context.packageManager.resolveActivity(cropIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?: context.packageManager.resolveActivity(cropIntent, 0)
            val resolvedPkg = resolved?.activityInfo?.packageName
            val isDeprioritized = resolvedPkg != null && resolvedPkg in DEPRIORITIZED_GALLERY_PACKAGES
            val hasAlternativeSystemApp = selectFallbackSystemAppIndex(metas) >= 0
            if (resolvedPkg != null &&
                resolvedPkg != context.packageName &&
                !(isDeprioritized && hasAlternativeSystemApp) &&
                launchActivitySuppressingAppLock(context, cropIntent)
            ) {
                return true
            }
        }

        // 3. Any other pre-installed system wallpaper handler (excluding generic photo apps unless sole option).
        val systemFallbackIndex = selectFallbackSystemAppIndex(metas)
        if (systemFallbackIndex >= 0 && launchExternalWallpaperApp(context, candidates[systemFallbackIndex], shareableUri, resolvedMime)) {
            return true
        }

        // 4. Single capable app fallback.
        if (candidates.size == 1 && launchExternalWallpaperApp(context, candidates.first(), shareableUri, resolvedMime)) {
            return true
        }

        return false
    }

    internal fun selectPreferredSystemPackageIndex(candidates: List<WallpaperCandidateMeta>): Int {
        for (preferredPkg in PREFERRED_SYSTEM_WALLPAPER_PACKAGES) {
            val cropIdx = candidates.indexOfFirst {
                it.packageName == preferredPkg && it.action == ACTION_CROP_AND_SET_WALLPAPER
            }
            if (cropIdx >= 0) return cropIdx
            val anyIdx = candidates.indexOfFirst { it.packageName == preferredPkg }
            if (anyIdx >= 0) return anyIdx
        }
        return -1
    }

    internal fun selectFallbackSystemAppIndex(candidates: List<WallpaperCandidateMeta>): Int {
        val cropSystemIdx = candidates.indexOfFirst {
            it.isSystemApp &&
                it.packageName !in DEPRIORITIZED_GALLERY_PACKAGES &&
                it.action == ACTION_CROP_AND_SET_WALLPAPER
        }
        if (cropSystemIdx >= 0) return cropSystemIdx

        return candidates.indexOfFirst {
            it.isSystemApp && it.packageName !in DEPRIORITIZED_GALLERY_PACKAGES
        }
    }

    fun getWallpaperCapableApps(
        context: Context,
        uri: Uri,
        mimeType: String
    ): List<ExternalWallpaperApp> {
        val resolvedMime = mimeType.ifBlank { "image/*" }
        val shareableUri = prepareShareableWallpaperUri(context, uri)
        val pm = context.packageManager

        val cropIntent = Intent(ACTION_CROP_AND_SET_WALLPAPER).apply {
            setDataAndType(shareableUri, resolvedMime)
        }
        val cropGenericIntent = Intent(ACTION_CROP_AND_SET_WALLPAPER).apply {
            setDataAndType(shareableUri, "image/*")
        }
        val attachDataIntent = Intent(Intent.ACTION_ATTACH_DATA).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(shareableUri, resolvedMime)
        }
        val attachGenericIntent = Intent(Intent.ACTION_ATTACH_DATA).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(shareableUri, "image/*")
        }

        val candidates = buildList {
            runCatching { pm.queryIntentActivities(cropIntent, 0) }.getOrNull()?.forEach { info ->
                add(ExternalWallpaperApp(info, ACTION_CROP_AND_SET_WALLPAPER))
            }
            runCatching { pm.queryIntentActivities(cropGenericIntent, 0) }.getOrNull()?.forEach { info ->
                add(ExternalWallpaperApp(info, ACTION_CROP_AND_SET_WALLPAPER))
            }
            runCatching { pm.queryIntentActivities(attachDataIntent, 0) }.getOrNull()?.forEach { info ->
                add(ExternalWallpaperApp(info, Intent.ACTION_ATTACH_DATA))
            }
            runCatching { pm.queryIntentActivities(attachGenericIntent, 0) }.getOrNull()?.forEach { info ->
                add(ExternalWallpaperApp(info, Intent.ACTION_ATTACH_DATA))
            }
        }

        return candidates
            .filter { it.resolveInfo.activityInfo?.packageName != context.packageName }
            .distinctBy {
                val pkg = it.resolveInfo.activityInfo?.packageName ?: it.resolveInfo.toString()
                "$pkg:${it.action}"
            }
    }

    fun launchExternalWallpaperApp(
        context: Context,
        app: ExternalWallpaperApp,
        uri: Uri,
        mimeType: String
    ): Boolean {
        val resolvedMime = mimeType.ifBlank { "image/*" }
        val shareableUri = prepareShareableWallpaperUri(context, uri)
        val pkg = app.resolveInfo.activityInfo?.packageName ?: return false
        val cls = app.resolveInfo.activityInfo?.name

        val intent = Intent(app.action).apply {
            if (app.action == Intent.ACTION_ATTACH_DATA) {
                addCategory(Intent.CATEGORY_DEFAULT)
                putExtra("mimeType", resolvedMime)
            }
            setDataAndType(shareableUri, resolvedMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!cls.isNullOrBlank()) {
                component = ComponentName(pkg, cls)
            } else {
                setPackage(pkg)
            }
        }
        return launchActivitySuppressingAppLock(context, intent)
    }

    fun launchWallpaperChooserFallback(
        context: Context,
        uri: Uri,
        mimeType: String
    ): Boolean {
        val resolvedMime = mimeType.ifBlank { "image/*" }
        val shareableUri = prepareShareableWallpaperUri(context, uri)
        val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(shareableUri, resolvedMime)
            putExtra("mimeType", resolvedMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Set as wallpaper")
        return launchActivitySuppressingAppLock(context, chooser)
    }

    private fun launchActivitySuppressingAppLock(context: Context, intent: Intent): Boolean {
        val activity = context.findActivity()
        val launcherContext = activity ?: context
        if (activity == null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        AppLockCoordinator.suppressNextBackgroundLock = true
        return try {
            launcherContext.startActivity(intent)
            true
        } catch (_: Exception) {
            AppLockCoordinator.suppressNextBackgroundLock = false
            false
        }
    }
}
