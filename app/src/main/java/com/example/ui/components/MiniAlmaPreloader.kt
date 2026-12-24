package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.util.Log
import app.rive.runtime.kotlin.core.File as RiveFile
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
import kotlinx.coroutines.withContext

private const val MINI_ALMA_LOADING_GIF_NAME = "carga_mini_alma"
private const val TAG = "MiniAlmaPreloader"

/**
 * Estado observable real de precarga de Mini Alma (GIF + runtime Rive + archivo .riv parseado
 * con artboard `mini_alma_artboard` y state machine `MiniAlma` verificados).
 */
data class MiniAlmaPreloadSnapshot(
    val appOpenElapsedMs: Long = 0L,
    val rivLoadStartMs: Long? = null,
    val rivLoadEndMs: Long? = null,
    val rivLoadDurationMs: Long? = null,
    val gifReadyDurationMs: Long? = null,
    val isReady: Boolean = false,
    val isAssetMissing: Boolean = false,
    val errorMessage: String? = null,
    val lastEntrySummary: String = "Aún sin abrir Duo"
)

/**
 * Precarga desde la apertura de la aplicación:
 * 1) El GIF `carga_mini_alma.gif` decodificado en memoria (para aparecer al instante si hace falta).
 * 2) El runtime nativo de Rive (`RendererType.Canvas`) y el archivo `mini_alma.riv` ya parseado
 *    como `app.rive.runtime.kotlin.core.File`, verificando que existan `mini_alma_artboard`
 *    y la máquina de estados `MiniAlma`.
 *
 * Conteo de referencias verificado en `rive-android 11.17.2`:
 * `RiveFileController.setFile(newFile)` llama `newFile.acquire()` y al destruirse llama `release()`.
 * Por ello este singleton conserva la referencia base (`refs >= 1`) y cada `RiveAnimationView`
 * reutiliza el mismo `RiveFile` sin volver a parsear el archivo de 1.5 MB ni mostrar splash.
 */
