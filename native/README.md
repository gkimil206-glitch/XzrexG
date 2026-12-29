# libadbxz.so untuk armeabi-v7a (7a)

File `.so` 32-bit harus di-compile dengan NDK. Dua cara:

1. GitHub Actions: unggah proyek ke repo, buka tab Actions, jalankan `build-libadbxz`, lalu unduh artifact `libadbxz-armeabi-v7a`.
2. Di PC Linux dengan NDK: `ANDROID_NDK_HOME=/path/ndk bash native/build-abi.sh armeabi-v7a`.

Hasil: `app/src/main/jniLibs/armeabi-v7a/libadbxz.so`. Build Gradle otomatis memasukkannya.
Tanpa file itu, HP 32-bit tetap bisa membuka aplikasi, hanya ADB internal yang tidak aktif.

## Build otomatis di GitHub (build-native)
Unggah proyek ke repo GitHub, lalu workflow `.github/workflows/build-native.yml` jalan otomatis tiap push ke `native/` atau `xzsh-jni/`
(atau manual: Actions > build-native > Run workflow). Hasilnya:
- artifact `jniLibs-arm64-v8a` dan `jniLibs-armeabi-v7a` berisi `libadbxz.so`, `libxzshjni.so`, `libxzsh.so`;
- artifact `XzrexCore-debug` berisi APK debug yang sudah memuat semua `.so`;
- di branch `main`, `.so` hasil build otomatis di-commit ke `app/src/main/jniLibs`.
`libxzsh.so` asli di `jniLibs` dipakai bila ada; bila tidak ada, dibuat stand-in dari `xzsh-jni/compat/xzsh_compat.c`.
