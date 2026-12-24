package com.rafaaudio.dspglobalout.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.data.LocalTrackMixer
import com.rafaaudio.dspglobalout.data.MixerTrack
import com.rafaaudio.dspglobalout.ui.components.ModuleCard
import com.rafaaudio.dspglobalout.ui.components.RotaryKnob
import kotlinx.coroutines.delay

@Composable
fun MixerScreen(
    uiState: DspUiState,
    onToggleImager: (Boolean) -> Unit,
    onToggleTube: (Boolean) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onUpdateImager: (Float?, Float?, Float?) -> Unit,
    onUpdateTube: (Float?, Float?, Float?, String?) -> Unit,
    onUpdateLimiter: (Float?, Float?) -> Unit,
    onOutputGainChange: (Float) -> Unit,
    onStereoBalanceChange: (Float) -> Unit,
    onToggleOutputMute: (Boolean) -> Unit,
    trackMixer: LocalTrackMixer,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var showTubeTypes by remember { mutableStateOf(false) }
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach(trackMixer::addTrack)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Stereo Mixer & DSP Modules", style = MaterialTheme.typography.titleMedium)
        Text(
            "Dynamic EQ is applied per track when supported by the device. The static EQ, imager, and tube modules do not yet process imported tracks.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Local audio tracks", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Import one or more audio files",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                        Text("Add tracks")
                    }
                }

                trackMixer.errorMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = trackMixer::clearError) { Text("Dismiss") }
                }

                if (trackMixer.tracks.isEmpty()) {
                    Text(
                        "Choose local files to start mixing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    trackMixer.tracks.forEach { track ->
                        MixerTrackCard(track = track, mixer = trackMixer)
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Stereo master bus", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Gain, balance, and mute apply to imported tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onToggleOutputMute(!uiState.isOutputMuted) }) {
                        Icon(
                            imageVector = if (uiState.isOutputMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = if (uiState.isOutputMuted) "Unmute output" else "Mute output",
                            tint = if (uiState.isOutputMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Master", style = MaterialTheme.typography.labelMedium)
                    Text(
                        String.format("%.1f dB", uiState.outputGainDb),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = uiState.outputGainDb,
                    onValueChange = onOutputGainChange,
                    valueRange = -24f..0f,
                    steps = 23
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("L", style = MaterialTheme.typography.labelSmall)
                    Text(
                        when {
                            uiState.stereoBalance < -0.02f -> "Left ${String.format("%.0f", -uiState.stereoBalance * 100)}%"
                            uiState.stereoBalance > 0.02f -> "Right ${String.format("%.0f", uiState.stereoBalance * 100)}%"
                            else -> "Center"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("R", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = uiState.stereoBalance,
                    onValueChange = onStereoBalanceChange,
                    valueRange = -1f..1f
                )
            }
        }

        ModuleCard(
            title = "Stereo Imager & Widener",
            subtitle = "Stereo width and bass width parameters",
            isEnabled = uiState.imager.isEnabled,
            onToggle = onToggleImager
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = uiState.imager.widthPercent,
                    onValueChange = { onUpdateImager(it, null, null); it },
                    valueRange = 0f..200f,
                    label = "Width",
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
                RotaryKnob(
                    value = uiState.imager.bassCrossoverHz,
                    onValueChange = { onUpdateImager(null, it, null); it },
                    valueRange = 50f..300f,
                    label = "X-Over",
                    unit = "Hz",
                    modifier = Modifier.weight(1f)
                )
                RotaryKnob(
                    value = uiState.imager.bassWidthPercent,
                    onValueChange = { onUpdateImager(null, null, it); it },
                    valueRange = 0f..100f,
                    label = "Bass Width",
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ModuleCard(
            title = "Tube Saturation",
            subtitle = "Drive, bias, wet mix, and model selection",
            isEnabled = uiState.tube.isEnabled,
            onToggle = onToggleTube
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = uiState.tube.drive,
                    onValueChange = { onUpdateTube(it, null, null, null); it },
                    valueRange = 0f..100f,
                    label = "Drive",
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
                RotaryKnob(
                    value = uiState.tube.bias,
                    onValueChange = { onUpdateTube(null, it, null, null); it },
                    valueRange = 0f..100f,
                    label = "Bias",
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
                RotaryKnob(
                    value = uiState.tube.mix,
                    onValueChange = { onUpdateTube(null, null, it, null); it },
                    valueRange = 0f..100f,
                    label = "Wet Mix",
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
            }
            Box {
                TextButton(onClick = { showTubeTypes = true }) {
                    Text("Tube type: ${uiState.tube.tubeType}")
                }
                DropdownMenu(
                    expanded = showTubeTypes,
                    onDismissRequest = { showTubeTypes = false }
                ) {
                    listOf("12AX7", "EL34", "Germanium").forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type) },
                            onClick = {
                                showTubeTypes = false
                                onUpdateTube(null, null, null, type)
                            }
                        )
                    }
                }
            }
        }

        ModuleCard(
            title = "Sample Peak Limiter",
            subtitle = "Output ceiling and gain recovery",
            isEnabled = uiState.limiter.isEnabled,
            onToggle = onToggleLimiter
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    value = uiState.limiter.ceilingDb,
                    onValueChange = { onUpdateLimiter(it, null); it },
                    valueRange = -6f..0f,
                    label = "Ceiling",
                    unit = "dB",
                    modifier = Modifier.weight(1f)
                )
                RotaryKnob(
                    value = uiState.limiter.releaseMs,
                    onValueChange = { onUpdateLimiter(null, it); it },
                    valueRange = 5f..500f,
                    label = "Release",
                    unit = "ms",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MixerTrackCard(track: MixerTrack, mixer: LocalTrackMixer) {
    LaunchedEffect(track, track.isPlaying) {
        while (track.isPlaying) {
            mixer.refreshPosition(track)
            delay(200)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(
                        text = track.errorMessage ?: track.dynamicsErrorMessage
                            ?: if (track.isPrepared) "Ready" else "Preparing audio…",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (track.errorMessage != null || track.dynamicsErrorMessage != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { mixer.playOrPause(track) }, enabled = track.isPrepared) {
                    Icon(
                        imageVector = if (track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (track.isPlaying) "Pause track" else "Play track"
                    )
                }
                IconButton(onClick = { mixer.removeTrack(track) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove track")
                }
            }

            Slider(
                value = track.positionMs.toFloat(),
                onValueChange = { mixer.seek(track, it.toInt()) },
                valueRange = 0f..track.durationMs.coerceAtLeast(1).toFloat(),
                enabled = track.isPrepared
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${formatTrackTime(track.positionMs)} / ${formatTrackTime(track.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    FilterChip(
                        selected = track.isMuted,
                        onClick = { mixer.toggleMute(track) },
                        label = { Text("Mute") }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilterChip(
                        selected = track.isSolo,
                        onClick = { mixer.toggleSolo(track) },
                        label = { Text("Solo") }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Level", style = MaterialTheme.typography.labelSmall)
                Text(
                    if (track.gainDb <= -59.5f) "-∞ dB" else String.format("%.1f dB", track.gainDb),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Slider(
                value = track.gainDb,
                onValueChange = { mixer.setTrackGain(track, it) },
                valueRange = -60f..0f
            )

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("L", style = MaterialTheme.typography.labelSmall)
                Text(
                    when {
                        track.pan < -0.02f -> "Pan ${String.format("%.0f", -track.pan * 100)}% L"
                        track.pan > 0.02f -> "Pan ${String.format("%.0f", track.pan * 100)}% R"
                        else -> "Pan center"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("R", style = MaterialTheme.typography.labelSmall)
            }
            Slider(
                value = track.pan,
                onValueChange = { mixer.setTrackPan(track, it) },
                valueRange = -1f..1f
            )
        }
    }
}

private fun formatTrackTime(milliseconds: Int): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
