package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.media.ExternalAudioHelper
import com.example.model.AspectRatioPreset
import com.example.model.MuxUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaPanel
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSlate
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.CineToonViewModel
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Audio-Video Sync & Combine Studio:
 * Pairs silent CineToon footage with external audio recorded by the phone's default Voice Recorder app,
 * previews both tracks synced with millisecond offset adjustment, and exports one Hollywood MP4.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CombineStudioScreen(
    viewModel: CineToonViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    val recordedClips by viewModel.recordedClips.collectAsStateWithLifecycle()
    val selectedVideoUri by viewModel.selectedVideoUri.collectAsStateWithLifecycle()
    val selectedVideoName by viewModel.selectedVideoName.collectAsStateWithLifecycle()
    val selectedAudioUri by viewModel.selectedAudioUri.collectAsStateWithLifecycle()
    val selectedAudioName by viewModel.selectedAudioName.collectAsStateWithLifecycle()
    val audioOffsetMs by viewModel.audioOffsetMs.collectAsStateWithLifecycle()
    val outputAspectRatio by viewModel.outputAspectRatio.collectAsStateWithLifecycle()
    val boostExternalAudio by viewModel.boostExternalAudio.collectAsStateWithLifecycle()
    val muxState by viewModel.muxState.collectAsStateWithLifecycle()

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.selectVideoForCombine(it) }
    }

    val pickAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.selectAudioForCombine(it) }
    }

    // Dual ExoPlayers for live Audio-Video Sync preview before Muxing
    val videoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply { volume = 0f }
    }
    val audioPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(selectedVideoUri) {
        selectedVideoUri?.let { uri ->
            videoPlayer.setMediaItem(MediaItem.fromUri(uri))
            videoPlayer.prepare()
            isPreviewPlaying = false
        }
    }

    LaunchedEffect(selectedAudioUri) {
        selectedAudioUri?.let { uri ->
            audioPlayer.setMediaItem(MediaItem.fromUri(uri))
            audioPlayer.prepare()
            isPreviewPlaying = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            videoPlayer.release()
            audioPlayer.release()
        }
    }

    Scaffold(
        containerColor = CinemaObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Combine Studio", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Sync Silent Video + Voice Recorder",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("combine_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Camera",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CinemaObsidian,
                    titleContentColor = TextPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Studio Banner (shows when no video selected yet, or as compact studio header)
            if (selectedVideoUri == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, CinemaBorder, RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_banner),
                        contentDescription = "CineToon Audio Video Sync Studio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, CinemaObsidian.copy(alpha = 0.88f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Hollywood Post-Sync Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberGold
                        )
                        Text(
                            text = "Select a silent video and pair it with audio from your phone's Voice Recorder.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            } else {
                // Live Synchronized Video + External Audio Preview Player
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CinemaSlate,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                                .background(Color.Black)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = videoPlayer
                                        useController = false
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPreviewPlaying) {
                                        videoPlayer.pause()
                                        audioPlayer.pause()
                                        isPreviewPlaying = false
                                    } else {
                                        val startVideoMs = if (audioOffsetMs < 0L) -audioOffsetMs else 0L
                                        val startAudioMs = if (audioOffsetMs > 0L) audioOffsetMs else 0L
                                        videoPlayer.seekTo(startVideoMs)
                                        videoPlayer.play()
                                        if (selectedAudioUri != null) {
                                            audioPlayer.seekTo(startAudioMs)
                                            audioPlayer.play()
                                        }
                                        isPreviewPlaying = true
                                    }
                                },
                                modifier = Modifier.testTag("sync_preview_play_button")
                            ) {
                                Icon(
                                    imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Preview synced audio and video",
                                    tint = AmberGold
                                )
                            }
                            Text(
                                text = if (selectedAudioUri != null) "Live Sync Preview" else "Silent Video Preview",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            IconButton(
                                onClick = {
                                    videoPlayer.seekTo(if (audioOffsetMs < 0L) -audioOffsetMs else 0L)
                                    if (selectedAudioUri != null) {
                                        audioPlayer.seekTo(if (audioOffsetMs > 0L) audioOffsetMs else 0L)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Restart sync preview",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 1) Recent Silent Clips Vault
            if (recordedClips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your CineToon Clips", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        recordedClips.forEach { clip ->
                            val isSelected = selectedVideoUri?.toString() == clip.uriString
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) CinemaPanel else CinemaSlate,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) AmberGold else CinemaBorder
                                ),
                                modifier = Modifier
                                    .width(172.dp)
                                    .clickable {
                                        viewModel.selectVideoForCombine(
                                            Uri.parse(clip.uriString),
                                            clip.displayName
                                        )
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (clip.isCombinedWithAudio) "COMBINED MP4" else "${clip.aspectRatioName} · ${clip.lutName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (clip.isCombinedWithAudio) TealAccent else AmberGold
                                    )
                                    Text(
                                        text = clip.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(clip.durationMs / 1000f).roundToInt()}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2) Track Pickers (Video + Default Voice Recorder Audio)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrackPickerCard(
                    title = "1. Silent Video",
                    subtitle = selectedVideoName ?: "Pick recorded video",
                    icon = Icons.Rounded.VideoLibrary,
                    isReady = selectedVideoUri != null,
                    accent = AmberGold,
                    onClick = {
                        pickVideoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_video_card")
                )

                TrackPickerCard(
                    title = "2. Recorder Audio",
                    subtitle = selectedAudioName ?: "Pick voice recording",
                    icon = Icons.Rounded.AudioFile,
                    isReady = selectedAudioUri != null,
                    accent = TealAccent,
                    onClick = {
                        pickAudioLauncher.launch(arrayOf("audio/*"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_audio_card")
                )
            }

            OutlinedButton(
                onClick = { ExternalAudioHelper.launchDefaultVoiceRecorder(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Phone Voice Recorder App", color = TextPrimary)
            }

            // 3) Audio-Video Sync Offset Slider
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CinemaSlate,
                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Audio Sync Offset", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = String.format(Locale.US, "%+.2fs", audioOffsetMs / 1000f),
                            style = MaterialTheme.typography.labelLarge,
                            color = TealAccent
                        )
                    }
                    Text(
                        text = "Slide positive (+) if Voice Recorder started before video; negative (-) if video started first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Slider(
                        value = audioOffsetMs.toFloat(),
                        onValueChange = { viewModel.setAudioOffsetMs(it.roundToInt().toLong()) },
                        valueRange = -5000f..5000f,
                        colors = SliderDefaults.colors(thumbColor = TealAccent, activeTrackColor = TealAccent),
                        modifier = Modifier.testTag("audio_sync_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(-250L, -50L, 0L, 50L, 250L).forEach { nudge ->
                            FilterChip(
                                selected = nudge == 0L && audioOffsetMs == 0L,
                                onClick = {
                                    if (nudge == 0L) viewModel.setAudioOffsetMs(0L)
                                    else viewModel.setAudioOffsetMs(audioOffsetMs + nudge)
                                },
                                label = {
                                    Text(if (nudge == 0L) "Reset" else "${if (nudge > 0) "+" else ""}${nudge}ms")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaPanel,
                                    labelColor = TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3.5) Studio Voice Loudness Boost
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CinemaSlate,
                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Boost Quiet Voice (+8dB Limiter)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Raises quiet external mic / PD100X voice tracks without clipping",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = boostExternalAudio,
                        onCheckedChange = viewModel::setBoostExternalAudio,
                        colors = SwitchDefaults.colors(checkedThumbColor = CinemaObsidian, checkedTrackColor = AmberGold)
                    )
                }
            }

            // 4) Export Aspect Ratio Cropper
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Final Output Size", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = outputAspectRatio == null,
                        onClick = { viewModel.setOutputAspectRatio(null) },
                        label = { Text("Original") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold,
                            selectedLabelColor = CinemaObsidian,
                            containerColor = CinemaPanel,
                            labelColor = TextPrimary
                        )
                    )
                    AspectRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = outputAspectRatio == preset,
                            onClick = { viewModel.setOutputAspectRatio(preset) },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberGold,
                                selectedLabelColor = CinemaObsidian,
                                containerColor = CinemaPanel,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
            }

            // 5) Export Progress / Result / Action Button
            when (val state = muxState) {
                is MuxUiState.Processing -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CinemaPanel,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(state.stageLabel, style = MaterialTheme.typography.titleMedium, color = AmberGold)
                            LinearProgressIndicator(
                                progress = { state.progressPercent / 100f },
                                color = AmberGold,
                                trackColor = CinemaBorder,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = viewModel::cancelCombine,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Cancel", color = CinemaRed)
                            }
                        }
                    }
                }

                is MuxUiState.Completed -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CinemaPanel,
                        border = androidx.compose.foundation.BorderStroke(1.dp, TealAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TealAccent)
                                Text("Saved to Movies/CineToon!", style = MaterialTheme.typography.titleMedium, color = TealAccent)
                            }
                            Text(state.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "video/mp4"
                                            putExtra(Intent.EXTRA_STREAM, Uri.parse(state.outputUriString))
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Hollywood Video"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = CinemaObsidian),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Video")
                                }
                                OutlinedButton(
                                    onClick = viewModel::resetMuxState,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Combine Another", color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                is MuxUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaRed.copy(alpha = 0.16f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                MuxUiState.Idle -> Unit
            }

            Button(
                onClick = viewModel::startCombine,
                enabled = selectedVideoUri != null && selectedAudioUri != null && muxState !is MuxUiState.Processing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = CinemaObsidian,
                    disabledContainerColor = CinemaPanel,
                    disabledContentColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_combine_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Combine & Save Hollywood Video", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TrackPickerCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isReady: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaPanel,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isReady) 1.5.dp else 1.dp,
            color = if (isReady) accent else CinemaBorder
        ),
        modifier = modifier
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isReady) accent else TextSecondary,
                modifier = Modifier.size(24.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isReady) accent else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
