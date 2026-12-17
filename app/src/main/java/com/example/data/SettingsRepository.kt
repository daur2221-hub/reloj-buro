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
import com.example.model.DuoCardType
import com.example.model.LightResponseSpeed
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
        const val CURRENT_SCHEMA_VERSION = 2
    }

    private object Keys {
        val CONFIG_SCHEMA_VERSION = intPreferencesKey("config_schema_version")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val DEFAULT_DUO_CARD = stringPreferencesKey("default_duo_card")
        val BURN_IN_MODE = stringPreferencesKey("burn_in_mode")
        val LIGHT_RESPONSE_SPEED = stringPreferencesKey("light_response_speed")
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

            // Detecta configuración a medias o heredada de 0.1.0 sin migración limpia
            val hasCorruptEnum =
                (prefs[Keys.DEFAULT_DUO_CARD]?.let { v -> DuoCardType.entries.none { it.name == v } } == true) ||
                    (prefs[Keys.BURN_IN_MODE]?.let { v -> BurnInMode.entries.none { it.name == v } } == true) ||
                    (prefs[Keys.LIGHT_RESPONSE_SPEED]?.let { v -> LightResponseSpeed.entries.none { it.name == v } } == true)

            val validSetupDone = rawSetupDone && schemaVer >= CURRENT_SCHEMA_VERSION && !hasCorruptEnum

            BuroSettings(
                configSchemaVersion = schemaVer,
                isSetupCompleted = validSetupDone,
                defaultDuoCard = prefs[Keys.DEFAULT_DUO_CARD]?.let { name ->
                    DuoCardType.entries.firstOrNull { it.name == name }
                } ?: DuoCardType.WEATHER,
                burnInMode = prefs[Keys.BURN_IN_MODE]?.let { name ->
                    BurnInMode.entries.firstOrNull { it.name == name }
                } ?: BurnInMode.VERY_SOFT,
                lightResponseSpeed = prefs[Keys.LIGHT_RESPONSE_SPEED]?.let { name ->
                    LightResponseSpeed.entries.firstOrNull { it.name == name }
                } ?: LightResponseSpeed.STANDARD,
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
                ledBrightness = (prefs[Keys.LED_BRIGHTNESS] ?: 0.85f).coerceIn(0.05f, 1f)
            )
        }

    /**
     * Si la 0.1.0 dejó setup_completed=true con schema antiguo (< 2) o valores inválidos,
     * limpia el flag para volver a la configuración inicial sin crashear al abrir.
     */
    suspend fun repairLegacyOrCorruptStateIfNeeded() {
        runCatching {
            context.buroDataStore.edit { prefs ->
                val rawSetup = prefs[Keys.SETUP_COMPLETED] ?: false
                val schema = prefs[Keys.CONFIG_SCHEMA_VERSION] ?: 1
                val corruptEnum =
                    (prefs[Keys.DEFAULT_DUO_CARD]?.let { v -> DuoCardType.entries.none { it.name == v } } == true) ||
                        (prefs[Keys.BURN_IN_MODE]?.let { v -> BurnInMode.entries.none { it.name == v } } == true) ||
                        (prefs[Keys.LIGHT_RESPONSE_SPEED]?.let { v -> LightResponseSpeed.entries.none { it.name == v } } == true)

                if (rawSetup && (schema < CURRENT_SCHEMA_VERSION || corruptEnum)) {
                    prefs[Keys.SETUP_COMPLETED] = false
                    prefs[Keys.CONFIG_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
                    AppDiagnosticLogger.logInfo(
                        "Configuración",
                        "Estado previo de 0.1.0 o incompleto detectado; regresando al asistente de configuración."
                    )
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

    suspend fun setLightResponseSpeed(speed: LightResponseSpeed) {
        context.buroDataStore.edit { it[Keys.LIGHT_RESPONSE_SPEED] = speed.name }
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
}
