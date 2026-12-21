package com.prantiux.pixelgallery.media

import android.content.Context
import android.graphics.Bitmap
import android.location.Address
import android.location.Geocoder
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import androidx.palette.graphics.Palette
import com.prantiux.pixelgallery.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

data class MediaRichDetails(
    val formatBadge: String,
    val aspectRatioLabel: String? = null,
    val capabilityTags: List<String> = emptyList(),
    // Photo EXIF
    val cameraMakeModel: String? = null,
    val lensModel: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val focalLength: String? = null,
    val focalLength35mm: String? = null,
    val iso: String? = null,
    val exposureBias: String? = null,
    val flashLabel: String? = null,
    val whiteBalance: String? = null,
    val colorSpace: String? = null,
    val offsetTime: String? = null,
    val exposureProgram: String? = null,
    val meteringMode: String? = null,
    val artist: String? = null,
    val copyright: String? = null,
    val paletteColors: List<Int> = emptyList(),
    // Video specs
    val durationLabel: String? = null,
    val fpsLabel: String? = null,
    val bitrateLabel: String? = null,
    val videoCodec: String? = null,
    val audioSummary: String? = null,
    val hdrFormat: String? = null,
    // Location
    val latLong: Pair<Double, Double>? = null,
    val altitudeMeters: Double? = null,
    val resolvedPlaceName: String? = null
)

data class PlaceSuggestion(
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double
)

data class SlippyMapGridSpec(
    val zoom: Int,
    val tileUrls: List<String>, // Row-major 2x2: [topLeft, topRight, bottomLeft, bottomRight]
    val pinNormX: Float,      // Normalized X inside the 2x2 square [0.25..0.75]
    val pinNormY: Float       // Normalized Y inside the 2x2 square [0.25..0.75]
)

object MediaDetailsExtractor {
    private val detailsCache = LruCache<String, MediaRichDetails>(64)
    private val geocodeCache = LruCache<String, String>(128)

    private fun cacheKey(item: MediaItem): String =
        "${item.id}_${item.size}_${item.dateAdded}_${item.displayName}"

    fun getCached(item: MediaItem): MediaRichDetails? {
        if (item.uri.scheme == "secure") return null
        return detailsCache.get(cacheKey(item))
    }

    fun invalidate(itemId: Long) {
        val snapshot = detailsCache.snapshot()
        val prefix = "${itemId}_"
        snapshot.keys.forEach { key ->
            if (key.startsWith(prefix)) {
                detailsCache.remove(key)
            }
        }
    }

    suspend fun extractDetails(
        context: Context,
        item: MediaItem,
        preloadedCapabilities: PhotoCapabilities? = null
    ): MediaRichDetails {
        val isSecure = item.uri.scheme == "secure"
        val key = cacheKey(item)
        if (!isSecure) {
            detailsCache.get(key)?.let { cached ->
                // Return cached immediately; if online place name wasn't resolved earlier, try now if GPS exists
                if (cached.latLong != null && cached.resolvedPlaceName == null) {
                    val resolved = resolveLocationName(context, cached.latLong.first, cached.latLong.second)
                    if (resolved != null) {
                        val updated = cached.copy(resolvedPlaceName = resolved)
                        detailsCache.put(key, updated)
                        return updated
                    }
                }
                return cached
            }
        }

        val formatBadge = resolveFormatBadge(item)
        val aspectRatio = computeAspectRatio(item.width, item.height)

        if (isSecure) {
            return MediaRichDetails(
                formatBadge = formatBadge,
                aspectRatioLabel = aspectRatio,
                durationLabel = if (item.isVideo && item.duration > 0L) formatDuration(item.duration) else null
            )
        }

        val extracted = withContext(Dispatchers.IO) {
            val caps = preloadedCapabilities ?: try {
                MediaCapabilitiesDetector.inspectMediaCapabilities(context, item)
            } catch (_: Exception) {
                null
            }
            val tags = buildList {
                if (caps?.isUltraHdr == true) add("Ultra HDR")
                if (caps?.motionVideoFile != null) add("Motion Photo")
                if (caps?.isRaw == true) add("RAW")
                if (caps?.isBurst == true) add("Burst")
                if (caps?.is4k == true) add("4K")
            }

            if (!item.isVideo) {
                extractPhotoDetails(context, item, formatBadge, aspectRatio, tags)
            } else {
                extractVideoDetails(context, item, formatBadge, aspectRatio, tags)
            }
        }

        val finalDetails = if (extracted.latLong != null) {
            val place = resolveLocationName(context, extracted.latLong.first, extracted.latLong.second)
            if (place != null) extracted.copy(resolvedPlaceName = place) else extracted
        } else {
            extracted
        }

        detailsCache.put(key, finalDetails)
        return finalDetails
    }

