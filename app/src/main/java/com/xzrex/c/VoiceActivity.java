package com.xzrex.c;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Jendela Voice Changer yang dibuka dari Floating Panel. Khusus Pro ke atas. */
public class VoiceActivity extends Activity {
    private Button record;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Plans.rank(this) < 1 || !VoiceChanger.available()) {
            finish();
            return;
        }
        final SharedPreferences sp = getSharedPreferences("xzrex_cfg", MODE_PRIVATE);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Voice Changer");
        title.setTextSize(20);
        box.addView(title);

        record = new Button(this);
        record.setText(VoiceChanger.recording() ? "Stop" : "Rekam");
        record.setOnClickListener(v -> toggle());
        box.addView(record);

        Button play = new Button(this);
        play.setText("Putar");
        play.setOnClickListener(v -> VoiceChanger.play(sp.getInt("voice_fx", 0),
                sp.getInt("voice_amount", 50) / 100f));
        box.addView(play);

        SeekBar amount = new SeekBar(this);
        amount.setMax(100);
        amount.setProgress(sp.getInt("voice_amount", 50));
        amount.setContentDescription("Kekuatan efek");
        amount.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int value, boolean user) {
                if (user) sp.edit().putInt("voice_amount", value).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        box.addView(amount);

        RadioGroup group = new RadioGroup(this);
        for (int i = 0; i < VoiceChanger.NAMES.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setId(i + 1);
            r.setText(VoiceChanger.NAMES[i]);
            group.addView(r);
        }
        group.check(sp.getInt("voice_fx", 0) + 1);
        group.setOnCheckedChangeListener((g, id) -> sp.edit().putInt("voice_fx", id - 1).apply());
        box.addView(group);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void toggle() {
        if (VoiceChanger.recording()) {
            VoiceChanger.stopRecording();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 71);
            return;
        }
        VoiceChanger.record(() -> record.setText("Rekam"));
        if (VoiceChanger.recording()) record.setText("Stop");
    }

    @Override
    protected void onStop() {
        VoiceChanger.stopRecording();
        super.onStop();
    }
}
