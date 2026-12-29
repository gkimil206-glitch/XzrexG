package com.xzrex.c;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Latar kartu bersudut potong (chamfer) dengan gradasi merah gelap dan garis tepi tipis. */
final class CutBg extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float cut;

    CutBg(float cutPx) {
        cut = cutPx;
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(1));
        line.setColor(XzTheme.c(0xFF6A1712));
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float l = b.left + 1, t = b.top + 1, r = b.right - 1, bt = b.bottom - 1;
        path.reset();
        path.moveTo(l + cut, t);
        path.lineTo(r - cut, t);
        path.lineTo(r, t + cut);
        path.lineTo(r, bt - cut);
        path.lineTo(r - cut, bt);
        path.lineTo(l + cut, bt);
        path.lineTo(l, bt - cut);
        path.lineTo(l, t + cut);
        path.close();
        fill.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, XzTheme.c(0xFF8E1710), XzTheme.c(0xFF3A0807), Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        c.drawPath(path, fill);
        c.drawPath(path, line);
    }

    @Override
    public void setAlpha(int a) {
        fill.setAlpha(a);
        line.setAlpha(a);
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        fill.setColorFilter(cf);
        line.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
