package com.xzrex.c;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Locale;

/** Header seragam semua halaman: judul di kiri, "By XzrexXez" di bawahnya, dan chip ID di kanan. */
final class PageHeader {
    private static final ArrayList<WeakReference<TextView>> TIERS = new ArrayList<>();

    private PageHeader() {
    }

    private static void styleTier(TextView t, String plan) {
        boolean free = "FREE".equals(plan);
        t.setText(plan);
        t.setTextColor(free ? 0xFFE8B55A : 0xFF4CD964);
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(free ? 0xFF2A2018 : 0xFF14281B);
        tg.setCornerRadius(Ui.dp(14));
        t.setBackground(tg);
    }

    /** Perbarui label plan di semua header setelah data Firebase diterima. */
    static void applyPlan(Context c) {
        String plan = Fb.plan(c);
        for (int i = TIERS.size() - 1; i >= 0; i--) {
            TextView t = TIERS.get(i).get();
            if (t == null) TIERS.remove(i);
            else styleTier(t, plan);
        }
    }

    /** Warna aksen pilihan pengguna (default merah Xzrex). */
    static int accent(Context c) {
        return c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getInt("accent", 0xFFE8281C);
    }

    private static int dark(int col, float f) {
        int r = Math.round(((col >> 16) & 0xFF) * f), g = Math.round(((col >> 8) & 0xFF) * f), b = Math.round((col & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static View build(Context c, String title) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(Ui.text(c, title, 28, 0xFFFFFFFF, true));
        TextView sub = Ui.text(c, "By XzrexXez", 14, 0xFF8A8A8A, false);
        l.addView(sub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 2, 4, 0, 0));
        row.addView(l, Ui.lp(0, Ui.WRAP, 1));

        TextView tier = Ui.text(c, "FREE", 11, 0xFFE8B55A, true);
        tier.setPadding(Ui.dp(10), Ui.dp(5), Ui.dp(10), Ui.dp(5));
        styleTier(tier, Fb.plan(c));
        TIERS.add(new WeakReference<>(tier));
        TextView chip = Ui.text(c, "ID " + Fb.shortId(c), 13, XzTheme.c(0xFFFFFFFF), true);
        chip.setTextColor(0xFFFFFFFF);
        chip.setPadding(Ui.dp(14), Ui.dp(8), Ui.dp(14), Ui.dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(dark(accent(c), 0.4f));
        g.setCornerRadius(Ui.dp(20));
        chip.setBackground(g);
        row.addView(chip, Ui.lp(Ui.WRAP, Ui.WRAP));
        return row;
    }

    /** TextView judul di dalam header hasil build(). */
    static TextView title(View header) {
        return (TextView) ((LinearLayout) ((LinearLayout) header).getChildAt(0)).getChildAt(0);
    }

    /** Halaman kosong dengan header (dipakai Profile). */
    static android.widget.ScrollView page(final android.app.Activity a, String title) {
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pl = Ui.dp(20), pt = Ui.dp(8), pr = Ui.dp(20), pb = Ui.dp(100);
        root.setPadding(pl, pt, pr, pb);
        sv.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            root.setPadding(pl + sf[0], pt, pr + sf[2], pb + sf[3]);
            return ins;
        });
        sv.addView(root, new android.view.ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));
        return sv;
    }
}
