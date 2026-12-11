package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Level first, then this week, the last twelve weeks, best day and total. */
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

        LinearLayout col = k.column();
        col.setPadding(k.dp(22), k.dp(26), k.dp(22), k.dp(32));
        int total = Study.total(this), level = StudyRules.level(total);

        LinearLayout head = k.column();
        head.addView(k.label("Level " + level));
        head.addView(k.light(StudyRules.levelName(level), 34), k.margin(6));
        StudyViews.Bar bar = new StudyViews.Bar(this, Ui.LINE, StudyViews.AMBER);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, k.dp(4));
        bp.topMargin = k.dp(14);
        head.addView(bar, bp);
        bar.set(StudyRules.levelProgress(total));
        head.addView(k.text(fmt(StudyRules.toNextLevel(total)) + " to level " + (level + 1), 13, Ui.MUTED),
                k.margin(10));
        col.addView(head);

        LinearLayout wk = k.card();
        LinearLayout top = k.line();
        top.addView(k.label("This week"), k.weight(0));
        top.addView(k.text(fmt(weekSum), 13, Ui.TEXT));
        wk.addView(top);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, k.dp(140));
        wp.topMargin = k.dp(18);
        wk.addView(new StudyViews.Week(this, week, labels, Study.target(this)), wp);
        col.addView(wk, k.margin(22));

        LinearLayout hm = k.card();
        hm.addView(k.label("12 weeks"));
        hm.addView(new StudyViews.Heat(this, days, Study.target(this)), k.margin(14));
        col.addView(hm, k.margin(12));

        col.addView(k.row(stat("Best day", fmt(best)), stat("Total", fmt(total))), k.margin(12));

        ScrollView sv = new StretchScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(col);
        setContentView(sv);
        for (int i = 0; i < col.getChildCount(); i++) Fx.rise(col.getChildAt(i), k.dp(30), i * 90L, 450);
    }

    private View stat(String name, String value) {
        LinearLayout c = k.card();
        c.addView(k.label(name));
        c.addView(k.light(value, 28), k.margin(10));
        return c;
    }

    private static String fmt(int min) { return Usage.fmtShort(min * 60000L); }
}
