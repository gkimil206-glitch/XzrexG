/*
 * xzsh_compat.c - stand-in libxzsh.so for ABIs where the original xzsh binary is not available
 * (for example armeabi-v7a). It exports the same four functions the JNI wrapper needs:
 *
 *   void        xzsh_init(void);
 *   int         xzsh_exec(const char *line);
 *   int         xzsh_exit_requested(void);
 *   const char *xzsh_version(void);
 *
 * Behaviour: built-ins `cd`, `export`, `exit`; everything else runs through the Android shell
 * (`/system/bin/sh -c`). The original xzsh extras (bot, pkg auto-install, ...) are NOT included.
 * Plain C, no libc++ needed.  Build:  clang --target=<triple> -shared -fPIC xzsh_compat.c -o libxzsh.so
 */
#include <errno.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <unistd.h>

#ifndef XZSH_SH
#define XZSH_SH "/system/bin/sh"
#endif
#define XZ_EXPORT __attribute__((visibility("default")))

static char g_cwd[PATH_MAX];
static int g_exit;
static int g_ready;

XZ_EXPORT void xzsh_init(void) {
    if (g_ready) return;
    g_ready = 1;
    if (!getcwd(g_cwd, sizeof g_cwd)) strcpy(g_cwd, "/");
    setenv("PATH", "/system/bin:/system/xbin:/vendor/bin", 0);
}

XZ_EXPORT int xzsh_exit_requested(void) { return g_exit; }

XZ_EXPORT const char *xzsh_version(void) { return "compat-1.0 (sh)"; }

static int run_sh(const char *line) {
    fflush(NULL);
    pid_t pid = fork();
    if (pid < 0) {
        fprintf(stderr, "xzsh: fork: %s\n", strerror(errno));
        return 127;
    }
    if (pid == 0) {
        if (chdir(g_cwd) != 0) { /* keep going in the current directory */ }
        execl(XZSH_SH, "sh", "-c", line, (char *) NULL);
        _exit(127);
    }
    int st = 0;
    while (waitpid(pid, &st, 0) < 0) {
        if (errno != EINTR) return 127;
    }
    if (WIFEXITED(st)) return WEXITSTATUS(st);
    if (WIFSIGNALED(st)) return 128 + WTERMSIG(st);
    return 1;
}

static const char *skip_ws(const char *s) {
    while (*s == ' ' || *s == '\t') s++;
    return s;
}

/* true if s has no shell operators, so a built-in can handle the line itself */
static int simple(const char *s) { return strpbrk(s, ";&|<>`$()\n") == NULL; }

/* strip one pair of matching quotes and trailing blanks, copy into out */
static void arg_copy(const char *s, char *out, size_t n) {
    size_t len = strlen(s);
    while (len && (s[len - 1] == ' ' || s[len - 1] == '\t')) len--;
    if (len >= 2 && (s[0] == '"' || s[0] == '\'') && s[len - 1] == s[0]) {
        s++;
        len -= 2;
    }
    if (len >= n) len = n - 1;
    memcpy(out, s, len);
    out[len] = 0;
}

static int builtin_cd(const char *arg) {
    char a[PATH_MAX], path[PATH_MAX * 2], res[PATH_MAX];
    arg_copy(arg, a, sizeof a);
    if (!*a || strcmp(a, "~") == 0) {
        const char *h = getenv("HOME");
        snprintf(a, sizeof a, "%s", h && *h ? h : "/");
    }
    if (a[0] == '/') snprintf(path, sizeof path, "%s", a);
    else snprintf(path, sizeof path, "%s/%s", g_cwd, a);
    struct stat sb;
    if (!realpath(path, res) || stat(res, &sb) != 0 || !S_ISDIR(sb.st_mode)) {
        fprintf(stderr, "cd: %s: no such directory\n", a);
        return 1;
    }
    snprintf(g_cwd, sizeof g_cwd, "%s", res);
    return 0;
}

static int builtin_export(const char *arg) {
    char a[4096];
    arg_copy(arg, a, sizeof a);
    char *eq = strchr(a, '=');
    if (!eq || eq == a) {
        fprintf(stderr, "export: use NAME=VALUE\n");
        return 1;
    }
    *eq = 0;
    return setenv(a, eq + 1, 1) == 0 ? 0 : 1;
}

XZ_EXPORT int xzsh_exec(const char *line) {
    if (!line) return 0;
    if (!g_ready) xzsh_init();
    const char *s = skip_ws(line);
    if (!*s) return 0;

    if (simple(s)) {
        if (strncmp(s, "cd", 2) == 0 && (s[2] == 0 || s[2] == ' ' || s[2] == '\t')) return builtin_cd(skip_ws(s + 2));
        if (strncmp(s, "export", 6) == 0 && (s[6] == ' ' || s[6] == '\t')) return builtin_export(skip_ws(s + 6));
        if (strncmp(s, "exit", 4) == 0 && (s[4] == 0 || s[4] == ' ' || s[4] == '\t')) {
            g_exit = 1;
            return atoi(skip_ws(s + 4));
        }
    }
    return run_sh(s);
}
