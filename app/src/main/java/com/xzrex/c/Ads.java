package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
 * Iklan Reward AdMob. Dialog loading di tengah layar, tampil minimal 5 detik (maksimal 15 detik).
 * Reward hanya diberikan lewat callback reward resmi AdMob. Semua method dipanggil dari main thread.
 */
final class Ads {
    private static final String REWARD_ID = "ca-app-pub-2646823861549223/7803644374";
    private static final long MIN_WAIT_MS = 5000;
    private static final long MAX_WAIT_MS = 15000;
    private static boolean minDone;
    private static final Handler H = new Handler(Looper.getMainLooper());

    private static boolean started, loading;
    private static RewardedAd ready;
    private static long loadedAt;
    private static WeakReference<Activity> waiting;
    private static Runnable waitingReward;
    private static Dialog loadingDlg;
    private static final Runnable MIN_DONE = new Runnable() {
        @Override
        public void run() {
            minDone = true;
            if (ready != null) proceed();
        }
    };
    private static final Runnable TIMEOUT = new Runnable() {
        @Override
        public void run() {
            Activity a = waiting == null ? null : waiting.get();
            clearWaiting();
            if (a != null && !a.isFinishing()) {
                Toast.makeText(a.getApplicationContext(), "Iklan belum tersedia, coba lagi nanti", Toast.LENGTH_SHORT).show();
            }
        }
    };

    private Ads() {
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
        if (ready != null && SystemClock.elapsedRealtime() - loadedAt > 3600000L) ready = null;
        clearWaiting();
        waiting = new WeakReference<>(a);
        waitingReward = onReward;
        minDone = false;
        showLoading(a);
        H.postDelayed(MIN_DONE, MIN_WAIT_MS);
        H.postDelayed(TIMEOUT, MAX_WAIT_MS);
        init(a);
    }

    private static void proceed() {
        Activity a = waiting == null ? null : waiting.get();
        Runnable r = waitingReward;
        clearWaiting();
        if (a != null && !a.isFinishing() && !a.isDestroyed()) show(a, r);
    }

    private static void clearWaiting() {
        H.removeCallbacks(TIMEOUT);
        H.removeCallbacks(MIN_DONE);
        waiting = null;
        waitingReward = null;
        hideLoading();
    }

    private static void showLoading(Activity a) {
        hideLoading();
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        int p = Math.round(28 * d);
        box.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1C1816);
        bg.setCornerRadius(24 * d);
        box.setBackground(bg);
        ProgressBar pb = new ProgressBar(a);
        pb.setIndeterminate(true);
        box.addView(pb, new LinearLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d)));
        TextView tv = new TextView(a);
        tv.setText("Memuat iklan...");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = Math.round(14 * d);
        box.addView(tv, lp);
        Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setContentView(box);
        dlg.setCancelable(false);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
        }
        try {
            dlg.show();
            loadingDlg = dlg;
        } catch (RuntimeException ignored) {
        }
    }

    private static void hideLoading() {
        if (loadingDlg != null) {
            try {
                loadingDlg.dismiss();
            } catch (RuntimeException ignored) {
            }
            loadingDlg = null;
        }
    }

    private static void load(final Context app) {
        if (loading || ready != null) return;
        loading = true;
        RewardedAd.load(app, REWARD_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd ad) {
                loading = false;
                ready = ad;
                loadedAt = SystemClock.elapsedRealtime();
                if (waiting != null && minDone) proceed();
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                loading = false;
                clearWaiting();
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
