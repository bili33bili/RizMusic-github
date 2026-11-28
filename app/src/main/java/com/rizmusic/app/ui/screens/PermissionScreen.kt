package com.rizmusic.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rizmusic.app.ui.theme.Riz

/** Layar izin awal: akses file (wajib) dan notifikasi (kontrol media). */
@Composable
fun PermissionScreen(
    needsAllFilesAccess: Boolean,
    onRequestBasic: () -> Unit,
    onRequestAllFiles: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Riz.Bg)
            .statusBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Text("RizMusic butuh akses", style = MaterialTheme.typography.titleLarge, color = Riz.Text)
        Spacer(Modifier.height(12.dp))
        Text(
            "Lagu dibaca dari folder Music/RizMusic, termasuk file yang diunduh lewat Termux. " +
                "Karena file itu bukan milik aplikasi ini, Android meminta izin akses file. " +
                "Tidak ada data yang dikirim ke internet.",
            style = MaterialTheme.typography.bodyLarge,
            color = Riz.TextDim
        )
        Spacer(Modifier.height(28.dp))

        Button(
            onClick = onRequestBasic,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Riz.Accent, contentColor = Riz.OnAccent),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Izinkan audio & notifikasi") }

        if (needsAllFilesAccess) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRequestAllFiles,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Buka pengaturan akses semua file", color = Riz.Text) }
            Spacer(Modifier.height(8.dp))
            Text(
                "Nyalakan saklar \"Izinkan akses untuk mengelola semua file\", lalu kembali ke aplikasi.",
                style = MaterialTheme.typography.bodySmall,
                color = Riz.TextDim
            )
        }
    }
}
