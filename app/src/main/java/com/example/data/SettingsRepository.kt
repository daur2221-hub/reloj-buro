package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BleProtocolVariant
import com.example.model.BurnInMode
import com.example.model.BuroSettings
import com.example.model.CameraIslandMode
import com.example.model.CinemaTone
import com.example.model.ClockColorPreset
import com.example.model.ClockFontStyle
import com.example.model.ClockFontWeightOption
import com.example.model.ClockSizeOption
import com.example.model.DuoCardType
import com.example.model.LedColorCalibration
import com.example.model.LightResponseSpeed
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.buroDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "buro_settings",
    corruptionHandler = ReplaceFileCorruptionHandler {
        AppDiagnosticLogger.logError("Configuración", "Archivo de preferencias corrupto; restaurando valores seguros.")
        emptyPreferences()
    }
)

class SettingsRepository(private val context: Context) {

    companion object {
        const val CURRENT_SCHEMA_VERSION = 5
    }

    private object Keys {
        val CONFIG_SCHEMA_VERSION = intPreferencesKey("config_schema_version")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val DEFAULT_DUO_CARD = stringPreferencesKey("default_duo_card")
        val BURN_IN_MODE = stringPreferencesKey("burn_in_mode")
        val BURN_IN_DELAY_MINUTES = intPreferencesKey("burn_in_delay_minutes")
        val LIGHT_RESPONSE_SPEED = stringPreferencesKey("light_response_speed")
        val CUSTOM_NIGHT_LUX = floatPreferencesKey("custom_night_lux")
        val NIGHT_RETURN_DELAY_SEC = intPreferencesKey("night_return_delay_sec")
        val SLEEP_TIMEOUT_MINUTES = intPreferencesKey("sleep_timeout_minutes")
        val AUTO_DOCK_ENABLED = booleanPreferencesKey("auto_dock_enabled")
        val SKIPPED_AUTO_DOCK = booleanPreferencesKey("skipped_auto_dock")
        val SKIPPED_MUSIC_WEATHER = booleanPreferencesKey("skipped_music_weather")
        val SKIPPED_ALARM = booleanPreferencesKey("skipped_alarm")
        val SKIPPED_BLE = booleanPreferencesKey("skipped_ble")
        val SKIPPED_OTA = booleanPreferencesKey("skipped_ota")
        val SAVED_LED_ADDRESS = stringPreferencesKey("saved_led_address")
        val SAVED_LED_NAME = stringPreferencesKey("saved_led_name")
        val SAVED_LED_WRITE_CHAR = stringPreferencesKey("saved_led_write_char")
        val LED_PROTOCOL = stringPreferencesKey("led_protocol")
        val LED_COLOR_ARGB = intPreferencesKey("led_color_argb")
        val LED_SECONDARY_COLOR_ARGB = intPreferencesKey("led_secondary_color_argb")
        val LED_BRIGHTNESS = floatPreferencesKey("led_brightness")
        val CINEMA_TONE = stringPreferencesKey("cinema_tone")
        val CINEMA_BRIGHTNESS = floatPreferencesKey("cinema_brightness")
        val LED_GAMMA = floatPreferencesKey("led_gamma")
        val LED_RED_GAIN = floatPreferencesKey("led_red_gain")
        val LED_GREEN_GAIN = floatPreferencesKey("led_green_gain")
        val LED_BLUE_GAIN = floatPreferencesKey("led_blue_gain")
        val MUSIC_LIGHT_PALETTE = stringPreferencesKey("music_light_palette")
        val MUSIC_LIGHT_STYLE = stringPreferencesKey("music_light_style")
        val MUSIC_LIGHT_SENSITIVITY = floatPreferencesKey("music_light_sensitivity")
        val CLOCK_SHOW_DATE = booleanPreferencesKey("clock_show_date")
        val CLOCK_SHOW_ALARM = booleanPreferencesKey("clock_show_alarm")
        val CLOCK_SHOW_WEATHER = booleanPreferencesKey("clock_show_weather")
        val CLOCK_SHOW_BATTERY = booleanPreferencesKey("clock_show_battery")
        val CLOCK_SIZE = stringPreferencesKey("clock_size")
        val CLOCK_FONT_STYLE = stringPreferencesKey("clock_font_style")
        val CLOCK_FONT_WEIGHT = stringPreferencesKey("clock_font_weight")
        val CLOCK_COLOR_PRESET = stringPreferencesKey("clock_color_preset")
        val CLOCK_CUSTOM_LABEL = stringPreferencesKey("clock_custom_label")
        val CLOCK_USE_24_HOUR = booleanPreferencesKey("clock_use_24_hour")
        val CAMERA_ISLAND_MODE = stringPreferencesKey("camera_island_mode")
        val SUNRISE_ALARM_ENABLED = booleanPreferencesKey("sunrise_alarm_enabled")
        val SUNRISE_LEAD_MINUTES = intPreferencesKey("sunrise_lead_minutes")
    }

