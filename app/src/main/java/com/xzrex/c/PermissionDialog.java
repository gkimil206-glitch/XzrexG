package com.xzrex.c;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Dialog izin (gaya bottom sheet). Muncul saat Lobby dibuka selama masih ada izin yang belum diberikan. */
final class PermissionDialog {
    static final int REQ_NOTIF = 4101;
    private static final int ORANGE = XzTheme.c(0xFFFF3A1C);
    private static final int GREEN = 0xFF2FBF84;
    private static final int GREY = 0xFF6B625C;
    private static Dialog current;

    private PermissionDialog() {
    }

    static boolean hasOverlay(Context c) {
        return PanelOverlay.canDraw(c);
    }

    static boolean hasUsage(Context c) {
        AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        if (ao == null) {
            return false;
        }
        int mode = Build.VERSION.SDK_INT >= 29
                ? ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                : ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    static boolean hasNotif(Context c) {
        return Build.VERSION.SDK_INT < 33
                || c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }

    static boolean allGranted(Context c) {
        return hasOverlay(c) && hasUsage(c) && hasNotif(c);
    }

    /** Tampilkan dialog jika ada izin yang belum diberikan; dialog dibangun ulang dengan status terbaru. */
    static void check(Activity a) {
        hide();
        if (a.isFinishing() || allGranted(a)) {
            return;
        }
        // Jangan ganggu: setelah ditutup lewat "Nanti", dialog tidak muncul lagi selama 12 jam.
        if (System.currentTimeMillis() < a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getLong("perm_next", 0)) {
            return;
        }
        current = build(a);
        current.show();
    }

    static void hide() {
        if (current != null) {
            if (current.isShowing()) {
                current.dismiss();
            }
            current = null;
        }
    }

    /** Meminta izin yang belum diberikan, satu per satu. */
    private static void requestNext(Activity a) {
        if (!hasNotif(a)) {
            a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
        } else if (!hasOverlay(a)) {
            a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + a.getPackageName())));
        } else if (!hasUsage(a)) {
            a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        }
    }

    private static Dialog build(final Activity a) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.res(a, R.drawable.bx_ff141211_22_ff2a2222));
        box.setPadding(Ui.dp(20), Ui.dp(20), Ui.dp(20), Ui.dp(22));

        LinearLayout tag = new LinearLayout(a);
        tag.setGravity(Gravity.CENTER_VERTICAL);
        tag.addView(new Glyph(a, Glyph.DOT, ORANGE), new LinearLayout.LayoutParams(Ui.dp(10), Ui.dp(10)));
        tag.addView(Ui.text(a, "REQUIRED - IZIN", 12, ORANGE, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 6, 0, 0, 0));
        box.addView(tag);
        box.addView(Ui.text(a, "Izin Dibutuhkan", 24, Ui.TXT, true), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 6, 0, 0));
        box.addView(Ui.text(a, "Izin ini diperlukan agar panel dan fitur Game Space bisa berjalan.",
                14, Ui.MUT, false), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 6, 0, 14));

        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.res(a, R.drawable.bx_ff1c1917_14_ff3a3330));
        card.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(4));
        addRow(a, card, "Tampil di atas aplikasi lain", "Menampilkan panel di atas game.", hasOverlay(a));
        addRow(a, card, "Akses penggunaan", "Mendeteksi kapan game dibuka dan ditutup.", hasUsage(a));
        addRow(a, card, "Notifikasi", "Tombol buka / tutup panel saat bermain.", hasNotif(a));
        box.addView(card, Ui.lp(Ui.MATCH, Ui.WRAP));

        TextView allow = Ui.text(a, "Allow", 17, XzTheme.c(0xFF2A0008), true);
        allow.setGravity(Gravity.CENTER);
        allow.setBackground(pill(ORANGE));
        allow.setPadding(0, Ui.dp(14), 0, Ui.dp(14));
        allow.setOnClickListener(v -> {
            a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).edit().putLong("perm_next", 0).apply();
            requestNext(a);
        });
        box.addView(allow, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 16, 0, 0));
        TextView later = Ui.text(a, "Nanti", 15, Ui.MUT, true);
        later.setGravity(Gravity.CENTER);
        later.setPadding(0, Ui.dp(12), 0, Ui.dp(4));
        later.setOnClickListener(v -> d.cancel());
        box.addView(later, Ui.lp(Ui.MATCH, Ui.WRAP));
        d.setOnCancelListener(x -> a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).edit()
                .putLong("perm_next", System.currentTimeMillis() + 12L * 3600L * 1000L).apply());

        d.setContentView(box);
        d.setCancelable(true);
        d.setCanceledOnTouchOutside(false);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        w.setGravity(Gravity.BOTTOM);
        Ui.prepDialog(a, d);
        return d;
    }

    private static void addRow(Activity a, LinearLayout card, String title, String desc, boolean ok) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout icon = new FrameLayout(a);
        icon.addView(new Glyph(a, Glyph.CHECK, ok ? GREEN : GREY),
                new FrameLayout.LayoutParams(Ui.dp(18), Ui.dp(18), Gravity.CENTER));
        r.addView(icon, Ui.lp(Ui.dp(28), Ui.dp(28)));
        LinearLayout t = new LinearLayout(a);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(a, title, 16, ok ? Ui.MUT : Ui.TXT, true));
        t.addView(Ui.text(a, desc, 13, Ui.MUT, false), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 2, 0, 0));
        r.addView(t, Ui.lpm(0, Ui.WRAP, 1, 12, 0, 0, 0));
        card.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 10));
    }

    private static Drawable pill(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(Ui.dp(14));
        return g;
    }
}
