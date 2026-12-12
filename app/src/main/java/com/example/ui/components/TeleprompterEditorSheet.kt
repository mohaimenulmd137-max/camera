package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.TeleprompterColor
import com.example.model.TeleprompterConfig
import com.example.model.TeleprompterWeight
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaPanel
import com.example.ui.theme.CinemaSlate
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Full Teleprompter script editor and typography/speed customization sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleprompterEditorSheet(
    config: TeleprompterConfig,
    onConfigChange: (TeleprompterConfig) -> Unit,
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Teleprompter Script & Style",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Drag anywhere on camera · Customize speed, thickness & color",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Script Input Box
            OutlinedTextField(
                value = config.scriptText,
                onValueChange = { onConfigChange(config.scriptText.let { _ -> config.copy(scriptText = it) }) },
                label = { Text("Your Script (Bangla / English)") },
                placeholder = { Text("Paste or write your dialogue here...") },
                minLines = 5,
                maxLines = 8,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = CinemaBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = AmberGold,
                    unfocusedLabelColor = TextSecondary,
                    focusedContainerColor = CinemaObsidian,
                    unfocusedContainerColor = CinemaObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teleprompter_script_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onConfigChange(config.copy(scriptText = "")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Clear")
                }
                OutlinedButton(
                    onClick = {
                        onConfigChange(
                            config.copy(
                                scriptText = "হ্যালো বন্ধুরা, আজ আমরা দেখব কীভাবে সাধারণ মোবাইল ক্যামেরাতেই হলিউড মানের সিনেমাটিক ভিডিও বানানো যায়।\n\nক্যামেরার দিকে তাকিয়ে ধীরে ধীরে কথা বলুন—সাউন্ড রেকর্ড হচ্ছে আপনার ফোনের অডিও রেকর্ডার অ্যাপে!"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Bangla Sample")
                }
            }

            // Scroll Speed Slider (Very Slow -> Very Fast)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Scroll Speed", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            config.scrollSpeedPxPerSec < 30f -> "Ultra Slow (${config.scrollSpeedPxPerSec.roundToInt()})"
                            config.scrollSpeedPxPerSec < 85f -> "Natural (${config.scrollSpeedPxPerSec.roundToInt()})"
                            config.scrollSpeedPxPerSec < 150f -> "Brisk (${config.scrollSpeedPxPerSec.roundToInt()})"
                            else -> "Rapid (${config.scrollSpeedPxPerSec.roundToInt()})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberGold
                    )
                }
                Slider(
                    value = config.scrollSpeedPxPerSec,
                    onValueChange = { onConfigChange(config.copy(scrollSpeedPxPerSec = it)) },
                    valueRange = 10f..240f,
                    colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                )
            }

            // Font Size Slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Font Size", style = MaterialTheme.typography.titleMedium)
                    Text("${config.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                }
                Slider(
                    value = config.fontSizeSp,
                    onValueChange = { onConfigChange(config.copy(fontSizeSp = it)) },
                    valueRange = 14f..44f,
                    colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                )
            }

            // Font Thickness (Weight)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Font Thickness (চিকন / মোটা)", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TeleprompterWeight.entries.forEach { weightOption ->
                        val selected = config.fontWeight == weightOption
                        FilterChip(
                            selected = selected,
                            onClick = { onConfigChange(config.copy(fontWeight = weightOption)) },
                            label = { Text(weightOption.label) },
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

            // Font Color Swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Font Color", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TeleprompterColor.entries.forEach { colorOption ->
                        val selected = config.textColor == colorOption
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(colorOption.colorLong))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) AmberGold else CinemaBorder,
                                    shape = CircleShape
                                )
                                .clickable { onConfigChange(config.copy(textColor = colorOption)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = colorOption.label,
                                    tint = if (colorOption == TeleprompterColor.BLACK) Color.White else CinemaObsidian,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Background Opacity Slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Backdrop Opacity", style = MaterialTheme.typography.titleMedium)
                    Text("${(config.backgroundOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = TealAccent)
                }
                Slider(
                    value = config.backgroundOpacity,
                    onValueChange = { onConfigChange(config.copy(backgroundOpacity = it)) },
                    valueRange = 0.05f..0.92f,
                    colors = SliderDefaults.colors(thumbColor = TealAccent, activeTrackColor = TealAccent)
                )
            }

            // Fullscreen & Mirror toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaPanel)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Full-Screen Overlay", style = MaterialTheme.typography.titleMedium)
                    Text("Expand script across the whole screen", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Switch(
                    checked = config.isFullScreen,
                    onCheckedChange = { onConfigChange(config.copy(isFullScreen = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = CinemaObsidian, checkedTrackColor = AmberGold)
                )
            }

            Button(
                onClick = {
                    onConfigChange(config.copy(isVisible = true))
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = CinemaObsidian),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("teleprompter_apply_button")
            ) {
                Text("Show on Camera", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
