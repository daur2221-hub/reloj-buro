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
 * Garantiza separación angular mínima entre tonos para que cada golpe del ritmo se distinga
 * claramente (sin colores aleatorios ni tonos apagados).
 */
fun deriveBeatPalette(
    albumArt: Bitmap?,
    paletteMode: MusicLightPalette,
    primaryColorArgb: Int,
    secondaryColorArgb: Int
): List<Int> {
    if (paletteMode == MusicLightPalette.WARM) {
        return listOf(0xFFFF9124.toInt(), 0xFFFF4D2E.toInt(), 0xFFFFC857.toInt())
    }
    if (paletteMode == MusicLightPalette.CUSTOM || albumArt == null || albumArt.width <= 0 || albumArt.height <= 0) {
        val primary = boostLedColor(primaryColorArgb, minSat = 0.65f, minBri = 0.90f)
        val secondary = boostLedColor(secondaryColorArgb, minSat = 0.65f, minBri = 0.90f)
        val accentShift = if (hueDistanceDeg(primary, secondary) >= 40f) {
            shiftHueColor(primary, 155f, minSat = 0.78f, minBri = 1.0f)
        } else {
            shiftHueColor(primary, 120f, minSat = 0.80f, minBri = 1.0f)
        }
        return listOf(primary, secondary, accentShift).distinct()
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
                    if (sat >= 0.24f && valBri in 0.22f..0.98f) {
                        val bucket = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                        val score = sat * 1.55f + valBri * 0.45f
                        val prev = buckets[bucket]
                        if (prev == null || score > prev.second) {
                            hsv[1] = hsv[1].coerceIn(0.66f, 0.96f)
                            hsv[2] = hsv[2].coerceIn(0.86f, 1.0f)
                            buckets[bucket] = Color.HSVToColor(hsv) to score
                        }
                    }
                }
                x += stepX
            }
            y += stepY
        }

        val ranked = buckets.values.sortedByDescending { it.second }.map { it.first }
        val distinctHarmonic = mutableListOf<Int>()
        for (candidate in ranked) {
            if (distinctHarmonic.none { existing -> hueDistanceDeg(existing, candidate) < 42f }) {
                distinctHarmonic += candidate
                if (distinctHarmonic.size >= 3) break
            }
        }

        when (distinctHarmonic.size) {
            0 -> {
                val p = boostLedColor(primaryColorArgb, minSat = 0.72f, minBri = 0.94f)
                val s = boostLedColor(secondaryColorArgb, minSat = 0.72f, minBri = 0.94f)
                val c = shiftHueColor(p, 145f, minSat = 0.80f, minBri = 1.0f)
                listOf(p, s, c).distinct()
            }
            1 -> {
                val sole = distinctHarmonic.first()
                val splitCompA = shiftHueColor(sole, 135f, minSat = 0.80f, minBri = 1.0f)
                val splitCompB = shiftHueColor(sole, -125f, minSat = 0.76f, minBri = 0.96f)
                listOf(sole, splitCompA, splitCompB).distinct()
            }
            2 -> {
                val first = distinctHarmonic[0]
                val second = distinctHarmonic[1]
                val third = shiftHueColor(first, 150f, minSat = 0.78f, minBri = 1.0f)
                if (hueDistanceDeg(second, third) >= 35f && hueDistanceDeg(first, third) >= 35f) {
                    listOf(first, second, third)
                } else {
                    distinctHarmonic
                }
            }
            else -> distinctHarmonic
        }
    }.getOrElse {
        listOf(
            boostLedColor(primaryColorArgb, minSat = 0.70f, minBri = 0.92f),
            boostLedColor(secondaryColorArgb, minSat = 0.70f, minBri = 0.92f)
        )
    }
}

private fun hueDistanceDeg(colorA: Int, colorB: Int): Float {
    val hsvA = FloatArray(3)
    val hsvB = FloatArray(3)
    Color.colorToHSV(colorA, hsvA)
    Color.colorToHSV(colorB, hsvB)
    val diff = abs(hsvA[0] - hsvB[0])
    return minOf(diff, 360f - diff)
}

private fun boostLedColor(colorArgb: Int, minSat: Float, minBri: Float): Int {
    val hsv = FloatArray(3)
    Color.colorToHSV(colorArgb, hsv)
    hsv[1] = if (hsv[1] < 0.08f) hsv[1] else maxOf(hsv[1], minSat).coerceIn(0f, 0.96f)
    hsv[2] = maxOf(hsv[2], minBri).coerceIn(0f, 1.0f)
    return Color.HSVToColor(hsv)
}

