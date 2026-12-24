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
    onMoveModule: (String, Int) -> Unit,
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
        Text(
            text = "Atur urutan modul dengan tombol panah dan aktif/nonaktifkan modul dengan mengetuknya. Urutan ini mengatur tampilan routing; hanya Dynamic EQ yang diterapkan ke track impor jika didukung perangkat. Aplikasi tidak menangkap audio dari aplikasi lain.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AudioRoutingFlow(
            routingOrder = uiState.routingOrder,
            moduleStates = moduleStates,
            onToggleModule = onToggleModule,
            onMoveModule = onMoveModule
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
                    text = "Audio Source & Output",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Imported local tracks are played by Android. The native Oboe output stream has no audio input, and system-wide audio capture is not enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
