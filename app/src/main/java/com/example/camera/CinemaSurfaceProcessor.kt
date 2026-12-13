package com.example.camera

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import androidx.core.util.Consumer
import com.example.model.CameraEffectConfig
import java.nio.ByteBuffer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference

/**
 * Dedicated GL thread CameraX SurfaceProcessor that applies real-time Cinema LUTs,
 * Subject-Preserving Background Bokeh Blur, and Subtle Cartoon Stylization to both
 * Preview and VideoCapture streams simultaneously.
 */
class CinemaSurfaceProcessor : SurfaceProcessor, SurfaceTexture.OnFrameAvailableListener {

    private val glThread = HandlerThread("CineToonGLThread").apply { start() }
    val glHandler = Handler(glThread.looper)
    val glExecutor = Executor { runnable -> glHandler.post(runnable) }

    private val effectConfigRef = AtomicReference(CameraEffectConfig())

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var dummyPbuffer: EGLSurface = EGL14.EGL_NO_SURFACE

    private var oesTexId: Int = 0
    private var inputSurfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null
    private val inputTransform = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val invInputTransform = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val outputTransform = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val sensorToMaskMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    private val shaderProgram = CinemaShaderProgram()
    private val outputSurfaces = LinkedHashMap<SurfaceOutput, OutputTarget>()

    private var pendingMaskWidth = 0
    private var pendingMaskHeight = 0
    private var pendingMaskBytes: ByteArray? = null
    private var pendingHasSubject = false
    private var pendingMaskRotationDeg = 90
    private var pendingRawImgWidth = 0
    private var pendingRawImgHeight = 0
    private var inputSurfaceWidth = 0
    private var inputSurfaceHeight = 0
    private val maskLock = Any()

    private val startTimeNanos = System.nanoTime()
    private var isReleased = false

    private data class OutputTarget(
        val surface: Surface,
        val eglSurface: EGLSurface,
        val width: Int,
        val height: Int
    )

    init {
        glHandler.post { initEgl() }
    }

    fun updateConfig(config: CameraEffectConfig) {
        effectConfigRef.set(config)
    }

    fun updateSubjectMask(
        width: Int,
        height: Int,
        maskBuffer: ByteBuffer,
        hasSubject: Boolean,
        rotationDegrees: Int,
        rawImgWidth: Int,
        rawImgHeight: Int
    ) {
        val bytes = ByteArray(maskBuffer.remaining())
        maskBuffer.get(bytes)
        synchronized(maskLock) {
            pendingMaskWidth = width
            pendingMaskHeight = height
            pendingMaskBytes = bytes
            pendingHasSubject = hasSubject
            pendingMaskRotationDeg = rotationDegrees
            pendingRawImgWidth = rawImgWidth
            pendingRawImgHeight = rawImgHeight
        }
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (isReleased) {
            request.willNotProvideSurface()
            return
        }
        glHandler.post {
            if (isReleased) {
                request.willNotProvideSurface()
                return@post
            }
            inputSurfaceWidth = request.resolution.width
            inputSurfaceHeight = request.resolution.height
            makeCurrent(dummyPbuffer)
            if (oesTexId == 0) {
                val tex = IntArray(1)
                GLES20.glGenTextures(1, tex, 0)
                oesTexId = tex[0]
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            }

            inputSurfaceTexture?.release()
            inputSurface?.release()

            val st = SurfaceTexture(oesTexId).apply {
                setDefaultBufferSize(request.resolution.width, request.resolution.height)
                setOnFrameAvailableListener(this@CinemaSurfaceProcessor, glHandler)
            }
            val surface = Surface(st)
            inputSurfaceTexture = st
            inputSurface = surface

            request.provideSurface(surface, glExecutor) {
                st.setOnFrameAvailableListener(null)
                st.release()
                surface.release()
                if (inputSurfaceTexture === st) inputSurfaceTexture = null
                if (inputSurface === surface) inputSurface = null
            }
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        if (isReleased) {
            surfaceOutput.close()
            return
        }
        glHandler.post {
            if (isReleased) {
                surfaceOutput.close()
                return@post
            }
            val surface = surfaceOutput.getSurface(glExecutor) {
                glHandler.post {
                    outputSurfaces.remove(surfaceOutput)?.let { target ->
                        if (target.eglSurface != EGL14.EGL_NO_SURFACE) {
                            EGL14.eglDestroySurface(eglDisplay, target.eglSurface)
                        }
                    }
                    surfaceOutput.close()
                }
            }
            val cfg = eglConfig ?: return@post
            val eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                cfg,
                surface,
                intArrayOf(EGL14.EGL_NONE),
                0
            )
            if (eglSurface != null && eglSurface != EGL14.EGL_NO_SURFACE) {
                outputSurfaces[surfaceOutput] = OutputTarget(
                    surface = surface,
                    eglSurface = eglSurface,
                    width = surfaceOutput.size.width,
                    height = surfaceOutput.size.height
                )
            }
        }
    }

