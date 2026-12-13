package com.example.camera

import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs ML Kit Selfie Segmentation on ImageAnalysis frames, applies temporal smoothing
 * so fast hand gestures stay crisp without flicker, and computes upper-body/head
 * focus coordinates for zero-hunting Hero Auto-Focus tracking.
 */
class SubjectSegmentationAnalyzer(
    private val onMaskReady: (
        width: Int,
        height: Int,
        maskBytes: ByteBuffer,
        hasSubject: Boolean,
        rotationDegrees: Int,
        rawImgWidth: Int,
        rawImgHeight: Int,
        subjectFocusX: Float,
        subjectFocusY: Float
    ) -> Unit
) : ImageAnalysis.Analyzer {

    private val segmenter: Segmenter = Segmentation.getClient(
        SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .build()
    )

    private val isBusy = AtomicBoolean(false)
    private var reusableBuffer: ByteBuffer? = null
    private var previousSmoothMask: FloatArray? = null

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || !isBusy.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val rawImgWidth = imageProxy.width
        val rawImgHeight = imageProxy.height
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)
        segmenter.process(inputImage)
            .addOnSuccessListener { mask ->
                val width = mask.width
                val height = mask.height
                val rawBuffer = mask.buffer
                rawBuffer.rewind()
                val floatBuf = rawBuffer.asFloatBuffer()

                val total = width * height
                val outBuf = if (reusableBuffer?.capacity() == total) {
                    reusableBuffer!!.apply { clear() }
                } else {
                    ByteBuffer.allocateDirect(total).also { reusableBuffer = it }
                }

                val prev = previousSmoothMask?.takeIf { it.size == total }
                val nextSmooth = if (prev != null) prev else FloatArray(total)

                var sum = 0f
                var maxConf = 0f
                var weightedX = 0f
                var weightTotal = 0f
                var minY = height
                var maxY = 0

                for (y in 0 until height) {
                    val rowOffset = y * width
                    for (x in 0 until width) {
                        val idx = rowOffset + x
                        val rawConf = floatBuf.get().coerceIn(0f, 1f)
                        val smoothed = if (prev != null) {
                            (rawConf * 0.72f + prev[idx] * 0.28f).coerceIn(0f, 1f)
                        } else {
                            rawConf
                        }
                        nextSmooth[idx] = smoothed
                        sum += smoothed
                        if (smoothed > maxConf) maxConf = smoothed
                        if (smoothed > 0.45f) {
                            weightedX += x * smoothed
                            weightTotal += smoothed
                            if (y < minY) minY = y
                            if (y > maxY) maxY = y
                        }
                        outBuf.put((smoothed * 255f).toInt().toByte())
                    }
                }
                previousSmoothMask = nextSmooth
                outBuf.flip()

                val meanConf = if (total > 0) sum / total else 0f
                val hasSubject = maxConf > 0.55f && meanConf in 0.02f..0.95f && weightTotal > 4f
                val focusX = if (hasSubject && width > 0) {
                    (weightedX / weightTotal / width).coerceIn(0.10f, 0.90f)
                } else 0.5f
                val focusY = if (hasSubject && height > 0 && maxY >= minY) {
                    // Aim AF/AE at the upper ~28% of the detected person (face & eyes!)
                    ((minY + (maxY - minY) * 0.28f) / height).coerceIn(0.10f, 0.85f)
                } else 0.42f

                onMaskReady(
                    width,
                    height,
                    outBuf,
                    hasSubject,
                    rotationDegrees,
                    rawImgWidth,
                    rawImgHeight,
                    focusX,
                    focusY
                )
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Segmentation failed", e)
            }
            .addOnCompleteListener {
                isBusy.set(false)
                imageProxy.close()
            }
    }

    fun close() {
        runCatching { segmenter.close() }
    }

    companion object {
        private const val TAG = "SubjectSegAnalyzer"
    }
}
