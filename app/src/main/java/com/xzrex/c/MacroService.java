package com.xzrex.c;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/** Menjalankan ketukan layar untuk fitur Macro. Aktifkan lewat Pengaturan > Aksesibilitas > Xzrex Macro. */
public class MacroService extends AccessibilityService {
    static volatile MacroService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        try {
            android.accessibilityservice.AccessibilityServiceInfo info = getServiceInfo();
            if (info != null) {
                info.eventTypes = 0;
                setServiceInfo(info);
            }
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    interface TapDone {
        void done(boolean completed);
    }

    /** Ketuk satu titik layar (koordinat piksel). */
    boolean tap(int x, int y, long durationMs) {
        return tap(x, y, durationMs, null);
    }

    /** Ketuk satu titik; done dipanggil saat gestur selesai (true) atau dibatalkan/ditolak (false). */
    boolean tap(int x, int y, long durationMs, final TapDone done) {
        Path p = new Path();
        p.moveTo(x, y);
        GestureDescription.StrokeDescription s = new GestureDescription.StrokeDescription(p, 0, Math.max(1, durationMs));
        GestureResultCallback cb = done == null ? null : new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                done.done(true);
            }

            @Override
            public void onCancelled(GestureDescription g) {
                done.done(false);
            }
        };
        boolean ok = false;
        try {
            ok = dispatchGesture(new GestureDescription.Builder().addStroke(s).build(), cb,
                    new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (RuntimeException ignored) {
        }
        if (!ok && done != null) done.done(false);
        return ok;
    }

    /** Geser satu jari dari (x1, y1) ke (x2, y2); dipakai macro bertipe Drag. */
    boolean swipe(int x1, int y1, int x2, int y2, long durationMs, final TapDone done) {
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        GestureDescription.StrokeDescription s = new GestureDescription.StrokeDescription(p, 0, Math.max(1, durationMs));
        GestureResultCallback cb = done == null ? null : new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                done.done(true);
            }

            @Override
            public void onCancelled(GestureDescription g) {
                done.done(false);
            }
        };
        boolean ok = false;
        try {
            ok = dispatchGesture(new GestureDescription.Builder().addStroke(s).build(), cb,
                    new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (RuntimeException ignored) {
        }
        if (!ok && done != null) done.done(false);
        return ok;
    }

    /** Beberapa ketukan sekaligus dalam satu gestur (jauh lebih sedikit panggilan ke sistem). */
    boolean tapBatch(int x, int y, int count, long intervalMs, final TapDone done) {
        int n = Math.max(1, Math.min(Math.max(1, GestureDescription.getMaxStrokeCount()), count));
        long step = Math.max(1, intervalMs);
        long dur = Math.max(1, Math.min(8, step));
        GestureDescription.Builder b = new GestureDescription.Builder();
        for (int i = 0; i < n; i++) {
            Path p = new Path();
            p.moveTo(x, y);
            b.addStroke(new GestureDescription.StrokeDescription(p, i * step, dur));
        }
        GestureResultCallback cb = done == null ? null : new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                done.done(true);
            }

            @Override
            public void onCancelled(GestureDescription g) {
                done.done(false);
            }
        };
        boolean ok = false;
        try {
            ok = dispatchGesture(b.build(), cb, new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (RuntimeException ignored) {
        }
        if (!ok && done != null) done.done(false);
        return ok;
    }

    /**
     * Multi-touch: beberapa titik diketuk bersamaan dalam satu gestur (tiap titik = satu jari).
     * Stroke yang mulai pada waktu sama dijalankan sebagai jari terpisah, jadi tidak saling membatalkan.
     */
    boolean tapMulti(int[] xs, int[] ys, int count, long intervalMs, final TapDone done) {
        int pts = Math.min(xs.length, ys.length);
        if (pts <= 0) return false;
        int maxStrokes = Math.max(1, GestureDescription.getMaxStrokeCount());
        pts = Math.min(pts, maxStrokes);
        int n = Math.max(1, Math.min(Math.min(maxStrokes, count), maxStrokes / pts));
        long step = Math.max(1, intervalMs);
        long dur = Math.max(1, Math.min(8, step));
        GestureDescription.Builder b = new GestureDescription.Builder();
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < pts; j++) {
                Path p = new Path();
                p.moveTo(xs[j], ys[j]);
                b.addStroke(new GestureDescription.StrokeDescription(p, i * step, dur));
            }
        }
        GestureResultCallback cb = done == null ? null : new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                done.done(true);
            }

            @Override
            public void onCancelled(GestureDescription g) {
                done.done(false);
            }
        };
        boolean ok = false;
        try {
            ok = dispatchGesture(b.build(), cb, new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (RuntimeException ignored) {
        }
        if (!ok && done != null) done.done(false);
        return ok;
    }
}
