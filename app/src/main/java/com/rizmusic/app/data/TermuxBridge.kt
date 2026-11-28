package com.rizmusic.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Base64
import androidx.core.content.ContextCompat

/**
 * Jembatan ke Termux lewat RUN_COMMAND (butuh `allow-external-apps=true` di Termux
 * dan izin com.termux.permission.RUN_COMMAND).
 *
 * Setiap perintah dikirim sebagai: bash -c <boot.sh> rizmusic-boot <rizmusic.sh base64> <perintah...>
 * sehingga CLI `rizmusic` selalu terpasang dan sesuai versi aplikasi, tanpa menyalin file manual.
 */
object TermuxBridge {
    const val PACKAGE = "com.termux"
    const val PERMISSION = "com.termux.permission.RUN_COMMAND"
    const val ALLOW_EXTERNAL_CMD =
        "mkdir -p ~/.termux && grep -q '^allow-external-apps' ~/.termux/termux.properties 2>/dev/null " +
            "|| echo 'allow-external-apps=true' >> ~/.termux/termux.properties; termux-reload-settings"
    const val FDROID_URL = "https://f-droid.org/packages/com.termux/"

    private const val ACTION = "com.termux.RUN_COMMAND"
    private const val SERVICE = "com.termux.app.RunCommandService"
    private const val BASH = "/data/data/com.termux/files/usr/bin/bash"
    private const val HOME = "/data/data/com.termux/files/home"

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /**
     * Kirim perintah `rizmusic <cliArgs>` ke Termux.
     * [foreground] true = buka sesi Termux yang terlihat (dipakai setup agar pengguna bisa memberi izin storage).
     */
    fun runCli(context: Context, cliArgs: List<String>, foreground: Boolean): Result<Unit> {
        return try {
            val boot = context.assets.open("boot.sh").bufferedReader().use { it.readText() }
            val script = context.assets.open("rizmusic.sh").use { it.readBytes() }
            val b64 = Base64.encodeToString(script, Base64.NO_WRAP)
            val args = ArrayList<String>()
            args += "-c"
            args += boot
            args += "rizmusic-boot"
            args += b64
            args += cliArgs

            val intent = Intent(ACTION).apply {
                setClassName(PACKAGE, SERVICE)
                putExtra("com.termux.RUN_COMMAND_PATH", BASH)
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", args.toTypedArray())
                putExtra("com.termux.RUN_COMMAND_WORKDIR", HOME)
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", !foreground)
                putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
            }
            ContextCompat.startForegroundService(context, intent)
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(
                IllegalStateException("Izin RUN_COMMAND ditolak. Berikan izinnya, dan pastikan allow-external-apps=true di Termux.")
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Gagal menghubungi Termux: ${e.message}"))
        }
    }
}
