package com.xzrex.c;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.res.Resources;

/** Activity dasar: bila tema bukan merah, resource drawable merah diwarnai ulang. */
public class XzActivity extends Activity {
    private Resources wrapped;
    private Configuration lastCfg;

    @Override
    public Resources getResources() {
        Resources base = super.getResources();
        if (base == null || !XzTheme.active()) return base;
        Configuration cfg = base.getConfiguration();
        if (wrapped == null || lastCfg == null || lastCfg.diff(cfg) != 0) {
            wrapped = new XzTheme.ThemedResources(base);
            lastCfg = new Configuration(cfg);
        }
        return wrapped;
    }
}
