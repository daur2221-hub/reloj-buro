package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.AmbientLightMode

/**
 * Aplica el tinte rojo nocturno solo en desuso (cuando no está en despertar temporal
 * por interacción ni sobre pantallas de color/configuración).
 * En modo Dormir oscurece prácticamente a 0 brillo interceptando el primer toque
 * únicamente para despertar sin activar controles debajo.
 */
@Composable
fun AmbientLightOverlay(
    ambientMode: AmbientLightMode,
    isTemporarilyBright: Boolean,
    suppressRedTint: Boolean,
    onWakeFromSleep: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        ambientMode == AmbientLightMode.SLEEP -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFA000000))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val up = waitForUpOrCancellation()
                            up?.consume()
                            onWakeFromSleep()
                        }
                    }
            )
        }
        ambientMode == AmbientLightMode.NIGHT && !isTemporarilyBright && !suppressRedTint -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0x523B0404))
            )
        }
    }
}
