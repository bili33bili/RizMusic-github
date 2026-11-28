package com.rizmusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rizmusic.app.ui.components.AppDialogHost
import com.rizmusic.app.ui.components.LoadingOverlay
import com.rizmusic.app.ui.components.MiniPlayer
import com.rizmusic.app.ui.screens.HomeScreen
import com.rizmusic.app.ui.screens.NowPlayingScreen
import com.rizmusic.app.ui.screens.SearchScreen
import com.rizmusic.app.ui.screens.SettingsScreen
import com.rizmusic.app.ui.theme.Riz
import com.rizmusic.app.viewmodel.PlayerViewModel

private enum class Screen { Home, Search, Settings }

/** Akar UI: Home / Search / Settings + mini player + layar Now Playing (overlay). */
@Composable
fun RizMusicRoot(vm: PlayerViewModel) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }

    // Pindai pustaka begitu layar ini tampil (izin sudah diberikan)
    LaunchedEffect(Unit) { vm.rescan() }

    BackHandler(enabled = showPlayer) { showPlayer = false }
    BackHandler(enabled = !showPlayer && screen != Screen.Home) { screen = Screen.Home }

    Box(Modifier.fillMaxSize().background(Riz.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (screen) {
                    Screen.Home -> HomeScreen(
                        vm = vm,
                        onSearch = { vm.withBusy("Membuka pencarian…", 250L) { screen = Screen.Search } },
                        onSettings = { vm.withBusy("Membuka pengaturan…", 250L) { screen = Screen.Settings } }
                    )

                    Screen.Search -> SearchScreen(vm = vm, onBack = { screen = Screen.Home })
                    Screen.Settings -> SettingsScreen(vm = vm, onBack = { screen = Screen.Home })
                }
            }
            MiniPlayer(vm = vm, onOpen = { showPlayer = true })
        }

        AnimatedVisibility(
            visible = showPlayer,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlayingScreen(vm = vm, onClose = { showPlayer = false })
        }

        AppDialogHost(vm)

        // Loading: saat app pertama memuat pustaka, atau saat ada aksi (bagikan, buka layar, dll.)
        val busyLabel = vm.busy ?: if (vm.isScanning && vm.songs.isEmpty()) "Memuat pustaka…" else null
        if (busyLabel != null) LoadingOverlay(busyLabel)
    }
}
