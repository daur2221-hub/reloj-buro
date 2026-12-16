package com.example.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BleGattCharInfo
import com.example.model.BleLogEntry
import com.example.model.BleProtocolVariant
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.DuoCardType
import com.example.model.LightResponseSpeed
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.WeatherData
import com.example.ui.nightstand.iconForDuoType
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroObsidian
import com.example.ui.theme.BuroSuccess
import com.example.ui.theme.BuroSurface
import com.example.ui.theme.BuroSurfaceElevated

private const val TOTAL_SETUP_STEPS = 6

@Composable
fun SetupWizardScreen(
    settings: BuroSettings,
    hasLightSensor: Boolean,
    currentLux: Float?,
    weather: WeatherData,
    isWeatherLoading: Boolean,
    hasLocationPermission: Boolean,
    music: MusicTrackState,
    nextAlarm: NextAlarmInfo,
    hasNotificationPostPermission: Boolean,
    bleConnectionState: BleConnectionState,
    bleDevices: List<BleDiscoveredDevice>,
    bleWritableChars: List<BleGattCharInfo>,
    bleSelectedWriteChar: String?,
    bleProtocol: BleProtocolVariant,
    bleLogs: List<BleLogEntry>,
    bleLastError: String?,
    hasCompletedLedTest: Boolean,
    hasBlePermissions: Boolean,
    requiredBlePermissions: Array<String>,
    onToggleAutoDock: (Boolean) -> Unit,
    onSelectDefaultDuoCard: (DuoCardType) -> Unit,
    onSelectBurnInMode: (BurnInMode) -> Unit,
    onSelectLightSpeed: (LightResponseSpeed) -> Unit,
    onSelectSleepTimeout: (Int) -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onRefreshMediaSession: () -> Unit,
    onTestWeatherLive: () -> Unit,
    onOpenSystemClock: () -> Unit,
    onRefreshAlarm: () -> Unit,
    onScanBle: () -> Unit,
    onConnectBleDevice: (String, String) -> Unit,
    onSelectBleWriteChar: (String) -> Unit,
    onSelectBleProtocol: (BleProtocolVariant) -> Unit,
    onTestLedPower: (Boolean) -> Unit,
    onTestLedWarmColor: () -> Unit,
    onLaunchNightstand: () -> Unit,
    onDismissIfAlreadyConfigured: () -> Unit,
    modifier: Modifier = Modifier
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    var notificationPostError by remember { mutableStateOf<String?>(null) }
    var musicCheckError by remember { mutableStateOf<String?>(null) }
    var alarmCheckError by remember { mutableStateOf<String?>(null) }
    var blePermError by remember { mutableStateOf<String?>(null) }
    var allowDemoMediaWeather by remember { mutableStateOf(false) }
    var allowNoAlarm by remember { mutableStateOf(false) }
    var allowPairLedLater by remember { mutableStateOf(false) }

    var grantedPostNotif by remember(hasNotificationPostPermission) {
        mutableStateOf(hasNotificationPostPermission)
    }
    var grantedCoarseLoc by remember(hasLocationPermission) {
        mutableStateOf(hasLocationPermission)
    }
    var grantedBlePerms by remember(hasBlePermissions) {
        mutableStateOf(hasBlePermissions)
    }

    val postNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        grantedPostNotif = granted
        notificationPostError = if (granted) null
        else "Sin permiso de notificaciones el servicio de carga en segundo plano puede detenerse."
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        grantedCoarseLoc = granted
        onTestWeatherLive()
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        grantedBlePerms = allGranted
        if (allGranted) {
            blePermError = null
            onScanBle()
        } else {
            blePermError = "Permiso Bluetooth denegado. Concédelo para buscar BJ_LED_M."
        }
    }

    if (settings.isSetupCompleted) {
        BackHandler { onDismissIfAlreadyConfigured() }
    }

    val canAdvanceCurrentStep = when (stepIndex) {
        0 -> !settings.autoDockEnabled || grantedPostNotif || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        1 -> true
        2 -> true
        3 -> (music.hasNotificationAccess && !weather.isSampleData) || allowDemoMediaWeather
        4 -> nextAlarm.isEnabled || allowNoAlarm
        5 -> hasCompletedLedTest || allowPairLedLater
        else -> true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BuroObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(26.dp))
                .background(BuroSurface)
                .border(1.dp, BuroCardBorder, RoundedCornerShape(26.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: title + step pills + optional close if already configured
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Configuración de Buró",
                        style = MaterialTheme.typography.headlineLarge,
                        color = BuroIvory
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(TOTAL_SETUP_STEPS) { idx ->
                            val active = idx == stepIndex
                            val done = idx < stepIndex
                            Box(
                                modifier = Modifier
                                    .width(if (active) 28.dp else 14.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            active -> BuroAmber
                                            done -> BuroAmber.copy(alpha = 0.45f)
                                            else -> Color.White.copy(alpha = 0.14f)
                                        }
                                    )
                            )
                        }
                    }
                }

                if (settings.isSetupCompleted) {
                    IconButton(
                        onClick = onDismissIfAlreadyConfigured,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Volver al reloj",
                            tint = BuroMuted
                        )
                    }
                }
            }

            // Step content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (stepIndex) {
                    0 -> StepDockActivation(
                        autoDockEnabled = settings.autoDockEnabled,
                        hasPostNotif = grantedPostNotif,
                        errorMessage = notificationPostError,
                        onToggleAutoDock = onToggleAutoDock,
                        onRequestNotifPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )

                    1 -> StepDuoAndBurnIn(
                        selectedCard = settings.defaultDuoCard,
                        burnInMode = settings.burnInMode,
                        onSelectCard = onSelectDefaultDuoCard,
                        onSelectBurnIn = onSelectBurnInMode
                    )

                    2 -> StepLightSensorAndSleep(
                        selectedSpeed = settings.lightResponseSpeed,
                        sleepMinutes = settings.sleepTimeoutMinutes,
                        hasLightSensor = hasLightSensor,
                        currentLux = currentLux,
                        onSelectSpeed = onSelectLightSpeed,
                        onSelectSleepMinutes = onSelectSleepTimeout
                    )

                    3 -> StepMusicAndWeather(
                        music = music,
                        weather = weather,
                        isWeatherLoading = isWeatherLoading,
                        hasLocationPermission = grantedCoarseLoc,
                        musicError = musicCheckError,
                        allowDemoFallback = allowDemoMediaWeather,
                        onOpenNotifSettings = onOpenNotificationListenerSettings,
                        onVerifyMusic = {
                            onRefreshMediaSession()
                            musicCheckError = if (music.hasNotificationAccess) null
                            else "Acceso a notificaciones aún desactivado. Actívalo para Buró y vuelve a comprobar."
                        },
                        onTestWeather = {
                            if (grantedCoarseLoc) {
                                onTestWeatherLive()
                            } else {
                                locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        onToggleDemoFallback = { allowDemoMediaWeather = it }
                    )

                    4 -> StepAlarmCheck(
                        nextAlarm = nextAlarm,
                        errorMessage = alarmCheckError,
                        allowNoAlarm = allowNoAlarm,
                        onOpenClock = onOpenSystemClock,
                        onVerifyAlarm = {
                            onRefreshAlarm()
                            alarmCheckError = if (nextAlarm.isEnabled) null
                            else "No se detecta ninguna alarma programada en el teléfono."
                        },
                        onToggleAllowNoAlarm = { allowNoAlarm = it }
                    )

                    5 -> StepBleLedSetup(
                        connectionState = bleConnectionState,
                        devices = bleDevices,
                        writableChars = bleWritableChars,
                        selectedWriteChar = bleSelectedWriteChar,
                        protocol = bleProtocol,
                        logs = bleLogs,
                        bleError = blePermError ?: bleLastError,
                        hasCompletedTest = hasCompletedLedTest,
                        allowPairLater = allowPairLedLater,
                        onScan = {
                            if (grantedBlePerms) {
                                blePermError = null
                                onScanBle()
                            } else {
                                blePermissionLauncher.launch(requiredBlePermissions)
                            }
                        },
                        onConnectDevice = onConnectBleDevice,
                        onSelectWriteChar = onSelectBleWriteChar,
                        onSelectProtocol = onSelectBleProtocol,
                        onTestPower = onTestLedPower,
                        onTestColor = onTestLedWarmColor,
                        onToggleAllowPairLater = { allowPairLedLater = it }
                    )
                }
            }

            // Bottom navigation row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stepIndex > 0) {
                    OutlinedButton(
                        onClick = { stepIndex-- },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = BuroIvory)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Anterior", color = BuroIvory)
                    }
                } else {
                    Spacer(modifier = Modifier.width(12.dp))
                }

                if (stepIndex < TOTAL_SETUP_STEPS - 1) {
                    Button(
                        onClick = { stepIndex++ },
                        enabled = canAdvanceCurrentStep,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BuroAmber,
                            contentColor = BuroObsidian
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("setup_next_button")
                    ) {
                        Text("Siguiente")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                    }
                } else {
                    Button(
                        onClick = onLaunchNightstand,
                        enabled = canAdvanceCurrentStep,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BuroAmber,
                            contentColor = BuroObsidian
                        ),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("launch_nightstand_button")
                    ) {
                        Text("Lanzar modo buró", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BuroSurfaceElevated)
            .border(1.dp, BuroCardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = BuroIvory)
        content()
    }
}

