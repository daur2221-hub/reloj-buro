package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AmbientLightMode
import com.example.model.WeatherCondition
import com.example.ui.components.MiniAlmaQaOverride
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
 * Evita mostrar "Día despejado" fuera de horario diurno aunque el dato de clima siga en caché.
 */
fun resolveMiniAlmaWeatherMode(
    condition: WeatherCondition,
    minuteOfDay: Int
): MiniAlmaWeatherMode {
    val isDaylightHour = minuteOfDay in 360..1169
    return when (condition) {
        WeatherCondition.RAIN, WeatherCondition.STORM -> MiniAlmaWeatherMode.LLUVIA
        WeatherCondition.CLEAR_DAY -> if (isDaylightHour) MiniAlmaWeatherMode.DIA else MiniAlmaWeatherMode.NEUTRO
        WeatherCondition.PARTLY_CLOUDY -> if (isDaylightHour) MiniAlmaWeatherMode.DIA else MiniAlmaWeatherMode.NEUTRO
        WeatherCondition.CLOUDY, WeatherCondition.CLEAR_NIGHT -> MiniAlmaWeatherMode.NEUTRO
    }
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

private data class RealAppSnapshot(
    val ambientMode: AmbientLightMode,
    val isMusicPlaying: Boolean,
    val isAlarmWaking: Boolean,
    val weatherCondition: WeatherCondition,
    val minuteOfDay: Int
)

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
    private var lastRealSnapshot: RealAppSnapshot? = null
    private var savedWeatherBeforeDance: MiniAlmaWeatherMode? = null

    fun syncFromAppEvents(
        ambientMode: AmbientLightMode,
        isMusicPlaying: Boolean,
        isAlarmWaking: Boolean,
        weatherCondition: WeatherCondition,
        minuteOfDay: Int
    ) {
        lastRealSnapshot = RealAppSnapshot(
            ambientMode = ambientMode,
            isMusicPlaying = isMusicPlaying,
            isAlarmWaking = isAlarmWaking,
            weatherCondition = weatherCondition,
            minuteOfDay = minuteOfDay
        )

        // Mientras el modo de prueba QA esté activo, los eventos reales no pisan el estado forzado.
        if (_uiState.value.isQaOverrideActive) return

        applyRealSnapshot(lastRealSnapshot!!)
    }

    private fun applyRealSnapshot(snapshot: RealAppSnapshot) {
        val realWeather = resolveMiniAlmaWeatherMode(snapshot.weatherCondition, snapshot.minuteOfDay)
        val current = _uiState.value

        // Prioridad 1: transición dormida (2) -> wake_trigger -> despertando (3) -> reposo (0)
        if (snapshot.isAlarmWaking && !lastAlarmWaking) {
            lastAlarmWaking = true
            lastMusicPlaying = snapshot.isMusicPlaying
            savedWeatherBeforeDance = null
            _uiState.update { state ->
                state.copy(
                    stateMode = MiniAlmaStateMode.DESPERTANDO,
                    weatherMode = realWeather,
                    wakeTriggerSeq = state.wakeTriggerSeq + 1
                )
            }
            scheduleWakeToIdle()
            return
        }

        if (!snapshot.isAlarmWaking) {
            lastAlarmWaking = false
        }

        // Si sigue en curso la secuencia despertando, solo actualiza clima real.
        if (wakeReturnJob?.isActive == true &&
            (snapshot.isAlarmWaking || current.stateMode == MiniAlmaStateMode.DESPERTANDO)
        ) {
            if (current.weatherMode != realWeather) {
                _uiState.update { it.copy(weatherMode = realWeather) }
            }
            return
        }

        val nextState = resolveMiniAlmaBaseState(
            ambientMode = snapshot.ambientMode,
            isMusicPlaying = snapshot.isMusicPlaying,
            isAlarmWaking = snapshot.isAlarmWaking
        )

        // Al bailar, limpia el clima activo (lentes, sol, lluvia); al terminar, restaura el que corresponda.
        val nextWeather = if (nextState == MiniAlmaStateMode.BAILANDO_DISCO) {
            if (savedWeatherBeforeDance == null) {
                savedWeatherBeforeDance = realWeather
            }
            MiniAlmaWeatherMode.NEUTRO
        } else {
            val restored = realWeather
            savedWeatherBeforeDance = null
            restored
        }

        val shouldFireDanceTrigger =
            nextState == MiniAlmaStateMode.BAILANDO_DISCO &&
                (!lastMusicPlaying || current.stateMode != MiniAlmaStateMode.BAILANDO_DISCO)

        lastMusicPlaying = snapshot.isMusicPlaying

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
     * Activa un estado o clima forzado para pruebas QA en Ajustes.
     */
    fun setQaOverride(override: MiniAlmaQaOverride) {
        wakeReturnJob?.cancel()
        if (override == MiniAlmaQaOverride.NONE) {
            clearQaOverride()
            return
        }

        when (override) {
            MiniAlmaQaOverride.REPOSO -> _uiState.update { state ->
                state.copy(
                    qaOverride = override,
                    stateMode = MiniAlmaStateMode.REPOSO,
                    weatherMode = MiniAlmaWeatherMode.NEUTRO
                )
            }
            MiniAlmaQaOverride.BAILANDO_DISCO -> _uiState.update { state ->
                if (savedWeatherBeforeDance == null && state.weatherMode != MiniAlmaWeatherMode.NEUTRO) {
                    savedWeatherBeforeDance = state.weatherMode
                }
                state.copy(
                    qaOverride = override,
                    stateMode = MiniAlmaStateMode.BAILANDO_DISCO,
                    weatherMode = MiniAlmaWeatherMode.NEUTRO,
                    danceTriggerSeq = state.danceTriggerSeq + 1
                )
            }
            MiniAlmaQaOverride.DORMIDA -> _uiState.update { state ->
                state.copy(
                    qaOverride = override,
                    stateMode = MiniAlmaStateMode.DORMIDA,
                    weatherMode = MiniAlmaWeatherMode.NEUTRO
                )
            }
            MiniAlmaQaOverride.DESPERTANDO -> _uiState.update { state ->
                state.copy(
                    qaOverride = override,
                    stateMode = MiniAlmaStateMode.DESPERTANDO,
                    weatherMode = MiniAlmaWeatherMode.NEUTRO,
                    wakeTriggerSeq = state.wakeTriggerSeq + 1
                )
            }
            MiniAlmaQaOverride.LLUVIA -> _uiState.update { state ->
                state.copy(
                    qaOverride = override,
                    stateMode = MiniAlmaStateMode.REPOSO,
                    weatherMode = MiniAlmaWeatherMode.LLUVIA
                )
            }
            MiniAlmaQaOverride.DIA -> _uiState.update { state ->
                state.copy(
                    qaOverride = override,
                    stateMode = MiniAlmaStateMode.REPOSO,
                    weatherMode = MiniAlmaWeatherMode.DIA
                )
            }
            MiniAlmaQaOverride.NONE -> Unit
        }
    }

    /**
     * Sale del modo de prueba QA y restaura automáticamente el estado real.
     */
    fun clearQaOverride() {
        wakeReturnJob?.cancel()
        if (!_uiState.value.isQaOverrideActive) return
        _uiState.update { it.copy(qaOverride = MiniAlmaQaOverride.NONE) }
        lastRealSnapshot?.let { snapshot ->
            lastAlarmWaking = false
            lastMusicPlaying = false
            applyRealSnapshot(snapshot)
        } ?: run {
            _uiState.update {
                it.copy(
                    stateMode = MiniAlmaStateMode.REPOSO,
                    weatherMode = savedWeatherBeforeDance ?: MiniAlmaWeatherMode.NEUTRO
                )
            }
            savedWeatherBeforeDance = null
        }
    }

    /**
     * Dispara explícitamente la secuencia de despertar (`dormida -> wake_trigger -> despertando -> reposo`).
     */
    fun triggerWakeSequence() {
        savedWeatherBeforeDance = null
        _uiState.update { state ->
            state.copy(
                stateMode = MiniAlmaStateMode.DESPERTANDO,
                wakeTriggerSeq = state.wakeTriggerSeq + 1
            )
        }
        scheduleWakeToIdle()
    }

    /**
     * Dispara explícitamente el trigger de baile (`dance_trigger -> bailando_disco`)
     * y limpia temporalmente el clima activo (lentes, sol, lluvia).
     */
    fun triggerDance() {
        wakeReturnJob?.cancel()
        val current = _uiState.value
        if (current.stateMode != MiniAlmaStateMode.BAILANDO_DISCO && savedWeatherBeforeDance == null) {
            savedWeatherBeforeDance = current.weatherMode
        }
        _uiState.update { state ->
            state.copy(
                stateMode = MiniAlmaStateMode.BAILANDO_DISCO,
                weatherMode = MiniAlmaWeatherMode.NEUTRO,
                danceTriggerSeq = state.danceTriggerSeq + 1
            )
        }
    }

    /**
     * Finaliza el baile y restaura el clima que correspondía antes de bailar.
     */
    fun stopDance() {
        val restored = lastRealSnapshot?.let {
            resolveMiniAlmaWeatherMode(it.weatherCondition, it.minuteOfDay)
        } ?: savedWeatherBeforeDance ?: MiniAlmaWeatherMode.NEUTRO
        savedWeatherBeforeDance = null
        _uiState.update { state ->
            if (state.stateMode == MiniAlmaStateMode.BAILANDO_DISCO) {
                state.copy(
                    stateMode = MiniAlmaStateMode.REPOSO,
                    weatherMode = restored
                )
            } else {
                state
            }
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
        if (_uiState.value.stateMode == MiniAlmaStateMode.BAILANDO_DISCO) {
            savedWeatherBeforeDance = mode
            return
        }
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
