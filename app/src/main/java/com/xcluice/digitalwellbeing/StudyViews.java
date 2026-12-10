package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/** Motion graphics for the study screen: the progress ring with its flame, and the reward burst. */
final class StudyViews {
    private StudyViews() {}

    static final int AMBER = 0xFFE0A458;
    static final int SAGE = 0xFF8DB596;

    /** Today's progress ring. The flame in the middle flickers, and is grey until a streak exists. */
    static class Ring extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path flame = new Path();
        private final RectF rf = new RectF();
        private final float d;
        private final Themes.T th;
        private float shown, t;
        private boolean lit;
        private ValueAnimator fill, loop;

        Ring(Context c, Themes.T th) {
            super(c);
            this.th = th;
            d = c.getResources().getDisplayMetrics().density;
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        void set(float progress, boolean lit) {
            this.lit = lit;
            if (fill != null) fill.cancel();
            fill = ValueAnimator.ofFloat(shown, Math.min(1f, progress));
            fill.setDuration(900);
            fill.setInterpolator(new DecelerateInterpolator(1.8f));
            fill.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    shown = (float) a.getAnimatedValue();
                    invalidate();
                }
            });
            fill.start();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            loop = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
            loop.setDuration(1600);
            loop.setRepeatCount(ValueAnimator.INFINITE);
            loop.setInterpolator(new LinearInterpolator());
            loop.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    t = (float) a.getAnimatedValue();
                    invalidate();
                }
            });
            loop.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (loop != null) loop.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - 10 * d;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(10 * d);
            p.setColor(th.div);
            cv.drawCircle(cx, cy, r, p);
            rf.set(cx - r, cy - r, cx + r, cy + r);
            p.setColor(shown >= 1f ? SAGE : th.text);
            if (shown > 0.001f) cv.drawArc(rf, -90, 360 * shown, false, p);

            p.setStyle(Paint.Style.FILL);
            float h = r * 0.9f;
            float sway = (float) Math.sin(t) * h * 0.06f;
            float stretch = 1f + (float) Math.sin(t * 2) * 0.04f;
            drawFlame(cv, cx, cy + h * 0.5f, h * stretch, sway, lit ? AMBER : th.grid);
            drawFlame(cv, cx, cy + h * 0.46f, h * 0.52f / stretch, -sway * 0.6f, th.bg);
        }

        private void drawFlame(Canvas cv, float x, float base, float h, float sway, int color) {
            float w = h * 0.36f;
            flame.reset();
            flame.moveTo(x + sway, base - h);
            flame.cubicTo(x + w * 0.4f, base - h * 0.68f, x + w, base - h * 0.52f, x + w, base - h * 0.3f);
            flame.cubicTo(x + w, base + h * 0.02f, x - w, base + h * 0.02f, x - w, base - h * 0.3f);
            flame.cubicTo(x - w, base - h * 0.5f, x - w * 0.35f, base - h * 0.62f, x + sway, base - h);
            p.setColor(color);
            cv.drawPath(flame, p);
        }
    }

    /** One-shot burst of dots and bars, then removes itself. */
    static class Burst extends View {
        private static final int N = 60;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] angle = new float[N], speed = new float[N], size = new float[N];
        private final int[] colors;
        private final float d;
        private float t;

        Burst(Context c, int base) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            colors = new int[]{base, AMBER, SAGE};
            Random r = new Random();
            for (int i = 0; i < N; i++) {
                angle[i] = r.nextFloat() * 6.283f;
                speed[i] = (90 + r.nextFloat() * 220) * d;
                size[i] = (2 + r.nextFloat() * 4) * d;
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(1300);
            a.setInterpolator(new LinearInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    invalidate();
                    if (t >= 1f) post(new Runnable() {
                        @Override public void run() {
                            if (getParent() instanceof android.view.ViewGroup) {
                                ((android.view.ViewGroup) getParent()).removeView(Burst.this);
                            }
                        }
                    });
                }
            });
            a.start();
        }

        @Override protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() * 0.32f;
            float ease = 1f - (1f - t) * (1f - t);
            for (int i = 0; i < N; i++) {
                float x = cx + (float) Math.cos(angle[i]) * speed[i] * ease;
                float y = cy + (float) Math.sin(angle[i]) * speed[i] * ease + 260 * d * t * t;
                p.setColor(colors[i % colors.length]);
                p.setAlpha((int) (255 * (1f - t)));
                cv.drawCircle(x, y, size[i], p);
            }
        }
    }
}
