package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import com.example.model.WeatherCondition
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MiniAlmaMood(val label: String) {
    SLEEPING("Dormida"),
    DANCING("Bailando"),
    WAKING_ALARM("Despertando"),
    RAIN("Con paraguas"),
    SUNNY_DAY("Con lentes"),
    IDLE("Tranquila")
}

/**
 * Resuelve el estado emocional de Mini Alma usando únicamente los eventos ya existentes
 * en Buró, sin sensores extra ni procesos pesados.
 */
fun resolveMiniAlmaMood(
    ambientMode: AmbientLightMode,
    isMusicPlaying: Boolean,
    isAlarmWaking: Boolean,
    weatherCondition: WeatherCondition,
    minuteOfDay: Int
): MiniAlmaMood = when {
    isAlarmWaking -> MiniAlmaMood.WAKING_ALARM
    ambientMode == AmbientLightMode.NIGHT || ambientMode == AmbientLightMode.SLEEP -> MiniAlmaMood.SLEEPING
    isMusicPlaying -> MiniAlmaMood.DANCING
    weatherCondition == WeatherCondition.RAIN || weatherCondition == WeatherCondition.STORM -> MiniAlmaMood.RAIN
    weatherCondition == WeatherCondition.CLEAR_DAY -> MiniAlmaMood.SUNNY_DAY
    minuteOfDay in 360..1139 && weatherCondition == WeatherCondition.PARTLY_CLOUDY -> MiniAlmaMood.SUNNY_DAY
    else -> MiniAlmaMood.IDLE
}

private data class AlmaPalette(
    val creamLight: Color,
    val creamMain: Color,
    val creamShadow: Color,
    val earInner: Color,
    val bowMain: Color,
    val bowDark: Color,
    val blush: Color,
    val eyeDark: Color,
    val eyeHighlight: Color,
    val noseBrown: Color,
    val mouthPink: Color,
    val denimMain: Color,
    val denimDark: Color,
    val studSilver: Color,
    val umbrellaPink: Color,
    val umbrellaDot: Color,
    val handleWhite: Color,
    val rainLine: Color,
    val glassesDark: Color,
    val glassesShine: Color,
    val moonGold: Color,
    val alarmPink: Color,
    val noteTint: Color
)

private fun almaPaletteFor(ambientMode: AmbientLightMode): AlmaPalette {
    val isNight = ambientMode == AmbientLightMode.NIGHT || ambientMode == AmbientLightMode.SLEEP
    if (!isNight) {
        return AlmaPalette(
            creamLight = Color(0xFFFFF8EB),
            creamMain = Color(0xFFFFF0D8),
            creamShadow = Color(0xFFE7CEAA),
            earInner = Color(0xFFF3C6C6),
            bowMain = Color(0xFFF28CAA),
            bowDark = Color(0xFFD96488),
            blush = Color(0xFFF39BB0).copy(alpha = 0.62f),
            eyeDark = Color(0xFF2B1C17),
            eyeHighlight = Color(0xFFFFFFFF),
            noseBrown = Color(0xFF8C5B4A),
            mouthPink = Color(0xFFCE6E7E),
            denimMain = Color(0xFF5C82A8),
            denimDark = Color(0xFF3E5E7E),
            studSilver = Color(0xFFDDE6F0),
            umbrellaPink = Color(0xFFEF9BB5),
            umbrellaDot = Color(0xFFFFDEE8),
            handleWhite = Color(0xFFEAF0F6),
            rainLine = Color(0xFF8EC5EE).copy(alpha = 0.62f),
            glassesDark = Color(0xFF1D222C),
            glassesShine = Color(0xFFFFFFFF).copy(alpha = 0.45f),
            moonGold = Color(0xFFFFD178),
            alarmPink = Color(0xFFEFA1B8),
            noteTint = Color(0xFFF8B3C7)
        )
    }
    // Paleta roja atenuada para proteger la visión nocturna en modo Noche/Dormir
    val nightBase = Color(0xFF190303)
    fun dim(c: Color, factor: Float): Color = lerp(nightBase, c, factor)
    return AlmaPalette(
        creamLight = dim(Color(0xFF9F2A22), 0.72f),
        creamMain = dim(Color(0xFF8B221B), 0.68f),
        creamShadow = dim(Color(0xFF631510), 0.66f),
        earInner = dim(Color(0xFF7B1B18), 0.60f),
        bowMain = dim(Color(0xFFB32F2F), 0.62f),
        bowDark = dim(Color(0xFF7A1C1C), 0.62f),
        blush = Color(0xFF8C211E).copy(alpha = 0.35f),
        eyeDark = Color(0xFF220505),
        eyeHighlight = Color(0xFF9E3A30).copy(alpha = 0.60f),
        noseBrown = Color(0xFF47100D),
        mouthPink = Color(0xFF731C18),
        denimMain = dim(Color(0xFF511715), 0.74f),
        denimDark = dim(Color(0xFF330C0B), 0.76f),
        studSilver = Color(0xFF9D3F35).copy(alpha = 0.65f),
        umbrellaPink = dim(Color(0xFF822020), 0.65f),
        umbrellaDot = Color(0xFF9F332C).copy(alpha = 0.50f),
        handleWhite = Color(0xFF8B342E),
        rainLine = Color(0xFF7E241E).copy(alpha = 0.42f),
        glassesDark = Color(0xFF1B0404),
        glassesShine = Color(0xFF7D241E).copy(alpha = 0.35f),
        moonGold = Color(0xFF9E2C22).copy(alpha = 0.78f),
        alarmPink = dim(Color(0xFF9A2A24), 0.72f),
        noteTint = Color(0xFF9B2B25).copy(alpha = 0.70f)
    )
}

