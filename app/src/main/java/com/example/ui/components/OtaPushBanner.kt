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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OtaStatus
import com.example.data.RemoteVersionInfo
import com.example.model.AmbientLightMode
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroNightRed
import com.example.ui.theme.BuroObsidian
import kotlin.math.abs

fun shouldShowOtaPushBanner(
    otaStatus: OtaStatus,
    ambientMode: AmbientLightMode,
    dismissedVersionCode: Int?
): Boolean {
    if (ambientMode == AmbientLightMode.SLEEP) return false
    return when (otaStatus) {
        is OtaStatus.UpdateAvailable -> otaStatus.remote.versionCode != dismissedVersionCode
        is OtaStatus.Downloading -> true
        is OtaStatus.ReadyToInstall -> true
        is OtaStatus.Error -> otaStatus.message.contains("APK", ignoreCase = true) ||
            otaStatus.message.contains("desconocid", ignoreCase = true) ||
            otaStatus.message.contains("instalador", ignoreCase = true)
        else -> false
    }
}

/**
 * Notificación push discreta superior para avisar y actualizar OTA directamente sin salir
 * del modo buró. No suena, no despierta el modo SLEEP, se descarta deslizando o con la X.
 */
@Composable
fun OtaPushBanner(
    otaStatus: OtaStatus,
    ambientMode: AmbientLightMode,
    dismissedVersionCode: Int?,
    onUpdateNow: (RemoteVersionInfo) -> Unit,
    onOpenOtaUpdate: () -> Unit,
    onDismiss: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = shouldShowOtaPushBanner(otaStatus, ambientMode, dismissedVersionCode)
    val remote: RemoteVersionInfo? = when (otaStatus) {
        is OtaStatus.UpdateAvailable -> otaStatus.remote
        is OtaStatus.Downloading -> otaStatus.remote
        is OtaStatus.ReadyToInstall -> otaStatus.remote
        else -> null
    }
    val dismissCode = remote?.versionCode ?: -1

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
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bg)
                    .border(
                        1.dp,
                        if (otaStatus is OtaStatus.Error) BuroError.copy(alpha = 0.6f) else accent.copy(alpha = 0.5f),
                        RoundedCornerShape(18.dp)
                    )
                    .pointerInput(dismissCode) {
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
                                if ((accumY < -36f || abs(accumX) > 72f) && otaStatus !is OtaStatus.Downloading) {
                                    onDismiss(dismissCode)
                                }
                            }
                        )
                    }
                    .clickable(enabled = otaStatus !is OtaStatus.Downloading) {
                        if (remote != null && otaStatus is OtaStatus.UpdateAvailable) {
                            onUpdateNow(remote)
                        } else {
                            onOpenOtaUpdate()
                        }
                    }
                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                    .testTag("ota_push_banner"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = if (otaStatus is OtaStatus.Error) BuroError else accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val titleText = when (otaStatus) {
                            is OtaStatus.UpdateAvailable -> "Buró ${otaStatus.remote.versionName} disponible"
                            is OtaStatus.Downloading -> "Descargando Buró ${otaStatus.remote.versionName} (${otaStatus.progressPercent}%)"
                            is OtaStatus.ReadyToInstall -> "Buró ${otaStatus.remote.versionName} listo"
                            is OtaStatus.Error -> "Error al actualizar"
                            else -> "Actualización"
                        }
                        val subText = when (otaStatus) {
                            is OtaStatus.UpdateAvailable -> "Actualiza aquí mismo sin salir"
                            is OtaStatus.Downloading -> "Se abrirá el instalador al terminar"
                            is OtaStatus.ReadyToInstall -> "Abriendo instalador del sistema…"
                            is OtaStatus.Error -> otaStatus.message
                            else -> ""
                        }
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subText.isNotBlank()) {
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (otaStatus is OtaStatus.Error) BuroError else subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (otaStatus is OtaStatus.UpdateAvailable) {
                        Button(
                            onClick = { onUpdateNow(otaStatus.remote) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = if (isNight) Color.Black else BuroObsidian
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ota_banner_update_now")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Actualizar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (otaStatus !is OtaStatus.Downloading) {
                        IconButton(
                            onClick = { onDismiss(dismissCode) },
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

                if (otaStatus is OtaStatus.Downloading) {
                    LinearProgressIndicator(
                        progress = { (otaStatus.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 10.dp, bottom = 2.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .testTag("ota_banner_progress")
                    )
                }
            }
        }
    }
}
