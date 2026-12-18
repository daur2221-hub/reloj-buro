package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import android.os.Process
import androidx.core.content.ContextCompat
import com.example.model.MusicLightPalette
import com.example.model.MusicLightStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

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
 * Extrae energía de graves (~60–240 Hz) y energía RMS general de un bloque PCM 16-bit mono.
 */
fun computeAudioBlockEnergy(samples: ShortArray, count: Int): Pair<Float, Float> {
    if (count <= 0) return 0.02f to 0.02f
    var dc = 0f
    var lp1 = 0f
    var lp2 = 0f
    var fullSqSum = 0.0
    var bassSqSum = 0.0

    for (i in 0 until count) {
        val raw = samples[i] / 32768f
        dc = dc * 0.995f + raw * 0.005f
        val x = raw - dc
        lp1 = lp1 * 0.85f + x * 0.15f
        lp2 = lp2 * 0.85f + lp1 * 0.15f
        fullSqSum += (x * x).toDouble()
        bassSqSum += (lp2 * lp2).toDouble()
    }

    val fullRms = sqrt(fullSqSum / count.toDouble()).toFloat()
    val bassRms = sqrt(bassSqSum / count.toDouble()).toFloat()
    val normalizedBass = (bassRms * 11f).coerceIn(0.02f, 1.0f)
    val normalizedFull = (fullRms * 8f).coerceIn(0.02f, 1.0f)
    return normalizedBass to normalizedFull
}

/**
 * Reactor de música al beat (golpe/grave) para la tira LED:
 * 1. Intenta primero Visualizer(0) sobre el stream de salida del sistema.
 * 2. Si Visualizer(0) está bloqueado por ColorOS/vendor, cae automáticamente a captura real
 *    con micrófono (AudioRecord) escuchando el ambiente para detectar golpes y graves reales.
 * 3. Solo usa pulso simulado como respaldo si falta permiso RECORD_AUDIO o fallan ambas rutas.
 */
class MusicLightReactor(private val context: Context) {

    private var visualizer: Visualizer? = null
    private var audioRecord: AudioRecord? = null
    private var micCaptureThread: Thread? = null

    @Volatile
    private var isMicCapturing = false

    private val _isRealAudioActive = MutableStateFlow(false)
    val isRealAudioActive: StateFlow<Boolean> = _isRealAudioActive.asStateFlow()

    private val _modeStatusText = MutableStateFlow("Sin iniciar")
    val modeStatusText: StateFlow<String> = _modeStatusText.asStateFlow()

    @Volatile
    private var latestBassEnergy: Float? = null

    @Volatile
    private var latestWaveformEnergy: Float? = null

