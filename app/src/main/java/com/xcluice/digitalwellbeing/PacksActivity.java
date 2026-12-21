package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lists app packs: groups of apps that share one daily time limit. */
public class PacksActivity extends Activity {
    private Themes.T th;
    private int accent;
    private float d;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout box;
    private int gen;

    private int dp(float v) { return (int) (v * d + 0.5f); }

    private TextView tv(String s, float sp, int col) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(col);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Themes.get(this);
        Themes.applyWindow(this);
        accent = Usage.accent(this);
        d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(4), dp(16), dp(4));
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setColorFilter(th.text);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setBackground(M3.rippleCircle(0, M3.rippleColor(th, accent)));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        Fx.press(back);
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = tv("App packs", 20, th.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(0, -2, 1f);
        ttlp.leftMargin = dp(4);
        bar.addView(title, ttlp);
        TextView add = tv("New pack", 14, th.bg);
        add.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        add.setGravity(Gravity.CENTER);
        add.setPadding(dp(18), dp(10), dp(18), dp(10));
        add.setBackground(M3.rippleRounded(th.text, 0, 0, dp(22), M3.withAlpha(th.bg, 0x33)));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openEdit(null, v); }
        });
        Fx.press(add);
        bar.addView(add, new LinearLayout.LayoutParams(-2, -2));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        ScrollView sv = new StretchScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(40));
        sv.addView(box, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.fade_in, R.anim.slide_out_right);
    }

    private void openEdit(String id, View origin) {
        Intent i = new Intent(this, PackEditActivity.class);
        if (id != null) i.putExtra("id", id);
        M3.putOrigin(i, origin);
        startActivity(i);
        overridePendingTransition(0, 0);
    }

    private void load() {
        final int g = ++gen;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Usage.Pack> l = Usage.packs(PacksActivity.this);
                Map<String, long[]> m = new HashMap<>();
                if (Usage.hasAccess(PacksActivity.this)) {
                    m = Usage.range(PacksActivity.this,
                            Usage.midnight(Calendar.getInstance()).getTimeInMillis(), 1);
                }
                final Map<String, long[]> mm = m;
                ui.post(new Runnable() {
                    @Override public void run() { if (g == gen) render(l, mm); }
                });
            }
        }).start();
    }

    private void render(List<Usage.Pack> packs, Map<String, long[]> today) {
        box.removeAllViews();
        TextView intro = tv("Group apps and give them one shared daily limit. When the combined time of all of them "
                + "reaches it, every app in the pack locks until midnight.", 13, th.sub);
        intro.setLineSpacing(0, 1.2f);
        intro.setPadding(dp(4), 0, dp(4), 0);
        box.addView(intro, new LinearLayout.LayoutParams(-2, -2));
        fadeIn(intro, 0);

        if (packs.isEmpty()) {
            FrameLayout eh = new FrameLayout(this);
            eh.addView(new Fx.Rings(this, th.grid), new FrameLayout.LayoutParams(-1, -1));
            TextView plus = tv("+", 44, th.text);
            plus.setGravity(Gravity.CENTER);
            eh.addView(plus, new FrameLayout.LayoutParams(-1, -1));
            LinearLayout.LayoutParams ehp = new LinearLayout.LayoutParams(dp(170), dp(170));
            ehp.topMargin = dp(24);
            ehp.gravity = Gravity.CENTER_HORIZONTAL;
            box.addView(eh, ehp);
            Fx.loop(eh, "translationY", -dp(5), dp(5), 1900);
            fadeIn(eh, 1);
            TextView e = tv("No packs yet", 18, th.text);
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-2, -2);
            ep.topMargin = dp(8);
            ep.gravity = Gravity.CENTER_HORIZONTAL;
            box.addView(e, ep);
            TextView e2 = tv("Tap \"New pack\" to create one, for example Social media with a 1 hour limit.", 14, th.sub);
            e2.setGravity(Gravity.CENTER);
            e2.setLineSpacing(0, 1.2f);
            LinearLayout.LayoutParams e2p = new LinearLayout.LayoutParams(-2, -2);
            e2p.topMargin = dp(10);
            e2p.gravity = Gravity.CENTER_HORIZONTAL;
            box.addView(e2, e2p);
            fadeIn(e, 1);
            fadeIn(e2, 2);
            return;
        }
        int idx = 1;
        for (Usage.Pack k : packs) {
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(12);
            box.addView(card(k, Usage.packUsed(k, today), idx), cp);
            idx++;
        }
    }

    private void fadeIn(View v, int idx) {
        v.setAlpha(0f);
        v.setTranslationY(dp(14));
        v.animate().alpha(1f).translationY(0f).setStartDelay(idx * 55L).setDuration(320)
                .setInterpolator(M3.EMPHASIZED_DECEL).start();
    }

    private View card(final Usage.Pack k, long used, int idx) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setBackground(M3.surfaceCard(th, accent, dp(24), dp(1)));
        M3.lift(c, dp(24), dp(16), th.light);
        M3.pressSpring(c);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView nm = tv(k.name, 17, th.text);
        nm.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(tv(Usage.fmtShort(k.limit * 60000L), 14, th.sub));
        c.addView(top);

        TextView apps = tv(k.pkgs.size() == 1 ? "1 app" : k.pkgs.size() + " apps", 13, th.sub);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-2, -2);
        ap.topMargin = dp(4);
        c.addView(apps, ap);

        final long limMs = k.limit * 60000L;
        final float frac = limMs <= 0 ? 0f : Math.min(1f, used / (float) limMs);
        final FrameLayout track = new FrameLayout(this);
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(th.div);
        tg.setCornerRadius(dp(4));
        track.setBackground(tg);
        final View fill = new View(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(accent);
        fg.setCornerRadius(dp(4));
        fill.setBackground(fg);
        track.addView(fill, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams trp = new LinearLayout.LayoutParams(-1, dp(8));
        trp.topMargin = dp(14);
        c.addView(track, trp);

        final int delay = idx * 55 + 140;
        track.post(new Runnable() {
            @Override public void run() {
                final int w = track.getWidth();
                ValueAnimator a = ValueAnimator.ofFloat(0f, frac);
                a.setDuration(650);
                a.setStartDelay(delay);
                a.setInterpolator(M3.EMPHASIZED_DECEL);
                a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override public void onAnimationUpdate(ValueAnimator an) {
                        float f = (float) an.getAnimatedValue();
                        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fill.getLayoutParams();
                        lp.width = f <= 0f ? 0 : Math.max(dp(8), (int) (w * f));
                        fill.setLayoutParams(lp);
                    }
                });
                a.start();
            }
        });

        boolean locked = limMs > 0 && used >= limMs && !Usage.packIgnored(this, k.id);
        String st = locked ? "Locked until midnight"
                : Usage.fmtRow(used) + " used \u00b7 " + Usage.fmtShort(Math.max(0, limMs - used)) + " left";
        TextView stv = tv(st, 13, locked ? th.text : th.sub);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-2, -2);
        stp.topMargin = dp(10);
        c.addView(stv, stp);

        LinearLayout icons = new LinearLayout(this);
        icons.setOrientation(LinearLayout.HORIZONTAL);
        icons.setGravity(Gravity.CENTER_VERTICAL);
        PackageManager pm = getPackageManager();
        int shown = 0;
        for (String p : k.pkgs) {
            if (shown == 7) break;
            try {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(pm.getApplicationIcon(p));
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(30), dp(30));
                if (shown > 0) ip.leftMargin = dp(8);
                icons.addView(iv, ip);
                shown++;
            } catch (Exception ignored) {}
        }
        if (k.pkgs.size() > shown) {
            TextView more = tv("+" + (k.pkgs.size() - shown), 13, th.sub);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, -2);
            mp.leftMargin = dp(10);
            icons.addView(more, mp);
        }
        LinearLayout.LayoutParams icp = new LinearLayout.LayoutParams(-2, -2);
        icp.topMargin = dp(14);
        c.addView(icons, icp);

        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openEdit(k.id, v); }
        });
        Fx.press(c);
        if (locked) Fx.loop(fill, "alpha", 0.45f, 1f, 900);
        else if (frac > 0f) Fx.loop(fill, "alpha", 0.8f, 1f, 1600);
        fadeIn(c, idx);
        return c;
    }
}
