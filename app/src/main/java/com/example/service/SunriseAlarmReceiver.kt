package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDiagnosticLogger

/**
 * Recibe la alarma programada para el amanecer LED gradual antes de la alarma del sistema.
 * Emite un broadcast interno hacia la sesión activa de Buró sin reproducir ruido ni encender
 * bruscamente la pantalla.
 */
class SunriseAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE_SUNRISE = "com.example.ACTION_FIRE_SUNRISE"
        const val ACTION_TRIGGER_SUNRISE_LED = "com.example.ACTION_TRIGGER_SUNRISE_LED"
        const val EXTRA_LEAD_MINUTES = "extra_lead_minutes"
        const val EXTRA_ALARM_TIME_MS = "extra_alarm_time_ms"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE_SUNRISE) return
        AppDiagnosticLogger.init(context.applicationContext)
        val leadMinutes = intent.getIntExtra(EXTRA_LEAD_MINUTES, 10)
        AppDiagnosticLogger.logInfo("Amanecer", "Disparador de amanecer recibido ($leadMinutes min antes de alarma).")
        val notifyIntent = Intent(ACTION_TRIGGER_SUNRISE_LED).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_LEAD_MINUTES, leadMinutes)
        }
        runCatching { context.sendBroadcast(notifyIntent) }
    }
}
