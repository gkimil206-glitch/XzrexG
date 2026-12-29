package com.xzrex.c;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Skala ukuran (dp dan sp) agar proporsi halaman cocok dengan desain acuan. */
final class Px {
    static final float K = 0.88f;

    private Px() {
    }

    static int dp(float v) {
        return Ui.dp(v * K);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        return Ui.text(c, s, sp * K, color, bold);
    }

    static LinearLayout.LayoutParams lpm(int w, int h, float weight, int l, int t, int r, int b) {
        return Ui.lpm(w, h, weight, Math.round(l * K), Math.round(t * K), Math.round(r * K), Math.round(b * K));
    }
}
