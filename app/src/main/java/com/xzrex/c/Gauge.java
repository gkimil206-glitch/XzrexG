package com.xzrex.c;

import android.content.Context;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

/** Gauge setengah lingkaran 270 derajat dari dua ProgressBar bergambar ring XML. */
final class Gauge extends FrameLayout {
    private final ProgressBar fg;

    Gauge(Context c, int fgRes) {
        super(c);
        ProgressBar bg = ring(c, R.drawable.ring_bg);
        bg.setProgress(7500);
        fg = ring(c, fgRes);
        addView(bg, new LayoutParams(Ui.MATCH, Ui.MATCH));
        addView(fg, new LayoutParams(Ui.MATCH, Ui.MATCH));
    }

    private ProgressBar ring(Context c, int res) {
        ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        p.setIndeterminate(false);
        p.setMax(10000);
        p.setProgressDrawable(c.getResources().getDrawable(res, c.getTheme()));
        p.setRotation(135f);
        return p;
    }

    void set(float f) {
        fg.setProgress((int) (Math.max(0f, Math.min(1f, f)) * 7500));
    }
}
