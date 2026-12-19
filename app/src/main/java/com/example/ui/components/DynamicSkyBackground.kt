package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class SkyKeyframe(
    val minute: Int,
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val starOpacity: Float
)

private val SkyKeyframes = listOf(
    SkyKeyframe(0, Color(0xFF020409), Color(0xFF050912), Color(0xFF09101D), 0.34f),     // Madrugada
    SkyKeyframe(270, Color(0xFF050814), Color(0xFF0D1426), Color(0xFF1A1F33), 0.25f),   // Pre-amanecer
    SkyKeyframe(360, Color(0xFF283A63), Color(0xFF7D535E), Color(0xFFD9875B), 0.03f),   // Amanecer
    SkyKeyframe(480, Color(0xFF2A5E9E), Color(0xFF4984BD), Color(0xFF7FB3DE), 0.0f),    // Mañana
    SkyKeyframe(750, Color(0xFF2E6FB8), Color(0xFF4F93D1), Color(0xFF88BDE6), 0.0f),    // Mediodía (12:30 - 13:30)
    SkyKeyframe(990, Color(0xFF2F639E), Color(0xFF5683B5), Color(0xFFA68F7E), 0.0f),    // Tarde
    SkyKeyframe(1140, Color(0xFF1E2645), Color(0xFF6B3B48), Color(0xFFBD6742), 0.06f),  // Atardecer
    SkyKeyframe(1260, Color(0xFF040711), Color(0xFF080E1C), Color(0xFF0F1629), 0.30f),  // Noche
    SkyKeyframe(1440, Color(0xFF020409), Color(0xFF050912), Color(0xFF09101D), 0.34f)   // Medianoche
)

internal fun sampleSkyColors(minuteOfDay: Int): Triple<Color, Color, Color> {
    val clampedMin = minuteOfDay.coerceIn(0, 1439)
    val idx = SkyKeyframes.indexOfLast { it.minute <= clampedMin }.coerceIn(0, SkyKeyframes.lastIndex - 1)
    val a = SkyKeyframes[idx]
    val b = SkyKeyframes[idx + 1]
    val span = (b.minute - a.minute).coerceAtLeast(1)
    val t = (clampedMin - a.minute).toFloat() / span.toFloat()
    return Triple(lerp(a.top, b.top, t), lerp(a.mid, b.mid, t), lerp(a.bottom, b.bottom, t))
}

private data class StarPoint(val xFrac: Float, val yFrac: Float, val radiusDp: Float, val alphaScale: Float)

