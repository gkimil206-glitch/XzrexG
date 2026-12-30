package com.xzrex.c;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import java.security.MessageDigest;
import java.util.UUID;

public final class DeviceId {
    private static final String ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static String cached;

    private DeviceId() {
    }

    public static synchronized String get(Context c) {
        if (cached != null) return cached;
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        SharedPreferences sp = app.getSharedPreferences("xzrex_device", Context.MODE_PRIVATE);
        String saved = sp.getString("id", null);
        if (saved != null && saved.matches("XZR[A-Z0-9]{7}")) {
            cached = saved;
            return saved;
        }
        String seed = null;
        try {
            seed = Settings.Secure.getString(app.getContentResolver(), Settings.Secure.ANDROID_ID);
        } catch (Exception ignored) {
        }
        if (seed == null || seed.length() < 8 || "9774d56d682e549c".equals(seed)) {
            seed = UUID.randomUUID().toString();
        }
        String id = "XZR" + code(seed + "|" + app.getPackageName());
        sp.edit().putString("id", id).apply();
        cached = id;
        return id;
    }

    private static String code(String seed) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(seed.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 7; i++) sb.append(ALPHA.charAt((h[i] & 0xFF) % ALPHA.length()));
            return sb.toString();
        } catch (Exception e) {
            return UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase();
        }
    }
}
