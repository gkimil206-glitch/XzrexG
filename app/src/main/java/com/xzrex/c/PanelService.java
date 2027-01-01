package com.xzrex.c;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Keeps Panel 1 alive until the user taps Matikan in the notification.
 * Started by LaunchActivity and GameSpaceActivity. Does not auto-stop.
 * Tap the notification or the red edge line to show or hide the panel.
 * Auto-stops when the game leaves the foreground; Matikan Aplikasi or tap outside also stops it.
 */
public class PanelService extends Service {
    static final String ACTION_START = "com.xzrex.c.PANEL_START";
    static final String ACTION_TOGGLE = "com.xzrex.c.PANEL_TOGGLE";
    static final String ACTION_STOP = "com.xzrex.c.PANEL_STOP";
    private static final String EXTRA_PKG = "pkg";
    private static final String CHANNEL = "xzrex_panel";
    private static final int NOTIF_ID = 1701;
    private static final long POLL_MS = 700L;
    private static final long GRACE_MS = 20000L;
    private static final long EVENT_WINDOW_MS = 10000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PanelOverlay overlay;
    private View handle;
    private FloatHud hud;
    private boolean stopping;
    private String gamePkg;
    private boolean gameSeen;
    private long startedAt;

    public static void start(Context c, String pkg) {
        Intent i = new Intent(c, PanelService.class).setAction(ACTION_START).putExtra(EXTRA_PKG, pkg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        AutoStart.ensure(this);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_TOGGLE.equals(action)) {
            if (overlay != null) {
                overlay.toggle();
            }
            return START_NOT_STICKY;
        }
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startInForeground();
        gamePkg = intent.getStringExtra(EXTRA_PKG);
        if (gamePkg == null || !PanelOverlay.canDraw(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        gameSeen = false;
        startedAt = SystemClock.elapsedRealtime();
        if (overlay == null) {
            overlay = new PanelOverlay(this);
            hud = new FloatHud(this);
            hud.onHidePanel = () -> {
                if (overlay != null) overlay.close();
            };
            hud.onRecOff = () -> {
                if (overlay != null) overlay.setTile(8, false);
            };
            hud.onShowPanel = () -> {
                if (overlay != null) overlay.open();
            };
            hud.onMacroOff = () -> {
                if (overlay != null) overlay.setTile(0, false);
            };
            overlay.onSliderChanged = (which, v) -> {
                if (hud == null) return;
                if (which == 0) hud.setBrightness(Math.max(0.02f, v));
                else hud.setVolume(v);
            };
            overlay.onTileChanged = (idx, on) -> {
                if (hud == null) return;
                switch (idx) {
                    case 0:
                        if (on) {
                            hud.setMacroHub(true);
                        } else if (hud.macroIsActive()) {
                            hud.toggleMacroCard();
                            overlay.setTile(0, true);
                        }
                        break;
                    case 1:
                        overlay.setTile(1, false);
                        openSettings();
                        break;
                    case 2:
                        hud.setMonitor(on);
                        break;
                    case 3:
                        hud.setCrosshairCard(on);
                        break;
                    case 4:
                        hud.setSensCard(on);
                        break;
                    case 5:
                        hud.screenshot();
                        overlay.setTile(5, false);
                        break;
                    case 6:
                        hud.setOrientationLock(on);
                        break;
                    case 7:
                        setPointer(7, "pointer_location", on);
                        break;
                    case 8:
                        setPointer(8, "show_touches", on);
                        break;
                    case 9:
                        hud.cleanRam(gamePkg);
                        overlay.setTile(9, false);
                        break;
                    case 10:
                        overlay.setTile(10, false);
                        openVoice();
                        break;
                    case 11:
                        overlay.setTile(11, false);
                        stopGame();
                        break;
                    default:
                        break;
                }
            };
            if (getSharedPreferences("xzrex_cfg", MODE_PRIVATE).getBoolean("monitor_on_launch", false)
                    || (gamePkg != null && GameStore.getBool("mon_" + gamePkg, false))) {
                hud.setMonitor(true);
                overlay.setTile(2, true);
            }
            int launchMask = hud.applyLaunchDefaults();
            for (int ti = 0; ti < 12; ti++) {
                if ((launchMask & (1 << ti)) != 0) overlay.setTile(ti, true);
            }
            android.content.SharedPreferences lcfg = getSharedPreferences("xzrex_cfg", MODE_PRIVATE);
            if (lcfg.getBoolean("dnd_launch", false)) {
                setDnd(true);
            }
            if (lcfg.getBoolean("ram_launch", false)) hud.cleanRam(gamePkg);
            overlay.onWindowAdded = this::removeHandle; // panel open: hide the edge line
            overlay.onWindowRemoved = () -> {
                if (overlay != null && !stopping) {
                    attachHandle(); // panel closed: bring the edge line back
                }
            };
        }
        overlay.open();
        attachHandle();
        handler.removeCallbacks(poll);
        handler.post(poll);
        return START_STICKY;
    }

    private void startInForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(new NotificationChannel(
                    CHANNEL, "Panel", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        PendingIntent toggle = PendingIntent.getService(this, 0,
                new Intent(this, PanelService.class).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = b.setSmallIcon(R.drawable.ic_stat_xz)
                .setContentTitle("Xzrex")
                .setContentText("Xzrex Service")
                .setContentIntent(toggle)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close",
                        PendingIntent.getService(this, 1,
                                new Intent(this, PanelService.class).setAction(ACTION_STOP),
                                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, 1073741824);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    /** Stops the panel as soon as the launched game has been in front and then leaves (back to launcher). */
    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            String fg = lastForeground(System.currentTimeMillis());
            if (fg != null && !fg.equals(getPackageName())) {
                if (fg.equals(gamePkg)) {
                    gameSeen = true;
                } else if (gameSeen) {
                    shutdown();
                    return;
                }
            }
            handler.postDelayed(this, POLL_MS);
        }
    };

    /** Speed UP (tile 11): best-effort stop of the launched game's background process. */
    private void quitGame() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null && gamePkg != null) {
            am.killBackgroundProcesses(gamePkg);
        }
    }

    private void toast(String msg) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
    }

