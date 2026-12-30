package com.xzrex.c;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.SeekBar;

/** Seekbar bergaya Xzrex: batang tebal berisi warna aksen, garis vertikal sebagai pegangan, sisa batang gelap dengan titik di ujung. */
public class XzSeekBar extends SeekBar {
    private static final int FILL = 0xFFFF8F7F, TRACK = 0xFF3A2B27, DOT = 0xFFE8D8D4;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float d;

    public XzSeekBar(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setThumb(null);
        setPadding(Math.round(10 * d), 0, Math.round(10 * d), 0);
    }

    @Override
    protected synchronized void onMeasure(int wms, int hms) {
        setMeasuredDimension(resolveSize(Math.round(200 * d), wms), Math.round(44 * d));
    }

    @Override
    protected synchronized void onDraw(Canvas c) {
        float left = getPaddingLeft();
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float cy = getHeight() / 2f;
        float barH = 28 * d, gap = 6 * d;
        float frac = getMax() > 0 ? getProgress() / (float) getMax() : 0f;
        float x = left + frac * w;

        if (x - gap > left) {
            p.setColor(FILL);
            r.set(left, cy - barH / 2, x - gap, cy + barH / 2);
            c.drawRoundRect(r, barH / 2, barH / 2, p);
        }
        if (x + gap < left + w) {
            p.setColor(TRACK);
            r.set(x + gap, cy - barH / 2, left + w, cy + barH / 2);
            c.drawRoundRect(r, barH / 2, barH / 2, p);
            p.setColor(DOT);
            c.drawCircle(left + w - 12 * d, cy, 2.5f * d, p);
        }
        p.setColor(FILL);
        r.set(x - 1.5f * d, cy - 19 * d, x + 1.5f * d, cy + 19 * d);
        c.drawRoundRect(r, 1.5f * d, 1.5f * d, p);
    }
}
