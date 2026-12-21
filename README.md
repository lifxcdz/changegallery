# Galeri by alifdiaz

Galeri Android (Kotlin) dengan tampilan ala iOS, pemutar **Foto Live** (Motion Photo), dan bisa dipakai sebagai **pemilih foto** oleh app lain.

## Fitur

- Grid foto/video dengan judul besar dan segmented control (Semua / Foto Live / Video), mode terang dan gelap.
- Foto Live ditandai badge **LIVE**. Tekan lama foto (atau tekan tombol LIVE di atas) untuk memutar videonya.
- Penampil foto dengan geser kiri/kanan, ketuk untuk menyembunyikan bar atas, dan pemutar video.
- Jadi pemilih foto: muncul di daftar saat app lain meminta pilih foto/video (`GET_CONTENT`, `PICK`, `OPEN_DOCUMENT`), mendukung pilih satu atau banyak.
- Bisa dipilih sebagai app "Buka dengan" untuk foto/video (`VIEW`).

## Cara membangun APK

**GitHub Actions (tanpa install apa pun):** upload folder ini ke repo GitHub, lalu buka tab Actions dan jalankan "Build APK". APK ada di Artifacts.

**Android Studio:** File, Open, pilih folder ini, tunggu sync, lalu Run.

## Catatan

- Format Foto Live yang dikenali: Motion Photo Android (Google Pixel, Samsung, Xiaomi, dll.) dan format lama Google (MicroVideo).
- Foto Live iPhone (HEIC + MOV terpisah) tidak terbaca.
- Galeri bawaan HP tidak bisa diganti. Untuk menjadikan app ini pemilih utama, pilih "Selalu" saat Android menanyakan app mana yang dipakai.
- App yang memakai Photo Picker bawaan Android 13+ akan membuka pemilih sistem, bukan app ini.
- Banyak app (misalnya WhatsApp) membuang video di dalam foto saat mengirim, jadi penerima hanya melihat foto biasa.
- Belum ada zoom cubit di penampil.
