package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Study history: this week, the last twelve weeks, and level progress. */
public class InsightsActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Themes.T th = Themes.get(this);
        Themes.applyWindow(this);
        Ui ui = new Ui(this, th);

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
            Calendar k = Calendar.getInstance();
            k.add(Calendar.DAY_OF_YEAR, i - 6);
            labels[i] = new SimpleDateFormat("EEE", Locale.getDefault()).format(k.getTime());
        }

        LinearLayout col = ui.column();
        col.setPadding(ui.dp(22), ui.dp(26), ui.dp(22), ui.dp(40));
        col.addView(ui.title("Insights", 32));

        int total = Study.total(this), level = StudyRules.level(total);
        LinearLayout lv = ui.card();
        lv.addView(ui.title("Level " + level + " · " + StudyRules.levelName(level), 22));
        StudyViews.Bar bar = new StudyViews.Bar(this, th.div, StudyViews.AMBER);
        lv.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(8)));
        ((LinearLayout.LayoutParams) bar.getLayoutParams()).topMargin = ui.dp(14);
        bar.set(StudyRules.levelProgress(total));
        lv.addView(ui.text(fmt(total) + " studied in total", 13, th.sub), ui.margin(10));
        col.addView(lv, ui.margin(18));

        LinearLayout wk = ui.card();
        wk.addView(ui.text("Last 7 days · " + fmt(weekSum), 14, th.sub));
        wk.addView(new StudyViews.Week(this, th, week, labels, Study.target(this)),
                new LinearLayout.LayoutParams(-1, ui.dp(190)));
        col.addView(wk, ui.margin(14));

        LinearLayout hm = ui.card();
        hm.addView(ui.text("Last 12 weeks · best day " + fmt(best), 14, th.sub));
        hm.addView(new StudyViews.Heat(this, th, days, Study.target(this)), ui.margin(12));
        col.addView(hm, ui.margin(14));

        ScrollView sv = new StretchScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(col);
        setContentView(sv);
        for (int i = 0; i < col.getChildCount(); i++) Fx.rise(col.getChildAt(i), ui.dp(30), i * 90L, 450);
    }

    private static String fmt(int min) { return Usage.fmtShort(min * 60000L); }
}
