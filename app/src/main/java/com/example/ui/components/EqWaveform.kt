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
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun EqWaveform(
    isPlaying: Boolean,
    barColor: Color,
    barCount: Int = 12,
    modifier: Modifier = Modifier
) {
    var animStep by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (isActive) {
                animStep++
                delay(85L)
            }
        }
    }

    Canvas(modifier = modifier) {
        val count = barCount.coerceAtLeast(3)
        val totalWidth = size.width
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.44f).coerceIn(2f, 5.5f)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until count) {
            val amplitude = if (isPlaying) {
                val t = animStep * 0.24f
                val wave1 = abs(sin(t + i * 0.62f))
                val wave2 = abs(sin(t * 1.38f - i * 0.41f))
                (0.24f + 0.68f * (wave1 * 0.6f + wave2 * 0.4f)).coerceIn(0.20f, 0.92f)
            } else {
                0.18f + 0.08f * abs(sin(i * 0.85f))
            }

            val barHeight = (size.height * amplitude).coerceAtLeast(4f)
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (size.height - barHeight) / 2f

            drawRoundRect(
                color = barColor.copy(alpha = if (isPlaying) 0.82f else 0.30f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner
            )
        }
    }
}
