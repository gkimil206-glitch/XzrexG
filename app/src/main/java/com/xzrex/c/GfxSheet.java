package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Panel pengaturan grafis per game: renderer ANGLE, preset tekstur, dan fine tuning. */
final class GfxSheet {
    private static final int RED = XzTheme.c(0xFFFF3A1C);
    private static final String[] PRESETS = {"Original", "Pixel", "Retro", "Lite"};
    private static final String[] DESC = {
            "Tekstur persis seperti bawaan game.",
            "Crisp, blocky retro textures.",
            "Soft, low-resolution retro look.",
            "Lighter textures for better performance."};

    private final Activity a;
    private final Game g;
    private TextView status;
    private TextView presetDesc;
    private PillSwitch angleSw, sharpSw;
    private final TextView[] pb = new TextView[4];

    private GfxSheet(Activity a, Game g) {
        this.a = a;
        this.g = g;
    }

    static void show(Activity a, Game g) {
        new GfxSheet(a, g).build();
    }

    private String key(String k) {
        return k + "_" + g.pkg;
    }

    private int preset() {
        String p = GameStore.getStr(key("preset"), "Original");
        for (int i = 0; i < PRESETS.length; i++) if (PRESETS[i].equals(p)) return i;
        return 0;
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

    private View switchCard(String title, String desc, PillSwitch sw) {
        LinearLayout c = new LinearLayout(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackgroundResource(R.drawable.bx_ff1c1917_14_ff3a3330);
        c.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        LinearLayout t = new LinearLayout(a);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(a, title, 17, 0xFFFFFFFF, true));
        t.addView(Ui.text(a, desc, 13, 0xFF9A9088, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        c.addView(t, Ui.lpm(0, Ui.WRAP, 1, 0, 0, 12, 0));
        c.addView(sw, Ui.lp(Ui.dp(42), Ui.dp(24)));
        return c;
    }

    private void refresh() {
        boolean angle = GameStore.getBool(key("angle"), false);
        int p = preset();
        status.setText(angle && p != 0 ? "Active - " + PRESETS[p] : "Inactive");
        angleSw.setOn(angle);
        sharpSw.setOn(GameStore.getBool(key("sharp"), false));
        presetDesc.setText(DESC[p]);
        for (int i = 0; i < 4; i++) {
            boolean sel = i == p;
            pb[i].setBackgroundResource(sel ? R.drawable.bx_ffff3a1c_9_ffff3a1c : R.drawable.bx_ff181514_9_ff332e2b);
            pb[i].setTextColor(sel ? 0xFFFFFFFF : 0xFFD8D0C8);
        }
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
        ht.addView(Ui.text(a, "GRAPHICS - " + g.name, 12, 0xFF9A9088, false));
        ht.addView(Ui.text(a, "Texture Filtering", 20, 0xFFFFFFFF, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
        status = Ui.text(a, "", 13, RED, true);
        ht.addView(status, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
        head.addView(ht, Ui.lpm(0, Ui.WRAP, 1, 12, 0, 8, 0));
        FrameLayout close = new FrameLayout(a);
        close.setBackgroundResource(R.drawable.bg_close_para);
        close.addView(new Glyph(a, Glyph.CLOSE, 0xFFFFFFFF), new FrameLayout.LayoutParams(Ui.dp(14), Ui.dp(14), Gravity.CENTER));
        close.setOnClickListener(v -> d.dismiss());
        head.addView(close, Ui.lp(Ui.dp(34), Ui.dp(32)));
        box.addView(head, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 14));

        angleSw = new PillSwitch(a);
        box.addView(switchCard("ANGLE renderer",
                "Runs this game on ANGLE (OpenGL ES over Vulkan). Required for texture filtering.", angleSw),
                Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 18));
        angleSw.setOnClickListener(v -> {
            boolean now = !GameStore.getBool(key("angle"), false);
            GameStore.putBool(key("angle"), now);
            String err = GameStore.applyAngle(a);
            if (err != null) {
                Notice.show(a, "Butuh izin sistem. Jalankan lewat adb: " + err, 3500);
            } else {
                Notice.show(a, now ? "ANGLE aktif untuk " + g.name : "ANGLE dimatikan");
            }
            refresh();
        });

        box.addView(sectionTitle("QUICK PRESETS"), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 0, 10));
        LinearLayout pr = new LinearLayout(a);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView b = Ui.text(a, PRESETS[i], 14, 0xFFD8D0C8, true);
            b.setGravity(Gravity.CENTER);
            b.setOnClickListener(v -> {
                GameStore.putStr(key("preset"), PRESETS[k]);
                refresh();
            });
            pb[i] = b;
            pr.addView(b, Ui.lpm(0, Ui.dp(34), 1, i == 0 ? 0 : 5, 0, i == 3 ? 0 : 5, 0));
        }
        box.addView(pr, Ui.lp(Ui.MATCH, Ui.WRAP));
        presetDesc = Ui.text(a, "", 14, 0xFF9A9088, false);
        box.addView(presetDesc, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 10, 0, 18));

        box.addView(sectionTitle("FINE TUNING"), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 0, 10));
        sharpSw = new PillSwitch(a);
        box.addView(switchCard("Sharp pixels",
                "Textures are not smoothed, giving a blocky look up close.", sharpSw), Ui.lp(Ui.MATCH, Ui.WRAP));
        sharpSw.setOnClickListener(v -> {
            GameStore.putBool(key("sharp"), !GameStore.getBool(key("sharp"), false));
            refresh();
        });

        refresh();
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        int screenW = a.getResources().getDisplayMetrics().widthPixels;
        final int panelW = Math.min(Math.round(screenW * 0.46f), Ui.dp(460));
        w.setLayout(panelW, WindowManager.LayoutParams.MATCH_PARENT);
        w.setGravity(Gravity.END | Gravity.TOP);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.dimAmount = 0.5f;
        w.setAttributes(lp);
        Ui.prepDialog(a, d);
        d.show();
        box.setTranslationX(panelW);
        box.animate().translationX(0f).setDuration(260).start();
    }
}
