package com.xzrex.c;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Saklar segi enam yang digambar langsung lewat Canvas (tanpa drawable XML).
 * Ukuran dasar 50 x 27 dp; warna mengikuti tema aksen lewat XzTheme.
 */
class PillSwitch extends View {
    private static final float VW = 50f, VH = 27f;
    private static final int OFF_TRACK = 0xFF3A3532, OFF_THUMB = 0xFF8B7872;
    private static final int ON_TRACK = 0xFFE8281C, ON_THUMB = 0xFF3A0A08;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final ArgbEvaluator ev = new ArgbEvaluator();
    private boolean on;
    private float pos;
    private ValueAnimator anim;

    PillSwitch(Context c) {
        super(c);
        paint.setStyle(Paint.Style.FILL);
        setClickable(false);
    }

    boolean isOn() {
        return on;
    }

    void setOn(boolean value) {
        if (on == value && anim == null) {
            pos = value ? 1f : 0f;
            invalidate();
            return;
        }
        on = value;
        if (anim != null) anim.cancel();
        if (!isAttachedToWindow() || getWidth() == 0) {
            pos = value ? 1f : 0f;
            invalidate();
            return;
        }
        anim = ValueAnimator.ofFloat(pos, value ? 1f : 0f);
        anim.setDuration(160);
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(a -> {
            pos = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        float d = getResources().getDisplayMetrics().density;
        setMeasuredDimension(resolveSize(Math.round(VW * d), wSpec), resolveSize(Math.round(VH * d), hSpec));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
        pos = on ? 1f : 0f;
    }

    private void hex(float l, float t, float r, float b, float cut, float sx, float sy) {
        path.reset();
        path.moveTo((l + cut) * sx, t * sy);
        path.lineTo((r - cut) * sx, t * sy);
        path.lineTo(r * sx, (t + cut) * sy);
        path.lineTo(r * sx, (b - cut) * sy);
        path.lineTo((r - cut) * sx, b * sy);
        path.lineTo((l + cut) * sx, b * sy);
        path.lineTo(l * sx, (b - cut) * sy);
        path.lineTo(l * sx, (t + cut) * sy);
        path.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float sx = getWidth() / VW, sy = getHeight() / VH;
        int onTrack = XzTheme.c(ON_TRACK), onThumb = XzTheme.c(ON_THUMB);
        paint.setColor((Integer) ev.evaluate(pos, OFF_TRACK, onTrack));
        hex(0f, 0f, VW, VH, 6.5f, sx, sy);
        canvas.drawPath(path, paint);
        float tw = 23.2f, off = 3.2f;
        float left = off + (VW - 2 * off - tw) * pos;
        paint.setColor((Integer) ev.evaluate(pos, OFF_THUMB, onThumb));
        hex(left, 3.2f, left + tw, 23.8f, 4.6f, sx, sy);
        canvas.drawPath(path, paint);
    }
}
