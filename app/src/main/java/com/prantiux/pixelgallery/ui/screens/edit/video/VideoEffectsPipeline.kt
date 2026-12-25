package com.prantiux.pixelgallery.ui.screens.edit.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLES20
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SingleFrameGlShaderProgram
import androidx.media3.effect.TextureOverlay
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds synchronized Media3 video GlEffects and audio processors used by both live ExoPlayer
 * preview and Media3 Transformer export so preview and exported video match frame-for-frame.
 */
@OptIn(UnstableApi::class)
object VideoEffectsPipeline {

    fun buildVideoEffects(
        snapshot: VideoEditSnapshot,
        sourceMeta: VideoSourceMetadata?,
        forExport: Boolean,
        exportConfig: VideoExportConfig = VideoExportConfig()
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        val trimmedDurationUs = ((snapshot.trimEndMs - snapshot.trimStartMs).coerceAtLeast(500L)) * 1000L

        // 1. Rotate, Straighten (with auto-zoom to hide black corners) & Flip FIRST — matches screen space!
        val crop = snapshot.crop
        val totalRotation = crop.rotationDegrees + crop.straightenDegrees
        val (postRotW, postRotH) = VideoCropMath.displaySize(
            sourceMeta?.width ?: 1080,
            sourceMeta?.height ?: 1920,
            crop.rotationDegrees
        )
        val straightenZoom = VideoCropMath.straightenAutoZoom(postRotW, postRotH, crop.straightenDegrees)
        if (abs(totalRotation) > 0.05f || crop.flipHorizontal || crop.flipVertical || straightenZoom > 1.001f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(-totalRotation)
                    .setScale(
                        (if (crop.flipHorizontal) -1f else 1f) * straightenZoom,
                        (if (crop.flipVertical) -1f else 1f) * straightenZoom
                    )
                    .build()
            )
        }

        // 2. Crop SECOND (Normalized Device Coordinates [-1, 1] in post-rotation screen space)
        if (crop.left > 0.002f || crop.top > 0.002f || crop.right < 0.998f || crop.bottom < 0.998f) {
            val ndcLeft = (crop.left * 2f - 1f).coerceIn(-1f, 0.95f)
            val ndcRight = (crop.right * 2f - 1f).coerceIn(ndcLeft + 0.05f, 1f)
            val ndcTop = (1f - crop.top * 2f).coerceIn(-0.95f, 1f)
            val ndcBottom = (1f - crop.bottom * 2f).coerceIn(-1f, ndcTop - 0.05f)
            effects.add(Crop(ndcLeft, ndcRight, ndcBottom, ndcTop))
        }

        // 3. Export target resolution cap (aspect-preserving)
        if (forExport && exportConfig.resolution.maxShortSidePx != null && sourceMeta != null) {
            val cropW = (postRotW * (crop.right - crop.left)).roundToInt().coerceAtLeast(2)
            val cropH = (postRotH * (crop.bottom - crop.top)).roundToInt().coerceAtLeast(2)
            val shortSide = min(cropW, cropH)
            val cap = exportConfig.resolution.maxShortSidePx
            if (shortSide > cap) {
                val scale = cap.toFloat() / shortSide.toFloat()
                val targetHeightEven = ((cropH * scale).roundToInt() / 2 * 2).coerceAtLeast(2)
                effects.add(Presentation.createForHeight(targetHeightEven))
            }
        }

        // 4. Motion transformation (Zoom In / Out / Pan / Ken Burns)
        if (snapshot.motion != VideoMotionPreset.NONE && snapshot.motion != VideoMotionPreset.FADE_IN_OUT) {
            effects.add(
                MotionMatrixEffect(
                    preset = snapshot.motion,
                    intensity = snapshot.motionIntensity.coerceIn(0.2f, 1.5f),
                    durationUs = trimmedDurationUs
                )
            )
        }

        // 5. Combined GPU Color Grading + Filter + Vignette + Film Grain + Glitch + Sharpness + Fade
        val params = LiveVideoGradeParams()
        params.updateFrom(snapshot, sourceMeta)

