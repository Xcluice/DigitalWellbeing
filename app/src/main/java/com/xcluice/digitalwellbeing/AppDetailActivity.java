package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class AppDetailActivity extends Activity {
    private Themes.T th;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String pkg = "", label = "";
    private int uid = -1;
    private int color = 0xFF8AB4F8, accent;
    private Calendar day;
    private float d;
    private TextView liveHeroTv, dataHeroTv, totalTv, opensTv, peakTv, dateTv;
    private ImageView prev, next;
    private HourChart chart;
    private TextView bgTv, bgSub, fgTv, lastTv, mobNote;

    private long prevUidBytes = -1, prevTickMs = 0;
    private boolean tickerOn = false;
    private final Runnable liveTicker = new Runnable() {
        @Override public void run() {
            if (!tickerOn) return;
            tickLive();
            ui.postDelayed(this, 1000L);
        }
    };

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
        d = getResources().getDisplayMetrics().density;
        accent = Usage.accent(this);
        String p = getIntent().getStringExtra("pkg");
        pkg = p == null ? "" : p;
        day = Calendar.getInstance();
        day.setTimeInMillis(getIntent().getLongExtra("day", System.currentTimeMillis()));
        day = Usage.midnight(day);

        PackageManager pm = getPackageManager();
        Drawable icon = null;
        label = pkg;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            uid = ai.uid;
            label = String.valueOf(pm.getApplicationLabel(ai));
            icon = pm.getApplicationIcon(ai);
            color = MainActivity.dominant(pm.getApplicationIcon(ai));
        } catch (Exception ignored) {}

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(8), dp(4), dp(12), dp(4));
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setColorFilter(accent);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setBackground(M3.rippleCircle(0, M3.rippleColor(th, accent)));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        Fx.press(back);
        topBar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        ScrollView sv = new StretchScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(4), dp(16), dp(40));
        sv.addView(col, new LinearLayout.LayoutParams(-1, -2));

        // M3 Hero Card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(20), dp(18), dp(20), dp(18));
        hero.setBackground(M3.container(th, dp(26), dp(1)));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ic = new ImageView(this);
        if (icon != null) ic.setImageDrawable(icon);
        head.addView(ic, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView name = tv(label, 21, th.text);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1f);
        np.leftMargin = dp(14);
        head.addView(name, np);
        hero.addView(head);

        // Metrics row: [GlassWire live KB/s]  [Data used]  [App time used]
        LinearLayout metricRow = new LinearLayout(this);
        metricRow.setOrientation(LinearLayout.HORIZONTAL);
        metricRow.setGravity(Gravity.CENTER_VERTICAL);

        liveHeroTv = tv("0 KB/s", 12, th.sub);
        liveHeroTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        liveHeroTv.setPadding(dp(9), dp(5), dp(9), dp(5));
        GradientDrawable lbg = new GradientDrawable();
        lbg.setColor(M3.blend(th.bg, accent, th.light ? 0.08f : 0.12f));
        lbg.setCornerRadius(dp(14));
        liveHeroTv.setBackground(lbg);
        LinearLayout.LayoutParams lhp = new LinearLayout.LayoutParams(-2, -2);
        lhp.rightMargin = dp(8);
        metricRow.addView(liveHeroTv, lhp);

        dataHeroTv = tv("0 KB", 15, th.text);
        dataHeroTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        dataHeroTv.setPadding(dp(12), dp(6), dp(12), dp(6));
        dataHeroTv.setBackground(M3.rippleRounded(
                M3.blend(th.bg, accent, th.light ? 0.12f : 0.16f),
                M3.withAlpha(accent, 0x44), dp(1), dp(16), M3.rippleColor(th, accent)));
        metricRow.addView(dataHeroTv);

        totalTv = tv("", 26, accent);
        totalTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = dp(12);
        metricRow.addView(totalTv, tp);

        LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(-1, -2);
        mrp.topMargin = dp(18);
        hero.addView(metricRow, mrp);

        opensTv = tv("", 13.5f, th.sub);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, -2);
        op.topMargin = dp(10);
        hero.addView(opensTv, op);
        peakTv = tv("", 13.5f, th.sub);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
        pp.topMargin = dp(4);
        hero.addView(peakTv, pp);
        col.addView(hero);

        // M3 Hourly Chart Card
        LinearLayout chartCard = new LinearLayout(this);
        chartCard.setOrientation(LinearLayout.VERTICAL);
        chartCard.setPadding(dp(16), dp(16), dp(16), dp(10));
        chartCard.setBackground(M3.container(th, dp(26), dp(1)));
        M3.lift(chartCard, dp(26), dp(20), th.light);
        TextView ht = tv("Hourly usage", 14, th.sub);
        ht.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chartCard.addView(ht);
        chart = new HourChart(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(8);
        chartCard.addView(chart, cp);

        FrameLayout dr = new FrameLayout(this);
        dateTv = tv("", 15, th.text);
        dateTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        dr.addView(dateTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        prev = arrow(R.drawable.ic_prev);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.START | Gravity.CENTER_VERTICAL);
        pl.leftMargin = dp(12);
        dr.addView(prev, pl);
        next = arrow(R.drawable.ic_next);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.END | Gravity.CENTER_VERTICAL);
        nl.rightMargin = dp(12);
        dr.addView(next, nl);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveDay(-1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { moveDay(1); }
        });
        LinearLayout.LayoutParams drp = new LinearLayout.LayoutParams(-1, dp(46));
        drp.topMargin = dp(8);
        chartCard.addView(dr, drp);

        LinearLayout.LayoutParams chp = new LinearLayout.LayoutParams(-1, -2);
        chp.topMargin = dp(14);
        col.addView(chartCard, chp);

        // M3 Data & Background Card
        TextView bt = tv("Background activity", 13.5f, th.sub);
        bt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams btp = new LinearLayout.LayoutParams(-2, -2);
        btp.topMargin = dp(20);
        btp.leftMargin = dp(6);
        col.addView(bt, btp);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(M3.container(th, dp(24), dp(1)));
        bgTv = tv("\u2026", 17, th.text);
        bgTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(bgTv);
        bgSub = tv("", 13, th.sub);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(-2, -2);
        l1.topMargin = dp(4);
        card.addView(bgSub, l1);
        fgTv = tv("", 14, th.text);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(-2, -2);
        l2.topMargin = dp(12);
        card.addView(fgTv, l2);
        lastTv = tv("", 14, th.text);
        LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(-2, -2);
        l3.topMargin = dp(8);
        card.addView(lastTv, l3);
        mobNote = tv("Tap to include mobile data", 13, accent);
        mobNote.setVisibility(View.GONE);
        mobNote.setPadding(0, dp(8), 0, dp(4));
        mobNote.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (android.os.Build.VERSION.SDK_INT < 29) {
                    requestPermissions(new String[]{"android.permission.READ_PHONE_STATE"}, 9);
                }
            }
        });
        LinearLayout.LayoutParams l4 = new LinearLayout.LayoutParams(-2, -2);
        l4.topMargin = dp(6);
        card.addView(mobNote, l4);
        LinearLayout.LayoutParams cdp = new LinearLayout.LayoutParams(-1, -2);
        cdp.topMargin = dp(8);
        col.addView(card, cdp);

        TextView foot = tv("Data the app used while it was not on screen. Android does not share other apps' battery or CPU use.", 12, th.sub);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-2, -2);
        fp.topMargin = dp(8);
        fp.leftMargin = dp(6);
        fp.rightMargin = dp(6);
        col.addView(foot, fp);

        TextView info = tv("App info", 14, accent);
        info.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        info.setGravity(Gravity.CENTER);
        info.setPadding(dp(26), dp(12), dp(26), dp(12));
        info.setBackground(M3.tonalPill(th, accent, dp(24), dp(1)));
        Fx.press(info);
        info.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
                } catch (Exception ignored) {}
            }
        });
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, -2);
        ip.gravity = Gravity.CENTER_HORIZONTAL;
        ip.topMargin = dp(26);
        col.addView(info, ip);

        setContentView(root);
        M3.attachContainerTransform(this, root);
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        startTicker();
    }

    @Override
    protected void onPause() {
        stopTicker();
        super.onPause();
    }

    private void startTicker() {
        if (tickerOn || uid < 0) return;
        tickerOn = true;
        prevUidBytes = NetUsage.uidBytesNow(uid);
        prevTickMs = SystemClock.elapsedRealtime();
        ui.removeCallbacks(liveTicker);
        ui.postDelayed(liveTicker, 1000L);
    }

    private void stopTicker() {
        tickerOn = false;
        ui.removeCallbacks(liveTicker);
    }

    private void tickLive() {
        if (liveHeroTv == null || uid < 0 || !isToday()) return;
        long now = SystemClock.elapsedRealtime();
        double sec = prevTickMs > 0 && now > prevTickMs ? (now - prevTickMs) / 1000.0 : 1.0;
        long cur = NetUsage.uidBytesNow(uid);
        long bps = 0L;
        if (cur >= 0) {
            if (prevUidBytes >= 0 && cur >= prevUidBytes) bps = (long) ((cur - prevUidBytes) / sec);
            prevUidBytes = cur;
        }
        prevTickMs = now;
        liveHeroTv.setText(NetUsage.fmtRate(bps));
        liveHeroTv.setTextColor(bps > 0 ? accent : th.sub);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        load();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.fade_in, R.anim.slide_out_right);
    }

    private ImageView arrow(int res) {
        ImageView i = new ImageView(this);
        i.setImageResource(res);
        i.setColorFilter(accent);
        i.setPadding(dp(8), dp(8), dp(8), dp(8));
        i.setBackground(M3.rippleCircle(0, M3.rippleColor(th, accent)));
        Fx.press(i);
        return i;
    }

    private boolean isToday() {
        return day.getTimeInMillis() >= Usage.midnight(Calendar.getInstance()).getTimeInMillis();
    }

    private void moveDay(int delta) {
        Calendar n = (Calendar) day.clone();
        n.add(Calendar.DAY_OF_YEAR, delta);
        if (n.getTimeInMillis() > Usage.midnight(Calendar.getInstance()).getTimeInMillis()) return;
        day = n;
        load();
    }

    private static String hourName(int h) {
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return h12 + (h < 12 ? " AM" : " PM");
    }

    private void load() {
        final long start = day.getTimeInMillis();
        boolean today = isToday();
        dateTv.setText(today ? "Today" : new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(day.getTime()));
        next.setVisibility(today ? View.INVISIBLE : View.VISIBLE);
        if (liveHeroTv != null) liveHeroTv.setVisibility(today && uid >= 0 ? View.VISIBLE : View.GONE);
        new Thread(new Runnable() {
            @Override public void run() {
                final Usage.Detail det = Usage.detail(AppDetailActivity.this, pkg, start);
                final NetUsage.R net = NetUsage.query(AppDetailActivity.this, pkg, start, start + 86400000L);
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (start != day.getTimeInMillis()) return;
                        long total = 0;
                        int peak = -1;
                        long best = 0;
                        for (int i = 0; i < 24; i++) {
                            total += det.hours[i];
                            if (det.hours[i] > best) { best = det.hours[i]; peak = i; }
                        }
                        dataHeroTv.setText(NetUsage.fmtCompact(net.total()));
                        totalTv.setText(Usage.fmtTotal(total));
                        opensTv.setText(det.opens == 1 ? "Opened 1 time" : "Opened " + det.opens + " times");
                        peakTv.setText(peak < 0 ? "No usage this day"
                                : "Busiest hour: " + hourName(peak) + " \u00b7 " + Usage.fmtTotal(best));
                        chart.set(det.hours, color);
                        bgTv.setText(NetUsage.fmt(net.bg()) + " in the background");
                        bgSub.setText("Wi\u2011Fi " + NetUsage.fmt(net.wifiBg) + "  \u00b7  Mobile "
                                + (net.mobileDenied ? "not allowed" : NetUsage.fmt(net.mobBg)));
                        fgTv.setText("While open: " + NetUsage.fmt(net.fg()));
                        lastTv.setText("Last used: " + (det.lastEnd > 0
                                ? new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new java.util.Date(det.lastEnd))
                                : "\u2014"));
                        mobNote.setVisibility(net.mobileDenied ? View.VISIBLE : View.GONE);
                    }
                });
            }
        }).start();
    }
}
