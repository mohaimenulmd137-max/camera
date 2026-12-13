package com.example.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.AspectRatioPreset
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Combines a silent CineToon video track and an external audio recording
 * (from the phone's default Voice Recorder app) into a single Hollywood MP4
 * using Jetpack Media3 Transformer.
 */
@OptIn(UnstableApi::class)
class AudioVideoMuxer(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null

    fun combine(
        videoUri: Uri,
        audioUri: Uri,
        audioOffsetMs: Long,
        outputAspectRatio: AspectRatioPreset?,
        audioGainMultiplier: Float = 1f,
        onProgress: (Int) -> Unit,
        onCompleted: (outputUri: Uri, displayName: String) -> Unit,
        onError: (String) -> Unit
    ) {
        cancel()

        val videoDurationMs = ExternalAudioHelper.getDurationMs(context, videoUri)
        val audioDurationMs = ExternalAudioHelper.getDurationMs(context, audioUri)

        val videoClipStartMs = if (audioOffsetMs < 0L) {
            (-audioOffsetMs).coerceAtMost((videoDurationMs - 300L).coerceAtLeast(0L))
        } else 0L

        val audioClipStartMs = if (audioOffsetMs > 0L) {
            audioOffsetMs.coerceAtMost((audioDurationMs - 300L).coerceAtLeast(0L))
        } else 0L

        val videoMediaItem = MediaItem.Builder()
            .setUri(videoUri)
            .apply {
                if (videoClipStartMs > 0L) {
                    setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(videoClipStartMs)
                            .build()
                    )
                }
            }
            .build()

        val audioMediaItem = MediaItem.Builder()
            .setUri(audioUri)
            .apply {
                if (audioClipStartMs > 0L) {
                    setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(audioClipStartMs)
                            .build()
                    )
                }
            }
            .build()

        val videoEffects = mutableListOf<Effect>()
        if (outputAspectRatio != null) {
            videoEffects += Presentation.createForAspectRatio(
                outputAspectRatio.ratio,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        }

        val editedVideo = EditedMediaItem.Builder(videoMediaItem)
            .setRemoveAudio(true)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val audioProcessors = mutableListOf<AudioProcessor>()
        if (audioGainMultiplier > 1.05f) {
            audioProcessors += StudioGainAudioProcessor(audioGainMultiplier)
        }

        val editedAudio = EditedMediaItem.Builder(audioMediaItem)
            .setRemoveVideo(true)
            .setEffects(Effects(audioProcessors, emptyList()))
            .build()

        val videoSequence = EditedMediaItemSequence.withVideoFrom(listOf(editedVideo))
        val audioSequence = EditedMediaItemSequence.withAudioFrom(listOf(editedAudio))
        val composition = Composition.Builder(videoSequence, audioSequence).build()

        val tempOutFile = File(context.cacheDir, "cinetoon_mux_${System.currentTimeMillis()}.mp4")
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val finalDisplayName = "CineToon_Hollywood_$timestamp.mp4"

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    activeTransformer = null
                    try {
                        val savedUri = saveTempFileToGallery(tempOutFile, finalDisplayName)
                        tempOutFile.delete()
                        if (savedUri != null) {
                            onCompleted(savedUri, finalDisplayName)
                        } else {
                            onError("Could not save combined video to gallery")
                        }
                    } catch (e: Exception) {
                        tempOutFile.delete()
                        onError(e.localizedMessage ?: "Failed to save combined video")
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    stopProgressPolling()
                    activeTransformer = null
                    tempOutFile.delete()
                    onError(exportException.localizedMessage ?: "Muxing error (${exportException.errorCodeName})")
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(composition, tempOutFile.absolutePath)
        startProgressPolling(transformer, onProgress)
    }

    private fun startProgressPolling(transformer: Transformer, onProgress: (Int) -> Unit) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(holder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 250L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    fun cancel() {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }

    private fun saveTempFileToGallery(source: File, displayName: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CineToon")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { input ->
                input.copyTo(out)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    /**
     * Soft-limited digital gain boost for quiet external Voice Recorder tracks in Combine Studio.
     */
    private class StudioGainAudioProcessor(
        private val gainMultiplier: Float
    ) : BaseAudioProcessor() {

        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
                throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
            }
            return inputAudioFormat
        }

        override fun queueInput(inputBuffer: java.nio.ByteBuffer) {
            val remaining = inputBuffer.remaining()
            if (remaining == 0) return
            val outBuf = replaceOutputBuffer(remaining)
            while (inputBuffer.hasRemaining()) {
                val sample = inputBuffer.short / 32768f
                val boosted = sample * gainMultiplier
                val absAmp = kotlin.math.abs(boosted)
                val limited = if (absAmp > 0.82f) {
                    val sign = if (boosted >= 0f) 1f else -1f
                    sign * (0.82f + 0.10f * kotlin.math.tanh(((absAmp - 0.82f) / 0.10f).toDouble()).toFloat())
                } else {
                    boosted
                }
                outBuf.putShort((limited.coerceIn(-0.98f, 0.98f) * 32767f).toInt().toShort())
            }
            outBuf.flip()
        }
    }
}
