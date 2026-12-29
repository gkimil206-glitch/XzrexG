# xzsh JNI wrapper package

Wraps `libxzsh.so` (the xzsh mini shell) for Android apps.

```
jni/xzsh_jni.cpp      JNI wrapper (loads libxzsh.so with dlopen, no link-time dependency)
jni/xzsh_cli.cpp      command-line tester for Termux
compat/xzsh_compat.c  stand-in libxzsh.so for ABIs without the original (armeabi-v7a)
libs/arm64-v8a/       the original libxzsh.so (arm64)
java/com/xzrex/c/Xzsh.java   Java API (package com.xzrex.c)
build-termux.sh       build in Termux (arm64-v8a + armeabi-v7a)
build-ndk.sh          build with the NDK on a PC / CI (any ABI)
CMakeLists.txt        optional Gradle externalNativeBuild
tests/                host self-test (fake JNIEnv + fake libxzsh.so)
```

## Build in Termux
```
cd xzsh-jni
bash build-termux.sh                # both ABIs
bash build-termux.sh arm64-v8a      # one ABI
```
Output: `out/<abi>/libxzshjni.so`, copied to `../app/src/main/jniLibs/<abi>/` when that folder exists
(or set `INSTALL_DIR`). armeabi-v7a is cross-compiled with `ndk-multilib`; if that fails in Termux,
use `build-ndk.sh` on a PC or CI.

## ABI support
| ABI | libxzshjni.so (this package) | libxzsh.so |
|-----|------------------------------|------------|
| arm64-v8a | builds | the file you have is arm64 |
| armeabi-v7a | builds | no original 32-bit xzsh exists, so `compat/xzsh_compat.c` is built as a stand-in `libxzsh.so` (cd/export/exit + `/system/bin/sh`; no bot/pkg extras) |

`Xzsh.version()` returns `compat-1.0 (sh)` when the stand-in is loaded and the real version (for example `1.0.0`) on arm64.
If a library is missing for the device ABI, `Xzsh.available()` is false and `Xzsh.exec()` returns a message
such as `xzsh unavailable: dlopen libxzsh.so failed: ...`; nothing crashes.

## Files per ABI in jniLibs
`libxzshjni.so`, `libxzsh.so`, and `libc++_shared.so` (libxzsh.so needs it).

## Java use
```java
Xzsh.load(context);                         // once, e.g. in Application/Activity
Xzsh.Result r = Xzsh.exec("ls -l");         // background thread
String text = r.output; int code = r.code;
```

## Behaviour
* stdout+stderr are captured; stdin is /dev/null during a call.
* One call at a time (fd 0/1/2 are process-wide). Output is capped at 8 MB.
* Background jobs started by a command are not killed when the call returns; their later output is
  discarded.
* `xzsh_init` is assumed to take no arguments (verified only by reading the machine code).

## Self-test (any Linux or Termux)
```
bash tests/run-host-test.sh
```
Checks error paths, capture, 20 MB output, stdin, background job survival, 8 concurrent calls.
