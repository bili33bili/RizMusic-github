package com.rizmusic.app.data

import android.content.Context
import android.os.Environment
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Pengaturan & data ringan disimpan di SharedPreferences: pengaturan, jumlah putar,
 * playlist, posisi terakhir, equalizer, dan pengaturan AI. Pustaka lagu & riwayat unduhan
 * ada di database SQLite lokal (lihat SongDb).
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("rizmusic_settings", Context.MODE_PRIVATE)

    var shuffleDefault: Boolean
        get() = prefs.getBoolean("shuffle_default", false)
        set(v) = prefs.edit { putBoolean("shuffle_default", v) }

    /** 0 = mati, 1 = satu lagu, 2 = semua (sama dengan Player.REPEAT_MODE_*). */
    var repeatDefault: Int
        get() = prefs.getInt("repeat_default", 0)
        set(v) = prefs.edit { putInt("repeat_default", v) }

    var autoResume: Boolean
        get() = prefs.getBoolean("auto_resume", true)
        set(v) = prefs.edit { putBoolean("auto_resume", v) }

    /** Putar MP4 pasangan sebagai latar di layar Sedang Diputar. */
    var showVideo: Boolean
        get() = prefs.getBoolean("show_video", true)
        set(v) = prefs.edit { putBoolean("show_video", v) }

    var hideFromGallery: Boolean
        get() = prefs.getBoolean("hide_gallery", false)
        set(v) = prefs.edit { putBoolean("hide_gallery", v) }

    var musicFolder: String
        get() = prefs.getString("music_folder", null) ?: defaultFolder()
        set(v) = prefs.edit { putString("music_folder", v) }

    /** True setelah setup Termux dari aplikasi selesai. */
    var termuxReady: Boolean
        get() = prefs.getBoolean("termux_ready", false)
        set(v) = prefs.edit { putBoolean("termux_ready", v) }

    // ---- AI perbaikan (opsional) ----
    /** auto | openai | anthropic | gemini | ollama. "auto" = dikenali dari base URL. */
    var aiProvider: String
        get() = prefs.getString("ai_provider", null) ?: "auto"
        set(v) = prefs.edit { putString("ai_provider", v) }

    /** Kosong = bawaan provider. */
    var aiBase: String
        get() = prefs.getString("ai_base", null) ?: ""
        set(v) = prefs.edit { putString("ai_base", v) }

    var aiModel: String
        get() = prefs.getString("ai_model", null) ?: ""
        set(v) = prefs.edit { putString("ai_model", v) }

    /** Mode mandiri: unduhan gagal -> AI memperbaiki (lewat guardrail) -> unduh ulang satu kali. */
    var aiAuto: Boolean
        get() = prefs.getBoolean("ai_auto", false)
        set(v) = prefs.edit { putBoolean("ai_auto", v) }

    // ---- Database online (sinkron lewat Termux) ----
    /** "" = nonaktif | rest | supabase | firebase */
    var dbType: String
        get() = prefs.getString("db_type", null) ?: ""
        set(v) = prefs.edit { putString("db_type", v) }

    var dbUrl: String
        get() = prefs.getString("db_url", null) ?: ""
        set(v) = prefs.edit { putString("db_url", v) }

    var dbTable: String
        get() = prefs.getString("db_table", null) ?: ""
        set(v) = prefs.edit { putString("db_table", v) }

    var dbKey: String
        get() = prefs.getString("db_key", null)?.let { SecretBox.decrypt(it) } ?: ""
        set(v) = prefs.edit {
            if (v.isEmpty()) remove("db_key") else putString("db_key", SecretBox.encrypt(v))
        }

    /** API key tersimpan terenkripsi (Android Keystore), bukan teks biasa. */
    var aiKey: String
        get() = prefs.getString("ai_key", null)?.let { SecretBox.decrypt(it) } ?: ""
        set(v) = prefs.edit {
            if (v.isEmpty()) remove("ai_key") else putString("ai_key", SecretBox.encrypt(v))
        }

    var lastPath: String?
        get() = prefs.getString("last_path", null)
        set(v) = prefs.edit { putString("last_path", v) }

    var lastPositionMs: Long
        get() = prefs.getLong("last_position", 0L)
        set(v) = prefs.edit { putLong("last_position", v) }

    // ---- Equalizer ----
    var eqEnabled: Boolean
        get() = prefs.getBoolean("eq_enabled", false)
        set(v) = prefs.edit { putBoolean("eq_enabled", v) }

    var eqLevels: List<Int>
        get() = prefs.getString("eq_levels", null)
            ?.split(",")?.mapNotNull { it.toIntOrNull() } ?: emptyList()
        set(v) = prefs.edit { putString("eq_levels", v.joinToString(",")) }

    // ---- Jumlah putar ----
    fun playCounts(): Map<String, Int> =
        prefs.all.entries
            .filter { it.key.startsWith("pc_") && it.value is Int }
            .associate { it.key.removePrefix("pc_") to (it.value as Int) }

    fun setPlayCount(path: String, count: Int) {
        prefs.edit { putInt("pc_$path", count) }
    }

    fun incrementPlayCount(path: String) {
        val key = "pc_$path"
        prefs.edit { putInt(key, prefs.getInt(key, 0) + 1) }
    }

    // ---- Playlist (JSON di SharedPreferences) ----
    fun playlists(): Map<String, List<String>> {
        val raw = prefs.getString("playlists", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, List<String>>()
            obj.keys().forEach { name ->
                val arr = obj.getJSONArray(name)
                result[name] = List(arr.length()) { arr.getString(it) }
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun savePlaylists(map: Map<String, List<String>>) {
        val obj = JSONObject()
        map.forEach { (name, paths) -> obj.put(name, JSONArray(paths)) }
        prefs.edit { putString("playlists", obj.toString()) }
    }

    companion object {
        fun defaultFolder(): String =
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "RizMusic")
                .absolutePath
    }
}
