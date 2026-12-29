package com.xzrex.c;

final class Game {
    final String name;
    final String pkg;
    final int color;
    long minutes;
    long last;

    Game(String name, String pkg, int color) {
        this.name = name;
        this.pkg = pkg;
        this.color = color;
    }

    static String fmt(long m) {
        if (m < 60) return m + "m";
        return m % 60 == 0 ? (m / 60) + "j" : (m / 60) + "j " + (m % 60) + "m";
    }

    /** Waktu main untuk tampilan: "Belum main" bila 0 menit. */
    String timeLabel() {
        return minutes <= 0 ? "Belum main" : fmt(minutes);
    }

    String time() {
        return fmt(minutes);
    }
}
