package com.prantiux.pixelgallery

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.prantiux.pixelgallery.data.SecureMediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PixelGalleryApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        // Scrub any leftover decrypted playback/legacy share cache files from prior sessions
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            SecureMediaRepository(this@PixelGalleryApplication).clearTempPlaybackCache()
            java.io.File(cacheDir, "secure_share").deleteRecursively()
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
                add(com.prantiux.pixelgallery.image.MediaStoreThumbnailFetcher.Factory(this@PixelGalleryApplication))
                add(com.prantiux.pixelgallery.image.SecureMediaFetcher.Factory(this@PixelGalleryApplication))
            }
            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(250L * 1024 * 1024)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }
}
