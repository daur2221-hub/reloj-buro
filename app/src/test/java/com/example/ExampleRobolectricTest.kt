package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.MusicLightReactor
import com.example.data.deriveBeatPalette
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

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
  fun `deriveBeatPalette is deterministic and keeps clear contrast on monochrome art`() {
    val customA = deriveBeatPalette(null, MusicLightPalette.CUSTOM, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())
    val customB = deriveBeatPalette(null, MusicLightPalette.CUSTOM, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())
    val warm = deriveBeatPalette(null, MusicLightPalette.WARM, 0xFF00AAFF.toInt(), 0xFF112233.toInt())
    val artFallback = deriveBeatPalette(null, MusicLightPalette.ALBUM_ART, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())

    assertEquals(customA, customB)
    assertTrue(customA.size >= 3)
    assertTrue(warm.size >= 3)
    assertTrue(artFallback.size >= 2)

    // Carátula monocromática roja: debe sintetizar colores complementarios bien separados
    val monoRed = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).apply {
      eraseColor(0xFFE53935.toInt())
    }
    val monoPalette = deriveBeatPalette(monoRed, MusicLightPalette.ALBUM_ART, 0xFFFF9838.toInt(), 0xFF64B5F6.toInt())
    assertTrue(monoPalette.size >= 3)
    val hsv0 = FloatArray(3)
    val hsv1 = FloatArray(3)
    Color.colorToHSV(monoPalette[0], hsv0)
    Color.colorToHSV(monoPalette[1], hsv1)
    val diff = abs(hsv0[0] - hsv1[0]).let { minOf(it, 360f - it) }
    assertTrue(diff >= 40f)
  }

  @Test
  fun `musicLightReactor rejects voice dominated spikes and detects clean subBass kick`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val reactor = MusicLightReactor(context)

    val (voiceHit, voiceDominated) = reactor.isMusicalBeatFrame(
      subBass = 0.22f,
      midVoice = 0.58f,
      style = MusicLightStyle.PARTY,
      sensitivity = 1.0f,
      nowMs = 1_000L
    )
    assertFalse(voiceHit)
    assertTrue(voiceDominated)

    val (kickHit, kickVoiceDominated) = reactor.isMusicalBeatFrame(
      subBass = 0.62f,
      midVoice = 0.14f,
      style = MusicLightStyle.PARTY,
      sensitivity = 1.0f,
      nowMs = 1_000L
    )
    assertTrue(kickHit)
    assertFalse(kickVoiceDominated)
  }

  @Test
  fun `musicLightReactor enters idle breathing only after 4 minutes without music`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val reactor = MusicLightReactor(context)
    val startMs = 10_000L

    assertFalse(reactor.shouldEnterIdleBreathing(nowMs = startMs + 60_000L, lastActiveMs = startMs))
    assertFalse(reactor.shouldEnterIdleBreathing(nowMs = startMs + 180_000L, lastActiveMs = startMs))
    assertTrue(
      reactor.shouldEnterIdleBreathing(
        nowMs = startMs + MusicLightReactor.NO_MUSIC_BREATHING_TIMEOUT_MS,
        lastActiveMs = startMs
      )
    )
  }
}
