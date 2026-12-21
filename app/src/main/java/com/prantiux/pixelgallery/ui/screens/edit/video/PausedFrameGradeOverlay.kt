package com.prantiux.pixelgallery.ui.screens.edit.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Decodes the exact ungraded source frame at [positionMs] off the UI thread so paused slider
 * adjustments render on a 100% still frame with zero ExoPlayer seeks or frame-boundary jitter.
 */
suspend fun decodeRawFrameAtPosition(
    context: Context,
    uri: Uri,
    positionMs: Long,
    maxDimensionPx: Int = 1080
): Bitmap? = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val timeUs = positionMs.coerceAtLeast(0L) * 1000L
        val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST,
                maxDimensionPx,
                maxDimensionPx
            ) ?: retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxDimensionPx,
                maxDimensionPx
            )
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
        frame
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

/**
 * Renders the paused [frameBitmap] with instant, zero-seek GPU grading matching
 * [VideoEffectsPipeline]'s OpenGL fragment shader 1:1.
 *
 * - Android 13+ (API 33+): uses hardware [RuntimeShader] (AGSL) for exact parity across all
 *   9 adjustments, filters, vignette, 9-tap blur, film grain, and glitch at 120fps.
 * - Android 12 (API 31–32): clean ColorMatrix + Compose blur + gradient vignette fallback.
 */
@Composable
fun PausedFrameGradeOverlay(
    frameBitmap: Bitmap,
    gradeParams: LiveVideoGradeParams,
    gradeVersion: Int,
    positionMs: Long,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(frameBitmap) { frameBitmap.asImageBitmap() }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember {
            runCatching { RuntimeShader(AGSL_VIDEO_GRADE_SHADER) }.getOrNull()
        }
        if (shader != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Read gradeVersion so Compose invalidates the RenderNode on every slider tick
                        @Suppress("UNUSED_EXPRESSION")
                        gradeVersion
                        val w = size.width.coerceAtLeast(1f)
                        val h = size.height.coerceAtLeast(1f)
                        shader.setFloatUniform("uResolution", w, h)
                        shader.setFloatUniform("uBrightness", gradeParams.brightness)
                        shader.setFloatUniform("uExposure", gradeParams.exposure)
                        shader.setFloatUniform("uContrast", 1f + gradeParams.contrast)
                        shader.setFloatUniform("uSaturation", 1f + gradeParams.saturation)
                        shader.setFloatUniform("uWarmth", gradeParams.warmth)
                        shader.setFloatUniform("uTint", gradeParams.tint)
                        shader.setFloatUniform("uHighlights", gradeParams.highlights)
                        shader.setFloatUniform("uShadows", gradeParams.shadows)
                        shader.setFloatUniform("uSharpness", gradeParams.sharpness)
                        shader.setFloatUniform("uVignette", gradeParams.vignette)
                        shader.setFloatUniform("uBlur", gradeParams.blur)
                        shader.setFloatUniform("uGrain", gradeParams.grain)
                        shader.setFloatUniform("uGlitch", gradeParams.glitch)
                        shader.setFloatUniform("uGrayscale", gradeParams.grayscale)
                        shader.setFloatUniform("uTimeSec", (positionMs.coerceAtLeast(0L) / 1000f))
                        renderEffect = RenderEffect
                            .createRuntimeShaderEffect(shader, "uContent")
                            .asComposeRenderEffect()
                    }
            )
            return
        }
    }

    // Android 12 (API 31–32) fallback
    val fallbackColorFilter = remember(gradeVersion) {
        buildFallbackColorFilter(gradeParams)
    }
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            colorFilter = fallbackColorFilter,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (gradeParams.blur > 0.01f) Modifier.blur((gradeParams.blur * 14f).dp)
                    else Modifier
                )
        )
        if (gradeParams.vignette > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = (gradeParams.vignette * 0.85f).coerceIn(0f, 0.92f))
                        )
                    )
                )
            }
        }
        if (gradeParams.grain > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x28B0A890).copy(alpha = (gradeParams.grain * 0.25f).coerceIn(0f, 0.3f)))
            )
        }
    }
}

