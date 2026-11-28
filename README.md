# RizMusic

Pemutar musik Android offline (Kotlin, Jetpack Compose, Media3 ExoPlayer), tanpa database.
Lagu dibaca dari `/storage/emulated/0/Music/RizMusic/` dan diunduh lewat Termux (yt-dlp).
APK dibuat otomatis oleh GitHub Actions.

## Fitur

- Putar/jeda, berikutnya/sebelumnya, acak, ulangi (mati / satu / semua), seek bar, volume
- Background playback, notifikasi media, lock screen, tombol Bluetooth/headset, audio focus, gapless
- Home grid 2 kolom: Semua Lagu, Terbaru, Paling Sering Diputar, playlist buatan sendiri
- Pencarian realtime (judul, artis, album)
- Layar Sedang Diputar dengan latar blur, sleep timer, tambah ke playlist, bagikan
- **Video pendamping:** MP4 bernama sama dengan MP3 diputar (tanpa suara) menggantikan cover diam
- Equalizer, lanjut otomatis, ganti folder musik
- Lagu baru dari Termux terdeteksi otomatis lewat broadcast `com.rizmusic.RELOAD_LIBRARY`

## Mendapatkan APK

**Paling mudah (cocok dari HP):** tab **Releases** > rilis **RizMusic (build terbaru)** > unduh file `.apk` langsung
(diperbarui otomatis setiap push ke `main`, tanpa ZIP).

**Dari GitHub Actions:** tab **Actions** > pilih run terbaru > bagian **Artifacts** > `RizMusic-apk` (berupa ZIP berisi APK;
bila "Kesalahan Data" saat dibuka, unduh ulang lewat Chrome desktop-mode atau pakai Releases di atas).

**Dari Releases** (saat memberi tag versi):

```bash
git tag v1.1.0
git push origin v1.1.0
```

Workflow membuat Release `v1.1.0` dengan `RizMusic-v1.1.0.apk` + berkas `.sha256` di tab **Releases**.

## Memasang ke GitHub (pertama kali)

1. Buat repo kosong di GitHub (tanpa README/LICENSE), misalnya `RizMusic`.
2. Dari folder project ini:

```bash
git init -b main
git add .
git commit -m "RizMusic"
git remote add origin https://github.com/<username>/RizMusic.git
git push -u origin main
```

   Saat diminta password, pakai **Personal Access Token** (GitHub > Settings > Developer settings > Tokens, izin `repo` dan `workflow`).
3. Buka tab **Actions**. Build pertama memakan waktu sekitar 5 sampai 10 menit; berikutnya lebih cepat karena cache.
4. Jika build gagal, buka run-nya, salin pesan error dari langkah **Build APK debug**, lalu perbaiki dan push lagi.

## Memasang APK

- Izinkan "Pasang aplikasi dari sumber tidak dikenal" untuk aplikasi yang dipakai membuka APK.
- Semua APK dari repo ini ditandatangani dengan `app/debug.keystore` yang sama, jadi versi baru bisa dipasang
  langsung sebagai update tanpa kehilangan data.
- Jika sebelumnya memasang APK hasil build lokal (kunci berbeda), hapus dulu aplikasi lama satu kali.

## Izin saat pertama dibuka

1. **Izinkan audio & notifikasi.**
2. Android 11+: **Buka pengaturan akses semua file**, nyalakan saklar untuk RizMusic, lalu kembali ke app.

Akses semua file dibutuhkan karena file hasil unduhan Termux bukan milik aplikasi ini.
Cocok untuk APK pribadi; Google Play membatasi izin ini.

## Struktur folder musik

```
/storage/emulated/0/Music/RizMusic/
├── audio/    .mp3 .m4a .aac .wav .flac .ogg .opus
├── video/    .mp4 .mkv (pasangan video lagu, atau diputar sendiri bila tanpa pasangan)
├── cover/    cache cover (dibuat otomatis)
└── .nomedia  opsional (Pengaturan > Sembunyikan dari galeri)
```

## Install lagu dari aplikasi (Termux)

Tidak ada lagi script yang dijalankan manual. Semua lewat tombol **Install lagu** (ikon unduh di Home, atau
Pengaturan > Termux & AI):

1. Pasang **Termux dari F-Droid**. Di app: Install lagu > **Siapkan Termux**.
2. Beri izin "Jalankan perintah di Termux", lalu tempel satu perintah di Termux (`allow-external-apps=true`, sekali saja).
3. Tekan **Jalankan setup**: Termux memasang yt-dlp + ffmpeg dan meminta izin penyimpanan.
4. Masukkan URL (dan nama bila mau), pilih MP3 + MP4 / hanya MP3 / hanya MP4, tekan **Unduh**.

Aplikasi mengirim perintah ke Termux, memantau progres, lalu lagu muncul otomatis. MP3 dan MP4 bernama sama;
MP4 jadi video latar di layar Sedang Diputar. Thumbnail asli disimpan di `cover/` sebagai cover lagu.
TikTok diunduh tanpa watermark platform; logo/watermark milik pembuat video **tidak dihapus** dan video tidak dipotong.

