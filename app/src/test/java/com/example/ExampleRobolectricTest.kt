package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AspectRatioPreset
import com.example.model.AudioCaptureMode
import com.example.model.CameraEffectConfig
import com.example.model.CinemaLut
import com.example.model.FpsPreset
import com.example.model.MicBoostLevel
import com.example.model.StudioLightingPreset
import com.example.model.TeleprompterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("CineToon", appName)
  }

  @Test
  fun `default cinema config enables smart hdr mirror glow and studio mic`() {
    val config = CameraEffectConfig()
    assertEquals(FpsPreset.STANDARD_30, config.fps)
    assertEquals(CinemaLut.NATURAL_PRO, config.lut)
    assertEquals(StudioLightingPreset.HERO_SPOTLIGHT, config.studioLighting)
    assertTrue(config.heroAutoFocus)
    assertEquals(AudioCaptureMode.AUTO_STUDIO_MIC, config.audioCaptureMode)
    assertEquals(MicBoostLevel.STUDIO_HIGH, config.micBoostLevel)
    assertTrue(config.smartHdr >= 0.75f)
    assertTrue(config.lowLightMirrorGlow >= 0.5f)
    assertEquals(0f, config.cartoonAmount)
    assertTrue(AspectRatioPreset.entries.size >= 5)
  }

  @Test
  fun `teleprompter defaults allow slow to fast scroll auto rotate and non empty script`() {
    val tp = TeleprompterConfig()
    assertTrue(tp.scriptText.isNotBlank())
    assertTrue(tp.scrollSpeedPxPerSec in 10f..240f)
    assertTrue(tp.autoRotateWithPhone)
  }
}