    override fun onFrameAvailable(surfaceTexture: SurfaceTexture) {
        if (isReleased) return
        makeCurrent(dummyPbuffer)
        try {
            surfaceTexture.updateTexImage()
            surfaceTexture.getTransformMatrix(inputTransform)
            if (!Matrix.invertM(invInputTransform, 0, inputTransform, 0)) {
                Matrix.setIdentityM(invInputTransform, 0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "updateTexImage skipped", e)
            return
        }

        val timestampNs = surfaceTexture.timestamp

        var maskW = 0
        var maskH = 0
        var maskData: ByteArray? = null
        var hasSubject = false
        var maskRotDeg = 90
        var rawImgW = 0
        var rawImgH = 0
        synchronized(maskLock) {
            maskW = pendingMaskWidth
            maskH = pendingMaskHeight
            maskData = pendingMaskBytes
            hasSubject = pendingHasSubject
            maskRotDeg = pendingMaskRotationDeg
            rawImgW = pendingRawImgWidth
            rawImgH = pendingRawImgHeight
            pendingMaskBytes = null
        }
        if (maskData != null && maskW > 0 && maskH > 0) {
            shaderProgram.uploadMask(maskW, maskH, ByteBuffer.wrap(maskData))
        }
        buildSensorToMaskMatrix(
            rotationDegrees = maskRotDeg,
            inputW = inputSurfaceWidth,
            inputH = inputSurfaceHeight,
            rawImgW = rawImgW,
            rawImgH = rawImgH,
            out = sensorToMaskMatrix
        )

        val cfg = effectConfigRef.get()
        val timeSec = (System.nanoTime() - startTimeNanos) / 1_000_000_000f

        for ((surfaceOut, target) in outputSurfaces.entries.toList()) {
            makeCurrent(target.eglSurface)
            surfaceOut.updateTransformMatrix(outputTransform, inputTransform)
            shaderProgram.draw(
                oesTexId = oesTexId,
                texMatrix = outputTransform,
                invInputMatrix = invInputTransform,
                sensorToMaskMatrix = sensorToMaskMatrix,
                viewportWidth = target.width,
                viewportHeight = target.height,
                lutPreset = cfg.lut.id,
                gradeIntensity = cfg.gradeIntensity,
                smartHdr = cfg.smartHdr,
                lowLightGlow = cfg.lowLightMirrorGlow,
                bgBlur = cfg.backgroundBlur,
                studioLightingPreset = cfg.studioLighting.id,
                studioLightIntensity = cfg.studioLightIntensity,
                bgDim = cfg.backgroundDim,
                cartoonAmount = cfg.cartoonAmount,
                cartoonSubjectOnly = cfg.cartoonSubjectOnly,
                filmPolish = cfg.filmPolish,
                hasSubjectMask = hasSubject,
                timeSec = timeSec
            )
            EGLExt.eglPresentationTimeANDROID(eglDisplay, target.eglSurface, timestampNs)
            EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)
        }
    }

