package com.rizmusic.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rizmusic.app.ui.components.SongRow
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.PlayerViewModel

@Composable
fun SearchScreen(vm: PlayerViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, vm.songs) { vm.search(query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = Riz.Text)
            }
            // Pencarian realtime: hasil langsung berubah tiap ketikan
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari judul, artis, atau album", color = Riz.TextDim) },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus teks", tint = Riz.TextDim)
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Riz.Accent,
                    focusedTextColor = Riz.Text,
                    unfocusedTextColor = Riz.Text
                ),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
        }
        HorizontalDivider(color = Riz.Outline)

        when {
            query.isBlank() -> Hint("Ketik untuk mencari di ${vm.songs.size} lagu")
            results.isEmpty() -> Hint("Tidak ada hasil untuk \"${query.trim()}\"")
            else -> LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(results, key = { _, s -> s.path }) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = vm.currentSong?.path == song.path,
                        onClick = { vm.playQueue(results, index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = Riz.TextDim,
            textAlign = TextAlign.Center
        )
    }
}
