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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.PowerSettingsNew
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BleGattCharInfo
import com.example.model.BleLogEntry
import com.example.model.BleProtocolVariant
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
    brightness: Float,
    ledTimerRemainingSec: Int?,
    connectionState: BleConnectionState,
    connectedName: String?,
    discoveredDevices: List<BleDiscoveredDevice>,
    writableChars: List<BleGattCharInfo>,
    selectedWriteCharUuid: String?,
    protocolVariant: BleProtocolVariant,
    logs: List<BleLogEntry>,
    lastError: String?,
    hasBlePermissions: Boolean,
    requiredBlePermissions: Array<String>,
    onScanOrReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onTogglePower: () -> Unit,
    onSendPower: (Boolean) -> Unit,
    onChangeColorAndBrightness: (Int, Float) -> Unit,
    onSelectTimerMinutes: (Int?) -> Unit,
    onSelectWriteChar: (String) -> Unit,
    onSelectProtocol: (BleProtocolVariant) -> Unit,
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
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        val isWide = maxWidth >= 560.dp
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left: Power, Colors, Brightness, Off-Timer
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
                    PowerAndTimerSection(
                        isLedOn = isLedOn,
                        selectedColorArgb = selectedColorArgb,
                        brightness = brightness,
                        ledTimerRemainingSec = ledTimerRemainingSec,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onTogglePower = onTogglePower,
                        onChangeColorAndBrightness = onChangeColorAndBrightness,
                        onSelectTimerMinutes = onSelectTimerMinutes
                    )
                }

                // Right: BLE BJ_LED_M connection, characteristic selector, test & live GATT log
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BleDiagnosticSection(
                        connectionState = connectionState,
                        connectedName = connectedName,
                        discoveredDevices = discoveredDevices,
                        writableChars = writableChars,
                        selectedWriteCharUuid = selectedWriteCharUuid,
                        protocolVariant = protocolVariant,
                        logs = logs,
                        lastError = lastError,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        onScanClick = {
                            if (hasBlePermissions) onScanOrReconnect()
                            else permissionLauncher.launch(requiredBlePermissions)
                        },
                        onDisconnect = onDisconnect,
                        onConnectDevice = onConnectDevice,
                        onSelectWriteChar = onSelectWriteChar,
                        onSelectProtocol = onSelectProtocol,
                        onSendPower = onSendPower,
                        onTestAmber = { onChangeColorAndBrightness(0xFFFF9838.toInt(), brightness) }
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
                        PowerAndTimerSection(
                            isLedOn = isLedOn,
                            selectedColorArgb = selectedColorArgb,
                            brightness = brightness,
                            ledTimerRemainingSec = ledTimerRemainingSec,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            onTogglePower = onTogglePower,
                            onChangeColorAndBrightness = onChangeColorAndBrightness,
                            onSelectTimerMinutes = onSelectTimerMinutes
                        )
                    }
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(panelBg)
                            .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BleDiagnosticSection(
                            connectionState = connectionState,
                            connectedName = connectedName,
                            discoveredDevices = discoveredDevices,
                            writableChars = writableChars,
                            selectedWriteCharUuid = selectedWriteCharUuid,
                            protocolVariant = protocolVariant,
                            logs = logs,
                            lastError = lastError,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            onScanClick = {
                                if (hasBlePermissions) onScanOrReconnect()
                                else permissionLauncher.launch(requiredBlePermissions)
                            },
                            onDisconnect = onDisconnect,
                            onConnectDevice = onConnectDevice,
                            onSelectWriteChar = onSelectWriteChar,
                            onSelectProtocol = onSelectProtocol,
                            onSendPower = onSendPower,
                            onTestAmber = { onChangeColorAndBrightness(0xFFFF9838.toInt(), brightness) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerAndTimerSection(
    isLedOn: Boolean,
    selectedColorArgb: Int,
    brightness: Float,
    ledTimerRemainingSec: Int?,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onTogglePower: () -> Unit,
    onChangeColorAndBrightness: (Int, Float) -> Unit,
    onSelectTimerMinutes: (Int?) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "BJ_LED_M",
                style = MaterialTheme.typography.headlineMedium,
                color = primaryText
            )
            Text(
                text = if (isLedOn) "Encendida" else "Apagada",
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryText
            )
        }

        Surface(
            onClick = onTogglePower,
            shape = RoundedCornerShape(18.dp),
            color = if (isLedOn) accent else Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, if (isLedOn) accent else Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(50.dp)
                .testTag("lights_power_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Encender o apagar tira",
                    tint = if (isLedOn) Color(0xFF0A0D12) else primaryText
                )
                Text(
                    text = if (isLedOn) "Apagar" else "Encender",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isLedOn) Color(0xFF0A0D12) else primaryText
                )
            }
        }
    }

    // Color swatches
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
                    .size(48.dp)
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

    // Brightness slider
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            val options = listOf<Int?>(null, 15, 30, 45, 60)
            options.forEach { mins ->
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
private fun ColumnScope.BleDiagnosticSection(
    connectionState: BleConnectionState,
    connectedName: String?,
    discoveredDevices: List<BleDiscoveredDevice>,
    writableChars: List<BleGattCharInfo>,
    selectedWriteCharUuid: String?,
    protocolVariant: BleProtocolVariant,
    logs: List<BleLogEntry>,
    lastError: String?,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onScanClick: () -> Unit,
    onDisconnect: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onSelectWriteChar: (String) -> Unit,
    onSelectProtocol: (BleProtocolVariant) -> Unit,
    onSendPower: (Boolean) -> Unit,
    onTestAmber: () -> Unit
) {
    val logListState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            logListState.animateScrollToItem(logs.lastIndex)
        }
    }

    // Header + Scan / Disconnect button
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (connectionState == BleConnectionState.SCANNING) {
                    Icons.Rounded.BluetoothSearching
                } else {
                    Icons.Rounded.Bluetooth
                },
                contentDescription = "Estado Bluetooth",
                tint = when (connectionState) {
                    BleConnectionState.CONNECTED -> BuroSuccess
                    BleConnectionState.ERROR -> BuroError
                    else -> accent
                },
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = connectedName?.let { "$it · ${connectionState.label}" } ?: connectionState.label,
                style = MaterialTheme.typography.titleMedium,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (connectionState == BleConnectionState.CONNECTED) {
            OutlinedButton(
                onClick = onDisconnect,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Desconectar", color = primaryText)
            }
        } else {
            Button(
                onClick = onScanClick,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0A0D12)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ble_scan_button")
            ) {
                Text("Buscar BJ_LED_M")
            }
        }
    }

    if (lastError != null) {
        Text(
            text = lastError,
            style = MaterialTheme.typography.bodyMedium,
            color = BuroError,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }

    // Discovered devices picker if not yet connected
    if (connectionState != BleConnectionState.CONNECTED && discoveredDevices.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            discoveredDevices.take(5).forEach { dev ->
                Surface(
                    onClick = { onConnectDevice(dev.address, dev.name) },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.height(40.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${dev.name} (${dev.rssi})", style = MaterialTheme.typography.labelMedium, color = primaryText)
                    }
                }
            }
        }
    }

    // Protocol & Writable Characteristic switcher
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BleProtocolVariant.entries.forEach { variant ->
            val selected = variant == protocolVariant
            Surface(
                onClick = { onSelectProtocol(variant) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.height(38.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(variant.label, style = MaterialTheme.typography.labelMedium, color = if (selected) accent else secondaryText)
                }
            }
        }

        writableChars.forEach { ch ->
            val selected = ch.uuid.equals(selectedWriteCharUuid, ignoreCase = true)
            Surface(
                onClick = { onSelectWriteChar(ch.uuid) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) BuroSuccess.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, if (selected) BuroSuccess else Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.height(38.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "${ch.uuid.take(8).uppercase()} (${ch.propertiesText})",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) BuroSuccess else secondaryText
                    )
                }
            }
        }
    }

    // Quick verification buttons
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { onSendPower(true) },
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.weight(1f).height(44.dp)
        ) {
            Text("Probar ON", style = MaterialTheme.typography.labelMedium, color = primaryText)
        }
        OutlinedButton(
            onClick = { onSendPower(false) },
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.weight(1f).height(44.dp)
        ) {
            Text("Probar OFF", style = MaterialTheme.typography.labelMedium, color = primaryText)
        }
        OutlinedButton(
            onClick = onTestAmber,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.weight(1f).height(44.dp)
        ) {
            Text("Ámbar", style = MaterialTheme.typography.labelMedium, color = primaryText)
        }
    }

    // Visible scrollable BLE GATT log
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xAA04060A))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        if (logs.isEmpty()) {
            Text(
                text = "Log BLE: aquí aparecerán los servicios, características y respuestas reales de BJ_LED_M.",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryText,
                fontFamily = FontFamily.Monospace
            )
        } else {
            LazyColumn(
                state = logListState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(logs) { entry ->
                    Text(
                        text = "${entry.timestamp} ${entry.message}",
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (entry.isError) BuroError else primaryText.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
