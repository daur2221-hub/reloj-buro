package com.example.ui.components

import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import com.example.model.BurnInMode

/**
 * Calcula un desplazamiento sutil de 1 a 2 píxeles cada minuto para evitar
 * desgaste fijo en la pantalla AMOLED sin animación continua.
 */
fun calculateBurnInOffset(minuteTick: Long, mode: BurnInMode): IntOffset {
    if (mode == BurnInMode.OFF) return IntOffset.Zero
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
 * Patrón de ajedrez muy suave de 1-2 píxeles blanco/negro alternados
 * que se invierte cada minuto para proteger pantallas AMOLED.
 */
@Composable
fun AntiBurnInOverlay(
    minuteTick: Long,
    mode: BurnInMode,
    modifier: Modifier = Modifier
) {
    if (mode == BurnInMode.OFF) return

    val phase = (minuteTick % 2L).toInt()

    val tiledPaint = remember(phase) {
        val tileSize = 16
        val cellPx = 2 // 2px checkerboard cell
        val bitmap = ImageBitmap(tileSize, tileSize)
        val androidBitmap = bitmap.asAndroidBitmap()
        val darkTone = Color(0x16000000).toArgb()
        val lightTone = Color(0x06FFFFFF).toArgb()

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
