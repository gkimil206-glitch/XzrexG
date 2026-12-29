package com.xzrex.c;

import android.content.Context;
import android.os.Build;
import java.security.MessageDigest;
import java.util.Locale;

public final class DeviceId {
    private static String cachedId;

    public static String get(Context c) {
        if (cachedId != null) return cachedId;
        try {
            // Hardware Fingerprint unik dari perangkat fisik
            String hw = Build.BOARD + Build.BRAND + Build.DEVICE + Build.HARDWARE + Build.MANUFACTURER + Build.MODEL + Build.PRODUCT;
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hash = md.digest(hw.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            cachedId = "XZR" + sb.toString().substring(0, 5).toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            cachedId = "XZR764A7";
        }
        return cachedId;
    }
}
