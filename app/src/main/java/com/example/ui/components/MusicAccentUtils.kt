package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import com.example.model.AmbientLightMode
import com.example.model.LyricLine
import com.example.ui.theme.BuroNightRed

val BuroCoolSlateAccent = Color(0xFF7EB6E8)

fun deriveMusicAccentColor(
    albumArt: Bitmap?,
    ambientMode: AmbientLightMode
): Color {
    if (ambientMode == AmbientLightMode.NIGHT) return BuroNightRed
    if (albumArt == null || albumArt.width <= 0 || albumArt.height <= 0) {
        return BuroCoolSlateAccent
    }

    return runCatching {
        val sampleStepX = (albumArt.width / 10).coerceAtLeast(1)
        val sampleStepY = (albumArt.height / 10).coerceAtLeast(1)
        val hsv = FloatArray(3)
        var bestScore = 0f
        var bestColor: Int? = null

        var y = sampleStepY / 2
        while (y < albumArt.height) {
            var x = sampleStepX / 2
            while (x < albumArt.width) {
                val pixel = albumArt.getPixel(x, y)
                if (AndroidColor.alpha(pixel) >= 180) {
                    AndroidColor.colorToHSV(pixel, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (sat >= 0.22f && value in 0.25f..0.95f) {
                        val score = sat * 1.4f + value * 0.6f
                        if (score > bestScore) {
                            bestScore = score
                            bestColor = pixel
                        }
                    }
                }
                x += sampleStepX
            }
            y += sampleStepY
        }

        val chosen = bestColor ?: return BuroCoolSlateAccent
        AndroidColor.colorToHSV(chosen, hsv)
        hsv[1] = hsv[1].coerceIn(0.32f, 0.70f)
        hsv[2] = hsv[2].coerceIn(0.68f, 0.90f)
        Color(AndroidColor.HSVToColor(hsv))
    }.getOrDefault(BuroCoolSlateAccent)
}

fun findActiveLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var active = 0
    for (i in lines.indices) {
        if (lines[i].timeMs <= positionMs + 250L) {
            active = i
        } else {
            break
        }
    }
    return active
}

fun findProportionalPlainLyricIndex(
    plainLines: List<String>,
    positionMs: Long,
    durationMs: Long
): Int {
    if (plainLines.isEmpty()) return -1
    if (durationMs <= 0L) return 0
    val fraction = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 0.999f)
    return (fraction * plainLines.size).toInt().coerceIn(0, plainLines.lastIndex)
}

fun formatDurationPair(positionMs: Long, durationMs: Long): String {
    return "${formatTrackMillis(positionMs)} / ${formatTrackMillis(durationMs)}"
}

fun formatTrackMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
