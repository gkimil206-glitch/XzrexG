package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Dialog "Low Energy" (bottom sheet) saat energi kurang untuk membuka Space / Direct Open. */
final class LowEnergySheet {
    static final int AD_REWARD = 40;

    private LowEnergySheet() {
    }

    private static GradientDrawable box(int fill, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(Ui.dp(r));
        return g;
    }

    private static TextView button(Activity a, String label, int fill, int color) {
        TextView t = Ui.text(a, label, 18, color, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(fill, 28));
        return t;
    }

    private static String t(Activity a, String en, String id) {
        boolean ind = "id".equals(a.getSharedPreferences("xzrex_cfg", android.content.Context.MODE_PRIVATE).getString("lang", "id"));
        return ind ? id : en;
    }

    static void show(final Activity a, final int need) {
        final int acc = PageHeader.accent(a) | 0xFF000000;
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0F0D0D);
        float r = Ui.dp(28);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        c.setBackground(bg);
        c.setPadding(Ui.dp(22), Ui.dp(10), Ui.dp(22), Ui.dp(26));

        View grip = new View(a);
        grip.setBackground(box(0x66FFFFFF, 3));
        c.addView(grip, Ui.lpm(Ui.dp(40), Ui.dp(5), 0, 0, 0, 0, 22));

        FrameLayout ib = new FrameLayout(a);
        ib.setBackground(box((acc & 0xFFFFFF) | 0x33000000, 26));
        ib.addView(new Glyph(a, Glyph.BOLT, acc), new FrameLayout.LayoutParams(Ui.dp(44), Ui.dp(44), Gravity.CENTER));
        c.addView(ib, Ui.lpm(Ui.dp(88), Ui.dp(88), 0, 0, 0, 0, 18));

        c.addView(Ui.text(a, t(a, "Low Energy", "Energi Rendah"), 28, 0xFFFFFFFF, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 0, 14));
        TextView msg = Ui.text(a, t(a, "You need at least " + need + " Energy to open Space. Watch an ad to get ", "Butuh minimal " + need + " Energi untuk membuka Space. Tonton iklan untuk dapat ")
                + AD_REWARD + t(a, " Energy instantly!", " Energi langsung!"), 16, 0xFFE6DADA, false);
        msg.setGravity(Gravity.CENTER);
        c.addView(msg, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 22));

        TextView watch = button(a, t(a, "Watch Ad (+", "Tonton Iklan (+") + AD_REWARD + t(a, " Energy)", " Energi)"), acc, 0xFFFFFFFF);
        watch.setOnClickListener(v -> {
            d.dismiss();
            Ads.showRewarded(a, () -> {
                GameStore.addEnergy(AD_REWARD);
                Notice.show(a, "+" + AD_REWARD + t(a, " Energy", " Energi"));
            });
        });
        c.addView(watch, Ui.lp(Ui.MATCH, Ui.dp(56)));
        TextView note = Ui.text(a, t(a, "Only if the ad is shown", "Hanya jika iklan tampil"), 13, 0xFFB3A7A2, false);
        c.addView(note, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 12, 0, 12));

        TextView buy = button(a, t(a, "Buy Premium (Optional)", "Beli Premium (Opsional)"), (acc & 0xFFFFFF) | 0x33000000, acc);
        buy.setOnClickListener(v -> {
            d.dismiss();
            try {
                a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(Fb.contactUrl(a))));
            } catch (RuntimeException e) {
                Notice.show(a, t(a, "Cannot open the catalog", "Tidak bisa membuka katalog"));
            }
        });
        c.addView(buy, Ui.lpm(Ui.MATCH, Ui.dp(56), 0, 0, 0, 0, 10));

        TextView later = button(a, t(a, "Maybe Later", "Nanti Saja"), XzTheme.c(0xFF1F1A19), 0xFFE6DADA);
        later.setOnClickListener(v -> d.dismiss());
        c.addView(later, Ui.lp(Ui.MATCH, Ui.dp(56)));

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(c, new ViewGroup.LayoutParams(-1, -2));
        final SwipeSheet ss = new SwipeSheet(a, sv, ViewGroup.LayoutParams.WRAP_CONTENT, d);
        d.setContentView(ss);
        d.setOnKeyListener((dd, key, ev) -> {
            if (key == android.view.KeyEvent.KEYCODE_BACK && ev.getAction() == android.view.KeyEvent.ACTION_UP) {
                ss.close();
                return true;
            }
            return false;
        });
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setLayout(Math.min(a.getResources().getDisplayMetrics().widthPixels, Ui.dp(520)), ViewGroup.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            w.setWindowAnimations(0);
        }
        d.show();
    }
}
