package com.rizmusic.app.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rizmusic.app.data.TermuxBridge
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.AppDialog
import com.rizmusic.app.viewmodel.DownloadMode
import com.rizmusic.app.viewmodel.JobUi
import com.rizmusic.app.viewmodel.PlayerViewModel

/** Memasang semua dialog Termux/AI/keamanan di satu tempat (dipanggil dari RizMusicRoot). */
@Composable
fun AppDialogHost(vm: PlayerViewModel) {
    when (vm.dialog) {
        AppDialog.None -> Unit
        AppDialog.Install -> InstallSongDialog(vm)
        AppDialog.Setup -> TermuxSetupDialog(vm)
        AppDialog.AiConfig -> AiConfigDialog(vm)
        AppDialog.DbConfig -> DbConfigDialog(vm)
        AppDialog.Log -> LogDialog(vm)
        AppDialog.Security -> SecurityDialog(onClose = vm::closeDialog)
        AppDialog.ConfirmRepair -> ConfirmDialog(
            title = "Perbaiki dengan AI?",
            text = "AI membaca log error dan script helper rizmusic di Termux, lalu mengusulkan perbaikan. " +
                "Usulan hanya diterapkan bila lolos guardrail; cadangan dibuat otomatis dan bisa dikembalikan " +
                "lewat \"Kembalikan ke normal\". Log dan script dikirim ke penyedia AI yang kamu isi.",
            confirmLabel = "Perbaiki",
            onConfirm = vm::repairWithAi,
            onDismiss = vm::closeDialog
        )
        AppDialog.ConfirmRestore -> ConfirmDialog(
            title = "Kembalikan ke normal?",
            text = "Script helper rizmusic di Termux diganti dengan versi asli bawaan aplikasi. " +
                "Perubahan dari AI akan hilang (cadangan tetap tersimpan).",
            confirmLabel = "Kembalikan",
            onConfirm = vm::restoreCli,
            onDismiss = vm::closeDialog
        )
    }
    vm.job?.let { JobDialog(it, onDismiss = vm::dismissJob) }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Riz.SurfaceHigh,
        title = { Text(title, color = Riz.Text) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = Riz.TextDim) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = Riz.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Riz.TextDim) } }
    )
}

// ------------------------------------------------------------------ install lagu

@Composable
private fun InstallSongDialog(vm: PlayerViewModel) {
    var url by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(DownloadMode.Both) }
    val clipboard = LocalClipboardManager.current
    val valid = url.trim().startsWith("http://") || url.trim().startsWith("https://")

    AlertDialog(
        onDismissRequest = vm::closeDialog,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Install lagu", color = Riz.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!vm.termuxReady) {
                    Text(
                        "Termux belum disiapkan. Siapkan sekali saja, setelah itu unduhan jalan otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Riz.AccentText
                    )
                    TextButton(onClick = { vm.openDialog(AppDialog.Setup) }) {
                        Text("Siapkan Termux", color = Riz.Accent)
                    }
                    Spacer(Modifier.height(4.dp))
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL (YouTube, TikTok, dll)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { url = clipboard.getText()?.text.orEmpty() }) {
                    Text("Tempel dari clipboard", color = Riz.Accent)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama lagu (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DownloadMode.values().forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Riz.Bg,
                                labelColor = Riz.TextDim,
                                selectedContainerColor = Riz.AccentSoft,
                                selectedLabelColor = Riz.AccentText
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "MP3 dan MP4 memakai nama sama; MP4 jadi video latar di layar Sedang Diputar. " +
                        "Untuk TikTok dipakai aliran tanpa watermark platform. Logo/watermark yang " +
                        "dipasang pemilik video tidak dihapus atau dipotong.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Riz.TextDim
                )
                if (vm.recentJobs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Riwayat", style = MaterialTheme.typography.labelSmall, color = Riz.Accent)
                    vm.recentJobs.take(4).forEach { j ->
                        val mark = when (j.state) {
                            "done" -> "OK"
                            "error" -> "GAGAL"
                            else -> "..."
                        }
                        Text(
                            "$mark  ${j.name.ifBlank { j.url }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Riz.TextDim,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.startDownload(url, name, mode) }, enabled = valid) {
                Text("Unduh", color = if (valid) Riz.Accent else Riz.TextDim)
            }
        },
        dismissButton = { TextButton(onClick = vm::closeDialog) { Text("Batal", color = Riz.TextDim) } }
    )
}

// ------------------------------------------------------------------ setup Termux

