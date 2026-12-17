package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Extrae una paleta determinista de 2-3 colores armónicos de la carátula o de los colores elegidos.
 * Nunca genera colores arcoíris aleatorios.
 */
fun deriveBeatPalette(
    albumArt: Bitmap?,
    paletteMode: MusicLightPalette,
    primaryColorArgb: Int,
    secondaryColorArgb: Int
): List<Int> {
    if (paletteMode == MusicLightPalette.WARM) {
        return listOf(0xFFFF9838.toInt(), 0xFFFF6E40.toInt(), 0xFFFFC168.toInt())
    }
    if (paletteMode == MusicLightPalette.CUSTOM || albumArt == null || albumArt.width <= 0 || albumArt.height <= 0) {
        val mid = blendArgb(primaryColorArgb, secondaryColorArgb, 0.5f)
        return listOf(primaryColorArgb, secondaryColorArgb, mid).distinct()
    }

    return runCatching {
        val hsv = FloatArray(3)
        val buckets = LinkedHashMap<Int, Pair<Int, Float>>() // hueBucket -> (color, score)
        val stepX = (albumArt.width / 10).coerceAtLeast(1)
        val stepY = (albumArt.height / 10).coerceAtLeast(1)

        var y = stepY / 2
        while (y < albumArt.height) {
            var x = stepX / 2
            while (x < albumArt.width) {
                val pixel = albumArt.getPixel(x, y)
                if (Color.alpha(pixel) >= 180) {
                    Color.colorToHSV(pixel, hsv)
                    val sat = hsv[1]
                    val valBri = hsv[2]
                    if (sat >= 0.22f && valBri in 0.20f..0.96f) {
                        val bucket = ((hsv[0] / 36f).toInt()).coerceIn(0, 9)
                        val score = sat * 1.4f + valBri * 0.5f
                        val prev = buckets[bucket]
                        if (prev == null || score > prev.second) {
                            hsv[1] = hsv[1].coerceIn(0.45f, 0.92f)
                            hsv[2] = hsv[2].coerceIn(0.72f, 1.0f)
                            buckets[bucket] = Color.HSVToColor(hsv) to score
                        }
                    }
                }
                x += stepX
            }
            y += stepY
        }

        val sorted = buckets.values
            .sortedByDescending { it.second }
            .map { it.first }
            .take(3)

        if (sorted.isEmpty()) {
            listOf(primaryColorArgb, secondaryColorArgb)
        } else if (sorted.size == 1) {
            val sole = sorted.first()
            listOf(sole, blendArgb(sole, 0xFFFFB74D.toInt(), 0.38f))
        } else {
            sorted
        }
    }.getOrElse {
        listOf(primaryColorArgb, secondaryColorArgb)
    }
}