private fun buildFallbackColorFilter(params: LiveVideoGradeParams): ColorFilter? {
    val hasTone = abs(params.brightness) > 0.004f ||
        abs(params.exposure) > 0.004f ||
        abs(params.contrast) > 0.004f ||
        abs(params.saturation) > 0.004f ||
        abs(params.warmth) > 0.004f ||
        abs(params.tint) > 0.004f ||
        params.grayscale > 0.004f
    if (!hasTone) return null

    val matrix = ColorMatrix()
    val sat = if (params.grayscale > 0.5f) 0f else (1f + params.saturation).coerceIn(0f, 2f)
    matrix.setToSaturation(sat)

    val exposureScale = Math.pow(2.0, (params.exposure * 1.5f).toDouble()).toFloat()
    val c = ((1f + params.contrast) * exposureScale).coerceIn(0.25f, 3f)
    val offset = params.brightness * 255f + (1f - (1f + params.contrast)) * 127.5f
    val rOff = offset + params.warmth * 45f + params.tint * 20f
    val gOff = offset - params.tint * 30f
    val bOff = offset - params.warmth * 45f + params.tint * 20f

    val tone = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, rOff,
            0f, c, 0f, 0f, gOff,
            0f, 0f, c, 0f, bOff,
            0f, 0f, 0f, 1f, 0f
        )
    )
    matrix.timesAssign(tone)
    return ColorFilter.colorMatrix(matrix)
}

