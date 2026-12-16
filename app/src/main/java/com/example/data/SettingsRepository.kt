package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
import kotlinx.coroutines.flow.map

private val Context.buroDataStore: DataStore<Preferences> by preferencesDataStore(name = "buro_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val DEFAULT_DUO_CARD = stringPreferencesKey("default_duo_card")
        val BURN_IN_MODE = stringPreferencesKey("burn_in_mode")
        val LIGHT_RESPONSE_SPEED = stringPreferencesKey("light_response_speed")
        val SLEEP_TIMEOUT_MINUTES = intPreferencesKey("sleep_timeout_minutes")
        val AUTO_DOCK_ENABLED = booleanPreferencesKey("auto_dock_enabled")
        val SAVED_LED_ADDRESS = stringPreferencesKey("saved_led_address")
        val SAVED_LED_NAME = stringPreferencesKey("saved_led_name")
        val SAVED_LED_WRITE_CHAR = stringPreferencesKey("saved_led_write_char")
        val LED_PROTOCOL = stringPreferencesKey("led_protocol")
        val LED_COLOR_ARGB = intPreferencesKey("led_color_argb")
        val LED_BRIGHTNESS = floatPreferencesKey("led_brightness")
    }

    val settingsFlow: Flow<BuroSettings> = context.buroDataStore.data.map { prefs ->
        BuroSettings(
            isSetupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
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
            savedLedAddress = prefs[Keys.SAVED_LED_ADDRESS],
            savedLedName = prefs[Keys.SAVED_LED_NAME],
            savedLedWriteCharUuid = prefs[Keys.SAVED_LED_WRITE_CHAR],
            ledProtocol = prefs[Keys.LED_PROTOCOL]?.let { name ->
                BleProtocolVariant.entries.firstOrNull { it.name == name }
            } ?: BleProtocolVariant.MOHUAN_69_96,
            ledColorArgb = prefs[Keys.LED_COLOR_ARGB] ?: 0xFFFF9838.toInt(),
            ledBrightness = prefs[Keys.LED_BRIGHTNESS] ?: 0.85f
        )
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.buroDataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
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

    suspend fun saveLedAppearance(colorArgb: Int, brightness: Float) {
        context.buroDataStore.edit {
            it[Keys.LED_COLOR_ARGB] = colorArgb
            it[Keys.LED_BRIGHTNESS] = brightness
        }
    }
}
