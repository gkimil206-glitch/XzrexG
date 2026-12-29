package com.xzrex.c;

import android.content.Context;
import android.content.SharedPreferences;

/** Bila Xzrex mati dan akses hilang, nyalakan Wireless debugging dan sambung ulang memakai pairing yang sudah tersimpan. */
final class AutoStart {
    private static final long COOLDOWN_MS = 120000L;
    private static boolean triedThisProcess;

    private AutoStart() {
    }

    /** Syarat: belum ada akses, pernah pairing, dan izin ubah pengaturan sistem sudah ada. Tidak pernah memicu pairing baru. */
    static void ensure(Context c) {
        Context app = c.getApplicationContext();
        Sh.ctx = app;
        Perms.autoGrant(app);
        if (Sh.ready2() || Starter.state() == Starter.RUNNING) return;
        if (!XzAdb.isPaired(app) || !Perms.canSecure(app) || triedThisProcess) return;
        SharedPreferences p = Starter.sp(app);
        long now = System.currentTimeMillis();
        if (now - p.getLong("auto_last", 0) < COOLDOWN_MS) return;
        triedThisProcess = true;
        p.edit().putLong("auto_last", now).apply();
        Starter.begin(app, true);
    }
}
