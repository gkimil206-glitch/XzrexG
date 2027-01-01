package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.KeyEvent;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends XzActivity {
    private static final int ORANGE = XzTheme.c(0xFFE8281C), ORANGE_D = XzTheme.c(0xFF4A1410), ROW = XzTheme.c(0xFF1E1B19);

    private TextView maxTv, subTv, libTitle, addTv, crLabel, infoRight;
    private View plusBtn, wlPill, offMark, logoView, stSep, stSpacer;

    private boolean ind() {
        return "id".equals(getSharedPreferences("xzrex_cfg", MODE_PRIVATE).getString("lang", "id"));
    }

    private String t(String en, String id) {
        return ind() ? id : en;
    }

    private int acc() {
        return PageHeader.accent(this) | 0xFF000000;
    }
    private TextView libCount, eng, launchTv, runTitle, runChip, wlState, upTv, levelTv;
    private boolean runningNow;
    private long runStart;
    private LinearLayout libCol;
    private FrameLayout spacePill;
    private Glyph rocket;
    private View energyFill, energyRest;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Ads.init(this);
        Sh.ctx = getApplicationContext();
        GameStore.init(this);
        Ui.edge(this);

        if (getSharedPreferences("xzrex_cfg", MODE_PRIVATE).getBoolean("dev_monitor", false)) DeviceMonitor.show(this);
        final InoBottomNavigation nav = new InoBottomNavigation(this);
        final int navAcc = PageHeader.accent(this) | 0xFF000000;
        nav.setBarBackgroundColor(0xFF1B1514);
        nav.setIndicatorColor(mixColor(navAcc, 0xFF000000, 0.72f));
        nav.setActiveColor(mixColor(navAcc, 0xFFFFFFFF, 0.18f));
        nav.setInactiveColor(0xFFBDB3AF);
        nav.tab("Game", Ui.res(this, R.drawable.game).mutate())
                .tab("Profile", Ui.res(this, R.drawable.profile).mutate())
                .tab("Settings", Ui.res(this, R.drawable.settings).mutate());
        final int navBottom = Ui.dp(14);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pl = Ui.dp(16), pt = Ui.dp(14), pr = Ui.dp(16), pb = Ui.dp(100);
        root.setPadding(pl, pt, pr, pb);
        sv.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            root.setPadding(pl + sf[0], pt, pr + sf[2], pb + sf[3]);
            FrameLayout.LayoutParams nl = (FrameLayout.LayoutParams) nav.getLayoutParams();
            if (nl != null) {
                nl.bottomMargin = navBottom + sf[3];
                nav.setLayoutParams(nl);
            }
            return ins;
        });
        sv.addView(root, new ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));

        root.addView(buildBanner(), Ui.lp(Ui.MATCH, Ui.WRAP));

        LinearLayout sec = new LinearLayout(this);
        sec.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this);
        bar.setBackground(Ui.res(this, R.drawable.bx_ffff3a2a_2_00000000));
        sec.addView(bar, Ui.lpm(Ui.dp(3), Ui.dp(16), 0, 5, 0, 8, 0));
        libTitle = Ui.text(this, "Game Library", 17, Ui.TXT, true);
        sec.addView(libTitle);
        libCount = Ui.text(this, "0 / " + GameStore.MAX_LIB, 13, Ui.MUT, true);
        sec.addView(libCount, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 2, 0, 0));
        View sp = new View(this);
        sec.addView(sp, Ui.lp(0, 1, 1));
        sec.addView(addPill());
        root.addView(sec, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 2, 12));

        libCol = new LinearLayout(this);
        libCol.setOrientation(LinearLayout.VERTICAL);
        root.addView(libCol, Ui.lp(Ui.MATCH, Ui.WRAP));

        final View page1 = ProfilePage.build(this);
        final View page2 = SettingsPage.build(this);

        InoViewPager pager = new InoViewPager(this);
        pager.addView(sv, new ViewGroup.MarginLayoutParams(Ui.MATCH, Ui.MATCH));
        pager.addView(page1, new ViewGroup.MarginLayoutParams(Ui.MATCH, Ui.MATCH));
        pager.addView(page2, new ViewGroup.MarginLayoutParams(Ui.MATCH, Ui.MATCH));
        nav.setupWithViewPager(pager);
        mainPager = pager;
        openTab(getIntent());

        final FrameLayout host = new FrameLayout(this);
        host.setBackground(Ui.res(this, R.drawable.bg_lobby));
        final FrameLayout.LayoutParams pagerLp = new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH);
        pagerLp.topMargin = Ui.dp(110);
        host.addView(pager, pagerLp);

        // Header tetap di atas: judul berganti sesuai halaman, tidak ikut bergeser bersama isi halaman.
        final View header = PageHeader.build(this, "Game");
        final TextView headTitle = PageHeader.title(header);
        final int hl = Ui.dp(20), hr = Ui.dp(20);
        header.setPadding(hl, Ui.dp(16), hr, Ui.dp(8));
        host.addView(header, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.TOP));
        header.addOnLayoutChangeListener((view, left, top, right, bottom, oLeft, oTop, oRight, oBottom) -> {
            int hh = bottom - top;
            if (hh > 0 && pagerLp.topMargin != hh) {
                pagerLp.topMargin = hh;
                pager.setLayoutParams(pagerLp);
            }
        });
        host.setOnApplyWindowInsetsListener((v, ins) -> {
            int[] sf = Ui.safe(ins);
            header.setPadding(hl + sf[0], Ui.dp(16) + sf[1], hr + sf[2], Ui.dp(8));
            return ins;
        });
        final String[] titles = {"Game", "Profile", "Settings"};
        pager.addOnPageChangeListener(new InoViewPager.OnPageChangeListener() {
            @Override
            public void onPageScrolled(int position, float off) {
                int target = Math.min(2, off < 0.5f ? position : position + 1);
                headTitle.setText(titles[target]);
                headTitle.setAlpha(off < 0.5f ? 1f - 2f * off : 2f * off - 1f);
            }

            @Override
            public void onPageSelected(int position) {
                headTitle.setText(titles[Math.min(2, position)]);
                headTitle.setAlpha(1f);
            }
        });
                host.addView(nav, new FrameLayout.LayoutParams(Ui.dp(244), Ui.dp(56), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        ((FrameLayout.LayoutParams) nav.getLayoutParams()).bottomMargin = navBottom;
        setContentView(host);
        sv.requestApplyInsets();
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        GameLabsPage.onResult(req, res, data);
        SettingsPage.onResult(req, res);
    }

    private final Runnable levelTick = new Runnable() {
        @Override
        public void run() {
            Sh.pullBinder();
            askShizuku();
            if (levelTv != null) {
                updateRunning();
                updateLevel();
            }
            levelTv.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onPause() {
        super.onPause();
        if (levelTv != null) levelTv.removeCallbacks(levelTick);
        PermissionDialog.hide();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (levelTv != null) {
            levelTv.removeCallbacks(levelTick);
            levelTv.postDelayed(levelTick, 2000);
        }
        ProfilePage.refresh();
        GameGfx.restoreIfStale(this);
        Fb.sync(this, () -> {
            PageHeader.applyPlan(MainActivity.this);
            ProfilePage.refresh();
            Fb.showUpdate(MainActivity.this);
        });
        Fb.showUpdate(this);
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        PermissionDialog.check(this);
        AutoStart.ensure(this);
        Sh.ctx = getApplicationContext();
        Sh.pullBinder();
        Sh.autoDetectRoot(() -> {
            updateRunning();
            updateLevel();
            SettingsPage.refresh();
        });
        SettingsPage.refresh();
        GameStore.endSession();
        GameStore.scan(this);
        applyLang();
        refresh();
    }

    private InoViewPager mainPager;

    private void openTab(android.content.Intent i) {
        final int tab = i == null ? -1 : i.getIntExtra("tab", -1);
        if (tab >= 0 && mainPager != null) mainPager.post(() -> mainPager.setCurrentItem(tab, false));
    }

    @Override
    protected void onNewIntent(android.content.Intent i) {
        super.onNewIntent(i);
        openTab(i);
    }

    private static boolean autoActShown, shizukuAsked;

    /** Munculkan dialog izin Shizuku begitu layanannya terdeteksi. */
    private void askShizuku() {
        if (shizukuAsked || !Sh.running() || Sh.granted()) return;
        shizukuAsked = true;
        Sh.requestPermission();
    }

    /** Bila Xzrex belum aktif saat aplikasi dibuka, Activation Center muncul sendiri (sekali per sesi). */
    private void autoActivation() {
        if (autoActShown || Sh.ready2()) return;
        autoActShown = true;
        getWindow().getDecorView().postDelayed(() -> {
            if (isFinishing() || Sh.ready2() || ActivationCenter.showing()) return;
            ActivationCenter.onDismiss = this::updateRunning;
            ActivationCenter.show(this);
        }, 1500);
    }

    /** Kartu Running: aktif bila Shizuku sudah diberi izin; bila belum, ketuk membuka Activation Center. */
    private void updateRunning() {
        android.content.SharedPreferences cfg = getSharedPreferences("xzrex_cfg", MODE_PRIVATE);
        boolean on = Sh.ready2() && !cfg.getBoolean("stopped", false);
        if (on && !runningNow) {
            runStart = android.os.SystemClock.elapsedRealtime();
            cfg.edit().putLong("last_run", System.currentTimeMillis()).apply();
        }
        runningNow = on;
        runTitle.setText(on ? t("Running", "Berjalan") : t("Activation Required", "Aktivasi Diperlukan"));
        runChip.setText(on ? (Sh.mode() == 3 ? "Root" : "Shell") : t("Stopped", "Berhenti"));
        wlState.setText(on ? t("Active", "Aktif") : t("Inactive", "Nonaktif"));
        if (wlPill != null) wlPill.setVisibility(on ? View.VISIBLE : View.GONE);
        if (subTv != null) {
            subTv.setText(t("Tap to activate Xzrex", "Ketuk untuk mengaktifkan Xzrex"));
            subTv.setVisibility(on ? View.GONE : View.VISIBLE);
        }
        if (offMark != null) offMark.setVisibility(on ? View.GONE : View.VISIBLE);
        if (logoView != null) logoView.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) {
            long last = cfg.getLong("last_run", 0);
            String when = last == 0 ? t("never", "belum pernah")
                    : new java.text.SimpleDateFormat("dd MMM HH:mm", ind() ? new Locale("id", "ID") : Locale.ENGLISH).format(new java.util.Date(last));
            if (upTv != null) {
                upTv.setText(t("Last: ", "Terakhir: ") + when);
                upTv.setTextSize(13);
                upTv.setTypeface(upTv.getTypeface(), android.graphics.Typeface.NORMAL);
                upTv.setTextColor(0xFFFFD0CA);
            }
            if (infoRight != null) {
                infoRight.setText(t("Boot Active", "Boot Aktif"));
                infoRight.setTextSize(13);
                infoRight.setTypeface(infoRight.getTypeface(), android.graphics.Typeface.BOLD);
                infoRight.setTextColor(0xFFFFFFFF);
            }
            if (stSep != null) stSep.setVisibility(View.VISIBLE);
            if (stSpacer != null) stSpacer.setVisibility(View.GONE);
        } else {
            if (upTv != null) {
                upTv.setTextSize(14);
                upTv.setTypeface(upTv.getTypeface(), android.graphics.Typeface.BOLD);
                upTv.setTextColor(0xFFFFFFFF);
            }
            if (infoRight != null) {
                infoRight.setText("PID " + android.os.Process.myPid() + "  |  UID " + android.os.Process.myUid() + "  |  Ver 100");
                infoRight.setTextSize(11);
                infoRight.setTypeface(infoRight.getTypeface(), android.graphics.Typeface.NORMAL);
                infoRight.setTextColor(0xFFFFD0CA);
            }
            if (stSep != null) stSep.setVisibility(View.GONE);
            if (stSpacer != null) stSpacer.setVisibility(View.VISIBLE);
        }
    }

    private static int mixColor(int c, int to, float t) {
        int r = Math.round(((c >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = Math.round(((c >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = Math.round((c & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void stopXzrex() {
        getSharedPreferences("xzrex_cfg", MODE_PRIVATE).edit().putBoolean("stopped", true).apply();
        try {
            startService(new Intent(this, PanelService.class).setAction(PanelService.ACTION_STOP));
        } catch (RuntimeException ignored) {
        }
        updateRunning();
        toast(t("Xzrex Not Running", "Xzrex Berhenti"));
    }

    private void onRunCardClick() {
        if (runningNow) {
            Dlg.show(this, "Hentikan Xzrex", "Konfirmasi Tindakan",
                    "Yakin ingin menghentikan Xzrex sekarang? Panel melayang ditutup dan status kembali ke Not Running.",
                    "Batal", "Hentikan", this::stopXzrex);
        } else if (Sh.ready2()) {
            Dlg.show(this, "Jalankan Xzrex", "Konfirmasi Tindakan",
                    "Shizuku sudah aktif. Jalankan Xzrex sekarang?",
                    "Batal", "Jalankan", () -> {
                        getSharedPreferences("xzrex_cfg", MODE_PRIVATE).edit().putBoolean("stopped", false).apply();
                        updateRunning();
                        toast(t("Xzrex Running", "Xzrex Berjalan"));
                    });
        } else {
            ActivationCenter.onDismiss = this::updateRunning;
            ActivationCenter.show(this);
        }
    }

    private View buildHeader() {
        return PageHeader.build(this, "Game");
    }

    private GradientDrawable box(int color, int stroke, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Ui.dp(radiusDp));
        if (stroke != 0) d.setStroke(Ui.dp(1), stroke);
        return d;
    }

    private LinearLayout infoPill() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(Ui.dp(14), Ui.dp(9), Ui.dp(14), Ui.dp(9));
        l.setBackground(box(XzTheme.c(0x66200504), 0x22FFFFFF, 14));
        return l;
    }

    private View buildBanner() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // ===== Kartu Running =====
        FrameLayout run = new FrameLayout(this);
        run.setBackground(new CutBg(Ui.dp(18)));
        Glyph logo = new Glyph(this, Glyph.LOGO2, 0x22FFFFFF);
        FrameLayout.LayoutParams lg = new FrameLayout.LayoutParams(Ui.dp(90), Ui.dp(120), Gravity.END | Gravity.BOTTOM);
        lg.setMargins(0, 0, Ui.dp(14), Ui.dp(6));
        logoView = logo;
        run.addView(logo, lg);
        FrameLayout om = new FrameLayout(this);
        GradientDrawable omBg = new GradientDrawable();
        omBg.setShape(GradientDrawable.OVAL);
        omBg.setColor(0x0DFFFFFF);
        omBg.setStroke(Ui.dp(12), 0x1CFFFFFF);
        om.setBackground(omBg);
        ImageView omx = new ImageView(this);
        omx.setImageResource(R.drawable.ic_close);
        omx.setColorFilter(0xFFFFFFFF);
        omx.setAlpha(0.16f);
        om.addView(omx, new FrameLayout.LayoutParams(Ui.dp(84), Ui.dp(84), Gravity.CENTER));
        FrameLayout.LayoutParams ol = new FrameLayout.LayoutParams(Ui.dp(150), Ui.dp(150), Gravity.END | Gravity.CENTER_VERTICAL);
        ol.setMargins(0, 0, Ui.dp(-44), 0);
        om.setVisibility(View.GONE);
        offMark = om;
        run.addView(om, ol);

        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(18), Ui.dp(16));

        LinearLayout r1 = new LinearLayout(this);
        r1.setGravity(Gravity.CENTER_VERTICAL);
        runTitle = Ui.text(this, "Not Running", 24, 0xFFFFFFFF, true);
        r1.addView(runTitle);
        TextView chip = Ui.text(this, "Off", 12, XzTheme.c(0xFF4A0D0A), true);
        runChip = chip;
        chip.setPadding(Ui.dp(12), Ui.dp(5), Ui.dp(12), Ui.dp(5));
        chip.setBackground(box(0xFFFFB8B0, 0, 20));
        r1.addView(chip, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        r1.addView(new View(this), Ui.lp(0, 1, 1));
        LinearLayout pw = new LinearLayout(this);
        pw.setGravity(Gravity.CENTER);
        pw.setBackground(box(XzTheme.c(0x55200504), 0, 20));
        pw.addView(new Glyph(this, Glyph.POWER, 0xFFFFFFFF), Ui.lp(Ui.dp(16), Ui.dp(16)));
        pw.addView(new Glyph(this, Glyph.RIGHT, 0xFFFFFFFF), Ui.lpm(Ui.dp(14), Ui.dp(14), 0, 14, 0, 0, 0));
        pw.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
        pw.setOnClickListener(v -> onRunCardClick());
        r1.addView(pw, Ui.lp(Ui.WRAP, Ui.dp(36)));
        in.addView(r1);
        subTv = Ui.text(this, "", 18, 0xFFFFE0DC, false);
        subTv.setVisibility(View.GONE);
        in.addView(subTv, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 16, 0, 2));

        LinearLayout wl = infoPill();
        wl.addView(new Glyph(this, Glyph.BOLT, 0xFFFFB8B0), Ui.lp(Ui.dp(14), Ui.dp(14)));
        wl.addView(Ui.text(this, "Wakelock", 13, 0xFFFFD0CA, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 8, 0, 0, 0));
        View sep = new View(this);
        sep.setBackgroundColor(0x44FFFFFF);
        wl.addView(sep, Ui.lpm(Ui.dp(1), Ui.dp(14), 0, 10, 0, 10, 0));
        wlState = Ui.text(this, "Inactive", 13, 0xFFFFFFFF, true);
        wl.addView(wlState);
        wlPill = wl;
        in.addView(wl, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 14, 0, 0));

        LinearLayout st = infoPill();
        st.addView(new Glyph(this, Glyph.CLOCK, 0xFFFFB8B0), Ui.lp(Ui.dp(16), Ui.dp(16)));
        final TextView up = Ui.text(this, "00:00:00", 14, 0xFFFFFFFF, true);
        upTv = up;
        st.addView(up, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 8, 0, 0, 0));
        stSep = new View(this);
        stSep.setBackgroundColor(0x44FFFFFF);
        stSep.setVisibility(View.GONE);
        st.addView(stSep, Ui.lpm(Ui.dp(1), Ui.dp(14), 0, 10, 0, 10, 0));
        stSpacer = new View(this);
        st.addView(stSpacer, Ui.lp(0, 1, 1));
        infoRight = Ui.text(this, "PID " + android.os.Process.myPid() + "  |  UID " + android.os.Process.myUid() + "  |  Ver 100", 11, 0xFFFFD0CA, false);
        st.addView(infoRight);
        in.addView(st, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 10, 0, 0));
        run.addView(in, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        up.post(new Runnable() {
            @Override
            public void run() {
                if (runningNow) {
                    long s = (android.os.SystemClock.elapsedRealtime() - runStart) / 1000;
                    up.setText(String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
                }
                up.postDelayed(this, 1000);
            }
        });
        run.setClickable(true);
        run.setOnClickListener(v -> onRunCardClick());
        col.addView(run, Ui.lp(Ui.MATCH, Ui.WRAP));

        // ===== Kartu Credit / Energy =====
        LinearLayout cr = new LinearLayout(this);
        cr.setOrientation(LinearLayout.VERTICAL);
        cr.setPadding(Ui.dp(18), Ui.dp(14), Ui.dp(18), Ui.dp(16));
        cr.setBackground(box(0xFF1A1111, XzTheme.c(0xFF3A2020), 22));
        LinearLayout crHead = new LinearLayout(this);
        crHead.setGravity(Gravity.CENTER_VERTICAL);
        crLabel = Ui.text(this, "Credit", 13, 0xFFC9A8A8, false);
        crHead.addView(crLabel, Ui.lp(0, Ui.WRAP, 1));
        levelTv = Ui.text(this, "LV 1", 12, 0xFFFFFFFF, true);
        levelTv.setPadding(Ui.dp(12), Ui.dp(4), Ui.dp(12), Ui.dp(4));
        levelTv.setBackground(box(XzTheme.c(0xFF8E1710), 0, 20));
        crHead.addView(levelTv);
        cr.addView(crHead, Ui.lp(Ui.MATCH, Ui.WRAP));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout ring = new FrameLayout(this);
        ring.setBackgroundResource(R.drawable.bg_energy_ring);
        ring.addView(new Glyph(this, Glyph.BOLT, XzTheme.c(0xFFFF3A2A)), new FrameLayout.LayoutParams(Ui.dp(16), Ui.dp(16), Gravity.CENTER));
        LinearLayout ev = new LinearLayout(this);
        ev.setGravity(Gravity.BOTTOM);
        eng = Ui.text(this, "0", 26, 0xFFFFFFFF, true);
        ev.addView(eng);
        maxTv = Ui.text(this, " /" + GameStore.MAX_ENERGY, 17, 0xFFFFB0A8, false);
        ev.addView(maxTv);
        plusBtn = null;
        ev.setClickable(true);
        ev.setOnClickListener(v -> {
            if (GameStore.unlimited()) {
                toast(t("Unlimited energy", "Energi unlimited"));
            } else {
                Ads.showRewarded(this, () -> {
                    GameStore.addEnergy(LowEnergySheet.AD_REWARD);
                    refresh();
                    toast(t("Energy +", "Energi +") + LowEnergySheet.AD_REWARD);
                });
            }
        });
        row.addView(ev, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 0, 0));
        row.addView(new View(this), Ui.lp(0, 1, 1));

        spacePill = new FrameLayout(this);
        LinearLayout pt = new LinearLayout(this);
        pt.setGravity(Gravity.CENTER_VERTICAL);
        launchTv = Ui.text(this, "Launch", 15, 0xFFFFFFFF, true);
        pt.addView(launchTv);
        rocket = new Glyph(this, Glyph.ROCKET_FILL, 0xFF6E5F58);
        pt.addView(rocket, Ui.lpm(Ui.dp(20), Ui.dp(20), 0, 10, 0, 0, 0));
        pt.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
        spacePill.addView(pt, new FrameLayout.LayoutParams(Ui.WRAP, Ui.MATCH, Gravity.CENTER));
        spacePill.setClickable(true);
        spacePill.setOnClickListener(v -> {
            if (ActivationCenter.level(this) < 2) {
                ActivationCenter.onDismiss = this::updateRunning;
                ActivationCenter.show(this);
                return;
            }
            if (GameStore.games.isEmpty()) {
                toast(t("No games in the library yet", "Belum ada game di library"));
                return;
            }
            ArrayList<Game> rr = GameStore.recent();
            openGameSpace(rr.isEmpty() ? 0 : GameStore.games.indexOf(rr.get(0)));
        });
        row.addView(spacePill, Ui.lp(Ui.WRAP, Ui.dp(46)));
        cr.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 8, 0, 0));

        LinearLayout track = new LinearLayout(this);
        track.setBackground(box(0xFF2A1A1A, 0, 4));
        energyFill = new View(this);
        energyFill.setBackground(box(XzTheme.c(0xFFFF8F84), 0, 4));
        track.addView(energyFill, Ui.lp(0, Ui.MATCH, 0));
        energyRest = new View(this);
        track.addView(energyRest, Ui.lp(0, Ui.MATCH, 1));
        cr.addView(track, Ui.lpm(Ui.MATCH, Ui.dp(6), 0, 0, 14, 0, 0));
        col.addView(cr, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));
        return col;
    }

    private boolean floatingOn() {
        return ActivationCenter.level(this) >= 1;
    }

    private String floatLabel() {
        return floatingOn() ? "ON - muncul saat Launch" : "OFF - tidak ditampilkan";
    }

    private View buildFeatures() {
        String[][] f = {
                {"Crosshair Assistant", "Titik bidik di layar"},
                {"Monitoring Info", "FPS, CPU, RAM, suhu"},
                {"Ping Optimizer", "Stabilkan jaringan"},
                {"Speed UP", "Percepat performa"},
                {"Pembersih RAM", "Bersihkan memori"},
                {"Do Not Disturb", "Blokir notifikasi"},
                {"Kunci Orientasi", "Kunci rotasi layar"},
                {"Screenshot", "Tangkap layar cepat"},
                {"Tampilkan Sentuhan", "Visual titik sentuh"},
                {"Sensitivity", "Atur sensitivitas"},
                {"Visual Settings", "Filter & ANGLE"},
                {"Floating Panel", "Aktif saat Launch"}
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout sec = new LinearLayout(this);
        sec.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this);
        bar.setBackground(Ui.res(this, R.drawable.bx_ffff3a2a_2_00000000));
        sec.addView(bar, Ui.lpm(Ui.dp(3), Ui.dp(16), 0, 5, 0, 8, 0));
        sec.addView(Ui.text(this, "Fitur Xzrex", 21, Ui.TXT, true));
        box.addView(sec, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 22, 0, 12));
        for (int i = 0; i < f.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            for (int k = 0; k < 2; k++) {
                LinearLayout c = new LinearLayout(this);
                c.setOrientation(LinearLayout.VERTICAL);
                c.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
                c.setBackground(box(0xFF1A1111, XzTheme.c(0xFF3A2020), 16));
                LinearLayout h = new LinearLayout(this);
                h.setGravity(Gravity.CENTER_VERTICAL);
                View dot = new View(this);
                dot.setBackground(box(XzTheme.c(0xFFE8281C), 0, 4));
                h.addView(dot, Ui.lp(Ui.dp(8), Ui.dp(8)));
                TextView n = Ui.text(this, f[i + k][0], 14, 0xFFFFFFFF, true);
                n.setSingleLine(true);
                h.addView(n, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 8, 0, 0, 0));
                c.addView(h);
                final String fname = f[i + k][0];
                final boolean isFloat = fname.equals("Floating Panel");
                final TextView sub = Ui.text(this, isFloat ? floatLabel() : f[i + k][1], 12, isFloat ? XzTheme.c(0xFFFF6A5A) : 0xFF9A7A7A, isFloat);
                c.addView(sub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 5, 0, 0));
                final String desc = f[i + k][1];
                c.setOnClickListener(v -> {
                    if (isFloat) {
                        if (!ActivationCenter.requireLevel1(this)) return;
                        toast("Floating Panel otomatis aktif saat Launch");
                    } else {
                        toast(fname + ": " + desc + " (aktif di Floating Panel)");
                    }
                });
                row.addView(c, Ui.lpm(0, Ui.WRAP, 1, k == 0 ? 0 : 5, 0, k == 0 ? 5 : 0, 0));
            }
            box.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 10));
        }
        return box;
    }

    private View addPill() {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(Ui.res(this, R.drawable.bx_ff1f1b19_15_00000000));
        b.setPadding(Ui.dp(14), Ui.dp(3), Ui.dp(4), Ui.dp(3));
        addTv = Ui.text(this, "Add Game", 14, 0xFFE8E0D8, true);
        b.addView(addTv);
        FrameLayout c = new FrameLayout(this);
        c.setBackground(Ui.res(this, R.drawable.bx_ff4a1410_12_00000000));
        c.addView(new Glyph(this, Glyph.PLUS, XzTheme.c(0xFFFF3A2A)), new FrameLayout.LayoutParams(Ui.dp(12), Ui.dp(12), Gravity.CENTER));
        b.addView(c, Ui.lpm(Ui.dp(24), Ui.dp(24), 0, 10, 0, 0, 0));
        b.setOnClickListener(v -> addGameClick());
        return b;
    }

    /** Add Game: bila akses Level 1 belum aktif, tampilkan Activation Center dulu. */
    private void addGameClick() {
        if (ActivationCenter.level(this) < 2) {
            ActivationCenter.onDismiss = this::updateRunning;
            ActivationCenter.show(this);
            return;
        }
        showSelector();
    }

    /** Terapkan bahasa terpilih ke teks yang dibuat sekali di awal. */
    private void applyLang() {
        if (libTitle != null) libTitle.setText(t("Game Library", "Library Game"));
        if (addTv != null) addTv.setText(t("Add Game", "Tambah Game"));
        if (crLabel != null) crLabel.setText(t("Credit", "Kredit"));
        if (launchTv != null) launchTv.setText(t("Launch", "Luncurkan"));
    }

    /** Level = tahap aktivasi (0-2) dari Activation Center. */
    private void updateLevel() {
        int lv = ActivationCenter.level(this);
        levelTv.setText("LV " + lv + "/3");
        levelTv.setBackground(box(lv >= 2 ? 0xFF1E8E3E : XzTheme.c(0xFF8E1710), 0, 20));
    }

    private void refresh() {
        updateRunning();
        updateLevel();
        boolean unl = GameStore.unlimited();
        eng.setText(unl ? "∞  Unlimited" : String.valueOf(GameStore.energy));
        eng.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, unl ? 24 : 26);
        if (maxTv != null) maxTv.setVisibility(unl ? View.GONE : View.VISIBLE);
        if (plusBtn != null) plusBtn.setVisibility(unl ? View.GONE : View.VISIBLE);
        float ef = GameStore.unlimited() ? 1f : Math.max(0f, Math.min(1f, GameStore.energy / (float) GameStore.MAX_ENERGY));
        ((LinearLayout.LayoutParams) energyFill.getLayoutParams()).weight = ef;
        ((LinearLayout.LayoutParams) energyRest.getLayoutParams()).weight = 1f - ef;
        energyFill.requestLayout();
        libCount.setText(GameStore.games.size() + " / " + GameStore.MAX_LIB);
        boolean has = !GameStore.games.isEmpty();
        int lc = mixColor(acc(), 0xFF000000, 0.8f);
        spacePill.setBackground(box(mixColor(acc(), 0xFFFFFFFF, 0.62f), 0, 23));
        launchTv.setTextColor(lc);
        rocket.setColor(lc);

        libCol.removeAllViews();
        if (!has) {
            libCol.addView(emptyCard(), Ui.lp(Ui.MATCH, Ui.WRAP));
            return;
        }
        for (Game g : new ArrayList<>(GameStore.games)) {
            libCol.addView(gameRow(g), Ui.lpm(Ui.MATCH, Ui.dp(72), 0, 0, 0, 0, 12));
        }
    }

    private View emptyCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(Ui.dp(20), Ui.dp(24), Ui.dp(20), Ui.dp(24));
        c.setBackground(box(0xFF1A1111, 0, 28));
        ImageView ge = new ImageView(this);
        ge.setImageResource(R.drawable.ge);
        ge.setColorFilter(mixColor(acc(), 0xFFFFFFFF, 0.55f));
        c.addView(ge, Ui.lp(Ui.dp(30), Ui.dp(30)));
        TextView t = Ui.text(this, this.t("No Games Yet!", "Belum Ada Game!"), 22, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        c.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 14, 0, 6));
        TextView s = Ui.text(this, this.t("Add your favorite games and enjoy playing with macros and various other settings", "Tambahkan game favoritmu dan main dengan macro serta berbagai pengaturan lainnya"), 13, 0xFFD6CCC8, false);
        s.setGravity(Gravity.CENTER);
        c.addView(s, Ui.lp(Ui.WRAP, Ui.WRAP));
        c.setClickable(true);
        c.setOnClickListener(v -> addGameClick());
        return c;
    }

    private View gameRow(final Game g) {
        FrameLayout r = new FrameLayout(this);
        r.setBackground(Ui.res(this, R.drawable.bx_ff1a1715_22_00000000));
        r.setClipToOutline(true);

        Drawable ic = null;
        try {
            ic = getPackageManager().getApplicationIcon(g.pkg);
        } catch (Exception ignored) {
        }
        r.addView(new BlurBg(this, ic, g.color), new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(Ui.dp(12), 0, Ui.dp(14), 0);

        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(Ui.res(this, R.drawable.bx_cc1e1b19_15_00000000));
        tile.addView(Ui.icon(this, g, 43), new FrameLayout.LayoutParams(Ui.dp(43), Ui.dp(43), Gravity.CENTER));
        c.addView(tile, Ui.lp(Ui.dp(50), Ui.dp(50)));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView n = Ui.text(this, g.name, 21, 0xFFFFFFFF, true);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(n);
        LinearLayout tm = new LinearLayout(this);
        tm.setGravity(Gravity.CENTER_VERTICAL);
        tm.addView(new Glyph(this, Glyph.CLOCK, 0xFF9A9088), Ui.lp(Ui.dp(15), Ui.dp(15)));
        tm.addView(Ui.text(this, g.timeLabel(), 16, 0xFF9A9088, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 8, 0, 0, 0));
        t.addView(tm, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 0));
        c.addView(t, Ui.lpm(0, Ui.WRAP, 1, 14, 0, 8, 0));

        FrameLayout chev = new FrameLayout(this);
        chev.setBackground(Ui.res(this, R.drawable.bx_cc2a2623_15_00000000));
        chev.addView(new Glyph(this, Glyph.RIGHT, 0xFFBDB3AB), new FrameLayout.LayoutParams(Ui.dp(14), Ui.dp(14), Gravity.CENTER));
        c.addView(chev, Ui.lp(Ui.dp(30), Ui.dp(30)));
        r.addView(c, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        View border = new View(this);
        border.setBackground(Ui.res(this, R.drawable.bx_00000000_22_ff3a3531));
        r.addView(border, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        r.setOnClickListener(v -> showLaunch(g));
        return r;
    }

    private void toast(String s) {
        Notice.show(this, s);
    }

    private void openGameSpace(int idx) {
        if (GameStore.games.isEmpty()) {
            toast("Library kosong");
            return;
        }
        Intent i = new Intent(this, GameSpaceActivity.class);
        i.putExtra("idx", Math.max(0, idx));
        startActivity(i);
    }

    private Dialog bottomDialog(View body, boolean full) {
        // garis kecil (grip) di tengah atas, digambar di atas isi sheet
        FrameLayout content = new FrameLayout(this);
        content.addView(body, new FrameLayout.LayoutParams(Ui.MATCH, full ? Ui.MATCH : Ui.WRAP));
        View grip = new View(this);
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(0xCCFFFFFF);
        gd.setCornerRadius(Ui.dp(3));
        grip.setBackground(gd);
        FrameLayout.LayoutParams gl = new FrameLayout.LayoutParams(Ui.dp(44), Ui.dp(5), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        gl.topMargin = Ui.dp(12);
        content.addView(grip, gl);
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        int hpx = full ? (int) (getResources().getDisplayMetrics().heightPixels * 0.88f) : Ui.WRAP;
        final SwipeSheet ss = new SwipeSheet(this, content, hpx, d);
        d.setContentView(ss);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setLayout(Ui.MATCH, Ui.MATCH);
        w.setGravity(Gravity.BOTTOM);
        w.setWindowAnimations(0);
        d.setOnKeyListener((dd, key, ev) -> {
            if (key == KeyEvent.KEYCODE_BACK && ev.getAction() == KeyEvent.ACTION_UP) {
                ss.close();
                return true;
            }
            return false;
        });
        Ui.prepDialog(this, d);
        return d;
    }

    private Drawable sheetBg() {
        return Ui.res(this, R.drawable.bg_sheet);
    }

    private android.graphics.drawable.GradientDrawable shape(int fill, float r, int stroke, float sw) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(Ui.dp(r));
        if (sw > 0) g.setStroke(Math.max(1, Ui.dp(sw)), stroke);
        return g;
    }

    /** Panel Game Mode: kartu game, dua mode (Overdrive / Balance) dengan biaya kredit, dan geser "Open to Game". */
    private void showLaunch(final Game g) {
        final int acc = acc();
        final int pastel = mixColor(acc, 0xFFFFFFFF, 0.62f);
        final int dark = mixColor(acc, 0xFF000000, 0.8f);
        final int selBg = mixColor(acc, 0xFF000000, 0.78f);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(sheetBg());
        sheet.setPadding(Ui.dp(14), Ui.dp(20), Ui.dp(14), Ui.dp(24));
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(sheet);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            d.getWindow().setGravity(Gravity.BOTTOM);
            d.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        if (d.getWindow() != null) {
            d.getWindow().setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        // kartu game: nama + paket | ikon | Game Mode + mode terpilih
        FrameLayout headBox = new FrameLayout(this);
        headBox.setBackground(box(0xFF1A1D1B, 0, 26));
        headBox.setClipToOutline(true);
        Drawable gic = null;
        try {
            gic = getPackageManager().getApplicationIcon(g.pkg);
        } catch (Exception ignored) {
        }
        headBox.addView(new BlurBg(this, gic, g.color), new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(14), Ui.dp(22), Ui.dp(14), Ui.dp(22));
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView nm = Ui.text(this, g.name, 18, 0xFFFFFFFF, true);
        nm.setGravity(Gravity.CENTER);
        left.addView(nm);
        TextView pk = Ui.text(this, g.pkg, 12, 0xFFD0CAC3, false);
        pk.setGravity(Gravity.CENTER);
        left.addView(pk, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 0));
        head.addView(left, Ui.lp(0, Ui.WRAP, 1));
        head.addView(Ui.icon(this, g, 68), Ui.lpm(Ui.dp(68), Ui.dp(68), 0, 6, 0, 6, 0));
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView gm = Ui.text(this, t("Game Mode", "Mode Game"), 18, 0xFFFFFFFF, true);
        gm.setGravity(Gravity.CENTER);
        right.addView(gm);
        final TextView sel = Ui.text(this, "Overdrive", 14, 0xFFD0CAC3, false);
        sel.setGravity(Gravity.CENTER);
        right.addView(sel, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 0));
        head.addView(right, Ui.lp(0, Ui.WRAP, 1));
        headBox.addView(head, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        sheet.addView(headBox, Ui.lp(Ui.MATCH, Ui.WRAP));

        // dua kartu mode
        final String[] names = {"Overdrive", "Balance"};
        final int[] costs = {180, 40};
        final int[] icons = {R.drawable.gp_ic_speed, R.drawable.ic_balance};
        final int[] mode = {0};
        final LinearLayout[] cards = new LinearLayout[2];
        final ImageView[] iv = new ImageView[2];
        final TextView[] tt = new TextView[2];
        final SlideView sl = new SlideView(this, t("OPEN TO GAME", "BUKA GAME"));
        LinearLayout modes = new LinearLayout(this);
        for (int i = 0; i < 2; i++) {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(Ui.dp(8), Ui.dp(30), Ui.dp(8), Ui.dp(26));
            ImageView ic = new ImageView(this);
            ic.setImageResource(icons[i]);
            c.addView(ic, Ui.lp(Ui.dp(44), Ui.dp(44)));
            TextView t1 = Ui.text(this, names[i], 20, 0xFFFFFFFF, true);
            c.addView(t1, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 22, 0, 12));
            TextView chip = Ui.text(this, costs[i] + " Credits", 15, dark, true);
            chip.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(6));
            chip.setBackground(box(pastel, 0, 20));
            c.addView(chip);
            cards[i] = c;
            iv[i] = ic;
            tt[i] = t1;
            final int idx = i;
            c.setOnClickListener(v -> {
                mode[0] = idx;
                sel.setText(names[idx]);
                styleLaunchModes(cards, iv, selBg, pastel, mode[0]);
                sl.setActiveLook(!GameStore.lacks(costs[idx]));
            });
            modes.addView(c, Ui.lpm(0, Ui.WRAP, 1, i == 0 ? 0 : 5, 0, i == 0 ? 5 : 0, 0));
        }
        styleLaunchModes(cards, iv, selBg, pastel, 0);
        sheet.addView(modes, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 12, 0, 0));

        sl.setActiveLook(!GameStore.lacks(costs[0]));
        sl.setOnBlocked(() -> toast(t("Not enough credits", "Kredit tidak cukup")));
        sl.setOnDone(() -> {
            d.dismiss();
            int idx = GameStore.games.indexOf(g);
            int need = costs[mode[0]];
            if (GameStore.lacks(need)) {
                LowEnergySheet.show(this, need);
                return;
            }
            if (mode[0] == 0) {
                openGameSpace(idx);
            } else {
                startActivity(LaunchActivity.intent(this, idx, false, 40));
            }
        });
        sheet.addView(sl, Ui.lpm(Ui.MATCH, Ui.dp(76), 0, 0, 12, 0, 0));
        d.show();
    }

    private void styleLaunchModes(LinearLayout[] cards, ImageView[] icons, int selBg, int pastel, int sel) {
        for (int i = 0; i < 2; i++) {
            boolean on = i == sel;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(Ui.dp(26));
            bg.setColor(on ? selBg : 0xFF1A1D1B);
            if (on) bg.setStroke(Ui.dp(2), pastel);
            cards[i].setBackground(bg);
            icons[i].setColorFilter(on ? pastel : 0xFFB8B2AB);
        }
    }

    private View infoChip(int glyph, String text) {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(Ui.res(this, R.drawable.bx_ff26231f_8_00000000));
        c.setPadding(Ui.dp(8), Ui.dp(4), Ui.dp(10), Ui.dp(4));
        c.addView(new Glyph(this, glyph, 0xFFD8D0C8), Ui.lp(Ui.dp(14), Ui.dp(14)));
        c.addView(Ui.text(this, text, 12, 0xFFD8D0C8, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 6, 0, 0, 0));
        return c;
    }

    private void styleModes(LinearLayout[] cards, Glyph[] icons, TextView[] titles, Glyph[] checks, int sel) {
        for (int i = 0; i < 2; i++) {
            boolean on = i == sel;
            cards[i].setBackground(Ui.res(this, on ? R.drawable.bg_mode_selected : R.drawable.bg_mode));
            int col = on ? Ui.OR : 0xFFCFC8C0;
            icons[i].setColor(col);
            titles[i].setTextColor(col);
            checks[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
    }


    // ---------------------------------------------------------------- App Selector

    static class AppItem {
        String name, pkg;
        boolean game;
        long min;
    }

    private void showSelector() {
        final PackageManager pm = getPackageManager();
        final Map<String, Long> usage = GameStore.usage(this);
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
        final ArrayList<AppItem> all = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (ResolveInfo ri : list) {
            String p = ri.activityInfo.packageName;
            if (p.equals(getPackageName()) || !seen.add(p)) continue;
            AppItem it = new AppItem();
            it.pkg = p;
            it.name = ri.loadLabel(pm).toString();
            it.game = GameStore.isGame(ri.activityInfo.applicationInfo);
            it.min = GameStore.minutesOf(p, usage);
            all.add(it);
        }
        Collections.sort(all, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        final ArrayList<AppItem> shown = new ArrayList<>(all);
        final int[] type = {0};
        final int[] status = {0};
        final String[] query = {""};

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(Ui.res(this, R.drawable.bg_selector));
        sheet.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), 0);
        final Dialog d = bottomDialog(sheet, true);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        d.setOnDismissListener(x -> refresh());

        View handle = new View(this);
        handle.setBackground(Ui.res(this, R.drawable.bx_ff3a3633_2_00000000));
        LinearLayout.LayoutParams hp = Ui.lpm(Ui.dp(41), Ui.dp(4), 0, 0, 0, 0, 16);
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        sheet.addView(handle, hp);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout gi = new FrameLayout(this);
        gi.setBackground(Ui.res(this, R.drawable.bx_ff2a0f0c_14_00000000));
        gi.addView(new Glyph(this, Glyph.GRID_DOTS, XzTheme.c(0xFFFF3A2A)), new FrameLayout.LayoutParams(Ui.dp(22), Ui.dp(22), Gravity.CENTER));
        head.addView(gi, Ui.lp(Ui.dp(40), Ui.dp(40)));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.addView(Ui.text(this, "App Selector", 25, 0xFFFFFFFF, true));
        final TextView added = Ui.text(this, "", 15, XzTheme.c(0xFFFF3A2A), true);
        ht.addView(added, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 3, 0, 0));
        head.addView(ht, Ui.lpm(0, Ui.WRAP, 1, 14, 0, 0, 0));
        sheet.addView(head, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 16));

        LinearLayout sb = new LinearLayout(this);
        sb.setGravity(Gravity.CENTER_VERTICAL);
        sb.setBackground(Ui.res(this, R.drawable.bx_ff1e1b19_24_00000000));
        sb.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
        sb.addView(new Glyph(this, Glyph.SEARCH, 0xFFD8D0C8), Ui.lp(Ui.dp(20), Ui.dp(20)));
        final EditText et = new EditText(this);
        et.setHint("Search Apps");
        et.setHintTextColor(0xFF8A8079);
        et.setTextColor(0xFFFFFFFF);
        et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16);
        et.setSingleLine(true);
        et.setBackground(null);
        et.setPadding(Ui.dp(12), 0, 0, 0);
        sb.addView(et, Ui.lp(0, Ui.MATCH, 1));
        sheet.addView(sb, Ui.lpm(Ui.MATCH, Ui.dp(48), 0, 0, 0, 0, 14));

        final TextView[] tc = new TextView[3];
        final TextView[] sc = new TextView[2];
        final ListView lv = new ListView(this);
        final BaseAdapter[] adRef = new BaseAdapter[1];

        final Runnable restyle = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 3; i++) styleChip(tc[i], type[0] == i);
                for (int i = 0; i < 2; i++) styleChip(sc[i], status[0] == i + 1);
            }
        };
        final Runnable apply = new Runnable() {
            @Override
            public void run() {
                shown.clear();
                String qs = query[0].toLowerCase(Locale.ROOT);
                int n = 0;
                for (AppItem it : all) {
                    boolean ad = GameStore.isAdded(it.pkg);
                    if (ad) n++;
                    if (type[0] == 1 && !it.game) continue;
                    if (type[0] == 2 && it.game) continue;
                    if (status[0] == 1 && !ad) continue;
                    if (status[0] == 2 && ad) continue;
                    if (qs.length() > 0 && !it.name.toLowerCase(Locale.ROOT).contains(qs)) continue;
                    shown.add(it);
                }
                added.setText(n + " Added");
                restyle.run();
                if (adRef[0] != null) adRef[0].notifyDataSetChanged();
            }
        };

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        String[] tn = {"All", "Games", "Apps"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            tc[i] = chip(tn[i]);
            tc[i].setOnClickListener(v -> {
                type[0] = k;
                apply.run();
            });
            chips.addView(tc[i], Ui.lpm(Ui.WRAP, Ui.dp(36), 0, 0, 0, 8, 0));
        }
        View sep = new View(this);
        sep.setBackgroundColor(0xFF3A3633);
        chips.addView(sep, Ui.lpm(Ui.dp(1), Ui.dp(26), 0, 2, 0, 10, 0));
        String[] sn = {"Added", "Not Added"};
        for (int i = 0; i < 2; i++) {
            final int k = i + 1;
            sc[i] = chip(sn[i]);
            sc[i].setOnClickListener(v -> {
                status[0] = status[0] == k ? 0 : k;
                apply.run();
            });
            chips.addView(sc[i], Ui.lpm(Ui.WRAP, Ui.dp(36), 0, 0, 0, 8, 0));
        }
        hs.addView(chips, new ViewGroup.LayoutParams(Ui.WRAP, Ui.WRAP));
        sheet.addView(hs, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 12));

        if (!GameStore.hasUsageAccess(this)) {
            TextView tip = Ui.text(this, "Ketuk di sini untuk mengaktifkan akses penggunaan agar Play time terbaca.", 12, XzTheme.c(0xFFFF3A2A), false);
            tip.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
            sheet.addView(tip, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 2, 0, 0, 14));
        }

        final BaseAdapter ad = new BaseAdapter() {
            @Override
            public int getCount() {
                return shown.size();
            }

            @Override
            public Object getItem(int i) {
                return shown.get(i);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int pos, View cv, ViewGroup parent) {
                final AppItem it = shown.get(pos);
                LinearLayout row;
                if (cv == null) {
                    row = new LinearLayout(MainActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(14), Ui.dp(8));
                    row.setMinimumHeight(Ui.dp(68));
                    ImageView iv = new ImageView(MainActivity.this);
                    iv.setClipToOutline(true);
                    iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                        @Override
                        public void getOutline(View v, android.graphics.Outline o) {
                            o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(12));
                        }
                    });
                    row.addView(iv, Ui.lp(Ui.dp(45), Ui.dp(45)));
                    LinearLayout tx = new LinearLayout(MainActivity.this);
                    tx.setOrientation(LinearLayout.VERTICAL);
                    TextView n = Ui.text(MainActivity.this, "", 19, 0xFFFFFFFF, true);
                    n.setSingleLine(true);
                    n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    tx.addView(n);
                    tx.addView(Ui.text(MainActivity.this, "", 14, 0xFFA0968E, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
                    row.addView(tx, Ui.lpm(0, Ui.WRAP, 1, 14, 0, 8, 0));
                    row.addView(new Toggle(MainActivity.this), Ui.lp(Ui.dp(50), Ui.dp(27)));
                } else {
                    row = (LinearLayout) cv;
                }
                boolean on = GameStore.isAdded(it.pkg);
                ImageView iv = (ImageView) row.getChildAt(0);
                try {
                    iv.setImageDrawable(getPackageManager().getApplicationIcon(it.pkg));
                } catch (Exception e) {
                    iv.setImageDrawable(null);
                }
                LinearLayout tx = (LinearLayout) row.getChildAt(1);
                TextView n = (TextView) tx.getChildAt(0);
                n.setText(it.name);
                n.setTextColor(on ? XzTheme.c(0xFFFF3A2A) : 0xFFFFFFFF);
                ((TextView) tx.getChildAt(1)).setText("Play time: " + Game.fmt(it.min));
                ((Toggle) row.getChildAt(2)).setOn(on);
                row.setBackgroundResource(on ? R.drawable.bx_ff2e1010_22_00000000 : R.drawable.bx_ff1e1b19_22_00000000);
                row.setOnClickListener(v -> {
                    boolean now = GameStore.isAdded(it.pkg);
                    if (!now && GameStore.games.size() >= GameStore.MAX_LIB) {
                        toast("Library penuh (" + GameStore.MAX_LIB + "/" + GameStore.MAX_LIB + ")");
                        return;
                    }
                    GameStore.setAdded(MainActivity.this, it.pkg, !now);
                    apply.run();
                });
                return row;
            }
        };
        adRef[0] = ad;
        lv.setAdapter(ad);
        lv.setDivider(null);
        lv.setDividerHeight(Ui.dp(10));
        lv.setSelector(new ColorDrawable(0));
        lv.setVerticalScrollBarEnabled(false);
        lv.setClipToPadding(false);
        lv.setPadding(0, 0, 0, Ui.dp(24));
        sheet.addView(lv, Ui.lp(Ui.MATCH, 0, 1));

        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query[0] = s.toString().trim();
                apply.run();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        apply.run();
        d.show();
    }

    private TextView chip(String t) {
        TextView c = Ui.text(this, t, 15, 0xFFD8D0C8, false);
        c.setGravity(Gravity.CENTER);
        c.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
        return c;
    }

    private void styleChip(TextView c, boolean sel) {
        c.setBackgroundResource(sel ? R.drawable.bx_ffe8281c_18_00000000 : R.drawable.bx_ff1e1b19_18_00000000);
        c.setTextColor(sel ? 0xFFFFFFFF : 0xFFD8D0C8);
    }
}
