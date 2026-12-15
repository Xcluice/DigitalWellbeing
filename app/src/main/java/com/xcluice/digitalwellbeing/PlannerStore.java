package com.xcluice.digitalwellbeing;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Local JSON store for multi-day Study Plans, expandable formula notes, and interactive Flashcards.
 * Pre-seeds the 15-Day Class 10 Head-Start Sprint and key formula flashcards on first run.
 */
final class PlannerStore {
    private PlannerStore() {}

    static class Block {
        String id;
        String dayLabel;
        String dateLabel;
        String mathTitle;
        boolean mathDone;
        String sciTitle;
        boolean sciDone;
        String goalText;
        boolean goalDone;
        String formulaGuide;
        String notes;
    }

    static class Plan {
        String id;
        String name;
        String subtitle;
        List<Block> blocks = new ArrayList<>();
    }

    static class Flashcard {
        String id;
        String subject;
        String front;
        String back;
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("planner", Context.MODE_PRIVATE);
    }

    private static void ensureSeeded(Context c) {
        SharedPreferences p = sp(c);
        if (!p.contains("plans")) {
            List<Plan> list = new ArrayList<>();
            Plan preset = build15DayPreset();
            list.add(preset);
            savePlans(c, list);
            p.edit().putString("active_plan", preset.id).apply();
        }
        if (!p.contains("cards")) {
            saveFlashcards(c, buildDefaultCards());
        }
    }

    static synchronized List<Plan> plans(Context c) {
        ensureSeeded(c);
        List<Plan> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("plans", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Plan p = new Plan();
                p.id = o.optString("id");
                p.name = o.optString("name");
                p.subtitle = o.optString("subtitle");
                JSONArray ba = o.optJSONArray("blocks");
                if (ba != null) {
                    for (int j = 0; j < ba.length(); j++) {
                        JSONObject bo = ba.getJSONObject(j);
                        Block b = new Block();
                        b.id = bo.optString("id");
                        b.dayLabel = bo.optString("day");
                        b.dateLabel = bo.optString("date");
                        b.mathTitle = bo.optString("math");
                        b.mathDone = bo.optBoolean("mathDone");
                        b.sciTitle = bo.optString("sci");
                        b.sciDone = bo.optBoolean("sciDone");
                        b.goalText = bo.optString("goal");
                        b.goalDone = bo.optBoolean("goalDone");
                        b.formulaGuide = bo.optString("guide");
                        b.notes = bo.optString("notes");
                        p.blocks.add(b);
                    }
                }
                out.add(p);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void savePlans(Context c, List<Plan> list) {
        JSONArray a = new JSONArray();
        try {
            for (Plan p : list) {
                JSONObject o = new JSONObject();
                o.put("id", p.id);
                o.put("name", p.name);
                o.put("subtitle", p.subtitle);
                JSONArray ba = new JSONArray();
                for (Block b : p.blocks) {
                    JSONObject bo = new JSONObject();
                    bo.put("id", b.id);
                    bo.put("day", b.dayLabel);
                    bo.put("date", b.dateLabel);
                    bo.put("math", b.mathTitle);
                    bo.put("mathDone", b.mathDone);
                    bo.put("sci", b.sciTitle);
                    bo.put("sciDone", b.sciDone);
                    bo.put("goal", b.goalText);
                    bo.put("goalDone", b.goalDone);
                    bo.put("guide", b.formulaGuide);
                    bo.put("notes", b.notes);
                    ba.put(bo);
                }
                o.put("blocks", ba);
                a.put(o);
            }
        } catch (Exception ignored) {}
        sp(c).edit().putString("plans", a.toString()).apply();
    }

    static synchronized Plan activePlan(Context c) {
        List<Plan> list = plans(c);
        if (list.isEmpty()) {
            Plan preset = build15DayPreset();
            list.add(preset);
            savePlans(c, list);
            sp(c).edit().putString("active_plan", preset.id).apply();
            return preset;
        }
        String activeId = sp(c).getString("active_plan", "");
        for (Plan p : list) {
            if (p.id.equals(activeId)) return p;
        }
        sp(c).edit().putString("active_plan", list.get(0).id).apply();
        return list.get(0);
    }

    static synchronized void setActivePlan(Context c, String planId) {
        sp(c).edit().putString("active_plan", planId).apply();
    }

    static synchronized Plan createPlan(Context c, String name, String subtitle) {
        List<Plan> list = plans(c);
        Plan p = new Plan();
        p.id = "plan_" + System.currentTimeMillis();
        p.name = name;
        p.subtitle = subtitle;
        list.add(0, p);
        savePlans(c, list);
        setActivePlan(c, p.id);
        return p;
    }

    static synchronized void deletePlan(Context c, String planId) {
        List<Plan> list = plans(c);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id.equals(planId)) list.remove(i);
        }
        savePlans(c, list);
        if (!list.isEmpty()) setActivePlan(c, list.get(0).id);
    }

