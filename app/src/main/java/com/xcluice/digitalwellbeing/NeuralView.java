package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A living neural network. In BRAIN mode the neurons fill a side-on brain shape, in FIELD mode the
 * whole view. "lit" is the share of neurons that are awake; signals travel between awake neurons, and
 * touching the view sets off a ripple.
 */
class NeuralView extends View {
    static final int BRAIN = 0, FIELD = 1;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random(11);
    private final int mode, count, color;
    private final float d;
    private float[] x, y, phase, flash, px, py, hit; // the last three are per-frame positions
    private int[] order, rank;
    private int[][] edges = new int[0][];
    private final float[][] pulses = new float[14][3]; // edge, progress, speed
    private float lit, shown;
    private float touchX, touchY;
    private long touchAt, last;
    private ValueAnimator loop;

    NeuralView(Context c, int mode, int count, int color) {
        super(c);
        this.mode = mode;
        this.count = count;
        this.color = color;
        d = c.getResources().getDisplayMetrics().density;
        for (float[] q : pulses) q[0] = -1;
    }

    void setLit(float f) {
        lit = Math.max(0f, Math.min(1f, f));
        if (!ValueAnimator.areAnimatorsEnabled()) shown = lit;
        invalidate();
    }

    private static boolean inEllipse(float px, float py, float cx, float cy, float rx, float ry) {
        float a = (px - cx) / rx, b = (py - cy) / ry;
        return a * a + b * b <= 1f;
    }

