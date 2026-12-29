package com.xzrex.c;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Halaman Settings bergaya Game Labs (port UI dari Xzrex-Core): Crosshair, Touch, Display, dan Feature. */
final class GameLabsPage {
    static final int REQ_IMG = 7101, REQ_VPN = 7102;
    private static final int RED = XzTheme.c(0xFFFF3B30);
    private static final int[] COLORS = {0xFF22C55E, 0xFFFFFFFF, XzTheme.c(0xFFFF0000), XzTheme.c(0xFFFF6A1A), 0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF};
    private static final String[][] DNS = {
            {"Google", "8.8.8.8", "8.8.4.4"},
            {"Cloudflare", "1.1.1.1", "1.0.0.1"},
            {"OpenDNS", "208.67.222.222", "208.67.220.220"},
            {"Quad9", "9.9.9.9", "149.112.112.112"},
            {"AdGuard", "94.140.14.14", "94.140.15.15"},
            {"CleanBrowsing", "185.228.168.9", "185.228.169.9"},
            {"Control D", "76.76.2.0", "76.76.10.0"},
            {"Verisign", "64.6.64.6", "64.6.65.6"}};

    private static GameLabsPage cur;
    private static View island;

    private final Activity a;
    private final SharedPreferences sp;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final float d;
    private ScrollView scroll;
    private LinearLayout holder;
    private final TextView[] pills = new TextView[3];
    private int tab;
    private boolean tuneOpen, dnsListOpen;
    private TextView xyText, sizeText, alphaText;
    private Preview preview;

    private GameLabsPage(Activity a) {
        this.a = a;
        this.sp = a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        this.d = a.getResources().getDisplayMetrics().density;
    }

    static View build(Activity a) {
        cur = new GameLabsPage(a);
        return cur.make();
    }

    static void onResult(int req, int res, Intent data) {
        if (cur != null) cur.result(req, res, data);
    }

    // ------------------------------------------------------------------ kerangka