    static synchronized void load15DayPreset(Context c) {
        List<Plan> list = plans(c);
        Plan preset = build15DayPreset();
        for (int i = list.size() - 1; i >= 0; i--) {
            if ("preset_15day".equals(list.get(i).id)) list.remove(i);
        }
        list.add(0, preset);
        savePlans(c, list);
        setActivePlan(c, preset.id);
    }

    static synchronized void addBlock(Context c, String planId, Block b) {
        List<Plan> list = plans(c);
        for (Plan p : list) {
            if (p.id.equals(planId)) {
                if (b.id == null || b.id.isEmpty()) b.id = "blk_" + System.currentTimeMillis();
                p.blocks.add(b);
                break;
            }
        }
        savePlans(c, list);
    }

    static synchronized void deleteBlock(Context c, String planId, String blockId) {
        List<Plan> list = plans(c);
        for (Plan p : list) {
            if (!p.id.equals(planId)) continue;
            for (int i = p.blocks.size() - 1; i >= 0; i--) {
                if (p.blocks.get(i).id.equals(blockId)) p.blocks.remove(i);
            }
            break;
        }
        savePlans(c, list);
    }

    /** Toggles task completion (which: 0 = maths, 1 = science, 2 = daily goal). Returns true if the whole block just became 100% done. */
    static synchronized boolean toggleTask(Context c, String planId, String blockId, int which) {
        List<Plan> list = plans(c);
        boolean blockJustFinished = false;
        for (Plan p : list) {
            if (!p.id.equals(planId)) continue;
            for (Block b : p.blocks) {
                if (!b.id.equals(blockId)) continue;
                boolean wasDone = isBlockComplete(b);
                if (which == 0) b.mathDone = !b.mathDone;
                else if (which == 1) b.sciDone = !b.sciDone;
                else b.goalDone = !b.goalDone;
                blockJustFinished = !wasDone && isBlockComplete(b);
                break;
            }
            break;
        }
        savePlans(c, list);
        return blockJustFinished;
    }

    static synchronized void updateNotes(Context c, String planId, String blockId, String notes) {
        List<Plan> list = plans(c);
        for (Plan p : list) {
            if (!p.id.equals(planId)) continue;
            for (Block b : p.blocks) {
                if (b.id.equals(blockId)) {
                    b.notes = notes == null ? "" : notes;
                    break;
                }
            }
            break;
        }
        savePlans(c, list);
    }

    static boolean isBlockComplete(Block b) {
        boolean mOk = b.mathTitle.isEmpty() || b.mathDone;
        boolean sOk = b.sciTitle.isEmpty() || b.sciDone;
        boolean gOk = b.goalText.isEmpty() || b.goalDone;
        return mOk && sOk && gOk;
    }

    /** Returns {doneTasks, totalTasks, mathDone, mathTotal, sciDone, sciTotal, goalDone, goalTotal}. */
    static int[] progress(Plan p) {
        int[] r = new int[8];
        if (p == null) return r;
        for (Block b : p.blocks) {
            if (!b.mathTitle.isEmpty()) {
                r[1]++; r[3]++;
                if (b.mathDone) { r[0]++; r[2]++; }
            }
            if (!b.sciTitle.isEmpty()) {
                r[1]++; r[5]++;
                if (b.sciDone) { r[0]++; r[4]++; }
            }
            if (!b.goalText.isEmpty()) {
                r[1]++; r[7]++;
                if (b.goalDone) { r[0]++; r[6]++; }
            }
        }
        return r;
    }

    static Block nextPendingBlock(Plan p) {
        if (p == null) return null;
        for (Block b : p.blocks) {
            if (!isBlockComplete(b)) return b;
        }
        return p.blocks.isEmpty() ? null : p.blocks.get(p.blocks.size() - 1);
    }

    // ---- Flashcards

