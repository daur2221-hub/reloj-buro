package com.example

import androidx.compose.ui.unit.IntOffset
import com.example.data.LyricsRepository
import com.example.data.calibrateAndScaleRgb
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.CinemaTone
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.LedColorCalibration
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import com.example.model.LightResponseSpeed
import com.example.ui.components.calculateBurnInOffset
import com.example.ui.components.findActiveLyricIndex
import com.example.ui.components.findProportionalPlainLyricIndex
import com.example.ui.components.formatDurationPair
import com.example.ui.nightstand.formatRemainingMmSs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuroLogicTest {

    @Test
    fun burnInOffset_isZeroWhenOffOrNotEngaged_andCyclesWithinTwoPixelsWhenEngaged() {
        assertEquals(IntOffset.Zero, calculateBurnInOffset(5L, BurnInMode.OFF, isEngaged = true))
        assertEquals(IntOffset.Zero, calculateBurnInOffset(5L, BurnInMode.VERY_SOFT, isEngaged = false))

        val offsets = (0L..12L).map { calculateBurnInOffset(it, BurnInMode.VERY_SOFT, isEngaged = true) }
        assertTrue(offsets.all { it.x in -2..2 && it.y in -2..2 })
        assertTrue(offsets.distinct().size > 1)
    }

    @Test
    fun lightResponseSpeed_hasValidHysteresisGap() {
        LightResponseSpeed.entries.forEach { speed ->
            assertTrue(speed.exitNightLux > speed.enterNightLux)
            assertTrue(speed.confirmDelayMs >= 1_000L)
        }
    }

    @Test
    fun remainingTimerFormatsAsMmSs() {
        assertEquals("15:00", formatRemainingMmSs(900))
        assertEquals("01:05", formatRemainingMmSs(65))
        assertEquals("00:00", formatRemainingMmSs(0))
    }

    @Test
    fun lrcParser_parsesTimestampsAndFindsActiveLine() {
        val repo = LyricsRepository()
        val sampleLrc = """
            [00:12.50] Primera línea
            [01:05.20] Segunda línea
            [01:30.00] Tercera línea
        """.trimIndent()

        val parsed = repo.parseLrc(sampleLrc)
        assertEquals(3, parsed.size)
        assertEquals(12_500L, parsed[0].timeMs)
        assertEquals("Primera línea", parsed[0].text)
        assertEquals(65_200L, parsed[1].timeMs)
        assertEquals(90_000L, parsed[2].timeMs)

        assertEquals(0, findActiveLyricIndex(parsed, 15_000L))
        assertEquals(1, findActiveLyricIndex(parsed, 70_000L))
        assertEquals(2, findActiveLyricIndex(parsed, 95_000L))
    }

    @Test
    fun plainLyrics_distributesProportionallyAcrossTrackDuration() {
        val plain = listOf("Línea 1", "Línea 2", "Línea 3", "Línea 4")
        assertEquals(0, findProportionalPlainLyricIndex(plain, 5_000L, 100_000L))
        assertEquals(1, findProportionalPlainLyricIndex(plain, 30_000L, 100_000L))
        assertEquals(3, findProportionalPlainLyricIndex(plain, 95_000L, 100_000L))
    }

    @Test
    fun durationPair_formatsMinSecCleanly() {
        assertEquals("1:23 / 3:45", formatDurationPair(83_000L, 225_000L))
        assertEquals("0:05 / 4:00", formatDurationPair(5_000L, 240_000L))
    }

    @Test
    fun ledCalibration_scalesBrightnessAndAppliesChannelGains() {
        val cal = LedColorCalibration(gamma = 2.2f, redGain = 1.0f, greenGain = 0.85f, blueGain = 0.72f)
        val (rFull, gFull, bFull) = calibrateAndScaleRgb(0xFFFFFFFF.toInt(), 1.0f, cal)
        assertEquals(255, rFull)
        assertTrue(gFull in 210..220)
        assertTrue(bFull in 180..190)

        val (rHalf, gHalf, bHalf) = calibrateAndScaleRgb(0xFFFFFFFF.toInt(), 0.5f, cal)
        assertTrue(rHalf < rFull)
        assertTrue(gHalf < gFull)
        assertTrue(bHalf < bFull)
    }

    @Test
    fun ledEffectSpeed_remapsSmoothIntervalsAndOrderedMultipliers() {
        val speeds = LedEffectSpeed.entries
        assertEquals(listOf("Baja", "Media", "Alta", "Muy alta"), speeds.map { it.label })
        assertTrue(speeds.all { it.stepIntervalMs in 28L..46L })
        for (i in 1 until speeds.size) {
            assertTrue(speeds[i].speedMultiplier > speeds[i - 1].speedMultiplier)
            assertTrue(speeds[i].stepIntervalMs <= speeds[i - 1].stepIntervalMs)
        }
    }

    @Test
    fun v015Models_haveExpectedEffectsCinemaAndClockDefaults() {
        val effectNames = LedEffectType.entries.map { it.name }
        assertFalse(effectNames.contains("CANDLE"))
        assertTrue(effectNames.containsAll(listOf("SUNSET", "SUNRISE", "SUNSET_SUNRISE_CYCLE", "CINEMA", "MUSIC_SYNC")))

        assertEquals(listOf("Rojo tenue", "Ámbar cálido"), CinemaTone.entries.map { it.label })

        val defaults = BuroSettings()
        assertEquals(5, defaults.burnInDelayMinutes)
        assertEquals(CinemaTone.RED, defaults.cinemaTone)
        assertTrue(defaults.cinemaBrightness in 0.10f..0.20f)
        assertEquals(ClockFontStyle.OUTFIT, defaults.clockFontStyle)
        assertEquals(ClockFontWeightOption.MEDIUM, defaults.clockFontWeight)
        assertEquals(ClockColorPreset.IVORY, defaults.clockColorPreset)
    }
}
