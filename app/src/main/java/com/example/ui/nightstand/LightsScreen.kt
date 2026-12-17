package com.example.ui.nightstand

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroCardScrim
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSuccess

private val LedPresetColors = listOf(
    0xFFFF9838.toInt(), // Ámbar buró
    0xFFFF6E40.toInt(), // Terracota
    0xFFE53935.toInt(), // Rojo noche
    0xFFFFB74D.toInt(), // Vela cálida
    0xFFF5F2EB.toInt(), // Blanco cálido
    0xFF64B5F6.toInt(), // Azul frío
    0xFF4DB6AC.toInt(), // Verde suave
    0xFF9575CD.toInt()  // Lavanda
)

@Composable
fun LightsScreen(
    ambientMode: AmbientLightMode,
    isLedOn: Boolean,
    selectedColorArgb: Int,
    secondaryColorArgb: Int,
    brightness: Float,
    ledTimerRemainingSec: Int?,
    activeEffect: LedEffectType,
    effectSpeed: LedEffectSpeed,
    connectionState: BleConnectionState,
    connectedName: String?,
    discoveredDevices: List<BleDiscoveredDevice>,
    lastError: String?,
    hasBlePermissions: Boolean,
    requiredBlePermissions: Array<String>,
    onScanOrReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onTogglePower: () -> Unit,
    onChangeColorAndBrightness: (Int, Float) -> Unit,
    onSelectSecondaryColor: (Int) -> Unit,
    onSelectTimerMinutes: (Int?) -> Unit,
    onStartEffect: (LedEffectType) -> Unit,
    onStopEffect: () -> Unit,
    onSelectEffectSpeed: (LedEffectSpeed) -> Unit,
    modifier: Modifier = Modifier
) {
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            onScanOrReconnect()
        }
    }

    val primaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory
    val secondaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.65f) else BuroMuted
    val accent = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
    val panelBg = if (ambientMode == AmbientLightMode.NIGHT) Color(0x99120202) else BuroCardScrim
    val panelBorder = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.25f) else BuroCardBorder

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 52.dp, end = 24.dp, top = 18.dp, bottom = 24.dp)
    ) {
        val isWide = maxWidth >= 560.dp
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left: Power, connection badge, color swatches, brightness, off-timer
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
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
                            else permissionLauncher.launch(requiredBlePermissions)
                        },
                        onDisconnect = onDisconnect,
                        onTogglePower = onTogglePower,
                        onChangeColorAndBrightness = onChangeColorAndBrightness,
                        onSelectSecondaryColor = onSelectSecondaryColor,
                        onSelectTimerMinutes = onSelectTimerMinutes
                    )
                }

                // Right: Software LED Effects + Speed + Device quick picker if disconnected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    EffectsControlSection(
                        activeEffect = activeEffect,
                        effectSpeed = effectSpeed,
                        connectionState = connectionState,
                        discoveredDevices = discoveredDevices,
                        lastError = lastError,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onStartEffect = onStartEffect,
                        onStopEffect = onStopEffect,
                        onSelectEffectSpeed = onSelectEffectSpeed,
                        onConnectDevice = onConnectDevice
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
                                else permissionLauncher.launch(requiredBlePermissions)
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
                            connectionState = connectionState,
                            discoveredDevices = discoveredDevices,
                            lastError = lastError,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            onStartEffect = onStartEffect,
                            onStopEffect = onStopEffect,
                            onSelectEffectSpeed = onSelectEffectSpeed,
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
    onChangeColorAndBrightness: (Int, Float) -> Unit,
    onSelectSecondaryColor: (Int) -> Unit,
    onSelectTimerMinutes: (Int?) -> Unit
) {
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
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Soltar", color = secondaryText, style = MaterialTheme.typography.labelMedium)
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

    // Primary color swatches (tapping cancels any running software effect)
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
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) primaryText else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable { onChangeColorAndBrightness(argb, brightness) }
                    .testTag("led_color_${argb.toUInt().toString(16)}")
            )
        }
    }

    if (showSecondaryColorRow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Color 2:",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryText
            )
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
                )
            }
        }
    }

    // Brightness slider
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "${(brightness * 100).toInt()}%",
            style = MaterialTheme.typography.titleMedium,
            color = secondaryText,
            modifier = Modifier.width(44.dp)
        )
        Slider(
            value = brightness,
            onValueChange = { next ->
                onChangeColorAndBrightness(selectedColorArgb, next)
            },
            valueRange = 0.1f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = primaryText.copy(alpha = 0.15f)
            ),
            modifier = Modifier.weight(1f)
        )
    }

    // Off Timer pills
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Temporizador",
                style = MaterialTheme.typography.labelLarge,
                color = secondaryText
            )
            if (ledTimerRemainingSec != null) {
                Text(
                    text = formatRemainingMmSs(ledTimerRemainingSec),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf<Int?>(null, 15, 30, 45, 60).forEach { mins ->
                val isSelected = when {
                    mins == null -> ledTimerRemainingSec == null
                    ledTimerRemainingSec == null -> false
                    else -> ledTimerRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60)
                }
                Surface(
                    onClick = { onSelectTimerMinutes(mins) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) accent else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("led_timer_${mins ?: 0}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = mins?.let { "${it}m" } ?: "Sin",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) accent else primaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectsControlSection(
    activeEffect: LedEffectType,
    effectSpeed: LedEffectSpeed,
    connectionState: BleConnectionState,
    discoveredDevices: List<BleDiscoveredDevice>,
    lastError: String?,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onStartEffect: (LedEffectType) -> Unit,
    onStopEffect: () -> Unit,
    onSelectEffectSpeed: (LedEffectSpeed) -> Unit,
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

    // 5 software effects arranged in compact rows
    val effects = listOf(
        LedEffectType.BREATHING,
        LedEffectType.DUAL_GRADIENT,
        LedEffectType.RAINBOW,
        LedEffectType.CANDLE,
        LedEffectType.SUNSET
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
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = effect.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) accent else primaryText
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    // Speed selector
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Velocidad",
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
