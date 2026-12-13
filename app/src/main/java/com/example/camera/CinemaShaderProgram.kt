package com.example.camera

import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * OpenGL ES 2.0 real-time Cinema Pro Engine:
 * - True-to-life ARRI / Sony FX style dehazed contrast & deep blacks
 * - Edge-preserving bilateral denoise + optical micro-clarity sharpness (for 5MP+ sensors)
 * - Skin-preserving Smart HDR highlight protection & dark-subject radiance
 * - Sensor-aligned ML Kit subject segmentation + creamy 12-tap DSLR bokeh
 */
class CinemaShaderProgram {

    private var programId = 0
    private var fallbackProgramId = 0

    private var aPositionLoc = -1
    private var aTexCoordLoc = -1
    private var uTexMatrixLoc = -1
    private var uInvInputMatrixLoc = -1
    private var uSensorToMaskMatrixLoc = -1
    private var uTexelSizeLoc = -1
    private var uCamTexLoc = -1
    private var uMaskTexLoc = -1

    private var uLutPresetLoc = -1
    private var uGradeIntensityLoc = -1
    private var uSmartHdrLoc = -1
    private var uLowLightGlowLoc = -1
    private var uBgBlurLoc = -1
    private var uStudioLightingLoc = -1
    private var uStudioLightIntensityLoc = -1
    private var uBgDimLoc = -1
    private var uCartoonAmountLoc = -1
    private var uCartoonSubjectOnlyLoc = -1
    private var uFilmPolishLoc = -1
    private var uHasSubjectLoc = -1
    private var uTimeLoc = -1

    private var fbAPositionLoc = -1
    private var fbATexCoordLoc = -1
    private var fbUTexMatrixLoc = -1
    private var fbUCamTexLoc = -1

    private val quadVertices: FloatBuffer = ByteBuffer
        .allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(
            floatArrayOf(
                -1f, -1f,
                 1f, -1f,
                -1f,  1f,
                 1f,  1f
            )
        ).apply { position(0) }

    private val quadTexCoords: FloatBuffer = ByteBuffer
        .allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(
            floatArrayOf(
                0f, 0f, 0f, 1f,
                1f, 0f, 0f, 1f,
                0f, 1f, 0f, 1f,
                1f, 1f, 0f, 1f
            )
        ).apply { position(0) }

    var maskTextureId: Int = 0
        private set