    suspend fun resolveLocationName(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        val geoKey = String.format(Locale.US, "%.3f,%.3f", latitude, longitude)
        geocodeCache.get(geoKey)?.let { return it }

        if (!Geocoder.isPresent()) return null

        val address = withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<Address?> { cont ->
                        try {
                            geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            })
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
            } catch (_: Exception) {
                null
            }
        } ?: return null

        val formatted = formatAddress(address) ?: return null
        geocodeCache.put(geoKey, formatted)
        return formatted
    }

    suspend fun searchPlaces(
        context: Context,
        query: String,
        maxResults: Int = 5
    ): List<PlaceSuggestion> {
        val trimmed = query.trim()
        if (trimmed.length < 2 || !Geocoder.isPresent()) return emptyList()

        val addresses = withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<List<Address>> { cont ->
                        try {
                            geocoder.getFromLocationName(trimmed, maxResults, object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses)
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(emptyList())
                                }
                            })
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(trimmed, maxResults).orEmpty()
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        return addresses.mapNotNull { addr ->
            if (!addr.hasLatitude() || !addr.hasLongitude()) return@mapNotNull null
            val title = addr.featureName?.takeIf { it.isNotBlank() && it != addr.countryName }
                ?: addr.locality?.takeIf { it.isNotBlank() }
                ?: addr.subAdminArea?.takeIf { it.isNotBlank() }
                ?: addr.adminArea?.takeIf { it.isNotBlank() }
                ?: addr.countryName
                ?: return@mapNotNull null
            val subtitle = listOfNotNull(
                addr.locality?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) },
                addr.adminArea?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) },
                addr.countryName?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) }
            ).distinct().joinToString(", ")
            PlaceSuggestion(
                title = title,
                subtitle = subtitle,
                latitude = addr.latitude,
                longitude = addr.longitude
            )
        }.distinctBy {
            String.format(Locale.US, "%.4f,%.4f", it.latitude, it.longitude)
        }
    }

    fun buildSlippyMapGrid(
        latitude: Double,
        longitude: Double,
        isDarkTheme: Boolean,
        zoom: Int = 15
    ): SlippyMapGridSpec {
        val lat = latitude.coerceIn(-85.0511, 85.0511)
        val lon = ((longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        val n = 2.0.pow(zoom)
        val maxTile = n.toInt() - 1

        val xExact = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(lat)
        val yExact = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

        val tileX = floor(xExact).toInt().coerceIn(0, maxTile)
        val tileY = floor(yExact).toInt().coerceIn(0, maxTile)
        val fracX = (xExact - tileX).toFloat().coerceIn(0f, 0.9999f)
        val fracY = (yExact - tileY).toFloat().coerceIn(0f, 0.9999f)

        val startX = if (fracX < 0.5f) tileX - 1 else tileX
        val startY = (if (fracY < 0.5f) tileY - 1 else tileY).coerceIn(0, (maxTile - 1).coerceAtLeast(0))

        val pinNormX = if (fracX < 0.5f) (1f + fracX) / 2f else fracX / 2f
        val pinNormY = if (startY < tileY) {
            (1f + fracY) / 2f
        } else if (startY == tileY) {
            fracY / 2f
        } else {
            0.5f
        }

        val tileCount = n.toInt()
        val coords = listOf(
            ((startX % tileCount + tileCount) % tileCount) to startY,
            (((startX + 1) % tileCount + tileCount) % tileCount) to startY,
            ((startX % tileCount + tileCount) % tileCount) to (startY + 1).coerceAtMost(maxTile),
            (((startX + 1) % tileCount + tileCount) % tileCount) to (startY + 1).coerceAtMost(maxTile)
        )
        val urls = coords.map { (tx, ty) ->
            "https://tile.openstreetmap.org/$zoom/$tx/$ty.png"
        }

        return SlippyMapGridSpec(
            zoom = zoom,
            tileUrls = urls,
            pinNormX = pinNormX.coerceIn(0.05f, 0.95f),
            pinNormY = pinNormY.coerceIn(0.05f, 0.95f)
        )
    }

    private fun extractPhotoDetails(
        context: Context,
        item: MediaItem,
        formatBadge: String,
        aspectRatio: String?,
        tags: List<String>
    ): MediaRichDetails {
        var device: String? = null
        var lens: String? = null
        var aperture: String? = null
        var shutter: String? = null
        var focal: String? = null
        var focal35: String? = null
        var isoText: String? = null
        var exposureBias: String? = null
        var flashLabel: String? = null
        var whiteBalance: String? = null
        var colorSpace: String? = null
        var offsetTime: String? = null
        var exposureProgram: String? = null
        var meteringMode: String? = null
        var artist: String? = null
        var copyright: String? = null
        var latLng: Pair<Double, Double>? = if (item.latitude != null && item.longitude != null) {
            item.latitude to item.longitude
        } else null
        var altitudeMeters: Double? = null

        try {
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
                device = listOfNotNull(
                    make?.takeIf { it.isNotEmpty() },
                    model?.takeIf { it.isNotEmpty() && (make == null || !it.startsWith(make, ignoreCase = true)) }
                ).joinToString(" ").ifBlank { null }

                lens = exif.getAttribute(ExifInterface.TAG_LENS_MODEL)?.trim()?.takeIf { it.isNotEmpty() }

                val fNumDouble = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                if (fNumDouble > 0.0) {
                    val rounded = (fNumDouble * 100.0).roundToInt() / 100.0
                    aperture = if (rounded % 1.0 == 0.0) "f/${rounded.toInt()}"
                    else "f/${String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')}"
                }

                val exposureSecs = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()
                if (exposureSecs != null && exposureSecs > 0.0) {
                    shutter = if (exposureSecs < 1.0) {
                        "1/${kotlin.math.round(1.0 / exposureSecs).toInt().coerceAtLeast(1)} s"
                    } else {
                        val rounded = (exposureSecs * 10.0).roundToInt() / 10.0
                        if (rounded % 1.0 == 0.0) "${rounded.toInt()} s" else "$rounded s"
                    }
                }

                val fl = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                if (fl > 0.0) {
                    val rounded = (fl * 10.0).roundToInt() / 10.0
                    focal = if (rounded % 1.0 == 0.0) "${rounded.toInt()} mm" else "$rounded mm"
                }

                val fl35 = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, -1)
                if (fl35 > 0) {
                    focal35 = "$fl35 mm eq."
                }

                val rawIso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    ?: exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                if (!rawIso.isNullOrBlank()) {
                    isoText = if (rawIso.startsWith("ISO", ignoreCase = true)) rawIso else "ISO $rawIso"
                }

                if (exif.getAttribute(ExifInterface.TAG_EXPOSURE_BIAS_VALUE) != null) {
                    val ev = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_BIAS_VALUE, 0.0)
                    val evRounded = (ev * 10.0).roundToInt() / 10.0
                    exposureBias = when {
                        abs(evRounded) < 0.05 -> "0.0 EV"
                        evRounded > 0.0 -> "+${String.format(Locale.US, "%.1f", evRounded)} EV"
                        else -> "${String.format(Locale.US, "%.1f", evRounded)} EV"
                    }
                }

                val flashRaw = exif.getAttributeInt(ExifInterface.TAG_FLASH, -1)
                if (flashRaw >= 0) {
                    flashLabel = if ((flashRaw and 0x1) != 0) "Flash fired" else "No flash"
                }

                val wbRaw = exif.getAttributeInt(ExifInterface.TAG_WHITE_BALANCE, -1)
                whiteBalance = when (wbRaw) {
                    ExifInterface.WHITE_BALANCE_AUTO.toInt() -> "Auto WB"
                    ExifInterface.WHITE_BALANCE_MANUAL.toInt() -> "Manual WB"
                    else -> null
                }

                colorSpace = when (exif.getAttributeInt(ExifInterface.TAG_COLOR_SPACE, -1)) {
                    1 -> "sRGB"
                    65535 -> "Wide / P3"
                    else -> null
                }

                exposureProgram = when (exif.getAttributeInt(ExifInterface.TAG_EXPOSURE_PROGRAM, -1)) {
                    1 -> "Manual"
                    2 -> "Program AE"
                    3 -> "Aperture Priority"
                    4 -> "Shutter Priority"
                    5 -> "Creative"
                    6 -> "Action"
                    7 -> "Portrait"
                    8 -> "Landscape"
                    else -> null
                }

                meteringMode = when (exif.getAttributeInt(ExifInterface.TAG_METERING_MODE, -1)) {
                    1 -> "Average"
                    2 -> "Center-weighted"
                    3 -> "Spot"
                    4 -> "Multi-spot"
                    5 -> "Pattern"
                    6 -> "Partial"
                    else -> null
                }

                artist = exif.getAttribute(ExifInterface.TAG_ARTIST)?.trim()?.takeIf { it.isNotEmpty() }
                copyright = exif.getAttribute(ExifInterface.TAG_COPYRIGHT)?.trim()?.takeIf { it.isNotEmpty() }

                offsetTime = (exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_OFFSET_TIME))
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

                exif.latLong?.let { coords ->
                    latLng = coords[0] to coords[1]
                }

                if (exif.getAttribute(ExifInterface.TAG_GPS_ALTITUDE) != null) {
                    val alt = exif.getAltitude(Double.NaN)
                    if (!alt.isNaN() && alt.isFinite()) {
                        altitudeMeters = alt
                    }
                }
            }
        } catch (_: Exception) {
        }

        val paletteColors = extractPaletteColors(context, item)

        return MediaRichDetails(
            formatBadge = formatBadge,
            aspectRatioLabel = aspectRatio,
            capabilityTags = tags,
            cameraMakeModel = device,
            lensModel = lens,
            aperture = aperture,
            shutterSpeed = shutter,
            focalLength = focal,
            focalLength35mm = focal35,
            iso = isoText,
            exposureBias = exposureBias,
            flashLabel = flashLabel,
            whiteBalance = whiteBalance,
            colorSpace = colorSpace,
            offsetTime = offsetTime,
            exposureProgram = exposureProgram,
            meteringMode = meteringMode,
            artist = artist,
            copyright = copyright,
            paletteColors = paletteColors,
            latLong = latLng,
            altitudeMeters = altitudeMeters
        )
    }

    private fun extractPaletteColors(context: Context, item: MediaItem): List<Int> {
        var thumb: Bitmap? = null
        return try {
            thumb = context.contentResolver.loadThumbnail(item.uri, Size(96, 96), null)
            val palette = Palette.from(thumb).maximumColorCount(12).generate()
            listOfNotNull(
                palette.vibrantSwatch?.rgb,
                palette.lightVibrantSwatch?.rgb,
                palette.mutedSwatch?.rgb,
                palette.darkVibrantSwatch?.rgb,
                palette.darkMutedSwatch?.rgb,
                palette.dominantSwatch?.rgb
            ).distinct().take(5)
        } catch (_: Exception) {
            emptyList()
        } finally {
            try {
                if (thumb != null && !thumb.isRecycled) thumb.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun extractVideoDetails(
        context: Context,
        item: MediaItem,
        formatBadge: String,
        aspectRatio: String?,
        tags: List<String>
    ): MediaRichDetails {
        var durationLabel: String? = if (item.duration > 0L) formatDuration(item.duration) else null
        var fpsLabel: String? = null
        var bitrateLabel: String? = null
        var videoCodec: String? = null
        var audioSummary: String? = null
        var hdrFormat: String? = null
        var latLng: Pair<Double, Double>? = if (item.latitude != null && item.longitude != null) {
            item.latitude to item.longitude
        } else null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, item.uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            if (durMs != null && durMs > 0L) {
                durationLabel = formatDuration(durMs)
            }

            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            val computedFps = if (captureFps != null && captureFps > 0f) {
                captureFps
            } else {
                val frames = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                val durationF = durMs?.toFloat()
                if (frames != null && durationF != null && durationF > 0f) (frames * 1000f) / durationF else null
            }
            fpsLabel = computedFps?.takeIf { it in 1f..240f }?.let { "${it.roundToInt()} fps" }

            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            bitrateLabel = bitrateBps?.takeIf { it > 0L }?.let { bps ->
                if (bps >= 1_000_000L) String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
                else "${bps / 1_000L} kbps"
            }

            val rawLoc = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
            if (!rawLoc.isNullOrBlank()) {
                parseIso6709Location(rawLoc)?.let { latLng = it }
            }

            val transfer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()
            hdrFormat = when (transfer) {
                MediaFormat.COLOR_TRANSFER_ST2084 -> "HDR10"
                MediaFormat.COLOR_TRANSFER_HLG -> "HLG HDR"
                else -> null
            }

            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            if (hasAudio.equals("no", ignoreCase = true)) {
                audioSummary = "No audio"
            }

            val mimeFallback = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.substringAfter('/')?.uppercase(Locale.US)
            if (!mimeFallback.isNullOrBlank()) {
                videoCodec = mimeFallback
            }
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        // Inspect exact video & audio tracks via MediaExtractor
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, item.uri, null)
            for (trackIdx in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(trackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoCodec = friendlyCodecName(mime)
                    if (fpsLabel == null && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        val fRate = format.getInteger(MediaFormat.KEY_FRAME_RATE)
                        if (fRate in 1..240) fpsLabel = "$fRate fps"
                    }
                } else if (mime.startsWith("audio/") && audioSummary == null) {
                    val audioCodec = friendlyCodecName(mime)
                    val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        when (format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1"
                            else -> "${format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)} ch"
                        }
                    } else null
                    val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        val sr = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (sr > 0) "${String.format(Locale.US, "%.1f", sr / 1000.0).trimEnd('0').trimEnd('.')} kHz" else null
                    } else null
                    audioSummary = listOfNotNull(audioCodec, channels, sampleRate).joinToString(" • ")
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }

        val combinedTags = buildList {
            addAll(tags)
            if (hdrFormat != null && hdrFormat !in this) add(hdrFormat)
        }

        return MediaRichDetails(
            formatBadge = formatBadge,
            aspectRatioLabel = aspectRatio,
            capabilityTags = combinedTags,
            durationLabel = durationLabel,
            fpsLabel = fpsLabel,
            bitrateLabel = bitrateLabel,
            videoCodec = videoCodec,
            audioSummary = audioSummary,
            hdrFormat = hdrFormat,
            latLong = latLng
        )
    }

    private fun parseIso6709Location(raw: String): Pair<Double, Double>? {
        val cleaned = raw.trim().removeSuffix("/")
        val regex = Regex("""^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)(?:[+-]\d+(?:\.\d+)?)?$""")
        val match = regex.matchEntire(cleaned) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        if (lat == 0.0 && lon == 0.0) return null
        return lat to lon
    }

    private fun formatAddress(address: Address): String? {
        val locality = address.subLocality?.takeIf { it.isNotBlank() }
            ?: address.thoroughfare?.takeIf { it.isNotBlank() }
        val city = address.locality?.takeIf { it.isNotBlank() }
            ?: address.subAdminArea?.takeIf { it.isNotBlank() }
        val region = address.adminArea?.takeIf { it.isNotBlank() }
        val country = address.countryName?.takeIf { it.isNotBlank() }

        val parts = linkedSetOf<String>()
        locality?.let { parts.add(it) }
        city?.let { parts.add(it) }
        if (parts.size < 2) region?.let { parts.add(it) }
        country?.let { parts.add(it) }

        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    private fun resolveFormatBadge(item: MediaItem): String {
        val ext = item.displayName.substringAfterLast('.', "").uppercase(Locale.US)
        if (ext.isNotBlank() && ext.length <= 5) {
            return when (ext) {
                "JPG" -> "JPEG"
                else -> ext
            }
        }
        val sub = item.mimeType.substringAfter('/', "").uppercase(Locale.US)
        return when {
            sub == "X-ADOBE-DNG" -> "DNG"
            sub.isNotBlank() -> sub
            item.isVideo -> "VIDEO"
            else -> "IMAGE"
        }
    }

    private fun friendlyCodecName(mime: String): String = when (mime.lowercase(Locale.US)) {
        MediaFormat.MIMETYPE_VIDEO_HEVC -> "HEVC (H.265)"
        MediaFormat.MIMETYPE_VIDEO_AVC -> "H.264 (AVC)"
        MediaFormat.MIMETYPE_VIDEO_AV1 -> "AV1"
        MediaFormat.MIMETYPE_VIDEO_VP9 -> "VP9"
        MediaFormat.MIMETYPE_VIDEO_VP8 -> "VP8"
        MediaFormat.MIMETYPE_AUDIO_AAC -> "AAC"
        MediaFormat.MIMETYPE_AUDIO_OPUS -> "Opus"
        MediaFormat.MIMETYPE_AUDIO_AMR_NB, MediaFormat.MIMETYPE_AUDIO_AMR_WB -> "AMR"
        else -> mime.substringAfter('/').uppercase(Locale.US)
    }

    private fun computeAspectRatio(width: Int, height: Int): String? {
        if (width <= 0 || height <= 0) return null
        val g = gcd(width, height)
        val w = width / g
        val h = height / g
        // Recognize common ratios cleanly when raw pixels are off by 1-2px
        val ratio = width.toFloat() / height.toFloat()
        val commonRatios = listOf(
            (4f / 3f) to "4:3",
            (3f / 4f) to "3:4",
            (16f / 9f) to "16:9",
            (9f / 16f) to "9:16",
            (3f / 2f) to "3:2",
            (2f / 3f) to "2:3",
            1f to "1:1",
            (20f / 9f) to "20:9",
            (9f / 20f) to "9:20"
        )
        val matched = commonRatios.firstOrNull { (target, _) -> abs(ratio - target) < 0.015f }
        if (matched != null) return matched.second
        return if (w <= 32 && h <= 32) "$w:$h" else null
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
