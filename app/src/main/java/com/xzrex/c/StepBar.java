package com.xzrex.c;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Seekbar bertahap yang bulat: garis dengan ujung bulat, titik bulat di tiap tingkat, dan thumb bulat. Tanpa SeekBar bawaan. */
final class StepBar extends View {
    interface Listener {
        void onStep(int index);
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final int max;
    private final int accent;
    private int step;
    private Listener listener;

    StepBar(Context c, int steps, int initial, int accent) {
        super(c);
        this.dp = c.getResources().getDisplayMetrics().density;
        this.max = Math.max(1, steps - 1);
        this.accent = accent;
        this.step = Math.max(0, Math.min(max, initial));
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    void setListener(Listener l) {
        listener = l;
    }

    int getStep() {
        return step;
    }

    void setStep(int s) {
        step = Math.max(0, Math.min(max, s));
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(resolveSize(Math.round(200 * dp), w), Math.round(44 * dp));
    }

    private float pad() {
        return 16 * dp;
    }

    private float xAt(int i) {
        float span = getWidth() - 2 * pad();
        return pad() + span * i / max;
    }

    @Override
    protected void onDraw(Canvas cv) {
        float cy = getHeight() / 2f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6 * dp);
        p.setColor(0x55FFFFFF);
        cv.drawLine(xAt(0), cy, xAt(max), cy, p);
        p.setColor(accent);
        cv.drawLine(xAt(0), cy, xAt(step), cy, p);
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i <= max; i++) {
            p.setColor(i <= step ? 0xFFFFFFFF : 0x99FFFFFF);
            cv.drawCircle(xAt(i), cy, 3.5f * dp, p);
        }
        p.setColor(accent);
        cv.drawCircle(xAt(step), cy, 12 * dp, p);
        p.setColor(0xFFFFFFFF);
        cv.drawCircle(xAt(step), cy, 4.5f * dp, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                move(e.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                move(e.getX());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void move(float x) {
        float span = getWidth() - 2 * pad();
        if (span <= 0) return;
        int i = Math.round((x - pad()) / span * max);
        i = Math.max(0, Math.min(max, i));
        if (i != step) {
            step = i;
            invalidate();
            if (listener != null) listener.onStep(i);
        }
    }
}
