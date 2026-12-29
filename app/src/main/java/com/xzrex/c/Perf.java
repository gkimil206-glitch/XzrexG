package com.xzrex.c;

import android.app.ActivityManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.util.List;

/** Aksi otomatis per game saat Launch: bersih RAM dan Do Not Disturb. */
final class Perf {
    static void apply(Context c, Game g) {
        GameGfx.prepareLaunch(c, g);
        if (SettingsSheet.opt(g, 3)) cleanRam(c, g.pkg);
        if (SettingsSheet.opt(g, 2)) setDnd(c, true);
        if (Booster.forceClose()) forceStopOthers(c, g.pkg);
    }

    /** Mode ADVANCE: tutup paksa aplikasi non-sistem lain lewat Shizuku/ADB, kecuali Xzrex, game, launcher, keyboard, dan Shizuku. */
    static void forceStopOthers(final Context c, final String keep) {
        if (!Sh.ready2()) return;
        PackageManager pm = c.getPackageManager();
        final java.util.Set<String> skip = new java.util.HashSet<>();
        skip.add(c.getPackageName());
        skip.add(keep);
        skip.add("moe.shizuku.privileged.api");
        try {
            android.content.Intent home = new android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) skip.add(ri.activityInfo.packageName);
            String ime = android.provider.Settings.Secure.getString(c.getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
            android.content.ComponentName cn = ime == null ? null : android.content.ComponentName.unflattenFromString(ime);
            if (cn != null) skip.add(cn.getPackageName());
        } catch (RuntimeException ignored) {
        }
        final java.util.ArrayList<String> targets = new java.util.ArrayList<>();
        for (ApplicationInfo a : pm.getInstalledApplications(0)) {
            if (skip.contains(a.packageName)) continue;
            if ((a.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0) continue;
            if (!a.packageName.matches("[A-Za-z0-9._]+")) continue;
            targets.add(a.packageName);
        }
        new Thread(() -> {
            for (String p : targets) {
                try {
                    Sh.exec("am force-stop " + p);
                } catch (Throwable ignored) {
                }
            }
        }, "xz-boost").start();
    }

    static void cleanRam(Context c, String keep) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return;
        PackageManager pm = c.getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        for (ApplicationInfo a : apps) {
            if (a.packageName.equals(c.getPackageName()) || a.packageName.equals(keep)) continue;
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            try {
                am.killBackgroundProcesses(a.packageName);
            } catch (RuntimeException ignored) {
            }
        }
    }

    static void setDnd(Context c, boolean on) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) return;
        SharedPreferences sp = c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        if (on) {
            sp.edit().putBoolean("dnd_by_launch", true).apply();
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE);
        } else if (sp.getBoolean("dnd_by_launch", false)) {
            sp.edit().putBoolean("dnd_by_launch", false).apply();
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        }
    }

    static void restore(Context c) {
        setDnd(c, false);
    }
}
