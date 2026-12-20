package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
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
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.core.Alignment as RiveAlignment
import app.rive.runtime.kotlin.core.Direction
import app.rive.runtime.kotlin.core.Fit
import app.rive.runtime.kotlin.core.Loop
import app.rive.runtime.kotlin.core.RendererType
import app.rive.runtime.kotlin.core.Rive
import com.example.model.AmbientLightMode
import kotlinx.coroutines.delay

/**
 * Monta Mini Alma usando exclusivamente el archivo Rive `mini_alma.riv` (`res/raw/mini_alma.riv`).
 *
 * - Solo monta `RiveAnimationView` cuando `uiState.isRiveReady == true`.
 * - Mantiene la vista oculta con alpha 0 durante ~2.6 s al cargar para evitar el logo inicial de Rive,
 *   y luego aparece con un fade-in suave sin parpadeos.
 * - Mantiene la State Machine `MiniAlma` avanzando de forma continua mientras la tarjeta esté visible
 *   (usando `Choreographer` nativo de Rive + observer de lifecycle y reactivación si se detiene).
 * - Centra el artboard con `Fit.CONTAIN` y `RiveAlignment.CENTER` para que la luna nunca se corte.
 * - Envía etiquetas amables al encabezado y pie, sin nombres técnicos.
 * - Al bailar, fuerza `weather_mode = 0` antes de `state_mode = 1` para limpiar lentes, sol o lluvia.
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
    showHeaderFooter: Boolean = true
) {
    val context = LocalContext.current

    val rawResId = remember(context) {
        context.resources.getIdentifier(
            MiniAlmaRiveContract.RAW_RESOURCE_NAME,
            "raw",
            context.packageName
        )
    }
    val loadingGifResId = remember(context) {
        context.resources.getIdentifier(
            LOADING_GIF_RESOURCE_NAME,
            "raw",
            context.packageName
        )
    }

    var localRuntimeError by remember { mutableStateOf<String?>(null) }
    var isRiveViewMounted by remember(rawResId) { mutableStateOf(false) }
    var isRiveRevealed by remember(rawResId) { mutableStateOf(false) }

    // Inicializa el runtime nativo únicamente si `mini_alma.riv` existe en `res/raw/`.
    LaunchedEffect(rawResId) {
        if (rawResId == 0) {
            localRuntimeError = null
            onRiveReadyChanged(false, true, "Falta el archivo de animación")
            return@LaunchedEffect
        }
        val initResult = runCatching {
            Rive.init(context.applicationContext, RendererType.Canvas)
        }
        if (initResult.isSuccess) {
            localRuntimeError = null
            onRiveReadyChanged(true, false, null)
        } else {
            val message = initResult.exceptionOrNull()?.localizedMessage ?: "No se pudo iniciar la animación"
            localRuntimeError = message
            onRiveReadyChanged(false, false, message)
        }
    }

    // Espera ~2.6 s después de montar la vista para ocultar la carga/logo inicial de Rive.
    LaunchedEffect(isRiveViewMounted, rawResId) {
        if (isRiveViewMounted && !isRiveRevealed) {
            delay(MiniAlmaRiveContract.RIVE_SPLASH_HIDE_MS)
            isRiveRevealed = true
        }
    }

    val baseContainerAlpha = when (ambientMode) {
        AmbientLightMode.SLEEP -> 0.42f
        AmbientLightMode.NIGHT -> 0.72f
        AmbientLightMode.NORMAL -> 1.0f
    }
    val riveVisibilityAlpha by animateFloatAsState(
        targetValue = if (isRiveRevealed) baseContainerAlpha else 0f,
        animationSpec = tween(durationMillis = MiniAlmaRiveContract.REVEAL_FADE_MS),
        label = "mini_alma_reveal_alpha"
    )
    val loadingOverlayAlpha by animateFloatAsState(
        targetValue = if (uiState.isRiveReady && !isRiveRevealed) 1f else 0f,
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
                        uiState.isRiveReady && !isRiveRevealed -> "Preparando…"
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
            if (uiState.isRiveReady && rawResId != 0 && localRuntimeError == null) {
                // Mantiene la vista montada a alpha 0 durante ~2.6 s para que Rive cargue sin parpadeo.
                RiveMiniAlmaSurface(
                    rawResId = rawResId,
                    uiState = uiState,
                    isRevealed = isRiveRevealed,
                    onMounted = { isRiveViewMounted = true },
                    onRuntimeError = { reason ->
                        localRuntimeError = reason
                        onRiveReadyChanged(false, false, reason)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(riveVisibilityAlpha)
                        .testTag("duo_mini_alma_rive_view")
                )

                if (loadingOverlayAlpha > 0.02f) {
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
                    text = if (uiState.isRiveReady && !isRiveRevealed) "Un momento…" else uiState.statusText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!uiState.isRiveReady && uiState.errorReason != null) {
                    Text(
                        text = uiState.errorReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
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
    rawResId: Int,
    uiState: MiniAlmaUiState,
    isRevealed: Boolean,
    onMounted: () -> Unit,
    onRuntimeError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var riveViewRef by remember { mutableStateOf<RiveAnimationView?>(null) }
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

    // Al revelarse tras la carga inicial, asegura que el loop nativo siga avanzando (respirar/balancearse).
    LaunchedEffect(isRevealed, riveViewRef) {
        val view = riveViewRef ?: return@LaunchedEffect
        if (isRevealed) {
            runCatching { ensureMiniAlmaPlaying(view) }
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
            // Usar RendererType.Canvas asegura fondo realmente transparente (PorterDuff.CLEAR)
            // sobre el cielo de la tarjeta, y RiveTextureView ya configura isOpaque = false.
            val view = RiveAnimationView.Builder(viewContext)
                .setRendererType(RendererType.Canvas)
                .build()
            runCatching {
                view.setRiveResource(
                    resId = rawResId,
                    artboardName = MiniAlmaRiveContract.ARTBOARD_NAME,
                    stateMachineName = MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    fit = Fit.CONTAIN,
                    alignment = RiveAlignment.CENTER,
                    autoplay = false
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
                // Un solo arranque explícito de la State Machine con settleInitialState = false
                // para evitar doble registro y mantener el balanceo/respiración continuo.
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
                onMounted()
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "Error cargando animación de Mini Alma")
            }
            view
        },
        update = { view ->
            runCatching {
                // Solo envía inputs si realmente cambiaron, evitando reiniciar o frenar el controlador.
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
            riveViewRef = null
            runCatching { view.stop() }
        }
    )
}

private const val LOADING_GIF_RESOURCE_NAME = "carga_mini_alma"

@Composable
private fun MiniAlmaLoadingGif(
    resId: Int,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            ImageView(viewContext).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "Cargando a Mini Alma"
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(viewContext.resources, resId)
                        val drawable = ImageDecoder.decodeDrawable(source)
                        setImageDrawable(drawable)
                        if (drawable is AnimatedImageDrawable) {
                            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            drawable.start()
                        }
                    } else {
                        val bitmap = BitmapFactory.decodeResource(viewContext.resources, resId)
                        if (bitmap != null) {
                            setImageBitmap(bitmap)
                        }
                    }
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
