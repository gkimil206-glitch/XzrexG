package com.xzrex.c;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

/** Ikon baterai: ProgressBar dengan layer-list XML plus kepala baterai. */
final class BatteryBar extends LinearLayout {
    private final ProgressBar pb;

    BatteryBar(Context c) {
        super(c);
        setGravity(Gravity.CENTER_VERTICAL);
        pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(false);
        pb.setMax(100);
        pb.setProgressDrawable(c.getResources().getDrawable(R.drawable.battery_bar, c.getTheme()));
        addView(pb, new LayoutParams(0, Ui.MATCH, 1));
        View nub = new View(c);
        nub.setBackgroundResource(R.drawable.bg_nub);
        addView(nub, new LayoutParams(Ui.dp(2), Ui.dp(6)));
    }

    void setLevel(int l) {
        pb.setProgress(Math.max(6, Math.min(100, l)));
    }
}
