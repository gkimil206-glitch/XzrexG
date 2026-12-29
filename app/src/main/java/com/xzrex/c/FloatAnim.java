package com.xzrex.c;

import android.content.Context;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/** Animasi show/hide untuk Floating Panel dan kartu fitur. Gaya & kecepatan diatur di Settings. */
final class FloatAnim {
    static final String[] NAMES = {"Geser", "Pudar", "Zoom", "Pantul", "Mati"};
    static final String[] SPEEDS = {"Cepat", "Normal", "Lambat"};

    private FloatAnim() {
    }

    static int style(Context c) {
        int s = c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getInt("float_anim", 0);
        return Math.max(0, Math.min(NAMES.length - 1, s));
    }

    static int speedIdx(Context c) {
        int s = c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getInt("float_anim_speed", 1);
        return Math.max(0, Math.min(SPEEDS.length - 1, s));
    }

    static float speed(Context c) {
        int s = speedIdx(c);
        return s == 0 ? 0.6f : (s == 2 ? 1.6f : 1f);
    }

    /** Tampilkan view dengan gaya terpilih. dx = jarak geser awal (px). */
    static void in(final Context c, final View v, final float dx, long baseMs) {
        final int st = style(c);
        final long ms = Math.max(1, (long) (baseMs * speed(c)));
        v.animate().cancel();
        if (st == 4) {
            v.setAlpha(1f);
            v.setTranslationX(0f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.setAlpha(0f);
        v.post(() -> {
            v.setPivotX(v.getWidth() / 2f);
            v.setPivotY(v.getHeight() / 2f);
            v.setTranslationX(st == 0 ? dx : 0f);
            float s0 = st == 0 ? 0.92f : (st == 2 ? 0.6f : (st == 3 ? 0.5f : 1f));
            v.setScaleX(s0);
            v.setScaleY(s0);
            v.animate().alpha(1f).translationX(0f).scaleX(1f).scaleY(1f).setDuration(ms)
                    .setInterpolator(st == 3 ? new OvershootInterpolator(2.2f) : new DecelerateInterpolator(2f)).start();
        });
    }

    /** Sembunyikan view lalu jalankan end (hapus jendela). */
    static void out(Context c, final View v, float dx, long baseMs, final Runnable end) {
        int st = style(c);
        long ms = Math.max(1, (long) (baseMs * speed(c)));
        v.animate().cancel();
        if (st == 4) {
            end.run();
            return;
        }
        v.setPivotX(v.getWidth() / 2f);
        v.setPivotY(v.getHeight() / 2f);
        float s1 = st == 0 ? 0.92f : (st == 2 ? 0.6f : (st == 3 ? 0.6f : 1f));
        v.animate().alpha(0f).translationX(st == 0 ? dx : 0f).scaleX(s1).scaleY(s1).setDuration(ms)
                .setInterpolator(new AccelerateInterpolator(1.6f)).withEndAction(end).start();
    }
}
