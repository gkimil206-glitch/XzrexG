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
 * Space Aurora Hub: Antarmuka Game Space sesuai tata letak Space Aurora.
 * Menggunakan ImageView resmi (tanpa teks simbol/emoji), dan warna aksen tema dinamis (XzTheme / PageHeader.accent).
 */
public class GameSpaceActivity extends XzActivity {
    private static final int REQ_LAUNCH = 1, REQ_PHOTO = 77, REQ_VIDEO = 78;
    private static final String WALL_FILE = "gs_bg.jpg";
    private static final String VIDEO_FILE = "gs_bg.mp4";
    private static final long MAX_VIDEO_MS = 30500L;

    private static final int CARD_BG = 0xF2141519;
    private static final int CARD_STROKE = 0x26FFFFFF;
    private static final int TEXT_MUTED = 0xFF9A9CA3;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout root, ui;
    private ImageView bgImage;
    private VideoView bgVideo;
    private android.media.MediaPlayer vp;
    private View dim, embers;
    private TextView battTv, clockTv, nameTv, gameTitleBig;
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
            clockTv.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
            handler.postDelayed(this, 1000);
        }
    };

    private int dp(float v) {
        return Ui.dp(v);
    }

    private int accent() {
        return PageHeader.accent(this) | 0xFF000000;
    }

    private GradientDrawable round(int fill, float r, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (sw > 0) g.setStroke(Math.max(1, dp(sw)), stroke);
        return g;
    }

    private TextView text(String t, float sp, int color, boolean bold) {
        return Ui.text(this, t, sp, color, bold);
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
        GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xDD000000, 0x00000000});
        scrimB.setBackground(gb);
        root.addView(scrimB, new FrameLayout.LayoutParams(-1, (int) (screenH * 0.65f), Gravity.BOTTOM));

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
    }

    private final ArrayList<FrameLayout> tiles = new ArrayList<>();

    private void buildUi() {
        ui.removeAllViews();

        // 1. Header Atas: SPACE AURORA [Jam] [Baterai] [EXIT]
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = text("SPACE AURORA", 17, 0xFFFFFFFF, true);
        top.addView(title);

        clockTv = text("00:00", 15, 0xCCFFFFFF, false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.leftMargin = dp(14);
        top.addView(clockTv, clp);

        battBar = new BatteryBar(this);
        LinearLayout.LayoutParams bbp = new LinearLayout.LayoutParams(dp(22), dp(11));
        bbp.leftMargin = dp(12);
        top.addView(battBar, bbp);

        battTv = text("100%", 13, 0xCCFFFFFF, true);
        LinearLayout.LayoutParams btp = new LinearLayout.LayoutParams(-2, -2);
        btp.leftMargin = dp(5);
        top.addView(battTv, btp);

        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView exitBtn = text("EXIT", 13, 0xFFFFFFFF, true);
        exitBtn.setGravity(Gravity.CENTER);
        exitBtn.setPadding(dp(16), dp(6), dp(16), dp(6));
        exitBtn.setBackground(round(0x44222B25, 14, CARD_STROKE, 1f));
        exitBtn.setOnClickListener(v -> finish());
        top.addView(exitBtn);

        ui.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        // 2. Kiri Tengah: Mini Launcher Card Game Aktif
        LinearLayout leftBox = new LinearLayout(this);
        leftBox.setOrientation(LinearLayout.HORIZONTAL);
        leftBox.setGravity(Gravity.CENTER_VERTICAL);
        leftBox.setPadding(dp(12), dp(8), dp(16), dp(8));
        leftBox.setBackground(round(0xBB141519, 18, CARD_STROKE, 1f));

        FrameLayout iconFrame = new FrameLayout(this);
        tiles.clear();
        for (int k = 0; k < GameStore.games.size(); k++) {
            final int kk = k;
            FrameLayout t = new FrameLayout(this);
            t.setOnClickListener(v -> select((kk + 1) % GameStore.games.size()));
            tiles.add(t);
            if (k == idx) {
                iconFrame.addView(t, new FrameLayout.LayoutParams(dp(44), dp(44)));
            }
        }
        leftBox.addView(iconFrame, new LinearLayout.LayoutParams(dp(44), dp(44)));

        nameTv = text("", 15, 0xFFFFFFFF, true);
        nameTv.setSingleLine(true);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
        nlp.leftMargin = dp(12);
        leftBox.addView(nameTv, nlp);

        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL);
        llp.leftMargin = dp(4);
        ui.addView(leftBox, llp);

        // 3. Kanan Bawah: Nama Game, Tombol Start Game (Warna Tema), & 3 Tombol Gambar [Add] [Wallpaper] [Settings]
        LinearLayout rightBottom = new LinearLayout(this);
        rightBottom.setOrientation(LinearLayout.VERTICAL);
        rightBottom.setGravity(Gravity.END);

        gameTitleBig = text("Free Fire", 24, 0xFFFFFFFF, true);
        rightBottom.addView(gameTitleBig);

        TextView startBtn = text("Start Game", 16, 0xFFFFFFFF, true);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setPadding(dp(28), dp(12), dp(28), dp(12));
        startBtn.setBackground(round(accent(), 16, 0, 0));
        startBtn.setOnClickListener(v -> play());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.topMargin = dp(10);
        rightBottom.addView(startBtn, slp);

        // Deret 3 tombol aksi gambar resmi: ic_plus, ic_wallpaper, ic_settings
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        View addGameBtn = imageBtn(R.drawable.ic_plus, v -> showAddAppsDialog());
        actions.addView(addGameBtn);

        View bgBtn = imageBtn(R.drawable.ic_wallpaper, v -> showCustomBackgroundDialog());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(40), dp(40));
        blp.leftMargin = dp(8);
        actions.addView(bgBtn, blp);

        View setBtn = imageBtn(R.drawable.ic_settings, v -> showAdvancedSettingsDialog());
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(dp(40), dp(40));
        stlp.leftMargin = dp(8);
        actions.addView(setBtn, stlp);

        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.topMargin = dp(12);
        rightBottom.addView(actions, alp);

        FrameLayout.LayoutParams rbp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        rbp.bottomMargin = dp(8);
        ui.addView(rightBottom, rbp);

        select(idx);
    }

    private View imageBtn(int drawableRes, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(round(0xBB1E1F24, 14, CARD_STROKE, 1f));
        ImageView iv = new ImageView(this);
        iv.setImageResource(drawableRes);
        iv.setColorFilter(0xFFFFFFFF);
        f.addView(iv, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        f.setOnClickListener(l);
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return f;
    }

    private void select(int i) {
        if (GameStore.games.isEmpty()) return;
        idx = Math.max(0, Math.min(i, GameStore.games.size() - 1));
        Game g = GameStore.games.get(idx);

        if (idx < tiles.size()) {
            FrameLayout t = tiles.get(idx);
            t.removeAllViews();
            t.addView(Ui.iconPx(this, g, dp(44)), new FrameLayout.LayoutParams(-1, -1));
        }

        nameTv.setText(g.name);
        gameTitleBig.setText(g.name);
    }

    private void play() {
        if (GameStore.lacks(180)) {
            toast("Game Space membutuhkan izin");
            return;
        }
        if (idx < 0 || idx >= GameStore.games.size()) return;
        Game g = GameStore.games.get(idx);
        Intent intent = getPackageManager().getLaunchIntentForPackage(g.pkg);
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivityForResult(intent, REQ_LAUNCH);
        } else {
            toast("Gagal meluncurkan " + g.name);
        }
    }

    // ================= Dialog 1: CUSTOM BACKGROUNDS =================
    private void showCustomBackgroundDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setBackground(round(CARD_BG, 24, (accent() & 0xFFFFFF) | 0x40000000, 1.5f));
        c.setPadding(dp(24), dp(20), dp(24), dp(20));

        TextView resInfo = text("Recommended Image resolution\n2433x1080 20:9", 12, TEXT_MUTED, false);
        resInfo.setGravity(Gravity.CENTER);
        c.addView(resInfo);

        // Saklar Save Permanently
        LinearLayout permRow = new LinearLayout(this);
        permRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout permText = new LinearLayout(this);
        permText.setOrientation(LinearLayout.VERTICAL);
        permText.addView(text("Save Permanently", 14, 0xFFFFFFFF, true));
        permText.addView(text("Keep background after app reinstall", 11, TEXT_MUTED, false));
        permRow.addView(permText, new LinearLayout.LayoutParams(0, -2, 1f));

        final PillSwitch ps = new PillSwitch(this);
        ps.setOn(sp.getBoolean("gs_perm_wall", true));
        ps.setOnClickListener(v -> {
            boolean cur = !sp.getBoolean("gs_perm_wall", true);
            sp.edit().putBoolean("gs_perm_wall", cur).apply();
            ps.setOn(cur);
        });
        permRow.addView(ps, new LinearLayout.LayoutParams(dp(42), dp(24)));
        LinearLayout.LayoutParams prp = new LinearLayout.LayoutParams(-1, -2);
        prp.topMargin = dp(14);
        c.addView(permRow, prp);

        // Tombol Choose Photo
        TextView btnPhoto = dialogBtn("Choose Photo", accent(), 0xFFFFFFFF);
        btnPhoto.setOnClickListener(v -> {
            d.dismiss();
            pickMedia("image/*", REQ_PHOTO);
        });
        LinearLayout.LayoutParams bpp = new LinearLayout.LayoutParams(-1, dp(44));
        bpp.topMargin = dp(14);
        c.addView(btnPhoto, bpp);

        // Tombol Choose Video
        TextView btnVideo = dialogBtn("Choose Video", accent(), 0xFFFFFFFF);
        btnVideo.setOnClickListener(v -> {
            d.dismiss();
            pickMedia("video/*", REQ_VIDEO);
        });
        LinearLayout.LayoutParams bvp = new LinearLayout.LayoutParams(-1, dp(44));
        bvp.topMargin = dp(10);
        c.addView(btnVideo, bvp);

        // Tombol Reset Default
        TextView btnReset = dialogBtn("Reset Default", 0xFF2B2D33, 0xFFE0E0E0);
        btnReset.setOnClickListener(v -> {
            d.dismiss();
            confirmRemoveWall();
        });
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(-1, dp(44));
        brp.topMargin = dp(10);
        c.addView(btnReset, brp);

        TextView cancelText = text("Tap anywhere to cancel", 11, TEXT_MUTED, false);
        LinearLayout.LayoutParams ctp = new LinearLayout.LayoutParams(-2, -2);
        ctp.topMargin = dp(14);
        c.addView(cancelText, ctp);

        d.setContentView(c);
        styleDialog(d, 0.48f);
        d.show();
    }

    private TextView dialogBtn(String title, int bg, int fg) {
        TextView tv = text(title, 14, fg, true);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(round(bg, 14, 0, 0));
        return tv;
    }

    // ================= Dialog 2: MANAGE GAME LIBRARY (Add Apps) =================
    private void showAddAppsDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(round(CARD_BG, 24, (accent() & 0xFFFFFF) | 0x40000000, 1.5f));
        root.setPadding(dp(20), dp(18), dp(20), dp(18));

        // Header: Back icon (ic_left) + Add Apps + Search icon (ic_search)
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);

        ImageView backIv = new ImageView(this);
        backIv.setImageResource(R.drawable.ic_left);
        backIv.setColorFilter(0xFFFFFFFF);
        backIv.setOnClickListener(v -> d.dismiss());
        head.addView(backIv, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView title = text("Add Apps", 17, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = dp(12);
        head.addView(title, tlp);

        ImageView searchIv = new ImageView(this);
        searchIv.setImageResource(R.drawable.ic_search);
        searchIv.setColorFilter(TEXT_MUTED);
        head.addView(searchIv, new LinearLayout.LayoutParams(dp(22), dp(22)));

        root.addView(head);

        // Daftar Game
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < GameStore.games.size(); i++) {
            Game g = GameStore.games.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));

            row.addView(Ui.iconPx(this, g, dp(38)), new LinearLayout.LayoutParams(dp(38), dp(38)));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(text(g.name, 14, 0xFFFFFFFF, true));
            info.addView(text(g.pkg, 11, TEXT_MUTED, false));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1f);
            ilp.leftMargin = dp(12);
            row.addView(info, ilp);

            // Badge Added dengan icon check
            LinearLayout badge = new LinearLayout(this);
            badge.setGravity(Gravity.CENTER_VERTICAL);
            badge.setBackground(round(accent(), 12, 0, 0));
            badge.setPadding(dp(10), dp(5), dp(12), dp(5));

            ImageView checkIv = new ImageView(this);
            checkIv.setImageResource(R.drawable.ic_check);
            checkIv.setColorFilter(0xFFFFFFFF);
            badge.addView(checkIv, new LinearLayout.LayoutParams(dp(14), dp(14)));

            TextView status = text("Added", 12, 0xFFFFFFFF, true);
            LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-2, -2);
            stp.leftMargin = dp(5);
            badge.addView(status, stp);

            row.addView(badge);
            list.addView(row);
        }

        scroll.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(220));
        slp.topMargin = dp(12);
        root.addView(scroll, slp);

        d.setContentView(root);
        styleDialog(d, 0.58f);
        d.show();
    }

    // ================= Dialog 3: ADVANCED SETTINGS (Game Settings) =================
    private void showAdvancedSettingsDialog() {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(round(CARD_BG, 24, (accent() & 0xFFFFFF) | 0x40000000, 1.5f));
        root.setPadding(dp(22), dp(18), dp(22), dp(18));

        // Header: Back icon + Game Settings
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);

        ImageView backIv = new ImageView(this);
        backIv.setImageResource(R.drawable.ic_left);
        backIv.setColorFilter(0xFFFFFFFF);
        backIv.setOnClickListener(v -> d.dismiss());
        head.addView(backIv, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView title = text("Game Settings", 17, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.leftMargin = dp(12);
        head.addView(title, tlp);
        root.addView(head);

        root.addView(settingItem("Screenshot Save Path", "Pictures/Aurora"));
        root.addView(settingItem("Screenshot Format", "PNG"));
        root.addView(settingItem("Screenshot Quality", "Lossless (PNG)"));

        // Saklar Background Video Sound
        LinearLayout sndRow = new LinearLayout(this);
        sndRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout sndText = new LinearLayout(this);
        sndText.setOrientation(LinearLayout.VERTICAL);
        sndText.addView(text("Background Video Sound", 14, 0xFFFFFFFF, true));
        sndText.addView(text("Play audio from the Game quick background Video", 11, TEXT_MUTED, false));
        sndRow.addView(sndText, new LinearLayout.LayoutParams(0, -2, 1f));

        final PillSwitch sw = new PillSwitch(this);
        sw.setOn(sp.getBoolean("gs_sound", false));
        sw.setOnClickListener(v -> {
            boolean cur = !sp.getBoolean("gs_sound", false);
            sp.edit().putBoolean("gs_sound", cur).apply();
            sw.setOn(cur);
            if (vp != null) {
                try {
                    float vol = cur ? 1f : 0f;
                    vp.setVolume(vol, vol);
                } catch (Throwable ignored) {
                }
            }
        });
        sndRow.addView(sw, new LinearLayout.LayoutParams(dp(42), dp(24)));
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(-1, -2);
        srp.topMargin = dp(14);
        root.addView(sndRow, srp);

        d.setContentView(root);
        styleDialog(d, 0.58f);
        d.show();
    }

    private View settingItem(String title, String val) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(text(title, 14, 0xFFFFFFFF, true));
        t.addView(text(val, 11, TEXT_MUTED, false));
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));

        ImageView arrow = new ImageView(this);
        arrow.setImageResource(R.drawable.ic_right);
        arrow.setColorFilter(TEXT_MUTED);
        r.addView(arrow, new LinearLayout.LayoutParams(dp(16), dp(16)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        r.setLayoutParams(lp);
        return r;
    }

    private void styleDialog(Dialog d, float widthFrac) {
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout((int) (screenW * widthFrac), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
        }
    }

    // ================= Manajemen Wallpaper & Media =================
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
                float vol = sp.getBoolean("gs_sound", false) ? 1f : 0f;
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
        embers.setVisibility(nb == null && sp.getBoolean("gs_embers", true) ? View.VISIBLE : View.GONE);
    }

    private void confirmRemoveWall() {
        if (!videoFile().exists() && !wallFile().exists()) {
            toast("Belum ada wallpaper");
            return;
        }
        videoFile().delete();
        wallFile().delete();
        applyWallpaper();
        toast("Wallpaper direset ke default");
    }

    private void pickMedia(String mime, int reqCode) {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 33) {
                i = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES);
                if (mime.startsWith("video")) i.setType("video/*");
                else if (mime.startsWith("image")) i.setType("image/*");
            } else {
                i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType(mime);
                i.addCategory(Intent.CATEGORY_OPENABLE);
            }
            startActivityForResult(i, reqCode);
        } catch (RuntimeException e) {
            toast("Tidak dapat membuka galeri");
        }
    }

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
                    err = "Video tidak dapat dibaca";
                } else if (ms > MAX_VIDEO_MS) {
                    err = "Maksimal video 30 detik";
                } else {
                    File tmp = new File(getFilesDir(), VIDEO_FILE + ".tmp");
                    InputStream in = getContentResolver().openInputStream(uri);
                    FileOutputStream out = new FileOutputStream(tmp);
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while (in != null && (n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                    out.close();
                    if (in != null) in.close();
                    videoFile().delete();
                    if (!tmp.renameTo(videoFile())) err = "Gagal menyimpan video";
                    else wallFile().delete();
                }
            } catch (Throwable t) {
                err = "Gagal memuat video";
            }
            final String e = err;
            handler.post(() -> {
                if (e != null) toast(e);
                else applyWallpaper();
            });
        }, "aurora-wallv").start();
    }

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
        }, "aurora-wall").start();
    }

    private void applyDim() {
        int pct = Math.max(0, Math.min(80, sp.getInt("gs_dim", 25)));
        dim.setBackgroundColor(Color.argb(Math.round(pct * 2.55f), 0, 0, 0));
    }

    private void toast(String m) {
        android.widget.Toast.makeText(this, m, android.widget.Toast.LENGTH_SHORT).show();
    }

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
        } else if ((req == REQ_PHOTO || req == REQ_VIDEO) && res == RESULT_OK && data != null && data.getData() != null) {
            handleWall(data.getData());
        }
    }
}