    val settingsFlow: Flow<BuroSettings> = context.buroDataStore.data
        .catch { err ->
            if (err is IOException) {
                AppDiagnosticLogger.logError("Configuración", "Error de lectura DataStore", err)
                emit(emptyPreferences())
            } else {
                AppDiagnosticLogger.logError("Configuración", "Estado corrupto en DataStore", err)
                emit(emptyPreferences())
            }
        }
        .map { prefs ->
            val rawSetupDone = prefs[Keys.SETUP_COMPLETED] ?: false
            val schemaVer = prefs[Keys.CONFIG_SCHEMA_VERSION] ?: 1

            val hasCorruptEnum =
                (prefs[Keys.DEFAULT_DUO_CARD]?.let { v -> DuoCardType.entries.none { it.name == v } } == true) ||
                    (prefs[Keys.BURN_IN_MODE]?.let { v -> BurnInMode.entries.none { it.name == v } } == true) ||
                    (prefs[Keys.LIGHT_RESPONSE_SPEED]?.let { v -> LightResponseSpeed.entries.none { it.name == v } } == true)

            val validSetupDone = rawSetupDone && schemaVer >= 2 && !hasCorruptEnum

            BuroSettings(
                configSchemaVersion = schemaVer,
                isSetupCompleted = validSetupDone,
                defaultDuoCard = prefs[Keys.DEFAULT_DUO_CARD]?.let { name ->
                    DuoCardType.entries.firstOrNull { it.name == name }
                } ?: DuoCardType.WEATHER,
                burnInMode = prefs[Keys.BURN_IN_MODE]?.let { name ->
                    BurnInMode.entries.firstOrNull { it.name == name }
                } ?: BurnInMode.VERY_SOFT,
                burnInDelayMinutes = (prefs[Keys.BURN_IN_DELAY_MINUTES] ?: 5).let { v ->
                    if (v in listOf(3, 5, 10)) v else 5
                },
                lightResponseSpeed = prefs[Keys.LIGHT_RESPONSE_SPEED]?.let { name ->
                    LightResponseSpeed.entries.firstOrNull { it.name == name }
                } ?: LightResponseSpeed.STANDARD,
                customNightLuxThreshold = prefs[Keys.CUSTOM_NIGHT_LUX],
                nightReturnDelaySec = (prefs[Keys.NIGHT_RETURN_DELAY_SEC] ?: 15).coerceIn(5, 120),
                sleepTimeoutMinutes = (prefs[Keys.SLEEP_TIMEOUT_MINUTES] ?: 2).coerceIn(1, 10),
                autoDockEnabled = prefs[Keys.AUTO_DOCK_ENABLED] ?: true,
                skippedAutoDock = prefs[Keys.SKIPPED_AUTO_DOCK] ?: false,
                skippedMusicWeather = prefs[Keys.SKIPPED_MUSIC_WEATHER] ?: false,
                skippedAlarm = prefs[Keys.SKIPPED_ALARM] ?: false,
                skippedBle = prefs[Keys.SKIPPED_BLE] ?: false,
                skippedOtaPermission = prefs[Keys.SKIPPED_OTA] ?: false,
                savedLedAddress = prefs[Keys.SAVED_LED_ADDRESS],
                savedLedName = prefs[Keys.SAVED_LED_NAME],
                savedLedWriteCharUuid = prefs[Keys.SAVED_LED_WRITE_CHAR]?.takeUnless {
                    it.startsWith("0000ee02", ignoreCase = true)
                },
                ledProtocol = prefs[Keys.LED_PROTOCOL]?.let { name ->
                    BleProtocolVariant.entries.firstOrNull { it.name == name }
                } ?: BleProtocolVariant.MOHUAN_69_96,
                ledColorArgb = prefs[Keys.LED_COLOR_ARGB] ?: 0xFFFF9838.toInt(),
                ledSecondaryColorArgb = prefs[Keys.LED_SECONDARY_COLOR_ARGB] ?: 0xFF64B5F6.toInt(),
                ledBrightness = (prefs[Keys.LED_BRIGHTNESS] ?: 0.85f).coerceIn(0.05f, 1f),
                cinemaTone = prefs[Keys.CINEMA_TONE]?.let { name ->
                    CinemaTone.entries.firstOrNull { it.name == name }
                } ?: CinemaTone.RED,
                cinemaBrightness = (prefs[Keys.CINEMA_BRIGHTNESS] ?: 0.14f).coerceIn(0.10f, 0.20f),
                ledGamma = (prefs[Keys.LED_GAMMA] ?: 2.2f).coerceIn(1.2f, 3.2f),
                ledRedGain = (prefs[Keys.LED_RED_GAIN] ?: 1.0f).coerceIn(0.3f, 1.2f),
                ledGreenGain = (prefs[Keys.LED_GREEN_GAIN] ?: 0.85f).coerceIn(0.3f, 1.2f),
                ledBlueGain = (prefs[Keys.LED_BLUE_GAIN] ?: 0.72f).coerceIn(0.3f, 1.2f),
                musicLightPalette = prefs[Keys.MUSIC_LIGHT_PALETTE]?.let { name ->
                    MusicLightPalette.entries.firstOrNull { it.name == name }
                } ?: MusicLightPalette.ALBUM_ART,
                musicLightStyle = prefs[Keys.MUSIC_LIGHT_STYLE]?.let { name ->
                    MusicLightStyle.entries.firstOrNull { it.name == name }
                } ?: MusicLightStyle.CHILL,
                musicLightSensitivity = (prefs[Keys.MUSIC_LIGHT_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.6f),
                clockShowDate = prefs[Keys.CLOCK_SHOW_DATE] ?: true,
                clockShowAlarm = prefs[Keys.CLOCK_SHOW_ALARM] ?: true,
                clockShowMiniWeather = prefs[Keys.CLOCK_SHOW_WEATHER] ?: true,
                clockShowBattery = prefs[Keys.CLOCK_SHOW_BATTERY] ?: true,
                clockSize = prefs[Keys.CLOCK_SIZE]?.let { name ->
                    ClockSizeOption.entries.firstOrNull { it.name == name }
                } ?: ClockSizeOption.STANDARD,
                clockFontStyle = prefs[Keys.CLOCK_FONT_STYLE]?.let { name ->
                    ClockFontStyle.entries.firstOrNull { it.name == name }
                } ?: ClockFontStyle.OUTFIT,
                clockFontWeight = prefs[Keys.CLOCK_FONT_WEIGHT]?.let { name ->
                    ClockFontWeightOption.entries.firstOrNull { it.name == name }
                } ?: ClockFontWeightOption.MEDIUM,
                clockColorPreset = prefs[Keys.CLOCK_COLOR_PRESET]?.let { name ->
                    ClockColorPreset.entries.firstOrNull { it.name == name }
                } ?: ClockColorPreset.IVORY,
                clockCustomLabel = prefs[Keys.CLOCK_CUSTOM_LABEL] ?: "",
                clockUse24Hour = prefs[Keys.CLOCK_USE_24_HOUR] ?: true,
                cameraIslandMode = prefs[Keys.CAMERA_ISLAND_MODE]?.let { name ->
                    CameraIslandMode.entries.firstOrNull { it.name == name }
                } ?: CameraIslandMode.AUTO,
                sunriseAlarmEnabled = prefs[Keys.SUNRISE_ALARM_ENABLED] ?: false,
                sunriseLeadMinutes = (prefs[Keys.SUNRISE_LEAD_MINUTES] ?: 10).coerceIn(0, 20)
            )
        }

    suspend fun repairLegacyOrCorruptStateIfNeeded() {
        runCatching {
            context.buroDataStore.edit { prefs ->
                val rawSetup = prefs[Keys.SETUP_COMPLETED] ?: false
                val schema = prefs[Keys.CONFIG_SCHEMA_VERSION] ?: 1
                val corruptEnum =
                    (prefs[Keys.DEFAULT_DUO_CARD]?.let { v -> DuoCardType.entries.none { it.name == v } } == true) ||
                        (prefs[Keys.BURN_IN_MODE]?.let { v -> BurnInMode.entries.none { it.name == v } } == true) ||
                        (prefs[Keys.LIGHT_RESPONSE_SPEED]?.let { v -> LightResponseSpeed.entries.none { it.name == v } } == true)

                if (rawSetup && (schema < 2 || corruptEnum)) {
                    prefs[Keys.SETUP_COMPLETED] = false
                    prefs[Keys.CONFIG_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
                    AppDiagnosticLogger.logInfo(
                        "Configuración",
                        "Estado previo incompleto detectado; regresando al asistente de configuración."
                    )
                } else if (schema < CURRENT_SCHEMA_VERSION) {
                    prefs[Keys.CONFIG_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
                }
            }
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Configuración", "Error al verificar estado guardado", err)
        }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.buroDataStore.edit {
            it[Keys.SETUP_COMPLETED] = completed
            it[Keys.CONFIG_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
        }
    }

    suspend fun resetAllSettings() {
        context.buroDataStore.edit {
            it.clear()
            it[Keys.CONFIG_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            it[Keys.SETUP_COMPLETED] = false
        }
        AppDiagnosticLogger.logInfo("Configuración", "Configuración reiniciada por el usuario.")
    }

    suspend fun setDefaultDuoCard(card: DuoCardType) {
        context.buroDataStore.edit { it[Keys.DEFAULT_DUO_CARD] = card.name }
    }

    suspend fun setBurnInMode(mode: BurnInMode) {
        context.buroDataStore.edit { it[Keys.BURN_IN_MODE] = mode.name }
    }

    suspend fun setBurnInDelayMinutes(minutes: Int) {
        val valid = if (minutes in listOf(3, 5, 10)) minutes else 5
        context.buroDataStore.edit { it[Keys.BURN_IN_DELAY_MINUTES] = valid }
    }

    suspend fun setLightResponseSpeed(speed: LightResponseSpeed) {
        context.buroDataStore.edit { it[Keys.LIGHT_RESPONSE_SPEED] = speed.name }
    }

    suspend fun setCustomNightLuxThreshold(lux: Float?) {
        context.buroDataStore.edit {
            if (lux == null) it.remove(Keys.CUSTOM_NIGHT_LUX)
            else it[Keys.CUSTOM_NIGHT_LUX] = lux.coerceIn(1f, 15f)
        }
    }

    suspend fun setNightReturnDelaySec(seconds: Int) {
        context.buroDataStore.edit { it[Keys.NIGHT_RETURN_DELAY_SEC] = seconds.coerceIn(5, 120) }
    }

    suspend fun setSleepTimeoutMinutes(minutes: Int) {
        context.buroDataStore.edit { it[Keys.SLEEP_TIMEOUT_MINUTES] = minutes.coerceIn(1, 10) }
    }

    suspend fun setAutoDockEnabled(enabled: Boolean) {
        context.buroDataStore.edit { it[Keys.AUTO_DOCK_ENABLED] = enabled }
    }

    suspend fun setSkippedAutoDock(skipped: Boolean) {
        context.buroDataStore.edit { it[Keys.SKIPPED_AUTO_DOCK] = skipped }
    }

    suspend fun setSkippedMusicWeather(skipped: Boolean) {
        context.buroDataStore.edit { it[Keys.SKIPPED_MUSIC_WEATHER] = skipped }
    }

    suspend fun setSkippedAlarm(skipped: Boolean) {
        context.buroDataStore.edit { it[Keys.SKIPPED_ALARM] = skipped }
    }

    suspend fun setSkippedBle(skipped: Boolean) {
        context.buroDataStore.edit { it[Keys.SKIPPED_BLE] = skipped }
    }

    suspend fun setSkippedOtaPermission(skipped: Boolean) {
        context.buroDataStore.edit { it[Keys.SKIPPED_OTA] = skipped }
    }

    suspend fun saveLedDevice(address: String, name: String) {
        context.buroDataStore.edit {
            it[Keys.SAVED_LED_ADDRESS] = address
            it[Keys.SAVED_LED_NAME] = name
        }
    }

    suspend fun saveLedWriteChar(charUuid: String) {
        context.buroDataStore.edit { it[Keys.SAVED_LED_WRITE_CHAR] = charUuid }
    }

    suspend fun saveLedProtocol(variant: BleProtocolVariant) {
        context.buroDataStore.edit { it[Keys.LED_PROTOCOL] = variant.name }
    }

    suspend fun saveLedAppearance(
        colorArgb: Int,
        brightness: Float,
        secondaryColorArgb: Int? = null
    ) {
        context.buroDataStore.edit {
            it[Keys.LED_COLOR_ARGB] = colorArgb
            it[Keys.LED_BRIGHTNESS] = brightness
            if (secondaryColorArgb != null) {
                it[Keys.LED_SECONDARY_COLOR_ARGB] = secondaryColorArgb
            }
        }
    }

    suspend fun saveLedCalibration(calibration: LedColorCalibration) {
        context.buroDataStore.edit {
            it[Keys.LED_GAMMA] = calibration.gamma.coerceIn(1.2f, 3.2f)
            it[Keys.LED_RED_GAIN] = calibration.redGain.coerceIn(0.3f, 1.2f)
            it[Keys.LED_GREEN_GAIN] = calibration.greenGain.coerceIn(0.3f, 1.2f)
            it[Keys.LED_BLUE_GAIN] = calibration.blueGain.coerceIn(0.3f, 1.2f)
        }
    }

    suspend fun setMusicLightConfig(
        palette: MusicLightPalette,
        style: MusicLightStyle,
        sensitivity: Float
    ) {
        context.buroDataStore.edit {
            it[Keys.MUSIC_LIGHT_PALETTE] = palette.name
            it[Keys.MUSIC_LIGHT_STYLE] = style.name
            it[Keys.MUSIC_LIGHT_SENSITIVITY] = sensitivity.coerceIn(0.5f, 1.6f)
        }
    }

    suspend fun setCinemaConfig(tone: CinemaTone, brightness: Float) {
        context.buroDataStore.edit {
            it[Keys.CINEMA_TONE] = tone.name
            it[Keys.CINEMA_BRIGHTNESS] = brightness.coerceIn(0.10f, 0.20f)
        }
    }

    suspend fun setClockCustomization(
        showDate: Boolean,
        showAlarm: Boolean,
        showMiniWeather: Boolean,
        showBattery: Boolean,
        clockSize: ClockSizeOption,
        fontStyle: ClockFontStyle,
        fontWeight: ClockFontWeightOption,
        colorPreset: ClockColorPreset,
        customLabel: String,
        use24Hour: Boolean
    ) {
        context.buroDataStore.edit {
            it[Keys.CLOCK_SHOW_DATE] = showDate
            it[Keys.CLOCK_SHOW_ALARM] = showAlarm
            it[Keys.CLOCK_SHOW_WEATHER] = showMiniWeather
            it[Keys.CLOCK_SHOW_BATTERY] = showBattery
            it[Keys.CLOCK_SIZE] = clockSize.name
            it[Keys.CLOCK_FONT_STYLE] = fontStyle.name
            it[Keys.CLOCK_FONT_WEIGHT] = fontWeight.name
            it[Keys.CLOCK_COLOR_PRESET] = colorPreset.name
            it[Keys.CLOCK_CUSTOM_LABEL] = customLabel.take(28)
            it[Keys.CLOCK_USE_24_HOUR] = use24Hour
        }
    }

    suspend fun setCameraIslandMode(mode: CameraIslandMode) {
        context.buroDataStore.edit { it[Keys.CAMERA_ISLAND_MODE] = mode.name }
    }

    suspend fun setSunriseAlarmSettings(enabled: Boolean, leadMinutes: Int) {
        context.buroDataStore.edit {
            it[Keys.SUNRISE_ALARM_ENABLED] = enabled
            it[Keys.SUNRISE_LEAD_MINUTES] = leadMinutes.coerceIn(0, 20)
        }
    }
}
