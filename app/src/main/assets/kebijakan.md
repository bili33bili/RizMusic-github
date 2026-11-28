# Keamanan & Privasi RizMusic

## Ringkasan
RizMusic tidak punya server, akun, iklan, analitik, atau pelacak. Tidak ada data yang dikirim ke pengembang.
Aplikasi ini tidak meminta izin INTERNET, jadi aplikasinya sendiri tidak bisa mengirim data lewat internet.
Kodenya terbuka di GitHub, dan APK dibuat otomatis oleh GitHub Actions dari kode itu.

## Izin yang dipakai dan alasannya
Akses semua file: membaca musik di folder Music/RizMusic yang diunduh Termux. App hanya memindai folder musik yang kamu pilih.
Audio dan video: membaca file musik dan video.
Notifikasi, layanan latar, dan WAKE_LOCK: kontrol pemutaran saat layar mati.
Pengaturan audio: equalizer.
Jalankan perintah di Termux: hanya mengirim perintah rizmusic ke Termux saat kamu menekan Unduh, Setup, Perbaiki, atau Kembalikan. Izin ini kamu setujui sendiri dan bisa dicabut kapan saja di pengaturan Android.

## Data di perangkat
Pustaka lagu (database SQLite), playlist, jumlah putar, dan pengaturan disimpan di penyimpanan privat aplikasi.
Menghapus data aplikasi menghapus semuanya; file musik di folder musik tidak ikut terhapus.
API key AI disimpan terenkripsi (Android Keystore) di aplikasi. Salinannya di Termux ada di ~/.rizmusic/config (izin 600, teks biasa, di penyimpanan privat Termux). Hapus dengan Pengaturan AI atau perintah: rizmusic config unset key

## Database online (opsional)
Mati sampai kamu mengaturnya (REST, Supabase, atau Firebase milikmu sendiri).
Yang dikirim: judul, artis, album, durasi, playlist, dan hitungan putar. File musik dan video tidak pernah dikirim.
Pengiriman dilakukan Termux ke alamat yang kamu isi; aplikasi sendiri tidak punya izin internet. Key database disimpan terenkripsi di app dan di Termux (izin 600).
Mengambil data dari online hanya menggabungkan playlist dan hitungan putar; tidak menghapus apa pun di perangkatmu.

## Unduhan
Unduhan dilakukan Termux (yt-dlp) langsung dari situs sumber ke perangkatmu, tidak lewat server RizMusic.
Unduh hanya konten yang kamu berhak simpan.
Untuk TikTok dipakai aliran tanpa watermark platform. Logo atau watermark yang dipasang pemilik video tidak dihapus, dipotong, atau dikaburkan.

## AI perbaikan (opsional)
Mati sampai kamu mengisi API key (Ollama lokal boleh tanpa key) dan menekan Diagnosa AI atau Perbaiki dengan AI.
Penyedia AI bebas: OpenAI dan semua API yang kompatibel, Claude, Gemini, atau Ollama.
Diagnosa AI hanya menjelaskan letak error dan tidak mengubah apa pun.
Mode mandiri (mati secara bawaan): jika unduhan gagal, AI memperbaiki script lewat guardrail yang sama lalu mencoba ulang satu kali. Tidak pernah berulang tanpa batas.
Yang dikirim ke penyedia API pilihanmu: log error terakhir dan teks script rizmusic. Tidak ada API key, file musik, atau data pribadi lain.
AI hanya boleh mengubah satu file: script rizmusic di Termux. AI tidak bisa mengubah APK, karena Android tidak mengizinkan aplikasi mengubah dirinya sendiri.
Guardrail memeriksa setiap usulan AI sebelum diterapkan: bagian pengaman tidak boleh berubah; dilarang hapus rekursif, unduh-lalu-jalankan, kode dinamis, akses berkas rahasia, root, tugas terjadwal, data pribadi Termux:API, dan host yang tidak dikenal. Usulan yang gagal diperiksa tidak diterapkan.
Cadangan dibuat otomatis, dan Kembalikan ke normal memulihkan versi asli bawaan aplikasi.
Prompt sistem AI dienkripsi di dalam script agar tidak berubah tanpa sengaja; ini pengaburan, bukan rahasia kuat. Guardrail adalah pemeriksaan otomatis, bukan jaminan mutlak. Untuk kendali penuh, jalankan rizmusic repair di Termux tanpa opsi --yes agar kamu bisa membaca perubahannya sebelum menerapkan.

## Verifikasi APK
Setiap rilis disertai berkas SHA-256 di halaman Releases GitHub.
APK ditandatangani dengan kunci debug publik yang ada di repo, supaya update bisa menimpa versi sebelumnya. Karena kuncinya publik, pasang APK hanya dari repo atau Releases milikmu sendiri.

## Melapor masalah
Lihat SECURITY.md di repo.
