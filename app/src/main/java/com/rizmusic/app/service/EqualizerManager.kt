package com.rizmusic.app.service

import android.media.audiofx.Equalizer
import com.rizmusic.app.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Pembungkus android.media.audiofx.Equalizer yang menempel ke audio session ExoPlayer.
 * Dibuat oleh MusicService (agar tetap aktif saat app ditutup) dan dikendalikan dari layar Pengaturan.
 */
object EqualizerManager {

    private var equalizer: Equalizer? = null
    private var settings: SettingsStore? = null

    val available = MutableStateFlow(false)
    val enabled = MutableStateFlow(false)

    /** Level tiap band dalam milibel. */
    val levels = MutableStateFlow<List<Int>>(emptyList())

    var minLevel = -1500
        private set
    var maxLevel = 1500
        private set
    private var freqsHz: List<Int> = emptyList()

    fun attach(sessionId: Int, store: SettingsStore) {
        release()
        settings = store
        if (sessionId == 0) return
        try {
            val eq = Equalizer(0, sessionId)
            val bands = eq.numberOfBands.toInt()
            minLevel = eq.bandLevelRange[0].toInt()
            maxLevel = eq.bandLevelRange[1].toInt()
            freqsHz = List(bands) { eq.getCenterFreq(it.toShort()) / 1000 }

            val saved = store.eqLevels
            val initial = if (saved.size == bands) saved else List(bands) { 0 }
            initial.forEachIndexed { i, lv ->
                eq.setBandLevel(i.toShort(), lv.coerceIn(minLevel, maxLevel).toShort())
            }
            eq.enabled = store.eqEnabled

            equalizer = eq
            levels.value = initial
            enabled.value = store.eqEnabled
            available.value = true
        } catch (_: Exception) {
            available.value = false
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        available.value = false
    }

    fun setEnabled(on: Boolean) {
        try {
            equalizer?.enabled = on
            enabled.value = on
            settings?.eqEnabled = on
        } catch (_: Exception) {
        }
    }

    fun setBandLevel(band: Int, level: Int) {
        val eq = equalizer ?: return
        try {
            val value = level.coerceIn(minLevel, maxLevel)
            eq.setBandLevel(band.toShort(), value.toShort())
            val updated = levels.value.toMutableList().also { it[band] = value }
            levels.value = updated
            settings?.eqLevels = updated
        } catch (_: Exception) {
        }
    }

    fun reset() {
        levels.value.indices.forEach { setBandLevel(it, 0) }
    }

    fun freqLabel(band: Int): String {
        val hz = freqsHz.getOrNull(band) ?: return ""
        return if (hz >= 1000) "%.1f kHz".format(hz / 1000f) else "$hz Hz"
    }
}
