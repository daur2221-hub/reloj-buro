package com.example.ui.nightstand

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AmbientLightMode
import com.example.model.LyricsState
import com.example.model.MediaQueueItem
import com.example.model.MusicHistoryEntry
import com.example.model.MusicTrackState
import com.example.ui.components.EqWaveform
import com.example.ui.components.InstagramLyricsView
import com.example.ui.components.deriveMusicAccentColor
import com.example.ui.components.formatDurationPair
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroSurfaceElevated
import kotlin.math.roundToInt

@Composable
fun MusicScreen(
    music: MusicTrackState,
    musicHistory: List<MusicHistoryEntry> = emptyList(),
    musicHistoryArt: Map<String, Bitmap> = emptyMap(),
    lyricsState: LyricsState,
    showLyricsView: Boolean,
    showQueueView: Boolean = false,
    showGridView: Boolean = false,
    gridStatusMessage: String? = null,
    queueItems: List<MediaQueueItem> = emptyList(),
    queueStatusMessage: String = "La app de música no comparte su cola",
    musicLaunchError: String?,
    mediaVolume: Float,
    ambientMode: AmbientLightMode,
    onToggleLyricsView: () -> Unit,
    onToggleQueueView: () -> Unit = {},
    onToggleGridView: () -> Unit = {},
    onPlayHistoryEntry: (MusicHistoryEntry) -> Unit = {},
    onSkipToQueueItem: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSetMediaVolume: (Float) -> Unit,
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

    // Rejilla automática cuando no hay música sonando o cuando el usuario la abre manualmente.
    val isAutoGridMode = !music.isPlaying || music.isSampleData
    val showGridSlot = !showQueueView && (showGridView || isAutoGridMode)
    val noticeText = musicLaunchError ?: gridStatusMessage
    val noticeIsError = musicLaunchError != null

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isWide = maxWidth >= 500.dp

        if (isWide) {
            val horizontalStart = 52.dp
            val horizontalEnd = 28.dp
            val topPad = 50.dp
            val bottomPad = 22.dp
            val gap = 22.dp
            val panelHeight = (maxHeight - topPad - bottomPad).coerceAtLeast(180.dp)
            val usableWidth = (maxWidth - horizontalStart - horizontalEnd - gap).coerceAtLeast(240.dp)
            val leftWidth = when {
                showQueueView || showGridSlot -> (panelHeight * 1.08f).coerceAtMost(usableWidth * 0.48f)
                else -> panelHeight.coerceAtMost(usableWidth * 0.44f)
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = horizontalStart, end = horizontalEnd, top = topPad, bottom = bottomPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                // Panel izquierdo con la MISMA altura exacta que la tarjeta derecha:
                // Cola reemplaza la carátula; Rejilla automática aparece en pausa/demo o al abrirla;
                // Carátula solo abre la app al tocar (sin swipe horizontal).
                Box(
                    modifier = Modifier
                        .width(leftWidth)
                        .height(panelHeight)
                        .testTag("music_left_slot")
                ) {
                    when {
                        showQueueView -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(playerCardBackdrop)
                                .border(1.dp, playerCardBorder, RoundedCornerShape(24.dp))
                                .padding(12.dp)
                        ) {
                            PlaybackQueueList(
                                items = queueItems,
                                emptyMessage = queueStatusMessage,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                onSelectItem = onSkipToQueueItem,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        showGridSlot -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(playerCardBackdrop)
                                .border(1.dp, playerCardBorder, RoundedCornerShape(24.dp))
                                .padding(12.dp)
                        ) {
                            MusicHistoryGrid(
                                entries = musicHistory,
                                artBitmaps = musicHistoryArt,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                columns = if (leftWidth >= 280.dp) 3 else 2,
                                onSelectEntry = onPlayHistoryEntry,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        else -> AlbumArtPanel(
                            music = music,
                            accent = accent,
                            onClick = onOpenMusicApp,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("music_album_art_button")
                        )
                    }
                }

                // Tarjeta derecha con controles, letra/EQ, barra de progreso, transporte y volumen
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(panelHeight)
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
                                .padding(end = 8.dp)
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

                        // Botones solo de ícono (sin texto) para Rejilla, Cola y Letra/EQ
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MusicModeIconButton(
                                selected = showGridSlot,
                                accent = accent,
                                borderColor = playerCardBorder,
                                iconColor = primaryText,
                                contentDescription = if (showGridSlot) "Ver carátula" else "Ver historial en rejilla",
                                testTag = "music_grid_toggle",
                                onClick = onToggleGridView
                            ) { tint, desc ->
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = desc,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            MusicModeIconButton(
                                selected = showQueueView,
                                accent = accent,
                                borderColor = playerCardBorder,
                                iconColor = primaryText,
                                contentDescription = if (showQueueView) "Ocultar cola" else "Ver cola",
                                testTag = "music_queue_toggle",
                                onClick = onToggleQueueView
                            ) { tint, desc ->
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = desc,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            MusicModeIconButton(
                                selected = showLyricsView,
                                accent = accent,
                                borderColor = playerCardBorder,
                                iconColor = primaryText,
                                contentDescription = if (showLyricsView) "Ver ecualizador" else "Ver letra",
                                testTag = "music_lyrics_toggle",
                                onClick = onToggleLyricsView
                            ) { tint, desc ->
                                Icon(
                                    imageVector = if (showLyricsView) Icons.Rounded.Equalizer else Icons.Rounded.Lyrics,
                                    contentDescription = desc,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Letra o EQ siempre en la tarjeta derecha (la cola reemplaza la carátula)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 96.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showLyricsView) {
                            InstagramLyricsView(
                                lyricsState = lyricsState,
                                positionMs = music.positionMs,
                                durationMs = music.durationMs,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                compact = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            EqWaveform(
                                isPlaying = music.isPlaying,
                                barColor = accent,
                                barCount = 16,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(28.dp)
                            )
                        }
                    }

                    if (noticeText != null) {
                        Text(
                            text = noticeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (noticeIsError) BuroError else accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("music_status_notice")
                        )
                    }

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
            // Vista compacta (vertical)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 20.dp, top = 54.dp, bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .testTag("music_left_slot")
                ) {
                    when {
                        showQueueView -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(20.dp))
                                .background(playerCardBackdrop)
                                .border(1.dp, playerCardBorder, RoundedCornerShape(20.dp))
                                .padding(10.dp)
                        ) {
                            PlaybackQueueList(
                                items = queueItems,
                                emptyMessage = queueStatusMessage,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                onSelectItem = onSkipToQueueItem,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        showGridSlot -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(20.dp))
                                .background(playerCardBackdrop)
                                .border(1.dp, playerCardBorder, RoundedCornerShape(20.dp))
                                .padding(10.dp)
                        ) {
                            MusicHistoryGrid(
                                entries = musicHistory,
                                artBitmaps = musicHistoryArt,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                accent = accent,
                                columns = 3,
                                onSelectEntry = onPlayHistoryEntry,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        else -> AlbumArtPanel(
                            music = music,
                            accent = accent,
                            onClick = onOpenMusicApp,
                            modifier = Modifier
                                .size(176.dp)
                                .align(Alignment.Center)
                                .testTag("music_album_art_button")
                        )
                    }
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

                if (noticeText != null) {
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (noticeIsError) BuroError else accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MusicModeIconButton(
                        selected = showGridSlot,
                        accent = accent,
                        borderColor = playerCardBorder,
                        iconColor = primaryText,
                        contentDescription = if (showGridSlot) "Ver carátula" else "Ver historial en rejilla",
                        testTag = "music_grid_toggle",
                        onClick = onToggleGridView
                    ) { tint, desc ->
                        Icon(Icons.Rounded.GridView, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    MusicModeIconButton(
                        selected = showQueueView,
                        accent = accent,
                        borderColor = playerCardBorder,
                        iconColor = primaryText,
                        contentDescription = if (showQueueView) "Ocultar cola" else "Ver cola",
                        testTag = "music_queue_toggle",
                        onClick = onToggleQueueView
                    ) { tint, desc ->
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    MusicModeIconButton(
                        selected = showLyricsView,
                        accent = accent,
                        borderColor = playerCardBorder,
                        iconColor = primaryText,
                        contentDescription = if (showLyricsView) "Ver ecualizador" else "Ver letra",
                        testTag = "music_lyrics_toggle",
                        onClick = onToggleLyricsView
                    ) { tint, desc ->
                        Icon(
                            if (showLyricsView) Icons.Rounded.Equalizer else Icons.Rounded.Lyrics,
                            contentDescription = desc,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 100.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(playerCardBackdrop)
                        .border(1.dp, playerCardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (showLyricsView) {
                        InstagramLyricsView(
                            lyricsState = lyricsState,
                            positionMs = music.positionMs,
                            durationMs = music.durationMs,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            accent = accent,
                            compact = true,
                            modifier = Modifier.fillMaxSize()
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
private fun MusicModeIconButton(
    selected: Boolean,
    accent: Color,
    borderColor: Color,
    iconColor: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable (tint: Color, contentDescription: String) -> Unit
) {
    val bg = if (selected) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f)
    val border = if (selected) accent.copy(alpha = 0.7f) else borderColor
    val tint = if (selected) accent else iconColor
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .border(BorderStroke(1.dp, border), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            icon(tint, contentDescription)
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
internal fun MusicHistoryGrid(
    entries: List<MusicHistoryEntry>,
    artBitmaps: Map<String, Bitmap>,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    columns: Int = 2,
    onSelectEntry: (MusicHistoryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) {
        Box(
            modifier = modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("music_history_empty"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.65f),
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Aún no hay historial.\nLo que escuches se guardará solo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Historial visual · Tocar abre el reproductor",
            style = MaterialTheme.typography.labelSmall,
            color = secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .testTag("music_history_honest_header")
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns.coerceIn(2, 4)),
            contentPadding = PaddingValues(2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("music_history_grid")
        ) {
        items(entries, key = { it.id }) { entry ->
            val art = artBitmaps[entry.id]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BuroSurfaceElevated)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .clickable { onSelectEntry(entry) }
                    .testTag("music_history_tile")
            ) {
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = "${entry.title} — ${entry.artist}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "${entry.title} — ${entry.artist}",
                        tint = accent.copy(alpha = 0.72f),
                        modifier = Modifier
                            .size(28.dp)
                            .align(Alignment.Center)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xDD06090F)
                                )
                            )
                        )
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                ) {
                    Column {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.artist.isNotBlank()) {
                            Text(
                                text = entry.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryText.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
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