        val needsShader = abs(params.brightness) > 0.004f ||
            abs(params.exposure) > 0.004f ||
            abs(params.contrast) > 0.004f ||
            abs(params.saturation) > 0.004f ||
            abs(params.warmth) > 0.004f ||
            abs(params.tint) > 0.004f ||
            abs(params.highlights) > 0.004f ||
            abs(params.shadows) > 0.004f ||
            params.sharpness > 0.004f ||
            params.vignette > 0.004f ||
            params.blur > 0.004f ||
            params.grain > 0.004f ||
            params.glitch > 0.004f ||
            params.grayscale > 0.004f ||
            params.fadeInOut

        if (needsShader) {
            effects.add(VideoGradeGlEffect(params = params))
        }

        // 7. Text Overlays: during live preview we render an interactive Compose overlay so user
        // can drag/edit directly; during Transformer export we burn them cleanly into video frames.
        if (forExport && snapshot.textOverlays.isNotEmpty()) {
            val overlays = mutableListOf<TextureOverlay>()
            snapshot.textOverlays.forEach { item ->
                if (item.text.isNotBlank()) {
                    overlays.add(createTimedTextBitmapOverlay(item, snapshot.trimStartMs))
                }
            }
            if (overlays.isNotEmpty()) {
                effects.add(OverlayEffect(overlays))
            }
        }

