package com.rafaaudio.dspglobalout.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaaudio.dspglobalout.data.ReleaseNotes

@Composable
fun ReleaseNotesDialog(
    releaseNotes: ReleaseNotes?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpenRelease: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                releaseNotes?.let { "Yang Baru — ${it.title}" } ?: "Yang Baru",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            when {
                isLoading && releaseNotes == null -> CircularProgressIndicator()
                error != null && releaseNotes == null -> Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Catatan rilis tidak dapat dimuat: $error")
                    TextButton(onClick = onRetry) { Text("Coba lagi") }
                }
                releaseNotes == null -> Text("Belum ada rilis yang dipublikasikan.")
                releaseNotes.body.isBlank() -> Text("Belum ada catatan untuk rilis ini.")
                else -> Text(
                    text = releaseNotes.body,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        },
        confirmButton = {
            if (releaseNotes != null) {
                TextButton(onClick = onOpenRelease) { Text("Lihat rilis") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
