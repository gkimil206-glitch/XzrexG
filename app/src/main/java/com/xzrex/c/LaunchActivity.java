package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public class LaunchActivity extends XzActivity {
    static Intent intent(Context c, int idx, boolean auto, int cost) {
        Intent i = new Intent(c, LaunchActivity.class);
        i.putExtra("idx", idx);
        i.putExtra("auto", auto);
        i.putExtra("cost", cost);
        return i;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private float sx, sy, s, Hreal;
    private int ox, oy;
    private boolean built, started, launched, auto;
    private int[] lastSf = new int[4];
    private FrameLayout root;
    private Game game;
    private int cost, countdown = 3;
    private TextView goTv, tempTv, cpuTv, pingTv, pingPeak, clockTv, battTv;
    private SegBattery seg;

    private final Runnable statsTick = new Runnable() {
        @Override
        public void run() {
            float ping = 17 + rnd.nextFloat() * 6;
            pingTv.setText(Ui.fmt(ping, 1) + " ms");
            pingPeak.setText(Ui.fmt(Math.max(ping, 40 + rnd.nextFloat() * 14), 1));
            tempTv.setText(Ui.fmt(Ui.battTemp(LaunchActivity.this), 1) + "\u00b0C");
            cpuTv.setText(Ui.fmt(Ui.cpuGhz(rnd), 2) + " GHz");
            int lvl = Ui.battLevel(LaunchActivity.this);
            battTv.setText(lvl + "%");
            seg.setLevel(lvl);
            clockTv.setText(new SimpleDateFormat("a hh:mm", Locale.US).format(new Date()));
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable count = new Runnable() {
        @Override
        public void run() {
            countdown--;
            if (countdown <= 0) {
                doLaunch();
            } else {
                goTv.setText("LUNCURKAN " + countdown);
                handler.postDelayed(this, 1000);
            }
        }
    };

    /** Ikon launcher Xzrex (baru) dengan sudut membulat. */
    private ImageView appLogo() {
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.mipmap.ic_launcher);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * 0.24f);
            }
        });
        iv.setClipToOutline(true);
        return iv;
    }

    private int X(float v) {
        return Math.round(v * sx);
    }

    private int Y(float v) {
        return Math.round(v * sy);
    }

    private int S(float v) {
        return Math.round(v * s);
    }

    private TextView tv(String t, float ref, int color, boolean bold) {
        TextView x = new TextView(this);
        x.setText(t);
        x.setTextColor(color);
        x.setTextSize(TypedValue.COMPLEX_UNIT_PX, ref * s);
        if (bold) x.setTypeface(Typeface.DEFAULT_BOLD);
        x.setIncludeFontPadding(false);
        return x;
    }

    private void put(FrameLayout p, View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w < 0 ? Ui.WRAP : X(w), h < 0 ? Ui.WRAP : Y(h));
        lp.leftMargin = ox + X(x);
        lp.topMargin = oy + Y(y);
        p.addView(v, lp);
    }

    private void putS(FrameLayout p, View v, float x, float y, float size) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(S(size), S(size));
        lp.leftMargin = ox + X(x);
        lp.topMargin = oy + Y(y);
        p.addView(v, lp);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Ui.immersive(this);
        int idx = getIntent().getIntExtra("idx", 0);
        if (idx < 0 || idx >= GameStore.games.size()) {
            finish();
            return;
        }
        game = GameStore.games.get(idx);
        cost = getIntent().getIntExtra("cost", 40);
        auto = false; // klik LUNCURKAN manual

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B0809);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = new int[4];
            if (!built || !Arrays.equals(sf, lastSf)) {
                if (built) root.removeAllViews();
                setup(sf);
            }
            return ins;
        });
        root.requestApplyInsets();
        root.postDelayed(() -> {
            if (!built) setup(new int[4]);
        }, 400);
    }

    private void setup(int[] sf) {
        built = true;
        lastSf = sf;
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        float W = Math.max(dm.widthPixels, dm.heightPixels);
        Hreal = Math.min(dm.widthPixels, dm.heightPixels);
        ox = sf[0];
        oy = sf[1];
        sx = (W - sf[0] - sf[2]) / 1564f;
        sy = (Hreal - sf[1] - sf[3]) / 731f;
        s = Math.min(sx, sy);

        ImageView neon = new ImageView(this);
        neon.setScaleType(ImageView.ScaleType.FIT_XY);
        neon.setImageResource(R.drawable.neon_land);
        root.addView(neon, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        // logo kiri atas
        putS(root, appLogo(), 26, 44, 66);
        put(root, tv("GAME", 19, 0xFFDDDDDD, false), 100, 56, -1, -1);
        put(root, tv("XZREX", 38, 0xFFFFFFFF, true), 100, 78, -1, -1);

        // baterai segmen dan jam kanan atas
        seg = new SegBattery(this);
        put(root, seg, 1386, 70, 82, 22);
        battTv = tv("29%", 22, 0xFFFFFFFF, true);
        put(root, battTv, 1478, 68, -1, -1);
        clockTv = tv("PM 10:16", 17, 0xFF8A8A8A, false);
        clockTv.setLetterSpacing(0.08f);
        put(root, clockTv, 1440, 110, -1, -1);

        // lambang tengah atas
        putS(root, appLogo(), 761, 40, 44);

        // kartu tengah
        FrameLayout card = new FrameLayout(this);
        Drawable ic = null;
        try {
            ic = getPackageManager().getApplicationIcon(game.pkg);
        } catch (Exception ignored) {
        }
        BlurBg blur = new BlurBg(this, ic, game.color, 2.0f, 14f, 0.9f);
        blur.setBackground(Ui.res(this, R.drawable.bx_ff1a1715_18_00000000));
        blur.setClipToOutline(true);
        card.addView(blur, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        View shade = new View(this);
        shade.setBackgroundResource(R.drawable.shade_v);
        card.addView(shade, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        View frame = new View(this);
        frame.setBackground(Ui.res(this, R.drawable.bx_00000000_18_55ffffff));
        card.addView(frame, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(S(120), S(120), Gravity.CENTER);
        card.addView(Ui.iconPx(this, game, S(120)), ip);
        put(root, card, 492, 210, 581, 343);

        // statistik kiri
        tempTv = tv("--", 44, 0xFFFFFFFF, true);
        put(root, tempTv, 76, 322, -1, -1);
        put(root, tv("Kecepatan CPU", 17, 0xFF9A9A9A, false), 76, 378, -1, -1);
        cpuTv = tv("--", 24, XzTheme.c(0xFFFF2A1C), true);
        put(root, cpuTv, 76, 408, -1, -1);

        // statistik kanan
        putS(root, new Glyph(this, Glyph.CHEV2UP, XzTheme.c(0xFFFF2A1C)), 1352, 330, 36);
        pingPeak = tv("--", 44, 0xFFFFFFFF, true);
        pingPeak.setGravity(Gravity.END);
        put(root, pingPeak, 1388, 322, 100, -1);
        TextView il = tv("Interval Ping", 17, 0xFF9A9A9A, false);
        il.setGravity(Gravity.END);
        put(root, il, 1288, 380, 200, -1);
        pingTv = tv("--", 24, XzTheme.c(0xFFFF2A1C), true);
        pingTv.setGravity(Gravity.END);
        put(root, pingTv, 1288, 408, 200, -1);

        // tombol power
        FrameLayout pw = new FrameLayout(this);
        pw.addView(new Glyph(this, Glyph.POWER, 0xFF9A9A9A), new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        pw.setOnClickListener(v -> finish());
        putS(root, pw, 60, 640, 44);

        // id kanan bawah
        TextView idv = tv(Integer.toHexString(game.name.hashCode()) + "\n1011203086", 16, 0xFF4A4A4A, false);
        idv.setGravity(Gravity.END);
        idv.setLineSpacing(0, 1.3f);
        put(root, idv, 1348, 644, 140, -1);

        // tombol LUNCURKAN
        FrameLayout go = new FrameLayout(this);
        go.setBackgroundResource(R.drawable.trap_go);
        goTv = tv(auto ? "LUNCURKAN " + countdown : "LUNCURKAN", 29, XzTheme.c(0xFF2A0008), true);
        goTv.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
        gp.topMargin = Y(28);
        go.addView(goTv, gp);
        final View prog = new View(this);
        prog.setBackgroundColor(0x66FFFFFF);
        prog.setPivotX(0);
        prog.setScaleX(0f);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(X(250), Math.max(2, Y(5)));
        pp.leftMargin = X(48);
        pp.topMargin = Y(8);
        go.addView(prog, pp);
        go.setOnClickListener(v -> doLaunch());
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(X(346), Math.round(Hreal - (oy + Y(652))));
        glp.leftMargin = ox + X(610);
        glp.topMargin = oy + Y(652);
        root.addView(go, glp);

        handler.removeCallbacks(statsTick);
        handler.post(statsTick);
        if (auto && !started) {
            started = true;
            prog.animate().scaleX(1f).setDuration(3000).setInterpolator(new LinearInterpolator()).start();
            handler.postDelayed(count, 1000);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        if (game != null && built) {
            handler.removeCallbacks(statsTick);
            handler.post(statsTick);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(statsTick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    private void doLaunch() {
        if (launched) return;
        handler.removeCallbacks(count);
        Intent li = getPackageManager().getLaunchIntentForPackage(game.pkg);
        if (li == null) {
            Notice.show(this, game.name + " belum terpasang");
            finish();
            return;
        }
        if (GameStore.lacks(cost)) {
            LowEnergySheet.show(this, cost);
            return;
        }
        launched = true;
        GameStore.spend(cost);
        GameStore.played(game);
        GameStore.beginSession(game);
        Perf.apply(this, game);
        if (!SettingsSheet.opt(game, 0)
                || ActivationCenter.level(this) < 1) {
            // Floating Panel dimatikan dari menu Fitur
        } else if (PanelOverlay.canDraw(this)) {
            PanelService.start(this, game.pkg);
        } else {
            Notice.show(this, "Izinkan tampil di atas aplikasi lain untuk Panel", 3500);
        }
        startActivity(li);
        setResult(RESULT_OK);
        finish();
    }
}
