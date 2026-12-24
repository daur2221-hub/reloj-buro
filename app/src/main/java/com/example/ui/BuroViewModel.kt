package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlarmRepository
import com.example.data.AmbientLightController
import com.example.data.AppDiagnosticLogger
import com.example.data.BleLedController
import com.example.data.FLASHLIGHT_SAFETY_TIMEOUT_MS
import com.example.data.FlashlightController
import com.example.data.LedStateSnapshot
import com.example.data.LyricsRepository
import com.example.data.MediaSessionRepository
import com.example.data.MusicHistoryRepository
import com.example.data.MusicLightReactor
import com.example.data.OtaStatus
import com.example.data.OtaUpdateRepository
import com.example.data.RemoteVersionInfo
import com.example.data.SettingsRepository
import com.example.data.WeatherRepository
import com.example.data.deriveBeatPalette
import com.example.data.isRecordableTrack
import com.example.data.normalizeTrackKey
import com.example.data.resolveFlashlightNotice
import com.example.model.AmbientLightMode
import com.example.model.BatteryStatus
import com.example.model.BleConnectionState
import com.example.model.BleProtocolVariant
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.CameraIslandMode
import com.example.model.CinemaTone
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.ClockSizeOption
import com.example.model.DockDiagnosticsState
import com.example.model.DuoCardType
import com.example.model.GeneralTimerState
import com.example.model.LedColorCalibration
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import com.example.model.LightResponseSpeed
import com.example.model.LyricsState
import com.example.model.MediaBrowserProbeResult
import com.example.model.MediaQueueItem
import com.example.model.MusicHistoryEntry
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import com.example.model.NextAlarmInfo
import com.example.model.PermissionStatusSnapshot
import com.example.model.SettingsTab
import com.example.model.WeatherData
import com.example.ui.components.calculateBurnInOffset
import com.example.service.BuroDreamService
import com.example.service.DockMonitorService
import com.example.service.SunriseAlarmReceiver
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

fun computeSunriseProgressAndRemainingMs(
    nowMs: Long,
    alarmTriggerMs: Long?,
    leadMinutes: Int
): Pair<Float, Long> {
    val effectiveLeadMinutes = leadMinutes.coerceIn(0, 20).let { if (it == 0) 3 else it }
    val totalLeadMs = effectiveLeadMinutes * 60_000L
    if (alarmTriggerMs == null || alarmTriggerMs <= nowMs) {
        return 0f to totalLeadMs.coerceAtMost(900_000L)
    }
    val windowStartMs = alarmTriggerMs - totalLeadMs
    val elapsedMs = (nowMs - windowStartMs).coerceIn(0L, totalLeadMs)
    val startProgress = (elapsedMs.toFloat() / totalLeadMs.toFloat()).coerceIn(0f, 0.96f)
    val remainingMs = (alarmTriggerMs - nowMs).coerceAtLeast(15_000L)
    return startProgress to remainingMs
}

class BuroViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepo = SettingsRepository(appContext)
    val ambientLightController = AmbientLightController(appContext)
    val weatherRepo = WeatherRepository(appContext)
    val alarmRepo = AlarmRepository(appContext)
    val mediaRepo = MediaSessionRepository(appContext)
    val musicHistoryRepo = MusicHistoryRepository(appContext)
    val lyricsRepo = LyricsRepository()
    val bleController = BleLedController(appContext)
    val flashlightController = FlashlightController(appContext)
    val musicLightReactor = MusicLightReactor(appContext)
    val otaRepo = OtaUpdateRepository(appContext)

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    val settings: StateFlow<BuroSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuroSettings())

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _setupStepIndex = MutableStateFlow(0)
    val setupStepIndex: StateFlow<Int> = _setupStepIndex.asStateFlow()

    private val _selectedSettingsTab = MutableStateFlow(SettingsTab.GENERAL)
    val selectedSettingsTab: StateFlow<SettingsTab> = _selectedSettingsTab.asStateFlow()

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

    private val _batteryStatus = MutableStateFlow(readCurrentBatteryStatus())
    val batteryStatus: StateFlow<BatteryStatus> = _batteryStatus.asStateFlow()

    private val _ledOffTimerRemainingSec = MutableStateFlow<Int?>(null)
    val ledOffTimerRemainingSec: StateFlow<Int?> = _ledOffTimerRemainingSec.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    private val _generalTimer = MutableStateFlow(GeneralTimerState())
    val generalTimer: StateFlow<GeneralTimerState> = _generalTimer.asStateFlow()

    private val _activeLedEffect = MutableStateFlow(LedEffectType.NONE)
    val activeLedEffect: StateFlow<LedEffectType> = _activeLedEffect.asStateFlow()

    private val _ledEffectSpeed = MutableStateFlow(LedEffectSpeed.MEDIUM)
    val ledEffectSpeed: StateFlow<LedEffectSpeed> = _ledEffectSpeed.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsState())
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val _showLyricsView = MutableStateFlow(false)
    val showLyricsView: StateFlow<Boolean> = _showLyricsView.asStateFlow()

    private val _showQueueView = MutableStateFlow(false)
    val showQueueView: StateFlow<Boolean> = _showQueueView.asStateFlow()

    private val _showGridView = MutableStateFlow(false)
    val showGridView: StateFlow<Boolean> = _showGridView.asStateFlow()

    private val _gridStatusMessage = MutableStateFlow<String?>(null)
    val gridStatusMessage: StateFlow<String?> = _gridStatusMessage.asStateFlow()

    private val _musicLaunchError = MutableStateFlow<String?>(null)
    val musicLaunchError: StateFlow<String?> = _musicLaunchError.asStateFlow()

    private val _mediaVolume = MutableStateFlow(readCurrentMediaVolume())
    val mediaVolume: StateFlow<Float> = _mediaVolume.asStateFlow()

    private val _dismissedOtaVersionCode = MutableStateFlow<Int?>(null)
    val dismissedOtaVersionCode: StateFlow<Int?> = _dismissedOtaVersionCode.asStateFlow()

    private val _burnInTestVisible = MutableStateFlow(false)
    val burnInTestVisible: StateFlow<Boolean> = _burnInTestVisible.asStateFlow()

    private val _isAntiBurnInEngaged = MutableStateFlow(false)
    val isAntiBurnInEngaged: StateFlow<Boolean> = _isAntiBurnInEngaged.asStateFlow()

    private val _isBurnInShiftPaused = MutableStateFlow(false)
    val isBurnInShiftPaused: StateFlow<Boolean> = _isBurnInShiftPaused.asStateFlow()

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _flashlightNotice = MutableStateFlow<String?>(null)
    val flashlightNotice: StateFlow<String?> = _flashlightNotice.asStateFlow()

    private var ledTimerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var generalTimerJob: Job? = null
    private var ledEffectJob: Job? = null
    private var sunriseRampJob: Job? = null
    private var lyricsFetchJob: Job? = null
    private var burnInTestJob: Job? = null
    private var burnInInactivityJob: Job? = null
    private var burnInShiftPauseJob: Job? = null
    private var flashlightTimeoutJob: Job? = null
    private var flashlightLedOnJob: Job? = null
    private var flashlightNoticeJob: Job? = null
    private var savedLedSnapshot: LedStateSnapshot? = null
    private var lastInteractionElapsedMs = 0L
    private var hasInitializedDuoCard = false
    private var userManuallyDisconnectedBle = false
    private var lastAutoReconnectAttemptMs = 0L
    private var hasCheckedOtaThisConfigOpen = false
    private var hasCheckedOtaInSession = false
    private var lastBurnInConfigPair: Pair<BurnInMode, Int>? = null
    private var lastSunriseAlarmTriggerMs: Long? = null
    private var lastCountedHistoryKey: String? = null
    private var lastSavedArtHistoryKey: String? = null

    val ambientMode: StateFlow<AmbientLightMode> = ambientLightController.ambientMode
    val isTemporarilyBright: StateFlow<Boolean> = ambientLightController.isTemporarilyBrightForInteraction
    val currentLux: StateFlow<Float?> = ambientLightController.currentLux
    val hasLightSensor: StateFlow<Boolean> = ambientLightController.hasLightSensor
    val musicState = mediaRepo.trackState
    val musicHistory: StateFlow<List<MusicHistoryEntry>> = musicHistoryRepo.history
    val musicHistoryArt: StateFlow<Map<String, android.graphics.Bitmap>> = musicHistoryRepo.artBitmaps
    val queueItems: StateFlow<List<MediaQueueItem>> = mediaRepo.queueItems
    val activeQueueId: StateFlow<Long> = mediaRepo.activeQueueId
    val queueStatusMessage: StateFlow<String> = mediaRepo.queueStatusMessage
    val mediaBrowserProbeResult: StateFlow<MediaBrowserProbeResult> = mediaRepo.browserProbeResult
    val isProbingMediaBrowser: StateFlow<Boolean> = mediaRepo.isProbingBrowser
    val isRealAudioActive: StateFlow<Boolean> = musicLightReactor.isRealAudioActive
    val musicReactorStatus: StateFlow<String> = musicLightReactor.modeStatusText
    val otaStatus: StateFlow<OtaStatus> = otaRepo.status
    val diagnosticLogs: StateFlow<List<String>> = AppDiagnosticLogger.entries
    val lastCrashSummary: StateFlow<String?> = AppDiagnosticLogger.lastCrash
    val dockDiagnostics: StateFlow<DockDiagnosticsState> = DockMonitorService.diagnostics

    private val systemBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    _batteryStatus.value = readCurrentBatteryStatus(intent)
                }
                "android.media.VOLUME_CHANGED_ACTION" -> {
                    _mediaVolume.value = readCurrentMediaVolume()
                }
                SunriseAlarmReceiver.ACTION_TRIGGER_SUNRISE_LED -> {
                    val lead = intent.getIntExtra(SunriseAlarmReceiver.EXTRA_LEAD_MINUTES, 10)
                    val alarmMs = intent.getLongExtra(SunriseAlarmReceiver.EXTRA_ALARM_TIME_MS, 0L)
                        .takeIf { it > 0L }
                    startSunriseLedRamp(leadMinutes = lead, alarmTriggerMs = alarmMs)
                }
            }
        }
    }

    init {
        AppDiagnosticLogger.init(appContext)
        refreshPermissionStates()

        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction("android.media.VOLUME_CHANGED_ACTION")
                addAction(SunriseAlarmReceiver.ACTION_TRIGGER_SUNRISE_LED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(systemBroadcastReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appContext.registerReceiver(systemBroadcastReceiver, filter)
            }
        }

        viewModelScope.launch {
            settingsRepo.repairLegacyOrCorruptStateIfNeeded()
        }

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                _isSettingsLoaded.value = true
                ambientLightController.updatePreferences(
                    speed = s.lightResponseSpeed,
                    customNightLux = s.customNightLuxThreshold,
                    nightReturnSec = s.nightReturnDelaySec,
                    sleepMinutes = s.sleepTimeoutMinutes
                )
                bleController.applySavedPreferences(s.savedLedWriteCharUuid, s.ledProtocol)
                if (!hasInitializedDuoCard) {
                    _activeDuoCard.value = s.defaultDuoCard
                    hasInitializedDuoCard = true
                }
                _formattedTime.value = formatCurrentTime(s.clockUse24Hour)
                val burnInConfig = s.burnInMode to s.burnInDelayMinutes
                if (burnInConfig != lastBurnInConfigPair) {
                    lastBurnInConfigPair = burnInConfig
                    scheduleAntiBurnInEngagement(resetIfEngaged = true, logPauseIfEngaged = false)
                }
                if (s.isSetupCompleted && s.autoDockEnabled && !s.skippedAutoDock) {
                    DockMonitorService.start(appContext)
                } else if (!s.autoDockEnabled || s.skippedAutoDock) {
                    DockMonitorService.stop(appContext)
                }
                alarmRepo.syncSunriseSchedule(s.sunriseAlarmEnabled, s.sunriseLeadMinutes)
            }
        }

        // Auto-fetch LRCLIB lyrics and record played tracks automatically in history
        viewModelScope.launch {
            musicState
                .map { Triple(it.title, it.artist, it.isSampleData) }
                .distinctUntilChanged()
                .collect { (title, artist, isSample) ->
                    lyricsFetchJob?.cancel()
                    lyricsFetchJob = launch {
                        val key = "${title.replace(" (Demo)", "").trim()}|${artist.substringBefore("—").trim()}"
                        _lyricsState.value = LyricsState(trackKey = key, isLoading = !isSample)
                        _lyricsState.value = lyricsRepo.fetchLyrics(title, artist, isSample)
                    }
                }
        }

        viewModelScope.launch {
            musicState.collect { track ->
                if (!isRecordableTrack(track.title, track.artist, track.isSampleData)) return@collect
                val key = normalizeTrackKey(track.title, track.artist)
                if (track.isPlaying && key != lastCountedHistoryKey) {
                    lastCountedHistoryKey = key
                    lastSavedArtHistoryKey = if (track.albumArt != null) key else null
                    musicHistoryRepo.recordTrack(
                        title = track.title,
                        artist = track.artist,
                        albumArt = track.albumArt,
                        incrementPlayCount = true
                    )
                } else if (track.albumArt != null && key == lastCountedHistoryKey && lastSavedArtHistoryKey != key) {
                    lastSavedArtHistoryKey = key
                    musicHistoryRepo.recordTrack(
                        title = track.title,
                        artist = track.artist,
                        albumArt = track.albumArt,
                        incrementPlayCount = false
                    )
                }
            }
        }

        // Minute-aligned clock, date, sky phase, alarm sync, and burn-in ticker
        viewModelScope.launch {
            while (isActive) {
                updateMinuteState()
                val now = Calendar.getInstance()
                val millisToNextMinute =
                    (60 - now.get(Calendar.SECOND)) * 1_000L - now.get(Calendar.MILLISECOND)
                delay(millisToNextMinute.coerceIn(500L, 60_500L))
            }
        }

        // Lightweight 1-second music position tick, volume sync, alarm wake check, BLE auto-reconnect, weather refresh
        viewModelScope.launch {
            var counter = 0
            while (isActive) {
                mediaRepo.tickPlaybackPosition()
                val liveVol = readCurrentMediaVolume()
                if (kotlin.math.abs(liveVol - _mediaVolume.value) > 0.01f) {
                    _mediaVolume.value = liveVol
                }
                if (counter % 5 == 0) {
                    if (alarmRepo.isAlarmTriggeringNow()) {
                        ambientLightController.wakeOnAlarm()
                    }
                    checkAndTriggerSunriseIfWithinWindow()
                }
                if (counter % 20 == 0) {
                    attemptAutoReconnectBleIfNeeded()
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
        _batteryStatus.value = readCurrentBatteryStatus()
        _mediaVolume.value = readCurrentMediaVolume()
        ambientLightController.start()
        mediaRepo.startObserving()
        refreshAlarm()
        refreshWeather(requireLive = false)
        attemptAutoReconnectBleIfNeeded(forceImmediate = true)
        if (settings.value.burnInMode != BurnInMode.OFF) {
            val elapsed = SystemClock.elapsedRealtime() - lastInteractionElapsedMs
            _isBurnInShiftPaused.value = lastInteractionElapsedMs != 0L && elapsed < 10_000L
        }
        scheduleAntiBurnInEngagement(resetIfEngaged = false, logPauseIfEngaged = false)
    }

    fun onResumed() {
        refreshPermissionStates()
        _batteryStatus.value = readCurrentBatteryStatus()
        _mediaVolume.value = readCurrentMediaVolume()
        mediaRepo.startObserving()
        mediaRepo.refreshSessions()
        refreshAlarm()
    }

    fun onForegroundStopped() {
        turnOffFlashlight("salida a segundo plano")
        ambientLightController.stop()
        burnInInactivityJob?.cancel()
        burnInShiftPauseJob?.cancel()
        _isAntiBurnInEngaged.value = false
    }

    override fun onCleared() {
        turnOffFlashlight("cierre de la app")
        flashlightController.unregister()
        runCatching { appContext.unregisterReceiver(systemBroadcastReceiver) }
        ledEffectJob?.cancel()
        sunriseRampJob?.cancel()
        musicLightReactor.stop()
        ambientLightController.stop()
        mediaRepo.stopObserving()
        bleController.disconnect()
        super.onCleared()
    }

    private fun attemptAutoReconnectBleIfNeeded(forceImmediate: Boolean = false) {
        val s = settings.value
        val savedAddr = s.savedLedAddress
        if (!s.isSetupCompleted || s.skippedBle || savedAddr.isNullOrBlank() || userManuallyDisconnectedBle) {
            return
        }
        val state = bleController.connectionState.value
        if (state == BleConnectionState.CONNECTED ||
            state == BleConnectionState.CONNECTING ||
            state == BleConnectionState.DISCOVERING ||
            state == BleConnectionState.SCANNING
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (!forceImmediate && now - lastAutoReconnectAttemptMs < 18_000L) return
        if (bleController.hasBlePermissions() && bleController.isBluetoothEnabled()) {
            lastAutoReconnectAttemptMs = now
            bleController.connectToAddress(savedAddr, s.savedLedName)
        }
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
        val recordAudio = musicLightReactor.hasAudioPermission()
        val exactAlarm = alarmRepo.canScheduleExactAlarms()
        val ignoringBattery = DockMonitorService.isIgnoringBatteryOptimizations(appContext)
        val fullScreenIntent = DockMonitorService.canUseFullScreenIntent(appContext)

        _permissionSnapshot.value = PermissionStatusSnapshot(
            hasPostNotifications = postNotif,
            hasOverlayPermission = overlay,
            hasFullScreenIntentPermission = fullScreenIntent,
            isDreamServiceEnabled = dreamEnabled,
            hasNotificationListenerAccess = notifListener,
            hasCoarseLocation = coarseLoc,
            hasBlePermissions = blePerms,
            hasInstallUnknownApps = installUnknown,
            hasRecordAudio = recordAudio,
            hasExactAlarmPermission = exactAlarm,
            isIgnoringBatteryOptimizations = ignoringBattery
        )

        if (_activeLedEffect.value == LedEffectType.MUSIC_SYNC &&
            recordAudio &&
            !musicLightReactor.isRealAudioActive.value
        ) {
            musicLightReactor.start()
        }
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
        val s = settings.value
        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
        if (s.burnInMode != BurnInMode.OFF && !_isSettingsOpen.value && s.isSetupCompleted) {
            if (!_isBurnInShiftPaused.value) {
                _isBurnInShiftPaused.value = true
                AppDiagnosticLogger.logInfo(
                    "Anti-quemadura",
                    "Desplazamiento pausado por interacción; retomará al siguiente minuto."
                )
            }
            burnInShiftPauseJob?.cancel()
            burnInShiftPauseJob = viewModelScope.launch {
                delay(10_000L)
                _isBurnInShiftPaused.value = false
            }
        }
        scheduleAntiBurnInEngagement(resetIfEngaged = true, logPauseIfEngaged = true)
    }

    private fun scheduleAntiBurnInEngagement(
        resetIfEngaged: Boolean,
        logPauseIfEngaged: Boolean
    ) {
        val s = settings.value
        if (s.burnInMode == BurnInMode.OFF) {
            burnInInactivityJob?.cancel()
            if (_isAntiBurnInEngaged.value) {
                _isAntiBurnInEngaged.value = false
                AppDiagnosticLogger.logInfo("Anti-quemadura", "Protección apagada por configuración.")
            }
            return
        }

        if (resetIfEngaged && _isAntiBurnInEngaged.value) {
            _isAntiBurnInEngaged.value = false
            if (logPauseIfEngaged) {
                AppDiagnosticLogger.logInfo(
                    "Anti-quemadura",
                    "Pausado por toque en pantalla; se reactivará tras ${s.burnInDelayMinutes} min sin interacción."
                )
            }
        }

        burnInInactivityJob?.cancel()
        val delayMinutes = s.burnInDelayMinutes.let { if (it in listOf(3, 5, 10)) it else 5 }
        burnInInactivityJob = viewModelScope.launch {
            delay(delayMinutes * 60_000L)
            if (settings.value.burnInMode != BurnInMode.OFF && !_isSettingsOpen.value && settings.value.isSetupCompleted) {
                _isAntiBurnInEngaged.value = true
                AppDiagnosticLogger.logInfo(
                    "Anti-quemadura",
                    "Patrón ajedrez + desplazamiento activo tras $delayMinutes min sin interacción (${ambientMode.value.name})."
                )
            }
        }
    }

    fun wakeFromSleep(): Boolean = ambientLightController.wakeFromSleep()

    fun setSetupStepIndex(index: Int) {
        _setupStepIndex.value = index.coerceIn(0, 5)
    }

    fun selectSettingsTab(tab: SettingsTab) {
        _selectedSettingsTab.value = tab
    }

    fun openSetupWizard(initialTab: SettingsTab = SettingsTab.GENERAL) {
        turnOffFlashlight("apertura de ajustes")
        hasCheckedOtaThisConfigOpen = false
        _selectedSettingsTab.value = initialTab
        _isSettingsOpen.value = true
        checkOtaOnSettingsOpened()
    }

    fun openNightstandFromAutoDock() {
        _isSettingsOpen.value = false
    }

    fun checkOtaSilentlyInNightstand() {
        if (hasCheckedOtaInSession) return
        hasCheckedOtaInSession = true
        viewModelScope.launch { otaRepo.checkForUpdates() }
    }

    fun dismissOtaBanner(versionCode: Int) {
        _dismissedOtaVersionCode.value = versionCode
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

    fun downloadAndInstallFromBanner(remote: RemoteVersionInfo) {
        if (!otaRepo.canInstallUnknownApps()) {
            AppDiagnosticLogger.logInfo("OTA", "Falta permiso de instalar apps desconocidas; abriendo ajuste.")
            otaRepo.openInstallUnknownAppsSettings()
            return
        }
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
            stopLedEffect()
            DockMonitorService.stop(appContext)
            bleController.disconnect()
            _setupStepIndex.value = 0
            _selectedSettingsTab.value = SettingsTab.GENERAL
            settingsRepo.resetAllSettings()
            _isSettingsOpen.value = true
            refreshPermissionStates()
        }
    }

    fun clearDiagnosticLogs() {
        AppDiagnosticLogger.clear()
    }

    fun selectActiveDuoCard(card: DuoCardType) {
        _activeDuoCard.value = card
    }

    fun setBurnInMode(mode: BurnInMode) {
        viewModelScope.launch { settingsRepo.setBurnInMode(mode) }
    }

    fun setBurnInDelayMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepo.setBurnInDelayMinutes(minutes) }
    }

    fun triggerVisibleBurnInTest() {
        burnInTestJob?.cancel()
        _burnInTestVisible.value = true
        AppDiagnosticLogger.logInfo("Anti-quemadura", "Prueba visual de patrón iniciada (5s).")
        burnInTestJob = viewModelScope.launch {
            delay(5_000L)
            _burnInTestVisible.value = false
        }
    }

    fun setLightResponseSpeed(speed: LightResponseSpeed) {
        viewModelScope.launch { settingsRepo.setLightResponseSpeed(speed) }
    }

    fun setCustomNightLuxThreshold(lux: Float?) {
        viewModelScope.launch { settingsRepo.setCustomNightLuxThreshold(lux) }
    }

    fun setNightReturnDelaySec(seconds: Int) {
        viewModelScope.launch { settingsRepo.setNightReturnDelaySec(seconds) }
    }

    fun setSleepTimeoutMinutes(minutes: Int) {
        viewModelScope.launch { settingsRepo.setSleepTimeoutMinutes(minutes) }
    }

    fun setClockCustomization(
        showDate: Boolean,
        showAlarm: Boolean,
        showMiniWeather: Boolean,
        showBattery: Boolean,
        clockSize: ClockSizeOption,
        fontStyle: ClockFontStyle,
        fontWeight: ClockFontWeightOption,
        colorPreset: ClockColorPreset,
        customLabel: String,
        use24Hour: Boolean
    ) {
        viewModelScope.launch {
            settingsRepo.setClockCustomization(
                showDate = showDate,
                showAlarm = showAlarm,
                showMiniWeather = showMiniWeather,
                showBattery = showBattery,
                clockSize = clockSize,
                fontStyle = fontStyle,
                fontWeight = fontWeight,
                colorPreset = colorPreset,
                customLabel = customLabel,
                use24Hour = use24Hour
            )
            _formattedTime.value = formatCurrentTime(use24Hour)
        }
    }

    fun setCameraIslandMode(mode: CameraIslandMode) {
        viewModelScope.launch { settingsRepo.setCameraIslandMode(mode) }
    }

    fun setSunriseAlarmSettings(enabled: Boolean, leadMinutes: Int) {
        viewModelScope.launch {
            settingsRepo.setSunriseAlarmSettings(enabled, leadMinutes)
            alarmRepo.syncSunriseSchedule(enabled, leadMinutes)
        }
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
        }
    }

    fun setSkippedAlarm(skipped: Boolean) {
        viewModelScope.launch { settingsRepo.setSkippedAlarm(skipped) }
    }

    fun setSkippedBle(skipped: Boolean) {
        viewModelScope.launch {
            settingsRepo.setSkippedBle(skipped)
            if (skipped) {
                stopLedEffect()
                bleController.disconnect()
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
        val next = alarmRepo.readNextAlarm()
        _nextAlarm.value = next
        val s = settings.value
        alarmRepo.syncSunriseSchedule(s.sunriseAlarmEnabled, s.sunriseLeadMinutes)
    }

    fun openSystemClock() {
        alarmRepo.openSystemClockApp()
    }

    fun openNotificationAccessSettings() {
        mediaRepo.openNotificationAccessSettings()
    }

    fun openExactAlarmSettings() {
        alarmRepo.openExactAlarmSettings()
    }

    fun openBatteryOptimizationSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val direct = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching {
                appContext.startActivity(direct)
                true
            }.getOrDefault(false)
            if (!opened) {
                runCatching {
                    appContext.startActivity(
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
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

    fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
            if (!started) {
                openAppDetailsSettings()
            }
        } else {
            openAppDetailsSettings()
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

    fun refreshMediaSession() {
        mediaRepo.startObserving()
        mediaRepo.refreshSessions()
        refreshPermissionStates()
    }

    fun togglePlayPause() = mediaRepo.togglePlayPause()
    fun skipNext() = mediaRepo.skipToNext()
    fun skipPrevious() = mediaRepo.skipToPrevious()
    fun toggleLyricsView() {
        _showLyricsView.value = !_showLyricsView.value
    }

    fun toggleQueueView() {
        val next = !_showQueueView.value
        _showQueueView.value = next
        if (next) {
            _showGridView.value = false
            mediaRepo.logQueueSnapshot()
        }
    }

    fun toggleGridView() {
        val next = !_showGridView.value
        _showGridView.value = next
        if (next) {
            _showQueueView.value = false
        }
    }

    fun playHistoryEntry(entry: MusicHistoryEntry, activity: Activity? = null) {
        val notice = "Historial visual: el reproductor no permite iniciar esta pista desde aquí; abriendo app."
        AppDiagnosticLogger.logInfo(
            "Música",
            "Toque en historial '${entry.title}': abriendo reproductor activo (YouTube Music ignora playFromSearch)."
        )
        showGridStatusMessage(notice)
        openActiveMediaApp(activity)
    }

    private fun showGridStatusMessage(message: String) {
        _gridStatusMessage.value = message
        viewModelScope.launch {
            delay(3_200L)
            if (_gridStatusMessage.value == message) {
                _gridStatusMessage.value = null
            }
        }
    }

    fun skipToQueueItem(queueId: Long) = mediaRepo.skipToQueueItem(queueId)

    fun runMediaBrowserProbe() = mediaRepo.probeActiveMediaBrowser()

    fun setMediaVolume(fraction: Float) {
        val am = audioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val clamped = fraction.coerceIn(0f, 1f)
        val target = (clamped * maxVol).roundToInt().coerceIn(0, maxVol)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            _mediaVolume.value = target.toFloat() / maxVol.toFloat()
        }
    }

    private fun readCurrentMediaVolume(): Float {
        val am = audioManager ?: return 0.5f
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        return current.toFloat() / maxVol.toFloat()
    }

    fun openActiveMediaApp(activity: Activity? = null) {
        val (ok, err) = mediaRepo.openActiveMediaApp(
            activity = activity,
            onError = { asyncErr -> showMusicLaunchError(asyncErr) }
        )
        if (!ok && err != null) {
            showMusicLaunchError(err)
        }
    }

    private fun showMusicLaunchError(err: String) {
        _musicLaunchError.value = err
        viewModelScope.launch {
            delay(4_000L)
            if (_musicLaunchError.value == err) {
                _musicLaunchError.value = null
            }
        }
    }

    // --- Independent General Timer ---

    fun setGeneralTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 90)
        val total = clamped * 60
        generalTimerJob?.cancel()
        _generalTimer.value = GeneralTimerState(
            selectedMinutes = clamped,
            totalSeconds = total,
            remainingSeconds = total,
            isRunning = false,
            isPaused = false,
            isFinished = false
        )
    }

    fun startOrResumeGeneralTimer() {
        val cur = _generalTimer.value
        val startRem = when {
            cur.isFinished || cur.remainingSeconds <= 0 -> cur.selectedMinutes * 60
            else -> cur.remainingSeconds
        }
        val total = if (cur.isPaused) cur.totalSeconds else cur.selectedMinutes * 60
        generalTimerJob?.cancel()
        _generalTimer.value = cur.copy(
            totalSeconds = total,
            remainingSeconds = startRem,
            isRunning = true,
            isPaused = false,
            isFinished = false
        )

        generalTimerJob = viewModelScope.launch {
            var rem = startRem
            while (rem > 0 && isActive) {
                delay(1_000L)
                rem--
                _generalTimer.value = _generalTimer.value.copy(remainingSeconds = rem)
            }
            if (rem <= 0 && isActive) {
                _generalTimer.value = _generalTimer.value.copy(
                    remainingSeconds = 0,
                    isRunning = false,
                    isPaused = false,
                    isFinished = true
                )
                playGentleTimerChime()
            }
        }
    }

    fun pauseGeneralTimer() {
        generalTimerJob?.cancel()
        val cur = _generalTimer.value
        if (cur.isRunning) {
            _generalTimer.value = cur.copy(isRunning = false, isPaused = true)
        }
    }

    fun cancelGeneralTimer() {
        generalTimerJob?.cancel()
        val mins = _generalTimer.value.selectedMinutes
        _generalTimer.value = GeneralTimerState(
            selectedMinutes = mins,
            totalSeconds = mins * 60,
            remainingSeconds = mins * 60,
            isRunning = false,
            isPaused = false,
            isFinished = false
        )
    }

    fun dismissGeneralTimerFinish() {
        cancelGeneralTimer()
    }

    private fun playGentleTimerChime() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 28)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 380)
            viewModelScope.launch {
                delay(550L)
                runCatching { tg.release() }
            }
        }
    }

    // --- BLE LED Controls, Calibration, Smooth Effects & Sunset Timers ---

    fun scanAndPairLed() {
        userManuallyDisconnectedBle = false
        bleController.startScanForBjLed()
    }

    fun disconnectBleManually() {
        userManuallyDisconnectedBle = true
        stopLedEffect()
        bleController.disconnect()
    }

    fun connectLedDevice(address: String, name: String) {
        userManuallyDisconnectedBle = false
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

    // --- Flashlight Mode (Camera torch + BJ_LED_M white with full prior LED state restore) ---

    fun toggleFlashlight() {
        if (_isFlashlightOn.value) {
            turnOffFlashlight("usuario")
        } else {
            turnOnFlashlight()
        }
    }

    private fun turnOnFlashlight() {
        flashlightTimeoutJob?.cancel()
        val s = settings.value
        val bleConnected = bleController.connectionState.value == BleConnectionState.CONNECTED
        var ledTurnedOn = false

        if (bleConnected) {
            if (savedLedSnapshot == null) {
                savedLedSnapshot = LedStateSnapshot(
                    wasPowerOn = bleController.isLedPowerOn.value,
                    colorArgb = s.ledColorArgb,
                    brightness = s.ledBrightness,
                    activeEffect = _activeLedEffect.value,
                    effectSpeed = _ledEffectSpeed.value
                )
            }
            stopLedEffect()
            ledTurnedOn = true
            flashlightLedOnJob?.cancel()
            flashlightLedOnJob = viewModelScope.launch {
                bleController.sendPower(true)
                delay(55L)
                if (!_isFlashlightOn.value) return@launch
                bleController.sendColor(
                    colorArgb = 0xFFFFFFFF.toInt(),
                    brightness = 1.0f,
                    calibration = s.ledCalibration,
                    isContinuousUpdate = false
                )
            }
        }

        val torchTurnedOn = if (flashlightController.hasFlash) {
            flashlightController.setTorch(true)
        } else {
            false
        }

        val active = torchTurnedOn || ledTurnedOn
        _isFlashlightOn.value = active

        val notice = resolveFlashlightNotice(torchTurnedOn = torchTurnedOn, ledTurnedOn = ledTurnedOn)
        if (notice != null) {
            showFlashlightNotice(notice)
        }

        if (active) {
            AppDiagnosticLogger.logInfo(
                "Linterna",
                "Linterna encendida (flash=$torchTurnedOn, led=$ledTurnedOn, auto-apagado=5 min)."
            )
            flashlightTimeoutJob = viewModelScope.launch {
                delay(FLASHLIGHT_SAFETY_TIMEOUT_MS)
                turnOffFlashlight("auto-apagado de seguridad (5 min)")
            }
        }
    }

    fun turnOffFlashlight(reason: String = "usuario") {
        flashlightTimeoutJob?.cancel()
        flashlightTimeoutJob = null
        flashlightLedOnJob?.cancel()
        flashlightLedOnJob = null

        val wasActive = _isFlashlightOn.value
        val snapshot = savedLedSnapshot
        savedLedSnapshot = null

        if (flashlightController.hasFlash && (wasActive || flashlightController.isTorchOn.value)) {
            flashlightController.setTorch(false)
        }

        if (snapshot != null && bleController.connectionState.value == BleConnectionState.CONNECTED) {
            val cal = settings.value.ledCalibration
            if (snapshot.wasPowerOn) {
                if (snapshot.activeEffect != LedEffectType.NONE) {
                    _ledEffectSpeed.value = snapshot.effectSpeed
                    startLedEffect(snapshot.activeEffect)
                } else {
                    viewModelScope.launch {
                        bleController.sendPower(true)
                        delay(55L)
                        bleController.sendColor(
                            colorArgb = snapshot.colorArgb,
                            brightness = snapshot.brightness,
                            calibration = cal,
                            isContinuousUpdate = false
                        )
                    }
                }
            } else {
                stopLedEffect()
                bleController.sendPower(false)
                bleController.markPowerOffStateLocally()
            }
        }

        if (wasActive) {
            _isFlashlightOn.value = false
            AppDiagnosticLogger.logInfo("Linterna", "Linterna apagada ($reason).")
            if (reason.contains("seguridad")) {
                showFlashlightNotice("Linterna apagada por seguridad (5 min)")
            }
        }
    }

    private fun showFlashlightNotice(message: String) {
        flashlightNoticeJob?.cancel()
        _flashlightNotice.value = message
        flashlightNoticeJob = viewModelScope.launch {
            delay(4_000L)
            if (_flashlightNotice.value == message) {
                _flashlightNotice.value = null
            }
        }
    }

    fun sendLedPower(on: Boolean) {
        val s = settings.value
        if (!on) {
            stopLedEffect()
            cancelLedOffTimer()
            bleController.sendPower(false)
            bleController.markPowerOffStateLocally()
        } else {
            val addr = bleController.connectedDeviceAddress.value
            val name = bleController.connectedDeviceName.value
            val ch = bleController.selectedWriteCharUuid.value
            if (addr != null && name != null) {
                viewModelScope.launch { settingsRepo.saveLedDevice(addr, name) }
            }
            if (ch != null) {
                viewModelScope.launch { settingsRepo.saveLedWriteChar(ch) }
            }
            viewModelScope.launch {
                bleController.sendPower(true)
                delay(55L)
                // Always restore user's remembered color and master brightness cleanly
                bleController.sendColor(
                    colorArgb = s.ledColorArgb,
                    brightness = s.ledBrightness,
                    calibration = s.ledCalibration,
                    isContinuousUpdate = true
                )
            }
        }
    }

    fun setLedColorAndBrightness(
        colorArgb: Int,
        brightness: Float,
        isContinuousDrag: Boolean = false
    ) {
        stopLedEffect()
        val s = settings.value
        val clampedBri = brightness.coerceIn(0.05f, 1f)
        viewModelScope.launch { settingsRepo.saveLedAppearance(colorArgb, clampedBri) }
        if (!bleController.isLedPowerOn.value) {
            bleController.sendPower(true)
        }
        bleController.sendColor(
            colorArgb = colorArgb,
            brightness = clampedBri,
            calibration = s.ledCalibration,
            isContinuousUpdate = isContinuousDrag
        )
    }

    fun setLedSecondaryColor(secondaryColorArgb: Int) {
        val current = settings.value
        viewModelScope.launch {
            settingsRepo.saveLedAppearance(
                colorArgb = current.ledColorArgb,
                brightness = current.ledBrightness,
                secondaryColorArgb = secondaryColorArgb
            )
        }
    }

    fun setLedCalibration(calibration: LedColorCalibration) {
        viewModelScope.launch {
            settingsRepo.saveLedCalibration(calibration)
            if (bleController.isLedPowerOn.value && _activeLedEffect.value == LedEffectType.NONE) {
                val cur = settings.value
                bleController.sendColor(
                    colorArgb = cur.ledColorArgb,
                    brightness = cur.ledBrightness,
                    calibration = calibration,
                    isContinuousUpdate = true
                )
            }
        }
    }

    fun setLedEffectSpeed(speed: LedEffectSpeed) {
        _ledEffectSpeed.value = speed
    }

    fun setCinemaConfig(tone: CinemaTone, brightness: Float) {
        val clamped = brightness.coerceIn(0.10f, 0.20f)
        viewModelScope.launch {
            settingsRepo.setCinemaConfig(tone, clamped)
        }
        if (_activeLedEffect.value == LedEffectType.CINEMA) {
            if (!bleController.isLedPowerOn.value) {
                bleController.sendPower(true)
            }
            bleController.sendColor(
                colorArgb = tone.colorArgb,
                brightness = clamped,
                calibration = settings.value.ledCalibration,
                isContinuousUpdate = true
            )
        }
    }

    fun setMusicLightConfig(
        palette: MusicLightPalette,
        style: MusicLightStyle,
        sensitivity: Float
    ) {
        viewModelScope.launch {
            settingsRepo.setMusicLightConfig(palette, style, sensitivity)
        }
    }

    fun startLedEffect(effect: LedEffectType) {
        if (effect == LedEffectType.NONE) {
            stopLedEffect()
            return
        }
        ledEffectJob?.cancel()
        musicLightReactor.stop()
        _activeLedEffect.value = effect

        if (!bleController.isLedPowerOn.value) {
            bleController.sendPower(true)
        }

        if (effect == LedEffectType.CINEMA) {
            bleController.setHighConnectionPriority(false)
            val s = settings.value
            bleController.sendColor(
                colorArgb = s.cinemaTone.colorArgb,
                brightness = s.cinemaBrightness.coerceIn(0.10f, 0.20f),
                calibration = s.ledCalibration,
                isContinuousUpdate = false
            )
            return
        }

        bleController.setHighConnectionPriority(true)
        if (effect == LedEffectType.MUSIC_SYNC) {
            musicLightReactor.start()
        }

        ledEffectJob = viewModelScope.launch {
            var phase = 0.0
            var sunsetProgress = 0.0
            var sunriseProgress = 0.0
            var cycleDirectionDown = true
            var cycleProgress = 0.0
            var cycleHoldTicks = 0
            var cachedArtRef: android.graphics.Bitmap? = null
            var cachedArtPalette: List<Int> = emptyList()

            while (isActive && _activeLedEffect.value == effect) {
                val cur = settings.value
                val masterBri = cur.ledBrightness.coerceIn(0.10f, 1f)
                val cal = cur.ledCalibration
                val speed = _ledEffectSpeed.value
                val intervalMs = speed.stepIntervalMs
                val mult = speed.speedMultiplier.toDouble()

                when (effect) {
                    LedEffectType.BREATHING -> {
                        val angle = (phase % 1.0) * 2.0 * PI
                        val breathFactor = (0.08f + 0.92f * ((1.0 - cos(angle)) / 2.0).toFloat())
                        bleController.sendColor(
                            colorArgb = cur.ledColorArgb,
                            brightness = (masterBri * breathFactor).coerceIn(0.05f, 1f),
                            calibration = cal,
                            isContinuousUpdate = true
                        )
                        phase += 0.011 * mult
                    }

                    LedEffectType.DUAL_GRADIENT -> {
                        val angle = (phase % 1.0) * 2.0 * PI
                        val t = ((1.0 - cos(angle)) / 2.0).toFloat()
                        val blended = lerpArgb(cur.ledColorArgb, cur.ledSecondaryColorArgb, t)
                        bleController.sendColor(
                            colorArgb = blended,
                            brightness = masterBri,
                            calibration = cal,
                            isContinuousUpdate = true
                        )
                        phase += 0.010 * mult
                    }

                    LedEffectType.RAINBOW -> {
                        val hue = ((phase * 360.0) % 360.0).toFloat()
                        val rainbowArgb = AndroidColor.HSVToColor(floatArrayOf(hue, 0.95f, 1f))
                        bleController.sendColor(
                            colorArgb = rainbowArgb,
                            brightness = masterBri,
                            calibration = cal,
                            isContinuousUpdate = true
                        )
                        phase += 0.007 * mult
                    }

                    LedEffectType.SUNSET -> {
                        // Very slow gradual sunset (~120s at Media speed)
                        val progress = sunsetProgress.toFloat().coerceIn(0f, 1f)
                        val sunsetColor = if (progress < 0.5f) {
                            lerpArgb(0xFFFF9838.toInt(), 0xFFE65127.toInt(), progress * 2f)
                        } else {
                            lerpArgb(0xFFE65127.toInt(), 0xFFB71C1C.toInt(), (progress - 0.5f) * 2f)
                        }
                        val fadeBri = (masterBri * (1f - progress * 0.94f)).coerceAtLeast(0.04f)
                        bleController.sendColor(
                            colorArgb = sunsetColor,
                            brightness = fadeBri,
                            calibration = cal,
                            isContinuousUpdate = true
                        )
                        sunsetProgress += 0.00032 * mult
                        if (sunsetProgress >= 1.0) {
                            finishSunsetPowerOff()
                            break
                        }
                    }

                    LedEffectType.SUNRISE -> {
                        // Very slow gradual sunrise (~120s at Media speed)
                        val p = sunriseProgress.toFloat().coerceIn(0f, 1f)
                        val sunriseColor = if (p < 0.5f) {
                            lerpArgb(0xFFB71C1C.toInt(), 0xFFFF9838.toInt(), p * 2f)
                        } else {
                            lerpArgb(0xFFFF9838.toInt(), 0xFFFFE6C2.toInt(), (p - 0.5f) * 2f)
                        }
                        val riseBri = (0.05f + (masterBri - 0.05f) * p).coerceIn(0.05f, 1f)
                        bleController.sendColor(
                            colorArgb = sunriseColor,
                            brightness = riseBri,
                            calibration = cal,
                            isContinuousUpdate = true
                        )
                        sunriseProgress += 0.00032 * mult
                        if (sunriseProgress >= 1.0) {
                            bleController.setHighConnectionPriority(false)
                            _activeLedEffect.value = LedEffectType.NONE
                            break
                        }
                    }

                    LedEffectType.SUNSET_SUNRISE_CYCLE -> {
                        // Continuous slow sunset -> dim pause -> slow sunrise -> sunlit pause loop
                        if (cycleHoldTicks > 0) {
                            cycleHoldTicks--
                        } else {
                            val sunProgress = if (cycleDirectionDown) {
                                1f - cycleProgress.toFloat().coerceIn(0f, 1f)
                            } else {
                                cycleProgress.toFloat().coerceIn(0f, 1f)
                            }
                            val cycleColor = if (sunProgress < 0.5f) {
                                lerpArgb(0xFFB71C1C.toInt(), 0xFFFF9838.toInt(), sunProgress * 2f)
                            } else {
                                lerpArgb(0xFFFF9838.toInt(), 0xFFFFE6C2.toInt(), (sunProgress - 0.5f) * 2f)
                            }
                            val cycleBri = (0.05f + (masterBri - 0.05f) * sunProgress).coerceIn(0.05f, 1f)
                            bleController.sendColor(
                                colorArgb = cycleColor,
                                brightness = cycleBri,
                                calibration = cal,
                                isContinuousUpdate = true
                            )
                            cycleProgress += 0.00032 * mult
                            if (cycleProgress >= 1.0) {
                                cycleProgress = 0.0
                                cycleDirectionDown = !cycleDirectionDown
                                cycleHoldTicks = 45
                            }
                        }
                    }

                    LedEffectType.MUSIC_SYNC -> {
                        val track = musicState.value
                        if (cur.musicLightPalette == MusicLightPalette.ALBUM_ART) {
                            if (cachedArtRef !== track.albumArt || cachedArtPalette.isEmpty()) {
                                cachedArtRef = track.albumArt
                                cachedArtPalette = deriveBeatPalette(
                                    albumArt = track.albumArt,
                                    paletteMode = cur.musicLightPalette,
                                    primaryColorArgb = cur.ledColorArgb,
                                    secondaryColorArgb = cur.ledSecondaryColorArgb
                                )
                            }
                        } else {
                            cachedArtPalette = deriveBeatPalette(
                                albumArt = null,
                                paletteMode = cur.musicLightPalette,
                                primaryColorArgb = cur.ledColorArgb,
                                secondaryColorArgb = cur.ledSecondaryColorArgb
                            )
                        }

                        val (reactiveColor, reactiveLevel) = musicLightReactor.nextBeatFrame(
                            isMusicPlaying = track.isPlaying,
                            baseBrightness = masterBri,
                            paletteColors = cachedArtPalette,
                            style = cur.musicLightStyle,
                            sensitivity = cur.musicLightSensitivity,
                            tickIntervalMs = intervalMs
                        )
                        bleController.sendColor(
                            colorArgb = reactiveColor,
                            brightness = reactiveLevel,
                            calibration = cal,
                            isContinuousUpdate = true
                        )
                    }

                    LedEffectType.CINEMA,
                    LedEffectType.NONE -> break
                }

                delay(intervalMs)
            }
        }
    }

    fun stopLedEffect() {
        ledEffectJob?.cancel()
        ledEffectJob = null
        sunriseRampJob?.cancel()
        sunriseRampJob = null
        musicLightReactor.stop()
        bleController.setHighConnectionPriority(false)
        _activeLedEffect.value = LedEffectType.NONE
    }

    private suspend fun finishSunsetPowerOff() {
        _activeLedEffect.value = LedEffectType.NONE
        ledEffectJob = null
        bleController.setHighConnectionPriority(false)
        bleController.sendPower(false)
        bleController.markPowerOffStateLocally()
    }

    private suspend fun performGradualSunsetFadeOut(durationMs: Long) {
        val cur = settings.value
        val startBri = cur.ledBrightness.coerceIn(0.12f, 1f)
        val cal = cur.ledCalibration
        val steps = 40
        val stepMs = (durationMs / steps).coerceAtLeast(45L)
        bleController.setHighConnectionPriority(true)
        for (i in 0..steps) {
            val progress = i.toFloat() / steps.toFloat()
            val color = lerpArgb(0xFFFF9838.toInt(), 0xFFB71C1C.toInt(), progress)
            val bri = (startBri * (1f - progress * 0.92f)).coerceAtLeast(0.03f)
            bleController.sendColor(
                colorArgb = color,
                brightness = bri,
                calibration = cal,
                isContinuousUpdate = true
            )
            delay(stepMs)
        }
        bleController.setHighConnectionPriority(false)
        bleController.sendPower(false)
        bleController.markPowerOffStateLocally()
    }

    private fun checkAndTriggerSunriseIfWithinWindow() {
        val s = settings.value
        val alarm = _nextAlarm.value
        val triggerMs = alarm.triggerTimeMillis
        if (!s.sunriseAlarmEnabled || s.skippedBle || !alarm.isEnabled || triggerMs == null) return
        if (lastSunriseAlarmTriggerMs == triggerMs || sunriseRampJob?.isActive == true) return

        val nowMs = System.currentTimeMillis()
        val effectiveLeadMin = s.sunriseLeadMinutes.coerceIn(0, 20).let { if (it == 0) 3 else it }
        val windowStartMs = triggerMs - effectiveLeadMin * 60_000L
        if (nowMs in windowStartMs..(triggerMs + 30_000L)) {
            lastSunriseAlarmTriggerMs = triggerMs
            AppDiagnosticLogger.logInfo("Amanecer", "Dentro de ventana previa a la alarma; iniciando amanecer proporcional.")
            startSunriseLedRamp(leadMinutes = s.sunriseLeadMinutes, alarmTriggerMs = triggerMs)
        }
    }

    private fun startSunriseLedRamp(leadMinutes: Int, alarmTriggerMs: Long? = _nextAlarm.value.triggerTimeMillis) {
        val s = settings.value
        if (!s.sunriseAlarmEnabled || s.skippedBle) return
        if (alarmTriggerMs != null) {
            lastSunriseAlarmTriggerMs = alarmTriggerMs
        }
        sunriseRampJob?.cancel()
        sunriseRampJob = viewModelScope.launch {
            if (bleController.connectionState.value != BleConnectionState.CONNECTED) {
                val savedAddr = s.savedLedAddress
                if (!savedAddr.isNullOrBlank() && bleController.hasBlePermissions() && bleController.isBluetoothEnabled()) {
                    bleController.connectToAddress(savedAddr, s.savedLedName)
                    delay(4_000L)
                }
            }
            if (bleController.connectionState.value != BleConnectionState.CONNECTED) {
                AppDiagnosticLogger.logInfo(
                    "Amanecer",
                    "Tira LED no conectada al iniciar amanecer; omitiendo encendido."
                )
                return@launch
            }

            ledEffectJob?.cancel()
            ledEffectJob = null
            musicLightReactor.stop()
            _activeLedEffect.value = LedEffectType.SUNRISE
            bleController.setHighConnectionPriority(true)
            bleController.sendPower(true)
            delay(60L)

            val (startProgress, remainingMs) = computeSunriseProgressAndRemainingMs(
                nowMs = System.currentTimeMillis(),
                alarmTriggerMs = alarmTriggerMs,
                leadMinutes = leadMinutes
            )
            val steps = 72
            val stepMs = (remainingMs / steps).coerceIn(450L, 10_000L)
            val targetBri = maxOf(s.ledBrightness, 0.90f).coerceIn(0.35f, 1f)
            val cal = s.ledCalibration
            val startWallMs = System.currentTimeMillis()
            val endWallMs = startWallMs + remainingMs

            for (i in 0..steps) {
                if (!isActive || _activeLedEffect.value != LedEffectType.SUNRISE) break
                val timeFrac = if (endWallMs > startWallMs) {
                    ((System.currentTimeMillis() - startWallMs).toFloat() / (endWallMs - startWallMs).toFloat()).coerceIn(0f, 1f)
                } else {
                    i.toFloat() / steps.toFloat()
                }
                val p = (startProgress + (1f - startProgress) * timeFrac).coerceIn(0f, 1f)
                val sunriseColor = when {
                    p < 0.35f -> lerpArgb(0xFFB71C1C.toInt(), 0xFFFF6D2D.toInt(), p / 0.35f)
                    p < 0.72f -> lerpArgb(0xFFFF6D2D.toInt(), 0xFFFF9838.toInt(), (p - 0.35f) / 0.37f)
                    else -> lerpArgb(0xFFFF9838.toInt(), 0xFFFFE6C2.toInt(), (p - 0.72f) / 0.28f)
                }
                val bri = (0.05f + (targetBri - 0.05f) * p).coerceIn(0.05f, 1f)
                bleController.sendColor(
                    colorArgb = sunriseColor,
                    brightness = bri,
                    calibration = cal,
                    isContinuousUpdate = true
                )
                if (p >= 0.999f) break
                delay(stepMs)
            }
            bleController.setHighConnectionPriority(false)
            if (_activeLedEffect.value == LedEffectType.SUNRISE) {
                _activeLedEffect.value = LedEffectType.NONE
            }
        }
    }

    private fun lerpArgb(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (AndroidColor.red(a) + (AndroidColor.red(b) - AndroidColor.red(a)) * f).toInt()
        val g = (AndroidColor.green(a) + (AndroidColor.green(b) - AndroidColor.green(a)) * f).toInt()
        val bl = (AndroidColor.blue(a) + (AndroidColor.blue(b) - AndroidColor.blue(a)) * f).toInt()
        return AndroidColor.rgb(r, g, bl)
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
            var didFade = false
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                _ledOffTimerRemainingSec.value = remaining
                // Smooth sunset fade-down over final 10 seconds
                if (remaining == 10 && bleController.isLedPowerOn.value && !didFade) {
                    didFade = true
                    stopLedEffect()
                    launch { performGradualSunsetFadeOut(durationMs = 9_500L) }
                }
            }
            _ledOffTimerRemainingSec.value = null
            stopLedEffect()
            if (!didFade) {
                bleController.sendPower(false)
                bleController.markPowerOffStateLocally()
            }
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
            stopLedEffect()
            if (bleController.isLedPowerOn.value) {
                performGradualSunsetFadeOut(durationMs = 5_000L)
            } else {
                bleController.markPowerOffStateLocally()
            }
            mediaRepo.pauseIfPlaying()
        }
    }

    private fun readCurrentBatteryStatus(existingIntent: Intent? = null): BatteryStatus {
        val batteryIntent = existingIntent ?: runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatteryStatus()
        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val charging = plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
        return BatteryStatus(levelPercent = pct, isCharging = charging)
    }

    private fun updateMinuteState() {
        _formattedTime.value = formatCurrentTime()
        _formattedDate.value = formatCurrentDate()
        _minuteOfDay.value = currentMinuteOfDay()
        val nextTick = _minuteTick.value + 1L
        _minuteTick.value = nextTick
        val s = settings.value
        if (!_isSettingsOpen.value && s.isSetupCompleted && s.burnInMode != BurnInMode.OFF) {
            val elapsedSinceTouch = SystemClock.elapsedRealtime() - lastInteractionElapsedMs
            val shiftActive = lastInteractionElapsedMs == 0L || elapsedSinceTouch >= 10_000L
            _isBurnInShiftPaused.value = !shiftActive
            if (shiftActive) {
                val offset = calculateBurnInOffset(nextTick, s.burnInMode, isEngaged = true)
                AppDiagnosticLogger.logInfo(
                    "Anti-quemadura",
                    "Desplazamiento #$nextTick aplicado: (${offset.x}, ${offset.y}) px (modo ${ambientMode.value.name})."
                )
            } else {
                AppDiagnosticLogger.logInfo(
                    "Anti-quemadura",
                    "Desplazamiento #$nextTick omitido por interacción reciente."
                )
            }
        }
        refreshAlarm()
    }

    private fun formatCurrentTime(use24Hour: Boolean = settings.value.clockUse24Hour): String {
        val pattern = if (use24Hour) "HH:mm" else "h:mm"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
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
}
