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
import okio.Buffer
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

                val decryptedBytes = SecureVaultCrypto.readFullyAndVerifyGcm(
                    secureMediaRepository.getDecryptedStream(file, pin)
                )
                val buffer = Buffer().write(decryptedBytes)
                decryptedBytes.fill(0)

                SourceResult(
                    source = coil.decode.ImageSource(
                        source = buffer,
                        context = options.context
                    ),
                    mimeType = null,
                    dataSource = DataSource.DISK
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
        // Use an application-scoped context for the repository instance if possible,
        // or just pass it in. For simplicity, we initialize one here. Note: currentSessionPin
        // will be on a different instance if we do this! We need a singleton or pass the instance.
        
        // Wait, SecureMediaRepository is used per-ViewModel usually, but here we need the same instance 
        // to share currentSessionPin. We should probably use a singleton for currentSessionPin, 
        // or register the Factory with a shared repository instance.
        
        override fun create(
            data: Uri,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher? {
            // Only handle "secure://" scheme URIs
            if (data.scheme != "secure") return null
            // For now, we will create a new repository instance, but it means we need a static currentSessionPin
            val repository = SecureMediaRepository(context)
            return SecureMediaFetcher(data, options, repository)
        }
    }
}
