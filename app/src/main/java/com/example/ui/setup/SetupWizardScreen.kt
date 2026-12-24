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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MiniAlmaViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.model.CameraIslandMode
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.ClockSizeOption
import com.example.model.DockDiagnosticsState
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
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroObsidian
import com.example.ui.theme.BuroSuccess
import com.example.ui.theme.BuroSurface

private const val TOTAL_SETUP_STEPS = 6

@Composable
fun SetupWizardScreen(
    settings: BuroSettings,
    stepIndex: Int,
    selectedSettingsTab: SettingsTab,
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
    hasCompletedLedTest: Boolean,
    requiredBlePermissions: Array<String>,
    otaStatus: OtaStatus,
    diagnosticLogs: List<String>,
    lastCrashSummary: String?,
    onSelectStepIndex: (Int) -> Unit,
    onSelectSettingsTab: (SettingsTab) -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleAutoDock: (Boolean) -> Unit,
    onSkipAutoDock: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit = {},
    onOpenDreamSettings: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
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
    onUpdateMusicLightConfig: (MusicLightPalette, MusicLightStyle, Float) -> Unit,
    onTestWeatherLive: () -> Unit,
    onSetSkippedMusicWeather: (Boolean) -> Unit,
    onOpenSystemClock: () -> Unit,
    onRefreshAlarm: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onUpdateSunriseAlarm: (Boolean, Int) -> Unit,
    onSetSkippedAlarm: (Boolean) -> Unit,
    onScanBle: () -> Unit,
    onDisconnectBle: () -> Unit,
    onConnectBleDevice: (String, String) -> Unit,
    onSelectBleWriteChar: (String) -> Unit,
    onSelectBleProtocol: (BleProtocolVariant) -> Unit,
    onTestLedPower: (Boolean) -> Unit,
    onTestLedWarmColor: () -> Unit,
    onUpdateLedCalibration: (LedColorCalibration) -> Unit,
    onTestCalibrationColor: (Int) -> Unit,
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
    var showSystemTabInWizard by remember { mutableStateOf(false) }
    var showAdvancedMenu by remember { mutableStateOf(false) }
    var notificationPostError by remember { mutableStateOf<String?>(null) }
    var musicCheckError by remember { mutableStateOf<String?>(null) }
    var locationPermError by remember { mutableStateOf<String?>(null) }
    var alarmCheckError by remember { mutableStateOf<String?>(null) }
    var blePermError by remember { mutableStateOf<String?>(null) }
    val miniAlmaViewModel: MiniAlmaViewModel = viewModel()

    DisposableEffect(Unit) {
        onDispose {
            miniAlmaViewModel.clearQaOverride()
        }
    }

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
        blePermError = if (allGranted) null
        else "Permisos Bluetooth denegados. Concédelos o toca 'Ajustes'."
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    if (settings.isSetupCompleted) {
        BackHandler {
            onDismissIfAlreadyConfigured()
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

    val bodyContent: @Composable () -> Unit = {
        if (settings.isSetupCompleted) {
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
                onClick = { showAdvancedMenu = !showAdvancedMenu },
                shape = RoundedCornerShape(16.dp),
                color = if (showAdvancedMenu) BuroAmber.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, if (showAdvancedMenu) BuroAmber else BuroCardBorder),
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
                            tint = if (showAdvancedMenu) BuroAmber else BuroMuted,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = "Avanzado",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (showAdvancedMenu) BuroAmber else BuroIvory
                            )
                            Text(
                                text = if (showAdvancedMenu) "Ocultar ajustes y herramientas técnicas" else "Ajustes, pruebas, diagnóstico y registros",
                                style = MaterialTheme.typography.labelSmall,
                                color = BuroMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showAdvancedMenu) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showAdvancedMenu) "Contraer Avanzado" else "Desplegar Avanzado",
                        tint = if (showAdvancedMenu) BuroAmber else BuroMuted
                    )
                }
            }

            if (showAdvancedMenu) {
                SettingsTabBody(
                    tab = selectedSettingsTab,
                    settings = settings,
                    permissions = permissions,
                    dockDiagnostics = dockDiagnostics,
                    hasLightSensor = hasLightSensor,
                    currentLux = currentLux,
                    weather = weather,
                    isWeatherLoading = isWeatherLoading,
                    music = music,
                    musicReactorStatus = musicReactorStatus,
                    mediaBrowserProbeResult = mediaBrowserProbeResult,
                    isProbingMediaBrowser = isProbingMediaBrowser,
                    nextAlarm = nextAlarm,
                    bleConnectionState = bleConnectionState,
                    bleDevices = bleDevices,
                    bleWritableChars = bleWritableChars,
                    bleSelectedWriteChar = bleSelectedWriteChar,
                    bleProtocol = bleProtocol,
                    bleLogs = bleLogs,
                    bleLastError = bleLastError,
                    otaStatus = otaStatus,
                    diagnosticLogs = diagnosticLogs,
                    lastCrashSummary = lastCrashSummary,
                    showOtaCardInAdvanced = false,
                    onBackToNightstand = onDismissIfAlreadyConfigured,
                onOpenSystemClock = onOpenSystemClock,
                onRequestLocationPermission = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                onTestWeatherLive = onTestWeatherLive,
                onSelectBurnInMode = onSelectBurnInMode,
                onSelectBurnInDelayMinutes = onSelectBurnInDelayMinutes,
                onTriggerBurnInTest = onTriggerBurnInTest,
                onUpdateClockCustomization = onUpdateClockCustomization,
                onSelectCameraIslandMode = onSelectCameraIslandMode,
                onSelectLightSpeed = onSelectLightSpeed,
                onSetCustomNightLuxThreshold = onSetCustomNightLuxThreshold,
                onSetNightReturnDelaySec = onSetNightReturnDelaySec,
                onSelectSleepTimeout = onSelectSleepTimeout,
                onOpenNotificationListenerSettings = onOpenNotificationListenerSettings,
                onRefreshMediaSession = onRefreshMediaSession,
                onRunMediaBrowserProbe = onRunMediaBrowserProbe,
                onRequestRecordAudioPermission = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                onUpdateMusicLightConfig = onUpdateMusicLightConfig,
                onRequestBlePermissions = { blePermissionLauncher.launch(requiredBlePermissions) },
                onScanBle = {
                    if (permissions.hasBlePermissions) onScanBle()
                    else blePermissionLauncher.launch(requiredBlePermissions)
                },
                onDisconnectBle = onDisconnectBle,
                onConnectBleDevice = onConnectBleDevice,
                onUpdateLedCalibration = onUpdateLedCalibration,
                onTestCalibrationColor = onTestCalibrationColor,
                onRefreshAlarm = onRefreshAlarm,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onUpdateSunriseAlarm = onUpdateSunriseAlarm,
                onToggleAutoDock = onToggleAutoDock,
                onRequestPostNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onOpenOverlaySettings = onOpenOverlaySettings,
                onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                onOpenDreamSettings = onOpenDreamSettings,
                onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
                onOpenAppDetailsSettings = onOpenAppDetailsSettings,
                onOpenInstallUnknownAppsSettings = onOpenInstallUnknownAppsSettings,
                onCheckOtaUpdates = onCheckOtaUpdates,
                onDownloadAndInstallOta = onDownloadAndInstallOta,
                onSelectBleWriteChar = onSelectBleWriteChar,
                onSelectBleProtocol = onSelectBleProtocol,
                onTestLedPower = onTestLedPower,
                onTestLedWarmColor = onTestLedWarmColor,
                    onResetConfiguration = onResetConfiguration,
                    onClearLogs = onClearLogs
                )
            }
        } else if (showSystemTabInWizard) {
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
                    showSystemTabInWizard = false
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
                    onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                    onOpenDreamSettings = onOpenDreamSettings,
                    onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
                    onOpenAppDetails = onOpenAppDetailsSettings,
                    onSkip = onSkipAutoDock
                )

                1 -> StepBurnInAndDuoInfo(
                    burnInMode = settings.burnInMode,
                    burnInDelayMinutes = settings.burnInDelayMinutes,
                    onSelectBurnIn = onSelectBurnInMode,
                    onSelectBurnInDelayMinutes = onSelectBurnInDelayMinutes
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
                    onRequestAudioPermission = {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestLocationPermission = {
                        locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    onTestWeather = {
                        if (permissions.hasCoarseLocation) onTestWeatherLive()
                        else locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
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
                    onRequestBlePermissions = { blePermissionLauncher.launch(requiredBlePermissions) },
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

    val footerContent: @Composable () -> Unit = {
        if (settings.isSetupCompleted) {
            Button(
                onClick = onDismissIfAlreadyConfigured,
                colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_launch_nightstand_button")
            ) {
                Text("Lanzar modo buró", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else if (!showSystemTabInWizard) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stepIndex > 0) {
                    OutlinedButton(
                        onClick = { onSelectStepIndex(stepIndex - 1) },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = BuroIvory)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Atrás", color = BuroIvory, maxLines = 1)
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }

                if (stepIndex < TOTAL_SETUP_STEPS - 1) {
                    Button(
                        onClick = { onSelectStepIndex(stepIndex + 1) },
                        enabled = canAdvanceCurrentStep,
                        colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("setup_next_button")
                    ) {
                        Text("Siguiente", maxLines = 1)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                    }
                } else {
                    Button(
                        onClick = onLaunchNightstand,
                        enabled = canAdvanceCurrentStep,
                        colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("launch_nightstand_button")
                    ) {
                        Text("Lanzar buró", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(BuroObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(BuroSurface)
                    .border(1.dp, BuroCardBorder, RoundedCornerShape(22.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left rail: title, version, tabs/steps, primary CTA
                Column(
                    modifier = Modifier
                        .width(216.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.isSetupCompleted) "Ajustes" else "Configuración",
                                style = MaterialTheme.typography.titleLarge,
                                color = BuroIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelMedium,
                                color = BuroMuted
                            )
                        }

                        if (settings.isSetupCompleted) {
                            IconButton(
                                onClick = onDismissIfAlreadyConfigured,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("close_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Volver al reloj",
                                    tint = BuroIvory
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (settings.isSetupCompleted) {
                            if (showAdvancedMenu) {
                                SettingsTab.entries.forEach { tab ->
                                val selected = tab == selectedSettingsTab
                                val hasOtaBadge = tab == SettingsTab.ADVANCED && otaStatus is OtaStatus.UpdateAvailable
                                Surface(
                                    onClick = { onSelectSettingsTab(tab) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f),
                                    border = BorderStroke(1.dp, if (selected || hasOtaBadge) BuroAmber else BuroCardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("settings_tab_${tab.name.lowercase()}")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = if (hasOtaBadge) "${tab.label} •" else tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) BuroAmber else BuroIvory,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            }
                        } else {
                            Text(
                                text = "Paso ${stepIndex + 1} de $TOTAL_SETUP_STEPS",
                                style = MaterialTheme.typography.labelLarge,
                                color = BuroAmber
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                repeat(TOTAL_SETUP_STEPS) { idx ->
                                    val active = !showSystemTabInWizard && idx == stepIndex
                                    val done = idx < stepIndex
                                    Box(
                                        modifier = Modifier
                                            .weight(if (active) 2f else 1f)
                                            .height(6.dp)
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
                                onClick = { showSystemTabInWizard = !showSystemTabInWizard },
                                border = BorderStroke(1.dp, if (showSystemTabInWizard || hasUpdateBadge) BuroAmber else BuroCardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_system_ota_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = if (showSystemTabInWizard || hasUpdateBadge) BuroAmber else BuroIvory,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showSystemTabInWizard) "Ver pasos" else if (hasUpdateBadge) "OTA lista" else "Sistema / OTA",
                                    color = if (showSystemTabInWizard || hasUpdateBadge) BuroAmber else BuroIvory,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    footerContent()
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(BuroCardBorder)
                )

                // Right detail pane
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    bodyContent()
                }
            }
        } else {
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
                // Header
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
                                text = if (settings.isSetupCompleted) "Ajustes de Buró" else "Configuración de Buró",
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
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("close_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Volver al reloj",
                                    tint = BuroIvory
                                )
                            }
                        }
                    }

                    if (settings.isSetupCompleted) {
                        if (showAdvancedMenu) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .testTag("settings_tabs_bar"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SettingsTab.entries.forEach { tab ->
                                    val selected = tab == selectedSettingsTab
                                    val hasOtaBadge = tab == SettingsTab.ADVANCED && otaStatus is OtaStatus.UpdateAvailable
                                    Surface(
                                        onClick = { onSelectSettingsTab(tab) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) BuroAmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                                        border = BorderStroke(1.dp, if (selected || hasOtaBadge) BuroAmber else BuroCardBorder),
                                        modifier = Modifier
                                            .height(42.dp)
                                            .testTag("settings_tab_${tab.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (hasOtaBadge) "${tab.label} •" else tab.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) BuroAmber else BuroIvory,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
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
                                    val active = !showSystemTabInWizard && idx == stepIndex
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
                                onClick = { showSystemTabInWizard = !showSystemTabInWizard },
                                border = BorderStroke(1.dp, if (showSystemTabInWizard || hasUpdateBadge) BuroAmber else BuroCardBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_system_ota_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = if (showSystemTabInWizard || hasUpdateBadge) BuroAmber else BuroIvory,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showSystemTabInWizard) "Ver pasos" else if (hasUpdateBadge) "OTA lista" else "Sistema / OTA",
                                    color = if (showSystemTabInWizard || hasUpdateBadge) BuroAmber else BuroIvory,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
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
                    bodyContent()
                }

                // Persistent footer action
                footerContent()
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
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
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
                label = "Sin optimización de batería (OPPO)",
                granted = permissions.isIgnoringBatteryOptimizations,
                buttonText = "Permitir",
                onAction = onOpenBatteryOptimizationSettings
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
    burnInDelayMinutes: Int,
    onSelectBurnIn: (BurnInMode) -> Unit,
    onSelectBurnInDelayMinutes: (Int) -> Unit
) {
    SetupSectionCard(title = "2. Protección anti-quemadura AMOLED") {
        Text(
            text = "Aplica un leve desplazamiento de píxeles (1–2 px) cada minuto y patrón ajedrez muy tenue en todos los modos.",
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
                    modifier = Modifier.weight(1f).height(50.dp)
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

        if (burnInMode != BurnInMode.OFF) {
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
                    val selected = mins == burnInDelayMinutes
                    Surface(
                        onClick = { onSelectBurnInDelayMinutes(mins) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) BuroAmber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wizard_burn_in_delay_${mins}m")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$mins min",
                                color = if (selected) BuroAmber else BuroIvory,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        BurnInMagnifiedPreview(
            minuteTick = 0L,
            enabled = burnInMode != BurnInMode.OFF,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        )
    }

    SetupSectionCard(title = "Tarjetas en modo Duo") {
        Text(
            text = "En modo Duo la hora queda fija a la izquierda. Desliza arriba o abajo sobre la tarjeta derecha para alternar Clima, Música, Alarma, Luces, Dormir y Temporizador.",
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
                    modifier = Modifier.weight(1f).height(50.dp)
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
                    else -> "Lectura actual: ${"%.1f".format(currentLux)} lux"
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
                    modifier = Modifier.weight(1f).height(50.dp)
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
    weather: WeatherData,
    isWeatherLoading: Boolean,
    musicError: String?,
    locationError: String?,
    skipped: Boolean,
    onOpenNotifSettings: () -> Unit,
    onVerifyMusic: () -> Unit,
    onRequestAudioPermission: () -> Unit,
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
            label = "Audio del sistema / Beat LED (RECORD_AUDIO)",
            granted = permissions.hasRecordAudio,
            buttonText = "Conceder",
            onAction = onRequestAudioPermission
        )
        Text(
            text = "Necesario para que el efecto Música de la tira LED reaccione al ritmo real en vez de pulso simulado.",
            style = MaterialTheme.typography.bodySmall,
            color = BuroMuted
        )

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
            modifier = Modifier.fillMaxWidth().height(48.dp)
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
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
