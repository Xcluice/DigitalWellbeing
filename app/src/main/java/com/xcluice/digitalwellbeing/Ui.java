package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The look of the study screens: colours, text styles, cards, icons, the switch and the bottom sheet. */
final class Ui {
    static final int BG = 0xFF0B0B0C, CARD = 0xFF151517, RAISED = 0xFF1F1F23, LINE = 0xFF2A2A2E;
    static final int TEXT = 0xFFF4F2EE, MUTED = 0xFF8C8A86;

    final Context c;
    private final float d;

    Ui(Context c) {
        this.c = c;
        d = c.getResources().getDisplayMetrics().density;
    }

    static void window(Activity a, int bg) {
        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(bg));
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(bg);
        w.getDecorView().setSystemUiVisibility(0);
    }

    int dp(float v) { return (int) (v * d + 0.5f); }

    TextView text(String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    TextView light(String s, float sp) {
        TextView t = text(s, sp, TEXT);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Small spaced capitals used as section labels. */
    TextView label(String s) {
        TextView t = text(s, 11, MUTED);
        t.setAllCaps(true);
        t.setLetterSpacing(.14f);
        return t;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout line() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    GradientDrawable outline(int fill, int stroke, int radiusDp) {
        GradientDrawable g = round(fill, radiusDp);
        g.setStroke(dp(1), stroke);
        return g;
    }

    LinearLayout card() {
        LinearLayout l = column();
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        l.setBackground(round(CARD, 24));
        return l;
    }

    View tap(View v, final Runnable r) {
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) { r.run(); }
        });
        Fx.press(v);
        return v;
    }

    /** The main button: white when primary, outlined otherwise. */
    TextView button(String s, boolean primary, Runnable r) {
        TextView t = text(s, 15, primary ? BG : MUTED);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(17), dp(12), dp(17));
        t.setBackground(primary ? round(TEXT, 30) : outline(0, LINE, 30));
        tap(t, r);
        return t;
    }

    /** A rounded choice; call select to switch it between the white and dark looks. */
    TextView chip(String s, Runnable r) {
        TextView t = text(s, 14, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(13), 0, dp(13));
        t.setBackground(round(RAISED, 16));
        tap(t, r);
        return t;
    }

    void select(TextView chip, boolean on) {
        chip.setTextColor(on ? BG : TEXT);
        chip.setBackground(round(on ? TEXT : RAISED, 16));
    }

    LinearLayout.LayoutParams margin(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topDp);
        return p;
    }

    LinearLayout.LayoutParams weight(int leftDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.leftMargin = dp(leftDp);
        return p;
    }

    LinearLayout row(View... views) {
        LinearLayout l = new LinearLayout(c);
        for (int i = 0; i < views.length; i++) l.addView(views[i], weight(i > 0 ? 8 : 0));
        return l;
    }

    /** A sheet that slides up from the bottom, its contents rising in one by one. */
    Dialog sheet(String label, String heading, View... content) {
        final Dialog dg = new Dialog((Activity) c);
        dg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = column();
        box.setPadding(dp(22), dp(14), dp(22), dp(24));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        float r = dp(32);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(g);
        View grip = new View(c);
        grip.setBackground(round(0xFF3A3A40, 2));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(38), dp(4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(grip, gp);
        box.addView(label(label), margin(18));
        box.addView(light(heading, 23), margin(8));
        for (int i = 0; i < content.length; i++) {
            LinearLayout.LayoutParams cp = margin(16);
            if (content[i].getLayoutParams() != null) cp.height = content[i].getLayoutParams().height;
            box.addView(content[i], cp);
            Fx.rise(content[i], dp(26), 90 + i * 55L, 340);
        }
        ScrollView sv = new ScrollView(c);
        sv.addView(box);
        dg.setContentView(sv);
        Window w = dg.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setLayout(-1, -2);
        w.setGravity(Gravity.BOTTOM);
        w.setDimAmount(.75f);
        w.getAttributes().windowAnimations = android.R.style.Animation_InputMethod;
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dg.show();
        return dg;
    }

    static final int SETTINGS = 0, PLAY = 1, TODAY = 2, BARS = 3, CHECK = 4;

    /** Line icons drawn on a 20 unit grid. */
    static class Icon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int kind, color;
        private final float size;

        Icon(Context c, int kind, int color, int sizeDp) {
            super(c);
            this.kind = kind;
            this.color = color;
            size = sizeDp * c.getResources().getDisplayMetrics().density;
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onDraw(Canvas cv) {
            float u = size / 20f;
            cv.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            cv.scale(u, u);
            p.setColor(color);
            p.setStrokeWidth(1.7f);
            p.setStyle(Paint.Style.STROKE);
            if (kind == SETTINGS) {
                cv.drawLine(3, 6.5f, 17, 6.5f, p);
                cv.drawLine(3, 13.5f, 17, 13.5f, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(7.5f, 6.5f, 2.6f, p);
                cv.drawCircle(12.5f, 13.5f, 2.6f, p);
            } else if (kind == PLAY) {
                p.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(6, 4);
                path.lineTo(17, 10);
                path.lineTo(6, 16);
                path.close();
                cv.drawPath(path, p);
            } else if (kind == TODAY) {
                cv.drawCircle(10, 10, 7, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(10, 10, 2.2f, p);
            } else if (kind == BARS) {
                cv.drawLine(4, 16, 4, 11, p);
                cv.drawLine(10, 16, 10, 4, p);
                cv.drawLine(16, 16, 16, 8, p);
            } else {
                cv.drawLine(4.5f, 10.5f, 8.5f, 14, p);
                cv.drawLine(8.5f, 14, 15.5f, 6.5f, p);
            }
        }
    }

    /** On/off switch with a sliding knob. */
    static class Toggle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private boolean on;
        private float t;

        Toggle(Context c, boolean on) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            this.on = on;
            t = on ? 1 : 0;
        }

        boolean isOn() { return on; }

        void flip() {
            on = !on;
            ValueAnimator a = ValueAnimator.ofFloat(t, on ? 1f : 0f);
            a.setDuration(220);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension((int) (46 * d), (int) (27 * d));
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setColor(on ? StudyViews.SAGE : 0xFF34343A);
            cv.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFFFFFFF);
            cv.drawCircle(h / 2 + (w - h) * t, h / 2, h / 2 - 3 * d, p);
        }
    }
}
