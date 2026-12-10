package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Home screen: streak ring, earned screen time and today's goals. */
public class StudyActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private float d;
    private Themes.T th;
    private FrameLayout root;
    private LinearLayout goalList, warnings;
    private StudyViews.Ring ring;
    private TextView streakTv, todayTv, walletTv, walletSub;
    private int shownWallet;
    private long seenIds, lastCheck;

    private int dp(float v) { return (int) (v * d + 0.5f); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Updater.mustUpdate(this)) {
            openGate();
            return;
        }
        th = Themes.get(this);
        Themes.applyWindow(this);
        d = getResources().getDisplayMetrics().density;

        root = new FrameLayout(this);
        ScrollView sv = new StretchScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = column();
        col.setPadding(dp(22), dp(18), dp(22), dp(120));
        sv.addView(col);
        root.addView(sv);

        warnings = column();
        col.addView(warnings);

        ring = new StudyViews.Ring(this, th);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(210), dp(210));
        rp.gravity = Gravity.CENTER_HORIZONTAL;
        rp.topMargin = dp(10);
        col.addView(ring, rp);

        streakTv = text("", 26, th.text);
        col.addView(centered(streakTv), margin(14));
        todayTv = text("", 14, th.sub);
        col.addView(centered(todayTv), margin(6));

        LinearLayout wallet = card();
        wallet.addView(text("Earned screen time", 13, th.sub));
        walletTv = text("0 min", 40, th.text);
        wallet.addView(walletTv, margin(8));
        walletSub = text("", 13, th.sub);
        wallet.addView(walletSub, margin(8));
        col.addView(wallet, margin(24));

        LinearLayout actions = new LinearLayout(this);
        actions.addView(chip("Reward apps", new Runnable() {
            @Override public void run() { pickApps(); }
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        actions.addView(chip("Screen time", new Runnable() {
            @Override public void run() {
                startActivity(new Intent(StudyActivity.this, MainActivity.class));
                overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
            }
        }), spaced());
        actions.addView(chip("Rules", new Runnable() {
            @Override public void run() { rules(); }
        }), spaced());
        col.addView(actions, margin(12));

        col.addView(text("Goals", 20, th.text), margin(28));
        goalList = column();
        col.addView(goalList);

        TextView add = text("+  New goal", 16, th.bg);
        add.setGravity(Gravity.CENTER);
        add.setPadding(0, dp(17), 0, dp(17));
        add.setBackground(round(th.text, 30));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { newGoal(); }
        });
        Fx.press(add);
        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        ap.setMargins(dp(22), 0, dp(22), dp(22));
        root.addView(add, ap);
        setContentView(root);

        Fx.rise(ring, dp(30), 0, 500);
        Fx.rise(wallet, dp(30), 120, 500);
        Fx.rise(actions, dp(30), 200, 500);
        Fx.rise(add, dp(60), 260, 500);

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
        refresh();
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

    // ---- Drawing the current state

    private void refresh() {
        int studied = Study.studied(this, Study.day(0)), target = Study.target(this);
        int streak = Study.streak(this);
        ring.set(studied / (float) target, streak > 0);
        streakTv.setText(streak == 1 ? "1 day streak" : streak + " day streak");
        todayTv.setText(fmt(studied) + " of " + fmt(target) + " today  ·  Level "
                + StudyRules.level(Study.total(this)));
        warnings();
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
        int n = Study.apps(this).size();
        walletSub.setText(n == 0 ? "Pick reward apps to start locking them"
                : "Earned " + Study.earnedToday(this) + " · used " + used + " · "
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
        TextView t = text(s, 13, StudyViews.AMBER);
        t.setPadding(dp(16), dp(13), dp(16), dp(13));
        GradientDrawable g = round(0, 16);
        g.setStroke(dp(1), StudyViews.AMBER);
        t.setBackground(g);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(open); } catch (Exception ignored) {}
            }
        });
        warnings.addView(t, margin(8));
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
            goalList.addView(text("No goals yet. Add one, finish it, and earn your screen time.", 14, th.sub), margin(14));
            return;
        }
        long newest = seenIds;
        int i = 0;
        for (final Study.Goal g : l) {
            final boolean done = !g.doneDay.isEmpty();
            LinearLayout row = card();
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView check = text(done ? "✓" : "", 16, th.bg);
            check.setGravity(Gravity.CENTER);
            GradientDrawable c = round(done ? StudyViews.SAGE : 0, 15);
            c.setStroke(dp(2), done ? StudyViews.SAGE : th.grid);
            check.setBackground(c);
            row.addView(check, new LinearLayout.LayoutParams(dp(30), dp(30)));

            LinearLayout words = column();
            words.addView(text(g.title, 16, done ? th.sub : th.text));
            words.addView(text(done ? "Done in " + fmt(g.spent) : "Tap when finished", 12, th.sub), margin(5));
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
            wp.leftMargin = dp(14);
            row.addView(words, wp);

            if (!done) {
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { finishGoal(g); }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) { confirmDelete(g); return true; }
                });
                Fx.press(row);
            }
            goalList.addView(row, margin(10));
            // Only goals that weren't on screen before slide in.
            if (g.id > seenIds) Fx.rise(row, dp(24), 60L * i++, 380);
            newest = Math.max(newest, g.id);
        }
        seenIds = newest;
    }

    // ---- Dialogs

    private AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(this, th.light ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(title);
    }

    private void newGoal() {
        final EditText in = new EditText(this);
        in.setHint("e.g. Maths exercise 4.2");
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        in.setTextColor(th.text);
        in.setHintTextColor(th.sub);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in);
        AlertDialog dg = dialog("New goal").setView(box)
                .setPositiveButton("Add", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        String s = in.getText().toString().trim();
                        if (s.isEmpty()) return;
                        Study.add(StudyActivity.this, s);
                        refresh();
                    }
                }).setNegativeButton("Cancel", null).create();
        dg.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dg.show();
        in.requestFocus();
    }

    private void finishGoal(final Study.Goal g) {
        final int max = Study.maxClaim(this, g);
        if (max < 1) {
            Toast.makeText(this, "That was quick. Study for at least a minute first.", Toast.LENGTH_SHORT).show();
            return;
        }
        final NumberPicker hours = picker(0, max / 60, 0);
        final NumberPicker mins = picker(0, max >= 60 ? 59 : max, Math.min(max, 30));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.addView(hours);
        row.addView(text("  h     ", 15, th.sub));
        row.addView(mins);
        row.addView(text("  min", 15, th.sub));
        LinearLayout box = column();
        box.setPadding(dp(22), dp(8), dp(22), 0);
        box.addView(text("How long did it take? You can claim up to " + fmt(max) + ".", 14, th.sub));
        box.addView(row, margin(8));
        dialog(g.title).setView(box)
                .setPositiveButton("Done", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        hours.clearFocus();
                        mins.clearFocus();
                        int m = Math.min(max, hours.getValue() * 60 + mins.getValue());
                        if (m < 1) return;
                        celebrate(Study.complete(StudyActivity.this, g.id, m));
                        refresh();
                    }
                }).setNegativeButton("Not yet", null).show();
    }

    private void celebrate(int gained) {
        root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        root.addView(new StudyViews.Burst(this, th.text), new FrameLayout.LayoutParams(-1, -1));
        final TextView t = text(gained > 0 ? "+" + gained + " min earned" : "Goal done", 24, th.bg);
        t.setPadding(dp(26), dp(16), dp(26), dp(16));
        t.setBackground(round(th.text, 34));
        root.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        t.setScaleX(0f);
        t.setScaleY(0f);
        t.animate().scaleX(1f).scaleY(1f).setDuration(450).setInterpolator(new OvershootInterpolator(2.5f)).start();
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                t.animate().alpha(0f).translationY(-dp(60)).setDuration(350).withEndAction(new Runnable() {
                    @Override public void run() { root.removeView(t); }
                }).start();
            }
        }, 1500);
    }

    private void confirmDelete(final Study.Goal g) {
        dialog("Delete goal?").setMessage(g.title)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        Study.delete(StudyActivity.this, g.id);
                        refresh();
                    }
                }).setNegativeButton("Cancel", null).show();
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
        String[] names = new String[apps.size()];
        final boolean[] on = new boolean[apps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = apps.get(i)[0];
            on[i] = picked.contains(apps.get(i)[1]);
        }
        dialog("Lock until earned")
                .setMultiChoiceItems(names, on, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface x, int i, boolean checked) { on[i] = checked; }
                })
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        Set<String> s = new HashSet<>();
                        for (int i = 0; i < on.length; i++) if (on[i]) s.add(apps.get(i)[1]);
                        Study.setApps(StudyActivity.this, s);
                        refresh();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void rules() {
        final NumberPicker target = picker(1, 32, Study.target(this) / 15);
        String[] labels = new String[32];
        for (int i = 0; i < 32; i++) labels[i] = fmt((i + 1) * 15);
        target.setDisplayedValues(labels);
        final NumberPicker reward = picker(5, 30, Study.reward(this));
        LinearLayout box = column();
        box.setPadding(dp(22), dp(8), dp(22), 0);
        box.addView(text("Daily study target for the streak", 14, th.sub));
        box.addView(centered(target), margin(4));
        box.addView(text("Minutes earned for every 30 minutes studied (up to "
                + Study.DAILY_CAP + " a day)", 14, th.sub), margin(12));
        box.addView(centered(reward), margin(4));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        dialog("Rules").setView(sv)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        Study.setTarget(StudyActivity.this, target.getValue() * 15);
                        Study.setReward(StudyActivity.this, reward.getValue());
                        refresh();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    // ---- Small view helpers

    private static String fmt(int min) {
        return Usage.fmtShort(min * 60000L);
    }

    private NumberPicker picker(int lo, int hi, int value) {
        NumberPicker n = new NumberPicker(this);
        n.setMinValue(lo);
        n.setMaxValue(hi);
        n.setValue(value);
        return n;
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private View centered(View v) {
        LinearLayout l = column();
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.addView(v, new LinearLayout.LayoutParams(-2, -2));
        return l;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private LinearLayout card() {
        LinearLayout l = column();
        l.setPadding(dp(18), dp(16), dp(18), dp(16));
        l.setBackground(round(th.sheet, 22));
        return l;
    }

    private TextView chip(String s, final Runnable r) {
        TextView t = text(s, 13, th.text);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(12), 0, dp(12));
        GradientDrawable g = round(0, 22);
        g.setStroke(dp(1), th.div);
        t.setBackground(g);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        });
        Fx.press(t);
        return t;
    }

    private LinearLayout.LayoutParams margin(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topDp);
        return p;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.leftMargin = dp(8);
        return p;
    }
}
