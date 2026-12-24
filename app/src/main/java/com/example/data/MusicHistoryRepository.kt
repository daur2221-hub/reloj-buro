package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.model.MusicHistoryEntry
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

const val MAX_MUSIC_HISTORY_ITEMS = 24
private const val ART_MAX_DIMENSION_PX = 256
private const val HISTORY_FILE_NAME = "music_history.json"
private const val ART_DIR_NAME = "music_art"

/**
 * Clave normalizada para agrupar repeticiones de la misma canción (título + artista).
 */
fun normalizeTrackKey(title: String, artist: String): String {
    val cleanTitle = title.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    val cleanArtist = artist.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    return "$cleanTitle|$cleanArtist"
}

/**
 * Filtra pistas de demostración o vacías para que el historial refleje solo música real.
 */
fun isRecordableTrack(title: String, artist: String, isSampleData: Boolean): Boolean {
    if (isSampleData) return false
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return false
    if (cleanTitle.equals("Sin título", ignoreCase = true)) return false
    if (cleanTitle.contains("(Demo)", ignoreCase = true)) return false
    return true
}

/**
 * Construye la consulta limpia para `MediaController.transportControls.playFromSearch`.
 */
fun buildPlayFromSearchQuery(title: String, artist: String): String {
    val cleanTitle = title.trim()
    val cleanArtist = artist.trim()
        .takeUnless {
            it.isBlank() ||
                it.equals("Reproductor del sistema", ignoreCase = true) ||
                it.equals("Artista desconocido", ignoreCase = true)
        }
    return listOfNotNull(cleanTitle.takeIf { it.isNotBlank() }, cleanArtist).joinToString(" ")
}

/**
 * Ordena la rejilla priorizando las más reproducidas y desempatando por más recientes.
 */
fun sortHistoryForGrid(entries: List<MusicHistoryEntry>): List<MusicHistoryEntry> {
    return entries.sortedWith(
        compareByDescending<MusicHistoryEntry> { it.playCount }
            .thenByDescending { it.lastPlayedMs }
    )
}

/**
 * Registra o actualiza una canción en la lista de historial y recorta al máximo permitido.
 * Función pura pensada también para pruebas unitarias.
 */
fun recordTrackInHistory(
    existing: List<MusicHistoryEntry>,
    title: String,
    artist: String,
    nowMs: Long,
    artFileName: String? = null,
    incrementPlayCount: Boolean = true,
    maxItems: Int = MAX_MUSIC_HISTORY_ITEMS
): List<MusicHistoryEntry> {
    val cleanTitle = title.trim()
    val cleanArtist = artist.trim()
    val key = normalizeTrackKey(cleanTitle, cleanArtist)
    val mutable = existing.toMutableList()
    val existingIndex = mutable.indexOfFirst { it.id == key }

    if (existingIndex >= 0) {
        val current = mutable[existingIndex]
        val nextCount = if (incrementPlayCount) current.playCount + 1 else current.playCount
        val nextLastPlayed = if (incrementPlayCount || current.lastPlayedMs == 0L) nowMs else current.lastPlayedMs
        mutable[existingIndex] = current.copy(
            title = current.title.ifBlank { cleanTitle },
            artist = current.artist.ifBlank { cleanArtist },
            playCount = nextCount,
            lastPlayedMs = nextLastPlayed,
            artFileName = artFileName ?: current.artFileName
        )
    } else {
        mutable.add(
            MusicHistoryEntry(
                id = key,
                title = cleanTitle,
                artist = cleanArtist,
                playCount = 1,
                lastPlayedMs = nowMs,
                artFileName = artFileName
            )
        )
    }

    return sortHistoryForGrid(mutable).take(maxItems.coerceAtLeast(1))
}

/**
 * Persiste automáticamente el historial real de la sesión multimedia activa en `filesDir`
 * (metadatos en JSON + carátulas JPEG 256px) sin dependencias externas.
 */
class MusicHistoryRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val historyFile = File(context.filesDir, HISTORY_FILE_NAME)
    private val artDir = File(context.filesDir, ART_DIR_NAME)

    private val _history = MutableStateFlow<List<MusicHistoryEntry>>(emptyList())
    val history: StateFlow<List<MusicHistoryEntry>> = _history.asStateFlow()

    private val _artBitmaps = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val artBitmaps: StateFlow<Map<String, Bitmap>> = _artBitmaps.asStateFlow()

    init {
        scope.launch {
            loadFromDisk()
        }
    }

    /**
     * Registra una pista real. Si `incrementPlayCount == false`, solo actualiza la carátula
     * guardada cuando llega después del cambio de metadatos.
     */
    fun recordTrack(
        title: String,
        artist: String,
        albumArt: Bitmap?,
        incrementPlayCount: Boolean
    ) {
        if (!isRecordableTrack(title, artist, isSampleData = false)) return
        val key = normalizeTrackKey(title, artist)
        val snapshotArt = albumArt?.let { runCatching { it.copy(it.config ?: Bitmap.Config.ARGB_8888, false) }.getOrNull() }
        val nowMs = System.currentTimeMillis()

        scope.launch {
            var savedFileName: String? = null
            if (snapshotArt != null) {
                savedFileName = saveThumbnail(key, snapshotArt)
                snapshotArt.recycle()
            }

            val updated = recordTrackInHistory(
                existing = _history.value,
                title = title,
                artist = artist,
                nowMs = nowMs,
                artFileName = savedFileName,
                incrementPlayCount = incrementPlayCount,
                maxItems = MAX_MUSIC_HISTORY_ITEMS
            )
            _history.value = updated
            saveMetadataToDisk(updated)
            pruneOrphanArtFiles(updated)

            if (savedFileName != null) {
                loadSingleBitmap(key, savedFileName)?.let { bmp ->
                    _artBitmaps.value = _artBitmaps.value + (key to bmp)
                }
            }
        }
    }

    private fun loadFromDisk() {
        if (!historyFile.exists()) return
        val parsed = runCatching {
            val raw = historyFile.readText()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val artist = obj.optString("artist")
                    val playCount = obj.optInt("playCount", 1).coerceAtLeast(1)
                    val lastPlayedMs = obj.optLong("lastPlayedMs", 0L)
                    val artFile = obj.optString("artFileName").takeIf { it.isNotBlank() }
                    add(
                        MusicHistoryEntry(
                            id = id,
                            title = title,
                            artist = artist,
                            playCount = playCount,
                            lastPlayedMs = lastPlayedMs,
                            artFileName = artFile
                        )
                    )
                }
            }
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Historial", "Error leyendo music_history.json", err)
        }.getOrElse { emptyList() }

        val sorted = sortHistoryForGrid(parsed).take(MAX_MUSIC_HISTORY_ITEMS)
        _history.value = sorted

        val loadedMaps = mutableMapOf<String, Bitmap>()
        sorted.forEach { entry ->
            val fileName = entry.artFileName ?: return@forEach
            loadSingleBitmap(entry.id, fileName)?.let { bmp ->
                loadedMaps[entry.id] = bmp
            }
        }
        _artBitmaps.value = loadedMaps
    }

    private fun saveMetadataToDisk(entries: List<MusicHistoryEntry>) {
        runCatching {
            val arr = JSONArray()
            entries.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("title", entry.title)
                        put("artist", entry.artist)
                        put("playCount", entry.playCount)
                        put("lastPlayedMs", entry.lastPlayedMs)
                        if (!entry.artFileName.isNullOrBlank()) {
                            put("artFileName", entry.artFileName)
                        }
                    }
                )
            }
            historyFile.writeText(arr.toString())
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Historial", "Error guardando music_history.json", err)
        }
    }

    private fun saveThumbnail(key: String, source: Bitmap): String? {
        return runCatching {
            if (!artDir.exists()) artDir.mkdirs()
            val maxDim = max(source.width, source.height).coerceAtLeast(1)
            val scaled = if (maxDim > ART_MAX_DIMENSION_PX) {
                val scale = ART_MAX_DIMENSION_PX.toFloat() / maxDim.toFloat()
                val w = (source.width * scale).toInt().coerceAtLeast(1)
                val h = (source.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(source, w, h, true)
            } else {
                source
            }
            val fileName = "art_${abs(key.hashCode()).toString(16)}.jpg"
            val outFile = File(artDir, fileName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            if (scaled !== source) {
                scaled.recycle()
            }
            fileName
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Historial", "Error guardando miniatura de carátula", err)
        }.getOrNull()
    }

    private fun loadSingleBitmap(key: String, fileName: String): Bitmap? {
        val file = File(artDir, fileName)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    private fun pruneOrphanArtFiles(entries: List<MusicHistoryEntry>) {
        if (!artDir.exists()) return
        val kept = entries.mapNotNull { it.artFileName }.toSet()
        val keptIds = entries.map { it.id }.toSet()
        runCatching {
            artDir.listFiles()?.forEach { file ->
                if (!kept.contains(file.name)) {
                    file.delete()
                }
            }
            _artBitmaps.value = _artBitmaps.value.filterKeys { it in keptIds }
        }
    }
}
