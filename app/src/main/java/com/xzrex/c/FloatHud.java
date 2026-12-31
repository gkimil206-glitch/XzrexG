package com.xzrex.c;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Semua fitur Floating Panel Xzrex (jendela overlay + aksi sistem).
 * Index tile: 0 Visual, 1 Pengaturan, 2 Monitoring, 3 Crosshair, 4 Sensitivity, 5 Screenshot,
 * 6 Kunci Orientasi, 7 DND, 8 Tampilkan Sentuhan, 9 Pembersih RAM, 10 Ping, 11 Speed UP.
 */
final class FloatHud {
    private static final int RED = XzTheme.c(0xFFE8281C), CARD = XzTheme.c(0xF2160E0E), MUT = 0xFFB89A9A;
    private static final int[] COLORS = {0xFF00E676, 0xFF00E5FF, 0xFFFF3B30, 0xFFFFEB3B, 0xFFFFFFFF, 0xFFFF4081, 0xFFFF9100, 0xFF7C4DFF};

    private final Context app;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final float dp;
    Runnable onHidePanel;
    /** Dipanggil saat tombol X kartu fitur ditekan: panel utama muncul lagi. */
    Runnable onShowPanel;

    // monitor
    private View monitor;
    private TextView signalTv, fpsTv, tempTv, batTv, timeTv;
    private boolean monitorPing;
    private int batPct = -1;
    private float batTemp = -1f;
    private boolean batRegistered;
    private final BroadcastReceiver batReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            readBattery(i);
        }
    };
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateMonitor();
            handler.postDelayed(this, 1000L);
        }
    };

    // ping
    private volatile int pingMs = -1;
    private volatile boolean pingOn;
    private Thread pingThread;

    // crosshair
    private static final int[] CROSS_COLORS = {0xFF00E676, 0xFFFF3B30, 0xFF00E5FF, 0xFFFFEB3B, 0xFFFFFFFF};
    private LinearLayout crossCard;
    private FrameLayout crossView;
    private View dragLayer;
    private TextView posTv;
    private boolean crossOn, cOutline;
    private int cStyle, cColor, cSize, cThick, cOx, cOy, cArgb, cAlpha = 100;
    private android.content.SharedPreferences.OnSharedPreferenceChangeListener cfgListener;
    private final android.content.SharedPreferences cfg;

    // visual
    private LinearLayout visualCard;
    private View tint;
    private boolean tintOn;
    private int tintColor = 1, tintAlpha = 25;
    private float brightness = -1f;
    private View brightHolder;

    // sens
    private LinearLayout sensCard;

    // orientation / keep awake
    private View orientHolder;
    private View awakeHolder;

    /** Warna fitur floating mengikuti warna tema Xzrex. */
    private void applyAccent() {
        int a = PageHeader.accent(app) | 0xFF000000;
        MY = a;
        MY_DIM = 0xFF000000 | (Math.round(((a >> 16) & 255) * 0.22f) << 16) | (Math.round(((a >> 8) & 255) * 0.22f) << 8) | Math.round((a & 255) * 0.22f);
    }

    FloatHud(Context ctx) {
        app = ctx.getApplicationContext();
        wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
        dp = app.getResources().getDisplayMetrics().density;
        cfg = app.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        applyAccent();
        cStyle = cfg.getInt("cross_style", 0);
        cColor = cfg.getInt("cross_color", 0);
        cSize = cfg.getInt("cross_size", 20);
        cThick = cfg.getInt("cross_thick", 2);
        cOutline = cfg.getBoolean("cross_outline", true);
        cOx = cfg.getInt("cross_x", 0);
        cOy = cfg.getInt("cross_y", 0);
        cArgb = cfg.getInt("cross_argb", 0);
        cAlpha = cfg.getInt("cross_alpha", 100);
        cfgListener = (sp0, key) -> {
            if (key == null || !key.startsWith("cross_")) return;
            cStyle = cfg.getInt("cross_style", 0);
            cColor = cfg.getInt("cross_color", 0);
            cSize = cfg.getInt("cross_size", 20);
            cThick = cfg.getInt("cross_thick", 2);
            cOutline = cfg.getBoolean("cross_outline", true);
            cOx = cfg.getInt("cross_x", 0);
            cOy = cfg.getInt("cross_y", 0);
            cArgb = cfg.getInt("cross_argb", 0);
            cAlpha = cfg.getInt("cross_alpha", 100);
            if ("cross_on".equals(key)) {
                boolean v = cfg.getBoolean("cross_on", false);
                if (v != crossOn) {
                    crossOn = v;
                    syncCross();
                }
            }
            refreshCross();
        };
        cfg.registerOnSharedPreferenceChangeListener(cfgListener);
    }

    // ---------------- helpers ----------------

    private int type() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private WindowManager.LayoutParams params(int w, int h, int gravity, boolean touchable) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        if (!touchable) flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        // Tanpa FLAG_SPLIT_TOUCH, jari kedua di jendela overlay lain diabaikan sistem (penyebab tidak multi-touch).
        else flags |= WindowManager.LayoutParams.FLAG_SPLIT_TOUCH;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, h, type(), flags, PixelFormat.TRANSLUCENT);
        lp.gravity = gravity;
        return lp;
    }

    /** Animasi masuk: kartu meluncur dari kanan sambil memudar masuk. */
    private void animIn(View v) {
        applyAccent();
        FloatAnim.in(app, v, 40 * dp, 280);
    }

    /** Animasi keluar lalu hapus jendela. */
    private void animOut(final View v) {
        if (v == null) return;
        FloatAnim.out(app, v, 40 * dp, 200, () -> removeQuiet(v));
    }

    private boolean addAnim(View v, WindowManager.LayoutParams lp) {
        boolean ok = add(v, lp);
        if (ok) animIn(v);
        return ok;
    }

    private boolean add(View v, WindowManager.LayoutParams lp) {
        try {
            wm.addView(v, lp);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void removeQuiet(View v) {
        if (v == null) return;
        try {
            wm.removeViewImmediate(v);
        } catch (RuntimeException ignored) {
        }
    }

    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private GradientDrawable roundedStroke(int color, float radius, int stroke) {
        GradientDrawable g = rounded(color, radius);
        g.setStroke(Math.round(1.5f * dp), stroke);
        return g;
    }

    private void toast(String s) {
        Notice.show(app, s);
    }

    private TextView label(String t, int color, float sp, boolean bold) {
        TextView tv = new TextView(app);
        tv.setText(t);
        tv.setTextColor(color);
        tv.setTextSize(sp);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private Button btn(String text) {
        Button b = new Button(app);
        b.setText(text);
        b.setTextColor(0xFFFFFFFF);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setBackgroundResource(R.drawable.fx_btn);
        b.setTextSize(13);
        b.setStateListAnimator(null);
        return b;
    }

    private LinearLayout.LayoutParams lpw() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private LinearLayout.LayoutParams lpm(int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = Math.round(top * dp);
        return l;
    }

    /** Kartu bergaya Xzrex (merah gelap) dengan judul, tombol reset kecil, dan saklar. */
    private LinearLayout card(String title, boolean checked, CompoundButton.OnCheckedChangeListener l, final Runnable close) {
        return card(title, checked, l, close, null);
    }

    /** Baris bagian: label di kiri, nilai beraksen di kanan (seperti pengaturan referensi). */
    private LinearLayout section(LinearLayout card, String label, TextView value, int topMargin) {
        LinearLayout row = new LinearLayout(app);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(label, 0xFFE6DADA, 14, false), new LinearLayout.LayoutParams(0, -2, 1f));
        if (value != null) row.addView(value);
        card.addView(row, lpm(topMargin));
        return row;
    }

    private TextView valueTv(String t) {
        return label(t, 0xFFB7E4C7, 14, true);
    }

    private LinearLayout card(String title, boolean checked, CompoundButton.OnCheckedChangeListener l, final Runnable close, final Runnable reset) {
        int pad = Math.round(18 * dp);
        LinearLayout c = new LinearLayout(app);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(pad, pad, pad, pad);
        c.setBackgroundResource(R.drawable.bx_panel_hud);
        LinearLayout top = new LinearLayout(app);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View acc = new View(app);
        acc.setVisibility(View.GONE);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(Math.round(4 * dp), Math.round(18 * dp));
        al.rightMargin = Math.round(8 * dp);
        top.addView(acc, al);
        top.addView(label(title, 0xFFFFFFFF, 19, true), new LinearLayout.LayoutParams(0, -2, 1f));
        if (reset != null) {
            android.widget.FrameLayout rs = iconBox(Glyph.HISTORY, 0xFFFFFFFF, 18);
            rs.setBackgroundResource(R.drawable.fx_btn);
            rs.setOnClickListener(v -> reset.run());
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Math.round(38 * dp), Math.round(38 * dp));
            rl.rightMargin = Math.round(10 * dp);
            top.addView(rs, rl);
        }
        if (l != null) {
            top.addView(hexSwitch(checked, l));
        }
        android.widget.FrameLayout x = new android.widget.FrameLayout(app);
        x.setBackgroundResource(R.drawable.fx_btn);
        x.addView(new Glyph(app, Glyph.CLOSE, 0xFFFFFFFF), new android.widget.FrameLayout.LayoutParams(
                Math.round(14 * dp), Math.round(14 * dp), Gravity.CENTER));
        x.setOnClickListener(v -> {
            close.run();
            if (onShowPanel != null) onShowPanel.run();
        });
        LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(Math.round(34 * dp), Math.round(34 * dp));
        xl.leftMargin = Math.round(10 * dp);
        top.addView(x, xl);
        c.addView(top, lpw());
        return c;
    }

    private SeekBar seek(int max, int val, final SeekBar.OnSeekBarChangeListener l) {
        SeekBar s = new SeekBar(app);
        s.setMax(max);
        s.setProgress(val);
        s.setOnSeekBarChangeListener(l);
        s.setProgressDrawable(app.getResources().getDrawable(R.drawable.fx_seek_progress, app.getTheme()));
        s.setThumb(app.getResources().getDrawable(R.drawable.fx_seek_thumb, app.getTheme()));
        s.setSplitTrack(false);
        s.setPadding(Math.round(12 * dp), 0, Math.round(12 * dp), 0);
        return s;
    }

    private abstract static class Seeker implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar s) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar s) {
        }
    }

    // ---------------- 2. Monitoring Info ----------------

    void setMonitor(boolean on) {
        if (on) {
            if (monitor != null) return;
            View v;
            try {
                v = android.view.LayoutInflater.from(app).inflate(R.layout.monitoring, null);
            } catch (RuntimeException e) {
                return;
            }
            monitor = v;
            RogMonitor.styleMonitor(v, PageHeader.accent(app));
            signalTv = (TextView) v.findViewById(R.id.signal_value);
            batTv = (TextView) v.findViewById(R.id.battery_value);
            tempTv = (TextView) v.findViewById(R.id.thermostat_value);
            fpsTv = (TextView) v.findViewById(R.id.fps_value);
            timeTv = (TextView) v.findViewById(R.id.time_value);
            final WindowManager.LayoutParams mlp = params(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, true);
            if (!addAnim(monitor, mlp)) {
                monitor = null;
                return;
            }
            final View holder = v.findViewById(R.id.menu);
            holder.setOnTouchListener(new View.OnTouchListener() {
                private int ix, iy;
                private float tx, ty;
                private long down;

                @Override
                public boolean onTouch(View view, android.view.MotionEvent e) {
                    switch (e.getAction()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            ix = mlp.x;
                            iy = mlp.y;
                            tx = e.getRawX();
                            ty = e.getRawY();
                            down = System.currentTimeMillis();
                            return true;
                        case android.view.MotionEvent.ACTION_MOVE:
                            mlp.x = ix + (int) (e.getRawX() - tx);
                            mlp.y = iy + (int) (e.getRawY() - ty);
                            try {
                                if (monitor != null) wm.updateViewLayout(monitor, mlp);
                            } catch (RuntimeException ignored) {
                            }
                            return true;
                        case android.view.MotionEvent.ACTION_UP:
                            if (Math.abs(e.getRawX() - tx) < 10 && Math.abs(e.getRawY() - ty) < 10
                                    && System.currentTimeMillis() - down < 200) view.performClick();
                            return true;
                        default:
                            return false;
                    }
                }
            });
            if (!batRegistered) {
                readBattery(app.registerReceiver(batReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
                batRegistered = true;
            }
            PingHelper.mulaiLoopPing(app, 1000, ms -> {
                if (signalTv != null && monitor != null) signalTv.setText(ms);
            });
            RogMonitor.startFps();
            handler.removeCallbacks(tick);
            handler.post(tick);
        } else if (monitor != null) {
            handler.removeCallbacks(tick);
            animOut(monitor);
            monitor = null;
            PingHelper.stopLoopPing();
            RogMonitor.stopFps();
        }
    }

    private void readBattery(Intent i) {
        if (i == null) return;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level >= 0 && scale > 0) batPct = level * 100 / scale;
        int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        batTemp = t > 0 ? t / 10f : -1f;
    }

    /** Data monitor disalin dari RogMonitor + PingHelper milik SenseiX. */
    private void updateMonitor() {
        if (monitor == null || signalTv == null) return;
        batTv.setText(RogMonitor.getBatteryLevel(app) + "%");
        tempTv.setText(RogMonitor.getBatteryTemp(app) + "\u00B0C");
        fpsTv.setText(String.format(Locale.US, "%.0f FPS", RogMonitor.getFps()));
        timeTv.setText(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()));
        android.widget.ImageView sig = (android.widget.ImageView) monitor.findViewById(R.id.signal_icon);
        if (sig != null) {
            if (PingHelper.isConnectedWifi(app)) sig.setImageResource(R.drawable.ic_net_wifi);
            else if (PingHelper.isConnectedMobileData(app)) sig.setImageResource(R.drawable.ic_net_signal);
            else sig.setImageResource(R.drawable.ic_net_blocked);
        }
    }

    // ---------------- 10. Ping (pengukur latensi nyata) ----------------

    void setPing(boolean on) {
        pingOn = on;
        if (on) {
            if (pingThread == null || !pingThread.isAlive()) {
                pingThread = new Thread(() -> {
                    while (pingOn) {
                        long t0 = System.nanoTime();
                        int ms = -1;
                        try (Socket s = new Socket()) {
                            s.connect(new InetSocketAddress("8.8.8.8", 53), 1500);
                            ms = (int) ((System.nanoTime() - t0) / 1000000L);
                        } catch (Exception ignored) {
                        }
                        pingMs = ms;
                                        try {
                            Thread.sleep(2000);
                        } catch (InterruptedException e) {
                            return;
                        }
                    }
                });
                pingThread.setDaemon(true);
                pingThread.start();
            }
        }
    }

    // ---------------- 3. Crosshair ----------------

    private View rect(FrameLayout f, int color, float w, float h, float rot, float tx, float ty, boolean oval) {
        View v = new View(app);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (oval) g.setShape(GradientDrawable.OVAL);
        else g.setCornerRadius(Math.min(w, h) / 2f);
        v.setBackground(g);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.max(1, Math.round(w)), Math.max(1, Math.round(h)), Gravity.CENTER);
        f.addView(v, lp);
        v.setRotation(rot);
        v.setTranslationX(tx);
        v.setTranslationY(ty);
        return v;
    }

    private View ring(FrameLayout f, int color, float d, float stroke) {
        View v = new View(app);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x00000000);
        g.setStroke(Math.max(1, Math.round(stroke)), color);
        v.setBackground(g);
        f.addView(v, new FrameLayout.LayoutParams(Math.max(2, Math.round(d)), Math.max(2, Math.round(d)), Gravity.CENTER));
        return v;
    }

    /** Satu lapis crosshair dari View + drawable XML (tanpa Canvas). pad > 0 = lapisan outline. */
    private void layer(FrameLayout f, int style, int color, float s, float t, float pad) {
        float tt = t + pad;
        switch (style) {
            case 0: {
                ring(f, color, s * 0.8f + pad, tt);
                float tick = s * 0.28f + pad;
                float off = s * 0.4f + tick / 2f - tt / 2f;
                rect(f, color, tt, tick, 0, 0, -off, false);
                rect(f, color, tt, tick, 0, 0, off, false);
                rect(f, color, tick, tt, 0, -off, 0, false);
                rect(f, color, tick, tt, 0, off, 0, false);
                rect(f, color, tt + 1, tt + 1, 0, 0, 0, true);
                break;
            }
            case 1:
                rect(f, color, Math.max(s * 0.22f, t * 2) + pad, Math.max(s * 0.22f, t * 2) + pad, 0, 0, 0, true);
                break;
            case 2: {
                float arm = s * 0.3f + pad;
                float gap = s * 0.12f;
                float off = gap + arm / 2f;
                rect(f, color, tt, arm, 0, 0, -off, false);
                rect(f, color, tt, arm, 0, 0, off, false);
                rect(f, color, arm, tt, 0, -off, 0, false);
                rect(f, color, arm, tt, 0, off, 0, false);
                break;
            }
            case 3: {
                float len = s * 0.5f + pad;
                float dx = len * 0.35f;
                rect(f, color, len, tt, -40, -dx, 0, false);
                rect(f, color, len, tt, 40, dx, 0, false);
                break;
            }
            default:
                ring(f, color, s * 0.7f + pad, tt);
                rect(f, color, tt + 1, tt + 1, 0, 0, 0, true);
                break;
        }
    }

    private void fillCross(FrameLayout f, int style, int color, float s, float t, boolean outline) {
        f.removeAllViews();
        if (outline) layer(f, style, 0xFF000000, s, t, 2 * dp);
        layer(f, style, color, s, t, 0);
    }

    private int crossWindowPx() {
        return Math.round(cSize * dp * 1.6f + 24 * dp);
    }

    void setCrosshairCard(boolean on) {
        if (on) {
            if (crossCard != null) return;
            // lapisan geser: sentuh layar untuk memindahkan crosshair
            dragLayer = new View(app);
            dragLayer.setOnTouchListener(new View.OnTouchListener() {
                float lx, ly;

                @Override
                public boolean onTouch(View v, android.view.MotionEvent e) {
                    switch (e.getActionMasked()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            lx = e.getRawX();
                            ly = e.getRawY();
                            return true;
                        case android.view.MotionEvent.ACTION_MOVE:
                            cOx += Math.round(e.getRawX() - lx);
                            cOy += Math.round(e.getRawY() - ly);
                            lx = e.getRawX();
                            ly = e.getRawY();
                            applyCrossPos();
                            return true;
                        case android.view.MotionEvent.ACTION_UP:
                            cfg.edit().putInt("cross_x", cOx).putInt("cross_y", cOy).apply();
                            return true;
                        default:
                            return true;
                    }
                }
            });
            android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            if (!add(dragLayer, params(dm.widthPixels, dm.heightPixels, Gravity.TOP | Gravity.START, true))) dragLayer = null;

            crossCard = card("Crosshair", crossOn, (b, checked) -> {
                crossOn = checked;
                cfg.edit().putBoolean("cross_on", checked).apply();
                syncCross();
            }, () -> setCrosshairCard(false), null);

            // gaya
            LinearLayout styles = new LinearLayout(app);
            final FrameLayout[] tiles = new FrameLayout[5];
            for (int i = 0; i < 5; i++) {
                final int idx = i;
                FrameLayout t = new FrameLayout(app);
                t.setBackgroundResource(R.drawable.fx_tile_bg);
                FrameLayout pv = new FrameLayout(app);
                fillCross(pv, i, 0xFFFFFFFF, 26 * dp, 2 * dp, false);
                t.addView(pv, new FrameLayout.LayoutParams(-1, -1));
                t.setForeground(i == cStyle ? app.getResources().getDrawable(R.drawable.fx_tile_sel, app.getTheme()) : null);
                t.setOnClickListener(v -> {
                    cStyle = idx;
                    cfg.edit().putInt("cross_style", idx).apply();
                    for (int k = 0; k < 5; k++) {
                        tiles[k].setForeground(k == idx ? app.getResources().getDrawable(R.drawable.fx_tile_sel, app.getTheme()) : null);
                    }
                    refreshCross();
                });
                tiles[i] = t;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(48 * dp), 1f);
                lp.setMargins(Math.round(3 * dp), 0, Math.round(3 * dp), 0);
                styles.addView(t, lp);
            }
            crossCard.addView(styles, lpm(14));

            // warna
            LinearLayout colors = new LinearLayout(app);
            colors.setGravity(Gravity.CENTER_VERTICAL);
            final View[] chips = new View[CROSS_COLORS.length];
            for (int i = 0; i < CROSS_COLORS.length; i++) {
                final int idx = i;
                View chip = new View(app);
                GradientDrawable og = new GradientDrawable();
                og.setShape(GradientDrawable.OVAL);
                og.setColor(CROSS_COLORS[i]);
                chip.setBackground(og);
                chips[i] = chip;
                chip.setForeground(i == cColor ? app.getResources().getDrawable(R.drawable.fx_ring_circle, app.getTheme()) : null);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(32 * dp), 1f);
                lp.setMargins(Math.round(6 * dp), 0, Math.round(6 * dp), 0);
                chip.setOnClickListener(v -> {
                    cColor = idx;
                    cArgb = 0;
                    cfg.edit().putInt("cross_color", idx).remove("cross_argb").apply();
                    for (int k = 0; k < chips.length; k++) {
                        chips[k].setForeground(k == idx ? app.getResources().getDrawable(R.drawable.fx_ring_circle, app.getTheme()) : null);
                    }
                    refreshCross();
                });
                colors.addView(chip, lp);
            }
            crossCard.addView(colors, lpm(14));

            // size & thick
            final TextView szV = valueTv(String.valueOf(cSize));
            crossCard.addView(sliderRow("Size", 10, 60, cSize, szV, p -> {
                cSize = p;
                szV.setText(String.valueOf(p));
                cfg.edit().putInt("cross_size", p).apply();
                refreshCross();
            }), lpm(16));
            final TextView thV = valueTv(String.valueOf(cThick));
            crossCard.addView(sliderRow("Thick", 1, 8, cThick, thV, p -> {
                cThick = p;
                thV.setText(String.valueOf(p));
                cfg.edit().putInt("cross_thick", p).apply();
                refreshCross();
            }), lpm(10));

            // posisi + reset
            LinearLayout pos = new LinearLayout(app);
            pos.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout pt = new LinearLayout(app);
            pt.setOrientation(LinearLayout.VERTICAL);
            pt.addView(label("Drag the screen to move", 0xFFE6DADA, 13, false));
            posTv = label(cOx + ", " + cOy, 0xFFB89A9A, 13, false);
            pt.addView(posTv);
            pos.addView(pt, new LinearLayout.LayoutParams(0, -2, 1f));
            Button rs = btn("Reset");
            rs.setOnClickListener(v -> {
                cOx = 0;
                cOy = 0;
                cfg.edit().putInt("cross_x", 0).putInt("cross_y", 0).apply();
                applyCrossPos();
            });
            pos.addView(rs, new LinearLayout.LayoutParams(Math.round(86 * dp), Math.round(40 * dp)));
            crossCard.addView(pos, lpm(16));

            // outline
            LinearLayout ol = new LinearLayout(app);
            ol.setGravity(Gravity.CENTER_VERTICAL);
            ol.addView(label("Outline", 0xFFE6DADA, 14, true), new LinearLayout.LayoutParams(0, -2, 1f));
            ol.addView(styledSwitch(cOutline, (b, checked) -> {
                cOutline = checked;
                cfg.edit().putBoolean("cross_outline", checked).apply();
                refreshCross();
            }));
            crossCard.addView(ol, lpm(14));

            if (!addAnim(crossCard, panelParams())) crossCard = null;
        } else if (crossCard != null) {
            animOut(crossCard);
            crossCard = null;
            removeQuiet(dragLayer);
            dragLayer = null;
            posTv = null;
        }
    }

    private View styledSwitch(boolean checked, CompoundButton.OnCheckedChangeListener l) {
        return hexSwitch(checked, l);
    }

    /** Saklar segi enam yang sama dengan daftar deteksi game (Toggle, 50 x 27 dp). */
    private View hexSwitch(boolean checked, final CompoundButton.OnCheckedChangeListener l) {
        final Toggle t = new Toggle(app);
        final boolean[] st = {checked};
        t.setOn(checked);
        t.setLayoutParams(new LinearLayout.LayoutParams(Math.round(50 * dp), Math.round(27 * dp)));
        t.setOnClickListener(v -> {
            st[0] = !st[0];
            t.setOn(st[0]);
            if (l != null) l.onCheckedChanged(null, st[0]);
        });
        return t;
    }

    private interface IntCb {
        void on(int i);
    }

    /** Baris slider: label kiri, slider tengah, nilai kanan (seperti referensi). */
    private LinearLayout sliderRow(String label, int min, int max, int val, TextView value, final IntCb cb) {
        LinearLayout row = new LinearLayout(app);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(label, 0xFFE6DADA, 14, true), new LinearLayout.LayoutParams(Math.round(74 * dp), -2));
        final int mn = min;
        row.addView(seek(max - min, val - min, new Seeker() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                cb.on(p + mn);
            }
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(Math.round(58 * dp), -2);
        value.setGravity(Gravity.END);
        row.addView(value, vl);
        return row;
    }

    /** Kontrol segmen (pil gelap, segmen aktif merah). */
    private LinearLayout segmented(String[] opts, int sel, final IntCb cb) {
        final LinearLayout seg = new LinearLayout(app);
        seg.setBackgroundResource(R.drawable.fx_seg_bg);
        seg.setPadding(Math.round(3 * dp), Math.round(3 * dp), Math.round(3 * dp), Math.round(3 * dp));
        final TextView[] tv = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            TextView t = label(opts[i], 0xFFFFFFFF, 14, true);
            t.setGravity(Gravity.CENTER);
            t.setBackgroundResource(i == sel ? R.drawable.fx_seg_sel : 0);
            t.setOnClickListener(v -> {
                for (int k = 0; k < tv.length; k++) tv[k].setBackgroundResource(k == idx ? R.drawable.fx_seg_sel : 0);
                cb.on(idx);
            });
            tv[i] = t;
            seg.addView(t, new LinearLayout.LayoutParams(0, Math.round(38 * dp), 1f));
        }
        return seg;
    }

    /** Posisi kartu: di kanan layar, seperti panel referensi. */
    private WindowManager.LayoutParams panelParams() {
        android.util.DisplayMetrics dm = app.getResources().getDisplayMetrics();
        int w = Math.round(Math.min(400 * dp, Math.max(dm.widthPixels, dm.heightPixels) * 0.40f));
        WindowManager.LayoutParams lp = params(w, -2, Gravity.TOP | Gravity.END, true);
        lp.x = Math.round(10 * dp);
        lp.y = Math.round(10 * dp);
        return lp;
    }

    private LinearLayout colorRow(int sel, final IntCb cb) {
        LinearLayout colors = new LinearLayout(app);
        final View[] chips = new View[COLORS.length];
        for (int i = 0; i < COLORS.length; i++) {
            final int idx = i;
            View chip = new View(app);
            chip.setBackground(rounded(COLORS[i], 9 * dp));
            chips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(40 * dp), 1f);
            lp.setMargins(Math.round(3 * dp), 0, Math.round(3 * dp), 0);
            chip.setOnClickListener(v -> {
                markChips(chips, idx);
                cb.on(idx);
            });
            colors.addView(chip, lp);
        }
        markChips(chips, sel);
        return colors;
    }

    private void syncCross() {
        if (crossOn && crossView == null) {
            crossView = new FrameLayout(app);
            if (!add(crossView, crossParams())) {
                crossView = null;
                return;
            }
            refreshCross();
        } else if (!crossOn && crossView != null) {
            removeQuiet(crossView);
            crossView = null;
        }
    }

    private WindowManager.LayoutParams crossParams() {
        int px = crossWindowPx();
        WindowManager.LayoutParams lp = params(px, px, Gravity.CENTER, false);
        lp.x = cOx;
        lp.y = cOy;
        return lp;
    }

    private void applyCrossPos() {
        if (posTv != null) posTv.setText(cOx + ", " + cOy);
        if (crossView != null) {
            try {
                wm.updateViewLayout(crossView, crossParams());
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void markChips(View[] chips, int sel) {
        for (int i = 0; i < chips.length; i++) {
            chips[i].setForeground(i == sel ? app.getResources().getDrawable(R.drawable.fx_chip_ring, app.getTheme()) : null);
            chips[i].animate().scaleX(i == sel ? 1.08f : 1f).scaleY(i == sel ? 1.08f : 1f).setDuration(140).start();
        }
    }

    private void refreshCross() {
        if (crossView == null) return;
        java.io.File imgF = new java.io.File(app.getFilesDir(), "cross_img.png");
        android.graphics.Bitmap bm = null;
        if (cfg.getBoolean("cross_img_on", false) && imgF.exists()) {
            bm = android.graphics.BitmapFactory.decodeFile(imgF.getAbsolutePath());
        }
        if (bm != null) {
            crossView.removeAllViews();
            android.widget.ImageView iv = new android.widget.ImageView(app);
            iv.setImageBitmap(bm);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            int side = Math.round(cSize * dp * 1.6f);
            crossView.addView(iv, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
        } else {
            fillCross(crossView, cStyle, cArgb != 0 ? cArgb : CROSS_COLORS[cColor], cSize * dp, cThick * dp, cOutline);
        }
        crossView.setAlpha(cAlpha / 100f);
        applyCrossPos();
    }

    // ---------------- 1. Refresh Rate ----------------

    private LinearLayout rrCard;
    private TextView rrNow;

    private ArrayList<Integer> displayRates() {
        java.util.TreeSet<Integer> set = new java.util.TreeSet<>();
        try {
            for (android.view.Display.Mode m : wm.getDefaultDisplay().getSupportedModes()) {
                set.add(Math.round(m.getRefreshRate()));
            }
        } catch (RuntimeException ignored) {
        }
        if (set.isEmpty()) set.add(60);
        return new ArrayList<>(set);
    }

    private boolean canWriteSys() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(app)) {
            Notice.show(app, "Izinkan 'Ubah setelan sistem' untuk Xzrex", 3000);
            try {
                app.startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + app.getPackageName()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException ignored) {
            }
            return false;
        }
        return true;
    }

    /** hz = 0 berarti Auto (rentang penuh). Menulis kunci peak/min_refresh_rate (AOSP) dan refresh_rate_mode (Samsung). */
    private void applyRefresh(int hz, int maxHz) {
        if (!canWriteSys()) return;
        android.content.ContentResolver cr = app.getContentResolver();
        float peak = hz == 0 ? maxHz : hz;
        float min = hz == 0 ? 0f : hz;
        try {
            Settings.System.putFloat(cr, "peak_refresh_rate", peak);
            Settings.System.putFloat(cr, "min_refresh_rate", min);
        } catch (Exception ignored) {
        }
        try {
            Settings.Secure.putString(cr, "refresh_rate_mode", hz == 0 || hz > 60 ? "2" : "1");
        } catch (Exception ignored) {
        }
        cfg.edit().putInt("refresh_hz", hz).apply();
        handler.postDelayed(() -> {
            if (rrNow != null) rrNow.setText(Math.round(wm.getDefaultDisplay().getRefreshRate()) + " Hz");
        }, 900);
    }

    void setRefreshCard(boolean on) {
        if (on) {
            if (rrCard != null) return;
            rrCard = card("Refresh Rate", false, null, () -> setRefreshCard(false), null);
            final ArrayList<Integer> rates = displayRates();
            final int maxHz = rates.get(rates.size() - 1);
            LinearLayout cur = new LinearLayout(app);
            cur.setGravity(Gravity.CENTER_VERTICAL);
            cur.addView(label("Saat ini", 0xFFE6DADA, 14, true), new LinearLayout.LayoutParams(0, -2, 1f));
            rrNow = valueTv(Math.round(wm.getDefaultDisplay().getRefreshRate()) + " Hz");
            cur.addView(rrNow);
            rrCard.addView(cur, lpm(16));

            final String[] opts = new String[rates.size() + 1];
            opts[0] = "Auto";
            for (int i = 0; i < rates.size(); i++) opts[i + 1] = rates.get(i) + " Hz";
            int saved = cfg.getInt("refresh_hz", 0);
            int sel = 0;
            for (int i = 0; i < rates.size(); i++) if (rates.get(i) == saved) sel = i + 1;
            rrCard.addView(segmented(opts, sel, i -> applyRefresh(i == 0 ? 0 : rates.get(i - 1), maxHz)), lpm(16));
            rrCard.addView(label("Memilih Hz memerlukan izin 'Ubah setelan sistem'. Hasilnya tergantung perangkat.", 0xFFB89A9A, 12, false), lpm(12));
            if (!addAnim(rrCard, panelParams())) rrCard = null;
        } else if (rrCard != null) {
            animOut(rrCard);
            rrCard = null;
            rrNow = null;
        }
    }

    // ---------------- tema Macro (kuning emas, gaya panel referensi) ----------------

    private static int MY = 0xFFF2C530, MY_DIM = 0xFF3A3220;
    private static final int MBG = XzTheme.c(0xF2171410), MCARD = XzTheme.c(0xFF221E15),
            MTXT = 0xFFE8E2D4, MMUT = 0xFF9A927E, MBAD = XzTheme.c(0xFFE5533D), MBAD_D = XzTheme.c(0xFF3A1E1A), MDARK = 0xFF1A1405;
    private static final int[] M_COLORS = {0xFF00E676, 0xFF00E5FF, 0xFFFF3B30, 0xFFFFEB3B, 0xFFFFFFFF, 0xFFFF4081, 0xFFFF9100, 0xFF7C4DFF};

    private int macroColor() {
        return cfg.getInt("macro_color", M_COLORS[1]);
    }

    private int macroStroke10() {
        return cfg.getInt("macro_stroke10", 20);
    }

    private String strokeText(int q) {
        return (q / 10) + "." + (q % 10) + " dp";
    }

    /** Latar tombol G: cincin berwarna (Button Color) dengan tebal garis (Stroke Width) dan isi tembus pandang. */
    private GradientDrawable markBg() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor((macroColor() g.setColor((macroColor() g.setColor((macroColor() & 0x00FFFFFF) | 0x33000000); 0x00FFFFFF) | 0x24000000); 0x00FFFFFF) | 0x22000000);
        g.setStroke(Math.max(1, Math.round(macroStroke10() / 10f * dp)), macroColor());
        return g;
    }

    private TextView yval(String t) {
        return label(t, MY, 14, true);
    }

    private SeekBar ySeek(int max, int val, SeekBar.OnSeekBarChangeListener l) {
        SeekBar s = new XzSeekBar(app);
        s.setMax(max);
        s.setProgress(val);
        s.setOnSeekBarChangeListener(l);
        return s;
    }

    /** Judul di kiri, nilai emas di kanan, slider di bawahnya. */
    private LinearLayout ySliderRow(String title, final int min, int max, int val, TextView value, final IntCb cb) {
        LinearLayout col = new LinearLayout(app);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout hd = new LinearLayout(app);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.addView(label(title, MTXT, 14, true), new LinearLayout.LayoutParams(0, -2, 1f));
        hd.addView(value);
        col.addView(hd, lpw());
        col.addView(ySeek(max - min, val - min, new Seeker() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                cb.on(p + min);
            }
        }), lpm(6));
        return col;
    }

    private Button ybtn(String text) {
        Button b = btn(text);
        b.setTextColor(MY);
        b.setBackground(rounded(MY_DIM, 14 * dp));
        return b;
    }

    private Button ybtnP(String text) {
        Button b = btn(text);
        b.setTextColor(MDARK);
        b.setBackground(rounded(MY, 14 * dp));
        return b;
    }

    /** Kartu Macro bergaya referensi: gelap hangat, aksen emas, tombol reset dan tutup. */
    private LinearLayout ycard(String title, final Runnable close, final Runnable reset) {
        int pad = Math.round(18 * dp);
        LinearLayout c = new LinearLayout(app);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(pad, pad, pad, pad);
        c.setBackground(roundedStroke(MBG, 22 * dp, (MY & 0xFFFFFF) | 0x33000000));
        LinearLayout top = new LinearLayout(app);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(label(title, 0xFFFFFFFF, 19, true), new LinearLayout.LayoutParams(0, -2, 1f));
        if (reset != null) {
            android.widget.FrameLayout rs = iconBox(Glyph.HISTORY, MY, 18);
            rs.setBackground(rounded(MY_DIM, 12 * dp));
            rs.setOnClickListener(v -> reset.run());
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Math.round(38 * dp), Math.round(38 * dp));
            rl.rightMargin = Math.round(10 * dp);
            top.addView(rs, rl);
        }
        android.widget.FrameLayout x = iconBox(Glyph.CLOSE, MBAD, 14);
        x.setBackground(rounded(MBAD_D, 12 * dp));
        x.setOnClickListener(v -> {
            close.run();
            if (onShowPanel != null) onShowPanel.run();
        });
        top.addView(x, new LinearLayout.LayoutParams(Math.round(38 * dp), Math.round(38 * dp)));
        c.addView(top, lpw());
        return c;
    }

    /** Saklar Macro: segi enam, sama dengan saklar lain. */
    private View yswitch(boolean checked, final CompoundButton.OnCheckedChangeListener l) {
        return hexSwitch(checked, l);
    }

    private LinearLayout ySegmented(String[] opts, int sel, final IntCb cb) {
        final LinearLayout seg = new LinearLayout(app);
        seg.setBackground(rounded(MCARD, 16 * dp));
        seg.setPadding(Math.round(3 * dp), Math.round(3 * dp), Math.round(3 * dp), Math.round(3 * dp));
        final TextView[] tv = new TextView[opts.length];
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            TextView t = label(opts[i], i == sel ? MDARK : MMUT, 14, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(i == sel ? rounded(MY, 13 * dp) : null);
            t.setOnClickListener(v -> {
                for (int q = 0; q < tv.length; q++) {
                    tv[q].setBackground(q == idx ? rounded(MY, 13 * dp) : null);
                    tv[q].setTextColor(q == idx ? MDARK : MMUT);
                }
                cb.on(idx);
            });
            tv[i] = t;
            seg.addView(t, new LinearLayout.LayoutParams(0, Math.round(38 * dp), 1f));
        }
        return seg;
    }

    /** Baris pilihan Button Color (kotak warna); terpilih diberi cincin putih. */
    private LinearLayout swatchRow() {
        final LinearLayout row = new LinearLayout(app);
        final View[] sw = new View[M_COLORS.length];
        final Runnable paint = () -> {
            for (int q = 0; q < sw.length; q++) {
                GradientDrawable g = rounded(M_COLORS[q], 8 * dp);
                boolean on = M_COLORS[q] == macroColor();
                g.setStroke(Math.round((on ? 3f : 0f) * dp), on ? 0xFFFFFFFF : 0x00000000);
                sw[q].setBackground(g);
            }
        };
        int sz = Math.round(34 * dp);
        for (int i = 0; i < M_COLORS.length; i++) {
            final int idx = i;
            sw[i] = new View(app);
            sw[i].setOnClickListener(v -> {
                cfg.edit().putInt("macro_color", M_COLORS[idx]).apply();
                paint.run();
                restyleMacro();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            lp.rightMargin = Math.round(8 * dp);
            row.addView(sw[i], lp);
        }
        paint.run();
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(app);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        LinearLayout wrap = new LinearLayout(app);
        wrap.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        return wrap;
    }

    private int macroSizeDp() {
        return cfg.getInt("macro_size", 52);
    }

    private float macroAlpha() {
        return cfg.getInt("macro_alpha", 70) / 100f;
    }

    // ---------------- Macro: tahan tombol G = ketukan cepat di titik target (+) ----------------

    private LinearLayout macroCard, macroEditor;
    private ScrollView macroScroll;
    private WindowManager.LayoutParams macroCardLp;
    private View pickLayer, recLayer;
    private TextView macroCount, macroState;
    private final ArrayList<int[]> macroPts = new ArrayList<>();
    private final ArrayList<View> macroMarks = new ArrayList<>();
    private final ArrayList<FireTask> fires = new ArrayList<>();
    private boolean macroLoaded, macroActive, a11yAsked;
    private int macroSlot;
    private long recLast;
    private View recChip;
    private boolean recPaused;
    Runnable onRecOff;
    Runnable onMacroOff;

    /** Satu titik = {gx, gy, ms, tx, ty}: G = tombol pemicu, (tx, ty) = tempat ketukan dikirim. */
    private int macroDefMs() {
        return Math.max(Plans.macroMinMs(app), Math.min(1000, cfg.getInt("macro_interval", 100)));
    }

    private boolean macroLocked() {
        return cfg.getBoolean("macro_locked", false);
    }

    private int[] screenSize() {
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels};
    }

    private void loadMacro() {
        if (macroLoaded) return;
        macroLoaded = true;
        parseMacro(cfg.getString("macro_pts", ""), false);
    }

    private void parseMacro(String s, boolean clear) {
        if (clear) macroPts.clear();
        if (s == null || s.isEmpty()) return;
        int off = Math.round(110 * dp);
        for (String part : s.split(";")) {
            String[] a = part.split(",");
            try {
                if (a.length >= 5) {
                    macroPts.add(new int[]{Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]),
                            Integer.parseInt(a[3]), Integer.parseInt(a[4]),
                            a.length >= 7 ? Integer.parseInt(a[5]) : 0, a.length >= 7 ? Integer.parseInt(a[6]) : 8});
                } else if (a.length >= 2) {
                    int gx = Integer.parseInt(a[0]), gy = Integer.parseInt(a[1]);
                    int ms = a.length >= 3 ? Integer.parseInt(a[2]) : macroDefMs();
                    macroPts.add(new int[]{gx, gy, ms, gx + off, gy, 0, 8});
                }
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private String macroString() {
        StringBuilder sb = new StringBuilder();
        for (int[] q : macroPts) {
            if (sb.length() > 0) sb.append(';');
            sb.append(q[0]).append(',').append(q[1]).append(',').append(q[2]).append(',').append(q[3]).append(',').append(q[4]);
        }
        return sb.toString();
    }

    private void saveMacro() {
        cfg.edit().putString("macro_pts", macroString()).apply();
        if (macroCount != null) macroCount.setText(macroPts.size() + "/" + Plans.macroMax(app));
    }

    /** Tambah satu tombol G tepat di posisi ketuk; ketukan macro dikirim ke posisi yang sama. */
    private void addPoint(int tx, int ty, int ms) {
        if (macroPts.size() >= Plans.macroMax(app)) {
            Notice.show(app, "Batas tombol Macro paket kamu: " + Plans.macroMax(app), 2500);
            return;
        }
        macroPts.add(new int[]{tx, ty, ms, tx, ty, 0, 8});
        saveMacro();
        refreshMarks();
    }

    /**
     * Ketukan dikirim tepat di luar tepi kanan G (atau kiri bila mepet layar), jadi G tetap bisa
     * menerima jari Anda dan tahu kapan jari diangkat, sementara ketukan masuk ke tombol game
     * di bawahnya. Ukuran G harus lebih kecil dari tombol game.
     */
    private final class FireTask implements Runnable {
        final int[] pt;
        final int tx, ty;
        final View view;
        int left;
        boolean on = true;
        int seq, okCount, cancelCount, rejected;
        long deadline;

        void extend() {
            deadline = android.os.SystemClock.uptimeMillis() + Math.max(1, Math.min(10, cfg.getInt("macro_autooff", 3))) * 1000L;
        }

        FireTask(int[] pt, int count, View view) {
            this.pt = pt;
            this.view = view;
            this.left = count;
            int off = Math.round(macroSizeDp() * dp / 2f + 6 * dp);
            int w = screenSize()[0];
            this.tx = pt[0] + off > w - Math.round(8 * dp) ? pt[0] - off : pt[0] + off;
            this.ty = pt[1];
        }

        void start() {
            MacroService svc = MacroService.instance;
            if (svc == null) {
                on = false;
                Notice.show(app, "Aktifkan Xzrex Macro di Aksesibilitas", 3500);
                if (!a11yAsked) {
                    a11yAsked = true;
                    try {
                        app.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException ignored) {
                    }
                }
                fires.remove(this);
                return;
            }
            view.setAlpha(1f);
            extend();
            handler.post(this);
        }

        void stop() {
            finish();
        }

        void finish() {
            if (!on) return;
            on = false;
            handler.removeCallbacks(this);
            fires.remove(this);
            view.setAlpha(macroAlpha());
            if (rejected >= 5) {
                Notice.show(app, "Macro: ketukan ditolak sistem (" + okCount + " jalan)", 3000);
            }
        }

        void next(int s, int ms, long t0, boolean ok) {
            if (!on || s != seq) return;
            seq++;
            if (ok) okCount++;
            else cancelCount++;
            if (left <= 0 || rejected >= 5) {
                finish();
                return;
            }
            handler.postDelayed(this, Math.max(1, ms - (android.os.SystemClock.uptimeMillis() - t0)));
        }

        @Override
        public void run() {
            if (!on) return;
            MacroService svc = MacroService.instance;
            if (svc == null || android.os.SystemClock.uptimeMillis() > deadline) {
                finish();
                return;
            }
            // Multi-touch: satu tugas "pemimpin" mengirim semua titik aktif dalam satu gestur,
            // supaya gestur dari beberapa jari tidak saling membatalkan.
            final ArrayList<FireTask> grp = new ArrayList<>();
            for (FireTask f : fires) if (f.on) grp.add(f);
            if (grp.size() > 1 && grp.get(0) != this) {
                handler.postDelayed(this, 15);
                return;
            }
            final int floorMs = Plans.macroMinMs(app);
            int minMs = Math.max(floorMs, Math.min(1000, pt[2]));
            for (FireTask f : grp) minMs = Math.min(minMs, Math.max(floorMs, Math.min(1000, f.pt[2])));
            final int ms = minMs;
            left--;
            final int s = ++seq;
            final long t0 = android.os.SystemClock.uptimeMillis();
            final int n = Math.max(1, Math.min(20, 400 / ms));
            boolean sent;
            if (pt.length > 6 && pt[5] != 0 && grp.size() <= 1) {
                int dist = Math.round(pt[6] * 6 * dp);
                sent = svc.swipe(tx, ty, tx, Math.max(0, ty + (pt[5] == 1 ? -dist : dist)), Math.max(20, Math.min(ms, 60)),
                        ok -> next(s, ms, t0, ok));
            } else if (grp.size() > 1) {
                int[] xs = new int[grp.size()];
                int[] ys = new int[grp.size()];
                for (int i = 0; i < grp.size(); i++) {
                    xs[i] = grp.get(i).tx;
                    ys[i] = grp.get(i).ty;
                }
                sent = svc.tapMulti(xs, ys, n, ms, ok -> next(s, ms, t0, ok));
            } else {
                sent = n > 1
                        ? svc.tapBatch(tx, ty, n, ms, ok -> next(s, ms, t0, ok))
                        : svc.tap(tx, ty, 10, ok -> next(s, ms, t0, ok));
            }
            if (sent) rejected = 0;
            else if (++rejected >= 5) finish();
            handler.postDelayed(() -> next(s, ms, t0, false), 900);
        }
    }

    private void stopMacro() {
        for (FireTask t : new ArrayList<>(fires)) t.stop();
        fires.clear();
    }

    boolean macroIsActive() {
        return macroActive;
    }

    void toggleMacroCard() {
        setMacroCard(macroCard == null);
    }

    /** true: aktifkan Macro dan langsung buka menu. false: matikan total. */
    void setMacroHub(boolean on) {
        if (on) {
            loadMacro();
            macroActive = true;
            setMacroCard(true);
        } else {
            macroActive = false;
            closeToolbar();
            stopMacro();
            setMacroCard(false);
            refreshMarks();
        }
    }

    private void refreshMarks() {
        loadMacro();
        for (View v : macroMarks) removeQuiet(v);
        macroMarks.clear();
        if (!macroActive) return;
        for (int i = 0; i < macroPts.size(); i++) addGMark(i);
        bringFront();
    }

    private void bringFront() {
        if (macroScroll == null || macroCardLp == null) return;
        try {
            wm.removeViewImmediate(macroScroll);
        } catch (RuntimeException ignored) {
        }
        try {
            wm.addView(macroScroll, macroCardLp);
        } catch (RuntimeException ignored) {
        }
    }

    private void restyleMacro() {
        int sz = Math.round(macroSizeDp() * dp);
        for (int i = 0; i < macroPts.size() && i < macroMarks.size(); i++) {
            int[] pt = macroPts.get(i);
            View v = macroMarks.get(i);
            try {
                WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
                lp.width = sz;
                lp.height = sz;
                lp.x = pt[0] - sz / 2;
                lp.y = pt[1] - sz / 2;
                v.setAlpha(macroAlpha());
                v.setBackground(markBg());
                wm.updateViewLayout(v, lp);
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void addGMark(final int i) {
        final int[] pt = macroPts.get(i);
        TextView m = macroLocked() ? label((i + 1) + "x", 0xFFFFFFFF, Math.max(11, 10 + macroSizeDp() / 8f), true)
                : label(markName(pt, i), 0xFFFFFFFF, 8, true);
        m.setGravity(Gravity.CENTER);
        m.setBackground(markBg());
        m.setAlpha(macroAlpha());
        final int sz = Math.round(macroSizeDp() * dp);
        final WindowManager.LayoutParams lp = params(sz, sz, Gravity.TOP | Gravity.START, true);
        lp.x = pt[0] - sz / 2;
        lp.y = pt[1] - sz / 2;
        final float slop = 8 * dp;
        m.setOnTouchListener(new View.OnTouchListener() {
            float dx0, dy0;
            int sx, sy;
            boolean moved;
            long downAt;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                int act = e.getActionMasked();
                if (macroLocked()) {
                    FireTask running = null;
                    for (FireTask t : fires) if (t.pt == pt) running = t;
                    if (act == android.view.MotionEvent.ACTION_DOWN) {
                        downAt = android.os.SystemClock.uptimeMillis();
                        if (running != null) {
                            running.extend();
                        } else if (!fires.isEmpty() && !Plans.multiTouch(app)) {
                            Notice.show(app, "Multi-touch Macro: paket Max atau Ultra", 2500);
                        } else {
                            FireTask t = new FireTask(pt, 100000, v);
                            fires.add(t);
                            t.start();
                        }
                    } else if (act == android.view.MotionEvent.ACTION_MOVE) {
                        if (running != null) running.extend();
                    } else if (act == android.view.MotionEvent.ACTION_UP) {
                        boolean held = android.os.SystemClock.uptimeMillis() - downAt > 350;
                        if (running != null) {
                            running.stop();
                        }
                    }
                    return true;
                }
                switch (act) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        dx0 = e.getRawX();
                        dy0 = e.getRawY();
                        sx = pt[0];
                        sy = pt[1];
                        moved = false;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - dx0, dy = e.getRawY() - dy0;
                        if (!moved && Math.abs(dx) < slop && Math.abs(dy) < slop) return true;
                        moved = true;
                        pt[0] = Math.max(0, sx + Math.round(dx));
                        pt[1] = Math.max(0, sy + Math.round(dy));
                        lp.x = pt[0] - lp.width / 2;
                        lp.y = pt[1] - lp.height / 2;
                        try {
                            wm.updateViewLayout(v, lp);
                        } catch (RuntimeException ignored) {
                        }
                        ((TextView) v).setText(markName(pt, i));
                        if (editIdx == i) placeCross(pt);
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                        if (moved) saveMacro();
                        else openToolbar(i);
                        return true;
                    default:
                        return true;
                }
            }
        });
        if (add(m, lp)) macroMarks.add(m);
    }

    // ---------------- Editor tombol G: panel horizontal + garis bidik ----------------

    private int editIdx = -1;
    private boolean editCollapsed;
    private View crossH, crossV;

    private String markName(int[] pt, int i) {
        return (i + 1) + "x";
    }

    private final class DashLine extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final boolean horiz;

        DashLine(boolean horiz) {
            super(app);
            this.horiz = horiz;
            p.setColor(0x8000E676);
            p.setStrokeWidth(1.5f * dp);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{8 * dp, 6 * dp}, 0));
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            if (horiz) c.drawLine(0, getHeight() / 2f, getWidth(), getHeight() / 2f, p);
            else c.drawLine(getWidth() / 2f, 0, getWidth() / 2f, getHeight(), p);
        }
    }

    /** Garis putus-putus merah melewati titik G yang sedang diedit (horizontal dan vertikal). */
    private void placeCross(int[] pt) {
        int[] sc = screenSize();
        int t = Math.round(3 * dp);
        if (crossH == null) {
            crossH = new DashLine(true);
            if (!add(crossH, params(sc[0], t, Gravity.TOP | Gravity.START, false))) crossH = null;
        }
        if (crossV == null) {
            crossV = new DashLine(false);
            if (!add(crossV, params(t, sc[1], Gravity.TOP | Gravity.START, false))) crossV = null;
        }
        try {
            if (crossH != null) {
                WindowManager.LayoutParams lp = (WindowManager.LayoutParams) crossH.getLayoutParams();
                lp.x = 0;
                lp.y = pt[1] - t / 2;
                wm.updateViewLayout(crossH, lp);
            }
            if (crossV != null) {
                WindowManager.LayoutParams lp = (WindowManager.LayoutParams) crossV.getLayoutParams();
                lp.x = pt[0] - t / 2;
                lp.y = 0;
                wm.updateViewLayout(crossV, lp);
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void closeEditor() {
        if (macroEditor != null) {
            animOut(macroEditor);
            macroEditor = null;
        }
        removeQuiet(crossH);
        removeQuiet(crossV);
        crossH = null;
        crossV = null;
        editIdx = -1;
    }

    /** Kotak ikon: Vector Drawable XML di tengah, tanpa teks atau simbol. */
    private android.widget.FrameLayout iconBox(int glyph, int fg, int sizeDp) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(app);
        f.addView(new Glyph(app, glyph, fg), new android.widget.FrameLayout.LayoutParams(
                Math.round(sizeDp * dp), Math.round(sizeDp * dp), Gravity.CENTER));
        return f;
    }

    private android.widget.FrameLayout iconChip(int glyph, int bg, int fg, int sizeDp) {
        android.widget.FrameLayout f = iconBox(glyph, fg, sizeDp);
        f.setBackground(rounded(bg, 14 * dp));
        return f;
    }

    private TextView chip(String t, int bg, int fg) {
        TextView c = label(t, fg, 13, true);
        c.setGravity(Gravity.CENTER);
        c.setBackground(rounded(bg, 14 * dp));
        c.setPadding(Math.round(18 * dp), 0, Math.round(18 * dp), 0);
        return c;
    }

    private LinearLayout.LayoutParams boxLp(int w, int h, int l, int t) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.leftMargin = Math.round(l * dp);
        p.topMargin = Math.round(t * dp);
        return p;
    }

    /** Baris bagian: judul + nilai aksen, lalu (opsional) tombol -/+ di sisi slider. */
    private LinearLayout editSection(String title, final TextView val, int min, int max, int cur,
                                     boolean stepper, final java.util.function.IntConsumer onSet) {
        LinearLayout sec = new LinearLayout(app);
        sec.setOrientation(LinearLayout.VERTICAL);
        sec.setBackground(rounded(0xFF2A1A1D, 16 * dp));
        sec.setPadding(Math.round(14 * dp), Math.round(10 * dp), Math.round(14 * dp), Math.round(10 * dp));
        LinearLayout hd = new LinearLayout(app);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        hd.addView(label(title, 0xFFFFFFFF, 14, true), new LinearLayout.LayoutParams(0, -2, 1f));
        hd.addView(val);
        sec.addView(hd, lpw());
        final SeekBar sb = seek(max - min, cur - min, new Seeker() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u) onSet.accept(p + min);
            }
        });
        LinearLayout row = new LinearLayout(app);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int bs = Math.round(40 * dp);
        if (stepper) {
            View minus = iconChip(Glyph.MINUS, XzTheme.c(0xFF4A2A2F), 0xFFFFFFFF, 20);
            minus.setOnClickListener(v -> {
                int n = Math.max(min, sb.getProgress() + min - 1);
                sb.setProgress(n - min);
                onSet.accept(n);
            });
            row.addView(minus, new LinearLayout.LayoutParams(bs, bs));
        }
        row.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
        if (stepper) {
            View plus = iconChip(Glyph.PLUS, XzTheme.c(0xFF4A2A2F), 0xFFFFFFFF, 20);
            plus.setOnClickListener(v -> {
                int n = Math.min(max, sb.getProgress() + min + 1);
                sb.setProgress(n - min);
                onSet.accept(n);
            });
            row.addView(plus, new LinearLayout.LayoutParams(bs, bs));
        }
        sec.addView(row, lpm(6));
        return sec;
    }

    /** Editor satu tombol G (gaya panel referensi): tab Drag n, Button Color, ukuran, stroke, opacity, interval, panah, hapus. */
    private void openEditor(final int i) {
        closeEditor();
        if (i < 0 || i >= macroPts.size()) return;
        editIdx = i;
        final int[] pt = macroPts.get(i);
        placeCross(pt);

        int[] sc = screenSize();
        final int pad = Math.round(14 * dp);
        final int w = Math.min(Math.round(sc[0] * 0.46f), Math.round(430 * dp));

        final LinearLayout box = new LinearLayout(app);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedStroke(MBG, 22 * dp, (MY & 0xFFFFFF) | 0x33000000));
        box.setPadding(pad, pad, pad, Math.round(8 * dp));
        macroEditor = box;

        // --- BAR NAVIGASI ATAS (Top Control Bar) ---
        LinearLayout topNav = new LinearLayout(app);
        topNav.setGravity(Gravity.CENTER_VERTICAL);
        topNav.setBackground(rounded(0xEE141815, 18 * dp));
        topNav.setPadding(Math.round(10 * dp), Math.round(6 * dp), Math.round(10 * dp), Math.round(6 * dp));

        // 1. Status Badge (Active / Starting...)
        LinearLayout badge = new LinearLayout(app);
        badge.setGravity(Gravity.CENTER_VERTICAL);
        badge.setBackground(rounded(0x3300E676, 12 * dp));
        badge.setPadding(Math.round(8 * dp), Math.round(4 * dp), Math.round(10 * dp), Math.round(4 * dp));
        View dot = new View(app);
        dot.setBackground(rounded(0xFF00E676, 4 * dp));
        badge.addView(dot, new LinearLayout.LayoutParams(Math.round(7 * dp), Math.round(7 * dp)));
        TextView badgeTxt = label(macroLocked() ? "Starting..." : "Active", 0xFF00E676, 11, true);
        LinearLayout.LayoutParams btl = new LinearLayout.LayoutParams(-2, -2);
        btl.leftMargin = Math.round(5 * dp);
        badge.addView(badgeTxt, btl);
        topNav.addView(badge, boxLp(-2, -2, 0, 0));

        // 2. Tab Pemilih (Target, Drag, Sens)
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(app);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(app);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        int th = Math.round(32 * dp);

        String[] catTabs = {"Target", "Drag", "Sens"};
        for (int j = 0; j < catTabs.length; j++) {
            final int jj = j;
            boolean isSel = (j == 0);
            TextView tb = chip(catTabs[j], isSel ? 0xFF00E676 : 0x22FFFFFF, isSel ? 0xFF141815 : 0xFFCCCCCC);
            tb.setTextSize(11);
            tb.setPadding(Math.round(12 * dp), 0, Math.round(12 * dp), 0);
            tabs.addView(tb, boxLp(-2, th, 6, 0));
        }
        hs.addView(tabs);
        topNav.addView(hs, new LinearLayout.LayoutParams(0, -2, 1f));

        // 3. Aksi Cepat (Edit / Lock / Close)
        TextView lockB = chip(macroLocked() ? "Unlock" : "Lock", 0xFF2A2E2B, 0xFFE0E0E0);
        lockB.setTextSize(11);
        lockB.setPadding(Math.round(10 * dp), 0, Math.round(10 * dp), 0);
        lockB.setOnClickListener(v -> {
            boolean nl = !macroLocked();
            cfg.edit().putBoolean("macro_locked", nl).apply();
            badgeTxt.setText(nl ? "Starting..." : "Active");
            lockB.setText(nl ? "Unlock" : "Lock");
            refreshMarks();
        });
        topNav.addView(lockB, boxLp(-2, th, 4, 0));

        TextView closeB = chip("Close", 0xFF8A1F24, 0xFFFFA8AC);
        closeB.setTextSize(11);
        closeB.setPadding(Math.round(10 * dp), 0, Math.round(10 * dp), 0);
        closeB.setOnClickListener(v -> closeEditor());
        topNav.addView(closeB, boxLp(-2, th, 4, 0));

        box.addView(topNav, lpw());
        View plus = iconChip(Glyph.PLUS, MCARD, MY, 20);
        plus.setOnClickListener(v -> {
            if (macroPts.size() >= Plans.macroMax(app)) {
                Notice.show(app, "Batas tombol Macro paket kamu: " + Plans.macroMax(app), 2500);
                return;
            }
            int[] s2 = screenSize();
            macroPts.add(new int[]{s2[0] / 2, s2[1] / 2, macroDefMs(), s2[0] / 2, s2[1] / 2, 0, 8});
            saveMacro();
            refreshMarks();
            openEditor(macroPts.size() - 1);
        });
        tabs.addView(plus, boxLp(th, th, 8, 0));
        hs.addView(tabs);
        box.addView(hs, lpm(10));

        // --- isi yang bisa digulir dan dilipat ---
        final LinearLayout body = new LinearLayout(app);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(label("Drag " + (i + 1) + "   " + pt[0] + ", " + pt[1], MMUT, 12, false), lpw());

        body.addView(label("Button Color", MMUT, 13, true), lpm(12));
        body.addView(swatchRow(), lpm(8));

        final TextView sizeV = yval(macroSizeDp() + " dp");
        body.addView(ySliderRow("Main Button Size", 24, 120, macroSizeDp(), sizeV, v -> {
            cfg.edit().putInt("macro_size", v).apply();
            sizeV.setText(v + " dp");
            restyleMacro();
        }), lpm(14));
        final TextView strV = yval(strokeText(macroStroke10()));
        body.addView(ySliderRow("Stroke Width", 10, 60, macroStroke10(), strV, v -> {
            cfg.edit().putInt("macro_stroke10", v).apply();
            strV.setText(strokeText(v));
            restyleMacro();
        }), lpm(10));
        final TextView opV = yval(Math.round(macroAlpha() * 100) + "%");
        body.addView(ySliderRow("Button Opacity", 20, 100, Math.round(macroAlpha() * 100), opV, v -> {
            cfg.edit().putInt("macro_alpha", v).apply();
            opV.setText(v + "%");
            restyleMacro();
        }), lpm(10));
        final TextView msV = yval(pt[2] + " ms");
        body.addView(ySliderRow("Interval", Plans.macroMinMs(app), 1000, Math.max(Plans.macroMinMs(app), Math.min(1000, pt[2])), msV, v -> {
            pt[2] = v;
            msV.setText(v + " ms");
            saveMacro();
        }), lpm(10));

        // --- panah geser 1 px ---
        LinearLayout arrows = new LinearLayout(app);
        final int[][] dxy = {{-1, 0}, {0, -1}, {0, 1}, {1, 0}};
        final int[] arrowGlyph = {Glyph.LEFT, Glyph.UP, Glyph.DOWN, Glyph.RIGHT};
        for (int k = 0; k < 4; k++) {
            final int kk = k;
            View ab = iconChip(arrowGlyph[k], MCARD, MY, 22);
            ab.setOnClickListener(v -> {
                pt[0] = Math.max(0, pt[0] + dxy[kk][0]);
                pt[1] = Math.max(0, pt[1] + dxy[kk][1]);
                saveMacro();
                if (i < macroMarks.size()) {
                    View mv = macroMarks.get(i);
                    try {
                        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) mv.getLayoutParams();
                        lp.x = pt[0] - lp.width / 2;
                        lp.y = pt[1] - lp.height / 2;
                        wm.updateViewLayout(mv, lp);
                        if (!macroLocked()) ((TextView) mv).setText(markName(pt, i));
                    } catch (RuntimeException ignored) {
                    }
                }
                placeCross(pt);
            });
            arrows.addView(ab, boxLp(0, Math.round(40 * dp), k == 0 ? 0 : 8, 0));
            ((LinearLayout.LayoutParams) ab.getLayoutParams()).weight = 1f;
        }
        body.addView(arrows, lpm(14));

        TextView del = chip("Hapus tombol", MBAD_D, MBAD);
        del.setOnClickListener(v -> {
            if (i < macroPts.size()) macroPts.remove(i);
            saveMacro();
            closeEditor();
            refreshMarks();
        });
        body.addView(del, boxLp(-1, Math.round(38 * dp), 0, 12));

        body.measure(View.MeasureSpec.makeMeasureSpec(w - 2 * pad, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int bodyMax = Math.max(Math.round(140 * dp), sc[1] - Math.round(170 * dp));
        final ScrollView bodyScroll = new ScrollView(app);
        bodyScroll.setVerticalScrollBarEnabled(false);
        bodyScroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        bodyScroll.setVisibility(editCollapsed ? View.GONE : View.VISIBLE);
        box.addView(bodyScroll, new LinearLayout.LayoutParams(-1, Math.min(body.getMeasuredHeight(), bodyMax)));

        // --- tombol lipat ---
        final Glyph fold = new Glyph(app, editCollapsed ? Glyph.DOWN : Glyph.UP, MMUT);
        fold.setOnClickListener(v -> {
            editCollapsed = !editCollapsed;
            bodyScroll.setVisibility(editCollapsed ? View.GONE : View.VISIBLE);
            fold.setType(editCollapsed ? Glyph.DOWN : Glyph.UP);
        });
        box.addView(fold, new LinearLayout.LayoutParams(-1, Math.round(28 * dp)));

        WindowManager.LayoutParams lp = params(w, -2, Gravity.TOP | Gravity.END, true);
        lp.x = Math.round(10 * dp);
        lp.y = Math.round(10 * dp);
        if (!addAnim(box, lp)) {
            macroEditor = null;
            closeEditor();
        }
    }

    // ---------------- Toolbar Macro: dua bar melayang (aksi + pengaturan titik terpilih) ----------------

    private View barTop, barSel;
    private WindowManager.LayoutParams barTopLp, barSelLp;
    private int barIdx = -1;
    private boolean marksHidden;
    private String barSnap = "";

    private int ptType(int[] pt) {
        return pt.length > 5 ? pt[5] : 0;
    }

    private int ptPower(int[] pt) {
        return pt.length > 6 ? pt[6] : 8;
    }

    /** Ikon bar digambar sendiri (tanpa file gambar): 0 panah+, 1 ketuk+, 2 mata, 3 titik tiga, 4 tempat sampah, 5 pegangan. */
    private final class BarIcon extends View {
        private final int kind;
        private int col;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        BarIcon(int kind, int col) {
            super(app);
            this.kind = kind;
            this.col = col;
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            p.setStrokeWidth(2f * dp);
        }

        void setCol(int c) {
            col = c;
            invalidate();
        }

        private void plus(android.graphics.Canvas c, float x, float y, float r) {
            c.drawLine(x - r, y, x + r, y, p);
            c.drawLine(x, y - r, x, y + r, p);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, s = Math.min(w, h) / 2f;
            p.setColor(col);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            switch (kind) {
                case 0: {
                    float ax = cx - s * 0.2f;
                    c.drawLine(ax, cy + s * 0.55f, ax, cy - s * 0.5f, p);
                    c.drawLine(ax - s * 0.32f, cy - s * 0.18f, ax, cy - s * 0.5f, p);
                    c.drawLine(ax + s * 0.32f, cy - s * 0.18f, ax, cy - s * 0.5f, p);
                    plus(c, cx + s * 0.5f, cy - s * 0.5f, s * 0.2f);
                    break;
                }
                case 1:
                    c.drawCircle(cx - s * 0.12f, cy + s * 0.12f, s * 0.42f, p);
                    plus(c, cx + s * 0.5f, cy - s * 0.5f, s * 0.2f);
                    break;
                case 2:
                    c.drawOval(new android.graphics.RectF(cx - s * 0.75f, cy - s * 0.42f, cx + s * 0.75f, cy + s * 0.42f), p);
                    c.drawCircle(cx, cy, s * 0.2f, p);
                    break;
                case 3:
                    p.setStyle(android.graphics.Paint.Style.FILL);
                    c.drawCircle(cx - s * 0.5f, cy, s * 0.14f, p);
                    c.drawCircle(cx, cy, s * 0.14f, p);
                    c.drawCircle(cx + s * 0.5f, cy, s * 0.14f, p);
                    break;
                case 4:
                    c.drawLine(cx - s * 0.5f, cy - s * 0.4f, cx + s * 0.5f, cy - s * 0.4f, p);
                    c.drawLine(cx - s * 0.18f, cy - s * 0.4f, cx - s * 0.18f, cy - s * 0.62f, p);
                    c.drawLine(cx + s * 0.18f, cy - s * 0.4f, cx + s * 0.18f, cy - s * 0.62f, p);
                    c.drawLine(cx - s * 0.18f, cy - s * 0.62f, cx + s * 0.18f, cy - s * 0.62f, p);
                    c.drawRoundRect(new android.graphics.RectF(cx - s * 0.36f, cy - s * 0.3f, cx + s * 0.36f, cy + s * 0.6f), 3 * dp, 3 * dp, p);
                    break;
                default:
                    p.setStyle(android.graphics.Paint.Style.FILL);
                    for (int i = 0; i < 2; i++) {
                        for (int j = 0; j < 3; j++) {
                            c.drawCircle(cx + (i == 0 ? -s * 0.28f : s * 0.28f), cy + (j - 1) * s * 0.55f, s * 0.13f, p);
                        }
                    }
                    break;
            }
        }
    }

    private FrameLayout barBtn(View icon, int bg) {
        FrameLayout f = new FrameLayout(app);
        f.setBackground(rounded(bg, 14 * dp));
        f.addView(icon, new FrameLayout.LayoutParams(Math.round(24 * dp), Math.round(24 * dp), Gravity.CENTER));
        return f;
    }

    private void applyMarkAlpha() {
        for (View v : macroMarks) v.setAlpha(marksHidden ? 0.08f : macroAlpha());
    }

    private void closeToolbar() {
        removeQuiet(barTop);
        removeQuiet(barSel);
        barTop = null;
        barSel = null;
        barIdx = -1;
        marksHidden = false;
        applyMarkAlpha();
        closeEditor();
    }

    private void addBarPoint(int type) {
        if (macroPts.size() >= Plans.macroMax(app)) {
            Notice.show(app, "Batas tombol Macro paket kamu: " + Plans.macroMax(app), 2500);
            return;
        }
        int[] s2 = screenSize();
        int k = macroPts.size();
        int gx = s2[0] / 2 + (k % 5) * Math.round(24 * dp) - Math.round(48 * dp);
        int gy = s2[1] / 2 + (k % 3) * Math.round(24 * dp);
        macroPts.add(new int[]{gx, gy, macroDefMs(), gx, gy, type, 8});
        saveMacro();
        refreshMarks();
        openToolbar(macroPts.size() - 1);
    }

    private void openToolbar(final int sel) {
        loadMacro();
        if (macroEditor != null) closeEditor();
        if (barTop == null) {
            barSnap = macroString();
            buildBarTop();
        }
        barIdx = sel >= 0 && sel < macroPts.size() ? sel : -1;
        editIdx = barIdx;
        if (barIdx >= 0) placeCross(macroPts.get(barIdx));
        buildBarSel();
    }

    private void buildBarTop() {
        final int[] sc = screenSize();
        final LinearLayout bar = new LinearLayout(app);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(roundedStroke(0xF2141519, 24 * dp, 0x1AFFFFFF));
        int pd = Math.round(8 * dp);
        bar.setPadding(pd, pd, pd, pd);
        final WindowManager.LayoutParams lp = params(-2, -2, Gravity.TOP | Gravity.START, true);
        lp.x = Math.max(0, (sc[0] - Math.round(430 * dp)) / 2);
        lp.y = Math.round(10 * dp);
        barTopLp = lp;

        BarIcon handle = new BarIcon(5, 0xFF9A9CA3);
        handle.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy;
            int ox, oy;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        sx = e.getRawX();
                        sy = e.getRawY();
                        ox = lp.x;
                        oy = lp.y;
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        lp.x = Math.max(0, ox + Math.round(e.getRawX() - sx));
                        lp.y = Math.max(0, oy + Math.round(e.getRawY() - sy));
                        try {
                            wm.updateViewLayout(bar, lp);
                            if (barSel != null && barSelLp != null) {
                                barSelLp.x = lp.x;
                                barSelLp.y = lp.y + Math.round(62 * dp);
                                wm.updateViewLayout(barSel, barSelLp);
                            }
                        } catch (RuntimeException ignored) {
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
        bar.addView(handle, new LinearLayout.LayoutParams(Math.round(22 * dp), Math.round(40 * dp)));

        int bs = Math.round(44 * dp);
        View dragB = barBtn(new BarIcon(0, 0xFFFFFFFF), 0xFF1E1F24);
        dragB.setOnClickListener(v -> addBarPoint(1));
        bar.addView(dragB, boxLp(bs, bs, 6, 0));
        View tapB = barBtn(new BarIcon(1, 0xFFFFFFFF), 0xFF1E1F24);
        tapB.setOnClickListener(v -> addBarPoint(0));
        bar.addView(tapB, boxLp(bs, bs, 6, 0));
        final BarIcon eye = new BarIcon(2, 0xFFFFFFFF);
        View eyeB = barBtn(eye, 0xFF1E1F24);
        eyeB.setOnClickListener(v -> {
            marksHidden = !marksHidden;
            eye.setCol(marksHidden ? 0xFF6E7078 : 0xFFFFFFFF);
            applyMarkAlpha();
        });
        bar.addView(eyeB, boxLp(bs, bs, 6, 0));
        final Glyph pw = new Glyph(app, Glyph.POWER, macroLocked() ? MY : 0xFFFFFFFF);
        View pwB = barBtn(pw, 0xFF1E1F24);
        pwB.setOnClickListener(v -> {
            cfg.edit().putBoolean("macro_locked", !macroLocked()).apply();
            pw.setColor(macroLocked() ? MY : 0xFFFFFFFF);
            refreshMarks();
            applyMarkAlpha();
        });
        bar.addView(pwB, boxLp(bs, bs, 6, 0));
        View undoB = barBtn(new Glyph(app, Glyph.HISTORY, 0xFFFFFFFF), 0xFF1E1F24);
        undoB.setOnClickListener(v -> {
            if (macroPts.isEmpty()) return;
            macroPts.remove(macroPts.size() - 1);
            saveMacro();
            refreshMarks();
            openToolbar(macroPts.size() - 1);
        });
        bar.addView(undoB, boxLp(bs, bs, 6, 0));
        View xB = barBtn(new Glyph(app, Glyph.CLOSE, 0xFFFFFFFF), 0xFF1E1F24);
        xB.setOnClickListener(v -> {
            macroPts.clear();
            parseMacro(barSnap, false);
            saveMacro();
            refreshMarks();
            closeToolbar();
        });
        bar.addView(xB, boxLp(bs, bs, 6, 0));
        View okB = barBtn(new Glyph(app, Glyph.CHECK, 0xFF141519), 0xFFF2F2F4);
        okB.setOnClickListener(v -> {
            cfg.edit().putBoolean("macro_locked", true).apply();
            saveMacro();
            refreshMarks();
            closeToolbar();
        });
        bar.addView(okB, boxLp(bs, bs, 6, 0));
        if (add(bar, lp)) barTop = bar;
    }

    private void buildBarSel() {
        removeQuiet(barSel);
        barSel = null;
        if (barIdx < 0 || barIdx >= macroPts.size() || barTopLp == null) return;
        final int[] pt = macroPts.get(barIdx);
        final int idx = barIdx;
        final boolean drag = ptType(pt) != 0;
        LinearLayout bar = new LinearLayout(app);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(roundedStroke(0xF2141519, 24 * dp, 0x1AFFFFFF));
        int pd = Math.round(8 * dp);
        bar.setPadding(pd, pd, pd, pd);
        int bs = Math.round(44 * dp);
        bar.addView(label(drag ? "Drag" : "Tap", MY, 17, true), boxLp(-2, -2, 8, 0));
        if (drag) {
            LinearLayout seg = ySegmented(new String[]{"Up", "Down"}, ptType(pt) == 2 ? 1 : 0, i -> {
                pt[5] = i == 1 ? 2 : 1;
                saveMacro();
            });
            bar.addView(seg, boxLp(Math.round(120 * dp), bs, 10, 0));
        }
        LinearLayout row = new LinearLayout(app);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(rounded(0xFF1E1F24, 22 * dp));
        row.setPadding(Math.round(14 * dp), 0, Math.round(14 * dp), 0);
        row.addView(label(drag ? "Power" : "Interval", 0xFFFFFFFF, 14, true), boxLp(-2, -2, 0, 0));
        final TextView val = label(drag ? String.valueOf(ptPower(pt)) : pt[2] + " ms", 0xFFFFFFFF, 14, true);
        final int floor = Plans.macroMinMs(app);
        SeekBar sb = drag
                ? ySeek(19, ptPower(pt) - 1, new Seeker() {
                    @Override
                    public void onProgressChanged(SeekBar s, int p, boolean u) {
                        pt[6] = p + 1;
                        val.setText(String.valueOf(p + 1));
                        if (u) saveMacro();
                    }
                })
                : ySeek(1000 - floor, Math.max(floor, Math.min(1000, pt[2])) - floor, new Seeker() {
                    @Override
                    public void onProgressChanged(SeekBar s, int p, boolean u) {
                        pt[2] = p + floor;
                        val.setText((p + floor) + " ms");
                        if (u) saveMacro();
                    }
                });
        row.addView(sb, new LinearLayout.LayoutParams(Math.round(150 * dp), -2));
        row.addView(val, boxLp(-2, -2, 6, 0));
        bar.addView(row, boxLp(-2, bs, 10, 0));
        View more = barBtn(new BarIcon(3, 0xFFFFFFFF), 0xFF2B2D33);
        more.setOnClickListener(v -> {
            closeToolbar();
            openEditor(idx);
        });
        bar.addView(more, boxLp(bs, bs, 10, 0));
        View del = barBtn(new BarIcon(4, MBAD), MBAD_D);
        del.setOnClickListener(v -> {
            if (idx < macroPts.size()) macroPts.remove(idx);
            saveMacro();
            refreshMarks();
            openToolbar(Math.min(idx, macroPts.size() - 1));
        });
        bar.addView(del, boxLp(bs, bs, 8, 0));
        WindowManager.LayoutParams lp = params(-2, -2, Gravity.TOP | Gravity.START, true);
        lp.x = barTopLp.x;
        lp.y = barTopLp.y + Math.round(62 * dp);
        barSelLp = lp;
        if (add(bar, lp)) barSel = bar;
    }

    private void setPick(boolean on) {
        if (on && pickLayer == null) {
            pickLayer = new View(app);
            pickLayer.setBackgroundColor(0x01000000);
            pickLayer.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                    addPoint(Math.round(e.getRawX()), Math.round(e.getRawY()), macroDefMs());
                }
                return true;
            });
            int[] sc = screenSize();
            if (!add(pickLayer, params(sc[0], sc[1], Gravity.TOP | Gravity.START, true))) pickLayer = null;
            else refreshMarks();
        } else if (!on && pickLayer != null) {
            removeQuiet(pickLayer);
            pickLayer = null;
        }
    }

    // ---------------- Records: rekam ketukan jadi tombol macro ----------------

    void setRecorder(boolean on) {
        if (on) {
            if (recLayer != null) return;
            loadMacro();
            stopMacro();
            setPick(false);
            closeEditor();
            recLast = 0;
            recLayer = new View(app);
            recLayer.setBackgroundColor(XzTheme.c(0x0AE8281C));
            recLayer.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                    if (recPaused) return true;
                    long now = android.os.SystemClock.uptimeMillis();
                    if (recLast != 0 && !macroPts.isEmpty()) {
                        macroPts.get(macroPts.size() - 1)[2] = (int) Math.max(1, Math.min(1000, now - recLast));
                    }
                    recLast = now;
                    addPoint(Math.round(e.getRawX()), Math.round(e.getRawY()), macroDefMs());
                }
                return true;
            });
            int[] sc = screenSize();
            if (add(recLayer, params(sc[0], sc[1], Gravity.TOP | Gravity.START, true))) {
                bringFront();
                showRecChip();
            } else {
                recLayer = null;
            }
        } else if (recLayer != null) {
            removeQuiet(recLayer);
            recLayer = null;
            removeQuiet(recChip);
            recChip = null;
            refreshMarks();
        }
    }

    /** Chip melayang Records: tombol rekam (jeda/lanjut), screenshot, dan X. */
    private void showRecChip() {
        recPaused = false;
        LinearLayout chip = new LinearLayout(app);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(Math.round(8 * dp), Math.round(8 * dp), Math.round(14 * dp), Math.round(8 * dp));
        GradientDrawable bg = rounded(0xF01F1A19, 40 * dp);
        bg.setStroke(Math.max(1, Math.round(dp)), XzTheme.c(0xFF2A2220));
        chip.setBackground(bg);

        final FrameLayout rec = new FrameLayout(app);
        final GradientDrawable rbg = new GradientDrawable();
        rbg.setShape(GradientDrawable.OVAL);
        rbg.setColor(XzTheme.c(0xFFE8281C));
        rec.setBackground(rbg);
        final View dot = new View(app);
        final GradientDrawable dbg = new GradientDrawable();
        dbg.setShape(GradientDrawable.OVAL);
        dbg.setColor(0xFFFFFFFF);
        dot.setBackground(dbg);
        rec.addView(dot, new FrameLayout.LayoutParams(Math.round(16 * dp), Math.round(16 * dp), Gravity.CENTER));
        rec.setOnClickListener(v -> {
            recPaused = !recPaused;
            rbg.setColor(recPaused ? XzTheme.c(0xFF3A3331) : XzTheme.c(0xFFE8281C));
            dbg.setColor(recPaused ? 0xFF9A908C : 0xFFFFFFFF);
            Notice.show(app, recPaused ? "Records dijeda" : "Records berjalan", 1200);
        });
        chip.addView(rec, new LinearLayout.LayoutParams(Math.round(48 * dp), Math.round(48 * dp)));

        ImageView shot = new ImageView(app);
        shot.setImageResource(R.drawable.gp_ic_screenshot);
        shot.setColorFilter(0xFFE6DADA);
        shot.setPadding(Math.round(6 * dp), Math.round(6 * dp), Math.round(6 * dp), Math.round(6 * dp));
        shot.setOnClickListener(v -> screenshot());
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Math.round(40 * dp), Math.round(40 * dp));
        sl.leftMargin = Math.round(14 * dp);
        chip.addView(shot, sl);

        ImageView x = new ImageView(app);
        x.setImageResource(R.drawable.ic_close);
        x.setColorFilter(0xFFFFFFFF);
        x.setPadding(Math.round(8 * dp), Math.round(8 * dp), Math.round(8 * dp), Math.round(8 * dp));
        x.setOnClickListener(v -> {
            setRecorder(false);
            if (onRecOff != null) onRecOff.run();
            if (onShowPanel != null) onShowPanel.run();
        });
        LinearLayout.LayoutParams xl2 = new LinearLayout.LayoutParams(Math.round(40 * dp), Math.round(40 * dp));
        xl2.leftMargin = Math.round(8 * dp);
        chip.addView(x, xl2);

        WindowManager.LayoutParams lp = params(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, true);
        lp.y = Math.round(18 * dp);
        if (add(chip, lp)) recChip = chip;
    }

    private void saveSlot() {
        cfg.edit().putString("macro_slot_" + macroSlot, macroString()).apply();
        if (macroState != null) macroState.setText("Slot " + (macroSlot + 1) + " tersimpan");
    }

    private void loadSlot() {
        String s = cfg.getString("macro_slot_" + macroSlot, "");
        if (s.isEmpty()) {
            if (macroState != null) macroState.setText("Slot " + (macroSlot + 1) + " kosong");
            return;
        }
        stopMacro();
        parseMacro(s, true);
        saveMacro();
        refreshMarks();
        if (macroState != null) macroState.setText("Slot " + (macroSlot + 1) + " dimuat");
    }

    void setMacroCard(boolean on) {
        if (on) {
            if (macroCard != null) return;
            loadMacro();
            macroCard = ycard("Macro Target", () -> {
                setMacroHub(false);
                if (onMacroOff != null) onMacroOff.run();
            }, () -> {
                stopMacro();
                closeEditor();
                macroPts.clear();
                saveMacro();
                refreshMarks();
            });
            macroState = label(MacroService.instance == null ? "Aksesibilitas belum aktif" : "Sentuh G = auto ketuk, mati otomatis bila tidak disentuh", MY, 13, true);
            macroCard.addView(macroState, lpm(8));

            Button saveBtn = ybtnP("Save");
            saveBtn.setOnClickListener(v -> {
                setPick(false);
                closeEditor();
                cfg.edit().putBoolean("macro_locked", true).apply();
                saveMacro();
                setMacroCard(false);
                Notice.show(app, "Macro tersimpan. Sentuh G untuk auto ketuk", 2500);
            });
            macroCard.addView(saveBtn, new LinearLayout.LayoutParams(-1, Math.round(46 * dp)));
            ((LinearLayout.LayoutParams) saveBtn.getLayoutParams()).topMargin = Math.round(10 * dp);

            LinearLayout row = new LinearLayout(app);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout lt = new LinearLayout(app);
            lt.setOrientation(LinearLayout.VERTICAL);
            lt.addView(label("Buttons", MTXT, 14, true));
            lt.addView(label("Taruh G di dalam tombol game (G lebih kecil dari tombol). Tap G untuk atur ms", MMUT, 12, false));
            row.addView(lt, new LinearLayout.LayoutParams(0, -2, 1f));
            macroCount = yval(macroPts.size() + "/" + Plans.macroMax(app));
            row.addView(macroCount, new LinearLayout.LayoutParams(-2, -2));
            macroCard.addView(row, lpm(16));

            final Button addBtn = ybtn("Add button");
            addBtn.setOnClickListener(v -> {
                if (macroLocked()) {
                    if (macroState != null) macroState.setText("Buka kunci dulu");
                    return;
                }
                boolean picking = pickLayer == null;
                setPick(picking);
                addBtn.setText(picking ? "Done" : "Add button");
            });
            macroCard.addView(addBtn, new LinearLayout.LayoutParams(-1, Math.round(44 * dp)));
            ((LinearLayout.LayoutParams) addBtn.getLayoutParams()).topMargin = Math.round(12 * dp);

            LinearLayout lk = new LinearLayout(app);
            lk.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout lkt = new LinearLayout(app);
            lkt.setOrientation(LinearLayout.VERTICAL);
            lkt.addView(label("Lock buttons", MTXT, 14, true));
            lkt.addView(label("Terkunci: G tidak bisa digeser. Sentuh G = auto ketuk, berhenti otomatis", MMUT, 12, false));
            lk.addView(lkt, new LinearLayout.LayoutParams(0, -2, 1f));
            lk.addView(yswitch(macroLocked(), (b, checked) -> {
                cfg.edit().putBoolean("macro_locked", checked).apply();
                closeEditor();
                setPick(false);
                addBtn.setText("Add button");
                refreshMarks();
            }));
            macroCard.addView(lk, lpm(14));

            final TextView iv = yval(macroDefMs() + " ms");
            macroCard.addView(ySliderRow("Interval", Plans.macroMinMs(app), 1000, macroDefMs(), iv, q -> {
                iv.setText(q + " ms");
                cfg.edit().putInt("macro_interval", q).apply();
            }), lpm(16));
            final TextView aov = yval(cfg.getInt("macro_autooff", 3) + " s");
            macroCard.addView(ySliderRow("Auto-off", 1, 10, cfg.getInt("macro_autooff", 3), aov, q -> {
                aov.setText(q + " s");
                cfg.edit().putInt("macro_autooff", q).apply();
            }), lpm(10));
            Button all = ybtn("Apply interval to all");
            all.setOnClickListener(v -> {
                for (int[] q : macroPts) q[2] = macroDefMs();
                saveMacro();
            });
            macroCard.addView(all, new LinearLayout.LayoutParams(-1, Math.round(42 * dp)));
            ((LinearLayout.LayoutParams) all.getLayoutParams()).topMargin = Math.round(8 * dp);

            final TextView szv = yval(macroSizeDp() + " dp");
            macroCard.addView(ySliderRow("Main Button Size", 24, 120, macroSizeDp(), szv, q -> {
                szv.setText(q + " dp");
                cfg.edit().putInt("macro_size", q).apply();
                restyleMacro();
            }), lpm(16));
            final TextView alv = yval(cfg.getInt("macro_alpha", 70) + "%");
            macroCard.addView(ySliderRow("Button Opacity", 20, 100, cfg.getInt("macro_alpha", 70), alv, q -> {
                alv.setText(q + "%");
                cfg.edit().putInt("macro_alpha", q).apply();
                restyleMacro();
            }), lpm(10));

            final TextView stv = yval(strokeText(macroStroke10()));
            macroCard.addView(ySliderRow("Stroke Width", 10, 60, macroStroke10(), stv, q -> {
                stv.setText(strokeText(q));
                cfg.edit().putInt("macro_stroke10", q).apply();
                restyleMacro();
            }), lpm(10));
            macroCard.addView(label("Button Color", MMUT, 13, true), lpm(14));
            macroCard.addView(swatchRow(), lpm(8));

            macroCard.addView(label("Slot simpanan", MTXT, 14, true), lpm(14));
            macroCard.addView(ySegmented(new String[]{"Slot 1", "Slot 2", "Slot 3"}, macroSlot, q -> macroSlot = q), lpm(8));
            LinearLayout slotRow = new LinearLayout(app);
            Button sv1 = ybtn("Save");
            Button ld1 = ybtn("Load");
            sv1.setOnClickListener(v -> saveSlot());
            ld1.setOnClickListener(v -> loadSlot());
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, Math.round(42 * dp), 1f);
            sl.setMargins(Math.round(3 * dp), 0, Math.round(3 * dp), 0);
            slotRow.addView(sv1, sl);
            slotRow.addView(ld1, new LinearLayout.LayoutParams(sl));
            macroCard.addView(slotRow, lpm(8));

            if (macroCard.getBackground() != null) macroCard.getBackground().mutate().setAlpha(215);
            macroScroll = new ScrollView(app);
            macroScroll.setVerticalScrollBarEnabled(false);
            macroScroll.addView(macroCard, new FrameLayout.LayoutParams(-1, -2));
            macroCardLp = panelParams();
            if (macroCardLp.width > 0) {
                macroCard.measure(View.MeasureSpec.makeMeasureSpec(macroCardLp.width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                int maxH = app.getResources().getDisplayMetrics().heightPixels - Math.round(24 * dp);
                if (macroCard.getMeasuredHeight() > maxH) macroCardLp.height = maxH;
            }
            if (!addAnim(macroScroll, macroCardLp)) {
                macroCard = null;
                macroScroll = null;
                return;
            }
            refreshMarks();
            if (onHidePanel != null) onHidePanel.run();
        } else if (macroCard != null) {
            setPick(false);
            closeEditor();
            animOut(macroScroll);
            macroCard = null;
            macroScroll = null;
            macroCount = null;
            macroState = null;
            refreshMarks();
        }
    }

    // ---------------- 0. Visual Settings (filter warna + kecerahan) ----------------

    void setVisualCard(boolean on) {
        if (on) {
            if (visualCard != null) return;
            visualCard = card("Visual Settings", tintOn, (b, checked) -> {
                tintOn = checked;
                syncTint();
            }, () -> setVisualCard(false), () -> {
                tintColor = 1;
                tintAlpha = 25;
                brightness = -1f;
                setBrightness(1f);
                syncTint();
                setVisualCard(false);
                setVisualCard(true);
            });
            section(visualCard, "Highlight Color", null, 18);
            visualCard.addView(colorRow(tintColor, idx -> {
                tintColor = idx;
                syncTint();
            }), lpm(10));

            final TextView itV = valueTv(tintAlpha + "%");
            section(visualCard, "Intensity", itV, 18);
            visualCard.addView(seek(60, tintAlpha, new Seeker() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean u) {
                    tintAlpha = p;
                    itV.setText(p + "%");
                    syncTint();
                }
            }), lpm(8));

            int bp = Math.round((brightness < 0 ? 1f : brightness) * 100);
            final TextView brV = valueTv(bp + "%");
            section(visualCard, "Brightness", brV, 16);
            visualCard.addView(seek(100, bp, new Seeker() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean u) {
                    setBrightness(Math.max(0.02f, p / 100f));
                    brV.setText(p + "%");
                }
            }), lpm(8));

            int dpi = app.getResources().getDisplayMetrics().densityDpi;
            TextView dv = label(dpi + " dpi", 0xFFB89A9A, 14, false);
            section(visualCard, "Display DPI", dv, 18);
            if (!addAnim(visualCard, panelParams())) visualCard = null;
        } else if (visualCard != null) {
            animOut(visualCard);
            visualCard = null;
        }
    }

    private void syncTint() {
        if (tintOn) {
            int a = Math.round(tintAlpha / 100f * 255);
            int col = (COLORS[tintColor] & 0x00FFFFFF) | (a << 24);
            if (tint == null) {
                tint = new View(app);
                tint.setBackgroundColor(col);
                android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
                wm.getDefaultDisplay().getRealMetrics(dm);
                if (!add(tint, params(dm.widthPixels, dm.heightPixels, Gravity.TOP | Gravity.START, false))) tint = null;
            } else {
                tint.setBackgroundColor(col);
            }
        } else if (tint != null) {
            removeQuiet(tint);
            tint = null;
        }
    }

    /** Kecerahan layar lewat jendela overlay 1x1 (tanpa izin WRITE_SETTINGS). */
    void setBrightness(float v) {
        brightness = v;
        WindowManager.LayoutParams lp = params(1, 1, Gravity.TOP | Gravity.START, false);
        lp.screenBrightness = v;
        if (brightHolder == null) {
            brightHolder = new View(app);
            if (!add(brightHolder, lp)) brightHolder = null;
        } else {
            try {
                wm.updateViewLayout(brightHolder, lp);
            } catch (RuntimeException ignored) {
            }
        }
    }

    void setVolume(float v) {
        AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(v * max), 0);
        } catch (SecurityException ignored) {
        }
    }

    // ---------------- 4. Sensitivity ----------------

    private static final String[] SENS_MODES = {"Low", "Mid", "High", "Custom"};
    private static final int[] SENS_PRESET = {10, 20, 35};

    private float sensX(int p) {
        return p / 10f;
    }

    private int sensCap() {
        return Plans.sensMax(app);
    }

    private void applySens() {
        if (!cfg.getBoolean("sens_on", false)) return;
        float avg = (Math.min(sensCap(), cfg.getInt("sens_h", 20)) + Math.min(sensCap(), cfg.getInt("sens_v", 20))) / 2f / 10f;
        int boost = cfg.getInt("sens_boost", 0);
        float v = Math.min(avg + boost * 0.15f, sensCap() / 10f);
        int speed = Math.max(-7, Math.min(7, Math.round((v - 0.5f) / 4.5f * 14f - 7f)));
        writeSetting("pointer_speed", speed);
    }

    void setSensCard(boolean on) {
        if (on) {
            if (sensCard != null) return;
            if (cfg.getInt("sens_h", 20) > sensCap()) cfg.edit().putInt("sens_h", sensCap()).apply();
            if (cfg.getInt("sens_v", 20) > sensCap()) cfg.edit().putInt("sens_v", sensCap()).apply();
            sensCard = card("Sensitivity", cfg.getBoolean("sens_on", false), (b, checked) -> {
                cfg.edit().putBoolean("sens_on", checked).apply();
                if (checked) applySens();
            }, () -> setSensCard(false), null);

            int mode = cfg.getInt("sens_mode", 3);
            final TextView hV = valueTv(String.format(Locale.US, "%.2fx", sensX(cfg.getInt("sens_h", 20))));
            final TextView vV = valueTv(String.format(Locale.US, "%.2fx", sensX(cfg.getInt("sens_v", 20))));
            final SeekBar[] bars = new SeekBar[2];
            sensCard.addView(segmented(SENS_MODES, mode, i -> {
                cfg.edit().putInt("sens_mode", i).apply();
                if (i < 3) {
                    cfg.edit().putInt("sens_h", Math.min(SENS_PRESET[i], sensCap())).putInt("sens_v", Math.min(SENS_PRESET[i], sensCap())).apply();
                    bars[0].setProgress(Math.min(SENS_PRESET[i], sensCap()) - 5);
                    bars[1].setProgress(Math.min(SENS_PRESET[i], sensCap()) - 5);
                    hV.setText(String.format(Locale.US, "%.2fx", sensX(Math.min(SENS_PRESET[i], sensCap()))));
                    vV.setText(String.format(Locale.US, "%.2fx", sensX(Math.min(SENS_PRESET[i], sensCap()))));
                }
                applySens();
            }), lpm(14));

            LinearLayout hRow = sliderRow("Horizontal", 5, sensCap(), cfg.getInt("sens_h", 20), hV, p -> {
                hV.setText(String.format(Locale.US, "%.2fx", sensX(p)));
                cfg.edit().putInt("sens_h", p).apply();
                applySens();
            });
            bars[0] = (SeekBar) hRow.getChildAt(1);
            sensCard.addView(hRow, lpm(16));
            LinearLayout vRow = sliderRow("Vertical", 5, sensCap(), cfg.getInt("sens_v", 20), vV, p -> {
                vV.setText(String.format(Locale.US, "%.2fx", sensX(p)));
                cfg.edit().putInt("sens_v", p).apply();
                applySens();
            });
            bars[1] = (SeekBar) vRow.getChildAt(1);
            sensCard.addView(vRow, lpm(8));
            sensCard.addView(label(Plans.sensHint(app), 0xFF9A8F8F, 12, false), lpm(6));

            LinearLayout area = new LinearLayout(app);
            area.setGravity(Gravity.CENTER_VERTICAL);
            area.addView(label("Area", 0xFFE6DADA, 14, true), new LinearLayout.LayoutParams(Math.round(74 * dp), -2));
            area.addView(segmented(new String[]{"Left", "All", "Right"}, cfg.getInt("sens_area", 1),
                    i -> cfg.edit().putInt("sens_area", i).apply()), new LinearLayout.LayoutParams(0, -2, 1f));
            sensCard.addView(area, lpm(14));

            LinearLayout acc = new LinearLayout(app);
            acc.setGravity(Gravity.CENTER_VERTICAL);
            acc.addView(label("Acceleration", 0xFFE6DADA, 14, true), new LinearLayout.LayoutParams(0, -2, 1f));
            acc.addView(styledSwitch(cfg.getBoolean("sens_acc", false), (b, checked) -> cfg.edit().putBoolean("sens_acc", checked).apply()));
            sensCard.addView(acc, lpm(14));

            int bs = cfg.getInt("sens_boost", 0);
            final TextView bV = valueTv(bs == 0 ? "Off" : String.valueOf(bs));
            sensCard.addView(sliderRow("Boost", 0, 10, bs, bV, p -> {
                bV.setText(p == 0 ? "Off" : String.valueOf(p));
                cfg.edit().putInt("sens_boost", p).apply();
                applySens();
            }), lpm(12));
            if (!addAnim(sensCard, panelParams())) sensCard = null;
        } else if (sensCard != null) {
            animOut(sensCard);
            sensCard = null;
        }
    }

    private boolean writeSetting(String key, int val) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(app)) {
            toast("Izinkan 'Ubah setelan sistem' untuk Xzrex");
            app.startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + app.getPackageName()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return false;
        }
        try {
            return Settings.System.putInt(app.getContentResolver(), key, val);
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------- 1. Pengaturan ----------------

    void openSettings() {
        Intent i = new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        app.startActivity(i);
    }

    // ---------------- 5. Screenshot ----------------

    void screenshot() {
        if (onHidePanel != null) onHidePanel.run();
        handler.postDelayed(() -> {
            Intent i = new Intent(app, ShotActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                app.startActivity(i);
            } catch (RuntimeException e) {
                toast("Screenshot gagal dibuka");
            }
        }, 350);
    }

    // ---------------- 6. Kunci Orientasi ----------------

    void setOrientationLock(boolean on) {
        if (on && orientHolder == null) {
            orientHolder = new View(app);
            WindowManager.LayoutParams lp = params(1, 1, Gravity.TOP | Gravity.START, false);
            lp.screenOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE;
            if (!add(orientHolder, lp)) orientHolder = null;
        } else if (!on && orientHolder != null) {
            removeQuiet(orientHolder);
            orientHolder = null;
        }
    }

    // ---------------- 8. Tampilkan Sentuhan ----------------

    void setShowTouches(boolean on) {
        try {
            Settings.System.putInt(app.getContentResolver(), "show_touches", on ? 1 : 0);
        } catch (Exception e) {
            if (writeSettingsAvailable()) {
                toast("Butuh izin WRITE_SECURE_SETTINGS (adb)");
            }
        }
    }

    private boolean writeSettingsAvailable() {
        return Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(app);
    }

    // ---------------- 9 & 11. Pembersih RAM / Speed UP ----------------

    /** Menutup proses latar belakang aplikasi lain. Mengembalikan RAM yang dibebaskan (MB). */
    long cleanRam(String keepPkg) {
        long before = Stats.freeMb(app);
        ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        PackageManager pm = app.getPackageManager();
        if (am != null) {
            List<ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (ApplicationInfo a : apps) {
                if (a.packageName.equals(app.getPackageName()) || a.packageName.equals(keepPkg)) continue;
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                try {
                    am.killBackgroundProcesses(a.packageName);
                } catch (RuntimeException ignored) {
                }
            }
            Runtime.getRuntime().gc();
        }
        long after = Stats.freeMb(app);
        return Math.max(0, after - before);
    }

    void setKeepAwake(boolean on) {
        if (on && awakeHolder == null) {
            awakeHolder = new View(app);
            WindowManager.LayoutParams lp = params(1, 1, Gravity.TOP | Gravity.START, false);
            lp.flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            if (!add(awakeHolder, lp)) awakeHolder = null;
        } else if (!on && awakeHolder != null) {
            removeQuiet(awakeHolder);
            awakeHolder = null;
        }
    }

    // ---------------- lifecycle ----------------

    /** Terapkan pilihan dari halaman Game Labs saat HUD dibuat. Mengembalikan bitmask tile panel yang perlu menyala. */
    int applyLaunchDefaults() {
        int mask = 0;
        if (cfg.getBoolean("cross_launch", false)) {
            crossOn = true;
            cfg.edit().putBoolean("cross_on", true).apply();
            syncCross();
            mask |= 1 << 3;
        }
        if (cfg.getBoolean("ping_launch", false)) {
            setPing(true);
        }
        if (cfg.getBoolean("awake_launch", false)) {
            setKeepAwake(true);
        }
        if (cfg.getBoolean("orient_launch", false)) {
            setOrientationLock(true);
            mask |= 1 << 6;
        }
        if (cfg.getBoolean("tint_launch", false)) {
            tintOn = true;
            tintColor = Math.max(0, Math.min(COLORS.length - 1, cfg.getInt("tint_color", 1)));
            tintAlpha = cfg.getInt("tint_alpha", 25);
            syncTint();
        }
        int br = cfg.getInt("bright_launch", 0);
        if (br > 0) setBrightness(Math.max(0.02f, br / 100f));
        if (cfg.getBoolean("sens_on", false)) applySens();
        return mask;
    }

    void destroy() {
        if (cfgListener != null) cfg.unregisterOnSharedPreferenceChangeListener(cfgListener);
        setRecorder(false);
        setMacroHub(false);
        setRefreshCard(false);
        stopMacro();
        setPick(false);
        closeEditor();
        setMacroCard(false);
        for (View mk : macroMarks) removeQuiet(mk);
        macroMarks.clear();
        setMonitor(false);
        setPing(false);
        setCrosshairCard(false);
        crossOn = false;
        syncCross();
        setVisualCard(false);
        tintOn = false;
        syncTint();
        setSensCard(false);
        setOrientationLock(false);
        setKeepAwake(false);
        removeQuiet(brightHolder);
        brightHolder = null;
        Stats.stopFps();
        RogMonitor.stopFps();
        PingHelper.stopLoopPing();
        if (batRegistered) {
            try {
                app.unregisterReceiver(batReceiver);
            } catch (RuntimeException ignored) {
            }
            batRegistered = false;
        }
    }
}
