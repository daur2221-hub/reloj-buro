package com.example.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.example.model.AmbientLightMode
import com.example.model.LightResponseSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Controlador del sensor de luz ambiental con:
 * - Promedio temporal móvil (ventana de 3 s) para filtrar sombras momentáneas.
 * - Bloqueo de caída a modo rojo mientras el usuario interactúa (y unos segundos después).
 * - Despertar temporal cómodo sin tinte rojo al tocar en modo Noche, regresando al rojo tras el tiempo configurado.
 * - Registro de lecturas significativas y cambios de modo en AppDiagnosticLogger.
 */
class AmbientLightController(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _hasLightSensor = MutableStateFlow(lightSensor != null)
    val hasLightSensor: StateFlow<Boolean> = _hasLightSensor.asStateFlow()

    private val _currentLux = MutableStateFlow<Float?>(null)
    val currentLux: StateFlow<Float?> = _currentLux.asStateFlow()

    private val _ambientMode = MutableStateFlow(AmbientLightMode.NORMAL)
    val ambientMode: StateFlow<AmbientLightMode> = _ambientMode.asStateFlow()

    private val _isTemporarilyBrightForInteraction = MutableStateFlow(false)
    val isTemporarilyBrightForInteraction: StateFlow<Boolean> =
        _isTemporarilyBrightForInteraction.asStateFlow()

    private var responseSpeed: LightResponseSpeed = LightResponseSpeed.STANDARD
    private var customEnterNightLux: Float? = null
    private var nightReturnDelaySec: Int = 15
    private var sleepTimeoutMinutes: Int = 2

    private val luxWindow = ArrayDeque<Pair<Long, Float>>()
    private var lastLoggedLuxTimeMs = 0L
    private var lastLoggedLuxValue: Float? = null
    private var lastInteractionElapsedMs = 0L

    private var pendingTargetMode: AmbientLightMode? = null
    private var pendingTransitionJob: Job? = null
    private var interactionBrightJob: Job? = null
    private var sleepCountdownJob: Job? = null
    private var isStarted = false

    fun effectiveEnterNightLux(): Float = customEnterNightLux ?: responseSpeed.enterNightLux

    fun effectiveExitNightLux(): Float {
        val enter = effectiveEnterNightLux()
        return maxOf(responseSpeed.exitNightLux, enter + 12f)
    }

    fun updatePreferences(
        speed: LightResponseSpeed,
        customNightLux: Float?,
        nightReturnSec: Int,
        sleepMinutes: Int
    ) {
        responseSpeed = speed
        customEnterNightLux = customNightLux
        nightReturnDelaySec = nightReturnSec.coerceIn(5, 120)
        sleepTimeoutMinutes = sleepMinutes.coerceIn(1, 10)
        if (_ambientMode.value == AmbientLightMode.NIGHT) {
            restartSleepTimer()
        }
    }

    fun start() {
        if (isStarted) return
        val sensor = lightSensor
        val mgr = sensorManager
        if (sensor == null || mgr == null) {
            AppDiagnosticLogger.logInfo("Sensor de luz", "Sensor de luz no disponible; modo Normal fijo.")
            return
        }
        runCatching {
            mgr.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            isStarted = true
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Sensor de luz", "Error iniciando sensor de luz", err)
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        runCatching { sensorManager?.unregisterListener(this) }
        pendingTransitionJob?.cancel()
        interactionBrightJob?.cancel()
        sleepCountdownJob?.cancel()
    }

    fun registerUserInteraction() {
        lastInteractionElapsedMs = SystemClock.elapsedRealtime()
        // If a shadow happened right while touching, cancel any pending transition into red night mode
        if (pendingTargetMode == AmbientLightMode.NIGHT) {
            cancelPendingTransition()
        }

        when (_ambientMode.value) {
            AmbientLightMode.SLEEP -> {
                setAmbientModeWithLog(AmbientLightMode.NIGHT, "Toque usuario desde Dormir")
                triggerTemporaryInteractionLift()
                restartSleepTimer()
            }
            AmbientLightMode.NIGHT -> {
                triggerTemporaryInteractionLift()
                restartSleepTimer()
            }
            AmbientLightMode.NORMAL -> Unit
        }
    }

    fun wakeFromSleep(): Boolean {
        if (_ambientMode.value == AmbientLightMode.SLEEP) {
            lastInteractionElapsedMs = SystemClock.elapsedRealtime()
            setAmbientModeWithLog(AmbientLightMode.NIGHT, "Primer toque despierta de Dormir")
            triggerTemporaryInteractionLift()
            restartSleepTimer()
            return true
        }
        return false
    }

    fun wakeOnAlarm() {
        sleepCountdownJob?.cancel()
        if (_ambientMode.value == AmbientLightMode.SLEEP) {
            val lux = _currentLux.value
            val target = if (lux != null && lux >= effectiveExitNightLux()) {
                AmbientLightMode.NORMAL
            } else {
                AmbientLightMode.NIGHT
            }
            setAmbientModeWithLog(target, "Alarma del sistema")
            if (target == AmbientLightMode.NIGHT) {
                _isTemporarilyBrightForInteraction.value = false
                restartSleepTimer()
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val rawLux = event?.values?.firstOrNull() ?: return
        val nowMs = SystemClock.elapsedRealtime()

        luxWindow.addLast(nowMs to rawLux)
        while (luxWindow.isNotEmpty() && nowMs - luxWindow.first().first > 3_000L) {
            luxWindow.removeFirst()
        }
        val avgLux = luxWindow.map { it.second }.average().toFloat()
        _currentLux.value = avgLux

        val prevLogged = lastLoggedLuxValue
        if (nowMs - lastLoggedLuxTimeMs >= 30_000L ||
            prevLogged == null ||
            kotlin.math.abs(avgLux - prevLogged) >= 12f
        ) {
            lastLoggedLuxTimeMs = nowMs
            lastLoggedLuxValue = avgLux
            AppDiagnosticLogger.logInfo(
                "Sensor lux",
                "Promedio=${"%.1f".format(avgLux)} lux (crudo=${"%.1f".format(rawLux)}) · umbral noche<=${effectiveEnterNightLux()} / salida>=${effectiveExitNightLux()}"
            )
        }

        val current = _ambientMode.value
        val enterNight = effectiveEnterNightLux()
        val exitNight = effectiveExitNightLux()
        val interactionFreezeMs = maxOf(nightReturnDelaySec * 1_000L, 6_000L)
        val inInteractionFreeze = (nowMs - lastInteractionElapsedMs) < interactionFreezeMs

        when {
            // Room lights turned on -> return to Normal (with hysteresis + sustained check)
            (current == AmbientLightMode.NIGHT || current == AmbientLightMode.SLEEP) &&
                avgLux >= exitNight -> {
                scheduleModeTransition(AmbientLightMode.NORMAL, avgLux)
            }
            // Room lights turned off -> enter Night ONLY when user is NOT actively interacting
            current == AmbientLightMode.NORMAL &&
                avgLux <= enterNight -> {
                if (!inInteractionFreeze) {
                    scheduleModeTransition(AmbientLightMode.NIGHT, avgLux)
                } else if (pendingTargetMode == AmbientLightMode.NIGHT) {
                    cancelPendingTransition()
                }
            }
            // Inside hysteresis deadband -> cancel pending switch
            else -> {
                if (pendingTargetMode == AmbientLightMode.NORMAL && avgLux < exitNight) {
                    cancelPendingTransition()
                } else if (pendingTargetMode == AmbientLightMode.NIGHT && avgLux > enterNight) {
                    cancelPendingTransition()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun triggerTemporaryInteractionLift() {
        _isTemporarilyBrightForInteraction.value = true
        interactionBrightJob?.cancel()
        interactionBrightJob = scope.launch {
            delay(nightReturnDelaySec * 1_000L)
            if (_ambientMode.value == AmbientLightMode.NIGHT) {
                _isTemporarilyBrightForInteraction.value = false
                AppDiagnosticLogger.logInfo(
                    "Sensor de luz",
                    "Sin interacción por ${nightReturnDelaySec}s -> vuelve a tinte rojo nocturno."
                )
            }
        }
    }

    private fun scheduleModeTransition(target: AmbientLightMode, triggerLux: Float) {
        if (pendingTargetMode == target && pendingTransitionJob?.isActive == true) return
        pendingTransitionJob?.cancel()
        pendingTargetMode = target
        pendingTransitionJob = scope.launch {
            delay(responseSpeed.confirmDelayMs)
            pendingTargetMode = null
            // Re-verify sustained average and interaction freeze right before applying
            val latestLux = _currentLux.value ?: triggerLux
            val nowMs = SystemClock.elapsedRealtime()
            val freezeMs = maxOf(nightReturnDelaySec * 1_000L, 6_000L)
            if (target == AmbientLightMode.NIGHT &&
                (latestLux > effectiveEnterNightLux() || (nowMs - lastInteractionElapsedMs) < freezeMs)
            ) {
                return@launch
            }
            if (target == AmbientLightMode.NORMAL && latestLux < effectiveExitNightLux()) {
                return@launch
            }
            applyAmbientMode(target, "Lux=${"%.1f".format(latestLux)}")
        }
    }

    private fun cancelPendingTransition() {
        pendingTargetMode = null
        pendingTransitionJob?.cancel()
        pendingTransitionJob = null
    }

    private fun applyAmbientMode(target: AmbientLightMode, reason: String) {
        setAmbientModeWithLog(target, reason)
        when (target) {
            AmbientLightMode.NORMAL -> {
                _isTemporarilyBrightForInteraction.value = false
                interactionBrightJob?.cancel()
                sleepCountdownJob?.cancel()
            }
            AmbientLightMode.NIGHT -> {
                _isTemporarilyBrightForInteraction.value = false
                restartSleepTimer()
            }
            AmbientLightMode.SLEEP -> {
                _isTemporarilyBrightForInteraction.value = false
                interactionBrightJob?.cancel()
                sleepCountdownJob?.cancel()
            }
        }
    }

    private fun restartSleepTimer() {
        sleepCountdownJob?.cancel()
        sleepCountdownJob = scope.launch {
            delay(sleepTimeoutMinutes * 60_000L)
            if (_ambientMode.value == AmbientLightMode.NIGHT) {
                _isTemporarilyBrightForInteraction.value = false
                setAmbientModeWithLog(AmbientLightMode.SLEEP, "Inactividad de ${sleepTimeoutMinutes}m")
            }
        }
    }

    private fun setAmbientModeWithLog(target: AmbientLightMode, reason: String) {
        val prev = _ambientMode.value
        if (prev != target) {
            _ambientMode.value = target
            AppDiagnosticLogger.logInfo("Modo luz", "$prev -> $target ($reason)")
        }
    }
}
