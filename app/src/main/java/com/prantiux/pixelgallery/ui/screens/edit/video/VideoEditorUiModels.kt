package com.prantiux.pixelgallery.ui.screens.edit.video

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.prantiux.pixelgallery.ui.icons.FontIcons

enum class VideoEditorTab(val label: String, val iconUnicode: String) {
    TRIM("Trim", FontIcons.ContentCut),
    ADJUST("Adjust", FontIcons.Tune),
    FILTERS("Filters", FontIcons.AutoAwesome),
    AUDIO("Audio", FontIcons.VolumeUp),
    TEXT("Text", FontIcons.TextFields),
    SPEED("Speed", FontIcons.Speed),
    EFFECTS("Effects", FontIcons.BlurOn),
    MORE("More", FontIcons.MoreHoriz)
}

enum class VideoAdjustParam(
    val label: String,
    val min: Float,
    val max: Float,
    val defaultValue: Float
) {
    BRIGHTNESS("Brightness", -0.5f, 0.5f, 0f),
    CONTRAST("Contrast", -0.5f, 0.8f, 0f),
    SATURATION("Saturation", -1.0f, 1.0f, 0f),
    EXPOSURE("Exposure", -0.6f, 0.6f, 0f),
    WARMTH("Warmth", -1.0f, 1.0f, 0f),
    TINT("Tint", -1.0f, 1.0f, 0f),
    HIGHLIGHTS("Highlights", -1.0f, 1.0f, 0f),
    SHADOWS("Shadows", -1.0f, 1.0f, 0f),
    SHARPNESS("Sharpness", 0f, 1.0f, 0f)
}

enum class VideoAspectPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    CLASSIC_4_3("4:3", 4f / 3f)
}

enum class VideoFilterPreset(
    val label: String,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val shadows: Float = 0f,
    val highlights: Float = 0f,
    val vignette: Float = 0f,
    val grayscale: Boolean = false
) {
    NONE("Original"),
    VIVID("Vivid", brightness = 0.05f, contrast = 0.18f, saturation = 0.42f, warmth = 0.08f),
    WARM_GOLDEN("Golden", brightness = 0.06f, contrast = 0.08f, saturation = 0.22f, warmth = 0.48f),
    CINEMA("Cinema", brightness = -0.03f, contrast = 0.22f, saturation = -0.15f, warmth = 0.18f, shadows = 0.15f, vignette = 0.22f),
    MOODY("Moody", brightness = -0.10f, contrast = 0.26f, saturation = -0.28f, warmth = -0.24f, vignette = 0.30f),
    COOL_CRISP("Crisp", brightness = 0.04f, contrast = 0.16f, saturation = 0.12f, warmth = -0.28f),
    FADED_FILM("Film", brightness = 0.08f, contrast = -0.12f, saturation = -0.18f, warmth = 0.14f, shadows = 0.28f),
    MONO("B&W", contrast = 0.24f, grayscale = true),
    NOIR("Noir", brightness = -0.06f, contrast = 0.42f, vignette = 0.40f, grayscale = true)
}

enum class VideoMotionPreset(val label: String) {
    NONE("None"),
    ZOOM_IN("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    PAN_RIGHT("Pan Right"),
    PAN_LEFT("Pan Left"),
    KEN_BURNS("Ken Burns"),
    FADE_IN_OUT("Fade In/Out")
}

enum class VideoTextFontStyle(val label: String) {
    SANS_BOLD("Modern"),
    SERIF("Editorial"),
    MONO("Typewriter"),
    CONDENSED("Impact")
}

enum class VideoTextBackgroundStyle(val label: String) {
    NONE("Clean"),
    PILL("Pill"),
    SOLID("Solid"),
    OUTLINE("Outline");

