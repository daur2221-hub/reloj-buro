package com.example.ui.nightstand

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AmbientLightMode
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

@Composable
fun ClockScreen(
    formattedTime: String,
    formattedDate: String,
    ambientMode: AmbientLightMode,
    onOpenSetup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val timeColor = if (ambientMode == AmbientLightMode.NIGHT) BuroNightRed else BuroIvory
    val dateColor = if (ambientMode == AmbientLightMode.NIGHT) {
        BuroNightRed.copy(alpha = 0.65f)
    } else {
        BuroMuted
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val fontSizeSp = if (maxWidth >= 520.dp) 136.sp else 92.sp
        val dateSizeSp = if (maxWidth >= 520.dp) 28.sp else 22.sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onOpenSetup() })
                }
                .testTag("full_clock_long_press")
        ) {
            Text(
                text = formattedTime,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = fontSizeSp,
                lineHeight = fontSizeSp,
                letterSpacing = (-4).sp,
                color = timeColor,
                maxLines = 1,
                modifier = Modifier.testTag("full_clock_time")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = formattedDate,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = dateSizeSp,
                color = dateColor,
                maxLines = 1,
                modifier = Modifier.testTag("full_clock_date")
            )
        }
    }
}
