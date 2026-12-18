package com.example.ui.nightstand

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.BatteryStatus
import com.example.model.CameraIslandMode
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.ClockSizeOption
import com.example.model.GeneralTimerState
import com.example.model.NextAlarmInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlayfairFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily

fun resolveClockFontFamily(style: ClockFontStyle): FontFamily = when (style) {
    ClockFontStyle.OUTFIT -> OutfitFontFamily
    ClockFontStyle.SPACE_GROTESK -> SpaceGroteskFontFamily
    ClockFontStyle.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    ClockFontStyle.PLAYFAIR -> PlayfairFontFamily
}

fun resolveClockFontWeight(weight: ClockFontWeightOption): FontWeight = when (weight) {
    ClockFontWeightOption.LIGHT -> FontWeight.Light
    ClockFontWeightOption.MEDIUM -> FontWeight.Medium
    ClockFontWeightOption.BOLD -> FontWeight.Bold
}

fun resolveClockTextColor(
    preset: ClockColorPreset,
    ambientMode: AmbientLightMode
): Color = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else Color(preset.argb)

@Composable
fun ClockScreen(
    formattedTime: String,
    formattedDate: String,
    ambientMode: AmbientLightMode,
    showDate: Boolean,
    showAlarm: Boolean,
    showMiniWeather: Boolean,
    showBattery: Boolean,
    clockSize: ClockSizeOption,
    clockFontStyle: ClockFontStyle = ClockFontStyle.OUTFIT,
    clockFontWeight: ClockFontWeightOption = ClockFontWeightOption.MEDIUM,
    clockColorPreset: ClockColorPreset = ClockColorPreset.IVORY,
    clockCustomLabel: String = "",
    cameraIslandMode: CameraIslandMode = CameraIslandMode.AUTO,
    nextAlarm: NextAlarmInfo,
    weather: WeatherData,
    batteryStatus: BatteryStatus,
    generalTimer: GeneralTimerState,
    onOpenClockApp: () -> Unit,
    onOpenTimerCard: () -> Unit = {},
    onDismissFinishedTimer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isNight = ambientMode == AmbientLightMode.NIGHT
    val timeColor = resolveClockTextColor(clockColorPreset, ambientMode)
    val clockFontFamily = resolveClockFontFamily(clockFontStyle)
    val clockWeight = resolveClockFontWeight(clockFontWeight)
    val dateColor = if (isNight) BuroNightRed.copy(alpha = 0.7f) else BuroMuted
    val accent = if (isNight) BuroNightRed else BuroAmber
    val chipBg = if (isNight) Color(0x88140202) else Color.White.copy(alpha = 0.08f)
    val chipBorder = if (isNight) BuroNightRed.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f)
    val timerHandledByTopPill = cameraIslandMode == CameraIslandMode.AUTO ||
        cameraIslandMode == CameraIslandMode.TIMER
    val showTimerChipHere = !timerHandledByTopPill && (generalTimer.isRunning || generalTimer.isFinished)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 28.dp, end = 28.dp, top = 50.dp, bottom = 24.dp)
    ) {
        val baseTimeSp = if (maxWidth >= 520.dp) 132f else 90f
        val monoFactor = if (clockFontStyle == ClockFontStyle.JETBRAINS_MONO) 0.88f else 1f
        val scaledTimeSp = (baseTimeSp * clockSize.scaleFactor * monoFactor).sp
        val dateSizeSp = if (maxWidth >= 520.dp) (24f * clockSize.scaleFactor).coerceIn(18f, 30f).sp else 20.sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center)
        ) {
            if (clockCustomLabel.isNotBlank()) {
                Text(
                    text = clockCustomLabel.trim(),
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = 1.4.sp,
                    color = accent.copy(alpha = if (isNight) 0.85f else 0.92f),
                    maxLines = 1,
                    modifier = Modifier.testTag("full_clock_custom_label")
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Text(
                text = formattedTime,
                style = TextStyle(
                    fontFamily = clockFontFamily,
                    fontWeight = clockWeight,
                    fontSize = scaledTimeSp,
                    lineHeight = scaledTimeSp,
                    letterSpacing = (-3).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = timeColor,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenClockApp)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("full_clock_time")
            )

            if (showDate) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formattedDate,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = dateSizeSp,
                    color = dateColor,
                    maxLines = 1,
                    modifier = Modifier.testTag("full_clock_date")
                )
            }

            if ((showAlarm && nextAlarm.isEnabled) || showMiniWeather || showTimerChipHere) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showAlarm && nextAlarm.isEnabled && nextAlarm.formattedTime != null) {
                        Surface(
                            onClick = onOpenClockApp,
                            shape = RoundedCornerShape(50),
                            color = chipBg,
                            border = BorderStroke(1.dp, chipBorder),
                            modifier = Modifier.testTag("full_clock_alarm_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = "Alarma",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = nextAlarm.formattedTime,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = timeColor
                                )
                            }
                        }
                    }

                    if (showMiniWeather) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = chipBg,
                            border = BorderStroke(1.dp, chipBorder),
                            modifier = Modifier.testTag("full_clock_weather_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = clockWeatherIcon(weather.condition),
                                    contentDescription = "Clima",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${weather.tempC}°",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = timeColor
                                )
                            }
                        }
                    }

                    if (showTimerChipHere) {
                        Surface(
                            onClick = {
                                if (generalTimer.isFinished) onDismissFinishedTimer() else onOpenTimerCard()
                            },
                            shape = RoundedCornerShape(50),
                            color = accent.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("full_clock_timer_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Temporizador",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (generalTimer.isFinished) "Listo" else formatRemainingMmSs(generalTimer.remainingSeconds),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = timeColor
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showBattery) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(50))
                    .background(chipBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("full_clock_battery"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (batteryStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Batería",
                    tint = if (isNight) BuroNightRed else if (batteryStatus.isCharging) BuroSuccess else dateColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${batteryStatus.levelPercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = dateColor
                )
            }
        }
    }
}

private fun clockWeatherIcon(condition: WeatherCondition): ImageVector = when (condition) {
    WeatherCondition.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherCondition.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
    WeatherCondition.STORM -> Icons.Rounded.Thunderstorm
}
