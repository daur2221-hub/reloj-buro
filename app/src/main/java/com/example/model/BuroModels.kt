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
    SLEEP_TIMER("Dormir"),
    GENERAL_TIMER("Temporizador"),
    ALMA("Alma")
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
        label = "Baja",
        confirmDelayMs = 7_000L,
        enterNightLux = 2.0f,
        exitNightLux = 22.0f
    ),
    STANDARD(
        label = "Media",
        confirmDelayMs = 5_000L,
        enterNightLux = 3.5f,
        exitNightLux = 18.0f
    ),
    FAST(
        label = "Alta",
        confirmDelayMs = 3_500L,
        enterNightLux = 5.5f,
        exitNightLux = 15.0f
    )
}

enum class AmbientLightMode {
    NORMAL,
    NIGHT,
    SLEEP
}

enum class ClockSizeOption(val label: String, val scaleFactor: Float) {
    COMPACT("Compacta", 0.84f),
    STANDARD("Normal", 1.0f),
    LARGE("Grande", 1.15f)
}

enum class ClockFontStyle(val label: String) {
    OUTFIT("Outfit"),
    SPACE_GROTESK("Space Grotesk"),
    JETBRAINS_MONO("JetBrains Mono"),
    PLAYFAIR("Playfair")
}

enum class ClockFontWeightOption(val label: String) {
    LIGHT("Ligero"),
    MEDIUM("Medio"),
    BOLD("Grueso")
}

enum class ClockColorPreset(val label: String, val argb: Long) {
    IVORY("Marfil", 0xFFF4EFE6L),
    AMBER("Ámbar", 0xFFFFB74DL),
    ICE("Hielo", 0xFFB3E5FCL),
    MINT("Menta", 0xFFA5D6A7L),
    CORAL("Coral", 0xFFFFAB91L),
    WHITE("Blanco puro", 0xFFFFFFFFL)
}

enum class CameraIslandMode(val label: String) {
    AUTO("Automática"),
    BATTERY("Solo batería"),
    MUSIC("Solo música"),
    TIMER("Solo temporizador"),
    OFF("Apagada")
}

enum class SettingsTab(val label: String) {
    GENERAL("General"),
    SCREEN_NIGHT("Pantalla y noche"),
    MUSIC("Música"),
    LIGHTS("Luces"),
    ALARM_SUNRISE("Alarma y amanecer"),
    AUTO_DOCK("Activación"),
    ADVANCED("Avanzado")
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
    SUNSET("Atardecer"),
    SUNRISE("Amanecer"),
    SUNSET_SUNRISE_CYCLE("Atardecer / Amanecer"),
    CINEMA("Cine"),
    MUSIC_SYNC("Música")
}

enum class CinemaTone(val label: String, val colorArgb: Int) {
    RED("Rojo tenue", 0xFFE53935.toInt()),
    AMBER("Ámbar cálido", 0xFFFF9838.toInt())
}

/**
 * Velocidades remapeadas (0.1.4):
 * - Baja: velocidad media anterior con pasos frecuentes (~44 ms) sin lag escalonado.
 * - Media (default): fluidez de la rápida anterior (~38 ms).
 * - Alta: paso más vivo (~34 ms).
 * - Muy alta: nueva velocidad rápida suave (~30 ms).
 */
enum class LedEffectSpeed(
    val label: String,
    val stepIntervalMs: Long,
    val speedMultiplier: Float
) {
    LOW("Baja", 44L, 0.55f),
    MEDIUM("Media", 38L, 1.0f),
    HIGH("Alta", 34L, 1.55f),
    VERY_HIGH("Muy alta", 30L, 2.3f)
}

enum class MusicLightPalette(val label: String) {
    ALBUM_ART("Carátula"),
    CUSTOM("Elegida"),
    WARM("Cálida")
}

enum class MusicLightStyle(val label: String) {
    CHILL("Tranquilo"),
    PARTY("Fiesta")
}

data class LedColorCalibration(
    val gamma: Float = 2.2f,
    val redGain: Float = 1.0f,
    val greenGain: Float = 0.85f,
    val blueGain: Float = 0.72f
)

