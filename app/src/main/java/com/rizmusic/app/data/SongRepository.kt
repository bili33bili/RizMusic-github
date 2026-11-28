package com.rizmusic.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Memindai folder RizMusic. Metadata dibaca lewat MediaMetadataRetriever dan
 * di-cache ke file JSON agar scan berikutnya cepat (hasil akhirnya dicerminkan ke SongDb).
 * Cover disimpan sebagai JPEG di <folder>/cover/. Prioritas cover per lagu:
 *   1) cover/<nama-file>.jpg  (thumbnail asli dari unduhan Termux)
 *   2) gambar yang tersemat di file audio
 *   3) cuplikan frame video
 */
class SongRepository(
    private val context: Context,
    private val settings: SettingsStore
) {
    private val audioExt = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")
    private val videoExt = setOf("mp4", "mkv")

    private data class Meta(
        val modified: Long,
        val size: Long,
        val title: String,
        val artist: String,
        val album: String,
        val duration: Long,
        val hasCover: Boolean
    )

    private val cacheFile = File(context.filesDir, "library_cache_v2.json")
    private var cache: Map<String, Meta>? = null

    fun rootDir(): File = File(settings.musicFolder)

    /** Buat sub-folder audio/video/cover dan atur .nomedia sesuai pengaturan. */
    fun ensureFolders() {
        try {
            val root = rootDir()
            listOf("audio", "video", "cover").forEach { File(root, it).mkdirs() }
            val nomedia = File(root, ".nomedia")
            if (settings.hideFromGallery) {
                if (!nomedia.exists()) nomedia.createNewFile()
            } else if (nomedia.exists()) {
                nomedia.delete()
            }
        } catch (_: Exception) {
            // Izin belum diberikan; abaikan, scan akan mengembalikan daftar kosong.
        }
    }

    @Synchronized
    fun scan(): List<Song> {
        val root = rootDir()
        if (!root.exists() || !root.isDirectory) return emptyList()

        val coverDir = resolveCoverDir(root)
        val old = loadCache()
        val fresh = HashMap<String, Meta>()
        val songs = ArrayList<Song>()

        root.walkTopDown()
            .onEnter { it == root || (it.name != "cover" && !it.name.startsWith(".")) }
            .maxDepth(4)
            .filter { it.isFile }
            .forEach { file ->
                val ext = file.extension.lowercase()
                val isVideo = ext in videoExt
                if (!isVideo && ext !in audioExt) return@forEach
                if (file.length() == 0L) return@forEach // unduhan belum selesai

                val key = file.absolutePath
                val coverFile = coverFileFor(coverDir, key)
                var meta = old[key]
                val stale = meta == null ||
                    meta.modified != file.lastModified() ||
                    meta.size != file.length() ||
                    (meta.hasCover && !coverFile.exists())
                if (stale) meta = extract(file, isVideo, coverFile)

                val m = meta!!
                fresh[key] = m
                songs += Song(
                    path = key,
                    title = m.title,
                    artist = m.artist,
                    album = m.album,
                    durationMs = m.duration,
                    addedAt = m.modified,
                    isVideo = isVideo,
                    coverPath = sidecarCover(root, file)
                        ?: if (m.hasCover) coverFile.absolutePath else null
                )
            }

        saveCache(fresh)

        // Pasangkan MP3 dengan MP4 bernama sama (mis. audio/Judul.mp3 + video/Judul.mp4).
        // MP4 yang punya pasangan disembunyikan dari daftar; videonya dipakai sebagai latar
        // di layar Sedang Diputar. MP4 tanpa pasangan tetap tampil sebagai item sendiri.
        val videosByBase = songs.filter { it.isVideo }.associateBy { baseName(it.path) }
        val audioBases = songs.filter { !it.isVideo }.map { baseName(it.path) }.toSet()
        val paired = songs.filter { !it.isVideo }.map { audio ->
            val video = videosByBase[baseName(audio.path)]
            if (video == null) audio
            else audio.copy(videoPath = video.path, coverPath = audio.coverPath ?: video.coverPath)
        }
        val loneVideos = songs.filter { it.isVideo && baseName(it.path) !in audioBases }
        return (paired + loneVideos).sortedBy { it.title.lowercase() }
    }

    /** cover/<nama-file>.jpg bila ada (dibuat oleh `rizmusic download`). */
    private fun sidecarCover(root: File, media: File): String? {
        val f = File(File(root, "cover"), media.nameWithoutExtension + ".jpg")
        return if (f.isFile && f.length() > 0L) f.absolutePath else null
    }

    private fun baseName(path: String): String = File(path).nameWithoutExtension.lowercase()

    // ---------------------------------------------------------------- metadata

    private fun extract(file: File, isVideo: Boolean, coverFile: File): Meta {
        var title = file.nameWithoutExtension.replace('_', ' ').trim()
        var artist = UNKNOWN_ARTIST
        var album = UNKNOWN_ALBUM
        var duration = 0L
        var hasCover = false

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            if (isVideo) {
                // Frame di 25% durasi (bukan detik ke-1 yang sering hitam/intro yang sama).
                val frameAtUs = if (duration > 0L) duration * 250L else 1_000_000L
                val frame = retriever.getFrameAtTime(frameAtUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) hasCover = writeBitmap(scaleDown(frame), coverFile)
            } else {
                retriever.embeddedPicture?.let { hasCover = saveCover(it, coverFile) }
            }
        } catch (_: Exception) {
            // File rusak / format tidak didukung: pakai nama file sebagai judul.
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
        return Meta(file.lastModified(), file.length(), title, artist, album, duration, hasCover)
    }

    // ------------------------------------------------------------------- cover

    private fun resolveCoverDir(root: File): File {
        val dir = File(root, "cover")
        if ((dir.exists() || dir.mkdirs()) && dir.canWrite()) return dir
        return File(context.cacheDir, "cover").apply { mkdirs() }
    }

    private fun coverFileFor(dir: File, path: String): File {
        val hash = MessageDigest.getInstance("MD5").digest(path.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.jpg")
    }

    private fun saveCover(bytes: ByteArray, target: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (bounds.outWidth / sample > 1000 || bounds.outHeight / sample > 1000) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return false
        return writeBitmap(bmp, target)
    }

    private fun scaleDown(src: Bitmap): Bitmap {
        val max = 800
        val longest = maxOf(src.width, src.height)
        if (longest <= max) return src
        val ratio = max.toFloat() / longest
        return Bitmap.createScaledBitmap(src, (src.width * ratio).toInt(), (src.height * ratio).toInt(), true)
    }

    private fun writeBitmap(bmp: Bitmap, target: File): Boolean = try {
        target.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        true
    } catch (_: Exception) {
        false
    }

    // ------------------------------------------------------------------- cache

    private fun loadCache(): Map<String, Meta> {
        cache?.let { return it }
        val loaded: Map<String, Meta> = try {
            if (!cacheFile.exists()) {
                emptyMap()
            } else {
                val obj = JSONObject(cacheFile.readText())
                val map = HashMap<String, Meta>()
                obj.keys().forEach { key ->
                    val j = obj.getJSONObject(key)
                    map[key] = Meta(
                        j.getLong("m"), j.getLong("s"), j.getString("t"),
                        j.getString("a"), j.getString("b"), j.getLong("d"), j.getBoolean("c")
                    )
                }
                map
            }
        } catch (_: Exception) {
            emptyMap()
        }
        cache = loaded
        return loaded
    }

    private fun saveCache(map: Map<String, Meta>) {
        cache = map
        try {
            val obj = JSONObject()
            map.forEach { (key, m) ->
                obj.put(
                    key, JSONObject()
                        .put("m", m.modified).put("s", m.size).put("t", m.title)
                        .put("a", m.artist).put("b", m.album).put("d", m.duration)
                        .put("c", m.hasCover)
                )
            }
            cacheFile.writeText(obj.toString())
        } catch (_: Exception) {
        }
    }

    companion object {
        const val UNKNOWN_ARTIST = "Artis tidak diketahui"
        const val UNKNOWN_ALBUM = "Album tidak diketahui"
    }
}
