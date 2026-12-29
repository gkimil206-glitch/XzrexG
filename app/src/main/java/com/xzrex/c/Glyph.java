package com.xzrex.c;

import android.content.Context;
import android.graphics.PorterDuff;
import android.widget.ImageView;

/** Ikon: Vector Drawable XML yang diwarnai lewat color filter (tanpa Canvas). */
final class Glyph extends ImageView {
    static final int ROCKET = 0, ROBOT = 1, BOLT = 2, PLUS = 3, CLOSE = 4, CHECK = 5, POWER = 6,
            CHEV2UP = 7, TRI = 8, GRID = 9, TUNE = 10, LEFT = 11, RIGHT = 12, LOGO = 13,
            HOME = 14, GAUGE = 15, BATT = 16, USER = 17, LOGO2 = 18, SEARCH = 19, GAMEPAD = 20,
            CLOCK = 21, ROCKET_FILL = 22, GRID_DOTS = 23, MINUS = 24, UP = 25, DOWN = 26, DOT = 27, RING = 28, HISTORY = 29;

    Glyph(Context c, int type, int color) {
        super(c);
        setScaleType(ScaleType.FIT_CENTER);
        setImageResource(res(type));
        setColor(color);
    }

    void setType(int type) {
        setImageResource(res(type));
    }

    void setColor(int c) {
        setColorFilter(c, PorterDuff.Mode.SRC_IN);
    }

    private static int res(int t) {
        switch (t) {
            case ROCKET: return R.drawable.ic_rocket;
            case ROBOT: return R.drawable.ic_robot;
            case BOLT: return R.drawable.ic_bolt;
            case PLUS: return R.drawable.ic_plus;
            case CLOSE: return R.drawable.ic_close;
            case CHECK: return R.drawable.ic_check;
            case POWER: return R.drawable.ic_power;
            case CHEV2UP: return R.drawable.ic_chev2up;
            case TRI: return R.drawable.ic_tri;
            case GRID: return R.drawable.ic_grid;
            case TUNE: return R.drawable.ic_tune;
            case LEFT: return R.drawable.ic_left;
            case RIGHT: return R.drawable.ic_right;
            case LOGO: return R.drawable.ic_logo;
            case HOME: return R.drawable.ic_home;
            case GAUGE: return R.drawable.ic_gauge;
            case BATT: return R.drawable.ic_batt;
            case USER: return R.drawable.ic_user;
            case LOGO2: return R.drawable.ic_logo2;
            case SEARCH: return R.drawable.ic_search;
            case GAMEPAD: return R.drawable.ic_gamepad;
            case CLOCK: return R.drawable.ic_clock;
            case ROCKET_FILL: return R.drawable.ic_rocket_fill;
            case MINUS: return R.drawable.ic_minus;
            case UP: return R.drawable.ic_up;
            case DOWN: return R.drawable.ic_down;
            case DOT: return R.drawable.ic_dot;
            case RING: return R.drawable.ic_ring;
            case HISTORY: return R.drawable.ic_history;
            default: return R.drawable.ic_grid_dots;
        }
    }
}
