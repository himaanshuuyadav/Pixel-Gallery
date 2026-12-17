package com.prantiux.pixelgallery.image

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class MediaThumbnailRequest(
    val uri: Uri,
    val isVideo: Boolean
)

class MediaStoreThumbnailFetcher(
    private val data: MediaThumbnailRequest,
    private val options: Options,
    private val context: Context
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        return withContext(Dispatchers.IO) {
            val width = options.size.width.let { if (it is coil.size.Dimension.Pixels) it.px else 384 }.coerceAtLeast(64)
            val height = options.size.height.let { if (it is coil.size.Dimension.Pixels) it.px else 384 }.coerceAtLeast(64)

            val bitmap = suspendCancellableCoroutine { cont ->
                val cancellationSignal = CancellationSignal()
                cont.invokeOnCancellation {
                    cancellationSignal.cancel()
                }
                try {
                    val bmp = try {
                        context.contentResolver.loadThumbnail(
                            data.uri,
                            Size(width, height),
                            cancellationSignal
                        )
                    } catch (loadErr: Exception) {
                        if (!data.isVideo && !cancellationSignal.isCanceled) {
                            val source = ImageDecoder.createSource(context.contentResolver, data.uri)
                            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                                val srcW = info.size.width.coerceAtLeast(1)
                                val srcH = info.size.height.coerceAtLeast(1)
                                val scale = minOf(width.toFloat() / srcW, height.toFloat() / srcH).coerceAtMost(1f)
                                decoder.setTargetSize(
                                    (srcW * scale).toInt().coerceAtLeast(1),
                                    (srcH * scale).toInt().coerceAtLeast(1)
                                )
                            }
                        } else {
                            throw loadErr
                        }
                    }
                    if (cont.isActive) {
                        cont.resume(bmp)
                    } else if (!bmp.isRecycled) {
                        bmp.recycle()
                    }
                } catch (e: Exception) {
                    if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }
            }

            DrawableResult(
                drawable = BitmapDrawable(context.resources, bitmap),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<MediaThumbnailRequest> {
        override fun create(
            data: MediaThumbnailRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher {
            return MediaStoreThumbnailFetcher(data, options, context)
        }
    }
}
