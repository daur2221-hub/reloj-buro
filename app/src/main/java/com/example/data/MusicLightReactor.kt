package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Reactor de música para la tira LED:
 * - Si tiene permiso RECORD_AUDIO y el dispositivo permite Visualizer(0), analiza el audio real
 *   de salida con suavizado exponencial para evitar parpadeos agresivos.
 * - Si falta permiso o el hardware bloquea Visualizer(0), ofrece un pulso simulado suave
 *   derivado del estado de reproducción, reportando honestamente qué modo está activo.
 */
class MusicLightReactor(private val context: Context) {

    private var visualizer: Visualizer? = null

    private val _isRealAudioActive = MutableStateFlow(false)
    val isRealAudioActive: StateFlow<Boolean> = _isRealAudioActive.asStateFlow()

    private val _modeStatusText = MutableStateFlow("Sin iniciar")
    val modeStatusText: StateFlow<String> = _modeStatusText.asStateFlow()

    private var smoothedEnergy = 0.35f
    private var smoothedHue = 200f
    private var simulatedPhase = 0f

    @Volatile
    private var latestRealSampleEnergy: Float? = null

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
            _modeStatusText.value = "Modo simulado (falta permiso de audio)"
            return
        }

        val created = runCatching {
            val vis = Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0].coerceAtLeast(128)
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
                            if (fft == null || fft.size < 16) return
                            var bassSum = 0f
                            val bins = minOf(12, fft.size / 2)
                            for (i in 1 until bins) {
                                val re = fft[2 * i].toFloat()
                                val im = fft[2 * i + 1].toFloat()
                                bassSum += hypot(re, im)
                            }
                            val avgMag = bassSum / (bins - 1).coerceAtLeast(1)
                            latestRealSampleEnergy = (avgMag / 68f).coerceIn(0.12f, 1.0f)
                        }
                    },
                    Visualizer.getMaxCaptureRate().coerceAtMost(15_000),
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
            _modeStatusText.value = "Audio real activo"
        } else {
            _isRealAudioActive.value = false
            _modeStatusText.value = "Modo simulado (Visualizer no disponible)"
        }
    }

    fun stop() {
        latestRealSampleEnergy = null
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        _isRealAudioActive.value = false
    }

    /**
     * Genera el siguiente par (colorArgb, intensidadRelativa) suavizado para la tira LED.
     */
    fun nextColorAndLevel(isMusicPlaying: Boolean, baseBrightness: Float): Pair<Int, Float> {
        val realEnergy = latestRealSampleEnergy
        val targetEnergy = when {
            _isRealAudioActive.value && realEnergy != null -> realEnergy
            isMusicPlaying -> {
                simulatedPhase += 0.24f
                val pulse = 0.42f + 0.46f * abs(sin(simulatedPhase)) * (0.7f + 0.3f * sin(simulatedPhase * 0.43f))
                pulse.coerceIn(0.22f, 0.92f)
            }
            else -> 0.22f
        }

        // Smooth exponential filter to prevent harsh strobe flicker
        smoothedEnergy = smoothedEnergy * 0.62f + targetEnergy * 0.38f

        val hueStep = if (isMusicPlaying || _isRealAudioActive.value) {
            1.4f + smoothedEnergy * 5.2f
        } else {
            0.35f
        }
        smoothedHue = (smoothedHue + hueStep) % 360f
        val colorArgb = Color.HSVToColor(floatArrayOf(smoothedHue, 0.88f, 1.0f))
        val level = (baseBrightness * (0.28f + 0.72f * smoothedEnergy)).coerceIn(0.08f, 1f)
        return colorArgb to level
    }
}
