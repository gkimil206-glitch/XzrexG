package com.xzrex.c;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * Game Grafik: menurunkan resolusi layar (wm size + wm density, dijalankan lewat Sh = Shizuku atau ADB native)
 * supaya game dirender lebih burik dan ringan. Selalu bisa dikembalikan dengan reset.
 */
final class GameGfx {
    /** Dari paling burik ke asli. Seekbar memakai urutan ini, ditampilkan sebagai teks. */
    static final int[] LEVELS = {40, 55, 70, 85, 100};
    static final String[] NAMES = {"Pixel", "Burik", "Rendah", "Sedang", "Normal"};

    // ---------------------------------------------------------------- driver grafis ANGLE (per game)
    // Tidak menyentuh resolusi maupun DPI. Memakai Settings.Global angle_gl_driver_selection_pkgs/values lewat Shizuku/ADB.

    static final String[] DRIVER_NAMES = {"Default", "Native", "ANGLE"};
    private static final String[] DRIVER_VALUES = {"default", "native", "angle"};
    private static final String K_PKGS = "angle_gl_driver_selection_pkgs";
    private static final String K_VALS = "angle_gl_driver_selection_values";

    static int driver(Context c, Game g) {
        int v = sp(c).getInt("drv_" + g.pkg, 0);
        return Math.max(0, Math.min(2, v));
    }

    /** Simpan pilihan lalu tulis ke sistem. Hasil (true bila sukses) dikirim ke thread utama. */
    static void setDriver(final Context ctx, final Game g, final int idx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        final int i = Math.max(0, Math.min(2, idx));
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = writeDriver(g.pkg, DRIVER_VALUES[i]);
            } catch (Throwable ignored) {
            }
            if (ok) {
                sp(c).edit().putInt("drv_" + g.pkg, i).apply();
                GameStore.putBool("angle_" + g.pkg, i == 2);
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-angle").start();
    }

    // ---------------------------------------------------------------- tekstur grafis lewat ANGLE (per game)
    // Memakai ANGLE + properti debug.angle.feature_overrides_enabled. Tidak menyentuh resolusi atau DPI.

    static final String[] TEX_NAMES = {"Pixel", "Burik", "Rendah", "Ringan", "ROG", "Normal"};
    static final int TEX_OFF = 5;
    private static final String K_FEAT = "debug.angle.feature_overrides_enabled";

    static int texIndex(Context c, Game g) {
        return Math.max(0, Math.min(TEX_OFF, sp(c).getInt("tex_" + g.pkg, TEX_OFF)));
    }

    static void setTexPref(Context c, String pkg, int idx) {
        sp(c).edit().putInt("tex_" + pkg, Math.max(0, Math.min(TEX_OFF, idx))).apply();
    }

    /** Daftar fitur ANGLE untuk tingkat idx: 0 = paling burik (offset LOD 4), 4 = ROG (tanpa offset, tidak kotak-kotak), 5 = mati. */
    private static String featureFor(int idx) {
        if (idx >= TEX_OFF) return "";
        int lod = 4 - idx;
        // Offset 0 dengan nearest filtering membuat tekstur kotak-kotak, jadi ROG tidak memakainya
        if (lod == 0) return "disableAnisotropicFiltering";
        return "forceNearestFiltering:disableAnisotropicFiltering:forceTextureLodOffset" + lod;
    }

    private static boolean setFeat(Context c, int idx) {
        String f = featureFor(idx);
        if (f.isEmpty() && !sp(c).getBoolean("tex_prop_set", false)) return true;
        String[] r = Sh.exec("setprop " + K_FEAT + " " + (f.isEmpty() ? "\"\"" : f));
        boolean ok = r != null && "0".equals(r[0]);
        if (ok) sp(c).edit().putBoolean("tex_prop_set", !f.isEmpty()).apply();
        return ok;
    }

    private static boolean applyOne(Context c, String pkg, int idx, boolean forceStop) {
        if (!pkg.matches("[A-Za-z0-9._]+")) return false;
        java.util.List<String> one = java.util.Collections.singletonList(pkg);
        boolean ok;
        if (idx >= TEX_OFF) {
            ok = writeDrivers(one, "default") & setFeat(c, idx);
        } else {
            ok = writeDrivers(one, "angle") & setFeat(c, idx);
            if (ok && forceStop) Sh.exec("am force-stop " + pkg);
        }
        if (ok) {
            setTexPref(c, pkg, idx);
            sp(c).edit().putInt("drv_" + pkg, idx >= TEX_OFF ? 0 : 2).apply();
            GameStore.putBool("angle_" + pkg, idx < TEX_OFF);
        }
        return ok;
    }

