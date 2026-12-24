package com.example.ui.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AmbientLightMode
import com.example.ui.MiniAlmaViewModel
import com.example.ui.components.MiniAlmaAvatar
import com.example.ui.components.MiniAlmaQaOverride
import com.example.ui.components.MiniAlmaStateMode
import com.example.ui.theme.BuroAmber
import com.example.ui.theme.BuroCardBorder
import com.example.ui.theme.BuroIvory
import com.example.ui.theme.BuroMuted

/**
 * Panel de modo de prueba (solo QA) dentro de Ajustes para forzar estados y climas de Mini Alma
 * sin depender de la hora ni del clima real. Al salir de Ajustes, vuelve automáticamente al estado real.
 */
@Composable
fun MiniAlmaQaTestCard(
    miniAlmaViewModel: MiniAlmaViewModel = viewModel()
) {
    val uiState by miniAlmaViewModel.uiState.collectAsStateWithLifecycle()

    val qaButtons = listOf(
        MiniAlmaQaOverride.REPOSO,
        MiniAlmaQaOverride.BAILANDO_DISCO,
        MiniAlmaQaOverride.DORMIDA,
        MiniAlmaQaOverride.DESPERTANDO,
        MiniAlmaQaOverride.LLUVIA,
        MiniAlmaQaOverride.DIA
    )

    SetupSectionCard(title = "Mini Alma · Modo de prueba (QA)") {
        Text(
            text = "Fuerza cada estado o clima sin depender de la hora ni del clima real. Al salir de ajustes vuelve sola al estado real.",
            style = MaterialTheme.typography.bodySmall,
            color = BuroMuted
        )

        val discoOverlay by animateColorAsState(
            targetValue = if (uiState.stateMode == MiniAlmaStateMode.BAILANDO_DISCO) {
                Color(0xE0070712)
            } else {
                Color.Transparent
            },
            animationSpec = tween(durationMillis = 360),
            label = "qa_alma_disco_backdrop"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF2E6FB8),
                            Color(0xFF4F93D1),
                            Color(0xFF88BDE6)
                        )
                    )
                )
                .border(1.dp, BuroCardBorder, RoundedCornerShape(18.dp))
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(discoOverlay)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                MiniAlmaAvatar(
                    uiState = uiState,
                    ambientMode = AmbientLightMode.NORMAL,
                    primaryText = BuroIvory,
                    secondaryText = BuroMuted,
                    accent = BuroAmber,
                    onRiveReadyChanged = { ready, missing, error ->
                        miniAlmaViewModel.setRiveReady(
                            ready = ready,
                            assetMissing = missing,
                            errorReason = error
                        )
                    },
                    entrySource = "QA"
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            qaButtons.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { option ->
                        val selected = uiState.qaOverride == option
                        Surface(
                            onClick = { miniAlmaViewModel.setQaOverride(option) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) BuroAmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, if (selected) BuroAmber else BuroCardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qa_alma_${option.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) BuroAmber else BuroIvory,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isQaOverrideActive) {
            OutlinedButton(
                onClick = { miniAlmaViewModel.clearQaOverride() },
                border = BorderStroke(1.dp, BuroAmber.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("qa_alma_reset")
            ) {
                Text(
                    text = "Volver al estado real",
                    color = BuroAmber,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
