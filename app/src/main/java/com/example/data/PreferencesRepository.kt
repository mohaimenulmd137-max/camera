package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AspectRatioPreset
import com.example.model.AudioCaptureMode
import com.example.model.CinemaLut
import com.example.model.DEFAULT_TELEPROMPTER_SCRIPT
import com.example.model.FpsPreset
import com.example.model.MicBoostLevel
import com.example.model.RecordedClip
import com.example.model.StudioLightingPreset
import com.example.model.TeleprompterColor
import com.example.model.TeleprompterConfig
import com.example.model.TeleprompterWeight
import com.example.model.VideoResolutionPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.cineToonDataStore: DataStore<Preferences> by preferencesDataStore(name = "cinetoon_prefs")

class PreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val SCRIPT = stringPreferencesKey("tp_script")
        val TP_VISIBLE = booleanPreferencesKey("tp_visible")
        val TP_FULLSCREEN = booleanPreferencesKey("tp_fullscreen")
        val TP_MIRRORED = booleanPreferencesKey("tp_mirrored")
        val TP_SPEED = floatPreferencesKey("tp_speed")
        val TP_FONT_SIZE = floatPreferencesKey("tp_font_size")
        val TP_FONT_WEIGHT = stringPreferencesKey("tp_font_weight")
        val TP_COLOR = stringPreferencesKey("tp_color")
        val TP_BG_OPACITY = floatPreferencesKey("tp_bg_opacity")
        val TP_AUTO_ROTATE = booleanPreferencesKey("tp_auto_rotate")
        val TP_MANUAL_ROT_DEG = intPreferencesKey("tp_manual_rot_deg")
        val TP_OFFSET_X = floatPreferencesKey("tp_offset_x")
        val TP_OFFSET_Y = floatPreferencesKey("tp_offset_y")
        val TP_WIDTH = floatPreferencesKey("tp_width")
        val TP_HEIGHT = floatPreferencesKey("tp_height")

        val CAM_LUT = stringPreferencesKey("cam_lut")
        val CAM_ASPECT = stringPreferencesKey("cam_aspect")
        val CAM_RES = stringPreferencesKey("cam_res")
        val CAM_FPS = stringPreferencesKey("cam_fps")
        val CAM_SMART_HDR = floatPreferencesKey("cam_smart_hdr")
        val CAM_MIRROR_GLOW = floatPreferencesKey("cam_mirror_glow")
        val CAM_BLUR = floatPreferencesKey("cam_blur")
        val CAM_CARTOON = floatPreferencesKey("cam_cartoon")
        val CAM_CARTOON_SUBJECT_ONLY = booleanPreferencesKey("cam_cartoon_subj_only")
        val CAM_STUDIO_LIGHTING = stringPreferencesKey("cam_studio_lighting")
        val CAM_STUDIO_LIGHT_POWER = floatPreferencesKey("cam_studio_light_power")
        val CAM_BG_DIM = floatPreferencesKey("cam_bg_dim")
        val CAM_HERO_AF = booleanPreferencesKey("cam_hero_af")
        val CAM_GRADE_INTENSITY = floatPreferencesKey("cam_grade_intensity")
        val CAM_FILM_POLISH = floatPreferencesKey("cam_film_polish")
        val CAM_AUDIO_MODE = stringPreferencesKey("cam_audio_mode")
        val CAM_MIC_BOOST = stringPreferencesKey("cam_mic_boost")
        val CAM_TUNING_V2 = booleanPreferencesKey("cam_tuning_v2")

        val RECORDED_CLIPS_JSON = stringPreferencesKey("recorded_clips_json")
    }

    val teleprompterConfigFlow: Flow<TeleprompterConfig> = context.cineToonDataStore.data.map { prefs ->
        TeleprompterConfig(
            isVisible = prefs[Keys.TP_VISIBLE] ?: true,
            isPlaying = false,
            isFullScreen = prefs[Keys.TP_FULLSCREEN] ?: false,
            isMirrored = prefs[Keys.TP_MIRRORED] ?: false,
            autoRotateWithPhone = prefs[Keys.TP_AUTO_ROTATE] ?: true,
            manualRotationDeg = prefs[Keys.TP_MANUAL_ROT_DEG] ?: 0,
            manualLandscape = (prefs[Keys.TP_MANUAL_ROT_DEG] ?: 0).let { it == 90 || it == -90 },
            scriptText = prefs[Keys.SCRIPT] ?: DEFAULT_TELEPROMPTER_SCRIPT,
            scrollSpeedPxPerSec = prefs[Keys.TP_SPEED] ?: 42f,
            fontSizeSp = prefs[Keys.TP_FONT_SIZE] ?: 22f,
            fontWeight = runCatching {
                TeleprompterWeight.valueOf(prefs[Keys.TP_FONT_WEIGHT] ?: TeleprompterWeight.BOLD.name)
            }.getOrDefault(TeleprompterWeight.BOLD),
            textColor = runCatching {
                TeleprompterColor.valueOf(prefs[Keys.TP_COLOR] ?: TeleprompterColor.WHITE.name)
            }.getOrDefault(TeleprompterColor.WHITE),
            backgroundOpacity = prefs[Keys.TP_BG_OPACITY] ?: 0.45f,
            offsetXFraction = prefs[Keys.TP_OFFSET_X] ?: 0.05f,
            offsetYFraction = prefs[Keys.TP_OFFSET_Y] ?: 0.12f,
            widthFraction = prefs[Keys.TP_WIDTH] ?: 0.90f,
            heightFraction = prefs[Keys.TP_HEIGHT] ?: 0.28f
        )
    }

    val savedCameraSettingsFlow: Flow<SavedCameraSettings> = context.cineToonDataStore.data.map { prefs ->
        val migratedV2 = prefs[Keys.CAM_TUNING_V2] ?: false
        SavedCameraSettings(
            lut = runCatching {
                CinemaLut.valueOf(prefs[Keys.CAM_LUT] ?: CinemaLut.NATURAL_PRO.name)
            }.getOrDefault(CinemaLut.NATURAL_PRO),
            aspectRatio = runCatching {
                AspectRatioPreset.valueOf(prefs[Keys.CAM_ASPECT] ?: AspectRatioPreset.REELS_9_16.name)
            }.getOrDefault(AspectRatioPreset.REELS_9_16),
            resolution = runCatching {
                VideoResolutionPreset.valueOf(prefs[Keys.CAM_RES] ?: VideoResolutionPreset.FHD_1080.name)
            }.getOrDefault(VideoResolutionPreset.FHD_1080),
            fps = runCatching {
                FpsPreset.valueOf(prefs[Keys.CAM_FPS] ?: FpsPreset.STANDARD_30.name)
            }.getOrDefault(FpsPreset.STANDARD_30),
            smartHdr = if (migratedV2) (prefs[Keys.CAM_SMART_HDR] ?: 0.80f) else 0.80f,
            lowLightMirrorGlow = if (migratedV2) (prefs[Keys.CAM_MIRROR_GLOW] ?: 0.55f) else 0.55f,
            backgroundBlur = if (migratedV2) (prefs[Keys.CAM_BLUR] ?: 0.42f) else 0.42f,
            studioLighting = runCatching {
                StudioLightingPreset.valueOf(prefs[Keys.CAM_STUDIO_LIGHTING] ?: StudioLightingPreset.HERO_SPOTLIGHT.name)
            }.getOrDefault(StudioLightingPreset.HERO_SPOTLIGHT),
            studioLightIntensity = if (migratedV2) (prefs[Keys.CAM_STUDIO_LIGHT_POWER] ?: 0.40f) else 0.40f,
            backgroundDim = if (migratedV2) (prefs[Keys.CAM_BG_DIM] ?: 0.15f) else 0.15f,
            heroAutoFocus = prefs[Keys.CAM_HERO_AF] ?: true,
            cartoonAmount = if (migratedV2) (prefs[Keys.CAM_CARTOON] ?: 0.0f) else 0.0f,
            cartoonSubjectOnly = prefs[Keys.CAM_CARTOON_SUBJECT_ONLY] ?: true,
            gradeIntensity = if (migratedV2) (prefs[Keys.CAM_GRADE_INTENSITY] ?: 0.65f) else 0.65f,
            filmPolish = if (migratedV2) (prefs[Keys.CAM_FILM_POLISH] ?: 0.14f) else 0.14f,
            audioCaptureMode = runCatching {
                AudioCaptureMode.valueOf(prefs[Keys.CAM_AUDIO_MODE] ?: AudioCaptureMode.AUTO_STUDIO_MIC.name)
            }.getOrDefault(AudioCaptureMode.AUTO_STUDIO_MIC),
            micBoostLevel = runCatching {
                MicBoostLevel.valueOf(prefs[Keys.CAM_MIC_BOOST] ?: MicBoostLevel.STUDIO_HIGH.name)
            }.getOrDefault(MicBoostLevel.STUDIO_HIGH)
        )
    }

    val recordedClipsFlow: Flow<List<RecordedClip>> = context.cineToonDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECORDED_CLIPS_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<RecordedClip>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveTeleprompterConfig(config: TeleprompterConfig) {
        context.cineToonDataStore.edit { prefs ->
            prefs[Keys.SCRIPT] = config.scriptText
            prefs[Keys.TP_VISIBLE] = config.isVisible
            prefs[Keys.TP_FULLSCREEN] = config.isFullScreen
            prefs[Keys.TP_MIRRORED] = config.isMirrored
            prefs[Keys.TP_SPEED] = config.scrollSpeedPxPerSec
            prefs[Keys.TP_FONT_SIZE] = config.fontSizeSp
            prefs[Keys.TP_FONT_WEIGHT] = config.fontWeight.name
            prefs[Keys.TP_COLOR] = config.textColor.name
            prefs[Keys.TP_BG_OPACITY] = config.backgroundOpacity
            prefs[Keys.TP_AUTO_ROTATE] = config.autoRotateWithPhone
            prefs[Keys.TP_MANUAL_ROT_DEG] = config.manualRotationDeg
            prefs[Keys.TP_OFFSET_X] = config.offsetXFraction
            prefs[Keys.TP_OFFSET_Y] = config.offsetYFraction
            prefs[Keys.TP_WIDTH] = config.widthFraction
            prefs[Keys.TP_HEIGHT] = config.heightFraction
        }
    }

    suspend fun saveCameraSettings(settings: SavedCameraSettings) {
        context.cineToonDataStore.edit { prefs ->
            prefs[Keys.CAM_LUT] = settings.lut.name
            prefs[Keys.CAM_ASPECT] = settings.aspectRatio.name
            prefs[Keys.CAM_RES] = settings.resolution.name
            prefs[Keys.CAM_FPS] = settings.fps.name
            prefs[Keys.CAM_SMART_HDR] = settings.smartHdr
            prefs[Keys.CAM_MIRROR_GLOW] = settings.lowLightMirrorGlow
            prefs[Keys.CAM_BLUR] = settings.backgroundBlur
            prefs[Keys.CAM_STUDIO_LIGHTING] = settings.studioLighting.name
            prefs[Keys.CAM_STUDIO_LIGHT_POWER] = settings.studioLightIntensity
            prefs[Keys.CAM_BG_DIM] = settings.backgroundDim
            prefs[Keys.CAM_HERO_AF] = settings.heroAutoFocus
            prefs[Keys.CAM_CARTOON] = settings.cartoonAmount
            prefs[Keys.CAM_CARTOON_SUBJECT_ONLY] = settings.cartoonSubjectOnly
            prefs[Keys.CAM_GRADE_INTENSITY] = settings.gradeIntensity
            prefs[Keys.CAM_FILM_POLISH] = settings.filmPolish
            prefs[Keys.CAM_AUDIO_MODE] = settings.audioCaptureMode.name
            prefs[Keys.CAM_MIC_BOOST] = settings.micBoostLevel.name
            prefs[Keys.CAM_TUNING_V2] = true
        }
    }

    suspend fun addRecordedClip(clip: RecordedClip) {
        context.cineToonDataStore.edit { prefs ->
            val current = prefs[Keys.RECORDED_CLIPS_JSON]?.let {
                runCatching { json.decodeFromString<List<RecordedClip>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(clip) + current).distinctBy { it.uriString }.take(40)
            prefs[Keys.RECORDED_CLIPS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun removeRecordedClip(uriString: String) {
        context.cineToonDataStore.edit { prefs ->
            val current = prefs[Keys.RECORDED_CLIPS_JSON]?.let {
                runCatching { json.decodeFromString<List<RecordedClip>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it.uriString == uriString }
            prefs[Keys.RECORDED_CLIPS_JSON] = json.encodeToString(updated)
        }
    }
}

data class SavedCameraSettings(
    val lut: CinemaLut,
    val aspectRatio: AspectRatioPreset,
    val resolution: VideoResolutionPreset,
    val fps: FpsPreset,
    val smartHdr: Float,
    val lowLightMirrorGlow: Float,
    val backgroundBlur: Float,
    val studioLighting: StudioLightingPreset,
    val studioLightIntensity: Float,
    val backgroundDim: Float,
    val heroAutoFocus: Boolean,
    val cartoonAmount: Float,
    val cartoonSubjectOnly: Boolean,
    val gradeIntensity: Float,
    val filmPolish: Float,
    val audioCaptureMode: AudioCaptureMode,
    val micBoostLevel: MicBoostLevel
)
