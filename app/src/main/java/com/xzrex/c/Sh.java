package com.xzrex.c;

import android.content.Context;
import android.content.pm.PackageManager;

import java.lang.reflect.Method;

/** Perintah shell lewat Shizuku (reflection, jadi tetap bisa dikompilasi walau library belum terpasang). */
final class Sh {
    static final int REQ = 4217;
    static final String MANAGER_PKG = "moe.shizuku.privileged.api";

    /** Context aplikasi (diisi MainActivity) untuk fallback ADB Xzrex bila Shizuku tidak tersedia. */
    static Context ctx;

    private Sh() {
    }

    /** Pairing ADB Xzrex tersimpan di SharedPreferences ("ino_adb" / paired). */
    static boolean adbPaired() {
        try {
            return ctx != null && XzAdb.isActive(ctx);
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean ready1() {
        return running() || adbPaired() || rootGranted();
    }

    static boolean ready2() {
        return granted() || adbPaired() || rootGranted();
    }

    // ------------------------------------------------------------------ Root (su)

    /** Root sudah diminta dan disetujui (disimpan di xzrex_cfg / root_ok). */
    static boolean rootGranted() {
        return ctx != null && ctx.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getBoolean("root_ok", false);
    }

    private static void setRoot(boolean ok) {
        if (ctx != null) ctx.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).edit().putBoolean("root_ok", ok).apply();
    }

    static void revokeRoot() {
        setRoot(false);
    }

    /** Minta akses root (memunculkan dialog Magisk/KernelSU/APatch). Blokir sampai selesai: panggil di thread latar. */
    static boolean requestRoot() {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            final Process pp = p;
            Thread wd = new Thread(() -> {
                try {
                    Thread.sleep(45000);
                    pp.destroy();
                } catch (InterruptedException ignored) {
                }
            });
            wd.setDaemon(true);
            wd.start();
            StringBuilder sb = new StringBuilder();
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() < 1000) sb.append(line).append('\n');
            }
            int code = p.waitFor();
            wd.interrupt();
            boolean ok = code == 0 && sb.indexOf("uid=0") >= 0;
            setRoot(ok);
            return ok;
        } catch (Throwable t) {
            setRoot(false);
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }

    private static volatile boolean probing;

    private static boolean suExists() {
        java.util.List<String> dirs = new java.util.ArrayList<>(java.util.Arrays.asList(
                "/system/bin", "/system/xbin", "/sbin", "/debug_ramdisk", "/data/adb/ksu/bin", "/data/adb/ap/bin",
                "/system_ext/bin", "/vendor/bin", "/product/bin"));
        String path = System.getenv("PATH");
        if (path != null) dirs.addAll(java.util.Arrays.asList(path.split(":")));
        for (String d : dirs) {
            if (d != null && !d.isEmpty() && new java.io.File(d, "su").exists()) return true;
        }
        return false;
    }

    /**
     * Deteksi otomatis izin su: bila binary su ada dan belum pernah dicoba, jalankan sekali "su -c id".
     * Jika manajer root sudah mengizinkan Xzrex, hasilnya langsung tersimpan tanpa dialog. Hanya dicoba sekali,
     * supaya tidak terus memunculkan dialog; setelah itu gunakan tombol Request root.
     */
    static void autoDetectRoot(final Runnable done) {
        if (ctx == null || probing || rootGranted()) return;
        final android.content.SharedPreferences p = ctx.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        if (p.getBoolean("root_auto_tried", false) || !suExists()) return;
        probing = true;
        Thread t = new Thread(() -> {
            try {
                requestRoot();
            } finally {
                p.edit().putBoolean("root_auto_tried", true).apply();
                probing = false;
                if (done != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(done);
            }
        }, "xz-root-probe");
        t.setDaemon(true);
        t.start();
    }

    private static String[] execRoot(String command) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", "(" + command + ") 2>&1"});
            StringBuilder sb = new StringBuilder();
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() < 4000) sb.append(line).append('\n');
            }
            int code = p.waitFor();
            if (code == 127 || code == 126) setRoot(false);
            return new String[]{String.valueOf(code), sb.toString().trim()};
        } catch (java.io.IOException e) {
            setRoot(false);
            return new String[]{"-6", ""};
        } catch (Throwable t) {
            return new String[]{"-6", ""};
        } finally {
            if (p != null) p.destroy();
        }
    }

    private static boolean shizukuReady() {
        return running() && granted();
    }

    /** Shizuku berjalan dan izin diberikan. */
    static boolean shizukuActive() {
        return shizukuReady();
    }

    /** Mode aktif: 2 = Shizuku, 3 = Root, 1 = ADB Xzrex (wireless, aktif pada boot ini), 0 = tidak ada. */
    static int mode() {
        if (shizukuReady()) return 2;
        if (rootGranted()) return 3;
        return adbPaired() ? 1 : 0;
    }

    static String modeName() {
        int m = mode();
        return m == 2 ? "Shizuku" : m == 3 ? "Root" : m == 1 ? "ADB" : "-";
    }

    private static int runViaAdb(String command) {
        try {
            XzAdb.load();
            XzAdbService.Result r = XzAdbService.shell(ctx, command);
            if (!r.ok) XzAdb.clearActive(ctx);
            return r.ok ? 0 : -6;
        } catch (Throwable t) {
            return -6;
        }
    }

    /** Class API Shizuku dimuat lewat class loader aplikasi (sama dengan yang memuat ShizukuProvider). */
    private static Class<?> cls() throws ClassNotFoundException {
        ClassLoader cl = ctx != null ? ctx.getClassLoader() : Sh.class.getClassLoader();
        return Class.forName("rikka.shizuku.Shizuku", true, cl);
    }

    private static volatile String pullInfo = "-";

    /** Ringkasan kondisi untuk log: library, provider terdaftar, hasil ping binder, dan upaya mengambil binder. */
    static String diag() {
        StringBuilder sb = new StringBuilder();
        try {
            Class<?> c = cls();
            sb.append("api=ok");
            Object ping = c.getMethod("pingBinder").invoke(null);
            sb.append(" ping=").append(ping);
        } catch (Throwable t) {
            Throwable e = t.getCause() != null ? t.getCause() : t;
            sb.append("api=").append(e.getClass().getSimpleName());
        }
        try {
            if (ctx != null) {
                android.content.pm.ProviderInfo pi = ctx.getPackageManager().resolveContentProvider(ctx.getPackageName() + ".shizuku", 0);
                sb.append(" provider=").append(pi != null ? "registered" : "missing");
                sb.append(" manager=").append(installed(ctx));
            }
        } catch (Throwable ignored) {
        }
        try {
            if (ctx != null) {
                sb.append(" pkg=").append(ctx.getPackageName());
                android.content.pm.PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),
                        android.content.pm.PackageManager.GET_PROVIDERS);
                sb.append(" providers=[");
                if (pi.providers != null) {
                    for (android.content.pm.ProviderInfo p : pi.providers) {
                        sb.append(p.name).append("->").append(p.authority).append(";");
                    }
                }
                sb.append("]");
            }
        } catch (Throwable t) {
            sb.append(" providers=err:").append(t.getClass().getSimpleName());
        }
        sb.append(" pull=").append(pullInfo);
        return sb.toString();
    }

    static boolean libraryPresent() {
        try {
            cls();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean running() {
        try {
            return Boolean.TRUE.equals(cls().getMethod("pingBinder").invoke(null));
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean granted() {
        try {
            Object r = cls().getMethod("checkSelfPermission").invoke(null);
            return r instanceof Integer && (Integer) r == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean installed(Context c) {
        try {
            c.getPackageManager().getPackageInfo(MANAGER_PKG, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static volatile long lastPull;

    /**
     * Minta aplikasi Shizuku mengirim binder ke proses ini lewat ShizukuProvider.requestBinderForNonProviderProcess.
     * Berguna bila Shizuku sudah berjalan tetapi binder belum sampai (misalnya Shizuku dijalankan setelah Xzrex dibuka).
     * Blokir sebentar: panggil di thread latar.
     */
    static boolean pullBinderNow() {
        if (ctx == null) return false;
        if (running()) return true;
        try {
            Class<?> p = Class.forName("rikka.shizuku.ShizukuProvider", true, ctx.getClassLoader());
            boolean found = false;
            for (Method m : p.getMethods()) {
                if (m.getName().startsWith("requestBinder") && m.getParameterTypes().length == 1
                        && m.getParameterTypes()[0] == Context.class) {
                    m.invoke(null, ctx);
                    found = true;
                    pullInfo = m.getName() + " ok";
                    break;
                }
            }
            if (!found) pullInfo = "no-method";
        } catch (Throwable t) {
            Throwable e = t.getCause() != null ? t.getCause() : t;
            pullInfo = e.getClass().getSimpleName() + ":" + e.getMessage();
        }
        return running();
    }

    /** Versi tanpa blokir: dibatasi satu kali per 3 detik, hanya bila aplikasi Shizuku terpasang. */
    static void pullBinder() {
        if (ctx == null || running() || !installed(ctx)) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastPull < 3000) return;
        lastPull = now;
        Thread t = new Thread(Sh::pullBinderNow, "xz-shizuku-pull");
        t.setDaemon(true);
        t.start();
    }

    /** Harus dipanggil dari main thread. */
    static void requestPermission() {
        try {
            cls().getMethod("requestPermission", int.class).invoke(null, REQ);
        } catch (Throwable ignored) {
        }
    }

    /** Jalankan perintah dan ambil keluarannya. Hasil {kode, keluaran}. Panggil di thread latar. */
    static String[] exec(String command) {
        if (!shizukuReady() && rootGranted()) return execRoot(command);
        if (!shizukuReady() && adbPaired()) {
            try {
                XzAdb.load();
                XzAdbService.Result r = XzAdbService.shell(ctx, command);
                if (!r.ok) XzAdb.clearActive(ctx);
                return new String[]{r.ok ? "0" : "-6", r.output.trim()};
            } catch (Throwable t) {
                return new String[]{"-6", ""};
            }
        }
        try {
            Class<?> c = cls();
            if (!Boolean.TRUE.equals(c.getMethod("pingBinder").invoke(null))) return new String[]{"-1", ""};
            if (!granted()) return new String[]{"-2", ""};
            Method m = c.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            final Process p = (Process) m.invoke(null, new String[]{"sh", "-c", "(" + command + ") 2>&1"}, null, null);
            if (p == null) return new String[]{"-6", ""};
            StringBuilder sb = new StringBuilder();
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() < 4000) sb.append(line).append('\n');
            }
            int code = p.waitFor();
            p.destroy();
            return new String[]{String.valueOf(code), sb.toString().trim()};
        } catch (ClassNotFoundException e) {
            return new String[]{"-4", ""};
        } catch (Throwable t) {
            return new String[]{"-6", ""};
        }
    }

    /**
     * Jalankan perintah di thread latar. Hasil: 0 = sukses, -1 = Shizuku belum aktif, -2 = izin belum diberikan,
     * -4 = library tidak ada, -6 = error lain, selain itu = kode keluar perintah.
     */
    static int run(String command) {
        if (!shizukuReady() && rootGranted()) {
            try {
                return Integer.parseInt(execRoot(command)[0]);
            } catch (NumberFormatException e) {
                return -6;
            }
        }
        if (!shizukuReady() && adbPaired()) return runViaAdb(command);
        try {
            Class<?> c = cls();
            if (!Boolean.TRUE.equals(c.getMethod("pingBinder").invoke(null))) return -1;
            if (!granted()) return -2;
            Method m = c.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            final Process p = (Process) m.invoke(null, new String[]{"sh", "-c", command}, null, null);
            if (p == null) return -6;
            Thread drain = new Thread(() -> {
                try {
                    byte[] buf = new byte[512];
                    java.io.InputStream es = p.getErrorStream();
                    while (es.read(buf) != -1) {
                        // buang
                    }
                } catch (Exception ignored) {
                }
            });
            drain.setDaemon(true);
            drain.start();
            int code = p.waitFor();
            p.destroy();
            return code;
        } catch (ClassNotFoundException e) {
            return -4;
        } catch (Throwable t) {
            return -6;
        }
    }
}