private fun blendArgb(a: Int, b: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val r = (((a shr 16) and 0xFF) + (((b shr 16) and 0xFF) - ((a shr 16) and 0xFF)) * f).toInt()
    val g = (((a shr 8) and 0xFF) + (((b shr 8) and 0xFF) - ((a shr 8) and 0xFF)) * f).toInt()
    val bl = ((a and 0xFF) + ((b and 0xFF) - (a and 0xFF)) * f).toInt()
    return (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (bl and 0xFF)
}

/**
 * Reactor de música al beat (golpe/grave) para la tira LED:
 * - Usa Visualizer(0) analizando graves bajos (~40–240 Hz) para detectar golpes reales.
 * - Mantiene promedio móvil + detector de pico (beat punch) para cambiar de color dentro de
 *   la paleta elegida o derivada de la carátula, sin colores arcoíris aleatorios.
 */
class MusicLightReactor(private val context: Context) {

    private var visualizer: Visualizer? = null

    private val _isRealAudioActive = MutableStateFlow(false)
    val isRealAudioActive: StateFlow<Boolean> = _isRealAudioActive.asStateFlow()

    private val _modeStatusText = MutableStateFlow("Sin iniciar")
    val modeStatusText: StateFlow<String> = _modeStatusText.asStateFlow()

    @Volatile
    private var latestBassEnergy: Float? = null

    private var rollingBassAvg = 0.22f
    private var beatEnvelope = 0.35f
    private var lastBeatMs = 0L
    private var paletteIndex = 0
    private var currentDisplayColor: Int? = null
    private var simulatedBeatAccumMs = 0L

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        stop()
        if (!hasAudioPermission()) {
            _isRealAudioActive.value = false
            _modeStatusText.value = "Pulso simulado (falta permiso de audio)"
            return
        }

        val created = runCatching {
            val range = Visualizer.getCaptureSizeRange()
            val desiredSize = 512.coerceIn(range[0], range[1])
            val vis = Visualizer(0).apply {
                captureSize = desiredSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 12) return
                            // Sub-bass & kick region (~40 - 260 Hz)
                            var bassSum = 0f
                            val maxBassBin = minOf(4, fft.size / 2 - 1).coerceAtLeast(1)
                            for (i in 1..maxBassBin) {
                                val re = fft[2 * i].toFloat()
                                val im = fft[2 * i + 1].toFloat()
                                // Weight lowest bins heavier to isolate kick/bass hits
                                val weight = if (i <= 2) 1.35f else 0.85f
                                bassSum += hypot(re, im) * weight
                            }
                            val avgMag = bassSum / maxBassBin
                            latestBassEnergy = (avgMag / 62f).coerceIn(0.05f, 1.0f)
                        }
                    },
                    Visualizer.getMaxCaptureRate().coerceAtMost(20_000),
                    false,
                    true
                )
                enabled = true
            }
            visualizer = vis
            true
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Luces Música", "Visualizer real no disponible; usando pulso simulado", err)
        }.getOrDefault(false)

        if (created) {
            _isRealAudioActive.value = true
            _modeStatusText.value = "Audio real al beat activo"
        } else {
            _isRealAudioActive.value = false
            _modeStatusText.value = "Pulso simulado (Visualizer bloqueado)"
        }
    }

    fun stop() {
        latestBassEnergy = null
        rollingBassAvg = 0.22f
        beatEnvelope = 0.35f
        lastBeatMs = 0L
        currentDisplayColor = null
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        _isRealAudioActive.value = false
    }

    /**
     * Calcula el color y nivel del siguiente frame (~34–40 ms) siguiendo el beat dentro
     * de [paletteColors] sin colores random.
     */
    fun nextBeatFrame(
        isMusicPlaying: Boolean,
        baseBrightness: Float,
        paletteColors: List<Int>,
        style: MusicLightStyle,
        sensitivity: Float,
        tickIntervalMs: Long
    ): Pair<Int, Float> {
        val safePalette = paletteColors.ifEmpty { listOf(0xFFFF9838.toInt()) }
        val nowMs = System.currentTimeMillis()
        val sens = sensitivity.coerceIn(0.5f, 1.6f)
        val realBass = latestBassEnergy

        if (_isRealAudioActive.value && realBass != null) {
            rollingBassAvg = rollingBassAvg * 0.90f + realBass * 0.10f
            val thresholdFactor = (1.34f - (sens - 0.5f) * 0.24f).coerceIn(1.06f, 1.48f)
            val minEnergyGate = (0.26f / sens).coerceIn(0.12f, 0.45f)
            val cooldownMs = if (style == MusicLightStyle.PARTY) 165L else 300L

            val isBeatHit = realBass > rollingBassAvg * thresholdFactor &&
                realBass > minEnergyGate &&
                (nowMs - lastBeatMs) >= cooldownMs

            if (isBeatHit) {
                lastBeatMs = nowMs
                beatEnvelope = (0.72f + 0.28f * sens).coerceIn(0.75f, 1.0f)
                if (safePalette.size > 1) {
                    paletteIndex = (paletteIndex + 1) % safePalette.size
                }
            } else {
                val decay = if (style == MusicLightStyle.PARTY) 0.78f else 0.89f
                val floor = if (style == MusicLightStyle.CHILL) 0.30f else 0.16f
                beatEnvelope = maxOf(floor, beatEnvelope * decay)
            }
        } else if (isMusicPlaying) {
            // Deterministic 118 BPM fallback when hardware blocks Visualizer
            simulatedBeatAccumMs += tickIntervalMs
            val beatPeriodMs = if (style == MusicLightStyle.PARTY) 508L else 760L
            if (simulatedBeatAccumMs >= beatPeriodMs) {
                simulatedBeatAccumMs = 0L
                beatEnvelope = 0.92f
                if (safePalette.size > 1) {
                    paletteIndex = (paletteIndex + 1) % safePalette.size
                }
            } else {
                val decay = if (style == MusicLightStyle.PARTY) 0.82f else 0.91f
                beatEnvelope = maxOf(0.28f, beatEnvelope * decay)
            }
        } else {
            beatEnvelope = maxOf(0.22f, beatEnvelope * 0.92f)
        }

        val targetColor = safePalette[paletteIndex % safePalette.size]
        val prevColor = currentDisplayColor ?: targetColor
        val colorLerpRate = if (style == MusicLightStyle.PARTY) 0.34f else 0.14f
        val nextColor = blendArgb(prevColor, targetColor, colorLerpRate)
        currentDisplayColor = nextColor

        val minFloor = if (style == MusicLightStyle.CHILL) 0.32f else 0.15f
        val level = (baseBrightness * (minFloor + (1f - minFloor) * beatEnvelope)).coerceIn(0.08f, 1f)
        return nextColor to level
    }
}
