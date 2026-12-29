package com.xzrex.c;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * Firebase tanpa library: Realtime Database lewat REST (HttpURLConnection) dan login anonim lewat
 * Identity Toolkit REST. Dipakai untuk mendaftarkan perangkat di users/{ANDROID_ID} dan membaca plan.
 */
final class Fb {
    static final String DB = "https://appusersytem-default-rtdb.asia-southeast1.firebasedatabase.app";
    /** Link katalog WhatsApp; dipakai bila admin belum mengisi config/contactUrl. */
    static final String DEFAULT_CONTACT = "https://wa.me/c/6285137591587";
    static final String KEY = "AIzaSyB-M6AmA4Uav8pn7omGl37U29S8YHgsIxU";

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static volatile boolean syncing;
    private static long lastSync;

    private Fb() {
    }

    static String androidId(Context c) {
        String a = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
        return a == null || a.length() < 5 ? "00000" : a;
    }

    /** ID yang tampil di header, contoh XZRDC869. */
    static String shortId(Context c) {
        return "XZR" + androidId(c).substring(0, 5).toUpperCase(Locale.ROOT);
    }

    /** Plan terakhir dari server (FREE bila belum ada atau offline). */
    static String plan(Context c) {
        SharedPreferences p = c.getSharedPreferences("fb", Context.MODE_PRIVATE);
        String plan = p.getString("plan", "FREE").toUpperCase(Locale.ROOT);
        long until = p.getLong("until", 0);
        if (!"FREE".equals(plan) && until > 0 && System.currentTimeMillis() > until) return "FREE";
        return plan;
    }

    /** Masa berlaku plan (epoch ms), 0 = tidak dibatasi / tidak ada. */
    static long until(Context c) {
        return c.getSharedPreferences("fb", Context.MODE_PRIVATE).getLong("until", 0);
    }

    /** Baca users/{id}/until: angka epoch (detik atau milidetik) atau teks yyyy-MM-dd. */
    private static long parseUntil(Object o) {
        try {
            if (o == null || o == JSONObject.NULL) return 0;
            if (o instanceof Number) {
                long v = ((Number) o).longValue();
                return v > 0 && v < 100000000000L ? v * 1000L : v;
            }
            String s = String.valueOf(o).trim();
            if (s.isEmpty()) return 0;
            if (s.matches("\\d+")) {
                long v = Long.parseLong(s);
                return v > 0 && v < 100000000000L ? v * 1000L : v;
            }
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setLenient(false);
            return f.parse(s.substring(0, Math.min(10, s.length()))).getTime() + 86399999L;
        } catch (Exception e) {
            return 0;
        }
    }

    /** Daftarkan atau perbarui perangkat di database lalu baca plan. onChanged jalan di thread utama. */
    static void sync(Context ctx, final Runnable onChanged) {
        final Context c = ctx.getApplicationContext();
        long now = System.currentTimeMillis();
        if (syncing || now - lastSync < 60000L) return;
        syncing = true;
        lastSync = now;
        new Thread(() -> {
            try {
                String token = token(c);
                String path = "users/" + URLEncoder.encode(androidId(c), "UTF-8");
                JSONObject me = new JSONObject();
                me.put("id", shortId(c));
                me.put("model", Build.MANUFACTURER + " " + Build.MODEL);
                me.put("sdk", Build.VERSION.SDK_INT);
                me.put("package", c.getPackageName());
                me.put("lastSeen", System.currentTimeMillis());
                String cur = db("GET", path, null, token);
                String plan = "FREE";
                long until = 0;
                if (cur == null || cur.trim().isEmpty() || "null".equals(cur.trim())) {
                    me.put("firstSeen", System.currentTimeMillis());
                    db("PUT", path, me.toString(), token);
                } else {
                    JSONObject jc = new JSONObject(cur);
                    plan = jc.optString("plan", "FREE");
                    until = parseUntil(jc.opt("until"));
                    db("PATCH", path, me.toString(), token);
                }
                c.getSharedPreferences("fb", Context.MODE_PRIVATE).edit().putString("plan", plan).putLong("until", until).apply();
                try {
                    applyConfig(c, db("GET", "config", null, token));
                } catch (Exception ignored) {
                }
                if (onChanged != null) H.post(onChanged);
            } catch (Exception e) {
                lastSync = 0;
            } finally {
                syncing = false;
            }
        }).start();
    }


    // ------------------------------------------------------------------ config dari admin

    static boolean safeUrl(String u) {
        return u != null && u.length() < 512 && u.startsWith("https://") && u.indexOf(' ') < 0;
    }

    /** Link beli/hubungi: dari admin (config/contactUrl) bila valid, selain itu link katalog bawaan. */
    static String contactUrl(Context c) {
        String u = c.getSharedPreferences("fb", Context.MODE_PRIVATE).getString("contactUrl", "");
        return safeUrl(u) ? u : DEFAULT_CONTACT;
    }

