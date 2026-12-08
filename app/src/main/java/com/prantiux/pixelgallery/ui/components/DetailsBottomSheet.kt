@file:OptIn(ExperimentalMaterial3Api::class)

package com.prantiux.pixelgallery.ui.components

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

/**
 * Details Bottom Sheet Content
 * 
 * Reusable content for displaying media metadata in a scrollable column.
 * Can be used inside any container (modal sheet or inline surface).
 */
@Composable
fun DetailsBottomSheetContent(
    mediaItem: MediaItem,
    onEditMetadata: () -> Unit,
    canEdit: Boolean = true,
    canPerformExternalActions: Boolean = true
) {
    // Log GPS data for debugging
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DetailsBottomSheet", "=== GPS DATA DEBUG ===")
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DetailsBottomSheet", "Media: ${mediaItem.displayName}")
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DetailsBottomSheet", "Latitude: ${mediaItem.latitude}")
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DetailsBottomSheet", "Longitude: ${mediaItem.longitude}")
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DetailsBottomSheet", "Location: ${mediaItem.location}")
    if (com.prantiux.pixelgallery.BuildConfig.DEBUG) android.util.Log.d("DetailsBottomSheet", "Has GPS: ${mediaItem.latitude != null && mediaItem.longitude != null}")
    
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.getDefault()) }
    val formattedDate = remember(mediaItem.dateAdded, dateFormat) {
        dateFormat.format(Date(mediaItem.dateAdded * 1000))
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var cameraSummary by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var videoSummary by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var capabilityTags by remember(mediaItem.uri) { mutableStateOf<List<String>>(emptyList()) }
    var exifLatLong by remember(mediaItem.uri) { mutableStateOf<Pair<Double, Double>?>(null) }
    val isSecureItem = mediaItem.uri.scheme == "secure"

    LaunchedEffect(mediaItem.uri) {
        cameraSummary = null
        videoSummary = null
        capabilityTags = emptyList()
        exifLatLong = null

        if (!isSecureItem) {
            val extracted = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val caps = try {
                    com.prantiux.pixelgallery.media.MediaCapabilitiesDetector.inspectMediaCapabilities(context, mediaItem)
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

                if (!mediaItem.isVideo) {
                    var camText: String? = null
                    var latLng: Pair<Double, Double>? = null
                    try {
                        context.contentResolver.openInputStream(mediaItem.uri)?.use { stream ->
                            val exif = androidx.exifinterface.media.ExifInterface(stream)
                            val make = exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_MAKE)?.trim()
                            val model = exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_MODEL)?.trim()
                            val device = listOfNotNull(
                                make?.takeIf { it.isNotEmpty() },
                                model?.takeIf { it.isNotEmpty() && (make == null || !it.startsWith(make, ignoreCase = true)) }
                            ).joinToString(" ").ifBlank { null }
                            val fNum = exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                            val exposure = exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_EXPOSURE_TIME)
                                ?.toDoubleOrNull()
                                ?.let { secs ->
                                    if (secs > 0 && secs < 1.0) "1/${kotlin.math.round(1.0 / secs).toInt()}s" else "${secs}s"
                                }
                            val focalLength = exif.getAttributeDouble(androidx.exifinterface.media.ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                                .takeIf { it > 0.0 }
                                ?.let { fl ->
                                    val rounded = (fl * 10.0).roundToInt() / 10.0
                                    if (rounded % 1.0 == 0.0) "${rounded.toInt()}mm" else "${rounded}mm"
                                }
                            val iso = exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                                ?: exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_ISO_SPEED_RATINGS)
                                    ?.let { "ISO $it" }
                            val isoText = iso?.let { if (it.startsWith("ISO")) it else "ISO $it" }
                            val colorSpace = when (exif.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_COLOR_SPACE, -1)) {
                                1 -> "sRGB"
                                else -> null
                            }
                            val specs = listOfNotNull(fNum, exposure, focalLength, isoText, colorSpace).joinToString(" • ").ifBlank { null }
                            camText = listOfNotNull(device, specs).joinToString("\n").ifBlank { null }
                            latLng = exif.latLong?.let { it[0] to it[1] }
                        }
                    } catch (_: Exception) {
                    }
                    QuadrupleDetails(camText, null, tags, latLng)
                } else {
                    val retriever = android.media.MediaMetadataRetriever()
                    val vidText = try {
                        retriever.setDataSource(context, mediaItem.uri)
                        val captureFps = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                            ?.toFloatOrNull()
                        val computedFps = if (captureFps != null && captureFps > 0f) {
                            captureFps
                        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            val frames = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                            val durMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toFloatOrNull()
                            if (frames != null && durMs != null && durMs > 0f) (frames * 1000f) / durMs else null
                        } else null
                        val fpsLabel = computedFps?.takeIf { it in 1f..240f }?.let { "${it.roundToInt()} fps" }
                        val bitrateBps = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
                        val bitrateLabel = bitrateBps?.takeIf { it > 0L }?.let { bps ->
                            if (bps >= 1_000_000L) String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
                            else "${bps / 1_000L} kbps"
                        }
                        val codecMime = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                            ?.substringAfter('/')?.uppercase(Locale.US)
                        listOfNotNull(fpsLabel, bitrateLabel, codecMime).joinToString(" • ").ifBlank { null }
                    } catch (_: Exception) {
                        null
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Exception) {
                        }
                    }
                    QuadrupleDetails(null, vidText, tags, null)
                }
            }
            cameraSummary = extracted.cameraSummary
            videoSummary = extracted.videoSummary
            capabilityTags = extracted.capabilities
            exifLatLong = extracted.latLong
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
    ) {
        // Scrollable content area
        LazyColumn(
    flingBehavior = rememberExpressiveFlingBehavior(),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)  // Takes remaining space, scrollable
                  .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
        // Header Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),  // Reduced padding
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                // Optional action icon (edit)
                if (!mediaItem.isVideo && !isSecureItem && canEdit) {
                    IconButton(onClick = onEditMetadata) {
                        FontIcon(
                            unicode = FontIcons.Edit,
                            contentDescription = "Edit image",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 22.sp
                        )
                    }
                }
            }
        }

        if (!isSecureItem && (canPerformExternalActions || canEdit)) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canPerformExternalActions) {
                        if (!mediaItem.isVideo) {
                            DetailsActionPill(
                                label = "Set as wallpaper",
                                icon = FontIcons.Wallpaper,
                                onClick = { launchWallpaperPicker(context, mediaItem.uri, mediaItem.mimeType) }
                            )
                            DetailsActionPill(
                                label = "Print",
                                icon = null,
                                onClick = { printImageDocument(context, mediaItem.uri, mediaItem.displayName) }
                            )
                        }
                        DetailsActionPill(
                            label = "Open in...",
                            icon = null,
                            onClick = { launchOpenIn(context, mediaItem.uri, mediaItem.mimeType) }
                        )
                    }
                    if (!mediaItem.isVideo && canEdit) {
                        DetailsActionPill(
                            label = "Edit",
                            icon = FontIcons.Edit,
                            onClick = onEditMetadata
                        )
                    }
                }
            }
        }

        // Grouped metadata cards (Settings-style)
        item {
            DetailInfoCard(
                icon = FontIcons.Image,
                label = "Name",
                value = mediaItem.displayName,
                position = DetailCardPosition.TOP
            )
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            DetailInfoCard(
                icon = FontIcons.CalendarToday,
                label = "Date Taken",
                value = formattedDate,
                position = DetailCardPosition.MIDDLE
            )
        }

        if (cameraSummary != null) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
            }
            item {
                DetailInfoCard(
                    icon = FontIcons.CameraAlt,
                    label = "Camera",
                    value = cameraSummary!!,
                    position = DetailCardPosition.MIDDLE
                )
            }
        }

        if (videoSummary != null) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
            }
            item {
                DetailInfoCard(
                    icon = FontIcons.VideoLibrary,
                    label = "Video",
                    value = videoSummary!!,
                    position = DetailCardPosition.MIDDLE
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            SpecsInfoCard(
                mediaItem = mediaItem,
                extraSpecs = capabilityTags,
                position = DetailCardPosition.BOTTOM
            )
        }
        
        val effectiveLat = mediaItem.latitude ?: exifLatLong?.first
        val effectiveLon = mediaItem.longitude ?: exifLatLong?.second
        // Location Section (ONLY if GPS data exists)
        if (effectiveLat != null && effectiveLon != null) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
            item {
                LocationCard(
                    latitude = effectiveLat,
                    longitude = effectiveLon,
                    locationName = mediaItem.location ?: "Location coordinates"
                )
            }
        }
        
        // File Path Card
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }

        item {
            FilePathCard(filePath = mediaItem.path)
        }
        
        // Bottom padding for content
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
        
    }
}