CLI `rizmusic` dipasang otomatis oleh aplikasi (satu-satunya file di sisi Termux, asset
`app/src/main/assets/rizmusic.sh`). Bisa juga dipakai langsung di Termux:

```bash
rizmusic download "https://youtu.be/xxxxx"            # MP3 + MP4
rizmusic download -n "Nama Lagu" -a "https://..."     # nama sendiri, hanya MP3 (-v = hanya MP4)
rizmusic log            # lihat log   (-e hanya error, -f ikuti, clear hapus)
rizmusic config set key # API key AI  (juga: config set base|model, config show)
rizmusic repair         # AI memperbaiki script dari log error (minta konfirmasi)
rizmusic restore        # kembalikan script ke versi asli
```

### AI: semua provider, diagnosa, mode mandiri
Opsional dan mati sampai API key diisi (Pengaturan > Pengaturan AI, atau `rizmusic config`). Provider bebas:
OpenAI dan semua API kompatibel (OpenRouter, Groq, DeepSeek, LM Studio, dll.), **Claude**, **Gemini**, dan **Ollama**
(lokal/LAN, tanpa key). Provider dikenali otomatis dari Base URL, atau pilih sendiri (`rizmusic config set provider ...`).
Isi model yang masih tersedia di akunmu (`config set model ...`).

- `rizmusic diagnose`: AI menjelaskan penyebab dan letak error (fungsi/perintah) tanpa mengubah apa pun.
- `rizmusic repair`: AI mengusulkan script perbaikan.
- **Mode mandiri** (`config set auto on`, atau saklar di Pengaturan): unduhan gagal, AI memperbaiki lewat guardrail,
  lalu unduhan diulang satu kali. Tidak ada pengulangan tanpa batas.

AI hanya boleh mengubah script `rizmusic` di Termux, bukan APK.
Setiap usulan diperiksa guardrail (bagian pengaman tak boleh berubah, larangan hapus rekursif, unduh-lalu-jalankan,
akses berkas rahasia, root, tugas terjadwal, host asing, dll.), dicadangkan, dan bisa dikembalikan lewat
**Kembalikan ke normal**. Prompt sistem terenkripsi di dalam script. Detail dan batasannya ada di
`app/src/main/assets/kebijakan.md` (tampil di Pengaturan > Keamanan & Privasi) dan `SECURITY.md`.

### Database lokal dan online
Pustaka lagu dan riwayat unduhan disimpan di SQLite lokal (`rizmusic.db`), jadi daftar lagu tampil seketika saat
app dibuka; file di folder musik tetap sumber kebenaran. Aplikasi tidak punya izin INTERNET.

**Database online (opsional)** menyinkronkan playlist dan hitungan putar antar perangkat (metadata saja, bukan file musik),
lewat Termux ke alamat milikmu: Pengaturan > Database online, atau `rizmusic db push|pull|status`.
- `rest`: satu URL (PUT untuk simpan, GET untuk ambil, JSON), token Bearer opsional
- `supabase`: buat tabel sekali: `create table rizmusic_library(id text primary key, data jsonb);`
- `firebase`: URL Realtime Database (data di `rizmusic/library.json`)

## Build lokal

Kebutuhan: Android Studio terbaru dan JDK 17. Buka folder ini, tunggu Gradle Sync, lalu **Run** atau
**Build > Build APK(s)**. Dengan terminal: `gradle assembleDebug` (Gradle 8.7), hasil di `app/build/outputs/apk/debug/`.

## Pemecahan masalah

| Masalah | Solusi |
|---|---|
| Install lagu "Termux tidak merespons" | Jalankan perintah allow-external-apps di Termux (Siapkan Termux, langkah 3) |
| Script Termux error | Pengaturan > Lihat log, lalu Perbaiki dengan AI atau Kembalikan ke normal |
| Lagu tidak muncul | Pastikan akses semua file aktif, lalu Pengaturan > Pindai ulang pustaka |
| Broadcast Termux tidak berpengaruh | App harus terpasang sebagai `com.rizmusic.app` dan pernah dibuka sekali |
| yt-dlp gagal | `pkg upgrade yt-dlp` atau `pip install -U yt-dlp` |
| Notifikasi media tidak muncul | Izinkan notifikasi untuk RizMusic di pengaturan Android |
| Musik berhenti di HP tertentu | Matikan optimasi baterai untuk RizMusic |
| Equalizer kosong | Putar satu lagu dulu |
| "App not installed" saat update | Kunci tanda tangan berbeda: hapus versi lama lalu pasang lagi |

## Struktur kode

```
.github/workflows/build-apk.yml   build APK + Release
app/src/main/java/com/rizmusic/app/
├── MainActivity.kt, RizMusicApp.kt
├── service/    MusicService, LibraryReloadReceiver, EqualizerManager
├── data/       Song, SongRepository, SongDb, SettingsStore, SecretBox, TermuxBridge, PlaybackBus
├── viewmodel/  PlayerViewModel
└── ui/         RizMusicRoot, theme/, components/, screens/
app/src/main/assets/              rizmusic.sh (CLI Termux), boot.sh (pemasang), kebijakan.md
tests/                            test-rizmusic-cli.sh (dijalankan di GitHub Actions)
```
