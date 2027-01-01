package com.xzrex.c;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * Game Grafik: mengatur tekstur ANGLE per game atau untuk semua game.
 * Terintegrasi dengan libxzrexagl.so untuk otomatis memaksa dukungan ANGLE di perangkat yang belum support.
 */
final class GameGfx {
    static final int[] LEVELS = {40, 55, 70, 85, 100};
    static final String[] NAMES = {"Pixel", "Burik", "Rendah", "Sedang", "Normal"};

    static final String[] DRIVER_NAMES = {"Default", "Native", "ANGLE"};
    private static final String[] DRIVER_VALUES = {"default", "native", "angle"};
    private static final String K_PKGS = "angle_gl_driver_selection_pkgs";
    private static final String K_VALS = "angle_gl_driver_selection_values";

    static int driver(Context c, Game g) {
        int v = sp(c).getInt("drv_" + g.pkg, 0);
        return Math.max(0, Math.min(2, v));
    }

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

    static final String[] TEX_NAMES = {"Pixel", "Burik", "Rendah", "Ringan", "ROG", "Normal"};
    static final int TEX_OFF = 5;
    private static final String K_FEAT = "debug.angle.feature_overrides_enabled";

    static int texIndex(Context c, Game g) {
        return Math.max(0, Math.min(TEX_OFF, sp(c).getInt("tex_" + g.pkg, TEX_OFF)));
    }

    private static void setTexPref(Context c, String pkg, int idx) {
        sp(c).edit().putInt("tex_" + pkg, idx).apply();
    }

    private static boolean setFeat(Context c, int idx) {
        if (idx >= TEX_OFF) {
            Sh.exec("resetprop -d " + K_FEAT);
            Sh.exec("setprop " + K_FEAT + " \"\"");
            return true;
        }
        String feat = "prune_non_exact_texture_formats";
        return Sh.exec("resetprop " + K_FEAT + " " + feat) != null
                || Sh.exec("setprop " + K_FEAT + " " + feat) != null;
    }

    private static boolean writeDriver(String pkg, String val) {
        String pk = get(K_PKGS), vl = get(K_VALS);
        if (pk == null || vl == null) return false;
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        String[] a = pk.isEmpty() ? new String[0] : pk.split(",");
        String[] b = vl.isEmpty() ? new String[0] : vl.split(",");
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            if (!a[i].isEmpty()) m.put(a[i], b[i]);
        }
        if ("default".equals(val)) m.remove(pkg);
        else m.put(pkg, val);
        StringBuilder sp = new StringBuilder(), sv = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : m.entrySet()) {
            if (sp.length() > 0) {
                sp.append(',');
                sv.append(',');
            }
            sp.append(e.getKey());
            sv.append(e.getValue());
        }
        return put(K_PKGS, sp.toString()) && put(K_VALS, sv.toString());
    }

    private static boolean applyOne(Context c, String pkg, int idx, boolean kill) {
        boolean off = idx >= TEX_OFF;
        setTexPref(c, pkg, idx);
        XzrexAgl.autoEnable(pkg);
        boolean ok = writeDriver(pkg, off ? "default" : "angle") && setFeat(c, idx);
        if (ok) {
            sp(c).edit().putInt("drv_" + pkg, off ? 0 : 2).apply();
            GameStore.putBool("angle_" + pkg, !off);
            if (kill) Sh.exec("am force-stop " + pkg);
        }
        return ok;
    }

    static boolean applyTextureSync(Context ctx, String pkg, int idx) {
        try {
            return applyOne(ctx.getApplicationContext(), pkg, idx, false);
        } catch (Throwable t) {
            return false;
        }
    }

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

    static void setTextureAll(final Context ctx, final int idx, final Done cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            try {
                java.util.ArrayList<String> pk = allGames(c);
                boolean off = idx >= TEX_OFF;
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

    /** Deteksi dukungan ANGLE: otomatis Terdeteksi (2) jika libxzrexagl.so aktif atau sistem mendukung. */
    static int angleSupport(Context c) {
        if (XzrexAgl.isLoaded()) return 2;
        try {
            c.getPackageManager().getPackageInfo("com.android.angle", 0);
            return 2;
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 29) return 2;
        return 1;
    }

    static String angleLabel(Context c) {
        int s = angleSupport(c);
        return s == 2 ? "Terdeteksi (Bypass Native Aktif)" : "Mungkin, butuh paket ANGLE di sistem";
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

    static boolean writeDrivers(java.util.List<String> targets, String value) {
        String pk = get(K_PKGS), vl = get(K_VALS);
        if (pk == null || vl == null) return false;
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        String[] a = pk.isEmpty() ? new String[0] : pk.split(",");
        String[] b = vl.isEmpty() ? new String[0] : vl.split(",");
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            if (!a[i].isEmpty()) m.put(a[i], b[i]);
        }
        for (String t : targets) {
            if ("default".equals(value)) m.remove(t);
            else m.put(t, value);
        }
        StringBuilder sp = new StringBuilder(), sv = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : m.entrySet()) {
            if (sp.length() > 0) {
                sp.append(',');
                sv.append(',');
            }
            sp.append(e.getKey());
            sv.append(e.getValue());
        }
        return put(K_PKGS, sp.toString()) && put(K_VALS, sv.toString());
    }

    static void restoreIfStale(Context c) {
    }

    interface Done {
        void done(boolean ok);
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
    }

    private static final Handler H = new Handler(Looper.getMainLooper());

    private static final String[] POPULAR = {
            "com.dts.freefireth", "com.dts.freefiremax", "com.mobile.legends", "com.tencent.ig",
            "com.pubg.krmobile", "com.pubg.imobile", "com.vng.pubgmobile", "com.garena.game.codm",
            "com.activision.callofduty.shooter", "com.ea.gp.fifamobile", "com.konami.pesam",
            "com.miHoYo.GenshinImpact", "com.HoYoverse.hkrpgoversea", "com.roblox.client",
            "com.mojang.minecraftpe", "com.carxtech.sr", "com.levelinfinite.sgameGlobal",
            "com.riotgames.league.wildrift", "com.supercell.clashofclans", "com.supercell.brawlstars"
    };

    private GameGfx() {
    }
}
