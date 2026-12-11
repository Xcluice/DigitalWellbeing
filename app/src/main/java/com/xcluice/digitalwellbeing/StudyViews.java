package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/** Motion graphics for the study screens: bars, charts and the reward burst. */
final class StudyViews {
    private StudyViews() {}

    static final int AMBER = 0xFFE0A458;
    static final int SAGE = 0xFF8DB596;

    /** Thin animated progress bar. */
    static class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final int track, fill;
        private float shown;

        Bar(Context c, int track, int fill) {
            super(c);
            this.track = track;
            this.fill = fill;
        }

        void set(float to) {
            ValueAnimator a = ValueAnimator.ofFloat(shown, Math.max(0f, Math.min(1f, to)));
            a.setDuration(800);
            a.setInterpolator(new DecelerateInterpolator(1.8f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    shown = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onDraw(Canvas cv) {
            float h = getHeight();
            rf.set(0, 0, getWidth(), h);
            p.setColor(track);
            cv.drawRoundRect(rf, h / 2, h / 2, p);
            if (shown <= 0) return;
            rf.right = Math.max(h, getWidth() * shown);
            p.setColor(fill);
            cv.drawRoundRect(rf, h / 2, h / 2, p);
        }
    }

    /** Seven bars that grow in one after another, with a dashed line at the daily target. */
    static class Week extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final int[] mins;
        private final String[] labels;
        private final int target;
        private final Themes.T th;
        private final float d;
        private float t;

        Week(Context c, Themes.T th, int[] mins, String[] labels, int target) {
            super(c);
            this.th = th;
            this.mins = mins;
            this.labels = labels;
            this.target = target;
            d = c.getResources().getDisplayMetrics().density;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(1100);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onDraw(Canvas cv) {
            int max = target;
            for (int m : mins) max = Math.max(max, m);
            float slot = getWidth() / (float) mins.length, bottom = getHeight() - 24 * d, top = 20 * d;
            float ty = bottom - (bottom - top) * target / max;
            p.setColor(th.grid);
            for (float x = 0; x < getWidth(); x += 10 * d) cv.drawRect(x, ty, x + 5 * d, ty + d, p);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(11 * d);
            for (int i = 0; i < mins.length; i++) {
                float grow = Math.max(0f, Math.min(1f, t * 1.8f - i * 0.12f));
                float h = Math.max(4 * d, (bottom - top) * mins[i] / max * grow);
                float cx = slot * i + slot / 2;
                rf.set(cx - slot * 0.24f, bottom - h, cx + slot * 0.24f, bottom);
                p.setColor(mins[i] >= target ? SAGE : mins[i] > 0 ? th.text : th.div);
                cv.drawRoundRect(rf, 6 * d, 6 * d, p);
                p.setColor(th.sub);
                cv.drawText(labels[i], cx, getHeight() - 6 * d, p);
                if (mins[i] > 0) cv.drawText(mins[i] + "m", cx, bottom - h - 6 * d, p);
            }
        }
    }

    /** Twelve weeks of days as neurons: brighter means more study. The newest day is bottom right. */
    static class Heat extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] mins; // index 0 is today
        private final int target;
        private final Themes.T th;
        private float t;

        Heat(Context c, Themes.T th, int[] mins, int target) {
            super(c);
            this.th = th;
            this.mins = mins;
            this.target = target;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(1400);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            setMeasuredDimension(width, width * 7 / 12);
        }

        @Override protected void onDraw(Canvas cv) {
            float cell = getWidth() / 12f;
            for (int i = 0; i < 84 && i < mins.length; i++) {
                int pos = 83 - i;
                float cx = (pos / 7) * cell + cell / 2, cy = (pos % 7) * cell + cell / 2;
                float show = Math.max(0f, Math.min(1f, t * 2f - pos / 84f));
                float f = Math.min(1f, mins[i] / (float) target);
                p.setColor(f >= 1f ? SAGE : mins[i] > 0 ? th.text : th.div);
                if (mins[i] > 0 && f < 1f) p.setAlpha((int) (90 + 140 * f));
                cv.drawCircle(cx, cy, cell * (0.18f + 0.18f * f) * show, p);
            }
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
