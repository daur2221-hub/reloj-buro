package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppDiagnosticLogger
import com.example.model.AmbientLightMode
import com.example.service.DockMonitorService
import com.example.ui.BuroViewModel
import com.example.ui.nightstand.NightstandShell
import com.example.ui.setup.SetupWizardScreen
import com.example.ui.theme.BuroTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BuroViewModel by viewModels()

    private var launchedViaAutoDock = false
    private var sawChargingSession = false

    private val powerAndCloseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                DockMonitorService.ACTION_CLOSE_BURO -> {
                    val s = viewModel.settings.value
                    if (s.isSetupCompleted &&
                        s.autoDockEnabled &&
                        !s.skippedAutoDock &&
                        !viewModel.isSettingsOpen.value &&
                        launchedViaAutoDock
                    ) {
                        finishAndRemoveTask()
                    }
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    sawChargingSession = true
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    val s = viewModel.settings.value
                    if (s.isSetupCompleted &&
                        s.autoDockEnabled &&
                        !s.skippedAutoDock &&
                        !viewModel.isSettingsOpen.value &&
                        (launchedViaAutoDock || sawChargingSession)
                    ) {
                        finishAndRemoveTask()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppDiagnosticLogger.init(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureImmersiveNightstandWindow()
        launchedViaAutoDock = intent?.getBooleanExtra(DockMonitorService.EXTRA_AUTO_DOCKED, false) == true
        sawChargingSession = isCurrentlyCharging()

        val filter = IntentFilter().apply {
            addAction(DockMonitorService.ACTION_CLOSE_BURO)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(powerAndCloseReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(powerAndCloseReceiver, filter)
            }
        }.onFailure { err ->
            AppDiagnosticLogger.logError("MainActivity", "Error registrando receptor de energía", err)
        }

        setContent {
            BuroTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
                val setupStepIndex by viewModel.setupStepIndex.collectAsStateWithLifecycle()
                val permissionSnapshot by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
                val ambientMode by viewModel.ambientMode.collectAsStateWithLifecycle()
                val currentLux by viewModel.currentLux.collectAsStateWithLifecycle()
                val hasLightSensor by viewModel.hasLightSensor.collectAsStateWithLifecycle()
                val formattedTime by viewModel.formattedTime.collectAsStateWithLifecycle()
                val formattedDate by viewModel.formattedDate.collectAsStateWithLifecycle()
                val minuteOfDay by viewModel.minuteOfDay.collectAsStateWithLifecycle()
                val minuteTick by viewModel.minuteTick.collectAsStateWithLifecycle()
                val activeDuoCard by viewModel.activeDuoCard.collectAsStateWithLifecycle()
                val weather by viewModel.weather.collectAsStateWithLifecycle()
                val isWeatherLoading by viewModel.isWeatherLoading.collectAsStateWithLifecycle()
                val music by viewModel.musicState.collectAsStateWithLifecycle()
                val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
                val showLyricsView by viewModel.showLyricsView.collectAsStateWithLifecycle()
                val nextAlarm by viewModel.nextAlarm.collectAsStateWithLifecycle()
                val ledTimerSec by viewModel.ledOffTimerRemainingSec.collectAsStateWithLifecycle()
                val sleepTimerSec by viewModel.sleepTimerRemainingSec.collectAsStateWithLifecycle()
                val activeLedEffect by viewModel.activeLedEffect.collectAsStateWithLifecycle()
                val ledEffectSpeed by viewModel.ledEffectSpeed.collectAsStateWithLifecycle()
                val otaStatus by viewModel.otaStatus.collectAsStateWithLifecycle()
                val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
                val lastCrashSummary by viewModel.lastCrashSummary.collectAsStateWithLifecycle()

                val bleConnState by viewModel.bleController.connectionState.collectAsStateWithLifecycle()
                val bleDevices by viewModel.bleController.discoveredDevices.collectAsStateWithLifecycle()
                val bleConnectedName by viewModel.bleController.connectedDeviceName.collectAsStateWithLifecycle()
                val bleWritableChars by viewModel.bleController.writableCharacteristics.collectAsStateWithLifecycle()
                val bleSelectedWriteChar by viewModel.bleController.selectedWriteCharUuid.collectAsStateWithLifecycle()
                val bleProtocol by viewModel.bleController.protocolVariant.collectAsStateWithLifecycle()
                val bleLogs by viewModel.bleController.logs.collectAsStateWithLifecycle()
                val bleLastError by viewModel.bleController.lastError.collectAsStateWithLifecycle()
                val isLedPowerOn by viewModel.bleController.isLedPowerOn.collectAsStateWithLifecycle()
                val hasCompletedLedTest by viewModel.bleController.hasCompletedMinimalTest.collectAsStateWithLifecycle()

                val showWizard = !settings.isSetupCompleted || isSettingsOpen

                // Force Portrait for setup/settings and Sensor Landscape for Nightstand mode
                LaunchedEffect(showWizard) {
                    requestedOrientation = if (showWizard) {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                    if (showWizard) {
                        viewModel.checkOtaOnSettingsOpened()
                    }
                }

                // Adjust physical window screen brightness by ambient light mode
                LaunchedEffect(ambientMode, showWizard) {
                    applyWindowBrightness(if (showWizard) AmbientLightMode.NORMAL else ambientMode)
                }

                if (showWizard) {
                    SetupWizardScreen(
                        settings = settings,
                        stepIndex = setupStepIndex,
                        permissions = permissionSnapshot,
                        hasLightSensor = hasLightSensor,
                        currentLux = currentLux,
                        weather = weather,
                        isWeatherLoading = isWeatherLoading,
                        music = music,
                        nextAlarm = nextAlarm,
                        bleConnectionState = bleConnState,
                        bleDevices = bleDevices,
                        bleWritableChars = bleWritableChars,
                        bleSelectedWriteChar = bleSelectedWriteChar,
                        bleProtocol = bleProtocol,
                        bleLogs = bleLogs,
                        bleLastError = bleLastError,
                        hasCompletedLedTest = hasCompletedLedTest,
                        requiredBlePermissions = viewModel.bleController.requiredPermissions(),
                        otaStatus = otaStatus,
                        diagnosticLogs = diagnosticLogs,
                        lastCrashSummary = lastCrashSummary,
                        onSelectStepIndex = viewModel::setSetupStepIndex,
                        onRefreshPermissions = viewModel::refreshPermissionStates,
                        onToggleAutoDock = viewModel::setAutoDockEnabled,
                        onSkipAutoDock = viewModel::skipAutoDockForNow,
                        onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                        onOpenDreamSettings = viewModel::openDreamSettings,
                        onOpenAppDetailsSettings = viewModel::openAppDetailsSettings,
                        onSelectBurnInMode = viewModel::setBurnInMode,
                        onSelectLightSpeed = viewModel::setLightResponseSpeed,
                        onSelectSleepTimeout = viewModel::setSleepTimeoutMinutes,
                        onOpenNotificationListenerSettings = viewModel::openNotificationAccessSettings,
                        onRefreshMediaSession = viewModel::refreshMediaSession,
                        onTestWeatherLive = { viewModel.refreshWeather(requireLive = true) },
                        onSetSkippedMusicWeather = viewModel::setSkippedMusicWeather,
                        onOpenSystemClock = viewModel::openSystemClock,
                        onRefreshAlarm = viewModel::refreshAlarm,
                        onSetSkippedAlarm = viewModel::setSkippedAlarm,
                        onScanBle = viewModel::scanAndPairLed,
                        onConnectBleDevice = viewModel::connectLedDevice,
                        onSelectBleWriteChar = viewModel::selectLedWriteCharacteristic,
                        onSelectBleProtocol = viewModel::selectLedProtocol,
                        onTestLedPower = viewModel::sendLedPower,
                        onTestLedWarmColor = {
                            viewModel.setLedColorAndBrightness(0xFFFF9838.toInt(), 0.85f)
                        },
                        onSetSkippedBle = viewModel::setSkippedBle,
                        onOpenInstallUnknownAppsSettings = viewModel::openInstallUnknownAppsSettings,
                        onSetSkippedOtaPermission = viewModel::setSkippedOtaPermission,
                        onCheckOtaUpdates = viewModel::checkOtaManually,
                        onDownloadAndInstallOta = viewModel::startOtaDownloadAndInstall,
                        onResetConfiguration = viewModel::resetConfiguration,
                        onClearLogs = viewModel::clearDiagnosticLogs,
                        onLaunchNightstand = viewModel::completeSetupAndLaunchNightstand,
                        onDismissIfAlreadyConfigured = viewModel::closeSetupWizardIfConfigured
                    )
                } else {
                    NightstandShell(
                        formattedTime = formattedTime,
                        formattedDate = formattedDate,
                        minuteOfDay = minuteOfDay,
                        minuteTick = minuteTick,
                        burnInMode = settings.burnInMode,
                        ambientMode = ambientMode,
                        activeDuoCard = activeDuoCard,
                        weather = weather,
                        music = music,
                        lyricsState = lyricsState,
                        showLyricsView = showLyricsView,
                        nextAlarm = nextAlarm,
                        isLedOn = isLedPowerOn,
                        ledColorArgb = settings.ledColorArgb,
                        ledSecondaryColorArgb = settings.ledSecondaryColorArgb,
                        ledBrightness = settings.ledBrightness,
                        ledTimerRemainingSec = ledTimerSec,
                        activeLedEffect = activeLedEffect,
                        ledEffectSpeed = ledEffectSpeed,
                        sleepTimerRemainingSec = sleepTimerSec,
                        bleConnectionState = bleConnState,
                        bleConnectedName = bleConnectedName,
                        bleDiscoveredDevices = bleDevices,
                        bleLastError = bleLastError,
                        hasBlePermissions = permissionSnapshot.hasBlePermissions,
                        requiredBlePermissions = viewModel.bleController.requiredPermissions(),
                        onUserInteraction = viewModel::registerUserInteraction,
                        onWakeFromSleep = { viewModel.wakeFromSleep() },
                        onOpenSetupLongPress = viewModel::openSetupWizard,
                        onSelectDuoCard = viewModel::selectActiveDuoCard,
                        onToggleMusicPlayPause = viewModel::togglePlayPause,
                        onNextTrack = viewModel::skipNext,
                        onPreviousTrack = viewModel::skipPrevious,
                        onToggleLyricsView = viewModel::toggleLyricsView,
                        onOpenClockApp = viewModel::openSystemClock,
                        onToggleLedPower = viewModel::toggleLedPower,
                        onChangeLedColorAndBrightness = viewModel::setLedColorAndBrightness,
                        onSelectLedSecondaryColor = viewModel::setLedSecondaryColor,
                        onSelectLedTimer = viewModel::setLedOffTimer,
                        onStartLedEffect = viewModel::startLedEffect,
                        onStopLedEffect = viewModel::stopLedEffect,
                        onSelectLedEffectSpeed = viewModel::setLedEffectSpeed,
                        onSelectSleepTimer = viewModel::startSleepTimer,
                        onScanBle = viewModel::scanAndPairLed,
                        onDisconnectBle = { viewModel.bleController.disconnect() },
                        onConnectBleDevice = viewModel::connectLedDevice
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(DockMonitorService.EXTRA_AUTO_DOCKED, false)) {
            launchedViaAutoDock = true
            sawChargingSession = true
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForegroundStarted()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumed()
    }

    override fun onStop() {
        viewModel.onForegroundStopped()
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(powerAndCloseReceiver) }
        super.onDestroy()
    }

    private fun configureImmersiveNightstandWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun applyWindowBrightness(mode: AmbientLightMode) {
        val attrs = window.attributes
        attrs.screenBrightness = when (mode) {
            AmbientLightMode.NORMAL -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            AmbientLightMode.NIGHT -> 0.04f
            AmbientLightMode.SLEEP -> 0.005f
        }
        window.attributes = attrs
    }

    private fun isCurrentlyCharging(): Boolean {
        val battery = runCatching {
            registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return false
        val plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        return plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
    }
}
