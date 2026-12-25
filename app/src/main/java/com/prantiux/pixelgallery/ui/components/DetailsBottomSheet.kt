@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.prantiux.pixelgallery.media.EditableMediaMetadata
import com.prantiux.pixelgallery.media.GpsEditAction
import com.prantiux.pixelgallery.media.MediaDetailsExtractor
import com.prantiux.pixelgallery.media.MediaMetadataDraft
import com.prantiux.pixelgallery.media.MediaMetadataEditor
import com.prantiux.pixelgallery.media.MediaRichDetails
import com.prantiux.pixelgallery.media.MetadataSaveResult
import com.prantiux.pixelgallery.media.PlaceSuggestion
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
    bottomVisibleOffsetDp: Dp = 0.dp,
    preloadedCapabilities: com.prantiux.pixelgallery.media.PhotoCapabilities? = null,
    onSetAsWallpaper: (() -> Unit)? = null,
    onMetadataUpdated: () -> Unit = {},
    onEditModeChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSecureItem = mediaItem.uri.scheme == "secure"
    val isDarkTheme = com.prantiux.pixelgallery.ui.theme.LocalPixelGalleryDarkTheme.current
    val fullDateFormat = remember { SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm:ss a", Locale.getDefault()) }
    val editDateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.getDefault()) }

    var richDetails by remember(mediaItem.uri) {
        mutableStateOf(MediaDetailsExtractor.getCached(mediaItem))
    }
    var overridePlaceName by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var editableMeta by remember(mediaItem.uri) { mutableStateOf<EditableMediaMetadata?>(null) }
    var isMetadataLoaded by remember(mediaItem.uri) { mutableStateOf(false) }

    // Live overrides so edited values reflect immediately in View Mode before Room delta sync finishes
    var overrideDisplayName by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var overrideDateTakenMs by remember(mediaItem.uri) { mutableStateOf<Long?>(null) }
    var overrideDescription by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var overrideArtist by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var overrideCopyright by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var overrideLatLong by remember(mediaItem.uri) { mutableStateOf<Pair<Double, Double>?>(null) }
    var gpsWasRemoved by remember(mediaItem.uri) { mutableStateOf(false) }

    // Metadata Editor State
    var isEditingMetadata by remember(mediaItem.uri) { mutableStateOf(false) }
    var metadataFeedback by remember(mediaItem.uri) { mutableStateOf<MetadataFeedback?>(null) }
    var draftStem by remember(mediaItem.uri) { mutableStateOf("") }
    var draftDateTakenMs by remember(mediaItem.uri) { mutableLongStateOf(mediaItem.dateAdded * 1000L) }
    var draftDescription by remember(mediaItem.uri) { mutableStateOf("") }
    var draftArtist by remember(mediaItem.uri) { mutableStateOf("") }
    var draftCopyright by remember(mediaItem.uri) { mutableStateOf("") }
    var draftGpsMode by remember(mediaItem.uri) { mutableStateOf(GpsEditorMode.KEEP) }
    var draftLatText by remember(mediaItem.uri) { mutableStateOf("") }
    var draftLonText by remember(mediaItem.uri) { mutableStateOf("") }
    var placeSearchQuery by remember(mediaItem.uri) { mutableStateOf("") }
    var placeSuggestions by remember(mediaItem.uri) { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var isSearchingPlaces by remember(mediaItem.uri) { mutableStateOf(false) }
    var placeSearchAttempted by remember(mediaItem.uri) { mutableStateOf(false) }
    var isSavingMetadata by remember(mediaItem.uri) { mutableStateOf(false) }
    var saveErrorMessage by remember(mediaItem.uri) { mutableStateOf<String?>(null) }
    var showDatePicker by remember(mediaItem.uri) { mutableStateOf(false) }
    var showTimePicker by remember(mediaItem.uri) { mutableStateOf(false) }

    LaunchedEffect(isEditingMetadata) {
        onEditModeChanged(isEditingMetadata)
    }

    val resetDraftFields: () -> Unit = {
        val baseDisplayName = overrideDisplayName ?: editableMeta?.displayName ?: mediaItem.displayName
        val (stem, _) = MediaMetadataEditor.splitFileName(baseDisplayName)
        val baseDate = overrideDateTakenMs ?: editableMeta?.dateTakenMs ?: (mediaItem.dateAdded * 1000L)
        val baseDesc = overrideDescription ?: editableMeta?.description ?: ""
        val baseArtist = overrideArtist ?: editableMeta?.artist ?: richDetails?.artist ?: ""
        val baseCopyright = overrideCopyright ?: editableMeta?.copyright ?: richDetails?.copyright ?: ""
        val currentCoords = when {
            gpsWasRemoved -> null
            overrideLatLong != null -> overrideLatLong
            richDetails?.latLong != null -> richDetails?.latLong
            mediaItem.latitude != null && mediaItem.longitude != null -> mediaItem.latitude to mediaItem.longitude
            else -> null
        }

        draftStem = stem
        draftDateTakenMs = baseDate
        draftDescription = baseDesc
        draftArtist = baseArtist
        draftCopyright = baseCopyright
        draftGpsMode = GpsEditorMode.KEEP
        draftLatText = currentCoords?.let { String.format(Locale.US, "%.6f", it.first) } ?: ""
        draftLonText = currentCoords?.let { String.format(Locale.US, "%.6f", it.second) } ?: ""
        placeSearchQuery = ""
        placeSuggestions = emptyList()
        placeSearchAttempted = false
        saveErrorMessage = null
    }

    val enterEditMode: () -> Unit = {
        resetDraftFields()
        isEditingMetadata = true
    }

    val applySaveSuccess: (EditableMediaMetadata, MediaMetadataDraft, MetadataSaveResult.Success) -> Unit =
        { baseMeta, draft, result ->
            val changes = buildList {
                if (result.updatedDisplayName != baseMeta.displayName) add("Name")
                if (abs(result.updatedDateTakenMs - baseMeta.dateTakenMs) >= 1000L) add("Date")
                if (result.updatedDescription.trim() != baseMeta.description.trim()) add("Caption")
                if (result.updatedArtist.trim() != baseMeta.artist.trim() ||
                    result.updatedCopyright.trim() != baseMeta.copyright.trim()
                ) add("Credits")
                when (draft.gpsAction) {
                    is GpsEditAction.Remove -> add("GPS removed")
                    is GpsEditAction.Update -> add("Location")
                    is GpsEditAction.Keep -> Unit
                }
            }
            val summarySubtitle = result.partialNote
                ?: if (changes.isNotEmpty()) changes.joinToString(" • ") else "Saved to file metadata"

            MediaDetailsExtractor.invalidate(mediaItem.id)
            overrideDisplayName = result.updatedDisplayName
            overrideDateTakenMs = result.updatedDateTakenMs
            overrideDescription = result.updatedDescription
            overrideArtist = result.updatedArtist
            overrideCopyright = result.updatedCopyright
            overrideLatLong = result.updatedLatLong
            overridePlaceName = null
            gpsWasRemoved = result.updatedLatLong == null
            editableMeta = baseMeta.copy(
                displayName = result.updatedDisplayName,
                dateTakenMs = result.updatedDateTakenMs,
                description = result.updatedDescription,
                artist = result.updatedArtist,
                copyright = result.updatedCopyright,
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
            val updatedCoords = result.updatedLatLong
            if (updatedCoords != null) {
                scope.launch {
                    val resolved = MediaDetailsExtractor.resolveLocationName(
                        context,
                        updatedCoords.first,
                        updatedCoords.second
                    )
                    if (resolved != null) {
                        overridePlaceName = resolved
                    }
                }
            }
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
            artist = overrideArtist ?: richDetails?.artist ?: "",
            copyright = overrideCopyright ?: richDetails?.copyright ?: "",
            latitude = if (gpsWasRemoved) null else (overrideLatLong?.first ?: richDetails?.latLong?.first ?: mediaItem.latitude),
            longitude = if (gpsWasRemoved) null else (overrideLatLong?.second ?: richDetails?.latLong?.second ?: mediaItem.longitude),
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
            artist = draftArtist,
            copyright = draftCopyright,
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
        if (!isSecureItem) {
            richDetails = MediaDetailsExtractor.getCached(mediaItem)
            editableMeta = null
            isMetadataLoaded = false

            val loadedMeta = MediaMetadataEditor.readEditableMetadata(context, mediaItem)
            editableMeta = loadedMeta
            isMetadataLoaded = true

            val details = MediaDetailsExtractor.extractDetails(context, mediaItem, preloadedCapabilities)
            richDetails = details
        } else {
            richDetails = MediaDetailsExtractor.extractDetails(context, mediaItem, null)
            editableMeta = null
            isMetadataLoaded = true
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
    val formattedDateLine = remember(effectiveDateMs, fullDateFormat) {
        fullDateFormat.format(Date(effectiveDateMs))
    }
    val formattedTimeLine = remember(effectiveDateMs, timeFormat, richDetails?.offsetTime) {
        val baseTime = timeFormat.format(Date(effectiveDateMs))
        val offset = richDetails?.offsetTime
        if (!offset.isNullOrBlank()) "$baseTime • GMT$offset" else baseTime
    }
    val effectiveLat = when {
        gpsWasRemoved -> null
        overrideLatLong != null -> overrideLatLong!!.first
        richDetails?.latLong != null -> richDetails!!.latLong!!.first
        else -> mediaItem.latitude
    }
    val effectiveLon = when {
        gpsWasRemoved -> null
        overrideLatLong != null -> overrideLatLong!!.second
        richDetails?.latLong != null -> richDetails!!.latLong!!.second
        else -> mediaItem.longitude
    }
    val effectivePlaceName = when {
        gpsWasRemoved -> null
        overridePlaceName != null -> overridePlaceName
        richDetails?.resolvedPlaceName != null -> richDetails?.resolvedPlaceName
        else -> mediaItem.location
    } ?: "Location coordinates"

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
            metadataFeedback = MetadataFeedback(
                eventId = System.currentTimeMillis(),
                title = "$label copied",
                subtitle = text.lineSequence().firstOrNull()?.take(48) ?: "Copied to clipboard"
            )
        }
    }

    val navBarsBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val viewScrollState = rememberScrollState()
    val editScrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = if (isEditingMetadata) {
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.ime))
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(top = statusBarTop * topExpansionFraction.coerceIn(0f, 1f))
            }
        ) {
            // Persistent Sheet Header Row with Animated Title, Format Chip & Metadata Edit Trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = if (isEditingMetadata) 12.dp else 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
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

                    val formatBadge = richDetails?.formatBadge
                    if (!isEditingMetadata && !formatBadge.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = formatBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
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

            val isScrolled = if (isEditingMetadata) editScrollState.value > 0 else viewScrollState.value > 0
            val dividerAlpha by animateFloatAsState(
                targetValue = if (isScrolled) 0.4f else 0f,
                animationSpec = tween(160),
                label = "details_header_divider"
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = dividerAlpha)
            )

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
                                    .padding(top = 2.dp, bottom = 14.dp),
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
                                DetailsActionPill(
                                    label = "Copy details",
                                    icon = FontIcons.Copy,
                                    onClick = {
                                        val summary = buildCopySummary(
                                            displayName = effectiveDisplayName,
                                            dateLine = "$formattedDateLine • $formattedTimeLine",
                                            mediaItem = mediaItem,
                                            richDetails = richDetails,
                                            lat = effectiveLat,
                                            lon = effectiveLon,
                                            placeName = if (effectiveLat != null) effectivePlaceName else null
                                        )
                                        copyToClipboard("Details", summary)
                                    }
                                )
                            }
                        }

                        // Primary metadata card group
                        DetailInfoCard(
                            icon = FontIcons.Image,
                            label = "File Name",
                            value = effectiveDisplayName,
                            badgeText = mediaItem.bucketName.takeIf { it.isNotBlank() && !isSecureItem },
                            onCopy = { copyToClipboard("File name", effectiveDisplayName) },
                            position = DetailCardPosition.TOP
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        DetailInfoCard(
                            icon = FontIcons.CalendarToday,
                            label = "Date & Time Taken",
                            value = "$formattedDateLine\n$formattedTimeLine",
                            position = DetailCardPosition.MIDDLE
                        )

                        if (effectiveDescription.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            DetailInfoCard(
                                icon = FontIcons.Details,
                                label = "Description",
                                value = effectiveDescription,
                                onCopy = { copyToClipboard("Description", effectiveDescription) },
                                position = DetailCardPosition.MIDDLE
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        SpecsInfoCard(
                            mediaItem = mediaItem,
                            richDetails = richDetails,
                            position = DetailCardPosition.BOTTOM
                        )

                        // Rich Camera Card (Photos with EXIF)
                        val hasCameraInfo = richDetails?.let { d ->
                            d.cameraMakeModel != null || d.lensModel != null ||
                                d.aperture != null || d.shutterSpeed != null ||
                                d.focalLength != null || d.iso != null ||
                                d.exposureBias != null || d.flashLabel != null ||
                                d.whiteBalance != null || d.colorSpace != null
                        } == true
                        if (!mediaItem.isVideo && hasCameraInfo) {
                            Spacer(modifier = Modifier.height(10.dp))
                            CameraCaptureCard(details = richDetails!!)
                        }

                        // Rich Video Card (Videos)
                        val hasVideoInfo = richDetails?.let { d ->
                            d.durationLabel != null || d.fpsLabel != null ||
                                d.bitrateLabel != null || d.videoCodec != null ||
                                d.audioSummary != null || d.hdrFormat != null
                        } == true
                        if (mediaItem.isVideo && hasVideoInfo) {
                            Spacer(modifier = Modifier.height(10.dp))
                            VideoTechnicalCard(details = richDetails!!)
                        }

                        // Credits / Author & Copyright (when present)
                        val effectiveArtistText = (overrideArtist ?: editableMeta?.artist ?: richDetails?.artist ?: "").trim()
                        val effectiveCopyrightText = (overrideCopyright ?: editableMeta?.copyright ?: richDetails?.copyright ?: "").trim()
                        if (effectiveArtistText.isNotEmpty() || effectiveCopyrightText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            CreditsInfoCard(
                                artist = effectiveArtistText.takeIf { it.isNotEmpty() },
                                copyright = effectiveCopyrightText.takeIf { it.isNotEmpty() },
                                onCopy = { label, text -> copyToClipboard(label, text) }
                            )
                        }

                        // Color Palette Swatches Card (Photos)
                        val paletteColors = richDetails?.paletteColors.orEmpty()
                        if (!mediaItem.isVideo && paletteColors.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            ColorPaletteCard(
                                colors = paletteColors,
                                onCopyHex = { hex -> copyToClipboard("Color hex", hex) }
                            )
                        }

                        // Location & Option A Map Card (Photos AND geotagged Videos)
                        if (effectiveLat != null && effectiveLon != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LocationCard(
                                latitude = effectiveLat,
                                longitude = effectiveLon,
                                altitudeMeters = richDetails?.altitudeMeters,
                                locationName = effectivePlaceName,
                                isDarkTheme = isDarkTheme,
                                allowOnlineTiles = !isSecureItem,
                                onCopyCoordinates = {
                                    val coordStr = String.format(Locale.US, "%.6f, %.6f", effectiveLat, effectiveLon)
                                    copyToClipboard("Coordinates", coordStr)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        FilePathCard(
                            filePath = mediaItem.path,
                            albumName = mediaItem.bucketName.takeIf { it.isNotBlank() && !isSecureItem },
                            onCopyPath = { copyToClipboard("File path", mediaItem.path) }
                        )

                        Spacer(modifier = Modifier.height(24.dp + navBarsBottom))
                    }
                } else {
                    val baseDisplayName = overrideDisplayName ?: editableMeta?.displayName ?: mediaItem.displayName
                    val (origStem, ext) = remember(baseDisplayName) { MediaMetadataEditor.splitFileName(baseDisplayName) }
                    val baseDateMs = overrideDateTakenMs ?: editableMeta?.dateTakenMs ?: (mediaItem.dateAdded * 1000L)
                    val baseDesc = overrideDescription ?: editableMeta?.description ?: ""
                    val baseArtist = overrideArtist ?: editableMeta?.artist ?: richDetails?.artist ?: ""
                    val baseCopyright = overrideCopyright ?: editableMeta?.copyright ?: richDetails?.copyright ?: ""
                    val supportsExif = editableMeta?.supportsExifEdit ?: MediaMetadataEditor.supportsExifEdit(mediaItem)

                    val editedFormattedDateLine = remember(draftDateTakenMs, fullDateFormat) {
                        fullDateFormat.format(Date(draftDateTakenMs))
                    }
                    val editedFormattedTimeLine = remember(draftDateTakenMs, timeFormat) {
                        timeFormat.format(Date(draftDateTakenMs))
                    }
                    val resolvedName = MediaMetadataEditor.buildUpdatedDisplayName(draftStem, baseDisplayName)
                    val hasNameError = resolvedName == null
                    val parsedEditCoords = MediaMetadataEditor.parseCoordinates(draftLatText, draftLonText)
                    val hasGpsError = draftGpsMode == GpsEditorMode.EDIT && parsedEditCoords == null

                    val pendingChangeCount = listOf(
                        resolvedName != null && resolvedName != baseDisplayName,
                        abs(draftDateTakenMs - baseDateMs) >= 1000L,
                        supportsExif && draftDescription.trim() != baseDesc.trim(),
                        supportsExif && draftArtist.trim() != baseArtist.trim(),
                        supportsExif && draftCopyright.trim() != baseCopyright.trim(),
                        supportsExif && draftGpsMode != GpsEditorMode.KEEP
                    ).count { it }
                    val hasChanges = pendingChangeCount > 0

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
                            if (hasChanges) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = if (pendingChangeCount == 1) "1 pending change" else "$pendingChangeCount pending changes",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                    TextButton(
                                        onClick = { resetDraftFields() },
                                        enabled = !isSavingMetadata
                                    ) {
                                        Text("Reset all", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                            }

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
                                        ExpressiveEditTextField(
                                            value = draftStem,
                                            onValueChange = {
                                                draftStem = it
                                                saveErrorMessage = null
                                            },
                                            placeholder = origStem,
                                            singleLine = true,
                                            isError = hasNameError,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (ext.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                modifier = Modifier.height(52.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 14.dp)
                                                ) {
                                                    Text(
                                                        text = ext,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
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
                                                text = editedFormattedDateLine,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = editedFormattedTimeLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

                                    // Quick date/time shift & preset chips
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        EditorQuickChip(label = "-1 hr") {
                                            draftDateTakenMs = (draftDateTakenMs - 3_600_000L).coerceAtLeast(0L)
                                        }
                                        EditorQuickChip(label = "+1 hr") {
                                            draftDateTakenMs += 3_600_000L
                                        }
                                        EditorQuickChip(label = "Now") {
                                            draftDateTakenMs = System.currentTimeMillis()
                                        }
                                        if (abs(draftDateTakenMs - baseDateMs) >= 1000L) {
                                            EditorQuickChip(label = "Reset") {
                                                draftDateTakenMs = baseDateMs
                                            }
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
                                        ExpressiveEditTextField(
                                            value = draftDescription,
                                            onValueChange = {
                                                draftDescription = it
                                                saveErrorMessage = null
                                            },
                                            placeholder = "Add a caption or note",
                                            minLines = 2,
                                            maxLines = 4,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                // EXIF Author & Copyright Card (MIDDLE)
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
                                                unicode = FontIcons.CameraAlt,
                                                contentDescription = null,
                                                size = 20.sp,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Author & Copyright",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        ExpressiveEditTextField(
                                            value = draftArtist,
                                            onValueChange = {
                                                draftArtist = it
                                                saveErrorMessage = null
                                            },
                                            label = "Photographer / Author",
                                            placeholder = "e.g. Alex Rivera",
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        ExpressiveEditTextField(
                                            value = draftCopyright,
                                            onValueChange = {
                                                draftCopyright = it
                                                saveErrorMessage = null
                                            },
                                            label = "Copyright",
                                            placeholder = "e.g. © 2026 Alex Rivera",
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                // EXIF GPS Location Card (BOTTOM)
                                val hasExistingCoords = effectiveLat != null && effectiveLon != null
                                LaunchedEffect(draftGpsMode) {
                                    if (draftGpsMode == GpsEditorMode.EDIT) {
                                        kotlinx.coroutines.delay(240)
                                        editScrollState.animateScrollTo(editScrollState.maxValue)
                                    }
                                }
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
                                            val runPlaceSearch: () -> Unit = {
                                                val q = placeSearchQuery.trim()
                                                if (q.length >= 2 && !isSearchingPlaces) {
                                                    scope.launch {
                                                        isSearchingPlaces = true
                                                        placeSearchAttempted = true
                                                        placeSuggestions = MediaDetailsExtractor.searchPlaces(context, q)
                                                        isSearchingPlaces = false
                                                        kotlinx.coroutines.delay(80)
                                                        editScrollState.animateScrollTo(editScrollState.maxValue)
                                                    }
                                                }
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                // Free Geocoder place / city search bar
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    ExpressiveEditTextField(
                                                        value = placeSearchQuery,
                                                        onValueChange = {
                                                            placeSearchQuery = it
                                                            if (it.isBlank()) {
                                                                placeSuggestions = emptyList()
                                                                placeSearchAttempted = false
                                                            }
                                                        },
                                                        placeholder = "Search city, landmark, address",
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                        keyboardActions = KeyboardActions(onSearch = { runPlaceSearch() }),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    FilledTonalIconButton(
                                                        onClick = runPlaceSearch,
                                                        enabled = placeSearchQuery.trim().length >= 2 && !isSearchingPlaces,
                                                        modifier = Modifier.size(50.dp),
                                                        shape = RoundedCornerShape(16.dp)
                                                    ) {
                                                        if (isSearchingPlaces) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(18.dp),
                                                                strokeWidth = 2.dp
                                                            )
                                                        } else {
                                                            FontIcon(
                                                                unicode = FontIcons.Search,
                                                                contentDescription = "Search place",
                                                                size = 20.sp,
                                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                            )
                                                        }
                                                    }
                                                }

                                                if (placeSuggestions.isNotEmpty()) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        placeSuggestions.forEach { place ->
                                                            Surface(
                                                                onClick = {
                                                                    draftLatText = String.format(Locale.US, "%.6f", place.latitude)
                                                                    draftLonText = String.format(Locale.US, "%.6f", place.longitude)
                                                                    placeSuggestions = emptyList()
                                                                    placeSearchAttempted = false
                                                                    saveErrorMessage = null
                                                                },
                                                                shape = RoundedCornerShape(12.dp),
                                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                                modifier = Modifier.fillMaxWidth()
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    FontIcon(
                                                                        unicode = FontIcons.LocationOn,
                                                                        contentDescription = null,
                                                                        size = 16.sp,
                                                                        tint = MaterialTheme.colorScheme.primary
                                                                    )
                                                                    Column(modifier = Modifier.weight(1f)) {
                                                                        Text(
                                                                            text = place.title,
                                                                            style = MaterialTheme.typography.labelLarge,
                                                                            color = MaterialTheme.colorScheme.onSurface
                                                                        )
                                                                        if (place.subtitle.isNotBlank()) {
                                                                            Text(
                                                                                text = place.subtitle,
                                                                                style = MaterialTheme.typography.bodySmall,
                                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Ellipsis
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else if (placeSearchAttempted && !isSearchingPlaces) {
                                                    Text(
                                                        text = "No matching places found. Check network or refine query.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    ExpressiveEditTextField(
                                                        value = draftLatText,
                                                        onValueChange = { raw ->
                                                            // Auto-split "lat, lon" if pasted into Latitude
                                                            val splitMatch = Regex("""^\s*([+-]?\d+(?:\.\d+)?)\s*,\s*([+-]?\d+(?:\.\d+)?)\s*$""").matchEntire(raw)
                                                            if (splitMatch != null) {
                                                                draftLatText = splitMatch.groupValues[1]
                                                                draftLonText = splitMatch.groupValues[2]
                                                            } else {
                                                                draftLatText = raw
                                                            }
                                                            saveErrorMessage = null
                                                        },
                                                        label = "Latitude",
                                                        singleLine = true,
                                                        isError = hasGpsError,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    ExpressiveEditTextField(
                                                        value = draftLonText,
                                                        onValueChange = {
                                                            draftLonText = it
                                                            saveErrorMessage = null
                                                        },
                                                        label = "Longitude",
                                                        singleLine = true,
                                                        isError = hasGpsError,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }

                                        val editModeMapCoords: Pair<Double, Double>? = when (draftGpsMode) {
                                            GpsEditorMode.KEEP -> if (effectiveLat != null && effectiveLon != null) effectiveLat to effectiveLon else null
                                            GpsEditorMode.EDIT -> parsedEditCoords
                                            GpsEditorMode.REMOVE -> null
                                        }
                                        AnimatedVisibility(
                                            visible = editModeMapCoords != null,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            editModeMapCoords?.let { (lat, lon) ->
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 2.dp)
                                                ) {
                                                    SlippyMapPreviewBox(
                                                        latitude = lat,
                                                        longitude = lon,
                                                        zoom = 15,
                                                        isDarkTheme = isDarkTheme,
                                                        allowOnlineTiles = true,
                                                        height = 128.dp
                                                    )
                                                }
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

        val visibleBottomPadding = if (isEditingMetadata) {
            navBarsBottom + 16.dp
        } else {
            navBarsBottom + bottomVisibleOffsetDp + 16.dp
        }
        MetadataSavedFeedbackHost(
            feedback = metadataFeedback,
            bottomPadding = visibleBottomPadding,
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
    badgeText: String? = null,
    onCopy: (() -> Unit)? = null,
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
                .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FontIcon(
                unicode = icon,
                contentDescription = null,
                size = 22.sp,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                SelectionContainer {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (onCopy != null) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(36.dp)
                ) {
                    FontIcon(
                        unicode = FontIcons.Copy,
                        contentDescription = "Copy $label",
                        size = 18.sp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecsInfoCard(
    mediaItem: MediaItem,
    richDetails: MediaRichDetails?,
    position: DetailCardPosition
) {
    val sizeFormatted = formatReadableSize(mediaItem.size)

    Surface(
        shape = detailCardShape(position),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FontIcon(
                unicode = FontIcons.Info,
                contentDescription = null,
                size = 22.sp,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "File Specifications",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SpecPill(text = sizeFormatted)
                    if (!mediaItem.isVideo && mediaItem.width > 0 && mediaItem.height > 0) {
                        val megapixels = (mediaItem.width * mediaItem.height) / 1_000_000.0
                        SpecPill(text = String.format(Locale.US, "%.1f MP", megapixels))
                    }
                    if (mediaItem.width > 0 && mediaItem.height > 0) {
                        SpecPill(text = "${mediaItem.width} × ${mediaItem.height}")
                    }
                    richDetails?.aspectRatioLabel?.let { ratio ->
                        SpecPill(text = ratio)
                    }
                    if (mediaItem.isVideo) {
                        val durationText = richDetails?.durationLabel
                            ?: if (mediaItem.duration > 0L) MediaDetailsExtractor.formatDuration(mediaItem.duration) else null
                        durationText?.let { SpecPill(text = it) }
                    }
                    richDetails?.capabilityTags?.forEach { spec ->
                        SpecPill(text = spec, highlighted = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraCaptureCard(details: MediaRichDetails) {
    val metricItems = buildList {
        details.aperture?.let { add("Aperture" to it) }
        details.shutterSpeed?.let { add("Shutter" to it) }
        val focalCombined = listOfNotNull(details.focalLength, details.focalLength35mm).joinToString(" • ").ifBlank { null }
        focalCombined?.let { add("Focal Length" to it) }
        details.iso?.let { add("ISO" to it.removePrefix("ISO ")) }
        details.exposureBias?.let { add("Exposure" to it) }
        details.exposureProgram?.let { add("Mode" to it) }
        details.meteringMode?.let { add("Metering" to it) }
        details.flashLabel?.let { add("Flash" to it) }
        details.whiteBalance?.let { add("White Balance" to it) }
        details.colorSpace?.let { add("Color" to it) }
    }

    Surface(
        shape = detailCardShape(DetailCardPosition.SINGLE),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FontIcon(
                    unicode = FontIcons.CameraAlt,
                    contentDescription = null,
                    size = 22.sp,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = details.cameraMakeModel ?: "Camera Settings",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!details.lensModel.isNullOrBlank()) {
                        Text(
                            text = details.lensModel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (metricItems.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    metricItems.forEach { (title, value) ->
                        MetadataMetricTile(label = title, value = value)
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTechnicalCard(details: MediaRichDetails) {
    val metricItems = buildList {
        details.durationLabel?.let { add("Duration" to it) }
        details.fpsLabel?.let { add("Frame Rate" to it) }
        details.bitrateLabel?.let { add("Bitrate" to it) }
        details.videoCodec?.let { add("Video Codec" to it) }
        details.audioSummary?.let { add("Audio" to it) }
        details.hdrFormat?.let { add("Dynamic Range" to it) }
    }

    Surface(
        shape = detailCardShape(DetailCardPosition.SINGLE),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FontIcon(
                    unicode = FontIcons.VideoLibrary,
                    contentDescription = null,
                    size = 22.sp,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Video & Audio",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (!details.hdrFormat.isNullOrBlank()) {
                    SpecPill(text = details.hdrFormat, highlighted = true)
                }
            }

            if (metricItems.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    metricItems.forEach { (title, value) ->
                        MetadataMetricTile(label = title, value = value)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataMetricTile(
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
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
private fun SpecPill(
    text: String,
    highlighted: Boolean = false
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        },
        modifier = Modifier.height(28.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Option A Map & Location Card Component:
 * Renders a full-card 2x2 OpenStreetMap tile mosaic via explicit Compose Layout centered on exact
 * GPS coordinates, with +/- zoom controls, offline canvas fallback, Geocoder place name & Copy.
 */
@Composable
private fun LocationCard(
    latitude: Double,
    longitude: Double,
    altitudeMeters: Double?,
    locationName: String,
    isDarkTheme: Boolean,
    allowOnlineTiles: Boolean,
    onCopyCoordinates: () -> Unit
) {
    val context = LocalContext.current
    var mapZoom by remember(latitude, longitude) { mutableIntStateOf(15) }
    val coordsText = remember(latitude, longitude, altitudeMeters) {
        val base = String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
        val altText = altitudeMeters?.let { " • ${it.roundToInt()} m" }.orEmpty()
        base + altText
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                try {
                    com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
                    val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(locationName)})")
                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                } catch (_: Exception) {
                    try {
                        val osmUrl = Uri.parse("https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=16/$latitude/$longitude")
                        context.startActivity(Intent(Intent.ACTION_VIEW, osmUrl))
                    } catch (_: Exception) {
                        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
                        android.widget.Toast.makeText(context, "No maps or browser app available", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                SlippyMapPreviewBox(
                    latitude = latitude,
                    longitude = longitude,
                    zoom = mapZoom,
                    isDarkTheme = isDarkTheme,
                    allowOnlineTiles = allowOnlineTiles,
                    height = 160.dp
                )

                // Quick in-card Zoom -/+ controls
                if (allowOnlineTiles) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = mapZoom > 11) {
                                        mapZoom = (mapZoom - 1).coerceAtLeast(11)
                                    }
                            ) {
                                Text(
                                    text = "−",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mapZoom > 11) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = mapZoom < 18) {
                                        mapZoom = (mapZoom + 1).coerceAtMost(18)
                                    }
                            ) {
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mapZoom < 18) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }
            }

            // Location name, coordinates & copy button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FontIcon(
                    unicode = FontIcons.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    size = 22.sp,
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
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = coordsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onCopyCoordinates,
                    modifier = Modifier.size(36.dp)
                ) {
                    FontIcon(
                        unicode = FontIcons.Copy,
                        contentDescription = "Copy coordinates",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 18.sp
                    )
                }

                FontIcon(
                    unicode = FontIcons.KeyboardArrowRight,
                    contentDescription = "Open in Maps",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 20.sp
                )
            }
        }
    }
}

@Composable
private fun SlippyMapPreviewBox(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    isDarkTheme: Boolean,
    allowOnlineTiles: Boolean,
    height: Dp
) {
    val context = LocalContext.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val accentLineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val mapSpec = remember(latitude, longitude, isDarkTheme, zoom) {
        MediaDetailsExtractor.buildSlippyMapGrid(
            latitude = latitude,
            longitude = longitude,
            isDarkTheme = isDarkTheme,
            zoom = zoom
        )
    }
    val userAgent = remember {
        "PixelGallery/${com.prantiux.pixelgallery.BuildConfig.VERSION_NAME} (Android)"
    }
    val darkMapColorFilter = remember(isDarkTheme) {
        if (isDarkTheme) {
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.517f, -1.287f, -0.130f, 0f, 235f,
                        -0.383f, -0.387f, -0.130f, 0f, 235f,
                        -0.383f, -1.287f, 0.770f, 0f, 235f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        // Instant offline coordinate-grid fallback underneath tiles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 8
            val rows = 5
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
            drawCircle(accentLineColor, radius = 30.dp.toPx(), center = Offset(cx, cy))
            drawCircle(accentLineColor, radius = 52.dp.toPx(), center = Offset(cx, cy))
        }

        // Explicit Layout places each of the 2x2 tiles edge-to-edge without requiredSize centering shifts
        if (allowOnlineTiles) {
            Layout(
                content = {
                    mapSpec.tileUrls.forEach { url ->
                        val request = remember(url, userAgent) {
                            ImageRequest.Builder(context)
                                .data(url)
                                .addHeader("User-Agent", userAgent)
                                .crossfade(200)
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            colorFilter = darkMapColorFilter
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { measurables, constraints ->
                val cardW = constraints.maxWidth
                val cardH = constraints.maxHeight
                val tileSize = cardW
                val tileConstraints = Constraints.fixed(tileSize, tileSize)
                val placeables = measurables.map { it.measure(tileConstraints) }
                val mosaicPx = tileSize * 2f
                val shiftX = (cardW * 0.5f - mapSpec.pinNormX * mosaicPx).roundToInt()
                val shiftY = (cardH * 0.5f - mapSpec.pinNormY * mosaicPx).roundToInt()
                layout(cardW, cardH) {
                    placeables.forEachIndexed { idx, placeable ->
                        val col = idx % 2
                        val row = idx / 2
                        placeable.place(
                            x = shiftX + col * tileSize,
                            y = shiftY + row * tileSize
                        )
                    }
                }
            }
        }

        // Center pin marker with soft radial halo
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(
                        MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                        CircleShape
                    )
            )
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
                        size = 18.sp,
                        filled = true
                    )
                }
            }
        }

        if (allowOnlineTiles) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                Text(
                    text = "© OpenStreetMap",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CreditsInfoCard(
    artist: String?,
    copyright: String?,
    onCopy: (String, String) -> Unit
) {
    Surface(
        shape = detailCardShape(DetailCardPosition.SINGLE),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Credits & Rights",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (artist != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Author",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SelectionContainer {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = { onCopy("Author", artist) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        FontIcon(
                            unicode = FontIcons.Copy,
                            contentDescription = "Copy author",
                            size = 16.sp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (copyright != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Copyright",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SelectionContainer {
                            Text(
                                text = copyright,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = { onCopy("Copyright", copyright) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        FontIcon(
                            unicode = FontIcons.Copy,
                            contentDescription = "Copy copyright",
                            size = 16.sp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorPaletteCard(
    colors: List<Int>,
    onCopyHex: (String) -> Unit
) {
    Surface(
        shape = detailCardShape(DetailCardPosition.SINGLE),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Color Palette",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                colors.forEach { rgb ->
                    val hex = remember(rgb) {
                        String.format(Locale.US, "#%06X", 0xFFFFFF and rgb)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onCopyHex(hex) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(rgb))
                        )
                        Text(
                            text = hex,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorQuickChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ExpressiveEditTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = label?.let { text -> { Text(text, style = MaterialTheme.typography.labelMedium) } },
        placeholder = placeholder?.let { text ->
            {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            }
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent
        ),
        modifier = modifier.bringIntoViewOnFocus()
    )
}

/**
 * File Path Card Component
 * Displays full wrapped & selectable path (never truncated) with album badge and one-tap Copy.
 */
@Composable
private fun FilePathCard(
    filePath: String,
    albumName: String?,
    onCopyPath: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = detailCardShape(DetailCardPosition.SINGLE),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FontIcon(
                unicode = FontIcons.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                size = 22.sp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "File Location",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!albumName.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = albumName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                SelectionContainer {
                    Text(
                        text = filePath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )
                }
            }

            IconButton(
                onClick = onCopyPath,
                modifier = Modifier.size(36.dp)
            ) {
                FontIcon(
                    unicode = FontIcons.Copy,
                    contentDescription = "Copy file path",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 18.sp
                )
            }
        }
    }
}

private fun formatReadableSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.roundToInt()} KB"
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

private fun buildCopySummary(
    displayName: String,
    dateLine: String,
    mediaItem: MediaItem,
    richDetails: MediaRichDetails?,
    lat: Double?,
    lon: Double?,
    placeName: String?
): String = buildString {
    appendLine(displayName)
    appendLine("Date: $dateLine")
    val specParts = buildList {
        add(formatReadableSize(mediaItem.size))
        if (mediaItem.width > 0 && mediaItem.height > 0) add("${mediaItem.width}x${mediaItem.height}")
        richDetails?.formatBadge?.let { add(it) }
        richDetails?.durationLabel?.let { add(it) }
    }
    appendLine("Specs: ${specParts.joinToString(" • ")}")
    val camParts = listOfNotNull(
        richDetails?.cameraMakeModel,
        richDetails?.aperture,
        richDetails?.shutterSpeed,
        richDetails?.focalLength,
        richDetails?.iso
    )
    if (camParts.isNotEmpty()) {
        appendLine("Camera: ${camParts.joinToString(" • ")}")
    }
    if (lat != null && lon != null) {
        val coords = String.format(Locale.US, "%.6f, %.6f", lat, lon)
        appendLine("Location: ${if (!placeName.isNullOrBlank()) "$placeName ($coords)" else coords}")
    }
    append("Path: ${mediaItem.path}")
}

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
