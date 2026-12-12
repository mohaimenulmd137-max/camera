package com.example.camera

import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * OpenGL ES 2.0 real-time Cinema + iPhone Smart HDR + Low-Light Mirror Glow +
 * Subject Bokeh Blur + Subtle Cartoon Stylizer shader.
 */
class CinemaShaderProgram {

    private var programId = 0
    private var fallbackProgramId = 0

    private var aPositionLoc = -1
    private var aTexCoordLoc = -1
    private var uTexMatrixLoc = -1
    private var uTexelSizeLoc = -1
    private var uCamTexLoc = -1
    private var uMaskTexLoc = -1

    private var uLutPresetLoc = -1
    private var uGradeIntensityLoc = -1
    private var uSmartHdrLoc = -1
    private var uLowLightGlowLoc = -1
    private var uBgBlurLoc = -1
    private var uCartoonAmountLoc = -1
    private var uCartoonSubjectOnlyLoc = -1
    private var uFilmPolishLoc = -1
    private var uHasSubjectLoc = -1
    private var uMirrorMaskXLoc = -1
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
            uTexelSizeLoc = GLES20.glGetUniformLocation(programId, "uTexelSize")
            uCamTexLoc = GLES20.glGetUniformLocation(programId, "uCamTex")
            uMaskTexLoc = GLES20.glGetUniformLocation(programId, "uMaskTex")

