package com.rizmusic.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.PlayerViewModel

/** Mini player yang menempel di bawah layar saat ada lagu yang dimuat. */
@Composable
fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val song = vm.currentSong ?: return
    val fraction = if (vm.durationMs > 0) {
        (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier
            .fillMaxWidth()
            .background(Riz.SurfaceHigh)
            .clickable(onClick = onOpen)
    ) {
        // Garis progres tipis di tepi atas
        Box(Modifier.fillMaxWidth().height(2.dp).background(Riz.Outline)) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Riz.Accent))
        }
        Row(
            Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song, Modifier.size(44.dp), sizePx = 144, corner = 4.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Riz.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Riz.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = vm::togglePlay) {
                Icon(
                    if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (vm.isPlaying) "Jeda" else "Putar",
                    tint = Riz.Text,
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = vm::next) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Lagu berikutnya", tint = Riz.Text)
            }
        }
    }
}
