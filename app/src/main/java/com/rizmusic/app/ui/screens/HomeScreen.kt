package com.rizmusic.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rizmusic.app.ui.components.SongCard
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.AppDialog
import com.rizmusic.app.viewmodel.LibraryFilter
import com.rizmusic.app.viewmodel.PlayerViewModel

@Composable
fun HomeScreen(
    vm: PlayerViewModel,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf<LibraryFilter>(LibraryFilter.All) }

    // Jika playlist yang dipilih dihapus, kembali ke "Semua Lagu"
    LaunchedEffect(vm.playlists, filter) {
        val f = filter
        if (f is LibraryFilter.Playlist && f.name !in vm.playlists) filter = LibraryFilter.All
    }

    val list = remember(filter, vm.songs, vm.playCounts, vm.playlists) { vm.listFor(filter) }

    Column(modifier.fillMaxSize()) {
        // ---- Header ----
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("RizMusic", style = MaterialTheme.typography.titleLarge, color = Riz.Text)
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(7.dp).background(Riz.Accent, CircleShape))
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { vm.openDialog(AppDialog.Install) }) {
                Icon(Icons.Rounded.Download, contentDescription = "Install lagu", tint = Riz.Accent)
            }
            IconButton(onClick = onSearch) {
                Icon(Icons.Rounded.Search, contentDescription = "Cari", tint = Riz.Text)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan", tint = Riz.Text)
            }
        }

        // ---- Chip filter ----
        val chips = buildList {
            add("Semua Lagu" to LibraryFilter.All)
            add("Terbaru" to LibraryFilter.Recent)
            add("Paling Sering Diputar" to LibraryFilter.MostPlayed)
            vm.playlists.keys.forEach { add(it to LibraryFilter.Playlist(it)) }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(chips.size) { i ->
                val (label, value) = chips[i]
                FilterChip(
                    selected = filter == value,
                    onClick = { filter = value },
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

        // Tombol hapus untuk playlist yang sedang dipilih
        (filter as? LibraryFilter.Playlist)?.let { p ->
            TextButton(
                onClick = { vm.deletePlaylist(p.name) },
                modifier = Modifier.padding(start = 12.dp)
            ) { Text("Hapus playlist \"${p.name}\"", color = Riz.TextDim) }
        }

        // ---- Isi ----
        when {
            vm.isScanning && vm.songs.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Riz.Accent)
            }

            list.isEmpty() -> EmptyLibrary(
                filter = filter,
                libraryEmpty = vm.songs.isEmpty(),
                folder = vm.musicFolder,
                onRescan = vm::rescan,
                onInstall = { vm.openDialog(AppDialog.Install) }
            )

            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(list, key = { _, s -> s.path }) { index, song ->
                    SongCard(
                        song = song,
                        isCurrent = vm.currentSong?.path == song.path,
                        isPlaying = vm.isPlaying,
                        onClick = { vm.playQueue(list, index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    filter: LibraryFilter,
    libraryEmpty: Boolean,
    folder: String,
    onRescan: () -> Unit,
    onInstall: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (libraryEmpty) {
            Text("Belum ada lagu", style = MaterialTheme.typography.titleMedium, color = Riz.Text)
            Spacer(Modifier.size(8.dp))
            Text(
                "Taruh file musik di\n$folder/audio\natau unduh langsung dari aplikasi\nlewat tombol Install lagu.",
                style = MaterialTheme.typography.bodyMedium,
                color = Riz.TextDim,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onInstall) { Text("Install lagu", color = Riz.Accent) }
            TextButton(onClick = onRescan) { Text("Pindai ulang", color = Riz.TextDim) }
        } else {
            val message = when (filter) {
                LibraryFilter.MostPlayed -> "Belum ada lagu yang sering diputar.\nPutar beberapa lagu dulu."
                is LibraryFilter.Playlist -> "Playlist ini masih kosong.\nTambahkan lagu dari layar Sedang Diputar."
                else -> "Tidak ada lagu."
            }
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = Riz.TextDim,
                textAlign = TextAlign.Center
            )
        }
    }
}
