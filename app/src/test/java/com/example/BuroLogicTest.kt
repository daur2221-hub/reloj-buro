package com.example

import androidx.compose.ui.unit.IntOffset
import com.example.data.LyricsRepository
import com.example.data.analyzeAudioBlockForBeat
import com.example.data.calibrateAndScaleRgb
import com.example.data.computeAudioBlockEnergy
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
import com.example.model.MusicTrackState
import com.example.ui.components.calculateBurnInOffset
import com.example.ui.components.findActiveLyricIndex
import com.example.ui.components.findProportionalPlainLyricIndex
import com.example.ui.components.formatDurationPair
import com.example.ui.components.formatMusicIslandLabel
import com.example.ui.computeSunriseProgressAndRemainingMs
import com.example.ui.nightstand.formatRemainingMmSs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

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
        assertTrue(defaults.sunriseAlarmEnabled)
    }

    @Test
    fun audioBlockEnergy_detectsBassSineOverSilence() {
        val silence = ShortArray(512) { 0 }
        val (silentBass, silentFull) = computeAudioBlockEnergy(silence, silence.size)
        assertTrue(silentBass <= 0.05f)
        assertTrue(silentFull <= 0.05f)

        val bassSine = ShortArray(512) { idx ->
            (sin(2.0 * PI * 90.0 * idx / 16_000.0) * 14_000.0).toInt().toShort()
        }
        val activeBass = analyzeAudioBlockForBeat(bassSine, bassSine.size)
        assertTrue(activeBass.subBassEnergy > 0.35f)
        assertTrue(activeBass.fullEnergy > 0.35f)
        assertTrue(activeBass.subBassEnergy > activeBass.midVoiceEnergy)

        // Simula habla/voz en banda media (~650 Hz): debe quedar rechazada frente a graves reales
        val voiceSine = ShortArray(512) { idx ->
            (sin(2.0 * PI * 650.0 * idx / 16_000.0) * 14_000.0).toInt().toShort()
        }
        val voiceMetrics = analyzeAudioBlockForBeat(voiceSine, voiceSine.size)
        assertTrue(voiceMetrics.midVoiceEnergy > voiceMetrics.subBassEnergy * 2.0f)
        assertTrue(voiceMetrics.subBassEnergy < activeBass.subBassEnergy * 0.45f)
    }

    @Test
    fun musicIslandLabel_showsRealTrackAndHidesSampleOrPaused() {
        val samplePlaying = MusicTrackState(
            title = "Midnight City",
            artist = "M83",
            isPlaying = true,
            isSampleData = true
        )
        assertNull(formatMusicIslandLabel(samplePlaying))

        val pausedReal = MusicTrackState(
            title = "Nights",
            artist = "Frank Ocean",
            isPlaying = false,
            isSampleData = false
        )
        assertNull(formatMusicIslandLabel(pausedReal))

        val shortReal = MusicTrackState(
            title = "Nights",
            artist = "Frank Ocean",
            isPlaying = true,
            isSampleData = false
        )
        assertEquals("Nights · Frank Ocean", formatMusicIslandLabel(shortReal))

        val longReal = MusicTrackState(
            title = "Very Long Song Title From Bed",
            artist = "Artist Name",
            isPlaying = true,
            isSampleData = false
        )
        val formatted = formatMusicIslandLabel(longReal)
        assertTrue(formatted != null && formatted.length <= 26 && formatted.endsWith("…"))
    }

    @Test
    fun sunriseProgress_scalesProportionallyWithRemainingTime() {
        val alarmMs = 1_000_000_000L
        val (beforeStart, remBefore) = computeSunriseProgressAndRemainingMs(
            nowMs = alarmMs - 15 * 60_000L,
            alarmTriggerMs = alarmMs,
            leadMinutes = 10
        )
        assertEquals(0f, beforeStart, 0.001f)
        assertEquals(15 * 60_000L, remBefore)

        val (halfway, remHalf) = computeSunriseProgressAndRemainingMs(
            nowMs = alarmMs - 5 * 60_000L,
            alarmTriggerMs = alarmMs,
            leadMinutes = 10
        )
        assertEquals(0.5f, halfway, 0.01f)
        assertEquals(5 * 60_000L, remHalf)

        val (nearAlarm, remNear) = computeSunriseProgressAndRemainingMs(
            nowMs = alarmMs - 60_000L,
            alarmTriggerMs = alarmMs,
            leadMinutes = 10
        )
        assertEquals(0.9f, nearAlarm, 0.01f)
        assertEquals(60_000L, remNear)
    }

    @Test
    fun miniAlmaRiveContract_mapsStatesWeatherTriggersAndFallbackSafely() {
        assertEquals("mini_alma", com.example.ui.components.MiniAlmaRiveContract.RAW_RESOURCE_NAME)
        assertEquals("mini_alma_artboard", com.example.ui.components.MiniAlmaRiveContract.ARTBOARD_NAME)
        assertEquals("MiniAlma", com.example.ui.components.MiniAlmaRiveContract.STATE_MACHINE_NAME)
        assertEquals("state_mode", com.example.ui.components.MiniAlmaRiveContract.INPUT_STATE_MODE)
        assertEquals("weather_mode", com.example.ui.components.MiniAlmaRiveContract.INPUT_WEATHER_MODE)
        assertEquals("wake_trigger", com.example.ui.components.MiniAlmaRiveContract.INPUT_WAKE_TRIGGER)
        assertEquals("dance_trigger", com.example.ui.components.MiniAlmaRiveContract.INPUT_DANCE_TRIGGER)
        assertEquals(150, com.example.ui.components.MiniAlmaRiveContract.BLEND_DURATION_MS)

        // Exact numeric mapping for state_mode (0..3)
        assertEquals(0, com.example.ui.components.MiniAlmaStateMode.REPOSO.riveValue)
        assertEquals(1, com.example.ui.components.MiniAlmaStateMode.BAILANDO_DISCO.riveValue)
        assertEquals(2, com.example.ui.components.MiniAlmaStateMode.DORMIDA.riveValue)
        assertEquals(3, com.example.ui.components.MiniAlmaStateMode.DESPERTANDO.riveValue)

        // Exact numeric mapping for weather_mode (0..2)
        assertEquals(0, com.example.ui.components.MiniAlmaWeatherMode.NEUTRO.riveValue)
        assertEquals(1, com.example.ui.components.MiniAlmaWeatherMode.DIA.riveValue)
        assertEquals(2, com.example.ui.components.MiniAlmaWeatherMode.LLUVIA.riveValue)

        // Direct weather mapping without overlaps
        assertEquals(
            com.example.ui.components.MiniAlmaWeatherMode.LLUVIA,
            com.example.ui.resolveMiniAlmaWeatherMode(com.example.model.WeatherCondition.RAIN, 15 * 60)
        )
        assertEquals(
            com.example.ui.components.MiniAlmaWeatherMode.LLUVIA,
            com.example.ui.resolveMiniAlmaWeatherMode(com.example.model.WeatherCondition.STORM, 22 * 60)
        )
        assertEquals(
            com.example.ui.components.MiniAlmaWeatherMode.DIA,
            com.example.ui.resolveMiniAlmaWeatherMode(com.example.model.WeatherCondition.CLEAR_DAY, 13 * 60)
        )
        assertEquals(
            com.example.ui.components.MiniAlmaWeatherMode.NEUTRO,
            com.example.ui.resolveMiniAlmaWeatherMode(com.example.model.WeatherCondition.CLEAR_NIGHT, 21 * 60)
        )

        // ViewModel lifecycle: starts safe with isRiveReady = false
        val vm = com.example.ui.MiniAlmaViewModel()
        assertFalse(vm.uiState.value.isRiveReady)
        assertEquals(0, vm.uiState.value.stateModeValue)
        assertEquals(0, vm.uiState.value.weatherModeValue)

        // Night -> dormida (2)
        vm.syncFromAppEvents(
            ambientMode = com.example.model.AmbientLightMode.NIGHT,
            isMusicPlaying = true,
            isAlarmWaking = false,
            weatherCondition = com.example.model.WeatherCondition.RAIN,
            minuteOfDay = 23 * 60
        )
        assertEquals(com.example.ui.components.MiniAlmaStateMode.DORMIDA, vm.uiState.value.stateMode)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.LLUVIA, vm.uiState.value.weatherMode)

        // Wake sequence: dormida (2) -> wake_trigger -> despertando (3) -> reposo (0)
        val prevWakeSeq = vm.uiState.value.wakeTriggerSeq
        vm.syncFromAppEvents(
            ambientMode = com.example.model.AmbientLightMode.NIGHT,
            isMusicPlaying = false,
            isAlarmWaking = true,
            weatherCondition = com.example.model.WeatherCondition.CLEAR_DAY,
            minuteOfDay = 7 * 60
        )
        assertEquals(com.example.ui.components.MiniAlmaStateMode.DESPERTANDO, vm.uiState.value.stateMode)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.DIA, vm.uiState.value.weatherMode)
        assertEquals(prevWakeSeq + 1, vm.uiState.value.wakeTriggerSeq)

        vm.completeWakeToIdle()
        assertEquals(com.example.ui.components.MiniAlmaStateMode.REPOSO, vm.uiState.value.stateMode)

        // Dance trigger -> bailando_disco (1) clears active weather (sunglasses/sun/rain) and restores after
        vm.setWeatherMode(com.example.ui.components.MiniAlmaWeatherMode.LLUVIA)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.LLUVIA, vm.uiState.value.weatherMode)

        val prevDanceSeq = vm.uiState.value.danceTriggerSeq
        vm.triggerDance()
        assertEquals(com.example.ui.components.MiniAlmaStateMode.BAILANDO_DISCO, vm.uiState.value.stateMode)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.NEUTRO, vm.uiState.value.effectiveWeatherMode)
        assertEquals(0, vm.uiState.value.weatherModeValue)
        assertEquals(prevDanceSeq + 1, vm.uiState.value.danceTriggerSeq)

        vm.stopDance()
        assertEquals(com.example.ui.components.MiniAlmaStateMode.REPOSO, vm.uiState.value.stateMode)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.DIA, vm.uiState.value.weatherMode)

        // Friendly labels must never expose raw technical enum strings or underscores
        vm.setRiveReady(true)
        com.example.ui.components.MiniAlmaStateMode.entries.forEach { mode ->
            val st = com.example.ui.components.MiniAlmaUiState(stateMode = mode, isRiveReady = true)
            assertFalse(st.badgeText.contains("_"))
            assertFalse(st.statusText.contains("_"))
            assertFalse(st.badgeText.equals("bailando_disco", ignoreCase = true))
            assertFalse(st.badgeText.equals("reposo", ignoreCase = true))
        }

        // QA override forces each state/weather and restores real snapshot on clear
        vm.syncFromAppEvents(
            ambientMode = com.example.model.AmbientLightMode.NORMAL,
            isMusicPlaying = false,
            isAlarmWaking = false,
            weatherCondition = com.example.model.WeatherCondition.RAIN,
            minuteOfDay = 13 * 60
        )
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.LLUVIA, vm.uiState.value.weatherMode)
        vm.setQaOverride(com.example.ui.components.MiniAlmaQaOverride.DIA)
        assertTrue(vm.uiState.value.isQaOverrideActive)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.DIA, vm.uiState.value.weatherMode)
        vm.setQaOverride(com.example.ui.components.MiniAlmaQaOverride.BAILANDO_DISCO)
        assertEquals(com.example.ui.components.MiniAlmaStateMode.BAILANDO_DISCO, vm.uiState.value.stateMode)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.NEUTRO, vm.uiState.value.effectiveWeatherMode)
        vm.clearQaOverride()
        assertFalse(vm.uiState.value.isQaOverrideActive)
        assertEquals(com.example.ui.components.MiniAlmaStateMode.REPOSO, vm.uiState.value.stateMode)
        assertEquals(com.example.ui.components.MiniAlmaWeatherMode.LLUVIA, vm.uiState.value.weatherMode)

        // Stale CLEAR_DAY weather outside daylight hours should stay NEUTRO
        assertEquals(
            com.example.ui.components.MiniAlmaWeatherMode.NEUTRO,
            com.example.ui.resolveMiniAlmaWeatherMode(com.example.model.WeatherCondition.CLEAR_DAY, 23 * 60)
        )
    }

    @Test
    fun dynamicSky_isClearlyBrighterAt1PmThanAtNight() {
        val (dayTop, dayMid, dayBottom) = com.example.ui.components.sampleSkyColors(13 * 60)
        val (nightTop, nightMid, nightBottom) = com.example.ui.components.sampleSkyColors(23 * 60)

        fun luminance(c: androidx.compose.ui.graphics.Color): Float =
            0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

        assertTrue(luminance(dayTop) > luminance(nightTop) + 0.2f)
        assertTrue(luminance(dayMid) > luminance(nightMid) + 0.28f)
        assertTrue(luminance(dayBottom) > luminance(nightBottom) + 0.4f)
        assertEquals(350L, com.example.ui.components.MiniAlmaRiveContract.RIVE_SPLASH_HIDE_MS)
        assertEquals(350L, com.example.ui.components.MiniAlmaRiveContract.GIF_MIN_DISPLAY_MS)
    }

    @Test
    fun trackSwipeGestureAxisLock_respectsTouchSlopAndBias() {
        val touchSlop = 16f
        // Below touch slop remains undecided
        assertEquals(
            com.example.ui.components.GestureAxisLock.UNDECIDED,
            com.example.ui.components.resolveGestureAxisLock(dx = 10f, dy = 8f, touchSlopPx = touchSlop)
        )
        // Clear horizontal drag locks horizontal (claimed by album art)
        assertEquals(
            com.example.ui.components.GestureAxisLock.HORIZONTAL,
            com.example.ui.components.resolveGestureAxisLock(dx = -28f, dy = 6f, touchSlopPx = touchSlop)
        )
        // Clear vertical drag locks vertical (passed through to Duo VerticalPager)
        assertEquals(
            com.example.ui.components.GestureAxisLock.VERTICAL,
            com.example.ui.components.resolveGestureAxisLock(dx = 6f, dy = -28f, touchSlopPx = touchSlop)
        )
        // Diagonal close to 45 deg breaks toward the dominant axis past touchSlop
        assertEquals(
            com.example.ui.components.GestureAxisLock.VERTICAL,
            com.example.ui.components.resolveGestureAxisLock(dx = 20f, dy = 22f, touchSlopPx = touchSlop)
        )
        assertEquals(
            com.example.ui.components.GestureAxisLock.HORIZONTAL,
            com.example.ui.components.resolveGestureAxisLock(dx = 20f, dy = 19f, touchSlopPx = touchSlop)
        )
    }

    @Test
    fun trackSwipeAction_mapsDirectionDistanceAndFlingThresholds() {
        val distThreshold = 100f
        val velThreshold = 900f
        val minDragForFling = 40f

        // Swipe left past distance threshold -> NEXT
        assertEquals(
            com.example.ui.components.TrackSwipeDirection.NEXT,
            com.example.ui.components.resolveTrackSwipeAction(
                totalDx = -120f,
                velocityX = -200f,
                distanceThresholdPx = distThreshold,
                velocityThresholdPx = velThreshold,
                minDragForFlingPx = minDragForFling
            )
        )
        // Swipe right past distance threshold -> PREVIOUS
        assertEquals(
            com.example.ui.components.TrackSwipeDirection.PREVIOUS,
            com.example.ui.components.resolveTrackSwipeAction(
                totalDx = 125f,
                velocityX = 150f,
                distanceThresholdPx = distThreshold,
                velocityThresholdPx = velThreshold,
                minDragForFlingPx = minDragForFling
            )
        )
        // Short slow drag -> NONE (springs back)
        assertEquals(
            com.example.ui.components.TrackSwipeDirection.NONE,
            com.example.ui.components.resolveTrackSwipeAction(
                totalDx = -55f,
                velocityX = -300f,
                distanceThresholdPx = distThreshold,
                velocityThresholdPx = velThreshold,
                minDragForFlingPx = minDragForFling
            )
        )
        // Medium fast fling -> NEXT / PREVIOUS
        assertEquals(
            com.example.ui.components.TrackSwipeDirection.NEXT,
            com.example.ui.components.resolveTrackSwipeAction(
                totalDx = -50f,
                velocityX = -1100f,
                distanceThresholdPx = distThreshold,
                velocityThresholdPx = velThreshold,
                minDragForFlingPx = minDragForFling
            )
        )
        assertEquals(
            com.example.ui.components.TrackSwipeDirection.PREVIOUS,
            com.example.ui.components.resolveTrackSwipeAction(
                totalDx = 50f,
                velocityX = 1100f,
                distanceThresholdPx = distThreshold,
                velocityThresholdPx = velThreshold,
                minDragForFlingPx = minDragForFling
            )
        )
        // Tiny drag with high velocity noise -> NONE
        assertEquals(
            com.example.ui.components.TrackSwipeDirection.NONE,
            com.example.ui.components.resolveTrackSwipeAction(
                totalDx = -20f,
                velocityX = -1500f,
                distanceThresholdPx = distThreshold,
                velocityThresholdPx = velThreshold,
                minDragForFlingPx = minDragForFling
            )
        )
    }

    @Test
    fun livingSkyHelpers_detectRainAndBrightDayProperly() {
        assertTrue(com.example.ui.components.isRainyCondition(com.example.model.WeatherCondition.RAIN))
        assertTrue(com.example.ui.components.isRainyCondition(com.example.model.WeatherCondition.STORM))
        assertFalse(com.example.ui.components.isRainyCondition(com.example.model.WeatherCondition.CLEAR_DAY))
        assertFalse(com.example.ui.components.isRainyCondition(com.example.model.WeatherCondition.CLOUDY))

        assertTrue(com.example.ui.components.isBrightDaySky(15 * 60 + 20, com.example.model.AmbientLightMode.NORMAL))
        assertFalse(com.example.ui.components.isBrightDaySky(15 * 60 + 20, com.example.model.AmbientLightMode.NIGHT))
        assertFalse(com.example.ui.components.isBrightDaySky(15 * 60 + 20, com.example.model.AmbientLightMode.SLEEP))
        assertFalse(com.example.ui.components.isBrightDaySky(23 * 60, com.example.model.AmbientLightMode.NORMAL))
    }

    @Test
    fun burnInShift_runsAlwaysWhenEnabledAndPausesCleanly() {
        val offsets = (0L..9L).map { tick ->
            com.example.ui.components.calculateBurnInOffset(
                minuteTick = tick,
                mode = com.example.model.BurnInMode.VERY_SOFT,
                isEngaged = true
            )
        }
        assertTrue(offsets.any { it.x != 0 || it.y != 0 })
        assertTrue(offsets.all { it.x in -2..2 && it.y in -2..2 })

        // Paused by user interaction -> zero offset
        val paused = com.example.ui.components.calculateBurnInOffset(
            minuteTick = 3L,
            mode = com.example.model.BurnInMode.VERY_SOFT,
            isEngaged = false
        )
        assertEquals(androidx.compose.ui.unit.IntOffset.Zero, paused)

        // OFF mode -> zero offset
        val off = com.example.ui.components.calculateBurnInOffset(
            minuteTick = 3L,
            mode = com.example.model.BurnInMode.OFF,
            isEngaged = true
        )
        assertEquals(androidx.compose.ui.unit.IntOffset.Zero, off)
    }

    @Test
    fun mediaQueueAndProbeModels_holdHonestDefaults() {
        val probe = com.example.model.MediaBrowserProbeResult()
        assertEquals("Sin probar", probe.status)
        assertEquals(null, probe.isAccepted)
        assertTrue(probe.sampleTitles.isEmpty())

        val item = com.example.model.MediaQueueItem(
            queueId = 42L,
            title = "Track A",
            artist = "Artist A",
            isActive = true
        )
        assertEquals(42L, item.queueId)
        assertTrue(item.isActive)
    }

    @Test
    fun flashlightMode_timeoutNoticesAndSnapshot_areValid() {
        assertEquals(5 * 60_000L, com.example.data.FLASHLIGHT_SAFETY_TIMEOUT_MS)
        assertNull(com.example.data.resolveFlashlightNotice(torchTurnedOn = true, ledTurnedOn = true))
        assertEquals(
            "Solo flash (tira LED no conectada)",
            com.example.data.resolveFlashlightNotice(torchTurnedOn = true, ledTurnedOn = false)
        )
        assertEquals(
            "Solo tira LED (flash no disponible)",
            com.example.data.resolveFlashlightNotice(torchTurnedOn = false, ledTurnedOn = true)
        )
        assertEquals(
            "Flash y tira LED no disponibles",
            com.example.data.resolveFlashlightNotice(torchTurnedOn = false, ledTurnedOn = false)
        )

        val snap = com.example.data.LedStateSnapshot(
            wasPowerOn = true,
            colorArgb = 0xFFFF9838.toInt(),
            brightness = 0.65f,
            activeEffect = LedEffectType.BREATHING,
            effectSpeed = LedEffectSpeed.LOW
        )
        assertTrue(snap.wasPowerOn)
        assertEquals(0xFFFF9838.toInt(), snap.colorArgb)
        assertEquals(0.65f, snap.brightness, 0.001f)
        assertEquals(LedEffectType.BREATHING, snap.activeEffect)
        assertEquals(LedEffectSpeed.LOW, snap.effectSpeed)
    }

    @Test
    fun musicHistoryHelpers_deduplicateSortAndFilterSampleTracks() {
        assertFalse(com.example.data.isRecordableTrack("Midnight City (Demo)", "M83", isSampleData = true))
        assertFalse(com.example.data.isRecordableTrack("Midnight City (Demo)", "M83", isSampleData = false))
        assertFalse(com.example.data.isRecordableTrack("Sin título", "Artista", isSampleData = false))
        assertFalse(com.example.data.isRecordableTrack("   ", "Artista", isSampleData = false))
        assertTrue(com.example.data.isRecordableTrack("Nights", "Frank Ocean", isSampleData = false))

        var list = com.example.data.recordTrackInHistory(
            existing = emptyList(),
            title = "Track One",
            artist = "Artist A",
            nowMs = 1_000L,
            artFileName = "art_1.jpg"
        )
        list = com.example.data.recordTrackInHistory(
            existing = list,
            title = "Track Two",
            artist = "Artist B",
            nowMs = 2_000L,
            artFileName = null
        )
        // Reproducir de nuevo Track One incrementa playCount y conserva su artFileName.
        list = com.example.data.recordTrackInHistory(
            existing = list,
            title = "  track   one ",
            artist = "artist a",
            nowMs = 3_000L,
            artFileName = null,
            incrementPlayCount = true
        )
        assertEquals(2, list.size)
        assertEquals("Track One", list[0].title)
        assertEquals(2, list[0].playCount)
        assertEquals("art_1.jpg", list[0].artFileName)

        // Actualizar solo carátula sin incrementar contador.
        list = com.example.data.recordTrackInHistory(
            existing = list,
            title = "Track Two",
            artist = "Artist B",
            nowMs = 4_000L,
            artFileName = "art_2.jpg",
            incrementPlayCount = false
        )
        val trackTwo = list.first { it.title == "Track Two" }
        assertEquals(1, trackTwo.playCount)
        assertEquals("art_2.jpg", trackTwo.artFileName)

        // Respetar tope máximo.
        val capped = (1..30).fold(emptyList<com.example.model.MusicHistoryEntry>()) { acc, i ->
            com.example.data.recordTrackInHistory(acc, "Song $i", "Artist $i", nowMs = i.toLong(), maxItems = 24)
        }
        assertEquals(24, capped.size)
        assertEquals("Song 30", capped.first().title)
    }

    @Test
    fun playFromSearchQuery_omitsPlaceholderArtistAndTrims() {
        assertEquals(
            "Nights Frank Ocean",
            com.example.data.buildPlayFromSearchQuery("  Nights ", " Frank Ocean  ")
        )
        assertEquals(
            "Solo Tema",
            com.example.data.buildPlayFromSearchQuery("Solo Tema", "Reproductor del sistema")
        )
        assertEquals(
            "Otro Tema",
            com.example.data.buildPlayFromSearchQuery("Otro Tema", "   ")
        )
    }

    @Test
    fun miniAlmaBootCoverConstants_arePositiveAndPreserveContract() {
        assertTrue(com.example.ui.components.MiniAlmaRiveContract.RIVE_BOOT_COVER_SEC >= 1.2f)
        assertTrue(com.example.ui.components.MiniAlmaRiveContract.RIVE_BOOT_FALLBACK_MAX_MS >= 1_800L)
        assertEquals("mini_alma_artboard", com.example.ui.components.MiniAlmaRiveContract.ARTBOARD_NAME)
        assertEquals("MiniAlma", com.example.ui.components.MiniAlmaRiveContract.STATE_MACHINE_NAME)
    }

    @Test
    fun accelPhysicalLandscape_andMotionThreshold_behaveAsDeclared() {
        assertTrue(com.example.service.isAccelPhysicalLandscape(ax = 9.5f, ay = 0.8f))
        assertTrue(com.example.service.isAccelPhysicalLandscape(ax = -8.2f, ay = 1.5f))
        assertFalse(com.example.service.isAccelPhysicalLandscape(ax = 0.5f, ay = 9.6f))
        assertFalse(com.example.service.isAccelPhysicalLandscape(ax = 4.0f, ay = 4.0f))

        assertFalse(com.example.service.isMotionDeltaSignificant(0.3f))
        assertFalse(com.example.service.isMotionDeltaSignificant(com.example.service.AUTO_DOCK_MOTION_DELTA_THRESHOLD))
        assertTrue(com.example.service.isMotionDeltaSignificant(com.example.service.AUTO_DOCK_MOTION_DELTA_THRESHOLD + 0.2f))
    }

    @Test
    fun resolveAutoDockBlockReason_reportsExactBlockingCondition() {
        assertTrue(
            com.example.service.resolveAutoDockBlockReason(
                isServiceRunning = false,
                autoDockEnabled = true,
                skippedAutoDock = false,
                isCharging = true,
                isNightstandActive = false,
                isActivityVisible = false,
                isSystemLandscape = true,
                isPhysicalLandscape = true,
                hasAccelSample = true,
                isStill = true,
                isDeviceLocked = false,
                canDrawOverlays = true,
                canUseFullScreenIntent = true,
                pendingSeconds = null
            ).contains("servicio monitor detenido")
        )
        assertTrue(
            com.example.service.resolveAutoDockBlockReason(
                isServiceRunning = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                isCharging = true,
                isNightstandActive = false,
                isActivityVisible = true,
                isSystemLandscape = true,
                isPhysicalLandscape = true,
                hasAccelSample = true,
                isStill = true,
                isDeviceLocked = false,
                canDrawOverlays = true,
                canUseFullScreenIntent = true,
                pendingSeconds = null
            ).contains("Ajustes visible")
        )
        assertTrue(
            com.example.service.resolveAutoDockBlockReason(
                isServiceRunning = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                isCharging = true,
                isNightstandActive = false,
                isActivityVisible = false,
                isSystemLandscape = true,
                isPhysicalLandscape = true,
                hasAccelSample = true,
                isStill = false,
                isDeviceLocked = false,
                canDrawOverlays = true,
                canUseFullScreenIntent = true,
                pendingSeconds = null
            ).contains("movimiento")
        )
        assertTrue(
            com.example.service.resolveAutoDockBlockReason(
                isServiceRunning = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                isCharging = true,
                isNightstandActive = false,
                isActivityVisible = false,
                isSystemLandscape = true,
                isPhysicalLandscape = true,
                hasAccelSample = true,
                isStill = true,
                isDeviceLocked = true,
                canDrawOverlays = true,
                canUseFullScreenIntent = false,
                pendingSeconds = null
            ).contains("fullScreenIntent")
        )
        assertEquals(
            "Listo — abriendo en 2s…",
            com.example.service.resolveAutoDockBlockReason(
                isServiceRunning = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                isCharging = true,
                isNightstandActive = false,
                isActivityVisible = false,
                isSystemLandscape = true,
                isPhysicalLandscape = true,
                hasAccelSample = true,
                isStill = true,
                isDeviceLocked = false,
                canDrawOverlays = true,
                canUseFullScreenIntent = true,
                pendingSeconds = 2
            )
        )
    }

    @Test
    fun shouldPromptFullScreenIntent_triggersOnlyOnAndroid14PlusWhenMissing() {
        assertFalse(
            com.example.service.shouldPromptFullScreenIntent(
                sdkInt = 33,
                isSetupCompleted = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                hasFullScreenIntentPermission = false
            )
        )
        assertTrue(
            com.example.service.shouldPromptFullScreenIntent(
                sdkInt = 34,
                isSetupCompleted = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                hasFullScreenIntentPermission = false
            )
        )
        assertFalse(
            com.example.service.shouldPromptFullScreenIntent(
                sdkInt = 34,
                isSetupCompleted = true,
                autoDockEnabled = true,
                skippedAutoDock = false,
                hasFullScreenIntentPermission = true
            )
        )
        assertFalse(
            com.example.service.shouldPromptFullScreenIntent(
                sdkInt = 34,
                isSetupCompleted = true,
                autoDockEnabled = false,
                skippedAutoDock = false,
                hasFullScreenIntentPermission = false
            )
        )
    }
}
