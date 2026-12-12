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
 * Runs ML Kit Selfie Segmentation on ImageAnalysis frames and streams a compact
 * confidence mask to the OpenGL shader without blocking camera frames.
 */
class SubjectSegmentationAnalyzer(
    private val onMaskReady: (
        width: Int,
        height: Int,
        maskBytes: ByteBuffer,
        hasSubject: Boolean,
        rotationDegrees: Int
    ) -> Unit
) : ImageAnalysis.Analyzer {

    private val segmenter: Segmenter = Segmentation.getClient(
        SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .build()
    )

    private val isBusy = AtomicBoolean(false)
    private var reusableBuffer: ByteBuffer? = null

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || !isBusy.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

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

                var sum = 0f
                var maxConf = 0f
                for (i in 0 until total) {
                    val conf = floatBuf.get()
                    sum += conf
                    if (conf > maxConf) maxConf = conf
                    val byteVal = (conf.coerceIn(0f, 1f) * 255f).toInt().toByte()
                    outBuf.put(byteVal)
                }
                outBuf.flip()
                val meanConf = if (total > 0) sum / total else 0f
                val hasSubject = maxConf > 0.55f && meanConf in 0.02f..0.95f
                onMaskReady(width, height, outBuf, hasSubject, rotationDegrees)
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
