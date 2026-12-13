package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HdrStrong
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.camera.CinemaCameraController
import com.example.media.ExternalAudioHelper
import com.example.model.AudioCaptureMode
import com.example.model.MuxUiState
import com.example.ui.components.AudioBridgeSheet
import com.example.ui.components.CinemaControlsSheet
import com.example.ui.components.TeleprompterEditorSheet
import com.example.ui.components.TeleprompterOverlay
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaPanel
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.CineToonViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CameraStudioScreen(
    viewModel: CineToonViewModel,
    onNavigateToCombineStudio: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraConfig by viewModel.cameraConfig.collectAsStateWithLifecycle()
    val teleprompterConfig by viewModel.teleprompterConfig.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val recordingDurationMs by viewModel.recordingDurationMs.collectAsStateWithLifecycle()
    val exposureRange by viewModel.exposureRange.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val recordedClips by viewModel.recordedClips.collectAsStateWithLifecycle()
    val muxState by viewModel.muxState.collectAsStateWithLifecycle()
    val activeMicInfo by viewModel.activeMicInfo.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val cameraController = remember(context) { CinemaCameraController(context) }
    val isHeroTracked by cameraController.isHeroSubjectTracked.collectAsStateWithLifecycle()

    val startRecordingWithMicCheck = {
        val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasMicPermission = micGranted
        cameraController.startSilentRecording(
            onStarted = { viewModel.onRecordingStarted(canCaptureStudioMic = micGranted) },
            onDurationUpdateMs = viewModel::onRecordingDurationUpdate,
            onFinalized = viewModel::onRecordingFinalized,
            onError = viewModel::onRecordingError
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        startRecordingWithMicCheck()
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var showControlsSheet by remember { mutableStateOf(false) }
    var showTeleprompterEditor by remember { mutableStateOf(false) }
    var showAudioBridgeSheet by remember { mutableStateOf(false) }
    var showQuickStylizer by remember { mutableStateOf(false) }
    var focusRingPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var deviceAngleGroup by remember { mutableIntStateOf(0) } // 0 = Portrait, 90 = Clockwise, 270 = Counter-Clockwise

    DisposableEffect(context) {
        val orientationListener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val nextGroup = when (deviceAngleGroup) {
                    0 -> when (orientation) {
                        in 65..115 -> 90
                        in 245..295 -> 270
                        else -> 0
                    }
                    90 -> when (orientation) {
                        in 330..360, in 0..35 -> 0
                        in 245..295 -> 270
                        else -> 90
                    }
                    270 -> when (orientation) {
                        in 330..360, in 0..35 -> 0
                        in 65..115 -> 90
                        else -> 270
                    }
                    else -> 0
                }
                if (nextGroup != deviceAngleGroup) {
                    deviceAngleGroup = nextGroup
                    val targetSurfaceRot = when (nextGroup) {
                        90 -> Surface.ROTATION_270
                        270 -> Surface.ROTATION_90
                        else -> Surface.ROTATION_0
                    }
                    cameraController.updateTargetRotation(targetSurfaceRot)
                }
            }
        }
        if (orientationListener.canDetectOrientation()) {
            orientationListener.enable()
        }
        onDispose {
            orientationListener.disable()
            cameraController.release()
        }
    }

    val deviceUiRotationDeg = when (deviceAngleGroup) {
        90 -> -90f
        270 -> 90f
        else -> 0f
    }
    val isLandscapeHeld = deviceAngleGroup == 90 || deviceAngleGroup == 270

    LaunchedEffect(
        hasCameraPermission,
        previewViewRef,
        cameraConfig.isFrontCamera,
        cameraConfig.fps,
        cameraConfig.resolution
    ) {
        val pv = previewViewRef ?: return@LaunchedEffect
        if (hasCameraPermission) {
            cameraController.bindCamera(
                lifecycleOwner = lifecycleOwner,
                previewView = pv,
                config = cameraConfig,
                onBound = { range -> viewModel.setExposureRange(range) },
                onError = { err -> viewModel.showStatus(err) }
            )
        }
    }

    LaunchedEffect(cameraConfig) {
        cameraController.applyLiveControls(cameraConfig)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaObsidian)
    ) {
        if (!hasCameraPermission) {
            CameraPermissionGate(
                onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
            )
        } else {
            // 1) Live CameraX Preview with iPhone Smart HDR + Low-Light Mirror Glow + Bokeh + Cartoon Shader
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        setOnTouchListener { v, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                focusRingPoint = event.x to event.y
                                cameraController.tapToFocus(
                                    this,
                                    event.x,
                                    event.y,
                                    cameraConfig.isFocusLocked
                                )
                                v.performClick()
                            }
                            true
                        }
                    }.also { previewViewRef = it }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Soft Studio Screen Fill-Light for Front Camera Low-Light Selfies
            if (cameraConfig.isFrontCamera && cameraConfig.isFrontFillLightOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(16.dp, Color(0xCCFFF3DA))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.Transparent, Color(0x33FFF0D1))
                            )
                        )
                )
            }

            // Cinema Aspect Ratio Framing Guides + Optional Rule-of-Thirds Grid
            AspectRatioFramingGuide(
                targetRatio = cameraConfig.aspectRatio.ratio,
                isLandscapeHeld = isLandscapeHeld,
                showGrid = cameraConfig.showGrid,
                modifier = Modifier.fillMaxSize()
            )

            // Focus reticle + quick exposure adjustment feedback
            focusRingPoint?.let { (fx, fy) ->
                LaunchedEffect(fx, fy, cameraConfig.exposureIndex) {
                    kotlinx.coroutines.delay(2800L)
                    focusRingPoint = null
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset((fx - 34f).roundToInt(), (fy - 34f).roundToInt()) }
                        .size(68.dp)
                        .border(1.5.dp, AmberGold, CircleShape)
                )
            }

            // Top & bottom gradient scrims
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(CinemaObsidian.copy(alpha = 0.82f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, CinemaObsidian.copy(alpha = 0.92f))
                        )
                    )
            )

            // 2) Top Director Telemetry Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isAutoMic = cameraConfig.audioCaptureMode == AudioCaptureMode.AUTO_STUDIO_MIC
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isRecording) CinemaRed.copy(alpha = 0.92f) else CinemaPanel.copy(alpha = 0.85f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            when {
                                isRecording -> CinemaRed
                                isAutoMic -> AmberGold.copy(alpha = 0.7f)
                                else -> TealAccent.copy(alpha = 0.65f)
                            }
                        ),
                        modifier = Modifier
                            .clickable { if (!isRecording) showAudioBridgeSheet = true }
                            .testTag("top_audio_mode_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isRecording) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Text(
                                    text = "REC ${formatDurationMs(recordingDurationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                if (isAutoMic) {
                                    Box(
                                        modifier = Modifier
                                            .width(40.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color.Black.copy(alpha = 0.35f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(micLevel.coerceIn(0.08f, 1f))
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(if (micLevel > 0.85f) AmberGold else TealAccent)
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = if (isAutoMic) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                    contentDescription = "Audio capture mode",
                                    tint = when {
                                        isAutoMic && activeMicInfo.isExternalUsb -> TealAccent
                                        isAutoMic -> AmberGold
                                        else -> TealAccent
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                val micLabel = when {
                                    !isAutoMic -> stringResource(R.string.silent_mode_badge)
                                    activeMicInfo.isExternalUsb -> "${activeMicInfo.displayName} · PRO"
                                    else -> "STUDIO MIC · PRO"
                                }
                                Text(
                                    text = micLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAutoMic && !activeMicInfo.isExternalUsb) AmberGold else TealAccent
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CinemaPanel.copy(alpha = 0.85f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                        modifier = Modifier
                            .clickable { if (!isRecording) showControlsSheet = true }
                            .testTag("top_format_pill")
                    ) {
                        Text(
                            text = "${cameraConfig.aspectRatio.label} · ${cameraConfig.resolution.label} · ${cameraConfig.fps.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Quick Action Strip: Teleprompter Toggle + Audio Mode Link
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (teleprompterConfig.isVisible) AmberGold.copy(alpha = 0.22f) else CinemaPanel.copy(alpha = 0.8f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (teleprompterConfig.isVisible) AmberGold else CinemaBorder
                        ),
                        modifier = Modifier
                            .clickable {
                                viewModel.updateTeleprompterConfig(
                                    teleprompterConfig.copy(isVisible = !teleprompterConfig.isVisible)
                                )
                            }
                            .testTag("toggle_teleprompter_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = "Toggle teleprompter",
                                tint = if (teleprompterConfig.isVisible) AmberGold else TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (teleprompterConfig.isVisible) "Prompter ON" else "Prompter OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (teleprompterConfig.isVisible) AmberGold else TextPrimary
                            )
                        }
                    }

                    if (cameraConfig.heroAutoFocus) {
                        val activeLock = isHeroTracked && !cameraConfig.isFocusLocked
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (activeLock) TealAccent.copy(alpha = 0.22f) else CinemaPanel.copy(alpha = 0.80f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (activeLock) TealAccent else CinemaBorder
                            ),
                            modifier = Modifier
                                .clickable {
                                    viewModel.updateCameraConfig(
                                        cameraConfig.copy(heroAutoFocus = !cameraConfig.heroAutoFocus)
                                    )
                                }
                                .testTag("hero_af_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CenterFocusStrong,
                                    contentDescription = "Hero auto focus status",
                                    tint = if (activeLock) TealAccent else TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (activeLock) "HERO AF" else "SCANNING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeLock) TealAccent else TextSecondary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CinemaPanel.copy(alpha = 0.82f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                        modifier = Modifier
                            .clickable { if (!isRecording) showAudioBridgeSheet = true }
                            .testTag("open_audio_bridge_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Audio settings and recorder bridge",
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Audio Mode",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // 3) Floating Draggable, Resizable & Auto-Rotating Teleprompter Overlay
            TeleprompterOverlay(
                config = teleprompterConfig,
                deviceUiRotationDeg = deviceUiRotationDeg,
                onConfigChange = viewModel::updateTeleprompterConfig,
                onOpenEditor = { showTeleprompterEditor = true },
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )

            // 4) Right Edge Camera Hardware Controls (Flip, Torch / Front Fill Light, AE/AF Lock)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isRecording) {
                    HardwareCircleButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch front/back camera",
                        isActive = cameraConfig.isFrontCamera,
                        onClick = {
                            viewModel.updateCameraConfig(
                                cameraConfig.copy(
                                    isFrontCamera = !cameraConfig.isFrontCamera,
                                    isTorchOn = false,
                                    isFrontFillLightOn = false
                                )
                            )
                        },
                        testTag = "switch_camera_button"
                    )
                }

                if (cameraConfig.isFrontCamera) {
                    HardwareCircleButton(
                        icon = Icons.Rounded.LightMode,
                        contentDescription = "Toggle soft front selfie fill light",
                        isActive = cameraConfig.isFrontFillLightOn,
                        onClick = {
                            viewModel.updateCameraConfig(
                                cameraConfig.copy(isFrontFillLightOn = !cameraConfig.isFrontFillLightOn)
                            )
                        },
                        testTag = "front_fill_light_button"
                    )
                } else {
                    HardwareCircleButton(
                        icon = if (cameraConfig.isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Toggle flash light",
                        isActive = cameraConfig.isTorchOn,
                        onClick = {
                            viewModel.updateCameraConfig(cameraConfig.copy(isTorchOn = !cameraConfig.isTorchOn))
                        },
                        testTag = "torch_button"
                    )
                }

                HardwareCircleButton(
                    icon = if (cameraConfig.isFocusLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "Lock focus and exposure",
                    isActive = cameraConfig.isFocusLocked,
                    onClick = {
                        viewModel.updateCameraConfig(cameraConfig.copy(isFocusLocked = !cameraConfig.isFocusLocked))
                    },
                    testTag = "focus_lock_button"
                )

                HardwareCircleButton(
                    icon = if (cameraConfig.showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                    contentDescription = "Toggle cinema rule of thirds grid",
                    isActive = cameraConfig.showGrid,
                    onClick = {
                        viewModel.updateCameraConfig(cameraConfig.copy(showGrid = !cameraConfig.showGrid))
                    },
                    testTag = "cinema_grid_button"
                )
            }

            // 5) Bottom Cinema Controls + Shutter + Combine Studio
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live Auto-Combine progress bar right after stopping a Studio Mic take
                val currentMux = muxState
                if (currentMux is MuxUiState.Processing) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaPanel.copy(alpha = 0.94f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = currentMux.stageLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberGold
                            )
                            LinearProgressIndicator(
                                progress = { currentMux.progressPercent / 100f },
                                color = AmberGold,
                                trackColor = CinemaBorder,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Quick Tap-to-Focus Brightness (EV) Bar
                AnimatedVisibility(visible = focusRingPoint != null && exposureRange.first < exposureRange.last) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CinemaPanel.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(0.82f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LightMode,
                                contentDescription = "Brightness EV",
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Slider(
                                value = cameraConfig.exposureIndex.toFloat(),
                                onValueChange = { ev ->
                                    viewModel.updateCameraConfig(cameraConfig.copy(exposureIndex = ev.roundToInt()))
                                },
                                valueRange = exposureRange.first.toFloat()..exposureRange.last.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = AmberGold,
                                    activeTrackColor = AmberGold,
                                    inactiveTrackColor = CinemaBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                            )
                            Text(
                                text = "${if (cameraConfig.exposureIndex > 0) "+" else ""}${cameraConfig.exposureIndex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                    }
                }

                // Expandable Quick Smart HDR, Mirror Glow, Subject Blur, Cartoon & Zoom Sliders
                AnimatedVisibility(visible = showQuickStylizer) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CinemaPanel.copy(alpha = 0.92f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QuickSlider(
                                label = "Studio Light",
                                value = cameraConfig.studioLightIntensity,
                                color = AmberGold,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(studioLightIntensity = it)) }
                            )
                            QuickSlider(
                                label = "BG Dim",
                                value = cameraConfig.backgroundDim,
                                color = TealAccent,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(backgroundDim = it)) }
                            )
                            QuickSlider(
                                label = "Mirror Glow",
                                value = cameraConfig.lowLightMirrorGlow,
                                color = AmberGold,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(lowLightMirrorGlow = it)) }
                            )
                            QuickSlider(
                                label = "Smart HDR",
                                value = cameraConfig.smartHdr,
                                color = TealAccent,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(smartHdr = it)) }
                            )
                            QuickSlider(
                                label = "Subject Blur",
                                value = cameraConfig.backgroundBlur,
                                color = TealAccent,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(backgroundBlur = it)) }
                            )
                            QuickSlider(
                                label = "Cartoon Look",
                                value = cameraConfig.cartoonAmount,
                                color = AmberGold,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(cartoonAmount = it)) }
                            )
                            QuickSlider(
                                label = "Zoom",
                                value = cameraConfig.linearZoom,
                                color = TextPrimary,
                                onValueChange = { viewModel.updateCameraConfig(cameraConfig.copy(linearZoom = it)) }
                            )
                        }
                    }
                }

                // Quick Cinema Chips (LUT + Studio Light + Mirror/Blur/Toon toggle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickStatusChip(
                        icon = Icons.Rounded.MovieFilter,
                        label = cameraConfig.lut.label,
                        isHighlighted = true,
                        onClick = { showControlsSheet = true }
                    )
                    QuickStatusChip(
                        icon = Icons.Rounded.WbSunny,
                        label = "${cameraConfig.studioLighting.badge} ${(cameraConfig.studioLightIntensity * 100).roundToInt()}%",
                        isHighlighted = cameraConfig.studioLighting.id != 0,
                        onClick = { showQuickStylizer = !showQuickStylizer }
                    )
                    QuickStatusChip(
                        icon = Icons.Rounded.HdrStrong,
                        label = "Glow ${(cameraConfig.lowLightMirrorGlow * 100).roundToInt()}%",
                        isHighlighted = cameraConfig.lowLightMirrorGlow > 0.05f,
                        onClick = { showQuickStylizer = !showQuickStylizer }
                    )
                    QuickStatusChip(
                        icon = Icons.Rounded.BlurOn,
                        label = "Blur ${(cameraConfig.backgroundBlur * 100).roundToInt()}%",
                        isHighlighted = cameraConfig.backgroundBlur > 0.05f,
                        onClick = { showQuickStylizer = !showQuickStylizer }
                    )
                    QuickStatusChip(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Toon ${(cameraConfig.cartoonAmount * 100).roundToInt()}%",
                        isHighlighted = cameraConfig.cartoonAmount > 0.05f,
                        onClick = { showQuickStylizer = !showQuickStylizer }
                    )
                }

                // Primary Shutter Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isRecording) { onNavigateToCombineStudio() }
                            .padding(8.dp)
                            .testTag("combine_studio_nav_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CinemaPanel.copy(alpha = 0.9f))
                                .border(1.dp, TealAccent.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MergeType,
                                contentDescription = "Open Combine Studio",
                                tint = TealAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (recordedClips.isNotEmpty()) "Combine (${recordedClips.size})" else "Combine",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }

                    val shutterCorner by animateDpAsState(
                        targetValue = if (isRecording) 10.dp else 32.dp,
                        label = "shutterCorner"
                    )
                    val shutterSize by animateDpAsState(
                        targetValue = if (isRecording) 32.dp else 62.dp,
                        label = "shutterSize"
                    )
                    val ringColor by animateColorAsState(
                        targetValue = if (isRecording) CinemaRed else AmberGold,
                        label = "ringColor"
                    )

                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .border(3.dp, ringColor, CircleShape)
                            .clickable {
                                if (isRecording) {
                                    viewModel.onStopRecordingRequested()
                                    cameraController.stopRecording()
                                } else if (cameraConfig.audioCaptureMode == AudioCaptureMode.AUTO_STUDIO_MIC && !hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    startRecordingWithMicCheck()
                                }
                            }
                            .testTag("record_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(shutterSize)
                                .clip(RoundedCornerShape(shutterCorner))
                                .background(CinemaRed)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isRecording) { showControlsSheet = true }
                            .padding(8.dp)
                            .testTag("pro_controls_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CinemaPanel.copy(alpha = 0.9f))
                                .border(1.dp, AmberGold.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Hollywood look and video size settings",
                                tint = AmberGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Look & Size",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        statusBanner?.let { msg ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 86.dp, start = 16.dp, end = 16.dp),
                containerColor = CinemaPanel,
                contentColor = TextPrimary,
                action = {
                    TextButton(onClick = {
                        viewModel.clearStatusBanner()
                        onNavigateToCombineStudio()
                    }) {
                        Text("Studio", color = AmberGold)
                    }
                },
                dismissAction = {
                    TextButton(onClick = viewModel::clearStatusBanner) {
                        Text("OK", color = TextSecondary)
                    }
                }
            ) {
                Text(msg, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    if (showControlsSheet) {
        CinemaControlsSheet(
            config = cameraConfig,
            exposureRange = exposureRange,
            onConfigChange = viewModel::updateCameraConfig,
            onDismiss = { showControlsSheet = false }
        )
    }

    if (showTeleprompterEditor) {
        TeleprompterEditorSheet(
            config = teleprompterConfig,
            onConfigChange = viewModel::updateTeleprompterConfig,
            onDismiss = { showTeleprompterEditor = false }
        )
    }

    if (showAudioBridgeSheet) {
        LaunchedEffect(Unit) { viewModel.refreshMicInfo() }
        AudioBridgeSheet(
            currentMode = cameraConfig.audioCaptureMode,
            currentBoost = cameraConfig.micBoostLevel,
            activeMicInfo = activeMicInfo,
            onSelectMode = { mode ->
                viewModel.updateCameraConfig(cameraConfig.copy(audioCaptureMode = mode))
            },
            onSelectBoost = { boost ->
                viewModel.updateCameraConfig(cameraConfig.copy(micBoostLevel = boost))
            },
            onLaunchVoiceRecorder = {
                val launched = ExternalAudioHelper.launchDefaultVoiceRecorder(context)
                if (!launched) {
                    viewModel.showStatus("Open your phone's Voice Recorder app manually, record audio, then combine in Studio.")
                }
            },
            onOpenCombineStudio = onNavigateToCombineStudio,
            onDismiss = { showAudioBridgeSheet = false }
        )
    }
}

@Composable
private fun CameraPermissionGate(onRequestPermission: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaObsidian)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(CinemaPanel)
                    .border(1.5.dp, AmberGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(38.dp)
                )
            }
            Text(
                text = stringResource(R.string.camera_permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.camera_permission_desc),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = CinemaObsidian),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("grant_camera_permission_button")
            ) {
                Text(
                    text = stringResource(R.string.grant_camera_permission),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun HardwareCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (isActive) AmberGold.copy(alpha = 0.25f) else CinemaPanel.copy(alpha = 0.8f))
            .border(1.dp, if (isActive) AmberGold else CinemaBorder, CircleShape)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) AmberGold else TextPrimary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun QuickStatusChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = CinemaPanel.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isHighlighted) AmberGold.copy(alpha = 0.7f) else CinemaBorder
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isHighlighted) AmberGold else TextSecondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun QuickSlider(
    label: String,
    value: Float,
    color: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.width(82.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = CinemaBorder
            ),
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
        )
        Text(
            text = "${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.width(34.dp)
        )
    }
}

