package com.example

import androidx.compose.ui.unit.IntOffset
import com.example.data.LyricsRepository
import com.example.model.BurnInMode
import com.example.model.LightResponseSpeed
import com.example.ui.components.calculateBurnInOffset
import com.example.ui.components.findActiveLyricIndex
import com.example.ui.nightstand.formatRemainingMmSs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuroLogicTest {

    @Test
    fun burnInOffset_isZeroWhenOff_andCyclesWithinTwoPixelsWhenVerySoft() {
        assertEquals(IntOffset.Zero, calculateBurnInOffset(5L, BurnInMode.OFF))

        val offsets = (0L..12L).map { calculateBurnInOffset(it, BurnInMode.VERY_SOFT) }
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
}
