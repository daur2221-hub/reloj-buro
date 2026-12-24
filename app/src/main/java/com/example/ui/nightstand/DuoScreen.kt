package com.example.ui.nightstand

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.ClockSizeOption
import com.example.model.DuoCardType
import com.example.model.GeneralTimerState
import com.example.model.LedEffectType
import com.example.model.LyricsState
import com.example.model.MediaQueueItem
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import androidx.compose.material.icons.rounded.Face
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MiniAlmaViewModel
import com.example.ui.components.EqWaveform
import com.example.ui.components.InstagramLyricsView
import com.example.ui.components.MiniAlmaAvatar
import com.example.ui.components.MiniAlmaStateMode
import com.example.ui.components.TrackSwipeBox
import com.example.ui.components.deriveMusicAccentColor
import com.example.ui.components.formatDurationPair
import com.example.ui.components.isBrightDaySky
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroCardScrim
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroObsidian
import com.example.ui.theme.BuroSurfaceElevated
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import kotlin.math.roundToInt

@Composable
fun DuoScreen(
    formattedTime: String,
    formattedDate: String,
    clockSize: ClockSizeOption = ClockSizeOption.STANDARD,
    clockFontStyle: ClockFontStyle = ClockFontStyle.OUTFIT,
    clockFontWeight: ClockFontWeightOption = ClockFontWeightOption.MEDIUM,
    clockColorPreset: ClockColorPreset = ClockColorPreset.IVORY,
    clockCustomLabel: String = "",
    clockShowDate: Boolean = true,
    activeCard: DuoCardType,
    ambientMode: AmbientLightMode,
    minuteOfDay: Int = 12 * 60,
    musicBeatCount: Int = 0,
    weather: WeatherData,
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    showQueueView: Boolean = false,
    queueItems: List<MediaQueueItem> = emptyList(),
    queueStatusMessage: String = "La app de música no comparte su cola",
    musicLaunchError: String?,
    mediaVolume: Float,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    ledBrightness: Float,
    activeLedEffect: LedEffectType,
    ledTimerRemainingSec: Int?,
    sleepTimerRemainingSec: Int?,
    generalTimer: GeneralTimerState,
    onSelectCard: (DuoCardType) -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleLyricsView: () -> Unit,
    onToggleQueueView: () -> Unit = {},
    onSkipToQueueItem: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit,
    onSetMediaVolume: (Float) -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onChangeLedColorAndBrightness: (Int, Float, Boolean) -> Unit,
    onSelectLedTimer: (Int?) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onSetGeneralTimerMinutes: (Int) -> Unit,
    onStartOrResumeGeneralTimer: () -> Unit,
    onPauseGeneralTimer: () -> Unit,
    onCancelGeneralTimer: () -> Unit,
    onHorizontalLockChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cards = DuoCardType.entries
    val initialIndex = cards.indexOf(activeCard).coerceAtLeast(0)
    val verticalPagerState = rememberPagerState(initialPage = initialIndex, pageCount = { cards.size })

    LaunchedEffect(verticalPagerState.currentPage) {
        val current = cards[verticalPagerState.currentPage]
        if (current != activeCard) {
            onSelectCard(current)
        }
    }

    LaunchedEffect(activeCard) {
        val target = cards.indexOf(activeCard)
        if (target >= 0 && target != verticalPagerState.currentPage) {
            verticalPagerState.animateScrollToPage(target)
        }
    }

    val isNight = ambientMode == AmbientLightMode.NIGHT
    val brightSky = isBrightDaySky(minuteOfDay, ambientMode)
    val primaryText = if (isNight) BuroNightRed else BuroIvory
    val clockColor = resolveClockTextColor(clockColorPreset, ambientMode)
    val clockFamily = resolveClockFontFamily(clockFontStyle)
    val clockWeight = resolveClockFontWeight(clockFontWeight)
    val monoScale = if (clockFontStyle == ClockFontStyle.JETBRAINS_MONO) 0.86f else 1f
    val secondaryText = if (isNight) BuroNightRed.copy(alpha = 0.65f) else BuroMuted
    val warmAccent = if (isNight) BuroNightRed else BuroAmber
    val chipBg = when {
        isNight -> Color(0x9E140202)
        brightSky -> Color(0xCE080C14)
        else -> Color(0xB8080D16)
    }
    val chipBorder = when {
        isNight -> BuroNightRed.copy(alpha = 0.34f)
        brightSky -> Color.White.copy(alpha = 0.24f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val pillTextColor = if (isNight) BuroNightRed.copy(alpha = 0.90f) else BuroIvory
    val timeShadow = if (brightSky) {
        Shadow(
            color = Color(0x70040914),
            offset = Offset(0f, 4f),
            blurRadius = 18f
        )
    } else {
        null
    }
    val musicAccent = remember(music.albumArt, ambientMode) {
        deriveMusicAccentColor(music.albumArt, ambientMode)
    }
    val cardBg = if (isNight) Color(0x99120202) else BuroCardScrim
    val cardBorder = if (isNight) BuroNightRed.copy(alpha = 0.25f) else BuroCardBorder
    val miniAlmaViewModel: MiniAlmaViewModel = viewModel()
    val miniAlmaState by miniAlmaViewModel.uiState.collectAsStateWithLifecycle()
    val almaDiscoBackdrop by animateColorAsState(
        targetValue = if (miniAlmaState.stateMode == MiniAlmaStateMode.BAILANDO_DISCO) {
            Color(0xDB070712)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 360),
        label = "duo_alma_disco_backdrop"
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isWide = maxWidth >= 500.dp
        val duoTimeSp = (104f * clockSize.scaleFactor * monoScale).coerceIn(72f, 122f).sp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 32.dp, end = 18.dp, top = 50.dp, bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Left: Centered digital clock + optional label + date
                Column(
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenClockApp)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("duo_clock_tap")
                    ) {
                        if (clockCustomLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = chipBg,
                                border = BorderStroke(1.dp, chipBorder),
                                modifier = Modifier.testTag("duo_clock_custom_label")
                            ) {
                                Text(
                                    text = clockCustomLabel.trim(),
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.2.sp,
                                    color = warmAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Text(
                            text = formattedTime,
                            style = TextStyle(
                                fontFamily = clockFamily,
                                fontWeight = clockWeight,
                                fontSize = duoTimeSp,
                                lineHeight = duoTimeSp,
                                letterSpacing = (-3).sp,
                                fontFeatureSettings = "tnum",
                                shadow = timeShadow
                            ),
                            color = clockColor,
                            maxLines = 1,
                            modifier = Modifier.testTag("duo_clock_time")
                        )
                        if (clockShowDate) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = chipBg,
                                border = BorderStroke(1.dp, chipBorder),
                                modifier = Modifier.testTag("duo_clock_date")
                            ) {
                                Text(
                                    text = formattedDate,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (18f * clockSize.scaleFactor).coerceIn(16f, 22f).sp,
                                    letterSpacing = 0.2.sp,
                                    color = pillTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if ((generalTimer.isRunning || generalTimer.isFinished) &&
                        activeCard != DuoCardType.GENERAL_TIMER
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            onClick = { onSelectCard(DuoCardType.GENERAL_TIMER) },
                            shape = RoundedCornerShape(50),
                            color = warmAccent.copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, warmAccent.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Temporizador activo",
                                    tint = warmAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (generalTimer.isFinished) "Listo" else formatRemainingMmSs(generalTimer.remainingSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = primaryText
                                )
                            }
                        }
                    }
                }

                // Right: Vertical-swipe card + discreet vertical edge dots
                Row(
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight(0.95f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VerticalPager(
                        state = verticalPagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
                            .testTag("duo_switchable_card")
                    ) { pageIdx ->
                        val isAlmaPage = cards[pageIdx] == DuoCardType.ALMA
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isAlmaPage) Modifier.background(almaDiscoBackdrop) else Modifier
                                )
                                .padding(if (isAlmaPage) 10.dp else 16.dp)
                        ) {
                            DuoCardBody(
                                activeCard = cards[pageIdx],
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                warmAccent = warmAccent,
                                musicAccent = musicAccent,
                                ambientMode = ambientMode,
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
                                ledColorArgb = ledColorArgb,
                                ledBrightness = ledBrightness,
                                activeLedEffect = activeLedEffect,
                                ledTimerRemainingSec = ledTimerRemainingSec,
                                sleepTimerRemainingSec = sleepTimerRemainingSec,
                                generalTimer = generalTimer,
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
                                onCancelGeneralTimer = onCancelGeneralTimer,
                                onHorizontalLockChanged = onHorizontalLockChanged
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.testTag("duo_vertical_dots")
                    ) {
                        cards.forEachIndexed { idx, _ ->
                            val selected = verticalPagerState.currentPage == idx
                            val dotTint = when {
                                ambientMode == AmbientLightMode.NIGHT && selected -> BuroNightRed.copy(alpha = 0.8f)
                                ambientMode == AmbientLightMode.NIGHT -> BuroNightRed.copy(alpha = 0.22f)
                                selected -> primaryText.copy(alpha = 0.78f)
                                else -> Color.White.copy(alpha = 0.20f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 5.dp, height = if (selected) 14.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(dotTint)
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 14.dp, top = 54.dp, bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenClockApp)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    if (clockCustomLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = chipBg,
                            border = BorderStroke(1.dp, chipBorder)
                        ) {
                            Text(
                                text = clockCustomLabel.trim(),
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                letterSpacing = 1.1.sp,
                                color = warmAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = formattedTime,
                        style = TextStyle(
                            fontFamily = clockFamily,
                            fontWeight = clockWeight,
                            fontSize = (78f * clockSize.scaleFactor * monoScale).coerceIn(58f, 90f).sp,
                            fontFeatureSettings = "tnum",
                            shadow = timeShadow
                        ),
                        color = clockColor
                    )
                    if (clockShowDate) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = chipBg,
                            border = BorderStroke(1.dp, chipBorder)
                        ) {
                            Text(
                                text = formattedDate,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                letterSpacing = 0.2.sp,
                                color = pillTextColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 250.dp, max = 380.dp)
                        .weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VerticalPager(
                        state = verticalPagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
                            .testTag("duo_switchable_card")
                    ) { pageIdx ->
                        val isAlmaPage = cards[pageIdx] == DuoCardType.ALMA
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isAlmaPage) Modifier.background(almaDiscoBackdrop) else Modifier
                                )
                                .padding(if (isAlmaPage) 10.dp else 16.dp)
                        ) {
                            DuoCardBody(
                                activeCard = cards[pageIdx],
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                warmAccent = warmAccent,
                                musicAccent = musicAccent,
                                ambientMode = ambientMode,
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
                                ledColorArgb = ledColorArgb,
                                ledBrightness = ledBrightness,
                                activeLedEffect = activeLedEffect,
                                ledTimerRemainingSec = ledTimerRemainingSec,
                                sleepTimerRemainingSec = sleepTimerRemainingSec,
                                generalTimer = generalTimer,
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
                                onCancelGeneralTimer = onCancelGeneralTimer,
                                onHorizontalLockChanged = onHorizontalLockChanged
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        cards.forEachIndexed { idx, _ ->
                            val selected = verticalPagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .size(width = 5.dp, height = if (selected) 14.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) primaryText.copy(alpha = 0.78f)
                                        else Color.White.copy(alpha = 0.20f)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuoCardBody(
    activeCard: DuoCardType,
    primaryText: Color,
    secondaryText: Color,
    warmAccent: Color,
    musicAccent: Color,
    ambientMode: AmbientLightMode,
    minuteOfDay: Int,
    musicBeatCount: Int,
    weather: WeatherData,
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    showQueueView: Boolean = false,
    queueItems: List<MediaQueueItem> = emptyList(),
    queueStatusMessage: String = "La app de música no comparte su cola",
    musicLaunchError: String?,
    mediaVolume: Float,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    ledBrightness: Float,
    activeLedEffect: LedEffectType,
    ledTimerRemainingSec: Int?,
    sleepTimerRemainingSec: Int?,
    generalTimer: GeneralTimerState,
    onToggleMusicPlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleLyricsView: () -> Unit,
    onToggleQueueView: () -> Unit = {},
    onSkipToQueueItem: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit,
    onSetMediaVolume: (Float) -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onChangeLedColorAndBrightness: (Int, Float, Boolean) -> Unit,
    onSelectLedTimer: (Int?) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onSetGeneralTimerMinutes: (Int) -> Unit,
    onStartOrResumeGeneralTimer: () -> Unit,
    onPauseGeneralTimer: () -> Unit,
    onCancelGeneralTimer: () -> Unit,
    onHorizontalLockChanged: (Boolean) -> Unit = {}
) {
    when (activeCard) {
        DuoCardType.WEATHER -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = weatherIconFor(weather.condition),
                            contentDescription = "Clima",
                            tint = warmAccent,
                            modifier = Modifier.size(48.dp)
                        )
                        Column {
                            Text(
                                text = "${weather.tempC}°",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 56.sp,
                                lineHeight = 56.sp,
                                color = primaryText
                            )
                            Text(
                                text = weather.conditionLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryText
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${weather.highC}° / ${weather.lowC}°",
                            style = MaterialTheme.typography.titleLarge,
                            color = primaryText
                        )
                        val feelsText = weather.feelsLikeC?.let { "Sensación $it°" }
                            ?: weather.locationLabel
                        Text(
                            text = feelsText,
                            style = MaterialTheme.typography.labelLarge,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    weather.hourly.take(4).forEach { hourItem ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = hourItem.hourLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Icon(
                                imageVector = weatherIconFor(hourItem.condition),
                                contentDescription = null,
                                tint = warmAccent.copy(alpha = 0.9f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "${hourItem.tempC}°",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                            val precip = hourItem.precipChancePercent
                            if (precip != null) {
                                Text(
                                    text = "$precip%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (precip >= 30) warmAccent else secondaryText
                                )
                            }
                        }
                    }
                }
            }
        }

        DuoCardType.MUSIC -> {
            val progress = if (music.durationMs > 0L) {
                (music.positionMs.toFloat() / music.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header: clickable art + title/artist opens active player
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TrackSwipeBox(
                        onPrevious = onPreviousTrack,
                        onNext = onNextTrack,
                        onHorizontalLockChanged = onHorizontalLockChanged,
                        swipeThreshold = 42.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("duo_music_header_swipe_zone")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val bmp = music.albumArt
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BuroSurfaceElevated)
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenMusicApp)
                                    .testTag("duo_music_open_app"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = music.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = "Abrir reproductor",
                                        tint = musicAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = onOpenMusicApp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = music.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = music.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleQueueView,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (showQueueView) musicAccent.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .testTag("duo_music_queue_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = if (showQueueView) "Ocultar cola" else "Ver cola",
                                tint = if (showQueueView) musicAccent else secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleLyricsView,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (showLyricsView) musicAccent.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .testTag("duo_music_lyrics_toggle")
                        ) {
                            Icon(
                                imageVector = if (showLyricsView) Icons.Rounded.Equalizer else Icons.Rounded.Lyrics,
                                contentDescription = if (showLyricsView) "Ver ecualizador" else "Ver letra",
                                tint = if (showLyricsView) musicAccent else secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Middle: scrollable queue (outside TrackSwipeBox to prevent gesture conflicts),
                // or Instagram-style lyrics / centered EQ inside swipe-to-skip stage.
                val duoLyricsBg = if (ambientMode == AmbientLightMode.NIGHT) Color(0x6E140303) else Color(0x520B1019)
                if (showQueueView) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 104.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(duoLyricsBg)
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PlaybackQueueList(
                            items = queueItems,
                            emptyMessage = queueStatusMessage,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = musicAccent,
                            onSelectItem = onSkipToQueueItem,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    TrackSwipeBox(
                        onPrevious = onPreviousTrack,
                        onNext = onNextTrack,
                        onHorizontalLockChanged = onHorizontalLockChanged,
                        swipeThreshold = 46.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 104.dp)
                            .testTag("duo_music_stage_swipe_zone")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(duoLyricsBg)
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clickable(onClick = onOpenMusicApp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (showLyricsView) {
                                InstagramLyricsView(
                                    lyricsState = lyricsState,
                                    positionMs = music.positionMs,
                                    durationMs = music.durationMs,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    accent = musicAccent,
                                    compact = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                EqWaveform(
                                    isPlaying = music.isPlaying,
                                    barColor = musicAccent,
                                    barCount = 14,
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(22.dp)
                                )
                            }
                        }
                    }
                }

                if (musicLaunchError != null) {
                    Text(
                        text = musicLaunchError,
                        style = MaterialTheme.typography.labelMedium,
                        color = BuroError,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = musicAccent,
                        trackColor = primaryText.copy(alpha = 0.14f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = formatDurationPair(music.positionMs, music.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText,
                        modifier = Modifier.testTag("duo_music_duration")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("duo_music_prev")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Anterior",
                            tint = primaryText,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleMusicPlayPause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(musicAccent.copy(alpha = 0.22f))
                            .border(1.dp, musicAccent.copy(alpha = 0.55f), CircleShape)
                            .testTag("duo_music_play_pause")
                    ) {
                        Icon(
                            imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (music.isPlaying) "Pausar" else "Reproducir",
                            tint = primaryText,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("duo_music_next")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Siguiente",
                            tint = primaryText,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (mediaVolume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeMute else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volumen multimedia",
                        tint = secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Slider(
                        value = mediaVolume.coerceIn(0f, 1f),
                        onValueChange = onSetMediaVolume,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = musicAccent,
                            activeTrackColor = musicAccent,
                            inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .testTag("duo_music_volume_slider")
                    )
                    Text(
                        text = "${(mediaVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText,
                        modifier = Modifier.width(36.dp)
                    )
                }
            }
        }

        DuoCardType.ALARM -> {
            val remainingFrac = remember(nextAlarm.triggerTimeMillis) {
                val trigger = nextAlarm.triggerTimeMillis
                if (!nextAlarm.isEnabled || trigger == null) {
                    0f
                } else {
                    val diff = (trigger - System.currentTimeMillis()).coerceAtLeast(0L)
                    val window = 12L * 3600L * 1000L
                    (1f - (diff.toFloat() / window.toFloat())).coerceIn(0.08f, 1f)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onOpenClockApp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PRÓXIMA ALARMA",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 1.sp,
                        color = warmAccent
                    )
                    Text(
                        text = if (nextAlarm.isEnabled) "Activa" else "Inactiva",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (nextAlarm.isEnabled) warmAccent else secondaryText
                    )
                }

                // Centered ring + big alarm time (no empty void)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(68.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 5.5.dp.toPx()
                            drawArc(
                                color = primaryText.copy(alpha = 0.14f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            if (nextAlarm.isEnabled && remainingFrac > 0f) {
                                drawArc(
                                    color = warmAccent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * remainingFrac,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "Próxima alarma",
                            tint = if (nextAlarm.isEnabled) warmAccent else secondaryText,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = nextAlarm.formattedTime ?: "--:--",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 52.sp,
                            lineHeight = 52.sp,
                            color = primaryText
                        )
                        Text(
                            text = "Toca para abrir Reloj",
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryText
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nextAlarm.remainingText ?: "Sin alarma configurada",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (nextAlarm.isEnabled) warmAccent else secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        DuoCardType.LIGHTS -> {
            val orbColor = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else Color(ledColorArgb)
            var offSliderMin by remember { mutableIntStateOf(0) }
            val displayedOffMin = ledTimerRemainingSec?.let { ((it + 59) / 60).coerceIn(1, 60) } ?: offSliderMin

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(46.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                if (isLedOn) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                orbColor.copy(alpha = 0.65f),
                                                orbColor.copy(alpha = 0.18f),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = size.minDimension / 2f
                                    )
                                    drawCircle(
                                        color = orbColor,
                                        radius = size.minDimension * 0.30f
                                    )
                                } else {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.10f),
                                        radius = size.minDimension * 0.30f
                                    )
                                    drawCircle(
                                        color = orbColor.copy(alpha = 0.45f),
                                        radius = size.minDimension * 0.30f,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "TIRA LED",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Text(
                                text = when {
                                    !isLedOn -> "Apagada"
                                    activeLedEffect != LedEffectType.NONE -> activeLedEffect.label
                                    else -> "Encendida"
                                },
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp,
                                color = primaryText
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleLedPower,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLedOn) orbColor.copy(alpha = 0.24f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                1.dp,
                                if (isLedOn) orbColor.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.15f),
                                CircleShape
                            )
                            .testTag("duo_lights_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = if (isLedOn) "Apagar luces" else "Encender luces",
                            tint = if (isLedOn) primaryText else secondaryText,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Labeled brightness control
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = "Brillo",
                                tint = orbColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Brillo",
                                style = MaterialTheme.typography.labelLarge,
                                color = primaryText
                            )
                        }
                        Text(
                            text = "${(ledBrightness * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = warmAccent
                        )
                    }
                    Slider(
                        value = ledBrightness,
                        onValueChange = { next ->
                            onChangeLedColorAndBrightness(ledColorArgb, next, true)
                        },
                        onValueChangeFinished = {
                            onChangeLedColorAndBrightness(ledColorArgb, ledBrightness, false)
                        },
                        valueRange = 0.05f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = warmAccent,
                            activeTrackColor = warmAccent,
                            inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .testTag("duo_lights_brightness_slider")
                    )
                }

                // Labeled auto-off timer control
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Apagado programado",
                                tint = if (ledTimerRemainingSec != null) warmAccent else secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Apagado automático",
                                style = MaterialTheme.typography.labelLarge,
                                color = primaryText
                            )
                        }
                        Text(
                            text = ledTimerRemainingSec?.let { formatRemainingMmSs(it) } ?: "Sin límite",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ledTimerRemainingSec != null) warmAccent else secondaryText
                        )
                    }
                    Slider(
                        value = displayedOffMin.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(0, 60)
                            offSliderMin = snapped
                            onSelectLedTimer(if (snapped == 0) null else snapped)
                        },
                        valueRange = 0f..60f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = warmAccent,
                            activeTrackColor = warmAccent,
                            inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .testTag("duo_lights_timer_slider")
                    )
                }
            }
        }

        DuoCardType.SLEEP_TIMER -> {
            var sleepMinutesChoice by remember { mutableIntStateOf(30) }
            val isRunning = sleepTimerRemainingSec != null

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Dormir",
                            tint = warmAccent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Dormir",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                            Text(
                                text = "Apaga LED y pausa música",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                        }
                    }

                    Text(
                        text = if (isRunning) {
                            formatRemainingMmSs(sleepTimerRemainingSec!!)
                        } else {
                            "${sleepMinutesChoice}m"
                        },
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 36.sp,
                        color = if (isRunning) warmAccent else primaryText
                    )
                }

                // Clear action chips on completion
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = warmAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Apaga tira LED",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryText
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicOff,
                            contentDescription = null,
                            tint = musicAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Pausa música",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryText
                        )
                    }
                }

                // 5-minute step slider (5..60m)
                Slider(
                    value = sleepMinutesChoice.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(5, 60)
                        sleepMinutesChoice = snapped
                    },
                    valueRange = 5f..60f,
                    steps = 10,
                    colors = SliderDefaults.colors(
                        thumbColor = warmAccent,
                        activeTrackColor = warmAccent,
                        inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .testTag("duo_sleep_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isRunning) {
                        OutlinedButton(
                            onClick = { onSelectSleepTimer(null) },
                            border = BorderStroke(1.dp, warmAccent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("duo_sleep_cancel")
                        ) {
                            Text("Cancelar", color = warmAccent)
                        }
                    }
                    Button(
                        onClick = { onSelectSleepTimer(sleepMinutesChoice) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = warmAccent,
                            contentColor = BuroObsidian
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("duo_sleep_start")
                    ) {
                        Text(if (isRunning) "Reiniciar ${sleepMinutesChoice}m" else "Iniciar ${sleepMinutesChoice}m")
                    }
                }
            }
        }

        DuoCardType.GENERAL_TIMER -> {
            val isRunning = generalTimer.isRunning
            val isFinished = generalTimer.isFinished
            val timerFrac = if (generalTimer.totalSeconds > 0) {
                (generalTimer.remainingSeconds.toFloat() / generalTimer.totalSeconds.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Temporizador",
                            tint = warmAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Temporizador",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )
                    }
                    Text(
                        text = formatRemainingMmSs(generalTimer.remainingSeconds),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 40.sp,
                        color = if (isFinished || isRunning) warmAccent else primaryText,
                        modifier = Modifier.testTag("duo_general_timer_readout")
                    )
                }

                if (isRunning || generalTimer.isPaused || isFinished) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { if (isFinished) 0f else timerFrac },
                            color = warmAccent,
                            trackColor = primaryText.copy(alpha = 0.14f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = when {
                                isFinished -> "Tiempo completado"
                                generalTimer.isPaused -> "Pausado (${generalTimer.selectedMinutes} min)"
                                else -> "En curso (${generalTimer.selectedMinutes} min)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5, 10, 15, 30).forEach { preset ->
                                val selected = generalTimer.selectedMinutes == preset
                                Surface(
                                    onClick = { onSetGeneralTimerMinutes(preset) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) warmAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) warmAccent else Color.White.copy(alpha = 0.12f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${preset}m",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) warmAccent else primaryText
                                        )
                                    }
                                }
                            }
                        }

                        Slider(
                            value = generalTimer.selectedMinutes.toFloat(),
                            onValueChange = { raw ->
                                onSetGeneralTimerMinutes(raw.roundToInt().coerceIn(1, 60))
                            },
                            valueRange = 1f..60f,
                            colors = SliderDefaults.colors(
                                thumbColor = warmAccent,
                                activeTrackColor = warmAccent,
                                inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .testTag("duo_general_timer_slider")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isFinished) {
                        Button(
                            onClick = onCancelGeneralTimer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = warmAccent,
                                contentColor = BuroObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("duo_general_timer_dismiss")
                        ) {
                            Text("Listo · Apagar aviso")
                        }
                    } else {
                        if (isRunning || generalTimer.isPaused) {
                            OutlinedButton(
                                onClick = onCancelGeneralTimer,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("duo_general_timer_cancel")
                            ) {
                                Text("Reiniciar", color = secondaryText)
                            }
                        }
                        Button(
                            onClick = {
                                if (isRunning) onPauseGeneralTimer() else onStartOrResumeGeneralTimer()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = warmAccent,
                                contentColor = BuroObsidian
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("duo_general_timer_toggle")
                        ) {
                            Text(
                                when {
                                    isRunning -> "Pausar"
                                    generalTimer.isPaused -> "Reanudar"
                                    else -> "Iniciar"
                                }
                            )
                        }
                    }
                }
            }
        }
        DuoCardType.ALMA -> {
            val miniAlmaViewModel: MiniAlmaViewModel = viewModel()
            val miniAlmaState by miniAlmaViewModel.uiState.collectAsStateWithLifecycle()
            val nowMs = System.currentTimeMillis()
            val alarmTrigger = nextAlarm.triggerTimeMillis
            val isAlarmWaking = generalTimer.isFinished || (
                nextAlarm.isEnabled &&
                    alarmTrigger != null &&
                    nowMs in (alarmTrigger - 15_000L)..(alarmTrigger + 120_000L)
                )

            LaunchedEffect(
                ambientMode,
                music.isPlaying,
                isAlarmWaking,
                weather.condition,
                minuteOfDay
            ) {
                miniAlmaViewModel.syncFromAppEvents(
                    ambientMode = ambientMode,
                    isMusicPlaying = music.isPlaying,
                    isAlarmWaking = isAlarmWaking,
                    weatherCondition = weather.condition,
                    minuteOfDay = minuteOfDay
                )
            }

            MiniAlmaAvatar(
                uiState = miniAlmaState,
                ambientMode = ambientMode,
                primaryText = primaryText,
                secondaryText = secondaryText,
                accent = warmAccent,
                onRiveReadyChanged = { ready, missing, error ->
                    miniAlmaViewModel.setRiveReady(
                        ready = ready,
                        assetMissing = missing,
                        errorReason = error
                    )
                }
            )
        }
    }
}

fun iconForDuoType(type: DuoCardType): ImageVector = when (type) {
    DuoCardType.WEATHER -> Icons.Rounded.WbSunny
    DuoCardType.MUSIC -> Icons.Rounded.MusicNote
    DuoCardType.ALARM -> Icons.Rounded.Alarm
    DuoCardType.LIGHTS -> Icons.Rounded.Lightbulb
    DuoCardType.SLEEP_TIMER -> Icons.Rounded.Bedtime
    DuoCardType.GENERAL_TIMER -> Icons.Rounded.Timer
    DuoCardType.ALMA -> Icons.Rounded.Face
}

private fun weatherIconFor(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherCondition.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.STORM -> Icons.Rounded.Thunderstorm
}

fun formatRemainingMmSs(totalSec: Int): String {
    val mins = (totalSec / 60).coerceAtLeast(0)
    val secs = (totalSec % 60).coerceAtLeast(0)
    return "%02d:%02d".format(mins, secs)
}
