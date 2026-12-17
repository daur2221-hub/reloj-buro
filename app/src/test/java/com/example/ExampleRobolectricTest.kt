package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.deriveBeatPalette
import com.example.model.MusicLightPalette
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
    assertEquals("Buró", appName)
  }

  @Test
  fun `deriveBeatPalette is deterministic and non empty across modes`() {
    val customA = deriveBeatPalette(null, MusicLightPalette.CUSTOM, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())
    val customB = deriveBeatPalette(null, MusicLightPalette.CUSTOM, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())
    val warm = deriveBeatPalette(null, MusicLightPalette.WARM, 0xFF00AAFF.toInt(), 0xFF112233.toInt())
    val artFallback = deriveBeatPalette(null, MusicLightPalette.ALBUM_ART, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())

    assertEquals(customA, customB)
    assertTrue(customA.size >= 3)
    assertTrue(warm.size >= 3)
    assertTrue(artFallback.size >= 2)
  }
}
