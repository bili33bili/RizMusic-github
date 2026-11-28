package com.rizmusic.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Penghubung antar komponen yang hidup di proses yang sama:
 * - broadcast Termux -> ViewModel (rescan pustaka)
 * - sleep timer (berjalan di luar Activity agar tetap jalan saat layar mati)
 */
object PlaybackBus {

    /** Naik 1 tiap ada permintaan rescan (nilai awal 0 memicu scan pertama). */
    val reloadTick = MutableStateFlow(0)

    /** Waktu (epoch ms) sleep timer berakhir, null jika tidak aktif. */
    val sleepEndsAtMs = MutableStateFlow<Long?>(null)

    /** Diisi MusicService; dipanggil di main thread saat timer habis. */
    @Volatile
    var pauseAction: (() -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var sleepJob: Job? = null

    fun requestReload() {
        reloadTick.update { it + 1 }
    }

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        val millis = minutes * 60_000L
        sleepEndsAtMs.value = System.currentTimeMillis() + millis
        sleepJob = scope.launch {
            delay(millis)
            pauseAction?.invoke()
            sleepEndsAtMs.value = null
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        sleepEndsAtMs.value = null
    }
}
