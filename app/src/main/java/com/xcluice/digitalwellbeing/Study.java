package com.xcluice.digitalwellbeing;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Goals, studied time and the earned screen time wallet. The wallet starts empty every midnight. */
final class Study {
    private Study() {}

    /** Marker passed to the lock screen in place of an app pack id. */
    static final String LOCK = "study";
    static final int DAILY_CAP = 180;

    static class Goal {
        long id, created;
        String title;
        int spent;
        String doneDay = "";
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("study", Context.MODE_PRIVATE);
    }

    static String day(int daysAgo) {
        Calendar k = Calendar.getInstance();
        k.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(k.getTime());
    }

    // ---- Goals

    /** Open goals plus the ones finished today. Older finished goals are dropped. */
    static synchronized List<Goal> goals(Context c) {
        materialiseRevisions(c);
        return stored(c);
    }

    private static List<Goal> stored(Context c) {
        List<Goal> out = new ArrayList<>();
        String today = day(0);
        try {
            JSONArray a = new JSONArray(sp(c).getString("goals", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Goal g = new Goal();
                g.id = o.getLong("id");
                g.created = o.getLong("created");
                g.title = o.getString("title");
                g.spent = o.optInt("spent");
                g.doneDay = o.optString("done");
                if (g.doneDay.isEmpty() || g.doneDay.equals(today)) out.add(g);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void save(Context c, List<Goal> l) {
        JSONArray a = new JSONArray();
        try {
            for (Goal g : l) {
                a.put(new JSONObject().put("id", g.id).put("created", g.created).put("title", g.title)
                        .put("spent", g.spent).put("done", g.doneDay));
            }
        } catch (Exception ignored) {}
        sp(c).edit().putString("goals", a.toString()).apply();
    }

    static synchronized void add(Context c, String title) {
        List<Goal> l = goals(c);
        Goal g = new Goal();
        g.id = g.created = System.currentTimeMillis();
        g.title = title;
        l.add(g);
        save(c, l);
    }

    static synchronized void delete(Context c, long id) {
        List<Goal> l = goals(c);
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).id == id && l.get(i).doneDay.isEmpty()) l.remove(i);
        }
        save(c, l);
    }

    static int maxClaim(Context c, Goal g) {
        return StudyRules.maxClaim(System.currentTimeMillis(), g.created, sp(c).getLong("last_done", 0));
    }

    /**
     * Marks a goal done, adding "minutes" of self-reported time on top of anything focus sessions
     * already counted for it. Returns the screen minutes this added.
     */
    static synchronized int complete(Context c, long id, int minutes, boolean revise) {
        List<Goal> l = goals(c);
        for (Goal g : l) {
            if (g.id != id || !g.doneDay.isEmpty()) continue;
            int add = Math.max(0, Math.min(minutes, maxClaim(c, g)));
            g.spent += add;
            g.doneDay = day(0);
            save(c, l);
            if (revise) scheduleRevisions(c, g.title);
            return add > 0 ? credit(c, add) : 0;
        }
        return 0;
    }

    /** Adds studied time to today and the totals. Returns the screen minutes this earned. */
    private static int credit(Context c, int minutes) {
        int before = earnedToday(c);
        sp(c).edit()
                .putLong("last_done", System.currentTimeMillis())
                .putInt("d_" + day(0), studied(c, day(0)) + minutes)
                .putInt("total", total(c) + minutes)
                .apply();
        return earnedToday(c) - before;
    }

    // ---- Focus sessions (timed by the app, so nothing is self-reported)

    static synchronized void startFocus(Context c, int minutes, long goalId) {
        sp(c).edit().putInt("f_min", minutes).putLong("f_goal", goalId)
                .remove("f_title")
                .putLong("f_start", SystemClock.elapsedRealtime())
                .putLong("f_wall", System.currentTimeMillis()).apply();
    }

    static synchronized void startFocusWithTitle(Context c, int minutes, String title) {
        sp(c).edit().putInt("f_min", minutes).putLong("f_goal", 0L)
                .putString("f_title", title == null ? "" : title)
                .putLong("f_start", SystemClock.elapsedRealtime())
                .putLong("f_wall", System.currentTimeMillis()).apply();
    }

    /** The goal or planner task the running session is for, or an empty string. */
    static String focusTitle(Context c) {
        long id = sp(c).getLong("f_goal", 0);
        if (id != 0) {
            for (Goal g : goals(c)) if (g.id == id) return g.title;
        }
        return sp(c).getString("f_title", "");
    }

    static boolean focusRunning(Context c) { return sp(c).getInt("f_min", 0) > 0; }

    static int focusPlanned(Context c) { return sp(c).getInt("f_min", 0); }

    /** Time since the session began. A reboot resets the phone's timer, so the wall clock is used then. */
    static long focusElapsed(Context c) {
        long e = SystemClock.elapsedRealtime() - sp(c).getLong("f_start", 0);
        return e >= 0 ? e : Math.max(0, System.currentTimeMillis() - sp(c).getLong("f_wall", 0));
    }

    static long focusLeft(Context c) {
        return focusRunning(c) ? Math.max(0, focusPlanned(c) * 60000L - focusElapsed(c)) : 0;
    }

    /** Ends the session and counts the whole minutes done. Result waits in lastFocus until shown. */
    static synchronized void endFocus(Context c) {
        if (!focusRunning(c)) return;
        int done = StudyRules.focusMinutes(focusElapsed(c), focusPlanned(c));
        long goal = sp(c).getLong("f_goal", 0);
        sp(c).edit().remove("f_min").remove("f_title").apply();
        if (done < 1) return;
        List<Goal> l = goals(c);
        for (Goal g : l) {
            if (g.id == goal && g.doneDay.isEmpty()) g.spent += done;
        }
        save(c, l);
        int gained = credit(c, done);
        sp(c).edit().putInt("r_min", done).putInt("r_gain", gained).putLong("r_goal", goal).apply();
    }

    /** Ends a session whose time is up, even if the focus screen was closed. */
    static void settleFocus(Context c) {
        if (focusRunning(c) && focusLeft(c) == 0) endFocus(c);
    }

    /** {minutes, screen minutes earned, goal id} of a session not yet shown, or null. Clears it. */
    static synchronized long[] takeResult(Context c) {
        int m = sp(c).getInt("r_min", 0);
        if (m == 0) return null;
        long[] r = {m, sp(c).getInt("r_gain", 0), sp(c).getLong("r_goal", 0)};
        sp(c).edit().remove("r_min").apply();
        return r;
    }

    // ---- Spaced revision

    private static void scheduleRevisions(Context c, String title) {
        if (title.startsWith("Revise: ")) return;
        try {
            JSONArray a = new JSONArray(sp(c).getString("revise", "[]"));
            for (int after : StudyRules.REVISE_AFTER) {
                a.put(new JSONObject().put("title", title).put("due", day(-after)));
            }
            sp(c).edit().putString("revise", a.toString()).apply();
        } catch (Exception ignored) {}
    }

    /** Turns revisions that have come due into ordinary goals. */
    private static void materialiseRevisions(Context c) {
        try {
            JSONArray a = new JSONArray(sp(c).getString("revise", "[]")), keep = new JSONArray();
            List<Goal> l = null;
            String today = day(0);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.getString("due").compareTo(today) > 0) {
                    keep.put(o);
                    continue;
                }
                if (l == null) l = stored(c);
                String title = "Revise: " + o.getString("title");
                boolean there = false;
                for (Goal g : l) there |= g.title.equals(title) && g.doneDay.isEmpty();
                if (there) continue;
                Goal g = new Goal();
                g.id = System.currentTimeMillis() + i;
                g.created = Usage.midnight(Calendar.getInstance()).getTimeInMillis();
                g.title = title;
                l.add(g);
            }
            if (keep.length() == a.length()) return;
            if (l != null) save(c, l);
            sp(c).edit().putString("revise", keep.toString()).apply();
        } catch (Exception ignored) {}
    }

    // ---- Exams

    static class Exam {
        String name, date;
        int daysLeft;
    }

    /** Upcoming exams, nearest first. */
    static List<Exam> exams(Context c) {
        List<Exam> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("exams", "[]"));
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            long today = f.parse(day(0)).getTime();
            for (int i = 0; i < a.length(); i++) {
                Exam e = new Exam();
                e.name = a.getJSONObject(i).getString("name");
                e.date = a.getJSONObject(i).getString("date");
                e.daysLeft = (int) Math.round((f.parse(e.date).getTime() - today) / 86400000.0);
                if (e.daysLeft >= 0) out.add(e);
            }
        } catch (Exception ignored) {}
        Collections.sort(out, new Comparator<Exam>() {
            @Override public int compare(Exam x, Exam y) { return x.date.compareTo(y.date); }
        });
        return out;
    }

    private static void saveExams(Context c, List<Exam> l) {
        JSONArray a = new JSONArray();
        try {
            for (Exam e : l) a.put(new JSONObject().put("name", e.name).put("date", e.date));
        } catch (Exception ignored) {}
        sp(c).edit().putString("exams", a.toString()).apply();
    }

    static void addExam(Context c, String name, String date) {
        List<Exam> l = exams(c);
        Exam e = new Exam();
        e.name = name;
        e.date = date;
        l.add(e);
        saveExams(c, l);
    }

    static void removeExam(Context c, String name, String date) {
        List<Exam> l = exams(c);
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).name.equals(name) && l.get(i).date.equals(date)) l.remove(i);
        }
        saveExams(c, l);
    }

    // ---- Totals, streak, settings

    static int studied(Context c, String day) { return sp(c).getInt("d_" + day, 0); }

    static int total(Context c) { return sp(c).getInt("total", 0); }

    static int target(Context c) { return sp(c).getInt("target", 60); }

    static int reward(Context c) { return sp(c).getInt("reward", 10); }

    static void setTarget(Context c, int v) { sp(c).edit().putInt("target", v).apply(); }

    static void setReward(Context c, int v) { sp(c).edit().putInt("reward", v).apply(); }

    static int streak(Context c) {
        Map<String, Integer> days = new HashMap<>();
        String[] keys = new String[400];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = day(i);
            days.put(keys[i], studied(c, keys[i]));
        }
        return StudyRules.streak(days, keys, target(c));
    }

    static int earnedToday(Context c) {
        return StudyRules.earned(studied(c, day(0)), reward(c), DAILY_CAP);
    }

    // ---- Reward apps and the wallet

    static Set<String> apps(Context c) {
        return new HashSet<>(sp(c).getStringSet("apps", new HashSet<String>()));
    }

    static boolean isReward(Context c, String pkg) { return apps(c).contains(pkg); }

    private static long rawUsed(Context c, Set<String> apps) {
        if (apps.isEmpty() || !Usage.hasAccess(c)) return 0;
        Map<String, long[]> m = Usage.range(c, Usage.midnight(Calendar.getInstance()).getTimeInMillis(), 1);
        long sum = 0;
        for (String p : apps) {
            long[] a = m.get(p);
            if (a != null) sum += a[0];
        }
        return sum;
    }

    /** Time spent in reward apps today that counts against the wallet. */
    static long usedMs(Context c) {
        long base = day(0).equals(sp(c).getString("base_day", "")) ? sp(c).getLong("base", 0) : 0;
        return Math.max(0, rawUsed(c, apps(c)) - base);
    }

    /** Changing the list keeps what was already spent, without charging for use before an app was added. */
    static void setApps(Context c, Set<String> s) {
        long spent = usedMs(c);
        long base = rawUsed(c, s) - spent;
        sp(c).edit().putStringSet("apps", new HashSet<>(s))
                .putString("base_day", day(0)).putLong("base", base).apply();
    }

    static long leftMs(Context c) {
        return Math.max(0, earnedToday(c) * 60000L - usedMs(c));
    }
}
