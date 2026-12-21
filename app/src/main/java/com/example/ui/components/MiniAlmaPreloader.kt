package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import app.rive.runtime.kotlin.core.RendererType
import app.rive.runtime.kotlin.core.Rive
import com.example.data.AppDiagnosticLogger
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val MINI_ALMA_LOADING_GIF_NAME = "carga_mini_alma"

/**
 * Precarga desde el arranque de la aplicación tanto el GIF «Preparando a Mini Alma»
 * como el runtime nativo de Rive y la caché de bytes de `mini_alma.riv`,
 * para que la tarjeta de carga aparezca al instante en el primer frame sin pantallas vacías.
 */
object MiniAlmaPreloader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)

    private val _rawResId = MutableStateFlow(0)
    val rawResId: StateFlow<Int> = _rawResId.asStateFlow()

    private val _loadingGifResId = MutableStateFlow(0)
    val loadingGifResId: StateFlow<Int> = _loadingGifResId.asStateFlow()

    private val _isRiveInitialized = MutableStateFlow(false)
    val isRiveInitialized: StateFlow<Boolean> = _isRiveInitialized.asStateFlow()

    private val _isAssetMissing = MutableStateFlow(false)
    val isAssetMissing: StateFlow<Boolean> = _isAssetMissing.asStateFlow()

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _isGifPreloaded = MutableStateFlow(false)
    val isGifPreloaded: StateFlow<Boolean> = _isGifPreloaded.asStateFlow()

    @Volatile
    private var cachedGifBytes: ByteArray? = null

    private val readyGifDrawable = AtomicReference<Drawable?>(null)
    private val readyGifBitmap = AtomicReference<Bitmap?>(null)

    fun preload(context: Context) {
        val appContext = context.applicationContext
        val rivId = appContext.resources.getIdentifier(
            MiniAlmaRiveContract.RAW_RESOURCE_NAME,
            "raw",
            appContext.packageName
        )
        val gifId = appContext.resources.getIdentifier(
            MINI_ALMA_LOADING_GIF_NAME,
            "raw",
            appContext.packageName
        )
        _rawResId.value = rivId
        _loadingGifResId.value = gifId
        _isAssetMissing.value = (rivId == 0)

        if (!started.compareAndSet(false, true)) {
            return
        }

        // 1. Precarga y decodificación del GIF en segundo plano desde el arranque.
        if (gifId != 0) {
            scope.launch {
                val bytes = runCatching {
                    appContext.resources.openRawResource(gifId).use { it.readBytes() }
                }.onFailure { err ->
                    AppDiagnosticLogger.logError("MiniAlma", "No se pudo precargar el GIF de carga", err)
                }.getOrNull()

                if (bytes != null && bytes.isNotEmpty()) {
                    cachedGifBytes = bytes
                    decodeIntoReadySlot(bytes)
                    _isGifPreloaded.value = true
                }
            }
        }

        // 2. Calienta lectura del .riv en caché del sistema e inicializa runtime nativo Rive.
        if (rivId != 0) {
            scope.launch {
                runCatching {
                    appContext.resources.openRawResource(rivId).use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (input.read(buffer) != -1) {
                            // Solo calienta la caché de páginas del sistema operativo.
                        }
                    }
                }
                kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                    val result = runCatching {
                        Rive.init(appContext, RendererType.Canvas)
                    }
                    if (result.isSuccess) {
                        _initError.value = null
                        _isRiveInitialized.value = true
                    } else {
                        val msg = result.exceptionOrNull()?.localizedMessage ?: "No se pudo iniciar la animación"
                        _initError.value = msg
                        _isRiveInitialized.value = false
                        AppDiagnosticLogger.logError("MiniAlma", "Fallo al precargar Rive", result.exceptionOrNull())
                    }
                }
            }
        } else {
            _initError.value = "Falta el archivo de animación"
        }
    }

    /**
     * Reintenta la inicialización si aún no terminó o falló en un intento previo.
     */
    fun ensureRiveInitialized(context: Context): Result<Unit> {
        if (_isRiveInitialized.value) return Result.success(Unit)
        val appContext = context.applicationContext
        val rivId = _rawResId.value.takeIf { it != 0 } ?: appContext.resources.getIdentifier(
            MiniAlmaRiveContract.RAW_RESOURCE_NAME,
            "raw",
            appContext.packageName
        ).also {
            _rawResId.value = it
            _isAssetMissing.value = (it == 0)
        }
        if (rivId == 0) {
            _initError.value = "Falta el archivo de animación"
            return Result.failure(IllegalStateException("Falta el archivo de animación"))
        }
        return runCatching {
            Rive.init(appContext, RendererType.Canvas)
        }.onSuccess {
            _initError.value = null
            _isRiveInitialized.value = true
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "No se pudo iniciar la animación"
            _initError.value = msg
            AppDiagnosticLogger.logError("MiniAlma", "Fallo iniciando Rive", err)
        }
    }

    /**
     * Entrega un Drawable animado ya decodificado al instante (API 28+) para la primera
     * apertura y vuelve a decodificar otro en segundo plano para la siguiente visita.
     */
    fun obtainAnimatedGifDrawable(context: Context, resId: Int): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val predecoded = readyGifDrawable.getAndSet(null)
        if (predecoded != null) {
            refillReadySlotAsync()
            return predecoded
        }
        val bytes = cachedGifBytes
        val decoded = runCatching {
            val source = if (bytes != null && bytes.isNotEmpty()) {
                ImageDecoder.createSource(ByteBuffer.wrap(bytes))
            } else {
                ImageDecoder.createSource(context.resources, resId)
            }
            ImageDecoder.decodeDrawable(source)
        }.onFailure { err ->
            AppDiagnosticLogger.logError("MiniAlma", "Error decodificando GIF de carga", err)
        }.getOrNull()
        refillReadySlotAsync()
        return decoded
    }

    /**
     * Entrega un Bitmap estático de respaldo para API 24-27.
     */
    fun obtainStaticGifBitmap(context: Context, resId: Int): Bitmap? {
        val predecoded = readyGifBitmap.getAndSet(null)
        if (predecoded != null) {
            refillReadySlotAsync()
            return predecoded
        }
        val bytes = cachedGifBytes
        return runCatching {
            if (bytes != null && bytes.isNotEmpty()) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                BitmapFactory.decodeResource(context.resources, resId)
            }
        }.getOrNull().also {
            refillReadySlotAsync()
        }
    }

    private fun refillReadySlotAsync() {
        val bytes = cachedGifBytes ?: return
        scope.launch {
            decodeIntoReadySlot(bytes)
        }
    }

    private fun decodeIntoReadySlot(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (readyGifDrawable.get() != null) return
            val drawable = runCatching {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeDrawable(source)
            }.getOrNull()
            if (drawable is AnimatedImageDrawable) {
                drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            }
            if (drawable != null) {
                readyGifDrawable.compareAndSet(null, drawable)
            }
        } else {
            if (readyGifBitmap.get() != null) return
            val bmp = runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
            if (bmp != null) {
                readyGifBitmap.compareAndSet(null, bmp)
            }
        }
    }
}
