package com.xzrex.c;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Halaman Profile: kartu pengguna (ID, plan aktif, masa berlaku) dan kartu paket Ultra / Max / Pro.
 * Plan dibaca dari Firebase (users/{androidId}/plan dan users/{androidId}/until), disimpan di SharedPreferences "fb".
 * Isi paket (harga, fitur) diedit di PLANS di bawah.
 */
final class ProfilePage {

    /** {kunci plan, nama, harga, periode id, periode en, label "terbaik" (kosong = tidak ada)}. */
    private static final String[][] PLANS = {
            {"ULTRA", "Xzrex Ultra", "230.000 IDR", "1 tahun", "1 year", "1"},
            {"MAX", "Xzrex Max", "42.000 IDR", "1 bulan", "1 month", ""},
            {"PRO", "Xzrex Pro", "17.000 IDR", "15 hari", "15 days", ""},
    };

    /** Fitur tiap paket: {id, en}. Urutan sama dengan PLANS. */
    private static final String[][][] FEATURES = {
            {
                    {"Semua fitur Ultra terbuka", "All Ultra features unlocked"},
                    {"Macro sampai 10 tombol + multi-touch", "Macro up to 10 buttons + multi-touch"},
                    {"Sensitivity sampai 5.0 dan interval 1 ms", "Sensitivity up to 5.0 and 1 ms interval"},
                    {"Pengalaman bebas iklan", "Ad-free experience"},
                    {"Update dan dukungan prioritas", "Priority updates and support"},
            },
            {
                    {"Semua fitur Max terbuka", "All Max features unlocked"},
                    {"Termasuk semua fitur Pro, termasuk tema warna", "Includes all Pro features, including color themes"},
                    {"Macro 6 tombol + multi-touch", "Macro 6 buttons + multi-touch"},
                    {"Sensitivity sampai 5.0 dan interval 1 ms", "Sensitivity up to 5.0 and 1 ms interval"},
                    {"Pengalaman bebas iklan", "Ad-free experience"},
            },
            {
                    {"Sensitivity 3.1 terbuka", "Sensitivity 3.1 unlocked"},
                    {"Macro 4 tombol, interval 10 ms", "Macro 4 buttons, 10 ms interval"},
                    {"Pengalaman bebas iklan", "Ad-free experience"},
                    {"Buka tema warna di Settings, seluruh warna UI ikut berubah", "Unlock color themes in Settings, the whole UI recolors"},
            },
    };

    private static WeakReference<Activity> act;
    private static WeakReference<LinearLayout> root;

    private ProfilePage() {
    }

    static ScrollView build(Activity a) {
        ScrollView sv = PageHeader.page(a, "Profile");
        LinearLayout r = (LinearLayout) sv.getChildAt(0);
        act = new WeakReference<>(a);
        root = new WeakReference<>(r);
        render(a, r);
        return sv;
    }

    /** Gambar ulang setelah data plan dari server berubah. */
    static void refresh() {
        Activity a = act == null ? null : act.get();
        LinearLayout r = root == null ? null : root.get();
        if (a != null && r != null && !a.isFinishing()) render(a, r);
    }

    // ------------------------------------------------------------------ util

