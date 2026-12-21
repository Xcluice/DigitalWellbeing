package com.xcluice.digitalwellbeing;

import android.Manifest;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.TrafficStats;
import android.os.Build;
import android.telephony.TelephonyManager;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Data usage queries (per-app historical via NetworkStatsManager + live throughput via TrafficStats). */
final class NetUsage {
    private NetUsage() {}

    static class R {
        long wifiFg, wifiBg, mobFg, mobBg;
        boolean mobileDenied;
        long fg() { return wifiFg + mobFg; }
        long bg() { return wifiBg + mobBg; }
        long total() { return fg() + bg(); }
    }

    static R query(Context c, String pkg, long start, long end) {
        R r = new R();
        int uid;
        try { uid = c.getPackageManager().getApplicationInfo(pkg, 0).uid; } catch (Exception e) { return r; }
        NetworkStatsManager nsm = (NetworkStatsManager) c.getSystemService(Context.NETWORK_STATS_SERVICE);
        if (nsm == null) return r;
        try {
            sum(nsm.querySummary(ConnectivityManager.TYPE_WIFI, null, start, end), uid, r, false);
        } catch (Exception ignored) {}
        try {
            String sub = null;
            if (Build.VERSION.SDK_INT < 29) {
                if (c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                    r.mobileDenied = true;
                    return r;
                }
                TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
                sub = tm != null ? tm.getSubscriberId() : null;
            }
            sum(nsm.querySummary(ConnectivityManager.TYPE_MOBILE, sub, start, end), uid, r, true);
        } catch (Exception ignored) {}
        return r;
    }

    /** Fast single-pass query returning uid -> total bytes (Wi-Fi + Mobile, fg + bg) for [start, end]. */
    static Map<Integer, Long> queryAllForDay(Context c, long start, long end) {
        Map<Integer, Long> out = new HashMap<>();
        NetworkStatsManager nsm = (NetworkStatsManager) c.getSystemService(Context.NETWORK_STATS_SERVICE);
        if (nsm == null) return out;
        try {
            accumulate(nsm.querySummary(ConnectivityManager.TYPE_WIFI, null, start, end), out);
        } catch (Exception ignored) {}
        try {
            String sub = null;
            if (Build.VERSION.SDK_INT < 29) {
                if (c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                    return out;
                }
                TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
                sub = tm != null ? tm.getSubscriberId() : null;
            }
            accumulate(nsm.querySummary(ConnectivityManager.TYPE_MOBILE, sub, start, end), out);
        } catch (Exception ignored) {}
        return out;
    }

    private static void accumulate(NetworkStats ns, Map<Integer, Long> out) {
        if (ns == null) return;
        NetworkStats.Bucket b = new NetworkStats.Bucket();
        while (ns.hasNextBucket()) {
            ns.getNextBucket(b);
            long bytes = b.getRxBytes() + b.getTxBytes();
            if (bytes <= 0) continue;
            int uid = b.getUid();
            Long prev = out.get(uid);
            out.put(uid, prev == null ? bytes : prev + bytes);
        }
        ns.close();
    }

    private static void sum(NetworkStats ns, int uid, R r, boolean mobile) {
        if (ns == null) return;
        NetworkStats.Bucket b = new NetworkStats.Bucket();
        while (ns.hasNextBucket()) {
            ns.getNextBucket(b);
            if (b.getUid() != uid) continue;
            long bytes = b.getRxBytes() + b.getTxBytes();
            boolean fg = b.getState() == NetworkStats.Bucket.STATE_FOREGROUND;
            if (mobile) { if (fg) r.mobFg += bytes; else r.mobBg += bytes; }
            else { if (fg) r.wifiFg += bytes; else r.wifiBg += bytes; }
        }
        ns.close();
    }

    /** Live cumulative bytes for a single app UID, or -1 if unsupported. */
    static long uidBytesNow(int uid) {
        if (uid < 0) return -1L;
        long rx = TrafficStats.getUidRxBytes(uid);
        long tx = TrafficStats.getUidTxBytes(uid);
        if (rx == TrafficStats.UNSUPPORTED || tx == TrafficStats.UNSUPPORTED) return -1L;
        return rx + tx;
    }

    static long totalRxNow() {
        long v = TrafficStats.getTotalRxBytes();
        return v == TrafficStats.UNSUPPORTED ? -1L : v;
    }

    static long totalTxNow() {
        long v = TrafficStats.getTotalTxBytes();
        return v == TrafficStats.UNSUPPORTED ? -1L : v;
    }

    static String fmt(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return (b / 1024) + " KB";
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GB", b / 1073741824.0);
    }

    static String fmtCompact(long b) {
        if (b <= 0) return "0 KB";
        if (b < 1024) return "1 KB";
        if (b < 1024 * 1024) return (b / 1024) + " KB";
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GB", b / 1073741824.0);
    }

    /** GlassWire-style live speed formatter (KB/s or MB/s). */
    static String fmtRate(long bytesPerSec) {
        if (bytesPerSec <= 0) return "0 KB/s";
        double kb = bytesPerSec / 1024.0;
        if (kb < 10.0) return String.format(Locale.US, "%.1f KB/s", kb);
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB/s", kb);
        return String.format(Locale.US, "%.1f MB/s", kb / 1024.0);
    }
}
