#!/usr/bin/env bash
# Build libadbxz.so untuk satu ABI memakai Android NDK (cross-compile, tanpa perlu HP 32-bit).
# Pakai:  ANDROID_NDK_HOME=/path/ke/ndk bash native/build-abi.sh armeabi-v7a
#         ANDROID_NDK_HOME=/path/ke/ndk bash native/build-abi.sh arm64-v8a
set -euo pipefail
ABI="${1:-armeabi-v7a}"
API=24
cd "$(dirname "$0")"
: "${ANDROID_NDK_HOME:?isi ANDROID_NDK_HOME}"

case "$ABI" in
  armeabi-v7a) TRIPLE=armv7a-linux-androideabi ;;
  arm64-v8a)   TRIPLE=aarch64-linux-android ;;
  x86)         TRIPLE=i686-linux-android ;;
  x86_64)      TRIPLE=x86_64-linux-android ;;
  *) echo "ABI tidak dikenal: $ABI"; exit 1 ;;
esac

BIN="$(ls -d "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin | head -n1)"
[ -d boringssl ] || git clone --depth 1 https://boringssl.googlesource.com/boringssl

cmake -S boringssl -B "bssl-$ABI" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI="$ABI" -DANDROID_PLATFORM="android-$API" -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_C_FLAGS="-Os -fPIC -ffunction-sections -fdata-sections" \
  -DCMAKE_CXX_FLAGS="-Os -fPIC -ffunction-sections -fdata-sections"
ninja -C "bssl-$ABI" crypto

OUT="../app/src/main/jniLibs/$ABI"
mkdir -p "$OUT"
"$BIN/${TRIPLE}${API}-clang++" -std=c++17 -Os -fPIC -shared -fno-exceptions -fno-rtti -fvisibility=hidden \
  -ffunction-sections -fdata-sections -Iboringssl/include jni/ino_adb.cpp "bssl-$ABI/libcrypto.a" \
  -static-libstdc++ -Wl,--gc-sections -Wl,--strip-all -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 \
  -llog -o "$OUT/libadbxz.so"
ls -l "$OUT/libadbxz.so"
