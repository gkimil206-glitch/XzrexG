package com.xzrex.c;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Jendela monitor melayang (gaya SenseiX): ping, baterai, suhu, FPS, dan jam. Bisa digeser dan tiap item bisa dimatikan. */
final class DeviceMonitor {
    static final String[] KEYS = {"mon_signal", "mon_batt", "mon_temp", "mon_fps", "mon_time"};
    static final String[] NAMES = {"Monitor Signal", "Monitor Battery", "Monitor Temperature", "Monitor FPS", "Monitor Time"};

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static View view;
    private static final View[] groups = new View[5];
    private static final TextView[] items = new TextView[5];
    private static Runnable tick;
    private static volatile boolean pingOn;
    private static volatile String ping = "--";
    private static volatile double fps;
    private static long lastFrame;
    private static boolean fpsOn;
    private static final SimpleDateFormat SDF = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    private DeviceMonitor() {
    }

    static boolean showing() {
        return view != null;
    }

    static boolean canDraw(Context c) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
    }

    static boolean show(Context ctx) {
        if (view != null) return true;
        final Context c = ctx.getApplicationContext();
        if (!canDraw(c)) return false;
        final SharedPreferences sp = c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        final float d = c.getResources().getDisplayMetrics().density;
        final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);

        // layout: res/layout/monitoring.xml
        View row = android.view.LayoutInflater.from(c).inflate(R.layout.monitoring, null);
        RogMonitor.styleMonitor(row, PageHeader.accent(c));
        int[] gid = {R.id.signalitem, R.id.bateraiitem, R.id.suhuitem, R.id.fpsitem, R.id.waktuitem};
        int[] vid = {R.id.signal_value, R.id.battery_value, R.id.thermostat_value, R.id.fps_value, R.id.time_value};
        for (int i = 0; i < 5; i++) {
            groups[i] = row.findViewById(gid[i]);
            items[i] = (TextView) row.findViewById(vid[i]);
        }
        view = row;
        applyItems(c);

        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = sp.getInt("mon_x", 0);
        lp.y = sp.getInt("mon_y", Math.round(60 * d));
        row.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;
            int sx, sy;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX();
                        dy = e.getRawY();
                        sx = lp.x;
                        sy = lp.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = sx + Math.round(e.getRawX() - dx);
                        lp.y = sy + Math.round(e.getRawY() - dy);
                        try {
                            wm.updateViewLayout(view, lp);
                        } catch (RuntimeException ignored) {
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        sp.edit().putInt("mon_x", lp.x).putInt("mon_y", lp.y).apply();
                        return true;
                    default:
                        return true;
                }
            }
        });
        try {
            wm.addView(row, lp);
        } catch (RuntimeException e) {
            view = null;
            return false;
        }
        startFps();
        startPing();
        tick = new Runnable() {
            @Override
            public void run() {
                if (view == null) return;
                update(c, sp);
                H.postDelayed(this, 500);
            }
        };
        H.post(tick);
        return true;
    }

    static void hide(Context ctx) {
        if (view == null) return;
        Context c = ctx.getApplicationContext();
        pingOn = false;
        stopFps();
        H.removeCallbacksAndMessages(null);
        try {
            ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).removeView(view);
        } catch (RuntimeException ignored) {
        }
        view = null;
    }

    /** Tampilkan atau sembunyikan tiap item sesuai pilihan chip. */
    static void applyItems(Context ctx) {
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        boolean any = false;
        for (int i = 0; i < 5; i++) {
            boolean on = sp.getBoolean(KEYS[i], true);
            if (groups[i] != null) groups[i].setVisibility(on ? View.VISIBLE : View.GONE);
            any |= on;
        }
        if (view != null) view.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private static void update(Context c, SharedPreferences sp) {
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int lvl = 0;
        float temp = 0f;
        if (b != null) {
            int l = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0), s = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            lvl = Math.round(l * 100f / Math.max(1, s));
            temp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        }
        items[0].setText(ping);
        items[1].setText(lvl + "%");
        items[2].setText(String.format(Locale.US, "%.1f\u00B0C", temp));
        items[3].setText(Math.round(fps) + " FPS");
        items[4].setText(SDF.format(new Date()));
    }

    private static final Choreographer.FrameCallback FRAME = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long t) {
            if (!fpsOn) return;
            if (lastFrame != 0 && t > lastFrame) fps = fps * 0.9 + (1_000_000_000.0 / (t - lastFrame)) * 0.1;
            lastFrame = t;
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private static void startFps() {
        if (fpsOn) return;
        fpsOn = true;
        lastFrame = 0;
        fps = 0;
        Choreographer.getInstance().postFrameCallback(FRAME);
    }

    private static void stopFps() {
        fpsOn = false;
        Choreographer.getInstance().removeFrameCallback(FRAME);
    }

    private static void startPing() {
        if (pingOn) return;
        pingOn = true;
        new Thread(() -> {
            while (pingOn) {
                long t0 = System.nanoTime();
                String res;
                try (Socket s = new Socket()) {
                    s.connect(new InetSocketAddress("8.8.8.8", 53), 1500);
                    res = ((System.nanoTime() - t0) / 1_000_000) + "ms";
                } catch (Exception e) {
                    res = "--";
                }
                ping = res;
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ex) {
                    return;
                }
            }
        }).start();
    }
}
