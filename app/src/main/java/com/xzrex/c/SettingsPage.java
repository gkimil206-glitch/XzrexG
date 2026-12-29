package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Halaman Settings: Environment, Basic Settings (Game Presets, Additional Settings, Language, Accent Color)
 * dan Support Us. Warna mengikuti accent aplikasi.
 */
final class SettingsPage {
    static final int REQ_VPN = 7102;
    private static final String WHATSAPP_URL = "https://whatsapp.com/channel/0029VbDl0TpJP216847Twq3W";
    /** Isi tautan di sini. Kosong = tombol menampilkan "tautan belum diatur". */
    private static final String TELEGRAM_URL = "";
    private static final String TIKTOK_URL = "";
    private static final int[] SWATCH = {0xFFE8281C, 0xFF9AD5A0, 0xFFFF6A1A, 0xFF1E88E5, 0xFF8E24AA, 0xFF14B8A6};
    private static final String[] RENDERER_NAMES = {"Default", "Vulkan", "OpenGL"};
    private static final String[] RENDERER_VALUES = {"", "skiavk", "skiagl"};
    private static final int CARD = XzTheme.c(0xFF1C1816), CARD_STROKE = XzTheme.c(0xFF2A2220), MUTED = 0xFF9A908C, TEXT = 0xFFE6DADA;
    private static SettingsPage cur;

    private final Activity a;
    private final SharedPreferences sp;
    private LinearLayout holder;
    private ScrollView scroll;

    private SettingsPage(Activity a) {
        this.a = a;
        this.sp = a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
    }

    static View build(Activity a) {
        cur = new SettingsPage(a);
        return cur.make();
    }

    static void refresh() {
        if (cur != null && cur.holder != null) cur.render();
        ActivationCenter.refresh();
    }

    static void onResult(int req, int res) {
    }

    // ------------------------------------------------------------------ dasar

    private int accent() {
        return PageHeader.accent(a) | 0xFF000000;
    }

    private boolean id() {
        return "id".equals(sp.getString("lang", "id"));
    }

    private String t(String en, String ind) {
        return id() ? ind : en;
    }

