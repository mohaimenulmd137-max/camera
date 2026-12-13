package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Process
import android.util.Log
import com.example.model.MicBoostLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

data class ActiveMicInfo(
    val displayName: String,
    val isExternalUsb: Boolean
)

/**
 * High-Gain Broadcast Studio Audio Engine:
 * - Automatically detects and routes USB-C / external dynamic mics (e.g., Maono PD100X)
 * - Captures raw 48kHz PCM via AudioRecord (bypassing low-level VOICE_RECOGNITION attenuation)
 * - Applies real-time Hollywood Broadcast DSP: 80Hz rumble filter, adaptive preamp boost (+20dB max),
 *   presence clarity EQ, and soft-knee brickwall limiter so dynamic mics sound loud & rich with zero clipping
 * - Encodes 192kbps AAC MPEG_4 directly for seamless Auto-Combine with CineToon video
 */
class StudioAudioRecorder(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _activeMicInfo = MutableStateFlow(detectPreferredMicInfo())
    val activeMicInfo: StateFlow<ActiveMicInfo> = _activeMicInfo.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val isRecordingFlag = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var outputFile: File? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _activeMicInfo.value = detectPreferredMicInfo()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _activeMicInfo.value = detectPreferredMicInfo()
        }
    }

    init {
        runCatching { audioManager.registerAudioDeviceCallback(deviceCallback, null) }
    }

    fun refreshMicInfo() {
        _activeMicInfo.value = detectPreferredMicInfo()
    }

    private fun findPreferredInputDevice(): AudioDeviceInfo? {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val priorityTypes = listOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_LINE_ANALOG
        )
        for (type in priorityTypes) {
            val match = inputs.firstOrNull { it.type == type }
            if (match != null) return match
        }
        return inputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
    }

    private fun detectPreferredMicInfo(): ActiveMicInfo {
        val dev = findPreferredInputDevice() ?: return ActiveMicInfo("Phone Mic", isExternalUsb = false)
        val rawName = dev.productName?.toString()?.trim().orEmpty()
        return when (dev.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET -> {
                val label = if (rawName.isNotBlank()) "USB Mic · $rawName" else "USB Studio Mic"
                ActiveMicInfo(label, isExternalUsb = true)
            }
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_LINE_ANALOG -> {
                val label = if (rawName.isNotBlank()) "Wired Mic · $rawName" else "External Wired Mic"
                ActiveMicInfo(label, isExternalUsb = true)
            }
            else -> ActiveMicInfo("Phone Studio Mic", isExternalUsb = false)
        }
    }

    @SuppressLint("MissingPermission")
    fun start(boostLevel: MicBoostLevel): Boolean {
        stopAndDelete()
        refreshMicInfo()

        val preferredDevice = findPreferredInputDevice()
        val isUsbMic = preferredDevice?.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            preferredDevice?.type == AudioDeviceInfo.TYPE_USB_HEADSET

        val sampleRates = intArrayOf(48_000, 44_100)
        var chosenRate = 48_000
        var chosenMinBuf = 0
        var audioRecord: AudioRecord? = null

        val sources = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.CAMCORDER
        )

        outer@ for (rate in sampleRates) {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val bufSize = (minBuf * 4).coerceAtLeast(8192)
            for (src in sources) {
                val rec = runCatching {
                    AudioRecord(
                        src,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufSize
                    )
                }.getOrNull()
                if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                    if (preferredDevice != null) {
                        rec.setPreferredDevice(preferredDevice)
                    }
                    audioRecord = rec
                    chosenRate = rate
                    chosenMinBuf = bufSize
                    break@outer
                } else {
                    runCatching { rec?.release() }
                }
            }
        }

        val activeRecord = audioRecord ?: run {
            Log.e(TAG, "Unable to initialize AudioRecord")
            return false
        }

        val file = File(context.cacheDir, "cinetoon_voice_${System.currentTimeMillis()}.m4a")
        outputFile = file
        isRecordingFlag.set(true)

        val readyLatch = java.util.concurrent.CountDownLatch(1)
        var startedOk = false

        workerThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var codec: MediaCodec? = null
            var muxer: MediaMuxer? = null
            var muxerStarted = false

            try {
                val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, chosenRate, 1).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, chosenMinBuf * 2)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
                muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

                activeRecord.startRecording()
                startedOk = activeRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING
                readyLatch.countDown()

                if (!startedOk) {
                    return@Thread
                }

                val readSamples = 1024
                val shortBuf = ShortArray(readSamples)
                val byteBuf = ByteArray(readSamples * 2)
                val bufferInfo = MediaCodec.BufferInfo()
                var trackIndex = -1
                var totalSamples = 0L

                // Broadcast Studio DSP state (smooth per-sample gain + warm studio EQ)
                var hpPrevIn = 0f
                var hpPrevOut = 0f
                var warmLow = 0f
                var prevSample = 0f
                var envRms = 0.01f
                var currentGain = 1.0f
                val maxBoost = boostLevel.multiplier * (if (isUsbMic) 1.35f else 1.0f)

                while (isRecordingFlag.get()) {
                    val readCount = activeRecord.read(shortBuf, 0, readSamples)
                    if (readCount > 0) {
                        val nextState = processStudioDsp(
                            samples = shortBuf,
                            count = readCount,
                            maxBoost = maxBoost,
                            state = DspState(hpPrevIn, hpPrevOut, warmLow, prevSample, envRms, currentGain)
                        )
                        hpPrevIn = nextState.hpPrevIn
                        hpPrevOut = nextState.hpPrevOut
                        warmLow = nextState.warmLow
                        prevSample = nextState.prevSample
                        envRms = nextState.envRms
                        currentGain = nextState.currentGain

                        var idx = 0
                        for (i in 0 until readCount) {
                            val s = shortBuf[i].toInt()
                            byteBuf[idx++] = (s and 0xFF).toByte()
                            byteBuf[idx++] = ((s ushr 8) and 0xFF).toByte()
                        }

                        val ptsUs = totalSamples * 1_000_000L / chosenRate
                        totalSamples += readCount

                        feedEncoder(codec, byteBuf, readCount * 2, ptsUs, 0)
                        val result = drainEncoder(codec, muxer, bufferInfo, trackIndex, muxerStarted, endOfStream = false)
                        trackIndex = result.first
                        muxerStarted = result.second
                        _micLevel.value = nextState.vuMeter
                    }
                }

                // Signal End-Of-Stream cleanly
                val eosPtsUs = totalSamples * 1_000_000L / chosenRate
                feedEncoder(codec, ByteArray(0), 0, eosPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                val finalRes = drainEncoder(codec, muxer, bufferInfo, trackIndex, muxerStarted, endOfStream = true)
                muxerStarted = finalRes.second
            } catch (e: Exception) {
                Log.e(TAG, "StudioAudioRecorder worker error", e)
                readyLatch.countDown()
            } finally {
                _micLevel.value = 0f
                runCatching { activeRecord.stop() }
                runCatching { activeRecord.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                if (muxerStarted) {
                    runCatching { muxer?.stop() }
                }
                runCatching { muxer?.release() }
            }
        }, "CineToonAudioDSP")
        workerThread?.start()

        runCatching { readyLatch.await(1500, java.util.concurrent.TimeUnit.MILLISECONDS) }
        if (!startedOk) {
            stopAndDelete()
            return false
        }
        return true
    }

    fun stopAndGetUri(): Uri? {
        isRecordingFlag.set(false)
        val t = workerThread
        workerThread = null
        if (t != null) {
            runCatching { t.join(2500L) }
        }
        val file = outputFile
        return if (file != null && file.exists() && file.length() > 0L) Uri.fromFile(file) else null
    }

    fun stopAndDelete() {
        isRecordingFlag.set(false)
        val t = workerThread
        workerThread = null
        if (t != null) {
            runCatching { t.join(1500L) }
        }
        _micLevel.value = 0f
        outputFile?.delete()
        outputFile = null
    }

    fun release() {
        stopAndDelete()
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
    }

    private data class DspState(
        val hpPrevIn: Float,
        val hpPrevOut: Float,
        val warmLow: Float,
        val prevSample: Float,
        val envRms: Float,
        val currentGain: Float,
        val vuMeter: Float = 0f
    )

    private fun processStudioDsp(
        samples: ShortArray,
        count: Int,
        maxBoost: Float,
        state: DspState
    ): DspState {
        var hpIn = state.hpPrevIn
        var hpOut = state.hpPrevOut
        var warm = state.warmLow
        var prev = state.prevSample
        var env = state.envRms
        var gain = state.currentGain

        // 1) 85Hz high-pass rumble filter + studio warmth EQ + true block peak/RMS measurement
        var sumSq = 0.0
        var blockPeak = 0f
        val hpAlpha = 0.9889f
        val floatBuf = FloatArray(count)
        for (i in 0 until count) {
            val raw = samples[i] / 32768f
            val hp = hpAlpha * (hpOut + raw - hpIn)
            hpIn = raw
            hpOut = hp

            // Gentle chest warmth (~220Hz shelf) + subtle harsh-sibilance smoothing
            warm = warm * 0.965f + hp * 0.035f
            val shaped = (hp * 0.90f + prev * 0.10f) + warm * 0.14f
            prev = hp

            floatBuf[i] = shaped
            val a = abs(shaped)
            if (a > blockPeak) blockPeak = a
            sumSq += (shaped * shaped).toDouble()
        }

        val blockRms = sqrt(sumSq / count.coerceAtLeast(1)).toFloat()
        env = if (blockRms > env) env * 0.84f + blockRms * 0.16f else env * 0.975f + blockRms * 0.025f

        // 2) Peak-safe broadcast auto-leveler (never drives peaks into clipping!)
        val targetRms = 0.19f
        val desiredGain = if (env > 0.0020f) {
            (targetRms / env.coerceAtLeast(0.004f)).coerceIn(0.85f, maxBoost)
        } else {
            // Quiet pause: gently ease down so room hiss stays silent
            1.15f
        }
        val peakGuardGain = 0.78f / blockPeak.coerceAtLeast(0.01f)
        val targetGain = min(desiredGain, peakGuardGain).coerceIn(0.55f, maxBoost)

        // 3) Per-sample smooth analog gain glide + transparent safety limiter (> 0.82 only)
        var postSumSq = 0.0
        for (i in 0 until count) {
            val coeff = if (targetGain < gain) 0.028f else 0.0018f
            gain += (targetGain - gain) * coeff

            val amplified = floatBuf[i] * gain
            val absAmp = abs(amplified)
            val limited = if (absAmp > 0.82f) {
                val sign = if (amplified >= 0f) 1f else -1f
                sign * (0.82f + 0.10f * tanh(((absAmp - 0.82f) / 0.10f).toDouble()).toFloat())
            } else {
                amplified
            }

            postSumSq += (limited * limited).toDouble()
            val outShort = (limited.coerceIn(-0.98f, 0.98f) * 32767f).toInt()
            samples[i] = outShort.toShort()
        }

        val postRms = sqrt(postSumSq / count.coerceAtLeast(1)).toFloat()
        val vu = (postRms * 2.8f).coerceIn(0f, 1f)
        return DspState(hpIn, hpOut, warm, prev, env, gain, vu)
    }

    private fun feedEncoder(
        codec: MediaCodec,
        data: ByteArray,
        length: Int,
        ptsUs: Long,
        flags: Int
    ) {
        var offset = 0
        while (offset < length || (flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            val inputIdx = codec.dequeueInputBuffer(10_000L)
            if (inputIdx < 0) {
                if ((flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) == 0) break
                continue
            }
            val inBuf = codec.getInputBuffer(inputIdx) ?: break
            inBuf.clear()
            if ((flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 && length == 0) {
                codec.queueInputBuffer(inputIdx, 0, 0, ptsUs, flags)
                break
            }
            val chunk = min(inBuf.remaining(), length - offset)
            inBuf.put(data, offset, chunk)
            codec.queueInputBuffer(inputIdx, 0, chunk, ptsUs, if (offset + chunk >= length) flags else 0)
            offset += chunk
            if (offset >= length) break
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        currentTrackIndex: Int,
        currentMuxerStarted: Boolean,
        endOfStream: Boolean
    ): Pair<Int, Boolean> {
        var trackIndex = currentTrackIndex
        var muxerStarted = currentMuxerStarted
        val timeoutUs = if (endOfStream) 10_000L else 0L

        while (true) {
            val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                }
                outIdx >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outIdx)
                    if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
        return trackIndex to muxerStarted
    }

    companion object {
        private const val TAG = "StudioAudioRecorder"
    }
}
