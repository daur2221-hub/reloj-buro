package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.core.Alignment as RiveAlignment
import app.rive.runtime.kotlin.core.Fit
import app.rive.runtime.kotlin.core.Rive
import com.example.model.AmbientLightMode

/**
 * Monta Mini Alma usando exclusivamente el archivo Rive `mini_alma.riv` (`res/raw/mini_alma.riv`).
 *
 * Reglas estrictas:
 * - Solo monta `RiveAnimationView` cuando `uiState.isRiveReady == true`.
 * - Si falta el `.riv` o falla el runtime, muestra un fallback neutro sin props dibujados por código.
 * - No oculta ni altera la marca/splash del plan gratuito de Rive.
 */
@Composable
fun MiniAlmaAvatar(
    uiState: MiniAlmaUiState,
    ambientMode: AmbientLightMode,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onRiveReadyChanged: (ready: Boolean, assetMissing: Boolean, errorReason: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val rawResId = remember(context) {
        context.resources.getIdentifier(
            MiniAlmaRiveContract.RAW_RESOURCE_NAME,
            "raw",
            context.packageName
        )
    }

    var localRuntimeError by remember { mutableStateOf<String?>(null) }

    // Inicializa el runtime nativo únicamente si `mini_alma.riv` existe en `res/raw/`.
    LaunchedEffect(rawResId) {
        if (rawResId == 0) {
            localRuntimeError = null
            onRiveReadyChanged(
                false,
                true,
                "Falta app/src/main/res/raw/mini_alma.riv"
            )
            return@LaunchedEffect
        }
        val initResult = runCatching {
            Rive.init(context.applicationContext)
        }
        if (initResult.isSuccess) {
            localRuntimeError = null
            onRiveReadyChanged(true, false, null)
        } else {
            val message = initResult.exceptionOrNull()?.localizedMessage ?: "Error al iniciar Rive"
            localRuntimeError = message
            onRiveReadyChanged(false, false, message)
        }
    }

    val containerAlpha = when (ambientMode) {
        AmbientLightMode.SLEEP -> 0.42f
        AmbientLightMode.NIGHT -> 0.72f
        AmbientLightMode.NORMAL -> 1.0f
    }
    val statusTint by animateColorAsState(
        targetValue = if (ambientMode == AmbientLightMode.NIGHT) secondaryText else accent.copy(alpha = 0.90f),
        animationSpec = tween(durationMillis = MiniAlmaRiveContract.BLEND_DURATION_MS),
        label = "mini_alma_status_tint"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("duo_mini_alma_card"),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = if (uiState.isRiveReady) uiState.stateMode.name.lowercase() else "esperando .riv",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .alpha(containerAlpha),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.isRiveReady && rawResId != 0 && localRuntimeError == null) {
                RiveMiniAlmaSurface(
                    rawResId = rawResId,
                    uiState = uiState,
                    onRuntimeError = { reason ->
                        localRuntimeError = reason
                        onRiveReadyChanged(false, false, reason)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("duo_mini_alma_rive_view")
                )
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

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = uiState.statusText,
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

@Composable
private fun RiveMiniAlmaSurface(
    rawResId: Int,
    uiState: MiniAlmaUiState,
    onRuntimeError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var riveViewRef by remember { mutableStateOf<RiveAnimationView?>(null) }
    var lastWakeSeq by remember { mutableIntStateOf(uiState.wakeTriggerSeq) }
    var lastDanceSeq by remember { mutableIntStateOf(uiState.danceTriggerSeq) }

    // Dispara `wake_trigger` una sola vez por incremento de secuencia.
    LaunchedEffect(uiState.wakeTriggerSeq, riveViewRef) {
        val view = riveViewRef ?: return@LaunchedEffect
        if (uiState.wakeTriggerSeq != lastWakeSeq) {
            lastWakeSeq = uiState.wakeTriggerSeq
            runCatching {
                view.fireState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_WAKE_TRIGGER
                )
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "No se pudo disparar wake_trigger")
            }
        }
    }

    // Dispara `dance_trigger` una sola vez por incremento de secuencia.
    LaunchedEffect(uiState.danceTriggerSeq, riveViewRef) {
        val view = riveViewRef ?: return@LaunchedEffect
        if (uiState.danceTriggerSeq != lastDanceSeq) {
            lastDanceSeq = uiState.danceTriggerSeq
            runCatching {
                view.fireState(
                    MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    MiniAlmaRiveContract.INPUT_DANCE_TRIGGER
                )
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "No se pudo disparar dance_trigger")
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            val view = RiveAnimationView(viewContext)
            runCatching {
                view.setRiveResource(
                    resId = rawResId,
                    artboardName = MiniAlmaRiveContract.ARTBOARD_NAME,
                    stateMachineName = MiniAlmaRiveContract.STATE_MACHINE_NAME,
                    fit = Fit.CONTAIN,
                    alignment = RiveAlignment.BOTTOM_CENTER,
                    autoplay = true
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
                riveViewRef = view
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "Error cargando mini_alma.riv")
            }
            view
        },
        update = { view ->
            runCatching {
                // Primero actualiza clima de forma directa para evitar slots superpuestos.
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
            }.onFailure { err ->
                onRuntimeError(err.localizedMessage ?: "Error actualizando inputs Rive")
            }
        },
        onRelease = { view ->
            riveViewRef = null
            runCatching { view.stop() }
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
                text = "Estado ${uiState.stateModeValue} · Clima ${uiState.weatherModeValue}",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryText,
                textAlign = TextAlign.Center
            )
        }
    }
}