    private View make() {
        scroll = new ScrollView(a);
        scroll.setBackground(Ui.res(a, R.drawable.bg_lobby));
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pl = Ui.dp(20), pt = Ui.dp(20), pr = Ui.dp(20), pb = Ui.dp(100);
        root.setPadding(pl, pt, pr, pb);
        scroll.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            root.setPadding(pl + sf[0], pt + sf[1], pr + sf[2], pb + sf[3]);
            return ins;
        });
        scroll.addView(root, new ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));

        root.addView(PageHeader.build(a, "Settings"), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 18));
        LinearLayout pillRow = new LinearLayout(a);
        pillRow.setGravity(Gravity.CENTER_VERTICAL);
        String[] labels = {"All", "Visual", "Config"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = Ui.text(a, labels[i], 14, 0xFFD8D0C8, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(18), Ui.dp(9), Ui.dp(18), Ui.dp(9));
            t.setOnClickListener(v -> {
                tab = idx;
                render();
            });
            pills[i] = t;
            pillRow.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 8, 0));
        }
        root.addView(pillRow, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 16));

        holder = new LinearLayout(a);
        holder.setOrientation(LinearLayout.VERTICAL);
        root.addView(holder, Ui.lp(Ui.MATCH, Ui.WRAP));
        if (sp.getBoolean("dyn_island", false)) showIsland();
        render();
        return scroll;
    }

    private void render() {
        final int y = scroll.getScrollY();
        for (int i = 0; i < 3; i++) {
            boolean sel = i == tab;
            pills[i].setBackgroundResource(sel ? R.drawable.bx_ffff3a1c_9_ffff3a1c : R.drawable.bx_ff181514_9_ff332e2b);
            pills[i].setTextColor(sel ? 0xFFFFFFFF : 0xFFD8D0C8);
        }
        holder.removeAllViews();
        boolean visual = tab == 0 || tab == 1;
        boolean config = tab == 0 || tab == 2;

        if (visual) {
            section("Visual Settings");
            add(crosshairCard());
            add(filterCard());
        }
        section("Touch Settings");
        if (visual) {
            add(magicCard());
            add(macroCard());
            add(sensCard());
        }
        boolean lv1 = ActivationCenter.level(a) >= 1;
        if (config && lv1) add(hwCard());
        if (config) {
            section("Display Settings");
            add(refreshCard());
            if (lv1) {
                add(presetCard());
                add(tuneCard());
            }
        }
        section("Feature Settings");
        if (visual && VoiceChanger.available()) add(voiceCard());
        if (visual) add(toggleCard("Session Monitor", "Pemantauan performa perangkat saat bermain", "monitor_on_launch", false, R.drawable.art_monitor));
        if (config) {
            add(autoCard());
            add(dnsCard());
            add(islandCard());
            add(ramCard());
        }
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void add(View v) {
        holder.addView(v, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 10));
    }

    private void section(String title) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(a);
        bar.setBackgroundColor(RED);
        row.addView(bar, Ui.lp(Ui.dp(3), Ui.dp(16)));
        row.addView(Ui.text(a, title, 15, 0xFFBBBBBB, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 8, 0, 0, 0));
        holder.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 4, 6, 0, 10));
    }

    // ------------------------------------------------------------------ komponen dasar

    private GradientDrawable round(int fill, float rDp, int stroke, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(rDp * d);
        g.setColor(fill);
        if (strokeDp > 0) g.setStroke(Math.max(1, Math.round(strokeDp * d)), stroke);
        return g;
    }

    private LinearLayout card(String title, String desc, int art, View right) {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.res(a, R.drawable.bx_ff1c1917_14_ff3a3330));
        root.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Drawable artD = Ui.res(a, art);
        if (artD != null) {
            artD = artD.mutate();
            artD.setAlpha(40);
            top.setBackground(artD);
        }
        LinearLayout t = new LinearLayout(a);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(a, title, 17, 0xFFFFFFFF, true));
        t.addView(Ui.text(a, desc, 13, 0xFF9A9088, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        top.addView(t, Ui.lpm(0, Ui.WRAP, 1, 0, 0, 12, 0));
        if (right != null) top.addView(right);
        root.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));
        return root;
    }

    private interface OnToggle {
        void on(boolean v);
    }

    private PillSwitch sw(boolean initial, final OnToggle cb) {
        final PillSwitch s = new PillSwitch(a);
        s.setOn(initial);
        final boolean[] st = {initial};
        s.setOnClickListener(v -> {
            st[0] = !st[0];
            s.setOn(st[0]);
            cb.on(st[0]);
        });
        s.setLayoutParams(Ui.lp(Ui.dp(42), Ui.dp(24)));
        return s;
    }

    private TextView btn(String text, boolean filled, View.OnClickListener l) {
        TextView t = Ui.text(a, text, 13, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
        t.setBackground(filled ? round(RED, 20, 0, 0) : round(0x00000000, 20, XzTheme.c(0xFF4A423E), 1));
        t.setOnClickListener(l);
        return t;
    }

    private TextView badge(String text) {
        TextView t = Ui.text(a, text, 11, 0xFFBDB4AC, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setPadding(Ui.dp(10), Ui.dp(4), Ui.dp(10), Ui.dp(4));
        t.setBackground(round(0xFF262120, 10, 0, 0));
        return t;
    }

    private EditText edit(String val, String hint, boolean number) {
        EditText e = new EditText(a);
        e.setText(val);
        e.setHint(hint);
        e.setSingleLine();
        e.setTextColor(0xFFFFFFFF);
        e.setHintTextColor(0xFF777777);
        e.setTextSize(14);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setBackground(round(0xFF111111, 12, XzTheme.c(0xFF3A3330), 1));
        e.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        return e;
    }

    private void toast(String s) {
        Notice.show(a, s, 2500);
    }

    private View toggleCard(String title, String desc, final String key, boolean def, int art) {
        return card(title, desc, art, sw(sp.getBoolean(key, def), v -> sp.edit().putBoolean(key, v).apply()));
    }

    // ------------------------------------------------------------------ shell & sistem

    private void shell(final String cmd, final Runnable ok, final Runnable fail) {
        // Perintah shell tetap butuh Shizuku/ADB/Root, izin biasa saja tidak cukup
        if (!Sh.ready1()) {
            ActivationCenter.show(a);
            if (fail != null) fail.run();
            return;
        }
        new Thread(() -> {
            final boolean res = Sh.run(cmd) == 0;
            a.runOnUiThread(() -> {
                if (res) {
                    if (ok != null) ok.run();
                } else {
                    toast("Perintah gagal. Pastikan Shizuku berjalan dan izin diberikan (Level 2)");
                    if (fail != null) fail.run();
                }
            });
        }).start();
    }

    private boolean setSys(String key, boolean on) {
        return setSysInt(key, on ? 1 : 0);
    }

    private boolean setSysInt(String key, int val) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(a)) {
            toast("Izinkan 'Ubah setelan sistem' untuk Xzrex");
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + a.getPackageName())));
            } catch (RuntimeException ignored) {
            }
            return false;
        }
        try {
            Settings.System.putInt(a.getContentResolver(), key, val);
            return true;
        } catch (RuntimeException e) {
            toast("Gagal mengubah " + key);
            return false;
        }
    }

    private boolean getSys(String key) {
        return Settings.System.getInt(a.getContentResolver(), key, 0) == 1;
    }

    // ------------------------------------------------------------------ crosshair

    private File imgFile() {
        return new File(a.getFilesDir(), "cross_img.png");
    }

    private View crosshairCard() {
        boolean on = sp.getBoolean("cross_launch", false);
        PillSwitch s = sw(on, v -> {
            sp.edit().putBoolean("cross_launch", v).putBoolean("cross_on", v).apply();
            render();
        });
        LinearLayout c = card("Crosshair", "Titik acuan di layar untuk membidik", R.drawable.art_crosshair, s);
        if (on) c.addView(crosshairPanel(), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        return c;
    }

    private void updateReadouts() {
        if (xyText != null) xyText.setText("X: " + sp.getInt("cross_x", 0) + "\nY: " + sp.getInt("cross_y", 0));
        if (sizeText != null) sizeText.setText("Size\n" + String.format(java.util.Locale.US, "%.1fx", sp.getInt("cross_size", 20) / 10f));
        if (alphaText != null) alphaText.setText("Alpha\n" + sp.getInt("cross_alpha", 100) + "%");
        if (preview != null) preview.invalidate();
    }

    private void moveBy(int dx, int dy) {
        sp.edit().putInt("cross_x", sp.getInt("cross_x", 0) + dx).putInt("cross_y", sp.getInt("cross_y", 0) + dy).apply();
        updateReadouts();
    }

    private void hold(View v, final int dx, final int dy) {
        final Runnable[] rr = new Runnable[1];
        rr[0] = () -> {
            moveBy(dx, dy);
            h.postDelayed(rr[0], 40);
        };
        v.setOnTouchListener((vv, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    moveBy(dx, dy);
                    h.postDelayed(rr[0], 350);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(rr[0]);
                    return true;
                default:
                    return true;
            }
        });
    }

    private View arrow(int glyph) {
        FrameLayout t = new FrameLayout(a);
        t.addView(new Glyph(a, glyph, 0xFFFFFFFF), new FrameLayout.LayoutParams(Ui.dp(22), Ui.dp(22), Gravity.CENTER));
        t.setBackground(round(0xFF161312, 12, XzTheme.c(0xFF3A3330), 1));
        return t;
    }

    private View tile(View content, boolean selected, boolean dashed, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(a);
        GradientDrawable g = round(selected ? XzTheme.c(0xFF3A1512) : XzTheme.c(0xFF1A1716), 14, selected ? RED : XzTheme.c(0xFF3A3330), selected ? 2 : 1);
        if (dashed) g.setStroke(Math.round(1.5f * d), XzTheme.c(0xFF5A504B), 5 * d, 4 * d);
        f.setBackground(g);
        f.addView(content, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        f.setOnClickListener(l);
        return f;
    }

    private View crosshairPanel() {
        LinearLayout panel = new LinearLayout(a);
        panel.setOrientation(LinearLayout.VERTICAL);
        final boolean imgOn = sp.getBoolean("cross_img_on", false) && imgFile().exists();
        final int curStyle = sp.getInt("cross_style", 0);
        final int curColor = sp.getInt("cross_argb", 0) != 0 ? sp.getInt("cross_argb", 0) : XzTheme.c(0xFFFF3B30);

        LinearLayout row = new LinearLayout(a);
        ScrollView ts = new ScrollView(a);
        ts.setVerticalScrollBarEnabled(false);
        LinearLayout tiles = new LinearLayout(a);
        tiles.setOrientation(LinearLayout.VERTICAL);
        ImageGlyph pick = new ImageGlyph(a, false);
        tiles.addView(tile(pick, false, true, v -> {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("image/*");
            try {
                a.startActivityForResult(it, REQ_IMG);
            } catch (RuntimeException e) {
                toast("Galeri tidak tersedia");
            }
        }), Ui.lpm(Ui.dp(52), Ui.dp(52), 0, 0, 0, 0, 8));
        if (imgFile().exists()) {
            tiles.addView(tile(new ImageGlyph(a, true), imgOn, false, v -> {
                sp.edit().putBoolean("cross_img_on", true).apply();
                render();
            }), Ui.lpm(Ui.dp(52), Ui.dp(52), 0, 0, 0, 0, 8));
        }
        int[] styles = {1, 2, 4, 0, 3};
        for (final int st : styles) {
            tiles.addView(tile(new Glyph2(a, st, curColor), !imgOn && curStyle == st, false, v -> {
                sp.edit().putInt("cross_style", st).putBoolean("cross_img_on", false).apply();
                render();
            }), Ui.lpm(Ui.dp(52), Ui.dp(52), 0, 0, 0, 0, 8));
        }
        ts.addView(tiles);
        row.addView(ts, Ui.lp(Ui.dp(58), Ui.dp(210)));

        FrameLayout center = new FrameLayout(a);
        xyText = Ui.text(a, "", 12, 0xFFBDB4AC, false);
        xyText.setTypeface(Typeface.MONOSPACE);
        center.addView(xyText, new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.START));
        FrameLayout pad = new FrameLayout(a);
        pad.setBackground(round(0xFF161312, 80, XzTheme.c(0xFF3A3330), 3));
        TextView deg = Ui.text(a, "360\u00B0", 16, 0xFFFFFFFF, false);
        deg.setGravity(Gravity.CENTER);
        pad.addView(deg, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        pad.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) return true;
            float rx = (e.getX() - v.getWidth() / 2f) / (v.getWidth() / 2f);
            float ry = (e.getY() - v.getHeight() / 2f) / (v.getHeight() / 2f);
            rx = Math.max(-1f, Math.min(1f, rx));
            ry = Math.max(-1f, Math.min(1f, ry));
            sp.edit().putInt("cross_x", Math.round(rx * 300)).putInt("cross_y", Math.round(ry * 300)).apply();
            updateReadouts();
            return true;
        });
        center.addView(pad, new FrameLayout.LayoutParams(Ui.dp(104), Ui.dp(104), Gravity.CENTER));
        View up = arrow(Glyph.UP), dn = arrow(Glyph.DOWN), lf = arrow(Glyph.LEFT), rt = arrow(Glyph.RIGHT);
        hold(up, 0, -4);
        hold(dn, 0, 4);
        hold(lf, -4, 0);
        hold(rt, 4, 0);
        center.addView(up, new FrameLayout.LayoutParams(Ui.dp(46), Ui.dp(40), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        center.addView(dn, new FrameLayout.LayoutParams(Ui.dp(46), Ui.dp(40), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        center.addView(lf, new FrameLayout.LayoutParams(Ui.dp(40), Ui.dp(46), Gravity.START | Gravity.CENTER_VERTICAL));
        center.addView(rt, new FrameLayout.LayoutParams(Ui.dp(40), Ui.dp(46), Gravity.END | Gravity.CENTER_VERTICAL));
        row.addView(center, Ui.lp(0, Ui.dp(210), 1));

        LinearLayout sz = new LinearLayout(a);
        sz.setOrientation(LinearLayout.VERTICAL);
        sz.setGravity(Gravity.CENTER_HORIZONTAL);
        sizeText = Ui.text(a, "", 12, 0xFFBDB4AC, false);
        sizeText.setTypeface(Typeface.MONOSPACE);
        sz.addView(sizeText);
        float p0 = (sp.getInt("cross_size", 20) / 10f - 0.5f) / 5.5f;
        Slider vs = new Slider(a, true, p0, p -> {
            int size = Math.round((0.5f + p * 5.5f) * 10f);
            sp.edit().putInt("cross_size", size).apply();
            updateReadouts();
        });
        sz.addView(vs, Ui.lp(Ui.dp(40), Ui.dp(170)));
        row.addView(sz, Ui.lp(Ui.dp(56), Ui.dp(210)));
        panel.addView(row);

        FrameLayout pr = new FrameLayout(a);
        preview = new Preview(a);
        pr.addView(preview, new FrameLayout.LayoutParams(Ui.dp(120), Ui.dp(120), Gravity.CENTER_HORIZONTAL));
        pr.addView(btn("Reset", false, v -> {
            sp.edit().putInt("cross_x", 0).putInt("cross_y", 0).putInt("cross_size", 20).putInt("cross_alpha", 100)
                    .putInt("cross_style", 0).putBoolean("cross_img_on", false).remove("cross_argb").apply();
            render();
        }), new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.END | Gravity.BOTTOM));
        panel.addView(pr, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 8, 0, 8));

        alphaText = Ui.text(a, "", 12, 0xFFBDB4AC, false);
        alphaText.setTypeface(Typeface.MONOSPACE);
        panel.addView(alphaText);
        panel.addView(new Slider(a, false, sp.getInt("cross_alpha", 100) / 100f, p -> {
            sp.edit().putInt("cross_alpha", Math.round(p * 100)).apply();
            updateReadouts();
        }), Ui.lpm(Ui.MATCH, Ui.dp(36), 0, 0, 4, 0, 8));

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(a);
        TextView plus = Ui.text(a, "+", 22, 0xFFFFFFFF, true);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(round(0xFF1A1716, 14, XzTheme.c(0xFF3A3330), 1));
        plus.setOnClickListener(v -> askColor());
        chips.addView(plus, Ui.lpm(Ui.dp(48), Ui.dp(48), 0, 0, 0, 8, 0));
        int sel = sp.getInt("cross_argb", 0);
        for (final int col : COLORS) {
            View c = new View(a);
            c.setBackground(sel == col ? round(col, 14, 0xFFFFFFFF, 3) : round(col, 14, 0, 0));
            c.setOnClickListener(v -> {
                sp.edit().putInt("cross_argb", col).apply();
                render();
            });
            chips.addView(c, Ui.lpm(Ui.dp(48), Ui.dp(48), 0, 0, 0, 8, 0));
        }
        hs.addView(chips);
        panel.addView(hs);
        updateReadouts();
        return panel;
    }

    private void askColor() {
        final EditText e = edit("#", "#RRGGBB", false);
        new AlertDialog.Builder(a).setTitle("Warna crosshair").setView(e)
                .setPositiveButton("OK", (dlg, w) -> {
                    try {
                        sp.edit().putInt("cross_argb", Color.parseColor(e.getText().toString().trim())).apply();
                        render();
                    } catch (RuntimeException ex) {
                        toast("Kode warna tidak valid");
                    }
                }).setNegativeButton("Batal", null).show();
    }

    private void result(int req, int res, Intent data) {
        if (req == REQ_IMG && res == Activity.RESULT_OK && data != null && data.getData() != null) {
            try {
                Uri uri = data.getData();
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                InputStream i1 = a.getContentResolver().openInputStream(uri);
                BitmapFactory.decodeStream(i1, null, o);
                if (i1 != null) i1.close();
                int ss = 1;
                while (o.outWidth / ss > 512 || o.outHeight / ss > 512) ss *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = ss;
                InputStream i2 = a.getContentResolver().openInputStream(uri);
                Bitmap b = BitmapFactory.decodeStream(i2, null, o2);
                if (i2 != null) i2.close();
                if (b == null) {
                    toast("Gambar tidak bisa dibaca");
                    return;
                }
                FileOutputStream fo = new FileOutputStream(imgFile());
                b.compress(Bitmap.CompressFormat.PNG, 100, fo);
                fo.close();
                sp.edit().putBoolean("cross_img_on", true).putInt("cross_img_v", sp.getInt("cross_img_v", 0) + 1).apply();
                render();
            } catch (Exception e) {
                toast("Gagal memuat gambar");
            }
        } else if (req == REQ_VPN) {
            if (res == Activity.RESULT_OK) startDnsService();
            else {
                sp.edit().putBoolean("dns_on", false).apply();
                render();
            }
        }
    }

    // ------------------------------------------------------------------ touch

    private View magicCard() {
        final boolean on = sp.getBoolean("mm_on", false);
        PillSwitch s = sw(on, v -> {
            sp.edit().putBoolean("mm_on", v).apply();
            if (!v) {
                setSys("show_touches", false);
                setSys("pointer_location", false);
            }
            render();
        });
        LinearLayout c = card("Magic Mapper Listener", "Tampilkan ketukan dan koordinat sentuhan di layar", R.drawable.art_macro, s);
        LinearLayout r = new LinearLayout(a);
        String[] names = {"Show Touches", "Show Coordinates"};
        final String[] keys = {"show_touches", "pointer_location"};
        for (int i = 0; i < 2; i++) {
            final String key = keys[i];
            boolean act = on && getSys(key);
            TextView b = Ui.text(a, names[i], 13, act ? 0xFFFFFFFF : 0xFFC9A09C, false);
            b.setTypeface(Typeface.MONOSPACE);
            b.setGravity(Gravity.CENTER);
            b.setPadding(Ui.dp(8), Ui.dp(12), Ui.dp(8), Ui.dp(12));
            b.setBackground(round(act ? RED : XzTheme.c(0xFF6E2420), 24, 0, 0));
            b.setAlpha(on ? 1f : 0.45f);
            b.setOnClickListener(v -> {
                if (!on) {
                    toast("Nyalakan Magic Mapper dulu");
                    return;
                }
                setSys(key, !getSys(key));
                render();
            });
            r.addView(b, Ui.lpm(0, Ui.WRAP, 1, 0, 0, i == 0 ? 6 : 0, 0));
        }
        c.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        return c;
    }

    private View voiceCard() {
        if (Plans.rank(a) < 1) {
            return card("Pengubah Suara (PRO)", "Khusus paket Pro ke atas.", R.drawable.gp_ic_voice, null);
        }
        final boolean rec = VoiceChanger.recording();
        LinearLayout c = card("Pengubah Suara", "Rekam maks. 10 detik lalu dengarkan hasilnya. Suara di dalam game tidak berubah.",
                R.drawable.gp_ic_voice, btn(rec ? "Stop" : "Rekam", true, v -> toggleRecord()));
        c.addView(chipRow(VoiceChanger.NAMES, sp.getInt("voice_fx", 0), i -> {
            sp.edit().putInt("voice_fx", i).apply();
            render();
        }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 8));
        final TextView pv = val(sp.getInt("voice_amount", 50) + "%");
        c.addView(slim("Kekuatan", pv, sp.getInt("voice_amount", 50) / 100f, p -> {
            int n = Math.round(p * 100);
            sp.edit().putInt("voice_amount", n).apply();
            pv.setText(n + "%");
        }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 4, 0, 8));
        c.addView(btn("Putar", false, v -> {
            if (VoiceChanger.hasClip()) {
                VoiceChanger.play(sp.getInt("voice_fx", 0), sp.getInt("voice_amount", 50) / 100f);
            }
        }), Ui.lp(Ui.MATCH, Ui.WRAP));
        return c;
    }

    private void toggleRecord() {
        if (VoiceChanger.recording()) {
            VoiceChanger.stopRecording();
            return;
        }
        if (a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 71);
            return;
        }
        VoiceChanger.record(this::render);
        render();
    }

    private View macroCard() {
        boolean on = MacroService.instance != null;
        return card("Macro", on ? "Layanan aktif. Atur tombol G dari tile Macro di Floating Panel."
                        : "Layanan belum aktif. Nyalakan Xzrex Macro di Aksesibilitas.", R.drawable.art_macro,
                btn("Aksesibilitas", true, v -> enableMacro()));
    }

    /** Dengan akses shell: nyalakan Xzrex Macro langsung. Tanpa itu: buka halaman Aksesibilitas. */
    private void enableMacro() {
        if (MacroService.instance != null || !Sh.ready2()) {
            openAccessibility();
            return;
        }
        final String cmd = "S=" + a.getPackageName() + "/" + MacroService.class.getName() + "\n"
                + "C=$(settings get secure enabled_accessibility_services)\n"
                + "case \"$C\" in\n"
                + "  *\"$S\"*) ;;\n"
                + "  null|\"\") settings put secure enabled_accessibility_services \"$S\" ;;\n"
                + "  *) settings put secure enabled_accessibility_services \"$C:$S\" ;;\n"
                + "esac\n"
                + "settings put secure accessibility_enabled 1";
        new Thread(() -> {
            final boolean ok = Sh.run(cmd) == 0;
            a.runOnUiThread(() -> {
                if (ok) scroll.postDelayed(this::render, 800);
                else openAccessibility();
            });
        }).start();
    }

    private void openAccessibility() {
        try {
            a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (RuntimeException ignored) {
        }
    }

    private View hwCard() {
        final boolean on = sp.getBoolean("hw_touch_accel", false);
        PillSwitch s = sw(on, v -> {
            sp.edit().putBoolean("hw_touch_accel", v).apply();
            shell("setprop debug.egl.hw " + (v ? 1 : 0), null, () -> {
                sp.edit().putBoolean("hw_touch_accel", !v).apply();
                render();
            });
        });
        return card("HW Touch Accelerator", "Memindahkan komposisi layar ke Hardware Composer agar GPU lebih lega dan respons sentuh lebih cepat.",
                R.drawable.art_display, s);
    }

    // ------------------------------------------------------------------ display

    private int[] realSize() {
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        a.getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels, dm.densityDpi};
    }

    private View presetCard() {
        LinearLayout actions = new LinearLayout(a);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.addView(btn("Export", false, v -> exportPreset()), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 8, 0));
        actions.addView(btn("Manage", true, v -> managePresets()));
        LinearLayout c = card("Preset Manager", "Simpan atau muat konfigurasi layar.", R.drawable.art_panel, actions);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(a);
        String selS = sp.getString("scale_sel", "Reset");
        String[] labels = {"Reset", "1.0x", "0.9x", "0.8x", "0.7x", "0.6x", "0.5x"};
        for (final String lb : labels) {
            boolean sel = lb.equals(selS);
            TextView t = Ui.text(a, lb, 13, sel ? 0xFFFFFFFF : 0xFFD8D0C8, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
            t.setBackgroundResource(sel ? R.drawable.bx_ffff3a1c_9_ffff3a1c : R.drawable.bx_ff181514_9_ff332e2b);
            t.setOnClickListener(v -> applyScale(lb));
            row.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 8, 0));
        }
        hs.addView(row);
        c.addView(hs, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        return c;
    }

    private void applyScale(final String label) {
        if (label.equals("Reset")) {
            shell("wm size reset", () -> {
                sp.edit().putString("scale_sel", "Reset").remove("base_w").remove("base_h").apply();
                render();
            }, null);
            return;
        }
        int[] rs = realSize();
        if (!sp.contains("base_w")) sp.edit().putInt("base_w", rs[0]).putInt("base_h", rs[1]).apply();
        float sc = Float.parseFloat(label.substring(0, label.length() - 1));
        int w = Math.round(sp.getInt("base_w", rs[0]) * sc), hh = Math.round(sp.getInt("base_h", rs[1]) * sc);
        shell("wm size " + w + "x" + hh, () -> {
            sp.edit().putString("scale_sel", label).apply();
            render();
        }, null);
    }

    private void exportPreset() {
        final EditText e = edit("", "Nama preset", false);
        new AlertDialog.Builder(a).setTitle("Simpan preset layar").setView(e)
                .setPositiveButton("Simpan", (dlg, w) -> {
                    String name = e.getText().toString().trim().replace("|", "");
                    if (name.isEmpty()) return;
                    int[] rs = realSize();
                    Set<String> set = new HashSet<>(sp.getStringSet("presets", new HashSet<String>()));
                    set.add(name + "|" + rs[0] + "x" + rs[1] + "|" + rs[2]);
                    sp.edit().putStringSet("presets", set).apply();
                    toast("Preset disimpan");
                }).setNegativeButton("Batal", null).show();
    }

    private void managePresets() {
        final ArrayList<String> list = new ArrayList<>(sp.getStringSet("presets", new HashSet<String>()));
        if (list.isEmpty()) {
            toast("Belum ada preset");
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) {
            String[] p = list.get(i).split("\\|");
            names[i] = p[0] + "  -  " + p[1] + "  -  " + p[2] + "dpi";
        }
        new AlertDialog.Builder(a).setTitle("Preset").setItems(names, (dlg, which) -> {
            final String item = list.get(which);
            final String[] p = item.split("\\|");
            new AlertDialog.Builder(a).setTitle(p[0]).setItems(new String[]{"Terapkan", "Hapus"}, (d2, w2) -> {
                if (w2 == 0) {
                    shell("wm size " + p[1] + "; wm density " + p[2], null, null);
                } else {
                    Set<String> set = new HashSet<>(sp.getStringSet("presets", new HashSet<String>()));
                    set.remove(item);
                    sp.edit().putStringSet("presets", set).apply();
                    toast("Preset dihapus");
                }
            }).show();
        }).show();
    }

    private View tuneCard() {
        int[] rs = realSize();
        String sub = rs[0] + "x" + rs[1] + " - " + a.getResources().getConfiguration().smallestScreenWidthDp + "dp";
        LinearLayout c = card("Manager Changer", sub, R.drawable.art_display,
                btn("Tune", tuneOpen, v -> {
                    tuneOpen = !tuneOpen;
                    render();
                }));
        if (tuneOpen) {
            c.addView(resolutionPanel(rs), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
            c.addView(widthPanel(rs), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0));
        }
        return c;
    }

    private LinearLayout inner(String title, String desc, View right) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(0xFF151211, 14, XzTheme.c(0xFF332E2B), 1));
        box.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(a);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(a, title, 15, 0xFFFFFFFF, true));
        t.addView(Ui.text(a, desc, 12, 0xFF9A9088, false));
        top.addView(t, Ui.lp(0, Ui.WRAP, 1));
        if (right != null) top.addView(right);
        box.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));
        return box;
    }

    private View resolutionPanel(int[] rs) {
        LinearLayout box = inner("Resolution Changer", "Ubah resolusi layar perangkat.",
                btn("Reset", false, v -> shell("wm size reset", () -> render(), null)));
        LinearLayout badges = new LinearLayout(a);
        badges.addView(badge(String.format(java.util.Locale.US, "Res-Ratio: %.2f", (float) rs[0] / rs[1])), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 6, 0));
        badges.addView(badge(String.format(java.util.Locale.US, "W-Scale: %.2f", rs[0] / 720f)), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 6, 0));
        badges.addView(badge(String.format(java.util.Locale.US, "H-Scale: %.2f", rs[1] / 1560f)));
        box.addView(badges, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 10));
        LinearLayout in = new LinearLayout(a);
        in.setGravity(Gravity.CENTER_VERTICAL);
        final EditText w = edit(String.valueOf(rs[0]), "W", true);
        final EditText hh = edit(String.valueOf(rs[1]), "H", true);
        in.addView(w, Ui.lp(0, Ui.WRAP, 1));
        TextView x = Ui.text(a, "X", 16, 0xFF888888, false);
        x.setGravity(Gravity.CENTER);
        in.addView(x, Ui.lp(Ui.dp(30), Ui.WRAP));
        in.addView(hh, Ui.lp(0, Ui.WRAP, 1));
        box.addView(in, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 10));
        box.addView(btn("Apply", true, v -> {
            try {
                int nw = Integer.parseInt(w.getText().toString().trim());
                int nh = Integer.parseInt(hh.getText().toString().trim());
                shell("wm size " + nw + "x" + nh, () -> render(), null);
            } catch (NumberFormatException e) {
                toast("Input tidak valid");
            }
        }), Ui.lp(Ui.MATCH, Ui.WRAP));
        return box;
    }

    private View widthPanel(final int[] rs) {
        LinearLayout box = inner("Smallest Width Changer", "Ubah smallest width (dp) layar.",
                btn("Reset", false, v -> shell("wm density reset", () -> render(), null)));
        box.addView(badge(String.format(java.util.Locale.US, "DPI-Proportion: %.2f%%", rs[2] / 160f * 100f / 4f)),
                Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 10, 0, 10));
        final EditText dp = edit(String.valueOf(a.getResources().getConfiguration().smallestScreenWidthDp), "dp", true);
        box.addView(dp, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 10));
        box.addView(btn("Apply", true, v -> {
            try {
                int sw = Integer.parseInt(dp.getText().toString().trim());
                if (sw < 200) {
                    toast("Minimal 200 dp");
                    return;
                }
                int dpi = Math.round(Math.min(rs[0], rs[1]) * 160f / sw);
                shell("wm density " + dpi, () -> render(), null);
            } catch (NumberFormatException e) {
                toast("Input tidak valid");
            }
        }), Ui.lp(Ui.MATCH, Ui.WRAP));
        return box;
    }

    // ------------------------------------------------------------------ fitur

    private String[] provider() {
        String name = sp.getString("dns_provider", "Cloudflare");
        for (String[] p : DNS) if (p[0].equals(name)) return p;
        return DNS[1];
    }

    private void startDnsService() {
        Intent svc = new Intent(a, MyVpnService.class);
        svc.putExtra("dns1", sp.getString("dns_one", provider()[1]));
        svc.putExtra("dns2", sp.getString("dns_two", provider()[2]));
        try {
            a.startService(svc);
            toast("DNS aktif");
        } catch (RuntimeException e) {
            toast("Gagal menyalakan DNS");
        }
    }

    private void setDns(boolean on) {
        if (on) {
            Intent prep = VpnService.prepare(a);
            if (prep != null) {
                try {
                    a.startActivityForResult(prep, REQ_VPN);
                } catch (RuntimeException e) {
                    toast("Izin VPN tidak tersedia");
                }
            } else {
                startDnsService();
            }
        } else {
            Intent svc = new Intent(a, MyVpnService.class);
            svc.setAction("STOP");
            try {
                a.startService(svc);
            } catch (RuntimeException ignored) {
            }
        }
    }

    private View dnsCard() {
        boolean on = sp.getBoolean("dns_on", false);
        PillSwitch s = sw(on, v -> {
            sp.edit().putBoolean("dns_on", v).apply();
            setDns(v);
            render();
        });
        LinearLayout c = card("DNS Tuner", "Arahkan DNS lewat VPN lokal ke server pilihan Anda.", R.drawable.art_monitor, s);
        final String[] pv = provider();
        LinearLayout sel = new LinearLayout(a);
        sel.setGravity(Gravity.CENTER_VERTICAL);
        sel.setBackground(round(0x00000000, 14, 0x33FFFFFF, 1));
        sel.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        LinearLayout tc = new LinearLayout(a);
        tc.setOrientation(LinearLayout.VERTICAL);
        tc.addView(Ui.text(a, pv[0], 14, 0xFFFFFFFF, true));
        TextView ip = Ui.text(a, sp.getString("dns_one", pv[1]) + "  " + sp.getString("dns_two", pv[2]), 11, 0xFF888888, false);
        ip.setTypeface(Typeface.MONOSPACE);
        tc.addView(ip);
        sel.addView(tc, Ui.lp(0, Ui.WRAP, 1));
        sel.addView(new Glyph(a, dnsListOpen ? Glyph.UP : Glyph.DOWN, 0xFF888888), Ui.lp(Ui.dp(22), Ui.dp(22)));
        sel.setOnClickListener(v -> {
            dnsListOpen = !dnsListOpen;
            render();
        });
        c.addView(sel, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        if (dnsListOpen) {
            for (final String[] p : DNS) {
                TextView it = Ui.text(a, p[0] + "   " + p[1], 14, p[0].equals(pv[0]) ? RED : 0xFFD8D0C8, true);
                it.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
                it.setOnClickListener(v -> {
                    sp.edit().putString("dns_provider", p[0]).putString("dns_one", p[1]).putString("dns_two", p[2]).apply();
                    dnsListOpen = false;
                    render();
                });
                c.addView(it);
            }
        }
        LinearLayout in = new LinearLayout(a);
        final EditText e1 = edit(sp.getString("dns_one", pv[1]), "DNS One", false);
        final EditText e2 = edit(sp.getString("dns_two", pv[2]), "DNS Two", false);
        in.addView(e1, Ui.lpm(0, Ui.WRAP, 1, 0, 0, 8, 0));
        in.addView(e2, Ui.lp(0, Ui.WRAP, 1));
        c.addView(in, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 10));
        c.addView(btn("Apply", true, v -> {
            sp.edit().putString("dns_one", e1.getText().toString().trim()).putString("dns_two", e2.getText().toString().trim()).apply();
            if (sp.getBoolean("dns_on", false)) setDns(true);
            else toast("Tersimpan. Nyalakan DNS Tuner untuk memakai.");
            render();
        }), Ui.lp(Ui.MATCH, Ui.WRAP));
        return c;
    }

    private View islandCard() {
        return card("Dynamic Island", "Pil hitam kecil di bagian atas layar.", R.drawable.art_panel,
                sw(sp.getBoolean("dyn_island", false), v -> {
                    sp.edit().putBoolean("dyn_island", v).apply();
                    if (v) showIsland();
                    else hideIsland();
                }));
    }

    private void showIsland() {
        if (island != null) return;
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(a)) {
            toast("Izinkan tampil di atas aplikasi lain untuk Xzrex");
            return;
        }
        try {
            LinearLayout pill = new LinearLayout(a);
            pill.setGravity(Gravity.CENTER);
            pill.setBackground(round(0xFF000000, 20, 0, 0));
            pill.setPadding(Ui.dp(18), Ui.dp(6), Ui.dp(18), Ui.dp(6));
            pill.addView(new Glyph(a, Glyph.DOT, RED), Ui.lp(Ui.dp(10), Ui.dp(10)));
            int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(Ui.WRAP, Ui.WRAP, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = Ui.dp(10);
            ((WindowManager) a.getApplicationContext().getSystemService(Context.WINDOW_SERVICE)).addView(pill, lp);
            island = pill;
        } catch (RuntimeException e) {
            toast("Gagal menampilkan Dynamic Island");
        }
    }

    private void hideIsland() {
        if (island == null) return;
        try {
            ((WindowManager) a.getApplicationContext().getSystemService(Context.WINDOW_SERVICE)).removeView(island);
        } catch (RuntimeException ignored) {
        }
        island = null;
    }

    private View ramCard() {
        return card("Optimize RAM", "Untuk performa perangkat yang lebih baik.", R.drawable.art_ram,
                sw(sp.getBoolean("optimize_ram", false), v -> {
                    sp.edit().putBoolean("optimize_ram", v).apply();
                    if (v) {
                        Perf.cleanRam(a, a.getPackageName());
                        Runtime.getRuntime().gc();
                        toast("RAM dioptimalkan");
                    }
                }));
    }


    // ------------------------------------------------------------------ fitur Floating Panel

    private interface IntCb {
        void on(int v);
    }

    private View chipRow(String[] labels, int sel, final IntCb cb) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(a);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean on = i == sel;
            TextView t = Ui.text(a, labels[i], 13, on ? 0xFFFFFFFF : 0xFFD8D0C8, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
            t.setBackgroundResource(on ? R.drawable.bx_ffff3a1c_9_ffff3a1c : R.drawable.bx_ff181514_9_ff332e2b);
            t.setOnClickListener(v -> cb.on(idx));
            row.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 8, 0));
        }
        hs.addView(row);
        return hs;
    }

    private LinearLayout slim(String name, final TextView val, float p0, Slider.Cb cb) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(a);
        row.addView(Ui.text(a, name, 13, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        val.setTypeface(Typeface.MONOSPACE);
        row.addView(val);
        box.addView(row, Ui.lp(Ui.MATCH, Ui.WRAP));
        box.addView(new Slider(a, false, p0, cb), Ui.lp(Ui.MATCH, Ui.dp(34)));
        return box;
    }

    private TextView val(String s) {
        return Ui.text(a, s, 12, 0xFFBDB4AC, false);
    }

    private View refreshCard() {
        java.util.TreeSet<Integer> set = new java.util.TreeSet<>();
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                for (android.view.Display.Mode m : a.getWindowManager().getDefaultDisplay().getSupportedModes()) {
                    set.add(Math.round(m.getRefreshRate()));
                }
            } catch (RuntimeException ignored) {
            }
        }
        if (set.isEmpty()) set.add(60);
        final ArrayList<Integer> rates = new ArrayList<>(set);
        final int maxHz = rates.get(rates.size() - 1);
        int now = Math.round(a.getWindowManager().getDefaultDisplay().getRefreshRate());
        LinearLayout c = card("Refresh Rate", "Saat ini " + now + " Hz. Hasil tergantung perangkat.", R.drawable.art_display, null);
        String[] labels = new String[rates.size() + 1];
        labels[0] = "Auto";
        int sel = 0, saved = sp.getInt("refresh_hz", 0);
        for (int i = 0; i < rates.size(); i++) {
            labels[i + 1] = rates.get(i) + " Hz";
            if (rates.get(i) == saved) sel = i + 1;
        }
        c.addView(chipRow(labels, sel, i -> {
            int hz = i == 0 ? 0 : rates.get(i - 1);
            if (applyRefresh(hz, maxHz)) h.postDelayed(this::render, 900);
        }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        return c;
    }

    private boolean applyRefresh(int hz, int maxHz) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(a)) {
            toast("Izinkan 'Ubah setelan sistem' untuk Xzrex");
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + a.getPackageName())));
            } catch (RuntimeException ignored) {
            }
            return false;
        }
        android.content.ContentResolver cr = a.getContentResolver();
        try {
            Settings.System.putFloat(cr, "peak_refresh_rate", hz == 0 ? maxHz : hz);
            Settings.System.putFloat(cr, "min_refresh_rate", hz == 0 ? 0f : hz);
        } catch (Exception ignored) {
        }
        try {
            Settings.Secure.putString(cr, "refresh_rate_mode", hz == 0 || hz > 60 ? "2" : "1");
        } catch (Exception ignored) {
        }
        sp.edit().putInt("refresh_hz", hz).apply();
        return true;
    }

    private void applySens() {
        if (!sp.getBoolean("sens_on", false)) return;
        int max = Plans.sensMax(a);
        float avg = (Math.min(max, sp.getInt("sens_h", 20)) + Math.min(max, sp.getInt("sens_v", 20))) / 2f / 10f;
        float v = Math.min(max / 10f, avg + sp.getInt("sens_boost", 0) * 0.15f);
        int speed = Math.max(-7, Math.min(7, Math.round((v - 0.5f) / 4.5f * 14f - 7f)));
        setSysInt("pointer_speed", speed);
    }

    private View sensCard() {
        final boolean on = sp.getBoolean("sens_on", false);
        PillSwitch s = sw(on, v -> {
            sp.edit().putBoolean("sens_on", v).apply();
            if (v) applySens();
            render();
        });
        LinearLayout c = card("Sensitivity", "Atur kecepatan pointer saat bermain", R.drawable.art_macro, s);
        if (on) {
            final int max = Plans.sensMax(a);
            final int[] preset = {10, 20, Math.min(35, max)};
            c.addView(chipRow(new String[]{"Low", "Mid", "High", "Custom"}, sp.getInt("sens_mode", 3), i -> {
                sp.edit().putInt("sens_mode", i).apply();
                if (i < 3) sp.edit().putInt("sens_h", preset[i]).putInt("sens_v", preset[i]).apply();
                applySens();
                render();
            }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 8));
            final TextView hv = val(String.format(java.util.Locale.US, "%.2fx", Math.min(max, sp.getInt("sens_h", 20)) / 10f));
            c.addView(slim("Horizontal", hv, (Math.min(max, sp.getInt("sens_h", 20)) - 5) / (max - 5f), p -> {
                int v = 5 + Math.round(p * (max - 5));
                sp.edit().putInt("sens_h", v).putInt("sens_mode", 3).apply();
                hv.setText(String.format(java.util.Locale.US, "%.2fx", v / 10f));
                applySens();
            }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 4, 0, 4));
            final TextView vv = val(String.format(java.util.Locale.US, "%.2fx", Math.min(max, sp.getInt("sens_v", 20)) / 10f));
            c.addView(slim("Vertical", vv, (Math.min(max, sp.getInt("sens_v", 20)) - 5) / (max - 5f), p -> {
                int v = 5 + Math.round(p * (max - 5));
                sp.edit().putInt("sens_v", v).putInt("sens_mode", 3).apply();
                vv.setText(String.format(java.util.Locale.US, "%.2fx", v / 10f));
                applySens();
            }), Ui.lp(Ui.MATCH, Ui.WRAP));
        }
        return c;
    }

    private static final int[] TINTS = {0xFF2ECC40, 0xFF00E5FF, XzTheme.c(0xFFFF3B30), 0xFFFFE600, 0xFFFF2BD6, 0xFF3D7BFF, 0xFFFFFFFF};

    private View filterCard() {
        final boolean on = sp.getBoolean("tint_launch", false);
        PillSwitch s = sw(on, v -> {
            sp.edit().putBoolean("tint_launch", v).apply();
            render();
        });
        LinearLayout c = card("Visual Filter", "Warna sorot layar, kecerahan, dan volume saat bermain", R.drawable.art_display, s);
        if (on) {
            c.addView(Ui.text(a, "Highlight Color", 13, 0xFFFFFFFF, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 12, 0, 6));
            LinearLayout chips = new LinearLayout(a);
            int sel = sp.getInt("tint_color", 1);
            for (int i = 0; i < TINTS.length; i++) {
                final int idx = i;
                View ch = new View(a);
                ch.setBackground(sel == i ? round(TINTS[i], 12, 0xFFFFFFFF, 3) : round(TINTS[i], 12, 0, 0));
                ch.setOnClickListener(v -> {
                    sp.edit().putInt("tint_color", idx).apply();
                    render();
                });
                chips.addView(ch, Ui.lpm(0, Ui.dp(38), 1, 0, 0, 6, 0));
            }
            c.addView(chips, Ui.lp(Ui.MATCH, Ui.WRAP));
            final TextView iv = val(sp.getInt("tint_alpha", 25) + "%");
            c.addView(slim("Intensity", iv, sp.getInt("tint_alpha", 25) / 60f, p -> {
                int v = Math.round(p * 60);
                sp.edit().putInt("tint_alpha", v).apply();
                iv.setText(v + "%");
            }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0));
        }
        int br = sp.getInt("bright_launch", 0);
        final TextView bv = val(br == 0 ? "Off" : br + "%");
        c.addView(slim("Brightness saat game", bv, br == 0 ? 1f : br / 100f, p -> {
            int v = Math.max(2, Math.round(p * 100));
            sp.edit().putInt("bright_launch", p >= 0.99f ? 0 : v).apply();
            bv.setText(p >= 0.99f ? "Off" : v + "%");
        }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0));
        final android.media.AudioManager am = (android.media.AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            final int max = Math.max(1, am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC));
            final TextView vv = val(Math.round(am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100f / max) + "%");
            c.addView(slim("Volume", vv, am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) / (float) max, p -> {
                try {
                    am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, Math.round(p * max), 0);
                    vv.setText(Math.round(p * 100) + "%");
                } catch (SecurityException ignored) {
                }
            }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 6, 0, 0));
        }
        return c;
    }

    private View autoRow(String title, String desc, final String key) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(a);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(a, title, 15, 0xFFFFFFFF, true));
        t.addView(Ui.text(a, desc, 12, 0xFF9A9088, false));
        r.addView(t, Ui.lpm(0, Ui.WRAP, 1, 0, 0, 10, 0));
        r.addView(sw(sp.getBoolean(key, false), v -> {
            sp.edit().putBoolean(key, v).apply();
            if (v && key.equals("dnd_launch")) {
                android.app.NotificationManager nm = (android.app.NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && !nm.isNotificationPolicyAccessGranted()) {
                    toast("Izinkan akses Do Not Disturb untuk Xzrex");
                    try {
                        a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }));
        return r;
    }

    private View autoCard() {
        LinearLayout c = card("Auto on Launch", "Fitur Floating Panel yang langsung aktif saat game dibuka", R.drawable.art_panel, null);
        String[][] rows = {
                {"Ping Monitor", "Tampilkan ping saat bermain", "ping_launch"},
                {"Keep Screen On", "Layar tidak mati selama bermain", "awake_launch"},
                {"Landscape Lock", "Kunci orientasi ke landscape", "orient_launch"},
                {"Do Not Disturb", "Bisukan notifikasi selama bermain", "dnd_launch"},
                {"Clean RAM", "Tutup aplikasi latar belakang saat Launch", "ram_launch"}};
        for (String[] r : rows) c.addView(autoRow(r[0], r[1], r[2]), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        return c;
    }

    // ------------------------------------------------------------------ gambar & kontrol kustom

    static void drawStyle(Canvas c, int style, float cx, float cy, float s, float t, int color, Paint p) {
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(t);
        switch (style) {
            case 0: {
                float r = s * 0.4f, tk = s * 0.28f;
                p.setStyle(Paint.Style.STROKE);
                c.drawCircle(cx, cy, r, p);
                c.drawLine(cx, cy - r, cx, cy - r - tk, p);
                c.drawLine(cx, cy + r, cx, cy + r + tk, p);
                c.drawLine(cx - r, cy, cx - r - tk, cy, p);
                c.drawLine(cx + r, cy, cx + r + tk, cy, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, t * 0.7f, p);
                break;
            }
            case 1:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, Math.max(s * 0.11f, t), p);
                break;
            case 2: {
                float gap = s * 0.12f, arm = s * 0.3f;
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(cx, cy - gap, cx, cy - gap - arm, p);
                c.drawLine(cx, cy + gap, cx, cy + gap + arm, p);
                c.drawLine(cx - gap, cy, cx - gap - arm, cy, p);
                c.drawLine(cx + gap, cy, cx + gap + arm, cy, p);
                break;
            }
            case 3: {
                float len = s * 0.25f, dx = s * 0.17f;
                float cs = (float) Math.cos(Math.toRadians(40)) * len, sn = (float) Math.sin(Math.toRadians(40)) * len;
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(cx - dx - cs, cy + sn, cx - dx + cs, cy - sn, p);
                c.drawLine(cx + dx - cs, cy - sn, cx + dx + cs, cy + sn, p);
                break;
            }
            default:
                p.setStyle(Paint.Style.STROKE);
                c.drawCircle(cx, cy, s * 0.35f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, t * 0.7f, p);
                break;
        }
    }

    private static final class Glyph2 extends View {
        private final int style, color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Glyph2(Context c, int style, int color) {
            super(c);
            this.style = style;
            this.color = color == XzTheme.c(0xFFFF3B30) ? 0xFFFFFFFF : color;
        }

        @Override
        protected void onDraw(Canvas c) {
            float dn = getResources().getDisplayMetrics().density;
            drawStyle(c, style, getWidth() / 2f, getHeight() / 2f, 30 * dn, 2 * dn, color, p);
        }
    }

    private static final class ImageGlyph extends View {
        private final boolean custom;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap bmp;

        ImageGlyph(Context c, boolean custom) {
            super(c);
            this.custom = custom;
            if (custom) {
                try {
                    Bitmap b = BitmapFactory.decodeFile(new File(c.getFilesDir(), "cross_img.png").getAbsolutePath());
                    bmp = b;
                } catch (RuntimeException ignored) {
                }
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            float dn = getResources().getDisplayMetrics().density;
            float w = getWidth(), h = getHeight();
            if (custom) {
                if (bmp != null) {
                    float side = Math.min(w, h) * 0.66f;
                    c.drawBitmap(bmp, null, new RectF(w / 2 - side / 2, h / 2 - side / 2, w / 2 + side / 2, h / 2 + side / 2), p);
                }
                return;
            }
            p.setColor(0xFFCFC7C0);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * dn);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            RectF r = new RectF(w * 0.28f, h * 0.30f, w * 0.72f, h * 0.70f);
            c.drawRoundRect(r, 4 * dn, 4 * dn, p);
            c.drawLine(w * 0.36f, h * 0.62f, w * 0.46f, h * 0.50f, p);
            c.drawLine(w * 0.46f, h * 0.50f, w * 0.56f, h * 0.60f, p);
            c.drawLine(w * 0.56f, h * 0.60f, w * 0.64f, h * 0.52f, p);
        }
    }

    private final class Preview extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap bmp;
        private int ver = -1;

        Preview(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF111010);
            c.drawRoundRect(new RectF(0, 0, w, hh), 14 * d, 14 * d, p);
            int alpha = Math.round(sp.getInt("cross_alpha", 100) * 2.55f);
            float size = sp.getInt("cross_size", 20) * d;
            float ox = sp.getInt("cross_x", 0) / 300f * (w * 0.4f);
            float oy = sp.getInt("cross_y", 0) / 300f * (hh * 0.4f);
            p.setAlpha(alpha);
            if (sp.getBoolean("cross_img_on", false) && imgFile().exists()) {
                int v = sp.getInt("cross_img_v", 0);
                if (bmp == null || v != ver) {
                    bmp = BitmapFactory.decodeFile(imgFile().getAbsolutePath());
                    ver = v;
                }
                if (bmp != null) {
                    float side = Math.min(size * 1.6f, Math.min(w, hh) * 0.9f);
                    float cx = w / 2 + ox, cy = hh / 2 + oy;
                    p.setAlpha(alpha);
                    c.drawBitmap(bmp, null, new RectF(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2), p);
                }
                return;
            }
            int col = sp.getInt("cross_argb", XzTheme.c(0xFFFF3B30));
            int withA = (col & 0x00FFFFFF) | (alpha << 24);
            drawStyle(c, sp.getInt("cross_style", 0), w / 2 + ox, hh / 2 + oy, Math.min(size, w * 0.45f), 2 * d, withA, p);
        }
    }

    private static final class Slider extends View {
        interface Cb {
            void on(float p);
        }

        private final boolean vert;
        private float prog;
        private final Cb cb;
        private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dn;

        Slider(Context c, boolean vert, float prog, Cb cb) {
            super(c);
            this.vert = vert;
            this.prog = Math.max(0f, Math.min(1f, prog));
            this.cb = cb;
            this.dn = c.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight(), pad = 12 * dn;
            pt.setStyle(Paint.Style.STROKE);
            pt.setStrokeCap(Paint.Cap.ROUND);
            pt.setStrokeWidth(6 * dn);
            if (!vert) {
                float x0 = pad, x1 = w - pad, y = hh / 2f, tx = x0 + (x1 - x0) * prog;
                pt.setColor(0xFF3A3330);
                c.drawLine(x0, y, x1, y, pt);
                pt.setColor(RED);
                c.drawLine(x0, y, tx, y, pt);
                pt.setStrokeWidth(8 * dn);
                c.drawLine(tx, y - 14 * dn, tx, y + 14 * dn, pt);
            } else {
                float y0 = hh - pad, y1 = pad, x = w / 2f, ty = y0 - (y0 - y1) * prog;
                pt.setColor(0xFF3A3330);
                c.drawLine(x, y0, x, y1, pt);
                pt.setColor(RED);
                c.drawLine(x, y0, x, ty, pt);
                pt.setStrokeWidth(8 * dn);
                c.drawLine(x - 14 * dn, ty, x + 14 * dn, ty, pt);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float pad = 12 * dn, v;
            if (!vert) v = (e.getX() - pad) / (getWidth() - 2 * pad);
            else v = ((getHeight() - pad) - e.getY()) / (getHeight() - 2 * pad);
            prog = Math.max(0f, Math.min(1f, v));
            invalidate();
            cb.on(prog);
            return true;
        }
    }
}
