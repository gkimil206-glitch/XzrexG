package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;

import java.util.HashSet;

/**
 * Tema warna global. Warna merah bawaan Xzrex digeser huenya ke warna aksen pilihan pengguna:
 * - warna di kode lewat c(),
 * - drawable XML merah lewat ThemedResources (filter pemutar hue).
 * Warna aksen baru berlaku penuh setelah aplikasi dimulai ulang (restart()).
 */
final class XzTheme {
    private static final int BASE = 0xFFE8281C;
    private static final float BASE_HUE = hue(BASE);
    private static boolean inited;
    private static float delta, accH, ratioS = 1f, ratioV = 1f;
    private static ColorMatrixColorFilter filter;
    private static final HashSet<Integer> RED = new HashSet<>();

    private static final int[] RED_DRAWABLES = {
            R.drawable.art_crosshair,
            R.drawable.art_display,
            R.drawable.art_macro,
            R.drawable.art_monitor,
            R.drawable.art_panel,
            R.drawable.art_ram,
            R.drawable.bar_red,
            R.drawable.bar_red_t0,
            R.drawable.battery_bar,
            R.drawable.bg_banner_grad,
            R.drawable.bg_close_para,
            R.drawable.bg_energy_ring,
            R.drawable.bg_game_head,
            R.drawable.bg_gamespace,
            R.drawable.bg_gamespace_t0,
            R.drawable.bg_id_tile,
            R.drawable.bg_mode_selected,
            R.drawable.bg_pill_on,
            R.drawable.bg_running,
            R.drawable.bg_space,
            R.drawable.bg_spark_bar,
            R.drawable.bg_spark_bar_t0,
            R.drawable.bg_stat_round,
            R.drawable.bx_40ff3a2a_12_00000000,
            R.drawable.bx_ff2a0f0c_14_00000000,
            R.drawable.bx_ff2e1010_22_00000000,
            R.drawable.bx_ff3a0707_22_ff6a1712,
            R.drawable.bx_ff4a1410_12_00000000,
            R.drawable.bx_ff4a1410_9_00000000,
            R.drawable.bx_ffe8281c_18_00000000,
            R.drawable.bx_ffe8281c_20_00000000,
            R.drawable.bx_ffff3a1c_9_ffff3a1c,
            R.drawable.bx_ffff3a2a_12_00000000,
            R.drawable.bx_ffff3a2a_2_00000000,
            R.drawable.card_art,
            R.drawable.card_sel,
            R.drawable.card_space,
            R.drawable.card_space_border,
            R.drawable.card_space_sel,
            R.drawable.chip_accent,
            R.drawable.chip_glass,
            R.drawable.dot_on,
            R.drawable.ember_t0,
            R.drawable.fx_btn,
            R.drawable.fx_card_bg,
            R.drawable.fx_card_ref,
            R.drawable.fx_monitor_bg,
            R.drawable.fx_seek_progress,
            R.drawable.fx_seek_thumb,
            R.drawable.fx_seg_bg,
            R.drawable.fx_seg_sel,
            R.drawable.fx_sw_track,
            R.drawable.gargame,
            R.drawable.gp_p1_diamond,
            R.drawable.gp_p1_frame_line,
            R.drawable.grid_land,
            R.drawable.handle_line,
            R.drawable.ic_corner_br,
            R.drawable.ic_corner_tl,
            R.drawable.ic_launcher_foreground,
            R.drawable.ic_xzrex_core_logo,
            R.drawable.launch_land,
            R.drawable.launch_land_t0,
            R.drawable.launch_land_t1,
            R.drawable.neon_land,
            R.drawable.notice_bg,
            R.drawable.pill_glass,
            R.drawable.pill_on,
            R.drawable.play_pill,
            R.drawable.ring_fg,
            R.drawable.ring_fg_t0,
            R.drawable.seg_red,
            R.drawable.seg_red_t0,
            R.drawable.stat_glass,
            R.drawable.tab_active,
            R.drawable.tab_active_t0,
            R.drawable.tab_active_t1,
            R.drawable.tab_on,
            R.drawable.tabs_bg,
            R.drawable.temp_bar,
            R.drawable.trap_go
            ,
            R.drawable.bx_ff141211_22_ff2a2222,
            R.drawable.bx_ff3a3633_2_00000000,
            R.drawable.bx_ff1a1111_18_40ffffff,
            R.drawable.bx_ff1c1917_14_ff3a3330,
            R.drawable.bx_ff1f1b19_15_00000000,
            R.drawable.bx_ff1e1b19_22_00000000,
            R.drawable.dlg_card,
            R.drawable.bx_ff1e1b19_18_00000000,
            R.drawable.bar_dark,
            R.drawable.bg_selector,
            R.drawable.ring_bg,
            R.drawable.dlg_hex,
            R.drawable.bx_ff3a3633_6_00000000,
            R.drawable.bx_00000000_22_ff3a3531,
            R.drawable.bx_cc2a2623_15_00000000,
            R.drawable.gp_p1_ring_bg,
            R.drawable.dlg_inner,
            R.drawable.bx_ff1f1d1b_12_ff34302c,
            R.drawable.pill_off,
            R.drawable.bg_id_chip,
            R.drawable.shade_h,
            R.drawable.seg_dark,
            R.drawable.bx_ff1a1715_18_00000000,
            R.drawable.bx_cc1e1b19_15_00000000,
            R.drawable.bx_ff181514_9_ff332e2b,
            R.drawable.bx_ff1e1b19_17_00000000,
            R.drawable.bx_ff14110f_22_ff2a2222,
            R.drawable.bg_pill_off,
            R.drawable.circle_dark,
            R.drawable.bg_sheet,
            R.drawable.bx_ff1a1715_22_00000000,
            R.drawable.tab_idle,
            R.drawable.bx_ff1e1b19_24_00000000,
            R.drawable.bx_ff26231f_8_00000000
    };

