#!/data/data/com.termux/files/usr/bin/bash
# Build libadbxz.so armeabi-v7a (7a) di Termux 64-bit lewat cross-compile (ndk-multilib).
# Pakai: bash native/build-termux-v7a.sh
set -e
cd "$(dirname "$0")"
pkg update -y
pkg install -y clang lld cmake ninja git ndk-multilib

T="--target=armv7a-linux-androideabi24"
[ -d boringssl ] || git clone --depth 1 https://boringssl.googlesource.com/boringssl

if [ -z "$(find bssl-v7a -name libcrypto.a 2>/dev/null | head -n1)" ]; then
  cmake -S boringssl -B bssl-v7a -G Ninja -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_SYSTEM_NAME=Linux -DCMAKE_SYSTEM_PROCESSOR=arm \
    -DCMAKE_C_COMPILER=clang -DCMAKE_CXX_COMPILER=clang++ \
    -DCMAKE_C_FLAGS="$T -Os -fPIC" -DCMAKE_CXX_FLAGS="$T -Os -fPIC" \
    -DCMAKE_EXE_LINKER_FLAGS="-fuse-ld=lld" -DCMAKE_SHARED_LINKER_FLAGS="-fuse-ld=lld" \
    -DOPENSSL_NO_ASM=1
  ninja -C bssl-v7a crypto
fi
LIBCRYPTO=$(find bssl-v7a -name libcrypto.a | head -n1)

mkdir -p out/armeabi-v7a
clang++ $T -fuse-ld=lld -std=c++17 -Os -fPIC -shared -fno-exceptions -fno-rtti -fvisibility=hidden \
  -ffunction-sections -fdata-sections -Iboringssl/include jni/ino_adb.cpp "$LIBCRYPTO" \
  -static-libstdc++ -Wl,--gc-sections -Wl,--strip-all -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 \
  -DINO_NO_LOG -o out/armeabi-v7a/libadbxz.so
file out/armeabi-v7a/libadbxz.so
if [ -d "$HOME/storage/downloads" ]; then
  mkdir -p "$HOME/storage/downloads/libadbxz/armeabi-v7a"
  cp out/armeabi-v7a/libadbxz.so "$HOME/storage/downloads/libadbxz/armeabi-v7a/"
  echo "Disalin ke Download/libadbxz/armeabi-v7a/libadbxz.so"
fi
