package com.xzrex.c;

import android.content.Context;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Latar kartu: ikon game memenuhi kartu (blur halus di Android 12+), diberi warna game dan gradien gelap XML. */
final class BlurBg extends FrameLayout {
    @Override
    protected void onMeasure(int w, int h) {
        int mw = MeasureSpec.getMode(w) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(w) : 0;
        int mh = MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : 0;
        if (mw == 0 || mh == 0) {
            setMeasuredDimension(mw, mh);
            return;
        }
        super.onMeasure(w, h);
    }

    BlurBg(Context c, Drawable icon, int fallback) {
        this(c, icon, fallback, true);
    }

    BlurBg(Context c, Drawable icon, int fallback, float zoom, float blur, float alpha) {
        this(c, icon, fallback, false);
    }

    private static int mix(int c, int to, float t) {
        int r = Math.round(((c >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = Math.round(((c >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = Math.round((c & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private BlurBg(Context c, Drawable icon, int color, boolean shadeH) {
        super(c);
        int base = (color & 0x00FFFFFF) == 0 ? XzTheme.c(0xFF8E1710) : color;
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{mix(base, 0xFF000000, 0.35f), mix(base, 0xFF000000, 0.8f), 0xFF0E0808}));
        if (icon != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(icon);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (Build.VERSION.SDK_INT >= 31) {
                iv.setScaleX(1.9f);
                iv.setScaleY(1.9f);
                iv.setRenderEffect(RenderEffect.createBlurEffect(22f, 22f, Shader.TileMode.CLAMP));
                iv.setAlpha(0.85f);
            } else {
                iv.setScaleX(1.5f);
                iv.setScaleY(1.5f);
                iv.setAlpha(0.45f);
            }
            addView(iv, new LayoutParams(Ui.MATCH, Ui.MATCH));
        }
        View tintV = new View(c);
        tintV.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x99000000, 0x33000000, 0x00000000}));
        addView(tintV, new LayoutParams(Ui.MATCH, Ui.MATCH));
        if (shadeH) {
            View shade = new View(c);
            shade.setBackgroundResource(R.drawable.shade_h);
            addView(shade, new LayoutParams(Ui.MATCH, Ui.MATCH));
        }
    }
}
