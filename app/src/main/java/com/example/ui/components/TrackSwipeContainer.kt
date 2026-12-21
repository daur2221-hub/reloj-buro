package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch

enum class GestureAxisLock {
    UNDECIDED,
    HORIZONTAL,
    VERTICAL
}

enum class TrackSwipeDirection {
    NONE,
    NEXT,
    PREVIOUS
}

/**
 * Decide de forma determinista el eje del gesto tras superar `touchSlop`.
 */
fun resolveGestureAxisLock(
    dx: Float,
    dy: Float,
    touchSlopPx: Float,
    biasFactor: Float = 1.15f
): GestureAxisLock {
    val absDx = abs(dx)
    val absDy = abs(dy)
    if (absDx <= touchSlopPx && absDy <= touchSlopPx) return GestureAxisLock.UNDECIDED
    return when {
        absDx >= absDy * biasFactor && absDx > touchSlopPx -> GestureAxisLock.HORIZONTAL
        absDy > absDx * biasFactor && absDy > touchSlopPx -> GestureAxisLock.VERTICAL
        absDx > absDy && absDx > touchSlopPx -> GestureAxisLock.HORIZONTAL
        absDy > touchSlopPx -> GestureAxisLock.VERTICAL
        else -> GestureAxisLock.UNDECIDED
    }
}

/**
 * Evalúa si un deslizamiento horizontal supera el umbral de distancia o velocidad.
 * Izquierda (negativo) = siguiente canción, Derecha (positivo) = canción anterior.
 */
fun resolveTrackSwipeAction(
    totalDx: Float,
    velocityX: Float,
    distanceThresholdPx: Float,
    velocityThresholdPx: Float,
    minDragForFlingPx: Float
): TrackSwipeDirection {
    val absDx = abs(totalDx)
    val passedDistance = absDx >= distanceThresholdPx
    val passedFling = abs(velocityX) >= velocityThresholdPx && absDx >= minDragForFlingPx
    if (!passedDistance && !passedFling) return TrackSwipeDirection.NONE
    return when {
        passedDistance && totalDx < 0f -> TrackSwipeDirection.NEXT
        passedDistance && totalDx > 0f -> TrackSwipeDirection.PREVIOUS
        passedFling && velocityX < 0f -> TrackSwipeDirection.NEXT
        passedFling && velocityX > 0f -> TrackSwipeDirection.PREVIOUS
        else -> TrackSwipeDirection.NONE
    }
}

/**
 * Contenedor de gesto horizontal exclusivo para la carátula / zona del reproductor.
 *
 * Estrategia anticonflicto explícita con HorizontalPager / VerticalPager:
 * 1) Escucha en PointerEventPass.Main dentro del hijo (se ejecuta antes que el pager padre).
 * 2) Al superar touchSlop bloquea el eje: si es horizontal dominante, activa `onHorizontalLockChanged(true)`
 *    (deshabilitando `userScrollEnabled` del HorizontalPager como doble seguro) y consume cada evento
 *    incluido el UP (evitando mover el pager y evitando un tap falso en `clickable`).
 * 3) Si el gesto es vertical dominante, no consume nada para que el VerticalPager de Duo siga intacto.
 * 4) Si es tap (sin superar touchSlop), no consume nada y `clickable` sigue abriendo la app de música.
 */
