package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Immersive card-style design system: pure OLED black canvas, tactile obsidian cards, hairline rims, monochrome + balanced icy accents. */
final class Ui {
    static final int BG = 0xFF000000;
    static final int CARD = 0xFF0F1218;
    static final int CARD_TOP = 0xFF171B24;
    static final int RAISED = 0xFF1B202B;
    static final int LINE = 0xFF262C3A;
    static final int LINE_SOFT = 0xFF1C202C;
    static final int TEXT = 0xFFF4F6FB;
    static final int MUTED = 0xFF8A92A6;

    static final int BLUE = 0xFF8AB4F8;
    static final int IRIS = 0xFFC5D8F8; // Frosted ice-silver (monochrome friendly, no purple)
    static final int CYAN = 0xFF7BC8D6;
    static final int GOLD = 0xFFE2C38E;
    static final int SAGE = 0xFF8CC4A4;

    final Context c;
    private final float d;

    Ui(Context c) {
        this.c = c;
        d = c.getResources().getDisplayMetrics().density;
    }

    /** Edge-to-edge transparent status bar so the top bar stays sleek and compact. */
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

    /** Compact top padding accounting for the transparent status bar height. */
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

    TextView medium(String s, float sp, int color) {
        TextView t = text(s, sp, color);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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

    /** Elevated obsidian card with subtle top-to-bottom sheen and crisp hairline rim. */
    GradientDrawable cardBg(int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{CARD_TOP, CARD});
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), strokeColor);
        return g;
    }

    /** Translucent floating glass card for immersive overlays (like Focus mode). */
    GradientDrawable glassBg(int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC161A24, 0xCC0C0E14});
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), strokeColor);
        return g;
    }

    /** Smooth horizontal gradient fill for primary buttons and badges. */
    GradientDrawable geminiFill(int radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{BLUE, IRIS, CYAN});
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    LinearLayout card() {
        LinearLayout l = column();
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        l.setBackground(cardBg(26, LINE));
        l.setElevation(dp(4));
        return l;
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

    /** Primary button with smooth gradient, or frosted hairline secondary button. */
    TextView button(String s, boolean primary, Runnable r) {
        TextView t = text(s, 15, primary ? BG : TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(16), dp(14), dp(16));
        t.setBackground(primary ? geminiFill(28) : outline(RAISED, LINE, 28));
        tap(t, r);
        return t;
    }

    /** Pill badge with a tiny 4-point sparkle. */
    LinearLayout pillBadge(String s, int accent) {
        LinearLayout l = line();
        l.setPadding(dp(11), dp(6), dp(13), dp(6));
        int bg = (0x18 << 24) | (accent & 0x00FFFFFF);
        int st = (0x44 << 24) | (accent & 0x00FFFFFF);
        l.setBackground(outline(bg, st, 20));
        l.addView(new Icon(c, SPARKLE, accent, 12), new LinearLayout.LayoutParams(dp(14), dp(14)));
        TextView tv = medium(s, 12, accent);
        tv.setPadding(dp(6), 0, 0, 0);
        l.addView(tv);
        return l;
    }

    /** A rounded choice; call select to switch it between selected and resting states. */
    TextView chip(String s, Runnable r) {
        TextView t = text(s, 14, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(13), dp(6), dp(13));
        t.setBackground(outline(RAISED, LINE_SOFT, 18));
        tap(t, r);
        return t;
    }

    void select(TextView chip, boolean on) {
        chip.setTextColor(on ? BG : TEXT);
        chip.setBackground(on ? geminiFill(18) : outline(RAISED, LINE_SOFT, 18));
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
        for (int i = 0; i < views.length; i++) l.addView(views[i], weight(i > 0 ? 10 : 0));
        return l;
    }

    /** A sheet that slides up from the bottom, its contents rising in one by one. */
    Dialog sheet(String label, String heading, View... content) {
        final Dialog dg = new Dialog((Activity) c);
        dg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = column();
        box.setPadding(dp(22), dp(14), dp(22), dp(26));
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF171B24, 0xFF0D1016});
        float r = dp(30);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        g.setStroke(dp(1), LINE);
        box.setBackground(g);

        View grip = new View(c);
        grip.setBackground(round(0xFF394054, 3));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(40), dp(4));
        gp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(grip, gp);

        LinearLayout tag = line();
        tag.addView(new Icon(c, SPARKLE, BLUE, 13), new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView lb = label(label);
        lb.setTextColor(BLUE);
        lb.setPadding(dp(6), 0, 0, 0);
        tag.addView(lb);
        box.addView(tag, margin(18));

        box.addView(light(heading, 24), margin(8));
        for (int i = 0; i < content.length; i++) {
            LinearLayout.LayoutParams cp = margin(16);
            if (content[i].getLayoutParams() != null) cp.height = content[i].getLayoutParams().height;
            box.addView(content[i], cp);
            Fx.rise(content[i], dp(24), 80 + i * 50L, 320);
        }
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);
        dg.setContentView(sv);
        Window w = dg.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setLayout(-1, -2);
        w.setGravity(Gravity.BOTTOM);
        w.setDimAmount(.78f);
        w.getAttributes().windowAnimations = android.R.style.Animation_InputMethod;
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dg.show();
        return dg;
    }

    static final int SETTINGS = 0, PLAY = 1, TODAY = 2, BARS = 3, CHECK = 4,
            SPARKLE = 5, BACK = 6, PLUS = 7, PLANNER = 8, CARDS = 9, CHEVRON = 10;

    /** Crisp vector icons drawn on a 20-unit grid. */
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
            p.setStrokeWidth(1.75f);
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
                path.moveTo(6.5f, 4f);
                path.lineTo(17f, 10f);
                path.lineTo(6.5f, 16f);
                path.close();
                cv.drawPath(path, p);
            } else if (kind == TODAY) {
                cv.drawCircle(10, 10, 7, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(10, 10, 2.3f, p);
            } else if (kind == BARS) {
                cv.drawLine(4, 16, 4, 11, p);
                cv.drawLine(10, 16, 10, 4, p);
                cv.drawLine(16, 16, 16, 8, p);
            } else if (kind == SPARKLE) {
                p.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(10f, 1.5f);
                path.quadTo(10.5f, 9.5f, 18.5f, 10f);
                path.quadTo(10.5f, 10.5f, 10f, 18.5f);
                path.quadTo(9.5f, 10.5f, 1.5f, 10f);
                path.quadTo(9.5f, 9.5f, 10f, 1.5f);
                path.close();
                cv.drawPath(path, p);
            } else if (kind == BACK) {
                cv.drawLine(13.5f, 4.5f, 7.5f, 10f, p);
                cv.drawLine(7.5f, 10f, 13.5f, 15.5f, p);
            } else if (kind == PLUS) {
                cv.drawLine(10, 4.5f, 10, 15.5f, p);
                cv.drawLine(4.5f, 10, 15.5f, 10, p);
            } else if (kind == PLANNER) {
                cv.drawRoundRect(3.2f, 4.5f, 16.8f, 16.8f, 2.5f, 2.5f, p);
                cv.drawLine(6.8f, 2.5f, 6.8f, 5.5f, p);
                cv.drawLine(13.2f, 2.5f, 13.2f, 5.5f, p);
                cv.drawLine(3.2f, 8.6f, 16.8f, 8.6f, p);
                cv.drawLine(6.5f, 12.6f, 9.5f, 12.6f, p);
                cv.drawLine(12.2f, 12.6f, 13.8f, 12.6f, p);
            } else if (kind == CARDS) {
                cv.drawRoundRect(4.8f, 3.2f, 16.6f, 13.6f, 2.2f, 2.2f, p);
                cv.drawLine(3.2f, 7.5f, 3.2f, 15.8f, p);
                cv.drawLine(3.2f, 15.8f, 13.5f, 15.8f, p);
            } else if (kind == CHEVRON) {
                cv.drawLine(5.5f, 8f, 10f, 12.8f, p);
                cv.drawLine(10f, 12.8f, 14.5f, 8f, p);
            } else {
                cv.drawLine(4.5f, 10.5f, 8.5f, 14, p);
                cv.drawLine(8.5f, 14, 15.5f, 6.5f, p);
            }
            cv.restore();
        }
    }

    /** Soft breathing glacier-blue and frosted-silver ambient glow behind the top of a screen. */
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

    /** Floating Focus Orb with a slowly rotating glacier-silver halo ring. */
    static class GeminiOrbButton extends FrameLayout {
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix rot = new Matrix();
        private SweepGradient sweep;
        private float deg;
        private ValueAnimator anim;
        private final float d;

        GeminiOrbButton(Context c) {
            super(c);
            setWillNotDraw(false);
            d = c.getResources().getDisplayMetrics().density;
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(2.6f * d);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, cy = h / 2f;
            sweep = new SweepGradient(cx, cy,
                    new int[]{BLUE, IRIS, CYAN, 0xFF2E3548, BLUE},
                    new float[]{0f, 0.30f, 0.58f, 0.82f, 1f});
            ringPaint.setShader(sweep);
            glowPaint.setShader(new RadialGradient(cx, cy, w * 0.5f,
                    new int[]{0x388AB4F8, 0x127BC8D6, 0x00000000},
                    new float[]{0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return;
            anim = ValueAnimator.ofFloat(0f, 360f);
            anim.setDuration(6000);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    deg = (float) a.getAnimatedValue();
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
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float r = Math.min(cx, cy);
            cv.drawCircle(cx, cy, r, glowPaint);
            if (sweep != null) {
                rot.setRotate(deg, cx, cy);
                sweep.setLocalMatrix(rot);
                cv.drawCircle(cx, cy, r - 6 * d, ringPaint);
            }
        }
    }

    /** On/off switch with smooth color transition and sliding thumb. */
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
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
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

        private static int lerpColor(int a, int b, float f) {
            int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f);
            int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f);
            int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f);
            return Color.rgb(r, g, bl);
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension((int) (48 * d), (int) (28 * d));
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            p.setColor(lerpColor(0xFF282C3C, BLUE, t));
            cv.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFFFFFFF);
            cv.drawCircle(h / 2 + (w - h) * t, h / 2, h / 2 - 3.2f * d, p);
        }
    }
}
