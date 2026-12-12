package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/** Gemini Neuro data visualizations: luminous gradient bars, weekly capsules, synaptic heatmap, and sparkle burst. */
final class StudyViews {
    private StudyViews() {}

    static final int AMBER = Ui.GOLD;
    static final int SAGE = Ui.SAGE;
    static final int BLUE = Ui.BLUE;
    static final int IRIS = Ui.IRIS;
    static final int CYAN = Ui.CYAN;

    /** Luminous animated progress bar with dual-color Gemini gradient and glowing tip dot. */
    static class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final int track, fillStart, fillEnd;
        private LinearGradient grad;
        private float shown;

        Bar(Context c, int track, int fill) {
            this(c, track, fill, fill == AMBER ? 0xFFF0D8A8 : fill == SAGE ? CYAN : IRIS);
        }

        Bar(Context c, int track, int fillStart, int fillEnd) {
            super(c);
            this.track = track;
            this.fillStart = fillStart;
            this.fillEnd = fillEnd;
        }

        void set(float to) {
            ValueAnimator a = ValueAnimator.ofFloat(shown, Math.max(0f, Math.min(1f, to)));
            a.setDuration(820);
            a.setInterpolator(new DecelerateInterpolator(1.8f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    shown = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (w > 0) {
                grad = new LinearGradient(0, 0, w, 0, fillStart, fillEnd, Shader.TileMode.CLAMP);
            }
        }

        @Override protected void onDraw(Canvas cv) {
            float h = getHeight(), w = getWidth();
            rf.set(0, 0, w, h);
            p.setShader(null);
            p.setColor(track);
            cv.drawRoundRect(rf, h / 2, h / 2, p);
            if (shown <= 0.005f) return;
            float right = Math.max(h, w * shown);
            rf.right = right;
            if (grad != null) p.setShader(grad);
            else p.setColor(fillStart);
            cv.drawRoundRect(rf, h / 2, h / 2, p);
            p.setShader(null);
            // Soft luminous tip highlight.
            glow.setColor(0xCCFFFFFF);
            cv.drawCircle(right - h * 0.5f, h * 0.5f, h * 0.34f, glow);
        }
    }

    /** Seven neuro capsule bars with vertical Gemini gradients and subtle dashed daily target line. */
    static class Week extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final int[] mins;
        private final String[] labels;
        private final int target;
        private final float d;
        private LinearGradient todayGrad, hitGrad, dimGrad;
        private float t;

        Week(Context c, int[] mins, String[] labels, int target) {
            super(c);
            this.mins = mins;
            this.labels = labels;
            this.target = target;
            d = c.getResources().getDisplayMetrics().density;
            dash.setStyle(Paint.Style.STROKE);
            dash.setStrokeWidth(1f * d);
            dash.setColor(0x408AB4F8);
            dash.setPathEffect(new DashPathEffect(new float[]{5 * d, 5 * d}, 0));
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (h <= 0) return;
            float bottom = h - 24 * d;
            todayGrad = new LinearGradient(0, 0, 0, bottom, BLUE, IRIS, Shader.TileMode.CLAMP);
            hitGrad = new LinearGradient(0, 0, 0, bottom, CYAN, SAGE, Shader.TileMode.CLAMP);
            dimGrad = new LinearGradient(0, 0, 0, bottom, 0xFF343A50, 0xFF202433, Shader.TileMode.CLAMP);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(1050);
            a.setInterpolator(new DecelerateInterpolator(1.6f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onDraw(Canvas cv) {
            int max = Math.max(1, target);
            for (int m : mins) max = Math.max(max, m);
            float bottom = getHeight() - 24 * d;
            float gap = 11 * d;
            float w = (getWidth() - gap * (mins.length - 1)) / mins.length;

            // Subtle horizontal dashed target line.
            float ty = bottom - bottom * (target / (float) max);
            if (ty > 4 * d && ty < bottom - 4 * d) {
                cv.drawLine(0, ty, getWidth(), ty, dash);
            }

            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(11 * d);
            for (int i = 0; i < mins.length; i++) {
                float grow = Math.max(0f, Math.min(1f, t * 1.7f - i * 0.10f));
                float h = Math.max(8 * d, bottom * mins[i] / max * grow);
                float x = i * (w + gap);
                rf.set(x, bottom - h, x + w, bottom);
                boolean today = i == mins.length - 1;
                if (today) p.setShader(todayGrad);
                else if (mins[i] >= target) p.setShader(hitGrad);
                else p.setShader(dimGrad);
                cv.drawRoundRect(rf, 9 * d, 9 * d, p);
                p.setShader(null);

                p.setColor(today ? Ui.BLUE : Ui.MUTED);
                cv.drawText(labels[i], x + w / 2, getHeight() - 4 * d, p);
            }
        }
    }

    /** Twelve weeks of days as a connected neural constellation. Brighter nodes mean more study. */
    static class Heat extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint link = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] mins; // index 0 is today
        private final int target;
        private final float d;
        private float t;

        Heat(Context c, int[] mins, int target) {
            super(c);
            this.mins = mins;
            this.target = Math.max(1, target);
            d = c.getResources().getDisplayMetrics().density;
            link.setStrokeWidth(1.1f * d);
            link.setColor(0x308AB4F8);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(1300);
            a.setInterpolator(new DecelerateInterpolator(1.5f));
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
            // Draw faint synaptic links between consecutive active days.
            for (int i = 0; i < 83 && i + 1 < mins.length; i++) {
                if (mins[i] <= 0 || mins[i + 1] <= 0) continue;
                int p1 = 83 - i, p2 = 83 - (i + 1);
                float show = Math.max(0f, Math.min(1f, t * 2f - p1 / 84f));
                if (show <= 0.2f) continue;
                float x1 = (p1 / 7) * cell + cell / 2, y1 = (p1 % 7) * cell + cell / 2;
                float x2 = (p2 / 7) * cell + cell / 2, y2 = (p2 % 7) * cell + cell / 2;
                link.setAlpha((int) (56 * show));
                cv.drawLine(x1, y1, x2, y2, link);
            }
            for (int i = 0; i < 84 && i < mins.length; i++) {
                int pos = 83 - i;
                float cx = (pos / 7) * cell + cell / 2, cy = (pos % 7) * cell + cell / 2;
                float show = Math.max(0f, Math.min(1f, t * 2f - pos / 84f));
                float f = Math.min(1f, mins[i] / (float) target);
                if (f >= 1f) {
                    p.setColor(0x368AB4F8);
                    cv.drawCircle(cx, cy, cell * 0.44f * show, p);
                    p.setColor(BLUE);
                } else if (mins[i] > 0) {
                    p.setColor(IRIS);
                    p.setAlpha((int) (95 + 150 * f));
                } else {
                    p.setColor(0xFF1D212F);
                }
                cv.drawCircle(cx, cy, cell * (mins[i] > 0 ? 0.31f : 0.24f) * show, p);
            }
        }
    }

    /** One-shot Gemini sparkle & dot celebration burst, then removes itself. */
    static class Burst extends View {
        private static final int N = 64;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path star = new Path();
        private final float[] angle = new float[N], speed = new float[N], size = new float[N];
        private final int[] colors;
        private final float d;
        private float t;

        Burst(Context c, int base) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            colors = new int[]{BLUE, IRIS, CYAN, AMBER, base};
            Random r = new Random();
            for (int i = 0; i < N; i++) {
                angle[i] = r.nextFloat() * 6.283f;
                speed[i] = (95 + r.nextFloat() * 235) * d;
                size[i] = (2.5f + r.nextFloat() * 4.5f) * d;
            }
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(1350);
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

        private void drawStar(Canvas cv, float cx, float cy, float r) {
            star.reset();
            star.moveTo(cx, cy - r);
            star.quadTo(cx + r * 0.16f, cy - r * 0.16f, cx + r, cy);
            star.quadTo(cx + r * 0.16f, cy + r * 0.16f, cx, cy + r);
            star.quadTo(cx - r * 0.16f, cy + r * 0.16f, cx - r, cy);
            star.quadTo(cx - r * 0.16f, cy - r * 0.16f, cx, cy - r);
            star.close();
            cv.drawPath(star, p);
        }

        @Override protected void onDraw(Canvas cv) {
            float cx = getWidth() / 2f, cy = getHeight() * 0.34f;
            float ease = 1f - (1f - t) * (1f - t);
            for (int i = 0; i < N; i++) {
                float x = cx + (float) Math.cos(angle[i]) * speed[i] * ease;
                float y = cy + (float) Math.sin(angle[i]) * speed[i] * ease + 240 * d * t * t;
                p.setColor(colors[i % colors.length]);
                p.setAlpha((int) (255 * (1f - t)));
                if (i % 3 == 0) drawStar(cv, x, y, size[i] * 1.45f);
                else cv.drawCircle(x, y, size[i], p);
            }
        }
    }
}
