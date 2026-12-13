package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.data.SavedCameraSettings
import com.example.media.ActiveMicInfo
import com.example.media.AudioVideoMuxer
import com.example.media.ExternalAudioHelper
import com.example.media.StudioAudioRecorder
import com.example.model.AspectRatioPreset
import com.example.model.AudioCaptureMode
import com.example.model.CameraEffectConfig
import com.example.model.MuxUiState
import com.example.model.RecordedClip
import com.example.model.TeleprompterConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class CineToonViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val muxer = AudioVideoMuxer(application)
    private val studioAudioRecorder = StudioAudioRecorder(application)

    private val _cameraConfig = MutableStateFlow(CameraEffectConfig())
    val cameraConfig: StateFlow<CameraEffectConfig> = _cameraConfig.asStateFlow()

    private val _teleprompterConfig = MutableStateFlow(TeleprompterConfig())
    val teleprompterConfig: StateFlow<TeleprompterConfig> = _teleprompterConfig.asStateFlow()

    val activeMicInfo: StateFlow<ActiveMicInfo> = studioAudioRecorder.activeMicInfo
    val micLevel: StateFlow<Float> = studioAudioRecorder.micLevel

    val recordedClips: StateFlow<List<RecordedClip>> = prefsRepo.recordedClipsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _exposureRange = MutableStateFlow(-12..12)
    val exposureRange: StateFlow<IntRange> = _exposureRange.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var pendingStudioAudioUri: Uri? = null
    private var isStudioAudioActiveForCurrentTake = false

    // Combine Studio state
    private val _selectedVideoUri = MutableStateFlow<Uri?>(null)
    val selectedVideoUri: StateFlow<Uri?> = _selectedVideoUri.asStateFlow()

    private val _selectedVideoName = MutableStateFlow<String?>(null)
    val selectedVideoName: StateFlow<String?> = _selectedVideoName.asStateFlow()

    private val _selectedAudioUri = MutableStateFlow<Uri?>(null)
    val selectedAudioUri: StateFlow<Uri?> = _selectedAudioUri.asStateFlow()

    private val _selectedAudioName = MutableStateFlow<String?>(null)
    val selectedAudioName: StateFlow<String?> = _selectedAudioName.asStateFlow()

    private val _audioOffsetMs = MutableStateFlow(0L)
    val audioOffsetMs: StateFlow<Long> = _audioOffsetMs.asStateFlow()

    private val _outputAspectRatio = MutableStateFlow<AspectRatioPreset?>(null)
    val outputAspectRatio: StateFlow<AspectRatioPreset?> = _outputAspectRatio.asStateFlow()

    private val _boostExternalAudio = MutableStateFlow(true)
    val boostExternalAudio: StateFlow<Boolean> = _boostExternalAudio.asStateFlow()

    private val _muxState = MutableStateFlow<MuxUiState>(MuxUiState.Idle)
    val muxState: StateFlow<MuxUiState> = _muxState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedTp = prefsRepo.teleprompterConfigFlow.first()
            _teleprompterConfig.value = savedTp

            val savedCam = prefsRepo.savedCameraSettingsFlow.first()
            _cameraConfig.update {
                it.copy(
                    lut = savedCam.lut,
                    aspectRatio = savedCam.aspectRatio,
                    resolution = savedCam.resolution,
                    fps = savedCam.fps,
                    smartHdr = savedCam.smartHdr,
                    lowLightMirrorGlow = savedCam.lowLightMirrorGlow,
                    backgroundBlur = savedCam.backgroundBlur,
                    studioLighting = savedCam.studioLighting,
                    studioLightIntensity = savedCam.studioLightIntensity,
                    backgroundDim = savedCam.backgroundDim,
                    heroAutoFocus = savedCam.heroAutoFocus,
                    cartoonAmount = savedCam.cartoonAmount,
                    cartoonSubjectOnly = savedCam.cartoonSubjectOnly,
                    gradeIntensity = savedCam.gradeIntensity,
                    filmPolish = savedCam.filmPolish,
                    audioCaptureMode = savedCam.audioCaptureMode,
                    micBoostLevel = savedCam.micBoostLevel
                )
            }
        }
    }

    fun updateCameraConfig(newConfig: CameraEffectConfig) {
        _cameraConfig.value = newConfig
        viewModelScope.launch {
            prefsRepo.saveCameraSettings(
                SavedCameraSettings(
                    lut = newConfig.lut,
                    aspectRatio = newConfig.aspectRatio,
                    resolution = newConfig.resolution,
                    fps = newConfig.fps,
                    smartHdr = newConfig.smartHdr,
                    lowLightMirrorGlow = newConfig.lowLightMirrorGlow,
                    backgroundBlur = newConfig.backgroundBlur,
                    studioLighting = newConfig.studioLighting,
                    studioLightIntensity = newConfig.studioLightIntensity,
                    backgroundDim = newConfig.backgroundDim,
                    heroAutoFocus = newConfig.heroAutoFocus,
                    cartoonAmount = newConfig.cartoonAmount,
                    cartoonSubjectOnly = newConfig.cartoonSubjectOnly,
                    gradeIntensity = newConfig.gradeIntensity,
                    filmPolish = newConfig.filmPolish,
                    audioCaptureMode = newConfig.audioCaptureMode,
                    micBoostLevel = newConfig.micBoostLevel
                )
            )
        }
    }

    fun updateTeleprompterConfig(newConfig: TeleprompterConfig) {
        _teleprompterConfig.value = newConfig
        viewModelScope.launch {
            prefsRepo.saveTeleprompterConfig(newConfig)
        }
    }

    fun setExposureRange(range: IntRange) {
        _exposureRange.value = range
    }

    fun onRecordingStarted(canCaptureStudioMic: Boolean) {
        _isRecording.value = true
        _recordingDurationMs.value = 0L
        pendingStudioAudioUri = null
        val cfg = _cameraConfig.value
        val useAutoMic = cfg.audioCaptureMode == AudioCaptureMode.AUTO_STUDIO_MIC && canCaptureStudioMic
        isStudioAudioActiveForCurrentTake = if (useAutoMic) {
            studioAudioRecorder.start(cfg.micBoostLevel)
        } else {
            false
        }
    }

    fun onStopRecordingRequested() {
        if (isStudioAudioActiveForCurrentTake) {
            pendingStudioAudioUri = studioAudioRecorder.stopAndGetUri()
            isStudioAudioActiveForCurrentTake = false
        }
    }

    fun onRecordingDurationUpdate(durationMs: Long) {
        _recordingDurationMs.value = durationMs
    }

    fun onRecordingFinalized(uriString: String, displayName: String, durationMs: Long) {
        _isRecording.value = false
        _recordingDurationMs.value = 0L

        val capturedAudioUri = pendingStudioAudioUri
        pendingStudioAudioUri = null
        isStudioAudioActiveForCurrentTake = false

        val cfg = _cameraConfig.value
        val videoUri = Uri.parse(uriString)
        val silentClip = RecordedClip(
            uriString = uriString,
            displayName = displayName,
            durationMs = durationMs,
            createdAtMs = System.currentTimeMillis(),
            aspectRatioName = cfg.aspectRatio.label,
            lutName = cfg.lut.label,
            isCombinedWithAudio = false
        )
        viewModelScope.launch {
            prefsRepo.addRecordedClip(silentClip)
        }
        _selectedVideoUri.value = videoUri
        _selectedVideoName.value = displayName
        _outputAspectRatio.value = cfg.aspectRatio

        // If Studio Mic recorded simultaneously, auto-combine video + voice into one final Hollywood MP4!
        if (capturedAudioUri != null) {
            _selectedAudioUri.value = capturedAudioUri
            _selectedAudioName.value = "Studio Voice Track"
            _muxState.value = MuxUiState.Processing(0, "Combining Studio Voice + Video...")
            muxer.combine(
                videoUri = videoUri,
                audioUri = capturedAudioUri,
                audioOffsetMs = 0L,
                outputAspectRatio = cfg.aspectRatio,
                onProgress = { pct ->
                    _muxState.value = MuxUiState.Processing(pct, "Combining Hollywood MP4 ($pct%)")
                },
                onCompleted = { outputUri, combinedName ->
                    cleanupTempAudioFile(capturedAudioUri)
                    val combinedClip = RecordedClip(
                        uriString = outputUri.toString(),
                        displayName = combinedName,
                        durationMs = ExternalAudioHelper.getDurationMs(getApplication(), outputUri),
                        createdAtMs = System.currentTimeMillis(),
                        aspectRatioName = cfg.aspectRatio.label,
                        lutName = cfg.lut.label,
                        isCombinedWithAudio = true
                    )
                    viewModelScope.launch {
                        prefsRepo.addRecordedClip(combinedClip)
                    }
                    _muxState.value = MuxUiState.Completed(outputUri.toString(), combinedName)
                    _statusBanner.value = "Hollywood Video + Voice saved to Movies/CineToon!"
                },
                onError = { err ->
                    _muxState.value = MuxUiState.Error(err)
                    _statusBanner.value = "Saved silent video; auto-combine failed ($err). Retry in Combine Studio."
                }
            )
        } else {
            _statusBanner.value = "Silent clip saved! Pair voice in Combine Studio."
        }
    }

    fun onRecordingError(message: String) {
        _isRecording.value = false
        _recordingDurationMs.value = 0L
        studioAudioRecorder.stopAndDelete()
        pendingStudioAudioUri = null
        isStudioAudioActiveForCurrentTake = false
        _statusBanner.value = message
    }

    private fun cleanupTempAudioFile(uri: Uri) {
        if (uri.scheme == "file") {
            uri.path?.let { path -> runCatching { File(path).delete() } }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun selectVideoForCombine(uri: Uri, nameOverride: String? = null) {
        _selectedVideoUri.value = uri
        _selectedVideoName.value = nameOverride ?: ExternalAudioHelper.getDisplayName(getApplication(), uri)
        _muxState.value = MuxUiState.Idle
    }

    fun selectAudioForCombine(uri: Uri) {
        _selectedAudioUri.value = uri
        _selectedAudioName.value = ExternalAudioHelper.getDisplayName(getApplication(), uri)
        _muxState.value = MuxUiState.Idle
    }

    fun setAudioOffsetMs(offsetMs: Long) {
        _audioOffsetMs.value = offsetMs.coerceIn(-5000L, 5000L)
    }

    fun setOutputAspectRatio(aspectRatio: AspectRatioPreset?) {
        _outputAspectRatio.value = aspectRatio
    }

    fun setBoostExternalAudio(boost: Boolean) {
        _boostExternalAudio.value = boost
    }

    fun refreshMicInfo() {
        studioAudioRecorder.refreshMicInfo()
    }

    fun startCombine() {
        val vUri = _selectedVideoUri.value ?: return
        val aUri = _selectedAudioUri.value ?: return

        _muxState.value = MuxUiState.Processing(0, "Syncing video & voice recorder tracks...")
        muxer.combine(
            videoUri = vUri,
            audioUri = aUri,
            audioOffsetMs = _audioOffsetMs.value,
            outputAspectRatio = _outputAspectRatio.value,
            audioGainMultiplier = if (_boostExternalAudio.value) 2.5f else 1f,
            onProgress = { pct ->
                _muxState.value = MuxUiState.Processing(pct, "Rendering Hollywood MP4 ($pct%)")
            },
            onCompleted = { outputUri, displayName ->
                val clip = RecordedClip(
                    uriString = outputUri.toString(),
                    displayName = displayName,
                    durationMs = ExternalAudioHelper.getDurationMs(getApplication(), outputUri),
                    createdAtMs = System.currentTimeMillis(),
                    aspectRatioName = _outputAspectRatio.value?.label ?: "Original",
                    lutName = "Combined",
                    isCombinedWithAudio = true
                )
                viewModelScope.launch {
                    prefsRepo.addRecordedClip(clip)
                }
                _muxState.value = MuxUiState.Completed(outputUri.toString(), displayName)
            },
            onError = { msg ->
                _muxState.value = MuxUiState.Error(msg)
            }
        )
    }

    fun cancelCombine() {
        muxer.cancel()
        _muxState.value = MuxUiState.Idle
    }

    fun resetMuxState() {
        _muxState.value = MuxUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        studioAudioRecorder.release()
        muxer.cancel()
    }
}
