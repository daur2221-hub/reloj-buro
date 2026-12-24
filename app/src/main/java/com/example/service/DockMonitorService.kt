package com.example.service

import android.Manifest
import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AlarmRepository
import com.example.data.AppDiagnosticLogger
import com.example.data.SettingsRepository
import com.example.model.DockDiagnosticsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

const val AUTO_DOCK_MOTION_DELTA_THRESHOLD = 1.35f
const val AUTO_DOCK_STILLNESS_REQUIRED_MS = 2_400L
const val AUTO_DOCK_SURVEILLANCE_TICK_MS = 400L
const val AUTO_DOCK_REQUIRED_CALM_TICKS = 4
const val AUTO_DOCK_IDLE_POLL_MS = 1_500L

/**
 * Evalúa si el acelerómetro indica orientación física horizontal (de lado en base o recostado).
 */
fun isAccelPhysicalLandscape(ax: Float, ay: Float): Boolean {
    val absX = abs(ax)
    val absY = abs(ay)
    return absX > 3.8f && absX > absY * 1.25f
}

/**
 * Determina si la variación L1 entre dos muestras consecutivas del acelerómetro
 * representa movimiento real del dispositivo.
 */
fun isMotionDeltaSignificant(deltaL1: Float): Boolean {
    return deltaL1 > AUTO_DOCK_MOTION_DELTA_THRESHOLD
}

/**
 * Indica si conviene avisar al usuario al abrir la app que falta `fullScreenIntent`
 * (por ejemplo, tras instalar una actualización fuera de la tienda en Android 14+).
 */
fun shouldPromptFullScreenIntent(
    sdkInt: Int,
    isSetupCompleted: Boolean,
    autoDockEnabled: Boolean,
    skippedAutoDock: Boolean,
    hasFullScreenIntentPermission: Boolean
): Boolean {
    return sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        isSetupCompleted &&
        autoDockEnabled &&
        !skippedAutoDock &&
        !hasFullScreenIntentPermission
}

/**
 * Devuelve la causa exacta que habilita o frena la auto-apertura en este instante,
 * evitando textos genéricos como «En espera».
 */
fun resolveAutoDockBlockReason(
    isServiceRunning: Boolean,
    autoDockEnabled: Boolean,
    skippedAutoDock: Boolean,
    isCharging: Boolean,
    isNightstandActive: Boolean,
    isActivityVisible: Boolean,
    isSystemLandscape: Boolean,
    isPhysicalLandscape: Boolean,
    hasAccelSample: Boolean,
    isStill: Boolean,
    isDeviceLocked: Boolean,
    canDrawOverlays: Boolean,
    canUseFullScreenIntent: Boolean,
    pendingSeconds: Int?
): String {
    if (!isServiceRunning) {
        return "Frena: servicio monitor detenido (revisa permiso de notificaciones)"
    }
    if (!autoDockEnabled || skippedAutoDock) {
        return "Frena: activación automática desactivada en Ajustes"
    }
    if (!isCharging) {
        return "Frena: cargador desconectado"
    }
    if (isNightstandActive) {
        return "En pausa: modo buró ya está abierto"
    }
    if (isActivityVisible) {
        return "En pausa: pantalla de Ajustes visible (sal al inicio para probar)"
    }
    if (!isSystemLandscape && !isPhysicalLandscape) {
        return "Frena: teléfono en vertical (sistema y sensor)"
    }
    if (!hasAccelSample) {
        return "Frena: esperando primera lectura del acelerómetro"
    }
    if (!isStill) {
        return "Frena: en movimiento (necesita 2.4 s quieto)"
    }
    if (isDeviceLocked && !canUseFullScreenIntent) {
        return "Frena: falta permiso Pantalla completa sobre bloqueo (fullScreenIntent)"
    }
    if (!isDeviceLocked && !canDrawOverlays && !canUseFullScreenIntent) {
        return "Frena: faltan permisos Overlay y fullScreenIntent"
    }
    return if (pendingSeconds != null) {
        "Listo — abriendo en ${pendingSeconds}s…"
    } else {
        "Listo para abrir"
    }
}

class DockMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "buro_dock_monitor"
        const val WAKE_CHANNEL_ID = "buro_dock_wake"
        const val NOTIFICATION_ID = 701
        const val WAKE_NOTIFICATION_ID = 704
        const val EXTRA_AUTO_DOCKED = "extra_auto_docked"
        const val ACTION_CLOSE_BURO = "com.example.ACTION_CLOSE_BURO"
        private const val ACTION_NIGHTSTAND_STATE = "com.example.ACTION_NIGHTSTAND_STATE"
        private const val EXTRA_NIGHTSTAND_ACTIVE = "extra_nightstand_active"
        private const val ACTION_ACTIVITY_VISIBILITY = "com.example.ACTION_ACTIVITY_VISIBILITY"
        private const val EXTRA_ACTIVITY_VISIBLE = "extra_activity_visible"

        private const val SURVEILLANCE_WINDOW_MS = 60_000L
        private const val FULLSCREEN_FALLBACK_DELAY_MS = 1_500L
        private const val DIAGNOSTICS_REFRESH_MS = 1_000L

        private val _diagnostics = MutableStateFlow(DockDiagnosticsState())
        val diagnostics: StateFlow<DockDiagnosticsState> = _diagnostics.asStateFlow()

        @Volatile
        private var nightstandActiveFlag = false

        @Volatile
        var isActivityVisible: Boolean = false

        fun updateSystemOrientation(isLandscape: Boolean) {
            if (_diagnostics.value.isLandscape != isLandscape) {
                _diagnostics.value = _diagnostics.value.copy(isLandscape = isLandscape)
            }
        }

        fun setActivityVisible(context: Context, visible: Boolean) {
            val changed = isActivityVisible != visible
            isActivityVisible = visible
            if (canStartForegroundService(context) && _diagnostics.value.isServiceRunning && (changed || !visible)) {
                runCatching {
                    val intent = Intent(context, DockMonitorService::class.java).apply {
                        action = ACTION_ACTIVITY_VISIBILITY
                        putExtra(EXTRA_ACTIVITY_VISIBLE, visible)
                    }
                    context.startService(intent)
                }
            }
        }

        fun setNightstandActive(context: Context, active: Boolean) {
            if (active) {
                cancelFullScreenWakeNotification(context)
            }
            val changed = nightstandActiveFlag != active
            nightstandActiveFlag = active
            if (canStartForegroundService(context) && _diagnostics.value.isServiceRunning && changed) {
                runCatching {
                    val intent = Intent(context, DockMonitorService::class.java).apply {
                        action = ACTION_NIGHTSTAND_STATE
                        putExtra(EXTRA_NIGHTSTAND_ACTIVE, active)
                    }
                    context.startService(intent)
                }
            }
        }

        fun cancelFullScreenWakeNotification(context: Context) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.cancel(WAKE_NOTIFICATION_ID)
            }
        }

        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
            return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
        }

        fun canUseFullScreenIntent(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
            val nm = context.getSystemService(NotificationManager::class.java) ?: return false
            return runCatching { nm.canUseFullScreenIntent() }.getOrDefault(false)
        }

        fun canStartForegroundService(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasNotif = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasNotif) return false
            }
            return true
        }

        fun start(context: Context): Boolean {
            if (!canStartForegroundService(context)) {
                AppDiagnosticLogger.logInfo(
                    "Activación automática",
                    "Servicio en segundo plano desactivado: falta permiso de notificaciones."
                )
                return false
            }
            return runCatching {
                val intent = Intent(context, DockMonitorService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.onFailure { err ->
                AppDiagnosticLogger.logError(
                    "Activación automática",
                    "No se pudo iniciar DockMonitorService",
                    err
                )
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, DockMonitorService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var alarmRepository: AlarmRepository
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var powerManager: PowerManager? = null
    private var surveillanceWakeLock: PowerManager.WakeLock? = null
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var wasCharging = false
    private var foregroundStarted = false
    private var isSensorRegistered = false
    private var isPhysicalLandscape = false

    private var hasAccelSample = false
    private var lastAccelX = 0f
    private var lastAccelY = 0f
    private var lastAccelZ = 0f
    private var lastAccelDelta = 0f
    private var lastMotionMs = 0L
    private var lastUiSnapshotMs = 0L

    private var surveillanceWindowUntilMs = 0L
    private var calmReadyTicks = 0
    private var launchedInCurrentWindow = false
    private var surveillanceJob: Job? = null
    private var fullScreenFallbackJob: Job? = null
    private var cachedAutoDockEnabled = true
    private var cachedSkippedAutoDock = false
    private var cachedSetupCompleted = true

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (nightstandActiveFlag) return
            if (event.sensor.type != Sensor.TYPE_ACCELEROMETER || event.values.size < 3) return
            val ax = event.values[0]
            val ay = event.values[1]
            val az = event.values[2]
            val nowMs = SystemClock.elapsedRealtime()

            if (!hasAccelSample) {
                hasAccelSample = true
                lastAccelX = ax
                lastAccelY = ay
                lastAccelZ = az
                lastAccelDelta = 0f
                lastMotionMs = nowMs
            } else {
                val delta = abs(ax - lastAccelX) + abs(ay - lastAccelY) + abs(az - lastAccelZ)
                lastAccelDelta = delta
                if (isMotionDeltaSignificant(delta)) {
                    lastMotionMs = nowMs
                }
                lastAccelX = ax
                lastAccelY = ay
                lastAccelZ = az
            }

            val nextPhysicalLandscape = isAccelPhysicalLandscape(ax, ay)
            val orientationChanged = nextPhysicalLandscape != isPhysicalLandscape
            isPhysicalLandscape = nextPhysicalLandscape

            if (orientationChanged) {
                if (nextPhysicalLandscape && !isActivityVisible && isDeviceCharging()) {
                    armSurveillanceWindow("Postura horizontal detectada cargando", resetLaunchFlag = true)
                }
                publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
            } else if (isActivityVisible && (nowMs - lastUiSnapshotMs) >= DIAGNOSTICS_REFRESH_MS) {
                lastUiSnapshotMs = nowMs
                publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val dockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    recordEvent("Cargador conectado")
                    onChargerOrScreenEvent(rearmReason = "Cargador conectado", resetLaunchFlag = true)
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    recordEvent("Cargador desconectado")
                    handleUnplugged()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    val chargingNow = plugged == BatteryManager.BATTERY_PLUGGED_AC ||
                        plugged == BatteryManager.BATTERY_PLUGGED_USB ||
                        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
                    if (chargingNow && !wasCharging) {
                        recordEvent("Energía detectada (BATTERY_CHANGED)")
                        onChargerOrScreenEvent(rearmReason = "Inicio de carga", resetLaunchFlag = true)
                    } else if (!chargingNow && wasCharging) {
                        handleUnplugged()
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (isDeviceCharging() && !nightstandActiveFlag) {
                        onChargerOrScreenEvent(rearmReason = "Pantalla encendida cargando", resetLaunchFlag = true)
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    if (isDeviceCharging() && !nightstandActiveFlag) {
                        onChargerOrScreenEvent(rearmReason = "Pantalla apagada cargando", resetLaunchFlag = true)
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    if (isDeviceCharging() && !nightstandActiveFlag) {
                        recordEvent("Teléfono desbloqueado cargando; evaluando apertura automática")
                        onChargerOrScreenEvent(rearmReason = "Desbloqueado cargando", resetLaunchFlag = true)
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_CONFIGURATION_CHANGED -> {
                    updateSystemOrientation(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                    if (isDeviceCharging() && !nightstandActiveFlag && !isActivityVisible) {
                        onChargerOrScreenEvent(rearmReason = "Orientación cambiada cargando", resetLaunchFlag = true)
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> {
                    scope.launch {
                        val s = runCatching { settingsRepository.settingsFlow.first() }.getOrNull() ?: return@launch
                        alarmRepository.syncSunriseSchedule(s.sunriseAlarmEnabled, s.sunriseLeadMinutes)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppDiagnosticLogger.init(applicationContext)
        settingsRepository = SettingsRepository(applicationContext)
        alarmRepository = AlarmRepository(applicationContext)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        createChannels()

        val startedOk = runCatching {
            val notification = buildForegroundNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.onFailure { err ->
            AppDiagnosticLogger.logError(
                "Activación automática",
                "startForeground falló; desactivando servicio sin cerrar la app",
                err
            )
        }.getOrDefault(false)

        if (!startedOk) {
            _diagnostics.value = _diagnostics.value.copy(isServiceRunning = false)
            stopSelf()
            return
        }
        foregroundStarted = true
        wasCharging = isDeviceCharging()
        _diagnostics.value = _diagnostics.value.copy(isServiceRunning = true)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(dockReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(dockReceiver, filter)
            }
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Activación automática", "Error registrando receptor de carga", err)
        }

        if (wasCharging && !nightstandActiveFlag) {
            onChargerOrScreenEvent(rearmReason = "Servicio iniciado mientras carga", resetLaunchFlag = true)
        } else {
            publishSnapshot(surveillanceRemainingSec = null)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundStarted) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_NIGHTSTAND_STATE -> {
                nightstandActiveFlag = intent.getBooleanExtra(EXTRA_NIGHTSTAND_ACTIVE, false)
                if (nightstandActiveFlag) {
                    cancelFullScreenWakeNotification(this)
                    stopSurveillance(reason = null, clearSensorReadings = false)
                } else if (isDeviceCharging()) {
                    onChargerOrScreenEvent(rearmReason = "Salida de modo buró cargando", resetLaunchFlag = true)
                } else {
                    publishSnapshot(surveillanceRemainingSec = null)
                }
            }
            ACTION_ACTIVITY_VISIBILITY -> {
                isActivityVisible = intent.getBooleanExtra(EXTRA_ACTIVITY_VISIBLE, false)
                if (isActivityVisible && !nightstandActiveFlag) {
                    // Mantener lectura real del sensor en Ajustes/Diagnóstico, sin auto-lanzar encima.
                    registerAccelerometerIfNeeded()
                    releaseSurveillanceWakeLock()
                    calmReadyTicks = 0
                    publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                } else if (!isActivityVisible && !nightstandActiveFlag && isDeviceCharging()) {
                    // Al salir de Ajustes al inicio cargando, rearmar vigilancia inmediatamente.
                    onChargerOrScreenEvent(rearmReason = "Salida de Ajustes cargando", resetLaunchFlag = true)
                } else {
                    publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                }
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateSystemOrientation(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
        if (foregroundStarted && !nightstandActiveFlag && !isActivityVisible && isDeviceCharging()) {
            onChargerOrScreenEvent(rearmReason = "Orientación del servicio actualizada", resetLaunchFlag = true)
        } else if (foregroundStarted) {
            publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
        }
    }

    override fun onDestroy() {
        stopSurveillance(reason = null, clearSensorReadings = true)
        fullScreenFallbackJob?.cancel()
        cancelFullScreenWakeNotification(this)
        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = false,
            surveillanceWindowRemainingSec = null,
            autoDockPendingSeconds = null,
            isSensorListening = false,
            autoDockBlockReason = "Frena: servicio monitor detenido"
        )
        runCatching { unregisterReceiver(dockReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onChargerOrScreenEvent(rearmReason: String, resetLaunchFlag: Boolean) {
        scope.launch {
            val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull() ?: return@launch
            cachedAutoDockEnabled = settings.autoDockEnabled
            cachedSkippedAutoDock = settings.skippedAutoDock
            cachedSetupCompleted = settings.isSetupCompleted

            val charging = isDeviceCharging()
            wasCharging = charging
            if (!charging || nightstandActiveFlag ||
                !settings.isSetupCompleted || !settings.autoDockEnabled || settings.skippedAutoDock
            ) {
                stopSurveillance(reason = null, clearSensorReadings = !charging)
                return@launch
            }
            // Si Ajustes está visible, dejamos el acelerómetro activo para diagnóstico real
            // pero sin adquirir wake lock ni lanzar encima de la pantalla.
            if (isActivityVisible) {
                registerAccelerometerIfNeeded()
                releaseSurveillanceWakeLock()
                calmReadyTicks = 0
                publishSnapshot(surveillanceRemainingSec = null)
                return@launch
            }
            armSurveillanceWindow(rearmReason, resetLaunchFlag = resetLaunchFlag)
        }
    }

    private fun handleUnplugged() {
        wasCharging = false
        stopSurveillance(reason = null, clearSensorReadings = true)
        fullScreenFallbackJob?.cancel()
        cancelFullScreenWakeNotification(this)
        runCatching {
            sendBroadcast(Intent(ACTION_CLOSE_BURO).setPackage(packageName))
        }
        publishSnapshot(surveillanceRemainingSec = null)
    }

    private fun armSurveillanceWindow(reason: String, resetLaunchFlag: Boolean) {
        if (nightstandActiveFlag) return
        val nowMs = SystemClock.elapsedRealtime()
        surveillanceWindowUntilMs = nowMs + SURVEILLANCE_WINDOW_MS
        calmReadyTicks = 0
        if (resetLaunchFlag) {
            launchedInCurrentWindow = false
        }
        registerAccelerometerIfNeeded()
        if (!isActivityVisible) {
            acquireSurveillanceWakeLock()
            recordEvent("Vigilancia 60s: $reason")
        }
        startSurveillanceLoopIfNeeded()
    }

    private fun startSurveillanceLoopIfNeeded() {
        if (surveillanceJob?.isActive == true) return
        surveillanceJob = scope.launch {
            try {
                while (isActive) {
                    val nowMs = SystemClock.elapsedRealtime()
                    if (nightstandActiveFlag) {
                        stopSurveillance(reason = null, clearSensorReadings = false)
                        break
                    }
                    val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
                    if (settings == null || !settings.isSetupCompleted || !settings.autoDockEnabled || settings.skippedAutoDock) {
                        cachedAutoDockEnabled = settings?.autoDockEnabled ?: false
                        cachedSkippedAutoDock = settings?.skippedAutoDock ?: false
                        cachedSetupCompleted = settings?.isSetupCompleted ?: false
                        stopSurveillance(reason = null, clearSensorReadings = false)
                        break
                    }
                    cachedAutoDockEnabled = settings.autoDockEnabled
                    cachedSkippedAutoDock = settings.skippedAutoDock
                    cachedSetupCompleted = settings.isSetupCompleted

                    val charging = isDeviceCharging()
                    wasCharging = charging
                    if (!charging) {
                        stopSurveillance(reason = null, clearSensorReadings = true)
                        break
                    }

                    // Mientras Ajustes/Diagnóstico esté visible: no lanzar, solo refrescar lecturas reales.
                    if (isActivityVisible) {
                        calmReadyTicks = 0
                        releaseSurveillanceWakeLock()
                        registerAccelerometerIfNeeded()
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                        delay(DIAGNOSTICS_REFRESH_MS)
                        continue
                    }

                    // Asegurar que el acelerómetro siga registrado mientras carga fuera de Buró.
                    registerAccelerometerIfNeeded()

                    val remainingMs = surveillanceWindowUntilMs - nowMs
                    if (remainingMs <= 0L) {
                        // Liberar wake lock de alta prioridad tras 60s, pero seguir vigilando en bajo consumo
                        // mientras esté conectado para no quedarse «sordo» si se gira horizontal después.
                        releaseSurveillanceWakeLock()
                    }

                    val still = isCurrentlyStill(nowMs)
                    val horizontal = isCurrentlyHorizontal()
                    val lockedNow = isDeviceLocked()

                    if (horizontal && charging && still && !launchedInCurrentWindow) {
                        calmReadyTicks++
                        val pendingSecs = (((AUTO_DOCK_REQUIRED_CALM_TICKS - calmReadyTicks).coerceAtLeast(0) * AUTO_DOCK_SURVEILLANCE_TICK_MS) / 1000L).toInt()
                        publishSnapshot(
                            surveillanceRemainingSec = remainingWindowSec(),
                            pendingSec = pendingSecs
                        )
                        if (calmReadyTicks >= AUTO_DOCK_REQUIRED_CALM_TICKS) {
                            launchedInCurrentWindow = true
                            triggerNightstandLaunch(wasLocked = lockedNow)
                            stopSurveillance(reason = null, clearSensorReadings = false)
                            break
                        }
                        delay(AUTO_DOCK_SURVEILLANCE_TICK_MS)
                    } else {
                        calmReadyTicks = 0
                        publishSnapshot(
                            surveillanceRemainingSec = remainingWindowSec(),
                            pendingSec = null
                        )
                        delay(if (remainingMs > 0L) AUTO_DOCK_SURVEILLANCE_TICK_MS else AUTO_DOCK_IDLE_POLL_MS)
                    }
                }
            } finally {
                surveillanceJob = null
            }
        }
    }

    private fun stopSurveillance(reason: String?, clearSensorReadings: Boolean) {
        surveillanceJob?.cancel()
        surveillanceJob = null
        surveillanceWindowUntilMs = 0L
        calmReadyTicks = 0
        unregisterAccelerometer(clearReadings = clearSensorReadings)
        releaseSurveillanceWakeLock()
        if (reason != null) {
            recordEvent(reason)
        }
        publishSnapshot(surveillanceRemainingSec = null, pendingSec = null)
    }

    private fun triggerNightstandLaunch(wasLocked: Boolean) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(EXTRA_AUTO_DOCKED, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            703,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isInteractiveNow = powerManager?.isInteractive ?: true
        if (wasLocked || !isInteractiveNow) {
            wakeScreenBrieflyIfOff()
        }

        val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)
        val lockTag = if (wasLocked) "bloqueado" else "desbloqueado"

        val directSent = if (canOverlay || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val opts = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                        )
                    pi.send(this, 0, null, null, null, null, opts.toBundle())
                } else {
                    pi.send()
                }
                true
            }.getOrElse { piErr ->
                AppDiagnosticLogger.logError(
                    "Activación",
                    "PendingIntent directo falló ($lockTag); probando startActivity",
                    piErr
                )
                runCatching {
                    startActivity(launchIntent)
                    true
                }.onFailure { startErr ->
                    AppDiagnosticLogger.logError(
                        "Activación",
                        "startActivity directo falló ($lockTag)",
                        startErr
                    )
                }.getOrDefault(false)
            }
        } else {
            AppDiagnosticLogger.logInfo(
                "Activación",
                "Sin permiso overlay para apertura directa en estado $lockTag; usando notificación de pantalla completa."
            )
            false
        }

        recordEvent(
            if (directSent) "Lanzamiento directo ($lockTag, overlay=$canOverlay); verificando visibilidad en 1.5s"
            else "Respaldo de notificación ($lockTag, overlay=$canOverlay)"
        )

        if (!directSent && !wasLocked) {
            postFullScreenWakeNotification(pi)
        }

        fullScreenFallbackJob?.cancel()
        fullScreenFallbackJob = scope.launch {
            delay(FULLSCREEN_FALLBACK_DELAY_MS)
            if (!nightstandActiveFlag && !isActivityVisible && isDeviceCharging()) {
                postFullScreenWakeNotification(pi)
            } else {
                recordEvent("Buró visible en primer plano ($lockTag)")
            }
        }
    }

    private fun postFullScreenWakeNotification(launchPendingIntent: PendingIntent) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val fullScreenAllowed = canUseFullScreenIntent(this)
        wakeScreenBrieflyIfOff()

        val notification = NotificationCompat.Builder(this, WAKE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_buro_status)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Modo buró listo al cargar en horizontal")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(15_000L)
            .setContentIntent(launchPendingIntent)
            .setFullScreenIntent(launchPendingIntent, true)
            .build()

        runCatching {
            nm.notify(WAKE_NOTIFICATION_ID, notification)
            recordEvent(
                if (fullScreenAllowed) "Notificación fullScreenIntent enviada"
                else "Notificación enviada (falta permiso fullScreenIntent en Ajustes)"
            )
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Activación automática", "Error enviando fullScreenIntent", err)
        }
    }

    private fun registerAccelerometerIfNeeded() {
        val sm = sensorManager ?: return
        val accel = accelerometer ?: return
        if (!isSensorRegistered) {
            isSensorRegistered = sm.registerListener(accelListener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterAccelerometer(clearReadings: Boolean) {
        if (isSensorRegistered) {
            runCatching { sensorManager?.unregisterListener(accelListener) }
            isSensorRegistered = false
        }
        if (clearReadings) {
            isPhysicalLandscape = false
            hasAccelSample = false
            lastAccelDelta = 0f
            lastMotionMs = 0L
        }
    }

    private fun acquireSurveillanceWakeLock() {
        val pm = powerManager ?: return
        releaseSurveillanceWakeLock()
        runCatching {
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "buro:surveillance60s")
            wl.setReferenceCounted(false)
            wl.acquire(SURVEILLANCE_WINDOW_MS + 2_000L)
            surveillanceWakeLock = wl
        }
    }

    private fun releaseSurveillanceWakeLock() {
        runCatching {
            if (surveillanceWakeLock?.isHeld == true) {
                surveillanceWakeLock?.release()
            }
        }
        surveillanceWakeLock = null
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBrieflyIfOff() {
        val pm = powerManager ?: return
        if (!pm.isInteractive) {
            runCatching {
                val wl = pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "buro:autoDockWake"
                )
                wl.acquire(4_500L)
            }
        }
    }

    private fun remainingWindowSec(): Int? {
        if (surveillanceWindowUntilMs <= 0L) return null
        val rem = surveillanceWindowUntilMs - SystemClock.elapsedRealtime()
        return if (rem > 0L) ((rem + 999L) / 1000L).toInt() else null
    }

    private fun isCurrentlyStill(nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        return hasAccelSample && (nowMs - lastMotionMs) >= AUTO_DOCK_STILLNESS_REQUIRED_MS
    }

    private fun isCurrentlyHorizontal(): Boolean {
        val isSysLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return isSysLandscape || isPhysicalLandscape
    }

    private fun isDeviceLocked(): Boolean {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            km.isDeviceLocked
        } else {
            km.isKeyguardLocked
        }
    }

    private fun isDeviceCharging(): Boolean {
        val batteryIntent = runCatching {
            registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return false
        val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        return plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
    }

    private fun publishSnapshot(
        surveillanceRemainingSec: Int?,
        pendingSec: Int? = null
    ) {
        val nowMs = SystemClock.elapsedRealtime()
        val charging = isDeviceCharging()
        val sysLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val still = isCurrentlyStill(nowMs)
        val locked = isDeviceLocked()
        val canOverlays = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)
        val fullScreenAllowed = canUseFullScreenIntent(this)
        val secsSinceMotion = if (hasAccelSample && lastMotionMs > 0L) {
            ((nowMs - lastMotionMs).coerceAtLeast(0L) / 1000L).toInt()
        } else {
            null
        }
        val reason = resolveAutoDockBlockReason(
            isServiceRunning = foregroundStarted,
            autoDockEnabled = cachedAutoDockEnabled && cachedSetupCompleted,
            skippedAutoDock = cachedSkippedAutoDock,
            isCharging = charging,
            isNightstandActive = nightstandActiveFlag,
            isActivityVisible = isActivityVisible,
            isSystemLandscape = sysLandscape,
            isPhysicalLandscape = isPhysicalLandscape,
            hasAccelSample = hasAccelSample,
            isStill = still,
            isDeviceLocked = locked,
            canDrawOverlays = canOverlays,
            canUseFullScreenIntent = fullScreenAllowed,
            pendingSeconds = pendingSec
        )

        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = foregroundStarted,
            isCharging = charging,
            isLandscape = sysLandscape,
            isPhysicalLandscape = isPhysicalLandscape,
            isStill = still,
            isSensorListening = isSensorRegistered,
            hasAccelSample = hasAccelSample,
            secondsSinceLastMotion = secsSinceMotion,
            lastAccelDelta = lastAccelDelta,
            isDeviceLocked = locked,
            isInteractive = powerManager?.isInteractive ?: true,
            canDrawOverlays = canOverlays,
            canUseFullScreenIntent = fullScreenAllowed,
            isBatteryOptIgnored = isIgnoringBatteryOptimizations(this),
            surveillanceWindowRemainingSec = surveillanceRemainingSec,
            autoDockPendingSeconds = pendingSec,
            autoDockBlockReason = reason
        )
    }

    private fun recordEvent(msg: String) {
        val label = "${timeFmt.format(Date())} · $msg"
        _diagnostics.value = _diagnostics.value.copy(lastChargerEvent = label)
        AppDiagnosticLogger.logInfo("Activación", msg)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = getSystemService(NotificationManager::class.java)
                val persistentChannel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.dock_channel_name),
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                }
                nm.createNotificationChannel(persistentChannel)

                val wakeChannel = NotificationChannel(
                    WAKE_CHANNEL_ID,
                    getString(R.string.dock_wake_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(wakeChannel)
            }
        }
    }

    private fun buildForegroundNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_AUTO_DOCKED, true)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_buro_status)
            .setContentTitle(getString(R.string.dock_notification_title))
            .setContentText(getString(R.string.dock_notification_text))
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }
}
