package com.xzrex.c;

import android.app.Dialog;
import android.content.Context;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * Bottom sheet dua posisi: terbuka setengah layar, tarik ke atas untuk melebar penuh (seperti activity),
 * tarik ke bawah untuk mengecil lalu menutup. Isi yang bisa di-scroll baru bergerak setelah sheet melebar penuh.
 */
final class ExpandSheet extends FrameLayout {
    private static final float SCRIM = 0.6f, PEEK = 0.55f;
    private static final long IN_MS = 380, OUT_MS = 260;

    private final View content;
    private final View scrim;
    private final Dialog dialog;
    private final int slop;
    private float screenH, collapsedY;
    private final float expandedY;
    private boolean started;
    private Progress prog;

    interface Progress {
        void on(float expanded);
    }

    void setProgress(Progress p) {
        prog = p;
    }

    private void notifyProg() {
        if (prog == null) return;
        float span = Math.max(1f, collapsedY - expandedY);
        float f = (collapsedY - content.getTranslationY()) / span;
        prog.on(Math.max(0f, Math.min(1f, f)));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (h <= 0) return;
        screenH = h;
        collapsedY = h * (1f - PEEK);
        if (started) return;
        started = true;
        content.setTranslationY(h);
        post(() -> {
            content.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            content.animate().translationY(collapsedY).setDuration(IN_MS)
                    .setInterpolator(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f))
                    .setUpdateListener(an -> notifyProg())
                    .withEndAction(() -> content.setLayerType(View.LAYER_TYPE_NONE, null)).start();
            scrim.animate().alpha(SCRIM).setDuration(IN_MS).start();
        });
    }
    private float downY, startTy;
    private boolean dragging, closing;
    private VelocityTracker vt;

    ExpandSheet(Context c, View content, int topInset, Dialog dialog) {
        super(c);
        this.content = content;
        this.dialog = dialog;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        screenH = dm.heightPixels;
        expandedY = 0f;
        collapsedY = screenH * (1f - PEEK);

        scrim = new View(c);
        scrim.setBackgroundColor(0xFF000000);
        scrim.setAlpha(0f);
        scrim.setOnClickListener(v -> close());
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        content.setClickable(true);
        addView(content, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP));
        content.setTranslationY(screenH);
    }

    private boolean listCanScrollUp(View v, float x, float y) {
        if (v != this && v.canScrollVertically(-1)) return true;
        if (!(v instanceof ViewGroup)) return false;
        ViewGroup g = (ViewGroup) v;
        int[] loc = new int[2];
        for (int i = 0; i < g.getChildCount(); i++) {
            View ch = g.getChildAt(i);
            ch.getLocationOnScreen(loc);
            if (x >= loc[0] && x <= loc[0] + ch.getWidth() && y >= loc[1] && y <= loc[1] + ch.getHeight()
                    && listCanScrollUp(ch, x, y)) return true;
        }
        return false;
    }

    private void begin(MotionEvent e) {
        content.animate().cancel();
        scrim.animate().cancel();
        content.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        downY = e.getRawY();
        startTy = content.getTranslationY();
        if (vt == null) vt = VelocityTracker.obtain(); else vt.clear();
        vt.addMovement(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (closing) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dy = e.getRawY() - downY;
                if (!dragging && Math.abs(dy) > slop) {
                    float ty = content.getTranslationY();
                    boolean notFull = ty > expandedY + 1f;
                    boolean can = dy < 0 ? notFull : (notFull || !listCanScrollUp(content, e.getRawX(), e.getRawY()));
                    if (can) {
                        dragging = true;
                        begin(e);
                        return true;
                    }
                }
                break;
            default:
                break;
        }
        return dragging;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (closing) return true;
        if (vt != null) vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(e.getRawY() - downY) > slop) {
                    dragging = true;
                    begin(e);
                }
                if (dragging) {
                    float ty = Math.max(expandedY, Math.min(screenH, startTy + (e.getRawY() - downY)));
                    content.setTranslationY(ty);
                    notifyProg();
                    float vis = ty <= collapsedY ? 1f : 1f - (ty - collapsedY) / (screenH - collapsedY);
                    scrim.setAlpha(SCRIM * Math.max(0f, Math.min(1f, vis)));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) release();
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    private long durationFor(float from, float to, float vy) {
        float dist = Math.abs(to - from);
        float speed = Math.max(900f, Math.abs(vy));
        long d = (long) (dist / speed * 1000f * 1.1f);
        return Math.max(180L, Math.min(420L, d));
    }

    private void snap(float y, float vy) {
        long dur = durationFor(content.getTranslationY(), y, vy);
        content.animate().translationY(y).setDuration(dur).setInterpolator(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f))
                .setUpdateListener(an -> notifyProg())
                .withEndAction(() -> content.setLayerType(View.LAYER_TYPE_NONE, null)).start();
        scrim.animate().alpha(SCRIM).setDuration(dur).start();
    }

    private void release() {
        float vy = 0f;
        if (vt != null) {
            vt.computeCurrentVelocity(1000);
            vy = vt.getYVelocity();
            vt.recycle();
            vt = null;
        }
        float ty = content.getTranslationY();
        if (ty > collapsedY) {
            if (vy > 1200f || ty > collapsedY + (screenH - collapsedY) * 0.35f) close(vy);
            else if (vy < -1200f) snap(expandedY, vy);
            else snap(collapsedY, vy);
        } else {
            if (vy < -700f) snap(expandedY, vy);
            else if (vy > 700f) snap(collapsedY, vy);
            else snap(ty < (expandedY + collapsedY) / 2f ? expandedY : collapsedY, vy);
        }
    }

    /** Menutup dengan animasi meluncur turun lalu dismiss. */
    void close() {
        close(0f);
    }

    private void close(float vy) {
        if (closing) return;
        closing = true;
        long dur = Math.max(160L, Math.min(300L, durationFor(content.getTranslationY(), screenH, vy)));
        content.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        content.animate().cancel();
        content.animate().translationY(screenH).setDuration(dur)
                .setUpdateListener(an -> notifyProg())
                .setInterpolator(new PathInterpolator(0.3f, 0f, 0.8f, 0.15f))
                .withEndAction(() -> dialog.dismiss()).start();
        scrim.animate().cancel();
        scrim.animate().alpha(0f).setDuration(dur).start();
    }
}
