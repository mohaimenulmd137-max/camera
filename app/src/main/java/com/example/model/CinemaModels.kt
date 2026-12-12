package com.example.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import kotlinx.serialization.Serializable

enum class CinemaLut(
    val id: Int,
    val label: String,
    val badge: String,
    val swatchPrimary: Color,
    val swatchSecondary: Color
) {
    TEAL_ORANGE(
        id = 1,
        label = "Blockbuster",
        badge = "T&O",
        swatchPrimary = Color(0xFFF5A623),
        swatchSecondary = Color(0xFF0D9488)
    ),
    KODAK_2383(
        id = 2,
        label = "Kodak 2383",
        badge = "2383",
        swatchPrimary = Color(0xFFE07A5F),
        swatchSecondary = Color(0xFF1D3557)
    ),
    GOLDEN_ANAMORPHIC(
        id = 3,
        label = "Golden Hour",
        badge = "GOLD",
        swatchPrimary = Color(0xFFFFB703),
        swatchSecondary = Color(0xFF8E5A2B)
    ),
    MOODY_NOIR(
        id = 4,
        label = "Neo Noir",
        badge = "NOIR",
        swatchPrimary = Color(0xFF94A3B8),
        swatchSecondary = Color(0xFF1E293B)
    ),
    TOON_POP(
        id = 5,
        label = "Toon Cinema",
        badge = "TOON",
        swatchPrimary = Color(0xFF38BDF8),
        swatchSecondary = Color(0xFFF472B6)
    ),
    NATURAL_PRO(
        id = 0,
        label = "Natural Pro",
        badge = "RAW",
        swatchPrimary = Color(0xFFE2E8F0),
        swatchSecondary = Color(0xFF475569)
    )
}

enum class AspectRatioPreset(
    val label: String,
    val subtitle: String,
    val ratio: Float, // width / height in landscape terms or exact target ratio
    val isPortraitNative: Boolean = false
) {
    ANAMORPHIC_239("2.39:1", "Hollywood Scope", 2.39f, false),
    CINEMA_16_9("16:9", "Widescreen", 16f / 9f, false),
    REELS_9_16("9:16", "Reels / Shorts", 9f / 16f, true),
    PORTRAIT_4_5("4:5", "Social Feed", 4f / 5f, true),
    SQUARE_1_1("1:1", "Square", 1f, false)
}

enum class VideoResolutionPreset(val label: String, val heightPx: Int) {
    HD_720("720p", 720),
    FHD_1080("1080p", 1080),
    UHD_4K("4K", 2160)
}

enum class FpsPreset(val fps: Int, val label: String) {
    CINEMA_24(24, "24p"),
    STANDARD_30(30, "30p"),
    SMOOTH_60(60, "60p")
}

enum class TeleprompterWeight(val label: String, val weight: FontWeight) {
    LIGHT("Light", FontWeight.Light),
    REGULAR("Normal", FontWeight.Normal),
    MEDIUM("Medium", FontWeight.Medium),
    BOLD("Bold", FontWeight.Bold),
    EXTRA_BOLD("Heavy", FontWeight.ExtraBold)
}

enum class TeleprompterColor(val label: String, val colorLong: Long) {
    WHITE("White", 0xFFFFFFFF),
    AMBER("Amber", 0xFFFFC857),
    CYAN("Cyan", 0xFF2DD4BF),
    MINT("Mint", 0xFF4ADE80),
    CORAL("Coral", 0xFFFF6B6B),
    BLACK("Ink", 0xFF090B0F)
}

data class CameraEffectConfig(
    val lut: CinemaLut = CinemaLut.TEAL_ORANGE,
    val gradeIntensity: Float = 0.85f,
    val backgroundBlur: Float = 0.55f,
    val cartoonAmount: Float = 0.35f,
    val cartoonSubjectOnly: Boolean = true,
    val filmPolish: Float = 0.45f, // grain + vignette + halation
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.REELS_9_16,
    val resolution: VideoResolutionPreset = VideoResolutionPreset.FHD_1080,
    val fps: FpsPreset = FpsPreset.CINEMA_24,
    val exposureIndex: Int = 0,
    val isFrontCamera: Boolean = false,
    val isTorchOn: Boolean = false,
    val isFocusLocked: Boolean = false,
    val linearZoom: Float = 0f
)

data class TeleprompterConfig(
    val isVisible: Boolean = true,
    val isPlaying: Boolean = false,
    val isFullScreen: Boolean = false,
    val isMirrored: Boolean = false,
    val scriptText: String = DEFAULT_TELEPROMPTER_SCRIPT,
    val scrollSpeedPxPerSec: Float = 42f, // 10f (very slow) to 240f (very fast)
    val fontSizeSp: Float = 22f,
    val fontWeight: TeleprompterWeight = TeleprompterWeight.BOLD,
    val textColor: TeleprompterColor = TeleprompterColor.WHITE,
    val backgroundOpacity: Float = 0.45f,
    val offsetXFraction: Float = 0.05f,
    val offsetYFraction: Float = 0.12f,
    val widthFraction: Float = 0.90f,
    val heightFraction: Float = 0.28f
)

@Serializable
data class RecordedClip(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val createdAtMs: Long,
    val aspectRatioName: String,
    val lutName: String,
    val isCombinedWithAudio: Boolean = false
)

sealed interface MuxUiState {
    data object Idle : MuxUiState
    data class Processing(val progressPercent: Int, val stageLabel: String) : MuxUiState
    data class Completed(val outputUriString: String, val displayName: String) : MuxUiState
    data class Error(val message: String) : MuxUiState
}

const val DEFAULT_TELEPROMPTER_SCRIPT =
    "Welcome to CineToon Studio.\n\n" +
    "Hold steady and look right into the lens.\n" +
    "Remember: this camera records pure silent video, keeping your microphone 100% free for your phone's Voice Recorder.\n\n" +
    "Clap once at the start so you can sync your voice effortlessly in the Combine Studio.\n\n" +
    "Drag this teleprompter anywhere on screen, resize the corner handle, or adjust the speed from ultra-slow to rapid-fire!"
