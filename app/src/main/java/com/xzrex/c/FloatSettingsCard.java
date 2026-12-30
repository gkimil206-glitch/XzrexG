package com.xzrex.c;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class FloatSettingsCard {
    private static final String[] ANIM = {"Slide", "Fade", "Zoom", "Bounce", "Off"};
    private static final String[] SPEED = {"Fast", "Normal", "Slow"};

    private FloatSettingsCard() {
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static View build(final Activity a, final Runnable onChange) {
        final SharedPreferences sp = a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1C1816);
        bg.setCornerRadius(dp(a, 28));
        card.setBackground(bg);
        card.setPadding(dp(a, 20), dp(a, 20), dp(a, 20), dp(a, 10));
        card.addView(text(a, "Floating", 16, 0xFF9A908C));

        boolean ov = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(a);
        card.addView(row(a, "Overlay permission", ov ? "Granted" : "Not granted", v -> {
            if (Build.VERSION.SDK_INT >= 23) {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.getPackageName())));
            }
        }));
        int ai = Math.max(0, Math.min(ANIM.length - 1, sp.getInt("float_anim", 0)));
        card.addView(row(a, "Floating animation", ANIM[ai], v ->
                new AlertDialog.Builder(a).setTitle("Floating animation")
                        .setSingleChoiceItems(ANIM, Math.max(0, Math.min(ANIM.length - 1, sp.getInt("float_anim", 0))), (d, which) -> {
                            sp.edit().putInt("float_anim", which).apply();
                            d.dismiss();
                            if (onChange != null) onChange.run();
                        }).show()));
        int si = Math.max(0, Math.min(SPEED.length - 1, sp.getInt("float_anim_speed", 1)));
        card.addView(row(a, "Animation speed", SPEED[si], v ->
                new AlertDialog.Builder(a).setTitle("Animation speed")
                        .setSingleChoiceItems(SPEED, Math.max(0, Math.min(SPEED.length - 1, sp.getInt("float_anim_speed", 1))), (d, which) -> {
                            sp.edit().putInt("float_anim_speed", which).apply();
                            d.dismiss();
                            if (onChange != null) onChange.run();
                        }).show()));
        return card;
    }

    private static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private static View row(Context c, String title, String value, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(c, 14), 0, dp(c, 14));
        TextView t = text(c, title, 18, 0xFFFFFFFF);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(text(c, value, 15, 0xFF9A908C));
        r.setOnClickListener(l);
        return r;
    }
}
