package com.rizmusic.app.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.rizmusic.app.service.EqualizerManager
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.AppDialog
import com.rizmusic.app.viewmodel.PlayerViewModel

@Composable
fun SettingsScreen(vm: PlayerViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current

    // Folder picker (SAF). Hasilnya diubah menjadi path file biasa.
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val path = treeUriToPath(uri)
            if (path != null) vm.updateMusicFolder(path)
            else Toast.makeText(context, "Folder tidak didukung", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = Riz.Text)
            }
            Text("Pengaturan", style = MaterialTheme.typography.titleLarge, color = Riz.Text)
        }

        // ---------------- Pemutaran ----------------
        SectionTitle("Pemutaran")
        SwitchRow("Acak (shuffle) saat start", "Antrean baru dimulai dalam urutan acak", vm.shuffleDefault, vm::updateShuffleDefault)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("Ulangi (repeat) bawaan", style = MaterialTheme.typography.bodyLarge, color = Riz.Text)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Mati" to Player.REPEAT_MODE_OFF,
                    "Satu lagu" to Player.REPEAT_MODE_ONE,
                    "Semua" to Player.REPEAT_MODE_ALL
                ).forEach { (label, mode) ->
                    FilterChip(
                        selected = vm.repeatDefault == mode,
                        onClick = { vm.updateRepeatDefault(mode) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Riz.Bg,
                            labelColor = Riz.TextDim,
                            selectedContainerColor = Riz.AccentSoft,
                            selectedLabelColor = Riz.AccentText
                        )
                    )
                }
            }
        }
        SwitchRow("Lanjutkan otomatis", "Siapkan lagu terakhir pada posisi terakhir saat app dibuka", vm.autoResume, vm::updateAutoResume)
        SwitchRow("Video latar (MP4)", "Putar MP4 pasangan lagu di layar Sedang Diputar, bukan cover diam", vm.showVideo, vm::updateShowVideo)
        Divider()

        // ---------------- Perpustakaan ----------------
        SectionTitle("Perpustakaan")
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("Folder musik", style = MaterialTheme.typography.bodyLarge, color = Riz.Text)
            Text(vm.musicFolder, style = MaterialTheme.typography.bodySmall, color = Riz.TextDim)
            Row {
                TextButton(onClick = { folderPicker.launch(null) }) { Text("Ganti folder", color = Riz.Accent) }
                TextButton(onClick = {
                    vm.updateMusicFolder(com.rizmusic.app.data.SettingsStore.defaultFolder())
                }) { Text("Pakai bawaan", color = Riz.TextDim) }
            }
        }
        SwitchRow("Sembunyikan dari galeri", "Buat file .nomedia di folder musik", vm.hideFromGallery, vm::updateHideFromGallery)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::rescan) {
                Text(if (vm.isScanning) "Memindai…" else "Pindai ulang pustaka", color = Riz.Accent)
            }
            Spacer(Modifier.width(4.dp))
            Text("${vm.songs.size} lagu", style = MaterialTheme.typography.bodySmall, color = Riz.TextDim)
        }
        Divider()

        // ---------------- Equalizer ----------------
        SectionTitle("Equalizer")
        EqualizerSection()
        Divider()

        // ---------------- Termux & AI ----------------
        SectionTitle("Termux & AI")
        ActionRow(
            "Install lagu",
            "Unduh MP3 + MP4 dari URL lewat Termux, langsung dari app"
        ) { vm.openDialog(AppDialog.Install) }
        ActionRow(
            "Siapkan Termux",
            if (vm.termuxReady) "Sudah siap. Ketuk untuk memasang ulang atau memeriksa izin"
            else "Pasang paket & beri izin (sekali saja)"
        ) { vm.openDialog(AppDialog.Setup) }
        ActionRow("Lihat log", "Log error script Termux (perintah di Termux: rizmusic log)") {
            vm.openDialog(AppDialog.Log)
        }
        ActionRow(
            "Pengaturan AI",
            "Semua provider: OpenAI & kompatibel, Claude, Gemini, Ollama (${vm.aiProvider})" +
                if (vm.hasAiKey) " · key tersimpan" else " · key belum diisi"
        ) { vm.openDialog(AppDialog.AiConfig) }
        ActionRow("Diagnosa AI", "AI menjelaskan letak error dari log (tidak mengubah apa pun)") {
            vm.diagnoseWithAi()
        }
        SwitchRow(
            "Mode mandiri",
            "Unduhan gagal: AI memperbaiki (lewat guardrail) lalu mencoba ulang sekali",
            vm.aiAuto,
            vm::updateAiAuto
        )
        ActionRow("Perbaiki dengan AI", "AI memperbaiki script Termux dari log error, dengan guardrail") {
            vm.openDialog(AppDialog.ConfirmRepair)
        }
        ActionRow("Kembalikan ke normal", "Pulihkan script Termux ke versi asli bawaan app") {
            vm.openDialog(AppDialog.ConfirmRestore)
        }
        Divider()

        // ---------------- Database online ----------------
        SectionTitle("Database online")
        ActionRow(
            "Atur database online",
            if (vm.dbType.isEmpty()) "Nonaktif. REST, Supabase, atau Firebase"
            else "Aktif: ${vm.dbType} · ${vm.dbUrl}"
        ) { vm.openDialog(AppDialog.DbConfig) }
        ActionRow("Kirim ke database online", "Playlist & hitungan putar dari perangkat ini") { vm.syncPush() }
        ActionRow("Ambil dari database online", "Gabungkan playlist & hitungan putar dari online") { vm.syncPull() }
        Divider()

        // ---------------- Keamanan ----------------
        SectionTitle("Keamanan & Privasi")
        ActionRow("Kebijakan keamanan & privasi", "Izin yang dipakai, data yang tidak dikirim, cara kerja AI") {
            vm.openDialog(AppDialog.Security)
        }
        Divider()

        // ---------------- Tentang ----------------
        SectionTitle("Tentang")
        val version = remember(context) {
            try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
            } catch (_: Exception) {
                "1.0"
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("RizMusic $version", style = MaterialTheme.typography.bodyLarge, color = Riz.Text)
            Text(
                "Pemutar musik offline. Unduh lagu langsung dari app lewat Termux (yt-dlp); " +
                    "lagu baru terdeteksi otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = Riz.TextDim
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun EqualizerSection() {
    val available by EqualizerManager.available.collectAsState()
    val enabled by EqualizerManager.enabled.collectAsState()
    val levels by EqualizerManager.levels.collectAsState()

    if (!available) {
        Text(
            "Equalizer aktif setelah lagu pertama diputar.",
            style = MaterialTheme.typography.bodySmall,
            color = Riz.TextDim,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
        return
    }

    SwitchRow("Aktifkan equalizer", null, enabled, EqualizerManager::setEnabled)
    levels.forEachIndexed { band, level ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                EqualizerManager.freqLabel(band),
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) Riz.Text else Riz.TextDim,
                modifier = Modifier.width(64.dp)
            )
            Slider(
                value = level.toFloat(),
                onValueChange = { EqualizerManager.setBandLevel(band, it.toInt()) },
                valueRange = EqualizerManager.minLevel.toFloat()..EqualizerManager.maxLevel.toFloat(),
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = Riz.Accent,
                    activeTrackColor = Riz.Accent,
                    inactiveTrackColor = Riz.Outline
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                "%+d dB".format(level / 100),
                style = MaterialTheme.typography.bodySmall,
                color = Riz.TextDim,
                modifier = Modifier.width(52.dp)
            )
        }
    }
    TextButton(onClick = EqualizerManager::reset, modifier = Modifier.padding(start = 12.dp)) {
        Text("Reset ke datar", color = Riz.TextDim)
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = Riz.Text)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Riz.TextDim)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Riz.Accent,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
private fun Divider() {
    HorizontalDivider(color = Riz.Outline, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Riz.Text)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Riz.TextDim)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Riz.OnAccent,
                checkedTrackColor = Riz.Accent,
                uncheckedThumbColor = Riz.TextDim,
                uncheckedTrackColor = Riz.SurfaceHigh,
                uncheckedBorderColor = Riz.Outline
            )
        )
    }
}

/** content://...tree/primary:Music/Foo  ->  /storage/emulated/0/Music/Foo */
private fun treeUriToPath(uri: Uri): String? {
    return try {
        val docId = DocumentsContract.getTreeDocumentId(uri)
        val parts = docId.split(":", limit = 2)
        val sub = parts.getOrElse(1) { "" }
        val base = if (parts[0].equals("primary", ignoreCase = true)) {
            "/storage/emulated/0"
        } else {
            "/storage/${parts[0]}"
        }
        if (sub.isEmpty()) base else "$base/$sub"
    } catch (_: Exception) {
        null
    }
}