object MiniAlmaPreloader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val loadInFlight = AtomicBoolean(false)
    private val loadAttempted = AtomicBoolean(false)

    private val _rawResId = MutableStateFlow(0)
    val rawResId: StateFlow<Int> = _rawResId.asStateFlow()

    private val _loadingGifResId = MutableStateFlow(0)
    val loadingGifResId: StateFlow<Int> = _loadingGifResId.asStateFlow()

    private val _isRiveInitialized = MutableStateFlow(false)
    val isRiveInitialized: StateFlow<Boolean> = _isRiveInitialized.asStateFlow()

    private val _isMiniAlmaReady = MutableStateFlow(false)
    val isMiniAlmaReady: StateFlow<Boolean> = _isMiniAlmaReady.asStateFlow()

    private val _isAssetMissing = MutableStateFlow(false)
    val isAssetMissing: StateFlow<Boolean> = _isAssetMissing.asStateFlow()

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _isGifPreloaded = MutableStateFlow(false)
    val isGifPreloaded: StateFlow<Boolean> = _isGifPreloaded.asStateFlow()

    private val _snapshot = MutableStateFlow(MiniAlmaPreloadSnapshot())
    val snapshot: StateFlow<MiniAlmaPreloadSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var preloadedRiveFileRef: RiveFile? = null
    val preloadedRiveFile: RiveFile? get() = preloadedRiveFileRef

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

        val appOpenMs = SystemClock.elapsedRealtime()
        _snapshot.value = MiniAlmaPreloadSnapshot(
            appOpenElapsedMs = appOpenMs,
            isAssetMissing = (rivId == 0)
        )
        logMilestone("Apertura de app: iniciando precarga de Mini Alma (desde apertura=+0 ms)")

        // 1. Precarga y decodificación del GIF en segundo plano desde el arranque.
        if (gifId != 0) {
            scope.launch {
                val gifStartMs = SystemClock.elapsedRealtime()
                val bytes = runCatching {
                    appContext.resources.openRawResource(gifId).use { it.readBytes() }
                }.onFailure { err ->
                    AppDiagnosticLogger.logError("MiniAlma", "No se pudo precargar el GIF de carga", err)
                }.getOrNull()

                if (bytes != null && bytes.isNotEmpty()) {
                    cachedGifBytes = bytes
                    decodeIntoReadySlot(bytes)
                    _isGifPreloaded.value = true
                    val gifDurMs = (SystemClock.elapsedRealtime() - gifStartMs).coerceAtLeast(0L)
                    _snapshot.value = _snapshot.value.copy(gifReadyDurationMs = gifDurMs)
                    logMilestone("GIF precargado en memoria (${bytes.size / 1024} KB, duración=${gifDurMs} ms)")
                }
            }
        }

        // 2. Precarga única del runtime Rive + parseo de mini_alma.riv + verificación artboard/SM.
        if (rivId != 0) {
            startRivPreloadAsync(appContext, rivId)
        } else {
            val msg = "Falta el archivo de animación"
            _initError.value = msg
            _snapshot.value = _snapshot.value.copy(isAssetMissing = true, errorMessage = msg)
            logMilestone("Error: no se encontró res/raw/${MiniAlmaRiveContract.RAW_RESOURCE_NAME}.riv")
        }
    }

    private fun startRivPreloadAsync(appContext: Context, rivId: Int) {
        if (!loadAttempted.compareAndSet(false, true)) return
        if (!loadInFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                val appOpen = _snapshot.value.appOpenElapsedMs.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
                val startMs = SystemClock.elapsedRealtime()
                val startSinceOpenMs = (startMs - appOpen).coerceAtLeast(0L)
                _snapshot.value = _snapshot.value.copy(rivLoadStartMs = startSinceOpenMs, errorMessage = null)
                logMilestone("Inicio carga mini_alma.riv (desde apertura=+${startSinceOpenMs} ms)")

                // Paso A: Inicializar runtime nativo Rive en Main.immediate.
                withContext(Dispatchers.Main.immediate) {
                    Rive.init(appContext, RendererType.Canvas)
                    _isRiveInitialized.value = true
                }

                // Paso B: Leer bytes completos de mini_alma.riv en IO.
                val rivBytes = appContext.resources.openRawResource(rivId).use { it.readBytes() }
                if (rivBytes.isEmpty()) {
                    throw IllegalStateException("mini_alma.riv está vacío")
                }

                // Paso C: Parsear UNA sola vez y verificar contrato sin liberar objetos dependientes.
                // En rive-android 11.17.2, `parsedFile.artboard(...)` registra el Artboard como dependencia
                // de `parsedFile`, y `artboard.stateMachine(...)` registra la State Machine como dependencia
                // de `artboard`. Liberar `sm` y luego `artboard` provoca doble release:
                // `IllegalArgumentException: Cannot release a disposed object.`
                // Por eso validamos nombres sin crear ni liberar `StateMachineInstance` manualmente, y
                // este singleton conserva la propiedad exclusiva de `parsedFile` durante toda la sesión.
                val parsedFile = RiveFile(rivBytes, RendererType.Canvas)
                if (!parsedFile.artboardNames.contains(MiniAlmaRiveContract.ARTBOARD_NAME)) {
                    throw IllegalStateException(
                        "Artboard '${MiniAlmaRiveContract.ARTBOARD_NAME}' no encontrado en mini_alma.riv"
                    )
                }
                val probedArtboard = parsedFile.artboard(MiniAlmaRiveContract.ARTBOARD_NAME)
                if (!probedArtboard.stateMachineNames.contains(MiniAlmaRiveContract.STATE_MACHINE_NAME)) {
                    throw IllegalStateException(
                        "State Machine '${MiniAlmaRiveContract.STATE_MACHINE_NAME}' no encontrada en '${MiniAlmaRiveContract.ARTBOARD_NAME}'"
                    )
                }

                preloadedRiveFileRef = parsedFile

                val endMs = SystemClock.elapsedRealtime()
                val durationMs = (endMs - startMs).coerceAtLeast(0L)
                val endSinceOpenMs = (endMs - appOpen).coerceAtLeast(0L)
                _initError.value = null
                _isMiniAlmaReady.value = true
                _snapshot.value = _snapshot.value.copy(
                    rivLoadEndMs = endSinceOpenMs,
                    rivLoadDurationMs = durationMs,
                    isReady = true,
                    isAssetMissing = false,
                    errorMessage = null
                )
                logMilestone(
                    "Fin carga mini_alma.riv OK: artboard '${MiniAlmaRiveContract.ARTBOARD_NAME}' " +
                        "y SM '${MiniAlmaRiveContract.STATE_MACHINE_NAME}' verificados " +
                        "(${rivBytes.size / 1024} KB, duración=${durationMs} ms, desde apertura=+${endSinceOpenMs} ms)"
                )
            } catch (err: Throwable) {
                val msg = err.localizedMessage ?: "No se pudo iniciar la animación"
                _initError.value = msg
                _isMiniAlmaReady.value = false
                _snapshot.value = _snapshot.value.copy(
                    isReady = false,
                    errorMessage = msg
                )
                AppDiagnosticLogger.logError("MiniAlma", "Fallo precargando mini_alma.riv", err)
                Log.e(TAG, "Fallo precargando mini_alma.riv", err)
            } finally {
                loadInFlight.set(false)
            }
        }
    }

    /**
     * Inicia la precarga solo si nunca se intentó todavía en esta sesión (evita bucles de reintento).
     */
    fun retryIfNeeded(context: Context) {
        if (_isMiniAlmaReady.value && preloadedRiveFileRef != null) return
        if (loadAttempted.get() || loadInFlight.get()) return
        val appContext = context.applicationContext
        val rivId = _rawResId.value.takeIf { it != 0 } ?: appContext.resources.getIdentifier(
            MiniAlmaRiveContract.RAW_RESOURCE_NAME,
            "raw",
            appContext.packageName
        ).also {
            _rawResId.value = it
            _isAssetMissing.value = (it == 0)
        }
        if (rivId != 0) {
            startRivPreloadAsync(appContext, rivId)
        }
    }

    /**
     * Registra la entrada real a la tarjeta de Mini Alma (Duo o QA) y qué se mostró en el primer frame.
     */
    fun recordSurfaceEntry(source: String, showedDirect: Boolean) {
        val appOpen = _snapshot.value.appOpenElapsedMs.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
        val deltaMs = (SystemClock.elapsedRealtime() - appOpen).coerceAtLeast(0L)
        val shownText = if (showedDirect) "Mini Alma directa" else "GIF (archivo aún cargando)"
        val summary = "$source (desde apertura=+${deltaMs} ms) → $shownText"
        _snapshot.value = _snapshot.value.copy(lastEntrySummary = summary)
        logMilestone("Entrada a $source (desde apertura=+${deltaMs} ms) → Mostrado: $shownText")
    }

    fun recordGifTransitionToRive(gifVisibleMs: Long) {
        logMilestone("Transición GIF → Mini Alma real completada (GIF visible ${gifVisibleMs} ms)")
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

    private fun logMilestone(msg: String) {
        Log.i(TAG, msg)
        AppDiagnosticLogger.logInfo("MiniAlma", msg)
    }
}
