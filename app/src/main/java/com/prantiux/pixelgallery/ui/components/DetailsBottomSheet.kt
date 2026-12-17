@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.prantiux.pixelgallery.ui.components

import android.app.Activity
import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.media.EditableMediaMetadata
import com.prantiux.pixelgallery.media.GpsEditAction
import com.prantiux.pixelgallery.media.MediaMetadataDraft
import com.prantiux.pixelgallery.media.MediaMetadataEditor
import com.prantiux.pixelgallery.media.MetadataSaveResult
import com.prantiux.pixelgallery.model.MediaItem
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.utils.bounceClick
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GpsEditorMode { KEEP, EDIT, REMOVE }

/**
 * Details Bottom Sheet Content
 * 
 * Reusable content for displaying media metadata in a scrollable column.
 * Can be used inside any container (modal sheet or inline surface).
 */
@Composable
private fun Modifier.bringIntoViewOnFocus(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    return this
        .bringIntoViewRequester(requester)
        .onFocusEvent { state ->
            if (state.isFocused) {
                scope.launch {
                    kotlinx.coroutines.delay(220)
                    requester.bringIntoView()
                }
            }
        }
}

@Composable
fun DetailsBottomSheetContent(
    mediaItem: MediaItem,
    canEdit: Boolean = true,
    canPerformExternalActions: Boolean = true,
    topExpansionFraction: Float = 0f,
    preloadedCapabilities: com.prantiux.pixelgallery.media.PhotoCapabilities? = null,
    onSetAsWallpaper: (() -> Unit)? = null,
    onMetadataUpdated: () -> Unit = {},
    onEditModeChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSecureItem = mediaItem.uri.scheme == "secure"
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.getDefault()) }

    var cameraSummary by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var videoSummary by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var capabilityTags by remember(mediaItem.uri) { mutableStateOf<List<String>>(emptyList()) }
    var exifLatLong by remember(mediaItem.uri) { mutableStateOf<Pair<Double, Double>?>(null) }
    var editableMeta by remember(mediaItem.uri) { mutableStateOf<EditableMediaMetadata?>(null) }
    var isMetadataLoaded by remember(mediaItem.uri) { mutableStateOf(false) }

    // Live overrides so edited values reflect immediately in View Mode before Room delta sync finishes
    var overrideDisplayName by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var overrideDateTakenMs by remember(mediaItem.uri) { mutableStateOf<Long?>(null) }
    var overrideDescription by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var overrideLatLong by remember(mediaItem.uri) { mutableStateOf<Pair<Double, Double>?>(null) }
    var gpsWasRemoved by remember(mediaItem.uri) { mutableStateOf(false) }

    // Metadata Editor State
    var isEditingMetadata by remember(mediaItem.uri) { mutableStateOf(false) }
    var metadataFeedback by remember(mediaItem.uri) { mutableStateOf<MetadataFeedback?>(null) }
    var draftStem by remember(mediaItem.uri) { mutableStateOf("") }
    var draftDateTakenMs by remember(mediaItem.uri) { mutableLongStateOf(mediaItem.dateAdded * 1000L) }
    var draftDescription by remember(mediaItem.uri) { mutableStateOf("") }
    var draftGpsMode by remember(mediaItem.uri) { mutableStateOf(GpsEditorMode.KEEP) }
    var draftLatText by remember(mediaItem.uri) { mutableStateOf("") }
    var draftLonText by remember(mediaItem.uri) { mutableStateOf("") }
    var isSavingMetadata by remember { mutableStateOf(false) }
    var saveErrorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(isEditingMetadata) {
        onEditModeChanged(isEditingMetadata)
    }

    val enterEditMode: () -> Unit = {
        val baseDisplayName = overrideDisplayName ?: editableMeta?.displayName ?: mediaItem.displayName
        val (stem, _) = MediaMetadataEditor.splitFileName(baseDisplayName)
        val baseDate = overrideDateTakenMs ?: editableMeta?.dateTakenMs ?: (mediaItem.dateAdded * 1000L)
        val baseDesc = overrideDescription ?: editableMeta?.description ?: ""
        val currentCoords = when {
            gpsWasRemoved -> null
            overrideLatLong != null -> overrideLatLong
            exifLatLong != null -> exifLatLong
            mediaItem.latitude != null && mediaItem.longitude != null -> mediaItem.latitude to mediaItem.longitude
            else -> null
        }

        draftStem = stem
        draftDateTakenMs = baseDate
        draftDescription = baseDesc
        draftGpsMode = GpsEditorMode.KEEP
        draftLatText = currentCoords?.let { String.format(Locale.US, "%.6f", it.first) } ?: ""
        draftLonText = currentCoords?.let { String.format(Locale.US, "%.6f", it.second) } ?: ""
        saveErrorMessage = null
        isEditingMetadata = true
    }

    val applySaveSuccess: (EditableMediaMetadata, MediaMetadataDraft, MetadataSaveResult.Success) -> Unit =
        { baseMeta, draft, result ->
            val changes = buildList {
                if (result.updatedDisplayName != baseMeta.displayName) add("Name")
                if (abs(result.updatedDateTakenMs - baseMeta.dateTakenMs) >= 1000L) add("Date")
                if (result.updatedDescription.trim() != baseMeta.description.trim()) add("Caption")
                when (draft.gpsAction) {
                    is GpsEditAction.Remove -> add("GPS removed")
                    is GpsEditAction.Update -> add("Location")
                    is GpsEditAction.Keep -> Unit
                }
            }
            val summarySubtitle = result.partialNote
                ?: if (changes.isNotEmpty()) changes.joinToString(" • ") else "Saved to file metadata"

            overrideDisplayName = result.updatedDisplayName
            overrideDateTakenMs = result.updatedDateTakenMs
            overrideDescription = result.updatedDescription
            overrideLatLong = result.updatedLatLong
            gpsWasRemoved = result.updatedLatLong == null
            editableMeta = baseMeta.copy(
                displayName = result.updatedDisplayName,
                dateTakenMs = result.updatedDateTakenMs,
                description = result.updatedDescription,
                latitude = result.updatedLatLong?.first,
                longitude = result.updatedLatLong?.second
            )
            isEditingMetadata = false
            onMetadataUpdated()
            metadataFeedback = MetadataFeedback(
                eventId = System.currentTimeMillis(),
                title = "Metadata updated",
                subtitle = summarySubtitle
            )
        }

    var pendingWriteDraft by remember { mutableStateOf<MediaMetadataDraft?>(null) }
    var pendingWriteBaseMeta by remember { mutableStateOf<EditableMediaMetadata?>(null) }

    val writePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val retryDraft = pendingWriteDraft
        val retryBase = pendingWriteBaseMeta
        pendingWriteDraft = null
        pendingWriteBaseMeta = null
        if (activityResult.resultCode == Activity.RESULT_OK && retryDraft != null && retryBase != null) {
            scope.launch {
                isSavingMetadata = true
                saveErrorMessage = null
                when (val retryResult = MediaMetadataEditor.saveMetadataChanges(context, mediaItem, retryBase, retryDraft)) {
                    is MetadataSaveResult.Success -> applySaveSuccess(retryBase, retryDraft, retryResult)
                    is MetadataSaveResult.PermissionRequired -> {
                        saveErrorMessage = "Write permission is required to modify this file"
                    }
                    is MetadataSaveResult.Error -> {
                        saveErrorMessage = retryResult.message
                    }
                }
                isSavingMetadata = false
            }
        } else if (retryDraft != null) {
            saveErrorMessage = "Write permission denied; changes were not saved"
        }
    }

    val startSaveWithConsentSupport: () -> Unit = saveAction@{
        val baseMeta = editableMeta ?: EditableMediaMetadata(
            displayName = overrideDisplayName ?: mediaItem.displayName,
            mimeType = mediaItem.mimeType,
            dateTakenMs = overrideDateTakenMs ?: (mediaItem.dateAdded * 1000L),
            description = overrideDescription ?: "",
            latitude = if (gpsWasRemoved) null else (overrideLatLong?.first ?: exifLatLong?.first ?: mediaItem.latitude),
            longitude = if (gpsWasRemoved) null else (overrideLatLong?.second ?: exifLatLong?.second ?: mediaItem.longitude),
            supportsExifEdit = MediaMetadataEditor.supportsExifEdit(mediaItem)
        )

        val gpsAction = when (draftGpsMode) {
            GpsEditorMode.KEEP -> GpsEditAction.Keep
            GpsEditorMode.REMOVE -> GpsEditAction.Remove
            GpsEditorMode.EDIT -> {
                val coords = MediaMetadataEditor.parseCoordinates(draftLatText, draftLonText)
                if (coords == null) {
                    saveErrorMessage = "Enter valid latitude (-90..90) and longitude (-180..180)"
                    return@saveAction
                }
                GpsEditAction.Update(coords.first, coords.second)
            }
        }

        val draft = MediaMetadataDraft(
            stemName = draftStem,
            dateTakenMs = draftDateTakenMs,
            description = draftDescription,
            gpsAction = gpsAction
        )

        scope.launch {
            isSavingMetadata = true
            saveErrorMessage = null
            when (val result = MediaMetadataEditor.saveMetadataChanges(context, mediaItem, baseMeta, draft)) {
                is MetadataSaveResult.Success -> applySaveSuccess(baseMeta, draft, result)
                is MetadataSaveResult.PermissionRequired -> {
                    pendingWriteDraft = draft
                    pendingWriteBaseMeta = baseMeta
                    try {
                        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                        writePermissionLauncher.launch(
                            IntentSenderRequest.Builder(result.intentSender).build()
                        )
                    } catch (_: Exception) {
                        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                        saveErrorMessage = "Unable to request write permission"
                    }
                }
                is MetadataSaveResult.Error -> {
                    saveErrorMessage = result.message
                }
            }
            isSavingMetadata = false
        }
    }

    LaunchedEffect(mediaItem.uri, preloadedCapabilities) {
        cameraSummary = null
        videoSummary = null
        capabilityTags = emptyList()
        exifLatLong = null
        editableMeta = null
        isMetadataLoaded = false

        if (!isSecureItem) {
            val loadedMeta = MediaMetadataEditor.readEditableMetadata(context, mediaItem)
            editableMeta = loadedMeta
            isMetadataLoaded = true

            val extracted = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val caps = preloadedCapabilities ?: try {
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

    BackHandler(enabled = isEditingMetadata) {
        if (!isSavingMetadata) {
            isEditingMetadata = false
            saveErrorMessage = null
        }
    }

    val effectiveDisplayName = overrideDisplayName ?: editableMeta?.displayName ?: mediaItem.displayName
    val effectiveDateMs = overrideDateTakenMs ?: editableMeta?.dateTakenMs ?: (mediaItem.dateAdded * 1000L)
    val effectiveDescription = (overrideDescription ?: editableMeta?.description ?: "").trim()
    val formattedDate = remember(effectiveDateMs, dateFormat) {
        dateFormat.format(Date(effectiveDateMs))
    }
    val effectiveLat = when {
        gpsWasRemoved -> null
        overrideLatLong != null -> overrideLatLong!!.first
        exifLatLong != null -> exifLatLong!!.first
        else -> mediaItem.latitude
    }
    val effectiveLon = when {
        gpsWasRemoved -> null
        overrideLatLong != null -> overrideLatLong!!.second
        exifLatLong != null -> exifLatLong!!.second
        else -> mediaItem.longitude
    }

    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val viewScrollState = rememberScrollState()
    val editScrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = if (isEditingMetadata) {
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(top = statusBarTop * topExpansionFraction.coerceIn(0f, 1f))
            }
        ) {
            // Persistent Sheet Header Row with Animated Title & Single Metadata Edit Trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = if (isEditingMetadata) 12.dp else 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = isEditingMetadata,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "details_header_title"
                ) { editing ->
                    Text(
                        text = if (editing) "Edit metadata" else "Details",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!isSecureItem && canEdit) {
                    FilledTonalIconButton(
                        onClick = {
                            if (isSavingMetadata || !isMetadataLoaded) return@FilledTonalIconButton
                            if (isEditingMetadata) {
                                isEditingMetadata = false
                                saveErrorMessage = null
                            } else {
                                enterEditMode()
                            }
                        },
                        enabled = isMetadataLoaded && !isSavingMetadata,
                        modifier = Modifier.bounceClick(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isEditingMetadata) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        )
                    ) {
                        AnimatedContent(
                            targetState = isEditingMetadata,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f)) togetherWith
                                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.8f))
                            },
                            label = "details_edit_icon"
                        ) { editing ->
                            FontIcon(
                                unicode = if (editing) FontIcons.Close else FontIcons.Edit,
                                contentDescription = if (editing) "Cancel editing metadata" else "Edit metadata",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                size = 20.sp
                            )
                        }
                    }
                }
            }

            // Smooth Animated Transition Between View Mode & Inline Metadata Editor (finite bounds)
            AnimatedContent(
                targetState = isEditingMetadata,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                transitionSpec = {
                    (fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.98f, animationSpec = tween(220)))
                        .togetherWith(fadeOut(animationSpec = tween(150)) + scaleOut(targetScale = 0.98f, animationSpec = tween(150)))
                },
                label = "details_mode_switch"
            ) { editing ->
                if (!editing) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(
                                state = viewScrollState,
                                flingBehavior = rememberExpressiveFlingBehavior()
                            )
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (!isSecureItem && canPerformExternalActions) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(top = 2.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!mediaItem.isVideo) {
                                    DetailsActionPill(
                                        label = "Set as wallpaper",
                                        icon = FontIcons.Wallpaper,
                                        onClick = {
                                            if (onSetAsWallpaper != null) {
                                                onSetAsWallpaper()
                                            } else {
                                                launchWallpaperPicker(context, mediaItem.uri, mediaItem.mimeType)
                                            }
                                        }
                                    )
                                    DetailsActionPill(
                                        label = "Print",
                                        icon = null,
                                        onClick = { printImageDocument(context, mediaItem.uri, effectiveDisplayName) }
                                    )
                                }
                                DetailsActionPill(
                                    label = "Open in...",
                                    icon = null,
                                    onClick = { launchOpenIn(context, mediaItem.uri, mediaItem.mimeType) }
                                )
                            }
                        }

                        // Grouped metadata cards (Settings-style)
                        DetailInfoCard(
                            icon = FontIcons.Image,
                            label = "Name",
                            value = effectiveDisplayName,
                            position = DetailCardPosition.TOP
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        DetailInfoCard(
                            icon = FontIcons.CalendarToday,
                            label = "Date Taken",
                            value = formattedDate,
                            position = DetailCardPosition.MIDDLE
                        )

                        if (effectiveDescription.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            DetailInfoCard(
                                icon = FontIcons.Details,
                                label = "Description",
                                value = effectiveDescription,
                                position = DetailCardPosition.MIDDLE
                            )
                        }

                        if (cameraSummary != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            DetailInfoCard(
                                icon = FontIcons.CameraAlt,
                                label = "Camera",
                                value = cameraSummary!!,
                                position = DetailCardPosition.MIDDLE
                            )
                        }

                        if (videoSummary != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            DetailInfoCard(
                                icon = FontIcons.VideoLibrary,
                                label = "Video",
                                value = videoSummary!!,
                                position = DetailCardPosition.MIDDLE
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        SpecsInfoCard(
                            mediaItem = mediaItem,
                            extraSpecs = capabilityTags,
                            position = DetailCardPosition.BOTTOM
                        )

                        // Location Section (ONLY if GPS data exists)
                        if (effectiveLat != null && effectiveLon != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LocationCard(
                                latitude = effectiveLat,
                                longitude = effectiveLon,
                                locationName = mediaItem.location ?: "Location coordinates"
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        FilePathCard(filePath = mediaItem.path)

                        Spacer(modifier = Modifier.height(16.dp + navBarsBottom))
                    }
                } else {
                    val baseDisplayName = overrideDisplayName ?: editableMeta?.displayName ?: mediaItem.displayName
                    val (origStem, ext) = remember(baseDisplayName) { MediaMetadataEditor.splitFileName(baseDisplayName) }
                    val baseDateMs = overrideDateTakenMs ?: editableMeta?.dateTakenMs ?: (mediaItem.dateAdded * 1000L)
                    val baseDesc = overrideDescription ?: editableMeta?.description ?: ""
                    val supportsExif = editableMeta?.supportsExifEdit ?: MediaMetadataEditor.supportsExifEdit(mediaItem)

                    val editedFormattedDate = remember(draftDateTakenMs, dateFormat) {
                        dateFormat.format(Date(draftDateTakenMs))
                    }
                    val resolvedName = MediaMetadataEditor.buildUpdatedDisplayName(draftStem, baseDisplayName)
                    val hasNameError = resolvedName == null
                    val hasGpsError = draftGpsMode == GpsEditorMode.EDIT &&
                        MediaMetadataEditor.parseCoordinates(draftLatText, draftLonText) == null

                    val hasChanges = (resolvedName != null && resolvedName != baseDisplayName) ||
                        abs(draftDateTakenMs - baseDateMs) >= 1000L ||
                        (supportsExif && draftDescription.trim() != baseDesc.trim()) ||
                        (supportsExif && draftGpsMode != GpsEditorMode.KEEP)

                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(
                                    state = editScrollState,
                                    flingBehavior = rememberExpressiveFlingBehavior()
                                )
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // File Name Card (TOP)
                            Surface(
                                shape = detailCardShape(DetailCardPosition.TOP),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.Image,
                                            contentDescription = null,
                                            size = 20.sp,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "File name",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = draftStem,
                                            onValueChange = {
                                                draftStem = it
                                                saveErrorMessage = null
                                            },
                                            singleLine = true,
                                            isError = hasNameError,
                                            placeholder = { Text(origStem) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .bringIntoViewOnFocus()
                                        )
                                        if (ext.isNotEmpty()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                                            ) {
                                                Text(
                                                    text = ext,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (hasNameError) {
                                        Text(
                                            text = "Enter a valid file name",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            // Date & Time Taken Card
                            val dateCardPosition = if (supportsExif) {
                                DetailCardPosition.MIDDLE
                            } else {
                                DetailCardPosition.BOTTOM
                            }
                            Surface(
                                shape = detailCardShape(dateCardPosition),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FontIcon(
                                            unicode = FontIcons.CalendarToday,
                                            contentDescription = null,
                                            size = 20.sp,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Date & Time Taken",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = editedFormattedDate,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = { showDatePicker = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .bounceClick(),
                                            shape = RoundedCornerShape(
                                                topStart = 20.dp,
                                                bottomStart = 20.dp,
                                                topEnd = 8.dp,
                                                bottomEnd = 8.dp
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp)
                                        ) {
                                            FontIcon(
                                                unicode = FontIcons.CalendarMonth,
                                                contentDescription = null,
                                                size = 16.sp,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Change date", maxLines = 1)
                                        }
                                        FilledTonalButton(
                                            onClick = { showTimePicker = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .bounceClick(),
                                            shape = RoundedCornerShape(
                                                topStart = 8.dp,
                                                bottomStart = 8.dp,
                                                topEnd = 20.dp,
                                                bottomEnd = 20.dp
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp)
                                        ) {
                                            FontIcon(
                                                unicode = FontIcons.Timer,
                                                contentDescription = null,
                                                size = 16.sp,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Change time", maxLines = 1)
                                        }
                                    }
                                }
                            }

                            if (supportsExif) {
                                // EXIF Description Card (MIDDLE)
                                Surface(
                                    shape = detailCardShape(DetailCardPosition.MIDDLE),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            FontIcon(
                                                unicode = FontIcons.Details,
                                                contentDescription = null,
                                                size = 20.sp,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Description / Caption",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedTextField(
                                            value = draftDescription,
                                            onValueChange = {
                                                draftDescription = it
                                                saveErrorMessage = null
                                            },
                                            minLines = 2,
                                            maxLines = 4,
                                            placeholder = { Text("Add a caption or note") },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .bringIntoViewOnFocus()
                                        )
                                    }
                                }

                                // EXIF GPS Location Card (BOTTOM)
                                val hasExistingCoords = effectiveLat != null && effectiveLon != null
                                Surface(
                                    shape = detailCardShape(DetailCardPosition.BOTTOM),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            FontIcon(
                                                unicode = FontIcons.LocationOn,
                                                contentDescription = null,
                                                size = 20.sp,
                                                tint = MaterialTheme.colorScheme.primary,
                                                filled = hasExistingCoords
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Location (GPS)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = if (hasExistingCoords) {
                                                        "${String.format(Locale.US, "%.5f", effectiveLat)}, ${String.format(Locale.US, "%.5f", effectiveLon)}"
                                                    } else {
                                                        "No coordinates stored"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        // Segmented Split Pill Choices for GPS action
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            val gpsOptions = buildList {
                                                add(GpsEditorMode.KEEP to (if (hasExistingCoords) "Keep" else "None"))
                                                add(GpsEditorMode.EDIT to (if (hasExistingCoords) "Edit" else "Add"))
                                                if (hasExistingCoords) {
                                                    add(GpsEditorMode.REMOVE to "Remove")
                                                }
                                            }
                                            gpsOptions.forEachIndexed { idx, (mode, label) ->
                                                val selected = draftGpsMode == mode
                                                val pillShape = when {
                                                    selected -> CircleShape
                                                    gpsOptions.size == 1 -> CircleShape
                                                    idx == 0 -> RoundedCornerShape(
                                                        topStart = 20.dp,
                                                        bottomStart = 20.dp,
                                                        topEnd = 6.dp,
                                                        bottomEnd = 6.dp
                                                    )
                                                    idx == gpsOptions.lastIndex -> RoundedCornerShape(
                                                        topStart = 6.dp,
                                                        bottomStart = 6.dp,
                                                        topEnd = 20.dp,
                                                        bottomEnd = 20.dp
                                                    )
                                                    else -> RoundedCornerShape(6.dp)
                                                }
                                                Surface(
                                                    onClick = {
                                                        draftGpsMode = mode
                                                        saveErrorMessage = null
                                                    },
                                                    shape = pillShape,
                                                    color = when {
                                                        selected && mode == GpsEditorMode.REMOVE -> MaterialTheme.colorScheme.errorContainer
                                                        selected -> MaterialTheme.colorScheme.primaryContainer
                                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = label,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                            color = when {
                                                                selected && mode == GpsEditorMode.REMOVE -> MaterialTheme.colorScheme.onErrorContainer
                                                                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        AnimatedVisibility(
                                            visible = draftGpsMode == GpsEditorMode.EDIT,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedTextField(
                                                    value = draftLatText,
                                                    onValueChange = {
                                                        draftLatText = it
                                                        saveErrorMessage = null
                                                    },
                                                    label = { Text("Latitude") },
                                                    singleLine = true,
                                                    isError = hasGpsError,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .bringIntoViewOnFocus()
                                                )
                                                OutlinedTextField(
                                                    value = draftLonText,
                                                    onValueChange = {
                                                        draftLonText = it
                                                        saveErrorMessage = null
                                                    },
                                                    label = { Text("Longitude") },
                                                    singleLine = true,
                                                    isError = hasGpsError,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .bringIntoViewOnFocus()
                                                )
                                            }
                                        }

                                        AnimatedVisibility(
                                            visible = draftGpsMode == GpsEditorMode.REMOVE,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Text(
                                                text = "GPS tags will be stripped from EXIF when you tap Save.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Name and MediaStore date taken are editable for this file format.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            if (saveErrorMessage != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = saveErrorMessage ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Pinned Bottom Asymmetric Split Pill Action Bar (40% Cancel / 60% Save)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    if (!isSavingMetadata) {
                                        isEditingMetadata = false
                                        saveErrorMessage = null
                                    }
                                },
                                enabled = !isSavingMetadata,
                                modifier = Modifier
                                    .weight(0.4f)
                                    .height(50.dp)
                                    .bounceClick(),
                                shape = RoundedCornerShape(
                                    topStart = 25.dp,
                                    bottomStart = 25.dp,
                                    topEnd = 10.dp,
                                    bottomEnd = 10.dp
                                )
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }

                            Button(
                                onClick = startSaveWithConsentSupport,
                                enabled = hasChanges && !hasNameError && !hasGpsError && !isSavingMetadata,
                                modifier = Modifier
                                    .weight(0.6f)
                                    .height(50.dp)
                                    .bounceClick(),
                                shape = RoundedCornerShape(
                                    topStart = 10.dp,
                                    bottomStart = 10.dp,
                                    topEnd = 25.dp,
                                    bottomEnd = 25.dp
                                )
                            ) {
                                if (isSavingMetadata) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Saving…", fontWeight = FontWeight.Bold)
                                } else {
                                    FontIcon(
                                        unicode = FontIcons.Check,
                                        contentDescription = null,
                                        size = 18.sp,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Save changes", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        MetadataSavedFeedbackHost(
            feedback = metadataFeedback,
            bottomPadding = navBarsBottom + 16.dp,
            onDismiss = { metadataFeedback = null },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // Material 3 Date Picker Dialog (preserves local time of day)
    if (showDatePicker) {
        val localCal = remember(draftDateTakenMs) {
            Calendar.getInstance().apply { timeInMillis = draftDateTakenMs }
        }
        val initialUtcMillis = remember(draftDateTakenMs) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtc = datePickerState.selectedDateMillis
                        if (pickedUtc != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = pickedUtc
                            }
                            val updatedCal = Calendar.getInstance().apply {
                                timeInMillis = draftDateTakenMs
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            draftDateTakenMs = updatedCal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Material 3 Time Picker Dialog (preserves calendar date)
    if (showTimePicker) {
        val localCal = remember(draftDateTakenMs) {
            Calendar.getInstance().apply { timeInMillis = draftDateTakenMs }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = localCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = localCal.get(Calendar.MINUTE),
            is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select time") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updatedCal = Calendar.getInstance().apply {
                            timeInMillis = draftDateTakenMs
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                        }
                        draftDateTakenMs = updatedCal.timeInMillis
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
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
    val launchedDirect = com.prantiux.pixelgallery.ui.utils.WallpaperUtils.tryLaunchOfficialSystemWallpaper(
        context = context,
        uri = uri,
        mimeType = mimeType
    )
    if (!launchedDirect) {
        val launchedFallback = com.prantiux.pixelgallery.ui.utils.WallpaperUtils.launchWallpaperChooserFallback(
            context = context,
            uri = uri,
            mimeType = mimeType
        )
        if (!launchedFallback) {
            android.widget.Toast.makeText(context, "Unable to set wallpaper", android.widget.Toast.LENGTH_SHORT).show()
        }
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
