package com.rizmusic.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import com.rizmusic.app.ui.theme.Riz

/** Dialog "Tambah ke playlist": pilih playlist yang ada atau buat baru. */
@Composable
fun PlaylistDialog(
    playlists: Map<String, List<String>>,
    songPath: String,
    onAdd: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Tambah ke playlist", color = Riz.Text) },
        text = {
            Column {
                if (playlists.isNotEmpty()) {
                    LazyColumn(Modifier.fillMaxWidth().height(160.dp)) {
                        items(playlists.keys.toList()) { name ->
                            val already = songPath in playlists[name].orEmpty()
                            TextButton(
                                onClick = { onAdd(name) },
                                enabled = !already,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (already) "$name  ·  sudah ada" else name,
                                    color = if (already) Riz.TextDim else Riz.Text,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nama playlist baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(newName) },
                enabled = newName.isNotBlank()
            ) { Text("Buat & tambahkan", color = if (newName.isNotBlank()) Riz.Accent else Riz.TextDim) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = Riz.TextDim) }
        }
    )
}

/** Dialog sleep timer. */
@Composable
fun SleepTimerDialog(
    active: Boolean,
    onPick: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Sleep timer", color = Riz.Text) },
        text = {
            Column {
                Text(
                    "Musik berhenti otomatis setelah:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Riz.TextDim
                )
                Spacer(Modifier.height(8.dp))
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    TextButton(onClick = { onPick(minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text("$minutes menit", color = Riz.Text, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            if (active) {
                TextButton(onClick = onCancelTimer) { Text("Matikan timer", color = Riz.Accent) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup", color = Riz.TextDim) }
        }
    )
}
