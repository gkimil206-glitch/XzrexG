package com.xzrex.c;

import android.content.Context;

/** Mode Booster global. Mode menentukan aksi otomatis saat Play/Launch (lihat SettingsSheet.opt dan Perf.apply). */
final class Booster {
    enum Mode {
        QUALITY("QUALITY", R.drawable.ic_mode_quality, false, new boolean[]{true, false, false, false},
                "Kualitas maksimal. Floating Panel aktif, tanpa bersih RAM dan tanpa Do Not Disturb."),
        SAVER("SAVER", R.drawable.ic_mode_saver, false, new boolean[]{false, false, false, true},
                "Hemat baterai dan RAM. Bersihkan RAM sebelum main, Floating Panel dimatikan."),
        BALANCE("BALANCE", R.drawable.ic_mode_balance, false, new boolean[]{true, false, false, true},
                "Seimbang. Bersihkan RAM sebelum main dan Floating Panel aktif."),
        ADVANCE("ADVANCE", R.drawable.ic_mode_advance, true, new boolean[]{true, false, true, true},
                "Performa maksimal. Bersihkan RAM, tutup paksa aplikasi lain lewat Shizuku/ADB, "
                        + "Do Not Disturb (bila izin diberikan), dan Floating Panel aktif.");

        final String label;
        final int icon;
        /** true = butuh Shizuku/ADB (Level 2); disembunyikan sebelum itu. */
        final boolean privileged;
        /** urutan: floating, monitor, dnd, ram */
        final boolean[] opts;
        final String desc;

        Mode(String label, int icon, boolean privileged, boolean[] opts, String desc) {
            this.label = label;
            this.icon = icon;
            this.privileged = privileged;
            this.opts = opts;
            this.desc = desc;
        }
    }

    private Booster() {
    }

    private static android.content.SharedPreferences sp() {
        Context c = GameStore.ctx();
        return c == null ? null : c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
    }

    static Mode saved() {
        android.content.SharedPreferences s = sp();
        if (s == null) return Mode.QUALITY;
        try {
            return Mode.valueOf(s.getString("booster_mode", "QUALITY"));
        } catch (IllegalArgumentException e) {
            return Mode.QUALITY;
        }
    }

    /** Mode yang benar-benar berlaku. Mode yang butuh Shizuku/ADB jatuh ke BALANCE bila aksesnya belum ada. */
    static Mode current() {
        Mode m = saved();
        return m.privileged && !Sh.ready2() ? Mode.BALANCE : m;
    }

    static void set(Mode m) {
        android.content.SharedPreferences s = sp();
        if (s != null) s.edit().putString("booster_mode", m.name()).apply();
    }

    static boolean opt(int i) {
        return current().opts[i];
    }

    static boolean forceClose() {
        return current() == Mode.ADVANCE;
    }
}
