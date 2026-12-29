package com.xzrex.c;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * Panel 1 as a full-screen overlay.
 * open(): panel animates in. close(): panel animates out and the window is removed,
 * so touches go back to the game. Tapping any empty area closes the panel. No buttons.
 */
public final class PanelOverlay {
    private static final float PANEL_TOP_DP = 8f;
    private static final float PANEL_MAX_W = 0.94f;
    private static final float PANEL_MAX_H = 0.80f;
    private static final int ANIM_IN_MS = 380;
    private static final int ANIM_OUT_MS = 260;

    private final Context app;
    private final WindowManager wm;
    private final float dp;
    private final FrameLayout root;
    private final FrameLayout panelHost;
    private final PanelOneView panel;
    private final WindowManager.LayoutParams lp;
    private boolean attached;
    private boolean shown;

    /** Called when the user taps a feature tile. */
    public interface TileListener {
        void onTile(int index, boolean on);
    }

    public interface SliderListener {
        void onSlider(int which, float value);
    }

    public SliderListener onSliderChanged;
    public TileListener onTileChanged;

    public void setTile(int i, boolean on) {
        panel.setTile(i, on);
    }
    /** Called when the user taps "Matikan Aplikasi" (tile 11). */
    public Runnable onQuit;
    /** Called when the user taps outside the panel to close it. */
    public Runnable onDismiss;
    /** Called after the overlay window is added, so the edge line can be raised above it. */
    public Runnable onWindowAdded;
    /** Called after the overlay window is removed (panel closed). */
    public Runnable onWindowRemoved;

    public PanelOverlay(Context ctx) {
        app = ctx.getApplicationContext();
        wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
        dp = app.getResources().getDisplayMetrics().density;

        root = new FrameLayout(app);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setClickable(true);
        // Tap outside the panel to close it (panel taps are swallowed by panelHost).
        installCloseListener();

        panelHost = new FrameLayout(app);
        panelHost.setVisibility(View.GONE);
        panelHost.setClickable(true); // swallow taps on the panel, only taps outside close it
        root.addView(panelHost, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        panel = new PanelOneView(app);
        panel.setClickable(true);
        panelHost.addView(panel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        panel.setEvents(new ScaledPanel.Events() {
            @Override
            public void onTile(int p, int index, boolean on) {
                if (onTileChanged != null) {
                    onTileChanged.onTile(index, on);
                }

            }

            @Override
            public void onSlider(int p, int which, float value) {
                if (onSliderChanged != null) {
                    onSliderChanged.onSlider(which, value);
                }
            }

            @Override
            public void onPill(int p, boolean info) {
            }

            @Override
            public void onHide(int p) {
            }
        });

        lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.setTitle("XzrexPanel1");
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(lp, 1);
            } catch (Exception ignored) {
            }
        }
    }

