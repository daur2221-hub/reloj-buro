package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.BatteryStatus
import com.example.model.CameraIslandMode
import com.example.model.DuoCardType
import com.example.model.GeneralTimerState
import com.example.model.MusicTrackState
import com.example.model.NightstandPage
import com.example.ui.nightstand.formatRemainingMmSs
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSuccess

private data class IslandStatus(
    val icon: ImageVector,
    val label: String,
    val tint: Color
)

fun formatMusicIslandLabel(music: MusicTrackState): String? {
    if (music.isSampleData || !music.isPlaying) return null
    val title = music.title.trim()
    if (title.isBlank()) return null
    val artist = music.artist.trim()
    val raw = if (artist.isNotBlank()) "$title · $artist" else title
    return if (raw.length > 26) raw.take(25).trimEnd() + "…" else raw
}

/**
 * Píldora superior centrada y discreta.
 * Muestra un solo estado útil a la vez (Temporizador > Música real > Batería al cargar)
 * y evita duplicar información ya visible o mostrar etiquetas vacías como "Música".
 */
@Composable
fun CameraIslandOverlay(
    mode: CameraIslandMode,
    ambientMode: AmbientLightMode,
    currentPage: NightstandPage,
    activeDuoCard: DuoCardType,
    clockShowBattery: Boolean,
    generalTimer: GeneralTimerState,
    music: MusicTrackState,
    musicAccent: Color,
    batteryStatus: BatteryStatus,
    modifier: Modifier = Modifier
) {
    if (mode == CameraIslandMode.OFF ||
        ambientMode == AmbientLightMode.SLEEP ||
        currentPage == NightstandPage.LIGHTS
    ) return

    val canShowTimer = (generalTimer.isRunning || generalTimer.isPaused || generalTimer.isFinished) &&
        !(currentPage == NightstandPage.DUO && activeDuoCard == DuoCardType.GENERAL_TIMER)

    val musicLabel = formatMusicIslandLabel(music)
    val canShowMusic = musicLabel != null &&
        currentPage != NightstandPage.MUSIC &&
        !(currentPage == NightstandPage.DUO && activeDuoCard == DuoCardType.MUSIC)

    val canShowBattery = batteryStatus.isCharging &&
        !(currentPage == NightstandPage.CLOCK && clockShowBattery)

    val activeStatus: IslandStatus? = when (mode) {
        CameraIslandMode.OFF -> null
        CameraIslandMode.TIMER -> if (canShowTimer) {
            IslandStatus(
                icon = Icons.Rounded.Timer,
                label = if (generalTimer.isFinished) "00:00" else formatRemainingMmSs(generalTimer.remainingSeconds),
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
            )
        } else null
        CameraIslandMode.MUSIC -> if (canShowMusic && musicLabel != null) {
            IslandStatus(
                icon = Icons.Rounded.MusicNote,
                label = musicLabel,
                tint = musicAccent
            )
        } else null
        CameraIslandMode.BATTERY -> if (canShowBattery) {
            IslandStatus(
                icon = Icons.Rounded.Bolt,
                label = "${batteryStatus.levelPercent}%",
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroSuccess
            )
        } else null
        CameraIslandMode.AUTO -> when {
            canShowTimer && (generalTimer.isRunning || generalTimer.isFinished) -> IslandStatus(
                icon = Icons.Rounded.Timer,
                label = if (generalTimer.isFinished) "00:00" else formatRemainingMmSs(generalTimer.remainingSeconds),
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
            )
            canShowMusic && musicLabel != null -> IslandStatus(
                icon = Icons.Rounded.MusicNote,
                label = musicLabel,
                tint = musicAccent
            )
            canShowBattery -> IslandStatus(
                icon = Icons.Rounded.Bolt,
                label = "${batteryStatus.levelPercent}%",
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroSuccess
            )
            else -> null
        }
    }

    AnimatedVisibility(
        visible = activeStatus != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        if (activeStatus != null) {
            val pillBg = if (ambientMode == AmbientLightMode.NIGHT) {
                Color(0xEB140202)
            } else {
                Color(0xEB080B12)
            }
            val borderTint = activeStatus.tint.copy(alpha = 0.62f)
            val textTint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory

            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                        .widthIn(max = 260.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pillBg)
                        .border(1.2.dp, borderTint, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                        .testTag("camera_island_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = activeStatus.icon,
                        contentDescription = null,
                        tint = activeStatus.tint,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = activeStatus.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            lineHeight = 16.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = textTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
