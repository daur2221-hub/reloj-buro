package com.example.ui.components

import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.os.SystemClock
import android.widget.ImageView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.controllers.RiveFileController
import app.rive.runtime.kotlin.core.Alignment as RiveAlignment
import app.rive.runtime.kotlin.core.Direction
import app.rive.runtime.kotlin.core.File as RiveFile
import app.rive.runtime.kotlin.core.Fit
import app.rive.runtime.kotlin.core.Loop
import app.rive.runtime.kotlin.core.PlayableInstance
import app.rive.runtime.kotlin.core.RendererType
import com.example.data.AppDiagnosticLogger
import com.example.model.AmbientLightMode
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/**
 * Monta Mini Alma usando exclusivamente el `RiveFile` precargado en `MiniAlmaPreloader`.
 *
 * Reglas de 0.1.26 (sin doble release y sin logo de Rive visible):
 * - El archivo `mini_alma.riv` incluye una secuencia inicial embebida (`RiveCLIBootUp` /
 *   `NuRiveWordmark01` / `NuRiveBrandmark01`) que se reproduce al iniciar cada `RiveAnimationView`.
 * - La vista `RiveAnimationView` NO se compone hasta que `isMiniAlmaReady == true` y se mantiene
 *   invisible (`alpha = 0f`) bajo el GIF ya decodificado hasta superar esa secuencia inicial
 *   medida por `RiveFileController.Listener.notifyAdvance(elapsed)` (o techo de seguridad).
 * - El pager de pantallas mantiene vivo a Duo para que al regresar aparezca Mini Alma directa
 *   sin volver a reiniciar ni esperar.
 */
