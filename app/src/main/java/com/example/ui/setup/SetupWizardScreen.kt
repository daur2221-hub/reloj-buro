package com.example.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BleGattCharInfo
import com.example.model.BleLogEntry
import com.example.model.BleProtocolVariant
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.LightResponseSpeed
import com.example.model.MusicTrackState
import com.example.model.NextAlarmInfo
import com.example.model.PermissionStatusSnapshot
import com.example.model.WeatherData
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
    stepIndex: Int,
    permissions: PermissionStatusSnapshot,
    hasLightSensor: Boolean,
    currentLux: Float?,
    weather: WeatherData,
    isWeatherLoading: Boolean,
    music: MusicTrackState,
    nextAlarm: NextAlarmInfo,
    bleConnectionState: BleConnectionState,
    bleDevices: List<BleDiscoveredDevice>,
    bleWritableChars: List<BleGattCharInfo>,
    bleSelectedWriteChar: String?,
    bleProtocol: BleProtocolVariant,
    bleLogs: List<BleLogEntry>,
    bleLastError: String?,
    hasCompletedLedTest: Boolean,
    requiredBlePermissions: Array<String>,
    otaStatus: OtaStatus,
    diagnosticLogs: List<String>,
    lastCrashSummary: String?,
    onSelectStepIndex: (Int) -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleAutoDock: (Boolean) -> Unit,
    onSkipAutoDock: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onSelectBurnInMode: (BurnInMode) -> Unit,
    onSelectLightSpeed: (LightResponseSpeed) -> Unit,
    onSelectSleepTimeout: (Int) -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onRefreshMediaSession: () -> Unit,
    onTestWeatherLive: () -> Unit,
    onSetSkippedMusicWeather: (Boolean) -> Unit,
    onOpenSystemClock: () -> Unit,
    onRefreshAlarm: () -> Unit,
    onSetSkippedAlarm: (Boolean) -> Unit,
    onScanBle: () -> Unit,
    onConnectBleDevice: (String, String) -> Unit,
    onSelectBleWriteChar: (String) -> Unit,
    onSelectBleProtocol: (BleProtocolVariant) -> Unit,
    onTestLedPower: (Boolean) -> Unit,
    onTestLedWarmColor: () -> Unit,
    onSetSkippedBle: (Boolean) -> Unit,
    onOpenInstallUnknownAppsSettings: () -> Unit,
    onSetSkippedOtaPermission: (Boolean) -> Unit,
    onCheckOtaUpdates: () -> Unit,
    onDownloadAndInstallOta: (RemoteVersionInfo) -> Unit,
    onResetConfiguration: () -> Unit,
    onClearLogs: () -> Unit,
    onLaunchNightstand: () -> Unit,
    onDismissIfAlreadyConfigured: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSystemTab by remember { mutableStateOf(false) }
    var notificationPostError by remember { mutableStateOf<String?>(null) }
    var musicCheckError by remember { mutableStateOf<String?>(null) }
    var locationPermError by remember { mutableStateOf<String?>(null) }
    var alarmCheckError by remember { mutableStateOf<String?>(null) }
    var blePermError by remember { mutableStateOf<String?>(null) }

    val postNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        notificationPostError = if (granted) null
        else "Permiso de notificaciones denegado. Concédelo o usa 'Omitir por ahora'."
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) {
            locationPermError = null
            onTestWeatherLive()
        } else {
            locationPermError = "Permiso de ubicación aproximada denegado."
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onRefreshPermissions()
        val allGranted = results.values.all { it }
        if (allGranted) {
            blePermError = null
        } else {
            blePermError = "Permisos Bluetooth denegados. Concédelos o toca 'Ajustes'."
        }
    }

    if (settings.isSetupCompleted) {
        BackHandler {
            if (showSystemTab) showSystemTab = false else onDismissIfAlreadyConfigured()
        }
    }

    val autoDockReady = settings.skippedAutoDock || !settings.autoDockEnabled ||
        (permissions.hasPostNotifications && (permissions.hasOverlayPermission || permissions.isDreamServiceEnabled))

    val musicWeatherReady = settings.skippedMusicWeather ||
        (permissions.hasNotificationListenerAccess && permissions.hasCoarseLocation)

    val alarmReady = settings.skippedAlarm || nextAlarm.isEnabled

    val bleAndOtaReady = (settings.skippedBle || (permissions.hasBlePermissions && hasCompletedLedTest)) &&
        (settings.skippedOtaPermission || permissions.hasInstallUnknownApps)

    val canAdvanceCurrentStep = when (stepIndex) {
        0 -> autoDockReady
        1 -> true
        2 -> true
        3 -> musicWeatherReady
        4 -> alarmReady
        5 -> bleAndOtaReady
        else -> true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BuroObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(BuroSurface)
                .border(1.dp, BuroCardBorder, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Portrait-adapted two-row Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Configuración de Buró",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BuroIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, BuroCardBorder)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelMedium,
                                color = BuroMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(TOTAL_SETUP_STEPS) { idx ->
                            val active = !showSystemTab && idx == stepIndex
                            val done = idx < stepIndex
                            Box(
                                modifier = Modifier
                                    .width(if (active) 24.dp else 12.dp)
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

                    val hasUpdateBadge = otaStatus is OtaStatus.UpdateAvailable
                    OutlinedButton(
                        onClick = { showSystemTab = !showSystemTab },
                        border = BorderStroke(
                            1.dp,
                            if (showSystemTab || hasUpdateBadge) BuroAmber else BuroCardBorder
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_system_ota_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = if (showSystemTab || hasUpdateBadge) BuroAmber else BuroIvory,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showSystemTab) "Ver pasos" else if (hasUpdateBadge) "OTA lista" else "Sistema / OTA",
                            color = if (showSystemTab || hasUpdateBadge) BuroAmber else BuroIvory,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showSystemTab) {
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
                        onResetConfiguration = {
                            showSystemTab = false
                            onResetConfiguration()
                        },
                        onClearLogs = onClearLogs
                    )
                } else {
                    when (stepIndex) {
                        0 -> StepDockActivation(
                            autoDockEnabled = settings.autoDockEnabled,
                            skipped = settings.skippedAutoDock,
                            permissions = permissions,
                            errorMessage = notificationPostError,
                            onToggleAutoDock = onToggleAutoDock,
                            onRequestNotifPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenOverlaySettings = onOpenOverlaySettings,
                            onOpenDreamSettings = onOpenDreamSettings,
                            onOpenAppDetails = onOpenAppDetailsSettings,
                            onSkip = onSkipAutoDock
                        )

                        1 -> StepBurnInAndDuoInfo(
                            burnInMode = settings.burnInMode,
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
                            permissions = permissions,
                            music = music,
                            weather = weather,
                            isWeatherLoading = isWeatherLoading,
                            musicError = musicCheckError,
                            locationError = locationPermError,
                            skipped = settings.skippedMusicWeather,
                            onOpenNotifSettings = onOpenNotificationListenerSettings,
                            onVerifyMusic = {
                                onRefreshMediaSession()
                                onRefreshPermissions()
                                musicCheckError = if (music.hasNotificationAccess) null
                                else "Acceso a notificaciones sigue desactivado para Buró."
                            },
                            onRequestLocationPermission = {
                                locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            onTestWeather = {
                                if (permissions.hasCoarseLocation) {
                                    onTestWeatherLive()
                                } else {
                                    locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            onSkip = { onSetSkippedMusicWeather(true) }
                        )

                        4 -> StepAlarmCheck(
                            nextAlarm = nextAlarm,
                            errorMessage = alarmCheckError,
                            skipped = settings.skippedAlarm,
                            onOpenClock = onOpenSystemClock,
                            onVerifyAlarm = {
                                onRefreshAlarm()
                                alarmCheckError = if (nextAlarm.isEnabled) null
                                else "No hay alarma programada en el reloj del sistema."
                            },
                            onSkip = { onSetSkippedAlarm(true) }
                        )

                        5 -> StepBleLedAndOtaPermissions(
                            permissions = permissions,
                            connectionState = bleConnectionState,
                            devices = bleDevices,
                            bleError = blePermError ?: bleLastError,
                            hasCompletedTest = hasCompletedLedTest,
                            skippedBle = settings.skippedBle,
                            skippedOta = settings.skippedOtaPermission,
                            otaStatus = otaStatus,
                            onRequestBlePermissions = {
                                blePermissionLauncher.launch(requiredBlePermissions)
                            },
                            onOpenAppDetails = onOpenAppDetailsSettings,
                            onScan = {
                                if (permissions.hasBlePermissions) {
                                    blePermError = null
                                    onScanBle()
                                } else {
                                    blePermissionLauncher.launch(requiredBlePermissions)
                                }
                            },
                            onConnectDevice = onConnectBleDevice,
                            onTestPower = onTestLedPower,
                            onTestColor = onTestLedWarmColor,
                            onSkipBle = { onSetSkippedBle(true) },
                            onOpenUnknownApps = onOpenInstallUnknownAppsSettings,
                            onSkipOta = { onSetSkippedOtaPermission(true) },
                            onCheckUpdates = onCheckOtaUpdates,
                            onDownloadAndInstall = onDownloadAndInstallOta
                        )
                    }
                }
            }

            // Footer navigation
            if (!showSystemTab) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stepIndex > 0) {
                        OutlinedButton(
                            onClick = { onSelectStepIndex(stepIndex - 1) },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier.height(48.dp)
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
                            onClick = { onSelectStepIndex(stepIndex + 1) },
                            enabled = canAdvanceCurrentStep,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BuroAmber,
                                contentColor = BuroObsidian
                            ),
                            modifier = Modifier
                                .height(48.dp)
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
                                .height(50.dp)
                                .testTag("launch_nightstand_button")
                        ) {
                            Text("Lanzar modo buró", fontWeight = FontWeight.SemiBold)
                        }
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
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = BuroIvory)
        content()
    }
}

@Composable
private fun PermissionActionRow(
    label: String,
    granted: Boolean,
    buttonText: String,
    onAction: () -> Unit,
    secondaryButtonText: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, BuroCardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (granted) BuroSuccess else BuroAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = BuroIvory)
                Text(
                    text = if (granted) "Concedido" else "Falta",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) BuroSuccess else BuroAmber
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (secondaryButtonText != null && onSecondaryAction != null) {
                OutlinedButton(
                    onClick = onSecondaryAction,
                    border = BorderStroke(1.dp, BuroCardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .minimumInteractiveComponentSize()
                ) {
                    Text(secondaryButtonText, color = BuroIvory, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (granted) Color.White.copy(alpha = 0.12f) else BuroAmber,
                    contentColor = if (granted) BuroIvory else BuroObsidian
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .height(44.dp)
                    .minimumInteractiveComponentSize()
            ) {
                Text(if (granted) "Revisar" else buttonText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun StepDockActivation(
    autoDockEnabled: Boolean,
    skipped: Boolean,
    permissions: PermissionStatusSnapshot,
    errorMessage: String?,
    onToggleAutoDock: (Boolean) -> Unit,
    onRequestNotifPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onSkip: () -> Unit
) {
    SetupSectionCard(title = "1. Activación automática al cargar") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Abrir al conectar cargador en horizontal y cerrar al desconectar",
                style = MaterialTheme.typography.bodyMedium,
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

        if (autoDockEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionActionRow(
                    label = "Notificaciones del servicio de carga",
                    granted = permissions.hasPostNotifications,
                    buttonText = "Conceder",
                    onAction = onRequestNotifPermission,
                    secondaryButtonText = if (!permissions.hasPostNotifications) "Ajustes" else null,
                    onSecondaryAction = if (!permissions.hasPostNotifications) onOpenAppDetails else null
                )
            }

            PermissionActionRow(
                label = "Mostrar sobre otras apps (auto-abrir)",
                granted = permissions.hasOverlayPermission,
                buttonText = "Abrir ajuste",
                onAction = onOpenOverlaySettings
            )

            PermissionActionRow(
                label = "Protector de pantalla (DreamService)",
                granted = permissions.isDreamServiceEnabled,
                buttonText = "Abrir ajuste",
                onAction = onOpenDreamSettings
            )
        }

        if (errorMessage != null) {
            InlineErrorBox(message = errorMessage, onRetry = onRequestNotifPermission)
        }

        if (autoDockEnabled && (!permissions.hasPostNotifications || (!permissions.hasOverlayPermission && !permissions.isDreamServiceEnabled))) {
            SkipRow(
                skipped = skipped,
                skipLabel = "Omitir por ahora",
                onSkip = onSkip
            )
        }
    }
}

@Composable
private fun StepBurnInAndDuoInfo(
    burnInMode: BurnInMode,
    onSelectBurnIn: (BurnInMode) -> Unit
) {
    SetupSectionCard(title = "2. Protección anti-quemadura AMOLED") {
        Text(
            text = "Aplica un leve desplazamiento de píxeles cada minuto y malla muy tenue para proteger la pantalla AMOLED.",
            style = MaterialTheme.typography.bodyMedium,
            color = BuroMuted
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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

    SetupSectionCard(title = "Tarjetas en modo Duo") {
        Text(
            text = "En modo Duo la hora queda fija a la izquierda. Desliza arriba o abajo sobre la tarjeta derecha para alternar Clima, Música, Alarma, Luces y Dormir.",
            style = MaterialTheme.typography.bodyMedium,
            color = BuroMuted
        )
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    !hasLightSensor -> "Sin sensor de luz ambiental; se usará modo Normal."
                    currentLux == null -> "Leyendo sensor de luz ambiental…"
                    else -> "Lectura actual: ${currentLux.toInt()} lux"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = BuroMuted
            )
        }
    }

    SetupSectionCard(title = "Tiempo en oscuridad antes de dormir") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
    permissions: PermissionStatusSnapshot,
    music: MusicTrackState,
    weather: WeatherData,
    isWeatherLoading: Boolean,
    musicError: String?,
    locationError: String?,
    skipped: Boolean,
    onOpenNotifSettings: () -> Unit,
    onVerifyMusic: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onTestWeather: () -> Unit,
    onSkip: () -> Unit
) {
    SetupSectionCard(title = "4. Música y Clima") {
        PermissionActionRow(
            label = "Acceso a notificaciones (Música del sistema)",
            granted = permissions.hasNotificationListenerAccess,
            buttonText = "Abrir ajuste",
            onAction = onOpenNotifSettings,
            secondaryButtonText = "Comprobar",
            onSecondaryAction = onVerifyMusic
        )
        if (musicError != null && !permissions.hasNotificationListenerAccess) {
            InlineErrorBox(message = musicError, onRetry = onVerifyMusic)
        }

        PermissionActionRow(
            label = "Ubicación aproximada (Clima local)",
            granted = permissions.hasCoarseLocation,
            buttonText = "Conceder",
            onAction = onRequestLocationPermission,
            secondaryButtonText = if (permissions.hasCoarseLocation) {
                if (isWeatherLoading) "…" else "Probar"
            } else null,
            onSecondaryAction = if (permissions.hasCoarseLocation) onTestWeather else null
        )

        if (!weather.isSampleData && weather.errorMessage == null) {
            Text(
                text = "Clima en vivo: ${weather.tempC}° (${weather.highC}° / ${weather.lowC}°)",
                style = MaterialTheme.typography.bodyMedium,
                color = BuroSuccess
            )
        }
        val err = locationError ?: weather.errorMessage
        if (err != null) {
            InlineErrorBox(message = err, onRetry = onTestWeather)
        }

        if (!permissions.hasNotificationListenerAccess || !permissions.hasCoarseLocation) {
            SkipRow(
                skipped = skipped,
                skipLabel = "Omitir por ahora",
                onSkip = onSkip
            )
        }
    }
}

@Composable
private fun StepAlarmCheck(
    nextAlarm: NextAlarmInfo,
    errorMessage: String?,
    skipped: Boolean,
    onOpenClock: () -> Unit,
    onVerifyAlarm: () -> Unit,
    onSkip: () -> Unit
) {
    SetupSectionCard(title = "5. Próxima alarma del sistema") {
        PermissionActionRow(
            label = if (nextAlarm.isEnabled) {
                "Alarma detectada: ${nextAlarm.formattedTime} (${nextAlarm.remainingText})"
            } else {
                "Alarma del reloj del sistema"
            },
            granted = nextAlarm.isEnabled,
            buttonText = "Abrir Reloj",
            onAction = onOpenClock,
            secondaryButtonText = "Comprobar",
            onSecondaryAction = onVerifyAlarm
        )

        if (errorMessage != null && !nextAlarm.isEnabled) {
            InlineErrorBox(message = errorMessage, onRetry = onVerifyAlarm)
        }

        if (!nextAlarm.isEnabled) {
            SkipRow(
                skipped = skipped,
                skipLabel = "Omitir por ahora",
                onSkip = onSkip
            )
        }
    }
}

@Composable
private fun StepBleLedAndOtaPermissions(
    permissions: PermissionStatusSnapshot,
    connectionState: BleConnectionState,
    devices: List<BleDiscoveredDevice>,
    bleError: String?,
    hasCompletedTest: Boolean,
    skippedBle: Boolean,
    skippedOta: Boolean,
    otaStatus: OtaStatus,
    onRequestBlePermissions: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onScan: () -> Unit,
    onConnectDevice: (String, String) -> Unit,
    onTestPower: (Boolean) -> Unit,
    onTestColor: () -> Unit,
    onSkipBle: () -> Unit,
    onOpenUnknownApps: () -> Unit,
    onSkipOta: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: (RemoteVersionInfo) -> Unit
) {
    SetupSectionCard(title = "6. Tira LED BJ_LED_M y prueba mínima") {
        PermissionActionRow(
            label = "Permisos Bluetooth (BLUETOOTH_SCAN / CONNECT)",
            granted = permissions.hasBlePermissions,
            buttonText = "Conceder",
            onAction = onRequestBlePermissions,
            secondaryButtonText = if (!permissions.hasBlePermissions) "Ajustes" else null,
            onSecondaryAction = if (!permissions.hasBlePermissions) onOpenAppDetails else null
        )

        StatusBadge(
            ok = connectionState == BleConnectionState.CONNECTED && hasCompletedTest,
            okText = "Conectada y verificada",
            pendingText = connectionState.label
        )

        Button(
            onClick = onScan,
            colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Buscar BJ_LED_M")
        }

        if (bleError != null) {
            InlineErrorBox(message = bleError, onRetry = onScan)
        }

        if (devices.isNotEmpty() && connectionState != BleConnectionState.CONNECTED) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                devices.take(5).forEach { dev ->
                    Surface(
                        onClick = { onConnectDevice(dev.address, dev.name) },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, BuroCardBorder),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("${dev.name} (${dev.rssi})", color = BuroIvory, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onTestPower(true) },
                enabled = connectionState == BleConnectionState.CONNECTED,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Text("Encender", color = BuroIvory) }

            OutlinedButton(
                onClick = { onTestPower(false) },
                enabled = connectionState == BleConnectionState.CONNECTED,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Text("Apagar", color = BuroIvory) }
        }

        OutlinedButton(
            onClick = onTestColor,
            enabled = connectionState == BleConnectionState.CONNECTED,
            border = BorderStroke(1.dp, BuroCardBorder),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) { Text("Probar color cálido", color = BuroAmber) }

        Text(
            text = "Protocolo MohuanLED (69 96) · característica 0000EE01",
            style = MaterialTheme.typography.labelMedium,
            color = BuroMuted
        )

        if (!permissions.hasBlePermissions || !hasCompletedTest) {
            SkipRow(
                skipped = skippedBle,
                skipLabel = "Omitir por ahora",
                onSkip = onSkipBle
            )
        }
    }

    SetupSectionCard(title = "Actualización OTA desde GitHub") {
        PermissionActionRow(
            label = "Instalar apps desconocidas (para OTA)",
            granted = permissions.hasInstallUnknownApps,
            buttonText = "Abrir ajuste",
            onAction = onOpenUnknownApps
        )

        OtaStatusRow(
            otaStatus = otaStatus,
            onCheckUpdates = onCheckUpdates,
            onDownloadAndInstall = onDownloadAndInstall
        )

        if (!permissions.hasInstallUnknownApps) {
            SkipRow(
                skipped = skippedOta,
                skipLabel = "Omitir por ahora",
                onSkip = onSkipOta
            )
        }
    }
}

@Composable
private fun SystemOtaAndLogsSection(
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
    onClearLogs: () -> Unit
) {
    var showBleAdvanced by remember { mutableStateOf(false) }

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

    // Advanced BLE troubleshooting (characteristic selector, ON/OFF probes, live GATT log)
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
        }
    }

    SetupSectionCard(title = "Mantenimiento y registro de errores") {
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
                .heightIn(min = 100.dp, max = 180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF06080D))
                .border(1.dp, BuroCardBorder, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            if (diagnosticLogs.isEmpty()) {
                Text(
                    text = "Sin errores registrados.",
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

@Composable
private fun OtaStatusRow(
    otaStatus: OtaStatus,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: (RemoteVersionInfo) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val statusText = when (otaStatus) {
            OtaStatus.Idle -> "Toca 'Buscar actualización' para consultar GitHub."
            OtaStatus.Checking -> "Consultando GitHub…"
            is OtaStatus.UpToDate -> "Ya tienes la última versión (v${otaStatus.currentName})."
            is OtaStatus.UpdateAvailable -> "Disponible v${otaStatus.remote.versionName} (código ${otaStatus.remote.versionCode})."
            is OtaStatus.Downloading -> "Descargando APK… ${otaStatus.progressPercent}%"
            is OtaStatus.ReadyToInstall -> "Descarga lista (v${otaStatus.remote.versionName})."
            is OtaStatus.Error -> otaStatus.message
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = when (otaStatus) {
                is OtaStatus.Error -> BuroError
                is OtaStatus.UpdateAvailable -> BuroAmber
                is OtaStatus.UpToDate -> BuroSuccess
                else -> BuroMuted
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCheckUpdates,
                enabled = otaStatus !is OtaStatus.Checking && otaStatus !is OtaStatus.Downloading,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .testTag("ota_check_button")
            ) {
                Text("Buscar actualización", color = BuroIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (otaStatus is OtaStatus.UpdateAvailable) {
                Button(
                    onClick = { onDownloadAndInstall(otaStatus.remote) },
                    colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("ota_update_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Actualizar")
                }
            }
        }

        if (otaStatus is OtaStatus.Downloading) {
            LinearProgressIndicator(
                progress = { otaStatus.progressPercent / 100f },
                color = BuroAmber,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun SkipRow(
    skipped: Boolean,
    skipLabel: String,
    onSkip: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (skipped) "Paso omitido por ahora." else "Permiso pendiente.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (skipped) BuroSuccess else BuroMuted
        )
        TextButton(
            onClick = onSkip,
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = if (skipped) "Omitido" else skipLabel,
                color = BuroAmber,
                style = MaterialTheme.typography.labelLarge
            )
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BuroError.copy(alpha = 0.14f))
            .border(1.dp, BuroError.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = BuroError
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = onRetry,
                border = BorderStroke(1.dp, BuroError.copy(alpha = 0.6f)),
                modifier = Modifier.height(44.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = BuroError, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reintentar", color = BuroError, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
