package com.xzrex.c;

import android.app.Activity;
import android.content.pm.PackageManager;
import rikka.shizuku.Shizuku;

public final class ShizukuHelper {
    public static final int REQ_CODE = 1001;

    /** Hanya dipanggil saat tombol Start / Activate ditekan oleh pengguna. */
    public static void requestOnStart(Activity a, Runnable onGranted) {
        if (!Shizuku.pingBinder()) {
            return;
        }

        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            if (onGranted != null) onGranted.run();
        } else if (!Shizuku.shouldShowRequestPermissionRationale()) {
            Shizuku.requestPermission(REQ_CODE);
        }
    }
}
