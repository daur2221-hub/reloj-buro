package com.example.ui.nightstand

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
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
import com.example.model.LyricsState
import com.example.model.MediaQueueItem
import com.example.model.MusicTrackState
import com.example.ui.components.EqWaveform
import com.example.ui.components.InstagramLyricsView
import com.example.ui.components.TrackSwipeBox
import com.example.ui.components.deriveMusicAccentColor
import com.example.ui.components.formatDurationPair
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSurfaceElevated

@Composable
fun MusicScreen(
    music: MusicTrackState,
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    showQueueView: Boolean = false,
    queueItems: List<MediaQueueItem> = emptyList(),
    queueStatusMessage: String = "La app de música no comparte su cola",
    musicLaunchError: String?,
    mediaVolume: Float,
    ambientMode: AmbientLightMode,
    onToggleLyricsView: () -> Unit,
    onToggleQueueView: () -> Unit = {},
    onSkipToQueueItem: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSetMediaVolume: (Float) -> Unit,
    onHorizontalLockChanged: (Boolean) -> Unit = {},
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

    val playerCardBackdrop = if (ambientMode == AmbientLightMode.NIGHT) {
        Color(0xD80E0202)
    } else {
        Color(0xBF090D16)
    }
    val playerCardBorder = if (ambientMode == AmbientLightMode.NIGHT) {
        BuroNightRed.copy(alpha = 0.24f)
    } else {
        Color.White.copy(alpha = 0.12f)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isWide = maxWidth >= 500.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 52.dp, end = 28.dp, top = 50.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                TrackSwipeBox(
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onHorizontalLockChanged = onHorizontalLockChanged,
                    modifier = Modifier
                        .fillMaxHeight(0.76f)
                        .aspectRatio(1f)
                        .testTag("music_album_art_swipe_zone")
                ) {
                    AlbumArtPanel(
                        music = music,
                        accent = accent,
                        onClick = onOpenMusicApp,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("music_album_art_button")
                    )
                }

                // Single spacious translucent card enclosing all right-side music controls and lyrics
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(0.98f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(playerCardBackdrop)
                        .border(1.dp, playerCardBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                                .clickable(onClick = onOpenMusicApp)
                        ) {
                            Text(
                                text = music.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("music_title")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = music.artist,
                                style = MaterialTheme.typography.titleMedium,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("music_artist")
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onToggleQueueView,
                                shape = RoundedCornerShape(14.dp),
                                color = if (showQueueView) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (showQueueView) accent.copy(alpha = 0.65f) else playerCardBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .testTag("music_queue_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = if (showQueueView) "Ocultar cola" else "Ver cola",
                                        tint = if (showQueueView) accent else primaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Cola",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (showQueueView) accent else primaryText
                                    )
                                }
                            }

                            Surface(
                                onClick = onToggleLyricsView,
                                shape = RoundedCornerShape(14.dp),
                                color = if (showLyricsView) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (showLyricsView) accent.copy(alpha = 0.65f) else playerCardBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .testTag("music_lyrics_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                    }

                    // Open queue / lyrics / EQ stage breathing freely inside the single player card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 112.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            showQueueView -> PlaybackQueueList(
                                items = queueItems,
                                emptyMessage = queueStatusMessage,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                onSelectItem = onSkipToQueueItem,
                                modifier = Modifier.fillMaxSize()
                            )

                            showLyricsView -> InstagramLyricsView(
                                lyricsState = lyricsState,
                                positionMs = music.positionMs,
                                durationMs = music.durationMs,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                compact = false,
                                modifier = Modifier.fillMaxSize()
                            )

                            else -> EqWaveform(
                                isPlaying = music.isPlaying,
                                barColor = accent,
                                barCount = 16,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(28.dp)
                            )
                        }
                    }

                    if (musicLaunchError != null) {
                        Text(
                            text = musicLaunchError,
                            style = MaterialTheme.typography.labelMedium,
                            color = BuroError,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Progress bar + 1:23 / 3:45 indicator centered cleanly
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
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
                        Text(
                            text = formatDurationPair(music.positionMs, music.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = secondaryText,
                            modifier = Modifier.testTag("music_duration_pair")
                        )
                    }

                    // Centered transport controls under progress bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevious,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .testTag("music_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                tint = primaryText,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.24f))
                                .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
                                .testTag("music_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (music.isPlaying) "Pausar" else "Reproducir",
                                tint = primaryText,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .testTag("music_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Siguiente",
                                tint = primaryText,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    MusicVolumeControlRow(
                        mediaVolume = mediaVolume,
                        accent = accent,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        onSetMediaVolume = onSetMediaVolume,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 20.dp, top = 54.dp, bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                TrackSwipeBox(
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onHorizontalLockChanged = onHorizontalLockChanged,
                    modifier = Modifier
                        .size(164.dp)
                        .testTag("music_album_art_swipe_zone")
                ) {
                    AlbumArtPanel(
                        music = music,
                        accent = accent,
                        onClick = onOpenMusicApp,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("music_album_art_button")
                    )
                }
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
                    Text(
                        text = formatDurationPair(music.positionMs, music.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText
                    )
                }
                if (musicLaunchError != null) {
                    Text(
                        text = musicLaunchError,
                        style = MaterialTheme.typography.labelMedium,
                        color = BuroError,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onToggleQueueView,
                        shape = RoundedCornerShape(12.dp),
                        color = if (showQueueView) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (showQueueView) accent.copy(alpha = 0.65f) else playerCardBorder),
                        modifier = Modifier.minimumInteractiveComponentSize().height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Cola", tint = if (showQueueView) accent else primaryText, modifier = Modifier.size(16.dp))
                            Text("Cola", style = MaterialTheme.typography.labelMedium, color = if (showQueueView) accent else primaryText)
                        }
                    }
                    Surface(
                        onClick = onToggleLyricsView,
                        shape = RoundedCornerShape(12.dp),
                        color = if (showLyricsView) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (showLyricsView) accent.copy(alpha = 0.65f) else playerCardBorder),
                        modifier = Modifier.minimumInteractiveComponentSize().height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(if (showLyricsView) Icons.Rounded.Equalizer else Icons.Rounded.Lyrics, contentDescription = "Letra", tint = if (showLyricsView) accent else primaryText, modifier = Modifier.size(16.dp))
                            Text(if (showLyricsView) "EQ" else "Letra", style = MaterialTheme.typography.labelMedium, color = if (showLyricsView) accent else primaryText)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(playerCardBackdrop)
                        .border(1.dp, playerCardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        showQueueView -> PlaybackQueueList(
                            items = queueItems,
                            emptyMessage = queueStatusMessage,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            onSelectItem = onSkipToQueueItem,
                            modifier = Modifier.fillMaxSize()
                        )

                        showLyricsView -> InstagramLyricsView(
                            lyricsState = lyricsState,
                            positionMs = music.positionMs,
                            durationMs = music.durationMs,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            compact = true,
                            modifier = Modifier.fillMaxSize()
                        )

                        else -> EqWaveform(
                            isPlaying = music.isPlaying,
                            barColor = accent,
                            barCount = 12,
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(20.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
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
                MusicVolumeControlRow(
                    mediaVolume = mediaVolume,
                    accent = accent,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    onSetMediaVolume = onSetMediaVolume,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun MusicVolumeControlRow(
    mediaVolume: Float,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    onSetMediaVolume: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (mediaVolume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeMute else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "Volumen multimedia",
            tint = secondaryText,
            modifier = Modifier.size(18.dp)
        )
        Slider(
            value = mediaVolume.coerceIn(0f, 1f),
            onValueChange = onSetMediaVolume,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = primaryText.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .testTag("music_volume_slider")
        )
        Text(
            text = "${(mediaVolume * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = secondaryText,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun AlbumArtPanel(
    music: MusicTrackState,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(26.dp)
    val bmp = music.albumArt
    Box(
        modifier = modifier
            .clip(shape)
            .background(BuroSurfaceElevated)
            .border(1.dp, BuroCardBorder, shape)
            .clickable(onClick = onClick),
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
                contentDescription = "Abrir reproductor",
                tint = accent.copy(alpha = 0.85f),
                modifier = Modifier.size(72.dp)
            )
        }
    }
}

@Composable
internal fun PlaybackQueueList(
    items: List<MediaQueueItem>,
    emptyMessage: String,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    onSelectItem: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("music_queue_empty_message")
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.testTag("music_queue_list"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        itemsIndexed(items, key = { idx, item -> "${item.queueId}_$idx" }) { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (item.isActive) accent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f))
                    .border(
                        width = 1.dp,
                        color = if (item.isActive) accent.copy(alpha = 0.55f) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectItem(item.queueId) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (item.isActive) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Pista actual",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = secondaryText,
                        modifier = Modifier.width(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.isActive) accent else primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.artist.isNotBlank()) {
                        Text(
                            text = item.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
