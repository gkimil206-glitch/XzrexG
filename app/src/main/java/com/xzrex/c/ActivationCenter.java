package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Activation Center: memandu pengaktifan Shizuku lewat Wireless Debugging (Quick Start dan Manual Pairing).
 * Pairing ADB sendiri dikerjakan aplikasi Shizuku; layar ini mengecek status dan membuka langkah berikutnya.
 */
final class ActivationCenter {
    private static final int RED = XzTheme.c(0xFFE8281C), RED_D = XzTheme.c(0xFF3A1412), RED_BTN = XzTheme.c(0xFFDC2626);
    private static ActivationCenter live;
    /** Dipanggil saat layar ini ditutup, supaya halaman utama menyegarkan statusnya. */
    static Runnable onDismiss;

    private final Activity a;
    private final SharedPreferences sp;
    private Dialog dlg;
    private LinearLayout body;
    private Ring ring;
    private TextView badge;
    private LinearLayout modeRow;
    private int tab;
    private boolean otgComputer = true;
    private volatile String tcpPort = "";

    private ActivationCenter(Activity a) {
        this.a = a;
        this.sp = a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        this.tab = Math.max(0, Math.min(1, sp.getInt("ac_tab", 0)));
        this.otgComputer = sp.getBoolean("ac_otg_computer", true);
    }

    static boolean showing() {
        return live != null && live.dlg != null && live.dlg.isShowing();
    }

    static void show(Activity a) {
        live = new ActivationCenter(a);
        live.open();
    }

