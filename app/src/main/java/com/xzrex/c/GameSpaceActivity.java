package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * Xzrex Space: daftar game di kiri, info game dan tombol MULAI di kanan bawah, status di atas,
 * dengan wallpaper latar yang bisa diganti (tersimpan permanen di penyimpanan aplikasi).
 */
public class GameSpaceActivity extends XzActivity {
    private static final int REQ_LAUNCH = 1, REQ_WALL = 77;
    private static final String WALL_FILE = "gs_bg.jpg";
    // palet Activation Center: kartu gelap hangat, garis tipis, tombol merah datar
    private static final int C_CARD = XzTheme.c(0xE61C1716), C_STROKE = XzTheme.c(0xFF2A2220), C_BTN = XzTheme.c(0xFF2A2423), C_TXT = 0xFFE6DADA,
            C_MUT = 0xFF9A908C, RED_BTN = XzTheme.c(0xFFDC2626), ON_RED = XzTheme.c(0xFF2A0705);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout root, ui;
    private ImageView bgImage;
    private VideoView bgVideo;
    private android.media.MediaPlayer vp;
    private static final long MAX_VIDEO_MS = 30500L;
    private static final String VIDEO_FILE = "gs_bg.mp4";
    private View dim, embers;
    private TextView battTv, clockTv, tempTv, nameTv;
    private BatteryBar battBar;
    private SharedPreferences sp;
    private int idx, screenW, screenH;
    private Bitmap wall;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            int lvl = Ui.battLevel(GameSpaceActivity.this);
            battTv.setText(lvl + "%");
            battBar.setLevel(lvl);
            float t = Ui.battTemp(GameSpaceActivity.this);
            tempTv.setText(t > 0 ? Math.round(t) + "\u00b0" : "--");
            clockTv.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
            handler.postDelayed(this, 1000);
        }
    };

    private int dp(float v) {
        return Ui.dp(v);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Ui.immersive(this);
        if (GameStore.games.isEmpty()) {
            finish();
            return;
        }
        sp = getSharedPreferences("xzrex_cfg", MODE_PRIVATE);
        sp.edit().putBoolean("floating", true).apply();
        idx = Math.max(0, Math.min(getIntent().getIntExtra("idx", 0), GameStore.games.size() - 1));
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        screenW = Math.max(dm.widthPixels, dm.heightPixels);
        screenH = Math.min(dm.widthPixels, dm.heightPixels);

        root = new FrameLayout(this);
        root.setBackgroundResource(R.drawable.bg_space);
        embers = new Embers(this, R.drawable.ember);
        root.addView(embers, new FrameLayout.LayoutParams(-1, -1));
        bgImage = new ImageView(this);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(bgImage, new FrameLayout.LayoutParams(-1, -1));
        bgVideo = new VideoView(this);
        bgVideo.setVisibility(View.GONE);
        root.addView(bgVideo, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        dim = new View(this);
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        View scrimB = new View(this);
        GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xCC000000, 0x00000000});
        scrimB.setBackground(gb);
        root.addView(scrimB, new FrameLayout.LayoutParams(-1, (int) (screenH * 0.55f), Gravity.BOTTOM));
        ui = new FrameLayout(this);
        root.addView(ui, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        buildUi();
        applyWallpaper();
        applyDim();
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            ui.setPadding(sf[0] + dp(16), sf[1] + dp(10), sf[2] + dp(16), sf[3] + dp(12));
            return ins;
        });
        root.requestApplyInsets();
        playIntro();
    }

    /** Animasi pembuka Xzrex: taruh video di res/raw/xz_opening.mp4. Tap untuk melewati. */
    private void playIntro() {
        final int id = getResources().getIdentifier("xz_opening", "raw", getPackageName());
        if (id == 0) return;
        final FrameLayout layer = new FrameLayout(this);
        layer.setBackgroundColor(0xFF000000);
        layer.setClickable(true);
        final VideoView vv = new VideoView(this);
        layer.addView(vv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        root.addView(layer, new FrameLayout.LayoutParams(-1, -1));
        final Runnable done = () -> {
            try {
                vv.stopPlayback();
            } catch (Throwable ignored) {
            }
            root.removeView(layer);
        };
        vv.setOnCompletionListener(mp -> done.run());
        vv.setOnErrorListener((mp, what, extra) -> {
            done.run();
            return true;
        });
        layer.setOnClickListener(v -> done.run());
        vv.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + id));
        vv.start();
    }

    private int accent() {
        return PageHeader.accent(this) | 0xFF000000;
    }

    private int onAccent(int c) {
        double l = (0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255)) / 255.0;
        return l > 0.30 ? 0xFF1A0705 : 0xFFFFFFFF;
    }

    private TextView text(String t, float sp, int color, boolean bold) {
        return Ui.text(this, t, sp, color, bold);
    }

    private GradientDrawable round(int fill, float r, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (sw > 0) g.setStroke(Math.max(1, dp(sw)), stroke);
        return g;
    }

    private final ArrayList<FrameLayout> tiles = new ArrayList<>();
    private android.widget.HorizontalScrollView strip;
    private TextView heroSub, chipTime, chipVer, big;
    private boolean ind() {
        return "id".equals(getSharedPreferences("xzrex_cfg", MODE_PRIVATE).getString("lang", "id"));
    }

    private String t(String en, String id) {
        return ind() ? id : en;
    }

    private String texName(int i) {
        String[] en = {"Pixel", "Blurry", "Low", "Light", "ROG", "Normal"};
        String[] idn = {"Pixel", "Burik", "Rendah", "Ringan", "ROG", "Normal"};
        int k = Math.max(0, Math.min(en.length - 1, i));
        return t(en[k], idn[k]);
    }

    private String angleText() {
        int s = GameGfx.angleSupport(this);
        if (s == 2) return t("Detected", "Terdeteksi");
        if (s == 1) return t("Maybe, needs an ANGLE package on the system", "Mungkin, butuh paket ANGLE di sistem");
        return t("Not supported (Android below 10)", "Tidak didukung (Android di bawah 10)");
    }

    private String boosterDesc(Booster.Mode m) {
        switch (m) {
            case QUALITY:
                return t("Maximum quality. Floating Panel on, no RAM cleaning and no Do Not Disturb.", m.desc);
            case SAVER:
                return t("Saves battery and RAM. Cleans RAM before playing, Floating Panel off.", m.desc);
            case BALANCE:
                return t("Balanced. Cleans RAM before playing and Floating Panel on.", m.desc);
            default:
                return t("Maximum performance. Cleans RAM, force-stops other apps via Shizuku/ADB, Do Not Disturb (if permitted) and Floating Panel on.", m.desc);
        }
    }

    private void buildUi() {
        // ===== bar atas: tab Game / Game Settings di kiri, status di kanan =====
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView tabGame = text("Game Space", 24, 0xFFFFFFFF, true);
        top.addView(tabGame);
        top.addView(new View(this), Ui.lp(0, 1, 1));
        clockTv = text("00:00", 20, 0xFFFFFFFF, false);
        top.addView(clockTv);
        battBar = new BatteryBar(this);
        top.addView(battBar, Ui.lpm(dp(26), dp(12), 0, 18, 0, 0, 0));
        battTv = text("100%", 15, C_TXT, true);
        top.addView(battTv, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 6, 0, 0, 0));
        tempTv = text("--", 15, C_TXT, true);
        top.addView(tempTv, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 14, 0, 0, 0));
        top.addView(iconBtn(R.drawable.ic_close, v -> finish()), Ui.lpm(dp(40), dp(40), 0, 16, 0, 0, 0));
        ui.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        // ===== deret ikon game (yang dipilih membesar) + nama =====
        LinearLayout stripBox = new LinearLayout(this);
        stripBox.setOrientation(LinearLayout.VERTICAL);
        strip = new android.widget.HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.BOTTOM);
        tiles.clear();
        for (int k = 0; k < GameStore.games.size(); k++) {
            final int kk = k;
            FrameLayout t = new FrameLayout(this);
            t.setOnClickListener(v -> {
                if (kk == idx) play();
                else select(kk);
            });
            tiles.add(t);
            row.addView(t, Ui.lpm(dp(64), dp(64), 0, k == 0 ? 0 : 12, 0, 0, 0));
        }
        strip.addView(row);
        stripBox.addView(strip, Ui.lp(Ui.MATCH, Ui.WRAP));
        nameTv = text("", 20, 0xFFE6E6E6, false);
        nameTv.setSingleLine(true);
        stripBox.addView(nameTv, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 4, 10, 0, 0));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        sl.topMargin = dp(64);
        ui.addView(stripBox, sl);

        // ===== hero kiri bawah =====
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        TextView tag = text("Game", 12, 0xFFFFFFFF, true);
        tag.setPadding(dp(8), dp(3), dp(8), dp(3));
        tag.setBackground(round(0x00000000, 3, 0xFFFFFFFF, 1f));
        hero.addView(tag, Ui.lp(Ui.WRAP, Ui.WRAP));
        big = text("", 32, 0xFFFFFFFF, false);
        big.setShadowLayer(10, 0, 2, 0xAA000000);
        big.setSingleLine(true);
        big.setEllipsize(android.text.TextUtils.TruncateAt.END);
        big.setMaxWidth(dp(520));
        hero.addView(big, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 10, 0, 0));
        heroSub = text("", 15, 0xCCFFFFFF, false);
        hero.addView(heroSub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 2, 6, 0, 0));
        LinearLayout btns = new LinearLayout(this);
        TextView play = text(t("Play Game", "Main Game"), 18, 0xFFFFFFFF, true);
        play.setGravity(Gravity.CENTER);
        play.setBackground(round(accent(), 28, 0, 0));
        play.setOnClickListener(v -> play());
        btns.addView(play, new LinearLayout.LayoutParams(dp(190), dp(52)));
        TextView gs = text(t("Game Settings", "Pengaturan Game"), 18, 0xFFFFFFFF, true);
        gs.setGravity(Gravity.CENTER);
        gs.setBackground(round(0x66202020, 28, 0x55FFFFFF, 1.5f));
        gs.setOnClickListener(v -> showSettings());
        btns.addView(gs, Ui.lpm(dp(190), dp(52), 0, 12, 0, 0, 0));
        hero.addView(btns, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 18, 0, 0));
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        hl.bottomMargin = dp(8);
        ui.addView(hero, hl);

        // ===== kanan bawah: baris 1 = versi + waktu main, baris 2 = ikon Galeri + Settings =====
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.END);
        LinearLayout chips = new LinearLayout(this);
        chipTime = text("", 15, 0xFFFFFFFF, true);
        chipTime.setPadding(dp(14), dp(8), dp(14), dp(8));
        chipTime.setBackground(round(0x99000000, 12, 0, 0));
        chipVer = text("", 15, 0xFFFFFFFF, true);
        chipVer.setPadding(dp(14), dp(8), dp(14), dp(8));
        chipVer.setBackground(round(0x99000000, 12, 0, 0));
        chips.addView(chipVer);
        chips.addView(chipTime, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        side.addView(chips);
        LinearLayout feats = new LinearLayout(this);
        feats.setGravity(Gravity.CENTER_VERTICAL);
        View galeri = chipBtn(R.drawable.ic_wallpaper, "Galeri", v -> pickWallpaper());
        galeri.setOnLongClickListener(v -> {
            confirmRemoveWall();
            return true;
        });
        feats.addView(galeri, Ui.lp(dp(48), dp(40)));
        feats.addView(chipBtn(R.drawable.ic_settings, "Settings", v -> showSpaceSettings()), Ui.lpm(dp(48), dp(40), 0, 10, 0, 0, 0));
        side.addView(feats, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 10, 0, 0));
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        cl.bottomMargin = dp(14);
        ui.addView(side, cl);

        select(idx);
    }

    /** Main game terpilih. Grafik (ANGLE) sudah diterapkan saat dipilih di Game Settings, jadi tidak ada perubahan layar di sini. */
    private void play() {
        if (GameStore.lacks(180)) {
            LowEnergySheet.show(this, 180);
            return;
        }
        doLaunch();
    }

    private void doLaunch() {
        startActivityForResult(LaunchActivity.intent(this, idx, false, 180), REQ_LAUNCH);
    }

    private void showSettings() {
        if (GameStore.games.isEmpty()) return;
        final Game cg = GameStore.games.get(idx);
        if (false && !Sh.ready2()) {
            ActivationCenter.show(this);
            return;
        }
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(0xF21C1716, 22, C_STROKE, 1.5f));
        c.setPadding(dp(22), dp(20), dp(22), dp(18));
        c.addView(text(t("Game Settings", "Pengaturan Game"), 22, 0xFFFFFFFF, true));
        c.addView(text(cg.name, 14, C_MUT, false));
        c.addView(text(t("Game Graphics", "Grafik Game"), 16, C_TXT, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 14, 0, 2));
        c.addView(text(t("Textures via ANGLE: slide left for blurrier textures. Does not change resolution or DPI.", "Tekstur lewat ANGLE: geser ke kiri supaya makin burik. Tidak mengubah resolusi maupun DPI."), 13, C_MUT, false));
        int sup = GameGfx.angleSupport(this);
        c.addView(text(t("ANGLE support: ", "Dukungan ANGLE: ") + angleText(), 13, sup == 2 ? 0xFF4CD964 : sup == 1 ? 0xFFE0A21B : XzTheme.c(0xFFE8281C), true),
                Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        LinearLayout sRow = new LinearLayout(this);
        sRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView val = text(texName(GameGfx.texIndex(this, cg)), 20, accent(), true);
        val.setGravity(Gravity.END);
        final StepBar sb = new StepBar(this, GameGfx.TEX_NAMES.length, GameGfx.texIndex(this, cg), accent());
        final TextView info = text("", 13, C_MUT, false);
        final Runnable upd = () -> {
            int cur = GameGfx.texIndex(this, cg);
            sb.setStep(cur);
            val.setText(texName(cur));
            info.setText(cur >= GameGfx.TEX_OFF ? t("Normal: original textures, ANGLE is off for this game.", "Normal: tekstur asli, ANGLE dimatikan untuk game ini.")
                    : t("ANGLE is on. The game is force-closed when the level changes and applied the next time it opens.", "ANGLE aktif. Game ini ditutup paksa saat tingkat diubah, lalu terbaca saat dibuka lagi."));
        };
        upd.run();
        sb.setListener(i -> GameGfx.setTexture(this, cg, i, ok -> {
            if (!ok) android.widget.Toast.makeText(this, t("Failed to apply (check Shizuku/ADB/Root)", "Gagal menerapkan (cek Shizuku/ADB/Root)"), android.widget.Toast.LENGTH_SHORT).show();
            upd.run();
        }));
        sRow.addView(sb, Ui.lp(0, Ui.WRAP, 1));
        sRow.addView(val, new LinearLayout.LayoutParams(dp(110), -2));
        c.addView(sRow, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0));
        c.addView(info, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        LinearLayout act = new LinearLayout(this);
        TextView reset = text(t("Reset graphics", "Reset grafik"), 15, 0xFFFFFFFF, true);
        reset.setGravity(Gravity.CENTER);
        reset.setBackground(round(C_BTN, 22, 0, 0));
        reset.setOnClickListener(v -> GameGfx.setTexture(this, cg, GameGfx.TEX_OFF, ok -> {
            android.widget.Toast.makeText(this, ok ? t("Graphics restored to Normal", "Grafik dikembalikan ke Normal") : t("Failed to restore (check Shizuku/ADB/Root)", "Gagal mengembalikan (cek Shizuku/ADB/Root)"), android.widget.Toast.LENGTH_SHORT).show();
            upd.run();
        }));
        TextView close = text(t("Close", "Tutup"), 15, 0xFFFFFFFF, true);
        close.setGravity(Gravity.CENTER);
        close.setBackground(round(accent(), 22, 0, 0));
        close.setOnClickListener(v -> d.dismiss());
        act.addView(reset, Ui.lpm(0, dp(44), 1, 0, 0, 6, 0));
        act.addView(close, Ui.lpm(0, dp(44), 1, 6, 0, 0, 0));
        c.addView(act, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        d.setContentView(c);
        styleDialog(d, 0.7f);
        d.show();
    }

    private android.content.SharedPreferences cfg() {
        return getSharedPreferences("xzrex_cfg", MODE_PRIVATE);
    }

    /** Tombol ikon saja (tanpa teks) supaya tidak terpotong di layar sempit. */
    private View chipBtn(int res, String desc, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(round(0x99000000, 12, 0, 0));
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(0xFFFFFFFF);
        f.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        f.setContentDescription(desc);
        f.setOnClickListener(l);
        return f;
    }

    private void styleDialog(Dialog d, float widthFrac) {
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout((int) (screenW * widthFrac), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
        }
    }

    /** Booster: pilih mode. Tiap kartu langsung mengganti mode lalu menampilkan dialog penjelasan mode itu. */
    private void showBooster() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(0xF21C1716, 22, C_STROKE, 1.5f));
        c.setPadding(dp(22), dp(20), dp(22), dp(18));
        c.addView(text("Booster", 22, 0xFFFFFFFF, true));
        c.addView(text(t("Choose a mode. It applies when you press Play Game.", "Pilih mode. Mode berlaku saat Play Game."), 13, C_MUT, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
        final LinearLayout cards = new LinearLayout(this);
        final Runnable[] rb = new Runnable[1];
        rb[0] = () -> {
            cards.removeAllViews();
            Booster.Mode cur = Booster.current();
            boolean first = true;
            for (final Booster.Mode m : Booster.Mode.values()) {
                if (m.privileged && !Sh.ready2()) continue;
                boolean sel = m == cur;
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setGravity(Gravity.CENTER_HORIZONTAL);
                card.setPadding(dp(8), dp(14), dp(8), dp(14));
                card.setBackground(round(sel ? 0x33FFFFFF : 0x66202020, 16, sel ? accent() : C_STROKE, sel ? 2f : 1f));
                ImageView iv = new ImageView(this);
                iv.setImageResource(m.icon);
                iv.setColorFilter(sel ? accent() : C_TXT);
                card.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));
                card.addView(text(m.label, 15, sel ? accent() : 0xFFFFFFFF, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 8, 0, 0));
                TextView st = text(sel ? t("Active", "Aktif") : t("Tap to select", "Ketuk untuk pilih"), 11, C_MUT, false);
                st.setGravity(Gravity.CENTER);
                card.addView(st, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
                card.setOnClickListener(v -> {
                    Booster.set(m);
                    rb[0].run();
                    Dlg.show(this, "Booster", t("Mode ", "Mode ") + m.label, boosterDesc(m), t("Close", "Tutup"), "OK", null);
                });
                cards.addView(card, Ui.lpm(0, Ui.WRAP, 1, first ? 0 : 10, 0, 0, 0));
                first = false;
            }
        };
        rb[0].run();
        c.addView(cards, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        TextView close = text(t("Close", "Tutup"), 15, 0xFFFFFFFF, true);
        close.setGravity(Gravity.CENTER);
        close.setBackground(round(accent(), 22, 0, 0));
        close.setOnClickListener(v -> d.dismiss());
        c.addView(close, Ui.lpm(Ui.MATCH, dp(44), 0, 0, 16, 0, 0));
        d.setContentView(c);
        styleDialog(d, 0.7f);
        d.show();
    }

    private interface OnToggle {
        void on(boolean v);
    }

    /** Baris dengan saklar segi enam (PillSwitch) yang sama seperti Game Detect. */
    private View switchRow(String title, String desc, boolean on, final OnToggle cb) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(text(title, 16, 0xFFFFFFFF, true));
        t.addView(text(desc, 12, C_MUT, false));
        r.addView(t, Ui.lpm(0, Ui.WRAP, 1, 0, 0, 12, 0));
        final PillSwitch s = new PillSwitch(this);
        s.setOn(on);
        final boolean[] st = {on};
        s.setOnClickListener(v -> {
            st[0] = !st[0];
            s.setOn(st[0]);
            cb.on(st[0]);
        });
        r.addView(s, Ui.lp(dp(42), dp(24)));
        return r;
    }

    /** Pengaturan Game Space (bukan per game): suara video wallpaper, efek partikel, hapus wallpaper. */
    private void showSpaceSettings() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(0xF21C1716, 22, C_STROKE, 1.5f));
        c.setPadding(dp(22), dp(20), dp(22), dp(18));
        c.addView(text(t("Game Space Settings", "Pengaturan Game Space"), 22, 0xFFFFFFFF, true));
        c.addView(switchRow(t("Wallpaper video sound", "Suara video wallpaper"), t("Play sound when the wallpaper is a video.", "Putar suara saat wallpaper berupa video."), cfg().getBoolean("gs_sound", false), on -> {
            cfg().edit().putBoolean("gs_sound", on).apply();
            if (vp != null) {
                try {
                    float v = on ? 1f : 0f;
                    vp.setVolume(v, v);
                } catch (IllegalStateException ignored) {
                }
            }
        }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        c.addView(switchRow(t("Particle effect", "Efek partikel"), t("Fire embers in the background when there is no wallpaper.", "Percikan api di latar saat tidak ada wallpaper."), cfg().getBoolean("gs_embers", true), on -> {
            cfg().edit().putBoolean("gs_embers", on).apply();
            boolean hasWall = videoFile().exists() || wallFile().exists();
            embers.setVisibility(!hasWall && on ? View.VISIBLE : View.GONE);
        }), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        LinearLayout act = new LinearLayout(this);
        TextView del = text(t("Remove wallpaper", "Hapus wallpaper"), 15, 0xFFFFFFFF, true);
        del.setGravity(Gravity.CENTER);
        del.setBackground(round(C_BTN, 22, 0, 0));
        del.setOnClickListener(v -> {
            d.dismiss();
            confirmRemoveWall();
        });
        TextView close = text(t("Close", "Tutup"), 15, 0xFFFFFFFF, true);
        close.setGravity(Gravity.CENTER);
        close.setBackground(round(accent(), 22, 0, 0));
        close.setOnClickListener(v -> d.dismiss());
        act.addView(del, Ui.lpm(0, dp(44), 1, 0, 0, 6, 0));
        act.addView(close, Ui.lpm(0, dp(44), 1, 6, 0, 0, 0));
        c.addView(act, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 18, 0, 0));
        d.setContentView(c);
        styleDialog(d, 0.55f);
        d.show();
    }

    private View iconBtn(int res, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(round(C_BTN, 22, 0, 0));
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(C_TXT);
        f.addView(iv, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        f.setOnClickListener(l);
        return f;
    }

    private void select(int i) {
        if (GameStore.games.isEmpty()) return;
        idx = Math.max(0, Math.min(i, GameStore.games.size() - 1));
        Game g = GameStore.games.get(idx);
        for (int k = 0; k < tiles.size(); k++) {
            FrameLayout t = tiles.get(k);
            boolean sel = k == idx;
            int sz = dp(sel ? 88 : 64);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) t.getLayoutParams();
            lp.width = sz;
            lp.height = sz;
            t.setLayoutParams(lp);
            t.removeAllViews();
            t.setPadding(dp(sel ? 4 : 0), dp(sel ? 4 : 0), dp(sel ? 4 : 0), dp(sel ? 4 : 0));
            t.setBackground(round(sel ? 0x33FFFFFF : 0x00000000, 16, sel ? 0xFFE6E6E6 : 0x00000000, 2.5f));
            t.setClipToOutline(true);
            t.setAlpha(sel ? 1f : 0.8f);
            t.addView(Ui.iconPx(this, GameStore.games.get(k), dp(sel ? 128 : 96)), new FrameLayout.LayoutParams(-1, -1));
        }
        nameTv.setText(g.name);
        big.setText(g.name);
        String played = g.minutes <= 0 ? t("Never played", "Belum pernah dimainkan") : t("Played ", "Dimainkan ") + g.time();
        heroSub.setText(played);
        chipVer.setText("v" + Ui.ver(this, g.pkg));
        chipTime.setText(g.timeLabel());
        final View sel = tiles.get(idx);
        strip.post(() -> strip.smoothScrollTo(Math.max(0, sel.getLeft() - dp(24)), 0));
    }

    // ------------------------------------------------------------------ wallpaper

    private File wallFile() {
        return new File(getFilesDir(), WALL_FILE);
    }

    private File videoFile() {
        return new File(getFilesDir(), VIDEO_FILE);
    }

    private void applyWallpaper() {
        File vf = videoFile();
        if (vf.exists()) {
            bgImage.setImageBitmap(null);
            if (wall != null) {
                wall.recycle();
                wall = null;
            }
            embers.setVisibility(View.GONE);
            bgVideo.setVisibility(View.VISIBLE);
            bgVideo.setOnPreparedListener(mp -> {
                vp = mp;
                mp.setLooping(true);
                float vol = cfg().getBoolean("gs_sound", false) ? 1f : 0f;
                mp.setVolume(vol, vol);
                float vw = mp.getVideoWidth(), vh = mp.getVideoHeight();
                if (vw > 0 && vh > 0) {
                    float s = Math.max(screenW / vw, screenH / vh);
                    bgVideo.setLayoutParams(new FrameLayout.LayoutParams(Math.round(vw * s), Math.round(vh * s), Gravity.CENTER));
                }
                bgVideo.start();
            });
            bgVideo.setOnErrorListener((mp, what, extra) -> {
                vf.delete();
                bgVideo.setVisibility(View.GONE);
                applyWallpaper();
                return true;
            });
            bgVideo.setVideoPath(vf.getAbsolutePath());
            return;
        }
        bgVideo.stopPlayback();
        vp = null;
        bgVideo.setVisibility(View.GONE);
        File f = wallFile();
        Bitmap nb = null;
        if (f.exists()) {
            try {
                nb = BitmapFactory.decodeFile(f.getAbsolutePath());
            } catch (Throwable ignored) {
            }
        }
        bgImage.setImageBitmap(nb);
        if (wall != null && wall != nb) wall.recycle();
        wall = nb;
        embers.setVisibility(nb == null && cfg().getBoolean("gs_embers", true) ? View.VISIBLE : View.GONE);
    }

    private void confirmRemoveWall() {
        if (!videoFile().exists() && !wallFile().exists()) {
            toast(t("No wallpaper yet", "Belum ada wallpaper"));
            return;
        }
        Dlg.show(this, t("Wallpaper", "Wallpaper"), t("Remove wallpaper", "Hapus wallpaper"), t("The image or video wallpaper will be removed and the look returns to default.", "Wallpaper gambar atau video akan dihapus dan tampilan kembali ke default."),
                t("Cancel", "Batal"), t("Remove", "Hapus"), () -> {
                    videoFile().delete();
                    wallFile().delete();
                    applyWallpaper();
                });
    }

    private void toast(String m) {
        android.widget.Toast.makeText(this, m, android.widget.Toast.LENGTH_LONG).show();
    }

    /** Pilih gambar atau video. Video harus 30 detik atau kurang. */
    private void handleWall(final Uri uri) {
        String mime = getContentResolver().getType(uri);
        if (mime != null && mime.startsWith("video/")) saveVideo(uri);
        else saveWallpaper(uri);
    }

    private void saveVideo(final Uri uri) {
        new Thread(() -> {
            String err = null;
            try {
                android.media.MediaMetadataRetriever r = new android.media.MediaMetadataRetriever();
                r.setDataSource(this, uri);
                String ds = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                r.release();
                long ms = ds == null ? 0 : Long.parseLong(ds);
                if (ms <= 0) {
                    err = t("Video cannot be read", "Video tidak bisa dibaca");
                } else if (ms > MAX_VIDEO_MS) {
                    err = t("Video is limited to 30 seconds (this one is " + Math.round(ms / 1000f) + " s)", "Video maksimal 30 detik (video ini " + Math.round(ms / 1000f) + " detik)");
                } else {
                    File tmp = new File(getFilesDir(), VIDEO_FILE + ".tmp");
                    InputStream in = getContentResolver().openInputStream(uri);
                    FileOutputStream out = new FileOutputStream(tmp);
                    byte[] buf = new byte[64 * 1024];
                    long total = 0;
                    int n;
                    while (in != null && (n = in.read(buf)) > 0) {
                        total += n;
                        if (total > 200L * 1024 * 1024) {
                            err = t("Video is too large (max 200 MB)", "Ukuran video terlalu besar (maks 200 MB)");
                            break;
                        }
                        out.write(buf, 0, n);
                    }
                    out.close();
                    if (in != null) in.close();
                    if (err == null) {
                        videoFile().delete();
                        if (!tmp.renameTo(videoFile())) err = t("Failed to save video", "Gagal menyimpan video");
                        else wallFile().delete();
                    }
                    if (err != null) tmp.delete();
                }
            } catch (Throwable t) {
                err = t("Failed to load video", "Gagal memuat video");
            }
            final String e = err;
            handler.post(() -> {
                if (e != null) toast(e);
                else applyWallpaper();
            });
        }, "xz-wallv").start();
    }

    private void applyDim() {
        int pct = Math.max(0, Math.min(80, sp.getInt("gs_dim", 25)));
        dim.setBackgroundColor(Color.argb(Math.round(pct * 2.55f), 0, 0, 0));
    }

    /** Langsung ke pemilih galeri (Google Foto / photo picker). Tahan lama tombolnya untuk menghapus wallpaper. */
    private void pickWallpaper() {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 33) {
                i = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES);
            } else {
                i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
                i.addCategory(Intent.CATEGORY_OPENABLE);
            }
            startActivityForResult(i, REQ_WALL);
        } catch (RuntimeException e) {
            toast(t("Cannot open gallery", "Tidak bisa membuka galeri"));
        }
    }

    /** Baca gambar pilihan, kecilkan ke sekitar resolusi layar, simpan sebagai gs_bg.jpg. */
    private void saveWallpaper(final Uri uri) {
        new Thread(() -> {
            boolean ok = false;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                InputStream in = getContentResolver().openInputStream(uri);
                BitmapFactory.decodeStream(in, null, o);
                if (in != null) in.close();
                int sample = 1;
                while (o.outWidth / (sample * 2) >= screenW && o.outHeight / (sample * 2) >= screenH) sample *= 2;
                BitmapFactory.Options d = new BitmapFactory.Options();
                d.inSampleSize = sample;
                in = getContentResolver().openInputStream(uri);
                Bitmap bm = BitmapFactory.decodeStream(in, null, d);
                if (in != null) in.close();
                if (bm != null) {
                    File tmp = new File(getFilesDir(), WALL_FILE + ".tmp");
                    FileOutputStream out = new FileOutputStream(tmp);
                    bm.compress(Bitmap.CompressFormat.JPEG, 90, out);
                    out.close();
                    bm.recycle();
                    ok = tmp.renameTo(wallFile());
                    if (!ok) {
                        wallFile().delete();
                        ok = tmp.renameTo(wallFile());
                    }
                }
            } catch (Throwable ignored) {
            }
            if (ok) videoFile().delete();
            final boolean done = ok;
            handler.post(() -> {
                if (done) applyWallpaper();
            });
        }, "xz-wall").start();
    }

    private TextView pill(String s, boolean primary) {
        int acc = PageHeader.accent(this) | 0xFF000000;
        TextView t = text(s, 15, primary ? 0xFFFFFFFF : 0xFFE6E0DC, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(primary ? round(acc, 24, 0, 0) : round(0x00000000, 24, 0x55FFFFFF, 1.5f));
        return t;
    }

    // ------------------------------------------------------------------ siklus

    @Override
    protected void onResume() {
        super.onResume();
        if (ui == null) return;
        Ui.immersive(this);
        GameGfx.restoreIfStale(this);
        if (bgVideo != null && bgVideo.getVisibility() == View.VISIBLE) bgVideo.start();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (bgVideo != null && bgVideo.isPlaying()) bgVideo.pause();
        handler.removeCallbacks(ticker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        vp = null;
        if (bgVideo != null) bgVideo.stopPlayback();
        if (bgImage != null) bgImage.setImageBitmap(null);
        if (wall != null) {
            wall.recycle();
            wall = null;
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_LAUNCH) {
            if (res == RESULT_OK) finish();
        } else if (req == REQ_WALL && res == RESULT_OK && data != null && data.getData() != null) {
            handleWall(data.getData());
        }
    }
}
