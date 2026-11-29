package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AudioSourceOption
import com.example.data.FormatUtils
import com.example.data.RecorderSettings
import com.example.data.ResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Screen Recorder", appName)
  }

  @Test
  fun `format duration and resolution badges`() {
    assertEquals("01:05", FormatUtils.formatDuration(65_000L))
    assertEquals("01:02:03", FormatUtils.formatDuration(3_723_000L))
    assertEquals("1080p", FormatUtils.formatResolutionBadge(1080, 2400))
    assertEquals("720p", FormatUtils.formatResolutionBadge(1280, 720))
  }

  @Test
  fun `default settings are HD light studio defaults`() {
    val defaults = RecorderSettings()
    assertEquals(ResolutionPreset.FHD_1080, defaults.resolution)
    assertEquals(60, defaults.frameRate.fps)
    assertEquals(AudioSourceOption.MICROPHONE, defaults.audioSource)
  }
}
