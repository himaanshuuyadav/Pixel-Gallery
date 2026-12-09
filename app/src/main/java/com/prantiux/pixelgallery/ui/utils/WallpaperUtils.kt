package com.prantiux.pixelgallery.ui.utils

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.core.content.FileProvider
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.ui.screens.findActivity
import java.io.File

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
     * Official system wallpaper picker packages ordered by preference.
     * Ensures Pixel's "Wallpaper & style" (`com.google.android.apps.wallpaper`) and AOSP/OEM
     * pickers are launched directly instead of falling into a chooser or third-party gallery.
     */
    private val PREFERRED_SYSTEM_WALLPAPER_PACKAGES = listOf(
        "com.google.android.apps.wallpaper",
        "com.android.wallpaper",
        "com.android.wallpapercropper",
        "com.samsung.android.app.dressroom",
        "com.sec.android.app.wallpapercropper"
    )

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
