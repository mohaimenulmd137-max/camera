package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.media.ActiveMicInfo
import com.example.model.AudioCaptureMode
import com.example.model.MicBoostLevel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaPanel
import com.example.ui.theme.CinemaSlate
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Audio & USB Microphone Studio Sheet:
 * - Displays live detected microphone (including USB-C dynamic mics like Maono PD100X)
 * - Allows selecting Broadcast Mic Gain Boost (+6dB / +12dB / +20dB Max USB)
 * - Switches between Auto Studio Mic and External Phone Voice Recorder mode
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioBridgeSheet(
    currentMode: AudioCaptureMode,
    currentBoost: MicBoostLevel,
    activeMicInfo: ActiveMicInfo,
    onSelectMode: (AudioCaptureMode) -> Unit,
    onSelectBoost: (MicBoostLevel) -> Unit,
    onLaunchVoiceRecorder: () -> Unit,
    onOpenCombineStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CinemaSlate,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Hollywood Voice & USB Mic",
                style = MaterialTheme.typography.headlineSmall
            )

            // Live Detected Input Hardware Pill (USB Mic like PD100X vs Built-in)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CinemaPanel,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (activeMicInfo.isExternalUsb) TealAccent else CinemaBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (activeMicInfo.isExternalUsb) Icons.Rounded.Usb else Icons.Rounded.Mic,
                        contentDescription = "Detected microphone",
                        tint = if (activeMicInfo.isExternalUsb) TealAccent else AmberGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active Input: ${activeMicInfo.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (activeMicInfo.isExternalUsb) TealAccent else TextPrimary
                        )
                        Text(
                            text = if (activeMicInfo.isExternalUsb) {
                                "USB/External mic routed directly with broadcast limiter & +20dB preamp lift."
                            } else {
                                "Built-in mic active. Plug in USB-C mic (e.g. PD100X) anytime for auto-routing."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            AudioModeCard(
                mode = AudioCaptureMode.AUTO_STUDIO_MIC,
                icon = Icons.Rounded.Mic,
                isSelected = currentMode == AudioCaptureMode.AUTO_STUDIO_MIC,
                onClick = { onSelectMode(AudioCaptureMode.AUTO_STUDIO_MIC) },
                testTag = "mode_auto_studio_mic"
            )

            if (currentMode == AudioCaptureMode.AUTO_STUDIO_MIC) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Studio Mic Preamp Boost (with Limiter)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold
                    )
                    MicBoostLevel.entries.forEach { boost ->
                        val selected = boost == currentBoost
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) CinemaPanel else CinemaObsidian)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) AmberGold else CinemaBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectBoost(boost) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("mic_boost_${boost.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = boost.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) AmberGold else TextPrimary
                                )
                                Text(
                                    text = boost.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected boost",
                                    tint = TealAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            AudioModeCard(
                mode = AudioCaptureMode.EXTERNAL_RECORDER_APP,
                icon = Icons.Rounded.MicOff,
                isSelected = currentMode == AudioCaptureMode.EXTERNAL_RECORDER_APP,
                onClick = { onSelectMode(AudioCaptureMode.EXTERNAL_RECORDER_APP) },
                testTag = "mode_external_recorder"
            )

            if (currentMode == AudioCaptureMode.EXTERNAL_RECORDER_APP) {
                Button(
                    onClick = onLaunchVoiceRecorder,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = CinemaObsidian),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("launch_voice_recorder_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Open Phone Voice Recorder", style = MaterialTheme.typography.titleMedium)
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenCombineStudio()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("go_to_combine_studio_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(20.dp), tint = TealAccent)
                Spacer(Modifier.size(8.dp))
                Text("Open Combine Studio", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AudioModeCard(
    mode: AudioCaptureMode,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CinemaPanel)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) AmberGold else CinemaBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = mode.label,
            tint = if (isSelected) AmberGold else TextSecondary,
            modifier = Modifier.size(26.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) AmberGold else TextPrimary
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = TealAccent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
