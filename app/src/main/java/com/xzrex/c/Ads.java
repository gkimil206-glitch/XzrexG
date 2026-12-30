package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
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
 * Iklan Reward AdMob tanpa dialog loading. Iklan dimuat lebih dulu (preload). Kalau sudah siap langsung tampil,
 * kalau belum cukup toast teks "Memuat iklan..." lalu iklan tampil begitu siap (maksimal 12 detik).
 * Build debug memakai iklan uji resmi Google, build release memakai unit iklan asli.
 * Reward hanya diberikan lewat callback reward resmi AdMob. Semua method dipanggil dari main thread.
 */
final class Ads {
    private static final String REWARD_ID = "ca-app-pub-2646823861549223/7803644374";
    private static final String TEST_ID = "ca-app-pub-3940256099942544/5224354917";
    private static final long MAX_WAIT_MS = 12000;
    private static final int MAX_RETRY = 3;
    private static final Handler H = new Handler(Looper.getMainLooper());

    private static boolean started, loading;
    private static int retry;
    private static RewardedAd ready;
    private static long loadedAt;
    private static WeakReference<Activity> waiting;
    private static Runnable waitingReward;
    private static final Runnable TIMEOUT = new Runnable() {
        @Override
        public void run() {
            Activity a = waiting == null ? null : waiting.get();
            clearWaiting();
            if (a != null && !a.isFinishing()) {
                say(a, "Ad is not available yet, try again later", "Iklan belum tersedia, coba lagi nanti");
            }
        }
    };

    private Ads() {
    }

    private static boolean ind(Context c) {
        return "id".equals(c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "id"));
    }

    private static void say(Context c, String en, String id) {
        Toast.makeText(c.getApplicationContext(), ind(c) ? id : en, Toast.LENGTH_SHORT).show();
    }

    private static String unitId(Context c) {
        boolean dbg = (c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        return dbg ? TEST_ID : REWARD_ID;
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
        if (ready != null) {
            show(a, onReward);
            return;
        }
        waiting = new WeakReference<>(a);
        waitingReward = onReward;
        say(a, "Loading ad...", "Memuat iklan...");
        H.postDelayed(TIMEOUT, MAX_WAIT_MS);
        init(a);
    }

    private static void clearWaiting() {
        H.removeCallbacks(TIMEOUT);
        waiting = null;
        waitingReward = null;
    }

    private static void load(final Context app) {
        if (loading || ready != null) return;
        loading = true;
        RewardedAd.load(app, unitId(app), new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd ad) {
                loading = false;
                retry = 0;
                ready = ad;
                loadedAt = SystemClock.elapsedRealtime();
                Activity a = waiting == null ? null : waiting.get();
                Runnable r = waitingReward;
                clearWaiting();
                if (a != null && !a.isFinishing() && !a.isDestroyed()) show(a, r);
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                loading = false;
                Activity a = waiting == null ? null : waiting.get();
                boolean asked = waiting != null;
                clearWaiting();
                if (asked && a != null) {
                    String why = e.getMessage() == null ? "" : e.getMessage();
                    say(a, "Ad failed to load (code " + e.getCode() + "): " + why,
                            "Iklan gagal dimuat (kode " + e.getCode() + "): " + why);
                }
                if (retry < MAX_RETRY) {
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
