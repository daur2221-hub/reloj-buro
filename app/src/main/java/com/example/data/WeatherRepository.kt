package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.model.HourlyForecastItem
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import kotlin.math.roundToInt

class WeatherRepository(private val context: Context) {

    fun hasCoarseLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * CONEXIÓN REAL:
     * 1. Lee la última ubicación aproximada (ACCESS_COARSE_LOCATION) desde LocationManager.
     * 2. Consulta Open-Meteo sin API key para temperatura actual, máxima, mínima y próximas horas.
     * 3. Si no hay permiso de ubicación o no hay red, devuelve datos de ejemplo coherentes
     *    con la hora actual para no bloquear la interfaz del buró.
     */
    suspend fun fetchWeather(requireLive: Boolean = false): WeatherData = withContext(Dispatchers.IO) {
        val sample = buildSampleWeather()
        if (!hasCoarseLocationPermission()) {
            return@withContext if (requireLive) {
                sample.copy(errorMessage = "Falta permiso de ubicación aproximada.")
            } else {
                sample
            }
        }

        val location = getLastCoarseLocation()
        if (location == null) {
            return@withContext if (requireLive) {
                sample.copy(errorMessage = "El teléfono aún no tiene una ubicación reciente.")
            } else {
                sample
            }
        }

        return@withContext try {
            val endpoint =
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${location.latitude}" +
                    "&longitude=${location.longitude}" +
                    "&current=temperature_2m,weather_code,is_day" +
                    "&hourly=temperature_2m,weather_code" +
                    "&daily=temperature_2m_max,temperature_2m_min" +
                    "&timezone=auto&forecast_days=2"

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "GET"
            }

            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@withContext sample.copy(
                    errorMessage = "Respuesta HTTP ${conn.responseCode} del servicio de clima."
                )
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            val tempC = current.getDouble("temperature_2m").roundToInt()
            val wmo = current.optInt("weather_code", 0)
            val isDay = current.optInt("is_day", 1) == 1
            val highC = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt()
            val lowC = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt()

            val currentIso = current.optString("time", "")
            val hourlyList = parseNextHourlyItems(json.optJSONObject("hourly"), currentIso)

            WeatherData(
                tempC = tempC,
                highC = highC,
                lowC = lowC,
                condition = mapWmoToCondition(wmo, isDay),
                locationLabel = "Ubicación actual",
                hourly = hourlyList.ifEmpty { sample.hourly },
                isSampleData = false,
                errorMessage = null
            )
        } catch (e: Exception) {
            sample.copy(
                errorMessage = if (requireLive) {
                    "Sin conexión para obtener el clima (${e.javaClass.simpleName})."
                } else {
                    null
                }
            )
        }
    }

    private fun parseNextHourlyItems(hourlyJson: JSONObject?, currentIso: String): List<HourlyForecastItem> {
        if (hourlyJson == null) return emptyList()
        val times = hourlyJson.optJSONArray("time") ?: return emptyList()
        val temps = hourlyJson.optJSONArray("temperature_2m") ?: return emptyList()
        val codes = hourlyJson.optJSONArray("weather_code") ?: return emptyList()

        val currentHourPrefix = currentIso.take(13)
        var startIdx = 0
        for (i in 0 until times.length()) {
            if (times.optString(i).startsWith(currentHourPrefix)) {
                startIdx = i + 2
                break
            }
        }

        val items = mutableListOf<HourlyForecastItem>()
        var idx = startIdx
        while (idx < times.length() && items.size < 4) {
            val iso = times.optString(idx)
            val hourInt = iso.substringAfter('T', "").take(2).toIntOrNull()
            if (hourInt != null) {
                val isHourDay = hourInt in 6..19
                items.add(
                    HourlyForecastItem(
                        hourLabel = "%02dh".format(hourInt),
                        tempC = temps.optDouble(idx, 20.0).roundToInt(),
                        condition = mapWmoToCondition(codes.optInt(idx, 0), isHourDay)
                    )
                )
            }
            idx += 3
        }
        return items
    }

    @SuppressLint("MissingPermission")
    private fun getLastCoarseLocation(): Location? {
        if (!hasCoarseLocationPermission()) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
        return providers.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private fun mapWmoToCondition(code: Int, isDay: Boolean): WeatherCondition = when (code) {
        0, 1 -> if (isDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
        2 -> WeatherCondition.PARTLY_CLOUDY
        3, 45, 48 -> WeatherCondition.CLOUDY
        in 51..67, in 80..82 -> WeatherCondition.RAIN
        in 95..99 -> WeatherCondition.STORM
        else -> if (isDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
    }

    private fun buildSampleWeather(): WeatherData {
        val baseHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isNight = baseHour < 6 || baseHour >= 20
        val sampleHours = listOf(2, 5, 8, 11).mapIndexed { i, offset ->
            val h = (baseHour + offset) % 24
            val isHDay = h in 6..19
            HourlyForecastItem(
                hourLabel = "%02dh".format(h),
                tempC = (if (isHDay) 22 else 15) + (if (i % 2 == 0) 1 else -1),
                condition = if (isHDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
            )
        }
        return WeatherData(
            tempC = if (isNight) 17 else 23,
            highC = 25,
            lowC = 13,
            condition = if (isNight) WeatherCondition.CLEAR_NIGHT else WeatherCondition.CLEAR_DAY,
            locationLabel = "Ejemplo",
            hourly = sampleHours,
            isSampleData = true
        )
    }
}
