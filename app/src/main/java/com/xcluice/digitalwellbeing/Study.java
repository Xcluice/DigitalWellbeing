package com.xcluice.digitalwellbeing;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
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

    /** Marks a goal done with the time it took. Returns the screen minutes this added. */
    static synchronized int complete(Context c, long id, int minutes) {
        List<Goal> l = goals(c);
        for (Goal g : l) {
            if (g.id != id || !g.doneDay.isEmpty()) continue;
            int before = earnedToday(c);
            g.spent = Math.min(minutes, maxClaim(c, g));
            g.doneDay = day(0);
            save(c, l);
            sp(c).edit()
                    .putLong("last_done", System.currentTimeMillis())
                    .putInt("d_" + day(0), studied(c, day(0)) + g.spent)
                    .putInt("total", total(c) + g.spent)
                    .apply();
            return earnedToday(c) - before;
        }
        return 0;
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
