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

/**
 * Iklan Reward AdMob tanpa dialog. Iklan dimuat lebih dulu; reward hanya diberikan
 * kalau SDK menyatakan user berhak. Semua method dipanggil dari main thread.
 */
final class Ads {
    private static final String REWARD_ID = "ca-app-pub-2646823861549223/7803644374";
    /** Permintaan yang menunggu lebih lama dari ini tidak lagi memunculkan iklan tiba-tiba. */
    private static final long MAX_WAIT_MS = 15000;

    private static boolean started, loading;
    private static RewardedAd ready;
    private static long loadedAt, askedAt;
    private static WeakReference<Activity> waiting;
    private static Runnable waitingReward;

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
        // Iklan reward kedaluwarsa setelah 1 jam
        if (ready != null && SystemClock.elapsedRealtime() - loadedAt > 3600000L) ready = null;
        if (ready != null) {
            show(a, onReward);
            return;
        }
        waiting = new WeakReference<>(a);
        waitingReward = onReward;
        askedAt = SystemClock.elapsedRealtime();
        init(a);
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
                boolean asked = waiting != null;
                waiting = null;
                waitingReward = null;
                if (asked) {
                    Toast.makeText(app, "Iklan belum tersedia (kode " + e.getCode() + ")",
                            Toast.LENGTH_SHORT).show();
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
