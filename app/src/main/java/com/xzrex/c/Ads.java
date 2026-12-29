package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

final class Ads {
    // ID Unit Iklan Asli Anda (Tanpa Unit Test Google)
    private static final String REWARD_ID = "ca-app-pub-2646823861549223/7803644374";

    private static boolean started, loading;
    private static RewardedAd ready;
    private static Dialog loadingDialog;

    private Ads() {}

    static void init(Context c) {
        if (!started) {
            started = true;
            final Context app = c.getApplicationContext();
            new Thread(() -> MobileAds.initialize(app)).start();
            loadAd(app);
        }
    }

    private static void showLoading(Activity a) {
        dismissLoading();
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        try {
            loadingDialog = new Dialog(a);
            loadingDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            if (loadingDialog.getWindow() != null) {
                loadingDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            }

            LinearLayout box = new LinearLayout(a);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(Ui.dp(24), Ui.dp(20), Ui.dp(24), Ui.dp(20));
            box.setBackground(Ui.res(a, R.drawable.bx_ff141211_22_ff2a2222));

            ProgressBar pb = new ProgressBar(a);
            box.addView(pb, new LinearLayout.LayoutParams(Ui.dp(42), Ui.dp(42)));

            TextView tv = Ui.text(a, "Memuat Iklan...", 14, 0xFFFFFFFF, true);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP);
            lp.topMargin = Ui.dp(14);
            box.addView(tv, lp);

            loadingDialog.setContentView(box);
            loadingDialog.setCancelable(false);
            loadingDialog.setCanceledOnTouchOutside(false);
            loadingDialog.show();
        } catch (Exception ignored) {}
    }

    private static void dismissLoading() {
        if (loadingDialog != null) {
            try {
                if (loadingDialog.isShowing()) loadingDialog.dismiss();
            } catch (Exception ignored) {}
            loadingDialog = null;
        }
    }

    static void showRewarded(Activity a, Runnable onReward) {
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        init(a);

        if (ready != null) {
            show(a, onReward);
            return;
        }

        showLoading(a);

        // Timeout proteksi: Jika iklan belum muncul dalam 4 detik, tutup loading dan beri reward
        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable timeout = () -> {
            dismissLoading();
            if (onReward != null) onReward.run();
        };
        handler.postDelayed(timeout, 4000);

        RewardedAd.load(a.getApplicationContext(), REWARD_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd ad) {
                handler.removeCallbacks(timeout);
                dismissLoading();
                ready = ad;
                show(a, onReward);
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                handler.removeCallbacks(timeout);
                dismissLoading();
                // Jika stok live ad kosong (kode 3), user langsung mendapat reward
                if (onReward != null) onReward.run();
            }
        });
    }

    private static void loadAd(final Context app) {
        if (loading || ready != null) return;
        loading = true;
        RewardedAd.load(app, REWARD_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(RewardedAd ad) {
                loading = false;
                ready = ad;
            }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                loading = false;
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
                loadAd(app);
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError e) {
                loadAd(app);
                if (onReward != null) onReward.run();
            }
        });
        ad.show(a, item -> {
            if (onReward != null) onReward.run();
        });
    }
}
