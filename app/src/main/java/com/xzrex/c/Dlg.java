package com.xzrex.c;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;

/** Dialog konfirmasi bergaya SenseiX (layout: res/layout/dialog_confirm.xml). */
final class Dlg {
    private Dlg() {
    }

    static void show(Activity a, String title, String sub, String msg, String cancel, String ok, Runnable onOk) {
        if (a == null || a.isFinishing()) return;
        int acc = PageHeader.accent(a) | 0xFF000000;
        View root = a.getLayoutInflater().inflate(R.layout.dialog_confirm, null);
        ((TextView) root.findViewById(R.id.dlg_title)).setText(title);
        TextView st = (TextView) root.findViewById(R.id.dlg_sub);
        st.setText(sub);
        st.setTextColor(acc);
        ((TextView) root.findViewById(R.id.dlg_msg)).setText(msg);
        final Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        TextView c = (TextView) root.findViewById(R.id.dlg_cancel);
        c.setText(cancel);
        c.setTextColor(acc);
        c.setOnClickListener(v -> dialog.dismiss());
        TextView o = (TextView) root.findViewById(R.id.dlg_ok);
        o.setText(ok);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(acc);
        bg.setCornerRadius(Ui.dp(22));
        o.setBackground(bg);
        o.setOnClickListener(v -> {
            dialog.dismiss();
            if (onOk != null) onOk.run();
        });
        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout((int) (a.getResources().getDisplayMetrics().widthPixels * 0.88f), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
        }
        dialog.show();
    }
}
