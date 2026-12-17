package com.example.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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

    private var responseSpeed: LightResponseSpeed = LightResponseSpeed.STANDARD
    private var sleepTimeoutMinutes: Int = 2
    private var smoothedLux: Float? = null

    private var pendingTargetMode: AmbientLightMode? = null
    private var pendingTransitionJob: Job? = null
    private var sleepCountdownJob: Job? = null
    private var isStarted = false

    fun updatePreferences(speed: LightResponseSpeed, sleepMinutes: Int) {
        responseSpeed = speed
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
        sleepCountdownJob?.cancel()
    }

    fun registerUserInteraction() {
        when (_ambientMode.value) {
            AmbientLightMode.SLEEP -> {
                _ambientMode.value = AmbientLightMode.NIGHT
                restartSleepTimer()
            }
            AmbientLightMode.NIGHT -> {
                restartSleepTimer()
            }
            AmbientLightMode.NORMAL -> Unit
        }
    }

    fun wakeFromSleep(): Boolean {
        if (_ambientMode.value == AmbientLightMode.SLEEP) {
            _ambientMode.value = AmbientLightMode.NIGHT
            restartSleepTimer()
            return true
        }
        return false
    }

    fun wakeOnAlarm() {
        sleepCountdownJob?.cancel()
        if (_ambientMode.value == AmbientLightMode.SLEEP) {
            val lux = smoothedLux
            val target = if (lux != null && lux >= responseSpeed.exitNightLux) {
                AmbientLightMode.NORMAL
            } else {
                AmbientLightMode.NIGHT
            }
            _ambientMode.value = target
            if (target == AmbientLightMode.NIGHT) {
                restartSleepTimer()
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val rawLux = event?.values?.firstOrNull() ?: return
        val prev = smoothedLux
        val nextSmoothed = if (prev == null) rawLux else (prev * 0.65f + rawLux * 0.35f)
        smoothedLux = nextSmoothed
        _currentLux.value = nextSmoothed

        val current = _ambientMode.value
        when {
            // Room lights turned on -> return to Normal (with hysteresis + debounce)
            (current == AmbientLightMode.NIGHT || current == AmbientLightMode.SLEEP) &&
                nextSmoothed >= responseSpeed.exitNightLux -> {
                scheduleModeTransition(AmbientLightMode.NORMAL)
            }
            // Room lights turned off -> enter Night (with hysteresis + debounce)
            current == AmbientLightMode.NORMAL &&
                nextSmoothed <= responseSpeed.enterNightLux -> {
                scheduleModeTransition(AmbientLightMode.NIGHT)
            }
            // Fluctuation returned inside hysteresis deadband -> cancel pending switch
            else -> {
                if (pendingTargetMode == AmbientLightMode.NORMAL && nextSmoothed < responseSpeed.exitNightLux) {
                    cancelPendingTransition()
                } else if (pendingTargetMode == AmbientLightMode.NIGHT && nextSmoothed > responseSpeed.enterNightLux) {
                    cancelPendingTransition()
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun scheduleModeTransition(target: AmbientLightMode) {
        if (pendingTargetMode == target && pendingTransitionJob?.isActive == true) return
        pendingTransitionJob?.cancel()
        pendingTargetMode = target
        pendingTransitionJob = scope.launch {
            delay(responseSpeed.confirmDelayMs)
            pendingTargetMode = null
            applyAmbientMode(target)
        }
    }

    private fun cancelPendingTransition() {
        pendingTargetMode = null
        pendingTransitionJob?.cancel()
        pendingTransitionJob = null
    }

    private fun applyAmbientMode(target: AmbientLightMode) {
        _ambientMode.value = target
        when (target) {
            AmbientLightMode.NORMAL -> {
                sleepCountdownJob?.cancel()
            }
            AmbientLightMode.NIGHT -> {
                restartSleepTimer()
            }
            AmbientLightMode.SLEEP -> {
                sleepCountdownJob?.cancel()
            }
        }
    }

    private fun restartSleepTimer() {
        sleepCountdownJob?.cancel()
        sleepCountdownJob = scope.launch {
            delay(sleepTimeoutMinutes * 60_000L)
            if (_ambientMode.value == AmbientLightMode.NIGHT) {
                _ambientMode.value = AmbientLightMode.SLEEP
            }
        }
    }
}
