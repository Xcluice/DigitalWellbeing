package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Today: immersive card-style layout on OLED black with a Hero 3D focus card, Bento metric cards, Study Planner card, Goal cards, and floating dock. */
public class StudyActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Ui k;
    private FrameLayout root;
    private LinearLayout goalList, warnings;
    private NeuralView orb;
    private TextView dateTv, streakTv, bigTv, ofTv, pctTv, walletTv, examLabel, examTv;
    private TextView planNameTv, planNextTv, planPctTv;
    private StudyViews.Bar heroBar, walletBar, examBar, planBar;
    private long seenIds, lastCheck;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Updater.mustUpdate(this)) {
            openGate();
            return;
        }
        Ui.window(this, Ui.BG);
        k = new Ui(this);

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(new Ui.AuroraBg(this), new FrameLayout.LayoutParams(-1, -1));

        ScrollView sv = new StretchScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = k.column();
        col.setPadding(k.dp(16), k.topPad(6), k.dp(16), k.dp(132));
        sv.addView(col);
        root.addView(sv);

        // Floating Header Card
        LinearLayout headCard = k.line();
        headCard.setPadding(k.dp(16), k.dp(12), k.dp(12), k.dp(12));
        headCard.setBackground(k.cardBg(24, Ui.LINE));
        headCard.setElevation(k.dp(4));

        LinearLayout names = k.column();
        LinearLayout dateRow = k.line();
        dateRow.addView(new Ui.Icon(this, Ui.SPARKLE, Ui.BLUE, 11),
                new LinearLayout.LayoutParams(k.dp(13), k.dp(13)));
        dateTv = k.label("");
        dateTv.setTextColor(Ui.BLUE);
        dateTv.setPadding(k.dp(6), 0, 0, 0);
        dateRow.addView(dateTv);
        names.addView(dateRow);
        names.addView(k.light("Today", 22), k.margin(2));
        headCard.addView(names, k.weight(0));

        LinearLayout streak = k.line();
        streak.setPadding(k.dp(11), 0, k.dp(12), 0);
        streak.setBackground(k.outline(Ui.RAISED, 0x44E2C38E, 18));
        View dot = new View(this);
        dot.setBackground(k.round(Ui.GOLD, 4));
        streak.addView(dot, new LinearLayout.LayoutParams(k.dp(7), k.dp(7)));
        streakTv = k.medium("", 12, Ui.TEXT);
        streakTv.setPadding(k.dp(7), 0, 0, 0);
        streak.addView(streakTv);
        headCard.addView(streak, new LinearLayout.LayoutParams(-2, k.dp(34)));

        FrameLayout gear = new FrameLayout(this);
        gear.setBackground(k.outline(Ui.RAISED, Ui.LINE, 18));
        gear.addView(new Ui.Icon(this, Ui.SETTINGS, Ui.TEXT, 17));
        gear.setContentDescription("Settings");
        k.tap(gear, new Runnable() {
            @Override public void run() { menu(); }
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(k.dp(36), k.dp(36));
        gp.leftMargin = k.dp(8);
        headCard.addView(gear, gp);
        col.addView(headCard);

        warnings = k.column();
        col.addView(warnings);

        // Immersive Hero Focus Card containing the interactive 3D Sphere + daily progress strip
        LinearLayout heroCard = k.column();
        heroCard.setBackground(k.cardBg(30, 0x3D8AB4F8));
        heroCard.setElevation(k.dp(6));
        heroCard.setClipToOutline(true);

        FrameLayout hero = new FrameLayout(this);
        orb = new NeuralView(this, false);
        hero.addView(orb, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout mid = k.column();
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        bigTv = k.light("", 56);
        mid.addView(bigTv, new LinearLayout.LayoutParams(-2, -2));
        ofTv = k.text("", 13, Ui.MUTED);
        ofTv.setPadding(0, k.dp(4), 0, 0);
        mid.addView(ofTv, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout pctPill = k.line();
        pctPill.setPadding(k.dp(11), k.dp(5), k.dp(12), k.dp(5));
        pctPill.setBackground(k.outline(0xCC0F1218, 0x448AB4F8, 16));
        pctPill.addView(new Ui.Icon(this, Ui.SPARKLE, Ui.BLUE, 10),
                new LinearLayout.LayoutParams(k.dp(12), k.dp(12)));
        pctTv = k.medium("0%", 11, Ui.BLUE);
        pctTv.setPadding(k.dp(5), 0, 0, 0);
        pctPill.addView(pctTv);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
        pp.topMargin = k.dp(10);
        mid.addView(pctPill, pp);

        hero.addView(mid, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        heroCard.addView(hero, new LinearLayout.LayoutParams(-1, k.dp(268)));

        // Subtle progress footer inside the Hero Card
        LinearLayout heroFoot = k.column();
        heroFoot.setPadding(k.dp(18), k.dp(4), k.dp(18), k.dp(16));
        heroBar = new StudyViews.Bar(this, Ui.LINE_SOFT, Ui.BLUE, Ui.CYAN);
        heroFoot.addView(heroBar, new LinearLayout.LayoutParams(-1, k.dp(5)));
        heroCard.addView(heroFoot);
        col.addView(heroCard, k.margin(12));

        // 2-Column Bento Stat Cards: Earned time & Next exam
        LinearLayout wallet = k.glowCard(Ui.GOLD);
        LinearLayout wHead = k.line();
        wHead.addView(k.label("Earned time"), k.weight(0));
        View wDot = new View(this);
        wDot.setBackground(k.round(Ui.GOLD, 3));
        wHead.addView(wDot, new LinearLayout.LayoutParams(k.dp(6), k.dp(6)));
        wallet.addView(wHead);
        walletTv = k.light("0 min", 28);
        wallet.addView(walletTv, k.margin(10));
        walletBar = new StudyViews.Bar(this, Ui.LINE_SOFT, Ui.GOLD, 0xFFF2DCB0);
        wallet.addView(walletBar, thin());
        wallet.addView(k.text("Reward apps ›", 11, Ui.MUTED), k.margin(8));
        k.tap(wallet, new Runnable() {
            @Override public void run() { pickApps(); }
        });

        LinearLayout exam = k.glowCard(Ui.BLUE);
        LinearLayout eHead = k.line();
        examLabel = k.label("Exam");
        examLabel.setSingleLine(true);
        examLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        eHead.addView(examLabel, k.weight(0));
        View eDot = new View(this);
        eDot.setBackground(k.round(Ui.BLUE, 3));
        eHead.addView(eDot, new LinearLayout.LayoutParams(k.dp(6), k.dp(6)));
        exam.addView(eHead);
        examTv = k.light("", 28);
        exam.addView(examTv, k.margin(10));
        examBar = new StudyViews.Bar(this, Ui.LINE_SOFT, Ui.BLUE, Ui.IRIS);
        exam.addView(examBar, thin());
        exam.addView(k.text("Countdown ›", 11, Ui.MUTED), k.margin(8));
        k.tap(exam, new Runnable() {
            @Override public void run() { examSheet(); }
        });

        LinearLayout cards = new LinearLayout(this);
        cards.addView(wallet, k.weight(0));
        cards.addView(exam, k.weight(10));
        col.addView(cards, k.margin(12));

        // Study Planner Card
        LinearLayout plannerCard = k.glowCard(Ui.CYAN);
        LinearLayout pHead = k.line();
        FrameLayout pIconBox = new FrameLayout(this);
        pIconBox.setBackground(k.outline(0x1A7BC8D6, 0x447BC8D6, 13));
        pIconBox.addView(new Ui.Icon(this, Ui.PLANNER, Ui.CYAN, 17));
        pHead.addView(pIconBox, new LinearLayout.LayoutParams(k.dp(36), k.dp(36)));

        LinearLayout pWords = k.column();
        pWords.setPadding(k.dp(12), 0, k.dp(8), 0);
        planNameTv = k.medium("Study Planner", 15, Ui.TEXT);
        planNameTv.setSingleLine(true);
        planNameTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        planNextTv = k.text("Multi-day sprint · flashcards & notes", 12, Ui.MUTED);
        planNextTv.setSingleLine(true);
        planNextTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pWords.addView(planNameTv);
        pWords.addView(planNextTv, k.margin(2));
        pHead.addView(pWords, k.weight(0));

        planPctTv = k.medium("0%", 12, Ui.CYAN);
        planPctTv.setPadding(k.dp(10), k.dp(5), k.dp(10), k.dp(5));
        planPctTv.setBackground(k.outline(0x187BC8D6, 0x447BC8D6, 14));
        pHead.addView(planPctTv);
        plannerCard.addView(pHead);

        planBar = new StudyViews.Bar(this, Ui.LINE_SOFT, Ui.CYAN, Ui.SAGE);
        plannerCard.addView(planBar, thin());
        k.tap(plannerCard, new Runnable() {
            @Override public void run() { open(PlannerActivity.class); }
        });
        col.addView(plannerCard, k.margin(12));

        // Goals Deck Card
        LinearLayout goalsDeck = k.card();
        LinearLayout goalHead = k.line();
        goalHead.addView(k.label("Today's goals"), k.weight(0));
        LinearLayout addBtn = k.line();
        addBtn.setPadding(k.dp(12), k.dp(7), k.dp(13), k.dp(7));
        addBtn.setBackground(k.outline(Ui.RAISED, Ui.LINE, 18));
        addBtn.addView(new Ui.Icon(this, Ui.PLUS, Ui.BLUE, 13),
                new LinearLayout.LayoutParams(k.dp(14), k.dp(14)));
        TextView addTxt = k.medium("Add goal", 12, Ui.TEXT);
        addTxt.setPadding(k.dp(5), 0, 0, 0);
        addBtn.addView(addTxt);
        k.tap(addBtn, new Runnable() {
            @Override public void run() { newGoal(); }
        });
        goalHead.addView(addBtn);
        goalsDeck.addView(goalHead);

        goalList = k.column();
        goalsDeck.addView(goalList, k.margin(12));
        col.addView(goalsDeck, k.margin(12));

        // Screen Time Quick-Access Card
        LinearLayout stCard = k.line();
        stCard.setPadding(k.dp(18), k.dp(16), k.dp(18), k.dp(16));
        stCard.setBackground(k.cardBg(24, Ui.LINE));
        stCard.setElevation(k.dp(4));
        LinearLayout stWords = k.column();
        stWords.addView(k.medium("Screen time & app packs", 15, Ui.TEXT));
        stWords.addView(k.text("Inspect daily usage, timers, and locked apps", 12, Ui.MUTED), k.margin(2));
        stCard.addView(stWords, k.weight(0));
        stCard.addView(k.text("›", 22, Ui.BLUE));
        k.tap(stCard, new Runnable() {
            @Override public void run() { open(MainActivity.class); }
        });
        col.addView(stCard, k.margin(12));

        View nav = nav();
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, k.dp(106), Gravity.BOTTOM);
        np.setMargins(k.dp(16), 0, k.dp(16), k.dp(14));
        root.addView(nav, np);
        setContentView(root);

        Fx.rise(headCard, k.dp(18), 0, 420);
        Fx.rise(heroCard, k.dp(28), 70, 620);
        Fx.rise(cards, k.dp(30), 150, 480);
        Fx.rise(plannerCard, k.dp(30), 185, 480);
        Fx.rise(goalsDeck, k.dp(32), 220, 480);
        Fx.rise(nav, k.dp(70), 260, 480);

        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
        new Thread(new Runnable() {
            @Override public void run() { Notifs.scheduleAll(StudyActivity.this); }
        }).start();
    }

    private LinearLayout.LayoutParams thin() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, k.dp(5));
        p.topMargin = k.dp(12);
        return p;
    }

    /** Floating Glass Dock: Today, animated Focus Orb, Insights. */
    private View nav() {
        FrameLayout box = new FrameLayout(this);
        LinearLayout bar = k.line();
        bar.setBackground(k.glassBg(34, 0xFF282F40));
        bar.setElevation(k.dp(8));
        bar.addView(tab(Ui.TODAY, "Today", Ui.BLUE, true), k.weight(0));
        bar.addView(new View(this), k.weight(0));
        View insights = tab(Ui.BARS, "Insights", Ui.MUTED, false);
        k.tap(insights, new Runnable() {
            @Override public void run() { open(InsightsActivity.class); }
        });
        bar.addView(insights, k.weight(0));
        box.addView(bar, new FrameLayout.LayoutParams(-1, k.dp(66), Gravity.BOTTOM));

        Ui.GeminiOrbButton halo = new Ui.GeminiOrbButton(this);
        FrameLayout play = new FrameLayout(this);
        play.setBackground(k.geminiFill(30));
        play.addView(new Ui.Icon(this, Ui.PLAY, Ui.BG, 21));
        play.setContentDescription("Start focus");
        k.tap(play, new Runnable() {
            @Override public void run() { focusSetup(0); }
        });
        halo.addView(play, new FrameLayout.LayoutParams(k.dp(58), k.dp(58), Gravity.CENTER));
        box.addView(halo, new FrameLayout.LayoutParams(k.dp(82), k.dp(82), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        return box;
    }

    private View tab(int icon, String name, int color, boolean active) {
        LinearLayout t = k.column();
        t.setGravity(Gravity.CENTER);
        t.addView(new Ui.Icon(this, icon, color, 20), new LinearLayout.LayoutParams(k.dp(40), k.dp(22)));
        TextView n = active ? k.medium(name, 11, color) : k.text(name, 11, color);
        n.setGravity(Gravity.CENTER);
        t.addView(n);
        if (active) {
            View dot = new View(this);
            dot.setBackground(k.round(Ui.BLUE, 2));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(k.dp(14), k.dp(2.5f));
            dp.topMargin = k.dp(3);
            t.addView(dot, dp);
        }
        return t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        Study.settleFocus(this);
        refresh();
        long[] r = Study.takeResult(this);
        if (r != null) focusDone((int) r[0], (int) r[1], r[2]);
        checkUpdate();
    }

    private void checkUpdate() {
        if (System.currentTimeMillis() - lastCheck < 30 * 60 * 1000L) return;
        lastCheck = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final Updater.Info i = Updater.fetch();
                    if (i == null || i.build <= Updater.installed(StudyActivity.this)) return;
                    Updater.saveForce(StudyActivity.this, i);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (!isFinishing()) openGate();
                        }
                    });
                } catch (Exception ignored) {}
            }
        }).start();
    }

    private void openGate() {
        startActivity(Updater.gateIntent(this));
        finish();
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
        overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
    }

    // ---- Drawing the current state

    private void refresh() {
        int studied = Study.studied(this, Study.day(0)), target = Math.max(1, Study.target(this));
        int streak = Study.streak(this);
        dateTv.setText(new SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(new Date()));
        streakTv.setText(streak + (streak == 1 ? " day" : " days"));
        float ratio = Math.min(1f, studied / (float) target);
        orb.setLit(0.14f + 0.86f * ratio);
        heroBar.set(ratio);
        if (studied < 60) bigTv.setText(unit(String.valueOf(studied), "m"));
        else bigTv.setText(fmt(studied));
        ofTv.setText("of " + (target == 60 ? "1 hour" : fmt(target)));
        int pct = Math.min(999, Math.round(100f * studied / target));
        pctTv.setText(pct + "% daily goal");
        warnings();
        exam();
        refreshPlannerCard();
        goals();
        new Thread(new Runnable() {
            @Override public void run() {
                final int left = (int) (Study.leftMs(StudyActivity.this) / 60000L);
                ui.post(new Runnable() {
                    @Override public void run() {
                        walletTv.setText(unit(String.valueOf(left), " min"));
                        int earned = Study.earnedToday(StudyActivity.this);
                        walletBar.set(earned == 0 ? 0 : left / (float) earned);
                    }
                });
            }
        }).start();
    }

    private void refreshPlannerCard() {
        PlannerStore.Plan p = PlannerStore.activePlan(this);
        int[] pr = PlannerStore.progress(p);
        float ratio = pr[1] == 0 ? 0f : pr[0] / (float) pr[1];
        planNameTv.setText(p.name);
        PlannerStore.Block next = PlannerStore.nextPendingBlock(p);
        if (next != null) {
            planNextTv.setText(next.dayLabel + (next.dateLabel.isEmpty() ? "" : " · " + next.dateLabel)
                    + (next.mathTitle.isEmpty() ? "" : " · " + next.mathTitle));
        } else {
            planNextTv.setText("Tap to set your multi-day study plan");
        }
        planPctTv.setText(Math.round(ratio * 100f) + "%");
        planBar.set(ratio);
    }

    private static CharSequence unit(String number, String unit) {
        SpannableString s = new SpannableString(number + unit);
        s.setSpan(new RelativeSizeSpan(0.45f), number.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private void exam() {
        List<Study.Exam> l = Study.exams(this);
        if (l.isEmpty()) {
            examLabel.setText("Exam");
            examTv.setText(unit("+", " add"));
            examBar.set(0);
            return;
        }
        Study.Exam e = l.get(0);
        examLabel.setText(e.name);
        examTv.setText(e.daysLeft == 0 ? "Today" : unit(String.valueOf(e.daysLeft), e.daysLeft == 1 ? " day" : " days"));
        examBar.set(1f - Math.min(60, e.daysLeft) / 60f);
    }

    private void warnings() {
        warnings.removeAllViews();
        if (!Usage.hasAccess(this)) {
            warn("Allow usage access to count earned time", new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        }
        if (!serviceOn()) {
            warn("Turn on \"App timers\" in Accessibility to lock apps",
                    new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    private boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(this, TimerService.class);
        return on != null && (on.contains(me.flattenToString()) || on.contains(me.flattenToShortString()));
    }

    private void warn(String s, final Intent open) {
        LinearLayout row = k.line();
        row.setPadding(k.dp(16), k.dp(13), k.dp(16), k.dp(13));
        row.setBackground(k.cardBg(20, 0x44E2C38E));
        View dot = new View(this);
        dot.setBackground(k.round(Ui.GOLD, 4));
        row.addView(dot, new LinearLayout.LayoutParams(k.dp(7), k.dp(7)));
        row.addView(k.text(s, 13, Ui.TEXT), k.weight(12));
        row.addView(k.text("›", 18, Ui.MUTED));
        k.tap(row, new Runnable() {
            @Override public void run() {
                try { startActivity(open); } catch (Exception ignored) {}
            }
        });
        warnings.addView(row, k.margin(10));
    }

    private void goals() {
        goalList.removeAllViews();
        List<Study.Goal> l = Study.goals(this);
        Collections.sort(l, new Comparator<Study.Goal>() {
            @Override public int compare(Study.Goal a, Study.Goal b) {
                return Boolean.compare(!a.doneDay.isEmpty(), !b.doneDay.isEmpty());
            }
        });
        if (l.isEmpty()) {
            LinearLayout empty = k.column();
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(k.dp(16), k.dp(20), k.dp(16), k.dp(20));
            empty.setBackground(k.outline(Ui.RAISED, Ui.LINE_SOFT, 20));
            empty.addView(new Ui.Icon(this, Ui.SPARKLE, Ui.BLUE, 20),
                    new LinearLayout.LayoutParams(k.dp(22), k.dp(22)));
            TextView et = k.medium("Set your focus for today", 15, Ui.TEXT);
            et.setGravity(Gravity.CENTER);
            empty.addView(et, k.margin(8));
            TextView es = k.text("Tap + Add goal to create a study target and earn screen time.", 12, Ui.MUTED);
            es.setGravity(Gravity.CENTER);
            empty.addView(es, k.margin(4));
            k.tap(empty, new Runnable() {
                @Override public void run() { newGoal(); }
            });
            goalList.addView(empty);
            return;
        }
        long newest = seenIds;
        int i = 0;
        for (final Study.Goal g : l) {
            final boolean done = !g.doneDay.isEmpty();
            LinearLayout row = k.line();
            row.setPadding(k.dp(14), k.dp(13), k.dp(12), k.dp(13));
            row.setBackground(k.outline(Ui.RAISED, done ? 0x388CC4A4 : Ui.LINE_SOFT, 20));

            FrameLayout ring = new FrameLayout(this);
            ring.setBackground(done ? k.round(Ui.SAGE, 13) : k.outline(Ui.CARD, 0xFF4B5368, 13));
            if (done) ring.addView(new Ui.Icon(this, Ui.CHECK, Ui.BG, 16));
            row.addView(ring, new LinearLayout.LayoutParams(k.dp(26), k.dp(26)));

            LinearLayout words = k.column();
            words.addView(k.medium(g.title, 15, done ? Ui.MUTED : Ui.TEXT));
            words.addView(k.text(done ? "Done in " + fmt(g.spent)
                    : g.spent > 0 ? fmt(g.spent) + " focused" : "Tap to complete · play to focus", 12,
                    g.spent > 0 && !done ? Ui.BLUE : Ui.MUTED), k.margin(3));
            row.addView(words, k.weight(13));

            if (!done) {
                FrameLayout go = new FrameLayout(this);
                go.setBackground(k.outline(0x208AB4F8, 0x508AB4F8, 19));
                go.addView(new Ui.Icon(this, Ui.PLAY, Ui.BLUE, 13));
                go.setContentDescription("Focus on " + g.title);
                k.tap(go, new Runnable() {
                    @Override public void run() { focusSetup(g.id); }
                });
                row.addView(go, new LinearLayout.LayoutParams(k.dp(38), k.dp(38)));
                k.tap(row, new Runnable() {
                    @Override public void run() { finishGoal(g); }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        deleteGoal(g);
                        return true;
                    }
                });
            }
            goalList.addView(row, k.margin(i == 0 ? 0 : 8));
            if (g.id > seenIds) Fx.rise(row, k.dp(22), 55L * i, 360);
            i++;
            newest = Math.max(newest, g.id);
        }
        seenIds = newest;
    }

    // ---- Sheets

    private void deleteGoal(final Study.Goal g) {
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Delete", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                Study.delete(StudyActivity.this, g.id);
                refresh();
            }
        });
        dg[0] = k.sheet("Delete goal?", g.title, ok);
    }

    private EditText input(String hint) {
        EditText in = new EditText(this);
        in.setHint(hint);
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        in.setTextColor(Ui.TEXT);
        in.setHintTextColor(Ui.MUTED);
        in.setTextSize(15);
        in.setPadding(k.dp(18), k.dp(16), k.dp(18), k.dp(16));
        in.setBackground(k.outline(Ui.RAISED, Ui.LINE, 18));
        return in;
    }

    private void newGoal() {
        final EditText in = input("Maths exercise 4.2");
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Add goal", true, new Runnable() {
            @Override public void run() {
                String s = in.getText().toString().trim();
                if (s.isEmpty()) return;
                dg[0].dismiss();
                Study.add(StudyActivity.this, s);
                refresh();
            }
        });
        dg[0] = k.sheet("New goal", "What will you finish?", in, ok);
        in.requestFocus();
    }

    private LinearLayout switchRow(String title, String sub, final Ui.Toggle toggle) {
        LinearLayout row = k.line();
        row.setPadding(k.dp(16), k.dp(14), k.dp(16), k.dp(14));
        row.setBackground(k.outline(Ui.RAISED, Ui.LINE_SOFT, 18));
        LinearLayout words = k.column();
        words.addView(k.medium(title, 15, Ui.TEXT));
        words.addView(k.text(sub, 12, Ui.MUTED), k.margin(2));
        row.addView(words, k.weight(0));
        row.addView(toggle);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle.flip(); }
        });
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle.flip(); }
        });
        return row;
    }

    private void finishGoal(final Study.Goal g) {
        final int max = Study.maxClaim(this, g);
        if (max < 1 && g.spent == 0) {
            Toast.makeText(this, "That was quick. Study for at least a minute first.", Toast.LENGTH_SHORT).show();
            return;
        }
        final int[] value = {g.spent > 0 ? 0 : Math.min(max, 30)};
        final TextView number = k.light("", 64);
        number.setGravity(Gravity.CENTER);
        final TextView earns = k.medium("", 13, Ui.GOLD);
        earns.setGravity(Gravity.CENTER);
        final int[] presets = {15, 30, 45, 60};
        final TextView[] chips = new TextView[presets.length];
        final Runnable show = new Runnable() {
            @Override public void run() {
                number.setText(unit(String.valueOf(value[0]), " min"));
                int studied = Study.studied(StudyActivity.this, Study.day(0));
                int rate = Study.reward(StudyActivity.this);
                int gain = StudyRules.earned(studied + value[0], rate, Study.DAILY_CAP)
                        - StudyRules.earned(studied, rate, Study.DAILY_CAP);
                earns.setText("earns " + gain + " min of screen time");
                for (int i = 0; i < chips.length; i++) k.select(chips[i], presets[i] == value[0]);
            }
        };
        TextView[] all = new TextView[6];
        all[0] = step("−5", -5, value, max, show);
        for (int i = 0; i < presets.length; i++) {
            final int m = presets[i];
            chips[i] = k.chip(String.valueOf(m), new Runnable() {
                @Override public void run() {
                    value[0] = Math.min(max, m);
                    show.run();
                }
            });
            all[i + 1] = chips[i];
        }
        all[5] = step("+5", 5, value, max, show);
        show.run();

        final Ui.Toggle revise = new Ui.Toggle(this, false);
        LinearLayout reviseRow = switchRow("Revise later", "In 1, 3, 7 and 21 days", revise);
        reviseRow.setVisibility(g.title.startsWith("Revise: ") ? View.GONE : View.VISIBLE);
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Complete goal", true, new Runnable() {
            @Override public void run() {
                if (value[0] < 1 && g.spent == 0) return;
                dg[0].dismiss();
                celebrate(Study.complete(StudyActivity.this, g.id, value[0], revise.isOn()));
                refresh();
            }
        });
        String limit = (g.spent > 0 ? fmt(g.spent) + " already counted · " : "") + "up to " + fmt(max);
        TextView cap = k.text(limit, 12, Ui.MUTED);
        cap.setGravity(Gravity.CENTER);
        dg[0] = k.sheet("Goal complete", g.title, number, earns, k.row(all), cap, reviseRow, ok);
    }

    private TextView step(String name, final int by, final int[] value, final int max, final Runnable show) {
        return k.chip(name, new Runnable() {
            @Override public void run() {
                value[0] = Math.max(0, Math.min(max, value[0] + by));
                show.run();
            }
        });
    }

    private void focusSetup(long goalId) {
        if (Study.focusRunning(this)) {
            open(FocusActivity.class);
            return;
        }
        final int[] minutes = {25};
        final long[] goal = {goalId};
        final TextView number = k.light("", 64);
        number.setGravity(Gravity.CENTER);
        final int[] presets = {15, 25, 45, 60};
        final TextView[] chips = new TextView[presets.length];
        final Runnable show = new Runnable() {
            @Override public void run() {
                number.setText(unit(String.valueOf(minutes[0]), " min"));
                for (int i = 0; i < chips.length; i++) k.select(chips[i], presets[i] == minutes[0]);
            }
        };
        TextView[] all = new TextView[6];
        all[0] = step("−5", -5, minutes, 180, show);
        for (int i = 0; i < presets.length; i++) {
            final int m = presets[i];
            chips[i] = k.chip(String.valueOf(m), new Runnable() {
                @Override public void run() {
                    minutes[0] = m;
                    show.run();
                }
            });
            all[i + 1] = chips[i];
        }
        all[5] = step("+5", 5, minutes, 180, show);
        show.run();

        LinearLayout list = k.column();
        final List<TextView> rows = new ArrayList<>();
        final List<Long> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        names.add("Just focus");
        ids.add(0L);
        for (Study.Goal g : Study.goals(this)) {
            if (!g.doneDay.isEmpty()) continue;
            names.add(g.title);
            ids.add(g.id);
        }
        for (int i = 0; i < names.size(); i++) {
            final long id = ids.get(i);
            TextView row = k.chip(names.get(i), new Runnable() {
                @Override public void run() {
                    goal[0] = id;
                    for (int j = 0; j < rows.size(); j++) k.select(rows.get(j), ids.get(j) == id);
                }
            });
            rows.add(row);
            k.select(row, id == goalId);
            list.addView(row, k.margin(i == 0 ? 0 : 6));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setNestedScrollingEnabled(true);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, k.dp(Math.min(3, names.size()) * 52)));

        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Begin focus", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                Study.startFocus(StudyActivity.this, Math.max(5, minutes[0]), goal[0]);
                open(FocusActivity.class);
            }
        });
        dg[0] = k.sheet("Focus session", "Reward apps stay locked", number, k.row(all), scroll, ok);
    }

    private void focusDone(int minutes, int gained, long goalId) {
        celebrate(gained);
        for (final Study.Goal g : Study.goals(this)) {
            if (g.id != goalId || !g.doneDay.isEmpty()) continue;
            final Ui.Toggle revise = new Ui.Toggle(this, false);
            LinearLayout reviseRow = switchRow("Revise later", "In 1, 3, 7 and 21 days", revise);
            reviseRow.setVisibility(g.title.startsWith("Revise: ") ? View.GONE : View.VISIBLE);
            final Dialog[] dg = new Dialog[1];
            View yes = k.button("Yes, finished", true, new Runnable() {
                @Override public void run() {
                    dg[0].dismiss();
                    celebrate(Study.complete(StudyActivity.this, g.id, 0, revise.isOn()));
                    refresh();
                }
            });
            View no = k.button("Not yet", false, new Runnable() {
                @Override public void run() { dg[0].dismiss(); }
            });
            dg[0] = k.sheet(minutes + " minutes counted", "Finished " + g.title + "?", reviseRow, yes, no);
        }
    }

    private void celebrate(int gained) {
        root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        root.addView(new StudyViews.Burst(this, Ui.TEXT), new FrameLayout.LayoutParams(-1, -1));
        final LinearLayout badge = k.line();
        badge.setPadding(k.dp(24), k.dp(15), k.dp(26), k.dp(15));
        badge.setBackground(k.geminiFill(34));
        badge.addView(new Ui.Icon(this, Ui.SPARKLE, Ui.BG, 18),
                new LinearLayout.LayoutParams(k.dp(20), k.dp(20)));
        TextView t = k.medium(gained > 0 ? "+" + gained + " min earned" : "Nice work", 19, Ui.BG);
        t.setPadding(k.dp(8), 0, 0, 0);
        badge.addView(t);
        root.addView(badge, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        badge.setScaleX(0f);
        badge.setScaleY(0f);
        badge.animate().scaleX(1f).scaleY(1f).setDuration(440).setInterpolator(new OvershootInterpolator(2.4f)).start();
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                badge.animate().alpha(0f).translationY(-k.dp(60)).setDuration(350).withEndAction(new Runnable() {
                    @Override public void run() { root.removeView(badge); }
                }).start();
            }
        }, 1500);
    }

    private View menuRow(String title, String sub, final Dialog[] dg, final Runnable r) {
        LinearLayout row = k.line();
        row.setPadding(k.dp(18), k.dp(15), k.dp(18), k.dp(15));
        row.setBackground(k.outline(Ui.RAISED, Ui.LINE_SOFT, 18));
        LinearLayout words = k.column();
        words.addView(k.medium(title, 15, Ui.TEXT));
        words.addView(k.text(sub, 12, Ui.MUTED), k.margin(2));
        row.addView(words, k.weight(0));
        row.addView(k.text("›", 20, Ui.BLUE));
        k.tap(row, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                r.run();
            }
        });
        return row;
    }

    private void menu() {
        final Dialog[] dg = new Dialog[1];
        int n = Study.apps(this).size();
        dg[0] = k.sheet("Settings", "Make it yours",
                menuRow("Study planner", "Multi-day sprints, formulas & flashcards", dg, new Runnable() {
                    @Override public void run() { open(PlannerActivity.class); }
                }),
                menuRow("Reward apps", n == 0 ? "None locked yet" : n + (n == 1 ? " app" : " apps") + " locked", dg,
                        new Runnable() {
                            @Override public void run() { pickApps(); }
                        }),
                menuRow("Rules", "Daily target and earning rate", dg, new Runnable() {
                    @Override public void run() { rules(); }
                }),
                menuRow("Exams", "Countdowns", dg, new Runnable() {
                    @Override public void run() { examSheet(); }
                }),
                menuRow("Screen time", "Usage, timers, app packs", dg, new Runnable() {
                    @Override public void run() { open(MainActivity.class); }
                }));
    }

    private void examSheet() {
        final Dialog[] dg = new Dialog[1];
        LinearLayout list = k.column();
        for (final Study.Exam e : Study.exams(this)) {
            LinearLayout row = k.line();
            row.setPadding(k.dp(18), k.dp(14), k.dp(8), k.dp(14));
            row.setBackground(k.outline(Ui.RAISED, Ui.LINE_SOFT, 18));
            LinearLayout words = k.column();
            words.addView(k.medium(e.name, 15, Ui.TEXT));
            words.addView(k.text(e.daysLeft == 0 ? "Today" : e.daysLeft + (e.daysLeft == 1 ? " day" : " days")
                    + " left · " + e.date, 12, e.daysLeft <= 7 ? Ui.GOLD : Ui.MUTED), k.margin(2));
            row.addView(words, k.weight(0));
            TextView remove = k.text("Remove", 13, Ui.MUTED);
            remove.setPadding(k.dp(10), k.dp(10), k.dp(10), k.dp(10));
            k.tap(remove, new Runnable() {
                @Override public void run() {
                    Study.removeExam(StudyActivity.this, e.name, e.date);
                    dg[0].dismiss();
                    refresh();
                    examSheet();
                }
            });
            row.addView(remove);
            list.addView(row, k.margin(6));
        }
        View add = k.button("Add exam", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                newExam();
            }
        });
        dg[0] = k.sheet("Exams", "Countdowns", list, add);
    }

    private void newExam() {
        final EditText in = input("Maths board exam");
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Choose date", true, new Runnable() {
            @Override public void run() {
                final String name = in.getText().toString().trim();
                if (name.isEmpty()) return;
                dg[0].dismiss();
                Calendar now = Calendar.getInstance();
                DatePickerDialog pick = new DatePickerDialog(StudyActivity.this,
                        android.R.style.Theme_DeviceDefault_Dialog_Alert,
                        new DatePickerDialog.OnDateSetListener() {
                            @Override public void onDateSet(DatePicker v, int y, int m, int d) {
                                Study.addExam(StudyActivity.this, name,
                                        String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d));
                                refresh();
                            }
                        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
                pick.getDatePicker().setMinDate(now.getTimeInMillis() - 1000);
                pick.show();
            }
        });
        dg[0] = k.sheet("New exam", "What's coming up?", in, ok);
        in.requestFocus();
    }

    private void pickApps() {
        final PackageManager pm = getPackageManager();
        final List<String[]> apps = new ArrayList<>();
        for (String p : Usage.launchable(this)) {
            try {
                apps.add(new String[]{String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0))), p});
            } catch (Exception ignored) {}
        }
        Collections.sort(apps, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return a[0].compareToIgnoreCase(b[0]); }
        });
        final Set<String> picked = Study.apps(this);
        LinearLayout list = k.column();
        final List<Ui.Toggle> toggles = new ArrayList<>();
        for (String[] a : apps) {
            LinearLayout row = k.line();
            row.setPadding(0, k.dp(10), 0, k.dp(10));
            ImageView icon = new ImageView(this);
            try { icon.setImageDrawable(pm.getApplicationIcon(a[1])); } catch (Exception ignored) {}
            row.addView(icon, new LinearLayout.LayoutParams(k.dp(34), k.dp(34)));
            row.addView(k.text(a[0], 15, Ui.TEXT), k.weight(14));
            final Ui.Toggle t = new Ui.Toggle(this, picked.contains(a[1]));
            toggles.add(t);
            row.addView(t);
            View.OnClickListener flip = new View.OnClickListener() {
                @Override public void onClick(View v) { t.flip(); }
            };
            row.setOnClickListener(flip);
            t.setOnClickListener(flip);
            list.addView(row);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setNestedScrollingEnabled(true);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, k.dp(360)));
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Save", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                Set<String> s = new HashSet<>();
                for (int i = 0; i < toggles.size(); i++) if (toggles.get(i).isOn()) s.add(apps.get(i)[1]);
                Study.setApps(StudyActivity.this, s);
                refresh();
            }
        });
        dg[0] = k.sheet("Reward apps", "Lock until earned", scroll, ok);
    }

    private View stepper(String name, final int[] value, final int by, final int lo, final int hi,
                         final boolean asTime) {
        LinearLayout row = k.line();
        row.addView(k.text(name, 14, Ui.TEXT), k.weight(0));
        final TextView shown = k.medium("", 15, Ui.BLUE);
        shown.setGravity(Gravity.CENTER);
        final Runnable show = new Runnable() {
            @Override public void run() { shown.setText(asTime ? fmt(value[0]) : value[0] + " min"); }
        };
        TextView less = step("−", -by, value, hi, new Runnable() {
            @Override public void run() {
                value[0] = Math.max(lo, value[0]);
                show.run();
            }
        });
        TextView more = step("+", by, value, hi, show);
        row.addView(less, new LinearLayout.LayoutParams(k.dp(44), -2));
        row.addView(shown, new LinearLayout.LayoutParams(k.dp(72), -2));
        row.addView(more, new LinearLayout.LayoutParams(k.dp(44), -2));
        show.run();
        return row;
    }

    private void rules() {
        final int[] target = {Study.target(this)};
        final int[] reward = {Study.reward(this)};
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Save", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                Study.setTarget(StudyActivity.this, target[0]);
                Study.setReward(StudyActivity.this, reward[0]);
                refresh();
            }
        });
        dg[0] = k.sheet("Rules", "How you earn",
                stepper("Daily study target", target, 15, 15, 480, true),
                stepper("Earned per 30 min studied", reward, 5, 5, 30, false),
                k.text("Earned time is capped at " + Study.DAILY_CAP + " min a day and resets at midnight.",
                        13, Ui.MUTED), ok);
    }

    private static String fmt(int min) {
        return Usage.fmtShort(min * 60000L);
    }
}
