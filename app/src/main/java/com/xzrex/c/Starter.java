package com.xzrex.c;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * Starter: menjalankan alur "Start" di thread latar dan menyiarkan keluarannya (gaya starter Shizuku) ke StarterActivity.
 * Alur: cek Wireless debugging -> connect (pairing otomatis terdeteksi) -> simpan ke SharedPreferences ->
 * jalankan Shizuku lewat ADB bila terpasang -> minta izin Shizuku.
 * Semua status dan log terakhir disimpan di SharedPreferences "xzrex_act", jadi tidak hilang saat aplikasi ditutup.
 */
final class Starter {
    interface Listener {
        /** Potongan teks log baru (sudah memuat baris baru). */
        void onLine(String chunk);

        void onState(int state);
    }

    interface Cond {
        boolean ok();
    }

    static final int IDLE = 0, RUNNING = 1, OK = 2, FAIL = 3;
    static final String PREF = "xzrex_act";
    private static final String SHIZUKU_SH = "/sdcard/Android/data/moe.shizuku.privileged.api/start.sh";
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final StringBuilder LOG = new StringBuilder();
    private static volatile int state = IDLE;
    private static volatile boolean cancel;
    private static volatile Listener ui;
    private static volatile Context app;
    private static int delivered;
    private static volatile boolean quiet;
    private static volatile boolean auto;

    private Starter() {
    }

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static int state() {
        return state;
    }

    /** Pasang pendengar UI; kembalikan isi log saat ini (atau log terakhir yang tersimpan). */
    static String attach(Context c, Listener l) {
        ui = l;
        synchronized (LOG) {
            if (LOG.length() == 0 && state == IDLE) {
                SharedPreferences p = sp(c);
                String last = p.getString("last_log", "");
                LOG.append(last);
                if (!last.isEmpty()) state = p.getBoolean("last_ok", false) ? OK : FAIL;
            }
            delivered = LOG.length();
            return LOG.toString();
        }
    }

    static void detach(Listener l) {
        if (ui == l) ui = null;
    }

    static void begin(Context c) {
        begin(c, false);
    }

    /** autoMode: jalan tanpa UI. Menyalakan Wireless debugging sendiri dan memakai pairing tersimpan, tidak pernah meminta pairing ulang. */
    static synchronized void begin(Context c, boolean autoMode) {
        if (state == RUNNING) return;
        auto = autoMode;
        app = c.getApplicationContext();
        cancel = false;
        synchronized (LOG) {
            LOG.setLength(0);
            delivered = 0;
        }
        state = RUNNING;
        sp(app).edit().putLong("last_start", System.currentTimeMillis()).apply();
        final Context ctx = app;
        Thread t = new Thread(() -> run(ctx), "xz-starter");
        t.setDaemon(true);
        t.start();
        H.post(() -> {
            Listener l = ui;
            if (l != null) l.onState(RUNNING);
        });
    }

    static void stop() {
        cancel = true;
        Context c = app;
        if (c != null) {
            try {
                XzAdbService.stop(c);
            } catch (RuntimeException ignored) {
            }
        }
    }

    // ------------------------------------------------------------------ log

    private static void log(String s) {
        if (s == null) return;
        if (s.endsWith("\n")) s = s.substring(0, s.length() - 1);
        for (String raw : s.split("\n", -1)) {
            synchronized (LOG) {
                LOG.append(raw).append('\n');
            }
            H.post(Starter::flush);
        }
    }

