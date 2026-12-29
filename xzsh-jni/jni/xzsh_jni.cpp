/*
 * xzsh_jni.cpp - JNI wrapper for libxzsh.so (the "xzsh" mini shell).
 *
 * Java side: com.xzrex.c.Xzsh
 *   static native boolean nInit(String libPath);      // dlopen + dlsym + xzsh_init, false on failure
 *   static native byte[]  nExec(String line, int[] exit);
 *   static native boolean nExitRequested();
 *   static native String  nVersion();
 *   static native String  nLastError();
 *
 * libxzsh.so is loaded at run time with dlopen(), so this wrapper has no link-time dependency on
 * it. The same source builds for arm64-v8a and armeabi-v7a, and a missing or wrong-ABI libxzsh.so
 * produces a readable error instead of a crash.
 *
 * Symbols resolved from libxzsh.so (extern "C"):
 *   void        xzsh_init(void);
 *   int         xzsh_exec(const char *line);        // exit code of the command
 *   int         xzsh_exit_requested(void);
 *   const char *xzsh_version(void);
 *
 * Output capture: while xzsh_exec runs, fd 0/1/2 are redirected (stdin -> /dev/null,
 * stdout+stderr -> a pipe), then restored. Because fds are process-wide, calls are serialized.
 * A reader thread owns the pipe. It collects output until the command has returned and the pipe is
 * idle, then keeps draining (and discarding) until every writer is gone. That way a background job
 * started by the command never gets SIGPIPE.
 *
 * Only C library calls are used (no libstdc++/libc++ symbols).
 */
#include <jni.h>

#include <dlfcn.h>
#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