private enum class DetailCardPosition {
    TOP, MIDDLE, BOTTOM, SINGLE
}

@Composable
private fun DetailInfoCard(
    icon: String,
    label: String,
    value: String,
    position: DetailCardPosition
) {
    Surface(
        shape = detailCardShape(position),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FontIcon(
                unicode = icon,
                contentDescription = null,
                size = 24.sp,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpecsInfoCard(
    mediaItem: MediaItem,
    extraSpecs: List<String> = emptyList(),
    position: DetailCardPosition
) {
    val sizeKB = mediaItem.size / 1024
    val sizeFormatted = if (sizeKB > 1024) {
        String.format(Locale.US, "%.1f MB", sizeKB / 1024.0)
    } else {
        "$sizeKB KB"
    }

    Surface(
        shape = detailCardShape(position),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FontIcon(
                unicode = FontIcons.Info,
                contentDescription = null,
                size = 24.sp,
                tint = MaterialTheme.colorScheme.primary
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Specs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    SpecPill(text = sizeFormatted)
                    if (!mediaItem.isVideo && mediaItem.width > 0 && mediaItem.height > 0) {
                        val megapixels = (mediaItem.width * mediaItem.height) / 1_000_000.0
                        SpecPill(text = String.format(Locale.US, "%.1f MP", megapixels))
                    }
                    if (mediaItem.width > 0 && mediaItem.height > 0) {
                        SpecPill(text = "${mediaItem.width} × ${mediaItem.height}")
                    }
                    extraSpecs.forEach { spec ->
                        SpecPill(text = spec)
                    }
                }
            }
        }
    }
}

private fun detailCardShape(position: DetailCardPosition): androidx.compose.foundation.shape.RoundedCornerShape {
    return com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
        when (position) {
            DetailCardPosition.TOP -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.TOP
            DetailCardPosition.MIDDLE -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
            DetailCardPosition.BOTTOM -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
            DetailCardPosition.SINGLE -> com.prantiux.pixelgallery.ui.theme.ListItemPosition.SINGLE
        }
    )
}