@Composable
private fun TermuxSetupDialog(vm: PlayerViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var installed by remember { mutableStateOf(TermuxBridge.isInstalled(context)) }
    var granted by remember { mutableStateOf(TermuxBridge.hasPermission(context)) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok || TermuxBridge.hasPermission(context)
    }

    AlertDialog(
        onDismissRequest = vm::closeDialog,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Siapkan Termux", color = Riz.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                StepRow(1, "Pasang Termux dari F-Droid (versi Play Store sudah usang)", installed)
                if (!installed) {
                    TextButton(onClick = { uriHandler.openUri(TermuxBridge.FDROID_URL) }) {
                        Text("Buka halaman F-Droid", color = Riz.Accent)
                    }
                }
                StepRow(2, "Izinkan RizMusic menjalankan perintah di Termux", granted)
                if (installed && !granted) {
                    TextButton(onClick = { permLauncher.launch(TermuxBridge.PERMISSION) }) {
                        Text("Beri izin", color = Riz.Accent)
                    }
                }
                StepRow(3, "Buka Termux, tempel perintah ini sekali saja (mengizinkan app lain memberi perintah):", null)
                Text(
                    TermuxBridge.ALLOW_EXTERNAL_CMD,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Riz.Text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .background(Riz.Bg, RoundedCornerShape(6.dp))
                        .padding(8.dp)
                )
                Row {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(TermuxBridge.ALLOW_EXTERNAL_CMD))
                        Toast.makeText(context, "Perintah disalin", Toast.LENGTH_SHORT).show()
                    }) { Text("Salin perintah", color = Riz.Accent) }
                    TextButton(onClick = {
                        val intent = context.packageManager.getLaunchIntentForPackage(TermuxBridge.PACKAGE)
                        if (intent != null) context.startActivity(intent)
                    }, enabled = installed) { Text("Buka Termux", color = if (installed) Riz.Accent else Riz.TextDim) }
                }
                StepRow(4, "Jalankan setup otomatis. Termux terbuka, memasang yt-dlp & ffmpeg (butuh internet, beberapa menit), lalu minta izin penyimpanan: pilih Izinkan.", null)
                TextButton(onClick = { installed = TermuxBridge.isInstalled(context); granted = TermuxBridge.hasPermission(context) }) {
                    Text("Periksa ulang langkah 1-2", color = Riz.TextDim)
                }
            }
        },
        confirmButton = {
            val ready = installed && granted
            TextButton(onClick = vm::setupTermux, enabled = ready) {
                Text("Jalankan setup", color = if (ready) Riz.Accent else Riz.TextDim)
            }
        },
        dismissButton = { TextButton(onClick = vm::closeDialog) { Text("Tutup", color = Riz.TextDim) } }
    )
}

@Composable
private fun StepRow(number: Int, text: String, done: Boolean?) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
        Text(
            "$number.",
            style = MaterialTheme.typography.bodyMedium,
            color = Riz.Accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(22.dp)
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = Riz.Text,
            modifier = Modifier.weight(1f)
        )
        if (done == true) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Riz.Accent, modifier = Modifier.padding(start = 6.dp).size(20.dp))
        }
    }
}

// ------------------------------------------------------------------ AI

private val AI_PROVIDERS = listOf(
    "auto" to "Otomatis",
    "openai" to "OpenAI & kompatibel",
    "anthropic" to "Claude",
    "gemini" to "Gemini",
    "ollama" to "Ollama"
)

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Riz.Bg,
    labelColor = Riz.TextDim,
    selectedContainerColor = Riz.AccentSoft,
    selectedLabelColor = Riz.AccentText
)

@Composable
private fun AiConfigDialog(vm: PlayerViewModel) {
    var key by remember { mutableStateOf("") }
    var base by remember { mutableStateOf(vm.aiBase) }
    var model by remember { mutableStateOf(vm.aiModel) }
    var provider by remember { mutableStateOf(vm.aiProvider) }

    AlertDialog(
        onDismissRequest = vm::closeDialog,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Pengaturan AI", color = Riz.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Dipakai untuk diagnosa dan perbaikan script Termux. Semua penyedia AI bisa dipakai: " +
                        "OpenAI dan yang kompatibel (OpenRouter, Groq, DeepSeek, LM Studio, dll.), Claude, Gemini, " +
                        "atau Ollama lokal. Pilih Otomatis agar dikenali dari Base URL. " +
                        "API key disimpan terenkripsi (Android Keystore) di app dan di Termux (~/.rizmusic/config, izin 600).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Riz.TextDim
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AI_PROVIDERS.forEach { (id, label) ->
                        FilterChip(
                            selected = provider == id,
                            onClick = { provider = id },
                            label = { Text(label) },
                            colors = chipColors()
                        )
                    }
                }
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(if (vm.hasAiKey) "API key (tersimpan, kosongkan = tetap)" else "API key (Ollama: boleh kosong)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = base,
                    onValueChange = { base = it },
                    label = { Text("Base URL (kosong = bawaan provider)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model (kosong = bawaan provider)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Isi model yang masih tersedia di akunmu; nama model bawaan bisa usang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Riz.TextDim
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.saveAiConfig(key.trim(), base.trim(), model.trim(), provider) }) {
                Text("Simpan & kirim ke Termux", color = Riz.Accent)
            }
        },
        dismissButton = { TextButton(onClick = vm::closeDialog) { Text("Batal", color = Riz.TextDim) } }
    )
}

