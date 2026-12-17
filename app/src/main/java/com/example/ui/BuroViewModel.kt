package com.example.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlarmRepository
import com.example.data.AmbientLightController
import com.example.data.AppDiagnosticLogger
import com.example.data.BleLedController
import com.example.data.MediaSessionRepository
import com.example.data.OtaStatus
import com.example.data.OtaUpdateRepository
import com.example.data.RemoteVersionInfo
import com.example.data.SettingsRepository
import com.example.data.WeatherRepository
import com.example.model.AmbientLightMode
import com.example.model.BleProtocolVariant
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.DuoCardType
import com.example.model.LightResponseSpeed
import com.example.model.NextAlarmInfo
import com.example.model.PermissionStatusSnapshot
import com.example.model.WeatherData
import com.example.service.BuroDreamService
import com.example.service.DockMonitorService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class BuroViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepo = SettingsRepository(appContext)
    val ambientLightController = AmbientLightController(appContext)
    val weatherRepo = WeatherRepository(appContext)
    val alarmRepo = AlarmRepository(appContext)
    val mediaRepo = MediaSessionRepository(appContext)
    val bleController = BleLedController(appContext)
    val otaRepo = OtaUpdateRepository(appContext)

    val settings: StateFlow<BuroSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuroSettings())

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _setupStepIndex = MutableStateFlow(0)
    val setupStepIndex: StateFlow<Int> = _setupStepIndex.asStateFlow()

    private val _permissionSnapshot = MutableStateFlow(PermissionStatusSnapshot())
    val permissionSnapshot: StateFlow<PermissionStatusSnapshot> = _permissionSnapshot.asStateFlow()

    private val _activeDuoCard = MutableStateFlow(DuoCardType.WEATHER)
    val activeDuoCard: StateFlow<DuoCardType> = _activeDuoCard.asStateFlow()

    private val _minuteTick = MutableStateFlow(0L)
    val minuteTick: StateFlow<Long> = _minuteTick.asStateFlow()

    private val _formattedTime = MutableStateFlow(formatCurrentTime())
    val formattedTime: StateFlow<String> = _formattedTime.asStateFlow()

    private val _formattedDate = MutableStateFlow(formatCurrentDate())
    val formattedDate: StateFlow<String> = _formattedDate.asStateFlow()

    private val _minuteOfDay = MutableStateFlow(currentMinuteOfDay())
    val minuteOfDay: StateFlow<Int> = _minuteOfDay.asStateFlow()

    private val _weather = MutableStateFlow(WeatherData())
    val weather: StateFlow<WeatherData> = _weather.asStateFlow()

    private val _isWeatherLoading = MutableStateFlow(false)
    val isWeatherLoading: StateFlow<Boolean> = _isWeatherLoading.asStateFlow()

    private val _nextAlarm = MutableStateFlow(NextAlarmInfo())
    val nextAlarm: StateFlow<NextAlarmInfo> = _nextAlarm.asStateFlow()

    private val _ledOffTimerRemainingSec = MutableStateFlow<Int?>(null)
    val ledOffTimerRemainingSec: StateFlow<Int?> = _ledOffTimerRemainingSec.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    private var ledTimerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var hasInitializedDuoCard = false
    private var lastAutoReconnectAddress: String? = null
    private var hasCheckedOtaThisConfigOpen = false

    val ambientMode: StateFlow<AmbientLightMode> = ambientLightController.ambientMode
    val currentLux: StateFlow<Float?> = ambientLightController.currentLux
    val hasLightSensor: StateFlow<Boolean> = ambientLightController.hasLightSensor
    val musicState = mediaRepo.trackState
    val otaStatus: StateFlow<OtaStatus> = otaRepo.status
    val diagnosticLogs: StateFlow<List<String>> = AppDiagnosticLogger.entries
    val lastCrashSummary: StateFlow<String?> = AppDiagnosticLogger.lastCrash

    init {
        AppDiagnosticLogger.init(appContext)
        refreshPermissionStates()

        viewModelScope.launch {
            settingsRepo.repairLegacyOrCorruptStateIfNeeded()
        }

        viewModelScope.launch {
            settings.collect { s ->
                ambientLightController.updatePreferences(
                    speed = s.lightResponseSpeed,
                    sleepMinutes = s.sleepTimeoutMinutes
                )
                bleController.applySavedPreferences(s.savedLedWriteCharUuid, s.ledProtocol)
                if (!hasInitializedDuoCard) {
                    _activeDuoCard.value = s.defaultDuoCard
                    hasInitializedDuoCard = true
                }
                if (s.isSetupCompleted && s.autoDockEnabled && !s.skippedAutoDock) {
                    DockMonitorService.start(appContext)
                } else if (!s.autoDockEnabled || s.skippedAutoDock) {
                    DockMonitorService.stop(appContext)
                }
            }
        }

        // Minute-aligned clock, date, sky phase, alarm countdown, and anti-burn-in ticker
        viewModelScope.launch {
            while (isActive) {
                updateMinuteState()
                val now = Calendar.getInstance()
                val millisToNextMinute =
                    (60 - now.get(Calendar.SECOND)) * 1_000L - now.get(Calendar.MILLISECOND)
                delay(millisToNextMinute.coerceIn(500L, 60_500L))
            }
        }

        // Lightweight 1-second music progress & alarm wake check
        viewModelScope.launch {
            var counter = 0
            while (isActive) {
                mediaRepo.tickPlaybackPosition()
                if (counter % 5 == 0) {
                    if (alarmRepo.isAlarmTriggeringNow()) {
                        ambientLightController.wakeOnAlarm()
                    }
                }
                if (counter % 900 == 0) {
                    refreshWeather(requireLive = false)
                }
                counter++
                delay(1_000L)
            }
        }
    }

    fun onForegroundStarted() {
        refreshPermissionStates()
        ambientLightController.start()
        mediaRepo.startObserving()
        refreshAlarm()
        refreshWeather(requireLive = false)

        val currentSettings = settings.value
        val savedAddr = currentSettings.savedLedAddress
        if (currentSettings.isSetupCompleted &&
            !currentSettings.skippedBle &&
            !savedAddr.isNullOrBlank() &&
            lastAutoReconnectAddress != savedAddr
        ) {
            if (bleController.hasBlePermissions() && bleController.isBluetoothEnabled()) {
                lastAutoReconnectAddress = savedAddr
                bleController.connectToAddress(savedAddr, currentSettings.savedLedName)
            } else {
                AppDiagnosticLogger.logInfo(
                    "Bluetooth BLE",
                    "Reconexión automática omitida: falta permiso Bluetooth o está apagado."
                )
            }
        }
    }

    fun onResumed() {
        refreshPermissionStates()
        mediaRepo.startObserving()
        mediaRepo.refreshSessions()
        refreshAlarm()
    }

    fun onForegroundStopped() {
        ambientLightController.stop()
    }

    override fun onCleared() {
        ambientLightController.stop()
        mediaRepo.stopObserving()
        bleController.disconnect()
        super.onCleared()
    }

    fun refreshPermissionStates() {
        val postNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        val overlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            runCatching { Settings.canDrawOverlays(appContext) }.getOrDefault(false)

        val dreamEnabled = isDreamServiceSelectedForBuro()
        val notifListener = mediaRepo.hasNotificationListenerAccess()
        val coarseLoc = weatherRepo.hasCoarseLocationPermission()
        val blePerms = bleController.hasBlePermissions()
        val installUnknown = otaRepo.canInstallUnknownApps()

        _permissionSnapshot.value = PermissionStatusSnapshot(
            hasPostNotifications = postNotif,
            hasOverlayPermission = overlay,
            isDreamServiceEnabled = dreamEnabled,
            hasNotificationListenerAccess = notifListener,
            hasCoarseLocation = coarseLoc,
            hasBlePermissions = blePerms,
            hasInstallUnknownApps = installUnknown
        )
    }

    private fun isDreamServiceSelectedForBuro(): Boolean {
        return runCatching {
            val enabled = Settings.Secure.getInt(appContext.contentResolver, "screensaver_enabled", 0) == 1
            val comp = Settings.Secure.getString(appContext.contentResolver, "screensaver_components").orEmpty()
            val expected = ComponentName(appContext, BuroDreamService::class.java)
            enabled && (comp.contains(expected.flattenToString()) || comp.contains(expected.flattenToShortString()))
        }.getOrDefault(false)
    }

    fun registerUserInteraction() {
        ambientLightController.registerUserInteraction()
    }

    fun wakeFromSleep(): Boolean = ambientLightController.wakeFromSleep()

    fun setSetupStepIndex(index: Int) {
        _setupStepIndex.value = index.coerceIn(0, 5)
    }

    fun openSetupWizard() {
        hasCheckedOtaThisConfigOpen = false
        _isSettingsOpen.value = true
        checkOtaOnSettingsOpened()
    }

    fun checkOtaOnSettingsOpened() {
        if (hasCheckedOtaThisConfigOpen) return
        hasCheckedOtaThisConfigOpen = true
        viewModelScope.launch { otaRepo.checkForUpdates() }
    }

    fun checkOtaManually() {
        viewModelScope.launch { otaRepo.checkForUpdates() }
    }

    fun startOtaDownloadAndInstall(remote: RemoteVersionInfo) {
        viewModelScope.launch { otaRepo.downloadAndInstall(remote) }
    }

    fun closeSetupWizardIfConfigured() {
        if (settings.value.isSetupCompleted) {
            _isSettingsOpen.value = false
            hasCheckedOtaThisConfigOpen = false
        }
    }

    fun completeSetupAndLaunchNightstand() {
        viewModelScope.launch {
            settingsRepo.setSetupCompleted(true)
            _activeDuoCard.value = settings.value.defaultDuoCard
            _isSettingsOpen.value = false
            hasCheckedOtaThisConfigOpen = false
            if (settings.value.autoDockEnabled && !settings.value.skippedAutoDock) {
                DockMonitorService.start(appContext)
            }
        }
    }

    fun resetConfiguration() {
        viewModelScope.launch {
            DockMonitorService.stop(appContext)
            bleController.disconnect()
            _setupStepIndex.value = 0
            settingsRepo.resetAllSettings()
            _isSettingsOpen.value = true
            refreshPermissionStates()
        }
    }

    fun clearDiagnosticLogs() {
        AppDiagnosticLogger.clear()
    }

    fun setDefaultDuoCard(card: DuoCardType) {
        _activeDuoCard.value = card
        viewModelScope.launch { settingsRepo.setDefaultDuoCard(card) }
    }

    fun selectActiveDuoCard(card: DuoCardType) {
        _activeDuoCard.value = card
    }

    fun setBurnInMode(mode: BurnInMode) {
        viewModelScope.launch { settingsRepo.setBurnInMode(mode) }
    }

    fun setLightResponseSpeed(speed: LightResponseSpeed) {
        viewModelScope.launch { settingsRepo.setLightResponseSpeed(speed) }
    }

    fun setSleepTimeoutMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepo.setSleepTimeoutMinutes(minutes) }
    }

    fun setAutoDockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoDockEnabled(enabled)
            if (enabled) settingsRepo.setSkippedAutoDock(false)
            if (enabled && settings.value.isSetupCompleted) {
                DockMonitorService.start(appContext)
            } else if (!enabled) {
                DockMonitorService.stop(appContext)
            }
        }
    }

    fun skipAutoDockForNow() {
        viewModelScope.launch {
            settingsRepo.setAutoDockEnabled(false)
            settingsRepo.setSkippedAutoDock(true)
            DockMonitorService.stop(appContext)
            AppDiagnosticLogger.logInfo("Activación automática", "Paso omitido por el usuario; modo manual activo.")
        }
    }

    fun setSkippedMusicWeather(skipped: Boolean) {
        viewModelScope.launch {
            settingsRepo.setSkippedMusicWeather(skipped)
            if (skipped) {
                AppDiagnosticLogger.logInfo("Música/Clima", "Paso omitido por el usuario; usando datos de ejemplo.")
            }
        }
    }

    fun setSkippedAlarm(skipped: Boolean) {
        viewModelScope.launch { settingsRepo.setSkippedAlarm(skipped) }
    }

    fun setSkippedBle(skipped: Boolean) {
        viewModelScope.launch {
            settingsRepo.setSkippedBle(skipped)
            if (skipped) {
                bleController.disconnect()
                AppDiagnosticLogger.logInfo("Bluetooth BLE", "Paso omitido por el usuario.")
            }
        }
    }

    fun setSkippedOtaPermission(skipped: Boolean) {
        viewModelScope.launch { settingsRepo.setSkippedOtaPermission(skipped) }
    }

    fun refreshWeather(requireLive: Boolean = false) {
        viewModelScope.launch {
            _isWeatherLoading.value = true
            _weather.value = weatherRepo.fetchWeather(requireLive = requireLive)
            _weather.value.errorMessage?.let {
                AppDiagnosticLogger.logError("Clima", it)
            }
            _isWeatherLoading.value = false
        }
    }

    fun refreshAlarm() {
        _nextAlarm.value = alarmRepo.readNextAlarm()
    }

    fun openSystemClock() {
        alarmRepo.openSystemClockApp()
    }

    fun openNotificationAccessSettings() {
        mediaRepo.openNotificationAccessSettings()
    }

    fun openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(intent) }
                .onFailure { err ->
                    AppDiagnosticLogger.logError("Activación automática", "No se pudo abrir permiso de superposición", err)
                }
        }
    }

    fun openDreamSettings() {
        val dreamIntent = Intent(Settings.ACTION_DREAM_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching {
            if (dreamIntent.resolveActivity(appContext.packageManager) != null) {
                appContext.startActivity(dreamIntent)
                true
            } else false
        }.getOrDefault(false)

        if (!started) {
            val displayIntent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(displayIntent) }
                .onFailure { err ->
                    AppDiagnosticLogger.logError("Protector de pantalla", "No se pudo abrir ajustes de pantalla", err)
                }
        }
    }

    fun openInstallUnknownAppsSettings() {
        otaRepo.openInstallUnknownAppsSettings()
    }

    fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${appContext.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun refreshMediaSession() {
        mediaRepo.startObserving()
        mediaRepo.refreshSessions()
        refreshPermissionStates()
    }

    fun togglePlayPause() = mediaRepo.togglePlayPause()
    fun skipNext() = mediaRepo.skipToNext()
    fun skipPrevious() = mediaRepo.skipToPrevious()

    // --- BLE LED Controls ---

    fun scanAndPairLed() {
        bleController.startScanForBjLed()
    }

    fun connectLedDevice(address: String, name: String) {
        bleController.connectToAddress(address, name)
        viewModelScope.launch {
            settingsRepo.saveLedDevice(address, name)
            settingsRepo.setSkippedBle(false)
        }
    }

    fun selectLedWriteCharacteristic(uuid: String) {
        bleController.selectWriteCharacteristic(uuid)
        viewModelScope.launch { settingsRepo.saveLedWriteChar(uuid) }
    }

    fun selectLedProtocol(variant: BleProtocolVariant) {
        bleController.setProtocolVariant(variant)
        viewModelScope.launch { settingsRepo.saveLedProtocol(variant) }
    }

    fun toggleLedPower() {
        val targetOn = !bleController.isLedPowerOn.value
        sendLedPower(targetOn)
    }

    fun sendLedPower(on: Boolean) {
        val addr = bleController.connectedDeviceAddress.value
        val name = bleController.connectedDeviceName.value
        val ch = bleController.selectedWriteCharUuid.value
        if (addr != null && name != null) {
            viewModelScope.launch { settingsRepo.saveLedDevice(addr, name) }
        }
        if (ch != null) {
            viewModelScope.launch { settingsRepo.saveLedWriteChar(ch) }
        }
        bleController.sendPower(on)
        if (!on) cancelLedOffTimer()
    }

    fun setLedColorAndBrightness(colorArgb: Int, brightness: Float) {
        viewModelScope.launch { settingsRepo.saveLedAppearance(colorArgb, brightness) }
        bleController.sendColor(colorArgb, brightness)
    }

    fun setLedOffTimer(minutes: Int?) {
        ledTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _ledOffTimerRemainingSec.value = null
            return
        }
        ledTimerJob = viewModelScope.launch {
            var remaining = minutes * 60
            _ledOffTimerRemainingSec.value = remaining
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _ledOffTimerRemainingSec.value = remaining
            }
            _ledOffTimerRemainingSec.value = null
            bleController.sendPower(false)
        }
    }

    fun cancelLedOffTimer() {
        ledTimerJob?.cancel()
        _ledOffTimerRemainingSec.value = null
    }

    fun startSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemainingSec.value = null
            return
        }
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes * 60
            _sleepTimerRemainingSec.value = remaining
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _sleepTimerRemainingSec.value = remaining
            }
            _sleepTimerRemainingSec.value = null
            bleController.sendPower(false)
            mediaRepo.pauseIfPlaying()
        }
    }

    private fun updateMinuteState() {
        _formattedTime.value = formatCurrentTime()
        _formattedDate.value = formatCurrentDate()
        _minuteOfDay.value = currentMinuteOfDay()
        _minuteTick.value = _minuteTick.value + 1L
        refreshAlarm()
    }

    private fun formatCurrentTime(): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    private fun formatCurrentDate(): String {
        val locale = Locale.forLanguageTag("es-MX")
        val raw = SimpleDateFormat("EEE, d MMM", locale).format(Date())
        return raw.replace(".", "").replaceFirstChar { it.uppercase(locale) }
    }

    private fun currentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun canNotifyDock(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }
}