/**
 * Spec Pill Component
 * Small pill-style tag for file specs
 */
@Composable
private fun SpecPill(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        modifier = Modifier.height(28.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Location Card Component
 * Shows map preview with pin marker and location name
 */
@Composable
private fun LocationCard(
    latitude: Double,
    longitude: Double,
    locationName: String
) {
    val context = LocalContext.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val accentLineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                try {
                    com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                    val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(locationName)})")
                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                } catch (_: Exception) {
                    com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                }
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Privacy-first offline map coordinate canvas (no network tile requests)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cols = 8
                    val rows = 4
                    for (c in 1 until cols) {
                        val x = size.width * c / cols
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    }
                    for (r in 1 until rows) {
                        val y = size.height * r / rows
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    drawCircle(accentLineColor, radius = 28.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(accentLineColor, radius = 48.dp.toPx(), center = Offset(cx, cy))
                }

                // Pin marker overlay
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp),
                        shadowElevation = 4.dp
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            FontIcon(
                                unicode = FontIcons.LocationOn,
                                contentDescription = "Location pin",
                                tint = MaterialTheme.colorScheme.onError,
                                size = 20.sp,
                                filled = true
                            )
                        }
                    }
                }
            }

            // Location name below preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FontIcon(
                    unicode = FontIcons.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    size = 20.sp,
                    filled = true
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = locationName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.6f", latitude)}, ${String.format(Locale.US, "%.6f", longitude)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FontIcon(
                    unicode = FontIcons.KeyboardArrowRight,
                    contentDescription = "Open in Maps",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 18.sp
                )
            }
        }
    }
}