    private static int dim(int col, float f) {
        int r = Math.round(((col >> 16) & 0xFF) * f), g = Math.round(((col >> 8) & 0xFF) * f), b = Math.round((col & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private GradientDrawable round(int fill, float r, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Sx.dp(r));
        g.setColor(fill);
        if (sw > 0) g.setStroke(Math.max(1, Sx.dp(sw)), stroke);
        return g;
    }

    private void toast(String s) {
        Notice.show(a, s, 2800);
    }

    private View make() {
        if (sp.getString("lang_mode", null) == null) {
            sp.edit().putString("lang_mode", "sys").putString("lang", systemLang()).apply();
        }
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pl = Sx.dp(20), pt = Sx.dp(8), pr = Sx.dp(20), pb = Sx.dp(110);
        root.setPadding(pl, pt, pr, pb);
        scroll.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            root.setPadding(pl + sf[0], pt, pr + sf[2], pb + sf[3]);
            return ins;
        });
        scroll.addView(root, new ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));
        holder = new LinearLayout(a);
        holder.setOrientation(LinearLayout.VERTICAL);
        root.addView(holder, Ui.lp(Ui.MATCH, Ui.WRAP));
        render();
        return scroll;
    }

    private void render() {
        final int y = scroll.getScrollY();
        holder.removeAllViews();
        add(envCard());
        add(basicCard());
        add(floatCard());
        add(supportCard());
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void add(View v) {
        holder.addView(v, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 14));
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(CARD, 28, 0, 0));
        c.setPadding(Sx.dp(20), Sx.dp(20), Sx.dp(20), Sx.dp(14));
        return c;
    }

    private ImageView icon(int res, int color, int sizeDp) {
        ImageView iv = new ImageView(a);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        iv.setLayoutParams(new LinearLayout.LayoutParams(Sx.dp(sizeDp), Sx.dp(sizeDp)));
        return iv;
    }

    private View chevron() {
        ImageView c = new ImageView(a);
        c.setImageResource(R.drawable.ic_s_chev);
        c.setColorFilter(TEXT);
        c.setLayoutParams(new LinearLayout.LayoutParams(Sx.dp(28), Sx.dp(28)));
        return c;
    }

    // ------------------------------------------------------------------ Environment

    private View envCard() {
        LinearLayout c = card();
        String ver = "-";
        try {
            ver = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Sx.text(a, "Environment", 22, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        top.addView(Sx.text(a, ver == null ? "-" : ver, 16, MUTED, false));
        c.addView(top);
        c.addView(envRow(R.drawable.ic_s_android, t("Android Version", "Versi Android"), Build.VERSION.RELEASE), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 18, 0, 0));
        c.addView(envRow(R.drawable.ic_s_cpu, t("ABI Supported", "ABI Didukung"), abis()),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        c.addView(envRow(R.drawable.ic_shield, "Level", ActivationCenter.level(a) + "/3"),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 6));
        return c;
    }

    private static String abis() {
        ArrayList<String> l = new ArrayList<>();
        for (String x : Build.SUPPORTED_ABIS) if (!"armeabi".equals(x)) l.add(x);
        return TextUtils.join(", ", l);
    }

    private View envRow(int res, String label, String value) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(icon(res, accent(), 28));
        r.addView(Sx.text(a, label, 17, TEXT, false), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 14, 0, 10, 0));
        TextView v = Sx.text(a, value, 17, 0xFFFFFFFF, true);
        v.setGravity(Gravity.END);
        r.addView(v, Ui.lp(0, Ui.WRAP, 1));
        return r;
    }

    // ------------------------------------------------------------------ Basic Settings

    private View navRow(String title, String value, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Sx.dp(20), 0, Sx.dp(20));
        r.addView(Sx.text(a, title, 20, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        if (value != null) r.addView(Sx.text(a, value, 16, MUTED, false), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 6, 0));
        r.addView(chevron());
        r.setOnClickListener(l);
        return r;
    }

    private View basicCard() {
        LinearLayout c = card();
        c.addView(Sx.text(a, t("Basic Settings", "Pengaturan Dasar"), 16, MUTED, false));
        c.addView(navRow(t("Game Presets", "Preset Game"), null, v -> showPresets()), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 6, 0, 0));
        c.addView(navRow(t("Additional Settings", "Pengaturan Tambahan"), null, v -> showAdditional()));
        c.addView(navRow(t("Language", "Bahasa"), langLabel(), v -> showLanguage()));
        LinearLayout ah = new LinearLayout(a);
        ah.setGravity(Gravity.CENTER_VERTICAL);
        ah.setPadding(0, Sx.dp(14), 0, Sx.dp(14));
        ah.addView(Sx.text(a, t("Selection Accent Color", "Warna Aksen"), 20, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        TextView pro = Sx.text(a, "PRO", 11, 0xFFE0B66B, true);
        pro.setTypeface(Typeface.DEFAULT_BOLD, Typeface.ITALIC);
        pro.setPadding(Sx.dp(10), Sx.dp(4), Sx.dp(10), Sx.dp(4));
        pro.setBackground(round(0xFF2A2523, 12, 0, 0));
        ah.addView(pro);
        c.addView(ah);
        c.addView(swatches(), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 8));
        return c;
    }

    private View swatches() {
        LinearLayout row = new LinearLayout(a);
        int curCol = sp.getInt("accent", SWATCH[0]) & 0xFFFFFF;
        final boolean pro = Plans.rank(a) > 0;
        for (int i = 0; i < SWATCH.length; i++) {
            final int col = SWATCH[i];
            final boolean sel = (col & 0xFFFFFF) == curCol;
            final boolean locked = !pro && !sel;
            FrameLayout f = new FrameLayout(a);
            f.setBackground(round(locked ? dim(col, 0.42f) : col, 14, sel ? 0xFFFFFFFF : 0, sel ? 2.5f : 0));
            if (sel) {
                ImageView ck = new ImageView(a);
                ck.setImageResource(R.drawable.ic_s_check);
                ck.setColorFilter(0xFF1A1210);
                f.addView(ck, new FrameLayout.LayoutParams(Sx.dp(26), Sx.dp(26), Gravity.CENTER));
            } else if (locked) {
                ImageView lk = new ImageView(a);
                lk.setImageResource(R.drawable.ic_s_lock);
                lk.setColorFilter(0xAAFFFFFF);
                f.addView(lk, new FrameLayout.LayoutParams(Sx.dp(20), Sx.dp(20), Gravity.CENTER));
            }
            f.setOnClickListener(v -> {
                if (locked) {
                    toast(t("This color is for PRO plans", "Warna ini khusus paket PRO"));
                } else if (!sel) {
                    toast(t("Applying theme...", "Menerapkan tema..."));
                    XzTheme.applyAccent(a, col);
                }
            });
            row.addView(f, Sx.lpm(0, Sx.dp(50), 1, i == 0 ? 0 : 5, 0, i == SWATCH.length - 1 ? 0 : 5, 0));
        }
        return row;
    }


    // ------------------------------------------------------------------ Floating

    private View floatCard() {
        LinearLayout c = card();
        c.addView(Sx.text(a, t("Floating", "Floating"), 16, MUTED, false));
        boolean ov = android.os.Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(a);
        c.addView(navRow(t("Overlay permission", "Izin tampil di atas aplikasi"), ov ? t("Granted", "Aktif") : t("Not granted", "Belum aktif"), v -> {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.getPackageName())));
            }
        }), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 6, 0, 0));
        c.addView(navRow(t("Floating animation", "Animasi Floating"), FloatAnim.NAMES[FloatAnim.style(a)], v ->
                new android.app.AlertDialog.Builder(a).setTitle(t("Show/hide animation", "Animasi show/hide floating"))
                        .setSingleChoiceItems(FloatAnim.NAMES, FloatAnim.style(a), (d, which) -> {
                            sp.edit().putInt("float_anim", which).apply();
                            d.dismiss();
                            render();
                        }).show()));
        c.addView(navRow(t("Animation speed", "Kecepatan Animasi"), FloatAnim.SPEEDS[FloatAnim.speedIdx(a)], v ->
                new android.app.AlertDialog.Builder(a).setTitle(t("Animation speed", "Kecepatan Animasi"))
                        .setSingleChoiceItems(FloatAnim.SPEEDS, FloatAnim.speedIdx(a), (d, which) -> {
                            sp.edit().putInt("float_anim_speed", which).apply();
                            d.dismiss();
                            render();
                        }).show()));
        return c;
    }

    // ------------------------------------------------------------------ Support Us

    private View supportCard() {
        LinearLayout c = card();
        c.addView(Sx.text(a, t("Support Us", "Dukung Kami"), 16, MUTED, false));
        c.addView(linkRow(R.drawable.ic_whatsapp, "WhatsApp Channel", WHATSAPP_URL), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0));
        c.addView(linkRow(R.drawable.ic_s_telegram, "Telegram Channel", TELEGRAM_URL));
        c.addView(linkRow(R.drawable.ic_s_tiktok, "Official TikTok", TIKTOK_URL));
        return c;
    }

    private View linkRow(int res, String title, final String url) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Sx.dp(12), 0, Sx.dp(12));
        FrameLayout tile = new FrameLayout(a);
        tile.setBackground(round(0xFF2A2423, 20, 0, 0));
        ImageView iv = new ImageView(a);
        iv.setImageResource(res);
        iv.setColorFilter(accent());
        tile.addView(iv, new FrameLayout.LayoutParams(Sx.dp(26), Sx.dp(26), Gravity.CENTER));
        r.addView(tile, Sx.lpm(Sx.dp(52), Sx.dp(52), 0, 0, 0, 16, 0));
        r.addView(Sx.text(a, title, 20, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        r.addView(chevron());
        r.setOnClickListener(v -> {
            if (url.isEmpty()) {
                toast(t("Link not set yet", "Tautan belum diatur"));
                return;
            }
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
            } catch (Exception e) {
                toast(t("Cannot open the link", "Tidak bisa membuka tautan"));
            }
        });
        return r;
    }

    // ------------------------------------------------------------------ bottom sheet

    private Dialog sheet(String title, String sub, View content) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF181514);
        float r = Sx.dp(28);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(bg);
        box.setPadding(Sx.dp(20), Sx.dp(12), Sx.dp(20), Sx.dp(24));
        View handle = new View(a);
        handle.setBackground(round(0xFF8A817D, 3, 0, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Sx.dp(40), Sx.dp(5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(handle, hp);
        box.addView(Sx.text(a, title, 26, 0xFFFFFFFF, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 18, 0, 0));
        if (sub != null) box.addView(Sx.text(a, sub, 15, MUTED, false), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(content, new ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));
        box.addView(sv, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        final SwipeSheet ss = new SwipeSheet(a, box, ViewGroup.LayoutParams.WRAP_CONTENT, d);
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
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.BOTTOM);
            w.setWindowAnimations(0);
        }
        Ui.prepDialog(a, d);
        d.show();
        return d;
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    // ------------------------------------------------------------------ Game Presets

    private void showPresets() {
        final LinearLayout col = column();
        final Dialog[] dh = new Dialog[1];
        LinearLayout imp = new LinearLayout(a);
        imp.setGravity(Gravity.CENTER);
        imp.setBackground(round(accent(), 28, 0, 0));
        imp.addView(icon(R.drawable.ic_s_upload, 0xFF1A0A08, 22));
        imp.addView(Sx.text(a, "Import Preset", 17, 0xFF1A0A08, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        imp.setOnClickListener(v -> importPreset(dh[0]));
        col.addView(imp, Ui.lp(Ui.MATCH, Sx.dp(56)));
        col.addView(Sx.text(a, t("Copy a preset text first, then tap Import Preset.", "Salin teks preset dulu, lalu ketuk Import Preset."), 13, MUTED, false),
                Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 0));

        final ArrayList<Game> saved = new ArrayList<>();
        for (Game g : GameStore.games) if (GameGfx.texIndex(a, g) != GameGfx.TEX_OFF) saved.add(g);
        LinearLayout list = card();
        list.setPadding(Sx.dp(16), Sx.dp(16), Sx.dp(16), Sx.dp(16));
        if (saved.isEmpty()) {
            list.setGravity(Gravity.CENTER_HORIZONTAL);
            list.addView(icon(R.drawable.ic_s_game, TEXT, 44));
            list.addView(Sx.text(a, t("No saved presets yet", "Belum ada preset tersimpan"), 20, 0xFFFFFFFF, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 10, 0, 0));
            TextView hint = Sx.text(a, t("Open a game's Game Settings and choose Native or ANGLE to save a preset automatically.",
                    "Buka Game Settings sebuah game lalu pilih Native atau ANGLE agar preset tersimpan otomatis."), 15, TEXT, false);
            hint.setGravity(Gravity.CENTER);
            list.addView(hint, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 8, 0, 0));
        } else {
            for (final Game g : saved) {
                LinearLayout r = new LinearLayout(a);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(0, Sx.dp(8), 0, Sx.dp(8));
                LinearLayout tx = column();
                tx.addView(Sx.text(a, g.name, 18, 0xFFFFFFFF, true));
                tx.addView(Sx.text(a, t("Graphics: ", "Grafik: ") + GameGfx.TEX_NAMES[GameGfx.texIndex(a, g)] + " (ANGLE)", 14, MUTED, false));
                r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
                TextView del = Sx.text(a, t("Remove", "Hapus"), 15, accent(), true);
                del.setPadding(Sx.dp(10), Sx.dp(8), Sx.dp(4), Sx.dp(8));
                del.setOnClickListener(v -> {
                    if (!needAccess()) return;
                    GameGfx.setTexture(a, g, GameGfx.TEX_OFF, ok -> {
                        toast(ok ? t("Preset removed", "Preset dihapus") : t("Failed to apply", "Gagal menerapkan"));
                        if (dh[0] != null) dh[0].dismiss();
                        if (ok) showPresets();
                    });
                });
                r.addView(del);
                list.addView(r);
            }
        }
        col.addView(list, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));

        LinearLayout exp = new LinearLayout(a);
        exp.setGravity(Gravity.CENTER);
        exp.setBackground(round(0x00000000, 28, XzTheme.c(0xFF4A423E), 1.5f));
        exp.addView(icon(R.drawable.ic_s_share, TEXT, 20));
        exp.addView(Sx.text(a, "Export Preset", 16, TEXT, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        exp.setOnClickListener(v -> exportPreset());
        col.addView(exp, Sx.lpm(Ui.MATCH, Sx.dp(52), 0, 0, 14, 0, 0));
        dh[0] = sheet("Game Presets", t("Auto-saved settings per game, import & export", "Pengaturan tiap game tersimpan otomatis, bisa import dan export"), col);
    }

    private String presetJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("app", "xzrex");
        o.put("v", 1);
        o.put("booster", Booster.saved().name());
        JSONObject g = new JSONObject();
        for (Game x : GameStore.games) {
            int tx = GameGfx.texIndex(a, x);
            if (tx != GameGfx.TEX_OFF) g.put(x.pkg, new JSONObject().put("tex", tx));
        }
        o.put("games", g);
        return o.toString();
    }

    private void exportPreset() {
        try {
            Intent s = new Intent(Intent.ACTION_SEND);
            s.setType("text/plain");
            s.putExtra(Intent.EXTRA_TEXT, presetJson());
            a.startActivity(Intent.createChooser(s, "Export Preset"));
        } catch (Exception e) {
            toast(t("Cannot export the preset", "Gagal mengekspor preset"));
        }
    }

    private void importPreset(final Dialog host) {
        String txt = null;
        try {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData cd = cm == null ? null : cm.getPrimaryClip();
            if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) txt = cd.getItemAt(0).getText().toString();
        } catch (RuntimeException ignored) {
        }
        if (txt == null || txt.trim().isEmpty()) {
            toast(t("Clipboard is empty. Copy a preset first.", "Clipboard kosong. Salin preset dulu."));
            return;
        }
        try {
            JSONObject o = new JSONObject(txt.trim());
            if (!"xzrex".equals(o.optString("app"))) throw new JSONException("bukan preset Xzrex");
            final LinkedHashMap<String, Integer> m = new LinkedHashMap<>();
            JSONObject g = o.optJSONObject("games");
            if (g != null) {
                Iterator<String> it = g.keys();
                while (it.hasNext()) {
                    String pkg = it.next();
                    int tx = g.getJSONObject(pkg).optInt("tex", GameGfx.TEX_OFF);
                    if (pkg.matches("[A-Za-z0-9._]+") && tx >= 0 && tx <= GameGfx.TEX_OFF) m.put(pkg, tx);
                }
            }
            try {
                Booster.set(Booster.Mode.valueOf(o.optString("booster", "QUALITY")));
            } catch (IllegalArgumentException ignored) {
            }
            if (m.isEmpty()) {
                toast(t("Preset imported", "Preset diimpor"));
                if (host != null) host.dismiss();
                showPresets();
                return;
            }
            if (!needAccess()) return;
            new Thread(() -> {
                boolean ok = true;
                for (Map.Entry<String, Integer> e : m.entrySet()) ok &= GameGfx.applyTextureSync(a, e.getKey(), e.getValue());
                final boolean res = ok;
                a.runOnUiThread(() -> {
                    toast(res ? t("Preset imported", "Preset diimpor") : t("Failed to apply", "Gagal menerapkan"));
                    if (host != null) host.dismiss();
                    showPresets();
                });
            }, "xz-import").start();
        } catch (JSONException e) {
            toast(t("Invalid preset text", "Teks preset tidak valid"));
        }
    }

    private boolean needAccess() {
        if (Sh.ready2() || Perms.canSecure(a)) return true;
        toast(t("Needs Shizuku, ADB, Root, or the system settings permission", "Butuh Shizuku, ADB, Root, atau izin ubah pengaturan sistem"));
        return false;
    }

    // ------------------------------------------------------------------ Additional Settings

    private interface Res {
        void done(boolean ok);
    }

    private interface OnSwitch {
        void on(boolean now, Res r);
    }

    private void shell(final String cmd, final Res r) {
        if (!Sh.ready2()) {
            toast(t("Needs Shizuku, ADB, or Root", "Butuh Shizuku, ADB, atau Root"));
            r.done(false);
            return;
        }
        new Thread(() -> {
            String[] o = Sh.exec(cmd);
            final boolean ok = o != null && "0".equals(o[0]);
            a.runOnUiThread(() -> r.done(ok));
        }, "xz-set").start();
    }

    private void sysPut(String key, boolean on, Res r) {
        try {
            if (Settings.System.canWrite(a)) {
                r.done(Settings.System.putInt(a.getContentResolver(), key, on ? 1 : 0));
                return;
            }
        } catch (RuntimeException ignored) {
        }
        shell("settings put system " + key + " " + (on ? 1 : 0), r);
    }

    private boolean sysOn(String key) {
        try {
            return Settings.System.getInt(a.getContentResolver(), key, 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private View switchRow(String title, String sub, boolean on, final OnSwitch cb) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Sx.dp(14), 0, Sx.dp(14));
        LinearLayout tx = column();
        tx.addView(Sx.text(a, title, 19, 0xFFFFFFFF, true));
        tx.addView(Sx.text(a, sub, 14, MUTED, false), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        r.addView(tx, Sx.lpm(0, Ui.WRAP, 1, 0, 0, 12, 0));
        final PillSwitch s = new PillSwitch(a);
        s.setOn(on);
        final boolean[] st = {on};
        s.setOnClickListener(v -> {
            final boolean now = !st[0];
            st[0] = now;
            s.setOn(now);
            cb.on(now, ok -> {
                if (!ok) {
                    st[0] = !now;
                    s.setOn(!now);
                    toast(t("Failed to apply", "Gagal menerapkan"));
                }
            });
        });
        r.addView(s, Ui.lp(Sx.dp(52), Sx.dp(30)));
        return r;
    }

    private View divider() {
        View v = new View(a);
        v.setBackgroundColor(0xFF2E2826);
        return v;
    }

    private void showAdditional() {
        final LinearLayout col = column();
        LinearLayout sw = card();
        sw.setPadding(Sx.dp(18), Sx.dp(4), Sx.dp(18), Sx.dp(4));
        sw.addView(switchRow("Show Refresh Rate", t("show refresh rate for this screen", "tampilkan refresh rate layar ini"),
                sp.getBoolean("ov_refresh", false), (now, r) -> shell("service call SurfaceFlinger 1034 i32 " + (now ? 1 : 0), ok -> {
                    if (ok) sp.edit().putBoolean("ov_refresh", now).apply();
                    r.done(ok);
                })));
        sw.addView(divider(), Ui.lp(Ui.MATCH, 1));
        sw.addView(switchRow("Show Touch Coordinates", t("screen overlay displays current touches", "overlay layar menampilkan koordinat sentuhan"),
                sysOn("pointer_location"), (now, r) -> sysPut("pointer_location", now, r)));
        sw.addView(divider(), Ui.lp(Ui.MATCH, 1));
        sw.addView(switchRow("Show Touch", t("show touch effects when pressed", "tampilkan efek saat layar disentuh"),
                sysOn("show_touches"), (now, r) -> sysPut("show_touches", now, r)));
        col.addView(sw);

        final LinearLayout rc = card();
        rc.setPadding(Sx.dp(20), Sx.dp(20), Sx.dp(20), Sx.dp(20));
        rc.addView(Sx.text(a, "Choose Your Game Renderer", 20, 0xFFFFFFFF, true));
        final LinearLayout dd = column();
        rc.addView(dd, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        final boolean[] open = {false};
        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            dd.removeAllViews();
            final int sel = Math.max(0, Math.min(2, sp.getInt("renderer", 0)));
            final LinearLayout field = new LinearLayout(a);
            field.setGravity(Gravity.CENTER_VERTICAL);
            field.setPadding(Sx.dp(20), 0, Sx.dp(16), 0);
            field.setBackground(round(0x00000000, 16, open[0] ? accent() : XzTheme.c(0xFF5A524F), 1.5f));
            field.addView(Sx.text(a, RENDERER_NAMES[sel], 20, 0xFFFFFFFF, false), Ui.lp(0, Ui.WRAP, 1));
            ImageView ch = icon(R.drawable.ic_s_expand, TEXT, 26);
            ch.setRotation(open[0] ? 180f : 0f);
            field.addView(ch);
            field.setOnClickListener(v -> rendererMenu(field, sel, open, draw[0]));
            dd.addView(field, Ui.lp(Ui.MATCH, Sx.dp(64)));
        };
        draw[0].run();
        col.addView(rc, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        TextView foot = Sx.text(a, t("These additional settings are shortcuts to toggle features without opening Developer Options.",
                "Pengaturan tambahan ini adalah pintasan untuk mengaktifkan fitur tanpa membuka Opsi Pengembang."), 15, accent(), false);
        col.addView(foot, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 4));
        sheet(t("Additional Settings", "Pengaturan Tambahan"), null, col);
    }

    /** Menu pilihan renderer: popup melayang di atas kolom (bukan daftar di dalam kartu). */
    private void rendererMenu(final View field, int sel, final boolean[] open, final Runnable redraw) {
        LinearLayout menu = column();
        menu.setPadding(Sx.dp(8), Sx.dp(8), Sx.dp(8), Sx.dp(8));
        final PopupWindow[] pw = new PopupWindow[1];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean on = i == sel;
            LinearLayout it = new LinearLayout(a);
            it.setGravity(Gravity.CENTER_VERTICAL);
            it.setPadding(Sx.dp(16), 0, Sx.dp(16), 0);
            if (on) it.setBackground(round(dim(accent(), 0.5f), 16, 0, 0));
            if (on) it.addView(icon(R.drawable.ic_s_check, 0xFFFFFFFF, 24));
            it.addView(Sx.text(a, RENDERER_NAMES[i], 20, on ? 0xFFFFFFFF : TEXT, on), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, on ? 16 : 40, 0, 0, 0));
            it.setOnClickListener(v -> {
                pw[0].dismiss();
                setRenderer(idx, redraw);
            });
            menu.addView(it, Ui.lp(Ui.MATCH, Sx.dp(62)));
        }
        int w = field.getWidth();
        menu.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = menu.getMeasuredHeight();
        pw[0] = new PopupWindow(menu, w, h, true);
        pw[0].setBackgroundDrawable(round(0xFF262221, 20, 0, 0));
        pw[0].setElevation(Sx.dp(14));
        pw[0].setOutsideTouchable(true);
        pw[0].setOnDismissListener(() -> {
            open[0] = false;
            redraw.run();
        });
        open[0] = true;
        redraw.run();
        int[] loc = new int[2];
        field.getLocationInWindow(loc);
        pw[0].showAtLocation(field.getRootView(), Gravity.TOP | Gravity.START, loc[0], Math.max(Sx.dp(8), loc[1] - h - Sx.dp(8)));
    }

    private void setRenderer(final int idx, final Runnable redraw) {
        String v = RENDERER_VALUES[idx];
        shell("setprop debug.hwui.renderer " + (v.isEmpty() ? "\"\"" : v), ok -> {
            if (ok) sp.edit().putInt("renderer", idx).apply();
            else toast(t("Failed to apply", "Gagal menerapkan"));
            redraw.run();
        });
    }

    // ------------------------------------------------------------------ Language

    private static String systemLang() {
        String l = Locale.getDefault().getLanguage();
        return "in".equals(l) || "id".equals(l) ? "id" : "en";
    }

    private String langLabel() {
        String m = sp.getString("lang_mode", "sys");
        return "en".equals(m) ? "English" : "id".equals(m) ? "Bahasa Indonesia" : "System Default";
    }

    private void showLanguage() {
        final String[][] langs = {{"sys", "System Default"}, {"en", "English"}, {"id", "Bahasa Indonesia"}};
        final LinearLayout col = column();
        final EditText q = new EditText(a);
        q.setHint(t("Search language", "Cari bahasa"));
        q.setHintTextColor(MUTED);
        q.setTextColor(0xFFFFFFFF);
        q.setTextSize(17);
        q.setSingleLine(true);
        q.setBackground(null);
        LinearLayout sb = new LinearLayout(a);
        sb.setGravity(Gravity.CENTER_VERTICAL);
        sb.setBackground(round(CARD, 24, 0, 0));
        sb.setPadding(Sx.dp(18), 0, Sx.dp(14), 0);
        sb.addView(icon(R.drawable.ic_s_search, TEXT, 26));
        sb.addView(q, Sx.lpm(Ui.MATCH, Sx.dp(58), 0, 16, 0, 0, 0));
        col.addView(sb);
        final LinearLayout list = column();
        col.addView(list, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        final Dialog[] dh = new Dialog[1];
        final Runnable fill = () -> {
            list.removeAllViews();
            String f = q.getText().toString().trim().toLowerCase(Locale.ROOT);
            String cur = sp.getString("lang_mode", "sys");
            for (final String[] l : langs) {
                if (!f.isEmpty() && !l[1].toLowerCase(Locale.ROOT).contains(f)) continue;
                boolean on = l[0].equals(cur);
                LinearLayout r = new LinearLayout(a);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(Sx.dp(8), Sx.dp(20), Sx.dp(8), Sx.dp(20));
                r.addView(Sx.text(a, l[1], 19, on ? 0xFFFFFFFF : TEXT, on), Ui.lp(0, Ui.WRAP, 1));
                FrameLayout ring = new FrameLayout(a);
                GradientDrawable og = new GradientDrawable();
                og.setShape(GradientDrawable.OVAL);
                og.setStroke(Sx.dp(2), on ? accent() : 0xFFD8D0C8);
                ring.setBackground(og);
                if (on) {
                    View dot = new View(a);
                    GradientDrawable dg = new GradientDrawable();
                    dg.setShape(GradientDrawable.OVAL);
                    dg.setColor(accent());
                    dot.setBackground(dg);
                    ring.addView(dot, new FrameLayout.LayoutParams(Sx.dp(16), Sx.dp(16), Gravity.CENTER));
                }
                r.addView(ring, Ui.lp(Sx.dp(32), Sx.dp(32)));
                r.setOnClickListener(v -> {
                    String resolved = "sys".equals(l[0]) ? systemLang() : l[0];
                    sp.edit().putString("lang_mode", l[0]).putString("lang", resolved).apply();
                    if (dh[0] != null) dh[0].dismiss();
                    render();
                });
                list.addView(r);
            }
        };
        fill.run();
        q.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                fill.run();
            }
        });
        dh[0] = sheet(t("Language", "Bahasa"), null, col);
        if (dh[0].getWindow() != null) dh[0].getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
}
