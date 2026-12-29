package com.xzrex.c;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class StarterActivity extends Activity implements Starter.Listener {
    private TextView out, status;
    private ScrollView sv;

    private boolean ind() {
        return "id".equals(getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "en"));
    }

    private String t(String en, String id) {
        return ind() ? id : en;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF121212);
        root.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));

        // Top Bar
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView close = Ui.text(this, "✕", 20, 0xFFFFFFFF, true);
        close.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8));
        close.setOnClickListener(v -> finish());
        top.addView(close);

        TextView title = Ui.text(this, "Starter", 18, 0xFFFFFFFF, true);
        title.setPadding(Ui.dp(12), 0, 0, 0);
        top.addView(title, Ui.lp(0, Ui.WRAP, 1));

        status = Ui.text(this, t("Running...", "Berjalan..."), 14, 0xFFFFB020, true);
        top.addView(status);
        root.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));

        // Terminal Output
        sv = new ScrollView(this);
        out = Ui.text(this, "", 13, 0xFFE0E0E0, false);
        out.setLineSpacing(Ui.dp(2), 1.0f);
        sv.addView(out);
        root.addView(sv, Ui.lpm(Ui.MATCH, 0, 1, 0, Ui.dp(12), 0, Ui.dp(12)));

        // Bottom Action Buttons
        LinearLayout btnBar = new LinearLayout(this);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnCopy = makeBtn(t("Copy", "Salin"), 0xFF2A2A2A, 0xFFFFFFFF);
        btnCopy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Xzrex Starter Log", out.getText()));
        });
        btnBar.addView(btnCopy, Ui.lpm(0, Ui.WRAP, 1, 0, 0, Ui.dp(6), 0));

        TextView btnStop = makeBtn(t("Stop", "Berhenti"), 0xFF2A2A2A, 0xFFFF5A4D);
        btnStop.setOnClickListener(v -> Starter.stop());
        btnBar.addView(btnStop, Ui.lpm(0, Ui.WRAP, 1, Ui.dp(6), 0, Ui.dp(6), 0));

        TextView btnRetry = makeBtn(t("Retry", "Ulangi"), 0xFFE02E24, 0xFFFFFFFF);
        btnRetry.setOnClickListener(v -> {
            out.setText("");
            Starter.start(this, this);
        });
        btnBar.addView(btnRetry, Ui.lpm(0, Ui.WRAP, 1, Ui.dp(6), 0, 0, 0));

        root.addView(btnBar, Ui.lp(Ui.MATCH, Ui.WRAP));
        setContentView(root);

        Starter.start(this, this);
    }

    private TextView makeBtn(String text, int bg, int textColor) {
        TextView b = Ui.text(this, text, 14, textColor, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.pill(bg));
        b.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
        return b;
    }

    @Override
    public void onLine(String chunk) {
        runOnUiThread(() -> {
            out.append(chunk);
            sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
        });
    }

    @Override
    public void onState(int s) {
        runOnUiThread(() -> {
            switch (s) {
                case Starter.RUNNING:
                    status.setText(t("Running...", "Berjalan..."));
                    status.setTextColor(0xFFFFB020);
                    break;
                case Starter.OK:
                    status.setText(t("Success", "Selesai"));
                    status.setTextColor(0xFF4CD964);
                    break;
                case Starter.FAIL:
                    status.setText(t("Failed", "Gagal"));
                    status.setTextColor(0xFFFF5A4D);
                    break;
                default:
                    status.setText("");
            }
        });
    }
}
