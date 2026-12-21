package com.example.ui.nightstand

import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.CinemaTone
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import com.example.ui.theme.BuroSurface
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroCardScrim
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroObsidian
import com.example.ui.theme.BuroSuccess
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val LedPresetColors = listOf(
    0xFFFF3B30.toInt(), // Rojo vivo
    0xFFFF7A00.toInt(), // Naranja
    0xFFFFC107.toInt(), // Ámbar dorado
    0xFFFFEB3B.toInt(), // Amarillo
    0xFF8BC34A.toInt(), // Verde lima
    0xFF00C853.toInt(), // Verde esmeralda
    0xFF00BFA5.toInt(), // Turquesa
    0xFF00E5FF.toInt(), // Cian
    0xFF2979FF.toInt(), // Azul vivo
    0xFF651FFF.toInt(), // Índigo violeta
    0xFFD500F9.toInt(), // Magenta
    0xFFFF4081.toInt(), // Rosa neón
    0xFFFFF4E0.toInt()  // Blanco cálido
)

@Composable
fun LightsScreen(
    isLedOn: Boolean,
    selectedColorArgb: Int,
    secondaryColorArgb: Int,
    brightness: Float,
    ledTimerRemainingSec: Int?,
    activeEffect: LedEffectType,
    effectSpeed: LedEffectSpeed,
    cinemaTone: CinemaTone = CinemaTone.RED,
    cinemaBrightness: Float = 0.14f,
    connectionState: BleConnectionState,
    connectedName: String?,
    discoveredDevices: List<BleDiscoveredDevice>,
    lastError: String?,
    hasBlePermissions: Boolean,
    requiredBlePermissions: Array<String>,
    hasRecordAudioPermission: Boolean,
    musicReactorStatus: String,
    musicLightPalette: MusicLightPalette,
    musicLightStyle: MusicLightStyle,
    musicLightSensitivity: Float,
    onRefreshPermissions: () -> Unit,
    onScanOrReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onTogglePower: () -> Unit,
    onChangeColorAndBrightness: (Int, Float, Boolean) -> Unit,
    onSelectSecondaryColor: (Int) -> Unit,
    onSelectTimerMinutes: (Int?) -> Unit,
    onStartEffect: (LedEffectType) -> Unit,
    onStopEffect: () -> Unit,
    onSelectEffectSpeed: (LedEffectSpeed) -> Unit,
    onUpdateCinemaConfig: (CinemaTone, Float) -> Unit = { _, _ -> },
    onUpdateMusicLightConfig: (MusicLightPalette, MusicLightStyle, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onRefreshPermissions()
        if (results.values.all { it }) {
            onScanOrReconnect()
        }
    }

    // Never apply night red tint to the color picker / lights screen
    val primaryText = BuroIvory
    val secondaryText = BuroMuted
    val accent = BuroAmber
    val panelBg = BuroCardScrim
    val panelBorder = BuroCardBorder

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isWide = maxWidth >= 560.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 52.dp, end = 24.dp, top = 50.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.04f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PowerColorAndTimerSection(
                        isLedOn = isLedOn,
                        selectedColorArgb = selectedColorArgb,
                        secondaryColorArgb = secondaryColorArgb,
                        showSecondaryColorRow = activeEffect == LedEffectType.DUAL_GRADIENT,
                        brightness = brightness,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        connectionState = connectionState,
                        connectedName = connectedName,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onScanOrReconnect = {
                            if (hasBlePermissions) onScanOrReconnect()
                            else blePermissionLauncher.launch(requiredBlePermissions)
                        },
                        onDisconnect = onDisconnect,
                        onTogglePower = onTogglePower,
                        onChangeColorAndBrightness = onChangeColorAndBrightness,
                        onSelectSecondaryColor = onSelectSecondaryColor,
                        onSelectTimerMinutes = onSelectTimerMinutes
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.96f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EffectsControlSection(
                        activeEffect = activeEffect,
                        effectSpeed = effectSpeed,
                        cinemaTone = cinemaTone,
                        cinemaBrightness = cinemaBrightness,
                        connectionState = connectionState,
                        discoveredDevices = discoveredDevices,
                        lastError = lastError,
                        hasRecordAudioPermission = hasRecordAudioPermission,
                        musicReactorStatus = musicReactorStatus,
                        musicLightPalette = musicLightPalette,
                        musicLightStyle = musicLightStyle,
                        musicLightSensitivity = musicLightSensitivity,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onStartEffect = onStartEffect,
                        onStopEffect = onStopEffect,
                        onSelectEffectSpeed = onSelectEffectSpeed,
                        onUpdateCinemaConfig = onUpdateCinemaConfig,
                        onUpdateMusicLightConfig = onUpdateMusicLightConfig,
                        onConnectDevice = onConnectDevice
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 18.dp, top = 54.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(panelBg)
                            .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PowerColorAndTimerSection(
                            isLedOn = isLedOn,
                            selectedColorArgb = selectedColorArgb,
                            secondaryColorArgb = secondaryColorArgb,
                            showSecondaryColorRow = activeEffect == LedEffectType.DUAL_GRADIENT,
                            brightness = brightness,
                            ledTimerRemainingSec = ledTimerRemainingSec,
                            connectionState = connectionState,
                            connectedName = connectedName,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            onScanOrReconnect = {
                                if (hasBlePermissions) onScanOrReconnect()
                                else blePermissionLauncher.launch(requiredBlePermissions)
                            },
                            onDisconnect = onDisconnect,
                            onTogglePower = onTogglePower,
                            onChangeColorAndBrightness = onChangeColorAndBrightness,
                            onSelectSecondaryColor = onSelectSecondaryColor,
                            onSelectTimerMinutes = onSelectTimerMinutes
                        )
                    }
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(panelBg)
                            .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        EffectsControlSection(
                            activeEffect = activeEffect,
                            effectSpeed = effectSpeed,
                            cinemaTone = cinemaTone,
                            cinemaBrightness = cinemaBrightness,
                            connectionState = connectionState,
                            discoveredDevices = discoveredDevices,
                            lastError = lastError,
                            hasRecordAudioPermission = hasRecordAudioPermission,
                            musicReactorStatus = musicReactorStatus,
                            musicLightPalette = musicLightPalette,
                            musicLightStyle = musicLightStyle,
                            musicLightSensitivity = musicLightSensitivity,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            onStartEffect = onStartEffect,
                            onStopEffect = onStopEffect,
                            onSelectEffectSpeed = onSelectEffectSpeed,
                            onUpdateCinemaConfig = onUpdateCinemaConfig,
                            onUpdateMusicLightConfig = onUpdateMusicLightConfig,
                            onConnectDevice = onConnectDevice
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerColorAndTimerSection(
    isLedOn: Boolean,
    selectedColorArgb: Int,
    secondaryColorArgb: Int,
    showSecondaryColorRow: Boolean,
    brightness: Float,
    ledTimerRemainingSec: Int?,
    connectionState: BleConnectionState,
    connectedName: String?,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onScanOrReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onTogglePower: () -> Unit,
    onChangeColorAndBrightness: (Int, Float, Boolean) -> Unit,
    onSelectSecondaryColor: (Int) -> Unit,
    onSelectTimerMinutes: (Int?) -> Unit
) {
    var showColorWheelDialog by remember { mutableStateOf(false) }
    var colorBeforeWheel by remember { mutableIntStateOf(selectedColorArgb) }
    var wheelPreviewArgb by remember(selectedColorArgb) { mutableIntStateOf(selectedColorArgb) }
    var timerDraftMinutes by remember { mutableIntStateOf(0) }
    val displayedTimerMins = ledTimerRemainingSec?.let { ((it + 59) / 60).coerceIn(1, 60) } ?: timerDraftMinutes

    if (showColorWheelDialog) {
        Dialog(
            onDismissRequest = {
                onChangeColorAndBrightness(colorBeforeWheel, brightness, false)
                showColorWheelDialog = false
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(BuroSurface)
                    .border(1.dp, BuroCardBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rueda de color",
                        style = MaterialTheme.typography.titleLarge,
                        color = primaryText
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(wheelPreviewArgb))
                                .border(2.dp, primaryText, CircleShape)
                        )
                        Text(
                            text = "#%06X".format(0xFFFFFF and wheelPreviewArgb),
                            style = MaterialTheme.typography.labelLarge,
                            color = secondaryText
                        )
                    }
                }

                HsvColorWheel(
                    selectedColorArgb = wheelPreviewArgb,
                    onColorChanged = { previewArgb ->
                        wheelPreviewArgb = previewArgb
                        onChangeColorAndBrightness(previewArgb, brightness, true)
                    },
                    modifier = Modifier
                        .size(196.dp)
                        .testTag("lights_color_wheel_canvas")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onChangeColorAndBrightness(colorBeforeWheel, brightness, false)
                            showColorWheelDialog = false
                        },
                        border = BorderStroke(1.dp, BuroCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lights_cancel_wheel_color")
                    ) {
                        Text("Cancelar", color = primaryText)
                    }
                    Button(
                        onClick = {
                            onChangeColorAndBrightness(wheelPreviewArgb, brightness, false)
                            showColorWheelDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = BuroObsidian
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lights_apply_wheel_color")
                    ) {
                        Text("Aplicar color", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (connectionState == BleConnectionState.SCANNING) {
                        Icons.Rounded.BluetoothSearching
                    } else {
                        Icons.Rounded.Bluetooth
                    },
                    contentDescription = "Estado tira LED",
                    tint = when (connectionState) {
                        BleConnectionState.CONNECTED -> BuroSuccess
                        BleConnectionState.ERROR -> BuroError
                        else -> secondaryText
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = connectedName ?: "BJ_LED_M",
                    style = MaterialTheme.typography.titleLarge,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (connectionState == BleConnectionState.CONNECTED) {
                    if (isLedOn) "Encendida" else "Apagada"
                } else {
                    connectionState.label
                },
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryText
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (connectionState != BleConnectionState.CONNECTED) {
                OutlinedButton(
                    onClick = onScanOrReconnect,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ble_scan_button")
                ) {
                    Text("Conectar", color = accent, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = onDisconnect,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ble_disconnect_button")
                ) {
                    Text("Desconectar", color = secondaryText, style = MaterialTheme.typography.labelMedium)
                }
            }

            Surface(
                onClick = onTogglePower,
                shape = RoundedCornerShape(16.dp),
                color = if (isLedOn) accent else Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, if (isLedOn) accent else Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("lights_power_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Encender o apagar tira",
                        tint = if (isLedOn) Color(0xFF0A0D12) else primaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isLedOn) "Apagar" else "Encender",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLedOn) Color(0xFF0A0D12) else primaryText
                    )
                }
            }
        }
    }

    // Color presets inline + popup Rueda button
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Colores rápidos",
                style = MaterialTheme.typography.labelLarge,
                color = secondaryText
            )
            Surface(
                onClick = {
                    colorBeforeWheel = selectedColorArgb
                    wheelPreviewArgb = selectedColorArgb
                    showColorWheelDialog = true
                },
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.07f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .testTag("lights_color_wheel_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ColorLens,
                        contentDescription = "Abrir rueda de color",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Rueda",
                        style = MaterialTheme.typography.labelMedium,
                        color = primaryText
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LedPresetColors.forEach { argb ->
                val selected = argb == selectedColorArgb
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) primaryText else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable {
                            wheelPreviewArgb = argb
                            onChangeColorAndBrightness(argb, brightness, false)
                        }
                        .testTag("led_color_${argb.toUInt().toString(16)}")
                )
            }
        }
    }

    if (showSecondaryColorRow) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Color 2 (degradado)",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryText
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LedPresetColors.forEach { argb ->
                    val selected = argb == secondaryColorArgb
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) primaryText else Color.White.copy(alpha = 0.22f),
                                shape = CircleShape
                            )
                            .clickable { onSelectSecondaryColor(argb) }
                            .testTag("led_secondary_color_${argb.toUInt().toString(16)}")
                    )
                }
            }
        }
    }

    // Brightness slider with spacious horizontal & vertical breathing room
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Brillo",
                style = MaterialTheme.typography.labelLarge,
                color = secondaryText
            )
            Text(
                text = "${(brightness * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
        }
        Slider(
            value = brightness,
            onValueChange = { next ->
                onChangeColorAndBrightness(selectedColorArgb, next, true)
            },
            onValueChangeFinished = {
                onChangeColorAndBrightness(selectedColorArgb, brightness, false)
            },
            valueRange = 0.05f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = primaryText.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .testTag("lights_brightness_slider")
        )
    }

    // Off-timer: 5-minute steps slider (0 = Sin, 5m..60m) with sunset fade-down and clear non-overlapping ticks
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Apagado (atardecer)",
                style = MaterialTheme.typography.labelLarge,
                color = secondaryText
            )
            Text(
                text = ledTimerRemainingSec?.let { formatRemainingMmSs(it) }
                    ?: if (displayedTimerMins == 0) "Sin" else "${displayedTimerMins}m",
                style = MaterialTheme.typography.titleMedium,
                color = if (ledTimerRemainingSec != null) accent else secondaryText,
                modifier = Modifier.testTag("lights_timer_readout")
            )
        }
        Slider(
            value = displayedTimerMins.toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(0, 60)
                timerDraftMinutes = snapped
                onSelectTimerMinutes(if (snapped == 0) null else snapped)
            },
            valueRange = 0f..60f,
            steps = 11,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = primaryText.copy(alpha = 0.16f),
                activeTickColor = Color(0xFF0A0D12).copy(alpha = 0.65f),
                inactiveTickColor = primaryText.copy(alpha = 0.42f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .testTag("lights_timer_slider")
        )
    }
}

