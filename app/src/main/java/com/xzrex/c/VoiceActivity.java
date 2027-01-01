package com.xzrex.c;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Antarmuka Voice Changer bertema gelap konsisten Xzrex Game Space.
 */
public class VoiceActivity extends Activity {
    private TextView btnRecord, btnPlay;

    private boolean ind() {
        return "id".equals(getSharedPreferences("xzrex_cfg", Context.MODE_PRIVATE).getString("lang", "en"));
    }

    private String t(String en, String id) {
        return ind() ? id : en;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        final SharedPreferences sp = getSharedPreferences("xzrex_cfg", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF141110);
        root.setPadding(Ui.dp(20), Ui.dp(20), Ui.dp(20), Ui.dp(20));

        // Header Voice Changer
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView close = Ui.text(this, "✕", 18, 0xFFFF4A3D, true);
        close.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8));
        close.setOnClickListener(v -> finish());
        top.addView(close);

        TextView title = Ui.text(this, "Voice Changer", 18, 0xFFFFFFFF, true);
        title.setPadding(Ui.dp(12), 0, 0, 0);
        top.addView(title, Ui.lp(0, Ui.WRAP, 1));
        root.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));

        // Tombol Rekam & Putar
        LinearLayout btnBox = new LinearLayout(this);
        btnBox.setOrientation(LinearLayout.HORIZONTAL);

        btnRecord = makePillButton(VoiceChanger.recording() ? t("Stop", "Berhenti") : t("Record Voice", "Rekam Suara"), 0xFFFF201A);
        btnRecord.setOnClickListener(v -> toggleRecord());
        btnBox.addView(btnRecord, Ui.lpm(0, Ui.WRAP, 1, 0, 0, Ui.dp(8), 0));

        btnPlay = makePillButton(t("Play Test", "Putar Uji"), 0xFF2A2222);
        btnPlay.setOnClickListener(v -> {
            int fx = sp.getInt("voice_fx", 0);
            float amt = sp.getInt("voice_amount", 50) / 100.0f;
            VoiceChanger.play(fx, amt);
        });
        btnBox.addView(btnPlay, Ui.lpm(0, Ui.WRAP, 1, Ui.dp(8), 0, 0, 0));
        root.addView(btnBox, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, Ui.dp(16), 0, Ui.dp(16)));

        // Slider Kekuatan Efek
        TextView lblAmount = Ui.text(this, t("Effect Intensity", "Kekuatan Efek"), 13, 0xFFA09890, true);
        root.addView(lblAmount);

        SeekBar amount = new SeekBar(this);
        amount.setMax(100);
        amount.setProgress(sp.getInt("voice_amount", 50));
        amount.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int value, boolean user) {
                if (user) sp.edit().putInt("voice_amount", value).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(amount, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, Ui.dp(8), 0, Ui.dp(16)));

        // Daftar Pilihan Efek Suara
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        for (int i = 0; i < VoiceChanger.NAMES.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setId(i + 1);
            r.setText(VoiceChanger.NAMES[i]);
            r.setTextColor(0xFFE8E2D8);
            r.setPadding(Ui.dp(8), Ui.dp(10), Ui.dp(8), Ui.dp(10));
            group.addView(r);
        }
        group.check(sp.getInt("voice_fx", 0) + 1);
        group.setOnCheckedChangeListener((g, id) -> sp.edit().putInt("voice_fx", id - 1).apply());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(group);
        root.addView(scroll, Ui.lpm(Ui.MATCH, 0, 1, 0, 0, 0, 0));

        setContentView(root);
    }

    private TextView makePillButton(String text, int bg) {
        TextView tv = Ui.text(this, text, 14, 0xFFFFFFFF, true);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bg);
        gd.setCornerRadius(Ui.dp(16));
        tv.setBackground(gd);
        tv.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
        return tv;
    }

    private void toggleRecord() {
        if (VoiceChanger.recording()) {
            VoiceChanger.stopRecording();
            btnRecord.setText(t("Record Voice", "Rekam Suara"));
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 71);
            return;
        }
        VoiceChanger.record(() -> btnRecord.setText(t("Record Voice", "Rekam Suara")));
        if (VoiceChanger.recording()) btnRecord.setText(t("Stop", "Berhenti"));
    }

    @Override
    protected void onStop() {
        VoiceChanger.stopRecording();
        super.onStop();
    }
}
