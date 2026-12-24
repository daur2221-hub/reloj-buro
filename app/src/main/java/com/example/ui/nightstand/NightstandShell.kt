package com.example.ui.nightstand

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OtaStatus
import com.example.data.RemoteVersionInfo
import com.example.model.AmbientLightMode
import com.example.model.BatteryStatus
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BuroSettings
import com.example.model.CinemaTone
import com.example.model.DuoCardType
import com.example.model.GeneralTimerState
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import com.example.model.LyricsState
import android.graphics.Bitmap
import com.example.model.MediaQueueItem
import com.example.model.MusicHistoryEntry
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.NightstandPage
import com.example.model.WeatherData
import com.example.ui.components.AmbientLightOverlay
import com.example.ui.components.AntiBurnInOverlay
import com.example.ui.components.CameraIslandOverlay
import com.example.ui.components.DynamicSkyBackground
import com.example.ui.components.FullScreenIntentAlertBanner
import com.example.ui.components.OtaPushBanner
import com.example.ui.components.calculateBurnInOffset
import com.example.ui.components.deriveMusicAccentColor
import com.example.ui.components.shouldShowOtaPushBanner
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroNightRed
import kotlinx.coroutines.launch

@Composable
fun NightstandShell(
    formattedTime: String,
    formattedDate: String,
    minuteOfDay: Int,
    minuteTick: Long,
    settings: BuroSettings,
    ambientMode: AmbientLightMode,
    isTemporarilyBright: Boolean,
    isAntiBurnInEngaged: Boolean = false,
    isBurnInShiftPaused: Boolean = false,
    burnInTestVisible: Boolean,
    activeDuoCard: DuoCardType,
    weather: WeatherData,
    music: MusicTrackState,
    musicHistory: List<MusicHistoryEntry> = emptyList(),
    musicHistoryArt: Map<String, Bitmap> = emptyMap(),
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    showQueueView: Boolean = false,
    showGridView: Boolean = false,
    gridStatusMessage: String? = null,
    queueItems: List<MediaQueueItem> = emptyList(),
    queueStatusMessage: String = "La app de música no comparte su cola",
    musicLaunchError: String?,
    mediaVolume: Float,
    nextAlarm: NextAlarmInfo,
    batteryStatus: BatteryStatus,
    generalTimer: GeneralTimerState,
    isLedOn: Boolean,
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
    hasRecordAudioPermission: Boolean,
    musicReactorStatus: String,
    musicBeatCount: Int = 0,
    otaStatus: OtaStatus,
    dismissedOtaVersionCode: Int?,
    onRefreshPermissions: () -> Unit,
    onUserInteraction: () -> Unit,
    onWakeFromSleep: () -> Unit,
    onOpenSettings: () -> Unit,
    isFlashlightOn: Boolean = false,
    flashlightNotice: String? = null,
    onToggleFlashlight: () -> Unit = {},
    onOpenOtaSettings: () -> Unit,
    showFullScreenIntentPrompt: Boolean = false,
    onOpenFullScreenIntentSettings: () -> Unit = {},
    onDismissFullScreenIntentPrompt: () -> Unit = {},
    onDirectOtaUpdate: (RemoteVersionInfo) -> Unit = {},
    onDismissOtaBanner: (Int) -> Unit,
    onSelectDuoCard: (DuoCardType) -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onToggleLyricsView: () -> Unit,
    onToggleQueueView: () -> Unit = {},
    onToggleGridView: () -> Unit = {},
    onPlayHistoryEntry: (MusicHistoryEntry) -> Unit = {},
    onSkipToQueueItem: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit,
    onSetMediaVolume: (Float) -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onChangeLedColorAndBrightness: (Int, Float, Boolean) -> Unit,
    onSelectLedSecondaryColor: (Int) -> Unit,
    onSelectLedTimer: (Int?) -> Unit,
    onStartLedEffect: (LedEffectType) -> Unit,
    onStopLedEffect: () -> Unit,
    onSelectLedEffectSpeed: (LedEffectSpeed) -> Unit,
    onUpdateCinemaConfig: (CinemaTone, Float) -> Unit = { _, _ -> },
    onUpdateMusicLightConfig: (MusicLightPalette, MusicLightStyle, Float) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onSetGeneralTimerMinutes: (Int) -> Unit,
    onStartOrResumeGeneralTimer: () -> Unit,
    onPauseGeneralTimer: () -> Unit,
    onCancelGeneralTimer: () -> Unit,
    onDismissGeneralTimerFinish: () -> Unit,
    onScanBle: () -> Unit,
    onDisconnectBle: () -> Unit,
    onConnectBleDevice: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = NightstandPage.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val burnInOffset = calculateBurnInOffset(
        minuteTick = minuteTick,
        mode = settings.burnInMode,
        isEngaged = settings.burnInMode != com.example.model.BurnInMode.OFF &&
            (!isBurnInShiftPaused || burnInTestVisible)
    )

    val onLightsPage = pagerState.currentPage == NightstandPage.LIGHTS.ordinal
    val suppressRedTint = isTemporarilyBright || onLightsPage
    val effectiveUiAmbient = if (ambientMode == AmbientLightMode.NIGHT && suppressRedTint) {
        AmbientLightMode.NORMAL
    } else {
        ambientMode
    }
    val islandMusicAccent = remember(music.albumArt, effectiveUiAmbient) {
        deriveMusicAccentColor(music.albumArt, effectiveUiAmbient)
    }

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
        // 1. Dynamic time-of-day living sky canvas
        DynamicSkyBackground(
            minuteOfDay = minuteOfDay,
            ambientMode = effectiveUiAmbient,
            weatherCondition = weather.condition
        )

        // 2. Main 4-screen horizontal pager kept alive so Duo/Mini Alma doesn't restart RiveCLIBootUp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .offset { burnInOffset }
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = (pages.size - 1).coerceAtLeast(1),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("nightstand_pager")
            ) { pageIndex ->
                when (pages[pageIndex]) {
                    NightstandPage.DUO -> DuoScreen(
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        clockSize = settings.clockSize,
                        clockFontStyle = settings.clockFontStyle,
                        clockFontWeight = settings.clockFontWeight,
                        clockColorPreset = settings.clockColorPreset,
                        clockCustomLabel = settings.clockCustomLabel,
                        clockShowDate = settings.clockShowDate,
                        activeCard = activeDuoCard,
                        ambientMode = effectiveUiAmbient,
                        minuteOfDay = minuteOfDay,
                        musicBeatCount = musicBeatCount,
                        weather = weather,
                        music = music,
                        lyricsState = lyricsState,
                        showLyricsView = showLyricsView,
                        showQueueView = showQueueView,
                        queueItems = queueItems,
                        queueStatusMessage = queueStatusMessage,
                        musicLaunchError = musicLaunchError,
                        mediaVolume = mediaVolume,
                        nextAlarm = nextAlarm,
                        isLedOn = isLedOn,
                        ledColorArgb = settings.ledColorArgb,
                        ledBrightness = settings.ledBrightness,
                        activeLedEffect = activeLedEffect,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        generalTimer = generalTimer,
                        onSelectCard = onSelectDuoCard,
                        onToggleMusicPlayPause = onToggleMusicPlayPause,
                        onPreviousTrack = onPreviousTrack,
                        onNextTrack = onNextTrack,
                        onToggleLyricsView = onToggleLyricsView,
                        onToggleQueueView = onToggleQueueView,
                        onSkipToQueueItem = onSkipToQueueItem,
                        onOpenMusicApp = onOpenMusicApp,
                        onSetMediaVolume = onSetMediaVolume,
                        onOpenClockApp = onOpenClockApp,
                        onToggleLedPower = onToggleLedPower,
                        onChangeLedColorAndBrightness = onChangeLedColorAndBrightness,
                        onSelectLedTimer = onSelectLedTimer,
                        onSelectSleepTimer = onSelectSleepTimer,
                        onSetGeneralTimerMinutes = onSetGeneralTimerMinutes,
                        onStartOrResumeGeneralTimer = onStartOrResumeGeneralTimer,
                        onPauseGeneralTimer = onPauseGeneralTimer,
                        onCancelGeneralTimer = onCancelGeneralTimer
                    )

                    NightstandPage.MUSIC -> MusicScreen(
                        music = music,
                        musicHistory = musicHistory,
                        musicHistoryArt = musicHistoryArt,
                        lyricsState = lyricsState,
                        showLyricsView = showLyricsView,
                        showQueueView = showQueueView,
                        showGridView = showGridView,
                        gridStatusMessage = gridStatusMessage,
                        queueItems = queueItems,
                        queueStatusMessage = queueStatusMessage,
                        musicLaunchError = musicLaunchError,
                        mediaVolume = mediaVolume,
                        ambientMode = effectiveUiAmbient,
                        onToggleLyricsView = onToggleLyricsView,
                        onToggleQueueView = onToggleQueueView,
                        onToggleGridView = onToggleGridView,
                        onPlayHistoryEntry = onPlayHistoryEntry,
                        onSkipToQueueItem = onSkipToQueueItem,
                        onOpenMusicApp = onOpenMusicApp,
                        onPrevious = onPreviousTrack,
                        onTogglePlayPause = onToggleMusicPlayPause,
                        onNext = onNextTrack,
                        onSetMediaVolume = onSetMediaVolume
                    )

                    NightstandPage.CLOCK -> ClockScreen(
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        ambientMode = effectiveUiAmbient,
                        minuteOfDay = minuteOfDay,
                        showDate = settings.clockShowDate,
                        showAlarm = settings.clockShowAlarm,
                        showMiniWeather = settings.clockShowMiniWeather,
                        showBattery = settings.clockShowBattery,
                        clockSize = settings.clockSize,
                        clockFontStyle = settings.clockFontStyle,
                        clockFontWeight = settings.clockFontWeight,
                        clockColorPreset = settings.clockColorPreset,
                        clockCustomLabel = settings.clockCustomLabel,
                        cameraIslandMode = settings.cameraIslandMode,
                        nextAlarm = nextAlarm,
                        weather = weather,
                        batteryStatus = batteryStatus,
                        generalTimer = generalTimer,
                        onOpenClockApp = onOpenClockApp,
                        onOpenTimerCard = {
                            onSelectDuoCard(DuoCardType.GENERAL_TIMER)
                            scope.launch { pagerState.animateScrollToPage(NightstandPage.DUO.ordinal) }
                        },
                        onDismissFinishedTimer = onDismissGeneralTimerFinish
                    )

                    NightstandPage.LIGHTS -> LightsScreen(
                        isLedOn = isLedOn,
                        selectedColorArgb = settings.ledColorArgb,
                        secondaryColorArgb = settings.ledSecondaryColorArgb,
                        brightness = settings.ledBrightness,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        activeEffect = activeLedEffect,
                        effectSpeed = ledEffectSpeed,
                        cinemaTone = settings.cinemaTone,
                        cinemaBrightness = settings.cinemaBrightness,
                        connectionState = bleConnectionState,
                        connectedName = bleConnectedName,
                        discoveredDevices = bleDiscoveredDevices,
                        lastError = bleLastError,
                        hasBlePermissions = hasBlePermissions,
                        requiredBlePermissions = requiredBlePermissions,
                        hasRecordAudioPermission = hasRecordAudioPermission,
                        musicReactorStatus = musicReactorStatus,
                        musicLightPalette = settings.musicLightPalette,
                        musicLightStyle = settings.musicLightStyle,
                        musicLightSensitivity = settings.musicLightSensitivity,
                        onRefreshPermissions = onRefreshPermissions,
                        onScanOrReconnect = onScanBle,
                        onDisconnect = onDisconnectBle,
                        onConnectDevice = onConnectBleDevice,
                        onTogglePower = onToggleLedPower,
                        onChangeColorAndBrightness = onChangeLedColorAndBrightness,
                        onSelectSecondaryColor = onSelectLedSecondaryColor,
                        onSelectTimerMinutes = onSelectLedTimer,
                        onStartEffect = onStartLedEffect,
                        onStopEffect = onStopLedEffect,
                        onSelectEffectSpeed = onSelectLedEffectSpeed,
                        onUpdateCinemaConfig = onUpdateCinemaConfig,
                        onUpdateMusicLightConfig = onUpdateMusicLightConfig
                    )
                }
            }

            // Page indicator dots with subtle dark translucent pill for bright-sky contrast
            val dotsPillBg = if (effectiveUiAmbient == AmbientLightMode.NIGHT) {
                Color(0x88140202)
            } else {
                Color(0xB8080C14)
            }
            val dotsPillBorder = if (effectiveUiAmbient == AmbientLightMode.NIGHT) {
                BuroNightRed.copy(alpha = 0.22f)
            } else {
                Color.White.copy(alpha = 0.14f)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(dotsPillBg)
                    .border(1.dp, dotsPillBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                pages.forEachIndexed { idx, _ ->
                    val selected = pagerState.currentPage == idx
                    val dotColor = when {
                        effectiveUiAmbient == AmbientLightMode.NIGHT && selected -> BuroNightRed.copy(alpha = 0.85f)
                        effectiveUiAmbient == AmbientLightMode.NIGHT -> BuroNightRed.copy(alpha = 0.28f)
                        selected -> BuroAmber
                        else -> Color.White.copy(alpha = 0.42f)
                    }
                    Box(
                        modifier = Modifier
                            .size(if (selected) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }

            // Corner gear button with subtle circular backing so it stays readable over bright daytime sky
            val gearBg = if (effectiveUiAmbient == AmbientLightMode.NIGHT) {
                Color(0x6E140202)
            } else {
                Color(0x9E080C14)
            }
            val gearBorder = if (effectiveUiAmbient == AmbientLightMode.NIGHT) {
                BuroNightRed.copy(alpha = 0.20f)
            } else {
                Color.White.copy(alpha = 0.14f)
            }
            val gearTint = if (effectiveUiAmbient == AmbientLightMode.NIGHT) {
                BuroNightRed.copy(alpha = 0.55f)
            } else {
                Color.White.copy(alpha = 0.80f)
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 4.dp)
                    .size(48.dp)
                    .testTag("open_setup_gear_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(gearBg)
                        .border(1.dp, gearBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Abrir configuración",
                        tint = gearTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Corner flashlight button mirroring settings gear (camera flash + BJ_LED_M white)
            val flashBg = when {
                isFlashlightOn && effectiveUiAmbient == AmbientLightMode.NIGHT -> BuroNightRed.copy(alpha = 0.28f)
                isFlashlightOn -> BuroAmber.copy(alpha = 0.28f)
                else -> gearBg
            }
            val flashBorder = when {
                isFlashlightOn && effectiveUiAmbient == AmbientLightMode.NIGHT -> BuroNightRed.copy(alpha = 0.72f)
                isFlashlightOn -> BuroAmber.copy(alpha = 0.85f)
                else -> gearBorder
            }
            val flashTint = when {
                isFlashlightOn && effectiveUiAmbient == AmbientLightMode.NIGHT -> BuroNightRed
                isFlashlightOn -> BuroAmber
                else -> gearTint
            }
            IconButton(
                onClick = onToggleFlashlight,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp, top = 4.dp)
                    .size(48.dp)
                    .testTag("flashlight_toggle_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(flashBg)
                        .border(1.dp, flashBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFlashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = if (isFlashlightOn) "Apagar linterna" else "Encender linterna",
                        tint = flashTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (flashlightNotice != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp, start = 20.dp, end = 20.dp)
                        .clip(RoundedCornerShape(50))
                        .background(gearBg)
                        .border(1.dp, flashBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("flashlight_notice_pill")
                ) {
                    Text(
                        text = flashlightNotice,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (effectiveUiAmbient == AmbientLightMode.NIGHT) BuroNightRed else Color.White.copy(alpha = 0.92f),
                        maxLines = 1
                    )
                }
            }
        }

        val isOtaBannerVisible = shouldShowOtaPushBanner(otaStatus, ambientMode, dismissedOtaVersionCode)
        val isPermissionBannerVisible = showFullScreenIntentPrompt && ambientMode != AmbientLightMode.SLEEP

        // 3. Centered discreet top pill (hidden cleanly while OTA or permission banner is visible)
        if (!isOtaBannerVisible && !isPermissionBannerVisible) {
            CameraIslandOverlay(
                mode = settings.cameraIslandMode,
                ambientMode = effectiveUiAmbient,
                currentPage = pages[pagerState.currentPage],
                activeDuoCard = activeDuoCard,
                clockShowBattery = settings.clockShowBattery,
                generalTimer = generalTimer,
                music = music,
                musicAccent = islandMusicAccent,
                batteryStatus = batteryStatus,
                onPreviousTrack = onPreviousTrack,
                onTogglePlayPause = onToggleMusicPlayPause,
                onNextTrack = onNextTrack,
                onUserInteraction = onUserInteraction,
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        // 3a. Proactive alert if Android revoked fullScreenIntent after an APK update
        if (isPermissionBannerVisible) {
            FullScreenIntentAlertBanner(
                ambientMode = effectiveUiAmbient,
                onOpenSettings = onOpenFullScreenIntentSettings,
                onDismiss = onDismissFullScreenIntentPrompt,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 56.dp, vertical = 10.dp)
            )
        } else {
            // 3b. Discreet slide-down OTA push notification banner
            OtaPushBanner(
                otaStatus = otaStatus,
                ambientMode = effectiveUiAmbient,
                dismissedVersionCode = dismissedOtaVersionCode,
                onUpdateNow = onDirectOtaUpdate,
                onOpenOtaUpdate = onOpenOtaSettings,
                onDismiss = onDismissOtaBanner,
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        // 4. Soft 1-2px checkerboard anti-burn-in overlay (or 5s visible check pattern)
        AntiBurnInOverlay(
            minuteTick = minuteTick,
            mode = settings.burnInMode,
            isEngaged = isAntiBurnInEngaged,
            testHighVisibility = burnInTestVisible
        )

        // 5. Night red tint (suppressed temporarily on tap or Lights screen) & Sleep wake curtain
        AmbientLightOverlay(
            ambientMode = ambientMode,
            isTemporarilyBright = isTemporarilyBright,
            suppressRedTint = onLightsPage,
            onWakeFromSleep = onWakeFromSleep
        )
    }
}
