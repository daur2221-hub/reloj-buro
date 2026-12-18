package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay

private enum class IslandKind {
    TIMER,
    MUSIC,
    BATTERY
}

private data class IslandStatus(
    val kind: IslandKind,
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

private fun formatExpandedMusicIslandLabel(music: MusicTrackState): String? {
    if (music.isSampleData) return null
    val title = music.title.trim()
    if (title.isBlank()) return null
    val artist = music.artist.trim()
    val raw = if (artist.isNotBlank()) "$title · $artist" else title
    return if (raw.length > 26) raw.take(25).trimEnd() + "…" else raw
}

/**
 * Píldora superior centrada y discreta en su propia franja (sin encimarse con tarjetas).
 * Muestra un solo estado útil a la vez (Temporizador > Música real > Batería al cargar).
 * Al tocar la píldora de música, abre controles básicos (atrás, reproducir/pausar, siguiente).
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
    onPreviousTrack: () -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onNextTrack: () -> Unit = {},
    onUserInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isMusicControlsExpanded by remember { mutableStateOf(false) }

    val canDisplayMusicOnPage = currentPage != NightstandPage.MUSIC &&
        !(currentPage == NightstandPage.DUO && activeDuoCard == DuoCardType.MUSIC)

    LaunchedEffect(mode, ambientMode, currentPage, activeDuoCard) {
        if (mode == CameraIslandMode.OFF ||
            ambientMode == AmbientLightMode.SLEEP ||
            currentPage == NightstandPage.LIGHTS ||
            !canDisplayMusicOnPage
        ) {
            isMusicControlsExpanded = false
        }
    }

    LaunchedEffect(isMusicControlsExpanded, music.isPlaying, music.title) {
        if (isMusicControlsExpanded) {
            delay(8_500L)
            isMusicControlsExpanded = false
        }
    }

    if (mode == CameraIslandMode.OFF ||
        ambientMode == AmbientLightMode.SLEEP ||
        currentPage == NightstandPage.LIGHTS
    ) return

    val canShowTimer = (generalTimer.isRunning || generalTimer.isPaused || generalTimer.isFinished) &&
        !(currentPage == NightstandPage.DUO && activeDuoCard == DuoCardType.GENERAL_TIMER)

    val musicLabel = formatMusicIslandLabel(music)
        ?: if (isMusicControlsExpanded) formatExpandedMusicIslandLabel(music) else null
    val canShowMusic = musicLabel != null && canDisplayMusicOnPage

    val canShowBattery = batteryStatus.isCharging &&
        !(currentPage == NightstandPage.CLOCK && clockShowBattery)

    val activeStatus: IslandStatus? = when (mode) {
        CameraIslandMode.OFF -> null
        CameraIslandMode.TIMER -> if (canShowTimer) {
            IslandStatus(
                kind = IslandKind.TIMER,
                icon = Icons.Rounded.Timer,
                label = if (generalTimer.isFinished) "00:00" else formatRemainingMmSs(generalTimer.remainingSeconds),
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
            )
        } else null
        CameraIslandMode.MUSIC -> if (canShowMusic && musicLabel != null) {
            IslandStatus(
                kind = IslandKind.MUSIC,
                icon = Icons.Rounded.MusicNote,
                label = musicLabel,
                tint = musicAccent
            )
        } else null
        CameraIslandMode.BATTERY -> if (canShowBattery) {
            IslandStatus(
                kind = IslandKind.BATTERY,
                icon = Icons.Rounded.Bolt,
                label = "${batteryStatus.levelPercent}%",
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroSuccess
            )
        } else null
        CameraIslandMode.AUTO -> when {
            isMusicControlsExpanded && canShowMusic && musicLabel != null -> IslandStatus(
                kind = IslandKind.MUSIC,
                icon = Icons.Rounded.MusicNote,
                label = musicLabel,
                tint = musicAccent
            )
            canShowTimer && (generalTimer.isRunning || generalTimer.isFinished) -> IslandStatus(
                kind = IslandKind.TIMER,
                icon = Icons.Rounded.Timer,
                label = if (generalTimer.isFinished) "00:00" else formatRemainingMmSs(generalTimer.remainingSeconds),
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
            )
            canShowMusic && musicLabel != null -> IslandStatus(
                kind = IslandKind.MUSIC,
                icon = Icons.Rounded.MusicNote,
                label = musicLabel,
                tint = musicAccent
            )
            canShowBattery -> IslandStatus(
                kind = IslandKind.BATTERY,
                icon = Icons.Rounded.Bolt,
                label = "${batteryStatus.levelPercent}%",
                tint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroSuccess
            )
            else -> null
        }
    }

    val showMusicControls = isMusicControlsExpanded && activeStatus?.kind == IslandKind.MUSIC

    AnimatedVisibility(
        visible = activeStatus != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        if (activeStatus != null) {
            val pillBg = if (ambientMode == AmbientLightMode.NIGHT) {
                Color(0xF2140202)
            } else {
                Color(0xF2080B12)
            }
            val borderTint = activeStatus.tint.copy(alpha = 0.62f)
            val textTint = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory

            Box(modifier = Modifier.fillMaxSize()) {
                if (showMusicControls) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                isMusicControlsExpanded = false
                                onUserInteraction()
                            }
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val pillInteractiveModifier = if (activeStatus.kind == IslandKind.MUSIC) {
                        Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                isMusicControlsExpanded = !isMusicControlsExpanded
                                onUserInteraction()
                            }
                    } else {
                        Modifier
                    }

                    Box(
                        modifier = pillInteractiveModifier.testTag("camera_island_pill"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .border(1.2.dp, borderTint, RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = activeStatus.icon,
                                contentDescription = if (activeStatus.kind == IslandKind.MUSIC) "Controles de música" else null,
                                tint = activeStatus.tint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = activeStatus.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 15.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = textTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showMusicControls,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .border(1.2.dp, borderTint, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("camera_island_music_controls"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    onPreviousTrack()
                                    onUserInteraction()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("island_music_prev")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Atrás",
                                    tint = textTint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    onTogglePlayPause()
                                    onUserInteraction()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(activeStatus.tint.copy(alpha = 0.22f))
                                    .testTag("island_music_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (music.isPlaying) "Pausar" else "Reproducir",
                                    tint = textTint,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    onNextTrack()
                                    onUserInteraction()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("island_music_next")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Siguiente",
                                    tint = textTint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