    /** Kirim bagian log yang belum sampai ke UI (hanya dari main thread). */
    private static void flush() {
        Listener l = ui;
        if (l == null) return;
        String more;
        synchronized (LOG) {
            if (delivered > LOG.length()) delivered = 0;
            more = LOG.substring(delivered);
            delivered = LOG.length();
        }
        if (!more.isEmpty()) l.onLine(more);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean waitFor(Cond c, int seconds) {
        for (int i = 0; i < seconds * 2 && !cancel; i++) {
            if (c.ok()) return true;
            sleep(500);
        }
        return c.ok();
    }

    // ------------------------------------------------------------------ alur

    private static void run(Context c) {
        boolean ok = false;
        try {
            ok = flow(c);
        } catch (Throwable t) {
            log("error: " + t);
        }
        if (cancel) log("info: dihentikan");
        log("");
        log("info: starter exit with " + (ok ? "0" : "1"));
        String text;
        synchronized (LOG) {
            text = LOG.toString();
        }
        if (text.length() > 12000) text = text.substring(text.length() - 12000);
        sp(c).edit().putString("last_log", text).putBoolean("last_ok", ok)
                .putLong("last_end", System.currentTimeMillis()).apply();
        XzAdbService.setListener(null);
        state = ok ? OK : FAIL;
        H.post(() -> {
            Listener l = ui;
            if (l != null) l.onState(state);
            ActivationCenter.refresh();
        });
    }

    private static boolean wifiDebugOn(Context c) {
        try {
            return Settings.Global.getInt(c.getContentResolver(), "adb_wifi_enabled", 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void openDev(Context c) {
        if (auto) return;
        try {
            c.startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            try {
                c.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static boolean flow(final Context c) {
        XzAdbService.setListener(new XzAdbService.Listener() {
            @Override
            public void onOutput(String line) {
                if (!quiet) log(line);
            }

            @Override
            public void onResult(boolean ok) {
            }
        });
        log("Starting with wireless adb...");
        log("");
        log("info: starter begin");
        try {
            XzAdb.load();
        } catch (Throwable t) {
            log("error: libadbxz.so tidak ada di jniLibs (" + t.getMessage() + ")");
            return false;
        }

        if (auto) log("info: auto start: Xzrex terdeteksi mati, menyambung ulang");
        if (!wifiDebugOn(c) && auto) {
            if (!Perms.canSecure(c)) {
                log("info: auto start: izin ubah pengaturan sistem belum ada, Wireless debugging tidak bisa dinyalakan otomatis");
                return false;
            }
            try {
                Settings.Global.putInt(c.getContentResolver(), "adb_wifi_enabled", 1);
            } catch (RuntimeException e) {
                log("error: gagal menyalakan Wireless debugging: " + e.getMessage());
                return false;
            }
            if (!waitFor(() -> wifiDebugOn(c), 10)) {
                log("error: Wireless debugging tidak menyala");
                return false;
            }
            log("info: Wireless debugging dinyalakan otomatis");
            sleep(2000);
        }
        if (!wifiDebugOn(c)) {
            log("info: Wireless debugging belum aktif, buka Opsi Pengembang lalu nyalakan");
            openDev(c);
            if (!waitFor(() -> wifiDebugOn(c), 180)) {
                log("error: Wireless debugging tidak dinyalakan");
                return false;
            }
            log("info: Wireless debugging aktif");
            sleep(1200);
        }

        XzAdbService.Result r = connectRetry(c, 2);
        if (cancel) return false;
        if (!r.ok && auto) {
            log("info: auto start: gagal tersambung. Pairing tersimpan tidak diubah, buka Activation Center bila perlu.");
            return false;
        }
        if (!r.ok) {
            boolean notFound = r.output.contains("tidak ditemukan");
            if (notFound && !XzAdb.isPaired(c)) {
                log("error: layanan wireless debugging tidak ditemukan. Sambungkan ke Wi-Fi dan nyalakan Wireless debugging.");
                return false;
            }
            if (notFound) {
                log("error: layanan wireless debugging tidak ditemukan (Wi-Fi putus?). Pairing tersimpan tetap dipakai.");
                return false;
            }
            if (XzAdb.isPaired(c)) {
                log("info: pairing lama tidak berlaku lagi, pasangkan ulang");
                XzAdb.clearPaired(c);
            }
            if (!pairInteractive(c)) return false;
            r = connectRetry(c, 3);
            if (!r.ok) return false;
        }
        XzAdb.markPaired(c);
        XzAdb.markActive(c);
        sp(c).edit().putBoolean("adb_ok", true).putLong("adb_ok_at", System.currentTimeMillis()).apply();
        log("info: Xzrex terhubung lewat wireless adb (tanpa kabel), pairing tersimpan");

        runXzrexSh(c);

        if (!auto && Sh.installed(c)) startShizuku(c);

        String mode = Sh.modeName();
        XzScript.writeMd(c, mode);
        sp(c).edit().putString("mode", mode).apply();
        log("");
        log("info: mode aktif: " + mode);
        if (Sh.mode() == 1) log("info: ADB mati sendiri setelah HP di-restart, ketuk Start lagi");
        return true;
    }

    /** Buat xzrex.sh (terenkripsi) + xz.md otomatis, lalu jalankan skripnya lewat ADB Xzrex. */
    private static void runXzrexSh(final Context c) {
        log("");
        try {
            String script = XzScript.ensureSh(c);
            XzScript.writeMd(c, Sh.modeName());
            log("info: xzrex.sh (terenkripsi) dan xz.md ada di " + XzScript.dir(c).getAbsolutePath());
            log("info: menjalankan xzrex.sh lewat ADB Xzrex...");
            XzAdbService.Result r = XzAdbService.shell(c, script);
            if (!r.ok) {
                XzAdb.clearActive(c);
                log("error: xzrex.sh gagal dijalankan");
            }
        } catch (Throwable t) {
            log("error: xzrex.sh: " + t);
        }
    }

    private static XzAdbService.Result connectRetry(Context c, int tries) {
        XzAdbService.Result r = null;
        for (int i = 0; i < tries && !cancel; i++) {
            r = XzAdbService.connect(c, null, 0);
            if (r.ok) return r;
            if (r.output.contains("tidak ditemukan")) return r;
            if (i + 1 < tries) sleep(1500);
        }
        return r != null ? r : XzAdbService.connect(c, null, 0);
    }

    private static boolean pairInteractive(final Context c) {
        log("info: buka Wireless debugging > Pasangkan perangkat dengan kode pemasangan");
        log("info: lalu isi kode 6 digit pada notifikasi Xzrex (Masukkan kode)");
        try {
            XzAdbService.startPairing(c);
        } catch (RuntimeException e) {
            log("error: gagal memulai pairing: " + e.getMessage());
            return false;
        }
        openDev(c);
        log("");
        log("Waiting for pairing...");
        boolean ok = waitFor(() -> XzAdb.isPaired(c), 300);
        if (!ok) {
            log("error: waktu habis menunggu pairing");
            try {
                XzAdbService.stop(c);
            } catch (RuntimeException ignored) {
            }
            return false;
        }
        log("info: pairing berhasil dan disimpan");
        sleep(1500);
        return true;
    }

    private static void startShizuku(final Context c) {
        if (Sh.running()) {
            log("info: Shizuku sudah berjalan");
        } else {
            quiet = true;
            XzAdbService.Result chk;
            try {
                chk = XzAdbService.shell(c, "[ -f " + SHIZUKU_SH + " ] && echo yes || echo no");
            } finally {
                quiet = false;
            }
            if (!chk.output.contains("yes")) {
                log("info: Shizuku terpasang tapi belum dimulai (start.sh belum ada), Xzrex memakai ADB sendiri");
                return;
            }
            log("");
            log("info: menjalankan Shizuku lewat ADB...");
            XzAdbService.Result r = XzAdbService.shell(c, "sh " + SHIZUKU_SH);
            if (!r.ok) {
                log("error: perintah start Shizuku gagal");
                return;
            }
            log("");
            log("Waiting for service...");
            if (!waitFor(Sh::running, 25)) {
                log("info: Shizuku belum merespons, Xzrex memakai ADB sendiri");
                return;
            }
            log("info: Shizuku berjalan");
        }
        if (!Sh.granted()) {
            log("info: meminta izin Shizuku untuk Xzrex...");
            H.post(Sh::requestPermission);
            if (waitFor(Sh::granted, 30)) log("info: izin Shizuku diberikan");
            else log("info: izin Shizuku belum diberikan (Xzrex tetap aktif lewat ADB)");
        } else {
            log("info: izin Shizuku sudah diberikan");
        }
    }
}
