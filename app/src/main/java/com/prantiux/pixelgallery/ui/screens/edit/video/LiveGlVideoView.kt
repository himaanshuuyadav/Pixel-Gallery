package com.prantiux.pixelgallery.ui.screens.edit.video

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.media3.exoplayer.ExoPlayer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.min

/**
 * Google Photos-style zero-bake, real-time OpenGL ES video preview.
 *
 * ExoPlayer's hardware MediaCodec decodes directly into an OES [SurfaceTexture]; a lightweight
 * single-pass GLES20 fragment shader applies all adjustments, filters, vignette, blur, grain,
 * glitch, grayscale, and fade directly on the GPU at 60 fps—both while playing AND while paused.
 *
 * No Media3 VideoFrameProcessor overhead, no proxy MP4 baking, no URI switches, and 0 ms
 * play/pause/slider response.
 */
class LiveGlVideoView(
    context: Context,
    private val gradeParams: LiveVideoGradeParams,
    private val onFirstFrameRendered: () -> Unit = {}
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var attachedPlayer: ExoPlayer? = null
    private var glThread: HandlerThread? = null
    private var glHandler: Handler? = null

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var programId: Int = 0
    private var oesTextureId: Int = 0
    private var videoSurfaceTexture: SurfaceTexture? = null
    private var decoderSurface: Surface? = null

    private var aPositionLoc = -1
    private var aTexCoordLoc = -1
    private var uTexMatrixLoc = -1
    private var uTexSamplerLoc = -1
    private var uIsIdentityLoc = -1
    private var uBrightnessLoc = -1
    private var uExposureLoc = -1
    private var uContrastLoc = -1
    private var uSaturationLoc = -1
    private var uWarmthLoc = -1
    private var uTintLoc = -1
    private var uHighlightsLoc = -1
    private var uShadowsLoc = -1
    private var uSharpnessLoc = -1
    private var uVignetteLoc = -1
    private var uBlurLoc = -1
    private var uGrainLoc = -1
    private var uGlitchLoc = -1
    private var uGrayscaleLoc = -1
    private var uFadeFactorLoc = -1
    private var uTimeSecLoc = -1
    private var uTexelSizeLoc = -1

    private val stMatrix = FloatArray(16)
    @Volatile private var surfaceWidth = 1
    @Volatile private var surfaceHeight = 1
    @Volatile private var hasFrame = false
    @Volatile private var firstFrameNotified = false
    @Volatile private var currentTimeSec = 0f
    @Volatile private var isGlReady = false

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(QUAD_VERTICES)
            position(0)
        }

    private val texCoordBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_TEX_COORDS.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(QUAD_TEX_COORDS)
            position(0)
        }

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun attachPlayer(player: ExoPlayer?) {
        if (attachedPlayer === player) return
        attachedPlayer?.let { prev ->
            decoderSurface?.let { prev.clearVideoSurface(it) }
        }
        attachedPlayer = player
        val surface = decoderSurface
        if (player != null && surface != null && surface.isValid) {
            player.setVideoSurface(surface)
        }
    }

    fun updatePlaybackTimeMs(positionMs: Long) {
        currentTimeSec = (positionMs.coerceAtLeast(0L) / 1000.0).toFloat()
    }

    /**
     * Re-draws the current decoded video frame with the latest [gradeParams] uniforms.
     * Safe to call from any thread at 60–120 Hz while paused or playing.
     */
    fun requestRender() {
        val h = glHandler ?: return
        if (!isGlReady || !hasFrame) return
        h.removeCallbacks(renderRunnable)
        h.post(renderRunnable)
    }

    private val renderRunnable = Runnable {
        drawCurrentFrame(updateTexImage = false)
    }

    private val frameAvailableRunnable = Runnable {
        drawCurrentFrame(updateTexImage = true)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        startGlThread(surface)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        requestRender()
        // Re-render one frame after layout settles so crop/rotate transitions never show a stale zoomed viewport
        post { requestRender() }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        stopGlThread()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        // No-op: driven by our own EGL render thread
    }

    private fun startGlThread(outputSurfaceTexture: SurfaceTexture) {
        stopGlThread()
        val thread = HandlerThread("LiveGlVideoRender").apply { start() }
        val handler = Handler(thread.looper)
        glThread = thread
        glHandler = handler
        handler.post {
            initEglAndShader(outputSurfaceTexture)
        }
    }

    private fun stopGlThread() {
        val thread = glThread
        val handler = glHandler
        glThread = null
        glHandler = null
        isGlReady = false
        hasFrame = false

        val surfaceToClear = decoderSurface
        attachedPlayer?.let { player ->
            if (surfaceToClear != null) {
                runCatching { player.clearVideoSurface(surfaceToClear) }
            }
        }

        if (handler != null && thread != null) {
            val done = java.util.concurrent.CountDownLatch(1)
            handler.post {
                releaseGlResources()
                done.countDown()
            }
            runCatching { done.await(400L, java.util.concurrent.TimeUnit.MILLISECONDS) }
            thread.quitSafely()
        } else {
            releaseGlResources()
        }
    }

    private fun initEglAndShader(outputSurfaceTexture: SurfaceTexture) {
        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return

            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                releaseGlResources()
                return
            }
            val config = configs[0] ?: run {
                releaseGlResources()
                return
            }

            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                releaseGlResources()
                return
            }

            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, outputSurfaceTexture, surfaceAttribs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                releaseGlResources()
                return
            }

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                releaseGlResources()
                return
            }

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            oesTextureId = textures[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            if (programId == 0) {
                releaseGlResources()
                return
            }

            aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
            aTexCoordLoc = GLES20.glGetAttribLocation(programId, "aTexCoord")
            uTexMatrixLoc = GLES20.glGetUniformLocation(programId, "uTexMatrix")
            uTexSamplerLoc = GLES20.glGetUniformLocation(programId, "uTexSampler")
            uIsIdentityLoc = GLES20.glGetUniformLocation(programId, "uIsIdentity")
            uBrightnessLoc = GLES20.glGetUniformLocation(programId, "uBrightness")
            uExposureLoc = GLES20.glGetUniformLocation(programId, "uExposure")
            uContrastLoc = GLES20.glGetUniformLocation(programId, "uContrast")
            uSaturationLoc = GLES20.glGetUniformLocation(programId, "uSaturation")
            uWarmthLoc = GLES20.glGetUniformLocation(programId, "uWarmth")
            uTintLoc = GLES20.glGetUniformLocation(programId, "uTint")
            uHighlightsLoc = GLES20.glGetUniformLocation(programId, "uHighlights")
            uShadowsLoc = GLES20.glGetUniformLocation(programId, "uShadows")
            uSharpnessLoc = GLES20.glGetUniformLocation(programId, "uSharpness")
            uVignetteLoc = GLES20.glGetUniformLocation(programId, "uVignette")
            uBlurLoc = GLES20.glGetUniformLocation(programId, "uBlur")
            uGrainLoc = GLES20.glGetUniformLocation(programId, "uGrain")
            uGlitchLoc = GLES20.glGetUniformLocation(programId, "uGlitch")
            uGrayscaleLoc = GLES20.glGetUniformLocation(programId, "uGrayscale")
            uFadeFactorLoc = GLES20.glGetUniformLocation(programId, "uFadeFactor")
            uTimeSecLoc = GLES20.glGetUniformLocation(programId, "uTimeSec")
            uTexelSizeLoc = GLES20.glGetUniformLocation(programId, "uTexelSize")

            val vst = SurfaceTexture(oesTextureId)
            vst.setOnFrameAvailableListener({
                glHandler?.post(frameAvailableRunnable)
            }, glHandler)
            videoSurfaceTexture = vst
            val decSurface = Surface(vst)
            decoderSurface = decSurface
            isGlReady = true

            // Attach decoder surface to ExoPlayer on the main thread
            post {
                attachedPlayer?.let { player ->
                    if (decSurface.isValid) {
                        player.setVideoSurface(decSurface)
                    }
                }
            }
        } catch (_: Exception) {
            releaseGlResources()
        }
    }

    private fun drawCurrentFrame(updateTexImage: Boolean) {
        if (!isGlReady || eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE) return
        val vst = videoSurfaceTexture ?: return

        try {
            if (updateTexImage) {
                vst.updateTexImage()
                vst.getTransformMatrix(stMatrix)
                hasFrame = true
            } else if (!hasFrame) {
                return
            }

            GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            GLES20.glUniform1i(uTexSamplerLoc, 0)
            GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, stMatrix, 0)

            val isIdentity = abs(gradeParams.brightness) <= 0.004f &&
                abs(gradeParams.exposure) <= 0.004f &&
                abs(gradeParams.contrast) <= 0.004f &&
                abs(gradeParams.saturation) <= 0.004f &&
                abs(gradeParams.warmth) <= 0.004f &&
                abs(gradeParams.tint) <= 0.004f &&
                abs(gradeParams.highlights) <= 0.004f &&
                abs(gradeParams.shadows) <= 0.004f &&
                gradeParams.sharpness <= 0.005f &&
                gradeParams.vignette <= 0.005f &&
                gradeParams.blur <= 0.005f &&
                gradeParams.grain <= 0.005f &&
                gradeParams.glitch <= 0.005f &&
                gradeParams.grayscale <= 0.004f &&
                !gradeParams.fadeInOut

            GLES20.glUniform1f(uIsIdentityLoc, if (isIdentity) 1f else 0f)

            if (!isIdentity) {
                GLES20.glUniform1f(uBrightnessLoc, gradeParams.brightness)
                GLES20.glUniform1f(uExposureLoc, gradeParams.exposure)
                GLES20.glUniform1f(uContrastLoc, 1f + gradeParams.contrast)
                GLES20.glUniform1f(uSaturationLoc, 1f + gradeParams.saturation)
                GLES20.glUniform1f(uWarmthLoc, gradeParams.warmth)
                GLES20.glUniform1f(uTintLoc, gradeParams.tint)
                GLES20.glUniform1f(uHighlightsLoc, gradeParams.highlights)
                GLES20.glUniform1f(uShadowsLoc, gradeParams.shadows)
                GLES20.glUniform1f(uSharpnessLoc, gradeParams.sharpness)
                GLES20.glUniform1f(uVignetteLoc, gradeParams.vignette)
                GLES20.glUniform1f(uBlurLoc, gradeParams.blur)
                GLES20.glUniform1f(uGrainLoc, gradeParams.grain)
                GLES20.glUniform1f(uGlitchLoc, gradeParams.glitch)
                GLES20.glUniform1f(uGrayscaleLoc, gradeParams.grayscale)
                GLES20.glUniform2f(uTexelSizeLoc, 1f / surfaceWidth.coerceAtLeast(1), 1f / surfaceHeight.coerceAtLeast(1))
                val tSec = currentTimeSec
                GLES20.glUniform1f(uTimeSecLoc, tSec)
                val fadeFactor = if (gradeParams.fadeInOut) {
                    val durSec = (gradeParams.durationUs.coerceAtLeast(1_000_000L) / 1_000_000f)
                    val fadeLen = min(0.65f, durSec * 0.25f)
                    val startFade = (tSec / fadeLen).coerceIn(0f, 1f)
                    val endFade = ((durSec - tSec) / fadeLen).coerceIn(0f, 1f)
                    min(startFade, endFade)
                } else {
                    1f
                }
                GLES20.glUniform1f(uFadeFactorLoc, fadeFactor)
            }

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPositionLoc)
            GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

            texCoordBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aTexCoordLoc)
            GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glDisableVertexAttribArray(aPositionLoc)
            GLES20.glDisableVertexAttribArray(aTexCoordLoc)

            EGL14.eglSwapBuffers(eglDisplay, eglSurface)

            if (!firstFrameNotified && hasFrame) {
                firstFrameNotified = true
                post(onFirstFrameRendered)
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseGlResources() {
        runCatching { decoderSurface?.release() }
        decoderSurface = null
        runCatching {
            videoSurfaceTexture?.setOnFrameAvailableListener(null)
            videoSurfaceTexture?.release()
        }
        videoSurfaceTexture = null

        if (programId != 0) {
            runCatching { GLES20.glDeleteProgram(programId) }
            programId = 0
        }
        if (oesTextureId != 0) {
            runCatching { GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0) }
            oesTextureId = 0
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            runCatching { EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT) }
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
                eglSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                runCatching { EGL14.eglDestroyContext(eglDisplay, eglContext) }
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            runCatching { EGL14.eglTerminate(eglDisplay) }
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        if (vs == 0) return 0
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (fs == 0) {
            GLES20.glDeleteShader(vs)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private val QUAD_VERTICES = floatArrayOf(
            -1f, -1f,
             1f, -1f,
            -1f,  1f,
             1f,  1f
        )

        private val QUAD_TEX_COORDS = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        )

        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uTexMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = (uTexMatrix * aTexCoord).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTexSampler;
            varying vec2 vTexCoord;
            uniform float uIsIdentity;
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

            float randNoise(vec2 co) {
                return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
            }

            void main() {
                vec2 uv = vTexCoord;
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

                if (uBlur > 0.005) {
                    vec2 stepUv = uTexelSize * (uBlur * 11.0);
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
                        float shiftG = uGlitch * 0.024 * (0.5 + 0.5 * sin(uTimeSec * 14.0 + uv.y * 32.0));
                        float scanG = 1.0 - uGlitch * 0.24 * step(0.5, fract(uv.y * 75.0 + uTimeSec * 6.0));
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

                if (uSharpness > 0.005 && uBlur < 0.05) {
                    vec3 n = texture2D(uTexSampler, clamp(uv + vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 s = texture2D(uTexSampler, clamp(uv - vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 e = texture2D(uTexSampler, clamp(uv + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 w = texture2D(uTexSampler, clamp(uv - vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 avg = (n + s + e + w) * 0.25;
                    rgb = clamp(rgb + (rgb - avg) * (uSharpness * 1.8), 0.0, 1.0);
                }

                if (abs(uExposure) > 0.004) {
                    rgb = clamp(rgb * pow(2.0, uExposure * 1.5), 0.0, 1.0);
                }
                rgb = clamp(rgb + vec3(uBrightness), 0.0, 1.0);
                rgb = clamp((rgb - 0.5) * uContrast + 0.5, 0.0, 1.0);

                float lum = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                if (abs(uShadows) > 0.004) {
                    float shadowMask = (1.0 - lum) * (1.0 - lum);
                    rgb = clamp(rgb + vec3(uShadows * 0.45 * shadowMask), 0.0, 1.0);
                }
                if (abs(uHighlights) > 0.004) {
                    float highMask = lum * lum;
                    rgb = clamp(rgb + vec3(uHighlights * 0.45 * highMask), 0.0, 1.0);
                }

                rgb.r = clamp(rgb.r + uWarmth * 0.18 + uTint * 0.08, 0.0, 1.0);
                rgb.g = clamp(rgb.g - uTint * 0.12, 0.0, 1.0);
                rgb.b = clamp(rgb.b - uWarmth * 0.18 + uTint * 0.08, 0.0, 1.0);

                float gray = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                rgb = clamp(mix(vec3(gray), rgb, uSaturation), 0.0, 1.0);
                if (uGrayscale > 0.004) {
                    float monoLum = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                    rgb = mix(rgb, vec3(monoLum), uGrayscale);
                }

                if (uGrain > 0.005) {
                    float noise = (randNoise(uv * 220.0 + vec2(uTimeSec * 19.0)) - 0.5) * (uGrain * 0.36);
                    rgb = clamp(rgb + vec3(noise), 0.0, 1.0);
                }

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
