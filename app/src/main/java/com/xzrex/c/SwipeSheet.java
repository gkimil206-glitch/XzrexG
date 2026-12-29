package com.xzrex.c;

import android.app.Dialog;
import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/**
 * Pembungkus dialog bawah: masuk meluncur halus dari bawah dengan latar redup yang memudar,
 * bisa digeser ke bawah untuk menutup, dan keluar dengan animasi yang sama halusnya.
 */
final class SwipeSheet extends FrameLayout {
    private static final float SCRIM = 0.6f;
    private static final long IN_MS = 380, OUT_MS = 260;

    private final View content;
    private final View scrim;
    private final Dialog dialog;
    private final int slop;
    private float downY;
    private boolean dragging, closing, entered;
    private VelocityTracker vt;

    SwipeSheet(Context c, View content, int heightPx, Dialog dialog) {
        super(c);
        this.content = content;
        this.dialog = dialog;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();

        scrim = new View(c);
        scrim.setBackgroundColor(0xFF000000);
        scrim.setAlpha(0f);
        scrim.setOnClickListener(v -> close());
        addView(scrim, new LayoutParams(Ui.MATCH, Ui.MATCH));

        content.setClickable(true);
        content.setAlpha(0f);
        addView(content, new LayoutParams(Ui.MATCH, heightPx, Gravity.BOTTOM));
        content.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (entered || b - t <= 0) return;
                entered = true;
                v.removeOnLayoutChangeListener(this);
                v.setTranslationY(b - t);
                v.setAlpha(1f);
                v.animate().translationY(0f).setDuration(IN_MS)
                        .setInterpolator(new PathInterpolator(0.05f, 0.7f, 0.1f, 1f)).start();
                scrim.animate().alpha(SCRIM).setDuration(IN_MS).start();
            }
        });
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

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (closing) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && e.getRawY() - downY > slop && !listCanScrollUp(content, e.getRawX(), e.getRawY())) {
                    dragging = true;
                    begin(e);
                    return true;
                }
                break;
            default:
                break;
        }
        return dragging;
    }

    private void begin(MotionEvent e) {
        downY = e.getRawY() - slop;
        content.animate().cancel();
        if (vt == null) vt = VelocityTracker.obtain(); else vt.clear();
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
                if (!dragging && e.getRawY() - downY > slop) {
                    dragging = true;
                    begin(e);
                    vt.addMovement(e);
                }
                if (dragging) {
                    float h = Math.max(1, content.getHeight());
                    float ty = Math.max(0f, (e.getRawY() - downY) * 0.95f);
                    content.setTranslationY(ty);
                    scrim.setAlpha(SCRIM * (1f - Math.min(1f, ty / h)));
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

    private void release() {
        float vy = 0f;
        if (vt != null) {
            vt.computeCurrentVelocity(1000);
            vy = vt.getYVelocity();
            vt.recycle();
            vt = null;
        }
        float h = Math.max(1, content.getHeight());
        if (content.getTranslationY() > h * 0.3f || vy > 1500f) {
            close();
        } else {
            content.animate().translationY(0f).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator(2f)).start();
            scrim.animate().alpha(SCRIM).setDuration(260).start();
        }
    }

    /** Menutup dengan animasi meluncur turun lalu dismiss. */
    void close() {
        if (closing) return;
        closing = true;
        float h = Math.max(1, content.getHeight());
        float left = 1f - Math.min(1f, content.getTranslationY() / h);
        long dur = Math.max(140L, (long) (OUT_MS * left));
        content.animate().cancel();
        content.animate().translationY(h).setDuration(dur)
                .setInterpolator(new PathInterpolator(0.3f, 0f, 0.8f, 0.15f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        dialog.dismiss();
                    }
                }).start();
        scrim.animate().alpha(0f).setDuration(dur).start();
    }
}
