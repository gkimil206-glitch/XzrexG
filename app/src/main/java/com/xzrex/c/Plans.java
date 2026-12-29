package com.xzrex.c;

import android.content.Context;

/** Batas fitur tiap paket. Ubah angka di sini untuk menyesuaikan perbedaan Free / Pro / Max / Ultra. */
final class Plans {
    private Plans() {
    }

    /** 0 FREE, 1 PRO, 2 MAX, 3 ULTRA. */
    static int rank(Context c) {
        String p = Fb.plan(c);
        if ("PRO".equals(p)) return 1;
        if ("MAX".equals(p)) return 2;
        if ("ULTRA".equals(p)) return 3;
        return 0;
    }

    /** Batas Sensitivity (nilai x10): Free 2.0, Pro 3.1, Max 4.0, Ultra 5.0. */
    static int sensMax(Context c) {
        int r = rank(c);
        return r == 0 ? 20 : r == 1 ? 31 : r == 2 ? 40 : 50;
    }

    /** Hanya batas paket yang sedang dipakai, mis. "Free 2.0x". */
    static String sensHint(Context c) {
        int r = rank(c);
        String name = r == 0 ? "Free" : r == 1 ? "Pro" : r == 2 ? "Max" : "Ultra";
        return name + " " + String.format(java.util.Locale.US, "%.1fx", sensMax(c) / 10f);
    }

    /** Jumlah tombol Macro: Free 2, Pro 4, Max 6, Ultra 10. */
    static int macroMax(Context c) {
        int r = rank(c);
        return r == 0 ? 2 : r == 1 ? 4 : r == 2 ? 6 : 10;
    }

    /** Interval Macro tercepat (ms): Free 50, Pro 20, Max 10, Ultra 1. */
    static int macroMinMs(Context c) {
        int r = rank(c);
        return r == 0 ? 50 : r == 1 ? 20 : r == 2 ? 10 : 1;
    }

    /** Macro multi-touch (beberapa G sekaligus): Max dan Ultra. */
    static boolean multiTouch(Context c) {
        return true;
    }
}
