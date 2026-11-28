package com.rizmusic.app.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.rizmusic.app.MainActivity
import com.rizmusic.app.R
import com.rizmusic.app.data.PlaybackBus
import com.rizmusic.app.data.SettingsStore

/**
 * Inti pemutar musik. MediaSessionService otomatis menjadi foreground service
 * (dengan notifikasi MediaStyle) selama ada pemutaran, sehingga musik tetap jalan
 * saat app ditutup / layar mati. MediaSession menangani lock screen, tombol
 * Bluetooth/headset, dan kontrol notifikasi (Play/Pause/Next/Prev).
 */
class MusicService : MediaSessionService() {

    private var session: MediaSession? = null
    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val settings = SettingsStore(this)

        val exo = ExoPlayer.Builder(this)
            // true = ExoPlayer mengurus audio focus (pause saat telepon / app lain memutar)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            // Pause otomatis saat headset dicabut / Bluetooth terputus
            .setHandleAudioBecomingNoisy(true)
            // Jaga CPU tetap hidup saat layar mati
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player = exo

        // Equalizer menempel ke audio session player
        EqualizerManager.attach(exo.audioSessionId, settings)
        exo.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                EqualizerManager.attach(audioSessionId, settings)
            }
        })

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        session = MediaSession.Builder(this, exo)
            .setCallback(SessionCallback())
            .setSessionActivity(openApp)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(this).apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        )

        // Sleep timer memanggil ini saat waktu habis
        PlaybackBus.pauseAction = { exo.pause() }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** App di-swipe dari recents: lanjut main bila sedang memutar, selain itu hentikan service. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        PlaybackBus.pauseAction = null
        EqualizerManager.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        player = null
        super.onDestroy()
    }

    /** MediaItem dari controller dikirim tanpa URI lengkap; lengkapi dari RequestMetadata. */
    private class SessionCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                val uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri
                if (uri != null) item.buildUpon().setUri(uri).build() else item
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }
}
