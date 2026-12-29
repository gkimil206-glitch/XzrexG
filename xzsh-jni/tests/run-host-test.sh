#!/usr/bin/env bash
# Self-test of the JNI wrapper on any Linux/Termux host (fake JNIEnv). Runs twice:
#   1) against a fake libxzsh.so   2) against compat/xzsh_compat.c built as libxzsh.so
set -euo pipefail
cd "$(dirname "$0")"
CXX="${CXX:-c++}"; CC="${CC:-cc}"
mkdir -p ../out/host
$CXX -std=c++17 -O1 -g -Wall -Wextra -fno-exceptions -fno-rtti -I . -o ../out/host/host_test host_test.cpp ../jni/xzsh_jni.cpp -ldl -lpthread
echo "=== fake libxzsh.so"
$CC -shared -fPIC -o ../out/host/libxzsh_fake.so fake_xzsh.c
../out/host/host_test ../out/host/libxzsh_fake.so
echo "=== compat libxzsh.so (xzsh_compat.c)"
$CC -Wall -Wextra -shared -fPIC -fvisibility=hidden -DXZSH_SH='"/bin/sh"' -o ../out/host/libxzsh_compat.so ../compat/xzsh_compat.c
../out/host/host_test ../out/host/libxzsh_compat.so