@Composable
private fun AspectRatioFramingGuide(
    targetRatio: Float,
    isLandscapeHeld: Boolean,
    showGrid: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f || targetRatio <= 0f) return@Canvas
        val effectiveRatio = if (isLandscapeHeld) 1f / targetRatio else targetRatio
        val screenRatio = size.width / size.height
        val frameW: Float
        val frameH: Float
        if (screenRatio > effectiveRatio) {
            frameH = size.height * 0.90f
            frameW = frameH * effectiveRatio
        } else {
            frameW = size.width * 0.94f
            frameH = frameW / effectiveRatio
        }
        val left = (size.width - frameW) / 2f
        val top = (size.height - frameH) / 2f
        val right = left + frameW
        val bottom = top + frameH

        val scrim = Color(0x55000000)
        drawRect(scrim, topLeft = Offset.Zero, size = Size(size.width, top))
        drawRect(scrim, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
        drawRect(scrim, topLeft = Offset(0f, top), size = Size(left, frameH))
        drawRect(scrim, topLeft = Offset(right, top), size = Size(size.width - right, frameH))

        if (showGrid) {
            val gridColor = Color(0x55FFFFFF)
            val gridStroke = 0.8.dp.toPx()
            val x1 = left + frameW / 3f
            val x2 = left + 2f * frameW / 3f
            val y1 = top + frameH / 3f
            val y2 = top + 2f * frameH / 3f
            drawLine(gridColor, Offset(x1, top), Offset(x1, bottom), gridStroke)
            drawLine(gridColor, Offset(x2, top), Offset(x2, bottom), gridStroke)
            drawLine(gridColor, Offset(left, y1), Offset(right, y1), gridStroke)
            drawLine(gridColor, Offset(left, y2), Offset(right, y2), gridStroke)
        }

        val tick = 18.dp.toPx()
        val stroke = 1.5.dp.toPx()
        val guideColor = Color(0xCCF5A623)
        drawLine(guideColor, Offset(left, top), Offset(left + tick, top), stroke)
        drawLine(guideColor, Offset(left, top), Offset(left, top + tick), stroke)
        drawLine(guideColor, Offset(right, top), Offset(right - tick, top), stroke)
        drawLine(guideColor, Offset(right, top), Offset(right, top + tick), stroke)
        drawLine(guideColor, Offset(left, bottom), Offset(left + tick, bottom), stroke)
        drawLine(guideColor, Offset(left, bottom), Offset(left, bottom - tick), stroke)
        drawLine(guideColor, Offset(right, bottom), Offset(right - tick, bottom), stroke)
        drawLine(guideColor, Offset(right, bottom), Offset(right, bottom - tick), stroke)
    }
}

private fun formatDurationMs(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
