package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Records clean 48kHz voice-enhanced studio AAC audio in lockstep with CineToon video
 * when Auto Studio Mic mode is active, then feeds directly into AudioVideoMuxer.
 */
class StudioAudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun start(): Boolean {
        stopAndDelete()
        val file = File(context.cacheDir, "cinetoon_voice_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(192_000)
                setAudioSamplingRate(48_000)
                setAudioChannels(1)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            outputFile = file
            true
        } catch (e: Exception) {
            Log.w(TAG, "VOICE_RECOGNITION failed, trying CAMCORDER audio source", e)
            runCatching { mr.reset() }
            try {
                mr.apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(192_000)
                    setAudioSamplingRate(48_000)
                    setOutputFile(file.absolutePath)
                    prepare()
                    start()
                }
                recorder = mr
                outputFile = file
                true
            } catch (e2: Exception) {
                Log.e(TAG, "StudioAudioRecorder failed to start", e2)
                runCatching { mr.release() }
                file.delete()
                false
            }
        }
    }

    fun stopAndGetUri(): Uri? {
        val mr = recorder ?: return null
        val file = outputFile
        recorder = null
        return try {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 0L) Uri.fromFile(file) else null
        } catch (e: Exception) {
            Log.e(TAG, "StudioAudioRecorder stop failed", e)
            runCatching { mr.release() }
            null
        }
    }

    fun stopAndDelete() {
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    companion object {
        private const val TAG = "StudioAudioRecorder"
    }
}
