package com.example.ui.nightstand

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BurnInMode
import com.example.model.DuoCardType
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import com.example.model.LyricsState
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.NightstandPage
import com.example.model.WeatherData
import com.example.ui.components.AmbientLightOverlay
import com.example.ui.components.AntiBurnInOverlay
import com.example.ui.components.DynamicSkyBackground
import com.example.ui.components.calculateBurnInOffset
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroNightRed

@Composable
fun NightstandShell(
    formattedTime: String,
    formattedDate: String,
    minuteOfDay: Int,
    minuteTick: Long,
    burnInMode: BurnInMode,
    ambientMode: AmbientLightMode,
    activeDuoCard: DuoCardType,
    weather: WeatherData,
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    ledSecondaryColorArgb: Int,
    ledBrightness: Float,
    ledTimerRemainingSec: Int?,
    activeLedEffect: LedEffectType,
    ledEffectSpeed: LedEffectSpeed,
    sleepTimerRemainingSec: Int?,
    bleConnectionState: BleConnectionState,
    bleConnectedName: String?,
    bleDiscoveredDevices: List<BleDiscoveredDevice>,
    bleLastError: String?,
    hasBlePermissions: Boolean,
    requiredBlePermissions: Array<String>,
    onUserInteraction: () -> Unit,
    onWakeFromSleep: () -> Unit,
    onOpenSetupLongPress: () -> Unit,
    onSelectDuoCard: (DuoCardType) -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onToggleLyricsView: () -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onChangeLedColorAndBrightness: (Int, Float) -> Unit,
    onSelectLedSecondaryColor: (Int) -> Unit,
    onSelectLedTimer: (Int?) -> Unit,
    onStartLedEffect: (LedEffectType) -> Unit,
    onStopLedEffect: () -> Unit,
    onSelectLedEffectSpeed: (LedEffectSpeed) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onScanBle: () -> Unit,
    onDisconnectBle: () -> Unit,
    onConnectBleDevice: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = NightstandPage.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
    val burnInOffset = calculateBurnInOffset(minuteTick, burnInMode)

    LaunchedEffect(pagerState.currentPage) {
        onUserInteraction()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(ambientMode) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (ambientMode != AmbientLightMode.SLEEP && event.changes.any { it.pressed }) {
                            onUserInteraction()
                        }
                    }
                }
            }
    ) {
        // 1. Dynamic time-of-day sky canvas
        DynamicSkyBackground(
            minuteOfDay = minuteOfDay,
            ambientMode = ambientMode
        )

        // 2. Main 4-screen horizontal pager with subtle minute-based anti-burn-in offset
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .offset { burnInOffset }
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("nightstand_pager")
            ) { pageIndex ->
                when (pages[pageIndex]) {
                    NightstandPage.DUO -> DuoScreen(
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        activeCard = activeDuoCard,
                        ambientMode = ambientMode,
                        weather = weather,
                        music = music,
                        lyricsState = lyricsState,
                        showLyricsView = showLyricsView,
                        nextAlarm = nextAlarm,
                        isLedOn = isLedOn,
                        ledColorArgb = ledColorArgb,
                        activeLedEffect = activeLedEffect,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        onSelectCard = onSelectDuoCard,
                        onToggleMusicPlayPause = onToggleMusicPlayPause,
                        onPreviousTrack = onPreviousTrack,
                        onNextTrack = onNextTrack,
                        onToggleLyricsView = onToggleLyricsView,
                        onOpenClockApp = onOpenClockApp,
                        onToggleLedPower = onToggleLedPower,
                        onSelectSleepTimer = onSelectSleepTimer,
                        onOpenSetup = onOpenSetupLongPress
                    )

                    NightstandPage.MUSIC -> MusicScreen(
                        music = music,
                        lyricsState = lyricsState,
                        showLyricsView = showLyricsView,
                        ambientMode = ambientMode,
                        onToggleLyricsView = onToggleLyricsView,
                        onPrevious = onPreviousTrack,
                        onTogglePlayPause = onToggleMusicPlayPause,
                        onNext = onNextTrack
                    )

                    NightstandPage.CLOCK -> ClockScreen(
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        ambientMode = ambientMode,
                        onOpenSetup = onOpenSetupLongPress
                    )

                    NightstandPage.LIGHTS -> LightsScreen(
                        ambientMode = ambientMode,
                        isLedOn = isLedOn,
                        selectedColorArgb = ledColorArgb,
                        secondaryColorArgb = ledSecondaryColorArgb,
                        brightness = ledBrightness,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        activeEffect = activeLedEffect,
                        effectSpeed = ledEffectSpeed,
                        connectionState = bleConnectionState,
                        connectedName = bleConnectedName,
                        discoveredDevices = bleDiscoveredDevices,
                        lastError = bleLastError,
                        hasBlePermissions = hasBlePermissions,
                        requiredBlePermissions = requiredBlePermissions,
                        onScanOrReconnect = onScanBle,
                        onDisconnect = onDisconnectBle,
                        onConnectDevice = onConnectBleDevice,
                        onTogglePower = onToggleLedPower,
                        onChangeColorAndBrightness = onChangeLedColorAndBrightness,
                        onSelectSecondaryColor = onSelectLedSecondaryColor,
                        onSelectTimerMinutes = onSelectLedTimer,
                        onStartEffect = onStartLedEffect,
                        onStopEffect = onStopLedEffect,
                        onSelectEffectSpeed = onSelectLedEffectSpeed
                    )
                }
            }

            // Minimal dim page dots at bottom center
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pages.forEachIndexed { idx, _ ->
                    val selected = pagerState.currentPage == idx
                    val dotColor = when {
                        ambientMode == AmbientLightMode.NIGHT && selected -> BuroNightRed.copy(alpha = 0.75f)
                        ambientMode == AmbientLightMode.NIGHT -> BuroNightRed.copy(alpha = 0.2f)
                        selected -> BuroAmber.copy(alpha = 0.75f)
                        else -> Color.White.copy(alpha = 0.18f)
                    }
                    Box(
                        modifier = Modifier
                            .size(if (selected) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }

            // Discreet corner gear button (visible yet low-contrast so it never distracts at night)
            val gearTint = if (ambientMode == AmbientLightMode.NIGHT) {
                BuroNightRed.copy(alpha = 0.30f)
            } else {
                Color.White.copy(alpha = 0.28f)
            }
            IconButton(
                onClick = onOpenSetupLongPress,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 4.dp)
                    .size(48.dp)
                    .testTag("open_setup_gear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Abrir configuración",
                    tint = gearTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 3. Soft 1-2px checkerboard anti-burn-in overlay (updated once per minute)
        AntiBurnInOverlay(
            minuteTick = minuteTick,
            mode = burnInMode
        )

        // 4. Night red tint & Sleep 0-brightness first-tap wake curtain
        AmbientLightOverlay(
            ambientMode = ambientMode,
            onWakeFromSleep = onWakeFromSleep
        )
    }
}
