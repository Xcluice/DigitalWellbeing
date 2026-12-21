package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared dark surface helpers used by the in-app UpdateActivity gate. */
final class Ui {
    static final int BG = 0xFF000000;
    static final int CARD = 0xFF0F1218;
    static final int CARD_TOP = 0xFF171B24;
    static final int RAISED = 0xFF1B202B;
    static final int LINE = 0xFF262C3A;
    static final int TEXT = 0xFFF4F6FB;
    static final int MUTED = 0xFF8A92A6;

    static final int BLUE = 0xFF8AB4F8;
    static final int IRIS = 0xFFC5D8F8;
    static final int CYAN = 0xFF7BC8D6;

    final Context c;
    private final float d;

    Ui(Context c) {
        this.c = c;
        d = c.getResources().getDisplayMetrics().density;
    }

    static void window(Activity a, int bg) {
        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(bg));
        w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(bg);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    int dp(float v) { return (int) (v * d + 0.5f); }

    int topPad(int extraDp) {
        int resId = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        int sb = resId > 0 ? c.getResources().getDimensionPixelSize(resId) : dp(24);
        return sb + dp(extraDp);
    }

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

    TextView label(String s) {
        TextView t = text(s, 11, MUTED);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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

    GradientDrawable cardBg(int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{CARD_TOP, CARD});
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), strokeColor);
        return g;
    }

    GradientDrawable primaryFill(int radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{BLUE, IRIS, CYAN});
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    LinearLayout glowCard(int rimAccent) {
        LinearLayout l = column();
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        int stroke = (0x4D << 24) | (rimAccent & 0x00FFFFFF);
        l.setBackground(cardBg(26, stroke));
        l.setElevation(dp(5));
        return l;
    }

    View tap(final View v, final Runnable r) {
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                r.run();
            }
        });
        Fx.press(v);
        return v;
    }

    TextView button(String s, boolean primary, Runnable r) {
        TextView t = text(s, 15, primary ? BG : TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(16), dp(14), dp(16));
        t.setBackground(primary ? primaryFill(28) : outline(RAISED, LINE, 28));
        tap(t, r);
        return t;
    }

    LinearLayout.LayoutParams margin(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topDp);
        return p;
    }

    static final int SPARKLE = 5;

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
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override protected void onDraw(Canvas cv) {
            float u = size / 20f;
            cv.save();
            cv.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            cv.scale(u, u);
            p.setColor(color);
            if (kind == SPARKLE) {
                p.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(10f, 1.5f);
                path.quadTo(10.5f, 9.5f, 18.5f, 10f);
                path.quadTo(10.5f, 10.5f, 10f, 18.5f);
                path.quadTo(9.5f, 10.5f, 1.5f, 10f);
                path.quadTo(9.5f, 9.5f, 10f, 1.5f);
                path.close();
                cv.drawPath(path, p);
            }
            cv.restore();
        }
    }

    static class AuroraBg extends View {
        private final Paint p1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint p2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix m1 = new Matrix();
        private final Matrix m2 = new Matrix();
        private RadialGradient g1, g2;
        private float ph;
        private ValueAnimator anim;

        AuroraBg(Context c) {
            super(c);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (w <= 0 || h <= 0) return;
            float r = Math.max(w * 0.72f, 1f);
            g1 = new RadialGradient(w * 0.22f, h * 0.04f, r,
                    new int[]{0x228AB4F8, 0x0A8AB4F8, 0x008AB4F8},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            g2 = new RadialGradient(w * 0.82f, h * 0.09f, r * 0.88f,
                    new int[]{0x1A7BC8D6, 0x087BC8D6, 0x007BC8D6},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            p1.setShader(g1);
            p2.setShader(g2);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return;
            anim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
            anim.setDuration(14000);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    ph = (float) a.getAnimatedValue();
                    invalidate();
                }
            });
            anim.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas cv) {
            if (g1 == null || g2 == null) return;
            float dx = (float) Math.sin(ph) * getWidth() * 0.08f;
            float dy = (float) Math.cos(ph) * getWidth() * 0.04f;
            m1.setTranslate(dx, dy);
            g1.setLocalMatrix(m1);
            m2.setTranslate(-dx * 0.8f, -dy * 0.7f);
            g2.setLocalMatrix(m2);
            cv.drawRect(0, 0, getWidth(), Math.min(getHeight(), getWidth() * 1.1f), p1);
            cv.drawRect(0, 0, getWidth(), Math.min(getHeight(), getWidth() * 1.1f), p2);
        }
    }
}
