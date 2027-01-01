package com.xzrex.c;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/** Panel 1 (cyan). The look lives in res/layout/panel_one.xml and res/drawable/p1_*.xml. */
public class PanelOneView extends ScaledPanel {
    public static final float DW = 1080f;
    public static final float DH = 305f;
    private static final int PANEL_GREEN = 0xFF9BD49F;

    private static final float[] SW = {230f, 170f};
    private int segOn = XzTheme.c(0xFFE0272B), segOff = XzTheme.c(0xFF3D0A0D), tileGlow = XzTheme.c(0xFF6A1210), tileLine = XzTheme.c(0xFFB3262B), accent = XzTheme.c(0xFFE8281C);
    private static final int CYAN = XzTheme.c(0xFFC9141B);

    private final ViewGroup[] tiles = new ViewGroup[12];
    private final View[] barL = new View[6];
    private final View[] barR = new View[6];
    private final View[] fill = new View[2];
    private final View[] thumbV = new View[2];
    private final boolean[] on = new boolean[12];
    private final float[] thumb = {190f, 20f};
    private Meter meterAnim;
    private float meter = 0.7f;
    private TextView timeTv;
    private TextView ramTv;
    private TextView fpsTv;
    private TextView cpuTv;

    private int ramV = 81;
    private int cpuV = 83;
    private int fpsV = 42;

    private final Random rnd = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clock = new SimpleDateFormat("hh:mm a", Locale.US);
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            fpsV = Stats.fps();
            cpuV = Stats.cpu();
            ramV = Stats.ram(getContext());
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    public PanelOneView(Context context) {
        super(context, R.layout.panel_one, DW, DH);
        bind();
    }

    public PanelOneView(Context context, AttributeSet attrs) {
        this(context);
    }

