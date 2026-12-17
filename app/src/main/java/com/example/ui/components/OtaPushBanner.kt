package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OtaStatus
import com.example.model.AmbientLightMode
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import kotlin.math.abs

/**
 * Notificación push discreta superior para avisar de una nueva versión OTA.
 * No suena, no despierta el modo SLEEP, se descarta deslizando o con la X,
 * y al tocarla abre Ajustes > Avanzado.
 */
@Composable
fun OtaPushBanner(
    otaStatus: OtaStatus,
    ambientMode: AmbientLightMode,
    dismissedVersionCode: Int?,
    onOpenOtaUpdate: () -> Unit,
    onDismiss: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val update = (otaStatus as? OtaStatus.UpdateAvailable)?.remote
    val visible = update != null &&
        ambientMode != AmbientLightMode.SLEEP &&
        update.versionCode != dismissedVersionCode

    val isNight = ambientMode == AmbientLightMode.NIGHT
    val bg = if (isNight) Color(0xF2180303) else Color(0xF2101520)
    val accent = if (isNight) BuroNightRed else BuroAmber
    val titleColor = if (isNight) BuroNightRed else BuroIvory
    val subtitleColor = if (isNight) BuroNightRed.copy(alpha = 0.72f) else BuroMuted

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 16.dp, end = 16.dp)
        ) {
            if (update != null) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .pointerInput(update.versionCode) {
                            var accumX = 0f
                            var accumY = 0f
                            detectDragGestures(
                                onDragStart = {
                                    accumX = 0f
                                    accumY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accumX += dragAmount.x
                                    accumY += dragAmount.y
                                    if (accumY < -36f || abs(accumX) > 72f) {
                                        onDismiss(update.versionCode)
                                    }
                                }
                            )
                        }
                        .clickable(onClick = onOpenOtaUpdate)
                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                        .testTag("ota_push_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Buró ${update.versionName} disponible",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor
                        )
                        Text(
                            text = "Toca para actualizar · Desliza para ocultar",
                            style = MaterialTheme.typography.labelSmall,
                            color = subtitleColor
                        )
                    }
                    IconButton(
                        onClick = { onDismiss(update.versionCode) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("ota_push_banner_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Ocultar aviso de actualización",
                            tint = subtitleColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
