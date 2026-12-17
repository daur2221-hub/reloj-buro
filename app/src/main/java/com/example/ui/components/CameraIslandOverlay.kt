package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.example.model.AmbientLightMode
import com.example.model.BatteryStatus
import com.example.model.CameraIslandMode
import com.example.model.GeneralTimerState
import com.example.ui.nightstand.formatRemainingMmSs
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSuccess
import kotlin.math.roundToInt

private data class IslandStatus(
    val icon: ImageVector,
    val label: String,
    val tint: Color
)

/**
 * Isla dinámica discreta alrededor del hueco de la cámara frontal (ej. OPPO Reno7).
 * Muestra un solo estado a la vez con prioridad clara: Temporizador > Música > Batería al cargar.
 */
@Composable
fun CameraIslandOverlay(
    mode: CameraIslandMode,
    ambientMode: AmbientLightMode,
    generalTimer: GeneralTimerState,
    isMusicPlaying: Boolean,
    musicAccent: Color,
    batteryStatus: BatteryStatus,
    modifier: Modifier = Modifier
) {
    if (mode == CameraIslandMode.OFF || ambientMode == AmbientLightMode.SLEEP) return

    val activeStatus: IslandStatus? = when (mode) {
        CameraIslandMode.OFF -> null
        CameraIslandMode.TIMER -> if (generalTimer.isRunning || generalTimer.isPaused || generalTimer.isFinished) {
            IslandStatus(
                icon = Icons.Rounded.Timer,
                label = if (generalTimer.isFinished) "00:00" else formatRemainingMmSs(generalTimer.remainingSeconds),
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
            )
        } else null
        CameraIslandMode.MUSIC -> if (isMusicPlaying) {
            IslandStatus(
                icon = Icons.Rounded.MusicNote,
                label = "Sonando",
                tint = musicAccent
            )
        } else null
        CameraIslandMode.BATTERY -> if (batteryStatus.isCharging) {
            IslandStatus(
                icon = Icons.Rounded.Bolt,
                label = "${batteryStatus.levelPercent}%",
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroSuccess
            )
        } else null
        CameraIslandMode.AUTO -> when {
            generalTimer.isRunning || generalTimer.isFinished -> IslandStatus(
                icon = Icons.Rounded.Timer,
                label = if (generalTimer.isFinished) "00:00" else formatRemainingMmSs(generalTimer.remainingSeconds),
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
            )
            isMusicPlaying -> IslandStatus(
                icon = Icons.Rounded.MusicNote,
                label = "♪",
                tint = musicAccent
            )
            batteryStatus.isCharging -> IslandStatus(
                icon = Icons.Rounded.Bolt,
                label = "${batteryStatus.levelPercent}%",
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroSuccess
            )
            else -> null
        }
    }

    val view = LocalView.current
    val density = LocalDensity.current
    var cutoutCenterOffset by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    DisposableEffect(view) {
        fun updateCutout() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val rect = ViewCompat.getRootWindowInsets(view)
                    ?.displayCutout
                    ?.boundingRects
                    ?.firstOrNull()
                if (rect != null && rect.width() > 0 && rect.height() > 0) {
                    cutoutCenterOffset = rect.centerX() to rect.centerY()
                } else {
                    cutoutCenterOffset = null
                }
            }
        }
        updateCutout()
        val listener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateCutout() }
        view.addOnLayoutChangeListener(listener)
        onDispose { view.removeOnLayoutChangeListener(listener) }
    }

    AnimatedVisibility(
        visible = activeStatus != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        if (activeStatus != null) {
            val pillBg = if (ambientMode == AmbientLightMode.NIGHT) {
                Color(0xE6140202)
            } else {
                Color(0xE6080B12)
            }
            val borderTint = activeStatus.tint.copy(alpha = 0.55f)
            val textTint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory

            Box(modifier = Modifier.fillMaxSize()) {
                val cutout = cutoutCenterOffset
                val posModifier = if (cutout != null) {
                    val xOff = (cutout.first - with(density) { 42.dp.toPx() }).roundToInt().coerceAtLeast(12)
                    val yOff = (cutout.second - with(density) { 14.dp.toPx() }).roundToInt().coerceAtLeast(8)
                    Modifier.offset { IntOffset(xOff, yOff) }
                } else {
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                }

                Row(
                    modifier = posModifier
                        .clip(RoundedCornerShape(50))
                        .background(pillBg)
                        .border(1.2.dp, borderTint, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("camera_island_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = activeStatus.icon,
                        contentDescription = null,
                        tint = activeStatus.tint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = activeStatus.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textTint
                    )
                }
            }
        }
    }
}