data class BuroSettings(
    val configSchemaVersion: Int = 5,
    val isSetupCompleted: Boolean = false,
    val defaultDuoCard: DuoCardType = DuoCardType.WEATHER,
    val burnInMode: BurnInMode = BurnInMode.VERY_SOFT,
    val burnInDelayMinutes: Int = 5,
    val lightResponseSpeed: LightResponseSpeed = LightResponseSpeed.STANDARD,
    val customNightLuxThreshold: Float? = null,
    val nightReturnDelaySec: Int = 15,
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
    val ledBrightness: Float = 0.85f,
    val cinemaTone: CinemaTone = CinemaTone.RED,
    val cinemaBrightness: Float = 0.14f,
    val ledGamma: Float = 2.2f,
    val ledRedGain: Float = 1.0f,
    val ledGreenGain: Float = 0.85f,
    val ledBlueGain: Float = 0.72f,
    val musicLightPalette: MusicLightPalette = MusicLightPalette.ALBUM_ART,
    val musicLightStyle: MusicLightStyle = MusicLightStyle.CHILL,
    val musicLightSensitivity: Float = 1.0f,
    val clockShowDate: Boolean = true,
    val clockShowAlarm: Boolean = true,
    val clockShowMiniWeather: Boolean = true,
    val clockShowBattery: Boolean = true,
    val clockSize: ClockSizeOption = ClockSizeOption.STANDARD,
    val clockFontStyle: ClockFontStyle = ClockFontStyle.OUTFIT,
    val clockFontWeight: ClockFontWeightOption = ClockFontWeightOption.MEDIUM,
    val clockColorPreset: ClockColorPreset = ClockColorPreset.IVORY,
    val clockCustomLabel: String = "",
    val clockUse24Hour: Boolean = true,
    val cameraIslandMode: CameraIslandMode = CameraIslandMode.AUTO,
    val sunriseAlarmEnabled: Boolean = true,
    val sunriseLeadMinutes: Int = 10
) {
    val ledCalibration: LedColorCalibration
        get() = LedColorCalibration(
            gamma = ledGamma,
            redGain = ledRedGain,
            greenGain = ledGreenGain,
            blueGain = ledBlueGain
        )
}

data class PermissionStatusSnapshot(
    val hasPostNotifications: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasFullScreenIntentPermission: Boolean = true,
    val isDreamServiceEnabled: Boolean = false,
    val hasNotificationListenerAccess: Boolean = false,
    val hasCoarseLocation: Boolean = false,
    val hasBlePermissions: Boolean = false,
    val hasInstallUnknownApps: Boolean = false,
    val hasRecordAudio: Boolean = false,
    val hasExactAlarmPermission: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false
)

data class DockDiagnosticsState(
    val isServiceRunning: Boolean = false,
    val isCharging: Boolean = false,
    val isLandscape: Boolean = false,
    val isPhysicalLandscape: Boolean = false,
    val isStill: Boolean = false,
    val isSensorListening: Boolean = false,
    val hasAccelSample: Boolean = false,
    val secondsSinceLastMotion: Int? = null,
    val lastAccelDelta: Float = 0f,
    val isDeviceLocked: Boolean = false,
    val isInteractive: Boolean = true,
    val canDrawOverlays: Boolean = false,
    val canUseFullScreenIntent: Boolean = true,
    val isBatteryOptIgnored: Boolean = false,
    val surveillanceWindowRemainingSec: Int? = null,
    val autoDockPendingSeconds: Int? = null,
    val autoDockBlockReason: String = "Sin evaluar aún",
    val lastChargerEvent: String = "Sin eventos aún"
)

data class GeneralTimerState(
    val selectedMinutes: Int = 10,
    val totalSeconds: Int = 600,
    val remainingSeconds: Int = 600,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isFinished: Boolean = false
)

data class BatteryStatus(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false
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
    val condition: WeatherCondition,
    val precipChancePercent: Int? = null
)

data class WeatherData(
    val tempC: Int = 21,
    val feelsLikeC: Int? = null,
    val highC: Int = 24,
    val lowC: Int = 13,
    val condition: WeatherCondition = WeatherCondition.CLEAR_NIGHT,
    val conditionLabel: String = "Despejado",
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

data class MediaQueueItem(
    val queueId: Long,
    val title: String,
    val artist: String,
    val isActive: Boolean
)

data class MusicHistoryEntry(
    val id: String,
    val title: String,
    val artist: String,
    val playCount: Int = 1,
    val lastPlayedMs: Long = 0L,
    val artFileName: String? = null
)

data class MediaBrowserProbeResult(
    val status: String = "Sin probar",
    val packageName: String? = null,
    val serviceName: String? = null,
    val rootId: String? = null,
    val itemCount: Int? = null,
    val sampleTitles: List<String> = emptyList(),
    val detail: String = "Pulsa «Probar exploración» con un reproductor activo.",
    val isAccepted: Boolean? = null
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
