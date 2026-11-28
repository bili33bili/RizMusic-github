package com.rizmusic.app.ui.components

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs

/**
 * Memutar MP4 pasangan lagu (tanpa suara) sebagai pengganti cover diam, sehingga
 * layar Sedang Diputar terasa hidup. Suara tetap dari pemutar utama (MusicService);
 * video hanya mengikuti: putar/jeda dan posisinya disinkronkan tiap detik.
 * Dipanggil dengan key(videoPath) agar dibuat ulang saat lagu berganti.
 */
@Composable
fun VideoBackdrop(
    videoPath: String,
    isPlaying: Boolean,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var aspect by remember(videoPath) { mutableFloatStateOf(16f / 9f) }
    var rendered by remember(videoPath) { mutableStateOf(false) }

    val player = remember(videoPath) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            // Nonaktifkan trek audio sepenuhnya: tidak ada decoder audio, tidak rebutan audio focus
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
            prepare()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onRenderedFirstFrame() {
                rendered = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Putar / jeda mengikuti pemutar utama
    LaunchedEffect(player, isPlaying) { player.playWhenReady = isPlaying }

    // Koreksi selisih posisi terhadap audio (toleransi 0,5 detik)
    LaunchedEffect(player) {
        while (true) {
            val duration = player.duration
            var target = positionProvider()
            if (duration != C.TIME_UNSET && duration > 0 && target > duration) target %= duration
            if (abs(player.currentPosition - target) > 500) player.seekTo(target)
            delay(1000)
        }
    }

    // Isi area persegi dengan video (center-crop): lebar/tinggi disesuaikan rasio video lalu dipotong
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val side = maxHeight
        val w = if (aspect >= 1f) side * aspect else side
        val h = if (aspect >= 1f) side else side / aspect
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it) } },
            modifier = Modifier
                .requiredSize(w, h)
                .alpha(if (rendered) 1f else 0f) // cover tetap terlihat sampai frame pertama siap
        )
    }
}
