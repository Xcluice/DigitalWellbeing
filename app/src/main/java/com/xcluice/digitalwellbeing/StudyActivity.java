package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Home screen: the brain, focus sessions, earned screen time, exams and today's goals. */
public class StudyActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Themes.T th;
    private Ui k;
    private FrameLayout root;
    private LinearLayout goalList, warnings, examList;
    private NeuralView brain;
    private StudyViews.Bar dayBar, walletBar;
    private TextView streakTv, todayTv, walletTv, walletSub, focusBtn;
    private int shownWallet;
    private long seenIds, lastCheck;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Updater.mustUpdate(this)) {
            openGate();
            return;
        }
        th = Themes.get(this);
        Themes.applyWindow(this);
        k = new Ui(this, th);

        root = new FrameLayout(this);
        ScrollView sv = new StretchScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = k.column();
        col.setPadding(k.dp(20), k.dp(14), k.dp(20), k.dp(120));
        sv.addView(col);
        root.addView(sv);

        warnings = k.column();
        col.addView(warnings);

        brain = new NeuralView(this, NeuralView.BRAIN, 96, th.text);
        col.addView(brain, new LinearLayout.LayoutParams(-1, k.dp(300)));

        streakTv = k.title("", 34);
        streakTv.setGravity(Gravity.CENTER);
        col.addView(streakTv);
        todayTv = k.text("", 14, th.sub);
        todayTv.setGravity(Gravity.CENTER);
        col.addView(todayTv, k.margin(4));
        dayBar = new StudyViews.Bar(this, th.div, StudyViews.SAGE);
        LinearLayout.LayoutParams dbp = new LinearLayout.LayoutParams(k.dp(180), k.dp(6));
        dbp.gravity = Gravity.CENTER_HORIZONTAL;
        dbp.topMargin = k.dp(12);
        col.addView(dayBar, dbp);

        LinearLayout wallet = k.card();
        wallet.addView(k.text("Earned screen time", 13, th.sub));
        walletTv = k.title("0 min", 44);
        wallet.addView(walletTv, k.margin(4));
        walletBar = new StudyViews.Bar(this, th.div, StudyViews.AMBER);
        LinearLayout.LayoutParams wbp = new LinearLayout.LayoutParams(-1, k.dp(6));
        wbp.topMargin = k.dp(8);
        wallet.addView(walletBar, wbp);
        walletSub = k.text("", 13, th.sub);
        wallet.addView(walletSub, k.margin(10));
        col.addView(wallet, k.margin(22));

        View a1 = k.pill("Reward apps", false, new Runnable() {
            @Override public void run() { pickApps(); }
        });
        View a2 = k.pill("Insights", false, new Runnable() {
            @Override public void run() { open(InsightsActivity.class); }
        });
        View a3 = k.pill("Screen time", false, new Runnable() {
            @Override public void run() { open(MainActivity.class); }
        });
        View a4 = k.pill("Rules", false, new Runnable() {
            @Override public void run() { rules(); }
        });
        col.addView(k.row(a1, a2), k.margin(12));
        col.addView(k.row(a3, a4), k.margin(8));

        examList = k.column();
        col.addView(examList, k.margin(26));

        col.addView(k.title("Goals", 24), k.margin(26));
        goalList = k.column();
        col.addView(goalList);

        focusBtn = k.pill("Start focus", true, new Runnable() {
            @Override public void run() { focusSetup(); }
        });
        View add = k.pill("+  New goal", false, new Runnable() {
            @Override public void run() { newGoal(); }
        });
        LinearLayout bottom = k.row(add, focusBtn);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bp.setMargins(k.dp(20), 0, k.dp(20), k.dp(20));
        root.addView(bottom, bp);
        setContentView(root);

        Fx.rise(brain, k.dp(30), 0, 800);
        Fx.rise(streakTv, k.dp(30), 150, 500);
        Fx.rise(wallet, k.dp(40), 250, 500);
        Fx.rise(bottom, k.dp(70), 350, 500);

        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
        new Thread(new Runnable() {
            @Override public void run() { Notifs.scheduleAll(StudyActivity.this); }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (Themes.get(this) != th) { recreate(); return; }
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
        int studied = Study.studied(this, Study.day(0)), target = Study.target(this);
        int streak = Study.streak(this), level = StudyRules.level(Study.total(this));
        // A faint core is always awake; the rest of the brain lights up with today's study.
        brain.setLit(0.06f + 0.94f * studied / target);
        streakTv.setText(streak == 1 ? "1 day streak" : streak + " day streak");
        todayTv.setText(fmt(studied) + " of " + fmt(target) + " today  ·  " + StudyRules.levelName(level)
                + " " + level);
        dayBar.set(studied / (float) target);
        focusBtn.setText(Study.focusRunning(this) ? "Return to focus" : "Start focus");
        warnings();
        exams();
        goals();
        new Thread(new Runnable() {
            @Override public void run() {
                final int left = (int) (Study.leftMs(StudyActivity.this) / 60000L);
                final int used = (int) (Study.usedMs(StudyActivity.this) / 60000L);
                ui.post(new Runnable() {
                    @Override public void run() { wallet(left, used); }
                });
            }
        }).start();
    }

    private void wallet(int left, int used) {
        Fx.countUp(walletTv, shownWallet, left, 700, " min");
        shownWallet = left;
        int earned = Study.earnedToday(this), n = Study.apps(this).size();
        walletBar.set(earned == 0 ? 0 : left / (float) earned);
        walletSub.setText(n == 0 ? "Pick reward apps to start locking them"
                : "Earned " + earned + " · used " + used + " · "
                        + n + (n == 1 ? " app" : " apps") + " locked behind goals");
    }

    private void warnings() {
        warnings.removeAllViews();
        if (!Usage.hasAccess(this)) {
            warn("Allow usage access so earned time can be counted. Tap to open.",
                    new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        }
        if (!serviceOn()) {
            warn("Turn on \"App timers\" in Accessibility so reward apps can be locked. Tap to open.",
                    new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    private boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(this, TimerService.class);
        return on != null && (on.contains(me.flattenToString()) || on.contains(me.flattenToShortString()));
    }

    private void warn(String s, final Intent open) {
        TextView t = k.text(s, 13, StudyViews.AMBER);
        t.setPadding(k.dp(16), k.dp(13), k.dp(16), k.dp(13));
        GradientDrawable g = k.round(0, 16);
        g.setStroke(k.dp(1), StudyViews.AMBER);
        t.setBackground(g);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(open); } catch (Exception ignored) {}
            }
        });
        warnings.addView(t, k.margin(8));
    }

    private void exams() {
        examList.removeAllViews();
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(k.title("Exams", 24), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView add = k.text("+ Add exam", 14, th.sub);
        add.setPadding(k.dp(10), k.dp(8), 0, k.dp(8));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { newExam(); }
        });
        head.addView(add);
        examList.addView(head);
        for (final Study.Exam e : Study.exams(this)) {
            LinearLayout card = k.card();
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            TextView days = k.title(String.valueOf(e.daysLeft), 40);
            if (e.daysLeft <= 7) days.setTextColor(StudyViews.AMBER);
            card.addView(days);
            LinearLayout words = k.column();
            words.addView(k.text(e.name, 17, th.text));
            words.addView(k.text(e.daysLeft == 0 ? "Today. You've got this."
                    : (e.daysLeft == 1 ? "day left" : "days left") + " · " + e.date, 12, th.sub), k.margin(3));
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
            wp.leftMargin = k.dp(18);
            card.addView(words, wp);
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    confirm("Remove exam?", e.name, "Remove", new Runnable() {
                        @Override public void run() { Study.removeExam(StudyActivity.this, e.name, e.date); }
                    });
                    return true;
                }
            });
            examList.addView(card, k.margin(10));
        }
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
            goalList.addView(k.text("No goals yet. Add one, finish it, and earn your screen time.", 14, th.sub),
                    k.margin(12));
            return;
        }
        long newest = seenIds;
        int i = 0;
        for (final Study.Goal g : l) {
            final boolean done = !g.doneDay.isEmpty();
            LinearLayout row = k.card();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView check = k.text(done ? "✓" : "", 16, th.bg);
            check.setGravity(Gravity.CENTER);
            GradientDrawable c = k.round(done ? StudyViews.SAGE : 0, 15);
            c.setStroke(k.dp(2), done ? StudyViews.SAGE : th.grid);
            check.setBackground(c);
            row.addView(check, new LinearLayout.LayoutParams(k.dp(30), k.dp(30)));

            LinearLayout words = k.column();
            words.addView(k.text(g.title, 16, done ? th.sub : th.text));
            words.addView(k.text(done ? "Done in " + fmt(g.spent)
                    : g.spent > 0 ? fmt(g.spent) + " focused so far" : "Tap when finished", 12, th.sub), k.margin(5));
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
            wp.leftMargin = k.dp(14);
            row.addView(words, wp);

            if (!done) {
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { finishGoal(g); }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        confirm("Delete goal?", g.title, "Delete", new Runnable() {
                            @Override public void run() { Study.delete(StudyActivity.this, g.id); }
                        });
                        return true;
                    }
                });
                Fx.press(row);
            }
            goalList.addView(row, k.margin(10));
            // Only goals that weren't on screen before slide in.
            if (g.id > seenIds) Fx.rise(row, k.dp(24), 60L * i++, 380);
            newest = Math.max(newest, g.id);
        }
        seenIds = newest;
    }

    // ---- Sheets

    private EditText input(String hint) {
        EditText in = new EditText(this);
        in.setHint(hint);
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        in.setTextColor(th.text);
        in.setHintTextColor(th.sub);
        return in;
    }

    private void confirm(String heading, String message, String yes, final Runnable r) {
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill(yes, true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                r.run();
                refresh();
            }
        });
        dg[0] = k.sheet(heading, k.text(message, 15, th.sub), ok);
    }

    private void newGoal() {
        final EditText in = input("e.g. Maths exercise 4.2");
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill("Add", true, new Runnable() {
            @Override public void run() {
                String s = in.getText().toString().trim();
                if (s.isEmpty()) return;
                dg[0].dismiss();
                Study.add(StudyActivity.this, s);
                refresh();
            }
        });
        dg[0] = k.sheet("New goal", in, ok);
        in.requestFocus();
    }

    private void newExam() {
        final EditText in = input("e.g. Maths board exam");
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill("Choose date", true, new Runnable() {
            @Override public void run() {
                final String name = in.getText().toString().trim();
                if (name.isEmpty()) return;
                dg[0].dismiss();
                Calendar now = Calendar.getInstance();
                DatePickerDialog pick = new DatePickerDialog(StudyActivity.this,
                        th.light ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                                : android.R.style.Theme_DeviceDefault_Dialog_Alert,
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
        dg[0] = k.sheet("New exam", in, ok);
        in.requestFocus();
    }

    private CheckBox reviseBox() {
        CheckBox c = new CheckBox(this);
        c.setText("Bring it back for revision (1, 3, 7, 21 days)");
        c.setTextColor(th.sub);
        return c;
    }

    private void finishGoal(final Study.Goal g) {
        final int max = Study.maxClaim(this, g);
        if (max < 1 && g.spent == 0) {
            Toast.makeText(this, "That was quick. Study for at least a minute first.", Toast.LENGTH_SHORT).show();
            return;
        }
        // Time a focus session already counted isn't asked for again, so extra time starts at zero then.
        final NumberPicker hours = picker(0, max / 60, 0);
        final NumberPicker mins = picker(0, max >= 60 ? 59 : max, g.spent > 0 ? 0 : Math.min(max, 30));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.addView(hours);
        row.addView(k.text("  h     ", 15, th.sub));
        row.addView(mins);
        row.addView(k.text("  min", 15, th.sub));
        final CheckBox revise = reviseBox();
        revise.setVisibility(g.title.startsWith("Revise: ") ? View.GONE : View.VISIBLE);
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill("Done", true, new Runnable() {
            @Override public void run() {
                hours.clearFocus();
                mins.clearFocus();
                int m = Math.min(max, hours.getValue() * 60 + mins.getValue());
                if (m < 1 && g.spent == 0) return;
                dg[0].dismiss();
                celebrate(Study.complete(StudyActivity.this, g.id, m, revise.isChecked()));
                refresh();
            }
        });
        String ask = g.spent > 0
                ? fmt(g.spent) + " already counted. Add any extra time, up to " + fmt(max) + "."
                : "How long did it take? You can claim up to " + fmt(max) + ".";
        dg[0] = k.sheet(g.title, k.text(ask, 14, th.sub), row, revise, ok);
    }

    private void focusSetup() {
        if (Study.focusRunning(this)) {
            open(FocusActivity.class);
            return;
        }
        final NumberPicker length = picker(1, 36, 5);
        String[] labels = new String[36];
        for (int i = 0; i < labels.length; i++) labels[i] = (i + 1) * 5 + " min";
        length.setDisplayedValues(labels);
        final List<Study.Goal> open = new ArrayList<>();
        for (Study.Goal g : Study.goals(this)) if (g.doneDay.isEmpty()) open.add(g);
        String[] names = new String[open.size() + 1];
        names[0] = "Just focus";
        for (int i = 0; i < open.size(); i++) names[i + 1] = open.get(i).title;
        final NumberPicker goal = picker(0, names.length - 1, open.isEmpty() ? 0 : 1);
        goal.setDisplayedValues(names);
        goal.setWrapSelectorWheel(false);
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill("Begin", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                long id = goal.getValue() == 0 ? 0 : open.get(goal.getValue() - 1).id;
                Study.startFocus(StudyActivity.this, length.getValue() * 5, id);
                open(FocusActivity.class);
            }
        });
        dg[0] = k.sheet("Focus session", k.text("Reward apps stay locked until it ends. The time is counted "
                + "for you.", 14, th.sub), k.row(length, goal), ok);
    }

    /** Shown after a focus session: the reward, and whether the goal is finished. */
    private void focusDone(int minutes, int gained, long goalId) {
        celebrate(gained);
        for (final Study.Goal g : Study.goals(this)) {
            if (g.id != goalId || !g.doneDay.isEmpty()) continue;
            final CheckBox revise = reviseBox();
            revise.setVisibility(g.title.startsWith("Revise: ") ? View.GONE : View.VISIBLE);
            final Dialog[] dg = new Dialog[1];
            View yes = k.pill("Yes, finished", true, new Runnable() {
                @Override public void run() {
                    dg[0].dismiss();
                    celebrate(Study.complete(StudyActivity.this, g.id, 0, revise.isChecked()));
                    refresh();
                }
            });
            View no = k.pill("Not yet", false, new Runnable() {
                @Override public void run() { dg[0].dismiss(); }
            });
            dg[0] = k.sheet("Finished \"" + g.title + "\"?",
                    k.text(minutes + " minutes counted.", 14, th.sub), revise, yes, no);
        }
    }

    private void celebrate(int gained) {
        root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        root.addView(new StudyViews.Burst(this, th.text), new FrameLayout.LayoutParams(-1, -1));
        final TextView t = k.text(gained > 0 ? "+" + gained + " min earned" : "Nice work", 24, th.bg);
        t.setPadding(k.dp(26), k.dp(16), k.dp(26), k.dp(16));
        t.setBackground(k.round(th.text, 34));
        root.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        t.setScaleX(0f);
        t.setScaleY(0f);
        t.animate().scaleX(1f).scaleY(1f).setDuration(450).setInterpolator(new OvershootInterpolator(2.5f)).start();
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                t.animate().alpha(0f).translationY(-k.dp(60)).setDuration(350).withEndAction(new Runnable() {
                    @Override public void run() { root.removeView(t); }
                }).start();
            }
        }, 1500);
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
        final List<CheckBox> boxes = new ArrayList<>();
        for (String[] a : apps) {
            CheckBox c = new CheckBox(this);
            c.setText(a[0]);
            c.setTextSize(16);
            c.setTextColor(th.text);
            c.setPadding(k.dp(10), k.dp(12), 0, k.dp(12));
            c.setChecked(picked.contains(a[1]));
            boxes.add(c);
            list.addView(c);
        }
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill("Save", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                Set<String> s = new HashSet<>();
                for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) s.add(apps.get(i)[1]);
                Study.setApps(StudyActivity.this, s);
                refresh();
            }
        });
        // The list scrolls by itself so Save is always reachable.
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, k.dp(360)));
        dg[0] = k.sheet("Lock until earned", scroll, ok);
    }

    private void rules() {
        final NumberPicker target = picker(1, 32, Study.target(this) / 15);
        String[] labels = new String[32];
        for (int i = 0; i < 32; i++) labels[i] = fmt((i + 1) * 15);
        target.setDisplayedValues(labels);
        final NumberPicker reward = picker(5, 30, Study.reward(this));
        final Dialog[] dg = new Dialog[1];
        View ok = k.pill("Save", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                Study.setTarget(StudyActivity.this, target.getValue() * 15);
                Study.setReward(StudyActivity.this, reward.getValue());
                refresh();
            }
        });
        dg[0] = k.sheet("Rules",
                k.text("Daily study target (left)  ·  minutes earned per 30 studied (right), up to "
                        + Study.DAILY_CAP + " a day", 14, th.sub),
                k.row(target, reward), ok);
    }

    private static String fmt(int min) {
        return Usage.fmtShort(min * 60000L);
    }

    private NumberPicker picker(int lo, int hi, int value) {
        NumberPicker n = new NumberPicker(this);
        n.setMinValue(lo);
        n.setMaxValue(hi);
        n.setValue(value);
        // Keeps the numbers readable on dark themes.
        if (android.os.Build.VERSION.SDK_INT >= 29) n.setTextColor(th.text);
        return n;
    }
}
