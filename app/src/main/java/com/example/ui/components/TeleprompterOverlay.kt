package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TeleprompterConfig
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaPanel
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating, draggable, resizable, and orientation-aware Teleprompter overlay.
 * Automatically rotates smoothly with the phone (9:16 portrait or 16:9 landscape left/right)
 * even when system Auto-Rotate is turned off, or can be flipped manually anytime.
 */
@Composable
fun TeleprompterOverlay(
    config: TeleprompterConfig,
    deviceUiRotationDeg: Float = 0f,
    onConfigChange: (TeleprompterConfig) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestConfig by rememberUpdatedState(config)
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val targetRotationDeg = when {
        config.autoRotateWithPhone -> deviceUiRotationDeg
        config.manualLandscape -> 90f
        else -> 0f
    }
    val animatedRotation by animateFloatAsState(
        targetValue = targetRotationDeg,
        label = "teleprompterRotation"
    )
    val isLandscape = abs(targetRotationDeg) > 45f

    // Continuous smooth frame-synced auto-scroll
    LaunchedEffect(config.isPlaying, config.isVisible) {
        if (!config.isPlaying || !config.isVisible) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dtSec = (frameNs - lastFrameNs) / 1_000_000_000f
                    val deltaPx = latestConfig.scrollSpeedPxPerSec * dtSec
                    val next = (scrollState.value + deltaPx).roundToInt()
                    if (scrollState.value < scrollState.maxValue) {
                        scope.launch {
                            scrollState.scrollTo(next.coerceAtMost(scrollState.maxValue))
                        }
                    } else {
                        onConfigChange(latestConfig.copy(isPlaying = false))
                    }
                }
                lastFrameNs = frameNs
            }
        }
    }

    AnimatedVisibility(
        visible = config.isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            // Swap logical width/height when phone is held sideways so 16:9 teleprompter uses full landscape span!
            val logicalW = if (isLandscape) containerHeightPx else containerWidthPx
            val logicalH = if (isLandscape) containerWidthPx else containerHeightPx

            val boxWidthPx = if (config.isFullScreen) {
                logicalW * if (isLandscape) 0.90f else 1f
            } else {
                (logicalW * config.widthFraction).coerceIn(logicalW * 0.42f, logicalW)
            }
            val boxHeightPx = if (config.isFullScreen) {
                logicalH * 0.78f
            } else {
                (logicalH * config.heightFraction).coerceIn(logicalH * 0.24f, logicalH * 0.88f)
            }

            val posX = if (config.isFullScreen) {
                (logicalW - boxWidthPx) / 2f
            } else {
                (logicalW * config.offsetXFraction).coerceIn(0f, (logicalW - boxWidthPx).coerceAtLeast(0f))
            }
            val posY = if (config.isFullScreen) {
                logicalH * 0.08f
            } else {
                (logicalH * config.offsetYFraction).coerceIn(0f, (logicalH - boxHeightPx).coerceAtLeast(0f))
            }

            var liveX by remember(posX, isLandscape) { mutableFloatStateOf(posX) }
            var liveY by remember(posY, isLandscape) { mutableFloatStateOf(posY) }
            var liveW by remember(boxWidthPx, isLandscape) { mutableFloatStateOf(boxWidthPx) }
            var liveH by remember(boxHeightPx, isLandscape) { mutableFloatStateOf(boxHeightPx) }

            // Map logical (liveX, liveY, liveW, liveH) center into portrait screen coordinates
            val cx: Float
            val cy: Float
            when {
                targetRotationDeg > 45f -> {
                    cx = containerWidthPx - (liveY + liveH / 2f)
                    cy = liveX + liveW / 2f
                }
                targetRotationDeg < -45f -> {
                    cx = liveY + liveH / 2f
                    cy = containerHeightPx - (liveX + liveW / 2f)
                }
                else -> {
                    cx = liveX + liveW / 2f
                    cy = liveY + liveH / 2f
                }
            }
            val screenTopLeftX = cx - liveW / 2f
            val screenTopLeftY = cy - liveH / 2f

            val boxWidthDp = with(density) { liveW.toDp() }
            val boxHeightDp = with(density) { liveH.toDp() }

            Surface(
                modifier = Modifier
                    .offset { IntOffset(screenTopLeftX.roundToInt(), screenTopLeftY.roundToInt()) }
                    .width(boxWidthDp)
                    .height(boxHeightDp)
                    .graphicsLayer {
                        rotationZ = animatedRotation
                    }
                    .testTag("teleprompter_overlay_box"),
                shape = RoundedCornerShape(if (config.isFullScreen) 16.dp else 20.dp),
                color = CinemaObsidian.copy(alpha = config.backgroundOpacity.coerceIn(0.05f, 0.92f)),
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (config.isPlaying) AmberGold.copy(alpha = 0.75f) else CinemaBorder.copy(alpha = 0.8f)
                )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top Drag & Quick Control Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CinemaPanel.copy(alpha = 0.75f))
                                .pointerInput(config.isFullScreen, isLandscape) {
                                    if (!config.isFullScreen) {
                                        detectDragGestures(
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                liveX = (liveX + dragAmount.x).coerceIn(
                                                    0f,
                                                    (logicalW - liveW).coerceAtLeast(0f)
                                                )
                                                liveY = (liveY + dragAmount.y).coerceIn(
                                                    0f,
                                                    (logicalH - liveH).coerceAtLeast(0f)
                                                )
                                            },
                                            onDragEnd = {
                                                onConfigChange(
                                                    latestConfig.copy(
                                                        offsetXFraction = (liveX / logicalW).coerceIn(0f, 0.95f),
                                                        offsetYFraction = (liveY / logicalH).coerceIn(0f, 0.95f)
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = "Drag teleprompter",
                                    tint = AmberGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isLandscape) "SCRIPT 16:9" else "SCRIPT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        onConfigChange(latestConfig.copy(isPlaying = !latestConfig.isPlaying))
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (config.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (config.isPlaying) "Pause script" else "Play script",
                                        tint = if (config.isPlaying) AmberGold else TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        scope.launch { scrollState.scrollTo(0) }
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_restart_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = "Restart script",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        // Cycle: Auto-Rotate -> Manual Landscape -> Manual Portrait -> Auto-Rotate
                                        val next = when {
                                            latestConfig.autoRotateWithPhone -> latestConfig.copy(
                                                autoRotateWithPhone = false,
                                                manualLandscape = !isLandscape
                                            )
                                            else -> latestConfig.copy(
                                                autoRotateWithPhone = true,
                                                manualLandscape = false
                                            )
                                        }
                                        onConfigChange(next)
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_rotate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ScreenRotation,
                                        contentDescription = "Auto-rotate or flip teleprompter orientation",
                                        tint = if (config.autoRotateWithPhone) TealAccent else AmberGold,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        onConfigChange(latestConfig.copy(isMirrored = !latestConfig.isMirrored))
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_mirror_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flip,
                                        contentDescription = "Mirror teleprompter text",
                                        tint = if (config.isMirrored) TealAccent else TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onOpenEditor,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_edit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit teleprompter script and style",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        onConfigChange(latestConfig.copy(isFullScreen = !latestConfig.isFullScreen))
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_fullscreen_button")
                                ) {
                                    Icon(
                                        imageVector = if (config.isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = "Toggle full-screen teleprompter",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        onConfigChange(latestConfig.copy(isVisible = false, isPlaying = false))
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("teleprompter_hide_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hide teleprompter",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        // Scrolling Script Content Area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clickable {
                                    onConfigChange(latestConfig.copy(isPlaying = !latestConfig.isPlaying))
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .graphicsLayer {
                                        scaleX = if (config.isMirrored) -1f else 1f
                                    }
                            ) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = config.scriptText.ifBlank { "Tap Edit to write your Hollywood script..." },
                                    color = Color(config.textColor.colorLong),
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = config.fontWeight.weight,
                                    fontSize = config.fontSizeSp.sp,
                                    lineHeight = (config.fontSizeSp * 1.38f).sp,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(96.dp))
                            }

                            // Subtle center reading guide indicator
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(4.dp)
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .background(AmberGold.copy(alpha = 0.7f))
                            )
                        }

                        // Inline Speed Control Bar at bottom of teleprompter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CinemaPanel.copy(alpha = 0.65f))
                                .padding(start = 12.dp, end = 42.dp, top = 2.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "SPD",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Slider(
                                value = config.scrollSpeedPxPerSec,
                                onValueChange = { spd ->
                                    onConfigChange(latestConfig.copy(scrollSpeedPxPerSec = spd))
                                },
                                valueRange = 10f..240f,
                                colors = SliderDefaults.colors(
                                    thumbColor = AmberGold,
                                    activeTrackColor = AmberGold,
                                    inactiveTrackColor = CinemaBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .testTag("teleprompter_speed_slider")
                            )
                            Text(
                                text = "${config.scrollSpeedPxPerSec.roundToInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                    }

                    // Bottom-Right Resize Handle (when not full-screen)
                    if (!config.isFullScreen) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(CinemaPanel.copy(alpha = 0.9f))
                                .border(1.dp, AmberGold.copy(alpha = 0.7f), CircleShape)
                                .pointerInput(isLandscape) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            liveW = (liveW + dragAmount.x).coerceIn(
                                                logicalW * 0.42f,
                                                (logicalW - liveX).coerceAtLeast(logicalW * 0.42f)
                                            )
                                            liveH = (liveH + dragAmount.y).coerceIn(
                                                logicalH * 0.22f,
                                                (logicalH - liveY).coerceAtLeast(logicalH * 0.22f)
                                            )
                                        },
                                        onDragEnd = {
                                            onConfigChange(
                                                latestConfig.copy(
                                                    widthFraction = (liveW / logicalW).coerceIn(0.42f, 1f),
                                                    heightFraction = (liveH / logicalH).coerceIn(0.16f, 0.92f)
                                                )
                                            )
                                        }
                                    )
                                }
                                .testTag("teleprompter_resize_handle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Resize teleprompter box",
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
