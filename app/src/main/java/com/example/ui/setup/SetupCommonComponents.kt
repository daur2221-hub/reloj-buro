package com.example.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OtaStatus
import com.example.data.RemoteVersionInfo
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroError
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted
import com.example.ui.theme.BuroObsidian
import com.example.ui.theme.BuroSuccess
import com.example.ui.theme.BuroSurfaceElevated

@Composable
fun SetupSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BuroSurfaceElevated)
            .border(1.dp, BuroCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = BuroIvory)
        content()
    }
}

@Composable
fun PermissionActionRow(
    label: String,
    granted: Boolean,
    buttonText: String,
    onAction: () -> Unit,
    secondaryButtonText: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, BuroCardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (granted) BuroSuccess else BuroAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = BuroIvory)
                Text(
                    text = if (granted) "Concedido" else "Falta",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) BuroSuccess else BuroAmber
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (secondaryButtonText != null && onSecondaryAction != null) {
                OutlinedButton(
                    onClick = onSecondaryAction,
                    border = BorderStroke(1.dp, BuroCardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .minimumInteractiveComponentSize()
                ) {
                    Text(secondaryButtonText, color = BuroIvory, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (granted) Color.White.copy(alpha = 0.12f) else BuroAmber,
                    contentColor = if (granted) BuroIvory else BuroObsidian
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .height(44.dp)
                    .minimumInteractiveComponentSize()
            ) {
                Text(if (granted) "Revisar" else buttonText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun OtaStatusRow(
    otaStatus: OtaStatus,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: (RemoteVersionInfo) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val statusText = when (otaStatus) {
            OtaStatus.Idle -> "Toca 'Buscar actualización' para consultar GitHub."
            OtaStatus.Checking -> "Consultando GitHub…"
            is OtaStatus.UpToDate -> "Ya tienes la última versión (v${otaStatus.currentName})."
            is OtaStatus.UpdateAvailable -> "Disponible v${otaStatus.remote.versionName} (código ${otaStatus.remote.versionCode})."
            is OtaStatus.Downloading -> "Descargando APK… ${otaStatus.progressPercent}%"
            is OtaStatus.ReadyToInstall -> "Descarga lista (v${otaStatus.remote.versionName})."
            is OtaStatus.Error -> otaStatus.message
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = when (otaStatus) {
                is OtaStatus.Error -> BuroError
                is OtaStatus.UpdateAvailable -> BuroAmber
                is OtaStatus.UpToDate -> BuroSuccess
                else -> BuroMuted
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCheckUpdates,
                enabled = otaStatus !is OtaStatus.Checking && otaStatus !is OtaStatus.Downloading,
                border = BorderStroke(1.dp, BuroCardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .testTag("ota_check_button")
            ) {
                Text("Buscar actualización", color = BuroIvory, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (otaStatus is OtaStatus.UpdateAvailable) {
                Button(
                    onClick = { onDownloadAndInstall(otaStatus.remote) },
                    colors = ButtonDefaults.buttonColors(containerColor = BuroAmber, contentColor = BuroObsidian),
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("ota_update_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Actualizar")
                }
            }
        }

        if (otaStatus is OtaStatus.Downloading) {
            LinearProgressIndicator(
                progress = { otaStatus.progressPercent / 100f },
                color = BuroAmber,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
fun SkipRow(
    skipped: Boolean,
    skipLabel: String,
    onSkip: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (skipped) "Paso omitido por ahora." else "Permiso pendiente.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (skipped) BuroSuccess else BuroMuted
        )
        TextButton(
            onClick = onSkip,
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = if (skipped) "Omitido" else skipLabel,
                color = BuroAmber,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun StatusBadge(
    ok: Boolean,
    okText: String,
    pendingText: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) BuroSuccess else BuroAmber,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (ok) okText else pendingText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (ok) BuroSuccess else BuroIvory
        )
    }
}

@Composable
fun InlineErrorBox(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BuroError.copy(alpha = 0.14f))
            .border(1.dp, BuroError.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = BuroError
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = onRetry,
                border = BorderStroke(1.dp, BuroError.copy(alpha = 0.6f)),
                modifier = Modifier.height(44.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = BuroError, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reintentar", color = BuroError, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = BuroIvory,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = BuroObsidian,
                checkedTrackColor = BuroAmber
            )
        )
    }
}
