package com.rafaaudio.dspglobalout.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.DspUiState
import com.rafaaudio.dspglobalout.ui.DspViewModel
import com.rafaaudio.dspglobalout.ui.components.StudioCard
import com.rafaaudio.dspglobalout.ui.theme.StudioBg
import com.rafaaudio.dspglobalout.ui.theme.StudioBorder
import com.rafaaudio.dspglobalout.ui.theme.StudioCoral
import com.rafaaudio.dspglobalout.ui.theme.StudioCyan
import com.rafaaudio.dspglobalout.ui.theme.StudioEmerald
import com.rafaaudio.dspglobalout.ui.theme.StudioTextPrimary
import com.rafaaudio.dspglobalout.ui.theme.StudioTextSecondary

@Composable
fun PresetsScreen(
    state: DspUiState,
    viewModel: DspViewModel
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var showAutoEqDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var autoEqText by remember {
        mutableStateOf(
            "Filter 1: ON LSC Fc 65 Hz Gain 3.0 dB Q 0.71\n" +
                "Filter 2: ON PK Fc 250 Hz Gain -2.0 dB Q 1.2\n" +
                "Filter 3: ON PK Fc 1000 Hz Gain 0.5 dB Q 1.0\n" +
                "Filter 4: ON PK Fc 3600 Hz Gain 2.5 dB Q 1.3\n" +
                "Filter 5: ON HSC Fc 11000 Hz Gain 2.0 dB Q 0.71"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StudioCard(modifier = Modifier.fillMaxWidth()) {
            Text("MANAJEMEN PRESET RAFA AUDIO", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioBg)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Simpan Preset")
                }
                OutlinedButton(
                    onClick = { showAutoEqDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioEmerald)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Import AutoEQ")
                }
            }
        }

        state.presets.forEach { preset ->
            val isActive = preset.id == state.activePresetId
            StudioCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.applyPreset(preset) },
                borderColor = if (isActive) StudioCyan else StudioBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isActive) StudioCyan else StudioTextPrimary
                        )
                        Text(
                            text = "${preset.category} • ${if (preset.isFactory) "Factory RAFA" else "Custom User"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioTextSecondary
                        )
                    }
                    if (isActive) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = StudioEmerald)
                    }
                    if (!preset.isFactory) {
                        IconButton(onClick = { viewModel.deleteUserPreset(preset.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = StudioCoral)
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Simpan Preset Baru") },
            text = {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    label = { Text("Nama Preset") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCurrentAsPreset(newPresetName)
                    newPresetName = ""
                    showSaveDialog = false
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showAutoEqDialog) {
        AlertDialog(
            onDismissRequest = { showAutoEqDialog = false },
            title = { Text("Import Profil AutoEQ") },
            text = {
                OutlinedTextField(
                    value = autoEqText,
                    onValueChange = { autoEqText = it },
                    label = { Text("Tempel teks EqualizerAPO") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importAutoEqText(autoEqText)
                    showAutoEqDialog = false
                }) {
                    Text("Terapkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoEqDialog = false }) { Text("Tutup") }
            }
        )
    }
}
