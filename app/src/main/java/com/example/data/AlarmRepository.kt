package com.example.data

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.example.model.NextAlarmInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRepository(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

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