/**
 * File Path Card Component
 * Shows file location path
 */
@Composable
private fun FilePathCard(filePath: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = detailCardShape(DetailCardPosition.SINGLE),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Folder icon
            FontIcon(
                unicode = FontIcons.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                size = 24.sp
            )
            
            // Path text
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "File Location",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = filePath,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class QuadrupleDetails(
    val cameraSummary: String? = null,
    val videoSummary: String? = null,
    val capabilities: List<String> = emptyList(),
    val latLong: Pair<Double, Double>? = null
)

@Composable
private fun DetailsActionPill(
    label: String,
    icon: String?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                FontIcon(
                    unicode = icon,
                    contentDescription = null,
                    size = 16.sp,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun launchWallpaperPicker(context: android.content.Context, uri: Uri, mimeType: String) {
    try {
        val intent = try {
            android.app.WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(uri)
        } catch (_: Exception) {
            Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(uri, mimeType.ifBlank { "image/*" })
                putExtra("mimeType", mimeType.ifBlank { "image/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, "Set as")
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
        context.startActivity(chooser)
    } catch (_: Exception) {
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
        android.widget.Toast.makeText(context, "Unable to set wallpaper", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun launchOpenIn(context: android.content.Context, uri: Uri, mimeType: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Open with")
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
        context.startActivity(chooser)
    } catch (_: Exception) {
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
        android.widget.Toast.makeText(context, "No compatible app found", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun printImageDocument(context: android.content.Context, uri: Uri, displayName: String) {
    val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as? android.print.PrintManager
    if (printManager == null) {
        android.widget.Toast.makeText(context, "Printing unavailable", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
    val jobName = displayName.substringBeforeLast('.').ifBlank { "Pixel Gallery Photo" }
    try {
        printManager.print(
        jobName,
        object : android.print.PrintDocumentAdapter() {
            private var printAttributes: android.print.PrintAttributes? = null

            override fun onLayout(
                oldAttributes: android.print.PrintAttributes?,
                newAttributes: android.print.PrintAttributes,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                printAttributes = newAttributes
                val info = android.print.PrintDocumentInfo.Builder(jobName)
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>,
                destination: android.os.ParcelFileDescriptor,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val attrs = printAttributes ?: android.print.PrintAttributes.Builder().build()
                val pdf = android.print.pdf.PrintedPdfDocument(context, attrs)
                var bitmap: android.graphics.Bitmap? = null
                try {
                    val decoded = decodeSampledPrintBitmap(context, uri, 2048)
                    bitmap = decoded
                    val page = pdf.startPage(0)
                    if (decoded != null) {
                        val canvas = page.canvas
                        val scale = minOf(
                            canvas.width.toFloat() / decoded.width.toFloat(),
                            canvas.height.toFloat() / decoded.height.toFloat()
                        )
                        val drawW = decoded.width * scale
                        val drawH = decoded.height * scale
                        val left = (canvas.width - drawW) / 2f
                        val top = (canvas.height - drawH) / 2f
                        val destRect = android.graphics.RectF(left, top, left + drawW, top + drawH)
                        canvas.drawBitmap(decoded, null, destRect, null)
                    }
                    pdf.finishPage(page)
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                    } else {
                        java.io.FileOutputStream(destination.fileDescriptor).use { out ->
                            pdf.writeTo(out)
                        }
                        callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    bitmap?.recycle()
                    pdf.close()
                }
            }
        },
        null
    )
    } catch (_: Exception) {
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
        android.widget.Toast.makeText(context, "Unable to start print job", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun decodeSampledPrintBitmap(context: android.content.Context, uri: Uri, maxDim: Int): android.graphics.Bitmap? {
    return try {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            androidx.exifinterface.media.ExifInterface(stream).getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            )
        } ?: androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val matrix = android.graphics.Matrix()
        when (orientation) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        if (matrix.isIdentity) {
            decoded
        } else {
            val oriented = android.graphics.Bitmap.createBitmap(
                decoded, 0, 0, decoded.width, decoded.height, matrix, true
            )
            if (oriented !== decoded) {
                decoded.recycle()
            }
            oriented
        }
    } catch (_: Exception) {
        null
    }
}
