Xzrex - Android Studio project (no AppCompat, no AndroidX)

REQUIREMENTS
- Android Studio Hedgehog (2023.1.1) or newer. Its bundled JDK 17 is required by AGP 8.2.2 / Gradle 8.2.
- Android SDK Platform 34. minSdk 24, targetSdk 34, package com.xzrex.c.

OPEN AND RUN
1. File > Open > select this folder (the one that contains settings.gradle).
2. Wait for Gradle sync. Let Android Studio create the Gradle wrapper if it asks.
3. Run on a device or emulator. (Release build: Build > Generate Signed Bundle / APK.)

NATIVE LIBRARIES (app/src/main/jniLibs/<abi>/)
arm64-v8a  libadbxz.so   internal ADB pairing         (included)
arm64-v8a  libxzsh.so    xzsh shell                   (included)
arm64-v8a  libxzshjni.so JNI wrapper for xzsh         (build it, see below)
arm64-v8a  libc++_shared.so  needed by libxzsh.so     (copy from Termux/NDK)
armeabi-v7a  libxzshjni.so + libxzsh.so (compat stand-in)  (build it, see below)

Build the missing .so files in Termux (instructions and sources are in xzsh-jni/):
    cd xzsh-jni && bash build-termux.sh
The script copies the results into app/src/main/jniLibs/ automatically when it runs inside this
project. Without these files the app still runs; Xzsh.available() is just false.

FIREBASE (no library)
Fb.java talks to the Realtime Database over REST. In the Firebase console: enable Authentication >
Anonymous, and set rules that allow authenticated users to read/write "users". Package name
com.xzrex.c is registered in google-services.json (not needed by this project).

NOTES
- All Activities extend android.app.Activity.
- Games are detected from installed apps (game category / flag / list of popular games).
- .github/workflows/build-libadbxz.yml builds libadbxz.so on GitHub Actions (optional).

START / OUTPUT (Activation Center)
- Start (Quick Start, Manual Pairing, Pair) opens StarterActivity: live output like the Shizuku starter, with Copy / Stop / Retry.
- Flow: Wireless debugging on? -> connect with the saved key (pairing is detected automatically and saved) ->
  if not paired: pairing notification (enter the 6-digit code) -> start Shizuku through ADB if installed -> ask Shizuku permission.
- Saved in SharedPreferences: ino_adb (paired, host, port, key), xzrex_act (last log, last result, time), xzrex_cfg (tab, OTG mode).

ADB / XZREX.SH
- Start (Activation Center) membuat otomatis /sdcard/Android/data/com.xzrex.c/xzrex.sh (TERENKRIPSI AES-GCM) dan xz.md (catatan teks).
  xzrex.sh dijalankan Xzrex lewat ADB wireless: memberi izin (WRITE_SECURE_SETTINGS, appops) dan mengaktifkan aksesibilitas Macro.
  Matikan pengaktifan aksesibilitas otomatis: SharedPreferences xzrex_act, key auto_a11y = false.
- Deteksi mode: Shizuku (berjalan + izin) atau ADB Xzrex. Tampil di Activation Center dan di log Start.
- ADB Xzrex otomatis dianggap MATI setelah HP di-restart (dibandingkan dengan boot_count). Ketuk Start lagi.

GAME SPACE
- Daftar game di kiri, info + tombol MULAI di kanan bawah. Tombol sliders (kanan atas) = ganti wallpaper (gambar disimpan di filesDir/gs_bg.jpg), atur redup, hapus.

MACRO
- Editor tombol G dan kartu Macro bertema emas: Button Color, Main Button Size, Stroke Width, Button Opacity, Interval.

Pengaturan URL beli dan dialog update (baru, belum dibuild/diuji)
- Aplikasi Xzrex membaca config/contactUrl dan config/update dari Realtime Database. Tombol "Dapatkan" di Profile membuka URL itu; bila kosong dipakai https://wa.me/c/6285137591587.
- Aplikasi admin punya tombol "Update" di atas daftar: isi URL beli, atau kirim dialog update (judul, pesan, teks tombol, URL https). Dialog tampil sekali per pengguna.
- Hanya URL https:// yang diterima.

#Rules
- database.rules.open.json: sama seperti sebelumnya + config terbuka. Siapa pun yang tahu URL database bisa mengubah plan, URL beli, dan dialog update. Hanya untuk uji coba.
- database.rules.secure.json (disarankan): tulis plan, until, dan config hanya untuk akun admin. Langkah: (1) Firebase Console > Authentication > aktifkan Anonymous dan Email/Password; (2) buat satu pengguna email/password admin; (3) ganti ADMIN_EMAIL_DI_SINI di rules dengan email itu lalu Publish; (4) isi ADMIN_EMAIL dan ADMIN_PASSWORD di Api.java aplikasi admin. Simpan APK admin dengan rapat karena kredensialnya ada di dalamnya.
