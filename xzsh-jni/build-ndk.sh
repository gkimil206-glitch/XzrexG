#!/usr/bin/env bash
# Build libxzshjni.so with the Android NDK (PC/CI) for any ABI.
#   ANDROID_NDK_HOME=/path/ndk bash build-ndk.sh [arm64-v8a armeabi-v7a x86 x86_64]
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
API=24
: "${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME}"
BIN="$(ls -d "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin | head -n1)"
ABIS=("$@")
[ ${#ABIS[@]} -gt 0 ] || ABIS=(arm64-v8a armeabi-v7a)
for ABI in "${ABIS[@]}"; do
  case "$ABI" in
    arm64-v8a)   T=aarch64-linux-android ;;
    armeabi-v7a) T=armv7a-linux-androideabi ;;
    x86)         T=i686-linux-android ;;
    x86_64)      T=x86_64-linux-android ;;
    *) echo "unknown ABI $ABI"; exit 1 ;;
  esac
  mkdir -p "$ROOT/out/$ABI"
  "$BIN/${T}${API}-clang++" -std=c++17 -O2 -fPIC -fno-exceptions -fno-rtti -Wall -Wextra -shared -nostdlib++ \
    -Wl,-z,max-page-size=16384 -Wl,--gc-sections -Wl,--build-id=none \
    "$ROOT/jni/xzsh_jni.cpp" -ldl -o "$ROOT/out/$ABI/libxzshjni.so"
  echo "OK $ROOT/out/$ABI/libxzshjni.so"
  if [ ! -f "$ROOT/libs/$ABI/libxzsh.so" ]; then
    "$BIN/${T}${API}-clang" -std=gnu11 -O2 -fPIC -shared -fvisibility=hidden -Wall -Wextra \
      -Wl,-z,max-page-size=16384 -Wl,--build-id=none "$ROOT/compat/xzsh_compat.c" -o "$ROOT/out/$ABI/libxzsh.so"
    echo "OK $ROOT/out/$ABI/libxzsh.so (compat stand-in)"
  fi
  if [ -d "$ROOT/../app/src/main/jniLibs" ]; then
    mkdir -p "$ROOT/../app/src/main/jniLibs/$ABI"
    cp "$ROOT/out/$ABI/libxzshjni.so" "$ROOT/../app/src/main/jniLibs/$ABI/"
    if [ -f "$ROOT/libs/$ABI/libxzsh.so" ]; then cp "$ROOT/libs/$ABI/libxzsh.so" "$ROOT/../app/src/main/jniLibs/$ABI/";
    elif [ -f "$ROOT/out/$ABI/libxzsh.so" ]; then cp "$ROOT/out/$ABI/libxzsh.so" "$ROOT/../app/src/main/jniLibs/$ABI/"; fi
  fi
done
