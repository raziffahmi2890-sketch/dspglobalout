package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.CompressorBand
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.DynamicsCurve
import com.rafaaudio.dspglobalout.ui.components.MasterMeters
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob
import com.rafaaudio.dspglobalout.ui.components.StudioCard
import com.rafaaudio.dspglobalout.ui.theme.StudioCoral
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary

@Composable
fun DynamicsScreen(
    state: DspUiState,
    viewModel: DspViewModel,
    isWideLayout: Boolean
) {
    val activeCompBand = state.compBands.getOrElse(state.selectedCompBand) { state.compBands.first() }
    val currentGrDb = state.meters.compGrDb.getOrElse(activeCompBand.index) { 0f }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioCard(modifier = Modifier.fillMaxWidth()) {
            MasterMeters(meters = state.meters, compact = true)
        }

        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("4-BAND MULTIBAND DYNAMICS", style = MaterialTheme.typography.titleMedium)
                    Text("LR4 Crossover Compressor", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                }
                Switch(
                    checked = state.compBands.any { it.enabled },
                    onCheckedChange = { on ->
                        state.compBands.forEach { b ->
                            viewModel.updateCompBand(b.index) { it.copy(enabled = on) }
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = StudioEmerald)
                )
            }

            Spacer(Modifier.height(10.dp))
            DynamicsCurve(band = activeCompBand, grDb = currentGrDb, modifier = Modifier.fillMaxWidth().height(160.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.compBands.forEach { band ->
                FilterChip(
                    selected = state.selectedCompBand == band.index,
                    onClick = { viewModel.selectCompBand(band.index) },
                    label = { Text("${band.name}\n${band.rangeLabel}", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioCyan.copy(alpha = 0.2f),
                        selectedLabelColor = StudioCyan
                    )
                )
            }
        }

        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SelectedCompBandCard(activeCompBand, viewModel, modifier = Modifier.weight(1f))
                SecondaryModulesCard(state, viewModel, modifier = Modifier.weight(1f))
            }
        } else {
            SelectedCompBandCard(activeCompBand, viewModel, modifier = Modifier.fillMaxWidth())
            SecondaryModulesCard(state, viewModel, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SelectedCompBandCard(
    band: CompressorBand,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BAND ${band.index + 1} • ${band.name} (${band.rangeLabel})",
                style = MaterialTheme.typography.titleMedium,
                color = StudioCyan
            )
            Switch(
                checked = band.enabled,
                onCheckedChange = { on -> viewModel.updateCompBand(band.index) { it.copy(enabled = on) } },
                colors = SwitchDefaults.colors(checkedThumbColor = StudioEmerald)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "THRESHOLD",
                value = band.thresholdDb,
                valueRange = -40f..0f,
                defaultValue = -18f,
                accentColor = StudioCyan,
                valueText = String.format(java.util.Locale.US, "%.1fdB", band.thresholdDb),
                onValueChange = { v -> viewModel.updateCompBand(band.index) { it.copy(thresholdDb = v) } }
            )
            RotaryKnob(
                label = "RATIO",
                value = band.ratio,
                valueRange = 1f..20f,
                defaultValue = 3f,
                accentColor = StudioCyan,
                valueText = String.format(java.util.Locale.US, "%.1f:1", band.ratio),
                onValueChange = { v -> viewModel.updateCompBand(band.index) { it.copy(ratio = v) } }
            )
            RotaryKnob(
                label = "MAKEUP",
                value = band.makeupDb,
                valueRange = 0f..24f,
                defaultValue = 0f,
                accentColor = StudioEmerald,
                valueText = String.format(java.util.Locale.US, "%+.1fdB", band.makeupDb),
                onValueChange = { v -> viewModel.updateCompBand(band.index) { it.copy(makeupDb = v) } }
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "ATTACK",
                value = band.attackMs,
                valueRange = 1f..100f,
                defaultValue = 12f,
                accentColor = StudioCyan,
                valueText = "${band.attackMs.toInt()}ms",
                onValueChange = { v -> viewModel.updateCompBand(band.index) { it.copy(attackMs = v) } }
            )
            RotaryKnob(
                label = "RELEASE",
                value = band.releaseMs,
                valueRange = 10f..1500f,
                defaultValue = 120f,
                accentColor = StudioCyan,
                valueText = "${band.releaseMs.toInt()}ms",
                onValueChange = { v -> viewModel.updateCompBand(band.index) { it.copy(releaseMs = v) } }
            )
            RotaryKnob(
                label = "KNEE",
                value = band.kneeDb,
                valueRange = 0f..12f,
                defaultValue = 4f,
                accentColor = StudioCyan,
                valueText = String.format(java.util.Locale.US, "%.1fdB", band.kneeDb),
                onValueChange = { v -> viewModel.updateCompBand(band.index) { it.copy(kneeDb = v) } }
            )
        }
    }
}

@Composable
private fun SecondaryModulesCard(
    state: DspUiState,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("STEREO IMAGER", style = MaterialTheme.typography.titleMedium, color = StudioCyan)
                Switch(
                    checked = state.imager.enabled,
                    onCheckedChange = { on -> viewModel.updateImager { it.copy(enabled = on) } }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                RotaryKnob(
                    label = "WIDTH",
                    value = state.imager.width,
                    valueRange = 0f..2f,
                    defaultValue = 1.15f,
                    accentColor = StudioCyan,
                    valueText = "${(state.imager.width * 100).toInt()}%",
                    onValueChange = { v -> viewModel.updateImager { it.copy(width = v) } }
                )
                RotaryKnob(
                    label = "MONO BASS",
                    value = state.imager.monoBassHz,
                    valueRange = 40f..300f,
                    defaultValue = 120f,
                    accentColor = StudioEmerald,
                    valueText = "${state.imager.monoBassHz.toInt()}Hz",
                    onValueChange = { v -> viewModel.updateImager { it.copy(monoBassHz = v) } }
                )
            }
        }

        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PEAK LIMITER", style = MaterialTheme.typography.titleMedium, color = StudioCoral)
                Switch(
                    checked = state.limiter.enabled,
                    onCheckedChange = { on -> viewModel.updateLimiter { it.copy(enabled = on) } }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotaryKnob(
                    label = "CEILING",
                    value = state.limiter.ceilingDb,
                    valueRange = -12f..0f,
                    defaultValue = -0.5f,
                    accentColor = StudioCoral,
                    valueText = String.format(java.util.Locale.US, "%.1fdB", state.limiter.ceilingDb),
                    onValueChange = { v -> viewModel.updateLimiter { it.copy(ceilingDb = v) } }
                )
                RotaryKnob(
                    label = "RELEASE",
                    value = state.limiter.releaseMs,
                    valueRange = 10f..800f,
                    defaultValue = 80f,
                    accentColor = StudioCyan,
                    valueText = "${state.limiter.releaseMs.toInt()}ms",
                    onValueChange = { v -> viewModel.updateLimiter { it.copy(releaseMs = v) } }
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Switch(
                        checked = state.limiter.softClip,
                        onCheckedChange = { on -> viewModel.updateLimiter { it.copy(softClip = on) } }
                    )
                    Text("SOFT CLIP", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                }
            }
        }
    }
}
