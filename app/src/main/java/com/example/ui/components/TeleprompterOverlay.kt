package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Floating, freely draggable, 0%..100% resizable, and all-orientation Teleprompter overlay.
 * Uses window-space pointer tracking so dragging and resizing stay jitter-free in portrait,
 * landscape left/right, or 180-degree rotated positions—all the way up to 100% full screen.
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

    val targetRotationDeg = if (config.autoRotateWithPhone) {
        deviceUiRotationDeg
    } else {
        config.manualRotationDeg.toFloat()
    }
    val latestTargetRot by rememberUpdatedState(targetRotationDeg)
    val animatedRotation by animateFloatAsState(
        targetValue = targetRotationDeg,
        label = "teleprompterRotation"
    )
    val isLandscape = abs(targetRotationDeg % 180f) > 45f
    val rotBadge = when {
        config.autoRotateWithPhone -> if (isLandscape) "AUTO 16:9" else "AUTO"
        config.manualRotationDeg == -90 -> "90° R"
        config.manualRotationDeg == 90 -> "90° L"
        config.manualRotationDeg == 180 -> "180°"
        else -> "0°"
    }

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

            val logicalW = if (isLandscape) containerHeightPx else containerWidthPx
            val logicalH = if (isLandscape) containerWidthPx else containerHeightPx
            val minW = (logicalW * 0.28f).coerceAtLeast(160f).coerceAtMost(logicalW)
            val minH = (logicalH * 0.14f).coerceAtLeast(120f).coerceAtMost(logicalH)

            val boxWidthPx = if (config.isFullScreen) {
                logicalW
            } else {
                (logicalW * config.widthFraction).coerceIn(minW, logicalW)
            }
            val boxHeightPx = if (config.isFullScreen) {
                logicalH
            } else {
                (logicalH * config.heightFraction).coerceIn(minH, logicalH)
            }

            val posX = if (config.isFullScreen) {
                0f
            } else {
                (logicalW * config.offsetXFraction).coerceIn(0f, (logicalW - boxWidthPx).coerceAtLeast(0f))
            }
            val posY = if (config.isFullScreen) {
                0f
            } else {
                (logicalH * config.offsetYFraction).coerceIn(0f, (logicalH - boxHeightPx).coerceAtLeast(0f))
            }

            var liveX by remember(posX, posY, boxWidthPx, boxHeightPx, targetRotationDeg) {
                mutableFloatStateOf(posX)
            }
            var liveY by remember(posX, posY, boxWidthPx, boxHeightPx, targetRotationDeg) {
                mutableFloatStateOf(posY)
            }
            var liveW by remember(posX, posY, boxWidthPx, boxHeightPx, targetRotationDeg) {
                mutableFloatStateOf(boxWidthPx)
            }
            var liveH by remember(posX, posY, boxWidthPx, boxHeightPx, targetRotationDeg) {
                mutableFloatStateOf(boxHeightPx)
            }

            // Map logical (liveX, liveY, liveW, liveH) center into portrait screen coordinates
            val cx: Float
            val cy: Float
            when {
                targetRotationDeg > 45f && targetRotationDeg < 135f -> {
                    cx = containerWidthPx - (liveY + liveH / 2f)
                    cy = liveX + liveW / 2f
                }
                targetRotationDeg < -45f -> {
                    cx = liveY + liveH / 2f
                    cy = containerHeightPx - (liveX + liveW / 2f)
                }
                abs(targetRotationDeg) >= 135f -> {
                    cx = containerWidthPx - (liveX + liveW / 2f)
                    cy = containerHeightPx - (liveY + liveH / 2f)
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

            var dragHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var resizeHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

            fun screenDeltaToLogical(winDelta: Offset): Offset {
                val rad = Math.toRadians(latestTargetRot.toDouble())
                val c = cos(rad).toFloat()
                val s = sin(rad).toFloat()
                return Offset(
                    x = winDelta.x * c + winDelta.y * s,
                    y = -winDelta.x * s + winDelta.y * c
                )
            }

            Surface(
                modifier = Modifier
                    .offset { IntOffset(screenTopLeftX.roundToInt(), screenTopLeftY.roundToInt()) }
                    .width(boxWidthDp)
                    .height(boxHeightDp)
                    .graphicsLayer {
                        rotationZ = animatedRotation
                    }
                    .testTag("teleprompter_overlay_box"),
                shape = RoundedCornerShape(if (config.isFullScreen) 0.dp else 20.dp),
                color = CinemaObsidian.copy(alpha = config.backgroundOpacity.coerceIn(0.05f, 0.94f)),
                border = if (config.isFullScreen) {
                    null
                } else {
                    androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = if (config.isPlaying) AmberGold.copy(alpha = 0.75f) else CinemaBorder.copy(alpha = 0.8f)
                    )
                }
            ) {
                val fullTopPad = if (config.isFullScreen && abs(targetRotationDeg) < 1f) 34.dp else 0.dp
                val fullBottomPad = if (config.isFullScreen && abs(targetRotationDeg) < 1f) 24.dp else 0.dp
                val fullSidePad = if (config.isFullScreen && isLandscape) 26.dp else 0.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = fullTopPad,
                            bottom = fullBottomPad,
                            start = fullSidePad,
                            end = fullSidePad
                        )
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top Drag & Quick Control Header (freely draggable to ANY spot on screen)
                        var lastWinDragPos by remember { mutableStateOf(Offset.Zero) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CinemaPanel.copy(alpha = 0.78f))
                                .onGloballyPositioned { dragHandleCoords = it }
                                .pointerInput(config.isFullScreen, targetRotationDeg, logicalW, logicalH) {
                                    if (!config.isFullScreen) {
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val coords = dragHandleCoords
                                                lastWinDragPos = coords?.localToWindow(startOffset) ?: Offset.Zero
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val coords = dragHandleCoords ?: return@detectDragGestures
                                                val curWin = coords.localToWindow(change.position)
                                                val winDelta = curWin - lastWinDragPos
                                                lastWinDragPos = curWin
                                                val logicalDelta = screenDeltaToLogical(winDelta)
                                                liveX = (liveX + logicalDelta.x).coerceIn(
                                                    0f,
                                                    (logicalW - liveW).coerceAtLeast(0f)
                                                )
                                                liveY = (liveY + logicalDelta.y).coerceIn(
                                                    0f,
                                                    (logicalH - liveH).coerceAtLeast(0f)
                                                )
                                            },
                                            onDragEnd = {
                                                onConfigChange(
                                                    latestConfig.copy(
                                                        offsetXFraction = (liveX / logicalW).coerceIn(0f, 1f),
                                                        offsetYFraction = (liveY / logicalH).coerceIn(0f, 1f)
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
                                    contentDescription = "Drag teleprompter anywhere",
                                    tint = AmberGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = rotBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End
                            ) {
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
                                        // Cycle: Auto -> Right (-90) -> Left (+90) -> Inverted (180) -> Portrait (0) -> Auto
                                        val next = when {
                                            latestConfig.autoRotateWithPhone -> latestConfig.copy(
                                                autoRotateWithPhone = false,
                                                manualRotationDeg = -90,
                                                manualLandscape = true
                                            )
                                            latestConfig.manualRotationDeg == -90 -> latestConfig.copy(
                                                autoRotateWithPhone = false,
                                                manualRotationDeg = 90,
                                                manualLandscape = true
                                            )
                                            latestConfig.manualRotationDeg == 90 -> latestConfig.copy(
                                                autoRotateWithPhone = false,
                                                manualRotationDeg = 180,
                                                manualLandscape = false
                                            )
                                            latestConfig.manualRotationDeg == 180 -> latestConfig.copy(
                                                autoRotateWithPhone = false,
                                                manualRotationDeg = 0,
                                                manualLandscape = false
                                            )
                                            else -> latestConfig.copy(
                                                autoRotateWithPhone = true,
                                                manualRotationDeg = 0,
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
                                        contentDescription = "Rotate teleprompter to any side or auto",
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
                                        tint = if (config.isFullScreen) AmberGold else TextPrimary,
                                        modifier = Modifier.size(18.dp)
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
                                .padding(
                                    start = 12.dp,
                                    end = if (config.isFullScreen) 14.dp else 46.dp,
                                    top = 2.dp,
                                    bottom = 4.dp
                                ),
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

                    // Bottom-Right Resize Handle (scales smoothly from compact to 100% full screen)
                    if (!config.isFullScreen) {
                        var lastWinResizePos by remember { mutableStateOf(Offset.Zero) }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CinemaPanel.copy(alpha = 0.92f))
                                .border(1.2.dp, AmberGold.copy(alpha = 0.85f), CircleShape)
                                .onGloballyPositioned { resizeHandleCoords = it }
                                .pointerInput(targetRotationDeg, logicalW, logicalH) {
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            val coords = resizeHandleCoords
                                            lastWinResizePos = coords?.localToWindow(startOffset) ?: Offset.Zero
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val coords = resizeHandleCoords ?: return@detectDragGestures
                                            val curWin = coords.localToWindow(change.position)
                                            val winDelta = curWin - lastWinResizePos
                                            lastWinResizePos = curWin
                                            val logicalDelta = screenDeltaToLogical(winDelta)

                                            val nextW = (liveW + logicalDelta.x).coerceIn(minW, logicalW)
                                            val nextH = (liveH + logicalDelta.y).coerceIn(minH, logicalH)
                                            if (liveX + nextW > logicalW) {
                                                liveX = (logicalW - nextW).coerceAtLeast(0f)
                                            }
                                            if (liveY + nextH > logicalH) {
                                                liveY = (logicalH - nextH).coerceAtLeast(0f)
                                            }
                                            liveW = nextW
                                            liveH = nextH
                                        },
                                        onDragEnd = {
                                            onConfigChange(
                                                latestConfig.copy(
                                                    offsetXFraction = (liveX / logicalW).coerceIn(0f, 1f),
                                                    offsetYFraction = (liveY / logicalH).coerceIn(0f, 1f),
                                                    widthFraction = (liveW / logicalW).coerceIn(0.28f, 1f),
                                                    heightFraction = (liveH / logicalH).coerceIn(0.14f, 1f)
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
                                contentDescription = "Resize teleprompter to any size up to full screen",
                                tint = AmberGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
