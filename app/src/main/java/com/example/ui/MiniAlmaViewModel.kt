package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AmbientLightMode
import com.example.model.WeatherCondition
import com.example.ui.components.MiniAlmaRiveContract
import com.example.ui.components.MiniAlmaStateMode
import com.example.ui.components.MiniAlmaUiState
import com.example.ui.components.MiniAlmaWeatherMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Mapeo directo de condiciones climáticas de la app a `weather_mode` (0..2).
 */
fun resolveMiniAlmaWeatherMode(
    condition: WeatherCondition,
    minuteOfDay: Int
): MiniAlmaWeatherMode = when (condition) {
    WeatherCondition.RAIN, WeatherCondition.STORM -> MiniAlmaWeatherMode.LLUVIA
    WeatherCondition.CLEAR_DAY -> MiniAlmaWeatherMode.DIA
    WeatherCondition.PARTLY_CLOUDY -> {
        if (minuteOfDay in 360..1139) MiniAlmaWeatherMode.DIA else MiniAlmaWeatherMode.NEUTRO
    }
    WeatherCondition.CLOUDY, WeatherCondition.CLEAR_NIGHT -> MiniAlmaWeatherMode.NEUTRO
}

/**
 * Resuelve el estado base (`state_mode` 0..3) para condiciones sin secuencia activa de despertar.
 */
fun resolveMiniAlmaBaseState(
    ambientMode: AmbientLightMode,
    isMusicPlaying: Boolean,
    isAlarmWaking: Boolean
): MiniAlmaStateMode = when {
    isAlarmWaking -> MiniAlmaStateMode.DESPERTANDO
    ambientMode == AmbientLightMode.NIGHT || ambientMode == AmbientLightMode.SLEEP -> MiniAlmaStateMode.DORMIDA
    isMusicPlaying -> MiniAlmaStateMode.BAILANDO_DISCO
    else -> MiniAlmaStateMode.REPOSO
}

/**
 * ViewModel dedicado a coordinar el contrato Rive de Mini Alma sin acoplar lógica
 * de estados ni triggers al árbol de Composables.
 */
class MiniAlmaViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(MiniAlmaUiState())
    val uiState: StateFlow<MiniAlmaUiState> = _uiState.asStateFlow()

    private var wakeReturnJob: Job? = null
    private var lastAlarmWaking: Boolean = false
    private var lastMusicPlaying: Boolean = false

    fun syncFromAppEvents(
        ambientMode: AmbientLightMode,
        isMusicPlaying: Boolean,
        isAlarmWaking: Boolean,
        weatherCondition: WeatherCondition,
        minuteOfDay: Int
    ) {
        val nextWeather = resolveMiniAlmaWeatherMode(weatherCondition, minuteOfDay)
        val current = _uiState.value

        // Prioridad 1: transición dormida (2) -> wake_trigger -> despertando (3) -> reposo (0)
        if (isAlarmWaking && !lastAlarmWaking) {
            lastAlarmWaking = true
            lastMusicPlaying = isMusicPlaying
            _uiState.update { state ->
                state.copy(
                    stateMode = MiniAlmaStateMode.DESPERTANDO,
                    weatherMode = nextWeather,
                    wakeTriggerSeq = state.wakeTriggerSeq + 1
                )
            }
            scheduleWakeToIdle()
            return
        }

        if (!isAlarmWaking) {
            lastAlarmWaking = false
        }

        // Si sigue en curso la secuencia despertando por alarma activa, solo actualiza clima.
        if (wakeReturnJob?.isActive == true && isAlarmWaking) {
            if (current.weatherMode != nextWeather) {
                _uiState.update { it.copy(weatherMode = nextWeather) }
            }
            return
        }

        // Si terminó la alarma y sigue dormido el temporizador de retorno, deja que termine hacia reposo.
        if (wakeReturnJob?.isActive == true && current.stateMode == MiniAlmaStateMode.DESPERTANDO) {
            if (current.weatherMode != nextWeather) {
                _uiState.update { it.copy(weatherMode = nextWeather) }
            }
            return
        }

        val nextState = resolveMiniAlmaBaseState(
            ambientMode = ambientMode,
            isMusicPlaying = isMusicPlaying,
            isAlarmWaking = isAlarmWaking
        )

        val shouldFireDanceTrigger =
            nextState == MiniAlmaStateMode.BAILANDO_DISCO &&
                (!lastMusicPlaying || current.stateMode != MiniAlmaStateMode.BAILANDO_DISCO)

        lastMusicPlaying = isMusicPlaying

        if (current.stateMode != nextState ||
            current.weatherMode != nextWeather ||
            shouldFireDanceTrigger
        ) {
            _uiState.update { state ->
                state.copy(
                    stateMode = nextState,
                    weatherMode = nextWeather,
                    danceTriggerSeq = if (shouldFireDanceTrigger) state.danceTriggerSeq + 1 else state.danceTriggerSeq
                )
            }
        }
    }

    /**
     * Dispara explícitamente la secuencia de despertar (`dormida -> wake_trigger -> despertando -> reposo`).
     */
    fun triggerWakeSequence() {
        _uiState.update { state ->
            state.copy(
                stateMode = MiniAlmaStateMode.DESPERTANDO,
                wakeTriggerSeq = state.wakeTriggerSeq + 1
            )
        }
        scheduleWakeToIdle()
    }

    /**
     * Dispara explícitamente el trigger de baile (`dance_trigger -> bailando_disco`).
     */
    fun triggerDance() {
        wakeReturnJob?.cancel()
        _uiState.update { state ->
            state.copy(
                stateMode = MiniAlmaStateMode.BAILANDO_DISCO,
                danceTriggerSeq = state.danceTriggerSeq + 1
            )
        }
    }

    /**
     * Marca el estado de retorno a reposo una vez concluida la transición despertando (3).
     */
    fun completeWakeToIdle() {
        wakeReturnJob?.cancel()
        _uiState.update { state ->
            if (state.stateMode == MiniAlmaStateMode.DESPERTANDO) {
                state.copy(stateMode = MiniAlmaStateMode.REPOSO)
            } else {
                state
            }
        }
    }

    /**
     * Cambia el clima de manera directa y mutuamente excluyente (`weather_mode` 0..2).
     */
    fun setWeatherMode(mode: MiniAlmaWeatherMode) {
        _uiState.update { it.copy(weatherMode = mode) }
    }

    /**
     * Interruptor de rollback seguro: Rive solo se monta cuando `ready == true`.
     */
    fun setRiveReady(
        ready: Boolean,
        assetMissing: Boolean = false,
        errorReason: String? = null
    ) {
        val current = _uiState.value
        if (current.isRiveReady != ready ||
            current.isAssetMissing != assetMissing ||
            current.errorReason != errorReason
        ) {
            _uiState.update {
                it.copy(
                    isRiveReady = ready,
                    isAssetMissing = assetMissing,
                    errorReason = errorReason
                )
            }
        }
    }

    private fun scheduleWakeToIdle() {
        wakeReturnJob?.cancel()
        wakeReturnJob = viewModelScope.launch {
            delay(MiniAlmaRiveContract.WAKE_SEQUENCE_DURATION_MS)
            completeWakeToIdle()
        }
    }

    override fun onCleared() {
        wakeReturnJob?.cancel()
        super.onCleared()
    }
}
