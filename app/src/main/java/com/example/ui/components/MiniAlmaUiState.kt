package com.example.ui.components

/**
 * Contrato confirmado del archivo Rive `mini_alma.riv` (512x512 RGBA, pivote 256,486).
 * Ningún prop, lente, rayo, gota ni marco debe dibujarse por código; todo el arte vive en `.riv`.
 */
object MiniAlmaRiveContract {
    const val RAW_RESOURCE_NAME = "mini_alma"
    const val ARTBOARD_NAME = "mini_alma_artboard"
    const val STATE_MACHINE_NAME = "MiniAlma"

    const val INPUT_STATE_MODE = "state_mode"
    const val INPUT_WEATHER_MODE = "weather_mode"
    const val INPUT_WAKE_TRIGGER = "wake_trigger"
    const val INPUT_DANCE_TRIGGER = "dance_trigger"

    /** Mezcla/blend objetivo entre estados en la máquina de estados. */
    const val BLEND_DURATION_MS = 150

    /** Duración estimada del estado despertando (3) antes de volver a reposo (0). */
    const val WAKE_SEQUENCE_DURATION_MS = 2_800L
}

/**
 * Valores exactos para el input numérico `state_mode` (0..3).
 */
enum class MiniAlmaStateMode(val riveValue: Int, val label: String) {
    REPOSO(0, "Todo tranquilo"),
    BAILANDO_DISCO(1, "Siguiendo el ritmo"),
    DORMIDA(2, "Descansando contigo"),
    DESPERTANDO(3, "¡Hora de despertar!");

    companion object {
        fun fromRiveValue(value: Int): MiniAlmaStateMode =
            entries.firstOrNull { it.riveValue == value } ?: REPOSO
    }
}

/**
 * Valores exactos para el input numérico `weather_mode` (0..2).
 * Mutuamente excluyentes para evitar solapes (lentes con impermeable o sol con lluvia).
 */
enum class MiniAlmaWeatherMode(val riveValue: Int, val label: String) {
    NEUTRO(0, "Neutro"),
    DIA(1, "Día despejado"),
    LLUVIA(2, "Lluvia");

    companion object {
        fun fromRiveValue(value: Int): MiniAlmaWeatherMode =
            entries.firstOrNull { it.riveValue == value } ?: NEUTRO
    }
}

/**
 * Estado inmutable de la tarjeta Duo de Mini Alma.
 * Rive solo se monta cuando `isRiveReady == true`; en cualquier otro caso
 * se muestra un fallback neutro sin props dibujados por código.
 */
data class MiniAlmaUiState(
    val stateMode: MiniAlmaStateMode = MiniAlmaStateMode.REPOSO,
    val weatherMode: MiniAlmaWeatherMode = MiniAlmaWeatherMode.NEUTRO,
    val isRiveReady: Boolean = false,
    val isAssetMissing: Boolean = false,
    val errorReason: String? = null,
    val wakeTriggerSeq: Int = 0,
    val danceTriggerSeq: Int = 0
) {
    val stateModeValue: Int get() = stateMode.riveValue
    val weatherModeValue: Int get() = weatherMode.riveValue

    val statusText: String
        get() = when {
            stateMode == MiniAlmaStateMode.DORMIDA -> stateMode.label
            stateMode == MiniAlmaStateMode.DESPERTANDO -> stateMode.label
            stateMode == MiniAlmaStateMode.BAILANDO_DISCO -> stateMode.label
            weatherMode == MiniAlmaWeatherMode.LLUVIA -> "Día lluvioso"
            weatherMode == MiniAlmaWeatherMode.DIA -> "Día despejado"
            else -> stateMode.label
        }
}
