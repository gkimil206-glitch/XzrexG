package com.xzrex.c;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Baterai bersegmen hijau: 12 View bergambar jajar genjang XML. */
final class SegBattery extends LinearLayout {
    private final View[] segs = new View[12];

    SegBattery(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        for (int i = 0; i < segs.length; i++) {
            View v = new View(c);
            v.setBackgroundResource(R.drawable.segb_off);
            addView(v, new LayoutParams(0, Ui.MATCH, 1));
            segs[i] = v;
        }
    }

    void setLevel(int level) {
        int on = Math.max(1, Math.round(level / 100f * segs.length));
        for (int i = 0; i < segs.length; i++) {
            segs[i].setBackgroundResource(i < on ? R.drawable.segb_on : R.drawable.segb_off);
        }
    }
}
