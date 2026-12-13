package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Insights: immersive card deck on OLED black with level card, bento highlights, weekly capsules, and 12-week map. */
public class InsightsActivity extends Activity {
    private Ui k;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.window(this, Ui.BG);
        k = new Ui(this);

        int[] days = new int[84];
        int best = 0, weekSum = 0;
        for (int i = 0; i < days.length; i++) {
            days[i] = Study.studied(this, Study.day(i));
            best = Math.max(best, days[i]);
            if (i < 7) weekSum += days[i];
        }
        int[] week = new int[7];
        String[] labels = new String[7];
        for (int i = 0; i < 7; i++) {
            week[i] = days[6 - i];
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_YEAR, i - 6);
            labels[i] = new SimpleDateFormat("EEEEE", Locale.getDefault()).format(day.getTime());
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(new Ui.AuroraBg(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = k.column();
        col.setPadding(k.dp(16), k.topPad(6), k.dp(16), k.dp(34));

        // Floating top bar card
        LinearLayout topBar = k.line();
        topBar.setPadding(k.dp(12), k.dp(10), k.dp(16), k.dp(10));
        topBar.setBackground(k.cardBg(22, Ui.LINE));
        topBar.setElevation(k.dp(4));
        FrameLayout back = new FrameLayout(this);
        back.setBackground(k.outline(Ui.RAISED, Ui.LINE, 18));
        back.addView(new Ui.Icon(this, Ui.BACK, Ui.TEXT, 18));
        back.setContentDescription("Back");
        k.tap(back, new Runnable() {
            @Override public void run() { finish(); }
        });
        topBar.addView(back, new LinearLayout.LayoutParams(k.dp(36), k.dp(36)));
        TextView title = k.light("Insights", 22);
        title.setPadding(k.dp(14), 0, 0, 0);
        topBar.addView(title, k.weight(0));
        col.addView(topBar);

        int total = Study.total(this), level = StudyRules.level(total), streak = Study.streak(this);

        // Hero level card
        LinearLayout head = k.glowCard(Ui.BLUE);
        LinearLayout lvlTop = k.line();
        lvlTop.addView(k.pillBadge("Level " + level, Ui.BLUE));
        head.addView(lvlTop);
        head.addView(k.light(StudyRules.levelName(level), 32), k.margin(12));
        StudyViews.Bar bar = new StudyViews.Bar(this, Ui.LINE_SOFT, Ui.BLUE, Ui.CYAN);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, k.dp(6));
        bp.topMargin = k.dp(16);
        head.addView(bar, bp);
        bar.set(StudyRules.levelProgress(total));
        head.addView(k.text(fmt(StudyRules.toNextLevel(total)) + " to level " + (level + 1), 13, Ui.MUTED),
                k.margin(10));
        col.addView(head, k.margin(12));

        // 2-Column Bento highlights
        col.addView(k.row(
                stat("Streak", streak + (streak == 1 ? " day" : " days"), Ui.SAGE),
                stat("Best day", fmt(best), Ui.GOLD)), k.margin(12));

        // This week card
        LinearLayout wk = k.card();
        LinearLayout top = k.line();
        top.addView(k.label("This week"), k.weight(0));
        top.addView(k.medium(fmt(weekSum), 13, Ui.BLUE));
        wk.addView(top);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, k.dp(146));
        wp.topMargin = k.dp(18);
        wk.addView(new StudyViews.Week(this, week, labels, Study.target(this)), wp);
        col.addView(wk, k.margin(12));

        // 12-week activity map card
        LinearLayout hm = k.card();
        LinearLayout hmTop = k.line();
        hmTop.addView(k.label("12 weeks"), k.weight(0));
        hmTop.addView(k.text("84 days", 12, Ui.MUTED));
        hm.addView(hmTop);
        hm.addView(new StudyViews.Heat(this, days, Study.target(this)), k.margin(14));
        col.addView(hm, k.margin(12));

        // All-time total card
        col.addView(stat("All-time total", fmt(total), Ui.BLUE), k.margin(12));

        ScrollView sv = new StretchScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(col);
        root.addView(sv);
        setContentView(root);
        for (int i = 0; i < col.getChildCount(); i++) Fx.rise(col.getChildAt(i), k.dp(24), i * 75L, 420);
    }

    private View stat(String name, String value, int accent) {
        LinearLayout c = k.glowCard(accent);
        LinearLayout h = k.line();
        h.addView(k.label(name), k.weight(0));
        View dot = new View(this);
        dot.setBackground(k.round(accent, 3));
        h.addView(dot, new LinearLayout.LayoutParams(k.dp(6), k.dp(6)));
        c.addView(h);
        c.addView(k.light(value, 28), k.margin(10));
        return c;
    }

    private static String fmt(int min) { return Usage.fmtShort(min * 60000L); }
}