    /** Side view of a brain in a unit square: cortex, front lobe, back lobe, cerebellum and stem. */
    private static boolean inBrain(float px, float py) {
        return inEllipse(px, py, .50f, .43f, .43f, .31f)
                || inEllipse(px, py, .27f, .50f, .24f, .23f)
                || inEllipse(px, py, .72f, .50f, .23f, .22f)
                || inEllipse(px, py, .70f, .72f, .17f, .11f)
                || inEllipse(px, py, .56f, .80f, .055f, .13f);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w == 0 || h == 0) return;
        rnd.setSeed(11);
        x = new float[count];
        y = new float[count];
        phase = new float[count];
        flash = new float[count];
        px = new float[count];
        py = new float[count];
        hit = new float[count];
        order = new int[count];
        rank = new int[count];
        float side = Math.min(w, h * 1.15f);
        float ox = (w - side) / 2f, oy = (h - side * 0.87f) / 2f;
        float min = (mode == BRAIN ? side : (float) Math.sqrt(w * (float) h)) / (float) Math.sqrt(count) * 0.62f;
        for (int i = 0, tries = 0; i < count; tries++) {
            float u = rnd.nextFloat(), v = rnd.nextFloat();
            if (mode == BRAIN && !inBrain(u, v)) continue;
            float px = mode == BRAIN ? ox + u * side : u * w;
            float py = mode == BRAIN ? oy + (v - 0.06f) * side : v * h;
            boolean close = false;
            for (int j = 0; j < i && !close; j++) close = Math.hypot(px - x[j], py - y[j]) < min;
            if (close && tries < count * 60) continue;
            x[i] = px;
            y[i] = py;
            phase[i] = rnd.nextFloat() * 6.283f;
            i++;
        }
        // Neurons wake from the middle outwards.
        final float cx = w / 2f, cy = h / 2f;
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) ids.add(i);
        java.util.Collections.sort(ids, new java.util.Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                return Double.compare(Math.hypot(x[a] - cx, y[a] - cy), Math.hypot(x[b] - cx, y[b] - cy));
            }
        });
        for (int i = 0; i < count; i++) {
            order[i] = ids.get(i);
            rank[order[i]] = i;
        }
        // Each neuron links to its three nearest neighbours.
        List<int[]> es = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int[] best = {-1, -1, -1};
            double[] dist = {1e18, 1e18, 1e18};
            for (int j = 0; j < count; j++) {
                if (i == j) continue;
                double q = Math.hypot(x[i] - x[j], y[i] - y[j]);
                for (int k = 0; k < 3; k++) {
                    if (q < dist[k]) {
                        for (int m = 2; m > k; m--) {
                            dist[m] = dist[m - 1];
                            best[m] = best[m - 1];
                        }
                        dist[k] = q;
                        best[k] = j;
                        break;
                    }
                }
            }
            for (int j : best) {
                if (j < 0) continue;
                boolean dup = false;
                for (int[] e : es) dup |= e[0] == j && e[1] == i;
                if (!dup) es.add(new int[]{i, j});
            }
        }
        edges = es.toArray(new int[0][]);
        for (float[] q : pulses) q[0] = -1;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        loop = ValueAnimator.ofFloat(0f, 1f);
        loop.setDuration(1000);
        loop.setRepeatCount(ValueAnimator.INFINITE);
        loop.setInterpolator(new LinearInterpolator());
        loop.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) { step(); }
        });
        last = 0;
        loop.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (loop != null) loop.cancel();
        super.onDetachedFromWindow();
    }

    private void step() {
        if (x == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0.016f : Math.min(50, now - last) / 1000f;
        last = now;
        shown += (lit - shown) * Math.min(1f, dt * 2.5f);
        for (int i = 0; i < count; i++) flash[i] = Math.max(0f, flash[i] - dt * 1.6f);
        for (float[] q : pulses) {
            if (q[0] >= 0) {
                q[1] += q[2] * dt;
                if (q[1] >= 1f) {
                    flash[edges[(int) q[0]][1]] = 1f;
                    q[0] = -1;
                }
            } else if (edges.length > 0 && rnd.nextFloat() < dt * (0.35f + shown * 1.6f)) {
                q[0] = rnd.nextInt(edges.length);
                q[1] = 0;
                q[2] = 0.8f + rnd.nextFloat() * 1.4f;
            }
        }
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            touchX = e.getX();
            touchY = e.getY();
            touchAt = SystemClock.uptimeMillis();
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        }
        return super.onTouchEvent(e);
    }

    private static int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | ((int) (255 * Math.max(0f, Math.min(1f, a))) << 24);
    }

    @Override protected void onDraw(Canvas cv) {
        if (x == null) return;
        float t = SystemClock.uptimeMillis() / 1000f;
        float ripple = (SystemClock.uptimeMillis() - touchAt) / 900f;
        int awake = Math.round(shown * count);
        for (int i = 0; i < count; i++) {
            px[i] = x[i] + (float) Math.sin(t * 0.7f + phase[i]) * 2.5f * d;
            py[i] = y[i] + (float) Math.cos(t * 0.6f + phase[i]) * 2.5f * d;
            hit[i] = 0;
            if (ripple < 1f) {
                float front = ripple * 260 * d;
                float off = Math.abs((float) Math.hypot(px[i] - touchX, py[i] - touchY) - front);
                hit[i] = Math.max(0f, 1f - off / (36 * d)) * (1f - ripple);
            }
        }
        p.setStrokeWidth(d);
        for (int[] e : edges) {
            boolean on = rank[e[0]] < awake && rank[e[1]] < awake;
            float a = (on ? 0.30f : 0.09f) + (hit[e[0]] + hit[e[1]]) * 0.35f;
            p.setColor(alpha(color, a));
            cv.drawLine(px[e[0]], py[e[0]], px[e[1]], py[e[1]], p);
        }
        for (float[] q : pulses) {
            if (q[0] < 0) continue;
            int[] e = edges[(int) q[0]];
            float sx = px[e[0]] + (px[e[1]] - px[e[0]]) * q[1];
            float sy = py[e[0]] + (py[e[1]] - py[e[0]]) * q[1];
            p.setColor(alpha(StudyViews.AMBER, 0.25f));
            cv.drawCircle(sx, sy, 5 * d, p);
            p.setColor(StudyViews.AMBER);
            cv.drawCircle(sx, sy, 2 * d, p);
        }
        for (int i = 0; i < count; i++) {
            boolean on = rank[i] < awake;
            float breathe = 1f + (float) Math.sin(t * 1.8f + phase[i]) * 0.18f;
            float glow = flash[i] + hit[i];
            int c = on && rank[i] % 6 == 0 ? StudyViews.SAGE : color;
            if (glow > 0.02f) {
                p.setColor(alpha(StudyViews.AMBER, glow * 0.28f));
                cv.drawCircle(px[i], py[i], (6 + glow * 5) * d, p);
            }
            p.setColor(alpha(c, on ? 0.95f : 0.26f + glow * 0.5f));
            cv.drawCircle(px[i], py[i], (on ? 3.2f : 2f) * d * breathe + glow * 1.5f * d, p);
        }
    }
}