    /** Fitur berbasis Shizuku wajib Level 1 (Shizuku berjalan). Bila belum, buka Activation Center. */
    static boolean requireLevel1(Activity a) {
        if (level(a) >= 1) return true;
        boolean ind = "id".equals(a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "id"));
        Notice.show(a, ind ? "Butuh Level 1: jalankan Shizuku dulu" : "Level 1 required: start Shizuku first", 3000);
        show(a);
        return false;
    }

    static void refresh() {
        if (live != null && live.dlg != null && live.dlg.isShowing()) live.update();
    }

    /** Level aktivasi 0..3: 1 = semua izin aktif atau Shizuku berjalan (otomatis), 2 = izin akses aktif, 3 = izin Root aktif. */
    static int level(Context c) {
        if (Sh.rootGranted()) return 3;
        if (Sh.ready2()) return 2;
        // Level 1 otomatis bila semua izin aktif atau Shizuku terdeteksi
        return Sh.ready1() || PermissionDialog.allGranted(c) ? 1 : 0;
    }

    /** Petunjuk singkat langkah berikutnya, kosong bila sudah level 3. */
    static String hint(Context c) {
        boolean ind = "id".equals(c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "id"));
        if (Sh.ready2()) return "";
        if (!Sh.ready1()) return ind ? "Jalankan Shizuku" : "Start Shizuku";
        if (!Sh.ready2()) return ind ? "Izinkan akses Shizuku" : "Allow Shizuku access";
        return "";
    }

    private boolean id() {
        return "id".equals(sp.getString("lang", "id"));
    }

    private String t(String en, String ind) {
        return id() ? ind : en;
    }

    private GradientDrawable round(int fill, float r, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Sx.dp(r));
        g.setColor(fill);
        if (sw > 0) g.setStroke(Math.max(1, Sx.dp(sw)), stroke);
        return g;
    }

    // ------------------------------------------------------------------ status

    private boolean wifiDebugOn() {
        try {
            return Settings.Global.getInt(a.getContentResolver(), "adb_wifi_enabled", 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private int steps() {
        return level(a);
    }

    private void readTcp() {
        new Thread(() -> {
            String port = "";
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"getprop", "service.adb.tcp.port"});
                BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                String l = br.readLine();
                if (l != null) port = l.trim();
                p.waitFor();
                if (port.isEmpty() || port.equals("-1") || port.equals("0")) {
                    Process p2 = Runtime.getRuntime().exec(new String[]{"getprop", "persist.adb.tcp.port"});
                    BufferedReader b2 = new BufferedReader(new InputStreamReader(p2.getInputStream()));
                    String l2 = b2.readLine();
                    port = l2 == null ? "" : l2.trim();
                    p2.waitFor();
                }
            } catch (Exception ignored) {
            }
            final String res = (port.equals("-1") || port.equals("0")) ? "" : port;
            a.runOnUiThread(() -> {
                if (!res.equals(tcpPort)) {
                    tcpPort = res;
                    if (dlg != null && dlg.isShowing() && tab == 1) renderBody();
                }
            });
        }).start();
    }

    // ------------------------------------------------------------------ kerangka

    private ExpandSheet swipe;
    private TextView subTitle;
    private int lastLv = -1;
    private final android.os.Handler tickH = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (dlg == null || !dlg.isShowing()) return;
            Sh.pullBinder();
            int lv = level(a);
            if (lastLv >= 0 && lv != lastLv) update();
            lastLv = lv;
            if (subTitle != null) subTitle.setText(subText(lv));
            tickH.postDelayed(this, 1000);
        }
    };

    /** Subjudul: level saat ini, dan waktu aktif berjalan bila izin akses (Level 2+) sudah aktif. */
    private String subText(int lv) {
        String s = "Level " + lv + "/3";
        boolean on = lv >= 2 && !sp.getBoolean("stopped", false);
        if (!on) {
            String perm = PermissionDialog.allGranted(a) ? t("Permissions OK", "Izin lengkap")
                    : t("Choose an access method", "Pilih metode akses");
            return s + " \u2022 " + perm;
        }
        long since = sp.getLong("last_run", 0);
        if (since == 0) {
            since = System.currentTimeMillis();
            sp.edit().putLong("last_run", since).apply();
        }
        long sec = Math.max(0, (System.currentTimeMillis() - since) / 1000);
        return s + " \u2022 " + t("Active ", "Aktif ") + String.format(java.util.Locale.US, "%02d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60);
    }

    private void closeSheet() {
        if (swipe != null) swipe.close();
        else if (dlg != null) dlg.dismiss();
    }

    private int sbhPx() {
        int rid = a.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return rid > 0 ? a.getResources().getDimensionPixelSize(rid) : Sx.dp(28);
    }

    private void open() {
        dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setColor(0xFF181514);
        float rr = Sx.dp(32);
        sbg.setCornerRadii(new float[]{rr, rr, rr, rr, 0, 0, 0, 0});
        sheet.setBackground(sbg);
        View handle = new View(a);
        handle.setBackground(round(0xFF6E6762, 3, 0, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Sx.dp(42), Sx.dp(5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = Sx.dp(14);
        sheet.addView(handle, hp);

        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Sx.dp(24), Sx.dp(18), Sx.dp(20), Sx.dp(8));
        LinearLayout tt = new LinearLayout(a);
        tt.setOrientation(LinearLayout.VERTICAL);
        tt.addView(Sx.text(a, t("Activation Center", "Pusat Aktivasi"), 30, 0xFFFFFFFF, true));
        subTitle = Sx.text(a, subText(level(a)), 17, 0xFFB3A7A2, false);
        tt.addView(subTitle, Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
        top.addView(tt, Ui.lp(0, Ui.WRAP, 1));
        LinearLayout pill = new LinearLayout(a);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(round(0xFF262221, 30, 0, 0));
        ImageView pw = new ImageView(a);
        pw.setImageResource(R.drawable.ic_s_power);
        pw.setColorFilter(RED);
        pw.setPadding(Sx.dp(14), Sx.dp(14), Sx.dp(14), Sx.dp(14));
        pw.setOnClickListener(v -> {
            Starter.stop();
            sp.edit().putBoolean("stopped", true).apply();
            Notice.show(a, t("Activation stopped.", "Aktivasi dihentikan."), 2200);
        });
        pill.addView(pw, Ui.lp(Sx.dp(56), Sx.dp(56)));
        ImageView cl = new ImageView(a);
        cl.setImageResource(R.drawable.ic_close);
        cl.setColorFilter(0xFFFFFFFF);
        cl.setPadding(Sx.dp(14), Sx.dp(14), Sx.dp(14), Sx.dp(14));
        cl.setOnClickListener(v -> closeSheet());
        pill.addView(cl, Ui.lp(Sx.dp(56), Sx.dp(56)));
        top.addView(pill);
        sheet.addView(top);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Sx.dp(20), Sx.dp(10), Sx.dp(20), Sx.dp(28) + Sx.dp(16));
        sv.addView(root, new ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));
        sheet.addView(sv, Ui.lp(Ui.MATCH, 0, 1));

        ring = new Ring(a);
        badge = Sx.text(a, "", 15, 0xFFE6DADA, true);
        modeRow = new LinearLayout(a);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);

        root.addView(segmented(), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 14));
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        root.addView(body, Ui.lp(Ui.MATCH, Ui.WRAP));

        final int sbh = sbhPx();
        swipe = new ExpandSheet(a, sheet, 0, dlg);
        swipe.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            root.setPadding(Sx.dp(20) + sf[0], Sx.dp(10), Sx.dp(20) + sf[2], Sx.dp(24) + sf[3]);
            return ins;
        });
        swipe.setProgress(f -> {
            for (int i = 0; i < sheet.getChildCount(); i++) sheet.getChildAt(i).setTranslationY(sbh * f);
        });
        dlg.setContentView(swipe);
        dlg.setOnDismissListener(d -> {
            if (onDismiss != null) onDismiss.run();
        });
        dlg.setOnKeyListener((dd, key, ev) -> {
            if (key == android.view.KeyEvent.KEYCODE_BACK && ev.getAction() == android.view.KeyEvent.ACTION_UP) {
                closeSheet();
                return true;
            }
            return false;
        });
        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(0));
            win.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.setGravity(Gravity.BOTTOM);
            win.setWindowAnimations(0);
        }
        Ui.prepDialog(a, dlg);
        dlg.show();
        swipe.requestApplyInsets();
        lastLv = level(a);
        tickH.post(tick);
        update();
        readTcp();
    }

    private View segWrap;
    private LinearLayout segRow;

    private View segmented() {
        segRow = new LinearLayout(a);
        segRow.setGravity(Gravity.CENTER_VERTICAL);
        segRow.setBackground(round(XzTheme.c(0xFF1C1716), 34, 0, 0));
        segRow.setPadding(Sx.dp(6), Sx.dp(6), Sx.dp(6), Sx.dp(6));
        drawSeg();
        return segRow;
    }

    private void drawSeg() {
        segRow.removeAllViews();
        String[] names = {"Quick Start", t("Wireless Debugging", "Debugging Nirkabel")};
        int[] icons = {R.drawable.ic_shield, R.drawable.ic_s_wifi};
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            boolean sel = tab == i;
            int fg = sel ? XzTheme.c(0xFF2A0705) : 0xFFD8D0C8;
            LinearLayout s = new LinearLayout(a);
            s.setOrientation(LinearLayout.HORIZONTAL);
            s.setGravity(Gravity.CENTER);
            s.setPadding(Sx.dp(8), Sx.dp(15), Sx.dp(8), Sx.dp(15));
            if (sel) s.setBackground(round(RED_BTN, 30, 0, 0));
            ImageView iv = new ImageView(a);
            iv.setImageResource(icons[i]);
            iv.setColorFilter(fg);
            s.addView(iv, Ui.lp(Sx.dp(22), Sx.dp(22)));
            TextView tv = Sx.text(a, names[i], 16, fg, true);
            tv.setSingleLine(true);
            s.addView(tv, Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
            s.setOnClickListener(v -> {
                tab = idx;
                sp.edit().putInt("ac_tab", idx).apply();
                drawSeg();
                renderBody();
            });
            segRow.addView(s, Ui.lp(0, Ui.WRAP, 1));
        }
    }

    private void update() {
        int n = steps();
        ring.set(n, "");
        badge.setVisibility(View.GONE);
        modeRow.removeAllViews();
        modeRow.addView(modeChip("Shizuku", Sh.shizukuActive()), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 10, 0));
        modeRow.addView(modeChip("ADB", Sh.adbPaired()), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 10, 0));
        modeRow.addView(modeChip("Root", Sh.rootGranted()));
        renderBody();
    }

    /** Penanda deteksi: titik hijau bila mode itu sedang aktif. */
    private View modeChip(String name, boolean on) {
        LinearLayout c = new LinearLayout(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(Sx.dp(14), Sx.dp(8), Sx.dp(16), Sx.dp(8));
        c.setBackground(round(on ? 0xFF12261A : XzTheme.c(0xFF1A1514), 20, on ? 0xFF1E8E3E : XzTheme.c(0xFF2A2220), 1));
        View dot = new View(a);
        dot.setBackground(round(on ? 0xFF4CD964 : XzTheme.c(0xFF5A504C), 5, 0, 0));
        c.addView(dot, Sx.lpm(Sx.dp(10), Sx.dp(10), 0, 0, 0, 8, 0));
        c.addView(Sx.text(a, name, 14, on ? 0xFFB5E8C0 : 0xFF9A908C, true));
        return c;
    }

    private void renderBody() {
        body.removeAllViews();
        if (tab == 0) quickStart();
        else manual();
    }

    // ------------------------------------------------------------------ komponen

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(0xFF1C1716, 30, XzTheme.c(0xFF2A2220), 1));
        c.setPadding(Sx.dp(20), Sx.dp(18), Sx.dp(20), Sx.dp(20));
        return c;
    }

    private void addCard(View v) {
        body.addView(v, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 14));
    }

    private View cardHead(int iconRes, String title) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayoutX tile = new FrameLayoutX(a, iconRes);
        tile.setBackground(round(XzTheme.c(0xFF2E1412), 14, 0, 0));
        tile.setColor(RED);
        r.addView(tile, Sx.lpm(Sx.dp(44), Sx.dp(44), 0, 0, 0, 16, 0));
        r.addView(Sx.text(a, title, 24, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        return r;
    }

    private TextView num(int n) {
        TextView t = Sx.text(a, String.valueOf(n), 15, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(XzTheme.c(0xFF7A1A14), 20, 0, 0));
        return t;
    }

    private View stepRow(int n, String text, boolean done) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView nv = num(n);
        if (done) {
            nv.setBackground(round(0xFF1E8E3E, 20, 0, 0));
            nv.setText("\u2713");
        }
        r.addView(nv, Sx.lpm(Sx.dp(30), Sx.dp(30), 0, 0, 0, 14, 0));
        r.addView(Sx.text(a, text, 17, done ? 0xFFB5E8C0 : 0xFFE6DADA, false), Ui.lp(0, Ui.WRAP, 1));
        return r;
    }

    private void addStep(LinearLayout c, int n, String text, boolean done) {
        c.addView(stepRow(n, text, done), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
    }

    private TextView btn(String text, boolean filled, View.OnClickListener l) {
        TextView b = Sx.text(a, text, 17, filled ? XzTheme.c(0xFF2A0705) : 0xFFE6DADA, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(filled ? round(RED_BTN, 22, 0, 0) : round(0x00000000, 22, XzTheme.c(0xFF4A423E), 1.5f));
        b.setOnClickListener(l);
        return b;
    }

    private TextView chip(String text, boolean red) {
        TextView c = Sx.text(a, text, 15, red ? RED : 0xFFE6DADA, true);
        c.setPadding(Sx.dp(16), Sx.dp(10), Sx.dp(16), Sx.dp(10));
        c.setBackground(round(red ? XzTheme.c(0xFF2E1412) : XzTheme.c(0xFF2A2423), 22, 0, 0));
        return c;
    }

    // ------------------------------------------------------------------ aksi

    private void openDev() {
        try {
            a.startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        } catch (RuntimeException e) {
            try {
                a.startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void openShizuku() {
        Intent li = a.getPackageManager().getLaunchIntentForPackage(Sh.MANAGER_PKG);
        if (li != null) {
            a.startActivity(li);
        } else {
            Notice.show(a, t("Shizuku is not installed.", "Shizuku belum terpasang."), 2800);
        }
    }

    /** Pairing lewat libadbxz.so: notifikasi dengan kolom kode 6 digit dari Wireless debugging. */
    private void pairFlow() {
        try {
            XzAdb.load();
        } catch (Throwable e) {
            Notice.show(a, t("libadbxz.so is missing in jniLibs. Build it from adbxz-native first.",
                    "libadbxz.so belum ada di jniLibs. Build dulu dari folder adbxz-native."), 4200);
            openShizuku();
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 33
                && a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 9101);
            Notice.show(a, t("Allow notifications, then tap Start again.", "Izinkan notifikasi, lalu ketuk Start lagi."), 3500);
            return;
        }
        try {
            XzAdbService.startPairing(a);
        } catch (RuntimeException e) {
            Notice.show(a, t("Cannot start pairing: ", "Gagal memulai pairing: ") + e.getMessage(), 3500);
            return;
        }
        if (!wifiDebugOn()) {
            Notice.show(a, t("Turn on Wireless debugging.", "Nyalakan Wireless debugging."), 3000);
            openDev();
        } else {
            Notice.show(a, t("Pairing service started.", "Service pairing dimulai."), 2500);
        }
    }

    /** Sudah pairing: sambung lewat ADB dan jalankan start.sh milik Shizuku. */
    private void startShizukuViaAdb() {
        Notice.show(a, t("Starting Shizuku via ADB...", "Menjalankan Shizuku lewat ADB..."), 2500);
        new Thread(() -> {
            XzAdbService.Result r;
            try {
                XzAdb.load();
                r = XzAdbService.shell(a.getApplicationContext(), "sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh");
            } catch (Throwable e) {
                r = null;
            }
            final XzAdbService.Result res = r;
            a.runOnUiThread(() -> {
                if (res == null || !res.ok) {
                    String o = res == null ? "libadbxz.so" : res.output.trim();
                    int k = o.lastIndexOf('\n');
                    Notice.show(a, t("ADB failed: ", "ADB gagal: ") + (k >= 0 ? o.substring(k + 1) : o), 4500);
                } else {
                    Notice.show(a, t("Shizuku start command sent.", "Perintah start Shizuku terkirim."), 2500);
                }
                for (int i = 1; i <= 4; i++) {
                    a.getWindow().getDecorView().postDelayed(ActivationCenter::refresh, i * 1500L);
                }
            });
        }).start();
    }

    /** Start: buka layar keluaran dan jalankan alur (connect, pairing otomatis, start Shizuku). */
    /** Baris log Activation Log: {waktu, tingkat, teks}. Dibagikan agar tidak hilang saat tab diganti. */
    private static final java.util.List<String[]> LOGV = new java.util.ArrayList<>();
    private TextView logTv;

    private void logLine(String level, String text) {
        final String ts = new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date());
        synchronized (LOGV) {
            LOGV.add(new String[]{ts, level, text});
        }
        a.runOnUiThread(this::paintLog);
    }

    private void logHeader(String method) {
        String ver = "-";
        long code = 0;
        try {
            android.content.pm.PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
            ver = pi.versionName == null ? "-" : pi.versionName;
            code = android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception ignored) {
        }
        synchronized (LOGV) {
            LOGV.clear();
        }
        logLine("INFO", t("Method: ", "Metode: ") + method);
        logLine("INFO", "Xzrex " + ver + " (" + code + ")");
        logLine("INFO", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + " \u2022 Android "
                + android.os.Build.VERSION.RELEASE + " (SDK " + android.os.Build.VERSION.SDK_INT + ")");
    }

    private String plainLog() {
        StringBuilder sb = new StringBuilder();
        synchronized (LOGV) {
            for (String[] e : LOGV) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(e[0]).append(' ').append(String.format(java.util.Locale.US, "%-7s", e[1])).append(' ').append(e[2]);
            }
        }
        return sb.toString();
    }

    private void paintLog() {
        if (logTv == null) return;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        synchronized (LOGV) {
            if (LOGV.isEmpty()) {
                logTv.setTextColor(0xFF7F7673);
                logTv.setText(t("No activation history yet.", "Belum ada riwayat aktivasi."));
                return;
            }
            for (String[] e : LOGV) {
                if (sb.length() > 0) sb.append('\n');
                int st = sb.length();
                sb.append(e[0]).append(' ').append(String.format(java.util.Locale.US, "%-7s", e[1])).append(' ').append(e[2]);
                int col = "SUCCESS".equals(e[1]) ? 0xFFB5E8C0 : "ERROR".equals(e[1]) ? 0xFFFF9A9A
                        : "OUTPUT".equals(e[1]) ? 0xFFE6DADA : 0xFFB3A7A2;
                sb.setSpan(new android.text.style.ForegroundColorSpan(col), st, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        logTv.setTextColor(0xFFD8D0C8);
        logTv.setText(sb);
    }

    /** Tombol Activate/Start Shizuku: pastikan Shizuku jalan, munculkan dialog izin Shizuku, lalu jalankan starter. */
    private void activateShizuku() {
        logHeader("Shizuku");
        if (!Sh.libraryPresent() || !Sh.installed(a)) {
            logLine("ERROR", t("Shizuku is not installed", "Shizuku belum terpasang"));
            openShizuku();
            return;
        }
        Sh.ctx = a.getApplicationContext();
        new Thread(() -> {
            if (!Sh.running()) {
                logLine("INFO", t("Looking for the Shizuku service...", "Mencari layanan Shizuku..."));
                long end = System.currentTimeMillis() + 3500L;
                while (!Sh.running() && System.currentTimeMillis() < end) {
                    Sh.pullBinderNow();
                    if (Sh.running()) break;
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }
            if (!Sh.running()) {
                logLine("INFO", "diag: " + Sh.diag());
                logLine("ERROR", t("Shizuku service is not running", "Layanan Shizuku belum berjalan"));
                a.runOnUiThread(() -> Notice.show(a, t("Start the Shizuku service first.", "Jalankan layanan Shizuku dulu."), 2800));
                return;
            }
            logLine("INFO", t("Shizuku service found", "Layanan Shizuku ditemukan"));
            if (Sh.granted()) {
                a.runOnUiThread(this::runStarter);
                return;
            }
            logLine("INFO", t("Requesting Shizuku permission...", "Meminta izin Shizuku..."));
            a.runOnUiThread(Sh::requestPermission);
            long end = System.currentTimeMillis() + 60000L;
            while (System.currentTimeMillis() < end) {
                if (Sh.granted()) {
                    logLine("INFO", t("Shizuku permission granted", "Izin Shizuku diberikan"));
                    a.runOnUiThread(this::runStarter);
                    return;
                }
                if (!Sh.running()) break;
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    return;
                }
            }
            logLine("ERROR", t("Shizuku permission was not granted", "Izin Shizuku belum diberikan"));
        }, "xz-shizuku-activate").start();
    }

    private void runStarter() {
        logLine("INFO", t("Running the Xzrex starter via Shizuku...", "Menjalankan starter Xzrex lewat Shizuku..."));
        new Thread(() -> {
            String[] res = Sh.exec("id");
            boolean ok = res != null && res.length > 0 && "0".equals(res[0]);
            if (res != null && res.length > 1 && res[1] != null) {
                for (String ln : res[1].split("\n")) if (!ln.trim().isEmpty()) logLine("OUTPUT", ln.trim());
            }
            if (ok) {
                sp.edit().putBoolean("stopped", false).putLong("last_run", System.currentTimeMillis()).apply();
                logLine("SUCCESS", t("Starter finished", "Starter selesai"));
                a.runOnUiThread(() -> {
                    Notice.show(a, t("Xzrex is active.", "Xzrex aktif."), 2200);
                    update();
                });
            } else {
                logLine("ERROR", t("Starter failed", "Starter gagal") + (res != null && res.length > 0 ? " (" + res[0] + ")" : ""));
            }
        }, "xz-starter-shizuku").start();
    }

    private void nextStep() {
        logHeader("Wireless Debugging");
        sp.edit().putBoolean("stopped", false).apply();
        StarterActivity.open(a, true);
    }

    // ------------------------------------------------------------------ tab

    private void quickStart() {
        LinearLayout c = card();
        c.addView(cardHead(R.drawable.ic_shield, t("Start via Shizuku", "Mulai lewat Shizuku")));
        c.addView(Sx.text(a, t("On Android 11 and up, shell access can be granted through Shizuku on the device, without a computer.",
                "Di Android 11 ke atas, akses shell bisa diberikan lewat Shizuku di perangkat, tanpa komputer."), 17, 0xFFD8D0C8, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        c.addView(Sx.text(a, t("Make sure the Shizuku service is running before activating.",
                "Pastikan layanan Shizuku sedang berjalan sebelum mengaktifkan."), 17, 0xFFD8D0C8, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        LinearLayout row = new LinearLayout(a);
        row.addView(iconBtn(R.drawable.ic_s_open, t("Open Shizuku", "Buka Shizuku"), false, v -> openShizuku()), Sx.lpm(0, Sx.dp(62), 1, 0, 0, 8, 0));
        row.addView(iconBtn(R.drawable.ic_s_play, t("Activate", "Aktifkan"), true, v -> activateShizuku()), Ui.lp(0, Sx.dp(62), 1));
        c.addView(row, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 20, 0, 0));
        c.addView(Sx.text(a, t("ADB turns off after the phone restarts - tap Activate again.",
                "ADB mati setelah HP di-restart - ketuk Aktifkan lagi."), 13, 0xFF7F7673, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        addCard(c);
        logCard();
        rootTab();
    }

    private View iconBtn(int res, String label, boolean filled, View.OnClickListener l) {
        LinearLayout b = new LinearLayout(a);
        b.setGravity(Gravity.CENTER);
        b.setBackground(filled ? round(RED_BTN, 31, 0, 0) : round(0xFF2E2927, 31, 0, 0));
        ImageView iv = new ImageView(a);
        iv.setImageResource(res);
        iv.setColorFilter(filled ? 0xFF2A0705 : 0xFFE6DADA);
        b.addView(iv, Ui.lp(Sx.dp(20), Sx.dp(20)));
        b.addView(Sx.text(a, label, 18, filled ? 0xFF2A0705 : 0xFFE6DADA, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        b.setOnClickListener(l);
        return b;
    }

    /** Activation Log: satu kartu, judul + tombol salin, kotak monospace berisi metode, versi app, perangkat, dan status. */
    private void logCard() {
        LinearLayout c = card();
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Sx.text(a, t("Activation Log", "Log Aktivasi"), 22, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        ImageView cp = new ImageView(a);
        cp.setImageResource(R.drawable.ic_s_copy);
        cp.setColorFilter(0xFFE6DADA);
        cp.setPadding(Sx.dp(8), Sx.dp(8), Sx.dp(8), Sx.dp(8));
        cp.setOnClickListener(v -> {
            String txt = plainLog();
            if (txt.isEmpty()) {
                Notice.show(a, t("Log is empty", "Log masih kosong"), 1500);
                return;
            }
            android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("log", txt));
            Notice.show(a, t("Copied", "Disalin"), 1500);
        });
        head.addView(cp, Ui.lp(Sx.dp(40), Sx.dp(40)));
        c.addView(head);
        logTv = Sx.text(a, "", 13, 0xFFD8D0C8, false);
        logTv.setTypeface(Typeface.MONOSPACE);
        logTv.setLineSpacing(Sx.dp(3), 1f);
        logTv.setTextIsSelectable(true);
        logTv.setPadding(Sx.dp(18), Sx.dp(14), Sx.dp(18), Sx.dp(14));
        logTv.setBackground(round(XzTheme.c(0xFF0B0908), 22, 0, 0));
        c.addView(logTv, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        paintLog();
        addCard(c);
    }

    private void rootTab() {
        LinearLayout c = card();
        c.addView(cardHead(R.drawable.ic_root, "Root"));
        c.addView(Sx.text(a, t("Use root access (Magisk, KernelSU, APatch) as the access method. No computer or Wireless debugging needed.",
                "Pakai akses root (Magisk, KernelSU, APatch) sebagai metode akses. Tanpa komputer dan tanpa Wireless debugging."), 14, 0xFF9A908C, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        boolean ok = Sh.rootGranted();
        addStep(c, 1, t("Tap Request root", "Ketuk Minta akses root"), ok);
        addStep(c, 2, t("Allow Xzrex in your root manager prompt", "Izinkan Xzrex di dialog aplikasi root manager"), ok);
        LinearLayout row = new LinearLayout(a);
        if (ok) {
            row.addView(btn(t("Revoke", "Cabut"), false, v -> {
                Sh.revokeRoot();
                update();
                ActivationCenter.refresh();
            }), Sx.lpm(0, Sx.dp(60), 1, 0, 0, 8, 0));
        }
        row.addView(btn(ok ? t("Check again", "Cek ulang") : t("Request root", "Minta akses root"), true, v -> {
            Notice.show(a, t("Waiting for root approval...", "Menunggu persetujuan root..."), 2500);
            logHeader("Root");
            logLine("INFO", t("Requesting root access (su)...", "Meminta akses root (su)..."));
            new Thread(() -> {
                final boolean res = Sh.requestRoot();
                if (res) {
                    sp.edit().putBoolean("stopped", false).putLong("last_run", System.currentTimeMillis()).apply();
                    logLine("OUTPUT", "uid=0(root)");
                    logLine("SUCCESS", t("Root granted - Level 3 active", "Root diberikan - Level 3 aktif"));
                } else {
                    logLine("ERROR", t("Root not available or denied", "Root tidak tersedia atau ditolak"));
                }
                a.runOnUiThread(() -> {
                    Notice.show(a, res ? t("Root access granted.", "Akses root diberikan.")
                            : t("Root not available or denied.", "Root tidak tersedia atau ditolak."), 3000);
                    if (dlg != null && dlg.isShowing()) update();
                    if (onDismiss != null && res) onDismiss.run();
                });
            }).start();
        }), Ui.lp(0, Sx.dp(60), 1));
        c.addView(row, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 20, 0, 0));
        c.addView(Sx.text(a, t("Root runs the same shell commands as Shizuku/ADB (Booster, graphics driver). Shizuku is used first when it is running.",
                "Root menjalankan perintah shell yang sama seperti Shizuku/ADB (Booster, driver grafis). Shizuku dipakai lebih dulu bila sedang berjalan."), 13, 0xFF7F7673, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        addCard(c);
    }

    private android.widget.EditText portEt;

    private int tcpPortInput() {
        try {
            int p = Integer.parseInt(portEt.getText().toString().trim());
            return p >= 1024 && p <= 65535 ? p : -1;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private void tcpResult(final XzAdbService.Result r, final String okMsg) {
        a.runOnUiThread(() -> {
            String o = r.output.trim();
            int k = o.lastIndexOf('\n');
            Notice.show(a, r.ok ? okMsg : t("Failed: ", "Gagal: ") + (k >= 0 ? o.substring(k + 1) : o), r.ok ? 2500 : 4500);
            readTcp();
            if (dlg != null && dlg.isShowing()) update();
        });
    }

    private boolean loadAdb() {
        try {
            XzAdb.load();
            return true;
        } catch (Throwable e) {
            a.runOnUiThread(() -> Notice.show(a, t("libadbxz.so is missing in jniLibs.", "libadbxz.so belum ada di jniLibs."), 4200));
            return false;
        }
    }

    private void startTcp() {
        final int p = tcpPortInput();
        if (p < 0) {
            Notice.show(a, t("Enter a port between 1024 and 65535", "Isi port antara 1024 dan 65535"), 2800);
            renderBody();
            return;
        }
        if (!Sh.adbPaired()) {
            Notice.show(a, t("Connect Wireless debugging first (Start Pairing)", "Sambungkan Wireless debugging dulu (Mulai Pairing)"), 3200);
            renderBody();
            return;
        }
        new Thread(() -> {
            if (!loadAdb()) return;
            tcpResult(XzAdbService.tcpip(a.getApplicationContext(), p), t("TCP mode enabled on port ", "Mode TCP aktif di port ") + p);
        }, "xz-tcp-on").start();
    }

    private void stopTcp() {
        if (!Sh.adbPaired()) {
            Notice.show(a, t("Connect Wireless debugging first (Start Pairing)", "Sambungkan Wireless debugging dulu (Mulai Pairing)"), 3200);
            renderBody();
            return;
        }
        new Thread(() -> {
            if (!loadAdb()) return;
            tcpResult(XzAdbService.usbMode(a.getApplicationContext()), t("TCP mode stopped", "Mode TCP dihentikan"));
        }, "xz-tcp-off").start();
    }

    private void connectTcp() {
        final int p = tcpPortInput();
        if (p < 0) {
            Notice.show(a, t("Enter a port between 1024 and 65535", "Isi port antara 1024 dan 65535"), 2800);
            return;
        }
        Notice.show(a, t("Connecting to localhost:", "Menyambung ke localhost:") + p + "...", 2000);
        new Thread(() -> {
            if (!loadAdb()) return;
            XzAdbService.Result r = XzAdbService.connect(a.getApplicationContext(), "127.0.0.1", p);
            tcpResult(r, t("Connected over TCP", "Tersambung lewat TCP"));
            a.runOnUiThread(ActivationCenter::refresh);
        }, "xz-tcp-conn").start();
    }

    private void instructions() {
        Dlg.show(a, t("Instructions", "Panduan"), t("Wireless debugging", "Wireless debugging"),
                t("1. Open Developer Options and turn on Wireless debugging.\n2. Choose Pair device with pairing code.\n3. Come back here and tap Start Pairing, then type the 6-digit code in the notification.",
                        "1. Buka Opsi Pengembang lalu nyalakan Wireless debugging.\n2. Pilih Pasangkan perangkat dengan kode.\n3. Kembali ke sini, ketuk Mulai Pairing, lalu ketik kode 6 digit di notifikasi."),
                t("Close", "Tutup"), t("Developer Options", "Opsi Pengembang"), this::openDev);
    }

    private void manual() {
        LinearLayout tcp = card();
        LinearLayout th = new LinearLayout(a);
        th.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayoutX tile = new FrameLayoutX(a, R.drawable.ic_s_android);
        tile.setBackground(round(XzTheme.c(0xFF2E1412), 14, 0, 0));
        tile.setColor(RED);
        th.addView(tile, Sx.lpm(Sx.dp(44), Sx.dp(44), 0, 0, 0, 16, 0));
        th.addView(Sx.text(a, t("TCP Debugging", "Debugging TCP"), 24, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        final PillSwitch sw = new PillSwitch(a);
        sw.setOn(!tcpPort.isEmpty());
        sw.setOnClickListener(v -> {
            if (tcpPort.isEmpty()) startTcp();
            else stopTcp();
        });
        th.addView(sw, Ui.lp(Sx.dp(52), Sx.dp(30)));
        tcp.addView(th);
        tcp.addView(Sx.text(a, t("Allows Xzrex to restart without Wi-Fi (Xzrex must have been started once since booting).",
                "Memungkinkan Xzrex dijalankan ulang tanpa Wi-Fi (Xzrex harus sudah dijalankan sekali sejak HP menyala)."), 17, 0xFFD8D0C8, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        tcp.addView(Sx.text(a, tcpPort.isEmpty() ? t("TCP port not active", "Port TCP belum aktif")
                : t("TCP port active: ", "Port TCP aktif: ") + tcpPort, 17, tcpPort.isEmpty() ? 0xFFD8D0C8 : 0xFFB5E8C0, false), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 4, 0, 0));
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(XzTheme.c(0xFF0F0C0B), 22, 0, 0));
        box.setPadding(Sx.dp(20), Sx.dp(14), Sx.dp(20), Sx.dp(14));
        box.addView(Sx.text(a, t("TCP Port", "Port TCP"), 14, 0xFFD8D0C8, false));
        portEt = new android.widget.EditText(a);
        portEt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        portEt.setText(String.valueOf(XzAdb.savedTcpPort(a)));
        portEt.setTextColor(0xFFFFFFFF);
        portEt.setTextSize(22 * Sx.K);
        portEt.setSingleLine(true);
        portEt.setBackground(null);
        portEt.setPadding(0, Sx.dp(2), 0, 0);
        box.addView(portEt, Ui.lp(Ui.MATCH, Ui.WRAP));
        tcp.addView(box, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        LinearLayout trow = new LinearLayout(a);
        trow.addView(iconBtn(R.drawable.ic_s_stop, t("Stop TCP", "Hentikan TCP"), false, v -> stopTcp()), Sx.lpm(0, Sx.dp(62), 1, 0, 0, 8, 0));
        trow.addView(iconBtn(R.drawable.ic_s_play, t("Connect to ...", "Hubungkan ke ..."), true, v -> connectTcp()), Ui.lp(0, Sx.dp(62), 1));
        tcp.addView(trow, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        addCard(tcp);

        LinearLayout wl = card();
        wl.addView(cardHead(R.drawable.ic_s_wifi, t("Start via Wireless Debugging", "Mulai lewat Wireless Debugging")));
        wl.addView(Sx.text(a, t("On Android 11 or higher, you can enable Wireless debugging and start Xzrex directly from your device, without connecting to a computer.",
                "Di Android 11 ke atas, kamu bisa mengaktifkan Wireless debugging dan menjalankan Xzrex langsung dari perangkat, tanpa komputer."), 17, 0xFFD8D0C8, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        wl.addView(Sx.text(a, t("Please check the step-by-step guide first.", "Cek panduan langkah demi langkah dulu."), 17, 0xFFD8D0C8, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        LinearLayout row = new LinearLayout(a);
        row.addView(iconBtn(R.drawable.ic_s_open, t("Instructions", "Panduan"), false, v -> instructions()), Sx.lpm(0, Sx.dp(62), 1, 0, 0, 8, 0));
        row.addView(iconBtn(R.drawable.ic_s_play, t("Start Pairing", "Mulai Pairing"), true, v -> nextStep()), Ui.lp(0, Sx.dp(62), 1));
        wl.addView(row, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 18, 0, 0));
        addCard(wl);

        LinearLayout otg = card();
        otg.addView(cardHead(R.drawable.ic_usb, t("ADB via OTG", "ADB lewat OTG")));
        LinearLayout seg = new LinearLayout(a);
        seg.setBackground(round(0xFF2A2423, 30, 0, 0));
        seg.setPadding(Sx.dp(6), Sx.dp(6), Sx.dp(6), Sx.dp(6));
        String[] nm = {t("This device = Computer", "Perangkat ini = Komputer"), t("This device = Target", "Perangkat ini = Target")};
        for (int i = 0; i < 2; i++) {
            final boolean comp = i == 0;
            boolean sel = comp == otgComputer;
            TextView s = Sx.text(a, nm[i], 15, sel ? XzTheme.c(0xFF2A0705) : 0xFFD8D0C8, true);
            s.setGravity(Gravity.CENTER);
            s.setPadding(Sx.dp(8), Sx.dp(14), Sx.dp(8), Sx.dp(14));
            if (sel) s.setBackground(round(RED_BTN, 26, 0, 0));
            s.setOnClickListener(v -> {
                otgComputer = comp;
                sp.edit().putBoolean("ac_otg_computer", comp).apply();
                renderBody();
            });
            seg.addView(s, Ui.lp(0, Ui.WRAP, 1));
        }
        otg.addView(seg, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        if (otgComputer) otgComputerUi(otg);
        else otgTargetUi(otg);
        addCard(otg);
    }

    // ------------------------------------------------------------------ ADB via OTG (sungguhan)

    private UsbAdb.Conn usbConn;
    private TextView usbOut;
    private volatile boolean usbBusy;
    private final StringBuilder usbBuf = new StringBuilder();

    private void usbLog(final String s) {
        a.runOnUiThread(() -> {
            usbBuf.append(s).append('\n');
            if (usbBuf.length() > 4000) usbBuf.delete(0, usbBuf.length() - 4000);
            if (usbOut != null) usbOut.setText(usbBuf.toString().trim());
        });
    }

    private void closeUsb() {
        UsbAdb.Conn k = usbConn;
        usbConn = null;
        if (k != null) k.close();
    }

    private void otgComputerUi(LinearLayout otg) {
        final java.util.List<android.hardware.usb.UsbDevice> ds = UsbAdb.devices(a);
        final boolean conn = usbConn != null;
        otg.addView(Sx.text(a, t("This device acts as the computer. Plug the Target into this device with an OTG adapter and a USB cable, and turn on USB debugging on the Target.",
                "Perangkat ini jadi komputer. Colok Target ke perangkat ini dengan adaptor OTG dan kabel USB, lalu nyalakan USB debugging di Target."), 15, 0xFFE6DADA, false),
                Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        addStep(otg, 1, ds.isEmpty() ? t("No ADB device detected over USB", "Belum ada perangkat ADB terdeteksi lewat USB")
                : t("Detected: ", "Terdeteksi: ") + UsbAdb.name(ds.get(0)), !ds.isEmpty());
        addStep(otg, 2, conn ? t("Connected to the Target", "Tersambung ke Target")
                : t("Allow USB debugging on the Target (tick Always allow to save the key)",
                "Izinkan USB debugging di Target (centang Selalu izinkan agar kunci tersimpan)"), conn);
        usbOut = Sx.text(a, usbBuf.toString().trim(), 12, 0xFFB3A7A2, false);
        usbOut.setTypeface(Typeface.MONOSPACE);
        usbOut.setTextIsSelectable(true);
        if (usbBuf.length() > 0) otg.addView(usbOut, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        if (!conn) {
            LinearLayout row = new LinearLayout(a);
            row.addView(btn(t("Refresh", "Cek ulang"), false, v -> renderBody()), Sx.lpm(0, Sx.dp(56), 1, 0, 0, 8, 0));
            row.addView(btn(t("Connect", "Hubungkan"), true, v -> usbConnect()), Ui.lp(0, Sx.dp(56), 1));
            otg.addView(row, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        } else {
            otg.addView(btn(t("Enable TCP/IP (port 5555) on Target", "Aktifkan TCP/IP (port 5555) di Target"), true,
                    v -> usbRun("tcpip 5555", "tcpip:5555")), Sx.lpm(Ui.MATCH, Sx.dp(56), 0, 0, 16, 0, 0));
            otg.addView(btn(t("Grant Xzrex system settings permission on Target", "Beri Xzrex izin ubah pengaturan sistem di Target"), false,
                    v -> usbRun("pm grant", "shell:pm grant " + a.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS")),
                    Sx.lpm(Ui.MATCH, Sx.dp(56), 0, 0, 10, 0, 0));
            otg.addView(btn(t("Start Shizuku on Target", "Jalankan Shizuku di Target"), false,
                    v -> usbRun("start Shizuku", "shell:sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh")),
                    Sx.lpm(Ui.MATCH, Sx.dp(56), 0, 0, 10, 0, 0));
            otg.addView(btn(t("Disconnect", "Putuskan"), false, v -> {
                closeUsb();
                usbLog(t("Disconnected.", "Terputus."));
                renderBody();
            }), Sx.lpm(Ui.MATCH, Sx.dp(56), 0, 0, 10, 0, 0));
        }
    }

    private void usbConnect() {
        if (usbBusy) return;
        java.util.List<android.hardware.usb.UsbDevice> now = UsbAdb.devices(a);
        if (now.isEmpty()) {
            Notice.show(a, t("No ADB device on USB. Check the OTG adapter, cable, and USB debugging on the Target.",
                    "Tidak ada perangkat ADB di USB. Cek adaptor OTG, kabel, dan USB debugging di Target."), 3500);
            renderBody();
            return;
        }
        final android.hardware.usb.UsbDevice d = now.get(0);
        UsbAdb.requestPermission(a, d, granted -> {
            if (!granted) {
                Notice.show(a, t("USB permission denied.", "Izin USB ditolak."), 3000);
                return;
            }
            usbBusy = true;
            usbLog(t("Connecting to ", "Menyambung ke ") + UsbAdb.name(d) + t("... allow USB debugging on the Target if asked.",
                    "... izinkan USB debugging di Target bila diminta."));
            new Thread(() -> {
                try {
                    UsbAdb.Conn k = UsbAdb.open(a, d);
                    usbConn = k;
                    String id = k.exec("shell:id", 8000);
                    usbLog(t("Connected. ", "Tersambung. ") + id);
                } catch (Exception e) {
                    usbLog(t("Failed: ", "Gagal: ") + e.getMessage());
                } finally {
                    usbBusy = false;
                    a.runOnUiThread(this::renderBody);
                }
            }, "xz-usb-connect").start();
        });
    }

    private void usbRun(final String label, final String service) {
        final UsbAdb.Conn k = usbConn;
        if (k == null || usbBusy) return;
        usbBusy = true;
        usbLog("> " + label);
        new Thread(() -> {
            try {
                String r = k.exec(service, 15000);
                usbLog(r.isEmpty() ? "OK" : r);
            } catch (Exception e) {
                usbLog(t("Failed: ", "Gagal: ") + e.getMessage());
                closeUsb();
                a.runOnUiThread(this::renderBody);
            } finally {
                usbBusy = false;
            }
        }, "xz-usb-run").start();
    }

    private void otgTargetUi(LinearLayout otg) {
        otg.addView(Sx.text(a, t("This device is the Target: another device controls it over USB. Turn on USB debugging here, then connect it to the other device.",
                "Perangkat ini adalah Target: dikendalikan perangkat lain lewat USB. Nyalakan USB debugging di sini, lalu sambungkan ke perangkat lain."),
                15, 0xFFE6DADA, false), Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));
        boolean usbDbg;
        try {
            usbDbg = Settings.Global.getInt(a.getContentResolver(), "adb_enabled", 0) == 1;
        } catch (RuntimeException e) {
            usbDbg = false;
        }
        addStep(otg, 1, t("USB debugging on", "USB debugging aktif"), usbDbg);
        addStep(otg, 2, t("Wireless debugging on", "Wireless debugging aktif"), wifiDebugOn());
        addStep(otg, 3, tcpPort.isEmpty() ? t("TCP/IP not active", "TCP/IP belum aktif") : "TCP/IP " + t("active on port ", "aktif di port ") + tcpPort, !tcpPort.isEmpty());
        otg.addView(btn(t("Open Developer options", "Buka Opsi pengembang"), true, v -> openDev()), Sx.lpm(Ui.MATCH, Sx.dp(56), 0, 0, 16, 0, 0));
    }

    // ------------------------------------------------------------------ view kustom

    private final class FrameLayoutX extends LinearLayout {
        private final ImageView iv;

        FrameLayoutX(Context c, int res) {
            super(c);
            setGravity(Gravity.CENTER);
            setBackground(round(0xFF2A2423, 30, 0, 0));
            iv = new ImageView(c);
            iv.setImageResource(res);
            iv.setColorFilter(0xFFE6DADA);
            addView(iv, Ui.lp(Sx.dp(24), Sx.dp(24)));
        }

        void setColor(int col) {
            iv.setColorFilter(col);
        }
    }

    private static final class Ring extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int done;
        private String mode = "";
        private final float dn;

        Ring(Context c) {
            super(c);
            dn = c.getResources().getDisplayMetrics().density;
        }

        void set(int n, String m) {
            done = n;
            mode = m == null ? "" : m;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - 8 * dn;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(7 * dn);
            RectF rf = new RectF(cx - r, cy - r, cx + r, cy + r);
            for (int i = 0; i < 2; i++) {
                p.setColor(i < done ? (done >= 2 ? 0xFF2FD16B : RED) : (done >= 2 ? 0xFF123D22 : RED_D));
                c.drawArc(rf, i == 0 ? 135f : 315f, 150f, false, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF221C1B);
            c.drawCircle(cx, cy, r - 22 * dn, p);
            p.setColor(0xFFFFFFFF);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(46 * dn);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.valueOf(done), cx + 6 * dn, cy + 16 * dn, p);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(0xFF8A7F7B);
            p.setTextSize(22 * dn);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText("/ 2", cx + 10 * dn, cy + 14 * dn, p);
            if (!mode.isEmpty()) {
                p.setTextAlign(Paint.Align.CENTER);
                p.setColor(done >= 2 ? 0xFF4CD964 : 0xFF8A7F7B);
                p.setTextSize(11 * dn);
                c.drawText(mode, cx, cy + 38 * dn, p);
            }
        }
    }
}
