package com.rizmusic.app.data

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.io.File

/** Satu lagu / video hasil pemindaian folder. [path] dipakai sebagai ID unik. */
data class Song(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val addedAt: Long,
    val isVideo: Boolean,
    val coverPath: String?,
    /** Path MP4 pasangan (nama file sama di folder video/), dipakai sebagai video latar. */
    val videoPath: String? = null
) {
    /** Ubah menjadi MediaItem Media3 (metadata ikut agar tampil di notifikasi & lock screen). */
    fun toMediaItem(): MediaItem {
        val uri = Uri.fromFile(File(path))
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(coverPath?.let { Uri.fromFile(File(it)) })
            .build()
        return MediaItem.Builder()
            .setMediaId(path)
            .setUri(uri)
            .setMediaMetadata(meta)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .build()
    }
}

/** Format milidetik menjadi "m:ss" atau "h:mm:ss". */
fun formatDuration(ms: Long): String {
    val total = (ms.coerceAtLeast(0L)) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
