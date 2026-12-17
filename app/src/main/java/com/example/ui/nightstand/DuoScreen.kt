package com.example.ui.nightstand

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.DuoCardType
import com.example.model.LedEffectType
import com.example.model.LyricsState
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import com.example.ui.components.EqWaveform
import com.example.ui.components.deriveMusicAccentColor
import com.example.ui.components.findActiveLyricIndex
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroCardScrim
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSurfaceElevated
import com.example.ui.theme.OutfitFontFamily

@Composable
fun DuoScreen(
    formattedTime: String,
    formattedDate: String,
    activeCard: DuoCardType,
    ambientMode: AmbientLightMode,
    weather: WeatherData,
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    activeLedEffect: LedEffectType,
    ledTimerRemainingSec: Int?,
    sleepTimerRemainingSec: Int?,
    onSelectCard: (DuoCardType) -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleLyricsView: () -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onOpenSetup: () -> Unit = {},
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

    val primaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory
    val secondaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.65f) else BuroMuted
    val warmAccent = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
    val musicAccent = remember(music.albumArt, ambientMode) {
        deriveMusicAccentColor(music.albumArt, ambientMode)
    }
    val cardBg = if (ambientMode == AmbientLightMode.NIGHT) Color(0x99120202) else BuroCardScrim
    val cardBorder = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.25f) else BuroCardBorder

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 32.dp, end = 18.dp, top = 20.dp, bottom = 24.dp)
    ) {
        val isWide = maxWidth >= 500.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Left: Fixed digital clock + date (long-press opens setup)
                Column(
                    modifier = Modifier
                        .weight(1.02f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures(onLongPress = { onOpenSetup() })
                        }
                        .testTag("duo_clock_long_press"),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = formattedTime,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 104.sp,
                        lineHeight = 104.sp,
                        letterSpacing = (-3).sp,
                        color = primaryText,
                        maxLines = 1,
                        modifier = Modifier.testTag("duo_clock_time")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.headlineMedium,
                        color = secondaryText,
                        maxLines = 1,
                        modifier = Modifier.testTag("duo_clock_date")
                    )
                }

                // Right: Vertical-swipe card + discreet vertical edge dots
                Row(
                    modifier = Modifier
                        .weight(0.98f)
                        .fillMaxHeight(0.84f),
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp)
                        ) {
                            DuoCardBody(
                                activeCard = cards[pageIdx],
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                warmAccent = warmAccent,
                                musicAccent = musicAccent,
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
                                onToggleMusicPlayPause = onToggleMusicPlayPause,
                                onPreviousTrack = onPreviousTrack,
                                onNextTrack = onNextTrack,
                                onToggleLyricsView = onToggleLyricsView,
                                onOpenClockApp = onOpenClockApp,
                                onToggleLedPower = onToggleLedPower,
                                onSelectSleepTimer = onSelectSleepTimer
                            )
                        }
                    }

                    // Discreet vertical dots indicating active Duo card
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
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(onLongPress = { onOpenSetup() })
                    }
                ) {
                    Text(
                        text = formattedTime,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 80.sp,
                        color = primaryText
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.headlineMedium,
                        color = secondaryText
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            DuoCardBody(
                                activeCard = cards[pageIdx],
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                warmAccent = warmAccent,
                                musicAccent = musicAccent,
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
                                onToggleMusicPlayPause = onToggleMusicPlayPause,
                                onPreviousTrack = onPreviousTrack,
                                onNextTrack = onNextTrack,
                                onToggleLyricsView = onToggleLyricsView,
                                onOpenClockApp = onOpenClockApp,
                                onToggleLedPower = onToggleLedPower,
                                onSelectSleepTimer = onSelectSleepTimer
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
    weather: WeatherData,
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    activeLedEffect: LedEffectType,
    ledTimerRemainingSec: Int?,
    sleepTimerRemainingSec: Int?,
    onToggleMusicPlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleLyricsView: () -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onSelectSleepTimer: (Int?) -> Unit
) {
    when (activeCard) {
        DuoCardType.WEATHER -> {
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = weatherIconFor(weather.condition),
                            contentDescription = "Clima",
                            tint = warmAccent,
                            modifier = Modifier.size(46.dp)
                        )
                        Text(
                            text = "${weather.tempC}°",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 58.sp,
                            lineHeight = 58.sp,
                            color = primaryText
                        )
                    }
                    Text(
                        text = "${weather.highC}° / ${weather.lowC}°",
                        style = MaterialTheme.typography.titleLarge,
                        color = secondaryText
                    )
                }

                // Mini hourly strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    weather.hourly.take(4).forEach { hourItem ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${hourItem.tempC}°",
                                style = MaterialTheme.typography.titleMedium,
                                color = primaryText
                            )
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
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val bmp = music.albumArt
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = music.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(BuroSurfaceElevated)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Música",
                                tint = musicAccent,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = music.title,
                            style = MaterialTheme.typography.titleLarge,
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
                        Spacer(modifier = Modifier.height(2.dp))
                        if (showLyricsView) {
                            val activeLine = when {
                                lyricsState.isLoading -> "Buscando letra…"
                                lyricsState.syncedLines.isNotEmpty() -> {
                                    val idx = findActiveLyricIndex(lyricsState.syncedLines, music.positionMs)
                                    lyricsState.syncedLines.getOrNull(idx)?.text ?: ""
                                }
                                lyricsState.plainLines.isNotEmpty() -> lyricsState.plainLines.first()
                                else -> lyricsState.statusMessage ?: "Sin letra disponible para esta canción."
                            }
                            Text(
                                text = activeLine,
                                style = MaterialTheme.typography.labelLarge,
                                color = musicAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            EqWaveform(
                                isPlaying = music.isPlaying,
                                barColor = musicAccent,
                                barCount = 10,
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(16.dp)
                            )
                        }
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

                LinearProgressIndicator(
                    progress = { progress },
                    color = musicAccent,
                    trackColor = primaryText.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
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
                            .size(54.dp)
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
                            modifier = Modifier.size(28.dp)
                        )
                    }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 5.dp.toPx()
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

                    Text(
                        text = nextAlarm.formattedTime ?: "--:--",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 54.sp,
                        color = primaryText
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nextAlarm.remainingText ?: "Sin alarma",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (nextAlarm.isEnabled) warmAccent else secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        DuoCardType.LIGHTS -> {
            val orbColor = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else Color(ledColorArgb)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Soft glowing light orb
                    Box(
                        modifier = Modifier.size(64.dp),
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
                                    radius = size.minDimension * 0.28f
                                )
                            } else {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.10f),
                                    radius = size.minDimension * 0.28f
                                )
                                drawCircle(
                                    color = orbColor.copy(alpha = 0.45f),
                                    radius = size.minDimension * 0.28f,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleLedPower,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(56.dp)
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
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            !isLedOn -> "Apagada"
                            activeLedEffect != LedEffectType.NONE -> activeLedEffect.label
                            else -> "Encendida"
                        },
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 34.sp,
                        color = primaryText
                    )
                    Text(
                        text = ledTimerRemainingSec?.let { formatRemainingMmSs(it) } ?: "BJ_LED_M",
                        style = MaterialTheme.typography.titleMedium,
                        color = secondaryText
                    )
                }
            }
        }

        DuoCardType.SLEEP_TIMER -> {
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
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Dormir",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 26.sp,
                            color = primaryText
                        )
                    }
                    if (sleepTimerRemainingSec != null) {
                        Text(
                            text = formatRemainingMmSs(sleepTimerRemainingSec),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 28.sp,
                            color = warmAccent
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        val isActive = sleepTimerRemainingSec != null &&
                            sleepTimerRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60)
                        Surface(
                            onClick = {
                                if (isActive) onSelectSleepTimer(null) else onSelectSleepTimer(mins)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) warmAccent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) warmAccent else Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("duo_sleep_${mins}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${mins}m",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isActive) warmAccent else primaryText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun iconForDuoType(type: DuoCardType): ImageVector = when (type) {
    DuoCardType.WEATHER -> Icons.Rounded.WbSunny
    DuoCardType.MUSIC -> Icons.Rounded.MusicNote
    DuoCardType.ALARM -> Icons.Rounded.Alarm
    DuoCardType.LIGHTS -> Icons.Rounded.Lightbulb
    DuoCardType.SLEEP_TIMER -> Icons.Rounded.Bedtime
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
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%02d:%02d".format(mins, secs)
}