        return effects
    }

    /**
     * Builds only geometry / blur effects (Crop, Rotate, Flip, Motion, GaussianBlur)
     * so live color grading can run through a persistent zero-recreation [LiveVideoGradeParams] shader.
     */
    fun buildStructuralEffects(
        snapshot: VideoEditSnapshot,
        sourceMeta: VideoSourceMetadata?
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        val trimmedDurationUs = ((snapshot.trimEndMs - snapshot.trimStartMs).coerceAtLeast(500L)) * 1000L

        val crop = snapshot.crop
        val totalRotation = crop.rotationDegrees + crop.straightenDegrees
        val (postRotW, postRotH) = VideoCropMath.displaySize(
            sourceMeta?.width ?: 1080,
            sourceMeta?.height ?: 1920,
            crop.rotationDegrees
        )
        val straightenZoom = VideoCropMath.straightenAutoZoom(postRotW, postRotH, crop.straightenDegrees)
        if (abs(totalRotation) > 0.05f || crop.flipHorizontal || crop.flipVertical || straightenZoom > 1.001f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(-totalRotation)
                    .setScale(
                        (if (crop.flipHorizontal) -1f else 1f) * straightenZoom,
                        (if (crop.flipVertical) -1f else 1f) * straightenZoom
                    )
                    .build()
            )
        }

        if (crop.left > 0.002f || crop.top > 0.002f || crop.right < 0.998f || crop.bottom < 0.998f) {
            val ndcLeft = (crop.left * 2f - 1f).coerceIn(-1f, 0.95f)
            val ndcRight = (crop.right * 2f - 1f).coerceIn(ndcLeft + 0.05f, 1f)
            val ndcTop = (1f - crop.top * 2f).coerceIn(-0.95f, 1f)
            val ndcBottom = (1f - crop.bottom * 2f).coerceIn(-1f, ndcTop - 0.05f)
            effects.add(Crop(ndcLeft, ndcRight, ndcBottom, ndcTop))
        }

        if (snapshot.motion != VideoMotionPreset.NONE && snapshot.motion != VideoMotionPreset.FADE_IN_OUT) {
            effects.add(
                MotionMatrixEffect(
                    preset = snapshot.motion,
                    intensity = snapshot.motionIntensity.coerceIn(0.2f, 1.5f),
                    durationUs = trimmedDurationUs
                )
            )
        }

        return effects
    }

    fun createLiveGradeEffect(params: LiveVideoGradeParams): Effect = VideoGradeGlEffect(params)

    fun buildConstantSpeedProvider(speed: Float): SpeedProvider {
        val safeSpeed = speed.coerceIn(0.25f, 4f)
        return object : SpeedProvider {
            override fun getSpeed(presentationTimeUs: Long): Float = safeSpeed
            override fun getNextSpeedChangeTimeUs(presentationTimeUs: Long): Long = C.TIME_UNSET
        }
    }

    private fun createTimedTextBitmapOverlay(item: VideoTextOverlayItem, trimStartMs: Long): BitmapOverlay {
        val renderedBitmap = renderTextItemToBitmap(item)
        val ndcX = (item.normalizedX * 2f - 1f).coerceIn(-0.96f, 0.96f)
        val ndcY = (1f - item.normalizedY * 2f).coerceIn(-0.96f, 0.96f)

        val visibleSettings = OverlaySettings.Builder()
            .setBackgroundFrameAnchor(ndcX, ndcY)
            .setOverlayFrameAnchor(0f, 0f)
            .setRotationDegrees(-item.rotationDeg)
            .setAlphaScale(1f)
            .build()

        val hiddenSettings = OverlaySettings.Builder()
            .setBackgroundFrameAnchor(ndcX, ndcY)
            .setOverlayFrameAnchor(0f, 0f)
            .setAlphaScale(0f)
            .build()

        val safeTrimStart = trimStartMs.coerceAtLeast(0L)
        val startUs = (item.startMs - safeTrimStart).coerceAtLeast(0L) * 1000L
        val endUs = if (item.endMs >= Long.MAX_VALUE / 2000L) Long.MAX_VALUE else ((item.endMs - safeTrimStart).coerceAtLeast(0L)) * 1000L

        return object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap = renderedBitmap

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                return if (presentationTimeUs in startUs..endUs) visibleSettings else hiddenSettings
            }
        }
    }

    private fun renderTextItemToBitmap(item: VideoTextOverlayItem): Bitmap {
        val scalePx = 2.6f
        val textSizePx = item.sizeSp * scalePx
        val typeface = when (item.fontStyle) {
            VideoTextFontStyle.SANS_BOLD -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            VideoTextFontStyle.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            VideoTextFontStyle.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            VideoTextFontStyle.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.colorArgb
            textSize = textSizePx
            this.typeface = typeface
            if (item.backgroundStyle == VideoTextBackgroundStyle.NONE) {
                setShadowLayer(8f, 0f, 3f, android.graphics.Color.argb(185, 0, 0, 0))
            }
        }

        val maxLayoutWidth = 920
        val desiredLineWidth = paint.measureText(item.text).roundToInt().coerceIn(48, maxLayoutWidth)
        val layoutAlign = when (item.alignment) {
            VideoTextAlignment.START -> Layout.Alignment.ALIGN_NORMAL
            VideoTextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            VideoTextAlignment.END -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val layout = StaticLayout.Builder
            .obtain(item.text, 0, item.text.length, paint, desiredLineWidth)
            .setAlignment(layoutAlign)
            .build()

        val hasBox = item.backgroundStyle != VideoTextBackgroundStyle.NONE
        val padX = if (hasBox) 36 else 16
        val padY = if (hasBox) 22 else 12
        val bmpW = (layout.width + padX * 2).coerceAtLeast(32)
        val bmpH = (layout.height + padY * 2).coerceAtLeast(32)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val isDarkText = isColorDark(item.colorArgb)
        val rect = RectF(3f, 3f, bmpW.toFloat() - 3f, bmpH.toFloat() - 3f)
        when (item.backgroundStyle) {
            VideoTextBackgroundStyle.NONE -> Unit
            VideoTextBackgroundStyle.PILL -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkText) {
                        android.graphics.Color.argb(200, 255, 255, 255)
                    } else {
                        android.graphics.Color.argb(165, 16, 18, 24)
                    }
                }
                canvas.drawRoundRect(rect, bmpH * 0.35f, bmpH * 0.35f, bgPaint)
            }
            VideoTextBackgroundStyle.SOLID -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkText) {
                        android.graphics.Color.rgb(255, 255, 255)
                    } else {
                        android.graphics.Color.rgb(20, 22, 27)
                    }
                }
                canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
            }
            VideoTextBackgroundStyle.OUTLINE -> {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                    color = if (isDarkText) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                }
                canvas.drawRoundRect(rect, 22f, 22f, strokePaint)
            }
        }
        canvas.save()
        canvas.translate(padX.toFloat(), padY.toFloat())
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }
}

