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

    /** Piso mínimo visual del GIF solo cuando tuvo que mostrarse, para evitar parpadeo de 1 cuadro. */
    const val GIF_MIN_DISPLAY_MS = 350L

    /** Compatibilidad: referencia mínima de cortina sustituida por estado real de precarga. */
    const val RIVE_SPLASH_HIDE_MS = 350L

    /** Duración del crossfade suave entre GIF y Mini Alma real. */
    const val REVEAL_FADE_MS = 280

    /** Tiempo de avance de la SM para cubrir la secuencia embebida `RiveCLIBootUp` del `.riv`. */
    const val RIVE_BOOT_COVER_SEC = 1.6f

    /** Techo de seguridad para liberar la cortina si el callback de avance se retrasa. */
    const val RIVE_BOOT_FALLBACK_MAX_MS = 2_400L

    /** Duración estimada del estado despertando (3) antes de volver a reposo (0). */
    const val WAKE_SEQUENCE_DURATION_MS = 2_800L
}

/**
 * Valores exactos para el input numérico `state_mode` (0..3).
 * Las etiquetas son siempre amables para el usuario final (sin nombres técnicos).
 */
enum class MiniAlmaStateMode(
    val riveValue: Int,
    val badgeLabel: String,
    val label: String
) {
    REPOSO(0, "En calma", "Todo tranquilo"),
    BAILANDO_DISCO(1, "Bailando", "Siguiendo el ritmo"),
    DORMIDA(2, "Durmiendo", "Descansando contigo"),
    DESPERTANDO(3, "Despertando", "¡Hora de despertar!");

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
    LLUVIA(2, "Día lluvioso");

    companion object {
        fun fromRiveValue(value: Int): MiniAlmaWeatherMode =
            entries.firstOrNull { it.riveValue == value } ?: NEUTRO
    }
}

/**
 * Opciones del modo de prueba (solo QA en Ajustes) para forzar estados/climas
 * sin depender del reloj ni del clima real. Al salir de ajustes vuelve al estado real.
 */
enum class MiniAlmaQaOverride(val label: String) {
    NONE("Estado real"),
    REPOSO("Reposo"),
    BAILANDO_DISCO("Bailando disco"),
    DORMIDA("Dormida"),
    DESPERTANDO("Despertando"),
    LLUVIA("Lluvia"),
    DIA("Día")
}

/**
 * Estado inmutable de la tarjeta Duo de Mini Alma.
 * Rive solo se monta cuando `isRiveReady == true`; en cualquier otro caso
 * se muestra un fallback neutro sin props dibujados por código.
 */
data class MiniAlmaUiState(
    val stateMode: MiniAlmaStateMode = MiniAlmaStateMode.REPOSO,
    val weatherMode: MiniAlmaWeatherMode = MiniAlmaWeatherMode.NEUTRO,
    val qaOverride: MiniAlmaQaOverride = MiniAlmaQaOverride.NONE,
    val isRiveReady: Boolean = false,
    val isAssetMissing: Boolean = false,
    val errorReason: String? = null,
    val wakeTriggerSeq: Int = 0,
    val danceTriggerSeq: Int = 0
) {
    val stateModeValue: Int get() = stateMode.riveValue

    /**
     * Al bailar, el clima efectivo siempre se limpia (0 = neutro: sin lentes, sol ni lluvia).
     */
    val effectiveWeatherMode: MiniAlmaWeatherMode
        get() = if (stateMode == MiniAlmaStateMode.BAILANDO_DISCO) {
            MiniAlmaWeatherMode.NEUTRO
        } else {
            weatherMode
        }

    val weatherModeValue: Int get() = effectiveWeatherMode.riveValue
    val isQaOverrideActive: Boolean get() = qaOverride != MiniAlmaQaOverride.NONE

    /** Etiqueta corta y amable para el encabezado de la tarjeta. */
    val badgeText: String
        get() = when {
            !isRiveReady -> "En pausa"
            stateMode == MiniAlmaStateMode.BAILANDO_DISCO -> stateMode.badgeLabel
            stateMode == MiniAlmaStateMode.DORMIDA -> stateMode.badgeLabel
            stateMode == MiniAlmaStateMode.DESPERTANDO -> stateMode.badgeLabel
            effectiveWeatherMode == MiniAlmaWeatherMode.LLUVIA -> "Lluvia"
            effectiveWeatherMode == MiniAlmaWeatherMode.DIA -> "Día"
            else -> stateMode.badgeLabel
        }

    /** Descripción amable para el pie de la tarjeta. */
    val statusText: String
        get() = when {
            stateMode == MiniAlmaStateMode.DORMIDA -> stateMode.label
            stateMode == MiniAlmaStateMode.DESPERTANDO -> stateMode.label
            stateMode == MiniAlmaStateMode.BAILANDO_DISCO -> stateMode.label
            effectiveWeatherMode == MiniAlmaWeatherMode.LLUVIA -> effectiveWeatherMode.label
            effectiveWeatherMode == MiniAlmaWeatherMode.DIA -> effectiveWeatherMode.label
            else -> stateMode.label
        }
}
