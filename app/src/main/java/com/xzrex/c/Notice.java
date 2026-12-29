package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Pesan singkat bergaya Xzrex (pengganti Toast): pil merah yang meluncur dari atas lalu hilang sendiri. */
final class Notice {
    private static final Handler H = new Handler(Looper.getMainLooper());
    /** false = semua pesan Notice/toast dimatikan. */
    private static final boolean ENABLED = false;
    private static View cur;
    private static ViewGroup curParent;
    private static WindowManager curWm;
    private static Runnable curHide;

    static void show(Context c, String msg) {
        show(c, msg, 2000);
    }

    static void show(Context c, String msg, long ms) {
        if (!ENABLED) return;
        if (Looper.myLooper() != Looper.getMainLooper()) {
            final Context cc = c;
            final String mm = msg;
            H.post(() -> show(cc, mm, ms));
            return;
        }
        final Context app = c.getApplicationContext();
        final float dp = app.getResources().getDisplayMetrics().density;
        removeNow();

        TextView tv = new TextView(app);
        tv.setText(msg);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(13);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(2);
        tv.setBackgroundResource(R.drawable.notice_bg);
        tv.setPadding(Math.round(18 * dp), Math.round(10 * dp), Math.round(18 * dp), Math.round(10 * dp));

        boolean added = false;
        if (c instanceof Activity) {
            ViewGroup root = ((Activity) c).findViewById(android.R.id.content);
            if (root != null) {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                lp.topMargin = Math.round(40 * dp);
                lp.leftMargin = Math.round(24 * dp);
                lp.rightMargin = Math.round(24 * dp);
                root.addView(tv, lp);
                curParent = root;
                added = true;
            }
        }
        if (!added && PanelOverlay.canDraw(app)) {
            WindowManager wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                    Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = Math.round(36 * dp);
            try {
                wm.addView(tv, lp);
                curWm = wm;
                added = true;
            } catch (RuntimeException ignored) {
            }
        }
        if (!added) return;
        cur = tv;
        tv.setAlpha(0f);
        tv.setTranslationY(-24 * dp);
        tv.animate().alpha(1f).translationY(0f).setDuration(240)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        curHide = () -> {
            if (cur == null) return;
            final View v = cur;
            v.animate().alpha(0f).translationY(-16 * dp).setDuration(200).withEndAction(() -> {
                if (cur == v) removeNow();
            }).start();
        };
        H.postDelayed(curHide, ms);
    }

    private static void removeNow() {
        if (curHide != null) H.removeCallbacks(curHide);
        curHide = null;
        if (cur != null) {
            try {
                if (curParent != null) curParent.removeView(cur);
                else if (curWm != null) curWm.removeViewImmediate(cur);
            } catch (RuntimeException ignored) {
            }
        }
        cur = null;
        curParent = null;
        curWm = null;
    }
}