@Composable
fun DynamicSkyBackground(
    minuteOfDay: Int,
    ambientMode: AmbientLightMode,
    modifier: Modifier = Modifier
) {
    val stars = remember {
        listOf(
            StarPoint(0.08f, 0.14f, 1.0f, 0.8f),
            StarPoint(0.15f, 0.28f, 0.8f, 0.6f),
            StarPoint(0.22f, 0.11f, 1.2f, 0.9f),
            StarPoint(0.31f, 0.22f, 0.8f, 0.5f),
            StarPoint(0.39f, 0.09f, 1.0f, 0.7f),
            StarPoint(0.46f, 0.31f, 0.9f, 0.5f),
            StarPoint(0.54f, 0.15f, 1.3f, 0.95f),
            StarPoint(0.62f, 0.25f, 0.8f, 0.6f),
            StarPoint(0.68f, 0.10f, 1.0f, 0.75f),
            StarPoint(0.76f, 0.20f, 1.1f, 0.8f),
            StarPoint(0.84f, 0.13f, 0.8f, 0.55f),
            StarPoint(0.91f, 0.27f, 1.2f, 0.85f),
            StarPoint(0.12f, 0.41f, 0.8f, 0.45f),
            StarPoint(0.27f, 0.37f, 0.9f, 0.5f),
            StarPoint(0.49f, 0.44f, 0.8f, 0.4f),
            StarPoint(0.72f, 0.39f, 1.0f, 0.55f),
            StarPoint(0.88f, 0.43f, 0.8f, 0.45f),
            StarPoint(0.58f, 0.07f, 0.9f, 0.7f),
            StarPoint(0.95f, 0.16f, 0.9f, 0.6f),
            StarPoint(0.04f, 0.21f, 1.0f, 0.65f)
        )
    }

    val clampedMin = minuteOfDay.coerceIn(0, 1439)

    Canvas(modifier = modifier.fillMaxSize()) {
        if (ambientMode == AmbientLightMode.SLEEP) {
            drawRect(color = Color.Black)
            return@Canvas
        }

        // Interpolate sky colors smoothly
        val idx = SkyKeyframes.indexOfLast { it.minute <= clampedMin }.coerceIn(0, SkyKeyframes.lastIndex - 1)
        val a = SkyKeyframes[idx]
        val b = SkyKeyframes[idx + 1]
        val span = (b.minute - a.minute).coerceAtLeast(1)
        val t = (clampedMin - a.minute).toFloat() / span.toFloat()

        var (topColor, midColor, bottomColor) = sampleSkyColors(clampedMin)
        var starAlpha = a.starOpacity + (b.starOpacity - a.starOpacity) * t

        // Night mode dims deeply and shifts palette toward gentle crimson for dark rooms
        if (ambientMode == AmbientLightMode.NIGHT) {
            val nightFloor = Color(0xFF050101)
            val nightHorizon = Color(0xFF160404)
            topColor = lerp(topColor, nightFloor, 0.86f)
            midColor = lerp(midColor, nightFloor, 0.84f)
            bottomColor = lerp(bottomColor, nightHorizon, 0.82f)
            starAlpha *= 0.45f
        } else if (clampedMin >= 1200 || clampedMin <= 340) {
            // Subtle natural night dimness even when room light hasn't turned off yet
            topColor = lerp(topColor, Color.Black, 0.25f)
            midColor = lerp(midColor, Color(0xFF04070E), 0.22f)
        }

        drawRect(
            brush = Brush.verticalGradient(
                0.0f to topColor,
                0.55f to midColor,
                1.0f to bottomColor
            )
        )

        // Subtle sparse stars only during night phases
        if (starAlpha > 0.02f) {
            val starColorBase = if (ambientMode == AmbientLightMode.NIGHT) {
                Color(0xFFD9645A)
            } else {
                Color(0xFFE6ECF5)
            }
            stars.forEach { star ->
                drawCircle(
                    color = starColorBase.copy(alpha = (starAlpha * star.alphaScale).coerceIn(0f, 0.4f)),
                    radius = star.radiusDp.dp.toPx(),
                    center = Offset(size.width * star.xFrac, size.height * star.yFrac)
                )
            }
        }

        // Coherent celestial body position (Sun 06:00-19:30, Moon 19:30-06:00)
        val isDayBody = clampedMin in 360..1170
        val arcProgress = if (isDayBody) {
            (clampedMin - 360).toFloat() / (1170 - 360).toFloat()
        } else {
            val nightElapsed = if (clampedMin > 1170) clampedMin - 1170 else (1440 - 1170) + clampedMin
            nightElapsed.toFloat() / (1440 - 1170 + 360).toFloat()
        }.coerceIn(0f, 1f)

        val bodyX = size.width * (0.14f + 0.72f * arcProgress)
        val arcHeight = sin(arcProgress * PI).toFloat()
        val bodyY = size.height * (0.64f - 0.46f * arcHeight)
        val bodyCenter = Offset(bodyX, bodyY)

        if (isDayBody) {
            val sunCore = if (ambientMode == AmbientLightMode.NIGHT) {
                Color(0xFF7D231E)
            } else {
                lerp(Color(0xFFFFB26B), Color(0xFFFFE6B8), arcHeight)
            }
            val sunRadius = size.minDimension * 0.055f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(sunCore.copy(alpha = 0.24f), Color.Transparent),
                    center = bodyCenter,
                    radius = sunRadius * 3.4f
                ),
                radius = sunRadius * 3.4f,
                center = bodyCenter
            )
            drawCircle(
                color = sunCore.copy(alpha = if (ambientMode == AmbientLightMode.NIGHT) 0.45f else 0.85f),
                radius = sunRadius,
                center = bodyCenter
            )
        } else {
            val moonColor = if (ambientMode == AmbientLightMode.NIGHT) {
                Color(0xFF9C342E)
            } else {
                Color(0xFFD9E1EE)
            }
            val moonRadius = size.minDimension * 0.042f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(moonColor.copy(alpha = 0.14f), Color.Transparent),
                    center = bodyCenter,
                    radius = moonRadius * 2.8f
                ),
                radius = moonRadius * 2.8f,
                center = bodyCenter
            )
            drawCircle(
                color = moonColor.copy(alpha = if (ambientMode == AmbientLightMode.NIGHT) 0.55f else 0.82f),
                radius = moonRadius,
                center = bodyCenter
            )
            // Crescent cutout matching sky background tone
            val cutoutOffset = Offset(
                bodyCenter.x + moonRadius * 0.38f,
                bodyCenter.y - moonRadius * 0.22f
            )
            val skySample = lerp(topColor, midColor, (bodyY / size.height).coerceIn(0f, 1f))
            drawCircle(
                color = skySample,
                radius = moonRadius * 0.88f,
                center = cutoutOffset
            )
        }
    }
}
