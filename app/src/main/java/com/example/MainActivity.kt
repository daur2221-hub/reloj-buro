package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppDiagnosticLogger
import com.example.model.AmbientLightMode
import com.example.model.SettingsTab
import com.example.service.DockMonitorService
import com.example.service.shouldPromptFullScreenIntent
import com.example.ui.BuroViewModel
import com.example.ui.components.MiniAlmaPreloader
import com.example.ui.nightstand.NightstandShell
import com.example.ui.setup.SetupWizardScreen
import com.example.ui.theme.BuroTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BuroViewModel by viewModels()

    private var launchedViaAutoDock = false
    private var sawChargingSession = false
    private var isInWizardMode = false
    private var isForegroundStarted by mutableStateOf(false)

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
                        closeNightstandCleanly("Desconexión recibida del servicio monitor")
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
                        closeNightstandCleanly("Cargador desconectado")
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppDiagnosticLogger.init(applicationContext)
        MiniAlmaPreloader.preload(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DockMonitorService.updateSystemOrientation(
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        )
        launchedViaAutoDock = intent?.getBooleanExtra(DockMonitorService.EXTRA_AUTO_DOCKED, false) == true
        sawChargingSession = isCurrentlyCharging()
        if (launchedViaAutoDock) {
            DockMonitorService.cancelFullScreenWakeNotification(this)
            viewModel.openNightstandFromAutoDock()
        }
        configureImmersiveNightstandWindow(allowOverLockScreen = launchedViaAutoDock)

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
                val isSettingsLoaded by viewModel.isSettingsLoaded.collectAsStateWithLifecycle()
                val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
                val setupStepIndex by viewModel.setupStepIndex.collectAsStateWithLifecycle()
                val selectedSettingsTab by viewModel.selectedSettingsTab.collectAsStateWithLifecycle()
                val permissionSnapshot by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
                val dockDiagnostics by viewModel.dockDiagnostics.collectAsStateWithLifecycle()
                val ambientMode by viewModel.ambientMode.collectAsStateWithLifecycle()
                val isTemporarilyBright by viewModel.isTemporarilyBright.collectAsStateWithLifecycle()
                val isAntiBurnInEngaged by viewModel.isAntiBurnInEngaged.collectAsStateWithLifecycle()
                val isBurnInShiftPaused by viewModel.isBurnInShiftPaused.collectAsStateWithLifecycle()
                val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
                val flashlightNotice by viewModel.flashlightNotice.collectAsStateWithLifecycle()
                val burnInTestVisible by viewModel.burnInTestVisible.collectAsStateWithLifecycle()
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
                val musicHistory by viewModel.musicHistory.collectAsStateWithLifecycle()
                val musicHistoryArt by viewModel.musicHistoryArt.collectAsStateWithLifecycle()
                val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
                val showLyricsView by viewModel.showLyricsView.collectAsStateWithLifecycle()
                val showQueueView by viewModel.showQueueView.collectAsStateWithLifecycle()
                val showGridView by viewModel.showGridView.collectAsStateWithLifecycle()
                val gridStatusMessage by viewModel.gridStatusMessage.collectAsStateWithLifecycle()
                val queueItems by viewModel.queueItems.collectAsStateWithLifecycle()
                val queueStatusMessage by viewModel.queueStatusMessage.collectAsStateWithLifecycle()
                val mediaBrowserProbeResult by viewModel.mediaBrowserProbeResult.collectAsStateWithLifecycle()
                val isProbingMediaBrowser by viewModel.isProbingMediaBrowser.collectAsStateWithLifecycle()
                val musicLaunchError by viewModel.musicLaunchError.collectAsStateWithLifecycle()
                val mediaVolume by viewModel.mediaVolume.collectAsStateWithLifecycle()
                val nextAlarm by viewModel.nextAlarm.collectAsStateWithLifecycle()
                val batteryStatus by viewModel.batteryStatus.collectAsStateWithLifecycle()
                val generalTimer by viewModel.generalTimer.collectAsStateWithLifecycle()
                val ledTimerSec by viewModel.ledOffTimerRemainingSec.collectAsStateWithLifecycle()
                val sleepTimerSec by viewModel.sleepTimerRemainingSec.collectAsStateWithLifecycle()
                val activeLedEffect by viewModel.activeLedEffect.collectAsStateWithLifecycle()
                val ledEffectSpeed by viewModel.ledEffectSpeed.collectAsStateWithLifecycle()
                val musicReactorStatus by viewModel.musicReactorStatus.collectAsStateWithLifecycle()
                val musicBeatCount by viewModel.musicLightReactor.beatHitCount.collectAsStateWithLifecycle()
                val otaStatus by viewModel.otaStatus.collectAsStateWithLifecycle()
                val dismissedOtaVersionCode by viewModel.dismissedOtaVersionCode.collectAsStateWithLifecycle()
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

                val showWizard = isSettingsLoaded && (!settings.isSetupCompleted || isSettingsOpen)
                isInWizardMode = showWizard
                var fullScreenPromptDismissed by remember { mutableStateOf(false) }
                var loggedMissingFullScreen by remember { mutableStateOf(false) }
                val needsFullScreenIntent = isSettingsLoaded && shouldPromptFullScreenIntent(
                    sdkInt = Build.VERSION.SDK_INT,
                    isSetupCompleted = settings.isSetupCompleted,
                    autoDockEnabled = settings.autoDockEnabled,
                    skippedAutoDock = settings.skippedAutoDock,
                    hasFullScreenIntentPermission = permissionSnapshot.hasFullScreenIntentPermission
                )
                LaunchedEffect(permissionSnapshot.hasFullScreenIntentPermission, needsFullScreenIntent) {
                    if (permissionSnapshot.hasFullScreenIntentPermission) {
                        fullScreenPromptDismissed = false
                        loggedMissingFullScreen = false
                    } else if (needsFullScreenIntent && !loggedMissingFullScreen) {
                        loggedMissingFullScreen = true
                        AppDiagnosticLogger.logInfo(
                            "Permisos",
                            "Pantalla completa sobre bloqueo (fullScreenIntent) está revocado; mostrando aviso al abrir."
                        )
                    }
                }
                val showFullScreenIntentPrompt = needsFullScreenIntent && !fullScreenPromptDismissed

                // Menús/configuración libres (vertical y horizontal); modo buró iniciado siempre horizontal.
                LaunchedEffect(isSettingsLoaded, showWizard) {
                    if (!isSettingsLoaded) return@LaunchedEffect
                    val desiredOrientation = if (showWizard) {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                    if (requestedOrientation != desiredOrientation) {
                        requestedOrientation = desiredOrientation
                    }
                    if (showWizard) {
                        viewModel.checkOtaOnSettingsOpened()
                    } else {
                        viewModel.checkOtaSilentlyInNightstand()
                    }
                }

                // Pause DockMonitorService polling & accelerometer whenever Nightstand is actively open
                LaunchedEffect(isForegroundStarted, isSettingsLoaded, showWizard) {
                    if (isSettingsLoaded) {
                        DockMonitorService.setNightstandActive(
                            applicationContext,
                            active = isForegroundStarted && !showWizard
                        )
                    }
                }

                // Adjust physical window brightness by ambient light mode & temporary interaction lift
                LaunchedEffect(ambientMode, isTemporarilyBright, showWizard, isSettingsLoaded) {
                    if (!isSettingsLoaded) return@LaunchedEffect
                    applyWindowBrightness(
                        mode = if (showWizard) AmbientLightMode.NORMAL else ambientMode,
                        isTemporarilyBright = isTemporarilyBright
                    )
                }

                if (!isSettingsLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    )
                } else if (showWizard) {
                    SetupWizardScreen(
                        settings = settings,
                        stepIndex = setupStepIndex,
                        selectedSettingsTab = selectedSettingsTab,
                        permissions = permissionSnapshot,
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
                        onSelectSettingsTab = viewModel::selectSettingsTab,
                        onRefreshPermissions = viewModel::refreshPermissionStates,
                        onToggleAutoDock = viewModel::setAutoDockEnabled,
                        onSkipAutoDock = viewModel::skipAutoDockForNow,
                        onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                        onOpenFullScreenIntentSettings = viewModel::openFullScreenIntentSettings,
                        showFullScreenIntentPrompt = needsFullScreenIntent,
                        onOpenDreamSettings = viewModel::openDreamSettings,
                        onOpenBatteryOptimizationSettings = viewModel::openBatteryOptimizationSettings,
                        onOpenAppDetailsSettings = viewModel::openAppDetailsSettings,
                        onSelectBurnInMode = viewModel::setBurnInMode,
                        onSelectBurnInDelayMinutes = viewModel::setBurnInDelayMinutes,
                        onTriggerBurnInTest = viewModel::triggerVisibleBurnInTest,
                        onUpdateClockCustomization = viewModel::setClockCustomization,
                        onSelectCameraIslandMode = viewModel::setCameraIslandMode,
                        onSelectLightSpeed = viewModel::setLightResponseSpeed,
                        onSetCustomNightLuxThreshold = viewModel::setCustomNightLuxThreshold,
                        onSetNightReturnDelaySec = viewModel::setNightReturnDelaySec,
                        onSelectSleepTimeout = viewModel::setSleepTimeoutMinutes,
                        onOpenNotificationListenerSettings = viewModel::openNotificationAccessSettings,
                        onRefreshMediaSession = viewModel::refreshMediaSession,
                        onRunMediaBrowserProbe = viewModel::runMediaBrowserProbe,
                        onUpdateMusicLightConfig = viewModel::setMusicLightConfig,
                        onTestWeatherLive = { viewModel.refreshWeather(requireLive = true) },
                        onSetSkippedMusicWeather = viewModel::setSkippedMusicWeather,
                        onOpenSystemClock = viewModel::openSystemClock,
                        onRefreshAlarm = viewModel::refreshAlarm,
                        onOpenExactAlarmSettings = viewModel::openExactAlarmSettings,
                        onUpdateSunriseAlarm = viewModel::setSunriseAlarmSettings,
                        onSetSkippedAlarm = viewModel::setSkippedAlarm,
                        onScanBle = viewModel::scanAndPairLed,
                        onDisconnectBle = viewModel::disconnectBleManually,
                        onConnectBleDevice = viewModel::connectLedDevice,
                        onSelectBleWriteChar = viewModel::selectLedWriteCharacteristic,
                        onSelectBleProtocol = viewModel::selectLedProtocol,
                        onTestLedPower = viewModel::sendLedPower,
                        onTestLedWarmColor = {
                            viewModel.setLedColorAndBrightness(0xFFFF9838.toInt(), 0.85f)
                        },
                        onUpdateLedCalibration = viewModel::setLedCalibration,
                        onTestCalibrationColor = { argb ->
                            viewModel.setLedColorAndBrightness(argb, settings.ledBrightness)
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
                        settings = settings,
                        ambientMode = ambientMode,
                        isTemporarilyBright = isTemporarilyBright,
                        isAntiBurnInEngaged = isAntiBurnInEngaged,
                        isBurnInShiftPaused = isBurnInShiftPaused,
                        burnInTestVisible = burnInTestVisible,
                        activeDuoCard = activeDuoCard,
                        weather = weather,
                        music = music,
                        musicHistory = musicHistory,
                        musicHistoryArt = musicHistoryArt,
                        lyricsState = lyricsState,
                        showLyricsView = showLyricsView,
                        showQueueView = showQueueView,
                        showGridView = showGridView,
                        gridStatusMessage = gridStatusMessage,
                        queueItems = queueItems,
                        queueStatusMessage = queueStatusMessage,
                        musicLaunchError = musicLaunchError,
                        mediaVolume = mediaVolume,
                        nextAlarm = nextAlarm,
                        batteryStatus = batteryStatus,
                        generalTimer = generalTimer,
                        isLedOn = isLedPowerOn,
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
                        hasRecordAudioPermission = permissionSnapshot.hasRecordAudio,
                        musicReactorStatus = musicReactorStatus,
                        musicBeatCount = musicBeatCount,
                        otaStatus = otaStatus,
                        dismissedOtaVersionCode = dismissedOtaVersionCode,
                        onRefreshPermissions = viewModel::refreshPermissionStates,
                        onUserInteraction = viewModel::registerUserInteraction,
                        onWakeFromSleep = { viewModel.wakeFromSleep() },
                        onOpenSettings = { viewModel.openSetupWizard() },
                        isFlashlightOn = isFlashlightOn,
                        flashlightNotice = flashlightNotice,
                        onToggleFlashlight = viewModel::toggleFlashlight,
                        onOpenOtaSettings = { viewModel.openSetupWizard(SettingsTab.ADVANCED) },
                        showFullScreenIntentPrompt = showFullScreenIntentPrompt,
                        onOpenFullScreenIntentSettings = viewModel::openFullScreenIntentSettings,
                        onDismissFullScreenIntentPrompt = { fullScreenPromptDismissed = true },
                        onDirectOtaUpdate = viewModel::downloadAndInstallFromBanner,
                        onDismissOtaBanner = viewModel::dismissOtaBanner,
                        onSelectDuoCard = viewModel::selectActiveDuoCard,
                        onToggleMusicPlayPause = viewModel::togglePlayPause,
                        onNextTrack = viewModel::skipNext,
                        onPreviousTrack = viewModel::skipPrevious,
                        onToggleLyricsView = viewModel::toggleLyricsView,
                        onToggleQueueView = viewModel::toggleQueueView,
                        onToggleGridView = viewModel::toggleGridView,
                        onPlayHistoryEntry = { entry -> viewModel.playHistoryEntry(entry, this@MainActivity) },
                        onSkipToQueueItem = viewModel::skipToQueueItem,
                        onOpenMusicApp = { viewModel.openActiveMediaApp(this@MainActivity) },
                        onSetMediaVolume = viewModel::setMediaVolume,
                        onOpenClockApp = viewModel::openSystemClock,
                        onToggleLedPower = viewModel::toggleLedPower,
                        onChangeLedColorAndBrightness = viewModel::setLedColorAndBrightness,
                        onSelectLedSecondaryColor = viewModel::setLedSecondaryColor,
                        onSelectLedTimer = viewModel::setLedOffTimer,
                        onStartLedEffect = viewModel::startLedEffect,
                        onStopLedEffect = viewModel::stopLedEffect,
                        onSelectLedEffectSpeed = viewModel::setLedEffectSpeed,
                        onUpdateCinemaConfig = viewModel::setCinemaConfig,
                        onUpdateMusicLightConfig = viewModel::setMusicLightConfig,
                        onSelectSleepTimer = viewModel::startSleepTimer,
                        onSetGeneralTimerMinutes = viewModel::setGeneralTimerMinutes,
                        onStartOrResumeGeneralTimer = viewModel::startOrResumeGeneralTimer,
                        onPauseGeneralTimer = viewModel::pauseGeneralTimer,
                        onCancelGeneralTimer = viewModel::cancelGeneralTimer,
                        onDismissGeneralTimerFinish = viewModel::dismissGeneralTimerFinish,
                        onScanBle = viewModel::scanAndPairLed,
                        onDisconnectBle = viewModel::disconnectBleManually,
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
            DockMonitorService.cancelFullScreenWakeNotification(this)
            launchedViaAutoDock = true
            sawChargingSession = true
            viewModel.openNightstandFromAutoDock()
            configureImmersiveNightstandWindow(allowOverLockScreen = true)
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        if (isInMultiWindowMode && !isFinishing) {
            AppDiagnosticLogger.logInfo(
                "Ventana",
                "Ventana flotante/dividida detectada (${newConfig.screenWidthDp}x${newConfig.screenHeightDp}dp); restaurando pantalla completa."
            )
            relaunchFullscreenIfNeeded()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode && !isFinishing) {
            AppDiagnosticLogger.logInfo("Ventana", "Modo PiP detectado; restaurando pantalla completa.")
            relaunchFullscreenIfNeeded()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val isLand = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        DockMonitorService.updateSystemOrientation(isLand)
        AppDiagnosticLogger.logInfo(
            "Ventana",
            "Orientación actualizada: ${if (isLand) "Horizontal" else "Vertical"} (${newConfig.screenWidthDp}x${newConfig.screenHeightDp}dp)."
        )
        if (!isInWizardMode && !isFinishing && isInMultiWindowMode) {
            AppDiagnosticLogger.logInfo(
                "Ventana",
                "Ventana flotante/dividida detectada (${newConfig.screenWidthDp}x${newConfig.screenHeightDp}dp); restaurando pantalla completa."
            )
            relaunchFullscreenIfNeeded()
        }
    }

    override fun onStart() {
        super.onStart()
        isForegroundStarted = true
        DockMonitorService.setActivityVisible(applicationContext, true)
        DockMonitorService.cancelFullScreenWakeNotification(this)
        viewModel.onForegroundStarted()
    }

    override fun onResume() {
        super.onResume()
        DockMonitorService.setActivityVisible(applicationContext, true)
        DockMonitorService.cancelFullScreenWakeNotification(this)
        viewModel.onResumed()
    }

    override fun onStop() {
        isForegroundStarted = false
        DockMonitorService.setNightstandActive(applicationContext, false)
        DockMonitorService.setActivityVisible(applicationContext, false)
        viewModel.onForegroundStopped()
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(powerAndCloseReceiver) }
        super.onDestroy()
    }

    private fun relaunchFullscreenIfNeeded() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        runCatching { startActivity(intent) }
    }

    private fun closeNightstandCleanly(reason: String) {
        viewModel.turnOffFlashlight("cierre de modo buró: $reason")
        AppDiagnosticLogger.logInfo("MainActivity", "Cerrando modo buró: $reason")
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(false)
            setTurnScreenOn(false)
        } else {
            @Suppress("DEPRECATION")
            window.clearFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        finishAndRemoveTask()
    }

    private fun configureImmersiveNightstandWindow(allowOverLockScreen: Boolean) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (allowOverLockScreen) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun applyWindowBrightness(
        mode: AmbientLightMode,
        isTemporarilyBright: Boolean
    ) {
        val attrs = window.attributes
        attrs.screenBrightness = when {
            mode == AmbientLightMode.NORMAL -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            mode == AmbientLightMode.NIGHT && isTemporarilyBright -> 0.26f
            mode == AmbientLightMode.NIGHT -> 0.04f
            else -> 0.005f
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
