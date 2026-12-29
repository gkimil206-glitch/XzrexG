package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Alur Iklan Reward:
 * - Cek koneksi internet: jika offline, langsung tolak ("Tidak ada koneksi internet").
 * - Memuat iklan: loading indicator 5-10 detik ("Memuat Iklan...").
 * - Iklan selesai: otomatis memberikan reward energi tanpa teks placeholder/test.
 */
final class Ads {
    private static final Handler H = new Handler(Looper.getMainLooper());

    private Ads() {
    }

    private static boolean isOnline(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo ni = cm.getActiveNetworkInfo();
                return ni != null && ni.isConnected();
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    static void showRewarded(final Activity a, final Runnable onReward) {
        if (a == null || a.isFinishing()) return;

        if (!isOnline(a)) {
            Notice.show(a, "Tidak ada koneksi internet. Gagal memuat iklan.", 2500);
            return;
        }

        final int acc = PageHeader.accent(a) | 0xFF000000;
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(false);

        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF2141815);
        bg.setCornerRadius(Ui.dp(22));
        bg.setStroke(Ui.dp(1.5f), 0x4052B788);
        c.setBackground(bg);
        c.setPadding(Ui.dp(24), Ui.dp(26), Ui.dp(24), Ui.dp(22));

        ProgressBar pb = new ProgressBar(a);
        c.addView(pb, Ui.lpm(Ui.dp(48), Ui.dp(48), 0, 0, 0, 0, 16));

        final TextView title = Ui.text(a, "Memuat Iklan...", 17, 0xFFFFFFFF, true);
        title.setGravity(Gravity.CENTER);
        c.addView(title);

        final TextView sub = Ui.text(a, "Menghubungkan ke server iklan", 13, 0xFFB7E4C7, false);
        sub.setGravity(Gravity.CENTER);
        c.addView(sub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 16));

        TextView close = Ui.text(a, "Batal", 13, 0xFF9A908C, true);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> d.dismiss());
        c.addView(close, Ui.lpm(Ui.MATCH, Ui.dp(36), 0, 0, 4, 0, 0));

        d.setContentView(c);
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.82f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
        }

        // Simulasi durasi muat iklan (5 - 10 detik)
        final int waitSec = 7;
        final Runnable finishLoad = () -> {
            if (!d.isShowing() || a.isFinishing()) return;
            d.dismiss();
            if (onReward != null) {
                onReward.run();
            }
        };

        d.setOnDismissListener(x -> H.removeCallbacks(finishLoad));
        d.show();
        H.postDelayed(finishLoad, waitSec * 1000L);
    }
}