private const val AGSL_VIDEO_GRADE_SHADER = """
    uniform shader uContent;
    uniform float2 uResolution;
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
    uniform float uTimeSec;

    float randNoise(float2 co) {
        return fract(sin(dot(co, float2(12.9898, 78.233))) * 43758.5453);
    }

    half4 main(float2 fragCoord) {
        float2 res = max(uResolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float pxScale = max(1.0, max(res.x, res.y) / 1080.0);

        half4 baseSample;
        if (uGlitch > 0.005) {
            float shiftPx = uGlitch * 0.024 * res.x * (0.5 + 0.5 * sin(uTimeSec * 14.0 + uv.y * 32.0));
            half4 centerS = uContent.eval(fragCoord);
            half r = uContent.eval(clamp(fragCoord + float2(shiftPx, 0.0), float2(0.0), res)).r;
            half b = uContent.eval(clamp(fragCoord - float2(shiftPx, 0.0), float2(0.0), res)).b;
            float scanline = 1.0 - uGlitch * 0.24 * step(0.5, fract(uv.y * 75.0 + uTimeSec * 6.0));
            baseSample = half4(half3(r, centerS.g, b) * half(scanline), centerS.a);
        } else {
            baseSample = uContent.eval(fragCoord);
        }

        float3 rgb = float3(baseSample.rgb);

        if (uBlur > 0.005) {
            float stepPx = uBlur * 11.0 * pxScale;
            float shiftPxG = (uGlitch > 0.005) ? uGlitch * 0.024 * res.x * (0.5 + 0.5 * sin(uTimeSec * 14.0 + uv.y * 32.0)) : 0.0;
            float scanG = (uGlitch > 0.005) ? (1.0 - uGlitch * 0.24 * step(0.5, fract(uv.y * 75.0 + uTimeSec * 6.0))) : 1.0;
            float3 sum = rgb * 0.25;
            sum += float3(uContent.eval(clamp(fragCoord + float2( stepPx, 0.0), float2(0.0), res)).rgb) * 0.125;
            sum += float3(uContent.eval(clamp(fragCoord + float2(-stepPx, 0.0), float2(0.0), res)).rgb) * 0.125;
            sum += float3(uContent.eval(clamp(fragCoord + float2(0.0,  stepPx), float2(0.0), res)).rgb) * 0.125;
            sum += float3(uContent.eval(clamp(fragCoord + float2(0.0, -stepPx), float2(0.0), res)).rgb) * 0.125;
            sum += float3(uContent.eval(clamp(fragCoord + float2( stepPx,  stepPx), float2(0.0), res)).rgb) * 0.0625;
            sum += float3(uContent.eval(clamp(fragCoord + float2(-stepPx,  stepPx), float2(0.0), res)).rgb) * 0.0625;
            sum += float3(uContent.eval(clamp(fragCoord + float2( stepPx, -stepPx), float2(0.0), res)).rgb) * 0.0625;
            sum += float3(uContent.eval(clamp(fragCoord + float2(-stepPx, -stepPx), float2(0.0), res)).rgb) * 0.0625;
            if (uGlitch > 0.005) {
                float3 glitchTint = float3(
                    float(uContent.eval(clamp(fragCoord + float2(shiftPxG, 0.0), float2(0.0), res)).r),
                    sum.g,
                    float(uContent.eval(clamp(fragCoord - float2(shiftPxG, 0.0), float2(0.0), res)).b)
                ) * scanG;
                rgb = mix(sum, glitchTint, 0.65);
            } else {
                rgb = sum;
            }
        }

        if (uSharpness > 0.005 && uBlur < 0.05) {
            float sPx = 1.5 * pxScale;
            float3 n = float3(uContent.eval(clamp(fragCoord + float2(0.0,  sPx), float2(0.0), res)).rgb);
            float3 s = float3(uContent.eval(clamp(fragCoord + float2(0.0, -sPx), float2(0.0), res)).rgb);
            float3 e = float3(uContent.eval(clamp(fragCoord + float2( sPx, 0.0), float2(0.0), res)).rgb);
            float3 w = float3(uContent.eval(clamp(fragCoord + float2(-sPx, 0.0), float2(0.0), res)).rgb);
            float3 avg = (n + s + e + w) * 0.25;
            rgb = clamp(rgb + (rgb - avg) * (uSharpness * 1.8), 0.0, 1.0);
        }

        if (abs(uExposure) > 0.004) {
            rgb = clamp(rgb * pow(2.0, uExposure * 1.5), 0.0, 1.0);
        }
        rgb = clamp(rgb + float3(uBrightness), 0.0, 1.0);
        rgb = clamp((rgb - 0.5) * uContrast + 0.5, 0.0, 1.0);

        float lum = dot(rgb, float3(0.2126, 0.7152, 0.0722));
        if (abs(uShadows) > 0.004) {
            float shadowMask = (1.0 - lum) * (1.0 - lum);
            rgb = clamp(rgb + float3(uShadows * 0.45 * shadowMask), 0.0, 1.0);
        }
        if (abs(uHighlights) > 0.004) {
            float highMask = lum * lum;
            rgb = clamp(rgb + float3(uHighlights * 0.45 * highMask), 0.0, 1.0);
        }

        rgb.r = clamp(rgb.r + uWarmth * 0.18 + uTint * 0.08, 0.0, 1.0);
        rgb.g = clamp(rgb.g - uTint * 0.12, 0.0, 1.0);
        rgb.b = clamp(rgb.b - uWarmth * 0.18 + uTint * 0.08, 0.0, 1.0);

        float gray = dot(rgb, float3(0.2126, 0.7152, 0.0722));
        rgb = clamp(mix(float3(gray), rgb, uSaturation), 0.0, 1.0);
        if (uGrayscale > 0.004) {
            float monoLum = dot(rgb, float3(0.2126, 0.7152, 0.0722));
            rgb = mix(rgb, float3(monoLum), uGrayscale);
        }

        if (uGrain > 0.005) {
            float noise = (randNoise(uv * 220.0 + float2(uTimeSec * 19.0)) - 0.5) * (uGrain * 0.36);
            rgb = clamp(rgb + float3(noise), 0.0, 1.0);
        }

        if (uVignette > 0.005) {
            float dist = distance(uv, float2(0.5, 0.5));
            float vig = smoothstep(0.28, 0.80, dist);
            rgb *= 1.0 - (vig * uVignette * 0.92);
        }

        return half4(half3(clamp(rgb, 0.0, 1.0)), baseSample.a);
    }
"""
