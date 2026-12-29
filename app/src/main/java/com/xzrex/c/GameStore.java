package com.xzrex.c;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class GameStore {
    static final int MAX_LIB = 10;
    static final int MAX_ENERGY = 531;
    static int energy = 531;
    static final ArrayList<Game> games = new ArrayList<>();

    private static final int[] PALETTE = {0xFFF08A1C, 0xFF3B82F6, 0xFF8A8F9C, 0xFF2C3A4A,
            0xFFE0A21B, 0xFF2FA36B, 0xFF9B4FD0, XzTheme.c(0xFFD83A4A)};

    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList(
            "com.dts.freefireth", "com.dts.freefiremax", "com.mobile.legends",
            "com.tencent.ig", "com.pubg.imobile", "com.miHoYo.GenshinImpact",
            "com.HoYoverse.Nap", "com.HoYoverse.hkrpgoversea", "com.activision.callofduty.shooter",
            "com.supercell.clashofclans", "com.supercell.clashroyale", "com.supercell.brawlstars",
            "com.roblox.client", "com.mojang.minecraftpe", "com.riotgames.league.wildrift",
            "com.garena.game.kgid", "com.innersloth.spacemafia", "com.kiloo.subwaysurf"));

    private static SharedPreferences sp;
    private static Context appCtx;
    private static String sessionPkg;
    private static long sessionStart;

    static void init(Context c) {
        if (sp != null) return;
        sp = c.getApplicationContext().getSharedPreferences("xzrex", Context.MODE_PRIVATE);
        appCtx = c.getApplicationContext();
        energy = Math.max(0, Math.min(MAX_ENERGY, sp.getInt("energy_free", 0)));
    }

    static boolean getBool(String k, boolean def) {
        return sp.getBoolean(k, def);
    }

    static void putBool(String k, boolean v) {
        sp.edit().putBoolean(k, v).apply();
    }

    static String getStr(String k, String def) {
        return sp.getString(k, def);
    }

    static void putStr(String k, String v) {
        sp.edit().putString(k, v).apply();
    }

    /** Terapkan daftar game ber-ANGLE ke Settings.Global. Mengembalikan null jika sukses. */
    static String applyAngle(Context c) {
        StringBuilder pk = new StringBuilder(), vl = new StringBuilder();
        for (Game g : games) {
            if (getBool("angle_" + g.pkg, false)) {
                if (pk.length() > 0) {
                    pk.append(',');
                    vl.append(',');
                }
                pk.append(g.pkg);
                vl.append("angle");
            }
        }
        try {
            android.content.ContentResolver cr = c.getContentResolver();
            android.provider.Settings.Global.putString(cr, "angle_gl_driver_selection_pkgs", pk.toString());
            android.provider.Settings.Global.putString(cr, "angle_gl_driver_selection_values", vl.toString());
            return null;
        } catch (SecurityException e) {
            return "adb shell pm grant " + c.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
        }
    }

    static void addEnergy(int n) {
        energy = Math.min(MAX_ENERGY, energy + n);
        sp.edit().putInt("energy_free", energy).apply();
    }

    static Context ctx() {
        return appCtx;
    }

    /** Pro, Max, dan Ultra: energi tak terbatas (tampil "\u221E"). Free: saldo nyata, mulai dari 0 dan harus diisi. */
    static boolean unlimited() {
        return appCtx != null && Plans.rank(appCtx) > 0;
    }

    static boolean lacks(int cost) {
        return !unlimited() && energy < cost;
    }

    static void spend(int cost) {
        if (unlimited()) return;
        energy = Math.max(0, energy - cost);
        sp.edit().putInt("energy_free", energy).apply();
    }

    private static Set<String> set(String key) {
        return new HashSet<>(sp.getStringSet(key, new HashSet<String>()));
    }

    @SuppressWarnings("deprecation")
    static boolean isGame(ApplicationInfo ai) {
        if ((ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return true;
        if (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME) return true;
        return KNOWN.contains(ai.packageName);
    }

    static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode = ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    /** Menit pemakaian 90 hari terakhir per paket (butuh izin Usage Access). */
    static Map<String, Long> usage(Context c) {
        Map<String, Long> m = new HashMap<>();
        if (!hasUsageAccess(c)) return m;
        try {
            UsageStatsManager u = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            Map<String, UsageStats> s = u.queryAndAggregateUsageStats(now - 90L * 24 * 3600 * 1000, now);
            for (Map.Entry<String, UsageStats> e : s.entrySet()) {
                m.put(e.getKey(), e.getValue().getTotalTimeInForeground() / 60000L);
            }
        } catch (Exception ignored) {
        }
        return m;
    }

    static long minutesOf(String pkg, Map<String, Long> usage) {
        long st = sp.getLong("min_" + pkg, 0);
        Long u = usage.get(pkg);
        return Math.max(st, u == null ? 0 : u);
    }

    static boolean isAdded(String pkg) {
        for (Game g : games) if (g.pkg.equals(pkg)) return true;
        return false;
    }

    static void setAdded(Context c, String pkg, boolean on) {
        if (on) {
            addManual(c, pkg);
        } else {
            Set<String> m = set("manual");
            m.remove(pkg);
            Set<String> h = set("hidden");
            h.add(pkg);
            sp.edit().putStringSet("manual", m).putStringSet("hidden", h).apply();
        }
        scan(c);
    }

    /** Pindai aplikasi terpasang; library hanya berisi game yang ditambahkan manual lewat Add Game. */
    static void scan(Context c) {
        init(c);
        PackageManager pm = c.getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
        Set<String> hidden = set("hidden");
        Set<String> manual = set("manual");
        Map<String, Long> usage = usage(c);
        LinkedHashMap<String, Game> found = new LinkedHashMap<>();
        for (ResolveInfo ri : list) {
            String p = ri.activityInfo.packageName;
            if (p.equals(c.getPackageName()) || found.containsKey(p)) continue;
            boolean isManual = manual.contains(p);
            if (!isManual) continue;
            Game g = new Game(ri.loadLabel(pm).toString(), p, PALETTE[(p.hashCode() & 0x7fffffff) % PALETTE.length]);
            g.minutes = minutesOf(p, usage);
            g.last = sp.getLong("last_" + p, 0);
            found.put(p, g);
        }
        ArrayList<Game> all = new ArrayList<>(found.values());
        Collections.sort(all, new Comparator<Game>() {
            @Override
            public int compare(Game a, Game b) {
                if (a.last != b.last) return a.last > b.last ? -1 : 1;
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        games.clear();
        for (Game g : all) {
            if (games.size() >= MAX_LIB) break;
            games.add(g);
        }
    }

    static void addManual(Context c, String pkg) {
        init(c);
        Set<String> m = set("manual");
        m.add(pkg);
        Set<String> h = set("hidden");
        h.remove(pkg);
        sp.edit().putStringSet("manual", m).putStringSet("hidden", h).apply();
    }

    static void remove(Game g) {
        Set<String> m = set("manual");
        m.remove(g.pkg);
        Set<String> h = set("hidden");
        h.add(g.pkg);
        sp.edit().putStringSet("manual", m).putStringSet("hidden", h).apply();
        games.remove(g);
    }

    /** Dua game yang terakhir dimainkan; jika belum ada, dua game pertama. */
    static ArrayList<Game> recent() {
        ArrayList<Game> r = new ArrayList<>();
        ArrayList<Game> byLast = new ArrayList<>(games);
        Collections.sort(byLast, new Comparator<Game>() {
            @Override
            public int compare(Game a, Game b) {
                return a.last == b.last ? 0 : (a.last > b.last ? -1 : 1);
            }
        });
        for (Game g : byLast) if (g.last > 0 && r.size() < 2) r.add(g);
        if (r.isEmpty()) for (int i = 0; i < games.size() && i < 2; i++) r.add(games.get(i));
        return r;
    }

    static void played(Game g) {
        g.last = System.currentTimeMillis();
        sp.edit().putLong("last_" + g.pkg, g.last).apply();
    }

    static void beginSession(Game g) {
        sessionPkg = g.pkg;
        sessionStart = System.currentTimeMillis();
    }

    /** Dipanggil saat kembali ke aplikasi: tambahkan durasi bermain. */
    static void endSession() {
        if (sessionPkg == null) return;
        long min = (System.currentTimeMillis() - sessionStart) / 60000L;
        for (Game g : games) {
            if (g.pkg.equals(sessionPkg)) {
                g.minutes += min;
                sp.edit().putLong("min_" + g.pkg, g.minutes).apply();
            }
        }
        sessionPkg = null;
    }
}