@Composable
private fun EffectsControlSection(
    activeEffect: LedEffectType,
    effectSpeed: LedEffectSpeed,
    cinemaTone: CinemaTone,
    cinemaBrightness: Float,
    connectionState: BleConnectionState,
    discoveredDevices: List<BleDiscoveredDevice>,
    lastError: String?,
    hasRecordAudioPermission: Boolean,
    musicReactorStatus: String,
    musicLightPalette: MusicLightPalette,
    musicLightStyle: MusicLightStyle,
    musicLightSensitivity: Float,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onStartEffect: (LedEffectType) -> Unit,
    onStopEffect: () -> Unit,
    onSelectEffectSpeed: (LedEffectSpeed) -> Unit,
    onUpdateCinemaConfig: (CinemaTone, Float) -> Unit,
    onUpdateMusicLightConfig: (MusicLightPalette, MusicLightStyle, Float) -> Unit,
    onConnectDevice: (String, String) -> Unit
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
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Efectos",
                style = MaterialTheme.typography.titleLarge,
                color = primaryText
            )
        }

        if (activeEffect != LedEffectType.NONE) {
            OutlinedButton(
                onClick = onStopEffect,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("stop_led_effect_button")
            ) {
                Icon(Icons.Rounded.Stop, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Detener", color = accent, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (connectionState != BleConnectionState.CONNECTED && discoveredDevices.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            discoveredDevices.take(4).forEach { dev ->
                Surface(
                    onClick = { onConnectDevice(dev.address, dev.name) },
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier.height(44.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(dev.name, style = MaterialTheme.typography.labelLarge, color = primaryText)
                    }
                }
            }
        }
    }

    if (lastError != null) {
        Text(
            text = lastError,
            style = MaterialTheme.typography.bodyMedium,
            color = BuroError,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    val effects = listOf(
        LedEffectType.BREATHING,
        LedEffectType.DUAL_GRADIENT,
        LedEffectType.RAINBOW,
        LedEffectType.SUNSET,
        LedEffectType.SUNRISE,
        LedEffectType.SUNSET_SUNRISE_CYCLE,
        LedEffectType.CINEMA,
        LedEffectType.MUSIC_SYNC
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        effects.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { effect ->
                    val selected = activeEffect == effect
                    Surface(
                        onClick = {
                            if (selected) onStopEffect() else onStartEffect(effect)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("led_effect_${effect.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = effect.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) accent else primaryText,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (activeEffect == LedEffectType.CINEMA) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Modo Cine · Luz fija tenue (10%–20%)",
                style = MaterialTheme.typography.labelLarge,
                color = primaryText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CinemaTone.entries.forEach { tone ->
                    val selected = tone == cinemaTone
                    Surface(
                        onClick = { onUpdateCinemaConfig(tone, cinemaBrightness) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(tone.colorArgb).copy(alpha = 0.26f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) Color(tone.colorArgb) else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("cinema_tone_${tone.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(tone.colorArgb))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tone.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) primaryText else secondaryText
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Brillo ${(cinemaBrightness * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText,
                    modifier = Modifier.width(74.dp)
                )
                Slider(
                    value = cinemaBrightness.coerceIn(0.10f, 0.20f),
                    onValueChange = { next ->
                        val rounded = (next * 100f).roundToInt() / 100f
                        onUpdateCinemaConfig(cinemaTone, rounded.coerceIn(0.10f, 0.20f))
                    },
                    valueRange = 0.10f..0.20f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(cinemaTone.colorArgb),
                        activeTrackColor = Color(cinemaTone.colorArgb),
                        inactiveTrackColor = primaryText.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("cinema_brightness_slider")
                )
            }
        }
    }

    if (activeEffect == LedEffectType.MUSIC_SYNC) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = musicReactorStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!hasRecordAudioPermission) {
                    Text(
                        text = "Activa el permiso de audio en Ajustes → Música para captar el ritmo real.",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Paleta de color",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MusicLightPalette.entries.forEach { pal ->
                        val selected = pal == musicLightPalette
                        Surface(
                            onClick = { onUpdateMusicLightConfig(pal, musicLightStyle, musicLightSensitivity) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(pal.label, style = MaterialTheme.typography.labelMedium, color = if (selected) accent else primaryText)
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Estilo del ritmo",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MusicLightStyle.entries.forEach { style ->
                        val selected = style == musicLightStyle
                        Surface(
                            onClick = { onUpdateMusicLightConfig(musicLightPalette, style, musicLightSensitivity) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(style.label, style = MaterialTheme.typography.labelMedium, color = if (selected) accent else primaryText)
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sensibilidad al golpe",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText
                    )
                    Text(
                        text = "${"%.1f".format(musicLightSensitivity)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
                Slider(
                    value = musicLightSensitivity.coerceIn(0.5f, 1.6f),
                    onValueChange = { next ->
                        onUpdateMusicLightConfig(
                            musicLightPalette,
                            musicLightStyle,
                            (next * 10f).roundToInt() / 10f
                        )
                    },
                    valueRange = 0.5f..1.6f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                )
            }
        }
    }

    if (activeEffect != LedEffectType.MUSIC_SYNC && activeEffect != LedEffectType.CINEMA) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Velocidad del efecto",
                style = MaterialTheme.typography.labelLarge,
                color = secondaryText
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LedEffectSpeed.entries.forEach { speed ->
                    val selected = speed == effectSpeed
                    Surface(
                        onClick = { onSelectEffectSpeed(speed) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) accent else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("led_effect_speed_${speed.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = speed.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) accent else primaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HsvColorWheel(
    selectedColorArgb: Int,
    onColorChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialHsv = remember(selectedColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(selectedColorArgb, it) }
    }
    var hue by remember(selectedColorArgb) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(selectedColorArgb) { mutableFloatStateOf(initialHsv[1]) }

    fun updateFromOffset(pos: Offset, width: Float, height: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f).coerceAtLeast(1f)
        val dx = pos.x - cx
        val dy = pos.y - cy
        val angleRad = atan2(dy, dx)
        var angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()
        if (angleDeg < 0f) angleDeg += 360f
        val distance = hypot(dx, dy)
        val nextSat = (distance / radius).coerceIn(0f, 1f)
        hue = angleDeg
        sat = nextSat
        onColorChanged(AndroidColor.HSVToColor(floatArrayOf(angleDeg, nextSat, 1f)))
    }

    val hueSweep = remember {
        Brush.sweepGradient(
            colors = listOf(
                Color.Red,
                Color.Yellow,
                Color.Green,
                Color.Cyan,
                Color.Blue,
                Color.Magenta,
                Color.Red
            )
        )
    }

    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    updateFromOffset(offset, size.width.toFloat(), size.height.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    updateFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
                }
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        drawCircle(brush = hueSweep, radius = radius, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.28f),
            radius = radius - 1.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        val rad = Math.toRadians(hue.toDouble())
        val knobX = center.x + (cos(rad) * sat * (radius - 6.dp.toPx())).toFloat()
        val knobY = center.y + (sin(rad) * sat * (radius - 6.dp.toPx())).toFloat()
        drawCircle(
            color = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, 1f))),
            radius = 8.dp.toPx(),
            center = Offset(knobX, knobY)
        )
        drawCircle(
            color = Color.White,
            radius = 8.dp.toPx(),
            center = Offset(knobX, knobY),
            style = Stroke(width = 2.5.dp.toPx())
        )
    }
}
