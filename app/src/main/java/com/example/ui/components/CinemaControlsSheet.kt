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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AspectRatioPreset
import com.example.model.CameraEffectConfig
import com.example.model.CinemaLut
import com.example.model.FpsPreset
import com.example.model.StudioLightingPreset
import com.example.model.VideoResolutionPreset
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
 * Hollywood Grade, iPhone Smart HDR, Low-Light Mirror Glow, Subject Bokeh Blur,
 * Subtle Cartoon Stylizer, and Video Size/FPS sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CinemaControlsSheet(
    config: CameraEffectConfig,
    exposureRange: IntRange,
    onConfigChange: (CameraEffectConfig) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Hollywood Look & Format",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )

            // 1) Cinema Color Grade LUTs
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cinema Color Grade", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CinemaLut.entries.forEach { lut ->
                        val selected = config.lut == lut
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) CinemaPanel else CinemaObsidian)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) AmberGold else CinemaBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onConfigChange(config.copy(lut = lut)) }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("lut_${lut.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(lut.swatchPrimary, lut.swatchSecondary)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lut.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaObsidian
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = lut.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) AmberGold else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 2) iPhone Smart HDR & Low-Light Mirror Clarity
            SliderControlRow(
                label = "Low-Light Mirror Face Glow",
                valueText = "${(config.lowLightMirrorGlow * 100).roundToInt()}%",
                value = config.lowLightMirrorGlow,
                accentColor = AmberGold,
                onValueChange = { onConfigChange(config.copy(lowLightMirrorGlow = it)) },
                testTag = "slider_mirror_glow"
            )

            SliderControlRow(
                label = "Smart HDR (Sun Highlight Guard)",
                valueText = "${(config.smartHdr * 100).roundToInt()}%",
                value = config.smartHdr,
                accentColor = TealAccent,
                onValueChange = { onConfigChange(config.copy(smartHdr = it)) },
                testTag = "slider_smart_hdr"
            )

            // 3) Virtual 3-Point Studio Lighting & Background Spotlight
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Virtual 3-Point Studio Lighting", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioLightingPreset.entries.forEach { preset ->
                        val selected = config.studioLighting == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) CinemaPanel else CinemaObsidian)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) preset.accentColor else CinemaBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onConfigChange(config.copy(studioLighting = preset)) }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("studio_light_${preset.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(preset.accentColor.copy(alpha = if (selected) 1f else 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaObsidian
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) preset.accentColor else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            SliderControlRow(
                label = "Studio Key + Rim Light Power",
                valueText = "${(config.studioLightIntensity * 100).roundToInt()}%",
                value = config.studioLightIntensity,
                accentColor = AmberGold,
                onValueChange = { onConfigChange(config.copy(studioLightIntensity = it)) },
                testTag = "slider_studio_light_power"
            )

            SliderControlRow(
                label = "Background Spotlight Dim",
                valueText = "${(config.backgroundDim * 100).roundToInt()}%",
                value = config.backgroundDim,
                accentColor = TealAccent,
                onValueChange = { onConfigChange(config.copy(backgroundDim = it)) },
                testTag = "slider_bg_dim"
            )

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
                    Text("Hero Auto-Focus Tracking", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Locks focus & exposure onto moving subject without hunting",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = config.heroAutoFocus,
                    onCheckedChange = { onConfigChange(config.copy(heroAutoFocus = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = CinemaObsidian, checkedTrackColor = TealAccent),
                    modifier = Modifier.testTag("switch_hero_autofocus")
                )
            }

            // 4) Subject Bokeh Blur & Cartoon Intensity
            SliderControlRow(
                label = "Subject Bokeh Background Blur",
                valueText = "${(config.backgroundBlur * 100).roundToInt()}%",
                value = config.backgroundBlur,
                accentColor = TealAccent,
                onValueChange = { onConfigChange(config.copy(backgroundBlur = it)) },
                testTag = "slider_bg_blur"
            )

            SliderControlRow(
                label = "Subtle Cartoon / Cel-Shade",
                valueText = "${(config.cartoonAmount * 100).roundToInt()}%",
                value = config.cartoonAmount,
                accentColor = AmberGold,
                onValueChange = { onConfigChange(config.copy(cartoonAmount = it)) },
                testTag = "slider_cartoon"
            )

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
                    Text("Stylize Subject Focus", style = MaterialTheme.typography.titleMedium)
                    Text("Keep cartoon emphasis on the main subject", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Switch(
                    checked = config.cartoonSubjectOnly,
                    onCheckedChange = { onConfigChange(config.copy(cartoonSubjectOnly = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = CinemaObsidian, checkedTrackColor = AmberGold)
                )
            }

            SliderControlRow(
                label = "Film Halation, Grain & Vignette",
                valueText = "${(config.filmPolish * 100).roundToInt()}%",
                value = config.filmPolish,
                accentColor = AmberGold,
                onValueChange = { onConfigChange(config.copy(filmPolish = it)) },
                testTag = "slider_film_polish"
            )

            if (exposureRange.first < exposureRange.last) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Exposure (EV)", style = MaterialTheme.typography.titleMedium)
                        Text("${config.exposureIndex}", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                    }
                    Slider(
                        value = config.exposureIndex.toFloat(),
                        onValueChange = { onConfigChange(config.copy(exposureIndex = it.roundToInt())) },
                        valueRange = exposureRange.first.toFloat()..exposureRange.last.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                    )
                }
            }

            // 4) Video Frame Size (Aspect Ratio)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Video Size / Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = config.aspectRatio == preset,
                            onClick = { onConfigChange(config.copy(aspectRatio = preset)) },
                            label = { Text("${preset.label} · ${preset.subtitle}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberGold,
                                selectedLabelColor = CinemaObsidian,
                                containerColor = CinemaPanel,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier.testTag("aspect_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            // 5) Resolution & Cinema FPS
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Resolution", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoResolutionPreset.entries.forEach { res ->
                        FilterChip(
                            selected = config.resolution == res,
                            onClick = { onConfigChange(config.copy(resolution = res)) },
                            label = { Text(res.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TealAccent,
                                selectedLabelColor = CinemaObsidian,
                                containerColor = CinemaPanel,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Cinema Frame Rate", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FpsPreset.entries.forEach { fps ->
                        FilterChip(
                            selected = config.fps == fps,
                            onClick = { onConfigChange(config.copy(fps = fps)) },
                            label = { Text("${fps.label} (${fps.fps} fps)") },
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

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SliderControlRow(
    label: String,
    valueText: String,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = accentColor)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = CinemaBorder
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
