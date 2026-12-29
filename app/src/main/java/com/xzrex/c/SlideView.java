package com.xzrex.c;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Kontrol "Open to Game": pegangan pil dengan tiga panah, geser ke kanan untuk membuka. Warna mengikuti tema aksen. */
final class SlideView extends FrameLayout {
    interface OnDone {
        void onDone();
    }

    private final View fill;
    private final FrameLayout handle;
    private final LinearLayout arrows;
    private final TextView label;
    private final int handleW, inset;
    private float startX;
    private boolean dragging, active = true;
    private OnDone done, blocked;

    SlideView(Context c, String text) {
        super(c);
        handleW = Ui.dp(112);
        inset = Ui.dp(6);
        setBackground(shape(0xFF1A1D1B, 40, 0xFF2C302D));

        fill = new View(c);
        fill.setPivotX(0);
        fill.setScaleX(0f);
        addView(fill, new LayoutParams(Ui.MATCH, Ui.MATCH));

        label = Ui.text(c, text, 17, 0xFFB8B2AB, false);
        label.setLetterSpacing(0.08f);
        label.setGravity(Gravity.CENTER);
        label.setPadding(handleW + inset, 0, 0, 0);
        addView(label, new LayoutParams(Ui.MATCH, Ui.MATCH));

        handle = new FrameLayout(c);
        arrows = new LinearLayout(c);
        arrows.setGravity(Gravity.CENTER);
        for (int i = 0; i < 3; i++) {
            ImageView a = new ImageView(c);
            a.setImageResource(R.drawable.ic_s_play);
            arrows.addView(a, new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
        }
        handle.addView(arrows, new LayoutParams(Ui.MATCH, Ui.MATCH));
        LayoutParams hp = new LayoutParams(handleW, Ui.MATCH);
        hp.setMargins(inset, inset, 0, inset);
        addView(handle, hp);
        setActiveLook(true);
    }

    private static GradientDrawable shape(int fillColor, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fillColor);
        g.setCornerRadius(Ui.dp(r));
        if (stroke != 0) g.setStroke(Ui.dp(1), stroke);
        return g;
    }

    private static int mix(int c, int to, float t) {
        int r = Math.round(((c >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = Math.round(((c >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = Math.round((c & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Aktif: pegangan berwarna aksen pastel. Nonaktif (kredit kurang): abu-abu dan tidak bisa digeser. */
    void setActiveLook(boolean on) {
        active = on;
        int acc = PageHeader.accent(getContext()) | 0xFF000000;
        int pastel = mix(acc, 0xFFFFFFFF, 0.62f);
        int dark = mix(acc, 0xFF000000, 0.8f);
        handle.setBackground(shape(on ? pastel : 0xFF3A3D3B, 36, 0));
        fill.setBackground(shape(on ? (0x33000000 | (acc & 0xFFFFFF)) : 0x00000000, 40, 0));
        for (int i = 0; i < arrows.getChildCount(); i++) {
            ((ImageView) arrows.getChildAt(i)).setColorFilter(on ? dark : 0xFF6B6F6C);
        }
        label.setTextColor(on ? 0xFFD0CAC3 : 0xFF6B6F6C);
        setAlpha(1f);
    }

    void setOnDone(OnDone d) {
        done = d;
    }

    /** Dipanggil saat pengguna mencoba menggeser ketika kontrol nonaktif. */
    void setOnBlocked(OnDone d) {
        blocked = d;
    }

    private float maxX() {
        return Math.max(1, getWidth() - handleW - 2 * inset);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (e.getX() <= handle.getTranslationX() + handleW + inset) {
                    if (!active) {
                        if (blocked != null) blocked.onDone();
                        return true;
                    }
                    dragging = true;
                    startX = e.getX() - handle.getTranslationX();
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return active ? false : true;
                float x = Math.max(0, Math.min(maxX(), e.getX() - startX));
                handle.setTranslationX(x);
                fill.setScaleX(Math.max(0.01f, (x + handleW + inset) / getWidth()));
                label.setAlpha(Math.max(0f, 1f - x / (maxX() * 0.6f)));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!dragging) return true;
                dragging = false;
                boolean ok = e.getActionMasked() == MotionEvent.ACTION_UP && handle.getTranslationX() >= maxX() * 0.85f;
                handle.animate().translationX(0).setDuration(200).start();
                fill.animate().scaleX(0f).setDuration(200).start();
                label.animate().alpha(1f).setDuration(200).start();
                if (ok && done != null) done.onDone();
                return true;
            default:
                return true;
        }
    }
}