    private static boolean ind(Context c) {
        return "id".equals(c.getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "id"));
    }

    private static String t(Context c, String en, String id) {
        return ind(c) ? id : en;
    }

    private static int dark(int col, float f) {
        int r = Math.round(((col >> 16) & 0xFF) * f), g = Math.round(((col >> 8) & 0xFF) * f), b = Math.round((col & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static GradientDrawable round(int fill, float r, int stroke, float sw) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(Px.dp(r));
        if (sw > 0) g.setStroke(Math.max(1, Px.dp(sw)), stroke);
        return g;
    }

    private static String planName(String key) {
        for (String[] p : PLANS) if (p[0].equals(key)) return p[1];
        return "FREE".equals(key) ? "Free" : "Xzrex " + key.charAt(0) + key.substring(1).toLowerCase(Locale.ROOT);
    }

    private static String date(Context c, long ms) {
        return new SimpleDateFormat("dd MMM yyyy", ind(c) ? new Locale("id", "ID") : Locale.ENGLISH).format(new Date(ms));
    }

    // ------------------------------------------------------------------ tampilan

    private static void render(final Activity a, LinearLayout r) {
        r.removeAllViews();
        final int acc = PageHeader.accent(a) | 0xFF000000;
        final String plan = Fb.plan(a);
        r.addView(userCard(a, acc, plan), Px.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 4, 0, 14));
        for (int i = 0; i < PLANS.length; i++) {
            r.addView(planCard(a, acc, plan, i), Px.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 14));
        }
        TextView note = Px.text(a, t(a, "Refunds cannot be issued after a premium purchase",
                "Refund tidak dapat diberikan setelah pembelian premium"), 12, Ui.MUT, false);
        note.setGravity(Gravity.CENTER);
        r.addView(note, Px.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 6, 0, 0));
    }

    private static View userCard(final Activity a, int acc, String plan) {
        LinearLayout card = new LinearLayout(a);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(round(Ui.CARD, 26, 0, 0));
        card.setPadding(Px.dp(14), Px.dp(14), Px.dp(14), Px.dp(14));

        ImageView av = new ImageView(a);
        av.setImageResource(R.drawable.profile);
        av.setColorFilter(0xFFD8D0C8);
        av.setPadding(Px.dp(14), Px.dp(14), Px.dp(14), Px.dp(14));
        av.setBackground(round(0xFF2E2B2A, 18, 0, 0));
        card.addView(av, Ui.lp(Px.dp(64), Px.dp(64)));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tag = Px.text(a, "FREE".equals(plan) ? "Xzrex Free" : planName(plan), 12, acc, true);
        tag.setPadding(Px.dp(12), Px.dp(4), Px.dp(12), Px.dp(4));
        tag.setBackground(round(dark(acc, 0.4f), 14, 0, 0));
        col.addView(tag, Ui.lp(Ui.WRAP, Ui.WRAP));
        final String id = Fb.shortId(a);
        TextView name = Px.text(a, "user-" + id, 21, acc, true);
        col.addView(name, Px.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 8, 0, 0));
        long until = Fb.until(a);
        String sub;
        if (plan.equals("FREE")) {
            sub = until > 0 && until < System.currentTimeMillis()
                    ? t(a, "VIP expired " + date(a, until), "VIP berakhir " + date(a, until))
                    : t(a, "Upgrade to premium to unlock more features.", "Upgrade ke premium untuk membuka lebih banyak fitur.");
        } else {
            sub = until > 0 ? t(a, "VIP active until " + date(a, until), "VIP aktif sampai " + date(a, until))
                    : t(a, "VIP active", "VIP aktif");
        }
        col.addView(Px.text(a, sub, 13, Ui.MUT, false), Px.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 5, 0, 0));
        card.addView(col, Px.lpm(0, Ui.WRAP, 1, 14, 0, 8, 0));

        ImageView copy = new ImageView(a);
        copy.setImageResource(R.drawable.ic_s_copy);
        copy.setColorFilter(0xFFE6DADA);
        copy.setPadding(Px.dp(10), Px.dp(10), Px.dp(10), Px.dp(10));
        copy.setOnClickListener(v -> {
            copyId(a, id);
            Notice.show(a, t(a, "Copied", "Disalin"), 1500);
        });
        card.addView(copy, Ui.lp(Px.dp(44), Px.dp(44)));
        return card;
    }

    private static View planCard(final Activity a, int acc, String current, int idx) {
        final String[] p = PLANS[idx];
        boolean best = !p[5].isEmpty();
        boolean active = p[0].equals(current);
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(best ? round(0xFF262321, 28, (acc & 0xFFFFFF) | 0xAA000000, 2) : round(Ui.CARD, 28, 0, 0));
        c.setPadding(Px.dp(20), Px.dp(18), Px.dp(20), Px.dp(20));

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Px.text(a, p[1], 24, 0xFFFFFFFF, true), Ui.lp(0, Ui.WRAP, 1));
        if (best) {
            LinearLayout chip = new LinearLayout(a);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(Px.dp(12), Px.dp(6), Px.dp(14), Px.dp(6));
            chip.setBackground(round(dark(acc, 0.45f), 16, 0, 0));
            ImageView sp = new ImageView(a);
            sp.setImageResource(R.drawable.ic_s_sparkle);
            sp.setColorFilter(0xFFFFFFFF);
            chip.addView(sp, Ui.lp(Px.dp(16), Px.dp(16)));
            chip.addView(Px.text(a, t(a, "Best Value", "Paling Hemat"), 13, 0xFFFFFFFF, true), Px.lpm(Ui.WRAP, Ui.WRAP, 0, 6, 0, 0, 0));
            head.addView(chip, Ui.lp(Ui.WRAP, Ui.WRAP));
        }
        c.addView(head, Ui.lp(Ui.MATCH, Ui.WRAP));

        LinearLayout price = new LinearLayout(a);
        price.setGravity(Gravity.BOTTOM);
        price.addView(Px.text(a, p[2], 21, 0xFFE6DADA, true));
        price.addView(Px.text(a, " / " + (ind(a) ? p[3] : p[4]), 14, Ui.MUT, false), Px.lpm(Ui.WRAP, Ui.WRAP, 0, 2, 0, 0, 1));
        c.addView(price, Px.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 8, 0, 14));

        for (String[] f : FEATURES[idx]) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(a);
            dot.setBackground(round(0xFF8D867F, 4, 0, 0));
            row.addView(dot, Px.lpm(Px.dp(8), Px.dp(8), 0, 0, 0, 14, 0));
            row.addView(Px.text(a, ind(a) ? f[0] : f[1], 14.5f, 0xFFD8D0C8, false), Ui.lp(0, Ui.WRAP, 1));
            c.addView(row, Px.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 0, 10));
        }

        String label = active ? t(a, "Active Plan", "Plan Aktif") : t(a, "Get " + p[1], "Dapatkan " + p[1]);
        TextView btn = Px.text(a, label, 16, active ? 0xFF6E6762 : dark(acc, 0.18f), true);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(round(active ? XzTheme.c(0xFF2A2624) : acc, 28, 0, 0));
        if (!active) btn.setOnClickListener(v -> onGet(a, p));
        c.addView(btn, Px.lpm(Ui.MATCH, Px.dp(56), 0, 0, 10, 0, 0));
        return c;
    }

    // ------------------------------------------------------------------ aksi

    private static void copyId(Context c, String id) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Xzrex ID", id));
    }

    private static void onGet(final Activity a, String[] p) {
        final String id = Fb.shortId(a);
        final int acc = PageHeader.accent(a) | 0xFF000000;
        final String url = Fb.contactUrl(a);
        final android.app.Dialog d = new android.app.Dialog(a);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(0xFF181614, 30, 0, 0));
        box.setPadding(Sx.dp(22), Sx.dp(22), Sx.dp(22), Sx.dp(18));

        LinearLayout top = new LinearLayout(a);
        ImageView av = new ImageView(a);
        av.setImageResource(R.drawable.profile);
        av.setColorFilter(0xFFFFFFFF);
        av.setPadding(Sx.dp(14), Sx.dp(14), Sx.dp(14), Sx.dp(14));
        av.setBackground(round(dark(acc, 0.55f), 28, 0, 0));
        top.addView(av, Ui.lp(Sx.dp(56), Sx.dp(56)));
        LinearLayout tx = new LinearLayout(a);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(Sx.text(a, p[1], 22, 0xFFFFFFFF, true));
        tx.addView(Sx.text(a, t(a, "Copy your User ID and chat admin via WhatsApp to activate.",
                "Salin User ID kamu lalu chat admin lewat WhatsApp untuk mengaktifkan."), 15, 0xFFD8D0C8, false), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        top.addView(tx, Sx.lpm(0, Ui.WRAP, 1, 16, 0, 0, 0));
        box.addView(top);

        LinearLayout idBox = new LinearLayout(a);
        idBox.setGravity(Gravity.CENTER_VERTICAL);
        idBox.setBackground(round(0xFF211D1C, 22, 0, 0));
        idBox.setPadding(Sx.dp(18), Sx.dp(14), Sx.dp(10), Sx.dp(14));
        LinearLayout it = new LinearLayout(a);
        it.setOrientation(LinearLayout.VERTICAL);
        it.addView(Sx.text(a, t(a, "Your User ID", "User ID kamu"), 14, 0xFFD8D0C8, false));
        TextView idv = Sx.text(a, id, 24, acc, true);
                it.addView(idv, Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 4, 0, 0));
        idBox.addView(it, Ui.lp(0, Ui.WRAP, 1));
        ImageView cp = new ImageView(a);
        cp.setImageResource(R.drawable.ic_s_copy);
        cp.setColorFilter(0xFFE6DADA);
        cp.setPadding(Sx.dp(12), Sx.dp(12), Sx.dp(12), Sx.dp(12));
        cp.setOnClickListener(v -> {
            copyId(a, id);
            Notice.show(a, t(a, "Copied", "Disalin"), 1500);
        });
        idBox.addView(cp, Ui.lp(Sx.dp(52), Sx.dp(52)));
        box.addView(idBox, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 18, 0, 0));

        LinearLayout wa = new LinearLayout(a);
        wa.setGravity(Gravity.CENTER);
        wa.setBackground(round(0xFF25D366, 24, 0, 0));
        ImageView wi = new ImageView(a);
        wi.setImageResource(R.drawable.ic_whatsapp);
        wi.setColorFilter(0xFFFFFFFF);
        wa.addView(wi, Ui.lp(Sx.dp(22), Sx.dp(22)));
        wa.addView(Sx.text(a, "WhatsApp", 18, 0xFFFFFFFF, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        wa.setOnClickListener(v -> {
            copyId(a, id);
            try {
                a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (RuntimeException e) {
                Notice.show(a, t(a, "Cannot open WhatsApp", "Tidak bisa membuka WhatsApp"), 2500);
            }
        });
        box.addView(wa, Sx.lpm(Ui.MATCH, Sx.dp(56), 0, 0, 16, 0, 0));

        LinearLayout bar = new LinearLayout(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout rf = new LinearLayout(a);
        rf.setGravity(Gravity.CENTER);
        rf.setBackground(round(0xFF2E2927, 26, 0, 0));
        rf.setPadding(Sx.dp(20), 0, Sx.dp(22), 0);
        ImageView ri = new ImageView(a);
        ri.setImageResource(R.drawable.ic_s_refresh);
        ri.setColorFilter(0xFFE6DADA);
        rf.addView(ri, Ui.lp(Sx.dp(20), Sx.dp(20)));
        rf.addView(Sx.text(a, "Refresh Status", 16, 0xFFE6DADA, true), Sx.lpm(Ui.WRAP, Ui.WRAP, 0, 10, 0, 0, 0));
        rf.setOnClickListener(v -> Fb.sync(a, () -> {
            PageHeader.applyPlan(a);
            refresh();
            Notice.show(a, t(a, "Status refreshed", "Status diperbarui"), 1800);
        }));
        bar.addView(rf, Ui.lp(Ui.WRAP, Sx.dp(52)));
        bar.addView(new View(a), Ui.lp(0, 1, 1));
        TextView cancel = Sx.text(a, t(a, "Cancel", "Batal"), 17, acc, true);
        cancel.setPadding(Sx.dp(16), Sx.dp(12), Sx.dp(8), Sx.dp(12));
        cancel.setOnClickListener(v -> d.dismiss());
        bar.addView(cancel);
        box.addView(bar, Sx.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 14, 0, 0));

        d.setContentView(box);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.82f), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
        d.show();
    }
}
