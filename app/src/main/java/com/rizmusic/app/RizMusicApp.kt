package com.rizmusic.app

import android.app.Application

/**
 * Kelas Application. Sengaja dibuat minimal: seluruh state pemutar hidup di
 * MusicService, sedangkan pustaka lagu dipindai oleh SongRepository.
 */
class RizMusicApp : Application()
