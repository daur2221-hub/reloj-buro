package com.example.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import com.example.model.NextAlarmInfo
import com.example.service.SunriseAlarmReceiver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRepository(private val context: Context) {

    companion object {
        private const val SUNRISE_REQ_CODE = 711
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    private var lastScheduledTriggerMs: Long? = null

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return runCatching { alarmManager?.canScheduleExactAlarms() ?: false }.getOrDefault(false)
    }

    fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
                .onFailure { err ->
                    AppDiagnosticLogger.logError("Alarma", "No se pudo abrir permiso de alarmas exactas", err)
                }
        }
    }

    fun readNextAlarm(): NextAlarmInfo {
        return runCatching {
            val next = alarmManager?.nextAlarmClock ?: return NextAlarmInfo(isEnabled = false)
            val triggerMs = next.triggerTime
            val nowMs = System.currentTimeMillis()
            val diffMs = (triggerMs - nowMs).coerceAtLeast(0L)

            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            val formatted = timeFormat.format(Date(triggerMs))

            val totalMinutes = (diffMs / 60_000L).toInt()
            val hours = totalMinutes / 60
            val mins = totalMinutes % 60
            val remaining = when {
                hours >= 24 -> {
                    val days = hours / 24
                    val remHours = hours % 24
                    if (remHours > 0) "en ${days} d ${remHours} h" else "en ${days} d"
                }
                hours > 0 -> "en $hours h $mins min"
                mins > 0 -> "en $mins min"
                else -> "en < 1 min"
            }

            NextAlarmInfo(
                triggerTimeMillis = triggerMs,
                formattedTime = formatted,
                remainingText = remaining,
                isEnabled = true
            )
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Alarma", "Error leyendo próxima alarma", err)
        }.getOrElse { NextAlarmInfo(isEnabled = false) }
    }

    fun syncSunriseSchedule(enabled: Boolean, leadMinutes: Int) {
        val mgr = alarmManager ?: return
        if (!enabled) {
            cancelSunriseAlarm()
            return
        }
        val next = runCatching { mgr.nextAlarmClock }.getOrNull()
        if (next == null) {
            cancelSunriseAlarm()
            return
        }

        val nowMs = System.currentTimeMillis()
        val effectiveLeadMin = leadMinutes.coerceIn(0, 20).let { if (it == 0) 1 else it }
        val leadMs = effectiveLeadMin * 60_000L
        val targetSunriseMs = (next.triggerTime - leadMs).coerceAtLeast(nowMs + 2_000L)
        if (lastScheduledTriggerMs == targetSunriseMs) return

        val intent = Intent(context, SunriseAlarmReceiver::class.java).apply {
            action = SunriseAlarmReceiver.ACTION_FIRE_SUNRISE
            putExtra(SunriseAlarmReceiver.EXTRA_LEAD_MINUTES, leadMinutes)
            putExtra(SunriseAlarmReceiver.EXTRA_ALARM_TIME_MS, next.triggerTime)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            SUNRISE_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            if (canScheduleExactAlarms()) {
                mgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetSunriseMs, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetSunriseMs, pi)
            } else {
                mgr.set(AlarmManager.RTC_WAKEUP, targetSunriseMs, pi)
            }
            lastScheduledTriggerMs = targetSunriseMs
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(targetSunriseMs))
            val modeTag = if (canScheduleExactAlarms()) "exacta" else "aproximada"
            AppDiagnosticLogger.logInfo("Amanecer", "Programado amanecer LED ($modeTag) a las $fmt.")
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Amanecer", "No se pudo programar alarma de amanecer", err)
        }
    }

    fun cancelSunriseAlarm() {
        val mgr = alarmManager ?: return
        lastScheduledTriggerMs = null
        val intent = Intent(context, SunriseAlarmReceiver::class.java).apply {
            action = SunriseAlarmReceiver.ACTION_FIRE_SUNRISE
        }
        val pi = PendingIntent.getBroadcast(
            context,
            SUNRISE_REQ_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { mgr.cancel(pi) }
    }

    fun isAlarmTriggeringNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        return runCatching {
            val next = alarmManager?.nextAlarmClock ?: return false
            val delta = nowMs - next.triggerTime
            delta in -2_000L..60_000L
        }.getOrDefault(false)
    }

    fun openSystemClockApp(): Boolean {
        val showIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val startedShow = runCatching {
            if (showIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(showIntent)
                true
            } else false
        }.getOrDefault(false)
        if (startedShow) return true

        val setIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            if (setIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(setIntent)
                true
            } else false
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Alarma", "No se pudo abrir la app de Reloj", err)
        }.getOrDefault(false)
    }
}
