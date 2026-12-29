/*
 * xzsh_cli.cpp - run libxzsh.so directly in Termux (no app needed), loaded with dlopen.
 *   xzsh_cli [--lib /path/libxzsh.so] ["command"]
 * Without a command it starts a minimal interactive prompt.
 */
#include <dlfcn.h>
#include <stdio.h>
#include <string.h>

int main(int argc, char **argv) {
    const char *lib = "libxzsh.so";
    int i = 1;
    if (argc > 2 && strcmp(argv[1], "--lib") == 0) {
        lib = argv[2];
        i = 3;
    }
    void *h = dlopen(lib, RTLD_NOW);
    if (!h) {
        fprintf(stderr, "dlopen %s: %s\n", lib, dlerror());
        return 2;
    }
    void (*init)(void) = reinterpret_cast<void (*)(void)>(dlsym(h, "xzsh_init"));
    int (*exec)(const char *) = reinterpret_cast<int (*)(const char *)>(dlsym(h, "xzsh_exec"));
    int (*exitReq)(void) = reinterpret_cast<int (*)(void)>(dlsym(h, "xzsh_exit_requested"));
    const char *(*ver)(void) = reinterpret_cast<const char *(*)(void)>(dlsym(h, "xzsh_version"));
    if (!init || !exec) {
        fprintf(stderr, "xzsh_init/xzsh_exec not found in %s\n", lib);
        return 3;
    }
    init();
    printf("xzsh %s\n", ver ? ver() : "?");
    if (i < argc) {
        int rc = exec(argv[i]);
        fflush(nullptr);
        printf("[exit %d]\n", rc);
        return rc;
    }
    char buf[4096];
    while (!(exitReq && exitReq())) {
        printf("xzsh> ");
        fflush(stdout);
        if (!fgets(buf, sizeof buf, stdin)) break;
        size_t n = strlen(buf);
        if (n && buf[n - 1] == '\n') buf[n - 1] = 0;
        if (*buf) exec(buf);
        fflush(nullptr);
    }
    return 0;
}
