package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import com.example.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.sin

private data class SkyKeyframe(
    val minute: Int,
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val starOpacity: Float
)

private val SkyKeyframes = listOf(
    SkyKeyframe(0, Color(0xFF020409), Color(0xFF050912), Color(0xFF09101D), 0.42f),     // Madrugada
    SkyKeyframe(270, Color(0xFF050814), Color(0xFF0D1426), Color(0xFF1A1F33), 0.30f),   // Pre-amanecer
    SkyKeyframe(360, Color(0xFF283A63), Color(0xFF7D535E), Color(0xFFD9875B), 0.04f),   // Amanecer
    SkyKeyframe(480, Color(0xFF2A5E9E), Color(0xFF4984BD), Color(0xFF7FB3DE), 0.0f),    // Mañana
    SkyKeyframe(750, Color(0xFF2E6FB8), Color(0xFF4F93D1), Color(0xFF88BDE6), 0.0f),    // Mediodía (12:30 - 13:30)
    SkyKeyframe(990, Color(0xFF2F639E), Color(0xFF5683B5), Color(0xFFA68F7E), 0.0f),    // Tarde (16:30)
    SkyKeyframe(1140, Color(0xFF1E2645), Color(0xFF6B3B48), Color(0xFFBD6742), 0.08f),  // Atardecer
    SkyKeyframe(1260, Color(0xFF040711), Color(0xFF080E1C), Color(0xFF0F1629), 0.36f),  // Noche
    SkyKeyframe(1440, Color(0xFF020409), Color(0xFF050912), Color(0xFF09101D), 0.42f)   // Medianoche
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

internal fun isRainyCondition(condition: WeatherCondition): Boolean =
    condition == WeatherCondition.RAIN || condition == WeatherCondition.STORM

internal fun isBrightDaySky(minuteOfDay: Int, ambientMode: AmbientLightMode): Boolean =
    ambientMode == AmbientLightMode.NORMAL && minuteOfDay in 380..1120

private data class StarPoint(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val alphaScale: Float,
    val twinklePhase: Float,
    val twinkleSpeed: Float
)

private data class CloudSpec(
    val initialX: Float,
    val yFrac: Float,
    val widthFrac: Float,
    val heightFrac: Float,
    val speedCyclesPerLoop: Float,
    val alpha: Float,
    val isFrontLayer: Boolean
)

private data class RainDropSpec(
    val xFrac: Float,
    val startPhase: Float,
    val speed: Float,
    val lengthDp: Float,
    val alpha: Float
)

/**
 * Cielo vivo ligero para buró:
 * - Un único reloj de animación compartido (`rememberInfiniteTransition`) y cero objetos por frame.
 * - Siluetas de horizonte/cerros cacheadas en `drawWithCache` (solo se reconstruyen al cambiar tamaño).
 * - Dos capas de nubes con parallax lento, sol/luna en arco real, estrellas con parpadeo irregular
 *   y lluvia suave únicamente cuando el clima real es lluvia/tormenta.
 * - En modo noche rojo se reduce a su versión mínima oscura (sin nubes brillantes ni efecto lámpara).
 */
@Composable
fun DynamicSkyBackground(
    minuteOfDay: Int,
    ambientMode: AmbientLightMode,
    weatherCondition: WeatherCondition = WeatherCondition.CLEAR_NIGHT,
    modifier: Modifier = Modifier
) {
    if (ambientMode == AmbientLightMode.SLEEP) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    onDrawBehind { drawRect(color = Color.Black) }
                }
        )
        return
    }

    val stars = remember {
        listOf(
            StarPoint(0.06f, 0.14f, 1.0f, 0.85f, 0.1f, 1.7f),
            StarPoint(0.14f, 0.27f, 0.8f, 0.65f, 1.3f, 2.3f),
            StarPoint(0.21f, 0.10f, 1.3f, 0.95f, 2.6f, 1.5f),
            StarPoint(0.29f, 0.22f, 0.8f, 0.55f, 0.8f, 2.9f),
            StarPoint(0.36f, 0.09f, 1.1f, 0.78f, 3.4f, 1.9f),
            StarPoint(0.43f, 0.30f, 0.9f, 0.58f, 4.1f, 2.1f),
            StarPoint(0.51f, 0.14f, 1.3f, 0.95f, 1.9f, 1.4f),
            StarPoint(0.58f, 0.24f, 0.8f, 0.62f, 5.0f, 2.6f),
            StarPoint(0.64f, 0.08f, 1.0f, 0.80f, 2.2f, 1.8f),
            StarPoint(0.71f, 0.19f, 1.1f, 0.84f, 0.5f, 2.2f),
            StarPoint(0.78f, 0.12f, 0.8f, 0.60f, 3.8f, 2.7f),
            StarPoint(0.86f, 0.25f, 1.2f, 0.88f, 1.1f, 1.6f),
            StarPoint(0.92f, 0.15f, 0.9f, 0.72f, 4.6f, 2.0f),
            StarPoint(0.11f, 0.39f, 0.8f, 0.48f, 2.9f, 2.4f),
            StarPoint(0.25f, 0.36f, 0.9f, 0.52f, 5.4f, 1.7f),
            StarPoint(0.47f, 0.42f, 0.8f, 0.44f, 0.9f, 2.8f),
            StarPoint(0.69f, 0.37f, 1.0f, 0.58f, 3.1f, 1.9f),
            StarPoint(0.84f, 0.41f, 0.8f, 0.48f, 4.9f, 2.5f),
            StarPoint(0.55f, 0.06f, 0.9f, 0.72f, 1.7f, 2.2f),
            StarPoint(0.95f, 0.29f, 0.9f, 0.65f, 0.3f, 1.5f),
            StarPoint(0.03f, 0.23f, 1.0f, 0.70f, 2.4f, 2.1f),
            StarPoint(0.39f, 0.19f, 0.7f, 0.50f, 4.3f, 3.0f),
            StarPoint(0.62f, 0.31f, 0.8f, 0.52f, 1.5f, 2.4f),
            StarPoint(0.75f, 0.06f, 1.0f, 0.76f, 3.6f, 1.6f)
        )
    }

    val clouds = remember {
        listOf(
            // Capa trasera (más lenta, más tenue)
            CloudSpec(initialX = 0.08f, yFrac = 0.20f, widthFrac = 0.24f, heightFrac = 0.08f, speedCyclesPerLoop = 1.0f, alpha = 0.18f, isFrontLayer = false),
            CloudSpec(initialX = 0.46f, yFrac = 0.14f, widthFrac = 0.28f, heightFrac = 0.09f, speedCyclesPerLoop = 1.0f, alpha = 0.16f, isFrontLayer = false),
            CloudSpec(initialX = 0.82f, yFrac = 0.28f, widthFrac = 0.22f, heightFrac = 0.075f, speedCyclesPerLoop = 1.0f, alpha = 0.17f, isFrontLayer = false),
            // Capa delantera (ligeramente más rápida, parallax sutil)
            CloudSpec(initialX = 0.22f, yFrac = 0.34f, widthFrac = 0.26f, heightFrac = 0.095f, speedCyclesPerLoop = 2.0f, alpha = 0.24f, isFrontLayer = true),
            CloudSpec(initialX = 0.68f, yFrac = 0.40f, widthFrac = 0.30f, heightFrac = 0.10f, speedCyclesPerLoop = 2.0f, alpha = 0.22f, isFrontLayer = true)
        )
    }

    val rainDrops = remember {
        List(26) { i ->
            val seed = (i * 37) % 100
            RainDropSpec(
                xFrac = ((i * 0.041f) + (seed * 0.0017f)) % 1.0f,
                startPhase = (i * 0.137f) % 1.0f,
                speed = 9f + (i % 5) * 1.6f,
                lengthDp = 12f + (i % 4) * 3f,
                alpha = 0.14f + (i % 3) * 0.06f
            )
        }
    }

    val clampedMin = minuteOfDay.coerceIn(0, 1439)
    val isNightRed = ambientMode == AmbientLightMode.NIGHT
    val isRaining = isRainyCondition(weatherCondition)

    // Un único reloj lento compartido para nubes, estrellas y lluvia (cero allocations).
    val infiniteTransition = rememberInfiniteTransition(label = "sky_living_clock")
    val skyPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sky_phase"
    )
    // Oscilación suave para parpadeo de estrellas y lluvia fluida sin crear otro animador pesado.
    val twinklePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat() * 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 60_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sky_twinkle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height

                // Cerros lejanos y cercanos cacheados por tamaño (cero Path por frame).
                val backHills = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.78f)
                    cubicTo(w * 0.18f, h * 0.68f, w * 0.34f, h * 0.76f, w * 0.52f, h * 0.72f)
                    cubicTo(w * 0.70f, h * 0.67f, w * 0.85f, h * 0.77f, w, h * 0.71f)
                    lineTo(w, h)
                    close()
                }
                val frontHills = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.86f)
                    cubicTo(w * 0.22f, h * 0.79f, w * 0.42f, h * 0.90f, w * 0.66f, h * 0.82f)
                    cubicTo(w * 0.82f, h * 0.77f, w * 0.92f, h * 0.86f, w, h * 0.83f)
                    lineTo(w, h)
                    close()
                }

                // Gradiente base según hora real
                val idx = SkyKeyframes.indexOfLast { it.minute <= clampedMin }
                    .coerceIn(0, SkyKeyframes.lastIndex - 1)
                val a = SkyKeyframes[idx]
                val b = SkyKeyframes[idx + 1]
                val span = (b.minute - a.minute).coerceAtLeast(1)
                val t = (clampedMin - a.minute).toFloat() / span.toFloat()

                var (topColor, midColor, bottomColor) = sampleSkyColors(clampedMin)
                var baseStarAlpha = a.starOpacity + (b.starOpacity - a.starOpacity) * t

                if (isRaining && !isNightRed) {
                    val overcast = Color(0xFF283445)
                    topColor = lerp(topColor, overcast, 0.38f)
                    midColor = lerp(midColor, overcast, 0.34f)
                    bottomColor = lerp(bottomColor, overcast, 0.28f)
                    baseStarAlpha *= 0.25f
                }

                if (isNightRed) {
                    val nightFloor = Color(0xFF040101)
                    val nightHorizon = Color(0xFF140303)
                    topColor = lerp(topColor, nightFloor, 0.90f)
                    midColor = lerp(midColor, nightFloor, 0.88f)
                    bottomColor = lerp(bottomColor, nightHorizon, 0.84f)
                    baseStarAlpha *= 0.38f
                } else if (clampedMin >= 1200 || clampedMin <= 340) {
                    topColor = lerp(topColor, Color.Black, 0.24f)
                    midColor = lerp(midColor, Color(0xFF04070E), 0.20f)
                }

                val skyBrush = Brush.verticalGradient(
                    0.0f to topColor,
                    0.56f to midColor,
                    1.0f to bottomColor
                )

                val backRidgeColor = lerp(bottomColor, Color.Black, if (isNightRed) 0.58f else 0.42f)
                val frontRidgeColor = lerp(bottomColor, Color.Black, if (isNightRed) 0.78f else 0.68f)

                val isDayBody = clampedMin in 360..1170
                val arcProgress = if (isDayBody) {
                    (clampedMin - 360).toFloat() / (1170 - 360).toFloat()
                } else {
                    val nightElapsed = if (clampedMin > 1170) clampedMin - 1170 else (1440 - 1170) + clampedMin
                    nightElapsed.toFloat() / (1440 - 1170 + 360).toFloat()
                }.coerceIn(0f, 1f)

                val bodyX = w * (0.14f + 0.72f * arcProgress)
                val arcHeight = sin(arcProgress * PI).toFloat()
                val bodyY = h * (0.64f - 0.46f * arcHeight)
                val bodyCenter = Offset(bodyX, bodyY)
                val skyAtBody = lerp(topColor, midColor, (bodyY / h).coerceIn(0f, 1f))

                val cloudColorBase = when {
                    isNightRed -> Color.Transparent
                    clampedMin in 340..420 || clampedMin in 1080..1190 -> Color(0xFFFFD8C2)
                    clampedMin in 421..1079 -> Color(0xFFF3F7FC)
                    else -> Color(0xFF536382)
                }

                val rainColorBase = if (isNightRed) Color(0xFF9E3C37) else Color(0xFFBBD4F0)
                val starColorBase = if (isNightRed) Color(0xFFD05A50) else Color(0xFFECF2FA)

                val sunRadius = size.minDimension * 0.056f
                val moonRadius = size.minDimension * 0.044f
                val sunCore = if (isNightRed) Color(0xFF6B1E1A) else lerp(Color(0xFFFFB26B), Color(0xFFFFEAB8), arcHeight)
                val moonColor = if (isNightRed) Color(0xFF8C2D28) else Color(0xFFDCE4F2)

                val celestialGlowBrush = if (isDayBody) {
                    Brush.radialGradient(
                        colors = listOf(sunCore.copy(alpha = if (isNightRed) 0.14f else 0.28f), Color.Transparent),
                        center = bodyCenter,
                        radius = sunRadius * 3.6f
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(moonColor.copy(alpha = if (isNightRed) 0.10f else 0.18f), Color.Transparent),
                        center = bodyCenter,
                        radius = moonRadius * 3.0f
                    )
                }

                onDrawBehind {
                    // 1. Gradiente base del cielo
                    drawRect(brush = skyBrush)

                    // 2. Estrellas nocturnas con parpadeo irregular y sutil
                    if (baseStarAlpha > 0.02f) {
                        stars.forEach { star ->
                            val pulse = 0.68f + 0.32f * sin(twinklePhase * star.twinkleSpeed * 0.14f + star.twinklePhase)
                            val alpha = (baseStarAlpha * star.alphaScale * pulse).coerceIn(0f, 0.55f)
                            drawCircle(
                                color = starColorBase.copy(alpha = alpha),
                                radius = star.radiusDp.dp.toPx(),
                                center = Offset(w * star.xFrac, h * star.yFrac)
                            )
                        }
                    }

                    // 3. Sol o Luna siguiendo el arco real
                    if (isDayBody) {
                        drawCircle(
                            brush = celestialGlowBrush,
                            radius = sunRadius * 3.6f,
                            center = bodyCenter
                        )
                        drawCircle(
                            color = sunCore.copy(alpha = if (isNightRed) 0.42f else if (isRaining) 0.48f else 0.88f),
                            radius = sunRadius,
                            center = bodyCenter
                        )
                    } else {
                        drawCircle(
                            brush = celestialGlowBrush,
                            radius = moonRadius * 3.0f,
                            center = bodyCenter
                        )
                        drawCircle(
                            color = moonColor.copy(alpha = if (isNightRed) 0.48f else 0.86f),
                            radius = moonRadius,
                            center = bodyCenter
                        )
                        drawCircle(
                            color = skyAtBody,
                            radius = moonRadius * 0.86f,
                            center = Offset(
                                bodyCenter.x + moonRadius * 0.38f,
                                bodyCenter.y - moonRadius * 0.22f
                            )
                        )
                    }

                    // 4. Dos capas de nubes suaves con parallax lento (apagadas en modo noche rojo)
                    if (!isNightRed) {
                        val cloudScale = when {
                            isRaining -> 1.45f
                            weatherCondition == WeatherCondition.CLOUDY -> 1.25f
                            weatherCondition == WeatherCondition.PARTLY_CLOUDY -> 1.1f
                            clampedMin >= 1200 || clampedMin <= 340 -> 0.55f
                            else -> 0.90f
                        }
                        clouds.forEach { cloud ->
                            val rawX = (cloud.initialX + skyPhase * cloud.speedCyclesPerLoop) % 1.38f
                            val cx = (rawX - 0.19f) * w
                            val cy = cloud.yFrac * h
                            val cw = cloud.widthFrac * w
                            val ch = cloud.heightFrac * h
                            drawSoftCloud(
                                center = Offset(cx, cy),
                                width = cw,
                                height = ch,
                                color = cloudColorBase.copy(alpha = (cloud.alpha * cloudScale).coerceIn(0f, 0.36f))
                            )
                        }
                    }

                    // 5. Silueta de cerros / horizonte para profundidad tranquila
                    drawPath(path = backHills, color = backRidgeColor)
                    drawPath(path = frontHills, color = frontRidgeColor)

                    // 6. Lluvia suave solo si el clima real es lluvia/tormenta (y muy tenue en modo rojo)
                    if (isRaining) {
                        val normT = twinklePhase / ((2.0 * PI).toFloat() * 12f)
                        val strokePx = 1.2.dp.toPx()
                        val slantPx = 4.dp.toPx()
                        val rainAlphaScale = if (isNightRed) 0.28f else 1.0f
                        rainDrops.forEach { drop ->
                            val p = (drop.startPhase + normT * drop.speed) % 1.0f
                            val x = drop.xFrac * w - p * 26.dp.toPx()
                            val y = p * (h + 24.dp.toPx()) - 12.dp.toPx()
                            val len = drop.lengthDp.dp.toPx()
                            drawLine(
                                color = rainColorBase.copy(alpha = drop.alpha * rainAlphaScale),
                                start = Offset(x, y),
                                end = Offset(x - slantPx, y + len),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
    )
}

private fun DrawScope.drawSoftCloud(
    center: Offset,
    width: Float,
    height: Float,
    color: Color
) {
    // Base plana redondeada + tres bultos suaves (sin crear Paths por frame)
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - width * 0.50f, center.y - height * 0.16f),
        size = Size(width, height * 0.52f),
        cornerRadius = CornerRadius(height * 0.30f, height * 0.30f)
    )
    drawCircle(
        color = color,
        radius = height * 0.42f,
        center = Offset(center.x - width * 0.22f, center.y - height * 0.10f)
    )
    drawCircle(
        color = color,
        radius = height * 0.56f,
        center = Offset(center.x + width * 0.02f, center.y - height * 0.24f)
    )
    drawCircle(
        color = color,
        radius = height * 0.36f,
        center = Offset(center.x + width * 0.26f, center.y - height * 0.08f)
    )
}
