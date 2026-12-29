package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;
import java.util.Random;

final class Ui {
    static final int MATCH = -1, WRAP = -2;
    static final int BG = XzTheme.c(0xFF121110), CARD = XzTheme.c(0xFF1F1D1B), CARD2 = XzTheme.c(0xFF272422), LINE = XzTheme.c(0xFF34302C);
    static final int TXT = 0xFFF1EDE8, MUT = 0xFF8D867F, ACC = XzTheme.c(0xFFD4281C), OR = XzTheme.c(0xFFFF3A2A);
    private static float density = 1f;

    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    static int dp(float v) {
        return Math.round(v * density);
    }

    static Drawable res(Context c, int id) {
        return c.getResources().getDrawable(id, c.getTheme());
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    static LinearLayout.LayoutParams lpm(int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    static String initials(String n) {
        String[] w = n.trim().split("\\s+");
        String s = w.length > 1 ? "" + w[0].charAt(0) + w[1].charAt(0) : n.trim().substring(0, Math.min(2, n.trim().length()));
        return s.toUpperCase(Locale.ROOT);
    }

    static View icon(Context c, Game g, int sizeDp) {
        return iconPx(c, g, dp(sizeDp));
    }

    static View iconPx(Context c, Game g, final int px) {
        FrameLayout f = new FrameLayout(c);
        Drawable d = null;
        try {
            d = c.getPackageManager().getApplicationIcon(g.pkg);
        } catch (Exception ignored) {
        }
        if (d != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(d);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            f.addView(iv, new FrameLayout.LayoutParams(MATCH, MATCH));
        } else {
            GradientDrawable fb = (GradientDrawable) res(c, R.drawable.bg_icon_fallback).mutate();
            fb.setColor(g.color);
            f.setBackground(fb);
            TextView t = new TextView(c);
            t.setText(initials(g.name));
            t.setTextColor(0xFFFFFFFF);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px * 0.3f);
            t.setGravity(Gravity.CENTER);
            f.addView(t, new FrameLayout.LayoutParams(MATCH, MATCH));
        }
        f.setClipToOutline(true);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px * 0.22f);
            }
        });
        return f;
    }

    /** Gambar sampai ke tepi layar, termasuk area kamera (display cutout). */
    /** Jendela dialog ikut layar penuh: status bar dan nav bar transparan, sama seperti Activity. */
    @SuppressWarnings("deprecation")
    static void prepDialog(Activity a, android.app.Dialog d) {
        Window w = d.getWindow();
        if (w == null) return;
        w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 29) {
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
        }
        w.getDecorView().setSystemUiVisibility(a.getWindow().getDecorView().getSystemUiVisibility()
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    static void cutout(Activity a) {
        Window w = a.getWindow();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF0D0D0D));
        if (Build.VERSION.SDK_INT >= 29) {
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
        }
    }

    /** Layar penuh edge-to-edge (status bar tetap tampil, konten digambar di belakangnya). */
    @SuppressWarnings("deprecation")
    static void edge(Activity a) {
        cutout(a);
        a.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** Layar penuh imersif: status dan navigation bar disembunyikan. */
    @SuppressWarnings("deprecation")
    static void immersive(Activity a) {
        cutout(a);
        a.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** Inset khusus lubang kamera {kiri, atas, kanan, bawah} ditambah jarak 10 dp. */
    static int[] cutInsets(WindowInsets in) {
        int[] r = new int[4];
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout dc = in.getDisplayCutout();
            if (dc != null) {
                r[0] = dc.getSafeInsetLeft();
                r[1] = dc.getSafeInsetTop();
                r[2] = dc.getSafeInsetRight();
                r[3] = dc.getSafeInsetBottom();
            }
        }
        for (int i = 0; i < 4; i++) if (r[i] > 0) r[i] += dp(10);
        return r;
    }

    /** Inset aman {kiri, atas, kanan, bawah}: system bar dan lubang kamera. */
    @SuppressWarnings("deprecation")
    static int[] safe(WindowInsets in) {
        int l = in.getSystemWindowInsetLeft(), t = in.getSystemWindowInsetTop();
        int r = in.getSystemWindowInsetRight(), b = in.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout dc = in.getDisplayCutout();
            if (dc != null) {
                l = Math.max(l, dc.getSafeInsetLeft());
                t = Math.max(t, dc.getSafeInsetTop());
                r = Math.max(r, dc.getSafeInsetRight());
                b = Math.max(b, dc.getSafeInsetBottom());
            }
        }
        return new int[]{l, t, r, b};
    }

    static float cpuGhz(Random r) {
        try (BufferedReader b = new BufferedReader(new FileReader("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"))) {
            return Integer.parseInt(b.readLine().trim()) / 1000000f;
        } catch (Exception e) {
            return 1.2f + r.nextFloat() * 1.6f;
        }
    }

    private static Intent battery(Context c) {
        return c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    static float battTemp(Context c) {
        Intent i = battery(c);
        return i == null ? 38f : i.getIntExtra("temperature", 380) / 10f;
    }

    static int battLevel(Context c) {
        Intent i = battery(c);
        if (i == null) return 100;
        int l = i.getIntExtra("level", 100), s = i.getIntExtra("scale", 100);
        return Math.round(l * 100f / s);
    }

    static String ver(Context c, String pkg) {
        try {
            String v = c.getPackageManager().getPackageInfo(pkg, 0).versionName;
            return v == null ? "-" : v;
        } catch (Exception e) {
            return "-";
        }
    }

    @SuppressWarnings("deprecation")
    static long vcode(Context c, String pkg) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(pkg, 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    static String fmt(float v, int d) {
        return String.format(new Locale("id", "ID"), "%." + d + "f", v);
    }
}
