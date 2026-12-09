package com.prantiux.pixelgallery.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.prantiux.pixelgallery.BuildConfig
import com.prantiux.pixelgallery.data.AppLockCoordinator
import com.prantiux.pixelgallery.ui.screens.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = ""
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAsset> = emptyList()
)

sealed interface UpdateResult {
    data class NewUpdate(val release: GitHubRelease) : UpdateResult
    data object NoUpdate : UpdateResult
    data object NoReleasesYet : UpdateResult
    data class Error(val message: String) : UpdateResult
}

data class ApkDownloadProgress(
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val fraction: Float
)

class GitHubUpdateManager(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun checkForUpdates(): UpdateResult = withContext(Dispatchers.IO) {
        try {
            val response = httpGet(LATEST_RELEASE_URL)
            when (response.code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = response.body
                    if (body.isNullOrBlank()) {
                        return@withContext UpdateResult.Error("Empty response from GitHub")
                    }
                    val release = json.decodeFromString<GitHubRelease>(body)
                    if (release.draft) {
                        return@withContext UpdateResult.NoUpdate
                    }
                    val currentVersion = runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull().orEmpty().ifBlank { BuildConfig.VERSION_NAME }

                    if (isNewerVersion(release.tagName, currentVersion)) {
                        UpdateResult.NewUpdate(release)
                    } else {
                        UpdateResult.NoUpdate
                    }
                }
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateResult.NoReleasesYet
                HttpURLConnection.HTTP_FORBIDDEN -> UpdateResult.Error("GitHub rate limit reached. Try again later.")
                else -> UpdateResult.Error("GitHub API error (${response.code})")
            }
        } catch (e: Exception) {
            UpdateResult.Error(e.message ?: "Unable to connect to GitHub")
        }
    }

    suspend fun fetchAllReleases(): List<GitHubRelease>? = withContext(Dispatchers.IO) {
        try {
            val response = httpGet(ALL_RELEASES_URL)
            if (response.code == HttpURLConnection.HTTP_OK && !response.body.isNullOrBlank()) {
                json.decodeFromString<List<GitHubRelease>>(response.body)
                    .filter { !it.draft }
            } else if (response.code == HttpURLConnection.HTTP_NOT_FOUND) {
                emptyList()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun downloadApk(
        asset: GitHubAsset,
        onProgress: (ApkDownloadProgress) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> old.delete() }

        val safeFileName = asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "pixel-gallery-update.apk" }
        val destFile = File(updatesDir, safeFileName)

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(asset.downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/octet-stream")
            }

            if (connection.responseCode !in 200..299) {
                return@withContext null
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: asset.size
            var downloaded = 0L
            var lastReportedPct = -1

            connection.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val fraction = if (totalBytes > 0L) {
                            (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val pct = (fraction * 100f).toInt()
                        if (pct != lastReportedPct || downloaded == totalBytes) {
                            lastReportedPct = pct
                            onProgress(ApkDownloadProgress(downloaded, totalBytes, fraction))
                        }
                    }
                    output.flush()
                }
            }

            if (destFile.exists() && destFile.length() > 0L) destFile else null
        } catch (e: Exception) {
            destFile.delete()
            null
        } finally {
            connection?.disconnect()
        }
    }

    private data class HttpTextResponse(val code: Int, val body: String?)

    private fun httpGet(urlString: String): HttpTextResponse {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }
            HttpTextResponse(code, body)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val REPO_OWNER = "himaanshuuyadav"
        const val REPO_NAME = "Pixel-Gallery"
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val ALL_RELEASES_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=20"
        const val RELEASES_HTML_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        private const val UPDATES_CACHE_DIR = "app_updates"
        private const val USER_AGENT = "PixelGallery-Android-Updater"
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000

        /**
         * Compares semantic version tags (ignoring leading `v`/`V`, build metadata `+...`,
         * and treating stable releases as newer than `-alpha`/`-beta`/`-rc` of the same core version).
         */
        fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
            val latestClean = latestTag.trim().removePrefix("v").removePrefix("V")
            val currentClean = currentVersion.trim().removePrefix("v").removePrefix("V")
            if (latestClean.isBlank()) return false

            val latestBase = latestClean.substringBefore("+").substringBefore("-")
            val currentBase = currentClean.substringBefore("+").substringBefore("-")

            val latestParts = latestBase.split(".").map { it.toIntOrNull() ?: 0 }
            val currentParts = currentBase.split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(latestParts.size, currentParts.size)

            for (i in 0 until maxLen) {
                val l = latestParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }

            val latestIsPre = latestClean.substringBefore("+").contains("-")
            val currentIsPre = currentClean.substringBefore("+").contains("-")
            return !latestIsPre && currentIsPre
        }

        fun pickApkAsset(assets: List<GitHubAsset>): GitHubAsset? {
            val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
            if (apkAssets.isEmpty()) return null
            return apkAssets.firstOrNull { !it.name.contains("debug", ignoreCase = true) }
                ?: apkAssets.first()
        }

        fun canRequestPackageInstalls(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }
        }

        fun openInstallUnknownAppsSettings(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val activity = context.findActivity()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AppLockCoordinator.suppressNextBackgroundLock = true
            return try {
                (activity ?: context).startActivity(intent)
                true
            } catch (_: Exception) {
                AppLockCoordinator.suppressNextBackgroundLock = false
                false
            }
        }

        fun installApk(context: Context, apkFile: File): Boolean {
            if (!apkFile.exists()) return false
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val activity = context.findActivity()
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AppLockCoordinator.suppressNextBackgroundLock = true
            return try {
                (activity ?: context).startActivity(intent)
                true
            } catch (_: Exception) {
                AppLockCoordinator.suppressNextBackgroundLock = false
                false
            }
        }

        fun openUrl(context: Context, url: String): Boolean {
            val activity = context.findActivity()
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AppLockCoordinator.suppressNextBackgroundLock = true
            return try {
                (activity ?: context).startActivity(intent)
                true
            } catch (_: Exception) {
                AppLockCoordinator.suppressNextBackgroundLock = false
                false
            }
        }
    }
}
