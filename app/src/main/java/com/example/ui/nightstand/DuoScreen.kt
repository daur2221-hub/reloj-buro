package com.example.ui.nightstand

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.DuoCardType
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import com.example.ui.components.EqWaveform
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroCardScrim
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSurfaceElevated
import com.example.ui.theme.OutfitFontFamily

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DuoScreen(
    formattedTime: String,
    formattedDate: String,
    activeCard: DuoCardType,
    ambientMode: AmbientLightMode,
    weather: WeatherData,
    music: MusicTrackState,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    ledTimerRemainingSec: Int?,
    sleepTimerRemainingSec: Int?,
    onSelectCard: (DuoCardType) -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onOpenClockApp: () -> Unit,
    onToggleLedPower: () -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCardPicker by remember { mutableStateOf(false) }

    val primaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory
    val secondaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.65f) else BuroMuted
    val accentColor = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
    val cardBg = if (ambientMode == AmbientLightMode.NIGHT) Color(0x99120202) else BuroCardScrim
    val cardBorder = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.25f) else BuroCardBorder

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 22.dp)
    ) {
        val isWide = maxWidth >= 520.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                // Left: Large readable clock + date
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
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

                // Right: Long-press switchable card (no subtitles)
                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(0.76f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
                        .combinedClickable(
                            onClick = {
                                if (activeCard == DuoCardType.ALARM) onOpenClockApp()
                            },
                            onLongClick = { showCardPicker = true }
                        )
                        .padding(24.dp)
                        .testTag("duo_switchable_card")
                ) {
                    DuoCardBody(
                        activeCard = activeCard,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accentColor = accentColor,
                        weather = weather,
                        music = music,
                        nextAlarm = nextAlarm,
                        isLedOn = isLedOn,
                        ledColorArgb = ledColorArgb,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        onToggleMusicPlayPause = onToggleMusicPlayPause,
                        onNextTrack = onNextTrack,
                        onOpenClockApp = onOpenClockApp,
                        onToggleLedPower = onToggleLedPower,
                        onSelectSleepTimer = onSelectSleepTimer
                    )

                    if (showCardPicker) {
                        DuoIconPickerOverlay(
                            activeCard = activeCard,
                            accentColor = accentColor,
                            primaryText = primaryText,
                            onPick = { picked ->
                                onSelectCard(picked)
                                showCardPicker = false
                            },
                            onDismiss = { showCardPicker = false }
                        )
                    }
                }
            }
        } else {
            // Portrait fallback
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formattedTime,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 84.sp,
                        color = primaryText
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.headlineMedium,
                        color = secondaryText
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
                        .combinedClickable(
                            onClick = { if (activeCard == DuoCardType.ALARM) onOpenClockApp() },
                            onLongClick = { showCardPicker = true }
                        )
                        .padding(22.dp)
                        .testTag("duo_switchable_card")
                ) {
                    DuoCardBody(
                        activeCard = activeCard,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accentColor = accentColor,
                        weather = weather,
                        music = music,
                        nextAlarm = nextAlarm,
                        isLedOn = isLedOn,
                        ledColorArgb = ledColorArgb,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        onToggleMusicPlayPause = onToggleMusicPlayPause,
                        onNextTrack = onNextTrack,
                        onOpenClockApp = onOpenClockApp,
                        onToggleLedPower = onToggleLedPower,
                        onSelectSleepTimer = onSelectSleepTimer
                    )

                    if (showCardPicker) {
                        DuoIconPickerOverlay(
                            activeCard = activeCard,
                            accentColor = accentColor,
                            primaryText = primaryText,
                            onPick = { picked ->
                                onSelectCard(picked)
                                showCardPicker = false
                            },
                            onDismiss = { showCardPicker = false }
                        )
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
    accentColor: Color,
    weather: WeatherData,
    music: MusicTrackState,
    nextAlarm: NextAlarmInfo,
    isLedOn: Boolean,
    ledColorArgb: Int,
    ledTimerRemainingSec: Int?,
    sleepTimerRemainingSec: Int?,
    onToggleMusicPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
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
                Icon(
                    imageVector = weatherIconFor(weather.condition),
                    contentDescription = "Clima",
                    tint = accentColor,
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = "${weather.tempC}°",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 64.sp,
                    color = primaryText
                )
                Text(
                    text = "${weather.highC}° / ${weather.lowC}°",
                    style = MaterialTheme.typography.headlineMedium,
                    color = secondaryText
                )
            }
        }

        DuoCardType.MUSIC -> {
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
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BuroSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Música",
                                tint = accentColor,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = music.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        EqWaveform(
                            isPlaying = music.isPlaying,
                            barColor = accentColor,
                            barCount = 9,
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(22.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleMusicPlayPause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.20f))
                            .testTag("duo_music_play_pause")
                    ) {
                        Icon(
                            imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (music.isPlaying) "Pausar" else "Reproducir",
                            tint = primaryText,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onOpenClockApp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = "Próxima alarma",
                    tint = accentColor,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = nextAlarm.formattedTime ?: "--:--",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 58.sp,
                    color = primaryText
                )
                Text(
                    text = nextAlarm.remainingText ?: "Sin alarma",
                    style = MaterialTheme.typography.headlineMedium,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DuoCardType.LIGHTS -> {
            val dotColor = Color(ledColorArgb)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(1.5.dp, primaryText.copy(alpha = 0.3f), CircleShape)
                    )
                    IconButton(
                        onClick = onToggleLedPower,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLedOn) accentColor.copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .testTag("duo_lights_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = if (isLedOn) "Apagar luces" else "Encender luces",
                            tint = if (isLedOn) accentColor else secondaryText,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = if (isLedOn) "Encendida" else "Apagada",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 34.sp,
                    color = primaryText
                )

                Text(
                    text = ledTimerRemainingSec?.let { formatRemainingMmSs(it) } ?: "Sin temporizador",
                    style = MaterialTheme.typography.titleLarge,
                    color = secondaryText
                )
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
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = "Dormir",
                        tint = accentColor,
                        modifier = Modifier.size(34.dp)
                    )
                    if (sleepTimerRemainingSec != null) {
                        Text(
                            text = formatRemainingMmSs(sleepTimerRemainingSec),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 30.sp,
                            color = primaryText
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
                            color = if (isActive) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) accentColor else Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("duo_sleep_${mins}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${mins}m",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isActive) accentColor else primaryText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuoIconPickerOverlay(
    activeCard: DuoCardType,
    accentColor: Color,
    primaryText: Color,
    onPick: (DuoCardType) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xEE090C12))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DuoCardType.entries.forEach { type ->
                val selected = type == activeCard
                IconButton(
                    onClick = { onPick(type) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) accentColor.copy(alpha = 0.28f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .border(
                            1.dp,
                            if (selected) accentColor else Color.White.copy(alpha = 0.14f),
                            CircleShape
                        )
                        .testTag("duo_picker_${type.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = iconForDuoType(type),
                        contentDescription = type.label,
                        tint = if (selected) accentColor else primaryText,
                        modifier = Modifier.size(26.dp)
                    )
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
