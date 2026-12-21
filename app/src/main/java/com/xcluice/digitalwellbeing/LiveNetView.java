package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * GlassWire-style live network throughput bar:
 * real-time scrolling area waveform + live KB/s readout + ↓/↑ breakdown.
 * Adapts to the active Themes.T and user accent color.
 */
final class LiveNetView extends LinearLayout {
    private static final int SAMPLES = 28;

    private final Themes.T th;
    private int accent;
    private final float d;
    private final TextView rateTv, splitTv;
    private final PulseDot dot;
    private final Sparkline graph;

    LiveNetView(Context c, Themes.T th, int accent) {
        super(c);
        this.th = th;
        this.accent = accent;
        this.d = c.getResources().getDisplayMetrics().density;

        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(14), dp(9), dp(14), dp(9));
        updateBg();

        dot = new PulseDot(c, accent);
        addView(dot, new LayoutParams(dp(10), dp(10)));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(VERTICAL);
        LayoutParams tlp = new LayoutParams(-2, -2);
        tlp.leftMargin = dp(9);

        rateTv = new TextView(c);
        rateTv.setText("0 KB/s");
        rateTv.setTextSize(14);
        rateTv.setTextColor(accent);
        rateTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        rateTv.setIncludeFontPadding(false);
        texts.addView(rateTv);

        splitTv = new TextView(c);
        splitTv.setText("↓ 0 KB/s  ↑ 0 KB/s");
        splitTv.setTextSize(10.5f);
        splitTv.setTextColor(th.sub);
        splitTv.setIncludeFontPadding(false);
        LayoutParams slp = new LayoutParams(-2, -2);
        slp.topMargin = dp(2);
        texts.addView(splitTv, slp);
        addView(texts, tlp);

