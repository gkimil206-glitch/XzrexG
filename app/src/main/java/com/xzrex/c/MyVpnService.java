package com.xzrex.c;

import android.content.Intent;
import android.net.VpnService;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;

/**
 * VPN lokal khusus DNS (dasar dari MyVpnService SenseiX).
 * Hanya mengarahkan resolusi DNS ke server yang dipilih; lalu lintas data tetap lewat jalur utama.
 */
public class MyVpnService extends VpnService {

    private ParcelFileDescriptor vpn;
    private static String dns1 = "185.228.168.9";
    private static String dns2 = "185.228.169.9";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            if ("STOP".equals(intent.getAction())) {
                stopVpn();
                return START_NOT_STICKY;
            }
            String a = intent.getStringExtra("dns1");
            String b = intent.getStringExtra("dns2");
            if (a != null && !a.isEmpty()) dns1 = a;
            if (b != null && !b.isEmpty()) dns2 = b;
        }
        startVpn();
        return START_STICKY;
    }

    private void startVpn() {
        try {
            if (vpn != null) {
                vpn.close();
                vpn = null;
            }
            Builder builder = new Builder();
            builder.setSession("Xzrex DNS")
                   .addAddress("10.0.0.2", 24)
                   .addDnsServer(dns1)
                   .addDnsServer(dns2);
            // Rute kosong: VPN aktif, DNS memakai server di atas, lalu lintas lain tetap lewat jalur utama
            builder.addRoute("10.0.0.0", 32);
            try {
                builder.addDisallowedApplication(getPackageName());
            } catch (Exception ignored) {}
            vpn = builder.establish();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void stopVpn() {
        try {
            if (vpn != null) {
                vpn.close();
                vpn = null;
            }
        } catch (Exception ignored) {}
        stopSelf();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            if (vpn != null) {
                vpn.close();
                vpn = null;
            }
        } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return super.onBind(intent);
    }
}
