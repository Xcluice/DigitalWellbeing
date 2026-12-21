package com.xcluice.digitalwellbeing;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Lightweight on-device archive of completed past days (screen time + per-UID data usage).
 * Preserves unlimited past weeks even after Android prunes UsageEvents (~7-10 days),
 * and makes cold starts and week switching near-instant.
 */
final class HistoryStore {
    private HistoryStore() {}

    private static final String FILE = "dw_history.json";
    private static boolean loaded;
    private static final Map<Long, Map<String, Long>> timeDays = new HashMap<>();
    private static final Map<Long, Map<Integer, Long>> netDays = new HashMap<>();
    private static volatile boolean dirty;

    private static synchronized void ensureLoaded(Context c) {
        if (loaded) return;
        loaded = true;
        File f = new File(c.getFilesDir(), FILE);
        if (!f.exists()) return;
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            JSONObject root = new JSONObject(bo.toString("UTF-8"));
            JSONObject tObj = root.optJSONObject("t");
            if (tObj != null) {
                Iterator<String> keys = tObj.keys();
                while (keys.hasNext()) {
                    String dk = keys.next();
                    long day = Long.parseLong(dk);
                    JSONObject apps = tObj.optJSONObject(dk);
                    if (apps == null) continue;
                    Map<String, Long> m = new HashMap<>();
                    Iterator<String> pk = apps.keys();
                    while (pk.hasNext()) {
                        String p = pk.next();
                        long v = apps.optLong(p, 0L);
                        if (v > 0) m.put(p, v);
                    }
                    timeDays.put(day, m);
                }
            }
            JSONObject nObj = root.optJSONObject("n");
            if (nObj != null) {
                Iterator<String> keys = nObj.keys();
                while (keys.hasNext()) {
                    String dk = keys.next();
                    long day = Long.parseLong(dk);
                    JSONObject uids = nObj.optJSONObject(dk);
                    if (uids == null) continue;
                    Map<Integer, Long> m = new HashMap<>();
                    Iterator<String> uk = uids.keys();
                    while (uk.hasNext()) {
                        String u = uk.next();
                        long v = uids.optLong(u, 0L);
                        if (v > 0) m.put(Integer.parseInt(u), v);
                    }
                    netDays.put(day, m);
                }
            }
        } catch (Exception ignored) {}
    }

    static synchronized Map<String, Long> getDayTime(Context c, long dayStart) {
        ensureLoaded(c);
        Map<String, Long> m = timeDays.get(dayStart);
        return m == null ? null : new HashMap<>(m);
    }

    static synchronized void putDayTime(Context c, long dayStart, Map<String, Long> map) {
        ensureLoaded(c);
        if (map == null || map.isEmpty()) return;
        timeDays.put(dayStart, new HashMap<>(map));
        dirty = true;
    }

    static synchronized Map<Integer, Long> getDayNet(Context c, long dayStart) {
        ensureLoaded(c);
        Map<Integer, Long> m = netDays.get(dayStart);
        return m == null ? null : new HashMap<>(m);
    }

    static synchronized void putDayNet(Context c, long dayStart, Map<Integer, Long> map) {
        ensureLoaded(c);
        if (map == null || map.isEmpty()) return;
        netDays.put(dayStart, new HashMap<>(map));
        dirty = true;
    }

    static void flushAsync(final Context c) {
        if (!dirty) return;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() { flush(app); }
        }).start();
    }

    private static synchronized void flush(Context c) {
        if (!dirty) return;
        dirty = false;
        try {
            JSONObject root = new JSONObject();
            JSONObject tObj = new JSONObject();
            for (Map.Entry<Long, Map<String, Long>> en : timeDays.entrySet()) {
                JSONObject apps = new JSONObject();
                for (Map.Entry<String, Long> a : en.getValue().entrySet()) {
                    if (a.getValue() > 0) apps.put(a.getKey(), a.getValue());
                }
                tObj.put(String.valueOf(en.getKey()), apps);
            }
            JSONObject nObj = new JSONObject();
            for (Map.Entry<Long, Map<Integer, Long>> en : netDays.entrySet()) {
                JSONObject uids = new JSONObject();
                for (Map.Entry<Integer, Long> a : en.getValue().entrySet()) {
                    if (a.getValue() > 0) uids.put(String.valueOf(a.getKey()), a.getValue());
                }
                nObj.put(String.valueOf(en.getKey()), uids);
            }
            root.put("t", tObj);
            root.put("n", nObj);
            byte[] data = root.toString().getBytes("UTF-8");
            File tmp = new File(c.getFilesDir(), FILE + ".tmp");
            File dst = new File(c.getFilesDir(), FILE);
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
            }
            if (!tmp.renameTo(dst)) {
                try (FileOutputStream out = new FileOutputStream(dst)) {
                    out.write(data);
                }
                tmp.delete();
            }
        } catch (Exception ignored) {}
    }
}