@Composable
private fun StepDockActivation(
    autoDockEnabled: Boolean,
    hasPostNotif: Boolean,
    errorMessage: String?,
    onToggleAutoDock: (Boolean) -> Unit,
    onRequestNotifPermission: () -> Unit
) {
    SetupSectionCard(title = "1. Activación automática al cargar") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Abrir al conectar cargador en horizontal y cerrar al desconectar",
                style = MaterialTheme.typography.bodyLarge,
                color = BuroMuted,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            )
            Switch(
                checked = autoDockEnabled,
                onCheckedChange = onToggleAutoDock,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = BuroObsidian,
                    checkedTrackColor = BuroAmber
                )
            )
        }

        if (autoDockEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    ok = hasPostNotif,
                    okText = "Permiso de servicio activo",
                    pendingText = "Permiso necesario para vigilar el cargador"
                )
                if (!hasPostNotif) {
                    Button(
                        onClick = onRequestNotifPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Permitir")
                    }
                }
            }
        }

        if (errorMessage != null) {
            InlineErrorBox(message = errorMessage, onRetry = onRequestNotifPermission)
        }
    }
}

@Composable
private fun StepDuoAndBurnIn(
    selectedCard: DuoCardType,
    burnInMode: BurnInMode,
    onSelectCard: (DuoCardType) -> Unit,
    onSelectBurnIn: (BurnInMode) -> Unit
) {
    SetupSectionCard(title = "2. Tarjeta inicial del Duo") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DuoCardType.entries.forEach { card ->
                val selected = card == selectedCard
                Surface(
                    onClick = { onSelectCard(card) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                    modifier = Modifier.height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = iconForDuoType(card),
                            contentDescription = null,
                            tint = if (selected) BuroAmber else BuroIvory,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(card.label, color = if (selected) BuroAmber else BuroIvory)
                    }
                }
            }
        }
    }

    SetupSectionCard(title = "Protección anti-quemadura AMOLED") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BurnInMode.entries.forEach { mode ->
                val selected = mode == burnInMode
                Surface(
                    onClick = { onSelectBurnIn(mode) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = mode.label,
                            color = if (selected) BuroAmber else BuroIvory,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepLightSensorAndSleep(
    selectedSpeed: LightResponseSpeed,
    sleepMinutes: Int,
    hasLightSensor: Boolean,
    currentLux: Float?,
    onSelectSpeed: (LightResponseSpeed) -> Unit,
    onSelectSleepMinutes: (Int) -> Unit
) {
    SetupSectionCard(title = "3. Respuesta al cambio de luz") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LightResponseSpeed.entries.forEach { speed ->
                val selected = speed == selectedSpeed
                Surface(
                    onClick = { onSelectSpeed(speed) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = speed.label,
                            color = if (selected) BuroAmber else BuroIvory,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.LightMode, contentDescription = null, tint = BuroAmber, modifier = Modifier.size(18.dp))
            Text(
                text = when {
                    !hasLightSensor -> "Este dispositivo no reporta sensor de luz ambiental."
                    currentLux == null -> "Leyendo sensor de luz ambiental…"
                    else -> "Lectura actual: ${currentLux.toInt()} lux"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasLightSensor) BuroMuted else BuroError
            )
        }
    }

    SetupSectionCard(title = "Tiempo en oscuridad antes de modo dormir") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(1, 2, 3, 5).forEach { mins ->
                val selected = mins == sleepMinutes
                Surface(
                    onClick = { onSelectSleepMinutes(mins) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("$mins min", color = if (selected) BuroAmber else BuroIvory)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepMusicAndWeather(
    music: MusicTrackState,
    weather: WeatherData,
    isWeatherLoading: Boolean,
    hasLocationPermission: Boolean,
    musicError: String?,
    allowDemoFallback: Boolean,
    onOpenNotifSettings: () -> Unit,
    onVerifyMusic: () -> Unit,
    onTestWeather: () -> Unit,
    onToggleDemoFallback: (Boolean) -> Unit
) {
    SetupSectionCard(title = "4. Música (carátula real y EQ)") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                ok = music.hasNotificationAccess,
                okText = "Acceso a sesión multimedia activo",
                pendingText = "Requiere acceso a notificaciones del sistema"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenNotifSettings,
                    border = BorderStroke(1.dp, BuroCardBorder),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = BuroIvory, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir ajuste", color = BuroIvory)
                }
                Button(
                    onClick = onVerifyMusic,
                    colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Comprobar")
                }
            }
        }
        if (musicError != null && !music.hasNotificationAccess) {
            InlineErrorBox(message = musicError, onRetry = onVerifyMusic)
        }
    }

    SetupSectionCard(title = "Clima local") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                ok = !weather.isSampleData && weather.errorMessage == null,
                okText = "${weather.tempC}° (${weather.highC}° / ${weather.lowC}°) · ${weather.locationLabel}",
                pendingText = if (isWeatherLoading) "Consultando clima…" else "Sin clima real aún"
            )
            Button(
                onClick = onTestWeather,
                colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasLocationPermission) "Probar clima" else "Permitir y probar")
            }
        }
        val err = weather.errorMessage
        if (err != null) {
            InlineErrorBox(message = err, onRetry = onTestWeather)
        }
    }

    if (!music.hasNotificationAccess || weather.isSampleData) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleDemoFallback(!allowDemoFallback) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = allowDemoFallback,
                onCheckedChange = onToggleDemoFallback,
                colors = CheckboxDefaults.colors(checkedColor = BuroAmber)
            )
            Text(
                text = "Continuar con datos de ejemplo mientras tanto",
                style = MaterialTheme.typography.bodyMedium,
                color = BuroMuted
            )
        }
    }
}

