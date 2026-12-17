package com.example.service

import android.Manifest
import android.app.AlarmManager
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DockMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "buro_dock_monitor"
        const val NOTIFICATION_ID = 701
        const val EXTRA_AUTO_DOCKED = "extra_auto_docked"
        const val ACTION_CLOSE_BURO = "com.example.ACTION_CLOSE_BURO"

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
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var wasCharging = false
    private var lastAutoLaunched = false
    private var foregroundStarted = false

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
                Intent.ACTION_CONFIGURATION_CHANGED -> evaluateDockState()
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
        _diagnostics.value = _diagnostics.value.copy(isServiceRunning = false)
        runCatching { unregisterReceiver(dockReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun recordEvent(msg: String) {
        val label = "${timeFmt.format(Date())} · $msg"
        _diagnostics.value = _diagnostics.value.copy(lastChargerEvent = label)
        AppDiagnosticLogger.logInfo("Activación", msg)
    }

    private fun evaluateDockState() {
        val isCharging = isDeviceCharging()
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        _diagnostics.value = _diagnostics.value.copy(
            isServiceRunning = foregroundStarted,
            isCharging = isCharging,
            isLandscape = isLandscape
        )

        scope.launch {
            val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
                ?: return@launch
            if (!settings.isSetupCompleted || !settings.autoDockEnabled) {
                wasCharging = isCharging
                return@launch
            }

            if (isCharging && isLandscape && !lastAutoLaunched) {
                lastAutoLaunched = true
                val canLaunchFromBg = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    Settings.canDrawOverlays(this@DockMonitorService)

                if (canLaunchFromBg) {
                    val launchIntent = Intent(this@DockMonitorService, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        )
                        putExtra(EXTRA_AUTO_DOCKED, true)
                    }
                    runCatching { startActivity(launchIntent) }
                        .onFailure { err ->
                            AppDiagnosticLogger.logError(
                                "Activación automática",
                                "No se pudo abrir Buró automáticamente",
                                err
                            )
                        }
                } else {
                    AppDiagnosticLogger.logInfo(
                        "Activación automática",
                        "Cargando en horizontal, pero falta permiso 'Mostrar sobre otras apps'."
                    )
                }
            } else if (!isCharging && wasCharging) {
                lastAutoLaunched = false
                runCatching {
                    sendBroadcast(Intent(ACTION_CLOSE_BURO).setPackage(packageName))
                }
            } else if (!isCharging || !isLandscape) {
                lastAutoLaunched = false
            }

            wasCharging = isCharging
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
        val openIntent = Intent(this, MainActivity::class.java)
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