private val DB_TYPES = listOf(
    "" to "Nonaktif",
    "rest" to "REST",
    "supabase" to "Supabase",
    "firebase" to "Firebase"
)

@Composable
private fun DbConfigDialog(vm: PlayerViewModel) {
    var type by remember { mutableStateOf(vm.dbType) }
    var url by remember { mutableStateOf(vm.dbUrl) }
    var key by remember { mutableStateOf("") }
    var table by remember { mutableStateOf(vm.dbTable) }

    AlertDialog(
        onDismissRequest = vm::closeDialog,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Database online", color = Riz.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Menyinkronkan playlist dan hitungan putar antar perangkat. Yang dikirim hanya metadata " +
                        "(judul, artis, album, durasi), playlist, dan hitungan putar; file musik tidak. " +
                        "Pengiriman dilakukan Termux ke alamat milikmu, bukan oleh app (app tidak punya izin internet).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Riz.TextDim
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DB_TYPES.forEach { (id, label) ->
                        FilterChip(
                            selected = type == id,
                            onClick = { type = id },
                            label = { Text(label) },
                            colors = chipColors()
                        )
                    }
                }
                if (type.isNotEmpty()) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = {
                            Text(
                                when (type) {
                                    "supabase" -> "URL proyek (https://xxx.supabase.co)"
                                    "firebase" -> "URL Realtime Database"
                                    else -> "URL endpoint (PUT simpan, GET ambil)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it },
                        label = { Text(if (vm.hasDbKey) "Key (tersimpan, kosongkan = tetap)" else "Key / token (opsional untuk REST)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (type == "supabase") {
                        OutlinedTextField(
                            value = table,
                            onValueChange = { table = it },
                            label = { Text("Nama tabel (kosong = rizmusic_library)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Buat tabel sekali di Supabase (SQL Editor):\ncreate table rizmusic_library(id text primary key, data jsonb);",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = Riz.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Riz.Bg, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            val ok = type.isEmpty() || url.trim().startsWith("http")
            TextButton(onClick = { vm.saveDbConfig(type, url.trim(), key.trim(), table.trim()) }, enabled = ok) {
                Text("Simpan", color = if (ok) Riz.Accent else Riz.TextDim)
            }
        },
        dismissButton = { TextButton(onClick = vm::closeDialog) { Text("Batal", color = Riz.TextDim) } }
    )
}

@Composable
private fun LogDialog(vm: PlayerViewModel) {
    LaunchedEffect(Unit) { vm.loadLog(refresh = false) }
    AlertDialog(
        onDismissRequest = vm::closeDialog,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Log Termux", color = Riz.Text) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(
                    vm.logText.ifBlank { "(log kosong atau belum dibaca)" },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Riz.Text
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.loadLog(refresh = true) }) { Text("Segarkan", color = Riz.Accent) }
        },
        dismissButton = { TextButton(onClick = vm::closeDialog) { Text("Tutup", color = Riz.TextDim) } }
    )
}

// ------------------------------------------------------------------ tugas berjalan

@Composable
private fun JobDialog(job: JobUi, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Riz.SurfaceHigh,
        title = { Text(job.title, color = Riz.Text) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (job.state) {
                        "done" -> Icon(Icons.Rounded.CheckCircle, null, tint = Riz.Accent, modifier = Modifier.size(32.dp))
                        "error" -> Icon(Icons.Rounded.Error, null, tint = Riz.AccentText, modifier = Modifier.size(32.dp))
                        else -> LoadingSpinner(size = 32.dp, strokeWidth = 4.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        job.message.ifBlank { "Memproses…" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Riz.Text,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (job.state == "error") {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Lihat detail di Pengaturan > Termux & AI > Lihat log. Jika script rusak, pakai " +
                            "\"Perbaiki dengan AI\" atau \"Kembalikan ke normal\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = Riz.TextDim
                    )
                }
                if (job.state == "running") {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Proses berjalan di Termux; kamu boleh menutup dialog ini dan memakai app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Riz.TextDim
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (job.state == "running") "Sembunyikan" else "Tutup", color = Riz.Accent)
            }
        }
    )
}

// ------------------------------------------------------------------ keamanan & privasi

@Composable
private fun SecurityDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val text = remember {
        try {
            context.assets.open("kebijakan.md").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "Dokumen kebijakan tidak ditemukan."
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Riz.SurfaceHigh,
        title = { Text("Keamanan & Privasi", color = Riz.Text) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                text.lines().forEach { line ->
                    when {
                        line.startsWith("## ") -> {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                line.removePrefix("## "),
                                style = MaterialTheme.typography.titleMedium,
                                color = Riz.Accent
                            )
                        }
                        line.startsWith("# ") -> Unit
                        line.isBlank() -> Spacer(Modifier.height(4.dp))
                        else -> Text(line, style = MaterialTheme.typography.bodySmall, color = Riz.Text)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Mengerti", color = Riz.Accent) } }
    )
}