@Composable
private fun StepAlarmCheck(
    nextAlarm: NextAlarmInfo,
    errorMessage: String?,
    allowNoAlarm: Boolean,
    onOpenClock: () -> Unit,
    onVerifyAlarm: () -> Unit,
    onToggleAllowNoAlarm: (Boolean) -> Unit
) {
    SetupSectionCard(title = "5. Próxima alarma del sistema") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                ok = nextAlarm.isEnabled,
                okText = "${nextAlarm.formattedTime ?: "--:--"} (${nextAlarm.remainingText ?: ""})",
                pendingText = "Sin alarma detectada"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenClock,
                    border = BorderStroke(1.dp, BuroCardBorder),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = BuroIvory, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reloj", color = BuroIvory)
                }
                Button(
                    onClick = onVerifyAlarm,
                    colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Comprobar")
                }
            }
        }

        if (errorMessage != null && !nextAlarm.isEnabled) {
            InlineErrorBox(message = errorMessage, onRetry = onVerifyAlarm)
        }

        if (!nextAlarm.isEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAllowNoAlarm(!allowNoAlarm) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = allowNoAlarm,
                    onCheckedChange = onToggleAllowNoAlarm,
                    colors = CheckboxDefaults.colors(checkedColor = BuroAmber)
                )
                Text(
                    text = "Continuar sin alarma activa por ahora",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BuroMuted
                )
            }
        }
    }
}

