package com.xzrex.c;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.io.OutputStream;
import java.nio.ByteBuffer;

/** Mengambil satu screenshot layar penuh dan menyimpannya ke Pictures/Xzrex. */
public class ShotService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay vd;
    private ImageReader reader;

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startFg();
        if (intent == null || intent.getParcelableExtra("data") == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        final Intent data = intent.getParcelableExtra("data");
        int code = intent.getIntExtra("code", -1);
        handler.postDelayed(() -> capture(code, data), 500);
        return START_NOT_STICKY;
    }

    private void startFg() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("xzrex_shot", "Screenshot", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "xzrex_shot");
        } else {
            b = new Notification.Builder(this);
        }
        Notification n = b.setSmallIcon(R.drawable.ic_stat_xz).setContentTitle("Xzrex").setContentText("Mengambil screenshot").build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1702, n, 32);
        } else {
            startForeground(1702, n);
        }
    }

    private void capture(int code, Intent data) {
        try {
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = m.getMediaProjection(code, data);
            projection.registerCallback(new MediaProjection.Callback() {
            }, handler);
            DisplayMetrics dm = new DisplayMetrics();
            ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
            final int w = dm.widthPixels, h = dm.heightPixels;
            reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2);
            vd = projection.createVirtualDisplay("xzrex_shot", w, h, dm.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, handler);
            handler.postDelayed(() -> grab(w, h), 600);
        } catch (Exception e) {
            Notice.show(this, "Screenshot gagal");
            finish2();
        }
    }

    private void grab(int w, int h) {
        Image img = null;
        try {
            img = reader.acquireLatestImage();
            if (img == null) {
                Notice.show(this, "Screenshot gagal");
                return;
            }
            Image.Plane pl = img.getPlanes()[0];
            ByteBuffer buf = pl.getBuffer();
            int rowPad = pl.getRowStride() - pl.getPixelStride() * w;
            Bitmap bmp = Bitmap.createBitmap(w + rowPad / pl.getPixelStride(), h, Bitmap.Config.ARGB_8888);
            bmp.copyPixelsFromBuffer(buf);
            Bitmap out = Bitmap.createBitmap(bmp, 0, 0, w, h);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "Xzrex_" + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (Build.VERSION.SDK_INT >= 29) {
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Xzrex");
            }
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    out.compress(Bitmap.CompressFormat.PNG, 100, os);
                }
                Notice.show(this, "Screenshot disimpan di Pictures/Xzrex");
            }
        } catch (Exception e) {
            Notice.show(this, "Screenshot gagal disimpan");
        } finally {
            if (img != null) img.close();
            finish2();
        }
    }

    private void finish2() {
        try {
            if (vd != null) vd.release();
            if (reader != null) reader.close();
            if (projection != null) projection.stop();
        } catch (Exception ignored) {
        }
        stopForeground(true);
        stopSelf();
    }
}
