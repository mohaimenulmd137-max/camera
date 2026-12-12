package com.example.camera

import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * OpenGL ES 2.0 real-time Cinema + Subject Bokeh Blur + Subtle Cartoon Stylizer shader.
 * Avoids uniform precision mismatches across Adreno/Mali GPUs by keeping uTexMatrix
 * strictly in the vertex shader and passing directional texture steps via varyings.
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

            vec3 applyColorGrade(vec3 col, int preset) {
                vec3 film = col * col * (3.0 - 2.0 * col);
                col = mix(col, film, 0.35);

                if (preset == 1) {
                    float lum = luma(col);
                    vec3 shadows = vec3(0.04, 0.16, 0.21);
                    vec3 highlights = vec3(1.06, 0.88, 0.68);
                    col = mix(col + shadows * (1.0 - lum) * 0.48, col * highlights, smoothstep(0.28, 0.85, lum));
                    col = mix(vec3(lum), col, 1.15);
                } else if (preset == 2) {
                    float lum = luma(col);
                    col = pow(max(col, vec3(0.001)), vec3(1.06, 1.02, 0.97));
                    col.r += 0.035 * smoothstep(0.3, 0.9, lum);
                    col.b += 0.025 * (1.0 - smoothstep(0.0, 0.5, lum));
                    col = mix(vec3(lum), col, 1.12);
                } else if (preset == 3) {
                    col *= vec3(1.09, 1.01, 0.86);
                    col += vec3(0.04, 0.02, 0.0) * smoothstep(0.4, 1.0, luma(col));
                } else if (preset == 4) {
                    float lum = luma(col);
                    vec3 noir = vec3(lum);
                    noir = noir * noir * (3.0 - 2.0 * noir);
                    col = mix(noir * vec3(0.92, 0.98, 1.06), col, 0.24);
                } else if (preset == 5) {
                    float lum = luma(col);
                    col = mix(vec3(lum), col, 1.38);
                    col = pow(max(col, vec3(0.001)), vec3(0.94));
                }
                return clamp(col, 0.0, 1.0);
            }

            void main() {
                vec3 baseColor = texture2D(uCamTex, vTexCoord).rgb;

                vec2 maskUv = vec2(mix(vScreenUv.x, 1.0 - vScreenUv.x, uMirrorMaskX), 1.0 - vScreenUv.y);
                float rawMask = texture2D(uMaskTex, maskUv).r;
                float subjectMask = smoothstep(0.30, 0.72, rawMask);

                float distCenter = length((vScreenUv - vec2(0.5, 0.5)) * vec2(1.0, 0.8));
                float radialSubject = 1.0 - smoothstep(0.22, 0.62, distCenter);
                float effectiveSubject = mix(radialSubject, subjectMask, uHasSubject);

                // 1) Subject-Preserving Bokeh Background Blur
                vec3 workingColor = baseColor;
                float blurWeight = (1.0 - effectiveSubject) * uBgBlur;
                if (blurWeight > 0.02) {
                    float r = 4.0 + blurWeight * 16.0;
                    vec3 acc = baseColor;
                    acc += texture2D(uCamTex, camOffset( r,  0.0)).rgb;
                    acc += texture2D(uCamTex, camOffset(-r,  0.0)).rgb;
                    acc += texture2D(uCamTex, camOffset(0.0,  r)).rgb;
                    acc += texture2D(uCamTex, camOffset(0.0, -r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.7 * r,  0.7 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.7 * r,  0.7 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset( 0.7 * r, -0.7 * r)).rgb;
                    acc += texture2D(uCamTex, camOffset(-0.7 * r, -0.7 * r)).rgb;
                    vec3 blurred = acc / 9.0;
                    workingColor = mix(baseColor, blurred, clamp(blurWeight * 1.15, 0.0, 1.0));
                }

                // 2) Subtle Cartoon / Cel-Shaded Subject Stylization
                if (uCartoonAmount > 0.02) {
                    float stepPx = 1.3 + uCartoonAmount * 1.4;
                    vec3 n = texture2D(uCamTex, camOffset(0.0, stepPx)).rgb;
                    vec3 s = texture2D(uCamTex, camOffset(0.0, -stepPx)).rgb;
                    vec3 e = texture2D(uCamTex, camOffset(stepPx, 0.0)).rgb;
                    vec3 w = texture2D(uCamTex, camOffset(-stepPx, 0.0)).rgb;

                    vec3 smoothCol = (workingColor * 2.0 + n + s + e + w) / 6.0;
                    float lum = luma(smoothCol);
                    float levels = mix(10.0, 5.5, uCartoonAmount);
                    float quantLum = floor(lum * levels + 0.5) / levels;
                    vec3 celColor = smoothCol * (quantLum / max(lum, 0.03));
                    celColor = mix(smoothCol, celColor, 0.42 * uCartoonAmount);

                    float celLum = luma(celColor);
                    celColor = mix(vec3(celLum), celColor, 1.0 + 0.35 * uCartoonAmount);

                    float gx = luma(e) - luma(w);
                    float gy = luma(n) - luma(s);
                    float edgeMag = sqrt(gx * gx + gy * gy);
                    float outline = smoothstep(0.11, 0.28, edgeMag) * (0.55 * uCartoonAmount);
                    celColor *= (1.0 - outline * 0.72);

                    float styleMask = mix(1.0, max(effectiveSubject, 0.12), uCartoonSubjectOnly);
                    workingColor = mix(workingColor, clamp(celColor, 0.0, 1.0), styleMask * clamp(uCartoonAmount * 1.15, 0.0, 1.0));
                }

                // 3) Hollywood LUT Color Grading
                vec3 graded = applyColorGrade(workingColor, uLutPreset);
                workingColor = mix(workingColor, graded, uGradeIntensity);

                // 4) Film Polish: subtle highlight halation/bloom, vignette & fine organic grain
                if (uFilmPolish > 0.02) {
                    float vig = smoothstep(0.95, 0.28, length(vScreenUv - vec2(0.5)));
                    workingColor *= mix(1.0, 0.68 + 0.32 * vig, uFilmPolish);

                    float glow = smoothstep(0.76, 1.0, luma(workingColor));
                    workingColor += vec3(1.0, 0.86, 0.65) * glow * 0.09 * uFilmPolish;

                    float grain = fract(sin(dot(vScreenUv + vec2(uTime * 0.13), vec2(12.9898, 78.233))) * 437.5453);
                    workingColor += (grain - 0.5) * 0.035 * uFilmPolish;
                }

                gl_FragColor = vec4(clamp(workingColor, 0.0, 1.0), 1.0);
            }
        """
    }
}
