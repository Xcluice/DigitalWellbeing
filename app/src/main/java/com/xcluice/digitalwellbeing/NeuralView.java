package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Interactive 3D Gemini Neuro Core.
 * - 136 outer cortex neurons + 24 inner core nodes in Fibonacci 3D projection.
 * - Drag horizontally/vertically to orbit in 3D with smooth inertia (without blocking vertical page scroll).
 * - Tap to fire a luminous synaptic ripple wave across the sphere.
 * - Synaptic comet pulses travel along neural pathways, and active hub nodes shimmer as 4-point Gemini stars.
 */
class NeuralView extends View {
    private static final int OUTER = 136, INNER = 24, N = OUTER + INNER, SIGNALS = 16;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowBlue = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowIris = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path star = new Path();

    private final float[][] pts = new float[N][3];
    private final float[] sx = new float[N], sy = new float[N], depth = new float[N];
    private final int[][] edges;
    private final int[] signalEdge = new int[SIGNALS];
    private final float[] signalAt = new float[SIGNALS];
    private final float[] signalSpeed = new float[SIGNALS];
    private final int[] signalColor = new int[SIGNALS];
    private final Random rnd = new Random(7);
    private final boolean focus;
    private final float d;

    private float yaw, pitch = 0.28f;
    private float velYaw, velPitch;
    private float lit, shown, radius, clock;
    private float downX, downY, lastX, lastY;
    private boolean dragging;

    // Interactive synaptic ripple wave triggered on tap.
    private float rippleAge = 10f;
    private float rippleX, rippleY, rippleZ;

    private long last;
    private ValueAnimator loop;

    NeuralView(Context c, boolean focus) {
        super(c);
        this.focus = focus;
        d = c.getResources().getDisplayMetrics().density;

        // Outer Fibonacci cortex.
        for (int i = 0; i < OUTER; i++) {
            float y = 1f - 2f * (i + .5f) / OUTER;
            float r = (float) Math.sqrt(Math.max(0f, 1f - y * y));
            float a = i * 2.3999632f;
            pts[i][0] = (float) Math.cos(a) * r;
            pts[i][1] = y;
            pts[i][2] = (float) Math.sin(a) * r;
        }
        // Inner luminous nucleus shell.
        for (int i = 0; i < INNER; i++) {
            int idx = OUTER + i;
            float y = 1f - 2f * (i + .5f) / INNER;
            float r = (float) Math.sqrt(Math.max(0f, 1f - y * y)) * 0.56f;
            float a = i * 2.3999632f + 0.8f;
            pts[idx][0] = (float) Math.cos(a) * r;
            pts[idx][1] = y * 0.56f;
            pts[idx][2] = (float) Math.sin(a) * r;
        }

        List<int[]> es = new ArrayList<>();
        for (int i = 0; i < OUTER; i++) {
            for (int j = i + 1; j < OUTER; j++) {
                float dx = pts[i][0] - pts[j][0], dy = pts[i][1] - pts[j][1], dz = pts[i][2] - pts[j][2];
                if (dx * dx + dy * dy + dz * dz < .41f * .41f) es.add(new int[]{i, j});
            }
        }
        // Sparse core-to-cortex synaptic bridges.
        for (int i = OUTER; i < N; i++) {
            int best = 0;
            float bestD = 9f;
            for (int j = 0; j < OUTER; j++) {
                float dx = pts[i][0] - pts[j][0], dy = pts[i][1] - pts[j][1], dz = pts[i][2] - pts[j][2];
                float dd = dx * dx + dy * dy + dz * dz;
                if (dd < bestD) { bestD = dd; best = j; }
            }
            es.add(new int[]{i, best});
        }
        edges = es.toArray(new int[0][]);

        int[] palette = {Ui.BLUE, Ui.IRIS, Ui.CYAN, Ui.GOLD};
        for (int i = 0; i < SIGNALS; i++) {
            signalEdge[i] = rnd.nextInt(edges.length);
            signalAt[i] = i / (float) SIGNALS;
            signalSpeed[i] = 0.65f + rnd.nextFloat() * 0.55f;
            signalColor[i] = palette[i % palette.length];
        }
    }

