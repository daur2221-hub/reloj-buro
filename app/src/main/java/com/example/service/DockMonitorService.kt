package com.example.service

import android.Manifest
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
        const val NOTIFICATION_ID = 701
        const val EXTRA_AUTO_DOCKED = "extra_auto_docked"
        const val ACTION_CLOSE_BURO = "com.example.ACTION_CLOSE_BURO"
        private const val AUTO_DOCK_HOLD_SECONDS = 15

        private val _diagnostics = MutableStateFlow(DockDiagnosticsState())
        val diagnostics: StateFlow<DockDiagnosticsState> = _diagnostics.asStateFlow()

        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
            return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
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
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var wasCharging = false
    private var lastAutoLaunched = false
    private var foregroundStarted = false
    private var isSensorRegistered = false
    private var isPhysicalLandscape = false

    private var pendingLaunchJob: Job? = null
    private var watchdogJob: Job? = null

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ACCELEROMETER || event.values.size < 3) return
            val x = abs(event.values[0])
            val y = abs(event.values[1])
            // Horizontal stand or sideways: lateral gravity clearly exceeds vertical gravity
            val nextPhysicalLandscape = x > 4.2f && x > y * 1.25f
            if (nextPhysicalLandscape != isPhysicalLandscape) {
                isPhysicalLandscape = nextPhysicalLandscape
                evaluateDockState()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val dockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    recordEvent("Cargador conectado")
                    evaluateDockState()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    recordEvent("Cargador desconectado")
                    evaluateDockState()
                }
                Intent.ACTION_BATTERY_CHANGED,
                Intent.ACTION_CONFIGURATION_CHANGED,
                Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> evaluateDockState()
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
        createChannel()

        val startedOk = runCatching {
            val notification = buildNotification()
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

        startWatchdog()
        evaluateDockState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foregroundStarted) {
            stopSelf()
            return START_NOT_STICKY
        }
        evaluateDockState()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (foregroundStarted) evaluateDockState()
    }

    override fun onDestroy() {
        pendingLaunchJob?.cancel()
        watchdogJob?.cancel()
        unregisterAccelerometer()
        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = false,
            autoDockPendingSeconds = null
        )
        runCatching { unregisterReceiver(dockReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive) {
                delay(3_000L)
                evaluateDockState()
            }
        }
    }

    private fun updateSensorRegistration(shouldMonitor: Boolean) {
        val sm = sensorManager ?: return
        val accel = accelerometer ?: return
        if (shouldMonitor && !isSensorRegistered) {
            isSensorRegistered = sm.registerListener(accelListener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        } else if (!shouldMonitor && isSensorRegistered) {
            unregisterAccelerometer()
        }
    }

    private fun unregisterAccelerometer() {
        if (isSensorRegistered) {
            runCatching { sensorManager?.unregisterListener(accelListener) }
            isSensorRegistered = false
            isPhysicalLandscape = false
        }
    }

    private fun recordEvent(msg: String) {
        val label = "${timeFmt.format(Date())} · $msg"
        _diagnostics.value = _diagnostics.value.copy(lastChargerEvent = label)
        AppDiagnosticLogger.logInfo("Activación", msg)
    }

    private fun evaluateDockState() {
        val isCharging = isDeviceCharging()
        updateSensorRegistration(shouldMonitor = isCharging)

        val isSystemLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val isHorizontal = isSystemLandscape || isPhysicalLandscape
        val isLocked = isDeviceLocked()

        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = foregroundStarted,
            isCharging = isCharging,
            isLandscape = isSystemLandscape,
            isPhysicalLandscape = isPhysicalLandscape,
            isDeviceLocked = isLocked
        )

        scope.launch {
            val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
                ?: return@launch
            if (!settings.isSetupCompleted || !settings.autoDockEnabled || settings.skippedAutoDock) {
                cancelPendingAutoDock()
                wasCharging = isCharging
                return@launch
            }

            if (isCharging && isHorizontal) {
                if (!lastAutoLaunched && pendingLaunchJob == null) {
                    startAutoDockCountdown()
                }
            } else {
                cancelPendingAutoDock()
                if (!isCharging && wasCharging) {
                    lastAutoLaunched = false
                    runCatching {
                        sendBroadcast(Intent(ACTION_CLOSE_BURO).setPackage(packageName))
                    }
                } else if (!isCharging || !isHorizontal) {
                    lastAutoLaunched = false
                }
            }

            wasCharging = isCharging
        }
    }

    private fun startAutoDockCountdown() {
        pendingLaunchJob?.cancel()
        recordEvent("Cargando en horizontal · confirmando en ${AUTO_DOCK_HOLD_SECONDS}s")
        pendingLaunchJob = scope.launch {
            for (sec in AUTO_DOCK_HOLD_SECONDS downTo 1) {
                _diagnostics.value = _diagnostics.value.copy(autoDockPendingSeconds = sec)
                delay(1_000L)
                val stillCharging = isDeviceCharging()
                val stillHorizontal =
                    (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) || isPhysicalLandscape
                if (!stillCharging || !stillHorizontal) {
                    _diagnostics.value = _diagnostics.value.copy(autoDockPendingSeconds = null)
                    pendingLaunchJob = null
                    return@launch
                }
            }

            _diagnostics.value = _diagnostics.value.copy(autoDockPendingSeconds = null)
            pendingLaunchJob = null
            lastAutoLaunched = true
            launchNightstandDirect()
        }
    }

    private fun cancelPendingAutoDock() {
        if (pendingLaunchJob != null) {
            pendingLaunchJob?.cancel()
            pendingLaunchJob = null
            _diagnostics.value = _diagnostics.value.copy(autoDockPendingSeconds = null)
        }
    }

    private fun launchNightstandDirect() {
        val canLaunchFromBg = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            Settings.canDrawOverlays(this)

        if (!canLaunchFromBg) {
            recordEvent("Falta permiso 'Mostrar sobre otras apps' para abrir solo")
            return
        }

        wakeScreenBrieflyIfOff()
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(EXTRA_AUTO_DOCKED, true)
        }
        runCatching {
            startActivity(launchIntent)
            recordEvent("Abierto automáticamente en modo reloj")
        }.onFailure { err ->
            lastAutoLaunched = false
            AppDiagnosticLogger.logError(
                "Activación automática",
                "No se pudo abrir Buró automáticamente",
                err
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBrieflyIfOff() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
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

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.dock_channel_name),
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(): Notification {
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
