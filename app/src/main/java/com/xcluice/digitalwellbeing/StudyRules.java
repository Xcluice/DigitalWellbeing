package com.xcluice.digitalwellbeing;

import java.util.Map;

/** The earning and streak rules, in plain Java so they can be tested without a phone. */
final class StudyRules {
    private StudyRules() {}

    /** Screen minutes earned for studied minutes: every 30 minutes studied earns "reward" minutes. */
    static int earned(int studiedMin, int reward, int cap) {
        return Math.min(cap, studiedMin * reward / 30);
    }

    /**
     * The most that can honestly be claimed: the time that has passed since the goal was added, or since
     * the last goal was finished if that is later, so the same hour can't be counted twice.
     */
    static int maxClaim(long now, long created, long lastDone) {
        long from = Math.max(created, lastDone);
        return (int) Math.max(0, Math.min(12 * 60, (now - from) / 60000L));
    }

    /**
     * Days in a row that reached the target. keys[0] is today, keys[1] yesterday and so on. A today that
     * isn't finished yet does not break the streak.
     */
    static int streak(Map<String, Integer> days, String[] keys, int target) {
        int n = 0;
        for (int i = 0; i < keys.length; i++) {
            Integer m = days.get(keys[i]);
            if (m != null && m >= target) n++;
            else if (i > 0) break;
        }
        return n;
    }

    /** Level 1 starts at zero; each level needs one hour more than the one before (1h, 2h, 3h...). */
    static int level(int totalMin) {
        int lv = 1, need = 60;
        while (totalMin >= need) {
            totalMin -= need;
            need += 60;
            lv++;
        }
        return lv;
    }
}
