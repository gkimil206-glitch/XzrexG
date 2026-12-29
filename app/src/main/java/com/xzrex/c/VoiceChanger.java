package com.xzrex.c;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

/** Rekam suara (maks 10 detik) lalu putar dengan efek dari libxzvoice.so. */
final class VoiceChanger {
    private static final int RATE = 44100;
    private static final int MAX = RATE * 10;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final boolean NATIVE_OK;

    static {
        boolean ok = true;
        try {
            System.loadLibrary("xzvoice");
        } catch (UnsatisfiedLinkError e) {
            ok = false;
        }
        NATIVE_OK = ok;
    }

    private static volatile boolean recording;
    private static boolean playing;
    private static short[] clip = new short[0];

    private VoiceChanger() {
    }

    private static native void process(short[] pcm, int count, int rate, int effect, float amount);

    static final String[] NAMES = {"Normal", "Anak Cewek", "Lembut", "Radio", "Robot", "Berat", "Monster",
            "Tupai", "Gema", "Alien", "Anak Cowok", "Cewek", "Cowok"};

    static boolean available() {
        return NATIVE_OK;
    }

    static boolean recording() {
        return recording;
    }

    static boolean hasClip() {
        return clip.length > 0;
    }

    static void stopRecording() {
        recording = false;
    }

    /** Panggil setelah izin RECORD_AUDIO diberikan. done dijalankan di main thread. */
    static void record(final Runnable done) {
        if (recording || playing) return;
        recording = true;
        new Thread(() -> {
            short[] data = new short[MAX];
            int size = 0;
            AudioRecord rec = null;
            try {
                int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                rec = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192));
                rec.startRecording();
                while (recording && size < MAX) {
                    int n = rec.read(data, size, Math.min(2048, MAX - size));
                    if (n <= 0) break;
                    size += n;
                }
            } catch (SecurityException | IllegalArgumentException | IllegalStateException ignored) {
            } finally {
                if (rec != null) rec.release();
            }
            final short[] out = java.util.Arrays.copyOf(data, size);
            MAIN.post(() -> {
                clip = out;
                recording = false;
                done.run();
            });
        }, "xz-voice-rec").start();
    }

    static void play(final int effect, final float amount) {
        if (!NATIVE_OK || recording || playing || clip.length == 0) return;
        playing = true;
        final short[] pcm = clip.clone();
        new Thread(() -> {
            AudioTrack track = null;
            try {
                process(pcm, pcm.length, RATE, effect, amount);
                track = new AudioTrack(
                        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build(),
                        new AudioFormat.Builder().setSampleRate(RATE)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                        pcm.length * 2, AudioTrack.MODE_STATIC, 0);
                track.write(pcm, 0, pcm.length);
                track.play();
                Thread.sleep(pcm.length * 1000L / RATE + 200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ignored) {
            } finally {
                if (track != null) track.release();
                MAIN.post(() -> playing = false);
            }
        }, "xz-voice-play").start();
    }
}
