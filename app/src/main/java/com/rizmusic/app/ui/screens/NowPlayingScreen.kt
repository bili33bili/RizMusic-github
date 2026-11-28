package com.rizmusic.app.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.media3.common.Player
import com.rizmusic.app.data.PlaybackBus
import com.rizmusic.app.data.Song
import com.rizmusic.app.data.formatDuration
import com.rizmusic.app.ui.components.CoverArt
import com.rizmusic.app.ui.components.PlaylistDialog
import com.rizmusic.app.ui.components.SleepTimerDialog
import com.rizmusic.app.ui.components.VideoBackdrop
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingScreen(vm: PlayerViewModel, onClose: () -> Unit) {
    val song = vm.currentSong
    val context = LocalContext.current

    // Jika antrean kosong (mis. service berhenti), tutup layar ini
    LaunchedEffect(song == null) { if (song == null) onClose() }

    var offsetY by remember { mutableFloatStateOf(0f) }
    var showPlaylist by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }

    val sleepEnd by PlaybackBus.sleepEndsAtMs.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepEnd) {
        while (sleepEnd != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .offset { IntOffset(0, offsetY.roundToInt()) }
            .background(Riz.Bg)
            // Geser ke bawah untuk menutup (minimize)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { if (offsetY > 260f) onClose() else offsetY = 0f },
                    onDragCancel = { offsetY = 0f }
                ) { _, dragAmount -> offsetY = (offsetY + dragAmount).coerceAtLeast(0f) }
            }
    ) {
        // Latar: cover yang di-blur (API 31+; di bawahnya tetap lembut karena resolusi kecil)
        CoverArt(song, Modifier.fillMaxSize().blur(60.dp), sizePx = 200, corner = 0.dp)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xB30B0B0C), Color(0xF20B0B0C)))
            )
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            // ---- Bar atas ----
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Perkecil", tint = Riz.Text, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("SEDANG DIPUTAR", style = MaterialTheme.typography.labelSmall, color = Riz.TextDim)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(48.dp))
            }

            // ---- Cover besar ----
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(24.dp, RoundedCornerShape(10.dp))
                ) {
                    CoverArt(song, Modifier.fillMaxSize(), sizePx = 900, corner = 10.dp)
                    // Jika lagu punya MP4 pasangan: putar videonya (tanpa suara) di atas cover
                    val video = if (vm.showVideo) song?.videoPath else null
                    if (video != null) {
                        key(video) {
                            VideoBackdrop(
                                videoPath = video,
                                isPlaying = vm.isPlaying,
                                positionProvider = { vm.positionMs },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // ---- Judul & artis (berjalan bila panjang) ----
            Text(
                song?.title.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                color = Riz.Text,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().basicMarquee()
            )
            Text(
                listOfNotNull(song?.artist, song?.album).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = Riz.TextDim,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().basicMarquee()
            )

            // ---- Seek bar + waktu realtime ----
            val duration = vm.durationMs.coerceAtLeast(1L).toFloat()
            val shown = (if (seeking) seekValue else vm.positionMs.toFloat()).coerceIn(0f, duration)
            Slider(
                value = shown,
                onValueChange = {
                    seeking = true
                    seekValue = it
                },
                onValueChangeFinished = {
                    vm.seekTo(seekValue.toLong())
                    seeking = false
                },
                valueRange = 0f..duration,
                colors = sliderColors(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(formatDuration(shown.toLong()), style = MaterialTheme.typography.bodySmall, color = Riz.TextDim)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(vm.durationMs), style = MaterialTheme.typography.bodySmall, color = Riz.TextDim)
            }

            // ---- Kontrol utama ----
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = vm::toggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle, "Acak",
                        tint = if (vm.shuffleOn) Riz.Accent else Riz.TextDim
                    )
                }
                IconButton(onClick = vm::previous, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Sebelumnya", tint = Riz.Text, modifier = Modifier.size(36.dp))
                }
                IconButton(
                    onClick = vm::togglePlay,
                    modifier = Modifier.size(72.dp).background(Riz.Accent, CircleShape)
                ) {
                    Icon(
                        if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (vm.isPlaying) "Jeda" else "Putar",
                        tint = Riz.OnAccent,
                        modifier = Modifier.size(40.dp)
                    )
                }
                IconButton(onClick = vm::next, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Berikutnya", tint = Riz.Text, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Ulangi",
                        tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Riz.TextDim else Riz.Accent
                    )
                }
            }

            // ---- Tombol tambahan: playlist, bagikan, sleep timer ----
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showPlaylist = true }) {
                    Icon(Icons.Rounded.PlaylistAdd, "Tambah ke playlist", tint = Riz.Text)
                }
                IconButton(onClick = {
                    vm.withBusy("Menyiapkan berbagi…") { song?.let { shareSong(context, it) } }
                }) {
                    Icon(Icons.Rounded.Share, "Bagikan", tint = Riz.Text)
                }
                Row(
                    Modifier.clickable { showSleep = true }.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Bedtime, "Sleep timer",
                        tint = if (sleepEnd != null) Riz.Accent else Riz.Text
                    )
                    sleepEnd?.let { end ->
                        val minutes = ((end - now).coerceAtLeast(0L) / 60_000L) + 1
                        Spacer(Modifier.width(6.dp))
                        Text("${minutes}m", style = MaterialTheme.typography.labelLarge, color = Riz.Accent)
                    }
                }
            }

            // ---- Volume ----
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.VolumeUp, "Volume", tint = Riz.TextDim)
                Slider(
                    value = vm.volume.toFloat(),
                    onValueChange = { vm.changeVolume(it.roundToInt()) },
                    valueRange = 0f..vm.maxVolume.toFloat(),
                    colors = sliderColors(),
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showPlaylist && song != null) {
        PlaylistDialog(
            playlists = vm.playlists,
            songPath = song.path,
            onAdd = {
                vm.addToPlaylist(it, song.path)
                showPlaylist = false
                Toast.makeText(context, "Ditambahkan ke $it", Toast.LENGTH_SHORT).show()
            },
            onCreate = {
                vm.createPlaylist(it, song.path)
                showPlaylist = false
                Toast.makeText(context, "Playlist \"${it.trim()}\" dibuat", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showPlaylist = false }
        )
    }

    if (showSleep) {
        SleepTimerDialog(
            active = sleepEnd != null,
            onPick = {
                vm.startSleepTimer(it)
                showSleep = false
            },
            onCancelTimer = {
                vm.cancelSleepTimer()
                showSleep = false
            },
            onDismiss = { showSleep = false }
        )
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = Riz.Accent,
    activeTrackColor = Riz.Accent,
    inactiveTrackColor = Riz.Outline
)

/** Bagikan file lagu lewat FileProvider. */
private fun shareSong(context: Context, song: Song) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(song.path))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = if (song.isVideo) "video/*" else "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Bagikan lagu"))
    } catch (e: Exception) {
        Toast.makeText(context, "Tidak bisa membagikan file ini", Toast.LENGTH_SHORT).show()
    }
}
