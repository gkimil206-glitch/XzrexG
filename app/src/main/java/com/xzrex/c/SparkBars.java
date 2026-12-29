package com.xzrex.c;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;

/** Grafik ping sederhana: deretan batang View (drawable XML) yang tingginya diubah tiap detik. */
final class SparkBars extends LinearLayout {
    private final View[] bars = new View[24];
    private final int barRes;

    SparkBars(Context c, int barRes) {
        super(c);
        this.barRes = barRes;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.BOTTOM);
        for (int i = 0; i < bars.length; i++) {
            View v = new View(c);
            v.setBackgroundResource(barRes);
            LayoutParams lp = new LayoutParams(0, Ui.dp(2), 1);
            if (i > 0) lp.leftMargin = Ui.dp(1);
            addView(v, lp);
            bars[i] = v;
        }
    }

    void set(ArrayList<Float> d) {
        int h = getHeight() > 0 ? getHeight() : Ui.dp(24);
        int n = bars.length;
        for (int i = 0; i < n; i++) {
            int di = d.size() - n + i;
            LayoutParams lp = (LayoutParams) bars[i].getLayoutParams();
            lp.height = di < 0 ? Ui.dp(2) : Math.max(Ui.dp(2), (int) ((d.get(di) - 12f) / 20f * h));
            bars[i].setBackgroundResource(i == n - 1 ? R.drawable.bg_spark_bar_green : barRes);
            bars[i].setLayoutParams(lp);
        }
    }
}
