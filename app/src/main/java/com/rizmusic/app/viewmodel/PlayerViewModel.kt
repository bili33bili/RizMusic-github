package com.rizmusic.app.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.rizmusic.app.data.JobRow
import com.rizmusic.app.data.PlaybackBus
import com.rizmusic.app.data.SettingsStore
import com.rizmusic.app.data.Song
import com.rizmusic.app.data.SongDb
import com.rizmusic.app.data.SongRepository
import com.rizmusic.app.data.TermuxBridge
import com.rizmusic.app.service.MusicService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Filter daftar lagu di Home. */
sealed interface LibraryFilter {
    data object All : LibraryFilter
    data object Recent : LibraryFilter
    data object MostPlayed : LibraryFilter
    data class Playlist(val name: String) : LibraryFilter
}

/** Dialog global yang dipasang di RizMusicRoot (lihat AppDialogHost). */
enum class AppDialog { None, Install, Setup, AiConfig, DbConfig, Log, Security, ConfirmRepair, ConfirmRestore }

/** Pilihan hasil unduhan di dialog Install lagu. */
enum class DownloadMode(val label: String) {
    Both("MP3 + MP4"),
    AudioOnly("Hanya MP3"),
    VideoOnly("Hanya MP4")
}

/** Status tugas Termux yang sedang dipantau. [state]: running | done | error. */
data class JobUi(val title: String, val state: String, val message: String)

/**
 * Menjembatani UI dengan MusicService (lewat MediaController) dan SongRepository.
 * State dibuat dengan mutableStateOf agar Compose otomatis recompose.
 */