    static synchronized List<Flashcard> flashcards(Context c) {
        ensureSeeded(c);
        List<Flashcard> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("cards", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Flashcard fc = new Flashcard();
                fc.id = o.optString("id");
                fc.subject = o.optString("sub");
                fc.front = o.optString("front");
                fc.back = o.optString("back");
                out.add(fc);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void saveFlashcards(Context c, List<Flashcard> list) {
        JSONArray a = new JSONArray();
        try {
            for (Flashcard fc : list) {
                a.put(new JSONObject().put("id", fc.id).put("sub", fc.subject)
                        .put("front", fc.front).put("back", fc.back));
            }
        } catch (Exception ignored) {}
        sp(c).edit().putString("cards", a.toString()).apply();
    }

    static synchronized void addFlashcard(Context c, String subject, String front, String back) {
        List<Flashcard> list = flashcards(c);
        Flashcard fc = new Flashcard();
        fc.id = "fc_" + System.currentTimeMillis();
        fc.subject = subject;
        fc.front = front;
        fc.back = back;
        list.add(0, fc);
        saveFlashcards(c, list);
    }

    static synchronized void deleteFlashcard(Context c, String id) {
        List<Flashcard> list = flashcards(c);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id.equals(id)) list.remove(i);
        }
        saveFlashcards(c, list);
    }

    // ---- Seeded 15-Day Class 10 Head-Start Preset & Formula Flashcards

    private static Block makeBlock(String id, String day, String date, String math, String sci, String goal, String guide) {
        Block b = new Block();
        b.id = id;
        b.dayLabel = day;
        b.dateLabel = date;
        b.mathTitle = math;
        b.sciTitle = sci;
        b.goalText = goal;
        b.formulaGuide = guide;
        b.notes = "";
        return b;
    }

    private static Plan build15DayPreset() {
        Plan p = new Plan();
        p.id = "preset_15day";
        p.name = "Class 10 Head-Start";
        p.subtitle = "15-Day Sprint · Dec 15 – Dec 29";
        p.blocks.add(makeBlock("b1", "Days 1–2", "Dec 15–16",
                "Ch 3: Pair of Linear Equations",
                "Physics: Human Eye & Colourful World",
                "Master Substitution & Elimination + eye defects (myopia/hypermetropia) and prism dispersion.",
                "a1/a2 ≠ b1/b2 → Unique solution (intersecting)\na1/a2 = b1/b2 = c1/c2 → Infinite solutions (coincident)\na1/a2 = b1/b2 ≠ c1/c2 → No solution (parallel)\nMyopia → Concave lens | Hypermetropia → Convex lens"));
        p.blocks.add(makeBlock("b2", "Days 3–4", "Dec 17–18",
                "Ch 3: Linear Equations (Word Problems)",
                "Chemistry: Chemical Reactions & Equations",
                "Solve age, fraction & digit word problems + practice balancing and reaction types.",
                "2-digit number = 10x + y (reversed = 10y + x)\n5 Types: Combination, Decomposition, Displacement, Double Displacement, Redox\nOxidation = gain O2 / lose H2 | Reduction = lose O2 / gain H2"));
        p.blocks.add(makeBlock("b3", "Days 5–6", "Dec 19–20",
                "Ch 4: Quadratic Equations",
                "Chemistry: Acids, Bases and Salts",
                "Learn quadratic formula & nature of roots (D) + pH scale, baking/washing soda & POP.",
                "x = (−b ± √(b² − 4ac)) / 2a | D = b² − 4ac\n3-Sec Cheat: Split → Flip Sign → Divide by a\nBaking Soda: NaHCO3 | Washing Soda: Na2CO3·10H2O\nPlaster of Paris: CaSO4·½H2O"));
        p.blocks.add(makeBlock("b4", "Days 7–8", "Dec 21–22",
                "Ch 5: Arithmetic Progressions",
                "Biology: Life Processes (Part 1)",
                "Master a_n and S_n formulas + study Nutrition & Respiration with neat labelled diagrams.",
                "nth term: a_n = a + (n − 1)d\nSum: S_n = (n/2)[2a + (n − 1)d] = (n/2)(a + l)\nAerobic: Glucose → Pyruvate → CO2 + H2O + Energy\nAnaerobic (muscle): → Lactic acid + Energy"));
        p.blocks.add(makeBlock("b5", "Days 9–10", "Dec 23–24",
                "Ch 7: Coordinate Geometry",
                "Biology: Life Processes (Part 2)",
                "Practice Distance & Section formulas + master Human Heart circulation & Nephron structure.",
                "Distance = √((x2 − x1)² + (y2 − y1)²)\nSection (m1:m2): ((m1x2+m2x1)/(m1+m2), (m1y2+m2y1)/(m1+m2))\nMidpoint = ((x1 + x2)/2, (y1 + y2)/2)\nDouble Circulation: Pulmonary + Systemic circuits"));
        p.blocks.add(makeBlock("b6", "Days 11–12", "Dec 25–26",
                "Ch 8: Introduction to Trigonometry",
                "Physics: Electricity (Part 1)",
                "Memorize trig ratio table & basic identities + Charge, Current, Potential Difference & Ohm's Law.",
                "sin θ = P/H | cos θ = B/H | tan θ = P/B\nsin²θ + cos²θ = 1 | 1 + tan²θ = sec²θ | 1 + cot²θ = csc²θ\nQ = ne | I = Q/t | V = W/Q | Ohm's Law: V = IR"));
        p.blocks.add(makeBlock("b7", "Days 13–14", "Dec 27–28",
                "Ch 8: Trig Identities (Practice)",
                "Physics: Electricity (Part 2)",
                "Solve 10 NCERT proof questions + Series/Parallel resistance numericals & Joule's heating law.",
                "Series: R_s = R1 + R2 + R3 (same current I)\nParallel: 1/R_p = 1/R1 + 1/R2 + 1/R3 (same voltage V)\nJoule Heat: H = I²Rt = VIt | Power: P = VI = I²R = V²/R\n1 kWh = 3.6 × 10⁶ J"));
        p.blocks.add(makeBlock("b8", "Day 15", "Dec 29",
                "Buffer & Formula Wall",
                "Revision & Diagrams",
                "Revise Ch 1–5 & 7–8 formulas + redraw Light, Eye, Heart, and Circuit diagrams on one sheet.",
                "Mirror: 1/v + 1/u = 1/f | Lens: 1/v − 1/u = 1/f\nSign rule: u always (−), Concave f (−), Convex f (+)\nPolynomials: α + β = −b/a | αβ = c/a | HCF × LCM = a × b"));
        return p;
    }

