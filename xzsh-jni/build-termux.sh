#!/data/data/com.termux/files/usr/bin/bash
# Build libxzshjni.so for arm64-v8a and armeabi-v7a directly in Termux.
#   bash build-termux.sh                 -> both ABIs
#   bash build-termux.sh arm64-v8a       -> one ABI
#   INSTALL_DIR=/path/jniLibs bash build-termux.sh   -> copy results there (default: ../app/src/main/jniLibs if it exists)
# The wrapper loads libxzsh.so with dlopen(), so no libxzsh.so is needed to build it.
# For an ABI without a real libs/<abi>/libxzsh.so (armeabi-v7a), a compat libxzsh.so is built from compat/xzsh_compat.c.
set -uo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
API=24
OUT="$ROOT/out"
ABIS=("$@")
[ ${#ABIS[@]} -gt 0 ] || ABIS=(arm64-v8a armeabi-v7a)

[ "$(uname -o 2>/dev/null)" = "Android" ] || { echo "ERROR: run this inside Termux (use build-ndk.sh on a PC)."; exit 1; }
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"

need_multilib=0
for a in "${ABIS[@]}"; do [ "$a" = "armeabi-v7a" ] && need_multilib=1; done
echo "== installing packages"
pkg install -y clang lld >/dev/null || { echo "ERROR: pkg install clang lld failed"; exit 1; }
[ $need_multilib -eq 1 ] && { pkg install -y ndk-multilib >/dev/null 2>&1 || echo "WARN: ndk-multilib not installed, armeabi-v7a may fail"; }

# ---- find jni.h
INC=()
if [ ! -f "$PREFIX/include/jni.h" ]; then
  pkg install -y ndk-sysroot >/dev/null 2>&1 || true
fi
if [ ! -f "$PREFIX/include/jni.h" ]; then
  J="$(find "$PREFIX" -name jni.h 2>/dev/null | head -n1)"
  if [ -z "$J" ]; then
    echo "jni.h not found, installing openjdk-17 (headers only) ..."
    pkg install -y openjdk-17 >/dev/null 2>&1 || true
    J="$(find "$PREFIX" -name jni.h 2>/dev/null | head -n1)"
  fi
  [ -n "$J" ] || { echo "ERROR: jni.h not found. Build on a PC with build-ndk.sh."; exit 1; }
  INC+=(-I"$(dirname "$J")")
  MD="$(find "$(dirname "$J")" -name jni_md.h 2>/dev/null | head -n1)"
  [ -z "$MD" ] || INC+=(-I"$(dirname "$MD")")
fi

elf_check() {  # $1=file $2=abi
  local cls mach want_cls want_mach
  cls="$(od -An -tu1 -j4 -N1 "$1" | tr -d ' ')"
  mach="$(od -An -tu2 -j18 -N2 "$1" | tr -d ' ')"
  case "$2" in
    arm64-v8a)   want_cls=2; want_mach=183 ;;
    armeabi-v7a) want_cls=1; want_mach=40 ;;
  esac
  [ "$cls" = "$want_cls" ] && [ "$mach" = "$want_mach" ]
}

built=()
failed=()
for ABI in "${ABIS[@]}"; do
  case "$ABI" in
    arm64-v8a)   TARGET="aarch64-linux-android$API" ;;
    armeabi-v7a) TARGET="armv7a-linux-androideabi$API" ;;
    *) echo "unknown ABI: $ABI"; failed+=("$ABI"); continue ;;
  esac
  echo "== $ABI ($TARGET)"
  mkdir -p "$OUT/$ABI"
  FLAGS=(--target="$TARGET" -fuse-ld=lld -std=c++17 -O2 -fPIC -fno-exceptions -fno-rtti -Wall -Wextra
         -shared -nostdlib++ -Wl,-z,max-page-size=16384 -Wl,--gc-sections -Wl,--build-id=none)
  if clang++ "${FLAGS[@]}" "${INC[@]}" "$ROOT/jni/xzsh_jni.cpp" -ldl -o "$OUT/$ABI/libxzshjni.so" ||
     clang++ "${FLAGS[@]}" "${INC[@]}" "$ROOT/jni/xzsh_jni.cpp" -o "$OUT/$ABI/libxzshjni.so"; then
    if elf_check "$OUT/$ABI/libxzshjni.so" "$ABI"; then
      echo "   OK  $OUT/$ABI/libxzshjni.so"
      built+=("$ABI")
      # No real libxzsh.so for this ABI (only arm64 exists)? Build the compat stand-in.
      if [ ! -f "$ROOT/libs/$ABI/libxzsh.so" ]; then
        if clang --target="$TARGET" -fuse-ld=lld -std=gnu11 -O2 -fPIC -shared -fvisibility=hidden -Wall -Wextra \
             -Wl,-z,max-page-size=16384 -Wl,--build-id=none "$ROOT/compat/xzsh_compat.c" -o "$OUT/$ABI/libxzsh.so" &&
           elf_check "$OUT/$ABI/libxzsh.so" "$ABI"; then
          echo "   OK  $OUT/$ABI/libxzsh.so  (compat stand-in: cd/export/exit + /system/bin/sh)"
        else
          rm -f "$OUT/$ABI/libxzsh.so"
          echo "   WARN: compat libxzsh.so failed for $ABI"
          failed+=("$ABI-compat")
        fi
      fi
    else
      echo "   ERROR: output is not a valid $ABI ELF"; failed+=("$ABI")
    fi
  else
    echo "   ERROR: compile failed for $ABI"; failed+=("$ABI")
  fi
done

# ---- install into jniLibs
DEST="${INSTALL_DIR:-}"
[ -n "$DEST" ] || { [ -d "$ROOT/../app/src/main/jniLibs" ] && DEST="$ROOT/../app/src/main/jniLibs"; }
if [ -n "$DEST" ]; then
  for ABI in "${built[@]}"; do
    mkdir -p "$DEST/$ABI"
    cp "$OUT/$ABI/libxzshjni.so" "$DEST/$ABI/"
    if [ -f "$ROOT/libs/$ABI/libxzsh.so" ]; then
      cp "$ROOT/libs/$ABI/libxzsh.so" "$DEST/$ABI/"
      # the original xzsh needs libc++_shared.so
      if [ -f "$PREFIX/lib/libc++_shared.so" ] && [ ! -f "$DEST/$ABI/libc++_shared.so" ]; then
        cp "$PREFIX/lib/libc++_shared.so" "$DEST/$ABI/"
      fi
    elif [ -f "$OUT/$ABI/libxzsh.so" ]; then
      cp "$OUT/$ABI/libxzsh.so" "$DEST/$ABI/"
    fi
    echo "installed -> $DEST/$ABI/"
  done
fi

# ---- command line test tool (native ABI only)
if clang++ -std=c++17 -O2 -Wall -Wextra "$ROOT/jni/xzsh_cli.cpp" -ldl -o "$OUT/xzsh_cli" 2>/dev/null; then
  echo "test tool: $OUT/xzsh_cli --lib /path/libxzsh.so \"echo hi\""
fi

echo
echo "built : ${built[*]:-none}"
echo "failed: ${failed[*]:-none}"
[ ${#failed[@]} -eq 0 ] || echo "Tip: if armeabi-v7a fails in Termux, use GitHub Actions or build-ndk.sh on a PC."
[ ${#built[@]} -gt 0 ]
