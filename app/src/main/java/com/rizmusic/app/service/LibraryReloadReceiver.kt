package com.rizmusic.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rizmusic.app.data.PlaybackBus

/**
 * Menerima broadcast dari Termux:
 *   am broadcast -a com.rizmusic.RELOAD_LIBRARY -p com.rizmusic.app
 * lalu meminta pustaka lagu dipindai ulang.
 */
class LibraryReloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_RELOAD) PlaybackBus.requestReload()
    }

    companion object {
        const val ACTION_RELOAD = "com.rizmusic.RELOAD_LIBRARY"
    }
}