namespace {

typedef void (*InitFn)(void);
typedef int (*ExecFn)(const char *);
typedef int (*ExitFn)(void);
typedef const char *(*VerFn)(void);

struct Api {
    void *handle;
    InitFn init;
    ExecFn exec;
    ExitFn exitRequested;
    VerFn version;
};

Api gApi = {nullptr, nullptr, nullptr, nullptr, nullptr};
char gErr[768] = "";
pthread_mutex_t gLock = PTHREAD_MUTEX_INITIALIZER;  // serializes xzsh use and fd redirection

const size_t kMaxOut = 8u * 1024u * 1024u;

void setErr(const char *a, const char *b = nullptr) {
    snprintf(gErr, sizeof gErr, "%s%s%s", a ? a : "", b ? ": " : "", b ? b : "");
}

// Must be called with gLock held.
bool loadApi(const char *path) {
    if (gApi.exec) return true;
    const char *cands[2];
    int n = 0;
    if (path && *path) cands[n++] = path;
    cands[n++] = "libxzsh.so";

    void *h = nullptr;
    const char *lastDl = nullptr;
    for (int i = 0; i < n && !h; i++) {
        h = dlopen(cands[i], RTLD_NOW | RTLD_LOCAL);
        if (!h) lastDl = dlerror();
    }
    if (!h) {
        setErr("dlopen libxzsh.so failed", lastDl);
        return false;
    }
    InitFn init = reinterpret_cast<InitFn>(dlsym(h, "xzsh_init"));
    ExecFn exec = reinterpret_cast<ExecFn>(dlsym(h, "xzsh_exec"));
    ExitFn ex = reinterpret_cast<ExitFn>(dlsym(h, "xzsh_exit_requested"));
    VerFn ver = reinterpret_cast<VerFn>(dlsym(h, "xzsh_version"));
    if (!init || !exec) {
        setErr("libxzsh.so is missing xzsh_init/xzsh_exec");
        dlclose(h);
        return false;
    }
    gApi.handle = h;
    gApi.init = init;
    gApi.exec = exec;
    gApi.exitRequested = ex;
    gApi.version = ver;
    gApi.init();
    gErr[0] = 0;
    return true;
}

// ---------------------------------------------------------------- output pipe

struct Pipe {
    int fd;
    int refs;          // main thread + reader thread; last one frees
    bool execDone;     // xzsh_exec returned and the parent's write end is closed
    bool collected;    // phase 1 finished, buffer may be taken
    char *buf;
    size_t len;
    size_t cap;
    pthread_mutex_t m;
    pthread_cond_t c;
};

void pipeUnref(Pipe *p) {
    pthread_mutex_lock(&p->m);
    int left = --p->refs;
    pthread_mutex_unlock(&p->m);
    if (left == 0) {
        free(p->buf);
        pthread_mutex_destroy(&p->m);
        pthread_cond_destroy(&p->c);
        free(p);
    }
}

void *readerMain(void *arg) {
    Pipe *p = static_cast<Pipe *>(arg);
    char tmp[4096];
    struct pollfd pf;
    pf.fd = p->fd;
    pf.events = POLLIN;
    pf.revents = 0;
    for (;;) {
        pthread_mutex_lock(&p->m);
        bool coll = p->collected;
        pthread_mutex_unlock(&p->m);

        int pr = poll(&pf, 1, coll ? -1 : 100);
        if (pr > 0) {
            ssize_t n = read(p->fd, tmp, sizeof tmp);
            if (n < 0) {
                if (errno == EINTR) continue;
                break;
            }
            if (n == 0) break;  // every writer closed
            pthread_mutex_lock(&p->m);
            if (!p->collected) {
                size_t need = p->len + static_cast<size_t>(n) + 1;
                if (need <= kMaxOut) {
                    if (need > p->cap) {
                        size_t nc = p->cap ? p->cap : 8192;
                        while (nc < need) nc *= 2;
                        char *nb = static_cast<char *>(realloc(p->buf, nc));
                        if (nb) {
                            p->buf = nb;
                            p->cap = nc;
                        }
                    }
                    if (need <= p->cap) {
                        memcpy(p->buf + p->len, tmp, static_cast<size_t>(n));
                        p->len += static_cast<size_t>(n);
                    }
                }
            }
            pthread_mutex_unlock(&p->m);
        } else if (pr == 0) {
            pthread_mutex_lock(&p->m);
            if (p->execDone && !p->collected) {
                p->collected = true;
                pthread_cond_signal(&p->c);
            }
            pthread_mutex_unlock(&p->m);
        } else if (errno != EINTR) {
            break;
        }
    }
    pthread_mutex_lock(&p->m);
    if (!p->collected) {
        p->collected = true;
        pthread_cond_signal(&p->c);
    }
    pthread_mutex_unlock(&p->m);
    close(p->fd);
    pipeUnref(p);
    return nullptr;
}

// Keep a private copy of fd; fall back to /dev/null so restoring never leaves the pipe on fd 0/1/2.
int saveFd(int fd, int nullFlags) {
    int s = fcntl(fd, F_DUPFD_CLOEXEC, 10);
    if (s < 0) s = open("/dev/null", nullFlags | O_CLOEXEC);
    return s;
}

void restoreFd(int saved, int fd) {
    if (saved >= 0) {
        dup2(saved, fd);
        close(saved);
    }
}

// Runs one command with captured output. Called with gLock held.
int runCaptured(const char *line, char **outBuf, size_t *outLen) {
    *outBuf = nullptr;
    *outLen = 0;

    int fds[2] = {-1, -1};
    if (pipe2(fds, O_CLOEXEC) != 0) return gApi.exec(line);

    Pipe *p = static_cast<Pipe *>(calloc(1, sizeof(Pipe)));
    if (!p) {
        close(fds[0]);
        close(fds[1]);
        return gApi.exec(line);
    }
    p->fd = fds[0];
    p->refs = 2;
    pthread_mutex_init(&p->m, nullptr);
    pthread_cond_init(&p->c, nullptr);

    pthread_attr_t attr;
    pthread_attr_init(&attr);
    pthread_attr_setdetachstate(&attr, PTHREAD_CREATE_DETACHED);
    pthread_t th;
    int rc = pthread_create(&th, &attr, readerMain, p);
    pthread_attr_destroy(&attr);
    if (rc != 0) {
        close(fds[0]);
        close(fds[1]);
        pthread_mutex_destroy(&p->m);
        pthread_cond_destroy(&p->c);
        free(p);
        return gApi.exec(line);
    }

    fflush(nullptr);
    int sIn = saveFd(0, O_RDONLY);
    int sOut = saveFd(1, O_WRONLY);
    int sErr = saveFd(2, O_WRONLY);
    int nul = open("/dev/null", O_RDONLY | O_CLOEXEC);
    bool redirected = dup2(fds[1], 1) >= 0 && dup2(fds[1], 2) >= 0;
    if (nul >= 0) dup2(nul, 0);

    int code = gApi.exec(line);

    fflush(nullptr);
    restoreFd(sIn, 0);
    restoreFd(sOut, 1);
    restoreFd(sErr, 2);
    if (nul >= 0) close(nul);
    close(fds[1]);
    (void) redirected;

    pthread_mutex_lock(&p->m);
    p->execDone = true;
    while (!p->collected) pthread_cond_wait(&p->c, &p->m);
    *outBuf = p->buf;  // take ownership
    *outLen = p->len;
    p->buf = nullptr;
    p->len = p->cap = 0;
    pthread_mutex_unlock(&p->m);
    pipeUnref(p);
    return code;
}

}  // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *, void *) {
    return JNI_VERSION_1_6;
}