    /** True if the system allows this app to draw overlays. */
    public static boolean canDraw(Context c) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || Settings.canDrawOverlays(c.getApplicationContext());
    }

    public void open() {
        if (shown || !canDraw(app)) {
            return;
        }
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int hw = Math.max(dm.widthPixels, dm.heightPixels);
        int hh = Math.min(dm.widthPixels, dm.heightPixels);
        float scale = Math.min(hw * PANEL_MAX_W / PanelOneView.DW, hh * PANEL_MAX_H / PanelOneView.DH);
        int w = Math.round(PanelOneView.DW * scale);
        int h = Math.round(PanelOneView.DH * scale);

        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hp.topMargin = Math.round(PANEL_TOP_DP * dp);
        panelHost.setLayoutParams(hp);

        if (!attached) {
            lp.width = dm.widthPixels;
            lp.height = dm.heightPixels;
            lp.x = 0;
            lp.y = 0;
            try {
                wm.addView(root, lp);
            } catch (RuntimeException e) {
                return;
            }
            attached = true;
            if (onWindowAdded != null) {
                onWindowAdded.run();
            }
        }
        shown = true;
        panelHost.animate().cancel();
        panelHost.setVisibility(View.VISIBLE);
        FloatAnim.in(app, panelHost, -w * 0.18f, ANIM_IN_MS);
        dim(0x00000000, 0x66000000, Math.round(ANIM_IN_MS * FloatAnim.speed(app)));
        panel.playIntro();
    }

    public void close() {
        if (!shown) {
            return;
        }
        shown = false;
        panelHost.animate().cancel();
        dim(0x66000000, 0x00000000, Math.round(ANIM_OUT_MS * FloatAnim.speed(app)));
        FloatAnim.out(app, panelHost, -panelHost.getWidth() * 0.12f, ANIM_OUT_MS, () -> {
            if (!shown) {
                removeWindow();
            }
        });
    }

    // ---------------------------------------------------------------- tarik (listener) untuk buka/tutup

    private boolean dragAttached;
    private float dragW;

    /** Mulai tarik dari tepi: pasang jendela tanpa animasi. false bila panel sudah terbuka atau izin overlay belum ada. */
    public boolean dragBegin() {
        if (shown || attached || !canDraw(app)) {
            return false;
        }
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int hw = Math.max(dm.widthPixels, dm.heightPixels);
        int hh = Math.min(dm.widthPixels, dm.heightPixels);
        float scale = Math.min(hw * PANEL_MAX_W / PanelOneView.DW, hh * PANEL_MAX_H / PanelOneView.DH);
        int w = Math.round(PanelOneView.DW * scale);
        int h = Math.round(PanelOneView.DH * scale);
        dragW = w;
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hp.topMargin = Math.round(PANEL_TOP_DP * dp);
        panelHost.setLayoutParams(hp);
        lp.width = dm.widthPixels;
        lp.height = dm.heightPixels;
        lp.x = 0;
        lp.y = 0;
        try {
            wm.addView(root, lp);
        } catch (RuntimeException e) {
            return false;
        }
        attached = true;
        dragAttached = true;
        if (dimAnim != null) dimAnim.cancel();
        panelHost.animate().cancel();
        panelHost.setScaleX(1f);
        panelHost.setScaleY(1f);
        panelHost.setVisibility(View.VISIBLE);
        dragTo(0f);
        return true;
    }

    /** p = 0..1: seberapa jauh panel sudah ditarik keluar. */
    public void dragTo(float p) {
        if (!dragAttached) {
            return;
        }
        p = Math.max(0f, Math.min(1f, p));
        panelHost.setAlpha(p);
        panelHost.setTranslationX(-(1f - p) * dragW * 0.5f);
        root.setBackgroundColor(Color.argb(Math.round(0x66 * p), 0, 0, 0));
    }

    /** Lepas jari: open = true panel menempel terbuka, false panel kembali dan jendela dilepas. */
    public void dragEnd(boolean open) {
        if (!dragAttached) {
            return;
        }
        dragAttached = false;
        if (open) {
            shown = true;
            if (onWindowAdded != null) {
                onWindowAdded.run();
            }
            panelHost.animate().alpha(1f).translationX(0f).setDuration(160).start();
            root.setBackgroundColor(0x66000000);
            panel.playIntro();
        } else {
            panelHost.animate().alpha(0f).translationX(-dragW * 0.5f).setDuration(140)
                    .withEndAction(() -> {
                        if (!shown) {
                            removeWindow();
                        }
                    }).start();
            root.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    /** Listener tarik/tap di area kosong (di luar panel): tarik ke kiri atau tap menutup panel. */
    private void installCloseListener() {
        final float slop = 8 * dp;
        final float swipe = 40 * dp;
        final float[] st = new float[2];
        root.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    st[0] = e.getRawX();
                    st[1] = e.getRawY();
                    return true;
                case android.view.MotionEvent.ACTION_UP: {
                    float dx = e.getRawX() - st[0];
                    float dy = e.getRawY() - st[1];
                    if (dx < -swipe || (Math.abs(dx) < slop && Math.abs(dy) < slop)) {
                        close();
                    }
                    return true;
                }
                default:
                    return true;
            }
        });
    }

    private android.animation.ValueAnimator dimAnim;

    private void dim(int from, int to, long ms) {
        if (dimAnim != null) dimAnim.cancel();
        dimAnim = android.animation.ValueAnimator.ofArgb(from, to);
        dimAnim.setDuration(ms);
        dimAnim.addUpdateListener(a -> root.setBackgroundColor((Integer) a.getAnimatedValue()));
        dimAnim.start();
    }

    public void toggle() {
        if (shown) {
            close();
        } else {
            open();
        }
    }

    /** Removes everything from the screen immediately. */
    public void destroy() {
        shown = false;
        panelHost.animate().cancel();
        removeWindow();
    }

    private void removeWindow() {
        boolean wasAttached = attached;
        if (attached) {
            try {
                wm.removeViewImmediate(root);
            } catch (IllegalArgumentException ignored) {
                // Already removed.
            }
            attached = false;
        }
        panelHost.setVisibility(View.GONE);
        if (wasAttached && onWindowRemoved != null) {
            onWindowRemoved.run();
        }
    }

    private static int overlayType() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }
}
