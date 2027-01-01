package com.xzrex.c;

/**
 * Jembatan penghubung JNI libxzrexagl.so untuk memaksa dukungan ANGLE di semua perangkat Android.
 */
public final class XzrexAgl {
    private static boolean loaded = false;

    static {
        try {
            System.loadLibrary("xzrexagl");
            loaded = true;
        } catch (Throwable ignored) {
            loaded = false;
        }
    }

    public static boolean isLoaded() {
        return loaded;
    }

    public static native boolean forceSupportAngle();

    public static native boolean enableAngleForPackage(String pkgName);

    public static native int checkNativeSupport();

    /** Otomatis mengaktifkan dukungan ANGLE untuk perangkat yang belum terdeteksi. */
    public static void autoEnable(String pkg) {
        if (!loaded) return;
        try {
            forceSupportAngle();
            if (pkg != null && !pkg.isEmpty()) {
                enableAngleForPackage(pkg);
            }
        } catch (Throwable ignored) {
        }
    }
}