    private static void applyConfig(Context c, String raw) throws Exception {
        SharedPreferences.Editor e = c.getSharedPreferences("fb", Context.MODE_PRIVATE).edit();
        JSONObject j = raw == null || raw.trim().isEmpty() || "null".equals(raw.trim()) ? new JSONObject() : new JSONObject(raw);
        e.putString("contactUrl", j.optString("contactUrl", ""));
        JSONObject u = j.optJSONObject("update");
        e.putString("updId", u == null ? "" : u.optString("id", ""));
        e.putString("updTitle", u == null ? "" : u.optString("title", ""));
        e.putString("updMsg", u == null ? "" : u.optString("message", ""));
        e.putString("updBtn", u == null ? "" : u.optString("button", ""));
        e.putString("updUrl", u == null ? "" : u.optString("url", ""));
        e.apply();
    }

    /** Tampilkan dialog update dari admin sekali per id. Aman dipanggil berulang. */
    static void showUpdate(final Activity a) {
        if (a == null || a.isFinishing()) return;
        SharedPreferences p = a.getSharedPreferences("fb", Context.MODE_PRIVATE);
        String id = p.getString("updId", "");
        if (id.isEmpty() || id.equals(p.getString("updSeen", ""))) return;
        String title = p.getString("updTitle", "");
        String msg = p.getString("updMsg", "");
        String btn = p.getString("updBtn", "");
        final String url = p.getString("updUrl", "");
        if (title.isEmpty() && msg.isEmpty()) return;
        p.edit().putString("updSeen", id).apply();
        final boolean go = safeUrl(url);
        Dlg.show(a, title.isEmpty() ? "Update" : title, "Update", msg, "Tutup",
                go ? (btn.isEmpty() ? "Update" : btn) : "OK", () -> {
                    if (!go) return;
                    try {
                        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (RuntimeException ignored) {
                    }
                });
    }

    // ------------------------------------------------------------------ REST

    private static String db(String method, String path, String body, String token) throws Exception {
        StringBuilder u = new StringBuilder(DB).append('/').append(path).append(".json");
        char sep = '?';
        if (token != null) {
            u.append(sep).append("auth=").append(URLEncoder.encode(token, "UTF-8"));
            sep = '&';
        }
        String m = method;
        if ("PATCH".equals(method)) {
            u.append(sep).append("x-http-method-override=PATCH");
            m = "POST";
        }
        return http(m, u.toString(), body, "application/json");
    }

    private static String http(String method, String url, String body, String ctype) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            h.setRequestMethod(method);
            if (body != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", ctype);
                try (OutputStream o = h.getOutputStream()) {
                    o.write(body.getBytes("UTF-8"));
                }
            }
            int code = h.getResponseCode();
            InputStream in = code >= 400 ? h.getErrorStream() : h.getInputStream();
            String res = in == null ? "" : read(in);
            if (code >= 400) throw new java.io.IOException("HTTP " + code + " " + res);
            return res;
        } finally {
            h.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return sb.toString();
        }
    }

    // ------------------------------------------------------------------ login anonim

    /** idToken dari login anonim; null bila login anonim belum diaktifkan (database dipanggil tanpa auth). */
    private static String token(Context c) {
        SharedPreferences p = c.getSharedPreferences("fb", Context.MODE_PRIVATE);
        String t = p.getString("idToken", null);
        if (t != null && System.currentTimeMillis() < p.getLong("exp", 0) - 60000L) return t;
        String rt = p.getString("refresh", null);
        try {
            if (rt != null) {
                String r = http("POST", "https://securetoken.googleapis.com/v1/token?key=" + KEY,
                        "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8"),
                        "application/x-www-form-urlencoded");
                JSONObject j = new JSONObject(r);
                return save(p, j.getString("id_token"), j.optString("refresh_token", rt), j.optString("expires_in", "3600"));
            }
        } catch (Exception ignored) {
        }
        try {
            String r = http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + KEY,
                    "{\"returnSecureToken\":true}", "application/json");
            JSONObject j = new JSONObject(r);
            return save(p, j.getString("idToken"), j.getString("refreshToken"), j.optString("expiresIn", "3600"));
        } catch (Exception e) {
            return null;
        }
    }

    private static String save(SharedPreferences p, String id, String refresh, String expires) {
        long ms;
        try {
            ms = Long.parseLong(expires) * 1000L;
        } catch (NumberFormatException e) {
            ms = 3600000L;
        }
        p.edit().putString("idToken", id).putString("refresh", refresh)
                .putLong("exp", System.currentTimeMillis() + ms).apply();
        return id;
    }
}