@OptIn(UnstableApi::class)
private class MotionMatrixEffect(
    private val preset: VideoMotionPreset,
    private val intensity: Float,
    private val durationUs: Long
) : MatrixTransformation {
    override fun getMatrix(presentationTimeUs: Long): Matrix {
        val safeDur = durationUs.coerceAtLeast(1_000_000L).toFloat()
        val t = (presentationTimeUs.coerceAtLeast(0L) / safeDur).coerceIn(0f, 1f)
        // Smooth ease-in-out
        val smooth = t * t * (3f - 2f * t)
        return Matrix().apply {
            when (preset) {
                VideoMotionPreset.ZOOM_IN -> {
                    val s = 1f + 0.30f * intensity * smooth
                    postScale(s, s)
                }
                VideoMotionPreset.ZOOM_OUT -> {
                    val maxS = 1f + 0.30f * intensity
                    val s = maxS - 0.30f * intensity * smooth
                    postScale(s, s)
                }
                VideoMotionPreset.PAN_RIGHT -> {
                    val s = 1f + 0.24f * intensity
                    postScale(s, s)
                    val travel = 0.18f * intensity
                    postTranslate(-travel + 2f * travel * smooth, 0f)
                }
                VideoMotionPreset.PAN_LEFT -> {
                    val s = 1f + 0.24f * intensity
                    postScale(s, s)
                    val travel = 0.18f * intensity
                    postTranslate(travel - 2f * travel * smooth, 0f)
                }
                VideoMotionPreset.KEN_BURNS -> {
                    val s = 1.08f + 0.24f * intensity * smooth
                    postScale(s, s)
                    val pan = 0.10f * intensity * (smooth - 0.5f)
                    postTranslate(pan, -pan * 0.65f)
                }
                VideoMotionPreset.NONE, VideoMotionPreset.FADE_IN_OUT -> Unit
            }
        }
    }
}

/**
 * Mutable thread-safe uniform holder read on every GL frame so adjusting sliders in live preview
 * updates colors immediately without tearing down Media3's VideoFrameProcessor graph.
 */
class LiveVideoGradeParams {
    @Volatile var brightness: Float = 0f
    @Volatile var exposure: Float = 0f
    @Volatile var contrast: Float = 0f
    @Volatile var saturation: Float = 0f
    @Volatile var warmth: Float = 0f
    @Volatile var tint: Float = 0f
    @Volatile var highlights: Float = 0f
    @Volatile var shadows: Float = 0f
    @Volatile var sharpness: Float = 0f
    @Volatile var vignette: Float = 0f
    @Volatile var blur: Float = 0f
    @Volatile var grain: Float = 0f
    @Volatile var glitch: Float = 0f
    @Volatile var grayscale: Float = 0f
    @Volatile var fadeInOut: Boolean = false
    @Volatile var durationUs: Long = 1_000_000L

    fun updateFrom(snapshot: VideoEditSnapshot, @Suppress("UNUSED_PARAMETER") sourceMeta: VideoSourceMetadata? = null) {
        val f = snapshot.filter
        val fi = if (f == VideoFilterPreset.NONE) 0f else snapshot.filterIntensity.coerceIn(0f, 1f)
        val adj = snapshot.adjustments
        brightness = (adj.brightness + f.brightness * fi).coerceIn(-0.85f, 0.85f)
        exposure = adj.exposure.coerceIn(-0.85f, 0.85f)
        contrast = (adj.contrast + f.contrast * fi).coerceIn(-0.75f, 0.95f)
        saturation = (adj.saturation + f.saturation * fi).coerceIn(-1f, 1f)
        warmth = (adj.warmth + f.warmth * fi).coerceIn(-1f, 1f)
        tint = (adj.tint + f.tint * fi).coerceIn(-1f, 1f)
        highlights = (adj.highlights + f.highlights * fi).coerceIn(-1f, 1f)
        shadows = (adj.shadows + f.shadows * fi).coerceIn(-1f, 1f)
        sharpness = adj.sharpness.coerceIn(0f, 1f)
        vignette = (snapshot.effects.vignette + f.vignette * fi).coerceIn(0f, 1f)
        blur = snapshot.effects.blur.coerceIn(0f, 1f)
        grain = snapshot.effects.filmGrain.coerceIn(0f, 1f)
        glitch = snapshot.effects.glitch.coerceIn(0f, 1f)
        grayscale = if (f.grayscale) fi else 0f
        fadeInOut = snapshot.motion == VideoMotionPreset.FADE_IN_OUT
        durationUs = ((snapshot.trimEndMs - snapshot.trimStartMs).coerceAtLeast(500L)) * 1000L
    }