    static {
        for (int id : RED_DRAWABLES) RED.add(id);
    }

    private XzTheme() {
    }

    private static float hue(int col) {
        float[] hsv = new float[3];
        Color.colorToHSV(col, hsv);
        return hsv[0];
    }

    /** Dipanggil lebih awal oleh Activity; juga otomatis dari c() lewat aplikasi yang sedang berjalan. */
    static synchronized void init(Context c) {
        if (c == null) return;
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE);
        int acc = sp.getInt("accent", BASE);
        float[] ah = new float[3], bh = new float[3];
        Color.colorToHSV(acc | 0xFF000000, ah);
        Color.colorToHSV(BASE, bh);
        boolean same = (acc & 0xFFFFFF) == (BASE & 0xFFFFFF);
        float d = same ? 0f : ah[0] - bh[0];
        accH = ah[0];
        ratioS = same ? 1f : Math.max(0.25f, Math.min(1.6f, ah[1] / bh[1]));
        ratioV = same ? 1f : Math.max(0.6f, Math.min(1.2f, ah[2] / bh[2]));
        delta = same ? 0f : (d == 0f ? 0.001f : d);
        if (same) {
            filter = null;
        } else {
            ColorMatrix cm = new ColorMatrix(hueMatrix(d));
            ColorMatrix sat = new ColorMatrix();
            sat.setSaturation(ratioS);
            cm.postConcat(sat);
            ColorMatrix sc = new ColorMatrix();
            sc.setScale(ratioV, ratioV, ratioV, 1f);
            cm.postConcat(sc);
            filter = new ColorMatrixColorFilter(cm);
        }
        inited = true;
    }

    private static void ensure() {
        if (inited) return;
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object app = at.getMethod("currentApplication").invoke(null);
            if (app instanceof Context) init((Context) app);
        } catch (Throwable ignored) {
        }
    }

    static boolean active() {
        ensure();
        return delta != 0f;
    }

    /** Warna merah (bawaan Xzrex) dipetakan ke aksen. Warna lain tidak diubah. */
    static int c(int color) {
        ensure();
        if (delta == 0f) return color;
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        boolean warmHue = hsv[0] <= 22f || hsv[0] >= 338f;
        if (warmHue && hsv[1] > 0.4f && hsv[2] > 0.12f) {
            hsv[0] = accH;
            hsv[1] = Math.min(1f, hsv[1] * ratioS);
            hsv[2] = Math.min(1f, hsv[2] * ratioV);
            return Color.HSVToColor(Color.alpha(color), hsv);
        }
        if ((hsv[0] <= 60f || hsv[0] >= 338f) && hsv[1] > 0.04f && hsv[1] <= 0.4f && hsv[2] < 0.4f) {
            hsv[0] = accH;
            return Color.HSVToColor(Color.alpha(color), hsv);
        }
        return color;
    }

    private static float[] hueMatrix(float deg) {
        double r = Math.toRadians(deg);
        float cos = (float) Math.cos(r), sin = (float) Math.sin(r);
        return new float[]{
                .213f + cos * .787f - sin * .213f, .715f - cos * .715f - sin * .715f, .072f - cos * .072f + sin * .928f, 0, 0,
                .213f - cos * .213f + sin * .143f, .715f + cos * .285f + sin * .140f, .072f - cos * .072f - sin * .283f, 0, 0,
                .213f - cos * .213f - sin * .787f, .715f - cos * .715f + sin * .715f, .072f + cos * .928f + sin * .072f, 0, 0,
                0, 0, 0, 1, 0};
    }

    static Drawable fix(int id, Drawable d) {
        ensure();
        if (d == null || filter == null || !RED.contains(id)) return d;
        Drawable m = d.mutate();
        m.setColorFilter(filter);
        return m;
    }

    /** Resources yang menerapkan filter hue pada drawable merah. Hanya dipakai bila tema bukan merah. */
    static final class ThemedResources extends Resources {
        @SuppressWarnings("deprecation")
        ThemedResources(Resources base) {
            super(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration());
        }

        @Override
        public Drawable getDrawable(int id) throws NotFoundException {
            return fix(id, super.getDrawable(id));
        }

        @Override
        public Drawable getDrawable(int id, Theme theme) throws NotFoundException {
            return fix(id, super.getDrawable(id, theme));
        }

        @Override
        public Drawable getDrawableForDensity(int id, int density) throws NotFoundException {
            return fix(id, super.getDrawableForDensity(id, density));
        }

        @Override
        public Drawable getDrawableForDensity(int id, int density, Theme theme) {
            return fix(id, super.getDrawableForDensity(id, density, theme));
        }
    }

    /** Simpan aksen lalu mulai ulang aplikasi supaya semua warna berganti. */
    static void applyAccent(Activity a, int color) {
        a.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).edit().putInt("accent", color).commit();
        restart(a);
    }

    static void restart(final Activity a) {
        Intent i = a.getPackageManager().getLaunchIntentForPackage(a.getPackageName());
        if (i != null) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(i);
        }
        a.finishAffinity();
        new Handler(Looper.getMainLooper()).postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 250);
    }
}
