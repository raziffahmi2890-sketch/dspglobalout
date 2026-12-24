package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.components.AudioRoutingFlow

@Composable
fun RoutingScreen(
    uiState: DspUiState,
    onToggleModule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    val moduleStates = mapOf(
        "dynamics" to uiState.dynamics.isEnabled,
        "eq" to uiState.eq.isEnabled,
        "imager" to uiState.imager.isEnabled,
        "tube" to uiState.tube.isEnabled,
        "limiter" to uiState.limiter.isEnabled
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Audio Routing & Processing Chain",
            style = MaterialTheme.typography.titleMedium
        )

        AudioRoutingFlow(
            routingOrder = uiState.routingOrder,
            moduleStates = moduleStates,
            onToggleModule = onToggleModule
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Oversampling & Latency Mode",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Native Oboe engine at 48 kHz with low-latency output.\nOversampling is a processing preference and is currently not implemented by the native engine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
