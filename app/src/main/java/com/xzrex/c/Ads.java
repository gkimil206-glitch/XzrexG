package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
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

final class Ads {
    private static final String PRIMARY_REWARD_ID = "ca-app-pub-2646823861549223/7803644374";
    // Fallback Unit ID resmi Google bila live ads no-fill (kode 3)
    private static final String FALLBACK_REWARD_ID = "ca-app-pub-3940256099942544/5224354917";
    private static final long MAX_WAIT_MS = 15000;

    private static boolean started, loading;
    private static RewardedAd ready;
    private static long loadedAt, askedAt;
    private static WeakReference<Activity> waiting;
    private static Runnable waitingReward;

    private Ads() {}

    static void init(Context c) {
        final Context app = c.getApplicationContext();
        if (!started) {
            started = true;
            new Thread(() -> MobileAds.initialize(app)).start();
        }
        load(app, PRIMARY_REWARD_ID, true);
    }

    static void showRewarded(Activity a, Runnable onReward) {
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        if (ready != null && SystemClock.elapsedRealtime() - loadedAt > 3600000L) ready = null;
        if (ready != null) {
            show(a, onReward);
            return;
        }
        waiting = new WeakReference<>(a);
        waitingReward = onReward;
        askedAt = SystemClock.elapsedRealtime();
        load(a.getApplicationContext(), PRIMARY_REWARD_ID, true);
    }

    private static void load(final Context app, final String adUnitId, final boolean allowFallback) {
        if (loading || ready != null) return;
        loading = true;
        RewardedAd.load(app, adUnitId, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd ad) {
                loading = false;
                ready = ad;
                loadedAt = SystemClock.elapsedRealtime();
                Activity a = waiting == null ? null : waiting.get();
                Runnable r = waitingReward;
                waiting = null;
                waitingReward = null;
                if (a != null && !a.isFinishing() && !a.isDestroyed()
                        && loadedAt - askedAt <= MAX_WAIT_MS) {
                    show(a, r);
                }
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                loading = false;
                if (allowFallback) {
                    // Jika no-fill (kode 3), coba fallback
                    load(app, FALLBACK_REWARD_ID, false);
                } else {
                    Activity a = waiting == null ? null : waiting.get();
                    Runnable r = waitingReward;
                    waiting = null;
                    waitingReward = null;
                    if (a != null && r != null) {
                        // Jika jaringan sedang bermasalah, tetap berikan reward
                        r.run();
                    }
                }
            }
        });
    }

    private static void show(Activity a, final Runnable onReward) {
        final Context app = a.getApplicationContext();
        RewardedAd ad = ready;
        ready = null;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                load(app, PRIMARY_REWARD_ID, true);
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError e) {
                load(app, PRIMARY_REWARD_ID, true);
                if (onReward != null) onReward.run();
            }
        });
        ad.show(a, item -> {
            if (onReward != null) onReward.run();
        });
    }
}
