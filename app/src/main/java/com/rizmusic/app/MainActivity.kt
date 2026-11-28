package com.rizmusic.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.rizmusic.app.ui.RizMusicRoot
import com.rizmusic.app.ui.screens.PermissionScreen
import com.rizmusic.app.ui.theme.RizTheme
import com.rizmusic.app.viewmodel.PlayerViewModel

class MainActivity : ComponentActivity() {

    private val vm: PlayerViewModel by viewModels()

    /** true bila izin akses file sudah cukup untuk membaca Music/RizMusic. */
    private var hasAccess by mutableStateOf(false)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refreshAccess()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        refreshAccess()

        setContent {
            RizTheme {
                if (hasAccess) {
                    RizMusicRoot(vm)
                } else {
                    PermissionScreen(
                        needsAllFilesAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
                        onRequestBasic = ::requestBasicPermissions,
                        onRequestAllFiles = ::openAllFilesSettings
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAccess() // pengguna mungkin baru kembali dari layar pengaturan izin
        vm.refreshVolume()
    }

    private fun refreshAccess() {
        hasAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    /** Izin runtime biasa: audio (Android 13+) / storage (lama) dan notifikasi. */
    private fun requestBasicPermissions() {
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= 29) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }.filter { !granted(it) }

        if (wanted.isEmpty()) refreshAccess() else permissionLauncher.launch(wanted.toTypedArray())
    }

    /** Android 11+: buka layar "akses semua file" khusus aplikasi ini. */
    private fun openAllFilesSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}
