package com.xzrex.c;

import android.content.Context;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import java.util.Random;

/** Bara api: titik-titik View (drawable XML) yang naik pelan dengan ViewPropertyAnimator. */
final class Embers extends FrameLayout {
    private final Random r = new Random(5);
    private boolean ready;

    private final int dotRes;

    Embers(Context c, int dotRes) {
        super(c);
        this.dotRes = dotRes;
        setClickable(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (ready || w <= 0 || h <= 0) return;
        ready = true;
        for (int i = 0; i < 18; i++) {
            View v = new View(getContext());
            v.setBackgroundResource(dotRes);
            int sz = Ui.dp(2) + r.nextInt(Math.max(1, Ui.dp(3)));
            LayoutParams lp = new LayoutParams(sz, sz);
            lp.leftMargin = r.nextInt(w);
            addView(v, lp);
            v.setAlpha(0.25f + r.nextFloat() * 0.4f);
            rise(v, true);
        }
    }

    private void rise(final View v, boolean first) {
        final int h = getHeight();
        float from = first ? r.nextFloat() * h : h;
        v.setTranslationY(from);
        long dur = (long) (6000 + r.nextInt(8000) * (from / Math.max(1, h) + 0.2f));
        v.animate().translationY(-20f).setDuration(dur).setInterpolator(new LinearInterpolator())
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (getWidth() <= 0) return;
                        ((LayoutParams) v.getLayoutParams()).leftMargin = r.nextInt(getWidth());
                        v.requestLayout();
                        rise(v, false);
                    }
                }).start();
    }
}
