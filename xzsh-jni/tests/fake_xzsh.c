/* Fake libxzsh.so for the host self-test: runs the line through /bin/sh. */
#include <stdlib.h>
static int g_exit = 0;
void xzsh_init(void) {}
int xzsh_exec(const char *l) { int r = system(l); return (r >> 8) & 0xff; }
int xzsh_exit_requested(void) { return g_exit; }
const char *xzsh_version(void) { return "fake-1.0"; }
