package com.example.ui.nightstand

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import com.example.model.MusicTrackState
import com.example.ui.components.EqWaveform
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSurfaceElevated

@Composable
fun MusicScreen(
    music: MusicTrackState,
    ambientMode: AmbientLightMode,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory
    val secondaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.65f) else BuroMuted
    val accent = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroAmber
    val progress = if (music.durationMs > 0L) {
        (music.positionMs.toFloat() / music.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 24.dp)
    ) {
        val isWide = maxWidth >= 500.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                AlbumArtPanel(
                    music = music,
                    accent = accent,
                    modifier = Modifier
                        .fillMaxHeight(0.78f)
                        .aspectRatio(1f)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(0.8f),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = music.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("music_title")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = music.artist,
                            style = MaterialTheme.typography.titleLarge,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("music_artist")
                        )
                    }

                    EqWaveform(
                        isPlaying = music.isPlaying,
                        barColor = accent,
                        barCount = 18,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    )

                    Column {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = accent,
                            trackColor = primaryText.copy(alpha = 0.14f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMillis(music.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                            Text(
                                text = formatMillis(music.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = secondaryText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevious,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .testTag("music_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                tint = primaryText,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.24f))
                                .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
                                .testTag("music_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (music.isPlaying) "Pausar" else "Reproducir",
                                tint = primaryText,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .testTag("music_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Siguiente",
                                tint = primaryText,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                AlbumArtPanel(
                    music = music,
                    accent = accent,
                    modifier = Modifier.size(180.dp)
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = music.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = music.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                EqWaveform(
                    isPlaying = music.isPlaying,
                    barColor = accent,
                    barCount = 14,
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(36.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = primaryText)
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.24f))
                    ) {
                        Icon(
                            if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            "Reproducir o pausar",
                            tint = primaryText
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipNext, "Siguiente", tint = primaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumArtPanel(
    music: MusicTrackState,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(26.dp)
    val bmp = music.albumArt
    Box(
        modifier = modifier
            .clip(shape)
            .background(BuroSurfaceElevated)
            .border(1.dp, BuroCardBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = music.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "Sin carátula",
                tint = accent.copy(alpha = 0.8f),
                modifier = Modifier.size(72.dp)
            )
        }
    }
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
