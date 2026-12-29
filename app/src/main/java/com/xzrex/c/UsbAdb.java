package com.xzrex.c;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.util.Base64;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.List;

/**
 * ADB lewat kabel OTG/USB sungguhan: perangkat ini jadi host (komputer) dan berbicara protokol ADB
 * ke perangkat Target lewat UsbManager. Autentikasi memakai kunci RSA 2048 milik Xzrex (disimpan di filesDir).
 */
final class UsbAdb {
    private static final int A_CNXN = 0x4e584e43, A_AUTH = 0x48545541, A_OPEN = 0x4e45504f,
            A_OKAY = 0x59414b4f, A_CLSE = 0x45534c43, A_WRTE = 0x45545257;
    private static final String ACTION_PERM = "com.xzrex.c.USB_PERMISSION";
    private static final byte[] SHA1_INFO = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    private UsbAdb() {
    }

    interface PermCb {
        void result(boolean granted);
    }

    // ------------------------------------------------------------------ perangkat

    static UsbInterface adbInterface(UsbDevice d) {
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface f = d.getInterface(i);
            if (f.getInterfaceClass() == 0xFF && f.getInterfaceSubclass() == 0x42 && f.getInterfaceProtocol() == 1) return f;
        }
        return null;
    }

    static List<UsbDevice> devices(Context c) {
        List<UsbDevice> r = new ArrayList<>();
        UsbManager um = (UsbManager) c.getSystemService(Context.USB_SERVICE);
        if (um == null) return r;
        for (UsbDevice d : um.getDeviceList().values()) if (adbInterface(d) != null) r.add(d);
        return r;
    }

    static String name(UsbDevice d) {
        String n = Build.VERSION.SDK_INT >= 21 ? d.getProductName() : null;
        return n != null && !n.isEmpty() ? n : String.format("USB %04x:%04x", d.getVendorId(), d.getProductId());
    }

    /** Minta izin USB. Hasil dikirim di thread utama. */
    static void requestPermission(Context ctx, UsbDevice d, final PermCb cb) {
        final Context c = ctx.getApplicationContext();
        UsbManager um = (UsbManager) c.getSystemService(Context.USB_SERVICE);
        if (um == null) {
            cb.result(false);
            return;
        }
        if (um.hasPermission(d)) {
            cb.result(true);
            return;
        }
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                try {
                    c.unregisterReceiver(this);
                } catch (RuntimeException ignored) {
                }
                cb.result(i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false));
            }
        };
        IntentFilter f = new IntentFilter(ACTION_PERM);
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
        else c.registerReceiver(r, f);
        Intent in = new Intent(ACTION_PERM).setPackage(c.getPackageName());
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, in, Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        um.requestPermission(d, pi);
    }

    // ------------------------------------------------------------------ kunci

    private static KeyPair key(Context c) throws Exception {
        File fp = new File(c.getFilesDir(), "usb_adb_priv"), fb = new File(c.getFilesDir(), "usb_adb_pub");
        KeyFactory kf = KeyFactory.getInstance("RSA");
        if (fp.exists() && fb.exists()) {
            try {
                return new KeyPair(kf.generatePublic(new X509EncodedKeySpec(read(fb))), kf.generatePrivate(new PKCS8EncodedKeySpec(read(fp))));
            } catch (Exception ignored) {
            }
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair kp = g.generateKeyPair();
        write(fp, kp.getPrivate().getEncoded());
        write(fb, kp.getPublic().getEncoded());
        return kp;
    }

    private static byte[] read(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        try {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n < 0) break;
                off += n;
            }
            return b;
        } finally {
            in.close();
        }
    }

    private static void write(File f, byte[] b) throws IOException {
        FileOutputStream o = new FileOutputStream(f);
        try {
            o.write(b);
        } finally {
            o.close();
        }
    }

    private static void putLE(ByteBuffer bb, BigInteger v) {
        byte[] be = v.toByteArray();
        byte[] le = new byte[256];
        for (int i = 0; i < 256; i++) {
            int src = be.length - 1 - i;
            le[i] = src >= 0 ? be[src] : 0;
        }
        bb.put(le);
    }

    /** Format kunci publik Android (RSAPublicKey 2048-bit) dalam base64, diakhiri nama dan NUL. */
    private static byte[] androidPub(RSAPublicKey k) {
        BigInteger n = k.getModulus();
        BigInteger r32 = BigInteger.ONE.shiftLeft(32);
        long n0inv = r32.subtract(n.mod(r32).modInverse(r32)).longValue() & 0xffffffffL;
        BigInteger rr = BigInteger.ONE.shiftLeft(4096).mod(n);
        ByteBuffer bb = ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(64).putInt((int) n0inv);
        putLE(bb, n);
        putLE(bb, rr);
        bb.putInt(k.getPublicExponent().intValue());
        String s = Base64.encodeToString(bb.array(), Base64.NO_WRAP) + " xzrex@android\u0000";
        return s.getBytes();
    }

    // ------------------------------------------------------------------ koneksi

    static final class Msg {
        int cmd, a0, a1;
        byte[] data = new byte[0];
    }

    static final class Conn implements Closeable {
        private final UsbDeviceConnection con;
        private final UsbInterface itf;
        private final UsbEndpoint in, out;
        int maxData = 4096;
        String banner = "";
        private int nextId = 1;

        Conn(UsbDeviceConnection con, UsbInterface itf, UsbEndpoint in, UsbEndpoint out) {
            this.con = con;
            this.itf = itf;
            this.in = in;
            this.out = out;
        }

        private static int sum(byte[] d) {
            int s = 0;
            if (d != null) for (byte b : d) s += b & 0xFF;
            return s;
        }

        private void writeRaw(byte[] b) throws IOException {
            int off = 0;
            while (off < b.length) {
                int r = con.bulkTransfer(out, b, off, Math.min(b.length - off, 16384), 5000);
                if (r <= 0) throw new IOException("Gagal menulis ke USB");
                off += r;
            }
        }

        void send(int cmd, int a0, int a1, byte[] data) throws IOException {
            int len = data == null ? 0 : data.length;
            byte[] h = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                    .putInt(cmd).putInt(a0).putInt(a1).putInt(len).putInt(sum(data)).putInt(cmd ^ 0xFFFFFFFF).array();
            writeRaw(h);
            if (len > 0) writeRaw(data);
        }

        /** null bila tidak ada data sampai timeout. */
        private byte[] readN(int n, int timeout, boolean nullOnEmpty) throws IOException {
            byte[] b = new byte[n];
            int off = 0, zero = 0;
            while (off < n) {
                int r = con.bulkTransfer(in, b, off, Math.min(n - off, 16384), timeout);
                if (r < 0) {
                    if (off == 0 && nullOnEmpty) return null;
                    throw new IOException("USB tidak merespons");
                }
                if (r == 0 && ++zero > 8) throw new IOException("USB tidak merespons");
                off += r;
            }
            return b;
        }

        Msg recv(int timeout) throws IOException {
            byte[] h = readN(24, timeout, true);
            if (h == null) return null;
            ByteBuffer bb = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
            Msg m = new Msg();
            m.cmd = bb.getInt();
            m.a0 = bb.getInt();
            m.a1 = bb.getInt();
            int len = bb.getInt();
            bb.getInt();
            int magic = bb.getInt();
            if (magic != (m.cmd ^ 0xFFFFFFFF) || len < 0 || len > 1 << 20) throw new IOException("Paket ADB tidak valid");
            if (len > 0) m.data = readN(len, 5000, false);
            return m;
        }

        void handshake(Context c) throws Exception {
            KeyPair kp = key(c);
            send(A_CNXN, 0x01000000, 4096, "host::\u0000".getBytes());
            boolean signed = false, pubSent = false;
            for (int i = 0; i < 6; i++) {
                Msg m = recv(pubSent ? 30000 : 6000);
                if (m == null) throw new IOException(pubSent ? "Izin USB debugging di Target tidak dijawab" : "Target tidak merespons");
                if (m.cmd == A_CNXN) {
                    maxData = Math.max(4096, Math.min(m.a1, 65536));
                    banner = new String(m.data).trim();
                    return;
                }
                if (m.cmd == A_AUTH && m.a0 == 1) {
                    if (!signed) {
                        Signature s = Signature.getInstance("NONEwithRSA");
                        s.initSign((PrivateKey) kp.getPrivate());
                        s.update(SHA1_INFO);
                        s.update(m.data);
                        send(A_AUTH, 2, 0, s.sign());
                        signed = true;
                    } else {
                        send(A_AUTH, 3, 0, androidPub((RSAPublicKey) kp.getPublic()));
                        pubSent = true;
                    }
                } else {
                    throw new IOException("Balasan tak terduga dari Target");
                }
            }
            throw new IOException("Autentikasi ADB gagal");
        }

        /** Jalankan layanan ADB (mis. "shell:id" atau "tcpip:5555") dan kembalikan keluarannya. */
        String exec(String service, int timeoutMs) throws IOException {
            int local = nextId++;
            send(A_OPEN, local, 0, (service + "\u0000").getBytes());
            StringBuilder sb = new StringBuilder();
            long end = System.currentTimeMillis() + timeoutMs;
            while (true) {
                Msg m = recv(1000);
                if (m == null) {
                    if (System.currentTimeMillis() > end) throw new IOException("Waktu habis menunggu Target");
                    continue;
                }
                if (m.cmd == A_WRTE) {
                    sb.append(new String(m.data, "UTF-8"));
                    send(A_OKAY, local, m.a0, null);
                } else if (m.cmd == A_CLSE) {
                    send(A_CLSE, local, m.a0, null);
                    break;
                }
            }
            return sb.toString().trim();
        }

        @Override
        public void close() {
            try {
                con.releaseInterface(itf);
            } catch (RuntimeException ignored) {
            }
            con.close();
        }
    }

    /** Buka koneksi ADB ke perangkat. Blokir (bisa puluhan detik menunggu Target menyetujui): panggil di thread latar. */
    static Conn open(Context ctx, UsbDevice d) throws Exception {
        Context c = ctx.getApplicationContext();
        UsbManager um = (UsbManager) c.getSystemService(Context.USB_SERVICE);
        UsbInterface itf = adbInterface(d);
        if (um == null || itf == null) throw new IOException("Perangkat USB bukan ADB");
        UsbDeviceConnection con = um.openDevice(d);
        if (con == null) throw new IOException("Izin USB belum diberikan");
        if (!con.claimInterface(itf, true)) {
            con.close();
            throw new IOException("Antarmuka ADB sedang dipakai");
        }
        UsbEndpoint in = null, out = null;
        for (int i = 0; i < itf.getEndpointCount(); i++) {
            UsbEndpoint e = itf.getEndpoint(i);
            if (e.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
            if (e.getDirection() == UsbConstants.USB_DIR_IN) in = e;
            else out = e;
        }
        if (in == null || out == null) {
            con.close();
            throw new IOException("Endpoint ADB tidak ditemukan");
        }
        Conn k = new Conn(con, itf, in, out);
        try {
            k.handshake(c);
        } catch (Exception e) {
            k.close();
            throw e;
        }
        return k;
    }
}