private fun shiftHueColor(colorArgb: Int, deltaDeg: Float, minSat: Float, minBri: Float): Int {
    val hsv = FloatArray(3)
    Color.colorToHSV(colorArgb, hsv)
    hsv[0] = ((hsv[0] + deltaDeg) % 360f + 360f) % 360f
    hsv[1] = maxOf(hsv[1], minSat).coerceIn(0.65f, 0.96f)
    hsv[2] = maxOf(hsv[2], minBri).coerceIn(0.84f, 1.0f)
    return Color.HSVToColor(hsv)
}

private fun blendArgb(a: Int, b: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val r = (((a shr 16) and 0xFF) + (((b shr 16) and 0xFF) - ((a shr 16) and 0xFF)) * f).toInt()
    val g = (((a shr 8) and 0xFF) + (((b shr 8) and 0xFF) - ((a shr 8) and 0xFF)) * f).toInt()
    val bl = ((a and 0xFF) + ((b and 0xFF) - (a and 0xFF)) * f).toInt()
    return (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (bl and 0xFF)
}

data class AudioBeatMetrics(
    val subBassEnergy: Float,
    val midVoiceEnergy: Float,
    val fullEnergy: Float
)

/**
 * Analiza un bloque PCM 16-bit mono (16 kHz) separando:
 * - Sub-graves de bombo/bajo (~45–140 Hz) mediante pasa-bajos doble de pendiente pronunciada.
 * - Banda de voz y ruido ambiente (~220–2400 Hz) para rechazar habla y ruido de cuarto.
 * - RMS general de señal completa.
 */
fun analyzeAudioBlockForBeat(samples: ShortArray, count: Int): AudioBeatMetrics {
    if (count <= 0) return AudioBeatMetrics(0.01f, 0.01f, 0.01f)
    var dc = 0f
    var subLp1 = 0f
    var subLp2 = 0f
    var rumbleLp = 0f

    var prevX = 0f
    var voiceHp1 = 0f
    var prevVoiceHp1 = 0f
    var voiceHp2 = 0f
    var midLp = 0f

    var fullSqSum = 0.0
    var subBassSqSum = 0.0
    var midVoiceSqSum = 0.0

    for (i in 0 until count) {
        val raw = samples[i] / 32768f
        dc = dc * 0.995f + raw * 0.005f
        val x = raw - dc

        // Sub-grave (~45–140 Hz a 16 kHz): corte doble para atenuar voz (>220 Hz)
        subLp1 = subLp1 * 0.948f + x * 0.052f
        subLp2 = subLp2 * 0.948f + subLp1 * 0.052f
        rumbleLp = rumbleLp * 0.988f + subLp2 * 0.012f
        val subKick = subLp2 - rumbleLp

        // Banda media/voz (~280–2400 Hz): pasa-altos doble real + pasa-bajos (sin cancelación de fase)
        voiceHp1 = 0.90f * (voiceHp1 + x - prevX)
        prevX = x
        voiceHp2 = 0.90f * (voiceHp2 + voiceHp1 - prevVoiceHp1)
        prevVoiceHp1 = voiceHp1
        midLp = midLp * 0.52f + voiceHp2 * 0.48f

        fullSqSum += (x * x).toDouble()
        subBassSqSum += (subKick * subKick).toDouble()
        midVoiceSqSum += (midLp * midLp).toDouble()
    }

    val fullRms = sqrt(fullSqSum / count.toDouble()).toFloat()
    val subBassRms = sqrt(subBassSqSum / count.toDouble()).toFloat()
    val midVoiceRms = sqrt(midVoiceSqSum / count.toDouble()).toFloat()

    val subBassEnergy = (subBassRms * 14.0f).coerceIn(0.01f, 1.0f)
    val midVoiceEnergy = (midVoiceRms * 9.5f).coerceIn(0.01f, 1.0f)
    val fullEnergy = (fullRms * 8.0f).coerceIn(0.01f, 1.0f)
    return AudioBeatMetrics(
        subBassEnergy = subBassEnergy,
        midVoiceEnergy = midVoiceEnergy,
        fullEnergy = fullEnergy
    )
}

/**
 * Extrae energía de sub-graves (~45–140 Hz) y energía RMS general de un bloque PCM 16-bit mono.
 */
fun computeAudioBlockEnergy(samples: ShortArray, count: Int): Pair<Float, Float> {
    val metrics = analyzeAudioBlockForBeat(samples, count)
    return metrics.subBassEnergy to metrics.fullEnergy
}

/**
 * Reactor de música al beat (golpe/grave) para la tira LED:
 * 1. Intenta primero Visualizer(0) sobre el stream de salida del sistema.
 * 2. Si Visualizer(0) está bloqueado por ColorOS/vendor, cae automáticamente a captura real
 *    con micrófono (AudioRecord) escuchando el ambiente y filtrando sub-graves/golpes reales
 *    mientras rechaza voz y ruido ambiente.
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

    private val _isIdleBreathingFallback = MutableStateFlow(false)
    val isIdleBreathingFallback: StateFlow<Boolean> = _isIdleBreathingFallback.asStateFlow()

    private val _beatHitCount = MutableStateFlow(0)
    val beatHitCount: StateFlow<Int> = _beatHitCount.asStateFlow()

    @Volatile
    private var latestBassEnergy: Float? = null

    @Volatile
    private var latestMidVoiceEnergy: Float? = null

    @Volatile
    private var latestWaveformEnergy: Float? = null

    private var rollingBassAvg = 0.10f
    private var shortBassFloor = 0.06f
    private var noiseFloor = 0.04f
    private var beatEnvelope = 0.30f
    private var lastBeatMs = 0L
    private var lastAcceptedKickStrength = 0f
    private var estimatedBeatPeriodMs = 520f
    private var lastMusicActivityMs = 0L
    private var sustainedMusicTicks = 0
    private var idleBreathPhase = 0.0
    private var vocalBreathPhase = 0.0
    private var beatCounter = 0
    private var paletteIndex = 0
    private var currentDisplayColor: Int? = null
    private var simulatedBeatAccumMs = 0L

    companion object {
        const val NO_MUSIC_BREATHING_TIMEOUT_MS = 4 * 60_000L // 4 min (rango 3–5 min)
        private const val VOCAL_FALLBACK_AFTER_NO_BEAT_MS = 1_350L
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        stop()
        lastMusicActivityMs = System.currentTimeMillis()
        _isIdleBreathingFallback.value = false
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
                            val metrics = analyzeAudioBlockForBeat(readShorts, readCount)
                            latestBassEnergy = metrics.subBassEnergy
                            latestMidVoiceEnergy = metrics.midVoiceEnergy
                            latestWaveformEnergy = metrics.fullEnergy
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
        latestMidVoiceEnergy = null
        latestWaveformEnergy = null
        rollingBassAvg = 0.10f
        shortBassFloor = 0.06f
        noiseFloor = 0.04f
        beatEnvelope = 0.30f
        lastBeatMs = 0L
        lastAcceptedKickStrength = 0f
        estimatedBeatPeriodMs = 520f
        lastMusicActivityMs = 0L
        sustainedMusicTicks = 0
        idleBreathPhase = 0.0
        vocalBreathPhase = 0.0
        beatCounter = 0
        currentDisplayColor = null
        _isIdleBreathingFallback.value = false
        _beatHitCount.value = 0
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        _isRealAudioActive.value = false
    }

    /**
     * Evalúa si un frame contiene un golpe rítmico principal (bombo/sub-grave) y no voz,
     * ruido ambiente ni un ritmo secundario encimado sobre el golpe anterior.
     */
    internal fun isMusicalBeatFrame(
        subBass: Float,
        midVoice: Float?,
        style: MusicLightStyle,
        sensitivity: Float,
        nowMs: Long
    ): Pair<Boolean, Boolean> {
        val sens = sensitivity.coerceIn(0.5f, 1.6f)
        val maxAllowedVoiceRatio = if (style == MusicLightStyle.PARTY) 1.08f else 0.96f
        val isVoiceDominated = midVoice != null && midVoice > subBass * maxAllowedVoiceRatio

        val thresholdFactor = (1.38f - (sens - 0.5f) * 0.24f).coerceIn(1.12f, 1.48f)
        val minKickFloor = ((if (midVoice != null) 0.10f else 0.20f) / sens).coerceIn(0.06f, 0.36f)
        val onsetGate = (0.028f / sens).coerceIn(0.014f, 0.060f)

        val elapsedSinceLastBeat = nowMs - lastBeatMs
        val baseCooldownMs = if (style == MusicLightStyle.PARTY) 280L else 400L
        // Ventana de bloqueo dinámica: evita encimar golpes secundarios sobre el beat principal
        val beatPriorityLockMs = (estimatedBeatPeriodMs * 0.68f).toLong().coerceIn(baseCooldownMs, 560L)
        val inSecondaryOverlapWindow = lastBeatMs > 0L && elapsedSinceLastBeat in baseCooldownMs until beatPriorityLockMs
        val isStrongerPrimaryOverride = inSecondaryOverlapWindow && subBass > lastAcceptedKickStrength * 1.18f

        val onsetDelta = subBass - shortBassFloor
        val passesTiming = lastBeatMs == 0L ||
            elapsedSinceLastBeat >= beatPriorityLockMs ||
            isStrongerPrimaryOverride

        val hit = !isVoiceDominated &&
            subBass > rollingBassAvg * thresholdFactor &&
            subBass > maxOf(minKickFloor, noiseFloor * 1.42f) &&
            onsetDelta > onsetGate &&
            passesTiming
        return hit to isVoiceDominated
    }

    /**
     * Evalúa si el reactor debe entrar en respiración suave de espera tras pasar
     * [timeoutMs] (default 4 min) sin detectar música activa.
     */
    internal fun shouldEnterIdleBreathing(
        nowMs: Long,
        lastActiveMs: Long,
        timeoutMs: Long = NO_MUSIC_BREATHING_TIMEOUT_MS
    ): Boolean = lastActiveMs > 0L && (nowMs - lastActiveMs) >= timeoutMs

    /**
     * Calcula el color y nivel del siguiente frame (~34–40 ms) siguiendo el beat principal
     * dentro de [paletteColors], evitando encimados de ritmos secundarios, con respiración
     * suave en canciones sin batería/más vocales y paso a respiración calma tras 4 min sin música.
     */
    fun nextBeatFrame(
        isMusicPlaying: Boolean,
        baseBrightness: Float,
        paletteColors: List<Int>,
        style: MusicLightStyle,
        sensitivity: Float,
        tickIntervalMs: Long,
        nowMsOverride: Long? = null
    ): Pair<Int, Float> {
        val safePalette = paletteColors.ifEmpty { listOf(0xFFFF9124.toInt()) }
        val nowMs = nowMsOverride ?: System.currentTimeMillis()
        if (lastMusicActivityMs == 0L) lastMusicActivityMs = nowMs
        val sens = sensitivity.coerceIn(0.5f, 1.6f)
        val subBass = latestBassEnergy ?: latestWaveformEnergy
        val midVoice = latestMidVoiceEnergy
        val fullEnergy = latestWaveformEnergy ?: subBass ?: 0f

        var hadBeatOrMusicThisTick = isMusicPlaying
        var usedVocalBreathing = false
        val wasIdleBreathing = _isIdleBreathingFallback.value

        if (_isRealAudioActive.value && subBass != null) {
            noiseFloor = if (subBass < noiseFloor) {
                noiseFloor * 0.85f + subBass * 0.15f
            } else {
                (noiseFloor * 0.992f + subBass * 0.008f).coerceAtMost(0.28f)
            }
            rollingBassAvg = (rollingBassAvg * 0.92f + subBass * 0.08f).coerceAtLeast(0.03f)

            val (isBeatHit, _) = isMusicalBeatFrame(
                subBass = subBass,
                midVoice = midVoice,
                style = style,
                sensitivity = sens,
                nowMs = nowMs
            )
            shortBassFloor = shortBassFloor * 0.72f + subBass * 0.28f

            if (fullEnergy > maxOf(0.11f, noiseFloor * 1.9f)) {
                sustainedMusicTicks = (sustainedMusicTicks + 1).coerceAtMost(120)
            } else {
                sustainedMusicTicks = (sustainedMusicTicks - 2).coerceAtLeast(0)
            }
            val hasSustainedMusicalBed = isMusicPlaying || sustainedMusicTicks >= 28

            if (isBeatHit) {
                val interval = if (lastBeatMs > 0L) (nowMs - lastBeatMs).toFloat() else 0f
                if (interval in 340f..980f) {
                    estimatedBeatPeriodMs = estimatedBeatPeriodMs * 0.76f + interval * 0.24f
                }
                lastBeatMs = nowMs
                lastAcceptedKickStrength = subBass
                lastMusicActivityMs = nowMs
                hadBeatOrMusicThisTick = true
                beatCounter++
                _beatHitCount.value = beatCounter
                beatEnvelope = if (style == MusicLightStyle.PARTY) {
                    1.0f
                } else {
                    (0.74f + 0.14f * sens).coerceIn(0.74f, 0.90f)
                }
                if (safePalette.size > 1) {
                    val shouldAdvanceColor = style == MusicLightStyle.PARTY || (beatCounter % 2 == 0)
                    if (shouldAdvanceColor) {
                        paletteIndex = (paletteIndex + 1) % safePalette.size
                    }
                }
            } else {
                if (hasSustainedMusicalBed) {
                    lastMusicActivityMs = nowMs
                    hadBeatOrMusicThisTick = true
                }
                val timeSinceLastBeat = nowMs - lastBeatMs
                val decay = if (style == MusicLightStyle.PARTY) 0.75f else 0.89f
                val floor = if (style == MusicLightStyle.CHILL) 0.34f else 0.12f

                if (hasSustainedMusicalBed && timeSinceLastBeat >= VOCAL_FALLBACK_AFTER_NO_BEAT_MS) {
                    // Respaldo suave para canciones acústicas o coros con más voz: respira con la
                    // música sin reaccionar de golpe a sílabas o ruido de cuarto
                    usedVocalBreathing = true
                    val step = if (style == MusicLightStyle.PARTY) 0.022 else 0.015
                    vocalBreathPhase = (vocalBreathPhase + step * (tickIntervalMs / 38.0)) % 1.0
                    val wave = ((1.0 - kotlin.math.cos(vocalBreathPhase * 2.0 * kotlin.math.PI)) / 2.0).toFloat()
                    val breathTarget = if (style == MusicLightStyle.PARTY) {
                        0.28f + 0.44f * wave
                    } else {
                        0.36f + 0.32f * wave
                    }
                    beatEnvelope = beatEnvelope * 0.84f + breathTarget * 0.16f
                } else {
                    // Decaimiento limpio del golpe principal sin encimar respuestas secundarias
                    beatEnvelope = maxOf(floor, beatEnvelope * decay)
                }
            }
        } else if (isMusicPlaying) {
            lastMusicActivityMs = nowMs
            // Respaldo determinista solo cuando falta permiso o fallaron Visualizer y micrófono
            simulatedBeatAccumMs += tickIntervalMs
            val beatPeriodMs = if (style == MusicLightStyle.PARTY) 508L else 760L
            if (simulatedBeatAccumMs >= beatPeriodMs) {
                simulatedBeatAccumMs = 0L
                beatCounter++
                beatEnvelope = if (style == MusicLightStyle.PARTY) 0.98f else 0.84f
                if (safePalette.size > 1) {
                    val shouldAdvanceColor = style == MusicLightStyle.PARTY || (beatCounter % 2 == 0)
                    if (shouldAdvanceColor) {
                        paletteIndex = (paletteIndex + 1) % safePalette.size
                    }
                }
            } else {
                val decay = if (style == MusicLightStyle.PARTY) 0.75f else 0.90f
                val floor = if (style == MusicLightStyle.CHILL) 0.34f else 0.14f
                beatEnvelope = maxOf(floor, beatEnvelope * decay)
            }
        }

        val enterIdleBreathing = !hadBeatOrMusicThisTick && shouldEnterIdleBreathing(nowMs, lastMusicActivityMs)
        _isIdleBreathingFallback.value = enterIdleBreathing
        if (enterIdleBreathing != wasIdleBreathing) {
            if (enterIdleBreathing) {
                _modeStatusText.value = "Respiración suave (sin música)"
                AppDiagnosticLogger.logInfo(
                    "Luces Música",
                    "4 min sin detectar música; pasando a respiración suave de respaldo."
                )
            } else {
                _modeStatusText.value = if (audioRecord != null) {
                    "Audio real (micrófono)"
                } else if (visualizer != null) {
                    "Audio real (sistema)"
                } else {
                    "Pulso simulado"
                }
            }
        }

        if (enterIdleBreathing) {
            idleBreathPhase = (idleBreathPhase + 0.007 * (tickIntervalMs / 38.0)) % 1.0
            val breathWave = ((1.0 - kotlin.math.cos(idleBreathPhase * 2.0 * kotlin.math.PI)) / 2.0).toFloat()
            val calmTarget = 0.14f + 0.62f * breathWave
            beatEnvelope = beatEnvelope * 0.88f + calmTarget * 0.12f
        } else if (!hadBeatOrMusicThisTick && !_isRealAudioActive.value) {
            beatEnvelope = maxOf(0.22f, beatEnvelope * 0.92f)
        }

        val targetColor = safePalette[paletteIndex % safePalette.size]
        val prevColor = currentDisplayColor ?: targetColor
        val colorLerpRate = when {
            enterIdleBreathing || usedVocalBreathing -> 0.08f
            style == MusicLightStyle.PARTY -> 0.78f
            else -> 0.16f
        }
        val nextColor = blendArgb(prevColor, targetColor, colorLerpRate)
        currentDisplayColor = nextColor

        val minFloor = when {
            enterIdleBreathing -> 0.10f
            style == MusicLightStyle.CHILL -> 0.34f
            else -> 0.12f
        }
        val level = (baseBrightness * (minFloor + (1f - minFloor) * beatEnvelope)).coerceIn(0.08f, 1f)
        return nextColor to level
    }
}