@Composable
fun TrackSwipeBox(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onHorizontalLockChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    swipeThreshold: Dp = 52.dp,
    velocityThresholdDpPerSec: Dp = 360.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()

    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnLockChanged by rememberUpdatedState(onHorizontalLockChanged)

    val offsetX = remember { Animatable(0f) }
    val alphaAnim = remember { Animatable(1f) }

    val thresholdPx = with(density) { swipeThreshold.toPx() }
    val minDragForFlingPx = with(density) { 18.dp.toPx() }
    val velocityThresholdPx = with(density) { velocityThresholdDpPerSec.toPx() }
    val maxDragPx = with(density) { 86.dp.toPx() }
    val exitShiftPx = with(density) { 52.dp.toPx() }
    val enterShiftPx = with(density) { 36.dp.toPx() }

    DisposableEffect(Unit) {
        onDispose {
            currentOnLockChanged(false)
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = offsetX.value
                alpha = alphaAnim.value
            }
            .pointerInput(thresholdPx, velocityThresholdPx, viewConfig.touchSlop) {
                val touchSlop = viewConfig.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    val downPos = down.position
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    var lock = GestureAxisLock.UNDECIDED
                    var totalDx = 0f

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                            if (!change.pressed) {
                                // Pointer UP
                                if (lock == GestureAxisLock.HORIZONTAL) {
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val vx = velocityTracker.calculateVelocity().x
                                    change.consume()
                                    val action = resolveTrackSwipeAction(
                                        totalDx = totalDx,
                                        velocityX = vx,
                                        distanceThresholdPx = thresholdPx,
                                        velocityThresholdPx = velocityThresholdPx,
                                        minDragForFlingPx = minDragForFlingPx
                                    )
                                    when (action) {
                                        TrackSwipeDirection.NEXT -> {
                                            currentOnNext()
                                            scope.launch {
                                                launch {
                                                    alphaAnim.animateTo(0.28f, tween(85, easing = FastOutLinearInEasing))
                                                }
                                                offsetX.animateTo(-exitShiftPx, tween(95, easing = FastOutLinearInEasing))
                                                offsetX.snapTo(enterShiftPx)
                                                launch {
                                                    alphaAnim.animateTo(1f, tween(170))
                                                }
                                                offsetX.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = 0.78f,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                        TrackSwipeDirection.PREVIOUS -> {
                                            currentOnPrevious()
                                            scope.launch {
                                                launch {
                                                    alphaAnim.animateTo(0.28f, tween(85, easing = FastOutLinearInEasing))
                                                }
                                                offsetX.animateTo(exitShiftPx, tween(95, easing = FastOutLinearInEasing))
                                                offsetX.snapTo(-enterShiftPx)
                                                launch {
                                                    alphaAnim.animateTo(1f, tween(170))
                                                }
                                                offsetX.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = 0.78f,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                        TrackSwipeDirection.NONE -> {
                                            scope.launch {
                                                launch { alphaAnim.animateTo(1f, tween(140)) }
                                                offsetX.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = 0.72f,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                                break
                            }

                            val dx = change.position.x - downPos.x
                            val dy = change.position.y - downPos.y
                            totalDx = dx
                            velocityTracker.addPosition(change.uptimeMillis, change.position)

                            if (lock == GestureAxisLock.UNDECIDED) {
                                lock = resolveGestureAxisLock(dx, dy, touchSlop)
                                if (lock == GestureAxisLock.HORIZONTAL) {
                                    currentOnLockChanged(true)
                                    change.consume()
                                } else if (lock == GestureAxisLock.VERTICAL) {
                                    // Libera el gesto inmediatamente para que VerticalPager (Duo) responda.
                                    break
                                }
                            } else if (lock == GestureAxisLock.HORIZONTAL) {
                                change.consume()
                                val visualDx = (dx * 0.50f).coerceIn(-maxDragPx, maxDragPx)
                                val dragAlpha = (1f - (abs(visualDx) / (maxDragPx * 3.8f))).coerceIn(0.76f, 1f)
                                scope.launch {
                                    offsetX.snapTo(visualDx)
                                    alphaAnim.snapTo(dragAlpha)
                                }
                            }
                        }
                    } finally {
                        if (lock == GestureAxisLock.HORIZONTAL) {
                            currentOnLockChanged(false)
                            // Si se canceló el gesto (sin llegar a UP), regresa a origen suavemente.
                            if (offsetX.value != 0f && !offsetX.isRunning) {
                                scope.launch {
                                    launch { alphaAnim.animateTo(1f, tween(120)) }
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium))
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = contentAlignment,
        content = content
    )
}
