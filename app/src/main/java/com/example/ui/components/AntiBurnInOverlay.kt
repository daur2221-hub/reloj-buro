package com.example.ui.components

import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.BurnInMode
import com.example.ui.theme.BuroCardBorder

fun calculateBurnInOffset(
    minuteTick: Long,
    mode: BurnInMode,
    isEngaged: Boolean = true
): IntOffset {
    if (mode == BurnInMode.OFF || !isEngaged) return IntOffset.Zero
    val pattern = listOf(
        IntOffset(0, 0),
        IntOffset(1, 0),
        IntOffset(2, 1),
        IntOffset(1, 2),
        IntOffset(0, 2),
        IntOffset(-1, 1),
        IntOffset(-2, 0),
        IntOffset(-1, -1),
        IntOffset(0, -2),
        IntOffset(1, -1)
    )
    val idx = (minuteTick % pattern.size).toInt().coerceAtLeast(0)
    return pattern[idx]
}

/**
 * Patrón de ajedrez muy suave de 1-2 píxeles blanco/negro alternados cada minuto.
 * Se activa tras el tiempo sin interacción configurado (3, 5 o 10 min) en cualquier modo,
 * o durante la prueba visual de 5 s desde Configuración.
 */
@Composable
fun AntiBurnInOverlay(
    minuteTick: Long,
    mode: BurnInMode,
    isEngaged: Boolean = true,
    testHighVisibility: Boolean = false,
    modifier: Modifier = Modifier
) {
    val active = (mode != BurnInMode.OFF && isEngaged) || testHighVisibility
    if (!active) return

    val phase = (minuteTick % 2L).toInt()

    val tiledPaint = remember(phase, testHighVisibility) {
        val tileSize = 24
        val cellPx = if (testHighVisibility) 4 else 2
        val bitmap = ImageBitmap(tileSize, tileSize)
        val androidBitmap = bitmap.asAndroidBitmap()
        val darkTone = if (testHighVisibility) Color(0x66000000).toArgb() else Color(0x18000000).toArgb()
        val lightTone = if (testHighVisibility) Color(0x28FFFFFF).toArgb() else Color(0x07FFFFFF).toArgb()

        for (y in 0 until tileSize) {
            for (x in 0 until tileSize) {
                val cellX = x / cellPx
                val cellY = y / cellPx
                val isEven = ((cellX + cellY + phase) % 2) == 0
                androidBitmap.setPixel(x, y, if (isEven) darkTone else lightTone)
            }
        }

        val shader = BitmapShader(androidBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        Paint().apply {
            asFrameworkPaint().shader = shader
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            canvas.drawRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                paint = tiledPaint
            )
        }
    }
}

/**
 * Vista previa ampliada (8x) del patrón de ajedrez para verificarlo en Configuración.
 */
@Composable
fun BurnInMagnifiedPreview(
    minuteTick: Long,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val phase = (minuteTick % 2L).toInt()
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, BuroCardBorder, RoundedCornerShape(10.dp))
    ) {
        drawRect(color = Color(0xFF1A2230))
        if (!enabled) return@Canvas
        val cell = 8.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val even = ((r + c + phase) % 2) == 0
                drawRect(
                    color = if (even) Color(0x55000000) else Color(0x22FFFFFF),
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell)
                )
            }
        }
    }
}
