// Host self-test for xzsh_jni.cpp (fake JNIEnv + fake libxzsh.so). Run: bash tests/run-host-test.sh
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>
#include "jni.h"

extern "C" {
jboolean Java_com_xzrex_c_Xzsh_nInit(JNIEnv *, jclass, jstring);
jbyteArray Java_com_xzrex_c_Xzsh_nExec(JNIEnv *, jclass, jstring, jintArray);
jstring Java_com_xzrex_c_Xzsh_nLastError(JNIEnv *, jclass);
jstring Java_com_xzrex_c_Xzsh_nVersion(JNIEnv *, jclass);
}

struct Out { char *data; int len; int code; };
static pthread_mutex_t gm = PTHREAD_MUTEX_INITIALIZER;
static thread_local Out *cur;
jstring JNIEnv::NewStringUTF(const char *c) { return (jstring) strdup(c); }
void JNIEnv::SetIntArrayRegion(jintArray, jsize, jsize, const jint *b) { cur->code = *b; }
jbyteArray JNIEnv::NewByteArray(jsize n) { cur->len = n; cur->data = (char *) malloc(n + 1); cur->data[n] = 0; return cur->data; }
void JNIEnv::SetByteArrayRegion(jbyteArray, jsize, jsize l, const jbyte *b) { memcpy(cur->data, b, l); }

static Out run(const char *cmd) {
    JNIEnv env; Out o = {nullptr, 0, -999}; cur = &o;
    Java_com_xzrex_c_Xzsh_nExec(&env, nullptr, (jstring) cmd, (jintArray) 1);
    return o;
}
static int fails = 0;
#define CHECK(c, msg) do { if (!(c)) { printf("FAIL: %s\n", msg); fails++; } else printf("ok:   %s\n", msg); } while (0)

static void *worker(void *a) {
    char cmd[64]; snprintf(cmd, sizeof cmd, "echo T%ld; exit %ld", (long) a, (long) a);
    Out o = run(cmd);
    char want[16]; snprintf(want, sizeof want, "T%ld\n", (long) a);
    if (!o.data || strcmp(o.data, want) != 0 || o.code != (int) (long) a) { pthread_mutex_lock(&gm); fails++; printf("FAIL: thread %ld\n", (long) a); pthread_mutex_unlock(&gm); }
    return nullptr;
}

int main(int argc, char **argv) {
    JNIEnv env;
    // 1. wrong path -> error, no crash
    cur = new Out{nullptr, 0, 0};
    jboolean bad = Java_com_xzrex_c_Xzsh_nInit(&env, nullptr, (jstring) "/nonexistent/libxzsh_none.so");
    CHECK(!bad, "missing library is reported as failure");
    CHECK(strlen((const char *) Java_com_xzrex_c_Xzsh_nLastError(&env, nullptr)) > 0, "error message is set");
    { Out o = run("echo x"); CHECK(o.code == -1, "exec before init returns -1"); }
    // 2. real (fake) lib
    const char *lib = argc > 1 ? argv[1] : "./libxzsh.so";
    CHECK(Java_com_xzrex_c_Xzsh_nInit(&env, nullptr, (jstring) lib), "init with fake libxzsh.so");
    const char *ver = (const char *) Java_com_xzrex_c_Xzsh_nVersion(&env, nullptr);
    CHECK(!strcmp(ver, "fake-1.0") || !strncmp(ver, "compat-1.0", 10), "version");
    bool compat = !strncmp(ver, "compat-1.0", 10);
    { Out o = run("echo halo; echo err 1>&2; exit 3"); CHECK(o.code == 3 && o.data && !strcmp(o.data, "halo\nerr\n"), "stdout+stderr captured, exit code 3"); }
    { Out o = run("seq 1 300000"); CHECK(o.code == 0 && o.len > 1500000, "large output (>1.5MB) without deadlock"); }
    { Out o = run("yes | head -c 20000000"); CHECK(o.code == 0 && o.len <= 8 * 1024 * 1024, "output capped at 8MB, no hang"); }
    { Out o = run("cat; echo after-stdin"); CHECK(o.data && !strcmp(o.data, "after-stdin\n"), "stdin is /dev/null (no blocking)"); }
    { Out o = run("echo -n"); CHECK(o.code == 0 && o.len == 0, "empty output"); }
    if (compat) {
        { Out o = run("cd /tmp"); CHECK(o.code == 0, "compat: cd /tmp"); }
        { Out o = run("pwd"); CHECK(o.data && !strcmp(o.data, "/tmp\n"), "compat: cwd persists between calls"); }
        { Out o = run("cd /nonexistent_dir_x"); CHECK(o.code == 1 && o.data && strstr(o.data, "no such directory"), "compat: cd error"); }
        { Out o = run("export XZ_T=hello"); CHECK(o.code == 0, "compat: export"); }
        { Out o = run("echo $XZ_T"); CHECK(o.data && !strcmp(o.data, "hello\n"), "compat: exported variable visible"); }
        { Out o = run("exit 5"); CHECK(o.code == 5, "compat: exit builtin returns code"); }
        { Out o = run("false"); CHECK(o.code == 1, "compat: exit status of sh"); }
        { Out o = run("kill -9 $$"); CHECK(o.code == 137, "compat: killed child -> 128+signal"); }
    }
    // 3. background job must survive after the call returns (no SIGPIPE) and not hang the call
    unlink("/tmp/xzsh_bg_flag");
    { Out o = run("(sleep 1; echo late; echo done > /tmp/xzsh_bg_flag) & echo started"); CHECK(o.data && !strcmp(o.data, "started\n"), "background job: call returns immediately"); }
    sleep(2);
    struct stat st; CHECK(stat("/tmp/xzsh_bg_flag", &st) == 0, "background job still alive after call (no SIGPIPE)");
    // 4. concurrency
    pthread_t th[8]; for (long i = 0; i < 8; i++) pthread_create(&th[i], nullptr, worker, (void *) (i + 1));
    for (int i = 0; i < 8; i++) pthread_join(th[i], nullptr);
    CHECK(fails == 0, "8 concurrent calls are serialized correctly");
    // 5. our own stdout/stderr still work
    printf("stdout still works after all calls\n"); fflush(stdout); fprintf(stderr, "stderr still works\n");
    printf(fails ? "RESULT: %d FAILED\n" : "RESULT: ALL PASSED\n", fails);
    return fails ? 1 : 0;
}
