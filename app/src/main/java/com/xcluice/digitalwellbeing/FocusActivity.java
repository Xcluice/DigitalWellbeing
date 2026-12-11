package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Full-screen focus session on black. The neural field wakes up as time passes. Ending early needs a
 * three second hold. Afterwards a short breathing break runs.
 */
public class FocusActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Noise noise = new Noise();
    private boolean wantNoise, resting;
    private NeuralView field;
    private TextView clock, hint, noisy, quiet;
    private HoldButton end;
    private LinearLayout sounds, bottom;
    private TextView head;
    private Breather breather;
    private Ui k;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long left = Study.focusLeft(FocusActivity.this);
            if (!Study.focusRunning(FocusActivity.this) || left == 0) {
                finishSession();
                return;
            }
            long s = (left + 999) / 1000;
            clock.setText(String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60));
            field.setLit(1f - left / (Study.focusPlanned(FocusActivity.this) * 60000f));
            ui.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        k = new Ui(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Ui.window(this, 0xFF000000);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        field = new NeuralView(this, true);
        root.addView(field, new FrameLayout.LayoutParams(-1, -1));

        head = k.label("Deep focus \u00b7 apps locked");
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hp.topMargin = k.dp(34);
        root.addView(head, hp);

        LinearLayout mid = k.column();
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        clock = k.light("", 72);
        mid.addView(clock, new LinearLayout.LayoutParams(-2, -2));
        hint = k.text(Study.focusTitle(this), 13, Ui.MUTED);
        hint.setGravity(Gravity.CENTER);
        hint.setMaxWidth(k.dp(240));
        hint.setPadding(0, k.dp(10), 0, 0);
        mid.addView(hint, new LinearLayout.LayoutParams(-2, -2));
        root.addView(mid, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        breather = new Breather(this);
        breather.setVisibility(View.GONE);
        root.addView(breather, new FrameLayout.LayoutParams(-1, -1));

        bottom = k.column();
        noisy = k.chip("Brown noise", new Runnable() {
            @Override public void run() { setNoise(true); }
        });
        quiet = k.chip("Silence", new Runnable() {
            @Override public void run() { setNoise(false); }
        });
        k.select(quiet, true);
        sounds = k.row(noisy, quiet);
        bottom.addView(sounds);
        end = new HoldButton(this);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, k.dp(54));
        ep.topMargin = k.dp(10);
        bottom.addView(end, ep);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bp.setMargins(k.dp(22), 0, k.dp(22), k.dp(26));
        root.addView(bottom, bp);
        setContentView(root);
        Fx.rise(mid, k.dp(40), 0, 700);
        Fx.rise(bottom, k.dp(60), 250, 600);
    }

    @Override
    protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        if (wantNoise) noise.start();
        if (!resting) tick.run();
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(tick);
        noise.stop();
        super.onPause();
    }

    private void setNoise(boolean on) {
        wantNoise = on;
        if (on) noise.start();
        else noise.stop();
        k.select(noisy, on);
        k.select(quiet, !on);
    }

    /** Time is up, or the hold-to-end button finished: count it and move on to the breathing break. */
    private void finishSession() {
        ui.removeCallbacks(tick);
        if (resting) return;
        Study.endFocus(this);
        noise.stop();
        wantNoise = false;
        long[] r = peekResult();
        if (r == null) {
            finish();
            return;
        }
        resting = true;
        getWindow().getDecorView().performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        field.setLit(1f);
        field.animate().alpha(0.25f).setDuration(900).start();
        clock.setText(r[0] + " min");
        clock.setTextSize(44);
        head.setText("Session complete");
        hint.setText("counted · breathe for a moment");
        ((View) clock.getParent()).setTranslationY(-k.dp(210));
        breather.setVisibility(View.VISIBLE);
        Fx.rise(breather, k.dp(30), 0, 700);
        sounds.setVisibility(View.GONE);
        end.setVisibility(View.GONE);
        bottom.addView(k.button("Continue", true, new Runnable() {
            @Override public void run() { finish(); }
        }));
    }

    /** Reads the waiting result but leaves it for the home screen, which celebrates it. */
    private long[] peekResult() {
        int m = getSharedPreferences("study", MODE_PRIVATE).getInt("r_min", 0);
        return m == 0 ? null : new long[]{m};
    }

    /** Fills while held; ends the session when full. */
    private class HoldButton extends View {
        private static final long NEED = 3000;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private long downAt;

        HoldButton(Context c) { super(c); }

        private final Runnable done = new Runnable() {
            @Override public void run() {
                downAt = 0;
                finishSession();
            }
        };

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downAt = SystemClock.uptimeMillis();
                    ui.postDelayed(done, NEED);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    downAt = 0;
                    ui.removeCallbacks(done);
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }

        @Override protected void onDraw(Canvas cv) {
            float h = getHeight(), w = getWidth();
            rf.set(1, 1, w - 1, h - 1);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(k.dp(1));
            p.setColor(Ui.LINE);
            cv.drawRoundRect(rf, h / 2, h / 2, p);
            p.setStyle(Paint.Style.FILL);
            if (downAt > 0) {
                float f = Math.min(1f, (SystemClock.uptimeMillis() - downAt) / (float) NEED);
                cv.save();
                cv.clipRect(0, 0, w * f, h);
                p.setColor(0x66D9B98A);
                cv.drawRoundRect(rf, h / 2, h / 2, p);
                cv.restore();
                postInvalidateOnAnimation();
            }
            p.setColor(Ui.MUTED);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(k.dp(14));
            cv.drawText("Hold to end", w / 2, h / 2 + k.dp(5), p);
        }
    }

    /** Box breathing: in 4, hold 4, out 4, hold 4. */
    private class Breather extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator a;
        private float t;

        Breather(Context c) { super(c); }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            a = ValueAnimator.ofFloat(0f, 4f);
            a.setDuration(16000);
            a.setRepeatCount(ValueAnimator.INFINITE);
            a.setInterpolator(new LinearInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (a != null) a.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas cv) {
            int phase = (int) t % 4;
            float f = t - (int) t;
            float ease = (float) (0.5 - 0.5 * Math.cos(Math.PI * f));
            float size = phase == 0 ? ease : phase == 1 ? 1f : phase == 2 ? 1f - ease : 0f;
            float cx = getWidth() / 2f, cy = getHeight() / 2f, base = getWidth() * 0.16f;
            float r = base + base * size;
            for (int i = 3; i >= 1; i--) {
                p.setColor(0xFF9DB5A0);
                p.setAlpha(26 * (4 - i));
                cv.drawCircle(cx, cy, r + i * k.dp(12), p);
            }
            p.setColor(0xFFFFFFFF);
            cv.drawCircle(cx, cy, r, p);
            p.setColor(0xFF000000);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(k.dp(18));
            cv.drawText(phase == 0 ? "Breathe in" : phase == 2 ? "Breathe out" : "Hold", cx, cy + k.dp(6), p);
        }
    }
}
