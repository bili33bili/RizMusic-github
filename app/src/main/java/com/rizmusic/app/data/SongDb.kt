package com.rizmusic.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Satu baris riwayat unduhan. [state]: running | done | error. */
data class JobRow(
    val id: String,
    val url: String,
    val name: String,
    val mode: String,
    val state: String,
    val message: String,
    val createdAt: Long
)

/**
 * Database lokal RizMusic (SQLite bawaan Android, tanpa library tambahan, tanpa internet).
 * - songs : cermin pustaka hasil pemindaian, supaya daftar lagu muncul seketika saat app dibuka
 * - jobs  : riwayat unduhan lewat Termux
 * Sumber kebenaran tetap file di folder musik; tabel songs selalu diganti penuh setelah scan.
 */
class SongDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "rizmusic.db", null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE songs (" +
                "path TEXT PRIMARY KEY, title TEXT NOT NULL, artist TEXT NOT NULL, " +
                "album TEXT NOT NULL, duration INTEGER NOT NULL, added_at INTEGER NOT NULL, " +
                "is_video INTEGER NOT NULL, cover_path TEXT, video_path TEXT)"
        )
        db.execSQL(
            "CREATE TABLE jobs (" +
                "id TEXT PRIMARY KEY, url TEXT NOT NULL, name TEXT NOT NULL, mode TEXT NOT NULL, " +
                "state TEXT NOT NULL, message TEXT NOT NULL, created_at INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS songs")
        db.execSQL("DROP TABLE IF EXISTS jobs")
        onCreate(db)
    }

    /** Ganti seluruh isi tabel songs dengan hasil scan terbaru. */
    fun replaceSongs(list: List<Song>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("songs", null, null)
            for (s in list) {
                val cv = ContentValues().apply {
                    put("path", s.path)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("album", s.album)
                    put("duration", s.durationMs)
                    put("added_at", s.addedAt)
                    put("is_video", if (s.isVideo) 1 else 0)
                    put("cover_path", s.coverPath)
                    put("video_path", s.videoPath)
                }
                db.insertWithOnConflict("songs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Baca pustaka tersimpan (urut judul). File yang sudah hilang dibuang. */
    fun loadSongs(): List<Song> {
        val out = ArrayList<Song>()
        readableDatabase.query("songs", null, null, null, null, null, "title COLLATE NOCASE").use { c ->
            val iPath = c.getColumnIndexOrThrow("path")
            val iTitle = c.getColumnIndexOrThrow("title")
            val iArtist = c.getColumnIndexOrThrow("artist")
            val iAlbum = c.getColumnIndexOrThrow("album")
            val iDur = c.getColumnIndexOrThrow("duration")
            val iAdded = c.getColumnIndexOrThrow("added_at")
            val iVideo = c.getColumnIndexOrThrow("is_video")
            val iCover = c.getColumnIndexOrThrow("cover_path")
            val iVPath = c.getColumnIndexOrThrow("video_path")
            while (c.moveToNext()) {
                val path = c.getString(iPath)
                if (!java.io.File(path).exists()) continue
                out += Song(
                    path = path,
                    title = c.getString(iTitle),
                    artist = c.getString(iArtist),
                    album = c.getString(iAlbum),
                    durationMs = c.getLong(iDur),
                    addedAt = c.getLong(iAdded),
                    isVideo = c.getInt(iVideo) == 1,
                    coverPath = if (c.isNull(iCover)) null else c.getString(iCover),
                    videoPath = if (c.isNull(iVPath)) null else c.getString(iVPath)
                )
            }
        }
        return out
    }

    fun upsertJob(job: JobRow) {
        val cv = ContentValues().apply {
            put("id", job.id)
            put("url", job.url)
            put("name", job.name)
            put("mode", job.mode)
            put("state", job.state)
            put("message", job.message)
            put("created_at", job.createdAt)
        }
        writableDatabase.insertWithOnConflict("jobs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Riwayat unduhan terbaru lebih dulu. */
    fun recentJobs(limit: Int = 8): List<JobRow> {
        val out = ArrayList<JobRow>()
        readableDatabase.query(
            "jobs", null, null, null, null, null, "created_at DESC", limit.toString()
        ).use { c ->
            val iId = c.getColumnIndexOrThrow("id")
            val iUrl = c.getColumnIndexOrThrow("url")
            val iName = c.getColumnIndexOrThrow("name")
            val iMode = c.getColumnIndexOrThrow("mode")
            val iState = c.getColumnIndexOrThrow("state")
            val iMsg = c.getColumnIndexOrThrow("message")
            val iAt = c.getColumnIndexOrThrow("created_at")
            while (c.moveToNext()) {
                out += JobRow(
                    c.getString(iId), c.getString(iUrl), c.getString(iName), c.getString(iMode),
                    c.getString(iState), c.getString(iMsg), c.getLong(iAt)
                )
            }
        }
        return out
    }

    companion object {
        private const val DB_VERSION = 1
    }
}