    private var rollingBassAvg = 0.12f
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
            _modeStatusText.value = "Pulso simulado (falta permiso de audio en Ajustes)"
            AppDiagnosticLogger.logInfo(
                "Luces Música",
                "Permiso RECORD_AUDIO no concedido; usando pulso simulado."
            )
            return
        }

        val visualizerResult = tryStartVisualizer()
        if (visualizerResult == null) {
            _isRealAudioActive.value = true
            _modeStatusText.value = "Audio real (sistema)"
            return
        }

        val visFullMsg = formatFullThrowable(visualizerResult)
        AppDiagnosticLogger.logError(
            "Luces Música",
            "Visualizer(0) bloqueado [$visFullMsg]; cambiando a ruta real con micrófono (AudioRecord).",
            visualizerResult
        )

        val micFailure = tryStartMicrophoneCapture()
        if (micFailure == null) {
            _isRealAudioActive.value = true
            _modeStatusText.value = "Audio real (micrófono)"
            return
        }

        _isRealAudioActive.value = false
        val micDetail = formatFullThrowable(micFailure).take(90)
        _modeStatusText.value = "Pulso simulado (Visualizer y micrófono bloqueados: $micDetail)"
        AppDiagnosticLogger.logError(
            "Luces Música",
            "Fallo ruta alternativa AudioRecord [$micDetail]; usando pulso simulado.",
            micFailure
        )
    }

    private fun tryStartVisualizer(): Throwable? {
        val range = runCatching { Visualizer.getCaptureSizeRange() }.getOrElse { intArrayOf(128, 1024) }
        val candidateSizes = listOf(
            256.coerceIn(range[0], range[1]),
            512.coerceIn(range[0], range[1]),
            range[0]
        ).distinct()

        var lastError: Throwable? = null
        var activeCaptureSize = candidateSizes.first()
        var activeRate = 0

        for (size in candidateSizes) {
            val attempt = runCatching {
                val vis = Visualizer(0)
                vis.enabled = false
                vis.captureSize = size
                val rate = Visualizer.getMaxCaptureRate().coerceIn(1_000, 20_000)
                val status = vis.setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            var sumAbs = 0f
                            val step = (waveform.size / 64).coerceAtLeast(1)
                            var count = 0
                            var idx = 0
                            while (idx < waveform.size) {
                                val sample = (waveform[idx].toInt() and 0xFF) - 128
                                sumAbs += abs(sample)
                                count++
                                idx += step
                            }
                            if (count > 0) {
                                val avgAmp = sumAbs / count.toFloat()
                                latestWaveformEnergy = (avgAmp / 44f).coerceIn(0.04f, 1.0f)
                            }
                        }

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 12) return
                            var bassSum = 0f
                            val maxBassBin = minOf(4, fft.size / 2 - 1).coerceAtLeast(1)
                            for (i in 1..maxBassBin) {
                                val re = fft[2 * i].toFloat()
                                val im = fft[2 * i + 1].toFloat()
                                val weight = if (i <= 2) 1.35f else 0.85f
                                bassSum += hypot(re, im) * weight
                            }
                            val avgMag = bassSum / maxBassBin
                            latestBassEnergy = (avgMag / 58f).coerceIn(0.04f, 1.0f)
                        }
                    },
                    rate,
                    true,
                    true
                )
                if (status != Visualizer.SUCCESS) {
                    vis.release()
                    error("setDataCaptureListener retornó código $status")
                }
                val enableStatus = vis.setEnabled(true)
                if (enableStatus != Visualizer.SUCCESS && !vis.enabled) {
                    vis.release()
                    error("setEnabled(true) retornó código $enableStatus")
                }
                visualizer = vis
                activeCaptureSize = size
                activeRate = rate
                true
            }
            if (attempt.isSuccess) {
                AppDiagnosticLogger.logInfo(
                    "Luces Música",
                    "Visualizer(0) real iniciado (captureSize=$activeCaptureSize, rate=${activeRate}mHz)."
                )
                return null
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }
        return lastError ?: IllegalStateException("Visualizer(0) no disponible")
    }

    @SuppressLint("MissingPermission")
    private fun tryStartMicrophoneCapture(): Throwable? {
        val sampleRate = 16_000
        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            return IllegalStateException("AudioRecord.getMinBufferSize retornó $minBufBytes")
        }

        val bufferBytes = maxOf(minBufBytes, 2048)
        val sources = listOf(
            MediaRecorder.AudioSource.MIC to "MIC",
            MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION",
            MediaRecorder.AudioSource.DEFAULT to "DEFAULT"
        )

        var lastError: Throwable? = null
        for ((source, sourceLabel) in sources) {
            val attempt = runCatching {
                val record = AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    record.release()
                    error("AudioRecord($sourceLabel) estado=${record.state} sin inicializar")
                }
                record.startRecording()
                if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    record.release()
                    error("AudioRecord($sourceLabel) no pudo iniciar grabación (estado=${record.recordingState})")
                }

                audioRecord = record
                isMicCapturing = true
                micCaptureThread = Thread({
                    Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                    val readShorts = ShortArray(512)
                    while (isMicCapturing) {
                        val readCount = runCatching {
                            record.read(readShorts, 0, readShorts.size)
                        }.getOrDefault(-1)
                        if (readCount > 0) {
                            val (bass, full) = computeAudioBlockEnergy(readShorts, readCount)
                            latestBassEnergy = bass
                            latestWaveformEnergy = full
                        } else if (readCount < 0) {
                            break
                        }
                    }
                }, "buro-mic-beat").apply {
                    isDaemon = true
                    start()
                }
                AppDiagnosticLogger.logInfo(
                    "Luces Música",
                    "AudioRecord micrófono activo ($sourceLabel, ${sampleRate}Hz, buf=$bufferBytes)."
                )
                true
            }
            if (attempt.isSuccess) {
                return null
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }
        return lastError ?: IllegalStateException("No se pudo abrir AudioRecord")
    }

    private fun formatFullThrowable(t: Throwable): String {
        val causeText = t.cause?.let { " | causa: ${it.javaClass.name}: ${it.message.orEmpty()}" }.orEmpty()
        return "${t.javaClass.name}: ${t.message ?: "(sin mensaje)"}$causeText"
    }

    fun stop() {
        isMicCapturing = false
        micCaptureThread?.interrupt()
        micCaptureThread = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null

        latestBassEnergy = null
        latestWaveformEnergy = null
        rollingBassAvg = 0.12f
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
        val realEnergy = latestBassEnergy ?: latestWaveformEnergy

        if (_isRealAudioActive.value && realEnergy != null) {
            rollingBassAvg = (rollingBassAvg * 0.90f + realEnergy * 0.10f).coerceAtLeast(0.03f)
            val thresholdFactor = (1.30f - (sens - 0.5f) * 0.24f).coerceIn(1.04f, 1.44f)
            val minEnergyGate = ((if (audioRecord != null) 0.055f else 0.18f) / sens).coerceIn(0.03f, 0.40f)
            val cooldownMs = if (style == MusicLightStyle.PARTY) 160L else 290L

            val isBeatHit = realEnergy > rollingBassAvg * thresholdFactor &&
                realEnergy > minEnergyGate &&
                (nowMs - lastBeatMs) >= cooldownMs

            if (isBeatHit) {
                lastBeatMs = nowMs
                beatEnvelope = (0.74f + 0.26f * sens).coerceIn(0.75f, 1.0f)
                if (safePalette.size > 1) {
                    paletteIndex = (paletteIndex + 1) % safePalette.size
                }
            } else {
                val decay = if (style == MusicLightStyle.PARTY) 0.78f else 0.89f
                val floor = if (style == MusicLightStyle.CHILL) 0.28f else 0.14f
                beatEnvelope = maxOf(floor, beatEnvelope * decay)
            }
        } else if (isMusicPlaying) {
            // Respaldo determinista solo cuando falta permiso o fallaron Visualizer y micrófono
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
