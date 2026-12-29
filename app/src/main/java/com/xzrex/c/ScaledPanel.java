package com.xzrex.c;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Base for the XML panels. The layout is written at its design size (1 design unit = 1dp) and
 * is scaled uniformly to whatever width this view gets. Height always follows the design ratio.
 */
public abstract class ScaledPanel extends FrameLayout {
    protected final View root;
    protected final float dd;
    private final float dw;
    private final float dh;
    protected boolean preview;
    private boolean stretch;
    protected Events events;

    /** Receives taps on feature tiles and slider changes. */
    public interface Events {
        void onTile(int panel, int index, boolean on);

        void onSlider(int panel, int which, float value);

        void onPill(int panel, boolean info);

        void onHide(int panel);
    }

    public void setEvents(Events e) {
        events = e;
    }

    protected ScaledPanel(Context context, int layoutRes, float dw, float dh) {
        super(context);
        this.dw = dw;
        this.dh = dh;
        this.dd = context.getResources().getDisplayMetrics().density;
        root = LayoutInflater.from(context).inflate(layoutRes, this, false);
        addView(root);
        root.setPivotX(0f);
        root.setPivotY(0f);
    }

    /** Stretch: fill the exact width and height given, scaling x and y separately. */
    public void setStretch(boolean st) {
        stretch = st;
        requestLayout();
    }

    /** Preview mode: not interactive, touches pass to the parent (the picker card). */
    public void setPreview(boolean p) {
        preview = p;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int rw = Math.round(dw * dd);
        int rh = Math.round(dh * dd);
        int w = MeasureSpec.getSize(widthSpec);
        if (w <= 0) {
            w = rw;
        }
        int h = Math.round(w * dh / dw);
        if (stretch && MeasureSpec.getSize(heightSpec) > 0) {
            h = MeasureSpec.getSize(heightSpec);
        }
        root.measure(MeasureSpec.makeMeasureSpec(rw, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(rh, MeasureSpec.EXACTLY));
        float s = w / (float) rw;
        root.setScaleX(s);
        root.setScaleY(stretch ? h / (float) rh : s);
        setMeasuredDimension(w, h);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        return preview || super.onInterceptTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return !preview && super.onTouchEvent(e);
    }

    protected int idOf(String name) {
        return getResources().getIdentifier(name, "id", getContext().getPackageName());
    }

    protected <T extends View> T find(String name) {
        return root.findViewById(idOf(name));
    }

    protected static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((a >> 16) & 255) * (1f - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1f - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1f - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** Linear up/down meter (0..1..0), driven by the frame clock so it ignores animator scale. */
    protected final class Meter implements Runnable {
        private final long period;
        private final MeterListener listener;
        private final long start = SystemClock.uptimeMillis();
        private boolean running = true;

        Meter(long period, MeterListener listener) {
            this.period = period;
            this.listener = listener;
        }

        void stop() {
            running = false;
            removeCallbacks(this);
        }

        @Override
        public void run() {
            if (!running) {
                return;
            }
            float ph = ((SystemClock.uptimeMillis() - start) % (2 * period)) / (float) period;
            listener.onMeter(ph <= 1f ? ph : 2f - ph);
            postOnAnimation(this);
        }
    }

    protected Meter startMeter(long period, MeterListener l) {
        if (preview) {
            return null;
        }
        Meter m = new Meter(period, l);
        postOnAnimation(m);
        return m;
    }

    protected interface MeterListener {
        void onMeter(float t);
    }

    protected static void tint(View v, int color) {
        ((ImageView) v).setImageTintList(ColorStateList.valueOf(color));
    }
}