    private static Flashcard makeCard(String id, String sub, String front, String back) {
        Flashcard fc = new Flashcard();
        fc.id = id;
        fc.subject = sub;
        fc.front = front;
        fc.back = back;
        return fc;
    }

    private static List<Flashcard> buildDefaultCards() {
        List<Flashcard> l = new ArrayList<>();
        l.add(makeCard("fc1", "Maths", "3-Second Quadratic Root Cheat Code",
                "1. Split middle term into (p, q)\n2. Flip both signs (−p, −q)\n3. Divide by a → instant roots to verify your full steps!"));
        l.add(makeCard("fc2", "Physics", "Mirror vs Lens Formula & Sign Rule",
                "Mirror: 1/v + 1/u = 1/f  (m = −v/u)\nLens: 1/v − 1/u = 1/f  (m = +v/u)\nu is ALWAYS negative; Concave f = (−), Convex f = (+)."));
        l.add(makeCard("fc3", "Maths", "Linear Equations Consistency Table",
                "a1/a2 ≠ b1/b2 → Unique (intersecting)\na1/a2 = b1/b2 = c1/c2 → Infinite (coincident)\na1/a2 = b1/b2 ≠ c1/c2 → No solution (parallel)"));
        l.add(makeCard("fc4", "Physics", "Myopia vs Hypermetropia Correction",
                "Myopia (near-sighted): image forms IN FRONT of retina → fixed with Concave lens.\nHypermetropia (far-sighted): image forms BEHIND retina → fixed with Convex lens."));
        l.add(makeCard("fc5", "Chemistry", "Key Salt Formulas (Ch 2)",
                "Baking Soda: NaHCO3\nWashing Soda: Na2CO3·10H2O\nBleaching Powder: CaOCl2\nPlaster of Paris: CaSO4·½H2O"));
        l.add(makeCard("fc6", "Maths", "Arithmetic Progression (AP) Formulas",
                "nth term: a_n = a + (n − 1)d\nSum of n terms: S_n = (n/2)[2a + (n − 1)d]\nOr when last term l is known: S_n = (n/2)(a + l)"));
        l.add(makeCard("fc7", "Maths", "Coordinate Geometry Distance & Section",
                "Distance = √((x2 − x1)² + (y2 − y1)²)\nSection (m1:m2): x = (m1x2 + m2x1)/(m1 + m2), y = (m1y2 + m2y1)/(m1 + m2)"));
        l.add(makeCard("fc8", "Maths", "Three Core Trig Identities",
                "1. sin²θ + cos²θ = 1\n2. 1 + tan²θ = sec²θ\n3. 1 + cot²θ = csc²θ"));
        l.add(makeCard("fc9", "Physics", "Electricity Power & Joule's Law",
                "V = IR | P = VI = I²R = V²/R\nHeat H = I²Rt = VIt\n1 commercial unit = 1 kWh = 3.6 × 10⁶ Joules"));
        l.add(makeCard("fc10", "Biology", "Aerobic vs Anaerobic Respiration",
                "Aerobic (with O2, mitochondria): Pyruvate → CO2 + H2O + 38 ATP\nAnaerobic (yeast): → Ethanol + CO2 + 2 ATP\nAnaerobic (muscle): → Lactic acid + 2 ATP"));
        return l;
    }
}
