package com.rafaaudio.dspglobalout.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.TestSignalMode
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.MasterMeters
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob
import com.rafaaudio.dspglobalout.ui.components.StudioCard
import com.rafaaudio.dspglobalout.ui.theme.StudioAmber
import com.rafaaudio.dspglobalout.ui.theme.StudioBg
import com.rafaaudio.dspglobalout.ui.theme.StudioBorderStrong
import com.rafaaudio.dspglobalout.ui.theme.StudioCoral
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioTextPrimary
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary
import com.rafaaudio.dspglobalout.ui.theme.StudioViolet

@Composable
fun MixerScreen(
    state: DspUiState,
    viewModel: DspViewModel,
    isWideLayout: Boolean
) {
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadAndPlayAudioUri(uri)
        }
    }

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

        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AudioSourceCard(state, viewModel, onPickFile = { filePicker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f))
                MasterBusCard(state, viewModel, modifier = Modifier.weight(1f))
            }
        } else {
            AudioSourceCard(state, viewModel, onPickFile = { filePicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth())
            MasterBusCard(state, viewModel, modifier = Modifier.fillMaxWidth())
        }

        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "MASTER COLOR & DYNAMICS QUICK RACK",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "IMAGER",
                    value = state.imager.width,
                    valueRange = 0f..2f,
                    defaultValue = 1.0f,
                    accentColor = StudioCyan,
                    valueText = "${(state.imager.width * 100).toInt()}%",
                    onValueChange = { v -> viewModel.updateImager { it.copy(width = v) } }
                )
                RotaryKnob(
                    label = "TUBE DRV",
                    value = state.tube.drive,
                    valueRange = 0f..1f,
                    defaultValue = 0.25f,
                    accentColor = StudioAmber,
                    valueText = "${(state.tube.drive * 100).toInt()}%",
                    onValueChange = { v -> viewModel.updateTube { it.copy(drive = v) } }
                )
                RotaryKnob(
                    label = "TUBE MIX",
                    value = state.tube.mix,
                    valueRange = 0f..1f,
                    defaultValue = 0.35f,
                    accentColor = StudioAmber,
                    valueText = "${(state.tube.mix * 100).toInt()}%",
                    onValueChange = { v -> viewModel.updateTube { it.copy(mix = v) } }
                )
                RotaryKnob(
                    label = "CEILING",
                    value = state.limiter.ceilingDb,
                    valueRange = -12f..0f,
                    defaultValue = -0.5f,
                    accentColor = StudioCoral,
                    valueText = String.format(java.util.Locale.US, "%.1fdB", state.limiter.ceilingDb),
                    onValueChange = { v -> viewModel.updateLimiter { it.copy(ceilingDb = v) } }
                )
            }
        }
    }
}

@Composable
private fun AudioSourceCard(
    state: DspUiState,
    viewModel: DspViewModel,
    onPickFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SUMBER AUDIO & UJI", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
            Text(
                text = if (state.testSignalEnabled) "SIGNAL ON" else if (state.isPlayingFile) "PLAYING" else "IDLE",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.testSignalEnabled || state.isPlayingFile) StudioEmerald else StudioTextSecondary
            )
        }
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPickFile,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioCyan)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = state.loadedFileName ?: "Import .WAV Lokal",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.isPlayingFile) {
                Button(
                    onClick = { viewModel.stopLocalTrack() },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCoral, contentColor = StudioTextPrimary)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Generator Sinyal Audition", style = MaterialTheme.typography.bodyMedium, color = StudioTextPrimary)
        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TestSignalMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.testSignalMode == mode,
                    onClick = { viewModel.setTestSignalMode(mode) },
                    label = { Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StudioCyan.copy(alpha = 0.2f),
                        selectedLabelColor = StudioCyan
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { viewModel.toggleTestSignal() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.testSignalEnabled) StudioAmber else StudioEmerald,
                    contentColor = StudioBg
                )
            ) {
                Icon(
                    if (state.testSignalEnabled) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(4.dp))
                Text(if (state.testSignalEnabled) "Stop Uji" else "Uji Audio", fontWeight = FontWeight.Bold)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = String.format(java.util.Locale.US, "Level Uji: %.1f dBFS", state.testSignalLevelDb),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextSecondary
                )
                Slider(
                    value = state.testSignalLevelDb,
                    onValueChange = { viewModel.setTestSignalLevel(it) },
                    valueRange = -48f..0f,
                    colors = SliderDefaults.colors(thumbColor = StudioEmerald, activeTrackColor = StudioEmerald)
                )
            }
        }
    }
}

@Composable
private fun MasterBusCard(
    state: DspUiState,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = StudioViolet)
                Spacer(Modifier.width(6.dp))
                Text("MASTER STEREO BUS", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
            }
            OutlinedButton(
                onClick = { viewModel.toggleMasterMute() },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (state.masterMuted) StudioCoral else StudioTextPrimary
                )
            ) {
                Icon(
                    if (state.masterMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = null
                )
                Spacer(Modifier.width(4.dp))
                Text(if (state.masterMuted) "MUTED" else "ACTIVE")
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "IN GAIN",
                value = state.inputGainDb,
                valueRange = -24f..24f,
                defaultValue = 0f,
                accentColor = StudioViolet,
                valueText = String.format(java.util.Locale.US, "%+.1fdB", state.inputGainDb),
                onValueChange = { viewModel.setInputGain(it) }
            )
            RotaryKnob(
                label = "BALANCE",
                value = state.masterBalance,
                valueRange = -1f..1f,
                defaultValue = 0f,
                accentColor = StudioCyan,
                valueText = when {
                    state.masterBalance < -0.05f -> "L ${(-state.masterBalance * 100).toInt()}"
                    state.masterBalance > 0.05f -> "R ${(state.masterBalance * 100).toInt()}"
                    else -> "C"
                },
                onValueChange = { viewModel.setMasterBalance(it) }
            )
            RotaryKnob(
                label = "MASTER",
                value = state.outputGainDb,
                valueRange = -48f..12f,
                defaultValue = 0f,
                accentColor = StudioEmerald,
                valueText = String.format(java.util.Locale.US, "%+.1fdB", state.outputGainDb),
                onValueChange = { viewModel.setOutputGain(it) }
            )
        }

        Spacer(Modifier.height(8.dp))
        Slider(
            value = state.outputGainDb,
            onValueChange = { viewModel.setOutputGain(it) },
            valueRange = -48f..12f,
            colors = SliderDefaults.colors(
                thumbColor = StudioEmerald,
                activeTrackColor = StudioEmerald,
                inactiveTrackColor = StudioBorderStrong
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("-48 dB", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
            Text("0 dB", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
            Text("+12 dB", style = MaterialTheme.typography.labelSmall, color = StudioCoral)
        }
    }
}
