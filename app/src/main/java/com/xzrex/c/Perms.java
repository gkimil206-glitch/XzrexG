package com.xzrex.c;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

/** Izin khusus yang tidak bisa diminta lewat dialog biasa. Diberikan diam-diam lewat Shizuku, ADB, atau Root. */
final class Perms {
    static final String SECURE = "android.permission.WRITE_SECURE_SETTINGS";
    private static volatile boolean granting;

    private Perms() {
    }

    /** Izin "ubah pengaturan sistem" (dipakai untuk driver ANGLE dan menyalakan Wireless debugging otomatis). */
    static boolean canSecure(Context c) {
        return c.checkSelfPermission(SECURE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Beri izin sendiri tanpa dialog, hanya bila akses Level 2 tersedia. Aman dipanggil berulang. */
    static void autoGrant(Context c) {
        grant(c, null);
    }

    /** Sama seperti autoGrant, hasilnya dikirim ke thread utama. */
    static void grant(Context c, final StepDone cb) {
        final Context app = c.getApplicationContext();
        if (canSecure(app)) {
            if (cb != null) cb.done(true);
            return;
        }
        if (granting || !Sh.ready2()) {
            if (cb != null) cb.done(false);
            return;
        }
        granting = true;
        new Thread(() -> {
            boolean ok = false;
            try {
                Sh.run("pm grant " + app.getPackageName() + " " + SECURE);
                ok = canSecure(app);
            } catch (Throwable ignored) {
            } finally {
                granting = false;
            }
            final boolean res = ok;
            new Handler(Looper.getMainLooper()).post(() -> {
                ActivationCenter.refresh();
                if (cb != null) cb.done(res);
            });
        }, "xz-perm").start();
    }

    interface StepDone {
        void done(boolean ok);
    }
}
