package com.example.ui.setup

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.OtaStatus
import com.example.data.RemoteVersionInfo
import com.example.model.AmbientLightMode
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BleGattCharInfo
import com.example.model.BleLogEntry
import com.example.model.BleProtocolVariant
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.CameraIslandMode
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.ClockSizeOption
import com.example.model.DockDiagnosticsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LedColorCalibration
import com.example.model.LightResponseSpeed
import com.example.model.MediaBrowserProbeResult
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.PermissionStatusSnapshot
import com.example.model.SettingsTab
import com.example.model.WeatherData
import com.example.ui.components.BurnInMagnifiedPreview
import com.example.ui.components.MiniAlmaPreloader
import com.example.ui.nightstand.resolveClockFontFamily
import com.example.ui.nightstand.resolveClockFontWeight
import com.example.ui.nightstand.resolveClockTextColor
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroObsidian
import com.example.ui.theme.BuroSuccess
import kotlin.math.roundToInt

@Composable
fun SettingsTabBody(
    tab: SettingsTab,
    settings: BuroSettings,
    permissions: PermissionStatusSnapshot,
    dockDiagnostics: DockDiagnosticsState,
    hasLightSensor: Boolean,
    currentLux: Float?,
    weather: WeatherData,
    isWeatherLoading: Boolean,
    music: MusicTrackState,
    musicReactorStatus: String,
    mediaBrowserProbeResult: MediaBrowserProbeResult = MediaBrowserProbeResult(),
    isProbingMediaBrowser: Boolean = false,
    nextAlarm: NextAlarmInfo,
    bleConnectionState: BleConnectionState,
    bleDevices: List<BleDiscoveredDevice>,
    bleWritableChars: List<BleGattCharInfo>,
    bleSelectedWriteChar: String?,
    bleProtocol: BleProtocolVariant,
    bleLogs: List<BleLogEntry>,
    bleLastError: String?,
    otaStatus: OtaStatus,
    diagnosticLogs: List<String>,
    lastCrashSummary: String?,
    showOtaCardInAdvanced: Boolean = true,
    onBackToNightstand: () -> Unit,
    onOpenSystemClock: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onTestWeatherLive: () -> Unit,
    onSelectBurnInMode: (BurnInMode) -> Unit,
    onSelectBurnInDelayMinutes: (Int) -> Unit = {},
    onTriggerBurnInTest: () -> Unit,
    onUpdateClockCustomization: (Boolean, Boolean, Boolean, Boolean, ClockSizeOption, ClockFontStyle, ClockFontWeightOption, ClockColorPreset, String, Boolean) -> Unit,
    onSelectCameraIslandMode: (CameraIslandMode) -> Unit,
    onSelectLightSpeed: (LightResponseSpeed) -> Unit,
    onSetCustomNightLuxThreshold: (Float?) -> Unit,
    onSetNightReturnDelaySec: (Int) -> Unit,
    onSelectSleepTimeout: (Int) -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onRefreshMediaSession: () -> Unit,
    onRunMediaBrowserProbe: () -> Unit = {},
    onRequestRecordAudioPermission: () -> Unit,
    onUpdateMusicLightConfig: (MusicLightPalette, MusicLightStyle, Float) -> Unit,
    onRequestBlePermissions: () -> Unit,
    onScanBle: () -> Unit,
    onDisconnectBle: () -> Unit,
    onConnectBleDevice: (String, String) -> Unit,
    onUpdateLedCalibration: (LedColorCalibration) -> Unit,
    onTestCalibrationColor: (Int) -> Unit,
    onRefreshAlarm: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onUpdateSunriseAlarm: (Boolean, Int) -> Unit,
    onToggleAutoDock: (Boolean) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onOpenInstallUnknownAppsSettings: () -> Unit,
    onCheckOtaUpdates: () -> Unit,
    onDownloadAndInstallOta: (RemoteVersionInfo) -> Unit,
    onSelectBleWriteChar: (String) -> Unit,
    onSelectBleProtocol: (BleProtocolVariant) -> Unit,
    onTestLedPower: (Boolean) -> Unit,
    onTestLedWarmColor: () -> Unit,
    onResetConfiguration: () -> Unit,
    onClearLogs: () -> Unit
) {
    when (tab) {
        SettingsTab.GENERAL -> {
            SetupSectionCard(title = "Vista rápida de Buró") {
                Text(
                    text = "Toca la hora en Duo o Reloj para abrir el reloj del sistema. En Duo desliza arriba o abajo sobre la tarjeta derecha.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BuroMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onBackToNightstand,
                        colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Volver al reloj", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onOpenSystemClock,
                        border = BorderStroke(1.dp, BuroCardBorder),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Reloj del sistema", color = BuroIvory)
                    }
                }
            }

            SetupSectionCard(title = "Clima local") {
                PermissionActionRow(
                    label = "Ubicación aproximada (Clima)",
                    granted = permissions.hasCoarseLocation,
                    buttonText = "Conceder",
                    onAction = onRequestLocationPermission,
                    secondaryButtonText = if (permissions.hasCoarseLocation) {
                        if (isWeatherLoading) "…" else "Actualizar"
                    } else null,
                    onSecondaryAction = if (permissions.hasCoarseLocation) onTestWeatherLive else null
                )
                if (!weather.isSampleData && weather.errorMessage == null) {
                    Text(
                        text = "Clima actual: ${weather.tempC}° (${weather.highC}° / ${weather.lowC}°)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BuroSuccess
                    )
                } else if (weather.errorMessage != null) {
                    InlineErrorBox(message = weather.errorMessage, onRetry = onTestWeatherLive)
                }
            }
        }

        SettingsTab.SCREEN_NIGHT -> {
            SetupSectionCard(title = "Protección anti-quemadura AMOLED") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BurnInMode.entries.forEach { mode ->
                        val selected = mode == settings.burnInMode
                        Surface(
                            onClick = { onSelectBurnInMode(mode) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(mode.label, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                if (settings.burnInMode != BurnInMode.OFF) {
                    Text(
                        text = "Activar tras inactividad",
                        style = MaterialTheme.typography.labelLarge,
                        color = BuroMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3, 5, 10).forEach { mins ->
                            val selected = mins == settings.burnInDelayMinutes
                            Surface(
                                onClick = { onSelectBurnInDelayMinutes(mins) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("burn_in_delay_${mins}m")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$mins min", color = if (selected) BuroAmber else BuroIvory)
                                }
                            }
                        }
                    }
                }

                BurnInMagnifiedPreview(
                    minuteTick = 0L,
                    enabled = settings.burnInMode != BurnInMode.OFF,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                )
            }

            // Full digital clock customization with live preview before applying
            var draftShowDate by remember(settings.clockShowDate) { mutableStateOf(settings.clockShowDate) }
            var draftShowAlarm by remember(settings.clockShowAlarm) { mutableStateOf(settings.clockShowAlarm) }
            var draftShowMiniWeather by remember(settings.clockShowMiniWeather) { mutableStateOf(settings.clockShowMiniWeather) }
            var draftShowBattery by remember(settings.clockShowBattery) { mutableStateOf(settings.clockShowBattery) }
            var draftClockSize by remember(settings.clockSize) { mutableStateOf(settings.clockSize) }
            var draftFontStyle by remember(settings.clockFontStyle) { mutableStateOf(settings.clockFontStyle) }
            var draftFontWeight by remember(settings.clockFontWeight) { mutableStateOf(settings.clockFontWeight) }
            var draftColorPreset by remember(settings.clockColorPreset) { mutableStateOf(settings.clockColorPreset) }
            var draftCustomLabel by remember(settings.clockCustomLabel) { mutableStateOf(settings.clockCustomLabel) }
            var draftUse24Hour by remember(settings.clockUse24Hour) { mutableStateOf(settings.clockUse24Hour) }

            val hasPendingClockChanges = draftShowDate != settings.clockShowDate ||
                draftShowAlarm != settings.clockShowAlarm ||
                draftShowMiniWeather != settings.clockShowMiniWeather ||
                draftShowBattery != settings.clockShowBattery ||
                draftClockSize != settings.clockSize ||
                draftFontStyle != settings.clockFontStyle ||
                draftFontWeight != settings.clockFontWeight ||
                draftColorPreset != settings.clockColorPreset ||
                draftCustomLabel.trim() != settings.clockCustomLabel ||
                draftUse24Hour != settings.clockUse24Hour

            SetupSectionCard(title = "Reloj digital personalizable") {
                // Live preview card
                val previewTextColor = resolveClockTextColor(draftColorPreset, AmbientLightMode.NORMAL)
                val previewFontFamily = resolveClockFontFamily(draftFontStyle)
                val previewFontWeight = resolveClockFontWeight(draftFontWeight)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF05070C))
                        .border(1.dp, BuroCardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("clock_customization_live_preview")
                ) {
                    if (draftShowBattery) {
                        Row(
                            modifier = Modifier.align(Alignment.TopEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                tint = BuroSuccess,
                                modifier = Modifier.size(13.dp)
                            )
                            Text("94%", fontSize = 11.sp, color = BuroMuted)
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "VISTA PREVIA EN VIVO",
                            style = MaterialTheme.typography.labelSmall,
                            color = BuroMuted
                        )
                        if (draftCustomLabel.isNotBlank()) {
                            Text(
                                text = draftCustomLabel.trim().uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = previewTextColor.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (draftUse24Hour) "22:48" else "10:48",
                            fontFamily = previewFontFamily,
                            fontWeight = previewFontWeight,
                            fontSize = (42f * draftClockSize.scaleFactor).sp,
                            color = previewTextColor,
                            maxLines = 1
                        )
                        if (draftShowDate) {
                            Text(
                                text = "jueves, 17 de diciembre",
                                style = MaterialTheme.typography.bodySmall,
                                color = BuroMuted
                            )
                        }
                        if (draftShowAlarm || draftShowMiniWeather) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (draftShowAlarm) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = BuroAmber, modifier = Modifier.size(13.dp))
                                        Text("07:00", fontSize = 12.sp, color = BuroIvory)
                                    }
                                }
                                if (draftShowMiniWeather) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = BuroAmber, modifier = Modifier.size(13.dp))
                                        Text("21°", fontSize = 12.sp, color = BuroIvory)
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = draftCustomLabel,
                    onValueChange = { next ->
                        if (next.length <= 28) draftCustomLabel = next
                    },
                    label = { Text("Texto superior del reloj (opcional)") },
                    placeholder = { Text("Ej. Buenas noches, Habitación…") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = BuroIvory,
                        unfocusedTextColor = BuroIvory,
                        focusedBorderColor = BuroAmber,
                        unfocusedBorderColor = BuroCardBorder,
                        focusedLabelColor = BuroAmber,
                        unfocusedLabelColor = BuroMuted,
                        cursorColor = BuroAmber
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clock_custom_label_input")
                )

                Text("Formato de hora", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(true to "24 horas", false to "12 horas").forEach { (is24h, label) ->
                        val selected = draftUse24Hour == is24h
                        Surface(
                            onClick = { draftUse24Hour = is24h },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                Text("Estilo de fuente", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockFontStyle.entries.forEach { fontStyle ->
                        val selected = fontStyle == draftFontStyle
                        Surface(
                            onClick = { draftFontStyle = fontStyle },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = fontStyle.label,
                                    fontFamily = resolveClockFontFamily(fontStyle),
                                    color = if (selected) BuroAmber else BuroIvory
                                )
                            }
                        }
                    }
                }

                Text("Tamaño de la hora", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockSizeOption.entries.forEach { sizeOption ->
                        val selected = sizeOption == draftClockSize
                        Surface(
                            onClick = { draftClockSize = sizeOption },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(sizeOption.label, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                Text("Peso del trazo", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockFontWeightOption.entries.forEach { weightOption ->
                        val selected = weightOption == draftFontWeight
                        Surface(
                            onClick = { draftFontWeight = weightOption },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = weightOption.label,
                                    fontWeight = resolveClockFontWeight(weightOption),
                                    color = if (selected) BuroAmber else BuroIvory
                                )
                            }
                        }
                    }
                }

                Text("Color de los números", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockColorPreset.entries.forEach { preset ->
                        val selected = preset == draftColorPreset
                        Surface(
                            onClick = { draftColorPreset = preset },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color(preset.argb).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) Color(preset.argb) else BuroCardBorder),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.argb))
                                )
                                Text(
                                    text = preset.label,
                                    color = if (selected) Color(preset.argb) else BuroIvory,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                Text("Elementos visibles", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                SettingToggleRow(
                    label = "Mostrar fecha",
                    checked = draftShowDate,
                    onCheckedChange = { draftShowDate = it }
                )
                SettingToggleRow(
                    label = "Mostrar próxima alarma",
                    checked = draftShowAlarm,
                    onCheckedChange = { draftShowAlarm = it }
                )
                SettingToggleRow(
                    label = "Mostrar clima mini",
                    checked = draftShowMiniWeather,
                    onCheckedChange = { draftShowMiniWeather = it }
                )
                SettingToggleRow(
                    label = "Mostrar batería en esquina",
                    checked = draftShowBattery,
                    onCheckedChange = { draftShowBattery = it }
                )

                Button(
                    onClick = {
                        onUpdateClockCustomization(
                            draftShowDate,
                            draftShowAlarm,
                            draftShowMiniWeather,
                            draftShowBattery,
                            draftClockSize,
                            draftFontStyle,
                            draftFontWeight,
                            draftColorPreset,
                            draftCustomLabel.trim(),
                            draftUse24Hour
                        )
                    },
                    enabled = hasPendingClockChanges,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BuroAmber,
                        contentColor = BuroObsidian,
                        disabledContainerColor = Color.White.copy(alpha = 0.08f),
                        disabledContentColor = BuroMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apply_clock_customization_button")
                ) {
                    Text(
                        text = if (hasPendingClockChanges) "Aplicar diseño del reloj" else "Diseño aplicado",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            SetupSectionCard(title = "Píldora superior centrada") {
                Text(
                    text = "Centrada arriba, un solo estado a la vez (Temporizador > Música > Batería) sin duplicar lo visible.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BuroMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CameraIslandMode.entries.forEach { mode ->
                        val selected = mode == settings.cameraIslandMode
                        Surface(
                            onClick = { onSelectCameraIslandMode(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }
            }

            SetupSectionCard(title = "Sensor de luz y modo noche") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.LightMode, contentDescription = null, tint = BuroAmber, modifier = Modifier.size(18.dp))
                    Text(
                        text = when {
                            !hasLightSensor -> "Sin sensor de luz; siempre en modo Normal."
                            currentLux == null -> "Leyendo sensor de luz…"
                            else -> "Lectura actual: ${"%.1f".format(currentLux)} lux"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = BuroIvory
                    )
                }

                Text("Sensibilidad", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LightResponseSpeed.entries.forEach { speed ->
                        val selected = speed == settings.lightResponseSpeed
                        Surface(
                            onClick = { onSelectLightSpeed(speed) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(speed.label, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                val activeThreshold = settings.customNightLuxThreshold ?: settings.lightResponseSpeed.enterNightLux
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Umbral noche: <= ${"%.1f".format(activeThreshold)} lux",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BuroIvory
                    )
                    if (settings.customNightLuxThreshold != null) {
                        TextButton(onClick = { onSetCustomNightLuxThreshold(null) }) {
                            Text("Usar auto", color = BuroAmber)
                        }
                    }
                }
                Slider(
                    value = activeThreshold.coerceIn(1f, 12f),
                    onValueChange = { next ->
                        val rounded = (next * 2f).roundToInt() / 2f
                        onSetCustomNightLuxThreshold(rounded)
                    },
                    valueRange = 1f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = BuroAmber,
                        activeTrackColor = BuroAmber,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    )
                )

                Text("Volver a rojo tras tocar la pantalla", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(10, 15, 30, 60).forEach { secs ->
                        val selected = secs == settings.nightReturnDelaySec
                        Surface(
                            onClick = { onSetNightReturnDelaySec(secs) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("${secs}s", color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                Text("Oscuridad total antes de dormir", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 2, 3, 5).forEach { mins ->
                        val selected = mins == settings.sleepTimeoutMinutes
                        Surface(
                            onClick = { onSelectSleepTimeout(mins) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("${mins}m", color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }
            }
        }

        SettingsTab.MUSIC -> {
            SetupSectionCard(title = "Sesión multimedia y letras") {
                PermissionActionRow(
                    label = "Acceso a notificaciones (YouTube Music / Spotify)",
                    granted = permissions.hasNotificationListenerAccess,
                    buttonText = "Abrir ajuste",
                    onAction = onOpenNotificationListenerSettings,
                    secondaryButtonText = "Comprobar",
                    onSecondaryAction = onRefreshMediaSession
                )
                Text(
                    text = if (music.isSampleData) {
                        "Sin reproducción activa detectada."
                    } else {
                        "Reproduciendo: ${music.title} — ${music.artist}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (music.isSampleData) BuroMuted else BuroSuccess
                )
            }

            SetupSectionCard(title = "Luces al ritmo de la música") {
                PermissionActionRow(
                    label = "Audio del sistema (Visualizer / micrófono)",
                    granted = permissions.hasRecordAudio,
                    buttonText = "Conceder",
                    onAction = onRequestRecordAudioPermission
                )
                Text(
                    text = musicReactorStatus,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BuroMuted
                )

                Text("Paleta de color", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MusicLightPalette.entries.forEach { pal ->
                        val selected = pal == settings.musicLightPalette
                        Surface(
                            onClick = {
                                onUpdateMusicLightConfig(pal, settings.musicLightStyle, settings.musicLightSensitivity)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(pal.label, style = MaterialTheme.typography.labelLarge, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                Text("Estilo del ritmo", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MusicLightStyle.entries.forEach { style ->
                        val selected = style == settings.musicLightStyle
                        Surface(
                            onClick = {
                                onUpdateMusicLightConfig(settings.musicLightPalette, style, settings.musicLightSensitivity)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(style.label, style = MaterialTheme.typography.labelLarge, color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }

                CalibrationSliderRow(
                    label = "Sensibilidad al golpe",
                    valueText = "${"%.1f".format(settings.musicLightSensitivity)}x",
                    value = settings.musicLightSensitivity,
                    valueRange = 0.5f..1.6f,
                    onValueChange = { next ->
                        onUpdateMusicLightConfig(
                            settings.musicLightPalette,
                            settings.musicLightStyle,
                            (next * 10f).roundToInt() / 10f
                        )
                    }
                )
            }
        }

        SettingsTab.LIGHTS -> {
            SetupSectionCard(title = "Tira LED BJ_LED_M (0000EE01)") {
                PermissionActionRow(
                    label = "Permisos Bluetooth (SCAN / CONNECT)",
                    granted = permissions.hasBlePermissions,
                    buttonText = "Conceder",
                    onAction = onRequestBlePermissions
                )
                StatusBadge(
                    ok = bleConnectionState == BleConnectionState.CONNECTED,
                    okText = "Conectada (${settings.savedLedName ?: "BJ_LED_M"})",
                    pendingText = bleConnectionState.label
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onScanBle,
                        colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buscar / Conectar")
                    }
                    if (bleConnectionState == BleConnectionState.CONNECTED) {
                        OutlinedButton(
                            onClick = onDisconnectBle,
                            border = BorderStroke(1.dp, BuroCardBorder),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Desconectar", color = BuroMuted)
                        }
                    }
                }
                if (bleLastError != null) {
                    Text(bleLastError, style = MaterialTheme.typography.bodyMedium, color = BuroError)
                }
                if (bleDevices.isNotEmpty() && bleConnectionState != BleConnectionState.CONNECTED) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bleDevices.take(5).forEach { dev ->
                            Surface(
                                onClick = { onConnectBleDevice(dev.address, dev.name) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, BuroCardBorder),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text("${dev.name} (${dev.rssi})", color = BuroIvory)
                                }
                            }
                        }
                    }
                }
            }

            SetupSectionCard(title = "Calibración de colores reales (Gamma y RGB)") {
                val cal = settings.ledCalibration
                CalibrationSliderRow(
                    label = "Gamma",
                    valueText = "${"%.1f".format(cal.gamma)}",
                    value = cal.gamma,
                    valueRange = 1.4f..2.8f,
                    onValueChange = { onUpdateLedCalibration(cal.copy(gamma = (it * 10f).roundToInt() / 10f)) }
                )
                CalibrationSliderRow(
                    label = "Rojo",
                    valueText = "${(cal.redGain * 100).roundToInt()}%",
                    value = cal.redGain,
                    valueRange = 0.45f..1f,
                    onValueChange = { onUpdateLedCalibration(cal.copy(redGain = (it * 20f).roundToInt() / 20f)) }
                )
                CalibrationSliderRow(
                    label = "Verde",
                    valueText = "${(cal.greenGain * 100).roundToInt()}%",
                    value = cal.greenGain,
                    valueRange = 0.40f..1f,
                    onValueChange = { onUpdateLedCalibration(cal.copy(greenGain = (it * 20f).roundToInt() / 20f)) }
                )
                CalibrationSliderRow(
                    label = "Azul",
                    valueText = "${(cal.blueGain * 100).roundToInt()}%",
                    value = cal.blueGain,
                    valueRange = 0.40f..1f,
                    onValueChange = { onUpdateLedCalibration(cal.copy(blueGain = (it * 20f).roundToInt() / 20f)) }
                )

                Text("Probar en tira", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Blanco" to 0xFFFFFFFF.toInt(),
                        "Ámbar" to 0xFFFF9838.toInt(),
                        "Azul" to 0xFF64B5F6.toInt(),
                        "Rojo" to 0xFFE53935.toInt()
                    ).forEach { (name, argb) ->
                        OutlinedButton(
                            onClick = { onTestCalibrationColor(argb) },
                            border = BorderStroke(1.dp, BuroCardBorder),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text(name, color = BuroIvory, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    TextButton(
                        onClick = { onUpdateLedCalibration(LedColorCalibration()) },
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Restaurar", color = BuroAmber)
                    }
                }
            }
        }

        SettingsTab.ALARM_SUNRISE -> {
            SetupSectionCard(title = "Próxima alarma del sistema") {
                PermissionActionRow(
                    label = if (nextAlarm.isEnabled) {
                        "Alarma: ${nextAlarm.formattedTime} (${nextAlarm.remainingText})"
                    } else {
                        "Sin alarma programada en el reloj del sistema"
                    },
                    granted = nextAlarm.isEnabled,
                    buttonText = "Abrir Reloj",
                    onAction = onOpenSystemClock,
                    secondaryButtonText = "Comprobar",
                    onSecondaryAction = onRefreshAlarm
                )
            }

            SetupSectionCard(title = "Alarma de amanecer con tira LED") {
                SettingToggleRow(
                    label = "Encender luz gradual antes de la alarma",
                    checked = settings.sunriseAlarmEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSunriseAlarm(enabled, settings.sunriseLeadMinutes)
                    }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PermissionActionRow(
                        label = "Alarmas exactas (para disparar a la hora exacta)",
                        granted = permissions.hasExactAlarmPermission,
                        buttonText = "Abrir ajuste",
                        onAction = onOpenExactAlarmSettings
                    )
                }
                Text("Anticipación del amanecer", style = MaterialTheme.typography.labelLarge, color = BuroMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 5, 10, 15).forEach { mins ->
                        val selected = mins == settings.sunriseLeadMinutes
                        Surface(
                            onClick = { onUpdateSunriseAlarm(settings.sunriseAlarmEnabled, mins) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("${mins}m", color = if (selected) BuroAmber else BuroIvory)
                            }
                        }
                    }
                }
            }
        }

        SettingsTab.AUTO_DOCK -> {
            SetupSectionCard(title = "Activación automática al cargar") {
                SettingToggleRow(
                    label = "Abrir en horizontal al cargar y cerrar al desconectar",
                    checked = settings.autoDockEnabled,
                    onCheckedChange = onToggleAutoDock
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionActionRow(
                        label = "Notificaciones del servicio de carga",
                        granted = permissions.hasPostNotifications,
                        buttonText = "Conceder",
                        onAction = onRequestPostNotifications,
                        secondaryButtonText = if (!permissions.hasPostNotifications) "Ajustes" else null,
                        onSecondaryAction = if (!permissions.hasPostNotifications) onOpenAppDetailsSettings else null
                    )
                }

                PermissionActionRow(
                    label = "Mostrar sobre otras apps (Overlay)",
                    granted = permissions.hasOverlayPermission,
                    buttonText = "Abrir ajuste",
                    onAction = onOpenOverlaySettings
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    PermissionActionRow(
                        label = "Pantalla completa sobre bloqueo (fullScreenIntent)",
                        granted = permissions.hasFullScreenIntentPermission,
                        buttonText = "Abrir ajuste",
                        onAction = onOpenFullScreenIntentSettings
                    )
                }

                PermissionActionRow(
                    label = "Protector de pantalla (DreamService)",
                    granted = permissions.isDreamServiceEnabled,
                    buttonText = "Abrir ajuste",
                    onAction = onOpenDreamSettings
                )

                PermissionActionRow(
                    label = "Sin optimización de batería (OPPO / ColorOS)",
                    granted = permissions.isIgnoringBatteryOptimizations,
                    buttonText = "Permitir en segundo plano",
                    onAction = onOpenBatteryOptimizationSettings
                )
            }
        }

        SettingsTab.ADVANCED -> {
            var showTechnicalTools by remember { mutableStateOf(false) }

            SetupSectionCard(title = "Versión y actualización OTA") {
                Text(
                    text = "Instalada: v${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BuroIvory
                )
                PermissionActionRow(
                    label = "Instalar apps desconocidas",
                    granted = permissions.hasInstallUnknownApps,
                    buttonText = "Abrir ajuste",
                    onAction = onOpenInstallUnknownAppsSettings
                )
                OtaStatusRow(
                    otaStatus = otaStatus,
                    onCheckUpdates = onCheckOtaUpdates,
                    onDownloadAndInstall = onDownloadAndInstallOta
                )
            }

            Surface(
                onClick = { showTechnicalTools = !showTechnicalTools },
                shape = RoundedCornerShape(16.dp),
                color = if (showTechnicalTools) BuroAmber.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, if (showTechnicalTools) BuroAmber else BuroCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_advanced_menu_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (showTechnicalTools) BuroAmber else BuroMuted,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = "Herramientas técnicas",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (showTechnicalTools) BuroAmber else BuroIvory
                            )
                            Text(
                                text = if (showTechnicalTools) "Ocultar pruebas, sondas, BLE y registros" else "Pruebas Mini Alma, diagnóstico en vivo, BLE y log",
                                style = MaterialTheme.typography.labelSmall,
                                color = BuroMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showTechnicalTools) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showTechnicalTools) "Contraer herramientas técnicas" else "Desplegar herramientas técnicas",
                        tint = if (showTechnicalTools) BuroAmber else BuroMuted
                    )
                }
            }

            if (showTechnicalTools) {
                MiniAlmaQaTestCard()

                SetupSectionCard(title = "Diagnóstico en vivo") {
                    val liveIsLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val miniAlmaSnap by MiniAlmaPreloader.snapshot.collectAsStateWithLifecycle()
                    val overlayOk = permissions.hasOverlayPermission
                    val fullScreenOk = permissions.hasFullScreenIntentPermission
                    val batteryOk = permissions.isIgnoringBatteryOptimizations
                    val motionText = when {
                        !dockDiagnostics.hasAccelSample -> "Sin muestra aún"
                        dockDiagnostics.isStill -> "En reposo (${dockDiagnostics.secondsSinceLastMotion ?: 0}s quieto)"
                        else -> "En movimiento (${dockDiagnostics.secondsSinceLastMotion ?: 0}s · Δ=${"%.2f".format(dockDiagnostics.lastAccelDelta)})"
                    }
                    DiagnosticStatusLine("Servicio monitor", if (dockDiagnostics.isServiceRunning) "Activo" else "Detenido", dockDiagnostics.isServiceRunning)
                    DiagnosticStatusLine("Cargador conectado", if (dockDiagnostics.isCharging) "Sí" else "No", dockDiagnostics.isCharging)
                    DiagnosticStatusLine("Orientación sistema", if (liveIsLandscape) "Horizontal" else "Vertical", liveIsLandscape)
                    DiagnosticStatusLine(
                        "Sensor físico",
                        if (!dockDiagnostics.hasAccelSample) "Esperando muestra…"
                        else if (dockDiagnostics.isPhysicalLandscape) "Horizontal" else "Vertical",
                        dockDiagnostics.hasAccelSample && dockDiagnostics.isPhysicalLandscape
                    )
                    DiagnosticStatusLine("Acelerómetro", if (dockDiagnostics.isSensorListening) "Leyendo (~200 ms)" else "En pausa", dockDiagnostics.isSensorListening)
                    DiagnosticStatusLine("Movimiento / reposo", motionText, dockDiagnostics.isStill)
                    DiagnosticStatusLine(
                        "Ventana rápida 60s",
                        dockDiagnostics.surveillanceWindowRemainingSec?.let { "${it}s" } ?: if (dockDiagnostics.isCharging && dockDiagnostics.isSensorListening) "Vigilancia baja" else "Inactiva",
                        dockDiagnostics.surveillanceWindowRemainingSec != null || (dockDiagnostics.isCharging && dockDiagnostics.isSensorListening)
                    )
                    DiagnosticStatusLine("Bloqueo de pantalla", if (dockDiagnostics.isDeviceLocked) "Bloqueada" else "Desbloqueada", true)
                    DiagnosticStatusLine("Estado de pantalla", if (dockDiagnostics.isInteractive) "Encendida" else "Apagada", true)
                    DiagnosticStatusLine(
                        "Auto-apertura",
                        dockDiagnostics.autoDockBlockReason,
                        dockDiagnostics.autoDockBlockReason.startsWith("Listo")
                    )
                    DiagnosticStatusLine("Permiso overlay", if (overlayOk) "Concedido" else "Falta", overlayOk)
                    DiagnosticStatusLine("Pantalla completa (fullScreenIntent)", if (fullScreenOk) "Concedido" else "Falta", fullScreenOk)
                    DiagnosticStatusLine("Protector DreamService", if (permissions.isDreamServiceEnabled) "Activo" else "No elegido", permissions.isDreamServiceEnabled)
                    DiagnosticStatusLine("Sin ahorro de batería", if (batteryOk) "Sí" else "Falta", batteryOk)
                    Text(
                        text = "Muestreo: SENSOR_DELAY_NORMAL (~200 ms, ~5 Hz). Reposo: ΔL1 ≤ 1.35 m/s² durante 2.4 s + 4 lecturas de confirmación (1.6 s).",
                        style = MaterialTheme.typography.bodySmall,
                        color = BuroMuted
                    )
                    DiagnosticStatusLine(
                        "Mini Alma (.riv precargado)",
                        when {
                            miniAlmaSnap.isReady -> "Lista (${miniAlmaSnap.rivLoadDurationMs ?: 0} ms)"
                            miniAlmaSnap.isAssetMissing -> "Falta recurso"
                            miniAlmaSnap.errorMessage != null -> "Error"
                            else -> "Cargando…"
                        },
                        miniAlmaSnap.isReady
                    )
                    Text(
                        text = "Última apertura Mini Alma: ${miniAlmaSnap.lastEntrySummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BuroMuted
                    )
                    Text(
                        text = "Último evento: ${dockDiagnostics.lastChargerEvent}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BuroMuted
                    )
                }

                SetupSectionCard(title = "Sonda legal MediaBrowser (solo diagnóstico)") {
                    Text(
                        text = "Consulta la API pública android.media.browse.MediaBrowser del reproductor activo sin credenciales ni APIs no oficiales.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BuroMuted
                    )
                    OutlinedButton(
                        onClick = onRunMediaBrowserProbe,
                        enabled = !isProbingMediaBrowser,
                        border = BorderStroke(1.dp, BuroAmber.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("media_browser_probe_button")
                    ) {
                        Text(
                            text = if (isProbingMediaBrowser) "Probando…" else "Probar exploración",
                            color = BuroAmber
                        )
                    }
                    DiagnosticStatusLine(
                        label = "Resultado",
                        value = mediaBrowserProbeResult.status,
                        isOk = mediaBrowserProbeResult.isAccepted == true
                    )
                    if (!mediaBrowserProbeResult.packageName.isNullOrBlank()) {
                        DiagnosticStatusLine(
                            label = "Paquete",
                            value = mediaBrowserProbeResult.packageName,
                            isOk = true
                        )
                    }
                    if (!mediaBrowserProbeResult.rootId.isNullOrBlank()) {
                        DiagnosticStatusLine(
                            label = "rootId",
                            value = mediaBrowserProbeResult.rootId,
                            isOk = true
                        )
                    }
                    if (mediaBrowserProbeResult.itemCount != null) {
                        DiagnosticStatusLine(
                            label = "Elementos raíz",
                            value = "${mediaBrowserProbeResult.itemCount}",
                            isOk = mediaBrowserProbeResult.itemCount > 0
                        )
                    }
                    Text(
                        text = mediaBrowserProbeResult.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = BuroMuted
                    )
                    if (mediaBrowserProbeResult.sampleTitles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            mediaBrowserProbeResult.sampleTitles.forEach { sample ->
                                Text(
                                    text = "• $sample",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = BuroIvory.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                SetupSectionCard(title = "Prueba visual anti-quemadura") {
                    OutlinedButton(
                        onClick = {
                            onTriggerBurnInTest()
                            onBackToNightstand()
                        },
                        border = BorderStroke(1.dp, BuroAmber.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("burn_in_visible_test_button")
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = BuroAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Probar patrón visible 5s en el reloj", color = BuroAmber)
                    }
                }

                SystemOtaAndLogsSection(
                    permissions = permissions,
                    otaStatus = otaStatus,
                    diagnosticLogs = diagnosticLogs,
                    lastCrashSummary = lastCrashSummary,
                    bleConnectionState = bleConnectionState,
                    bleWritableChars = bleWritableChars,
                    bleSelectedWriteChar = bleSelectedWriteChar,
                    bleProtocol = bleProtocol,
                    bleLogs = bleLogs,
                    onOpenUnknownApps = onOpenInstallUnknownAppsSettings,
                    onCheckUpdates = onCheckOtaUpdates,
                    onDownloadAndInstall = onDownloadAndInstallOta,
                    onSelectBleWriteChar = onSelectBleWriteChar,
                    onSelectBleProtocol = onSelectBleProtocol,
                    onTestLedPower = onTestLedPower,
                    onTestLedWarmColor = onTestLedWarmColor,
                    onResetConfiguration = onResetConfiguration,
                    onClearLogs = onClearLogs,
                    showOtaCard = false
                )
            }
        }
    }
}

@Composable
private fun CalibrationSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = BuroIvory)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = BuroAmber)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = BuroAmber,
                activeTrackColor = BuroAmber,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

@Composable
private fun DiagnosticStatusLine(
    label: String,
    value: String,
    isOk: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BuroMuted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = if (isOk) BuroSuccess else BuroAmber)
    }
}

@Composable
fun SystemOtaAndLogsSection(
    permissions: PermissionStatusSnapshot,
    otaStatus: OtaStatus,
    diagnosticLogs: List<String>,
    lastCrashSummary: String?,
    bleConnectionState: BleConnectionState,
    bleWritableChars: List<BleGattCharInfo>,
    bleSelectedWriteChar: String?,
    bleProtocol: BleProtocolVariant,
    bleLogs: List<BleLogEntry>,
    onOpenUnknownApps: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: (RemoteVersionInfo) -> Unit,
    onSelectBleWriteChar: (String) -> Unit,
    onSelectBleProtocol: (BleProtocolVariant) -> Unit,
    onTestLedPower: (Boolean) -> Unit,
    onTestLedWarmColor: () -> Unit,
    onResetConfiguration: () -> Unit,
    onClearLogs: () -> Unit,
    showOtaCard: Boolean = true
) {
    var showBleAdvanced by remember { mutableStateOf(false) }

    if (showOtaCard) {
        SetupSectionCard(title = "Versión y actualización OTA") {
            Text(
                text = "Instalada: v${BuildConfig.VERSION_NAME} (código ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodyLarge,
                color = BuroIvory
            )

            PermissionActionRow(
                label = "Instalar apps desconocidas",
                granted = permissions.hasInstallUnknownApps,
                buttonText = "Abrir ajuste",
                onAction = onOpenUnknownApps
            )

            OtaStatusRow(
                otaStatus = otaStatus,
                onCheckUpdates = onCheckUpdates,
                onDownloadAndInstall = onDownloadAndInstall
            )
        }
    }

    SetupSectionCard(title = "Avanzado") {
        Surface(
            onClick = { showBleAdvanced = !showBleAdvanced },
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.05f),
            border = BorderStroke(1.dp, BuroCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ble_advanced_toggle")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = BuroAmber, modifier = Modifier.size(18.dp))
                    Text("Diagnóstico BLE (BJ_LED_M)", style = MaterialTheme.typography.labelLarge, color = BuroIvory)
                }
                Icon(
                    imageVector = if (showBleAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = BuroMuted
                )
            }
        }

        if (showBleAdvanced) {
            Text(
                text = "Estado: ${bleConnectionState.label} · Característica fija por defecto: 0000EE01",
                style = MaterialTheme.typography.bodyMedium,
                color = BuroMuted
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BleProtocolVariant.entries.forEach { variant ->
                    val selected = variant == bleProtocol
                    Surface(
                        onClick = { onSelectBleProtocol(variant) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(variant.label, style = MaterialTheme.typography.labelMedium, color = BuroIvory)
                        }
                    }
                }
                bleWritableChars.forEach { ch ->
                    val selected = ch.uuid.equals(bleSelectedWriteChar, ignoreCase = true)
                    Surface(
                        onClick = { onSelectBleWriteChar(ch.uuid) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BuroSuccess.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, if (selected) BuroSuccess else BuroCardBorder),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "${ch.uuid.take(8).uppercase()} (${ch.propertiesText})",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) BuroSuccess else BuroIvory
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onTestLedPower(true) },
                    border = BorderStroke(1.dp, BuroCardBorder),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("Probar ON", style = MaterialTheme.typography.labelMedium, color = BuroIvory) }

                OutlinedButton(
                    onClick = { onTestLedPower(false) },
                    border = BorderStroke(1.dp, BuroCardBorder),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("Probar OFF", style = MaterialTheme.typography.labelMedium, color = BuroIvory) }

                OutlinedButton(
                    onClick = onTestLedWarmColor,
                    border = BorderStroke(1.dp, BuroCardBorder),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("Ámbar", style = MaterialTheme.typography.labelMedium, color = BuroAmber) }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp, max = 160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF06080D))
                    .border(1.dp, BuroCardBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (bleLogs.isEmpty()) {
                    Text(
                        text = "Log BLE vacío.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = BuroMuted
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(bleLogs.takeLast(40).reversed()) { entry ->
                            Text(
                                text = "${entry.timestamp} ${entry.message}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = if (entry.isError) BuroError else BuroIvory.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Mantenimiento y registros permanecen dentro de la sección Avanzado colapsada.
            Text(
                text = "Mantenimiento y registro de eventos",
                style = MaterialTheme.typography.titleSmall,
                color = BuroIvory,
                modifier = Modifier.padding(top = 8.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onResetConfiguration,
                    border = BorderStroke(1.dp, BuroError.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_configuration_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = BuroError, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reiniciar configuración", color = BuroError)
                }

                OutlinedButton(
                    onClick = onClearLogs,
                    border = BorderStroke(1.dp, BuroCardBorder),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = BuroMuted, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Limpiar log", color = BuroMuted)
                }
            }

            if (lastCrashSummary != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BuroError.copy(alpha = 0.14f))
                        .border(1.dp, BuroError.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = lastCrashSummary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = BuroError
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp, max = 200.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF06080D))
                    .border(1.dp, BuroCardBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (diagnosticLogs.isEmpty()) {
                    Text(
                        text = "Sin eventos registrados.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = BuroMuted
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(diagnosticLogs.reversed()) { line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = if (line.contains("ERROR") || line.contains("CRASH")) BuroError else BuroIvory.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }
}
