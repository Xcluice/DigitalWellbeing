package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;

/**
 * Pure-native Material 3 (Material You / M3 Expressive) surfaces, ink ripples,
 * emphasized motion curves, and container-transform transitions.
 * Strictly honors the active Themes.T palette without altering any theme.
 */
final class M3 {
    private M3() {}

    /** Official M3 Emphasized Decelerate & Standard easing curves. */
    static final PathInterpolator EMPHASIZED_DECEL = new PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f);
    static final PathInterpolator STANDARD = new PathInterpolator(0.2f, 0.0f, 0.0f, 1.0f);

    static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    /** Softly blends tint over base (ratio 0..1) for M3 tonal containers. */
    static int blend(int base, int tint, float ratio) {
        float inv = 1f - ratio;
        int r = (int) (Color.red(base) * inv + Color.red(tint) * ratio);
        int g = (int) (Color.green(base) * inv + Color.green(tint) * ratio);
        int b = (int) (Color.blue(base) * inv + Color.blue(tint) * ratio);
        return Color.rgb(r, g, b);
    }

    /** M3 ink ripple color tuned for light vs. dark themes. */
    static int rippleColor(Themes.T th, int accent) {
        int base = accent != 0 ? accent : th.text;
        return withAlpha(base, th.light ? 0x26 : 0x33);
    }

    /** Rounded shape drawable wrapped in a bounded M3 ink RippleDrawable. */
    static Drawable rippleRounded(int fillColor, int strokeColor, int strokePx,
                                  float radiusPx, int rippleCol) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(fillColor);
        content.setCornerRadius(radiusPx);
        if (strokePx > 0 && strokeColor != 0) content.setStroke(strokePx, strokeColor);

        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);

        return new RippleDrawable(ColorStateList.valueOf(rippleCol), content, mask);
    }

    /** Bounded circular M3 ink ripple for icon buttons (back, prev, next, hourglass). */
    static Drawable rippleCircle(int fillColor, int rippleCol) {
        GradientDrawable content = null;
        if (fillColor != 0) {
            content = new GradientDrawable();
            content.setShape(GradientDrawable.OVAL);
            content.setColor(fillColor);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);
        return new RippleDrawable(ColorStateList.valueOf(rippleCol), content, mask);
    }

    /** M3 tonal pill button (e.g. Settings, App info, Open settings). */
    static Drawable tonalPill(Themes.T th, int accent, float radiusPx, int strokePx) {
        int fill = blend(th.sheet, accent, th.light ? 0.14f : 0.16f);
        int stroke = withAlpha(accent, th.light ? 0x38 : 0x44);
        return rippleRounded(fill, stroke, strokePx, radiusPx, rippleColor(th, accent));
    }

    /** M3 surface card with subtle hairline border and bounded ink ripple. */
    static Drawable surfaceCard(Themes.T th, int accent, float radiusPx, int strokePx) {
        return rippleRounded(th.sheet, rimColor(th), strokePx, radiusPx, rippleColor(th, accent));
    }

    /** M3 non-interactive surface container (hero card, chart card). */
    static GradientDrawable container(Themes.T th, float radiusPx, int strokePx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(th.sheet);
        g.setCornerRadius(radiusPx);
        if (strokePx > 0) g.setStroke(strokePx, rimColor(th));
        return g;
    }

    /** Lit edge: a white hairline on dark themes so black shadows still separate the card. */
    static int rimColor(Themes.T th) {
        return th.light ? withAlpha(th.div, 0x99) : 0x33FFFFFF;
    }

    /**
     * Apple-style floating card: a deep, soft, black spot + ambient shadow that lifts
     * the surface off the page. Shadow is pure black so the palette stays monochrome.
     */
    static void lift(final View v, final float radiusPx, final float elevPx, boolean light) {
        v.setElevation(elevPx);
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        if (Build.VERSION.SDK_INT >= 28) {
            int shadow = light ? 0x73000000 : 0xE6000000;
            v.setOutlineAmbientShadowColor(shadow);
            v.setOutlineSpotShadowColor(shadow);
        }
    }

    /** Springy press: the card dips to 0.96 and rebounds with overshoot. Never consumes touches. */
    static void pressSpring(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().cancel();
                        view.animate().scaleX(0.96f).scaleY(0.96f)
                                .setDuration(120).setInterpolator(STANDARD).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().cancel();
                        view.animate().scaleX(1f).scaleY(1f).setDuration(460)
                                .setInterpolator(new OvershootInterpolator(1.6f)).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    /** M3 modal bottom sheet background (28dp top corners). */
    static GradientDrawable sheetBg(Themes.T th, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(th.sheet);
        g.setCornerRadii(new float[]{radiusPx, radiusPx, radiusPx, radiusPx, 0, 0, 0, 0});
        return g;
    }

    /** Records tapped card bounds in the Intent for M3 Container Transform. */
    static void putOrigin(Intent i, View origin) {
        if (origin == null) return;
        int[] loc = new int[2];
        origin.getLocationOnScreen(loc);
        i.putExtra("m3_x", loc[0]);
        i.putExtra("m3_y", loc[1]);
        i.putExtra("m3_w", origin.getWidth());
        i.putExtra("m3_h", origin.getHeight());
    }

    /**
     * Runs an M3 Container Transform reveal on the destination Activity's root view,
     * smoothly morphing from the tapped card's screen position and scale to full screen.
     */
    static void attachContainerTransform(final Activity a, final View root) {
        Intent i = a.getIntent();
        if (i == null || !i.hasExtra("m3_y")) return;
        final int oy = i.getIntExtra("m3_y", 0);
        final int oh = i.getIntExtra("m3_h", 0);
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                root.getViewTreeObserver().removeOnPreDrawListener(this);
                int h = root.getHeight();
                if (h <= 0) return true;
                float centerY = oy + oh * 0.5f;
                float startTransY = Math.max(-h * 0.25f, Math.min(h * 0.25f, (centerY - h * 0.5f) * 0.35f));
                root.setPivotX(root.getWidth() * 0.5f);
                root.setPivotY(Math.max(0f, Math.min(h, centerY)));
                root.setScaleX(0.92f);
                root.setScaleY(0.92f);
                root.setTranslationY(startTransY);
                root.setAlpha(0.0f);
                root.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(320)
                        .setInterpolator(EMPHASIZED_DECEL)
                        .withLayer()
                        .start();
                return true;
            }
        });
    }
}