    fun next(): VideoTextBackgroundStyle = entries[(ordinal + 1) % entries.size]
}

enum class VideoTextAlignment(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right");

    fun next(): VideoTextAlignment = entries[(ordinal + 1) % entries.size]
}

enum class VideoExportResolution(val label: String, val maxShortSidePx: Int?) {
    ORIGINAL("Original", null),
    HD_1080P("1080p", 1080),
    HD_720P("720p", 720),
    SD_480P("480p", 480)
}

enum class VideoExportCodec(val label: String, val mimeType: String) {
    H264("H.264 (Best compatibility)", "video/avc"),
    HEVC("HEVC / H.265 (Smaller size)", "video/hevc")
}

@Immutable
data class VideoTextOverlayItem(
    val id: Long,
    val text: String,
    val fontStyle: VideoTextFontStyle = VideoTextFontStyle.SANS_BOLD,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val sizeSp: Float = 26f,
    val hasBackgroundPill: Boolean = true,
    val backgroundStyle: VideoTextBackgroundStyle = if (hasBackgroundPill) VideoTextBackgroundStyle.PILL else VideoTextBackgroundStyle.NONE,
    val alignment: VideoTextAlignment = VideoTextAlignment.CENTER,
    val normalizedX: Float = 0.5f, // 0..1 inside video frame
    val normalizedY: Float = 0.78f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = Long.MAX_VALUE
)

@Immutable
data class VideoCropSpec(
    val aspectPreset: VideoAspectPreset = VideoAspectPreset.FREE,
    val left: Float = 0f,   // 0..1 normalized
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val straightenDegrees: Float = 0f, // -45..45 fine straighten
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false
) {
    val isModified: Boolean
        get() = left > 0.002f || top > 0.002f || right < 0.998f || bottom < 0.998f ||
            rotationDegrees != 0 || kotlin.math.abs(straightenDegrees) > 0.1f || flipHorizontal || flipVertical
}

@Immutable
data class VideoAdjustValues(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val exposure: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val sharpness: Float = 0f
) {
    fun get(param: VideoAdjustParam): Float = when (param) {
        VideoAdjustParam.BRIGHTNESS -> brightness
        VideoAdjustParam.CONTRAST -> contrast
        VideoAdjustParam.SATURATION -> saturation
        VideoAdjustParam.EXPOSURE -> exposure
        VideoAdjustParam.WARMTH -> warmth
        VideoAdjustParam.TINT -> tint
        VideoAdjustParam.HIGHLIGHTS -> highlights
        VideoAdjustParam.SHADOWS -> shadows
        VideoAdjustParam.SHARPNESS -> sharpness
    }

    fun set(param: VideoAdjustParam, value: Float): VideoAdjustValues = when (param) {
        VideoAdjustParam.BRIGHTNESS -> copy(brightness = value)
        VideoAdjustParam.CONTRAST -> copy(contrast = value)
        VideoAdjustParam.SATURATION -> copy(saturation = value)
        VideoAdjustParam.EXPOSURE -> copy(exposure = value)
        VideoAdjustParam.WARMTH -> copy(warmth = value)
        VideoAdjustParam.TINT -> copy(tint = value)
        VideoAdjustParam.HIGHLIGHTS -> copy(highlights = value)
        VideoAdjustParam.SHADOWS -> copy(shadows = value)
        VideoAdjustParam.SHARPNESS -> copy(sharpness = value)
    }

    val isModified: Boolean
        get() = brightness != 0f || contrast != 0f || saturation != 0f ||
            exposure != 0f || warmth != 0f || tint != 0f ||
            highlights != 0f || shadows != 0f || sharpness != 0f
}

@Immutable
data class VideoEffectsValues(
    val vignette: Float = 0f,    // 0..1
    val blur: Float = 0f,        // 0..1 (mapped to GaussianBlur radius)
    val filmGrain: Float = 0f,   // 0..1
    val glitch: Float = 0f       // 0..1 (chromatic aberration + scanline)
) {
    val isModified: Boolean
        get() = vignette > 0.005f || blur > 0.005f || filmGrain > 0.005f || glitch > 0.005f
}

@Immutable
data class VideoAudioSettings(
    val videoVolume: Float = 1f,        // 0f..2f
    val fadeInMs: Long = 0L,            // 0..3000
    val fadeOutMs: Long = 0L,           // 0..3000
    val musicUri: Uri? = null,
    val musicTitle: String? = null,
    val musicVolume: Float = 0.7f,      // 0f..1f
    val musicOffsetMs: Long = 0L,
    val autoDuckMusic: Boolean = true
) {
    val isModified: Boolean
        get() = videoVolume != 1f || fadeInMs > 0L || fadeOutMs > 0L || musicUri != null
}

@Immutable
data class VideoExportConfig(
    val resolution: VideoExportResolution = VideoExportResolution.ORIGINAL,
    val codec: VideoExportCodec = VideoExportCodec.H264,
    val muteExport: Boolean = false
)

@Immutable
data class VideoEditSnapshot(
    val trimStartMs: Long,
    val trimEndMs: Long,
    val crop: VideoCropSpec,
    val adjustments: VideoAdjustValues,
    val filter: VideoFilterPreset,
    val filterIntensity: Float,
    val effects: VideoEffectsValues,
    val motion: VideoMotionPreset,
    val motionIntensity: Float,
    val speed: Float,
    val preserveAudioPitch: Boolean,
    val audio: VideoAudioSettings,
    val textOverlays: List<VideoTextOverlayItem>
)

@Immutable
data class VideoSourceMetadata(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bitrateBps: Long,
    val fps: Int,
    val fileSizeBytes: Long,
    val hasAudio: Boolean
)

val TEXT_OVERLAY_PALETTE: List<Color> = listOf(
    Color.White,
    Color(0xFF111318), // Charcoal Black
    Color(0xFFFDE047), // Warm Yellow
    Color(0xFFFB923C), // Sunset Orange
    Color(0xFFF87171), // Coral Red
    Color(0xFFF472B6), // Rose Pink
    Color(0xFFC4B5FD), // Lavender
    Color(0xFF60A5FA), // Sky Blue
    Color(0xFF2DD4BF), // Teal
    Color(0xFF86EFAC)  // Mint Green
)
