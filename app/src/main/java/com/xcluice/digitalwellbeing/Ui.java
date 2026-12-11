package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** View helpers and the animated bottom sheet used by the study screens. */
final class Ui {
    final Context c;
    final Themes.T th;
    private final float d;

    Ui(Context c, Themes.T th) {
        this.c = c;
        this.th = th;
        d = c.getResources().getDisplayMetrics().density;
    }

    int dp(float v) { return (int) (v * d + 0.5f); }

    TextView text(String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    TextView title(String s, float sp) {
        TextView t = text(s, sp, th.text);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        return t;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    LinearLayout card() {
        LinearLayout l = column();
        l.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable g = round(th.sheet, 22);
        g.setStroke(dp(1), th.div);
        l.setBackground(g);
        return l;
    }

    /** A pill button: filled when primary, outlined otherwise. */
    TextView pill(String s, boolean primary, final Runnable r) {
        TextView t = text(s, 15, primary ? th.bg : th.text);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(15), dp(12), dp(15));
        GradientDrawable g = round(primary ? th.text : th.sheet, 28);
        if (!primary) g.setStroke(dp(1), th.grid);
        t.setBackground(g);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        });
        Fx.press(t);
        return t;
    }

    LinearLayout.LayoutParams margin(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topDp);
        return p;
    }

    /** Equal-width row of views. */
    LinearLayout row(View... views) {
        LinearLayout l = new LinearLayout(c);
        for (int i = 0; i < views.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) p.leftMargin = dp(8);
            l.addView(views[i], p);
        }
        return l;
    }

    /** A sheet that slides up from the bottom, its contents rising in one by one. */
    Dialog sheet(String heading, View... content) {
        final Dialog dg = new Dialog((Activity) c);
        dg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = column();
        box.setPadding(dp(22), dp(12), dp(22), dp(22));
        GradientDrawable g = new GradientDrawable();
        g.setColor(th.sheet);
        float r = dp(30);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(g);
        View grip = new View(c);
        grip.setBackground(round(th.grid, 3));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(40), dp(5));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(grip, gp);
        box.addView(title(heading, 22), margin(16));
        for (int i = 0; i < content.length; i++) {
            LinearLayout.LayoutParams cp = margin(14);
            if (content[i].getLayoutParams() != null) cp.height = content[i].getLayoutParams().height;
            box.addView(content[i], cp);
            Fx.rise(content[i], dp(26), 80 + i * 50L, 320);
        }
        ScrollView sv = new ScrollView(c);
        sv.addView(box);
        dg.setContentView(sv);
        Window w = dg.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setLayout(-1, -2);
        w.setGravity(Gravity.BOTTOM);
        w.getAttributes().windowAnimations = android.R.style.Animation_InputMethod;
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dg.show();
        return dg;
    }
}
