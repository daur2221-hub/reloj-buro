package com.example.model

import android.graphics.Bitmap

enum class NightstandPage(val title: String) {
    DUO("Duo"),
    MUSIC("Música"),
    CLOCK("Reloj"),
    LIGHTS("Luces")
}

enum class DuoCardType(val label: String) {
    WEATHER("Clima"),
    MUSIC("Música"),
    ALARM("Alarma"),
    LIGHTS("Luces"),
    SLEEP_TIMER("Dormir")
}

enum class BurnInMode(val label: String) {
    VERY_SOFT("Muy suave"),
    OFF("Apagado")
}

enum class LightResponseSpeed(
    val label: String,
    val confirmDelayMs: Long,
    val enterNightLux: Float,
    val exitNightLux: Float
) {
    SOFT(
        label = "Suave",
        confirmDelayMs = 8_000L,
        enterNightLux = 3.0f,
        exitNightLux = 28.0f
    ),
    STANDARD(
        label = "Estándar",
        confirmDelayMs = 4_000L,
        enterNightLux = 5.0f,
        exitNightLux = 20.0f
    ),
    FAST(
        label = "Rápida",
        confirmDelayMs = 1_500L,
        enterNightLux = 7.0f,
        exitNightLux = 16.0f
    )
}

enum class AmbientLightMode {
    NORMAL,
    NIGHT,
    SLEEP
}

enum class BleProtocolVariant(val label: String) {
    MOHUAN_69_96("MohuanLED (69 96)"),
    BJ_7E_EF("BJ_LED (7E .. EF)")
}

enum class LedEffectType(val label: String) {
    NONE("Fijo"),
    BREATHING("Respiración"),
    DUAL_GRADIENT("Degradado"),
    RAINBOW("Arcoíris"),
    CANDLE("Vela"),
    SUNSET("Atardecer")
}

enum class LedEffectSpeed(val label: String, val stepIntervalMs: Long) {
    SLOW("Lenta", 650L),
    MEDIUM("Media", 420L),
    FAST("Rápida", 260L)
}

data class BuroSettings(
    val configSchemaVersion: Int = 2,
    val isSetupCompleted: Boolean = false,
    val defaultDuoCard: DuoCardType = DuoCardType.WEATHER,
    val burnInMode: BurnInMode = BurnInMode.VERY_SOFT,
    val lightResponseSpeed: LightResponseSpeed = LightResponseSpeed.STANDARD,
    val sleepTimeoutMinutes: Int = 2,
    val autoDockEnabled: Boolean = true,
    val skippedAutoDock: Boolean = false,
    val skippedMusicWeather: Boolean = false,
    val skippedAlarm: Boolean = false,
    val skippedBle: Boolean = false,
    val skippedOtaPermission: Boolean = false,
    val savedLedAddress: String? = null,
    val savedLedName: String? = null,
    val savedLedWriteCharUuid: String? = null,
    val ledProtocol: BleProtocolVariant = BleProtocolVariant.MOHUAN_69_96,
    val ledColorArgb: Int = 0xFFFF9838.toInt(),
    val ledSecondaryColorArgb: Int = 0xFF64B5F6.toInt(),
    val ledBrightness: Float = 0.85f
)

data class PermissionStatusSnapshot(
    val hasPostNotifications: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val isDreamServiceEnabled: Boolean = false,
    val hasNotificationListenerAccess: Boolean = false,
    val hasCoarseLocation: Boolean = false,
    val hasBlePermissions: Boolean = false,
    val hasInstallUnknownApps: Boolean = false
)

enum class WeatherCondition {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY,
    CLOUDY,
    RAIN,
    STORM
}

data class HourlyForecastItem(
    val hourLabel: String,
    val tempC: Int,
    val condition: WeatherCondition
)

data class WeatherData(
    val tempC: Int = 21,
    val highC: Int = 24,
    val lowC: Int = 13,
    val condition: WeatherCondition = WeatherCondition.CLEAR_NIGHT,
    val locationLabel: String = "Ejemplo local",
    val hourly: List<HourlyForecastItem> = emptyList(),
    val isSampleData: Boolean = true,
    val errorMessage: String? = null
)

data class MusicTrackState(
    val title: String = "Midnight City (Demo)",
    val artist: String = "M83 — Sesión de ejemplo",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 84_000L,
    val durationMs: Long = 243_000L,
    val isSampleData: Boolean = true,
    val hasNotificationAccess: Boolean = false,
    val activePackage: String? = null
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsState(
    val trackKey: String = "",
    val isLoading: Boolean = false,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
    val statusMessage: String? = null
)

data class NextAlarmInfo(
    val triggerTimeMillis: Long? = null,
    val formattedTime: String? = null,
    val remainingText: String? = null,
    val isEnabled: Boolean = false
)

enum class BleConnectionState(val label: String) {
    IDLE("Sin conectar"),
    SCANNING("Buscando BJ_LED_M…"),
    CONNECTING("Conectando…"),
    DISCOVERING("Leyendo servicios…"),
    CONNECTED("Conectada"),
    ERROR("Error BLE")
}

data class BleDiscoveredDevice(
    val name: String,
    val address: String,
    val rssi: Int
)

data class BleGattCharInfo(
    val serviceUuid: String,
    val uuid: String,
    val propertiesText: String,
    val isWritable: Boolean
)

data class BleGattServiceInfo(
    val uuid: String,
    val characteristics: List<BleGattCharInfo>
)

data class BleLogEntry(
    val timestamp: String,
    val message: String,
    val isError: Boolean = false
)