    /** Show Touches / Show Coordinates: butuh akses shell (Shizuku/ADB/Root). */
    private void setPointer(int tile, String key, boolean on) {
        new Thread(() -> {
            boolean ok = Sh.ready2() && Sh.run("settings put system " + key + (on ? " 1" : " 0")) == 0;
            if (!ok) handler.post(() -> {
                if (overlay != null) overlay.setTile(tile, !on);
                toast("Aktifkan Shizuku/ADB/Root dulu");
            });
        }).start();
    }

    private void openSettings() {
        if (overlay != null) overlay.close();
        startActivity(new Intent(this, MainActivity.class).putExtra("tab", 2)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    private void openVoice() {
        if (Plans.rank(this) < 1) return;
        if (overlay != null) overlay.close();
        startActivity(new Intent(this, VoiceActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Stop App: tutup paksa game yang sedang dijalankan. */
    private void stopGame() {
        final String pkg = gamePkg;
        if (pkg == null || !pkg.matches("[A-Za-z0-9._]+")) return;
        new Thread(() -> {
            boolean ok = Sh.ready2() && Sh.run("am force-stop " + pkg) == 0;
            handler.post(() -> {
                if (ok) shutdown();
                else toast("Aktifkan Shizuku/ADB/Root dulu");
            });
        }).start();
    }

    /** Dot Not Disturb (tile 7): silences notifications. Needs Do Not Disturb access. */
    private void setDnd(boolean on) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        if (!nm.isNotificationPolicyAccessGranted()) {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Notice.show(this, "Izinkan akses Do Not Disturb untuk Xzrex", 3500);
            return;
        }
        nm.setInterruptionFilter(on
                ? NotificationManager.INTERRUPTION_FILTER_NONE
                : NotificationManager.INTERRUPTION_FILTER_ALL);
    }

    /** Removes the panel, the edge line and the service. */
    private void shutdown() {
        stopping = true;
        Perf.restore(this);
        handler.removeCallbacksAndMessages(null);
        removeHandle();
        if (hud != null) {
            hud.destroy();
            hud = null;
        }
        if (overlay != null) {
            overlay.destroy();
            overlay = null;
        }
        stopForeground(true);
        stopSelf();
    }

    /** Re-adds the edge line so it sits above the overlay window. */
    private void refreshHandle() {
        removeHandle();
        attachHandle();
    }

    private void removeHandle() {
        if (handle != null) {
            try {
                ((WindowManager) getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(handle);
            } catch (RuntimeException ignored) {
            }
            handle = null;
        }
    }

    /**
     * Garis merah di tepi kiri layar, terkunci di bagian atas (dekat kamera).
     * Posisi disimpan di SharedPreferences ("xzrex_cfg" / "handle_y_dp"). Tap atau geser kanan = buka,
     * geser kiri = tutup.
     */
    private void attachHandle() {
        if (handle != null || !PanelOverlay.canDraw(this)) {
            return;
        }
        final WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        final float dp = getResources().getDisplayMetrics().density;
        final android.content.SharedPreferences sp = getSharedPreferences("xzrex_cfg", MODE_PRIVATE);
        final int yDp = sp.getInt("handle_y_dp", 70);
        sp.edit().putInt("handle_y_dp", yDp).putBoolean("handle_locked", true).apply();
        final int acc = PageHeader.accent(this) | 0xFF000000;
        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                Math.round(8 * dp), Math.round(110 * dp),
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.START | Gravity.TOP;
        lp.x = 0;
        lp.y = Math.round(yDp * dp);

        final float swipe = 24 * dp;
        final float slop = 6 * dp;
        final float pull = 140 * dp;
        final float[] st = new float[3];
        View v = new View(this);
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(acc);
        gd.setCornerRadii(new float[]{0, 0, 8 * dp, 8 * dp, 8 * dp, 8 * dp, 0, 0});
        v.setBackground(gd);
        v.setAlpha(0f);
        v.setTranslationX(-8 * dp);
        v.setOnTouchListener((view, e) -> {
            float dx = e.getRawX() - st[0];
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    st[0] = e.getRawX();
                    st[1] = 0;
                    st[2] = 0;
                    view.animate().scaleX(2f).setDuration(120).start();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(dx) > swipe) st[1] = 1;
                    if (overlay != null) {
                        if (st[2] == 0 && dx > slop && overlay.dragBegin()) st[2] = 1;
                        if (st[2] == 1) overlay.dragTo(dx / pull);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    view.animate().scaleX(1f).setDuration(160).start();
                    if (overlay != null) {
                        if (st[2] == 1) {
                            overlay.dragEnd(dx > pull * 0.35f);
                        } else if (st[1] == 0) {
                            overlay.toggle();
                        } else if (dx > swipe) {
                            overlay.open();
                        } else if (dx < -swipe) {
                            overlay.close();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).setDuration(160).start();
                    if (overlay != null && st[2] == 1) overlay.dragEnd(false);
                    return true;
                default:
                    return false;
            }
        });
        try {
            wm.addView(v, lp);
            handle = v;
            v.setPivotX(0f);
            v.animate().alpha(1f).translationX(0f).setDuration(420)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        } catch (RuntimeException ignored) {
            // Overlay permission missing or window refused.
        }
    }

    /** Package that most recently moved to the foreground in the last few seconds, or null. */
    private String lastForeground(long now) {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) {
            return null;
        }
        UsageEvents events = usm.queryEvents(now - EVENT_WINDOW_MS, now);
        UsageEvents.Event e = new UsageEvents.Event();
        String last = null;
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                last = e.getPackageName();
            }
        }
        return last;
    }

    @Override
    public void onDestroy() {
        stopping = true;
        Perf.restore(this);
        handler.removeCallbacksAndMessages(null);
        removeHandle();
        if (hud != null) {
            hud.destroy();
            hud = null;
        }
        if (overlay != null) {
            overlay.destroy();
            overlay = null;
        }
        stopForeground(true);
        System.gc();
        super.onDestroy();
    }
}
