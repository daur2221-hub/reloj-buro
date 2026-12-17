package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LyricsState

/**
 * Muestra la letra estilo historia de Instagram:
 * una línea actual grande y legible a distancia de cama, con la línea anterior y la
 * siguiente chiquitas y tenues arriba y abajo.
 */
@Composable
fun InstagramLyricsView(
    lyricsState: LyricsState,
    positionMs: Long,
    durationMs: Long,
    primaryText: Color,
    secondaryText: Color,
    accent: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val currentFontSize: TextUnit = if (compact) 18.sp else 23.sp
    val currentLineHeight: TextUnit = if (compact) 23.sp else 29.sp
    val neighborFontSize: TextUnit = if (compact) 12.sp else 14.sp

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        when {
            lyricsState.isLoading -> {
                Text(
                    text = "Buscando letra en LRCLIB…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            lyricsState.syncedLines.isNotEmpty() || lyricsState.plainLines.isNotEmpty() -> {
                val isExactSync = lyricsState.syncedLines.isNotEmpty()
                val lines = if (isExactSync) {
                    lyricsState.syncedLines.map { it.text }
                } else {
                    lyricsState.plainLines
                }
                val activeIdx = if (isExactSync) {
                    findActiveLyricIndex(lyricsState.syncedLines, positionMs)
                } else {
                    findProportionalPlainLyricIndex(lyricsState.plainLines, positionMs, durationMs)
                }

                val prevText = lines.getOrNull(activeIdx - 1).orEmpty()
                val curText = lines.getOrNull(activeIdx).orEmpty()
                val nextText = lines.getOrNull(activeIdx + 1).orEmpty()

                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = Triple(prevText, curText, nextText),
                        transitionSpec = {
                            (fadeIn() + slideInVertically { it / 5 }) togetherWith
                                (fadeOut() + slideOutVertically { -it / 5 })
                        },
                        label = "instagram_lyric_step",
                        modifier = Modifier.fillMaxSize()
                    ) { (prev, cur, next) ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (prev.isNotBlank()) {
                                Text(
                                    text = prev,
                                    fontSize = neighborFontSize,
                                    lineHeight = (neighborFontSize.value + 4f).sp,
                                    color = secondaryText.copy(alpha = 0.42f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = cur,
                                fontSize = currentFontSize,
                                lineHeight = currentLineHeight,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText,
                                textAlign = TextAlign.Center,
                                maxLines = if (compact) 2 else 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = if (compact) 3.dp else 6.dp)
                                    .testTag("instagram_current_lyric")
                            )
                            if (next.isNotBlank()) {
                                Text(
                                    text = next,
                                    fontSize = neighborFontSize,
                                    lineHeight = (neighborFontSize.value + 4f).sp,
                                    color = secondaryText.copy(alpha = 0.42f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (!isExactSync) {
                        Text(
                            text = "~ avance",
                            fontSize = 10.sp,
                            color = accent.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 2.dp, bottom = 1.dp)
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = lyricsState.statusMessage ?: "Sin letra disponible para esta canción.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("music_no_lyrics_line")
                )
            }
        }
    }
}