class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = SettingsStore(app)
    private val repo = SongRepository(app, settings)
    private val db = SongDb(app)
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // ---------------------------------------------------------------- state
    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var isScanning by mutableStateOf(false)
        private set
    var currentSong by mutableStateOf<Song?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var shuffleOn by mutableStateOf(false)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var playlists by mutableStateOf<Map<String, List<String>>>(emptyMap())
        private set
    var playCounts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    val maxVolume: Int = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var volume by mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
        private set

    // Cermin pengaturan
    var shuffleDefault by mutableStateOf(settings.shuffleDefault)
        private set
    var repeatDefault by mutableIntStateOf(settings.repeatDefault)
        private set
    var autoResume by mutableStateOf(settings.autoResume)
        private set
    var showVideo by mutableStateOf(settings.showVideo)
        private set
    var hideFromGallery by mutableStateOf(settings.hideFromGallery)
        private set
    var musicFolder by mutableStateOf(settings.musicFolder)
        private set

    // Dialog, loading, dan tugas Termux
    var dialog by mutableStateOf(AppDialog.None)
        private set
    var busy by mutableStateOf<String?>(null)
        private set
    var job by mutableStateOf<JobUi?>(null)
        private set
    var recentJobs by mutableStateOf<List<JobRow>>(emptyList())
        private set
    var termuxReady by mutableStateOf(settings.termuxReady)
        private set
    var logText by mutableStateOf("")
        private set
    var aiProvider by mutableStateOf(settings.aiProvider)
        private set
    var aiAuto by mutableStateOf(settings.aiAuto)
        private set
    var dbType by mutableStateOf(settings.dbType)
        private set
    var dbUrl by mutableStateOf(settings.dbUrl)
        private set
    var dbTable by mutableStateOf(settings.dbTable)
        private set
    var hasDbKey by mutableStateOf(settings.dbKey.isNotEmpty())
        private set
    var aiBase by mutableStateOf(settings.aiBase)
        private set
    var aiModel by mutableStateOf(settings.aiModel)
        private set
    var hasAiKey by mutableStateOf(settings.aiKey.isNotEmpty())
        private set

    // ------------------------------------------------------------- internal
    private var jobWatch: Job? = null
    private var jobHidden = false
    private var busyToken = 0
    private var controller: MediaController? = null
    private var songIndex: Map<String, Song> = emptyMap()
    private var scanJob: Job? = null
    private var resumeTried = false
    private var lastCounted: String? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFrom(player)
        }
    }

    init {
        // Sambungkan ke MusicService
        val token = SessionToken(app, ComponentName(app, MusicService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                onControllerReady(future.get())
            } catch (_: Exception) {
                // Service gagal tersambung; UI tetap bisa dipakai untuk melihat pustaka.
            }
        }, MoreExecutors.directExecutor())

        // Tampilkan pustaka tersimpan (SQLite) seketika, sebelum scan selesai
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) {
                try {
                    db.loadSongs()
                } catch (_: Exception) {
                    emptyList()
                }
            }
            if (cached.isNotEmpty() && songs.isEmpty()) {
                songs = cached
                songIndex = cached.associateBy { it.path }
                controller?.let { syncFrom(it) }
            }
        }

        // Scan pertama + setiap ada broadcast RELOAD_LIBRARY dari Termux
        viewModelScope.launch {
            PlaybackBus.reloadTick.collect { rescan() }
        }

        // Update posisi seek bar saat memutar
        viewModelScope.launch {
            while (true) {
                delay(400)
                val c = controller
                if (c != null && c.isPlaying) positionMs = c.currentPosition
            }
        }
    }

    private fun onControllerReady(c: MediaController) {
        controller = c
        c.addListener(listener)
        if (c.mediaItemCount == 0) {
            c.shuffleModeEnabled = settings.shuffleDefault
            c.repeatMode = settings.repeatDefault
        }
        syncFrom(c)
        tryAutoResume()
    }

    private fun syncFrom(c: Player) {
        isPlaying = c.isPlaying
        shuffleOn = c.shuffleModeEnabled
        repeatMode = c.repeatMode

        val id = c.currentMediaItem?.mediaId
        val song = id?.let { songIndex[it] }
        currentSong = song
        durationMs = c.duration.takeIf { it != C.TIME_UNSET } ?: song?.durationMs ?: 0L
        positionMs = c.currentPosition

        if (id != null) {
            if (c.isPlaying && id != lastCounted) {
                lastCounted = id
                settings.incrementPlayCount(id)
                playCounts = settings.playCounts()
            }
            if (!c.isPlaying) {
                settings.lastPath = id
                settings.lastPositionMs = c.currentPosition
            }
        }
    }

    // ------------------------------------------------------------ pustaka
    fun rescan() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            isScanning = true
            try {
                val result = withContext(Dispatchers.IO) {
                    repo.ensureFolders()
                    repo.scan().also {
                        try {
                            db.replaceSongs(it)
                        } catch (_: Exception) {
                            // Database gagal ditulis: pustaka tetap tampil dari hasil scan.
                        }
                    }
                }
                songs = result
                songIndex = result.associateBy { it.path }
                playCounts = settings.playCounts()
                playlists = settings.playlists()
                controller?.let { syncFrom(it) }
                tryAutoResume()
                if (settings.dbType.isNotEmpty()) writeLibraryFile()
            } finally {
                isScanning = false
            }
        }
    }

    /** Lanjutkan lagu terakhir (tanpa langsung memutar) bila service belum punya antrean. */
    private fun tryAutoResume() {
        val c = controller ?: return
        if (resumeTried || songs.isEmpty()) return
        resumeTried = true
        if (c.mediaItemCount > 0 || !autoResume) return
        val last = settings.lastPath ?: return
        val index = songs.indexOfFirst { it.path == last }
        if (index < 0) return
        c.setMediaItems(songs.map { it.toMediaItem() }, index, settings.lastPositionMs)
        c.prepare()
    }

    fun listFor(filter: LibraryFilter): List<Song> = when (filter) {
        LibraryFilter.All -> songs
        LibraryFilter.Recent -> songs.sortedByDescending { it.addedAt }
        LibraryFilter.MostPlayed -> songs
            .filter { (playCounts[it.path] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.path] ?: 0 }
        is LibraryFilter.Playlist -> playlists[filter.name].orEmpty().mapNotNull { songIndex[it] }
    }

    fun search(query: String): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return songs.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }

    // ------------------------------------------------------------ pemutaran
    fun playQueue(queue: List<Song>, index: Int) {
        val c = controller ?: return
        if (queue.isEmpty()) return
        c.setMediaItems(queue.map { it.toMediaItem() }, index.coerceIn(0, queue.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
            c.play()
        }
    }

    fun next() {
        controller?.seekToNext()
    }

    fun previous() {
        controller?.seekToPrevious()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    /** Mati -> Semua -> Satu -> Mati */
    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // --------------------------------------------------------------- volume
    fun changeVolume(value: Int) {
        try {
            val v = value.coerceIn(0, maxVolume)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
            volume = v
        } catch (_: SecurityException) {
        }
    }

    fun refreshVolume() {
        volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    // ------------------------------------------------------------- playlist
    fun createPlaylist(name: String, firstPath: String? = null) {
        val n = name.trim()
        if (n.isEmpty()) return
        val map = LinkedHashMap<String, List<String>>(playlists)
        val existing = map[n].orEmpty()
        map[n] = if (firstPath != null && firstPath !in existing) existing + firstPath else existing
        persistPlaylists(map)
    }

    fun addToPlaylist(name: String, path: String) {
        val map = LinkedHashMap<String, List<String>>(playlists)
        val existing = map[name].orEmpty()
        if (path in existing) return
        map[name] = existing + path
        persistPlaylists(map)
    }

    fun deletePlaylist(name: String) {
        val map = LinkedHashMap<String, List<String>>(playlists)
        map.remove(name)
        persistPlaylists(map)
    }

    private fun persistPlaylists(map: Map<String, List<String>>) {
        playlists = map
        settings.savePlaylists(map)
    }

    // ---------------------------------------------------------- sleep timer
    fun startSleepTimer(minutes: Int) = PlaybackBus.startSleepTimer(minutes)
    fun cancelSleepTimer() = PlaybackBus.cancelSleepTimer()

    // ----------------------------------------------------------- pengaturan
    fun updateShuffleDefault(on: Boolean) {
        settings.shuffleDefault = on
        shuffleDefault = on
    }

    fun updateRepeatDefault(mode: Int) {
        settings.repeatDefault = mode
        repeatDefault = mode
    }

    fun updateAutoResume(on: Boolean) {
        settings.autoResume = on
        autoResume = on
    }

    fun updateShowVideo(on: Boolean) {
        settings.showVideo = on
        showVideo = on
    }

    fun updateHideFromGallery(on: Boolean) {
        settings.hideFromGallery = on
        hideFromGallery = on
        rescan()
    }

    fun updateMusicFolder(path: String) {
        settings.musicFolder = path
        musicFolder = path
        rescan()
    }

    // ------------------------------------------------------- dialog & loading
    fun openDialog(d: AppDialog) {
        dialog = d
        if (d == AppDialog.Install) refreshJobs()
    }

    fun closeDialog() {
        dialog = AppDialog.None
    }

    fun dismissJob() {
        jobHidden = true
        job = null
    }

    /** Tampilkan animasi loading sebentar sambil menjalankan [block] (di main thread). */
    fun withBusy(label: String, minMs: Long = 500L, block: () -> Unit) {
        val token = ++busyToken
        busy = label
        viewModelScope.launch {
            try {
                delay(120)
                block()
                delay(minMs)
            } finally {
                if (busyToken == token) busy = null
            }
        }
    }

    private fun refreshJobs() {
        viewModelScope.launch {
            recentJobs = withContext(Dispatchers.IO) {
                try {
                    db.recentJobs()
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }
    }

    // ------------------------------------------------------------- Termux
    /** Unduh lagu lewat `rizmusic download` di Termux. */
    fun startDownload(url: String, name: String, mode: DownloadMode) {
        val u = url.trim()
        if (!(u.startsWith("http://") || u.startsWith("https://"))) return
        closeDialog()
        val n = name.trim()
        val args = ArrayList<String>()
        args += "download"
        when (mode) {
            DownloadMode.AudioOnly -> args += "-a"
            DownloadMode.VideoOnly -> args += "-v"
            DownloadMode.Both -> Unit
        }
        if (n.isNotEmpty()) {
            args += "-n"
            args += n
        }
        args += u
        val record = JobRow(
            id = "j" + System.currentTimeMillis(),
            url = u,
            name = n,
            mode = mode.name,
            state = "running",
            message = "Dikirim",
            createdAt = System.currentTimeMillis()
        )
        runCli("Mengunduh lagu", args, foreground = false, record = record, rescanOnDone = true)
    }

    fun setupTermux() {
        closeDialog()
        runCli(
            "Menyiapkan Termux", listOf("setup"), foreground = true,
            noReplyMs = 25 * 60_000L,
            onDone = {
                settings.termuxReady = true
                termuxReady = true
            }
        )
    }

    fun repairWithAi() {
        closeDialog()
        runCli("AI memperbaiki script", listOf("repair", "--yes"), foreground = false, noReplyMs = 3 * 60_000L)
    }

    fun restoreCli() {
        closeDialog()
        runCli("Mengembalikan ke normal", listOf("restore"), foreground = false)
    }

    /** Simpan pengaturan AI di app (kunci terenkripsi) dan kirim ke Termux. Kosong = tidak diubah / bawaan. */
    fun saveAiConfig(key: String, base: String, model: String, provider: String) {
        settings.aiBase = base
        settings.aiModel = model
        settings.aiProvider = provider
        if (key.isNotEmpty()) settings.aiKey = key
        aiBase = base
        aiModel = model
        aiProvider = provider
        hasAiKey = settings.aiKey.isNotEmpty()
        closeDialog()
        runCli(
            "Menyimpan pengaturan AI",
            listOf(
                "config", "apply", key.ifEmpty { "-" }, base.ifEmpty { "-" }, model.ifEmpty { "-" },
                provider, if (aiAuto) "on" else "off"
            ),
            foreground = false
        )
    }

    /** AI menjelaskan letak error (tidak mengubah apa pun), hasilnya tampil di log. */
    fun diagnoseWithAi() {
        runCli(
            "AI mendiagnosa error", listOf("diagnose"), foreground = false, noReplyMs = 3 * 60_000L,
            onDone = {
                dismissJob()
                openDialog(AppDialog.Log)
            }
        )
    }

    fun updateAiAuto(on: Boolean) {
        settings.aiAuto = on
        aiAuto = on
        sendQuiet(listOf("config", "apply", "-", "-", "-", "-", if (on) "on" else "off"))
    }

    /** Kirim perintah ke Termux tanpa dialog (untuk pengaturan kecil). */
    private fun sendQuiet(args: List<String>) {
        val app = getApplication<Application>()
        if (!TermuxBridge.isInstalled(app) || !TermuxBridge.hasPermission(app)) return
        viewModelScope.launch(Dispatchers.IO) {
            TermuxBridge.runCli(app, args, false)
        }
    }

    // ------------------------------------------------------ database online
    fun saveDbConfig(type: String, url: String, key: String, table: String) {
        settings.dbType = type
        settings.dbUrl = url
        settings.dbTable = table
        if (key.isNotEmpty()) settings.dbKey = key
        dbType = type
        dbUrl = url
        dbTable = table
        hasDbKey = settings.dbKey.isNotEmpty()
        closeDialog()
        if (type.isNotEmpty()) writeLibraryFile()
        runCli(
            "Menyimpan database online",
            listOf(
                "config", "dbapply", type.ifEmpty { "off" }, url.ifEmpty { "-" },
                key.ifEmpty { "-" }, table.ifEmpty { "-" }
            ),
            foreground = false
        )
    }

    fun syncPush() {
        if (settings.dbType.isEmpty()) {
            openDialog(AppDialog.DbConfig)
            return
        }
        writeLibraryFile()
        runCli("Kirim ke database online", listOf("db", "push"), foreground = false)
    }

    fun syncPull() {
        if (settings.dbType.isEmpty()) {
            openDialog(AppDialog.DbConfig)
            return
        }
        runCli(
            "Ambil dari database online", listOf("db", "pull"), foreground = false,
            onDone = {
                val msg = try {
                    importRemote()
                } catch (_: Exception) {
                    "Data online tidak bisa dibaca"
                }
                Toast.makeText(getApplication<Application>(), msg, Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun keyOf(path: String): String = File(path).nameWithoutExtension.lowercase()

    /** Metadata pustaka + playlist + hitungan putar (tanpa file musik). Kunci lagu = nama file huruf kecil. */
    private fun libraryJson(): String {
        val songsArr = JSONArray()
        songs.forEach { s ->
            songsArr.put(
                JSONObject()
                    .put("key", keyOf(s.path))
                    .put("title", s.title)
                    .put("artist", s.artist)
                    .put("album", s.album)
                    .put("durationMs", s.durationMs)
                    .put("hasVideo", s.videoPath != null || s.isVideo)
            )
        }
        val pls = JSONObject()
        playlists.forEach { (name, paths) -> pls.put(name, JSONArray(paths.map { keyOf(it) })) }
        val counts = JSONObject()
        playCounts.forEach { (path, n) -> counts.put(keyOf(path), n) }
        return JSONObject()
            .put("version", 1)
            .put("updated", System.currentTimeMillis())
            .put("songs", songsArr)
            .put("playlists", pls)
            .put("playCounts", counts)
            .toString()
    }

    /** Tulis <folder musik>/.jobs/library.json agar bisa dikirim `rizmusic db push`. */
    private fun writeLibraryFile() {
        val json = libraryJson()
        val dir = File(settings.musicFolder, ".jobs")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                dir.mkdirs()
                File(dir, "library.json").writeText(json)
            } catch (_: Exception) {
            }
        }
    }

    /** Gabungkan playlist & hitungan putar dari .jobs/remote.json (hasil `rizmusic db pull`). */
    private fun importRemote(): String {
        val f = File(settings.musicFolder, ".jobs/remote.json")
        if (!f.exists()) return "Data online belum ada"
        val obj = JSONObject(f.readText())
        val byKey = songs.associateBy { keyOf(it.path) }
        val merged = LinkedHashMap<String, List<String>>(playlists)
        var added = 0
        val pls = obj.optJSONObject("playlists")
        if (pls != null) {
            pls.keys().forEach { name ->
                val arr = pls.getJSONArray(name)
                val list = merged[name].orEmpty().toMutableList()
                for (i in 0 until arr.length()) {
                    val p = byKey[arr.getString(i)]?.path ?: continue
                    if (p !in list) {
                        list += p
                        added++
                    }
                }
                merged[name] = list
            }
            persistPlaylists(merged)
        }
        val counts = obj.optJSONObject("playCounts")
        if (counts != null) {
            counts.keys().forEach { k ->
                val path = byKey[k]?.path
                val n = counts.optInt(k, 0)
                if (path != null && n > (playCounts[path] ?: 0)) settings.setPlayCount(path, n)
            }
            playCounts = settings.playCounts()
        }
        return "Database online diterapkan: $added lagu ditambahkan ke playlist"
    }

    /** Baca log Termux (disalin CLI ke <folder musik>/.jobs/rizmusic.log). */
    fun loadLog(refresh: Boolean) {
        val app = getApplication<Application>()
        val token = ++busyToken
        viewModelScope.launch {
            try {
                if (refresh && TermuxBridge.isInstalled(app) && TermuxBridge.hasPermission(app)) {
                    busy = "Mengambil log…"
                    withContext(Dispatchers.IO) {
                        TermuxBridge.runCli(app, listOf("log", "-n", "1", "--dir", settings.musicFolder), false)
                    }
                    delay(2500)
                }
                logText = withContext(Dispatchers.IO) {
                    try {
                        val f = File(settings.musicFolder, ".jobs/rizmusic.log")
                        if (f.exists()) f.readText().takeLast(12_000) else ""
                    } catch (_: Exception) {
                        ""
                    }
                }
            } finally {
                if (busyToken == token) busy = null
            }
        }
    }

    private fun publish(ui: JobUi) {
        if (!jobHidden) job = ui
    }

    /**
     * Kirim `rizmusic <args>` ke Termux lalu pantau berkas status "<state>|<pesan>"
     * yang ditulis CLI di <folder musik>/.jobs/<id>.status.
     */
    private fun runCli(
        title: String,
        args: List<String>,
        foreground: Boolean,
        record: JobRow? = null,
        rescanOnDone: Boolean = false,
        noReplyMs: Long = 90_000L,
        onDone: (() -> Unit)? = null
    ) {
        val app = getApplication<Application>()
        jobWatch?.cancel()
        jobHidden = false
        if (!TermuxBridge.isInstalled(app)) {
            job = JobUi(title, "error", "Termux belum terpasang. Pasang dari F-Droid dulu.")
            return
        }
        if (!TermuxBridge.hasPermission(app)) {
            job = JobUi(title, "error", "Izin menjalankan perintah di Termux belum diberikan. Buka Pengaturan > Siapkan Termux.")
            return
        }
        val id = record?.id ?: ("j" + System.currentTimeMillis())
        val folder = settings.musicFolder
        val statusFile = File(folder, ".jobs/$id.status")
        job = JobUi(title, "running", "Mengirim ke Termux…")

        jobWatch = viewModelScope.launch {
            record?.let { r ->
                withContext(Dispatchers.IO) {
                    try {
                        db.upsertJob(r)
                    } catch (_: Exception) {
                    }
                }
            }
            val sent = withContext(Dispatchers.IO) {
                TermuxBridge.runCli(app, args + listOf("--job", id, "--dir", folder), foreground)
            }
            if (sent.isFailure) {
                publish(JobUi(title, "error", sent.exceptionOrNull()?.message ?: "Gagal mengirim ke Termux"))
                return@launch
            }

            var waited = 0L
            var finalState = "running"
            var lastMsg = ""
            while (true) {
                delay(1500)
                waited += 1500
                val line = withContext(Dispatchers.IO) {
                    try {
                        if (statusFile.exists()) statusFile.readText().trim() else ""
                    } catch (_: Exception) {
                        ""
                    }
                }
                if (line.isNotEmpty()) {
                    val state = line.substringBefore('|')
                    lastMsg = line.substringAfter('|', "")
                    publish(JobUi(title, state, lastMsg))
                    if (state == "done" || state == "error") {
                        finalState = state
                        break
                    }
                } else if (waited >= noReplyMs) {
                    lastMsg = "Termux tidak merespons. Pastikan perintah allow-external-apps sudah dijalankan di Termux, lalu coba lagi."
                    publish(JobUi(title, "error", lastMsg))
                    finalState = "error"
                    break
                }
                if (waited >= 25 * 60_000L) {
                    lastMsg = "Waktu habis"
                    publish(JobUi(title, "error", lastMsg))
                    finalState = "error"
                    break
                }
            }

            record?.let { r ->
                withContext(Dispatchers.IO) {
                    try {
                        db.upsertJob(r.copy(state = finalState, message = lastMsg))
                    } catch (_: Exception) {
                    }
                }
                refreshJobs()
            }
            if (finalState == "done") {
                onDone?.invoke()
                if (rescanOnDone) rescan()
            }
            if (jobHidden) {
                Toast.makeText(app, "$title: ${if (finalState == "done") "selesai" else "gagal"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCleared() {
        controller?.let {
            it.removeListener(listener)
            it.release()
        }
        controller = null
        super.onCleared()
    }
}