    /**
     * Converts GL sensor UV (bottom-left origin) to ML Kit upright mask UV (top-left origin),
     * compensating for any sensor aspect-ratio crop difference (e.g. 16:9 video vs 4:3 analysis)
     * and ImageProxy.imageInfo.rotationDegrees (0, 90, 180, 270).
     */
    private fun buildSensorToMaskMatrix(
        rotationDegrees: Int,
        inputW: Int,
        inputH: Int,
        rawImgW: Int,
        rawImgH: Int,
        out: FloatArray
    ) {
        val rotMat = FloatArray(16)
        rotMat[10] = 1f
        rotMat[15] = 1f
        when (((rotationDegrees % 360) + 360) % 360) {
            90 -> {
                // u' = gy, v' = gx
                rotMat[1] = 1f
                rotMat[4] = 1f
            }
            180 -> {
                // u' = 1 - gx, v' = gy
                rotMat[0] = -1f
                rotMat[12] = 1f
                rotMat[5] = 1f
            }
            270 -> {
                // u' = 1 - gy, v' = 1 - gx
                rotMat[4] = -1f
                rotMat[12] = 1f
                rotMat[1] = -1f
                rotMat[13] = 1f
            }
            else -> {
                // 0 deg: u' = gx, v' = 1 - gy
                rotMat[0] = 1f
                rotMat[5] = -1f
                rotMat[13] = 1f
            }
        }

        if (inputW > 0 && inputH > 0 && rawImgW > 0 && rawImgH > 0) {
            val inputAspect = inputW.toFloat() / inputH.toFloat()
            val imgAspect = rawImgW.toFloat() / rawImgH.toFloat()
            var scaleX = 1f
            var scaleY = 1f
            if (inputAspect > imgAspect + 0.01f) {
                scaleY = imgAspect / inputAspect
            } else if (imgAspect > inputAspect + 0.01f) {
                scaleX = inputAspect / imgAspect
            }
            val cropMat = FloatArray(16)
            Matrix.setIdentityM(cropMat, 0)
            cropMat[0] = scaleX
            cropMat[5] = scaleY
            cropMat[12] = 0.5f * (1f - scaleX)
            cropMat[13] = 0.5f * (1f - scaleY)
            Matrix.multiplyMM(out, 0, rotMat, 0, cropMat, 0)
        } else {
            System.arraycopy(rotMat, 0, out, 0, 16)
        }
    }

    fun createCameraEffect(errorListener: Consumer<Throwable>): CameraEffect {
        return CinemaCameraEffect(glExecutor, this, errorListener)
    }

    fun release() {
        isReleased = true
        glHandler.post {
            outputSurfaces.values.forEach { target ->
                if (target.eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, target.eglSurface)
                }
            }
            outputSurfaces.clear()
            inputSurfaceTexture?.release()
            inputSurface?.release()
            shaderProgram.release()
            if (oesTexId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0)
                oesTexId = 0
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (dummyPbuffer != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, dummyPbuffer)
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            glThread.quitSafely()
        }
    }

    private fun initEgl() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

        val recordableAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, recordableAttribs, 0, configs, 0, 1, numConfigs, 0)
        if (numConfigs[0] == 0 || configs[0] == null) {
            val fallbackAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            EGL14.eglChooseConfig(eglDisplay, fallbackAttribs, 0, configs, 0, 1, numConfigs, 0)
        }
        eglConfig = configs[0]

        val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)

        val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        dummyPbuffer = EGL14.eglCreatePbufferSurface(eglDisplay, eglConfig, pbufferAttribs, 0)

        makeCurrent(dummyPbuffer)
        shaderProgram.init()
    }

    private fun makeCurrent(surface: EGLSurface) {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && surface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
        }
    }

    private class CinemaCameraEffect(
        executor: Executor,
        processor: SurfaceProcessor,
        errorListener: Consumer<Throwable>
    ) : CameraEffect(PREVIEW or VIDEO_CAPTURE, executor, processor, errorListener)

    companion object {
        private const val TAG = "CinemaSurfaceProcessor"
        private const val EGL_RECORDABLE_ANDROID = 0x3142
    }
}
