package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun EqWaveform(
    isPlaying: Boolean,
    barColor: Color,
    barCount: Int = 14,
    modifier: Modifier = Modifier
) {
    var animStep by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (isActive) {
                animStep++
                delay(70L) // ~14 fps smooth low-CPU EQ motion for OPPO Reno7
            }
        }
    }

    Canvas(modifier = modifier) {
        val count = barCount.coerceAtLeast(3)
        val totalWidth = size.width
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(2f)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until count) {
            val amplitude = if (isPlaying) {
                val t = animStep * 0.28f
                val wave1 = abs(sin(t + i * 0.65f))
                val wave2 = abs(sin(t * 1.45f - i * 0.42f))
                (0.22f + 0.78f * (wave1 * 0.6f + wave2 * 0.4f)).coerceIn(0.18f, 1f)
            } else {
                0.16f + 0.08f * abs(sin(i * 0.9f))
            }

            val barHeight = (size.height * amplitude).coerceAtLeast(4f)
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (size.height - barHeight) / 2f

            drawRoundRect(
                color = barColor.copy(alpha = if (isPlaying) 0.9f else 0.35f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner
            )
        }
    }
}
