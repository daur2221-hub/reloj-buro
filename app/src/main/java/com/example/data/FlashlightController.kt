package com.example.data

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import com.example.model.LedEffectSpeed
import com.example.model.LedEffectType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val FLASHLIGHT_SAFETY_TIMEOUT_MS = 5 * 60_000L

data class LedStateSnapshot(
    val wasPowerOn: Boolean,
    val colorArgb: Int,
    val brightness: Float,
    val activeEffect: LedEffectType,
    val effectSpeed: LedEffectSpeed
)

fun resolveFlashlightNotice(
    torchTurnedOn: Boolean,
    ledTurnedOn: Boolean
): String? = when {
    torchTurnedOn && ledTurnedOn -> null
    torchTurnedOn && !ledTurnedOn -> "Solo flash (tira LED no conectada)"
    !torchTurnedOn && ledTurnedOn -> "Solo tira LED (flash no disponible)"
    else -> "Flash y tira LED no disponibles"
}

/**
 * Controlador de linterna usando `CameraManager.setTorchMode` (API 23+, no requiere permiso CAMERA).
 * Mantiene `isTorchOn` sincronizado con el sistema mediante `TorchCallback`.
 */
class FlashlightController(context: Context) {

    private val cameraManager =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val torchCameraId: String? = findTorchCameraId()

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    val hasFlash: Boolean
        get() = torchCameraId != null

    private var callbackRegistered = false
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = enabled
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = false
            }
        }
    }

    init {
        val manager = cameraManager
        if (manager != null && torchCameraId != null) {
            runCatching {
                manager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
                callbackRegistered = true
            }.onFailure { err ->
                AppDiagnosticLogger.logError("Linterna", "No se pudo registrar TorchCallback", err)
            }
        }
    }

    private fun findTorchCameraId(): String? {
        val manager = cameraManager ?: return null
        return runCatching {
            val ids = manager.cameraIdList
            // Prefer rear-facing camera with flash unit
            val rearWithFlash = ids.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlashUnit = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlashUnit && facing == CameraCharacteristics.LENS_FACING_BACK
            }
            rearWithFlash ?: ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Linterna", "No se pudo consultar cámara con flash", err)
        }.getOrNull()
    }

    fun setTorch(enabled: Boolean): Boolean {
        val manager = cameraManager ?: return false
        val camId = torchCameraId ?: return false
        return runCatching {
            manager.setTorchMode(camId, enabled)
            _isTorchOn.value = enabled
            true
        }.onFailure { err ->
            AppDiagnosticLogger.logError(
                "Linterna",
                if (enabled) "No se pudo encender el flash" else "No se pudo apagar el flash",
                err
            )
            if (!enabled) {
                _isTorchOn.value = false
            }
        }.getOrDefault(false)
    }

    fun unregister() {
        val manager = cameraManager ?: return
        if (callbackRegistered) {
            runCatching { manager.unregisterTorchCallback(torchCallback) }
            callbackRegistered = false
        }
    }
}