    void setLit(float f) {
        lit = Math.max(0f, Math.min(1f, f));
        if (loop == null || !loop.isRunning()) shown = lit;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w <= 0 || h <= 0) return;
        radius = Math.min(w * .43f, h * .43f);
        float cx = w / 2f, cy = h / 2f;
        glowBlue.setShader(new RadialGradient(cx - radius * 0.22f, cy - radius * 0.14f, radius * 1.18f,
                new int[]{0x2E8AB4F8, 0x108AB4F8, 0x008AB4F8},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        glowIris.setShader(new RadialGradient(cx + radius * 0.22f, cy + radius * 0.16f, radius * 1.12f,
                new int[]{0x28A89CFF, 0x0EA89CFF, 0x00A89CFF},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        int bg = focus ? 0x000000 : (Ui.BG & 0x00FFFFFF);
        calmPaint.setShader(new RadialGradient(cx, cy, radius * .72f,
                new int[]{0xEC000000 | bg, 0xC4000000 | bg, bg},
                new float[]{0f, .52f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (android.os.Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return;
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
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? .016f : Math.min(50, now - last) / 1000f;
        last = now;
        clock += dt;
        if (!dragging) {
            yaw += dt * (0.20f + velYaw);
            pitch += dt * velPitch;
            // Gently relax pitch back toward resting tilt.
            pitch += (0.28f - pitch) * Math.min(1f, dt * 0.65f);
            velYaw *= Math.max(0f, 1f - dt * 2.0f);
            velPitch *= Math.max(0f, 1f - dt * 2.4f);
        }
        if (rippleAge < 2.5f) rippleAge += dt;
        shown += (lit - shown) * Math.min(1f, dt * 2.6f);
        for (int i = 0; i < SIGNALS; i++) {
            signalAt[i] += dt * signalSpeed[i];
            if (signalAt[i] >= 1f) {
                signalAt[i] -= 1f;
                signalEdge[i] = rnd.nextInt(edges.length);
            }
        }
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = lastY = e.getY();
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - lastX;
                float dy = e.getY() - lastY;
                float totalDx = Math.abs(e.getX() - downX);
                float totalDy = Math.abs(e.getY() - downY);
                if (!dragging && totalDx > 10 * d && totalDx > totalDy * 0.9f) {
                    dragging = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    yaw += dx * 0.009f;
                    pitch = Math.max(-1.1f, Math.min(1.1f, pitch - dy * 0.007f));
                    velYaw = dx * 0.14f;
                    velPitch = -dy * 0.08f;
                    invalidate();
                }
                lastX = e.getX();
                lastY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging) {
                    velYaw = 2.6f;
                    triggerRipple(e.getX(), e.getY());
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                }
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void triggerRipple(float tx, float ty) {
        int best = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < OUTER; i++) {
            float dx = sx[i] - tx, dy = sy[i] - ty;
            float dd = dx * dx + dy * dy;
            if (depth[i] > 0.45f && dd < bestDist) {
                bestDist = dd;
                best = i;
            }
        }
        rippleX = pts[best][0];
        rippleY = pts[best][1];
        rippleZ = pts[best][2];
        rippleAge = 0f;
    }

    private static int blend(int c1, int c2, float t, float alpha) {
        int a = (int) (255 * Math.max(0f, Math.min(1f, alpha)));
        int r = (int) (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t);
        int g = (int) (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t);
        int b = (int) (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void drawSparkle(Canvas cv, float cx, float cy, float r) {
        star.reset();
        star.moveTo(cx, cy - r);
        star.quadTo(cx + r * 0.14f, cy - r * 0.14f, cx + r, cy);
        star.quadTo(cx + r * 0.14f, cy + r * 0.14f, cx, cy + r);
        star.quadTo(cx - r * 0.14f, cy + r * 0.14f, cx - r, cy);
        star.quadTo(cx - r * 0.14f, cy - r * 0.14f, cx, cy - r);
        star.close();
        cv.drawPath(star, p);
    }

    @Override protected void onDraw(Canvas cv) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float cyaw = (float) Math.cos(yaw), syaw = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float breathe = 1f + .022f * (float) Math.sin(clock * 1.35f);

        for (int i = 0; i < N; i++) {
            float x1 = pts[i][0] * cyaw + pts[i][2] * syaw;
            float z1 = pts[i][2] * cyaw - pts[i][0] * syaw;
            float y2 = pts[i][1] * cp - z1 * sp;
            float z2 = pts[i][1] * sp + z1 * cp;
            float scale = radius * breathe / (1f - z2 * .20f);
            sx[i] = cx + x1 * scale;
            sy[i] = cy + y2 * scale;
            depth[i] = (z2 + 1f) / 2f;
        }

        // Ambient Gemini twin aurora halo.
        float haloShift = (float) Math.sin(clock * 0.7f) * radius * 0.08f;
        cv.save();
        cv.translate(haloShift, -haloShift * 0.5f);
        cv.drawCircle(cx, cy, radius * 1.2f, glowBlue);
        cv.restore();
        cv.save();
        cv.translate(-haloShift, haloShift * 0.5f);
        cv.drawCircle(cx, cy, radius * 1.15f, glowIris);
        cv.restore();

        float awake = OUTER * shown;
        boolean hasRipple = rippleAge < 1.6f;
        float rippleFront = rippleAge * 1.9f;

        // Neural edges.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(.85f * d);
        for (int[] e : edges) {
            int a = e[0], b = e[1];
            boolean on = (a < awake && b < awake) || a >= OUTER;
            float dAvg = (depth[a] + depth[b]) * 0.5f;
            float gradT = (pts[a][0] + 1f) * 0.5f;
            float alpha = (on ? .34f : .10f) * dAvg + .02f;
            p.setColor(on ? blend(Ui.BLUE, Ui.IRIS, gradT, alpha)
                    : (((int) (255 * alpha)) << 24) | 0x6A728A);
            cv.drawLine(sx[a], sy[a], sx[b], sy[b], p);
        }

        // Neurons + synaptic ripple + Gemini sparkle hubs.
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < N; i++) {
            boolean inner = i >= OUTER;
            boolean on = inner || i < awake;
            float dpth = depth[i];
            float gradT = (pts[i][0] + 1f) * 0.5f;
            float boost = 0f;
            if (hasRipple) {
                float rdx = pts[i][0] - rippleX, rdy = pts[i][1] - rippleY, rdz = pts[i][2] - rippleZ;
                float dist = (float) Math.sqrt(rdx * rdx + rdy * rdy + rdz * rdz);
                float band = Math.abs(dist - rippleFront);
                if (band < 0.35f) {
                    boost = (1f - band / 0.35f) * Math.max(0f, 1f - rippleAge / 1.6f);
                }
            }

            if (on || boost > 0.1f) {
                float a = Math.min(1f, 0.25f + 0.75f * dpth + boost * 0.6f);
                int col = inner ? blend(Ui.CYAN, Ui.BLUE, gradT, a)
                        : blend(Ui.BLUE, Ui.IRIS, gradT, a);
                float r = (0.9f + 2.1f * dpth + boost * 2.2f) * d;
                if (!inner && dpth > 0.72f && i % 11 == 0) {
                    // Shimmering 4-point Gemini sparkle node.
                    float tw = 0.8f + 0.3f * (float) Math.sin(clock * 2.6f + i);
                    p.setColor(blend(0xFFFFFFFF, Ui.BLUE, 0.35f, a));
                    drawSparkle(cv, sx[i], sy[i], (r * 1.85f) * tw);
                } else {
                    p.setColor(col);
                    cv.drawCircle(sx[i], sy[i], r, p);
                }
            } else {
                p.setColor((((int) (36 + 75 * dpth)) << 24) | 0x6F7790);
                cv.drawCircle(sx[i], sy[i], (0.75f + 1.2f * dpth) * d, p);
            }
        }

        // Calm center vignette for crisp center typography.
        cv.drawCircle(cx, cy, radius * .72f, calmPaint);

        // Luminous synaptic comet pulses traveling along edges.
        for (int i = 0; i < SIGNALS; i++) {
            int[] e = edges[signalEdge[i]];
            float t = signalAt[i];
            float x0 = sx[e[0]], y0 = sy[e[0]];
            float dx = sx[e[1]] - x0, dy = sy[e[1]] - y0;
            int baseCol = signalColor[i] & 0x00FFFFFF;
            // Trailing comet tail (3 steps).
            for (int k = 3; k >= 1; k--) {
                float tt = Math.max(0f, t - k * 0.055f);
                float tx = x0 + dx * tt, ty = y0 + dy * tt;
                p.setColor(((int) (65 / k) << 24) | baseCol);
                cv.drawCircle(tx, ty, (3.2f - k * 0.6f) * d, p);
            }
            float x = x0 + dx * t, y = y0 + dy * t;
            p.setColor((0x38 << 24) | baseCol);
            cv.drawCircle(x, y, 6.2f * d, p);
            p.setColor(0xFF000000 | baseCol);
            cv.drawCircle(x, y, 2.2f * d, p);
            p.setColor(0xDDF8FAFF);
            cv.drawCircle(x, y, 1.1f * d, p);
        }
    }
}
