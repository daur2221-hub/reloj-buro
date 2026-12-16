package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Servicio ligero que vigila el estado de carga y orientación horizontal
 * para abrir Buró automáticamente al colocar el OPPO Reno7 en el buró
 * y cerrarlo al desconectar el cargador.
 */
class DockMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "buro_dock_monitor"
        const val NOTIFICATION_ID = 701
        const val EXTRA_AUTO_DOCKED = "extra_auto_docked"
        const val ACTION_CLOSE_BURO = "com.example.ACTION_CLOSE_BURO"

        fun start(context: Context) {
            val intent = Intent(context, DockMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DockMonitorService::class.java))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settingsRepository: SettingsRepository

    private var wasCharging = false
    private var lastAutoLaunched = false

    private val dockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED,
                Intent.ACTION_BATTERY_CHANGED,
                Intent.ACTION_CONFIGURATION_CHANGED -> evaluateDockState()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dockReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(dockReceiver, filter)
        }
        evaluateDockState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        evaluateDockState()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        evaluateDockState()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(dockReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun evaluateDockState() {
        val isCharging = isDeviceCharging()
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            if (!settings.isSetupCompleted || !settings.autoDockEnabled) {
                wasCharging = isCharging
                return@launch
            }

            if (isCharging && isLandscape && !lastAutoLaunched) {
                lastAutoLaunched = true
                val launchIntent = Intent(this@DockMonitorService, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                    putExtra(EXTRA_AUTO_DOCKED, true)
                }
                runCatching { startActivity(launchIntent) }
            } else if (!isCharging && wasCharging) {
                lastAutoLaunched = false
                sendBroadcast(Intent(ACTION_CLOSE_BURO).setPackage(packageName))
            } else if (!isCharging || !isLandscape) {
                lastAutoLaunched = false
            }

            wasCharging = isCharging
        }
    }

    private fun isDeviceCharging(): Boolean {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return false
        val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        return plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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
