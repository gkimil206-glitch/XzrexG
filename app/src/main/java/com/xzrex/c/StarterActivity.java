package com.xzrex.c;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Layar keluaran Start (gaya starter Shizuku): menampilkan log langsung, bisa disalin dan diulang. */
public class StarterActivity extends XzActivity implements Starter.Listener {
    private static final int BG = 0xFF121317, RED = XzTheme.c(0xFFDC2626);
    private static final int REQ_NOTIF = 9102;

    private TextView out, status;
    private ScrollView sv;

    /** begin = true: mulai alur Start baru begitu layar terbuka. */
    static void open(Activity a, boolean begin) {
        a.startActivity(new Intent(a, StarterActivity.class).putExtra("begin", begin));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Sh.ctx = getApplicationContext();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        build();
        if (b == null && getIntent().getBooleanExtra("begin", false)) {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
                    && !Sh.adbPaired()) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
            } else {
                Starter.begin(this);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_NOTIF) Starter.begin(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        out.setText(Starter.attach(this, this));
        onState(Starter.state());
        scrollDown();
    }

    @Override
    protected void onStop() {
        Starter.detach(this);
        super.onStop();
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(16), Ui.dp(10));
        ImageView close = new ImageView(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(0xFFE6E6E6);
        close.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        close.setOnClickListener(v -> finish());
        top.addView(close, Ui.lp(Ui.dp(48), Ui.dp(48)));
        top.addView(Ui.text(this, "Starter", 22, 0xFFE6E6E6, false), Ui.lpm(0, Ui.WRAP, 1, 12, 0, 0, 0));
        status = Ui.text(this, "", 14, 0xFF9AA0A6, true);
        top.addView(status);
        root.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));

        sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        out = new TextView(this);
        out.setTypeface(Typeface.MONOSPACE);
        out.setTextSize(13.5f);
        out.setTextColor(0xFFE6E6E6);
        out.setTextIsSelectable(true);
        out.setPadding(Ui.dp(20), Ui.dp(12), Ui.dp(20), Ui.dp(20));
        sv.addView(out, new android.view.ViewGroup.LayoutParams(Ui.MATCH, Ui.WRAP));
        root.addView(sv, Ui.lp(Ui.MATCH, 0, 1));

        LinearLayout row = new LinearLayout(this);
        row.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(14));
        row.addView(btn("Salin", false, v -> copy()), Ui.lpm(0, Ui.dp(52), 1, 0, 0, 8, 0));
        row.addView(btn("Berhenti", false, v -> Starter.stop()), Ui.lpm(0, Ui.dp(52), 1, 0, 0, 8, 0));
        row.addView(btn("Ulangi", true, v -> {
            if (Starter.state() != Starter.RUNNING) out.setText("");
            Starter.begin(this);
        }), Ui.lp(0, Ui.dp(52), 1));
        root.addView(row, Ui.lp(Ui.MATCH, Ui.WRAP));
        setContentView(root);
    }

    private TextView btn(String s, boolean primary, View.OnClickListener l) {
        TextView t = Ui.text(this, s, 16, primary ? XzTheme.c(0xFF2A0705) : 0xFFE6E6E6, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(26));
        if (primary) g.setColor(RED);
        else {
            g.setColor(0x00000000);
            g.setStroke(Ui.dp(1.5f), 0xFF3A3F47);
        }
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private void copy() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("starter", out.getText()));
        status.setText("Disalin");
        status.setTextColor(0xFF9AA0A6);
    }

    private void scrollDown() {
        sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
    }

    @Override
    public void onLine(String chunk) {
        out.append(chunk);
        scrollDown();
    }

    @Override
    public void onState(int s) {
        switch (s) {
            case Starter.RUNNING:
                status.setText("Berjalan...");
                status.setTextColor(0xFFFFB020);
                break;
            case Starter.OK:
                status.setText("Selesai");
                status.setTextColor(0xFF4CD964);
                break;
            case Starter.FAIL:
                status.setText("Gagal");
                status.setTextColor(XzTheme.c(0xFFFF5A4D));
                break;
            default:
                status.setText("");
        }
    }
}