            uLutPresetLoc = GLES20.glGetUniformLocation(programId, "uLutPreset")
            uGradeIntensityLoc = GLES20.glGetUniformLocation(programId, "uGradeIntensity")
            uSmartHdrLoc = GLES20.glGetUniformLocation(programId, "uSmartHdr")
            uLowLightGlowLoc = GLES20.glGetUniformLocation(programId, "uLowLightGlow")
            uBgBlurLoc = GLES20.glGetUniformLocation(programId, "uBgBlur")
            uCartoonAmountLoc = GLES20.glGetUniformLocation(programId, "uCartoonAmount")
            uCartoonSubjectOnlyLoc = GLES20.glGetUniformLocation(programId, "uCartoonSubjectOnly")
            uFilmPolishLoc = GLES20.glGetUniformLocation(programId, "uFilmPolish")
            uHasSubjectLoc = GLES20.glGetUniformLocation(programId, "uHasSubject")
            uMirrorMaskXLoc = GLES20.glGetUniformLocation(programId, "uMirrorMaskX")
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
        viewportWidth: Int,
        viewportHeight: Int,
        lutPreset: Int,
        gradeIntensity: Float,
        smartHdr: Float,
        lowLightGlow: Float,
        bgBlur: Float,
        cartoonAmount: Float,
        cartoonSubjectOnly: Boolean,
        filmPolish: Float,
        hasSubjectMask: Boolean,
        mirrorMaskX: Boolean,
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
            GLES20.glUniform1f(uCartoonAmountLoc, cartoonAmount)
            GLES20.glUniform1f(uCartoonSubjectOnlyLoc, if (cartoonSubjectOnly) 1f else 0f)
            GLES20.glUniform1f(uFilmPolishLoc, filmPolish)
            GLES20.glUniform1f(uHasSubjectLoc, if (hasSubjectMask) 1f else 0f)
            GLES20.glUniform1f(uMirrorMaskXLoc, if (mirrorMaskX) 1f else 0f)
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
            uniform vec2 uTexelSize;
            varying vec2 vTexCoord;
            varying vec2 vScreenUv;
            varying vec2 vCamStepX;
            varying vec2 vCamStepY;
            void main() {
                gl_Position = aPosition;
                vScreenUv = aTexCoord.xy;
                vTexCoord = (uTexMatrix * aTexCoord).xy;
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
            uniform float uCartoonAmount;
            uniform float uCartoonSubjectOnly;
            uniform float uFilmPolish;
            uniform float uHasSubject;
            uniform float uMirrorMaskX;
            uniform float uTime;

            varying vec2 vTexCoord;
            varying vec2 vScreenUv;
            varying vec2 vCamStepX;
            varying vec2 vCamStepY;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            vec2 camOffset(float dx, float dy) {
                return clamp(vTexCoord + vCamStepX * dx + vCamStepY * dy, vec2(0.001), vec2(0.999));
            }

            // ACES-inspired filmic highlight compression: protects bright sunlight & skin highlights from blowing out
            vec3 smartHdrToneMap(vec3 col, float strength) {
                if (strength <= 0.01) return col;
                float lum = luma(col);
                // Compress highlights softly above 0.58 while preserving midtones
                float shoulder = smoothstep(0.50, 1.0, lum);
                vec3 compressed = col / (vec3(1.0) + max(col - vec3(0.55), vec3(0.0)) * (0.95 * strength));
                // Lift deep crushed shadows slightly for wide dynamic range
                float shadowLift = (1.0 - smoothstep(0.0, 0.35, lum)) * (0.14 * strength);
                vec3 hdr = mix(col, compressed, shoulder * 0.85) + vec3(shadowLift * 0.85, shadowLift * 0.88, shadowLift * 0.92);
                // Micro-contrast restoration so HDR never looks flat
                vec3 sCurve = hdr * hdr * (3.0 - 2.0 * hdr);
                hdr = mix(hdr, sCurve, 0.22 * strength);
                return clamp(hdr, 0.0, 1.0);
            }

            vec3 applyColorGrade(vec3 col, int preset) {
                vec3 film = col * col * (3.0 - 2.0 * col);
                col = mix(col, film, 0.28);

                if (preset == 1) {
                    // Blockbuster Teal & Orange (shadow-safe so faces never darken)
                    float lum = luma(col);
                    vec3 shadows = vec3(0.02, 0.11, 0.15);
                    vec3 highlights = vec3(1.05, 0.90, 0.74);
                    col = mix(col + shadows * (1.0 - lum) * 0.38, col * highlights, smoothstep(0.32, 0.88, lum));
                    col = mix(vec3(lum), col, 1.14);
                } else if (preset == 2) {
                    // Kodak 2383 Cinema
                    float lum = luma(col);
                    col = pow(max(col, vec3(0.001)), vec3(1.02, 1.0, 0.97));
                    col.r += 0.03 * smoothstep(0.3, 0.9, lum);
                    col.b += 0.02 * (1.0 - smoothstep(0.0, 0.5, lum));
                    col = mix(vec3(lum), col, 1.12);
                } else if (preset == 3) {
                    // Golden Hour Anamorphic
                    col *= vec3(1.07, 1.01, 0.89);
                    col += vec3(0.035, 0.018, 0.0) * smoothstep(0.4, 1.0, luma(col));
                } else if (preset == 4) {
                    // Moody Neo-Noir
                    float lum = luma(col);
                    vec3 noir = vec3(lum);
                    noir = noir * noir * (3.0 - 2.0 * noir);
                    col = mix(noir * vec3(0.93, 0.98, 1.05), col, 0.28);
                } else if (preset == 5) {
                    // Toon Cinema Vivid
                    float lum = luma(col);
                    col = mix(vec3(lum), col, 1.35);
                    col = pow(max(col, vec3(0.001)), vec3(0.92));
                }
                return clamp(col, 0.0, 1.0);
            }

            void main() {
                vec3 baseColor = texture2D(uCamTex, vTexCoord).rgb;

                vec2 maskUv = vec2(mix(vScreenUv.x, 1.0 - vScreenUv.x, uMirrorMaskX), 1.0 - vScreenUv.y);
                float rawMask = texture2D(uMaskTex, maskUv).r;
                float subjectMask = smoothstep(0.28, 0.72, rawMask);

                float distCenter = length((vScreenUv - vec2(0.5, 0.5)) * vec2(1.0, 0.82));
                float radialSubject = 1.0 - smoothstep(0.22, 0.62, distCenter);
                float effectiveSubject = mix(radialSubject, subjectMask, uHasSubject);

                // 0) Low-Light Mirror-Clear Subject Denoise & Relighting (makes even 5MP dark shots clean & luminous)
                vec3 workingColor = baseColor;
                vec3 n = texture2D(uCamTex, camOffset(0.0, 1.5)).rgb;
                vec3 s = texture2D(uCamTex, camOffset(0.0, -1.5)).rgb;
                vec3 e = texture2D(uCamTex, camOffset(1.5, 0.0)).rgb;
                vec3 w = texture2D(uCamTex, camOffset(-1.5, 0.0)).rgb;

                if (uLowLightGlow > 0.02) {
                    // Edge-preserving bilateral skin polish (removes noisy grain while keeping eyes/hair sharp)
                    float wn = exp(-dot(n - baseColor, n - baseColor) * 18.0);
                    float ws = exp(-dot(s - baseColor, s - baseColor) * 18.0);
                    float we = exp(-dot(e - baseColor, e - baseColor) * 18.0);
                    float ww = exp(-dot(w - baseColor, w - baseColor) * 18.0);
                    float wSum = 1.0 + wn + ws + we + ww;
                    vec3 denoised = (baseColor + n * wn + s * ws + e * we + w * ww) / wSum;
                    workingColor = mix(baseColor, denoised, clamp(uLowLightGlow * 0.85, 0.0, 0.90));

                    // Subject-targeted low-light shadow lift + mirror-clear skin glow
                    float baseLum = luma(workingColor);
                    float darkFactor = 1.0 - smoothstep(0.12, 0.68, baseLum);
                    float subjWeight = mix(0.30, 1.0, effectiveSubject);
                    // Lift dark faces cleanly without greying out pure black
                    vec3 relit = pow(max(workingColor, vec3(0.002)), vec3(mix(1.0, 0.68, uLowLightGlow * darkFactor * subjWeight)));
                    // Gentle warm studio key-light & clarity pop on subject
                    relit += workingColor * (0.16 * uLowLightGlow * subjWeight * darkFactor);
                    vec3 detail = baseColor - (n + s + e + w) * 0.25;
                    relit += detail * (0.28 * uLowLightGlow * subjWeight);
                    // Slight healthy skin vibrance boost
                    float rLum = luma(relit);
                    relit = mix(vec3(rLum), relit, 1.0 + 0.14 * uLowLightGlow * subjWeight);
                    workingColor = clamp(relit, 0.0, 1.0);
                }

                // 1) iPhone Smart HDR (protects highlights in bright sunlight & balances shadows)
                workingColor = smartHdrToneMap(workingColor, uSmartHdr);

                // 2) Subject-Preserving Creamy Bokeh Background Blur
                float blurWeight = (1.0 - effectiveSubject) * uBgBlur;
                if (blurWeight > 0.02) {
                    float r = 4.0 + blurWeight * 16.0;
                    vec3 acc = workingColor;
                    acc += texture2D(uCamTex, camOffset( r,  0.0)).rgb;
                    acc += texture2D(uCamTex, camOffset(-r,  0.0)).rgb;
                    acc += texture2D(uCamTex, camOffset(0.0,  r)).rgb;
                    acc += texture2D(uCamTex, camOffset(0.0, -r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.7 * r,  0.7 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.7 * r,  0.7 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.7 * r, -0.7 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.7 * r, -0.7 * r)).rgb;
                    vec3 blurred = smartHdrToneMap(acc / 9.0, uSmartHdr * 0.7);
                    workingColor = mix(workingColor, blurred, clamp(blurWeight * 1.15, 0.0, 1.0));
                }

                // 3) Subtle Cartoon / Cel-Shaded Subject Stylization
                if (uCartoonAmount > 0.02) {
                    float stepPx = 1.3 + uCartoonAmount * 1.4;
                    vec3 cn = texture2D(uCamTex, camOffset(0.0, stepPx)).rgb;
                    vec3 cs = texture2D(uCamTex, camOffset(0.0, -stepPx)).rgb;
                    vec3 ce = texture2D(uCamTex, camOffset(stepPx, 0.0)).rgb;
                    vec3 cw = texture2D(uCamTex, camOffset(-stepPx, 0.0)).rgb;

                    vec3 smoothCol = (workingColor * 2.0 + cn + cs + ce + cw) / 6.0;
                    float lum = luma(smoothCol);
                    float levels = mix(10.0, 5.5, uCartoonAmount);
                    float quantLum = floor(lum * levels + 0.5) / levels;
                    vec3 celColor = smoothCol * (quantLum / max(lum, 0.03));
                    celColor = mix(smoothCol, celColor, 0.38 * uCartoonAmount);

                    float celLum = luma(celColor);
                    celColor = mix(vec3(celLum), celColor, 1.0 + 0.32 * uCartoonAmount);

                    float gx = luma(ce) - luma(cw);
                    float gy = luma(cn) - luma(cs);
                    float edgeMag = sqrt(gx * gx + gy * gy);
                    float outline = smoothstep(0.12, 0.30, edgeMag) * (0.48 * uCartoonAmount);
                    celColor *= (1.0 - outline * 0.65);

                    float styleMask = mix(1.0, max(effectiveSubject, 0.12), uCartoonSubjectOnly);
                    workingColor = mix(workingColor, clamp(celColor, 0.0, 1.0), styleMask * clamp(uCartoonAmount * 1.1, 0.0, 1.0));
                }

                // 4) Hollywood LUT Color Grading
                vec3 graded = applyColorGrade(workingColor, uLutPreset);
                workingColor = mix(workingColor, graded, uGradeIntensity);

                // 5) Film Polish: subtle highlight halation/bloom, gentle vignette & fine grain
                if (uFilmPolish > 0.02) {
                    float vig = smoothstep(1.0, 0.32, length(vScreenUv - vec2(0.5)));
                    workingColor *= mix(1.0, 0.78 + 0.22 * vig, uFilmPolish);

                    float glow = smoothstep(0.74, 1.0, luma(workingColor));
                    workingColor += vec3(1.0, 0.88, 0.70) * glow * 0.08 * uFilmPolish;

                    float grain = fract(sin(dot(vScreenUv + vec2(uTime * 0.13), vec2(12.9898, 78.233))) * 437.5453);
                    workingColor += (grain - 0.5) * 0.022 * uFilmPolish;
                }

                gl_FragColor = vec4(clamp(workingColor, 0.0, 1.0), 1.0);
            }
        """
    }
}
