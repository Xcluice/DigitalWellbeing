package com.xcluice.digitalwellbeing;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.Process;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Usage {
    private Usage() {}

    private static final String PREFS = "dw_prefs";
    private static final String KEY = "h";

    static boolean hasAccess(Context c) {
        AppOpsManager a = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int m = a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        return m == AppOpsManager.MODE_ALLOWED;
    }

    static Set<String> hidden(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new HashSet<>(p.getStringSet(KEY, new HashSet<String>()));
    }

    static void saveHidden(Context c, Set<String> s) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY, new HashSet<>(s)).apply();
    }

    private static Set<String> launchCache;
    private static long launchAt;

    static synchronized Set<String> launchable(Context c) {
        long n = System.currentTimeMillis();
        if (launchCache != null && n - launchAt < 300000L) return launchCache;
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> l = c.getPackageManager().queryIntentActivities(i, 0);
        Set<String> s = new HashSet<>();
        for (ResolveInfo r : l) s.add(r.activityInfo.packageName);
        s.remove(c.getPackageName());
        launchCache = s;
        launchAt = n;
        return s;
    }

    static Calendar midnight(Calendar in) {
        Calendar c = (Calendar) in.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    /** Sunday 00:00 of the week containing the given date. */
    static Calendar weekStart(Calendar in) {
        Calendar c = midnight(in);
        c.add(Calendar.DAY_OF_YEAR, -(c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY));
        return c;
    }

    /**
     * Instant (0ms) read of any already-archived days in this week from HistoryStore,
     * so MainActivity can render immediately on cold start before OS queries finish.
     */
    static Map<String, long[]> weekFastCached(Context c, long weekStartMs) {
        Map<String, long[]> out = new HashMap<>();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(weekStartMs);
        boolean any = false;
        for (int i = 0; i < 7; i++) {
            long ds = cal.getTimeInMillis();
            Map<String, Long> cached = HistoryStore.getDayTime(c, ds);
            if (cached != null) {
                any = true;
                for (Map.Entry<String, Long> en : cached.entrySet()) {
                    long[] arr = out.get(en.getKey());
                    if (arr == null) { arr = new long[7]; out.put(en.getKey(), arr); }
                    arr[i] = en.getValue();
                }
            }
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        return any ? out : null;
    }

    /** package -> foreground ms for each of the 7 days (Sun..Sat) of the week starting at weekStartMs. */
    static Map<String, long[]> week(Context c, long weekStartMs) {
        return range(c, weekStartMs, 7);
    }

    /**
     * package -> foreground ms for each of n consecutive days starting at startMs (a midnight).
     * Uses HistoryStore for archived past days, narrow queryEvents for recent uncached days,
     * and falls back to UsageStatsManager INTERVAL_DAILY / INTERVAL_WEEKLY for older weeks
     * beyond Android's ~7-10 day UsageEvents retention window.
     */
    static Map<String, long[]> range(Context c, long weekStartMs, int n) {
        Map<String, long[]> out = new HashMap<>();
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return out;
        long now = System.currentTimeMillis();
        long todayStart = midnight(Calendar.getInstance()).getTimeInMillis();
        long[] b = new long[n + 1];
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(weekStartMs);
        for (int i = 0; i <= n; i++) {
            b[i] = cal.getTimeInMillis();
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        long end = Math.min(now, b[n]);
        if (end <= b[0]) return out;

        // 1) Fill any completed past days already archived in HistoryStore (instant!)
        boolean[] need = new boolean[n];
        int firstNeed = -1, lastNeed = -1;
        for (int i = 0; i < n; i++) {
            if (b[i] >= end) continue;
            if (b[i] < todayStart) {
                Map<String, Long> cached = HistoryStore.getDayTime(c, b[i]);
                if (cached != null) {
                    for (Map.Entry<String, Long> en : cached.entrySet()) {
                        long[] arr = out.get(en.getKey());
                        if (arr == null) { arr = new long[n]; out.put(en.getKey(), arr); }
                        arr[i] = en.getValue();
                    }
                    continue;
                }
            }
            need[i] = true;
            if (firstNeed < 0) firstNeed = i;
            lastNeed = i;
        }
        if (firstNeed < 0) return out;

        Set<String> ok = launchable(c);

        // 2) Query exact UsageEvents ONLY for the missing days that fall within Android's ~10-day event window
        long eventsCutoff = todayStart - 10L * 86400000L;
        int evFirst = -1, evLast = -1;
        for (int i = firstNeed; i <= lastNeed; i++) {
            if (need[i] && b[i + 1] > eventsCutoff) {
                if (evFirst < 0) evFirst = i;
                evLast = i;
            }
        }
        if (evFirst >= 0) {
            long evStart = b[evFirst];
            long evEnd = Math.min(end, b[evLast + 1]);
            UsageEvents ev = usm.queryEvents(evStart, evEnd);
            UsageEvents.Event e = new UsageEvents.Event();
            String cur = null;
            long curStart = 0, lastTs = evStart;
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                int t = e.getEventType();
                long ts = e.getTimeStamp();
                String pkg = e.getPackageName();
                lastTs = ts;
                if (t == 1) { // MOVE_TO_FOREGROUND / ACTIVITY_RESUMED
                    if (cur != null && !cur.equals(pkg)) {
                        addNeeded(out, ok, cur, curStart, ts, b, need, n);
                        cur = null;
                    }
                    if (cur == null) { cur = pkg; curStart = ts; }
                } else if (t == 2) { // MOVE_TO_BACKGROUND / ACTIVITY_PAUSED
                    if (cur != null && cur.equals(pkg)) {
                        addNeeded(out, ok, cur, curStart, ts, b, need, n);
                        cur = null;
                    }
                } else if (t == 16 || t == 17 || t == 26) { // screen off / keyguard / shutdown
                    if (cur != null) {
                        addNeeded(out, ok, cur, curStart, ts, b, need, n);
                        cur = null;
                    }
                }
            }
            if (cur != null) {
                android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
                long stop = pm.isInteractive() ? evEnd : Math.min(evEnd, lastTs + 60000L);
                addNeeded(out, ok, cur, curStart, stop, b, need, n);
            }
        }

        // 3) Fallback for older past days where UsageEvents was pruned: INTERVAL_DAILY
        boolean anyDayHadData = false;
        for (int i = firstNeed; i <= lastNeed; i++) {
            if (!need[i]) continue;
            long daySum = sumDay(out, i);
            if (daySum > 0) {
                anyDayHadData = true;
                continue;
            }
            if (b[i] < todayStart) {
                long qEnd = Math.min(end, b[i + 1]);
                List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, b[i], qEnd);
                if (stats != null) {
                    for (UsageStats s : stats) {
                        long fg = s.getTotalTimeInForeground();
                        if (fg <= 0) continue;
                        String pkg = s.getPackageName();
                        if (!ok.contains(pkg)) continue;
                        // Ensure this daily bucket actually belongs to day i
                        long mid = (s.getFirstTimeStamp() + s.getLastTimeStamp()) / 2L;
                        if (mid < b[i] - 3600000L || mid >= b[i + 1] + 3600000L) continue;
                        long[] arr = out.get(pkg);
                        if (arr == null) { arr = new long[n]; out.put(pkg, arr); }
                        arr[i] += fg;
                        anyDayHadData = true;
                    }
                }
            }
        }

        // 4) Fallback for even older past weeks (2-6+ weeks back) where INTERVAL_DAILY was pruned: INTERVAL_WEEKLY
        if (n == 7 && !anyDayHadData && b[6] < todayStart) {
            List<UsageStats> wStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, b[0], b[7]);
            if (wStats != null && !wStats.isEmpty()) {
                Map<String, Long> weekTotals = new HashMap<>();
                for (UsageStats s : wStats) {
                    long fg = s.getTotalTimeInForeground();
                    if (fg <= 0) continue;
                    String pkg = s.getPackageName();
                    if (!ok.contains(pkg)) continue;
                    if (s.getLastTimeStamp() < b[0] || s.getFirstTimeStamp() > b[7]) continue;
                    Long prev = weekTotals.get(pkg);
                    weekTotals.put(pkg, prev == null ? fg : prev + fg);
                }
                if (!weekTotals.isEmpty()) {
                    for (Map.Entry<String, Long> en : weekTotals.entrySet()) {
                        long perDay = en.getValue() / 7L;
                        if (perDay <= 0) continue;
                        long[] arr = out.get(en.getKey());
                        if (arr == null) { arr = new long[7]; out.put(en.getKey(), arr); }
                        for (int i = 0; i < 7; i++) if (need[i]) arr[i] = perDay;
                    }
                }
            }
        }

        // 5) Persist newly computed completed past days into HistoryStore so they load in 0ms forever
        boolean archivedAny = false;
        for (int i = firstNeed; i <= lastNeed; i++) {
            if (!need[i] || b[i] >= todayStart) continue;
            Map<String, Long> dayMap = new HashMap<>();
            for (Map.Entry<String, long[]> en : out.entrySet()) {
                long v = en.getValue()[i];
                if (v > 0) dayMap.put(en.getKey(), v);
            }
            if (!dayMap.isEmpty()) {
                HistoryStore.putDayTime(c, b[i], dayMap);
                archivedAny = true;
            }
        }
        if (archivedAny) HistoryStore.flushAsync(c);

        return out;
    }

    private static long sumDay(Map<String, long[]> out, int i) {
        long s = 0;
        for (long[] a : out.values()) s += a[i];
        return s;
    }

    private static void addNeeded(Map<String, long[]> out, Set<String> ok, String pkg,
                                  long s, long e, long[] b, boolean[] need, int n) {
        if (!ok.contains(pkg) || e <= s) return;
        if (e - s > 6 * 3600000L) e = s + 6 * 3600000L;
        long[] arr = out.get(pkg);
        for (int i = 0; i < n; i++) {
            if (!need[i]) continue;
            long lo = Math.max(s, b[i]);
            long hi = Math.min(e, b[i + 1]);
            if (hi > lo) {
                if (arr == null) { arr = new long[n]; out.put(pkg, arr); }
                arr[i] += hi - lo;
            }
        }
    }

    /** package -> foreground ms today, excluding hidden apps. Fast 1-day query. */
    static Map<String, Long> today(Context c) {
        long start = midnight(Calendar.getInstance()).getTimeInMillis();
        Map<String, long[]> m = range(c, start, 1);
        Set<String> h = hidden(c);
        Map<String, Long> out = new HashMap<>();
        for (Map.Entry<String, long[]> en : m.entrySet()) {
            if (!h.contains(en.getKey()) && en.getValue()[0] > 0) out.put(en.getKey(), en.getValue()[0]);
        }
        return out;
    }

    static String fmtShort(long ms) {
        long m = ms / 60000, h = m / 60;
        m %= 60;
        if (h > 0 && m > 0) return h + "h " + m + "m";
        if (h > 0) return h + "h";
        return m + "m";
    }

    static class Detail {
        long[] hours = new long[24];
        int opens;
        long lastEnd;
    }

    /** Hour-by-hour foreground time (and number of opens) for one app on the day starting at dayStart. */
    static Detail detail(Context c, String pkg, long dayStart) {
        Detail d = new Detail();
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return d;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(dayStart);
        cal.add(Calendar.DAY_OF_YEAR, 1);
        long end = Math.min(System.currentTimeMillis(), cal.getTimeInMillis());
        if (end <= dayStart) return d;
        UsageEvents ev = usm.queryEvents(dayStart, end);
        UsageEvents.Event e = new UsageEvents.Event();
        String cur = null;
        long curStart = 0, lastTs = dayStart;
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            int t = e.getEventType();
            long ts = e.getTimeStamp();
            String p = e.getPackageName();
            lastTs = ts;
            if (t == 1) {
                if (cur != null && !cur.equals(p)) {
                    if (cur.equals(pkg)) addHours(d, curStart, ts, dayStart);
                    cur = null;
                }
                if (cur == null) { cur = p; curStart = ts; if (p.equals(pkg)) d.opens++; }
            } else if (t == 2) {
                if (cur != null && cur.equals(p)) {
                    if (cur.equals(pkg)) addHours(d, curStart, ts, dayStart);
                    cur = null;
                }
            } else if (t == 16 || t == 17 || t == 26) {
                if (cur != null) {
                    if (cur.equals(pkg)) addHours(d, curStart, ts, dayStart);
                    cur = null;
                }
            }
        }
        if (cur != null && cur.equals(pkg)) {
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            long stop = pm.isInteractive() ? end : Math.min(end, lastTs + 60000L);
            addHours(d, curStart, stop, dayStart);
        }
        return d;
    }

    private static void addHours(Detail d, long s, long e, long dayStart) {
        if (e <= s) return;
        if (e - s > 6 * 3600000L) e = s + 6 * 3600000L;
        if (e > d.lastEnd) d.lastEnd = e;
        for (int h = 0; h < 24; h++) {
            long lo = Math.max(s, dayStart + h * 3600000L);
            long hi = Math.min(e, dayStart + (h + 1) * 3600000L);
            if (hi > lo) d.hours[h] += hi - lo;
        }
    }

    // ---- Colour options
    static int accent(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("acc", 0xFF8AB4F8);
    }

    static int thLow(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("th_low", 1);
    }

    static int thHigh(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("th_high", 6);
    }

    static void setColors(Context c, int accent, int low, int high) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("acc", accent).putInt("th_low", low).putInt("th_high", high).apply();
    }

    // ---- Notification settings
    static boolean notifUpd(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("n_upd", true);
    }

    static boolean notifSum(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("n_sum", true);
    }

    static void setNotifs(Context c, boolean upd, boolean sum) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("n_upd", upd).putBoolean("n_sum", sum).apply();
    }

    // ---- App timers
    static int limit(Context c, String pkg) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("lim_" + pkg, 0);
    }

    static void setLimit(Context c, String pkg, int minutes) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        if (minutes <= 0) e.remove("lim_" + pkg); else e.putInt("lim_" + pkg, minutes);
        e.apply();
    }

    static void ignoreToday(Context c, String pkg) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("ign_" + pkg, midnight(Calendar.getInstance()).getTimeInMillis()).apply();
    }

    static boolean ignored(Context c, String pkg) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("ign_" + pkg, 0)
                == midnight(Calendar.getInstance()).getTimeInMillis();
    }

    // ---- YouTube Shorts counter
    static boolean shortsOn(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("sh_on", true);
    }

    static int shortsLimit(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("sh_lim", 50);
    }

    static void setShorts(Context c, boolean on, int limit) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("sh_on", on).putInt("sh_lim", Math.max(1, limit)).apply();
    }

    static synchronized int shortsCount(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return p.getLong("sh_day", 0) == midnight(Calendar.getInstance()).getTimeInMillis()
                ? p.getInt("sh_cnt", 0) : 0;
    }

    static synchronized int shortsAdd(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long m = midnight(Calendar.getInstance()).getTimeInMillis();
        int n = (p.getLong("sh_day", 0) == m ? p.getInt("sh_cnt", 0) : 0) + 1;
        p.edit().putLong("sh_day", m).putInt("sh_cnt", n).apply();
        return n;
    }

    static synchronized void shortsReset(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("sh_cnt").remove("sh_day").apply();
    }

    // ---- App packs: a group of apps that share one daily time limit
    static class Pack {
        String id = Long.toString(System.currentTimeMillis(), 36);
        String name = "";
        int limit = 60;
        Set<String> pkgs = new LinkedHashSet<>();
    }

    static List<Pack> packs(Context c) {
        List<Pack> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("packs", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Pack k = new Pack();
                k.id = o.getString("id");
                k.name = o.optString("name", "Pack");
                k.limit = o.optInt("limit", 60);
                JSONArray ps = o.optJSONArray("pkgs");
                if (ps != null) for (int j = 0; j < ps.length(); j++) k.pkgs.add(ps.getString(j));
                out.add(k);
            }
        } catch (Exception ignored) {}
        return out;
    }

    static void savePacks(Context c, List<Pack> l) {
        JSONArray a = new JSONArray();
        try {
            for (Pack k : l) {
                JSONObject o = new JSONObject();
                o.put("id", k.id);
                o.put("name", k.name);
                o.put("limit", k.limit);
                JSONArray ps = new JSONArray();
                for (String p : k.pkgs) ps.put(p);
                o.put("pkgs", ps);
                a.put(o);
            }
        } catch (Exception ignored) {}
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("packs", a.toString()).apply();
    }

    static Pack pack(Context c, String id) {
        if (id == null) return null;
        for (Pack k : packs(c)) if (k.id.equals(id)) return k;
        return null;
    }

    static long packUsed(Pack k, Map<String, long[]> today) {
        long s = 0;
        for (String p : k.pkgs) {
            long[] a = today.get(p);
            if (a != null && a.length > 0) s += a[0];
        }
        return s;
    }

    static void ignorePackToday(Context c, String id) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("pign_" + id, midnight(Calendar.getInstance()).getTimeInMillis()).apply();
    }

    static boolean packIgnored(Context c, String id) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("pign_" + id, 0)
                == midnight(Calendar.getInstance()).getTimeInMillis();
    }

    static boolean serviceOn(Context c) {
        String s = android.provider.Settings.Secure.getString(c.getContentResolver(),
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(c.getPackageName() + "/");
    }

    static String fmtTotal(long ms) {
        long m = ms / 60000, h = m / 60;
        m %= 60;
        if (h > 0 && m > 0) return h + " hr, " + m + " min";
        if (h > 0) return h + " hr";
        return m + " min";
    }

    static String fmtRow(long ms) {
        long m = ms / 60000, h = m / 60;
        m %= 60;
        if (h > 0) return m > 0 ? h + " hr, " + m + " min" : h + " hr";
        return m == 1 ? "1 minute" : m + " minutes";
    }
}
