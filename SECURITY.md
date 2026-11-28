# Kebijakan Keamanan

## Melaporkan celah keamanan
Buka tab **Security** di repo GitHub ini lalu pilih **Report a vulnerability** (laporan privat),
atau buat Issue tanpa detail eksploit bila tidak sensitif. Sertakan versi aplikasi (Pengaturan > Tentang),
langkah mengulang masalah, dan dampaknya.

## Cakupan
- Aplikasi Android RizMusic (`app/`)
- CLI Termux `app/src/main/assets/rizmusic.sh` dan guardrail AI di dalamnya

## Prinsip desain
- Tanpa izin INTERNET di aplikasi; semua akses jaringan dilakukan Termux atas perintah pengguna.
- Tanpa akun, iklan, analitik, atau pelacak.
- Sinkron database online dan panggilan AI dilakukan Termux atas perintah pengguna, ke alamat yang pengguna isi sendiri.
- Perubahan script oleh AI wajib lolos pemeriksaan guardrail, dibuatkan cadangan, dan dapat dikembalikan ke versi asli.

Penjelasan lengkap untuk pengguna ada di `app/src/main/assets/kebijakan.md` (juga tampil di aplikasi:
Pengaturan > Keamanan & Privasi).
