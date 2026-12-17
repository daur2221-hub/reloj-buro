package com.example.data

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registra errores de subsistemas (BLE, música, luz, clima, alarma, activación, OTA)
 * y captura cualquier crash no controlado en almacenamiento síncrono para mostrarlo
 * en la pantalla de Configuración al reabrir la app.
 */
object AppDiagnosticLogger {
    private const val PREFS_NAME = "buro_diagnostic_logs"
    private const val KEY_LOGS = "logs_text"
    private const val KEY_LAST_CRASH = "last_crash"
    private const val MAX_LINES = 60

    private val lock = Any()
    private val timeFmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())

    private val _entries = MutableStateFlow<List<String>>(emptyList())
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    private val _lastCrash = MutableStateFlow<String?>(null)
    val lastCrash: StateFlow<String?> = _lastCrash.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var crashHandlerInstalled = false

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        reloadFromDisk(ctx)
        installUncaughtCrashHandler(ctx)
    }

    private fun installUncaughtCrashHandler(ctx: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val stamp = timeFmt.format(Date())
                val stack = Log.getStackTraceString(throwable).take(2500)
                val summary = "[$stamp] CRASH v${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) en ${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}\n$stack"
                val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val existing = prefs.getString(KEY_LOGS, "").orEmpty()
                val lines = (existing.lines().filter { it.isNotBlank() } +
                    "[$stamp] CRASH: ${throwable.javaClass.simpleName}: ${throwable.message}")
                    .takeLast(MAX_LINES)
                prefs.edit()
                    .putString(KEY_LAST_CRASH, summary)
                    .putString(KEY_LOGS, lines.joinToString("\n"))
                    .commit()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun logInfo(subsystem: String, message: String) {
        appendLine("[$subsystem] $message")
    }

    fun logError(subsystem: String, message: String, throwable: Throwable? = null) {
        val detail = throwable?.let { " (${it.javaClass.simpleName}: ${it.message})" }.orEmpty()
        appendLine("ERROR [$subsystem] $message$detail")
    }

    fun clear() {
        val ctx = appContext ?: return
        synchronized(lock) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LOGS)
                .remove(KEY_LAST_CRASH)
                .apply()
            _entries.value = emptyList()
            _lastCrash.value = null
        }
    }

    private fun appendLine(line: String) {
        val ctx = appContext ?: return
        val stamp = timeFmt.format(Date())
        val formatted = "$stamp · $line"
        synchronized(lock) {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_LOGS, "").orEmpty()
            val updated = (existing.lines().filter { it.isNotBlank() } + formatted).takeLast(MAX_LINES)
            prefs.edit().putString(KEY_LOGS, updated.joinToString("\n")).apply()
            _entries.value = updated
        }
    }

    private fun reloadFromDisk(ctx: Context) {
        synchronized(lock) {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_LOGS, "").orEmpty()
            _entries.value = raw.lines().filter { it.isNotBlank() }
            _lastCrash.value = prefs.getString(KEY_LAST_CRASH, null)
        }
    }
}