        graph = new Sparkline(c, th, accent);
        LayoutParams glp = new LayoutParams(0, dp(28), 1f);
        glp.leftMargin = dp(14);
        addView(graph, glp);
    }

    private int dp(float v) { return (int) (v * d + 0.5f); }

    private void updateBg() {
        int fill = M3.blend(th.bg, accent, th.light ? 0.08f : 0.11f);
        int stroke = M3.withAlpha(accent, th.light ? 0x33 : 0x3A);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), stroke);
        setBackground(g);
    }

    void setAccent(int acc) {
        this.accent = acc;
        rateTv.setTextColor(acc);
        dot.setColor(acc);
        graph.setAccent(acc);
        updateBg();
    }

    void pushSample(long rxBps, long txBps) {
        long total = Math.max(0L, rxBps) + Math.max(0L, txBps);
        rateTv.setText(NetUsage.fmtRate(total));
        splitTv.setText("↓ " + NetUsage.fmtRate(rxBps) + "  ↑ " + NetUsage.fmtRate(txBps));
        dot.setActive(total > 0);
        graph.push(rxBps, txBps);
    }

    private static final class PulseDot extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int color;
        private boolean active;
        private float ph;
        private ValueAnimator anim;

        PulseDot(Context c, int color) {
            super(c);
            this.color = color;
        }

        void setColor(int c) { this.color = c; invalidate(); }

        void setActive(boolean on) { this.active = on; }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1800);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    ph = (Float) a.getAnimatedValue();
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
            float cx = getWidth() * 0.5f, cy = getHeight() * 0.5f;
            float r = Math.min(cx, cy);
            if (active) {
                p.setColor(color);
                p.setAlpha((int) ((1f - ph) * 140));
                cv.drawCircle(cx, cy, r * (0.45f + ph * 0.55f), p);
            }
            p.setColor(color);
            p.setAlpha(active ? 255 : 130);
            cv.drawCircle(cx, cy, r * 0.45f, p);
        }
    }

    /** Allocation-free GlassWire-style live dual-layer area sparkline. */
    private static final class Sparkline extends View {
        private final float d;
        private final Themes.T th;
        private int accent;
        private final long[] rxBuf = new long[SAMPLES];
        private final long[] txBuf = new long[SAMPLES];
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint txPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path linePath = new Path();
        private final Path fillPath = new Path();
        private final Path txPath = new Path();
        private float smoothPeak = 16 * 1024f; // 16 KB/s floor so idle stays calm

        Sparkline(Context c, Themes.T th, int accent) {
            super(c);
            this.th = th;
            this.accent = accent;
            this.d = c.getResources().getDisplayMetrics().density;
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(1.8f * d);
            linePaint.setStrokeCap(Paint.Cap.ROUND);
            linePaint.setStrokeJoin(Paint.Join.ROUND);
            txPaint.setStyle(Paint.Style.STROKE);
            txPaint.setStrokeWidth(1.2f * d);
            txPaint.setStrokeCap(Paint.Cap.ROUND);
            fillPaint.setStyle(Paint.Style.FILL);
            basePaint.setStyle(Paint.Style.STROKE);
            basePaint.setStrokeWidth(d);
            basePaint.setColor(M3.withAlpha(th.grid, 0x55));
            applyColors(getHeight());
        }

        void setAccent(int acc) {
            this.accent = acc;
            applyColors(getHeight());
            invalidate();
        }

        private void applyColors(int h) {
            linePaint.setColor(accent);
            txPaint.setColor(M3.withAlpha(th.text, 0x77));
            int gradH = Math.max(1, h);
            fillPaint.setShader(new LinearGradient(
                    0, 0, 0, gradH,
                    M3.withAlpha(accent, th.light ? 0x55 : 0x66),
                    M3.withAlpha(accent, 0x04),
                    Shader.TileMode.CLAMP));
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            applyColors(h);
        }

        void push(long rx, long tx) {
            System.arraycopy(rxBuf, 1, rxBuf, 0, SAMPLES - 1);
            System.arraycopy(txBuf, 1, txBuf, 0, SAMPLES - 1);
            rxBuf[SAMPLES - 1] = Math.max(0L, rx);
            txBuf[SAMPLES - 1] = Math.max(0L, tx);
            long max = 8 * 1024L;
            for (int i = 0; i < SAMPLES; i++) {
                long v = rxBuf[i] + txBuf[i];
                if (v > max) max = v;
            }
            smoothPeak += (max - smoothPeak) * 0.35f;
            if (smoothPeak < 8 * 1024f) smoothPeak = 8 * 1024f;
            invalidate();
        }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float padTop = 3 * d, padBot = 2 * d;
            float base = h - padBot;
            float usable = Math.max(1f, base - padTop);
            cv.drawLine(0, base, w, base, basePaint);

            float step = w / (float) (SAMPLES - 1);
            linePath.reset();
            fillPath.reset();
            txPath.reset();
            for (int i = 0; i < SAMPLES; i++) {
                float x = i * step;
                float frac = Math.min(1f, (rxBuf[i] + txBuf[i]) / smoothPeak);
                float y = base - frac * usable;
                float txFrac = Math.min(1f, txBuf[i] / smoothPeak);
                float ty = base - txFrac * usable;
                if (i == 0) {
                    linePath.moveTo(x, y);
                    fillPath.moveTo(x, base);
                    fillPath.lineTo(x, y);
                    txPath.moveTo(x, ty);
                } else {
                    float px = (i - 1) * step;
                    float mx = (px + x) * 0.5f;
                    float pFrac = Math.min(1f, (rxBuf[i - 1] + txBuf[i - 1]) / smoothPeak);
                    float py = base - pFrac * usable;
                    linePath.cubicTo(mx, py, mx, y, x, y);
                    fillPath.cubicTo(mx, py, mx, y, x, y);
                    float pTxFrac = Math.min(1f, txBuf[i - 1] / smoothPeak);
                    float pty = base - pTxFrac * usable;
                    txPath.cubicTo(mx, pty, mx, ty, x, ty);
                }
            }
            fillPath.lineTo(w, base);
            fillPath.close();
            cv.drawPath(fillPath, fillPaint);
            cv.drawPath(txPath, txPaint);
            cv.drawPath(linePath, linePaint);
        }
    }
}