    fun reset() {
        brightness = 0f
        exposure = 0f
        contrast = 0f
        saturation = 0f
        warmth = 0f
        tint = 0f
        highlights = 0f
        shadows = 0f
        sharpness = 0f
        vignette = 0f
        blur = 0f
        grain = 0f
        glitch = 0f
        grayscale = 0f
        fadeInOut = false
    }
}

@OptIn(UnstableApi::class)
private class VideoGradeGlEffect(
    private val params: LiveVideoGradeParams
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return VideoGradeShaderProgram(
            useHdr = useHdr,
            params = params
        )
    }
}

@OptIn(UnstableApi::class)
private class VideoGradeShaderProgram(
    useHdr: Boolean,
    private val params: LiveVideoGradeParams
) : SingleFrameGlShaderProgram(useHdr) {

    private val glProgram: GlProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    private var texWidth = 1f
    private var texHeight = 1f
    private val texelSizeBuffer = FloatArray(2)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texWidth = inputWidth.coerceAtLeast(1).toFloat()
        texHeight = inputHeight.coerceAtLeast(1).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            val isIdentity = abs(params.brightness) <= 0.004f &&
                abs(params.exposure) <= 0.004f &&
                abs(params.contrast) <= 0.004f &&
                abs(params.saturation) <= 0.004f &&
                abs(params.warmth) <= 0.004f &&
                abs(params.tint) <= 0.004f &&
                abs(params.highlights) <= 0.004f &&
                abs(params.shadows) <= 0.004f &&
                params.sharpness <= 0.005f &&
                params.vignette <= 0.005f &&
                params.blur <= 0.005f &&
                params.grain <= 0.005f &&
                params.glitch <= 0.005f &&
                params.grayscale <= 0.004f &&
                !params.fadeInOut
            glProgram.setFloatUniform("uIsIdentity", if (isIdentity) 1f else 0f)
            if (isIdentity) {
                glProgram.bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                return
            }

            glProgram.setFloatUniform("uBrightness", params.brightness)
            glProgram.setFloatUniform("uExposure", params.exposure)
            glProgram.setFloatUniform("uContrast", 1f + params.contrast)
            glProgram.setFloatUniform("uSaturation", 1f + params.saturation)
            glProgram.setFloatUniform("uWarmth", params.warmth)
            glProgram.setFloatUniform("uTint", params.tint)
            glProgram.setFloatUniform("uHighlights", params.highlights)
            glProgram.setFloatUniform("uShadows", params.shadows)
            glProgram.setFloatUniform("uSharpness", params.sharpness)
            glProgram.setFloatUniform("uVignette", params.vignette)
            glProgram.setFloatUniform("uBlur", params.blur)
            glProgram.setFloatUniform("uGrain", params.grain)
            glProgram.setFloatUniform("uGlitch", params.glitch)
            glProgram.setFloatUniform("uGrayscale", params.grayscale)
            texelSizeBuffer[0] = 1f / texWidth
            texelSizeBuffer[1] = 1f / texHeight
            glProgram.setFloatsUniform("uTexelSize", texelSizeBuffer)

            val timeSec = (presentationTimeUs.coerceAtLeast(0L) / 1_000_000.0).toFloat()
            glProgram.setFloatUniform("uTimeSec", timeSec)

            val fadeFactor = if (params.fadeInOut) {
                val durSec = (params.durationUs.coerceAtLeast(1_000_000L) / 1_000_000f)
                val fadeLen = min(0.65f, durSec * 0.25f)
                val startFade = (timeSec / fadeLen).coerceIn(0f, 1f)
                val endFade = ((durSec - timeSec) / fadeLen).coerceIn(0f, 1f)
                min(startFade, endFade)
            } else {
                1f
            }
            glProgram.setFloatUniform("uFadeFactor", fadeFactor)

            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2((aFramePosition.x + 1.0) * 0.5, (aFramePosition.y + 1.0) * 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;
            uniform float uBrightness;
            uniform float uExposure;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uWarmth;
            uniform float uTint;
            uniform float uHighlights;
            uniform float uShadows;
            uniform float uSharpness;
            uniform float uVignette;
            uniform float uBlur;
            uniform float uGrain;
            uniform float uGlitch;
            uniform float uGrayscale;
            uniform float uFadeFactor;
            uniform float uTimeSec;
            uniform vec2 uTexelSize;
            uniform float uIsIdentity;

            float randNoise(vec2 co) {
                return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                if (uIsIdentity > 0.5) {
                    gl_FragColor = texture2D(uTexSampler, uv);
                    return;
                }

                vec4 baseSample;
                if (uGlitch > 0.005) {
                    float shift = uGlitch * 0.024 * (0.5 + 0.5 * sin(uTimeSec * 14.0 + uv.y * 32.0));
                    vec4 centerS = texture2D(uTexSampler, uv);
                    float r = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), 0.0, 1.0)).r;
                    float b = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.0), 0.0, 1.0)).b;
                    float scanline = 1.0 - uGlitch * 0.24 * step(0.5, fract(uv.y * 75.0 + uTimeSec * 6.0));
                    baseSample = vec4(vec3(r, centerS.g, b) * scanline, centerS.a);
                } else {
                    baseSample = texture2D(uTexSampler, uv);
                }

                vec3 rgb = baseSample.rgb;

                // Fast single-pass 9-tap weighted blur (preserves glitch chromatic offset when both are active)
                if (uBlur > 0.005) {
                    vec2 stepUv = uTexelSize * (uBlur * 11.0);
                    float shiftG = (uGlitch > 0.005) ? uGlitch * 0.024 * (0.5 + 0.5 * sin(uTimeSec * 14.0 + uv.y * 32.0)) : 0.0;
                    float scanG = (uGlitch > 0.005) ? (1.0 - uGlitch * 0.24 * step(0.5, fract(uv.y * 75.0 + uTimeSec * 6.0))) : 1.0;
                    vec3 sum = rgb * 0.25;
                    sum += texture2D(uTexSampler, clamp(uv + vec2( stepUv.x, 0.0), 0.0, 1.0)).rgb * 0.125;
                    sum += texture2D(uTexSampler, clamp(uv + vec2(-stepUv.x, 0.0), 0.0, 1.0)).rgb * 0.125;
                    sum += texture2D(uTexSampler, clamp(uv + vec2(0.0,  stepUv.y), 0.0, 1.0)).rgb * 0.125;
                    sum += texture2D(uTexSampler, clamp(uv + vec2(0.0, -stepUv.y), 0.0, 1.0)).rgb * 0.125;
                    sum += texture2D(uTexSampler, clamp(uv + vec2( stepUv.x,  stepUv.y), 0.0, 1.0)).rgb * 0.0625;
                    sum += texture2D(uTexSampler, clamp(uv + vec2(-stepUv.x,  stepUv.y), 0.0, 1.0)).rgb * 0.0625;
                    sum += texture2D(uTexSampler, clamp(uv + vec2( stepUv.x, -stepUv.y), 0.0, 1.0)).rgb * 0.0625;
                    sum += texture2D(uTexSampler, clamp(uv + vec2(-stepUv.x, -stepUv.y), 0.0, 1.0)).rgb * 0.0625;
                    if (uGlitch > 0.005) {
                        vec3 glitchTint = vec3(
                            texture2D(uTexSampler, clamp(uv + vec2(shiftG, 0.0), 0.0, 1.0)).r,
                            sum.g,
                            texture2D(uTexSampler, clamp(uv - vec2(shiftG, 0.0), 0.0, 1.0)).b
                        ) * scanG;
                        rgb = mix(sum, glitchTint, 0.65);
                    } else {
                        rgb = sum;
                    }
                }

                // Subtle unsharp mask when sharpness > 0 (attenuated when blur is active so edges don't fight)
                if (uSharpness > 0.005 && uBlur < 0.05) {
                    vec3 n = texture2D(uTexSampler, clamp(uv + vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 s = texture2D(uTexSampler, clamp(uv - vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 e = texture2D(uTexSampler, clamp(uv + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 w = texture2D(uTexSampler, clamp(uv - vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 avg = (n + s + e + w) * 0.25;
                    rgb = clamp(rgb + (rgb - avg) * (uSharpness * 1.8), 0.0, 1.0);
                }

                // Exposure (photographic EV stops), brightness & contrast
                if (abs(uExposure) > 0.004) {
                    rgb = clamp(rgb * pow(2.0, uExposure * 1.5), 0.0, 1.0);
                }
                rgb = clamp(rgb + vec3(uBrightness), 0.0, 1.0);
                rgb = clamp((rgb - 0.5) * uContrast + 0.5, 0.0, 1.0);

                // Highlights & shadows lift/compress
                float lum = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                if (abs(uShadows) > 0.004) {
                    float shadowMask = (1.0 - lum) * (1.0 - lum);
                    rgb = clamp(rgb + vec3(uShadows * 0.45 * shadowMask), 0.0, 1.0);
                }
                if (abs(uHighlights) > 0.004) {
                    float highMask = lum * lum;
                    rgb = clamp(rgb + vec3(uHighlights * 0.45 * highMask), 0.0, 1.0);
                }

                // Warmth & Tint
                rgb.r = clamp(rgb.r + uWarmth * 0.18 + uTint * 0.08, 0.0, 1.0);
                rgb.g = clamp(rgb.g - uTint * 0.12, 0.0, 1.0);
                rgb.b = clamp(rgb.b - uWarmth * 0.18 + uTint * 0.08, 0.0, 1.0);

                // Saturation & optional filter grayscale blend
                float gray = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                rgb = clamp(mix(vec3(gray), rgb, uSaturation), 0.0, 1.0);
                if (uGrayscale > 0.004) {
                    float monoLum = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                    rgb = mix(rgb, vec3(monoLum), uGrayscale);
                }

                // Film grain
                if (uGrain > 0.005) {
                    float noise = (randNoise(uv * 220.0 + vec2(uTimeSec * 19.0)) - 0.5) * (uGrain * 0.36);
                    rgb = clamp(rgb + vec3(noise), 0.0, 1.0);
                }

                // Radial vignette
                if (uVignette > 0.005) {
                    float dist = distance(uv, vec2(0.5, 0.5));
                    float vig = smoothstep(0.28, 0.80, dist);
                    rgb *= 1.0 - (vig * uVignette * 0.92);
                }

                rgb *= uFadeFactor;
                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), baseSample.a);
            }
        """
    }
}

/**
 * Scales 16-bit PCM audio gain and optional fade-in / fade-out smoothly for export.
 */
@OptIn(UnstableApi::class)
class GainAndFadeAudioProcessor(
    private val gain: Float,
    private val fadeInMs: Long = 0L,
    private val fadeOutMs: Long = 0L,
    private val totalDurationMs: Long = 0L
) : BaseAudioProcessor() {

    private var processedFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Safely pass through non-16-bit PCM (float/24-bit) instead of crashing export
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        return super.isActive() && (abs(gain - 1f) > 0.01f || fadeInMs > 0L || fadeOutMs > 0L)
    }

    override fun onFlush() {
        processedFrames = 0L
    }

    override fun onReset() {
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outBuffer = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val bytesPerFrame = channels * 2

        while (inputBuffer.remaining() >= bytesPerFrame) {
            val currentTimeMs = (processedFrames * 1000L) / sampleRate
            var envelope = gain
            if (fadeInMs > 0L && currentTimeMs < fadeInMs) {
                envelope *= (currentTimeMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            }
            if (fadeOutMs > 0L && totalDurationMs > 0L && currentTimeMs > (totalDurationMs - fadeOutMs)) {
                val left = (totalDurationMs - currentTimeMs).coerceAtLeast(0L)
                envelope *= (left.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
            }

            for (ch in 0 until channels) {
                val sample = inputBuffer.short.toInt()
                val scaled = (sample * envelope).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuffer.putShort(scaled.toShort())
            }
            processedFrames++
        }

        // Copy any trailing byte if buffer was non-aligned
        while (inputBuffer.hasRemaining()) {
            outBuffer.put(inputBuffer.get())
        }
        outBuffer.flip()
    }
}