    fun init() {
        programId = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (programId != 0) {
            aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
            aTexCoordLoc = GLES20.glGetAttribLocation(programId, "aTexCoord")
            uTexMatrixLoc = GLES20.glGetUniformLocation(programId, "uTexMatrix")
            uInvInputMatrixLoc = GLES20.glGetUniformLocation(programId, "uInvInputMatrix")
            uSensorToMaskMatrixLoc = GLES20.glGetUniformLocation(programId, "uSensorToMaskMatrix")
            uTexelSizeLoc = GLES20.glGetUniformLocation(programId, "uTexelSize")
            uCamTexLoc = GLES20.glGetUniformLocation(programId, "uCamTex")
            uMaskTexLoc = GLES20.glGetUniformLocation(programId, "uMaskTex")

            uLutPresetLoc = GLES20.glGetUniformLocation(programId, "uLutPreset")
            uGradeIntensityLoc = GLES20.glGetUniformLocation(programId, "uGradeIntensity")
            uSmartHdrLoc = GLES20.glGetUniformLocation(programId, "uSmartHdr")
            uLowLightGlowLoc = GLES20.glGetUniformLocation(programId, "uLowLightGlow")
            uBgBlurLoc = GLES20.glGetUniformLocation(programId, "uBgBlur")
            uStudioLightingLoc = GLES20.glGetUniformLocation(programId, "uStudioLighting")
            uStudioLightIntensityLoc = GLES20.glGetUniformLocation(programId, "uStudioLightIntensity")
            uBgDimLoc = GLES20.glGetUniformLocation(programId, "uBgDim")
            uCartoonAmountLoc = GLES20.glGetUniformLocation(programId, "uCartoonAmount")
            uCartoonSubjectOnlyLoc = GLES20.glGetUniformLocation(programId, "uCartoonSubjectOnly")
            uFilmPolishLoc = GLES20.glGetUniformLocation(programId, "uFilmPolish")
            uHasSubjectLoc = GLES20.glGetUniformLocation(programId, "uHasSubject")
            uTimeLoc = GLES20.glGetUniformLocation(programId, "uTime")
        }

        fallbackProgramId = buildProgram(FALLBACK_VERTEX_SHADER, FALLBACK_FRAGMENT_SHADER)
        if (fallbackProgramId != 0) {
            fbAPositionLoc = GLES20.glGetAttribLocation(fallbackProgramId, "aPosition")
            fbATexCoordLoc = GLES20.glGetAttribLocation(fallbackProgramId, "aTexCoord")
            fbUTexMatrixLoc = GLES20.glGetUniformLocation(fallbackProgramId, "uTexMatrix")
            fbUCamTexLoc = GLES20.glGetUniformLocation(fallbackProgramId, "uCamTex")
        }

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        maskTextureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskTextureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val blank = ByteBuffer.allocateDirect(4).apply { put(byteArrayOf(0, 0, 0, 0)); position(0) }
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, 2, 2, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, blank)
    }

    fun uploadMask(width: Int, height: Int, data: ByteBuffer) {
        if (maskTextureId == 0 || width <= 0 || height <= 0) return
        data.position(0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskTextureId)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES20.GL_LUMINANCE,
            width,
            height,
            0,
            GLES20.GL_LUMINANCE,
            GLES20.GL_UNSIGNED_BYTE,
            data
        )
    }

    fun draw(
        oesTexId: Int,
        texMatrix: FloatArray,
        invInputMatrix: FloatArray,
        sensorToMaskMatrix: FloatArray,
        viewportWidth: Int,
        viewportHeight: Int,
        lutPreset: Int,
        gradeIntensity: Float,
        smartHdr: Float,
        lowLightGlow: Float,
        bgBlur: Float,
        studioLightingPreset: Int,
        studioLightIntensity: Float,
        bgDim: Float,
        cartoonAmount: Float,
        cartoonSubjectOnly: Boolean,
        filmPolish: Float,
        hasSubjectMask: Boolean,
        timeSec: Float
    ) {
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        if (programId != 0) {
            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glUniform1i(uCamTexLoc, 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskTextureId)
            GLES20.glUniform1i(uMaskTexLoc, 1)

            GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, texMatrix, 0)
            GLES20.glUniformMatrix4fv(uInvInputMatrixLoc, 1, false, invInputMatrix, 0)
            GLES20.glUniformMatrix4fv(uSensorToMaskMatrixLoc, 1, false, sensorToMaskMatrix, 0)
            GLES20.glUniform2f(
                uTexelSizeLoc,
                1f / viewportWidth.coerceAtLeast(1),
                1f / viewportHeight.coerceAtLeast(1)
            )
            GLES20.glUniform1i(uLutPresetLoc, lutPreset)
            GLES20.glUniform1f(uGradeIntensityLoc, gradeIntensity)
            GLES20.glUniform1f(uSmartHdrLoc, smartHdr)
            GLES20.glUniform1f(uLowLightGlowLoc, lowLightGlow)
            GLES20.glUniform1f(uBgBlurLoc, bgBlur)
            GLES20.glUniform1i(uStudioLightingLoc, studioLightingPreset)
            GLES20.glUniform1f(uStudioLightIntensityLoc, studioLightIntensity)
            GLES20.glUniform1f(uBgDimLoc, bgDim)
            GLES20.glUniform1f(uCartoonAmountLoc, cartoonAmount)
            GLES20.glUniform1f(uCartoonSubjectOnlyLoc, if (cartoonSubjectOnly) 1f else 0f)
            GLES20.glUniform1f(uFilmPolishLoc, filmPolish)
            GLES20.glUniform1f(uHasSubjectLoc, if (hasSubjectMask) 1f else 0f)
            GLES20.glUniform1f(uTimeLoc, timeSec)

            drawQuad(aPositionLoc, aTexCoordLoc)
        } else if (fallbackProgramId != 0) {
            GLES20.glUseProgram(fallbackProgramId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glUniform1i(fbUCamTexLoc, 0)
            GLES20.glUniformMatrix4fv(fbUTexMatrixLoc, 1, false, texMatrix, 0)
            drawQuad(fbAPositionLoc, fbATexCoordLoc)
        }
    }

    private fun drawQuad(posLoc: Int, texLoc: Int) {
        if (posLoc < 0 || texLoc < 0) return
        quadVertices.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadVertices)

        quadTexCoords.position(0)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 4, GLES20.GL_FLOAT, false, 0, quadTexCoords)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
    }

    fun release() {
        if (maskTextureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(maskTextureId), 0)
            maskTextureId = 0
        }
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
        if (fallbackProgramId != 0) {
            GLES20.glDeleteProgram(fallbackProgramId)
            fallbackProgramId = 0
        }
    }

    private fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES20.glDeleteShader(vs)
            if (fs != 0) GLES20.glDeleteShader(fs)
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
            Log.e(TAG, "Shader link failed: ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val TAG = "CinemaShaderProgram"

        private const val FALLBACK_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uTexMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = (uTexMatrix * aTexCoord).xy;
            }
        """

        private const val FALLBACK_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uCamTex;
            varying vec2 vTexCoord;
            void main() {
                gl_FragColor = texture2D(uCamTex, vTexCoord);
            }
        """

        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uTexMatrix;
            uniform mat4 uInvInputMatrix;
            uniform mat4 uSensorToMaskMatrix;
            uniform vec2 uTexelSize;
            varying vec2 vTexCoord;
            varying vec2 vMaskUv;
            varying vec2 vCamStepX;
            varying vec2 vCamStepY;
            void main() {
                gl_Position = aPosition;
                vec4 oesCoord = uTexMatrix * aTexCoord;
                vTexCoord = oesCoord.xy;
                vec2 glSensorUv = (uInvInputMatrix * oesCoord).xy;
                vMaskUv = (uSensorToMaskMatrix * vec4(glSensorUv, 0.0, 1.0)).xy;
                vCamStepX = (uTexMatrix * vec4(uTexelSize.x, 0.0, 0.0, 0.0)).xy;
                vCamStepY = (uTexMatrix * vec4(0.0, uTexelSize.y, 0.0, 0.0)).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            uniform samplerExternalOES uCamTex;
            uniform sampler2D uMaskTex;

            uniform int uLutPreset;
            uniform float uGradeIntensity;
            uniform float uSmartHdr;
            uniform float uLowLightGlow;
            uniform float uBgBlur;
            uniform int uStudioLighting;
            uniform float uStudioLightIntensity;
            uniform float uBgDim;
            uniform float uCartoonAmount;
            uniform float uCartoonSubjectOnly;
            uniform float uFilmPolish;
            uniform float uHasSubject;
            uniform float uTime;

            varying vec2 vTexCoord;
            varying vec2 vMaskUv;
            varying vec2 vCamStepX;
            varying vec2 vCamStepY;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            vec2 camOffset(float dx, float dy) {
                return clamp(vTexCoord + vCamStepX * dx + vCamStepY * dy, vec2(0.001), vec2(0.999));
            }

            // Detects warm skin hues so color grades never tint faces cyan/green
            float skinMask(vec3 c) {
                float rg = c.r - c.g;
                float rb = c.r - c.b;
                return smoothstep(0.02, 0.18, rg) * smoothstep(0.04, 0.24, rb);
            }

            // Removes flat milky sensor haze while keeping crisp black depth
            vec3 cinemaDehaze(vec3 col, float amount) {
                float lum = luma(col);
                // Anchor deep shadows near zero so black stays rich & expensive
                float blackAnchor = smoothstep(0.0, 0.12, lum);
                vec3 dehazed = max(col - vec3(0.024 * amount * (1.0 - blackAnchor)), vec3(0.0));
                dehazed /= max(1.0 - 0.024 * amount, 0.85);
                return clamp(dehazed, 0.0, 1.0);
            }

            // ACES-inspired filmic highlight protection + rich 3D contrast (no milky shadow wash or red clipping!)
            vec3 smartHdrToneMap(vec3 col, float strength) {
                if (strength <= 0.01) return col;
                float lum = luma(col);
                // Smooth highlight shoulder roll-off protects bright windows, sunlight & forehead shine
                float shoulder = smoothstep(0.46, 0.98, lum);
                vec3 compressed = col / (vec3(1.0) + max(col - vec3(0.52), vec3(0.0)) * (1.25 * strength));
                vec3 hdr = mix(col, compressed, shoulder * 0.90);
                // Gentle filmic S-curve contrast for expensive cinema depth without clipping
                vec3 sCurve = hdr * hdr * (3.0 - 2.0 * hdr);
                hdr = mix(hdr, sCurve, 0.16 * strength);
                // Vibrance boost only on muted tones; protect saturated reds & skin from neon oversaturation
                float hLum = luma(hdr);
                float sat = max(max(hdr.r, hdr.g), hdr.b) - min(min(hdr.r, hdr.g), hdr.b);
                float vib = 1.0 + (0.12 * strength) * (1.0 - smoothstep(0.22, 0.65, sat));
                hdr = mix(vec3(hLum), hdr, vib);
                return clamp(hdr, 0.0, 1.0);
            }

            vec3 applyColorGrade(vec3 col, int preset) {
                float lum = luma(col);
                float isSkin = skinMask(col);
                float sat = max(max(col.r, col.g), col.b) - min(min(col.r, col.g), col.b);
                float redGuard = 1.0 - smoothstep(0.30, 0.68, sat);

                if (preset == 0) {
                    // ARRI Cinema True: deep clean blacks, pure neutral whites, natural true-to-life skin
                    vec3 sCurve = col * col * (3.0 - 2.0 * col);
                    col = mix(col, sCurve, 0.18);
                    // Subtle midtone skin clarity without pushing bright faces or red clothes neon
                    float midSkin = smoothstep(0.12, 0.62, lum) * (1.0 - smoothstep(0.65, 0.92, lum));
                    col += vec3(0.014, 0.008, -0.002) * isSkin * redGuard * midSkin;
                    float cLum = luma(col);
                    col = mix(vec3(cLum), col, 1.0 + 0.08 * redGuard);
                } else if (preset == 1) {
                    // Blockbuster Teal & Orange (skin-protected & deep-shadow clean)
                    vec3 deepTeal = vec3(0.0, 0.045, 0.065);
                    float shadowZone = (1.0 - smoothstep(0.06, 0.34, lum)) * (1.0 - isSkin * 0.85);
                    col += deepTeal * shadowZone;
                    vec3 warmHi = col * vec3(1.05, 1.00, 0.92);
                    col = mix(col, warmHi, smoothstep(0.38, 0.92, lum) * redGuard);
                    col = mix(vec3(lum), col, 1.0 + 0.12 * redGuard);
                } else if (preset == 2) {
                    // Kodak 2383 Film Print
                    col = pow(max(col, vec3(0.001)), vec3(1.03, 1.01, 0.98));
                    col.r += 0.022 * smoothstep(0.32, 0.90, lum) * redGuard;
                    col.b += 0.014 * (1.0 - smoothstep(0.05, 0.45, lum)) * (1.0 - isSkin * 0.7);
                    col = mix(vec3(lum), col, 1.0 + 0.10 * redGuard);
                } else if (preset == 3) {
                    // Golden Hour Anamorphic
                    col *= vec3(1.04, 1.00, 0.94);
                    col += vec3(0.024, 0.014, 0.0) * smoothstep(0.4, 0.95, lum) * redGuard;
                } else if (preset == 4) {
                    // Moody Neo-Noir
                    vec3 noir = vec3(lum);
                    noir = noir * noir * (3.0 - 2.0 * noir);
                    col = mix(noir * vec3(0.95, 0.99, 1.04), col, 0.25);
                } else if (preset == 5) {
                    // Toon Cinema Vivid
                    col = mix(vec3(lum), col, 1.0 + 0.24 * redGuard);
                    col = pow(max(col, vec3(0.001)), vec3(0.95));
                }
                return clamp(col, 0.0, 1.0);
            }

            void main() {
                vec3 baseColor = texture2D(uCamTex, vTexCoord).rgb;

                // Feathered upright mask coordinate (seamless optical edge, aligned on Preview & VideoCapture)
                vec2 clampedMaskUv = clamp(vMaskUv, vec2(0.001), vec2(0.999));
                float rawMask = texture2D(uMaskTex, clampedMaskUv).r;
                float mN = texture2D(uMaskTex, clamp(clampedMaskUv + vec2(0.0, -0.009), 0.001, 0.999)).r;
                float mS = texture2D(uMaskTex, clamp(clampedMaskUv + vec2(0.0,  0.009), 0.001, 0.999)).r;
                float mE = texture2D(uMaskTex, clamp(clampedMaskUv + vec2( 0.009, 0.0), 0.001, 0.999)).r;
                float mW = texture2D(uMaskTex, clamp(clampedMaskUv + vec2(-0.009, 0.0), 0.001, 0.999)).r;
                float softMask = (rawMask * 2.0 + mN + mS + mE + mW) / 6.0;
                float subjectMask = smoothstep(0.18, 0.84, softMask);

                float distCenter = length((clampedMaskUv - vec2(0.5, 0.45)) * vec2(1.05, 0.76));
                float radialSubject = 1.0 - smoothstep(0.24, 0.62, distCenter);
                float effectiveSubject = mix(radialSubject, subjectMask, uHasSubject);

                // 0) Frequency-Separation Skin Beauty + Sensor Denoise + Dehaze + Optical Clarity
                vec3 n = texture2D(uCamTex, camOffset(0.0, 1.25)).rgb;
                vec3 s = texture2D(uCamTex, camOffset(0.0, -1.25)).rgb;
                vec3 e = texture2D(uCamTex, camOffset(1.25, 0.0)).rgb;
                vec3 w = texture2D(uCamTex, camOffset(-1.25, 0.0)).rgb;

                vec3 denoised = baseColor;
                if (uLowLightGlow > 0.02) {
                    // Edge-preserving bilateral denoise clears cheap sensor grain while keeping eyes & hair sharp
                    float wn = exp(-dot(n - baseColor, n - baseColor) * 30.0);
                    float ws = exp(-dot(s - baseColor, s - baseColor) * 30.0);
                    float we = exp(-dot(e - baseColor, e - baseColor) * 30.0);
                    float ww = exp(-dot(w - baseColor, w - baseColor) * 30.0);
                    float wSum = 1.0 + wn + ws + we + ww;
                    denoised = (baseColor + n * wn + s * ws + e * we + w * ww) / wSum;
                }

                // Smooth flat skin softly while keeping eyes/eyebrows/hair razor sharp
                vec3 blurAvg = (n + s + e + w) * 0.25;
                vec3 highFreq = baseColor - blurAvg;
                float edgeDetail = smoothstep(0.025, 0.13, length(highFreq));
                float baseSkin = skinMask(baseColor) * effectiveSubject;
                float smoothWeight = clamp(uLowLightGlow * (0.36 + 0.42 * baseSkin * (1.0 - edgeDetail * 0.80)), 0.0, 0.80);
                vec3 workingColor = mix(baseColor, denoised, smoothWeight);

                // Clear milky sensor fog first so whites are crisp and blacks have true cinema depth
                workingColor = cinemaDehaze(workingColor, 0.82 + 0.18 * uSmartHdr);

                if (uLowLightGlow > 0.02) {
                    float baseLum = luma(workingColor);
                    // Adaptive dark-only lift: illuminates dim faces cleanly WITHOUT blowing out well-lit faces
                    float darkFactor = smoothstep(0.42, 0.04, baseLum) * smoothstep(0.01, 0.05, baseLum);
                    float subjWeight = mix(0.20, 1.0, effectiveSubject);

                    vec3 relit = pow(max(workingColor, vec3(0.002)), vec3(mix(1.0, 0.80, uLowLightGlow * darkFactor * subjWeight)));
                    float hiGuard = 1.0 - smoothstep(0.50, 0.88, baseLum);
                    float skin = skinMask(relit);
                    relit += relit * vec3(1.02, 1.00, 0.97) * (0.06 * uLowLightGlow * subjWeight * hiGuard * (0.35 + 0.65 * skin));

                    // Edge-protected optical clarity on eyes, hair & textures (no white edge halos)
                    float clarityHiGuard = 1.0 - smoothstep(0.72, 0.96, baseLum);
                    float clarityGain = (0.20 + 0.34 * subjWeight * (0.35 + 0.65 * edgeDetail)) * (0.45 + 0.55 * uLowLightGlow) * clarityHiGuard;
                    relit += highFreq * clarityGain;

                    // Protect already-saturated reds/skin while lifting muted shadow colors slightly
                    float satNow = max(max(relit.r, relit.g), relit.b) - min(min(relit.r, relit.g), relit.b);
                    float satGuard = 1.0 - smoothstep(0.28, 0.65, satNow);
                    float rLum = luma(relit);
                    relit = mix(vec3(rLum), relit, 1.0 + 0.09 * uLowLightGlow * subjWeight * satGuard);
                    workingColor = clamp(relit, 0.0, 1.0);
                }

                // 1) Smart HDR Highlight Protection & Filmic 3D Contrast
                workingColor = smartHdrToneMap(workingColor, uSmartHdr);

                // 2) Subject-vs-Background Depth Separation + Creamy DSLR Circular Bokeh + Gentle Backdrop Pickup
                float bgZone = 1.0 - effectiveSubject;
                float blurWeight = bgZone * uBgBlur;
                if (blurWeight > 0.02) {
                    float r = 2.8 + blurWeight * 14.0;
                    vec3 acc = workingColor * 1.5;
                    acc += texture2D(uCamTex, camOffset( r,  0.0)).rgb;
                    acc += texture2D(uCamTex, camOffset(-r,  0.0)).rgb;
                    acc += texture2D(uCamTex, camOffset(0.0,  r)).rgb;
                    acc += texture2D(uCamTex, camOffset(0.0, -r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.707 * r,  0.707 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.707 * r,  0.707 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.707 * r, -0.707 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.707 * r, -0.707 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.45 * r,  0.22 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.45 * r, -0.22 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.22 * r,  0.45 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.22 * r, -0.45 * r)).rgb;
                    vec3 blurred = smartHdrToneMap(cinemaDehaze(acc / 13.5, 0.75), uSmartHdr * 0.75);
                    workingColor = mix(workingColor, blurred, clamp(blurWeight * 1.05, 0.0, 1.0));
                }

                // Gentle background separation so both subject and scene stay crisp without crushing the room
                if (uBgDim > 0.01) {
                    float bgFade = bgZone * clamp(uBgDim, 0.0, 1.0);
                    float bgLum = luma(workingColor);
                    vec3 moodyBg = mix(vec3(bgLum), workingColor, 0.94);
                    moodyBg *= mix(1.0, 0.62, bgFade);
                    workingColor = mix(workingColor, moodyBg, bgFade);
                }

                // 2.5) Clean Optical Cinema Studio Lighting (zero fake boundary outlines, zero flat gray shadow lift)
                if (uStudioLighting > 0 && uStudioLightIntensity > 0.02) {
                    float keyPos = 1.0 - smoothstep(0.18, 0.90, length(clampedMaskUv - vec2(0.45, 0.38)));
                    float inten = uStudioLightIntensity;
                    float lumNow = luma(workingColor);
                    float hiGuard = 1.0 - smoothstep(0.46, 0.88, lumNow);
                    float satNow = max(max(workingColor.r, workingColor.g), workingColor.b) - min(min(workingColor.r, workingColor.g), workingColor.b);
                    float redGuard = 1.0 - smoothstep(0.32, 0.70, satNow);

                    if (uStudioLighting == 1) {
                        // Hero Spotlight: clean midtone focus radiance + gentle background separation (zero halo lines)
                        workingColor += workingColor * (0.06 + 0.07 * keyPos) * inten * effectiveSubject * hiGuard * redGuard;
                        workingColor *= mix(1.0, 1.0 - 0.08 * inten, bgZone);
                    } else if (uStudioLighting == 2) {
                        // Soft Studio Beauty: balanced softbox fill on mid-shadows without washing deep blacks
                        float midShadowFill = smoothstep(0.06, 0.38, lumNow) * (1.0 - smoothstep(0.42, 0.78, lumNow));
                        workingColor += workingColor * (0.10 * inten * effectiveSubject * midShadowFill);
                    } else if (uStudioLighting == 3) {
                        // Golden Key: subtle warm cinema key on subject + clean neutral background
                        workingColor += workingColor * vec3(1.03, 1.00, 0.94) * (0.07 + 0.06 * keyPos) * inten * effectiveSubject * hiGuard * redGuard;
                    } else if (uStudioLighting == 4) {
                        // Dramatic Rim: crisp cinema subject-to-backdrop contrast without artificial edge borders
                        workingColor += workingColor * (0.08 * inten * effectiveSubject * hiGuard * redGuard);
                        workingColor *= mix(1.0, 1.0 - 0.18 * inten, bgZone);
                    }
                    workingColor = clamp(workingColor, 0.0, 1.0);
                }

                // 3) Subtle Cartoon / Cel-Shaded Subject Stylization (preserves facial sharpness at low values)
                if (uCartoonAmount > 0.02) {
                    float stepPx = 1.2 + uCartoonAmount * 1.3;
                    vec3 cn = texture2D(uCamTex, camOffset(0.0, stepPx)).rgb;
                    vec3 cs = texture2D(uCamTex, camOffset(0.0, -stepPx)).rgb;
                    vec3 ce = texture2D(uCamTex, camOffset(stepPx, 0.0)).rgb;
                    vec3 cw = texture2D(uCamTex, camOffset(-stepPx, 0.0)).rgb;

                    vec3 smoothCol = (workingColor * 2.5 + cn + cs + ce + cw) / 6.5;
                    float lum = luma(smoothCol);
                    float levels = mix(12.0, 5.5, uCartoonAmount);
                    float quantLum = floor(lum * levels + 0.5) / levels;
                    vec3 celColor = smoothCol * (quantLum / max(lum, 0.03));
                    celColor = mix(smoothCol, celColor, 0.36 * uCartoonAmount);

                    float celLum = luma(celColor);
                    celColor = mix(vec3(celLum), celColor, 1.0 + 0.28 * uCartoonAmount);

                    float gx = luma(ce) - luma(cw);
                    float gy = luma(cn) - luma(cs);
                    float edgeMag = sqrt(gx * gx + gy * gy);
                    float outline = smoothstep(0.14, 0.32, edgeMag) * (0.45 * uCartoonAmount);
                    celColor *= (1.0 - outline * 0.62);

                    float styleMask = mix(1.0, max(effectiveSubject, 0.12), uCartoonSubjectOnly);
                    workingColor = mix(workingColor, clamp(celColor, 0.0, 1.0), styleMask * clamp(uCartoonAmount, 0.0, 1.0));
                }

                // 4) Hollywood LUT Color Grading
                vec3 graded = applyColorGrade(workingColor, uLutPreset);
                workingColor = mix(workingColor, graded, uGradeIntensity);

                // 5) Subtle Film Halation & Gentle Vignette (aligned upright via clampedMaskUv)
                if (uFilmPolish > 0.02) {
                    float vig = smoothstep(1.05, 0.36, length(clampedMaskUv - vec2(0.5)));
                    workingColor *= mix(1.0, 0.84 + 0.16 * vig, uFilmPolish);

                    float glow = smoothstep(0.78, 1.0, luma(workingColor));
                    workingColor += vec3(1.0, 0.90, 0.76) * glow * 0.06 * uFilmPolish;

                    float grain = fract(sin(dot(clampedMaskUv + vec2(uTime * 0.13), vec2(12.9898, 78.233))) * 437.5453);
                    workingColor += (grain - 0.5) * 0.015 * uFilmPolish;
                }

                gl_FragColor = vec4(clamp(workingColor, 0.0, 1.0), 1.0);
            }
        """
    }
}
