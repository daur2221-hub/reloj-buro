package com.example.data

import com.example.model.LyricLine
import com.example.model.LyricsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Fuente gratuita sin API key: LRCLIB (https://lrclib.net).
 * Consulta letra sincronizada ([mm:ss.xx]) y texto plano para la canción activa.
 * Si la canción no tiene letra en LRCLIB o es una pista de demostración sin red,
 * devuelve un aviso claro en una línea sin inventar contenido.
 */
class LyricsRepository {

    private val cache = LinkedHashMap<String, LyricsState>(24, 0.75f, true)

    suspend fun fetchLyrics(title: String, artist: String, isSampleData: Boolean): LyricsState {
        val cleanTitle = title.replace(" (Demo)", "").trim()
        val cleanArtist = artist.substringBefore("—").trim()
        val key = "$cleanTitle|$cleanArtist"

        if (isSampleData) {
            return LyricsState(
                trackKey = key,
                statusMessage = "Sin letra disponible para esta canción."
            )
        }

        cache[key]?.let { return it }

        return withContext(Dispatchers.IO) {
            val result = runCatching {
                val encTitle = URLEncoder.encode(cleanTitle, "UTF-8")
                val encArtist = URLEncoder.encode(cleanArtist, "UTF-8")
                val getUrl = "https://lrclib.net/api/get?artist_name=$encArtist&track_name=$encTitle"
                val exactJson = requestJsonObject(getUrl)
                if (exactJson != null) {
                    parseLyricsObject(key, exactJson)
                } else {
                    val q = URLEncoder.encode("$cleanTitle $cleanArtist", "UTF-8")
                    val searchArr = requestJsonArray("https://lrclib.net/api/search?q=$q")
                    val firstMatch = searchArr?.optJSONObject(0)
                    if (firstMatch != null) {
                        parseLyricsObject(key, firstMatch)
                    } else {
                        LyricsState(
                            trackKey = key,
                            statusMessage = "Sin letra disponible para esta canción."
                        )
                    }
                }
            }.getOrElse {
                LyricsState(
                    trackKey = key,
                    statusMessage = "Sin letra disponible para esta canción."
                )
            }

            if (cache.size >= 24) {
                val eldest = cache.keys.firstOrNull()
                if (eldest != null) cache.remove(eldest)
            }
            cache[key] = result
            result
        }
    }

    private fun parseLyricsObject(key: String, obj: JSONObject): LyricsState {
        val syncedRaw = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val plainRaw = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }

        val synced = syncedRaw?.let(::parseLrc).orEmpty()
        val plain = plainRaw?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

        return if (synced.isEmpty() && plain.isEmpty()) {
            LyricsState(
                trackKey = key,
                statusMessage = "Sin letra disponible para esta canción."
            )
        } else {
            LyricsState(
                trackKey = key,
                syncedLines = synced,
                plainLines = plain,
                statusMessage = null
            )
        }
    }

    fun parseLrc(raw: String): List<LyricLine> {
        val regex = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
        val lines = mutableListOf<LyricLine>()
        raw.lines().forEach { line ->
            val matches = regex.findAll(line).toList()
            if (matches.isNotEmpty()) {
                val text = regex.replace(line, "").trim()
                if (text.isNotEmpty()) {
                    matches.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val ms = when (fracStr.length) {
                            0 -> 0L
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                        }
                        lines.add(LyricLine(timeMs = min * 60_000L + sec * 1_000L + ms, text = text))
                    }
                }
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun requestJsonObject(urlString: String): JSONObject? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Buro-AMOLED/0.1.2 (Android)")
        }
        return try {
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(text)
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun requestJsonArray(urlString: String): JSONArray? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Buro-AMOLED/0.1.2 (Android)")
        }
        return try {
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONArray(text)
            } else null
        } finally {
            conn.disconnect()
        }
    }
}