@Composable
fun MiniAlmaAvatar(
    uiState: MiniAlmaUiState,
    ambientMode: AmbientLightMode,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onRiveReadyChanged: (ready: Boolean, assetMissing: Boolean, errorReason: String?) -> Unit,
    modifier: Modifier = Modifier,
    showHeaderFooter: Boolean = true,
    entrySource: String = "Duo"
) {
    val context = LocalContext.current

    val preloadedRawResId by MiniAlmaPreloader.rawResId.collectAsStateWithLifecycle()
    val preloadedGifResId by MiniAlmaPreloader.loadingGifResId.collectAsStateWithLifecycle()
    val isPreloaderReady by MiniAlmaPreloader.isMiniAlmaReady.collectAsStateWithLifecycle()
    val isPreloaderAssetMissing by MiniAlmaPreloader.isAssetMissing.collectAsStateWithLifecycle()
    val preloaderError by MiniAlmaPreloader.initError.collectAsStateWithLifecycle()

    val fallbackRawResId = remember(context) {
        context.resources.getIdentifier(
            MiniAlmaRiveContract.RAW_RESOURCE_NAME,
            "raw",
            context.packageName
        )
    }
    val fallbackGifResId = remember(context) {
        context.resources.getIdentifier(
            LOADING_GIF_RESOURCE_NAME,
            "raw",
            context.packageName
        )
    }
    val rawResId = if (preloadedRawResId != 0) preloadedRawResId else fallbackRawResId
    val loadingGifResId = if (preloadedGifResId != 0) preloadedGifResId else fallbackGifResId

    var localRuntimeError by remember { mutableStateOf<String?>(null) }

    val readyFile: RiveFile? = if (isPreloaderReady) MiniAlmaPreloader.preloadedRiveFile else null

    // Cubre la secuencia de arranque embebida `RiveCLIBootUp` de cada nueva vista Rive.
    var hasClearedRiveBoot by remember { mutableStateOf(false) }
    var gifShownAtMs by remember { mutableLongStateOf(0L) }
    var entryLogged by remember { mutableStateOf(false) }

    // Asegura precarga/reintento si por algún motivo aún no arrancó o falló antes.
    LaunchedEffect(Unit) {
        if (!entryLogged) {
            entryLogged = true
            MiniAlmaPreloader.recordSurfaceEntry(source = entrySource, showedDirect = readyFile != null)
        }
        MiniAlmaPreloader.preload(context.applicationContext)
        if (!isPreloaderReady) {
            MiniAlmaPreloader.retryIfNeeded(context.applicationContext)
        }
    }

    // Propaga estado real al ViewModel de Mini Alma.
    LaunchedEffect(isPreloaderReady, isPreloaderAssetMissing, preloaderError, rawResId) {
        when {
            rawResId == 0 || isPreloaderAssetMissing -> {
                localRuntimeError = null
                onRiveReadyChanged(false, true, "Falta el archivo de animación")
            }
            isPreloaderReady && MiniAlmaPreloader.preloadedRiveFile != null -> {
                localRuntimeError = null
                onRiveReadyChanged(true, false, null)
            }
            preloaderError != null -> {
                localRuntimeError = preloaderError
                onRiveReadyChanged(false, false, preloaderError)
            }
            else -> {
                localRuntimeError = null
                onRiveReadyChanged(false, false, null)
            }
        }
    }

    val isAssetUnavailable = rawResId == 0 || isPreloaderAssetMissing || localRuntimeError != null
    val canMountRive = !isAssetUnavailable && isPreloaderReady && readyFile != null
    val isRiveVisible = canMountRive && hasClearedRiveBoot
    val showLoadingOverlay = !isAssetUnavailable && !isRiveVisible

    // Techo de seguridad en caso de que el callback de avance se retrase.
    LaunchedEffect(canMountRive, hasClearedRiveBoot) {
        if (!canMountRive || hasClearedRiveBoot) return@LaunchedEffect
        delay(MiniAlmaRiveContract.RIVE_BOOT_FALLBACK_MAX_MS)
        if (!hasClearedRiveBoot) {
            hasClearedRiveBoot = true
            if (gifShownAtMs > 0L) {
                MiniAlmaPreloader.recordGifTransitionToRive(
                    (SystemClock.elapsedRealtime() - gifShownAtMs).coerceAtLeast(0L)
                )
            }
        }
    }

    val baseContainerAlpha = when (ambientMode) {
        AmbientLightMode.SLEEP -> 0.42f
        AmbientLightMode.NIGHT -> 0.72f
        AmbientLightMode.NORMAL -> 1.0f
    }
    val riveVisibilityAlpha by animateFloatAsState(
        targetValue = if (isRiveVisible) baseContainerAlpha else 0f,
        animationSpec = tween(durationMillis = MiniAlmaRiveContract.REVEAL_FADE_MS),
        label = "mini_alma_reveal_alpha"
    )
    val loadingOverlayAlpha by animateFloatAsState(
        targetValue = if (showLoadingOverlay) 1f else 0f,
        animationSpec = tween(durationMillis = MiniAlmaRiveContract.REVEAL_FADE_MS),
        label = "mini_alma_loading_alpha"
    )
    val statusTint by animateColorAsState(
        targetValue = if (ambientMode == AmbientLightMode.NIGHT) secondaryText else accent.copy(alpha = 0.90f),
        animationSpec = tween(durationMillis = MiniAlmaRiveContract.BLEND_DURATION_MS),
        label = "mini_alma_status_tint"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("duo_mini_alma_card"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showHeaderFooter) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MINI ALMA",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.sp,
                    color = statusTint
                )
                Text(
                    text = when {
                        uiState.isQaOverrideActive -> "Modo prueba"
                        showLoadingOverlay -> "Preparando…"
                        else -> uiState.badgeText
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (uiState.isQaOverrideActive) accent else secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            if (!isAssetUnavailable) {
                // La vista Rive SOLO se compone cuando el archivo pre-cargado ya está listo.
                if (canMountRive && readyFile != null) {
                    RiveMiniAlmaSurface(
                        riveFile = readyFile,
                        uiState = uiState,
                        onBootCleared = {
                            if (!hasClearedRiveBoot) {
                                hasClearedRiveBoot = true
                                if (gifShownAtMs > 0L) {
                                    MiniAlmaPreloader.recordGifTransitionToRive(
                                        (SystemClock.elapsedRealtime() - gifShownAtMs).coerceAtLeast(0L)
                                    )
                                }
                            }
                        },
                        onRuntimeError = { reason ->
                            AppDiagnosticLogger.logError("MiniAlma", "Error en vista Rive: $reason")
                            localRuntimeError = reason
                            onRiveReadyChanged(false, false, reason)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(riveVisibilityAlpha)
                            .testTag("duo_mini_alma_rive_view")
                    )
                }

                // El GIF cubre la carga del .riv y el arranque embebido (RiveCLIBootUp) sin mostrar logo.
                if (showLoadingOverlay || loadingOverlayAlpha > 0.02f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(loadingOverlayAlpha)
                            .testTag("duo_mini_alma_loading")
                    ) {
                        if (loadingGifResId != 0) {
                            MiniAlmaLoadingGif(
                                resId = loadingGifResId,
                                onVisible = {
                                    if (gifShownAtMs == 0L) {
                                        gifShownAtMs = SystemClock.elapsedRealtime()
                                    }
                                },
                                onFailed = { /* mantiene texto de espera */ },
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .sizeIn(maxWidth = 112.dp, maxHeight = 112.dp)
                                    .aspectRatio(1f)
                                    .testTag("duo_mini_alma_loading_gif")
                            )
                        }
                        Text(
                            text = "Preparando a Mini Alma…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryText.copy(alpha = 0.82f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                NeutralMiniAlmaFallback(
                    uiState = uiState,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("duo_mini_alma_fallback")
                )
            }
        }

        if (showHeaderFooter) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = when {
                        showLoadingOverlay -> "Un momento…"
                        isAssetUnavailable -> "Animación no disponible"
                        else -> uiState.statusText
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun ensureMiniAlmaPlaying(view: RiveAnimationView) {
    if (!view.isPlaying || !view.controller.isActive) {
        view.play(
            MiniAlmaRiveContract.STATE_MACHINE_NAME,
            Loop.AUTO,
            Direction.AUTO,
            true,
            false
        )
    }
}

@Composable
private fun RiveMiniAlmaSurface(
    riveFile: RiveFile,
    uiState: MiniAlmaUiState,
    onBootCleared: () -> Unit,
    onRuntimeError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var riveViewRef by remember { mutableStateOf<RiveAnimationView?>(null) }
    var bootListenerRef by remember { mutableStateOf<RiveFileController.Listener?>(null) }
    var lastWakeSeq by remember { mutableIntStateOf(uiState.wakeTriggerSeq) }
    var lastDanceSeq by remember { mutableIntStateOf(uiState.danceTriggerSeq) }
    var lastAppliedWeather by remember { mutableIntStateOf(-1) }
    var lastAppliedState by remember { mutableIntStateOf(-1) }

    // Reanuda suavemente al volver a primer plano sin duplicar el ON_PAUSE interno de RiveTextureView.
    DisposableEffect(lifecycleOwner, riveViewRef) {
        val view = riveViewRef
        val observer = LifecycleEventObserver { _, event ->
            if (view == null) return@LifecycleEventObserver
            if (event == Lifecycle.Event.ON_RESUME) {
                view.post {
                    if (!view.isAttachedToWindow) return@post
                    runCatching { ensureMiniAlmaPlaying(view) }
                        .onFailure { err ->
                            onRuntimeError(err.localizedMessage ?: "No se pudo reanudar la animación")
                        }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Dispara `wake_trigger` una sola vez por incremento de secuencia.
    LaunchedEffect(uiState.wakeTriggerSeq, riveViewRef) {
        val view = riveViewRef ?: return@LaunchedEffect
        if (uiState.wakeTriggerSeq != lastWakeSeq) {
            lastWakeSeq = uiState.wakeTriggerSeq
            runCatching {
                ensureMiniAlmaPlaying(view)
                view.fireState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_WAKE_TRIGGER
                )
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "No se pudo disparar el despertar")
            }
        }
    }

    // Dispara `dance_trigger` una sola vez por incremento de secuencia.
    LaunchedEffect(uiState.danceTriggerSeq, riveViewRef) {
        val view = riveViewRef ?: return@LaunchedEffect
        if (uiState.danceTriggerSeq != lastDanceSeq) {
            lastDanceSeq = uiState.danceTriggerSeq
            runCatching {
                // Limpia clima (lentes, sol, lluvia) antes de entrar a bailar.
                view.setNumberState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_WEATHER_MODE,
                    MiniAlmaWeatherMode.NEUTRO.riveValue.toFloat()
                )
                lastAppliedWeather = MiniAlmaWeatherMode.NEUTRO.riveValue
                ensureMiniAlmaPlaying(view)
                view.fireState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_DANCE_TRIGGER
                )
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "No se pudo iniciar el baile")
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            // NO llamar setBackgroundColor ni setBackground en RiveAnimationView:
            // hereda de TextureView y Android lanza UnsupportedOperationException.
            // RendererType.Canvas garantiza transparencia real (PorterDuff.CLEAR).
            val view = RiveAnimationView.Builder(viewContext)
                .setRendererType(RendererType.Canvas)
                .build()
            runCatching {
                val bootNotified = AtomicBoolean(false)
                var accumulatedSec = 0f
                val advanceListener = object : RiveFileController.Listener {
                    override fun notifyPlay(animation: PlayableInstance) {}
                    override fun notifyPause(animation: PlayableInstance) {}
                    override fun notifyStop(animation: PlayableInstance) {}
                    override fun notifyLoop(animation: PlayableInstance) {}
                    override fun notifyStateChanged(stateMachineName: String, stateName: String) {}
                    override fun notifyAdvance(elapsed: Float) {
                        if (bootNotified.get()) return
                        accumulatedSec += elapsed.coerceAtLeast(0f)
                        if (accumulatedSec >= MiniAlmaRiveContract.RIVE_BOOT_COVER_SEC) {
                            if (bootNotified.compareAndSet(false, true)) {
                                view.post { onBootCleared() }
                            }
                        }
                    }
                }
                view.registerListener(advanceListener)
                bootListenerRef = advanceListener

                view.setRiveFile(
                    file = riveFile,
                    artboardName = MiniAlmaRiveContract.ARTBOARD_NAME,
                    stateMachineName = MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    autoplay = false,
                    autoBind = false,
                    fit = Fit.CONTAIN,
                    alignment = RiveAlignment.CENTER,
                    loop = Loop.AUTO
                )
                view.setNumberState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_WEATHER_MODE,
                    uiState.weatherModeValue.toFloat()
                )
                view.setNumberState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_STATE_MODE,
                    uiState.stateModeValue.toFloat()
                )
                view.play(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    Loop.AUTO,
                    Direction.AUTO,
                    true,
                    false
                )
                lastAppliedWeather = uiState.weatherModeValue
                lastAppliedState = uiState.stateModeValue
                riveViewRef = view
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "Error montando animación de Mini Alma")
            }
            view
        },
        update = { view ->
            runCatching {
                if (lastAppliedWeather != uiState.weatherModeValue) {
                    view.setNumberState(
                        MiniAlmaRiveContract.STATE_MACHINE_NAME,
                        MiniAlmaRiveContract.INPUT_WEATHER_MODE,
                        uiState.weatherModeValue.toFloat()
                    )
                    lastAppliedWeather = uiState.weatherModeValue
                }
                if (lastAppliedState != uiState.stateModeValue) {
                    view.setNumberState(
                        MiniAlmaRiveContract.STATE_MACHINE_NAME,
                        MiniAlmaRiveContract.INPUT_STATE_MODE,
                        uiState.stateModeValue.toFloat()
                    )
                    lastAppliedState = uiState.stateModeValue
                }
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    ensureMiniAlmaPlaying(view)
                }
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "Error actualizando animación")
            }
        },
        onRelease = { view ->
            bootListenerRef?.let { listener ->
                runCatching { view.unregisterListener(listener) }
            }
            bootListenerRef = null
            riveViewRef = null
            runCatching { view.stop() }
        }
    )
}