@Composable
private fun StepBleLedSetup(
    connectionState: BleConnectionState,
    devices: List<BleDiscoveredDevice>,
    writableChars: List<BleGattCharInfo>,
    selectedWriteChar: String?,
    protocol: BleProtocolVariant,
    logs: List<BleLogEntry>,
    bleError: String?,
    hasCompletedTest: Boolean,
    allowPairLater: Boolean,
    onScan: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onSelectWriteChar: (String) -> Unit,
    onSelectProtocol: (BleProtocolVariant) -> Unit,
    onTestPower: (Boolean) -> Unit,
    onTestColor: () -> Unit,
    onToggleAllowPairLater: (Boolean) -> Unit
) {
    SetupSectionCard(title = "6. Tira LED BJ_LED_M y prueba mínima") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                ok = connectionState == BleConnectionState.CONNECTED && hasCompletedTest,
                okText = "Conectada y verificada",
                pendingText = connectionState.label
            )
            Button(
                onClick = onScan,
                colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Buscar BJ_LED_M")
            }
        }

        if (bleError != null) {
            InlineErrorBox(message = bleError, onRetry = onScan)
        }

        if (devices.isNotEmpty() && connectionState != BleConnectionState.CONNECTED) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                devices.take(5).forEach { dev ->
                    Surface(
                        onClick = { onConnectDevice(dev.address, dev.name) },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, BuroCardBorder),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("${dev.name} (${dev.rssi})", color = BuroIvory, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Minimum verification test controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onTestPower(true) },
                enabled = connectionState == BleConnectionState.CONNECTED,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Encender", color = BuroIvory)
            }
            OutlinedButton(
                onClick = { onTestPower(false) },
                enabled = connectionState == BleConnectionState.CONNECTED,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Apagar", color = BuroIvory)
            }
            OutlinedButton(
                onClick = onTestColor,
                enabled = connectionState == BleConnectionState.CONNECTED,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Color cálido", color = BuroAmber)
            }
        }

        if (writableChars.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BleProtocolVariant.entries.forEach { variant ->
                    val selected = variant == protocol
                    Surface(
                        onClick = { onSelectProtocol(variant) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(variant.label, style = MaterialTheme.typography.labelMedium, color = BuroIvory)
                        }
                    }
                }
                writableChars.forEach { ch ->
                    val selected = ch.uuid.equals(selectedWriteChar, ignoreCase = true)
                    Surface(
                        onClick = { onSelectWriteChar(ch.uuid) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BuroSuccess.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, if (selected) BuroSuccess else BuroCardBorder),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(ch.uuid.take(8).uppercase(), style = MaterialTheme.typography.labelMedium, color = BuroIvory)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 90.dp, max = 140.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF06080D))
                .border(1.dp, BuroCardBorder, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            if (logs.isEmpty()) {
                Text(
                    text = "Aquí se mostrarán los servicios GATT y el resultado real de la prueba.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = BuroMuted
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(logs.takeLast(25)) { entry ->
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

        if (!hasCompletedTest) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAllowPairLater(!allowPairLater) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = allowPairLater,
                    onCheckedChange = onToggleAllowPairLater,
                    colors = CheckboxDefaults.colors(checkedColor = BuroAmber)
                )
                Text(
                    text = "Configurar la tira LED después",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BuroMuted
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(
    ok: Boolean,
    okText: String,
    pendingText: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) BuroSuccess else BuroAmber,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (ok) okText else pendingText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (ok) BuroSuccess else BuroIvory
        )
    }
}

@Composable
private fun InlineErrorBox(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BuroError.copy(alpha = 0.14f))
            .border(1.dp, BuroError.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = BuroError,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        OutlinedButton(
            onClick = onRetry,
            border = BorderStroke(1.dp, BuroError.copy(alpha = 0.6f)),
            modifier = Modifier.height(42.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = BuroError, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Reintentar", color = BuroError, style = MaterialTheme.typography.labelMedium)
        }
    }
}
