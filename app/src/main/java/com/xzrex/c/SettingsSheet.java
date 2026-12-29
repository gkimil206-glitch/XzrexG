package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Panel pengaturan per game (merah Xzrex): profil performa dan aksi otomatis saat Launch. */
final class SettingsSheet {
    private static final int RED = XzTheme.c(0xFFFF3A1C);
    static final String[] PROFILES = {"Default", "Balanced", "Performance", "Battery"};
    private static final String[] DESC = {
            "Pengaturan standar. Floating Panel aktif, tanpa aksi tambahan.",
            "Membersihkan RAM sebelum game dibuka agar lebih lega.",
            "Panel, monitor FPS, Do Not Disturb, dan bersih RAM semuanya aktif.",
            "Tanpa Floating Panel dan tanpa aksi tambahan untuk hemat baterai."};
    // urutan: floating, monitor, dnd, ram
    private static final boolean[][] PRESET = {
            {true, false, false, false},
            {true, false, false, true},
            {true, true, true, true},
            {false, false, false, false}};
    private static final String[] KEYS = {"float", "mon", "dnd", "ram"};

    private final Activity a;
    private final Game g;
    private final Runnable onChange;
    private TextView status, presetDesc;
    private final TextView[] pb = new TextView[4];
    private final PillSwitch[] sw = new PillSwitch[4];

    private SettingsSheet(Activity a, Game g, Runnable onChange) {
        this.a = a;
        this.g = g;
        this.onChange = onChange;
    }

    static void show(Activity a, Game g, Runnable onChange) {
        new SettingsSheet(a, g, onChange).build();
    }

    static String key(Game g, String k) {
        return k + "_" + g.pkg;
    }

    static int profile(Game g) {
        String p = GameStore.getStr(key(g, "profile"), "Default");
        for (int i = 0; i < PROFILES.length; i++) if (PROFILES[i].equals(p)) return i;
        return -1;
    }

    static String label(Game g) {
        return "Default settings";
    }

    /** Aksi otomatis saat Launch ditentukan oleh mode Booster yang dipilih. */
    static boolean opt(Game g, int i) {
        return Booster.opt(i);
    }

    private View sectionTitle(String t) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(a);
        bar.setBackgroundColor(RED);
        row.addView(bar, Ui.lpm(Ui.dp(3), Ui.dp(14), 0, 0, 0, 8, 0));
        TextView tv = Ui.text(a, t, 13, 0xFFB0A59E, true);
        tv.setLetterSpacing(0.12f);
        row.addView(tv);
        return row;
    }

    private View switchCard(String title, String desc, PillSwitch s) {
        LinearLayout c = new LinearLayout(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackgroundResource(R.drawable.bx_ff1c1917_14_ff3a3330);
        c.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        LinearLayout t = new LinearLayout(a);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(a, title, 17, 0xFFFFFFFF, true));
        t.addView(Ui.text(a, desc, 13, 0xFF9A9088, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        c.addView(t, Ui.lpm(0, Ui.WRAP, 1, 0, 0, 12, 0));
        c.addView(s, Ui.lp(Ui.dp(42), Ui.dp(24)));
        return c;
    }

    private void refresh() {
        if (onChange != null) onChange.run();
    }

    private void build() {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView sc = new ScrollView(a);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bx_ff141211_22_ff2a2222);
        box.setPadding(Ui.dp(14), Ui.dp(14), Ui.dp(14), Ui.dp(18));
        sc.addView(box, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        d.setContentView(sc);

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.icon(a, g, 36), Ui.lp(Ui.dp(36), Ui.dp(36)));
        LinearLayout ht = new LinearLayout(a);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.addView(Ui.text(a, "SETTINGS - " + g.name, 12, 0xFF9A9088, false));
        ht.addView(Ui.text(a, "Game Profile", 20, 0xFFFFFFFF, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
        head.addView(ht, Ui.lpm(0, Ui.WRAP, 1, 12, 0, 8, 0));
        FrameLayout close = new FrameLayout(a);
        close.setBackgroundResource(R.drawable.bg_close_para);
        close.addView(new Glyph(a, Glyph.CLOSE, 0xFFFFFFFF), new FrameLayout.LayoutParams(Ui.dp(14), Ui.dp(14), Gravity.CENTER));
        close.setOnClickListener(v -> d.dismiss());
        head.addView(close, Ui.lp(Ui.dp(34), Ui.dp(32)));
        box.addView(head, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 16));

        refresh();
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        int screenW = a.getResources().getDisplayMetrics().widthPixels;
        final int panelW = Math.min(Math.round(screenW * 0.46f), Ui.dp(460));
        w.setLayout(panelW, WindowManager.LayoutParams.MATCH_PARENT);
        w.setGravity(Gravity.END | Gravity.TOP);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.dimAmount = 0.6f;
        w.setAttributes(lp);
        Ui.prepDialog(a, d);
        d.show();
        box.setTranslationX(panelW);
        box.animate().translationX(0f).setDuration(280)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
    }

    /** Cocokkan kombinasi saklar dengan profil; jika tidak ada yang cocok, tetap Default. */
    private String matchProfile() {
        for (int p = 0; p < PRESET.length; p++) {
            boolean same = true;
            for (int i = 0; i < 4; i++) if (opt(g, i) != PRESET[p][i]) same = false;
            if (same) return PROFILES[p];
        }
        return "Custom";
    }
}
