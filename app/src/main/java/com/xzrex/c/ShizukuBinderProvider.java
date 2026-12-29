package com.xzrex.c;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcelable;

import java.lang.reflect.Method;

/**
 * Menerima binder Shizuku dari server Shizuku (authority: ${applicationId}.shizuku).
 * Memakai reflection dan class loader aplikasi, jadi tidak crash walau library Shizuku dimuat berbeda
 * dan tidak menjalankan inisialisasi Sui seperti ShizukuProvider bawaan.
 */
public class ShizukuBinderProvider extends ContentProvider {
    private static final String EXTRA_BINDER = "moe.shizuku.privileged.api.intent.extra.BINDER";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("sendBinder".equals(method) && extras != null) {
            try {
                extras.setClassLoader(getContext().getClassLoader());
                Parcelable container = extras.getParcelable(EXTRA_BINDER);
                if (container != null) {
                    IBinder binder = (IBinder) container.getClass().getField("binder").get(container);
                    Method m = Class.forName("rikka.shizuku.Shizuku", true, getContext().getClassLoader())
                            .getDeclaredMethod("onBinderReceived", IBinder.class, String.class);
                    m.setAccessible(true);
                    m.invoke(null, binder, getContext().getPackageName());
                }
            } catch (Throwable ignored) {
            }
            return new Bundle();
        }
        return null;
    }

    @Override
    public Cursor query(Uri uri, String[] p, String s, String[] a, String o) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String s, String[] a) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues v, String s, String[] a) {
        return 0;
    }
}
