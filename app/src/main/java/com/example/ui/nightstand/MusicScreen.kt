package com.example.ui.nightstand

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.model.LyricsState
import com.example.model.MusicTrackState
import com.example.ui.components.EqWaveform
import com.example.ui.components.deriveMusicAccentColor
import com.example.ui.components.findActiveLyricIndex
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSurfaceElevated

@Composable
fun MusicScreen(
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    ambientMode: AmbientLightMode,
    onToggleLyricsView: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory
    val secondaryText = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed.copy(alpha = 0.65f) else BuroMuted
    val accent = remember(music.albumArt, ambientMode) {
        deriveMusicAccentColor(music.albumArt, ambientMode)
    }
    val progress = if (music.durationMs > 0L) {
        (music.positionMs.toFloat() / music.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 20.dp)
    ) {
        val isWide = maxWidth >= 500.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                AlbumArtPanel(
                    music = music,
                    accent = accent,
                    modifier = Modifier
                        .fillMaxHeight(0.76f)
                        .aspectRatio(1f)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(0.84f),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = music.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("music_title")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = music.artist,
                                style = MaterialTheme.typography.titleLarge,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("music_artist")
                            )
                        }

                        // Small toggle button between visualizer/EQ and lyrics
                        Surface(
                            onClick = onToggleLyricsView,
                            shape = RoundedCornerShape(14.dp),
                            color = if (showLyricsView) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                1.dp,
                                if (showLyricsView) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("music_lyrics_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (showLyricsView) Icons.Rounded.Equalizer else Icons.Rounded.Lyrics,
                                    contentDescription = if (showLyricsView) "Ver ecualizador" else "Ver letra",
                                    tint = if (showLyricsView) accent else primaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showLyricsView) "EQ" else "Letra",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (showLyricsView) accent else primaryText
                                )
                            }
                        }
                    }

                    if (showLyricsView) {
                        LyricsPane(
                            lyricsState = lyricsState,
                            positionMs = music.positionMs,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 8.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            EqWaveform(
                                isPlaying = music.isPlaying,
                                barColor = accent,
                                barCount = 14,
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height(22.dp)
                            )
                        }
                    }

                    Column {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = accent,
                            trackColor = primaryText.copy(alpha = 0.14f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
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
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .testTag("music_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                tint = primaryText,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.24f))
                                .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
                                .testTag("music_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (music.isPlaying) "Pausar" else "Reproducir",
                                tint = primaryText,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .testTag("music_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Siguiente",
                                tint = primaryText,
                                modifier = Modifier.size(28.dp)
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
                    modifier = Modifier.size(164.dp)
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
                if (showLyricsView) {
                    LyricsPane(
                        lyricsState = lyricsState,
                        positionMs = music.positionMs,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accent = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    )
                } else {
                    EqWaveform(
                        isPlaying = music.isPlaying,
                        barColor = accent,
                        barCount = 12,
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(20.dp)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(50.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = primaryText)
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.24f))
                    ) {
                        Icon(
                            if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            "Reproducir o pausar",
                            tint = primaryText
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(50.dp)) {
                        Icon(Icons.Rounded.SkipNext, "Siguiente", tint = primaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPane(
    lyricsState: LyricsState,
    positionMs: Long,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val activeIdx = remember(lyricsState.syncedLines, positionMs) {
        findActiveLyricIndex(lyricsState.syncedLines, positionMs)
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lyricsState.syncedLines.size) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, BuroCardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        when {
            lyricsState.isLoading -> {
                Text(
                    text = "Buscando letra en LRCLIB…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText,
                    maxLines = 1
                )
            }

            lyricsState.syncedLines.isNotEmpty() -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(lyricsState.syncedLines) { idx, line ->
                        val isCurrent = idx == activeIdx
                        Text(
                            text = line.text,
                            fontSize = if (isCurrent) 17.sp else 14.sp,
                            lineHeight = 22.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isCurrent) primaryText else secondaryText.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            lyricsState.plainLines.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    itemsIndexed(lyricsState.plainLines) { _, line ->
                        Text(
                            text = line,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = primaryText.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = lyricsState.statusMessage ?: "Sin letra disponible para esta canción.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("music_no_lyrics_line")
                )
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
                tint = accent.copy(alpha = 0.85f),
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
