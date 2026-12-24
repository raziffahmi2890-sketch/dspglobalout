package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.MasterMeters
import com.rafaaudio.dspglobalout.ui.components.StudioCard
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary

@Composable
fun MixerScreen(
    state: DspUiState,
    viewModel: DspViewModel,
    isWideLayout: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(modifier = Modifier.fillMaxWidth()) {
            MasterMeters(meters = state.meters)
        }

        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "STATUS MASTER OUTPUT",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Pemrosesan DSP berjalan real-time melalui Google Oboe. (viewModel: ${viewModel != null})",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
        }
    }
}