/**
 * Tarjeta Duo de mascota Mini Alma dibujada 100% por código en Compose Canvas.
 * Ligera para el OPPO Reno7: sin bitmaps, sin desenfoques, sin destellos navideños.
 */
@Composable
fun MiniAlmaCard(
    mood: MiniAlmaMood,
    ambientMode: AmbientLightMode,
    beatTriggerCount: Int,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = remember(ambientMode) { almaPaletteFor(ambientMode) }
    val infinite = rememberInfiniteTransition(label = "alma_motion")

    // Respiración base muy suave (barata, ~3.4 s)
    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    MiniAlmaMood.DANCING -> 620
                    MiniAlmaMood.WAKING_ALARM -> 520
                    MiniAlmaMood.SLEEPING -> 3800
                    else -> 2800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alma_breath"
    )

    // Ciclo lento para lluvia / notas / Zzz
    val ambientLoop by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    MiniAlmaMood.RAIN -> 900
                    MiniAlmaMood.DANCING -> 1500
                    else -> 2800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "alma_loop"
    )

    // Salto corto cuando entra un golpe del ritmo o cuando David la toca
    var tapHopTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(beatTriggerCount, mood) {
        if (mood == MiniAlmaMood.DANCING && beatTriggerCount > 0) {
            tapHopTarget = 1f
            delay(130L)
            tapHopTarget = 0f
        }
    }
    LaunchedEffect(tapHopTarget) {
        if (tapHopTarget > 0.5f && mood != MiniAlmaMood.DANCING) {
            delay(180L)
            tapHopTarget = 0f
        }
    }
    val hop by animateFloatAsState(
        targetValue = tapHopTarget,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "alma_hop"
    )

    val statusHint = when (mood) {
        MiniAlmaMood.SLEEPING -> "Descansando contigo"
        MiniAlmaMood.DANCING -> "Siguiendo el ritmo"
        MiniAlmaMood.WAKING_ALARM -> "¡Ya es hora!"
        MiniAlmaMood.RAIN -> "Lleva paraguas hoy"
        MiniAlmaMood.SUNNY_DAY -> "Tarde despejada"
        MiniAlmaMood.IDLE -> "Todo tranquilo"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                tapHopTarget = 1f
            }
            .testTag("duo_alma_card"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MINI ALMA",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    maxLines = 1
                )
                Text(
                    text = statusHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = if (ambientMode == AmbientLightMode.NIGHT) 0.14f else 0.18f))
                    .border(
                        1.dp,
                        accent.copy(alpha = if (ambientMode == AmbientLightMode.NIGHT) 0.30f else 0.45f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = mood.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = primaryText,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("duo_alma_canvas")
            ) {
                val unit = minOf(size.width, size.height).coerceAtLeast(1f)
                val cx = size.width * 0.50f
                val cy = size.height * (if (mood == MiniAlmaMood.RAIN) 0.62f else 0.56f)

                val bobOffsetPx = when (mood) {
                    MiniAlmaMood.DANCING -> -unit * (0.032f * breathPhase + 0.055f * hop)
                    MiniAlmaMood.WAKING_ALARM -> -unit * (0.025f * breathPhase + 0.04f * hop)
                    MiniAlmaMood.SLEEPING -> unit * 0.015f * breathPhase
                    else -> -unit * (0.014f * breathPhase + 0.045f * hop)
                }

                val tiltDeg = when (mood) {
                    MiniAlmaMood.DANCING -> (breathPhase - 0.5f) * 8f
                    MiniAlmaMood.WAKING_ALARM -> (breathPhase - 0.5f) * 4f
                    else -> 0f
                }

                // Efecto de lluvia sutil detrás del personaje
                if (mood == MiniAlmaMood.RAIN) {
                    drawLightRain(cx, cy, unit, ambientLoop, palette)
                }

                // Pequeña luna / Zzz en modo dormida
                if (mood == MiniAlmaMood.SLEEPING) {
                    drawSleepMoonAndZ(cx, cy, unit, ambientLoop, palette)
                }

                // Notas musicales discretas al bailar
                if (mood == MiniAlmaMood.DANCING) {
                    drawDancingNotes(cx, cy, unit, ambientLoop, palette)
                }

                // Reloj despertador rosa rebotando ligeramente
                if (mood == MiniAlmaMood.WAKING_ALARM) {
                    drawMiniAlarmClock(cx - unit * 0.34f, cy + unit * 0.14f, unit * 0.12f, breathPhase, palette)
                }

                // Sombra mínima de suelo
                drawOval(
                    color = Color.Black.copy(alpha = if (ambientMode == AmbientLightMode.NIGHT) 0.16f else 0.28f),
                    topLeft = Offset(cx - unit * 0.22f, cy + unit * 0.295f),
                    size = Size(unit * 0.44f, unit * 0.065f)
                )

                rotate(degrees = tiltDeg, pivot = Offset(cx, cy + unit * 0.18f)) {
                    translate(top = bobOffsetPx) {
                        drawMiniAlmaCharacter(
                            cx = cx,
                            cy = cy,
                            u = unit,
                            mood = mood,
                            breath = breathPhase,
                            loop = ambientLoop,
                            palette = palette
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMiniAlmaCharacter(
    cx: Float,
    cy: Float,
    u: Float,
    mood: MiniAlmaMood,
    breath: Float,
    loop: Float,
    palette: AlmaPalette
) {
    val headCy = cy - u * 0.08f
    val headRx = u * 0.185f
    val headRy = u * 0.165f

    // 1. Paraguas rosa atrás/arriba en estado lluvia
    if (mood == MiniAlmaMood.RAIN) {
        drawPinkUmbrella(cx = cx, headCy = headCy, u = u, p = palette)
    }

    // 2. Patitas gorditas crema
    drawOval(
        color = palette.creamShadow,
        topLeft = Offset(cx - u * 0.145f, cy + u * 0.21f),
        size = Size(u * 0.11f, u * 0.10f)
    )
    drawOval(
        color = palette.creamShadow,
        topLeft = Offset(cx + u * 0.035f, cy + u * 0.21f),
        size = Size(u * 0.11f, u * 0.10f)
    )

    // 3. Corona de pelo rizado crema (bolitas grandes y esponjosas atrás)
    val outerCurls = listOf(
        Triple(-0.22f, -0.02f, 0.105f),
        Triple(-0.20f, -0.14f, 0.115f),
        Triple(-0.12f, -0.24f, 0.115f),
        Triple(0.00f, -0.27f, 0.120f),
        Triple(0.12f, -0.24f, 0.115f),
        Triple(0.20f, -0.14f, 0.115f),
        Triple(0.22f, -0.02f, 0.105f),
        Triple(-0.18f, 0.07f, 0.085f),
        Triple(0.18f, 0.07f, 0.085f)
    )
    outerCurls.forEach { (dx, dy, r) ->
        drawCircle(
            color = palette.creamShadow,
            radius = u * r,
            center = Offset(cx + u * dx, headCy + u * dy)
        )
    }

    // Orejitas suaves de borreguito asomando a los lados
    drawOval(
        color = palette.creamMain,
        topLeft = Offset(cx - u * 0.305f, headCy + u * 0.015f),
        size = Size(u * 0.105f, u * 0.068f)
    )
    drawOval(
        color = palette.earInner,
        topLeft = Offset(cx - u * 0.290f, headCy + u * 0.030f),
        size = Size(u * 0.072f, u * 0.038f)
    )
    drawOval(
        color = palette.creamMain,
        topLeft = Offset(cx + u * 0.200f, headCy + u * 0.015f),
        size = Size(u * 0.105f, u * 0.068f)
    )
    drawOval(
        color = palette.earInner,
        topLeft = Offset(cx + u * 0.218f, headCy + u * 0.030f),
        size = Size(u * 0.072f, u * 0.038f)
    )

    // Capa interna luminosa del cabello rizado
    val innerCurls = listOf(
        Triple(-0.16f, -0.14f, 0.092f),
        Triple(-0.07f, -0.22f, 0.095f),
        Triple(0.04f, -0.23f, 0.095f),
        Triple(0.14f, -0.16f, 0.090f),
        Triple(-0.18f, -0.02f, 0.082f),
        Triple(0.18f, -0.02f, 0.082f),
        Triple(0.00f, -0.17f, 0.092f)
    )
    innerCurls.forEach { (dx, dy, r) ->
        drawCircle(
            color = palette.creamLight,
            radius = u * r,
            center = Offset(cx + u * dx, headCy + u * dy)
        )
    }

    // 4. Cuerpo gordito crema + pancita
    drawOval(
        color = palette.creamMain,
        topLeft = Offset(cx - u * 0.185f, cy + u * 0.03f),
        size = Size(u * 0.37f, u * 0.245f)
    )

    // 5. Chamarra de mezclilla abierta con solapas y estoperoles plateados
    drawDenimJacket(cx = cx, cy = cy, u = u, p = palette)

    // 6. Brazos y manitas expresivas según estado
    drawArms(cx = cx, cy = cy, headCy = headCy, u = u, mood = mood, breath = breath, p = palette)

    // 7. Cara redonda de peluche crema
    drawOval(
        color = palette.creamMain,
        topLeft = Offset(cx - headRx, headCy - headRy * 0.72f),
        size = Size(headRx * 2f, headRy * 1.62f)
    )
    // Sutil frente rizada sobre la cara
    drawCircle(color = palette.creamLight, radius = u * 0.072f, center = Offset(cx - u * 0.08f, headCy - u * 0.125f))
    drawCircle(color = palette.creamLight, radius = u * 0.078f, center = Offset(cx + u * 0.01f, headCy - u * 0.135f))
    drawCircle(color = palette.creamLight, radius = u * 0.068f, center = Offset(cx + u * 0.10f, headCy - u * 0.115f))

    // 8. Gorro de dormir o moño rosa icónico
    if (mood == MiniAlmaMood.SLEEPING) {
        drawNightcap(cx = cx, headCy = headCy, u = u, p = palette)
    } else {
        drawPinkBow(cx = cx + u * 0.13f, cy = headCy - u * 0.185f, u = u, p = palette)
    }

    // 9. Mejillas rosas suaves
    drawOval(
        color = palette.blush,
        topLeft = Offset(cx - u * 0.145f, headCy + u * 0.025f),
        size = Size(u * 0.075f, u * 0.048f)
    )
    drawOval(
        color = palette.blush,
        topLeft = Offset(cx + u * 0.070f, headCy + u * 0.025f),
        size = Size(u * 0.075f, u * 0.048f)
    )

    // 10. Ojos + pestañas / lentes / cerrados
    val isBlinking = mood == MiniAlmaMood.IDLE && loop > 0.93f
    when {
        mood == MiniAlmaMood.SLEEPING || isBlinking -> drawClosedEyesWithLashes(cx, headCy, u, palette)
        mood == MiniAlmaMood.WAKING_ALARM -> drawYawningEyes(cx, headCy, u, palette)
        mood == MiniAlmaMood.SUNNY_DAY -> drawSunglasses(cx, headCy, u, palette)
        else -> drawOpenEyesWithLashes(cx, headCy, u, palette)
    }

    // 11. Naricita botón café y boquita
    drawOval(
        color = palette.noseBrown,
        topLeft = Offset(cx - u * 0.017f, headCy + u * 0.022f),
        size = Size(u * 0.034f, u * 0.022f)
    )
    when (mood) {
        MiniAlmaMood.WAKING_ALARM -> {
            drawOval(
                color = palette.mouthPink,
                topLeft = Offset(cx - u * 0.034f, headCy + u * 0.056f),
                size = Size(u * 0.068f, u * 0.066f)
            )
            drawOval(
                color = palette.eyeDark,
                topLeft = Offset(cx - u * 0.028f, headCy + u * 0.060f),
                size = Size(u * 0.056f, u * 0.032f)
            )
        }
        MiniAlmaMood.SLEEPING -> {
            val smile = Path().apply {
                moveTo(cx - u * 0.026f, headCy + u * 0.060f)
                quadraticTo(cx, headCy + u * 0.076f, cx + u * 0.026f, headCy + u * 0.060f)
            }
            drawPath(smile, color = palette.noseBrown, style = Stroke(width = u * 0.010f, cap = StrokeCap.Round))
        }
        MiniAlmaMood.DANCING -> {
            val mouth = Path().apply {
                moveTo(cx - u * 0.034f, headCy + u * 0.056f)
                quadraticTo(cx, headCy + u * 0.098f, cx + u * 0.034f, headCy + u * 0.056f)
                close()
            }
            drawPath(mouth, color = palette.mouthPink)
        }
        else -> {
            val smile = Path().apply {
                moveTo(cx - u * 0.032f, headCy + u * 0.056f)
                quadraticTo(cx - u * 0.014f, headCy + u * 0.076f, cx, headCy + u * 0.056f)
                quadraticTo(cx + u * 0.014f, headCy + u * 0.076f, cx + u * 0.032f, headCy + u * 0.056f)
            }
            drawPath(smile, color = palette.noseBrown, style = Stroke(width = u * 0.010f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private fun DrawScope.drawDenimJacket(cx: Float, cy: Float, u: Float, p: AlmaPalette) {
    val topY = cy + u * 0.045f
    val botY = cy + u * 0.228f

    // Panel izquierdo de la chamarra
    val leftPanel = Path().apply {
        moveTo(cx - u * 0.185f, topY + u * 0.015f)
        lineTo(cx - u * 0.065f, topY)
        lineTo(cx - u * 0.052f, botY)
        lineTo(cx - u * 0.192f, botY - u * 0.012f)
        close()
    }
    drawPath(leftPanel, color = p.denimMain)
    drawPath(leftPanel, color = p.denimDark, style = Stroke(width = u * 0.010f, join = StrokeJoin.Round))

    // Panel derecho de la chamarra
    val rightPanel = Path().apply {
        moveTo(cx + u * 0.185f, topY + u * 0.015f)
        lineTo(cx + u * 0.065f, topY)
        lineTo(cx + u * 0.052f, botY)
        lineTo(cx + u * 0.192f, botY - u * 0.012f)
        close()
    }
    drawPath(rightPanel, color = p.denimMain)
    drawPath(rightPanel, color = p.denimDark, style = Stroke(width = u * 0.010f, join = StrokeJoin.Round))

    // Solapas / cuello de mezclilla
    val leftCollar = Path().apply {
        moveTo(cx - u * 0.125f, topY + u * 0.008f)
        lineTo(cx - u * 0.065f, topY)
        lineTo(cx - u * 0.088f, topY + u * 0.058f)
        close()
    }
    val rightCollar = Path().apply {
        moveTo(cx + u * 0.125f, topY + u * 0.008f)
        lineTo(cx + u * 0.065f, topY)
        lineTo(cx + u * 0.088f, topY + u * 0.058f)
        close()
    }
    drawPath(leftCollar, color = p.denimDark)
    drawPath(rightCollar, color = p.denimDark)

    // Bolsillos discretos
    drawRoundRect(
        color = p.denimDark,
        topLeft = Offset(cx - u * 0.155f, topY + u * 0.088f),
        size = Size(u * 0.068f, u * 0.052f),
        cornerRadius = CornerRadius(u * 0.01f),
        style = Stroke(width = u * 0.008f)
    )
    drawRoundRect(
        color = p.denimDark,
        topLeft = Offset(cx + u * 0.087f, topY + u * 0.088f),
        size = Size(u * 0.068f, u * 0.052f),
        cornerRadius = CornerRadius(u * 0.01f),
        style = Stroke(width = u * 0.008f)
    )

    // Estoperoles plateados (cuello, hombros y bolsillos)
    val studs = listOf(
        Offset(cx - u * 0.155f, topY + u * 0.032f),
        Offset(cx - u * 0.118f, topY + u * 0.038f),
        Offset(cx - u * 0.092f, topY + u * 0.044f),
        Offset(cx + u * 0.155f, topY + u * 0.032f),
        Offset(cx + u * 0.118f, topY + u * 0.038f),
        Offset(cx + u * 0.092f, topY + u * 0.044f),
        Offset(cx - u * 0.140f, topY + u * 0.098f),
        Offset(cx - u * 0.104f, topY + u * 0.098f),
        Offset(cx + u * 0.104f, topY + u * 0.098f),
        Offset(cx + u * 0.140f, topY + u * 0.098f),
        Offset(cx - u * 0.064f, topY + u * 0.142f),
        Offset(cx + u * 0.064f, topY + u * 0.142f)
    )
    studs.forEach { pt ->
        drawCircle(color = p.studSilver, radius = u * 0.009f, center = pt)
    }
}

private fun DrawScope.drawArms(
    cx: Float,
    cy: Float,
    headCy: Float,
    u: Float,
    mood: MiniAlmaMood,
    breath: Float,
    p: AlmaPalette
) {
    val waveAngle = sin(breath * PI).toFloat()
    when (mood) {
        MiniAlmaMood.DANCING -> {
            // Brazo izquierdo arriba, derecho abajo alternando
            drawSleeveAndPaw(
                shoulder = Offset(cx - u * 0.17f, cy + u * 0.08f),
                hand = Offset(cx - u * 0.27f, cy - u * (0.04f + 0.05f * waveAngle)),
                u = u,
                p = p
            )
            drawSleeveAndPaw(
                shoulder = Offset(cx + u * 0.17f, cy + u * 0.08f),
                hand = Offset(cx + u * 0.27f, cy - u * (0.09f - 0.05f * waveAngle)),
                u = u,
                p = p
            )
        }
        MiniAlmaMood.WAKING_ALARM -> {
            // Manitas subidas cerca de las mejillas bostezando
            drawSleeveAndPaw(
                shoulder = Offset(cx - u * 0.16f, cy + u * 0.09f),
                hand = Offset(cx - u * 0.13f, headCy + u * 0.08f),
                u = u,
                p = p
            )
            drawSleeveAndPaw(
                shoulder = Offset(cx + u * 0.16f, cy + u * 0.09f),
                hand = Offset(cx + u * 0.13f, headCy + u * 0.08f),
                u = u,
                p = p
            )
        }
        MiniAlmaMood.RAIN -> {
            // Manita derecha sosteniendo el mango del paraguas
            drawSleeveAndPaw(
                shoulder = Offset(cx - u * 0.165f, cy + u * 0.09f),
                hand = Offset(cx - u * 0.21f, cy + u * 0.15f),
                u = u,
                p = p
            )
            drawSleeveAndPaw(
                shoulder = Offset(cx + u * 0.165f, cy + u * 0.085f),
                hand = Offset(cx + u * 0.19f, cy - u * 0.01f),
                u = u,
                p = p
            )
        }
        MiniAlmaMood.SLEEPING -> {
            drawSleeveAndPaw(
                shoulder = Offset(cx - u * 0.165f, cy + u * 0.095f),
                hand = Offset(cx - u * 0.18f, cy + u * 0.185f),
                u = u,
                p = p
            )
            drawSleeveAndPaw(
                shoulder = Offset(cx + u * 0.165f, cy + u * 0.095f),
                hand = Offset(cx + u * 0.18f, cy + u * 0.185f),
                u = u,
                p = p
            )
        }
        else -> {
            // Saludo amigable con la manita derecha
            drawSleeveAndPaw(
                shoulder = Offset(cx - u * 0.165f, cy + u * 0.095f),
                hand = Offset(cx - u * 0.185f, cy + u * 0.18f),
                u = u,
                p = p
            )
            drawSleeveAndPaw(
                shoulder = Offset(cx + u * 0.165f, cy + u * 0.085f),
                hand = Offset(cx + u * 0.265f, cy - u * (0.01f + 0.03f * waveAngle)),
                u = u,
                p = p
            )
        }
    }
}

private fun DrawScope.drawSleeveAndPaw(shoulder: Offset, hand: Offset, u: Float, p: AlmaPalette) {
    drawLine(
        color = p.denimMain,
        start = shoulder,
        end = hand,
        strokeWidth = u * 0.085f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = p.denimDark,
        start = Offset(shoulder.x + (hand.x - shoulder.x) * 0.72f, shoulder.y + (hand.y - shoulder.y) * 0.72f),
        end = Offset(shoulder.x + (hand.x - shoulder.x) * 0.85f, shoulder.y + (hand.y - shoulder.y) * 0.85f),
        strokeWidth = u * 0.088f,
        cap = StrokeCap.Butt
    )
    drawCircle(color = p.creamMain, radius = u * 0.044f, center = hand)
}

private fun DrawScope.drawPinkBow(cx: Float, cy: Float, u: Float, p: AlmaPalette) {
    rotate(degrees = 20f, pivot = Offset(cx, cy)) {
        val leftWing = Path().apply {
            moveTo(cx, cy)
            cubicTo(cx - u * 0.095f, cy - u * 0.068f, cx - u * 0.115f, cy + u * 0.055f, cx, cy + u * 0.012f)
            close()
        }
        val rightWing = Path().apply {
            moveTo(cx, cy)
            cubicTo(cx + u * 0.095f, cy - u * 0.068f, cx + u * 0.115f, cy + u * 0.055f, cx, cy + u * 0.012f)
            close()
        }
        drawPath(leftWing, color = p.bowMain)
        drawPath(rightWing, color = p.bowMain)
        drawPath(leftWing, color = p.bowDark, style = Stroke(width = u * 0.008f))
        drawPath(rightWing, color = p.bowDark, style = Stroke(width = u * 0.008f))
        drawCircle(color = p.bowDark, radius = u * 0.022f, center = Offset(cx, cy + u * 0.004f))
    }
}

private fun DrawScope.drawNightcap(cx: Float, headCy: Float, u: Float, p: AlmaPalette) {
    val cap = Path().apply {
        moveTo(cx - u * 0.18f, headCy - u * 0.12f)
        quadraticTo(cx - u * 0.04f, headCy - u * 0.36f, cx + u * 0.25f, headCy - u * 0.22f)
        quadraticTo(cx + u * 0.12f, headCy - u * 0.15f, cx + u * 0.18f, headCy - u * 0.10f)
        close()
    }
    drawPath(cap, color = p.bowMain)
    drawCircle(color = p.creamLight, radius = u * 0.036f, center = Offset(cx + u * 0.26f, headCy - u * 0.21f))
}

private fun DrawScope.drawOpenEyesWithLashes(cx: Float, headCy: Float, u: Float, p: AlmaPalette) {
    val eyeY = headCy - u * 0.015f
    val eyeOffset = u * 0.078f
    val eyeR = u * 0.034f
    listOf(-1f, 1f).forEach { dir ->
        val ex = cx + dir * eyeOffset
        drawCircle(color = p.eyeDark, radius = eyeR, center = Offset(ex, eyeY))
        drawCircle(color = p.eyeHighlight, radius = eyeR * 0.36f, center = Offset(ex - u * 0.010f, eyeY - u * 0.012f))
        drawCircle(color = p.eyeHighlight, radius = eyeR * 0.16f, center = Offset(ex + u * 0.011f, eyeY + u * 0.011f))
        // Pestañas coquetas
        drawLine(
            color = p.eyeDark,
            start = Offset(ex + dir * eyeR * 0.72f, eyeY - eyeR * 0.55f),
            end = Offset(ex + dir * (eyeR * 1.48f), eyeY - eyeR * 1.05f),
            strokeWidth = u * 0.010f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = p.eyeDark,
            start = Offset(ex + dir * eyeR * 0.90f, eyeY - eyeR * 0.15f),
            end = Offset(ex + dir * (eyeR * 1.56f), eyeY - eyeR * 0.35f),
            strokeWidth = u * 0.008f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawClosedEyesWithLashes(cx: Float, headCy: Float, u: Float, p: AlmaPalette) {
    val eyeY = headCy - u * 0.008f
    val eyeOffset = u * 0.078f
    listOf(-1f, 1f).forEach { dir ->
        val ex = cx + dir * eyeOffset
        val arc = Path().apply {
            moveTo(ex - u * 0.032f, eyeY)
            quadraticTo(ex, eyeY + u * 0.022f, ex + u * 0.032f, eyeY)
        }
        drawPath(arc, color = p.eyeDark, style = Stroke(width = u * 0.012f, cap = StrokeCap.Round))
        drawLine(
            color = p.eyeDark,
            start = Offset(ex + dir * u * 0.030f, eyeY),
            end = Offset(ex + dir * u * 0.044f, eyeY + u * 0.010f),
            strokeWidth = u * 0.008f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawYawningEyes(cx: Float, headCy: Float, u: Float, p: AlmaPalette) {
    val eyeY = headCy - u * 0.012f
    val eyeOffset = u * 0.078f
    listOf(-1f, 1f).forEach { dir ->
        val ex = cx + dir * eyeOffset
        val arc = Path().apply {
            moveTo(ex - u * 0.030f, eyeY + u * 0.012f)
            quadraticTo(ex, eyeY - u * 0.018f, ex + u * 0.030f, eyeY + u * 0.012f)
        }
        drawPath(arc, color = p.eyeDark, style = Stroke(width = u * 0.013f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawSunglasses(cx: Float, headCy: Float, u: Float, p: AlmaPalette) {
    val y = headCy - u * 0.048f
    val lensW = u * 0.115f
    val lensH = u * 0.072f
    drawRoundRect(
        color = p.glassesDark,
        topLeft = Offset(cx - u * 0.132f, y),
        size = Size(lensW, lensH),
        cornerRadius = CornerRadius(u * 0.025f)
    )
    drawRoundRect(
        color = p.glassesDark,
        topLeft = Offset(cx + u * 0.017f, y),
        size = Size(lensW, lensH),
        cornerRadius = CornerRadius(u * 0.025f)
    )
    drawLine(
        color = p.glassesDark,
        start = Offset(cx - u * 0.020f, y + u * 0.022f),
        end = Offset(cx + u * 0.020f, y + u * 0.022f),
        strokeWidth = u * 0.016f
    )
    // Brillo diagonal discreto en cada lente
    drawLine(
        color = p.glassesShine,
        start = Offset(cx - u * 0.105f, y + u * 0.052f),
        end = Offset(cx - u * 0.070f, y + u * 0.014f),
        strokeWidth = u * 0.011f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = p.glassesShine,
        start = Offset(cx + u * 0.044f, y + u * 0.052f),
        end = Offset(cx + u * 0.079f, y + u * 0.014f),
        strokeWidth = u * 0.011f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawPinkUmbrella(cx: Float, headCy: Float, u: Float, p: AlmaPalette) {
    val handleX = cx + u * 0.19f
    val topY = headCy - u * 0.44f
    // Mango blanco tipo J
    drawLine(
        color = p.handleWhite,
        start = Offset(handleX, topY),
        end = Offset(handleX, headCy + u * 0.19f),
        strokeWidth = u * 0.018f,
        cap = StrokeCap.Round
    )
    // Copa rosa del paraguas
    val canopy = Path().apply {
        moveTo(cx - u * 0.30f, headCy - u * 0.25f)
        quadraticTo(cx, headCy - u * 0.62f, cx + u * 0.36f, headCy - u * 0.25f)
        quadraticTo(cx + u * 0.16f, headCy - u * 0.31f, cx + u * 0.03f, headCy - u * 0.25f)
        quadraticTo(cx - u * 0.14f, headCy - u * 0.31f, cx - u * 0.30f, headCy - u * 0.25f)
        close()
    }
    drawPath(canopy, color = p.umbrellaPink)
    // Lunares suaves
    drawCircle(color = p.umbrellaDot, radius = u * 0.018f, center = Offset(cx - u * 0.08f, headCy - u * 0.39f))
    drawCircle(color = p.umbrellaDot, radius = u * 0.016f, center = Offset(cx + u * 0.09f, headCy - u * 0.41f))
    drawCircle(color = p.umbrellaDot, radius = u * 0.015f, center = Offset(cx + u * 0.21f, headCy - u * 0.33f))
}

private fun DrawScope.drawLightRain(cx: Float, cy: Float, u: Float, loop: Float, p: AlmaPalette) {
    val drops = listOf(-0.38f, -0.26f, 0.28f, 0.38f, 0.12f)
    drops.forEachIndexed { idx, dx ->
        val phase = (loop + idx * 0.21f) % 1f
        val startY = cy - u * 0.46f + phase * u * 0.72f
        val x = cx + u * dx
        drawLine(
            color = p.rainLine,
            start = Offset(x, startY),
            end = Offset(x - u * 0.018f, startY + u * 0.075f),
            strokeWidth = u * 0.010f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSleepMoonAndZ(cx: Float, cy: Float, u: Float, loop: Float, p: AlmaPalette) {
    val mx = cx + u * 0.30f
    val my = cy - u * 0.28f
    val mr = u * 0.074f
    val crescent = Path().apply {
        moveTo(mx + mr * 0.15f, my - mr)
        cubicTo(
            mx - mr * 1.15f, my - mr * 0.85f,
            mx - mr * 1.15f, my + mr * 0.85f,
            mx + mr * 0.55f, my + mr * 0.88f
        )
        cubicTo(
            mx - mr * 0.35f, my + mr * 0.55f,
            mx - mr * 0.35f, my - mr * 0.55f,
            mx + mr * 0.15f, my - mr
        )
        close()
    }
    drawPath(crescent, color = p.moonGold)
    // Dos pequeñas "Z" vectoriales flotando muy despacio
    val zShift = sin(loop * 2f * PI).toFloat() * u * 0.025f
    drawMiniZ(Offset(cx + u * 0.20f, cy - u * 0.20f - zShift), u * 0.042f, p.moonGold.copy(alpha = 0.75f))
    drawMiniZ(Offset(cx + u * 0.26f, cy - u * 0.34f + zShift * 0.6f), u * 0.028f, p.moonGold.copy(alpha = 0.50f))
}

private fun DrawScope.drawMiniZ(topLeft: Offset, size: Float, color: Color) {
    val stroke = Stroke(width = size * 0.20f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = Path().apply {
        moveTo(topLeft.x, topLeft.y)
        lineTo(topLeft.x + size, topLeft.y)
        lineTo(topLeft.x, topLeft.y + size)
        lineTo(topLeft.x + size, topLeft.y + size)
    }
    drawPath(path, color = color, style = stroke)
}

private fun DrawScope.drawDancingNotes(cx: Float, cy: Float, u: Float, loop: Float, p: AlmaPalette) {
    val dy1 = cos(loop * 2f * PI).toFloat() * u * 0.035f
    val dy2 = sin(loop * 2f * PI).toFloat() * u * 0.035f
    drawMusicNoteIcon(Offset(cx - u * 0.33f, cy - u * 0.22f + dy1), u * 0.065f, p.noteTint)
    drawMusicNoteIcon(Offset(cx + u * 0.31f, cy - u * 0.25f + dy2), u * 0.056f, p.noteTint.copy(alpha = 0.85f))
}

private fun DrawScope.drawMusicNoteIcon(center: Offset, size: Float, color: Color) {
    drawCircle(color = color, radius = size * 0.32f, center = Offset(center.x, center.y + size * 0.45f))
    drawLine(
        color = color,
        start = Offset(center.x + size * 0.25f, center.y + size * 0.42f),
        end = Offset(center.x + size * 0.25f, center.y - size * 0.55f),
        strokeWidth = size * 0.16f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(center.x + size * 0.25f, center.y - size * 0.55f),
        end = Offset(center.x + size * 0.72f, center.y - size * 0.32f),
        strokeWidth = size * 0.18f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawMiniAlarmClock(cx: Float, cy: Float, r: Float, breath: Float, p: AlmaPalette) {
    val wobble = (breath - 0.5f) * 14f
    rotate(degrees = wobble, pivot = Offset(cx, cy)) {
        drawCircle(color = p.alarmPink, radius = r, center = Offset(cx, cy))
        drawCircle(color = p.creamLight, radius = r * 0.76f, center = Offset(cx, cy))
        // Campanitas
        drawCircle(color = p.alarmPink, radius = r * 0.34f, center = Offset(cx - r * 0.78f, cy - r * 0.82f))
        drawCircle(color = p.alarmPink, radius = r * 0.34f, center = Offset(cx + r * 0.78f, cy - r * 0.82f))
        // Manecillas
        drawLine(color = p.eyeDark, start = Offset(cx, cy), end = Offset(cx, cy - r * 0.48f), strokeWidth = r * 0.14f, cap = StrokeCap.Round)
        drawLine(color = p.eyeDark, start = Offset(cx, cy), end = Offset(cx + r * 0.36f, cy), strokeWidth = r * 0.14f, cap = StrokeCap.Round)
    }
}
