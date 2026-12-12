package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.model.CameraEffectConfig
import com.example.model.VideoResolutionPreset
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Manages CameraX binding with Video-Only recording (mic never touched),
 * CinemaSurfaceProcessor GL effects, ML Kit subject segmentation, and safe Camera2 FPS/EV controls.
 */
class CinemaCameraController(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    val surfaceProcessor = CinemaSurfaceProcessor()
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val segmentationAnalyzer = SubjectSegmentationAnalyzer { w, h, buf, hasSubject, rotDeg ->
        surfaceProcessor.updateSubjectMask(w, h, buf, hasSubject, rotDeg)
    }

    var exposureRange: IntRange = -12..12
        private set

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        config: CameraEffectConfig,
        onBound: (exposureRange: IntRange) -> Unit,
        onError: (String) -> Unit
    ) {
        surfaceProcessor.updateConfig(config)
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                provider.unbindAll()

                val selector = if (config.isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                // Query device-supported FPS ranges so we never force an invalid range like [24, 24]
                val supportedFpsRange = findSupportedFpsRange(provider, selector, config.fps.fps)

                val displayRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                val previewBuilder = Preview.Builder()
                    .setTargetRotation(displayRotation)
                if (supportedFpsRange != null) {
                    Camera2Interop.Extender(previewBuilder).setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        supportedFpsRange
                    )
                }
                val preview = previewBuilder.build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }

                val targetQuality = when (config.resolution) {
                    VideoResolutionPreset.HD_720 -> Quality.HD
                    VideoResolutionPreset.FHD_1080 -> Quality.FHD
                    VideoResolutionPreset.UHD_4K -> Quality.UHD
                }
                val qualitySelector = QualitySelector.from(
                    targetQuality,
                    FallbackStrategy.higherQualityOrLowerThan(Quality.HD)
                )
                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .setTargetVideoEncodingBitRate(22_000_000)
                    .build()
                val vcBuilder = VideoCapture.Builder(recorder)
                    .setTargetRotation(displayRotation)
                if (supportedFpsRange != null) {
                    Camera2Interop.Extender(vcBuilder).setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        supportedFpsRange
                    )
                }
                val vc = vcBuilder.build()
                videoCapture = vc

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    android.util.Size(480, 360),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            ).build()
                    )
                    .build()
                    .apply {
                        setAnalyzer(analysisExecutor, segmentationAnalyzer)
                    }

                val cameraEffect = surfaceProcessor.createCameraEffect { throwable ->
                    Log.e(TAG, "CameraEffect error", throwable)
                }

                val boundCamera = bindWithGracefulFallback(
                    provider = provider,
                    lifecycleOwner = lifecycleOwner,
                    selector = selector,
                    preview = preview,
                    videoCapture = vc,
                    analysis = analysis,
                    cameraEffect = cameraEffect
                )
                camera = boundCamera

                val expState = boundCamera.cameraInfo.exposureState
                exposureRange = if (expState.isExposureCompensationSupported) {
                    expState.exposureCompensationRange.lower..expState.exposureCompensationRange.upper
                } else {
                    0..0
                }
                applyLiveControls(config)
                onBound(exposureRange)
            } catch (e: Exception) {
                Log.e(TAG, "Camera binding failed", e)
                onError(e.localizedMessage ?: "Unable to initialize camera")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun findSupportedFpsRange(
        provider: ProcessCameraProvider,
        selector: CameraSelector,
        targetFps: Int
    ): Range<Int>? {
        return try {
            val info = selector.filter(provider.availableCameraInfos).firstOrNull() ?: return null
            val ranges = Camera2CameraInfo.from(info)
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?: return null
            // Prefer adaptive range (lower < upper == targetFps, e.g. [15, 30]) so low-light scenes get longer exposure!
            ranges.filter { it.upper == targetFps && it.lower < it.upper }
                .minByOrNull { it.lower }
                ?: ranges.firstOrNull { it.upper == targetFps }
                ?: ranges.filter { targetFps in it.lower..it.upper }.maxByOrNull { it.upper - it.lower }
        } catch (_: Exception) {
            null
        }
    }

    private fun bindWithGracefulFallback(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        preview: Preview,
        videoCapture: VideoCapture<Recorder>,
        analysis: ImageAnalysis,
        cameraEffect: androidx.camera.core.CameraEffect
    ): Camera {
        return try {
            val fullGroup = UseCaseGroup.Builder()
                .addUseCase(preview)
                .addUseCase(videoCapture)
                .addUseCase(analysis)
                .addEffect(cameraEffect)
                .build()
            provider.bindToLifecycle(lifecycleOwner, selector, fullGroup)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "3-stream CameraEffect binding unsupported; retrying without ImageAnalysis", e)
            provider.unbindAll()
            try {
                val twoStreamGroup = UseCaseGroup.Builder()
                    .addUseCase(preview)
                    .addUseCase(videoCapture)
                    .addEffect(cameraEffect)
                    .build()
                provider.bindToLifecycle(lifecycleOwner, selector, twoStreamGroup)
            } catch (e2: IllegalArgumentException) {
                Log.w(TAG, "CameraEffect unsupported on device; falling back to standard Preview+VideoCapture", e2)
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
            }
        }
    }

    fun applyLiveControls(config: CameraEffectConfig) {
        surfaceProcessor.updateConfig(config)
        val cam = camera ?: return
        val control = cam.cameraControl
        if (cam.cameraInfo.hasFlashUnit()) {
            control.enableTorch(config.isTorchOn && !config.isFrontCamera)
        }
        control.setLinearZoom(config.linearZoom.coerceIn(0f, 1f))
        if (cam.cameraInfo.exposureState.isExposureCompensationSupported) {
            val clamped = config.exposureIndex.coerceIn(exposureRange.first, exposureRange.last)
            control.setExposureCompensationIndex(clamped)
        }
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float, lockFocus: Boolean) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val builder = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
        if (lockFocus) {
            builder.disableAutoCancel()
        } else {
            builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
        }
        cam.cameraControl.startFocusAndMetering(builder.build())
    }

    /**
     * Records SILENT VIDEO ONLY (no .withAudioEnabled()) so the phone's default Voice Recorder
     * can simultaneously capture studio audio without microphone conflict.
     */
    fun startSilentRecording(
        onStarted: () -> Unit,
        onDurationUpdateMs: (Long) -> Unit,
        onFinalized: (uriString: String, displayName: String, durationMs: Long) -> Unit,
        onError: (String) -> Unit
    ) {
        val vc = videoCapture ?: run {
            onError("Camera not ready yet")
            return
        }
        if (activeRecording != null) return

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val displayName = "CineToon_Silent_$timestamp"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CineToon")
            }
        }
        val mediaStoreOutput = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()

        val pending = vc.output.prepareRecording(context, mediaStoreOutput)

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onStarted()
                is VideoRecordEvent.Status -> {
                    val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                    onDurationUpdateMs(durationMs)
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    if (event.hasError()) {
                        onError("Recording failed (code ${event.error})")
                    } else {
                        val uri = event.outputResults.outputUri
                        val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                        onFinalized(uri.toString(), "$displayName.mp4", durationMs)
                    }
                }
            }
        }
    }

    fun stopRecording() {
        activeRecording?.stop()
    }

    fun release() {
        activeRecording?.stop()
        activeRecording = null
        cameraProvider?.unbindAll()
        segmentationAnalyzer.close()
        analysisExecutor.shutdown()
        surfaceProcessor.release()
    }

    companion object {
        private const val TAG = "CinemaCameraController"
    }
}