    /** Versi blokir (thread latar) tanpa menutup paksa game; dipakai Import Preset. */
    static boolean applyTextureSync(Context ctx, String pkg, int idx) {
        try {
            return applyOne(ctx.getApplicationContext(), pkg, idx, false);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Terapkan tingkat tekstur ke satu game, lalu tutup paksa game itu supaya ANGLE terbaca saat dibuka lagi. */
    static void setTexture(final Context ctx, final Game g, final int idx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = applyOne(c, g.pkg, idx, true);
            } catch (Throwable ignored) {
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-tex").start();
    }

    /** Game di library ditambah semua game terpasang di HP. */
    private static java.util.ArrayList<String> allGames(Context c) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        for (Game g : GameStore.games) set.add(g.pkg);
        java.util.List<String> popular = java.util.Arrays.asList(POPULAR);
        for (android.content.pm.ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) {
            boolean game = (a.flags & android.content.pm.ApplicationInfo.FLAG_IS_GAME) != 0
                    || (Build.VERSION.SDK_INT >= 26 && a.category == android.content.pm.ApplicationInfo.CATEGORY_GAME)
                    || popular.contains(a.packageName);
            if (game) set.add(a.packageName);
        }
        set.remove(c.getPackageName());
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (String p : set) if (p.matches("[A-Za-z0-9._]+")) out.add(p);
        return out;
    }

    /** Tingkat yang sama untuk semua game di HP. */
    static void setTextureAll(final Context ctx, final int idx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                java.util.ArrayList<String> pk = allGames(c);
                boolean off = idx >= TEX_OFF;
                // Daftar driver ditulis sekali untuk semua paket
                ok = !pk.isEmpty() && writeDrivers(pk, off ? "default" : "angle") && setFeat(c, idx);
                if (ok) {
                    for (String p : pk) {
                        setTexPref(c, p, idx);
                        sp(c).edit().putInt("drv_" + p, off ? 0 : 2).apply();
                        GameStore.putBool("angle_" + p, !off);
                        Sh.exec("am force-stop " + p);
                    }
                }
            } catch (Throwable ignored) {
                ok = false;
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-tex-all").start();
    }

    /** Dipanggil sebelum game dibuka: properti ANGLE bersifat global, jadi dipasang sesuai pengaturan game ini. Maks 2,5 detik. */
    static void prepareLaunch(final Context ctx, final Game g) {
        if (!Sh.ready2()) return;
        final Context c = ctx.getApplicationContext();
        final int idx = texIndex(c, g);
        Thread t = new Thread(() -> {
            try {
                setFeat(c, idx);
            } catch (Throwable ignored) {
            }
        }, "xz-tex-launch");
        t.start();
        try {
            t.join(2500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Deteksi dukungan ANGLE: 2 = terdeteksi, 1 = mungkin (butuh paket ANGLE), 0 = tidak didukung. */
    static int angleSupport(Context c) {
        try {
            c.getPackageManager().getPackageInfo("com.android.angle", 0);
            return 2;
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 35) return 2;
        return Build.VERSION.SDK_INT >= 29 ? 1 : 0;
    }

    static String angleLabel(Context c) {
        int s = angleSupport(c);
        return s == 2 ? "Terdeteksi" : s == 1 ? "Mungkin, butuh paket ANGLE di sistem" : "Tidak didukung (Android di bawah 10)";
    }

    private static boolean direct() {
        Context c = GameStore.ctx();
        return c != null && Perms.canSecure(c);
    }

    private static String get(String key) {
        if (direct()) {
            try {
                String s = android.provider.Settings.Global.getString(GameStore.ctx().getContentResolver(), key);
                return s == null ? "" : s.trim();
            } catch (RuntimeException ignored) {
            }
        }
        String[] r = Sh.exec("settings get global " + key);
        if (r == null || r.length < 2 || !"0".equals(r[0])) return null;
        String s = r[1] == null ? "" : r[1].trim();
        return s.isEmpty() || "null".equals(s) ? "" : s;
    }

    private static boolean put(String key, String val) {
        if (direct()) {
            try {
                return android.provider.Settings.Global.putString(GameStore.ctx().getContentResolver(), key, val);
            } catch (RuntimeException ignored) {
            }
        }
        String[] r = val.isEmpty() ? Sh.exec("settings delete global " + key) : Sh.exec("settings put global " + key + " " + val);
        return r != null && "0".equals(r[0]);
    }

    /** Terapkan satu nilai ke banyak paket sekaligus, digabung dengan isi yang sudah ada supaya paket lain tidak hilang. */
    static boolean writeDrivers(java.util.List<String> targets, String value) {
        String pk = get(K_PKGS), vl = get(K_VALS);
        if (pk == null || vl == null) return false;
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        String[] a = pk.isEmpty() ? new String[0] : pk.split(",");
        String[] b = vl.isEmpty() ? new String[0] : vl.split(",");
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            String p = a[i].trim(), v = b[i].trim();
            if (p.matches("[A-Za-z0-9._]+") && v.matches("angle|native|default")) m.put(p, v);
        }
        for (String pkg : targets) {
            if (!pkg.matches("[A-Za-z0-9._]+")) continue;
            if ("default".equals(value)) m.remove(pkg);
            else m.put(pkg, value);
        }
        StringBuilder ps = new StringBuilder(), vs = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : m.entrySet()) {
            if (ps.length() > 0) {
                ps.append(',');
                vs.append(',');
            }
            ps.append(e.getKey());
            vs.append(e.getValue());
        }
        return put(K_PKGS, ps.toString()) & put(K_VALS, vs.toString());
    }

    private static boolean writeDriver(String pkg, String value) {
        return writeDrivers(java.util.Collections.singletonList(pkg), value);
    }

    /** Game populer yang diset ANGLE sekaligus (sama dengan perintah settings put global di bawah). */
    static final String[] POPULAR = {"com.dts.freefireth", "com.dts.freefiremax", "com.mobile.legends", "com.tencent.ig",
            "com.garena.game.codm", "com.roblox.client", "com.miHoYo.GenshinImpact", "jp.konami.pesam", "com.ea.gp.fifamobile"};
    private static final String K_DIALOG = "show_angle_in_use_dialog_box";

    static boolean dialogOn(Context c) {
        try {
            return android.provider.Settings.Global.getInt(c.getContentResolver(), K_DIALOG, 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Dialog sistem "ANGLE in use" (show_angle_in_use_dialog_box) aktif atau mati. */
    static void setDialog(final Context ctx, final boolean on, final Done cb) {
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = put(K_DIALOG, on ? "1" : "0");
            } catch (Throwable ignored) {
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-angle-dlg").start();
    }

    /** ANGLE untuk daftar game populer, digabung dengan isi yang sudah ada. */
    static void applyPopular(final Context ctx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = writeDrivers(java.util.Arrays.asList(POPULAR), "angle");
            } catch (Throwable ignored) {
            }
            if (ok) {
                for (String p : POPULAR) {
                    sp(c).edit().putInt("drv_" + p, 2).apply();
                    GameStore.putBool("angle_" + p, true);
                }
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-angle-pop").start();
    }

    /** Hapus semua pilihan driver (settings delete global angle_gl_driver_selection_pkgs dan values). */
    static void clearAll(final Context ctx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = put(K_PKGS, "") & put(K_VALS, "");
            } catch (Throwable ignored) {
            }
            if (ok) {
                java.util.ArrayList<String> all = new java.util.ArrayList<>(java.util.Arrays.asList(POPULAR));
                for (Game g : GameStore.games) all.add(g.pkg);
                for (String p : all) {
                    sp(c).edit().putInt("drv_" + p, 0).apply();
                    GameStore.putBool("angle_" + p, false);
                }
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-angle-clr").start();
    }

    /** Terapkan pilihan driver berbeda per paket sekaligus (dipakai Import Preset). Nilai: 0 default, 1 native, 2 angle. */
    static void applyPreset(final Context ctx, final java.util.Map<String, Integer> m, final Done cb) {
        final Context c = ctx.getApplicationContext();
        final java.util.Map<String, Integer> copy = new java.util.LinkedHashMap<>(m);
        new Thread(() -> {
            boolean ok = true;
            try {
                for (int v = 0; v < 3; v++) {
                    java.util.ArrayList<String> list = new java.util.ArrayList<>();
                    for (java.util.Map.Entry<String, Integer> e : copy.entrySet()) if (e.getValue() == v) list.add(e.getKey());
                    if (!list.isEmpty()) ok &= writeDrivers(list, DRIVER_VALUES[v]);
                }
            } catch (Throwable t) {
                ok = false;
            }
            if (ok) {
                for (java.util.Map.Entry<String, Integer> e : copy.entrySet()) {
                    sp(c).edit().putInt("drv_" + e.getKey(), e.getValue()).apply();
                    GameStore.putBool("angle_" + e.getKey(), e.getValue() == 2);
                }
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-angle-preset").start();
    }

    /** Terapkan pilihan yang sama ke semua game di library. */
    static void setDriverAll(final Context ctx, final int idx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        final int i = Math.max(0, Math.min(2, idx));
        final java.util.ArrayList<String> pk = new java.util.ArrayList<>();
        for (Game g : GameStore.games) pk.add(g.pkg);
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = writeDrivers(pk, DRIVER_VALUES[i]);
            } catch (Throwable ignored) {
            }
            if (ok) {
                for (String p : pk) {
                    sp(c).edit().putInt("drv_" + p, i).apply();
                    GameStore.putBool("angle_" + p, i == 2);
                }
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-angle-all").start();
    }

    static int index(int pct) {
        int best = LEVELS.length - 1, diff = Integer.MAX_VALUE;
        for (int i = 0; i < LEVELS.length; i++) {
            int d = Math.abs(LEVELS[i] - pct);
            if (d < diff) {
                diff = d;
                best = i;
            }
        }
        return best;
    }

    static String name(int pct) {
        return NAMES[index(pct)];
    }
    private static final Handler H = new Handler(Looper.getMainLooper());

    interface Done {
        void done(boolean ok);
    }

    private GameGfx() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
    }

    static int level(Context c) {
        return LEVELS[index(sp(c).getInt("gfx_scale", 100))];
    }

    /** Grafik per game: tiap game punya tingkatnya sendiri. */
    static int level(Context c, Game g) {
        return LEVELS[index(sp(c).getInt("gfx_scale_" + g.pkg, 100))];
    }

    static void setLevel(Context c, Game g, int pct) {
        sp(c).edit().putInt("gfx_scale_" + g.pkg, LEVELS[index(pct)]).apply();
    }

    static void setLevel(Context c, int pct) {
        sp(c).edit().putInt("gfx_scale", LEVELS[index(pct)]).apply();
    }

    static boolean applied(Context c) {
        return sp(c).getLong("gfx_applied_at", 0) > 0;
    }

    private static int even(float v) {
        return Math.max(2, Math.round(v / 2f) * 2);
    }

    /** Turunkan resolusi ke pct persen. Dipanggil dari thread mana saja; hasil di thread utama. */
    static void apply(final Context ctx, final int pct, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                if (pct >= 100) {
                    ok = reset();
                } else {
                    String[] sz = Sh.exec("wm size");
                    String[] dn = Sh.exec("wm density");
                    int[] wh = parse(sz[1], "Physical size:", 'x');
                    int[] d = parse(dn[1], "Physical density:", ' ');
                    if (wh != null && d != null) {
                        float f = pct / 100f;
                        int w = Math.min(wh[0], wh[1]), h = Math.max(wh[0], wh[1]);
                        boolean land = wh[0] > wh[1];
                        int nw = even(w * f), nh = even(h * f);
                        int nd = Math.max(120, Math.round(d[0] * f));
                        String size = land ? nh + "x" + nw : nw + "x" + nh;
                        String[] r1 = Sh.exec("wm size " + size);
                        String[] r2 = Sh.exec("wm density " + nd);
                        ok = "0".equals(r1[0]) && "0".equals(r2[0]);
                        if (ok) sp(c).edit().putLong("gfx_applied_at", System.currentTimeMillis()).apply();
                        else reset();
                    }
                }
            } catch (Throwable ignored) {
            }
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-gfx").start();
    }

    /** Kembalikan resolusi dan density bawaan. */
    static void restore(final Context ctx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = reset();
            if (ok) sp(c).edit().remove("gfx_applied_at").apply();
            final boolean res = ok;
            H.post(() -> {
                if (cb != null) cb.done(res);
            });
        }, "xz-gfx-r").start();
    }

    /** Dipanggil saat kembali ke Xzrex: kembalikan resolusi bila sudah lebih dari 20 detik sejak diterapkan. */
    static void restoreIfStale(Context c) {
        long at = sp(c).getLong("gfx_applied_at", 0);
        if (at > 0 && System.currentTimeMillis() - at > 20000L) restore(c, null);
    }

    private static boolean reset() {
        try {
            String[] a = Sh.exec("wm size reset");
            String[] b = Sh.exec("wm density reset");
            return "0".equals(a[0]) && "0".equals(b[0]);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Ambil dua angka dari baris "label AxB" (atau satu angka bila sep=' '). Utamakan baris Override bila ada. */
    private static int[] parse(String out, String label, char sep) {
        if (out == null) return null;
        for (String line : out.split("\\n")) {
            line = line.trim();
            if (!line.startsWith(label)) continue;
            String v = line.substring(label.length()).trim();
            try {
                if (sep == 'x') {
                    String[] p = v.split("x");
                    return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())};
                }
                return new int[]{Integer.parseInt(v.split("\\s+")[0])};
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }
}
