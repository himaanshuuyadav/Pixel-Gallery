package com.prantiux.pixelgallery.image

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import com.prantiux.pixelgallery.data.SecureMediaRepository
import com.prantiux.pixelgallery.data.SecureVaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.File

class SecureMediaFetcher(
    private val uri: Uri,
    private val options: Options,
    private val secureMediaRepository: SecureMediaRepository
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        return withContext(Dispatchers.IO) {
            val pin = SecureMediaRepository.getSessionPin()
            try {
                // The URI looks like secure:///path/to/encrypted_file
                val filePath = uri.path ?: return@withContext null
                val file = File(filePath)
                if (!file.exists()) return@withContext null
                // Guard against OOM when large encrypted videos are requested by Coil
                if (file.length() > MAX_SECURE_PREVIEW_BYTES) return@withContext null

                val decryptedBytes = SecureVaultCrypto.readFullyAndVerifyGcm(
                    secureMediaRepository.getDecryptedStream(file, pin)
                )
                val bufferedSource = ByteArrayInputStream(decryptedBytes).source().buffer()

                SourceResult(
                    source = coil.decode.ImageSource(
                        source = bufferedSource,
                        context = options.context
                    ),
                    mimeType = null,
                    dataSource = DataSource.MEMORY
                )
            } catch (e: Exception) {
                e.printStackTrace()
                throw e
            } finally {
                SecureVaultCrypto.zeroChars(pin)
            }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        private val sharedRepository by lazy {
            SecureMediaRepository(context.applicationContext)
        }

        override fun create(
            data: Uri,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher? {
            // Only handle "secure://" scheme URIs
            if (data.scheme != "secure") return null
            return SecureMediaFetcher(data, options, sharedRepository)
        }
    }

    companion object {
        private const val MAX_SECURE_PREVIEW_BYTES = 25L * 1024L * 1024L
    }
}
