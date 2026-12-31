package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

import java.lang.ref.WeakReference;

/**
 * Iklan Reward AdMob dengan layar tunggu wajib (hitung mundur WAIT_SEC detik, bisa dibatalkan).
 * Energi hanya diberikan lewat callback reward resmi AdMob setelah iklan benar-benar tampil dan selesai.
 * Kalau offline, kuota habis, atau iklan tidak berhasil dimuat saat hitungan mencapai 0, tidak ada energi masuk.
 * Semua method dipanggil dari main thread.
 */
final class Ads {
    private static final String REWARD_ID = "ca-app-pub-2646823861549223/7803644374";
    private static final int WAIT_SEC = 15;
    private static final String TEST_ID = "ca-app-pub-3940256099942544/5224354917";
    private static boolean useTest;
    private static final int MAX_RETRY = 3;
    private static final Handler H = new Handler(Looper.getMainLooper());

    private static boolean started, loading;
    private static int retry;
    private static RewardedAd ready;
    private static long loadedAt;
    private static int lastCode = -1;
    private static String lastMsg = "";

    private static Dialog waitDlg;
    private static TextView numTv;
    private static WeakReference<Activity> waitAct;
    private static Runnable pendingReward;
    private static int secLeft;
    private static int session;

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            if (waitDlg == null) return;
            secLeft--;
            if (numTv != null) numTv.setText(String.valueOf(Math.max(0, secLeft)));
            if (secLeft <= 0) finishWait();
            else H.postDelayed(this, 1000L);
        }
    };

    private Ads() {
    }

    private static boolean ind(Context c) {
        return "id".equals(c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "id"));
    }

    private static String t(Context c, String en, String id) {
        return ind(c) ? id : en;
    }

    private static void say(Context c, String s) {
        Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_LONG).show();
    }

    /** Ada jaringan yang benar-benar tersambung ke internet (bukan sekadar Wi-Fi/seluler tanpa kuota). */
    static boolean online(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (RuntimeException e) {
            return true;
        }
    }

    static void init(Context c) {
        final Context app = c.getApplicationContext();
        if (!started) {
            started = true;
            new Thread(() -> MobileAds.initialize(app)).start();
        }
        load(app);
    }

    static void showRewarded(Activity a, Runnable onReward) {
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        if (waitDlg != null) return;
        if (!online(a)) {
            say(a, t(a, "No internet connection or data quota. Energy was not added.",
                    "Tidak ada internet atau kuota habis. Energi tidak ditambahkan."));
            return;
        }
        if (ready != null && SystemClock.elapsedRealtime() - loadedAt > 3600000L) ready = null;
        lastCode = -1;
        lastMsg = "";
        session++;
        pendingReward = onReward;
        waitAct = new WeakReference<>(a);
        secLeft = WAIT_SEC;
        showWait(a);
        init(a);
        H.postDelayed(TICK, 1000L);
    }

    private static void showWait(final Activity a) {
        int acc = PageHeader.accent(a) | 0xFF000000;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(24), Ui.dp(20), Ui.dp(24), Ui.dp(20));

        numTv = Ui.text(a, String.valueOf(WAIT_SEC), 64, 0xFFFFFFFF, true);
        numTv.setGravity(Gravity.CENTER);
        box.addView(numTv, Ui.lp(Ui.WRAP, Ui.WRAP));

        TextView title = Ui.text(a, t(a, "Preparing ad...", "Sedang menyiapkan iklan"), 20, 0xFFFFFFFF, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 10, 0, 0));

        TextView msg = Ui.text(a, t(a,
                "The ad plays after " + WAIT_SEC + " seconds. You get " + LowEnergySheet.AD_REWARD + " energy after watching it to the end.",
                "Iklan tampil setelah " + WAIT_SEC + " detik. Kamu dapat " + LowEnergySheet.AD_REWARD + " energi setelah menonton iklan sampai selesai."),
                15, 0xFFE6E6E6, false);
        msg.setGravity(Gravity.CENTER);
        box.addView(msg, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));

        TextView cancel = Ui.text(a, t(a, "CANCEL", "BATAL"), 16, 0xFFFFFFFF, true);
        cancel.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(acc);
        bg.setCornerRadius(Ui.dp(28));
        cancel.setBackground(bg);
        cancel.setOnClickListener(v -> cancelWait());
        box.addView(cancel, Ui.lpm(Ui.MATCH, Ui.dp(54), 0, 20, 26, 20, 0));

        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(box);
        d.setCancelable(false);
        d.setOnKeyListener((dd, key, ev) -> {
            if (key == KeyEvent.KEYCODE_BACK && ev.getAction() == KeyEvent.ACTION_UP) {
                cancelWait();
                return true;
            }
            return false;
        });
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.85f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
        try {
            d.show();
            waitDlg = d;
        } catch (RuntimeException e) {
            waitDlg = null;
            numTv = null;
            pendingReward = null;
        }
    }

    private static void closeWait() {
        H.removeCallbacks(TICK);
        if (waitDlg != null) {
            try {
                waitDlg.dismiss();
            } catch (RuntimeException ignored) {
            }
        }
        waitDlg = null;
        numTv = null;
    }

    private static void cancelWait() {
        session++;
        closeWait();
        pendingReward = null;
        waitAct = null;
    }

    /** Hitungan mencapai 0: tampilkan iklan kalau sudah siap, kalau tidak gagal tanpa energi. */
    private static void finishWait() {
        Activity a = waitAct == null ? null : waitAct.get();
        Runnable r = pendingReward;
        closeWait();
        pendingReward = null;
        waitAct = null;
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        if (ready != null) {
            show(a, r);
            return;
        }
        String why = lastCode >= 0 ? " (" + lastCode + ")" : "";
        if (!online(a) || lastCode == 2) {
            say(a, t(a, "No internet connection or data quota. Energy was not added." + why,
                    "Tidak ada internet atau kuota habis. Energi tidak ditambahkan." + why));
        } else {
            say(a, t(a, "The ad failed to load. Energy was not added." + why,
                    "Iklan gagal dimuat. Energi tidak ditambahkan." + why));
        }
    }

    private static void load(final Context app) {
        if (loading || ready != null) return;
        loading = true;
        RewardedAd.load(app, useTest ? TEST_ID : REWARD_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd ad) {
                loading = false;
                retry = 0;
                ready = ad;
                loadedAt = SystemClock.elapsedRealtime();
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                loading = false;
                lastCode = e.getCode();
                if (lastCode == 3 && !useTest
                        && (app.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                    useTest = true;
                    H.postDelayed(() -> load(app), 300L);
                    return;
                }
                lastMsg = e.getMessage() == null ? "" : e.getMessage();
                if (waitDlg != null && secLeft > 2) {
                    H.postDelayed(() -> load(app), 1500L);
                } else if (retry < MAX_RETRY) {
                    retry++;
                    H.postDelayed(() -> load(app), 20000L);
                }
            }
        });
    }

    private static void show(Activity a, final Runnable onReward) {
        final Context app = a.getApplicationContext();
        RewardedAd ad = ready;
        ready = null;
        if (ad == null) return;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                load(app);
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError e) {
                load(app);
            }
        });
        ad.show(a, item -> {
            if (onReward != null) onReward.run();
        });
    }
}