    private void bind() {
        timeTv = find("p1_time");
        ramTv = find("p1_ram");
        fpsTv = find("p1_fps");
        cpuTv = find("p1_cpu");
        for (int i = 0; i < 6; i++) {
            barL[i] = find("p1_bl" + i);
            barR[i] = find("p1_br" + i);
        }
        for (int i = 0; i < 12; i++) {
            final int idx = i;
            tiles[i] = find("p1_tile" + i);
            tiles[i].setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent e) {
                    int a = e.getActionMasked();
                    if (!v.isEnabled()) return true;
                    if (a == MotionEvent.ACTION_DOWN) {
                        v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(90).start();
                    } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(160)
                                .setInterpolator(new android.view.animation.OvershootInterpolator(2.5f)).start();
                    }
                    return false;
                }
            });
            tiles[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    on[idx] = !on[idx];
                    updateTile(idx);
                    if (events != null) {
                        events.onTile(1, idx, on[idx]);
                    }
                }
            });
            updateTile(i);
        }
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            View sl = find("p1_sl" + i);
            fill[i] = find("p1_sl" + i + "_fill");
            thumbV[i] = find("p1_sl" + i + "_thumb");
            sl.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent e) {
                    int a = e.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN && v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
                        setThumb(idx, e.getX() / dd - 14f);
                        if (events != null) {
                            float val = (thumb[idx] - 5f) / (SW[idx] - 10f);
                            events.onSlider(1, idx, idx == 0 ? val : 1f - val);
                        }
                    }
                    return true;
                }
            });
            setThumb(i, 14f + thumb[i] - 14f);
        }
        addProBadge(tiles[10]);
        refresh();
    }

    private void addProBadge(ViewGroup tile) {
        TextView badge = new TextView(getContext());
        badge.setText("PRO");
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 9f * dd);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        badge.setTextColor(0xFFFFE6A0);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF2A2620);
        bg.setCornerRadius(8f * dd);
        badge.setBackground(bg);
        badge.setPadding(Math.round(5f * dd), Math.round(dd), Math.round(5f * dd), Math.round(dd));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.round(66f * dd);
        tile.addView(badge, lp);
    }

    /** Animasi masuk: tile muncul bergantian dari bawah. */
    public void playIntro() {
        for (int i = 0; i < tiles.length; i++) {
            View t = tiles[i];
            t.animate().cancel();
            t.setAlpha(0f);
            t.setTranslationY(18f * dd);
            t.setScaleX(0.9f);
            t.setScaleY(0.9f);
            t.animate().alpha(t.isEnabled() ? 1f : 0.35f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(60L + 28L * i).setDuration(300)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        }
    }

    /** Sets a tile on/off without notifying listeners. */
    public void setTile(int i, boolean v) {
        on[i] = v;
        updateTile(i);
    }

    private void updateTile(int i) {
        ViewGroup t = tiles[i];
        boolean o = on[i];
        t.getChildAt(0).setVisibility(o ? View.VISIBLE : View.INVISIBLE);
        t.getChildAt(1).setVisibility(o ? View.INVISIBLE : View.VISIBLE);
        tint(t.getChildAt(0), tileGlow);
        tint(t.getChildAt(2), o ? tileLine : XzTheme.c(0xFF3F3A3B));
        tint(t.getChildAt(3), o ? 0xFFD9F5DB : 0xFFFFFFFF);
    }

    private void setThumb(int i, float t) {
        thumb[i] = Math.max(5f, Math.min(SW[i] - 5f, t));
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fill[i].getLayoutParams();
        if (i == 0) {
            lp.leftMargin = Math.round(14f * dd);
            lp.width = Math.round(thumb[i] * dd);
        } else {
            lp.leftMargin = Math.round((14f + thumb[i]) * dd);
            lp.width = Math.round((SW[i] - thumb[i]) * dd);
        }
        fill[i].setLayoutParams(lp);
        thumbV[i].setTranslationX((14f + thumb[i] - 12f) * dd);
    }

    private static int shade(int c, float f) {
        return 0xFF000000 | (Math.round(((c >> 16) & 255) * f) << 16) | (Math.round(((c >> 8) & 255) * f) << 8) | Math.round((c & 255) * f);
    }

    /** Semua warna panel mengikuti warna tema Xzrex. */
    private void applyAccent() {
        accent = PageHeader.accent(getContext()) | 0xFF000000;
        segOn = accent;
        segOff = shade(accent, 0.22f);
        tileGlow = shade(accent, 0.42f);
        tileLine = accent;
        ramTv.setTextColor(accent);
        cpuTv.setTextColor(accent);
        for (int i = 0; i < tiles.length; i++) updateTile(i);
        applyBars();
    }

    private void refresh() {
        timeTv.setText(clock.format(new Date()).toUpperCase(Locale.US));
        ramTv.setText(ramV + "%");
        cpuTv.setText(cpuV + "%");
        fpsTv.setText(String.valueOf(fpsV));
        applyBars();
    }

    /** RAM / CPU meters: segments light up from the bottom, level moves up and down. */
    private void applyBars() {
        float lL = 0.3f + 6.4f * meter;
        float lR = 0.3f + 6.4f * (1f - meter);
        for (int i = 0; i < 6; i++) {
            int k = 5 - i;
            tint(barL[i], mix(segOff, segOn, Math.max(0f, Math.min(1f, lL - k))));
            tint(barR[i], mix(segOff, segOn, Math.max(0f, Math.min(1f, lR - k))));
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        boolean pro = Plans.rank(getContext()) > 0;
        tiles[10].setEnabled(pro);
        tiles[10].setAlpha(pro ? 1f : 0.35f);
        applyAccent();
        handler.removeCallbacks(ticker);
        if (!preview) {
            Stats.startFps();
            handler.post(ticker);
        }
        if (meterAnim != null) {
            meterAnim.stop();
        }
        meterAnim = startMeter(1100, new MeterListener() {
            @Override
            public void onMeter(float t) {
                meter = t;
                applyBars();
            }
        });
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(ticker);
        if (!preview) Stats.stopFps();
        if (meterAnim != null) {
            meterAnim.stop();
            meterAnim = null;
        }
        super.onDetachedFromWindow();
    }
}
