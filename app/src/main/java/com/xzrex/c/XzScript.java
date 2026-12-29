package com.xzrex.c;

import android.content.Context;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * xzrex.sh dan xz.md di /sdcard/Android/data/com.xzrex.c/.
 *  - xzrex.sh: skrip ADB Xzrex, disimpan TERENKRIPSI (AES-GCM) supaya tidak mudah dibaca atau diambil. Hanya Xzrex yang
 *    bisa membukanya lalu menjalankannya lewat ADB wireless. Kunci ada di dalam aplikasi, jadi ini penyamaran, bukan rahasia mutlak.
 *  - xz.md: catatan teks biasa (mode, waktu start, cara pakai). Tidak berisi isi skrip.
 * Keduanya dibuat otomatis, dan dibuat ulang bila hilang atau rusak.
 */
final class XzScript {
    static final String NAME_SH = "xzrex.sh";
    static final String NAME_MD = "xz.md";
    private static final String MAGIC = "XZSH1";

    private XzScript() {
    }

    static File dir(Context c) {
        File f = c.getExternalFilesDir(null);
        File d = f == null ? null : f.getParentFile();
        if (d == null) d = c.getFilesDir();
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Isi skrip (teks biasa) yang dijalankan lewat ADB. Harus tetap di bawah 3 KB. */
    static String plain(Context c, boolean a11y) {
        String pkg = c.getPackageName();
        StringBuilder b = new StringBuilder();
        b.append("PKG=").append(pkg).append('\n');
        b.append("echo \"xz: xzrex.sh mulai (uid $(id -u), sdk $(getprop ro.build.version.sdk))\"\n");
        b.append("for p in android.permission.WRITE_SECURE_SETTINGS android.permission.POST_NOTIFICATIONS; do\n");
        b.append("  pm grant $PKG $p >/dev/null 2>&1 && echo \"xz: izin ${p##*.} ok\" || echo \"xz: izin ${p##*.} dilewati\"\n");
        b.append("done\n");
        b.append("for o in GET_USAGE_STATS SYSTEM_ALERT_WINDOW WRITE_SETTINGS; do\n");
        b.append("  appops set $PKG $o allow >/dev/null 2>&1 && echo \"xz: appops $o ok\" || echo \"xz: appops $o dilewati\"\n");
        b.append("done\n");
        if (a11y) {
            b.append("S=$PKG/").append(pkg).append(".MacroService\n");
            b.append("C=$(settings get secure enabled_accessibility_services 2>/dev/null)\n");
            b.append("case \"$C\" in\n");
            b.append("  *\"$S\"*) ;;\n");
            b.append("  null|\"\") settings put secure enabled_accessibility_services \"$S\" ;;\n");
            b.append("  *) settings put secure enabled_accessibility_services \"$C:$S\" ;;\n");
            b.append("esac\n");
            b.append("settings put secure accessibility_enabled 1 && echo \"xz: aksesibilitas Macro aktif\"\n");
        }
        b.append("echo \"xz: xzrex.sh selesai\"\n");
        return b.toString();
    }

    private static byte[] key() throws Exception {
        int[] k = {0x02, 0x20, 0x28, 0x3f, 0x02, 0x77, 0x39, 0x35, 0x28, 0x3f, 0x77, 0x3e, 0x3c, 0x77, 0x29, 0x32, 0x77, 0x2c, 0x6b};
        byte[] seed = new byte[k.length];
        for (int i = 0; i < k.length; i++) seed[i] = (byte) (k[i] ^ 0x5A);
        return MessageDigest.getInstance("SHA-256").digest(seed);
    }

    static String encrypt(String plain) throws Exception {
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(128, iv));
        byte[] ct = ci.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] all = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, all, 0, iv.length);
        System.arraycopy(ct, 0, all, iv.length, ct.length);
        return MAGIC + "\n" + Base64.encodeToString(all, Base64.NO_WRAP) + "\n";
    }

    static String decrypt(String file) throws Exception {
        String[] p = file.trim().split("\n");
        if (p.length < 2 || !MAGIC.equals(p[0].trim())) throw new IllegalStateException("format xzrex.sh salah");
        byte[] all = Base64.decode(p[1].trim(), Base64.NO_WRAP);
        Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
        ci.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(128, all, 0, 12));
        return new String(ci.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
    }

    private static String read(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

    private static void write(File f, String s) throws Exception {
        FileOutputStream o = new FileOutputStream(f);
        try {
            o.write(s.getBytes(StandardCharsets.UTF_8));
        } finally {
            o.close();
        }
    }

    /** Buat atau perbarui xzrex.sh (terenkripsi) dan kembalikan isi skrip yang sudah didekripsi. */
    static String ensureSh(Context c) throws Exception {
        boolean a11y = Starter.sp(c).getBoolean("auto_a11y", true);
        String want = plain(c, a11y);
        File f = new File(dir(c), NAME_SH);
        if (f.exists()) {
            try {
                String cur = decrypt(read(f));
                if (cur.equals(want)) return cur;
            } catch (Exception ignored) {
            }
        }
        write(f, encrypt(want));
        return want;
    }

    /** Tulis xz.md (teks biasa) berisi mode dan waktu start terakhir. */
    static void writeMd(Context c, String mode) {
        try {
            String when = new SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.US).format(new Date());
            String md = "# Xzrex - xz.md\n\n"
                    + "File ini dibuat otomatis oleh Xzrex. Jangan diedit.\n\n"
                    + "- Mode aktif: " + mode + "\n"
                    + "- Start terakhir: " + when + "\n"
                    + "- Boot: " + XzAdb.bootId(c) + "\n\n"
                    + "## xzrex.sh\n\n"
                    + "`xzrex.sh` di folder ini terenkripsi dan hanya dijalankan oleh Xzrex lewat ADB wireless.\n"
                    + "Tidak perlu dijalankan manual. Dibuat ulang otomatis bila hilang.\n\n"
                    + "## Catatan\n\n"
                    + "- ADB Xzrex mati sendiri setelah HP di-restart. Buka Activation Center lalu ketuk Start lagi.\n"
                    + "- Shizuku, bila dipakai, juga perlu dimulai ulang setelah restart.\n";
            write(new File(dir(c), NAME_MD), md);
        } catch (Exception ignored) {
        }
    }
}
