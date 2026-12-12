package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AspectRatioPreset
import com.example.model.CameraEffectConfig
import com.example.model.CinemaLut
import com.example.model.FpsPreset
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
  fun `default cinema config uses 24p and valid presets`() {
    val config = CameraEffectConfig()
    assertEquals(FpsPreset.CINEMA_24, config.fps)
    assertEquals(CinemaLut.TEAL_ORANGE, config.lut)
    assertTrue(AspectRatioPreset.entries.size >= 5)
  }

  @Test
  fun `teleprompter defaults allow slow to fast scroll and non empty script`() {
    val tp = TeleprompterConfig()
    assertTrue(tp.scriptText.isNotBlank())
    assertTrue(tp.scrollSpeedPxPerSec in 10f..240f)
  }
}
