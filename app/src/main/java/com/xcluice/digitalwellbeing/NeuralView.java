package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A turning 3D sphere of neurons. The share given to setLit is awake; signals run along the links,
 * and a touch gives the sphere a spin. The middle is kept calm so text on top reads clearly.
 */
class NeuralView extends View {
    private static final int N = 110, SIGNALS = 12;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint calmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[][] pts = new float[N][3];
    private final float[] sx = new float[N], sy = new float[N], depth = new float[N];
    private final int[][] edges;
    private final int[] signalEdge = new int[SIGNALS];
    private final float[] signalAt = new float[SIGNALS];
    private final Random rnd = new Random(5);
    private final boolean focus;
    private final float d;
    private float angle, spin, lit, shown, radius, clock;
    private long last;
    private ValueAnimator loop;

    NeuralView(Context c, boolean focus) {
        super(c);
        this.focus = focus;
        d = c.getResources().getDisplayMetrics().density;
        for (int i = 0; i < N; i++) {
            float y = 1f - 2f * (i + .5f) / N;
            float r = (float) Math.sqrt(1 - y * y), a = i * 2.39996f;
            pts[i][0] = (float) Math.cos(a) * r;
            pts[i][1] = y;
            pts[i][2] = (float) Math.sin(a) * r;
        }
        List<int[]> es = new ArrayList<>();
        for (int i = 0; i < N; i++) {
            for (int j = i + 1; j < N; j++) {
                float x = pts[i][0] - pts[j][0], y = pts[i][1] - pts[j][1], z = pts[i][2] - pts[j][2];
                if (x * x + y * y + z * z < .44f * .44f) es.add(new int[]{i, j});
            }
        }
        edges = es.toArray(new int[0][]);
        for (int i = 0; i < SIGNALS; i++) {
            signalEdge[i] = rnd.nextInt(edges.length);
            signalAt[i] = i / (float) SIGNALS;
        }
    }

    void setLit(float f) {
        lit = Math.max(0f, Math.min(1f, f));
        if (loop == null || !loop.isRunning()) shown = lit;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w == 0 || h == 0) return;
        radius = focus ? Math.min(w * .43f, h * .43f) : Math.min(w * .43f, h * .43f);
        glowPaint.setShader(new RadialGradient(w / 2f, h / 2f, radius * 1.15f,
                0x21D9B98A, 0x00D9B98A, Shader.TileMode.CLAMP));
        int bg = focus ? 0x000000 : 0x0B0B0C;
        calmPaint.setShader(new RadialGradient(w / 2f, h / 2f, radius * .72f,
                new int[]{0xFF000000 | bg, 0xD1000000 | bg, bg}, new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP));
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
        angle += dt * (.22f + spin);
        spin *= Math.max(0f, 1f - dt * 1.6f);
        shown += (lit - shown) * Math.min(1f, dt * 2.5f);
        for (int i = 0; i < SIGNALS; i++) {
            signalAt[i] += dt * .8f;
            if (signalAt[i] >= 1f) {
                signalAt[i] -= 1f;
                signalEdge[i] = rnd.nextInt(edges.length);
            }
        }
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            spin = 3.2f;
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        }
        return super.onTouchEvent(e);
    }

    private static int white(float a) {
        return ((int) (255 * Math.max(0f, Math.min(1f, a))) << 24) | 0xF4F2EE;
    }

    @Override protected void onDraw(Canvas cv) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float ca = (float) Math.cos(angle), sa = (float) Math.sin(angle);
        float breathe = 1f + .025f * (float) Math.sin(clock * 1.4f);
        for (int i = 0; i < N; i++) {
            float x = pts[i][0] * ca + pts[i][2] * sa, z = pts[i][2] * ca - pts[i][0] * sa;
            float y = pts[i][1] * .94f - z * .34f, z2 = pts[i][1] * .34f + z * .94f;
            float s = radius * breathe / (1f - z2 * .18f);
            sx[i] = cx + x * s;
            sy[i] = cy + y * s;
            depth[i] = (z2 + 1f) / 2f;
        }
        cv.drawCircle(cx, cy, radius * 1.15f, glowPaint);
        float awake = N * shown;
        p.setStrokeWidth(.8f * d);
        for (int[] e : edges) {
            boolean on = e[0] < awake && e[1] < awake;
            p.setColor(white((on ? .30f : .09f) * (depth[e[0]] + depth[e[1]]) / 2f + .02f));
            cv.drawLine(sx[e[0]], sy[e[0]], sx[e[1]], sy[e[1]], p);
        }
        for (int i = 0; i < N; i++) {
            boolean on = i < awake;
            p.setColor(on ? white(.2f + .8f * depth[i]) : (((int) (38 + 90 * depth[i])) << 24) | 0x8C8A86);
            cv.drawCircle(sx[i], sy[i], (.8f + 2f * depth[i] * (on ? 1f : .6f)) * d, p);
        }
        cv.drawCircle(cx, cy, radius * .72f, calmPaint);
        for (int i = 0; i < SIGNALS; i++) {
            int[] e = edges[signalEdge[i]];
            float x = sx[e[0]] + (sx[e[1]] - sx[e[0]]) * signalAt[i];
            float y = sy[e[0]] + (sy[e[1]] - sy[e[0]]) * signalAt[i];
            p.setColor(0x38D9B98A);
            cv.drawCircle(x, y, 6 * d, p);
            p.setColor(0xFFD9B98A);
            cv.drawCircle(x, y, 2 * d, p);
        }
    }
}