private const val LOADING_GIF_RESOURCE_NAME = "carga_mini_alma"

@Composable
private fun MiniAlmaLoadingGif(
    resId: Int,
    onVisible: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            ImageView(viewContext).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "Cargando a Mini Alma"
                val loaded = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val drawable = MiniAlmaPreloader.obtainAnimatedGifDrawable(viewContext, resId)
                        if (drawable != null) {
                            setImageDrawable(drawable)
                            if (drawable is AnimatedImageDrawable) {
                                drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                drawable.start()
                            }
                            true
                        } else {
                            false
                        }
                    } else {
                        val bitmap = MiniAlmaPreloader.obtainStaticGifBitmap(viewContext, resId)
                        if (bitmap != null) {
                            setImageBitmap(bitmap)
                            true
                        } else {
                            false
                        }
                    }
                }.getOrDefault(false)
                if (loaded) {
                    post { onVisible() }
                } else {
                    post { onFailed() }
                }
            }
        },
        onRelease = { imageView ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (imageView.drawable as? AnimatedImageDrawable)?.stop()
            }
            imageView.setImageDrawable(null)
        }
    )
}

/**
 * Fallback neutro estrictamente libre de props, íconos geométricos, lentes, rayos, gotas o marcos dibujados.
 */
@Composable
private fun NeutralMiniAlmaFallback(
    uiState: MiniAlmaUiState,
    primaryText: Color,
    secondaryText: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Mini Alma",
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = primaryText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Text(
                text = uiState.statusText,
                style = MaterialTheme.typography.labelMedium,
                color = secondaryText,
                textAlign = TextAlign.Center
            )
        }
    }
}