JNIEXPORT jboolean JNICALL Java_com_xzrex_c_Xzsh_nInit(JNIEnv *env, jclass, jstring jpath) {
    const char *path = jpath ? env->GetStringUTFChars(jpath, nullptr) : nullptr;
    pthread_mutex_lock(&gLock);
    bool ok = loadApi(path);
    pthread_mutex_unlock(&gLock);
    if (path) env->ReleaseStringUTFChars(jpath, path);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL Java_com_xzrex_c_Xzsh_nLastError(JNIEnv *env, jclass) {
    pthread_mutex_lock(&gLock);
    char copy[sizeof gErr];
    memcpy(copy, gErr, sizeof gErr);
    pthread_mutex_unlock(&gLock);
    return env->NewStringUTF(copy);
}

JNIEXPORT jstring JNICALL Java_com_xzrex_c_Xzsh_nVersion(JNIEnv *env, jclass) {
    pthread_mutex_lock(&gLock);
    const char *v = (gApi.version) ? gApi.version() : nullptr;
    char copy[128];
    snprintf(copy, sizeof copy, "%s", v ? v : "");
    pthread_mutex_unlock(&gLock);
    return env->NewStringUTF(copy);
}

JNIEXPORT jboolean JNICALL Java_com_xzrex_c_Xzsh_nExitRequested(JNIEnv *, jclass) {
    pthread_mutex_lock(&gLock);
    bool r = gApi.exitRequested && gApi.exitRequested() != 0;
    pthread_mutex_unlock(&gLock);
    return r ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL Java_com_xzrex_c_Xzsh_nExec(JNIEnv *env, jclass, jstring jline, jintArray jexit) {
    if (jline == nullptr) return nullptr;
    const char *line = env->GetStringUTFChars(jline, nullptr);
    if (line == nullptr) return nullptr;  // OutOfMemoryError already pending

    int code = -1;
    char *buf = nullptr;
    size_t len = 0;
    pthread_mutex_lock(&gLock);
    if (gApi.exec) {
        code = runCaptured(line, &buf, &len);
    } else {
        setErr("xzsh is not loaded; call nInit first");
    }
    pthread_mutex_unlock(&gLock);
    env->ReleaseStringUTFChars(jline, line);

    if (jexit != nullptr) {
        jint e = code;
        env->SetIntArrayRegion(jexit, 0, 1, &e);
    }
    jbyteArray out = env->NewByteArray(static_cast<jsize>(len));
    if (out != nullptr && len > 0) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(len), reinterpret_cast<const jbyte *>(buf));
    }
    free(buf);
    return out;
}

}  // extern "C"
