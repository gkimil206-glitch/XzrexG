package com.xzrex.c;

import android.content.Context;

import java.nio.charset.StandardCharsets;

/**
 * Java side of the xzsh JNI wrapper (libxzshjni.so, which dlopen()s libxzsh.so).
 * Safe to call when the libraries are missing: available() is false and exec() returns a message.
 */
final class Xzsh {
    private static boolean tried, loaded;
    private static String error = "";

    private Xzsh() {
    }

    private static native boolean nInit(String libPath);

    private static native byte[] nExec(String line, int[] exit);

    private static native boolean nExitRequested();

    private static native String nVersion();

    private static native String nLastError();

    /** Load with the default library search path. */
    static boolean load() {
        return load(null);
    }

    /** Load once. Pass a Context so libxzsh.so is also looked up in the app's nativeLibraryDir. */
    static synchronized boolean load(Context ctx) {
        if (tried) return loaded;
        tried = true;
        try {
            System.loadLibrary("xzshjni");
            String path = ctx == null ? null : ctx.getApplicationInfo().nativeLibraryDir + "/libxzsh.so";
            loaded = nInit(path);
            if (!loaded) error = nLastError();
        } catch (Throwable t) {
            loaded = false;
            error = String.valueOf(t.getMessage());
        }
        return loaded;
    }

    static boolean available() {
        return load();
    }

    static String lastError() {
        return error;
    }

    static String version() {
        return load() ? nVersion() : "";
    }

    static boolean exitRequested() {
        return load() && nExitRequested();
    }

    /** Result of one command: exit code and combined stdout+stderr text. */
    static final class Result {
        final int code;
        final String output;

        Result(int code, String output) {
            this.code = code;
            this.output = output;
        }
    }

    /** Run one command line. Do not call it from the UI thread for long-running commands. */
    static Result exec(String line) {
        if (line == null || line.trim().isEmpty()) return new Result(0, "");
        if (!load()) return new Result(-1, "xzsh unavailable: " + error);
        try {
            int[] code = {-1};
            byte[] out = nExec(line, code);
            return new Result(code[0], out == null ? "" : new String(out, StandardCharsets.UTF_8));
        } catch (Throwable t) {
            return new Result(-1, "xzsh failed: " + t.getMessage());
        }
    }
}
