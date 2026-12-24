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

        private const val SURVEILLANCE_WINDOW_MS = 60_000L
        private const val SURVEILLANCE_TICK_MS = 400L
        private const val STILLNESS_REQUIRED_MS = 2_400L
        private const val REQUIRED_CALM_TICKS = 4
        private const val FULLSCREEN_FALLBACK_DELAY_MS = 1_500L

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

        fun setNightstandActive(context: Context, active: Boolean) {
            if (active) {
                cancelFullScreenWakeNotification(context)
            }
            if (nightstandActiveFlag == active) return
            nightstandActiveFlag = active
            if (canStartForegroundService(context) && _diagnostics.value.isServiceRunning) {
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
    private var lastMotionMs = 0L

    private var surveillanceWindowUntilMs = 0L
    private var calmReadyTicks = 0
    private var launchedInCurrentWindow = false
    private var surveillanceJob: Job? = null
    private var fullScreenFallbackJob: Job? = null

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (nightstandActiveFlag || isActivityVisible) return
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
                lastMotionMs = nowMs
            } else {
                val delta = abs(ax - lastAccelX) + abs(ay - lastAccelY) + abs(az - lastAccelZ)
                if (delta > 1.15f) {
                    lastMotionMs = nowMs
                }
                lastAccelX = ax
                lastAccelY = ay
                lastAccelZ = az
            }

            val x = abs(ax)
            val y = abs(ay)
            // Teléfono en horizontal de lado (sobre base o recostado)
            val nextPhysicalLandscape = x > 3.8f && x > y * 1.25f
            if (nextPhysicalLandscape != isPhysicalLandscape) {
                isPhysicalLandscape = nextPhysicalLandscape
                if (nextPhysicalLandscape && isDeviceCharging()) {
                    armSurveillanceWindow("Postura horizontal detectada cargando")
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val dockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    recordEvent("Cargador conectado")
                    onChargerOrScreenEvent(rearmReason = "Cargador conectado")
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
                        onChargerOrScreenEvent(rearmReason = "Inicio de carga")
                    } else if (!chargingNow && wasCharging) {
                        handleUnplugged()
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (isDeviceCharging() && !nightstandActiveFlag && !isActivityVisible) {
                        onChargerOrScreenEvent(rearmReason = "Pantalla encendida cargando")
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    if (isDeviceCharging() && !nightstandActiveFlag && !isActivityVisible) {
                        onChargerOrScreenEvent(rearmReason = "Pantalla apagada cargando")
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    if (isDeviceCharging() && !nightstandActiveFlag && !isActivityVisible) {
                        recordEvent("Teléfono desbloqueado cargando; evaluando apertura automática")
                        onChargerOrScreenEvent(rearmReason = "Desbloqueado cargando")
                    } else {
                        publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
                    }
                }
                Intent.ACTION_CONFIGURATION_CHANGED -> {
                    publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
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

        if (wasCharging && !nightstandActiveFlag && !isActivityVisible) {
            onChargerOrScreenEvent(rearmReason = "Servicio iniciado mientras carga")
        } else {
            publishSnapshot(surveillanceRemainingSec = null)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundStarted) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_NIGHTSTAND_STATE) {
            nightstandActiveFlag = intent.getBooleanExtra(EXTRA_NIGHTSTAND_ACTIVE, false)
            if (nightstandActiveFlag) {
                cancelFullScreenWakeNotification(this)
                stopSurveillance(reason = null)
            } else if (isDeviceCharging() && !isActivityVisible) {
                onChargerOrScreenEvent(rearmReason = "Salida de modo buró cargando")
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateSystemOrientation(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
        if (foregroundStarted && !nightstandActiveFlag && !isActivityVisible) {
            publishSnapshot(surveillanceRemainingSec = remainingWindowSec())
        }
    }

    override fun onDestroy() {
        stopSurveillance(reason = null)
        fullScreenFallbackJob?.cancel()
        cancelFullScreenWakeNotification(this)
        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = false,
            surveillanceWindowRemainingSec = null,
            autoDockPendingSeconds = null
        )
        runCatching { unregisterReceiver(dockReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onChargerOrScreenEvent(rearmReason: String) {
        scope.launch {
            val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull() ?: return@launch
            val charging = isDeviceCharging()
            wasCharging = charging
            if (!charging || nightstandActiveFlag || isActivityVisible ||
                !settings.isSetupCompleted || !settings.autoDockEnabled || settings.skippedAutoDock
            ) {
                stopSurveillance(reason = null)
                return@launch
            }
            armSurveillanceWindow(rearmReason)
        }
    }

    private fun handleUnplugged() {
        wasCharging = false
        stopSurveillance(reason = null)
        fullScreenFallbackJob?.cancel()
        cancelFullScreenWakeNotification(this)
        runCatching {
            sendBroadcast(Intent(ACTION_CLOSE_BURO).setPackage(packageName))
        }
        publishSnapshot(surveillanceRemainingSec = null)
    }

    private fun armSurveillanceWindow(reason: String) {
        if (nightstandActiveFlag || isActivityVisible) return
        val nowMs = SystemClock.elapsedRealtime()
        surveillanceWindowUntilMs = nowMs + SURVEILLANCE_WINDOW_MS
        calmReadyTicks = 0
        launchedInCurrentWindow = false
        registerAccelerometerIfNeeded()
        acquireSurveillanceWakeLock()
        recordEvent("Vigilancia 60s: $reason")
        startSurveillanceLoopIfNeeded()
    }

    private fun startSurveillanceLoopIfNeeded() {
        if (surveillanceJob?.isActive == true) return
        surveillanceJob = scope.launch {
            try {
                while (isActive) {
                    val nowMs = SystemClock.elapsedRealtime()
                    if (nightstandActiveFlag || isActivityVisible) {
                        stopSurveillance(reason = null)
                        break
                    }
                    val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
                    if (settings == null || !settings.isSetupCompleted || !settings.autoDockEnabled || settings.skippedAutoDock) {
                        stopSurveillance(reason = null)
                        break
                    }
                    val charging = isDeviceCharging()
                    wasCharging = charging
                    if (!charging) {
                        stopSurveillance(reason = null)
                        break
                    }

                    val remainingMs = surveillanceWindowUntilMs - nowMs
                    if (remainingMs <= 0L) {
                        recordEvent("Ventana de 60s agotada sin reposo horizontal")
                        stopSurveillance(reason = null)
                        break
                    }

                    val still = isCurrentlyStill(nowMs)
                    val horizontal = isCurrentlyHorizontal()
                    val lockedNow = isDeviceLocked()

                    // En 0.1.24: apertura automática habilitada tanto bloqueado como desbloqueado.
                    // El bloqueo de pantalla ya no impide el disparo cuando está cargando, en reposo y horizontal.
                    if (horizontal && charging && still && !launchedInCurrentWindow) {
                        calmReadyTicks++
                        val pendingSecs = (((REQUIRED_CALM_TICKS - calmReadyTicks).coerceAtLeast(0) * SURVEILLANCE_TICK_MS) / 1000L).toInt()
                        publishSnapshot(
                            surveillanceRemainingSec = ((remainingMs + 999L) / 1000L).toInt(),
                            pendingSec = pendingSecs
                        )
                        if (calmReadyTicks >= REQUIRED_CALM_TICKS) {
                            launchedInCurrentWindow = true
                            triggerNightstandLaunch(wasLocked = lockedNow)
                            stopSurveillance(reason = null)
                            break
                        }
                    } else {
                        calmReadyTicks = 0
                        publishSnapshot(
                            surveillanceRemainingSec = ((remainingMs + 999L) / 1000L).toInt(),
                            pendingSec = null
                        )
                    }

                    delay(SURVEILLANCE_TICK_MS)
                }
            } finally {
                surveillanceJob = null
            }
        }
    }

    private fun stopSurveillance(reason: String?) {
        surveillanceJob?.cancel()
        surveillanceJob = null
        surveillanceWindowUntilMs = 0L
        calmReadyTicks = 0
        unregisterAccelerometer()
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
            hasAccelSample = false
            isSensorRegistered = sm.registerListener(accelListener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterAccelerometer() {
        if (isSensorRegistered) {
            runCatching { sensorManager?.unregisterListener(accelListener) }
            isSensorRegistered = false
            isPhysicalLandscape = false
            hasAccelSample = false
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
        return hasAccelSample && (nowMs - lastMotionMs) >= STILLNESS_REQUIRED_MS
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
        val canOverlays = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)
        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = foregroundStarted,
            isCharging = isDeviceCharging(),
            isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            isPhysicalLandscape = isPhysicalLandscape,
            isStill = isCurrentlyStill(),
            isDeviceLocked = isDeviceLocked(),
            isInteractive = powerManager?.isInteractive ?: true,
            canDrawOverlays = canOverlays,
            canUseFullScreenIntent = canUseFullScreenIntent(this),
            isBatteryOptIgnored = isIgnoringBatteryOptimizations(this),
            surveillanceWindowRemainingSec = surveillanceRemainingSec,
            autoDockPendingSeconds = pendingSec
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
