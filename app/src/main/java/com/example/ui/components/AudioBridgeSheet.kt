package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaPanel
import com.example.ui.theme.CinemaSlate
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Explains and launches the Dual-Device / Phone Default Voice Recorder workflow
 * so the user captures silent video in CineToon and audio in the phone's recorder,
 * then merges them in Combine Studio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioBridgeSheet(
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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MicOff,
                    contentDescription = null,
                    tint = TealAccent,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = "Phone Voice Recorder Link",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "CineToon captures Video-Only so your mic stays free",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TealAccent
                    )
                }
            }

            StepCard(
                step = "1",
                title = "Start Your Phone's Voice Recorder",
                desc = "Tap below to open your phone's default Audio Recorder app and start recording cleanly in the background or split screen."
            )
            StepCard(
                step = "2",
                title = "Film Silent Video + Clap Once",
                desc = "Return to CineToon and hit Record. Clap once at the beginning so lip-sync takes 2 seconds."
            )
            StepCard(
                step = "3",
                title = "Combine in Studio",
                desc = "Open Combine Studio, pick your Voice Recorder file, fine-tune the millisecond sync slider, and export one Hollywood MP4."
            )

            Button(
                onClick = {
                    onLaunchVoiceRecorder()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = CinemaObsidian),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("launch_voice_recorder_button")
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Open Phone Voice Recorder", style = MaterialTheme.typography.titleMedium)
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
private fun StepCard(step: String, title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CinemaPanel)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.RecordVoiceOver,
            contentDescription = "Step $step",
            tint = AmberGold,
            modifier = Modifier.size(22.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$step. $title", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
