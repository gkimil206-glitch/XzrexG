package com.xzrex.c;

import android.app.ActivityManager;
import android.content.Context;
import android.view.Choreographer;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/** Real device statistics (RAM, CPU, display frame rate). */
final class Stats {
    private static long lastIdle = -1, lastTotal = -1;
    private static int frames;
    private static long fpsStart;
    private static int fpsVal = 0;
    private static boolean fpsOn;

    private static final Choreographer.FrameCallback FRAME = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long t) {
            frames++;
            long now = t / 1000000L;
            if (fpsStart == 0) fpsStart = now;
            if (now - fpsStart >= 1000) {
                fpsVal = Math.round(frames * 1000f / (now - fpsStart));
                frames = 0;
                fpsStart = now;
            }
            if (fpsOn) Choreographer.getInstance().postFrameCallback(this);
        }
    };

    static void startFps() {
        if (fpsOn) return;
        fpsOn = true;
        frames = 0;
        fpsStart = 0;
        Choreographer.getInstance().postFrameCallback(FRAME);
    }

    static void stopFps() {
        fpsOn = false;
    }

    static int fps() {
        return fpsVal;
    }

    static int ram(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.totalMem > 0 ? (int) ((mi.totalMem - mi.availMem) * 100L / mi.totalMem) : 0;
    }

    static long freeMb(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem / (1024 * 1024);
    }

    /** CPU load in percent. Tries /proc/stat, then CPU frequency ratio, then load average. */
    static int cpu() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) {
            String[] p = r.readLine().trim().split("\\s+");
            long idle = Long.parseLong(p[4]) + Long.parseLong(p[5]);
            long total = 0;
            for (int i = 1; i < Math.min(p.length, 9); i++) total += Long.parseLong(p[i]);
            int res = -1;
            if (lastTotal >= 0 && total > lastTotal) {
                res = Math.round(100f * (1f - (idle - lastIdle) / (float) (total - lastTotal)));
            }
            lastIdle = idle;
            lastTotal = total;
            if (res >= 0) return Math.max(0, Math.min(100, res));
        } catch (Exception ignored) {
        }
        try {
            long cur = 0, max = 0;
            for (int i = 0; i < 16; i++) {
                File f = new File("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
                File m = new File("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
                if (!f.exists() || !m.exists()) continue;
                cur += readLong(f);
                max += readLong(m);
            }
            if (max > 0) return (int) Math.max(0, Math.min(100, cur * 100 / max));
        } catch (Exception ignored) {
        }
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/loadavg"))) {
            float l = Float.parseFloat(r.readLine().split(" ")[0]);
            int n = Runtime.getRuntime().availableProcessors();
            return Math.max(0, Math.min(100, Math.round(100f * l / n)));
        } catch (Exception ignored) {
        }
        return 0;
    }

    private static long readLong(File f) throws Exception {
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            return Long.parseLong(r.readLine().trim());
        }
    }
}
