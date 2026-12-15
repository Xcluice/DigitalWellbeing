package com.xcluice.digitalwellbeing;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Interactive Study Planner & Flashcard Studio.
 * - Multi-day custom plans + preloaded 15-Day Class 10 Head-Start Sprint
 * - Color-coded subject blocks (Maths, Science, Daily Goal) with auto-saved checkboxes
 * - Live progress bar, subject filters, expandable formula cheat sheets & personal notes
 * - 1-tap 25-min Micro-Sprint launch straight into FocusActivity
 * - Interactive tap-to-flip Formula Flashcards deck
 */
public class PlannerActivity extends Activity {
    private static final int FILTER_ALL = 0, FILTER_MATH = 1, FILTER_SCI = 2, FILTER_PENDING = 3, FILTER_DONE = 4;

    private Ui k;
    private FrameLayout root;
    private TextView planTitleTv, planSubTv, pctTv, statsTv;
    private StudyViews.Bar progressBar;
    private LinearLayout scheduleBox, cardsBox, blockList, filterRow, counterRow;
    private TextView tabSchedule, tabCards;
    private int filter = FILTER_ALL;
    private boolean showCards = false;
    private final Set<String> expanded = new HashSet<>();

    // Flashcard deck state
    private int cardIdx = 0;
    private boolean cardFlipped = false;
    private TextView fcCounterTv, fcSubjectTv, fcPromptTv, fcHintTv;
    private LinearLayout fcCard;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.window(this, Ui.BG);
        k = new Ui(this);

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(new Ui.AuroraBg(this), new FrameLayout.LayoutParams(-1, -1));

        ScrollView sv = new StretchScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = k.column();
        col.setPadding(k.dp(16), k.topPad(6), k.dp(16), k.dp(36));
        sv.addView(col);
        root.addView(sv);

        // Compact Floating Header Card
        LinearLayout headCard = k.line();
        headCard.setPadding(k.dp(10), k.dp(10), k.dp(10), k.dp(10));
        headCard.setBackground(k.cardBg(24, Ui.LINE));
        headCard.setElevation(k.dp(4));

        FrameLayout back = new FrameLayout(this);
        back.setBackground(k.outline(Ui.RAISED, Ui.LINE, 18));
        back.addView(new Ui.Icon(this, Ui.BACK, Ui.TEXT, 18));
        k.tap(back, new Runnable() {
            @Override public void run() { finish(); }
        });
        headCard.addView(back, new LinearLayout.LayoutParams(k.dp(36), k.dp(36)));

        LinearLayout titles = k.column();
        titles.setPadding(k.dp(12), 0, k.dp(8), 0);
        planTitleTv = k.medium("", 16, Ui.TEXT);
        planTitleTv.setSingleLine(true);
        planTitleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        planSubTv = k.text("", 11, Ui.MUTED);
        planSubTv.setSingleLine(true);
        planSubTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(planTitleTv);
        titles.addView(planSubTv);
        k.tap(titles, new Runnable() {
            @Override public void run() { plansSheet(); }
        });
        headCard.addView(titles, k.weight(0));

        TextView switchBtn = k.medium("Plans", 12, Ui.BLUE);
        switchBtn.setPadding(k.dp(11), k.dp(8), k.dp(11), k.dp(8));
        switchBtn.setBackground(k.outline(0x188AB4F8, 0x448AB4F8, 16));
        k.tap(switchBtn, new Runnable() {
            @Override public void run() { plansSheet(); }
        });
        headCard.addView(switchBtn);

        FrameLayout addBtn = new FrameLayout(this);
        addBtn.setBackground(k.geminiFill(18));
        addBtn.addView(new Ui.Icon(this, Ui.PLUS, Ui.BG, 16));
        k.tap(addBtn, new Runnable() {
            @Override public void run() {
                if (showCards) newFlashcardSheet();
                else newBlockSheet();
            }
        });
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(k.dp(36), k.dp(36));
        ap.leftMargin = k.dp(8);
        headCard.addView(addBtn, ap);
        col.addView(headCard);

        // Mode Switcher Pill (Schedule vs Flashcards)
        LinearLayout modePill = k.line();
        modePill.setPadding(k.dp(5), k.dp(5), k.dp(5), k.dp(5));
        modePill.setBackground(k.cardBg(22, Ui.LINE));
        tabSchedule = modeTab("Study Schedule", true, new Runnable() {
            @Override public void run() { setMode(false); }
        });
        tabCards = modeTab("Formula Flashcards", false, new Runnable() {
            @Override public void run() { setMode(true); }
        });
        modePill.addView(tabSchedule, k.weight(0));
        modePill.addView(tabCards, k.weight(6));
        col.addView(modePill, k.margin(12));

        // ---- Schedule Container
        scheduleBox = k.column();

        // Hero Progress Card
        LinearLayout hero = k.glowCard(Ui.BLUE);
        LinearLayout hTop = k.line();
        LinearLayout hLeft = k.column();
        hLeft.addView(k.label("Sprint progress"));
        pctTv = k.light("0%", 36);
        hLeft.addView(pctTv, k.margin(4));
        statsTv = k.text("", 12, Ui.MUTED);
        hLeft.addView(statsTv, k.margin(2));
        hTop.addView(hLeft, k.weight(0));

        // 1-Tap 25m Micro-Sprint button
        LinearLayout sprintBtn = k.line();
        sprintBtn.setPadding(k.dp(13), k.dp(10), k.dp(15), k.dp(10));
        sprintBtn.setBackground(k.geminiFill(20));
        sprintBtn.addView(new Ui.Icon(this, Ui.PLAY, Ui.BG, 13), new LinearLayout.LayoutParams(k.dp(14), k.dp(14)));
        TextView spTxt = k.medium("25m Sprint", 12, Ui.BG);
        spTxt.setPadding(k.dp(6), 0, 0, 0);
        sprintBtn.addView(spTxt);
        k.tap(sprintBtn, new Runnable() {
            @Override public void run() {
                PlannerStore.Plan p = PlannerStore.activePlan(PlannerActivity.this);
                PlannerStore.Block next = PlannerStore.nextPendingBlock(p);
                String title = next != null ? next.dayLabel + " · " + (!next.mathDone && !next.mathTitle.isEmpty()
                        ? next.mathTitle : !next.sciTitle.isEmpty() ? next.sciTitle : p.name) : p.name;
                launchSprint(title);
            }
        });
        hTop.addView(sprintBtn);
        hero.addView(hTop);

        progressBar = new StudyViews.Bar(this, Ui.LINE_SOFT, Ui.BLUE, Ui.CYAN);
        LinearLayout.LayoutParams pbp = new LinearLayout.LayoutParams(-1, k.dp(6));
        pbp.topMargin = k.dp(14);
        hero.addView(progressBar, pbp);

        counterRow = k.line();
        hero.addView(counterRow, k.margin(14));
        scheduleBox.addView(hero, k.margin(12));

        // Subject Filter Chips
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        filterRow = k.line();
        hsv.addView(filterRow);
        scheduleBox.addView(hsv, k.margin(12));

        // Day Blocks List
        blockList = k.column();
        scheduleBox.addView(blockList, k.margin(8));
        col.addView(scheduleBox);

        // ---- Flashcards Container
        cardsBox = k.column();
        cardsBox.setVisibility(View.GONE);
        buildFlashcardUi();
        col.addView(cardsBox, k.margin(12));

        setContentView(root);
        Fx.rise(headCard, k.dp(18), 0, 380);
        Fx.rise(modePill, k.dp(22), 60, 400);
        Fx.rise(scheduleBox, k.dp(26), 120, 440);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private TextView modeTab(String title, boolean active, Runnable r) {
        TextView t = k.medium(title, 13, active ? Ui.BG : Ui.MUTED);
        t.setGravity(Gravity.CENTER);
        t.setPadding(k.dp(10), k.dp(11), k.dp(10), k.dp(11));
        t.setBackground(active ? k.geminiFill(17) : null);
        k.tap(t, r);
        return t;
    }

    private void setMode(boolean cards) {
        showCards = cards;
        tabSchedule.setTextColor(cards ? Ui.MUTED : Ui.BG);
        tabSchedule.setBackground(cards ? null : k.geminiFill(17));
        tabCards.setTextColor(cards ? Ui.BG : Ui.MUTED);
        tabCards.setBackground(cards ? k.geminiFill(17) : null);
        scheduleBox.setVisibility(cards ? View.GONE : View.VISIBLE);
        cardsBox.setVisibility(cards ? View.VISIBLE : View.GONE);
        if (cards) {
            Fx.rise(cardsBox, k.dp(18), 0, 320);
            renderCard(false);
        } else {
            Fx.rise(scheduleBox, k.dp(18), 0, 320);
        }
    }

    private void refresh() {
        PlannerStore.Plan p = PlannerStore.activePlan(this);
        planTitleTv.setText(p.name);
        planSubTv.setText(p.subtitle.isEmpty() ? p.blocks.size() + " study blocks" : p.subtitle);

        int[] pr = PlannerStore.progress(p);
        int done = pr[0], total = pr[1];
        float ratio = total == 0 ? 0f : done / (float) total;
        pctTv.setText(Math.round(ratio * 100f) + "%");
        statsTv.setText(done + " of " + total + " tasks completed");
        progressBar.set(ratio);

        counterRow.removeAllViews();
        counterRow.addView(statPill("Maths", pr[2] + "/" + pr[3], Ui.BLUE), k.weight(0));
        counterRow.addView(statPill("Science", pr[4] + "/" + pr[5], Ui.SAGE), k.weight(8));
        counterRow.addView(statPill("Goals", pr[6] + "/" + pr[7], Ui.GOLD), k.weight(8));

        renderFilters();
        renderBlocks(p);
        renderCard(false);
    }

    private LinearLayout statPill(String label, String val, int accent) {
        LinearLayout l = k.column();
        l.setPadding(k.dp(12), k.dp(9), k.dp(12), k.dp(9));
        int bg = (0x14 << 24) | (accent & 0x00FFFFFF);
        int st = (0x3D << 24) | (accent & 0x00FFFFFF);
        l.setBackground(k.outline(bg, st, 16));
        TextView lb = k.text(label, 10, accent);
        lb.setAllCaps(true);
        lb.setLetterSpacing(0.10f);
        l.addView(lb);
        l.addView(k.medium(val, 15, Ui.TEXT), k.margin(2));
        return l;
    }

    private void renderFilters() {
        filterRow.removeAllViews();
        String[] names = {"All", "Maths", "Science", "Pending", "Done"};
        for (int i = 0; i < names.length; i++) {
            final int f = i;
            boolean on = filter == f;
            TextView tv = k.medium(names[i], 12, on ? Ui.BG : Ui.MUTED);
            tv.setPadding(k.dp(14), k.dp(8), k.dp(14), k.dp(8));
            tv.setBackground(on ? k.geminiFill(18) : k.outline(Ui.CARD, Ui.LINE, 18));
            k.tap(tv, new Runnable() {
                @Override public void run() {
                    filter = f;
                    renderFilters();
                    renderBlocks(PlannerStore.activePlan(PlannerActivity.this));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = k.dp(8);
            filterRow.addView(tv, lp);
        }
    }

    private void renderBlocks(final PlannerStore.Plan p) {
        blockList.removeAllViews();
        if (p.blocks.isEmpty()) {
            LinearLayout empty = k.card();
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.addView(new Ui.Icon(this, Ui.PLANNER, Ui.BLUE, 24), new LinearLayout.LayoutParams(k.dp(26), k.dp(26)));
            empty.addView(k.medium("No day blocks yet", 16, Ui.TEXT), k.margin(10));
            TextView sub = k.text("Tap + in the top right to add your first study block, or load the 15-Day preset from Plans.", 12, Ui.MUTED);
            sub.setGravity(Gravity.CENTER);
            empty.addView(sub, k.margin(4));
            blockList.addView(empty, k.margin(6));
            return;
        }

        int shown = 0;
        for (final PlannerStore.Block b : p.blocks) {
            boolean showMath = !b.mathTitle.isEmpty() && (filter == FILTER_ALL || filter == FILTER_MATH
                    || (filter == FILTER_PENDING && !b.mathDone) || (filter == FILTER_DONE && b.mathDone));
            boolean showSci = !b.sciTitle.isEmpty() && (filter == FILTER_ALL || filter == FILTER_SCI
                    || (filter == FILTER_PENDING && !b.sciDone) || (filter == FILTER_DONE && b.sciDone));
            boolean showGoal = !b.goalText.isEmpty() && (filter == FILTER_ALL
                    || (filter == FILTER_PENDING && !b.goalDone) || (filter == FILTER_DONE && b.goalDone));
            if (!showMath && !showSci && !showGoal) continue;

            boolean complete = PlannerStore.isBlockComplete(b);
            LinearLayout card = k.column();
            card.setPadding(k.dp(16), k.dp(15), k.dp(16), k.dp(15));
            card.setBackground(k.cardBg(26, complete ? 0x4D8CC4A4 : Ui.LINE));
            card.setElevation(k.dp(4));

            // Block Header
            LinearLayout header = k.line();
            TextView dayBadge = k.medium(b.dayLabel, 11, complete ? Ui.BG : Ui.BLUE);
            dayBadge.setPadding(k.dp(10), k.dp(4), k.dp(10), k.dp(4));
            dayBadge.setBackground(complete ? k.round(Ui.SAGE, 12) : k.outline(0x188AB4F8, 0x448AB4F8, 12));
            header.addView(dayBadge);

            TextView dateTv = k.text(b.dateLabel, 12, Ui.MUTED);
            dateTv.setPadding(k.dp(9), 0, 0, 0);
            header.addView(dateTv, k.weight(0));

            int bDone = (b.mathDone && !b.mathTitle.isEmpty() ? 1 : 0)
                    + (b.sciDone && !b.sciTitle.isEmpty() ? 1 : 0)
                    + (b.goalDone && !b.goalText.isEmpty() ? 1 : 0);
            int bTot = (!b.mathTitle.isEmpty() ? 1 : 0)
                    + (!b.sciTitle.isEmpty() ? 1 : 0)
                    + (!b.goalText.isEmpty() ? 1 : 0);
            TextView countTv = k.medium(bDone + "/" + bTot, 11, complete ? Ui.SAGE : Ui.MUTED);
            countTv.setPadding(0, 0, k.dp(6), 0);
            header.addView(countTv);

            final boolean isOpen = expanded.contains(b.id);
            Ui.Icon chev = new Ui.Icon(this, Ui.CHEVRON, Ui.MUTED, 15);
            chev.setRotation(isOpen ? 180f : 0f);
            header.addView(chev, new LinearLayout.LayoutParams(k.dp(22), k.dp(22)));

            k.tap(header, new Runnable() {
                @Override public void run() {
                    if (expanded.contains(b.id)) expanded.remove(b.id);
                    else expanded.add(b.id);
                    renderBlocks(PlannerStore.activePlan(PlannerActivity.this));
                }
            });
            header.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    confirmDeleteBlock(p.id, b);
                    return true;
                }
            });
            card.addView(header);

            // Tasks
            if (showMath) card.addView(taskRow(p.id, b, 0, "MATHS", b.mathTitle, b.mathDone, Ui.BLUE), k.margin(12));
            if (showSci) card.addView(taskRow(p.id, b, 1, "SCIENCE", b.sciTitle, b.sciDone, Ui.SAGE), k.margin(8));
            if (showGoal) card.addView(taskRow(p.id, b, 2, "DAILY GOAL", b.goalText, b.goalDone, Ui.GOLD), k.margin(8));

            // Expandable Formulas & Notes Drawer
            if (isOpen) {
                LinearLayout drawer = k.column();
                drawer.setPadding(k.dp(14), k.dp(12), k.dp(14), k.dp(12));
                drawer.setBackground(k.outline(0xFF0A0D12, Ui.LINE_SOFT, 18));

                if (!b.formulaGuide.isEmpty()) {
                    TextView fl = k.label("Formulas & step guide");
                    fl.setTextColor(Ui.CYAN);
                    drawer.addView(fl);
                    TextView fg = k.text(b.formulaGuide, 12.5f, Ui.TEXT);
                    fg.setLineSpacing(k.dp(3), 1f);
                    drawer.addView(fg, k.margin(6));
                }

                LinearLayout nHead = k.line();
                TextView nl = k.label("Your notes / trap log");
                nl.setTextColor(Ui.GOLD);
                nHead.addView(nl, k.weight(0));
                TextView editN = k.medium(b.notes.isEmpty() ? "+ Add note" : "Edit", 11.5f, Ui.BLUE);
                k.tap(editN, new Runnable() {
                    @Override public void run() { editNotesSheet(p.id, b); }
                });
                nHead.addView(editN);
                drawer.addView(nHead, k.margin(b.formulaGuide.isEmpty() ? 0 : 12));

                TextView noteTv = k.text(b.notes.isEmpty()
                        ? "Tap + Add note to log mistakes, doubts, or sign traps for this block."
                        : b.notes, 12.5f, b.notes.isEmpty() ? Ui.MUTED : Ui.TEXT);
                noteTv.setLineSpacing(k.dp(2), 1f);
                k.tap(noteTv, new Runnable() {
                    @Override public void run() { editNotesSheet(p.id, b); }
                });
                drawer.addView(noteTv, k.margin(5));

                card.addView(drawer, k.margin(12));
                Fx.rise(drawer, k.dp(10), 0, 220);
            } else {
                TextView hint = k.text(!b.formulaGuide.isEmpty()
                        ? "Tap header for formula sheet & notes"
                        : "Tap header to add notes", 11, Ui.MUTED);
                hint.setPadding(k.dp(2), k.dp(10), 0, 0);
                k.tap(hint, new Runnable() {
                    @Override public void run() {
                        expanded.add(b.id);
                        renderBlocks(PlannerStore.activePlan(PlannerActivity.this));
                    }
                });
                card.addView(hint);
            }

            blockList.addView(card, k.margin(shown == 0 ? 4 : 12));
            shown++;
        }

        if (shown == 0) {
            LinearLayout empty = k.card();
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.addView(k.medium("Nothing in this filter", 15, Ui.TEXT));
            empty.addView(k.text("Switch back to All to see your full schedule.", 12, Ui.MUTED), k.margin(4));
            blockList.addView(empty, k.margin(6));
        }
    }

    private LinearLayout taskRow(final String planId, final PlannerStore.Block b, final int which,
                                 String tag, final String text, final boolean done, int accent) {
        LinearLayout row = k.line();
        row.setPadding(k.dp(12), k.dp(11), k.dp(10), k.dp(11));
        int border = done ? ((0x38 << 24) | (accent & 0x00FFFFFF)) : Ui.LINE_SOFT;
        row.setBackground(k.outline(Ui.RAISED, border, 18));

        FrameLayout check = new FrameLayout(this);
        check.setBackground(done ? k.round(accent, 11) : k.outline(Ui.CARD, 0xFF4B5368, 11));
        if (done) check.addView(new Ui.Icon(this, Ui.CHECK, Ui.BG, 14));
        row.addView(check, new LinearLayout.LayoutParams(k.dp(22), k.dp(22)));

        LinearLayout words = k.column();
        TextView tagTv = k.text(tag, 9.5f, accent);
        tagTv.setLetterSpacing(0.12f);
        words.addView(tagTv);
        TextView bodyTv = k.medium(text, 13.5f, done ? Ui.MUTED : Ui.TEXT);
        if (done) bodyTv.setPaintFlags(bodyTv.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        words.addView(bodyTv, k.margin(2));
        row.addView(words, k.weight(11));

        if (!done) {
            FrameLayout play = new FrameLayout(this);
            int pBg = (0x1E << 24) | (accent & 0x00FFFFFF);
            int pSt = (0x4D << 24) | (accent & 0x00FFFFFF);
            play.setBackground(k.outline(pBg, pSt, 17));
            play.addView(new Ui.Icon(this, Ui.PLAY, accent, 12));
            play.setContentDescription("Start 25m focus sprint");
            k.tap(play, new Runnable() {
                @Override public void run() { launchSprint(text); }
            });
            row.addView(play, new LinearLayout.LayoutParams(k.dp(34), k.dp(34)));
        }

        k.tap(row, new Runnable() {
            @Override public void run() {
                boolean blockFinished = PlannerStore.toggleTask(PlannerActivity.this, planId, b.id, which);
                if (blockFinished) {
                    root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    root.addView(new StudyViews.Burst(PlannerActivity.this, Ui.BLUE), new FrameLayout.LayoutParams(-1, -1));
                }
                refresh();
            }
        });
        return row;
    }

    private void launchSprint(String taskTitle) {
        if (!Study.focusRunning(this)) {
            Study.startFocusWithTitle(this, 25, taskTitle);
        }
        startActivity(new Intent(this, FocusActivity.class));
        overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
    }

    // ---- Flashcards Deck UI

    private void buildFlashcardUi() {
        LinearLayout top = k.line();
        fcCounterTv = k.label("Card 1 of 1");
        top.addView(fcCounterTv, k.weight(0));
        fcSubjectTv = k.medium("Maths", 11, Ui.BLUE);
        fcSubjectTv.setPadding(k.dp(10), k.dp(4), k.dp(10), k.dp(4));
        fcSubjectTv.setBackground(k.outline(0x188AB4F8, 0x448AB4F8, 12));
        top.addView(fcSubjectTv);
        cardsBox.addView(top);

        fcCard = k.column();
        fcCard.setGravity(Gravity.CENTER);
        fcCard.setPadding(k.dp(24), k.dp(36), k.dp(24), k.dp(36));
        fcCard.setMinimumHeight(k.dp(240));
        fcCard.setBackground(k.cardBg(28, 0x4D8AB4F8));
        fcCard.setElevation(k.dp(6));

        fcPromptTv = k.medium("", 18, Ui.TEXT);
        fcPromptTv.setGravity(Gravity.CENTER);
        fcPromptTv.setLineSpacing(k.dp(4), 1f);
        fcCard.addView(fcPromptTv);

        fcHintTv = k.text("Tap card to flip for formula", 12, Ui.MUTED);
        fcHintTv.setGravity(Gravity.CENTER);
        fcCard.addView(fcHintTv, k.margin(18));

        k.tap(fcCard, new Runnable() {
            @Override public void run() { flipCard(); }
        });
        fcCard.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                List<PlannerStore.Flashcard> list = PlannerStore.flashcards(PlannerActivity.this);
                if (!list.isEmpty()) confirmDeleteCard(list.get(cardIdx % list.size()));
                return true;
            }
        });
        cardsBox.addView(fcCard, k.margin(12));

        TextView prev = k.button("Prev", false, new Runnable() {
            @Override public void run() {
                List<PlannerStore.Flashcard> l = PlannerStore.flashcards(PlannerActivity.this);
                if (l.isEmpty()) return;
                cardIdx = (cardIdx - 1 + l.size()) % l.size();
                cardFlipped = false;
                renderCard(true);
            }
        });
        TextView flip = k.button("Flip", true, new Runnable() {
            @Override public void run() { flipCard(); }
        });
        TextView next = k.button("Next", false, new Runnable() {
            @Override public void run() {
                List<PlannerStore.Flashcard> l = PlannerStore.flashcards(PlannerActivity.this);
                if (l.isEmpty()) return;
                cardIdx = (cardIdx + 1) % l.size();
                cardFlipped = false;
                renderCard(true);
            }
        });
        cardsBox.addView(k.row(prev, flip, next), k.margin(14));

        TextView addCard = k.button("+ Add custom flashcard", false, new Runnable() {
            @Override public void run() { newFlashcardSheet(); }
        });
        cardsBox.addView(addCard, k.margin(10));
    }

    private void flipCard() {
        fcCard.animate().scaleX(0f).setDuration(130).setInterpolator(new DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        cardFlipped = !cardFlipped;
                        renderCard(false);
                        fcCard.animate().scaleX(1f).setDuration(180).setInterpolator(new OvershootInterpolator(1.2f)).start();
                    }
                }).start();
    }

    private void renderCard(boolean animateSlide) {
        List<PlannerStore.Flashcard> list = PlannerStore.flashcards(this);
        if (list.isEmpty()) {
            fcCounterTv.setText("0 cards");
            fcSubjectTv.setText("Empty");
            fcPromptTv.setText("Tap + Add custom flashcard to build your deck.");
            fcHintTv.setText("");
            return;
        }
        if (cardIdx >= list.size()) cardIdx = 0;
        PlannerStore.Flashcard fc = list.get(cardIdx);
        fcCounterTv.setText("Card " + (cardIdx + 1) + " of " + list.size());
        fcSubjectTv.setText(fc.subject);
        int accent = "Maths".equalsIgnoreCase(fc.subject) ? Ui.BLUE
                : "Chemistry".equalsIgnoreCase(fc.subject) ? Ui.GOLD
                : "Biology".equalsIgnoreCase(fc.subject) ? Ui.SAGE : Ui.CYAN;
        fcSubjectTv.setTextColor(accent);
        fcSubjectTv.setBackground(k.outline((0x18 << 24) | (accent & 0x00FFFFFF), (0x44 << 24) | (accent & 0x00FFFFFF), 12));
        fcCard.setBackground(k.cardBg(28, cardFlipped ? ((0x66 << 24) | (accent & 0x00FFFFFF)) : Ui.LINE));
        fcPromptTv.setText(cardFlipped ? fc.back : fc.front);
        fcPromptTv.setTextSize(cardFlipped ? 15f : 19f);
        fcHintTv.setText(cardFlipped ? "Answer · tap to flip back" : "Question · tap to reveal formula");
        if (animateSlide) {
            fcCard.setAlpha(0.3f);
            fcCard.animate().alpha(1f).setDuration(200).start();
        }
    }

    // ---- Bottom Sheets (Plans Switcher, New Plan, New Block, Edit Notes, New Flashcard)

    private EditText field(String hint, boolean multi) {
        EditText in = new EditText(this);
        in.setHint(hint);
        in.setSingleLine(!multi);
        if (multi) {
            in.setMinLines(3);
            in.setGravity(Gravity.TOP | Gravity.START);
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)});
        } else {
            in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            in.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        }
        in.setTextColor(Ui.TEXT);
        in.setHintTextColor(Ui.MUTED);
        in.setTextSize(14.5f);
        in.setPadding(k.dp(16), k.dp(14), k.dp(16), k.dp(14));
        in.setBackground(k.outline(Ui.RAISED, Ui.LINE, 18));
        return in;
    }

    private void plansSheet() {
        final Dialog[] dg = new Dialog[1];
        LinearLayout list = k.column();
        PlannerStore.Plan active = PlannerStore.activePlan(this);
        for (final PlannerStore.Plan p : PlannerStore.plans(this)) {
            int[] pr = PlannerStore.progress(p);
            boolean isOn = p.id.equals(active.id);
            LinearLayout row = k.line();
            row.setPadding(k.dp(16), k.dp(14), k.dp(14), k.dp(14));
            row.setBackground(k.outline(Ui.RAISED, isOn ? Ui.BLUE : Ui.LINE_SOFT, 18));
            LinearLayout words = k.column();
            words.addView(k.medium(p.name, 15, isOn ? Ui.BLUE : Ui.TEXT));
            words.addView(k.text((p.subtitle.isEmpty() ? p.blocks.size() + " blocks" : p.subtitle)
                    + " · " + pr[0] + "/" + pr[1] + " done", 12, Ui.MUTED), k.margin(2));
            row.addView(words, k.weight(0));
            if (isOn) row.addView(new Ui.Icon(this, Ui.CHECK, Ui.BLUE, 16), new LinearLayout.LayoutParams(k.dp(20), k.dp(20)));
            k.tap(row, new Runnable() {
                @Override public void run() {
                    dg[0].dismiss();
                    PlannerStore.setActivePlan(PlannerActivity.this, p.id);
                    expanded.clear();
                    refresh();
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    dg[0].dismiss();
                    confirmDeletePlan(p);
                    return true;
                }
            });
            list.addView(row, k.margin(6));
        }

        View newBtn = k.button("Create custom plan", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                newPlanSheet();
            }
        });
        View presetBtn = k.button("Reset / load 15-Day Class 10 plan", false, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                PlannerStore.load15DayPreset(PlannerActivity.this);
                expanded.clear();
                refresh();
                Toast.makeText(PlannerActivity.this, "15-Day Class 10 Sprint loaded", Toast.LENGTH_SHORT).show();
            }
        });
        dg[0] = k.sheet("Study plans", "Switch or create", list, newBtn, presetBtn);
    }

    private void newPlanSheet() {
        final EditText nameIn = field("Plan name (e.g. Board Revision Sprint)", false);
        final EditText subIn = field("Subtitle (e.g. 7-Day Syllabus Attack)", false);
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Create plan", true, new Runnable() {
            @Override public void run() {
                String n = nameIn.getText().toString().trim();
                if (n.isEmpty()) return;
                dg[0].dismiss();
                PlannerStore.createPlan(PlannerActivity.this, n, subIn.getText().toString().trim());
                expanded.clear();
                refresh();
            }
        });
        dg[0] = k.sheet("New study plan", "Set your schedule", nameIn, subIn, ok);
        nameIn.requestFocus();
    }

    private void newBlockSheet() {
        final PlannerStore.Plan p = PlannerStore.activePlan(this);
        final EditText dayIn = field("Day label (e.g. Day " + (p.blocks.size() + 1) + ")", false);
        final EditText dateIn = field("Date range (e.g. Dec 30)", false);
        final EditText mathIn = field("Maths / Subject 1 target", false);
        final EditText sciIn = field("Science / Subject 2 target", false);
        final EditText goalIn = field("Daily goal (optional)", false);
        final EditText guideIn = field("Formula cheat sheet (optional)", true);
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Add block", true, new Runnable() {
            @Override public void run() {
                String dLab = dayIn.getText().toString().trim();
                String m = mathIn.getText().toString().trim();
                String s = sciIn.getText().toString().trim();
                String g = goalIn.getText().toString().trim();
                if (m.isEmpty() && s.isEmpty() && g.isEmpty()) {
                    Toast.makeText(PlannerActivity.this, "Add at least one target", Toast.LENGTH_SHORT).show();
                    return;
                }
                PlannerStore.Block b = new PlannerStore.Block();
                b.dayLabel = dLab.isEmpty() ? "Day " + (p.blocks.size() + 1) : dLab;
                b.dateLabel = dateIn.getText().toString().trim();
                b.mathTitle = m;
                b.sciTitle = s;
                b.goalText = g;
                b.formulaGuide = guideIn.getText().toString().trim();
                b.notes = "";
                dg[0].dismiss();
                PlannerStore.addBlock(PlannerActivity.this, p.id, b);
                refresh();
            }
        });
        dg[0] = k.sheet("Add day block", p.name, dayIn, dateIn, mathIn, sciIn, goalIn, guideIn, ok);
        dayIn.requestFocus();
    }

    private void editNotesSheet(final String planId, final PlannerStore.Block b) {
        final EditText in = field("Write sign traps, doubts, or key steps...", true);
        in.setText(b.notes);
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Save note", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                PlannerStore.updateNotes(PlannerActivity.this, planId, b.id, in.getText().toString().trim());
                refresh();
            }
        });
        dg[0] = k.sheet("Notes · " + b.dayLabel, "Trap notebook", in, ok);
        in.requestFocus();
    }

    private void newFlashcardSheet() {
        final String[] subs = {"Maths", "Physics", "Chemistry", "Biology"};
        final int[] picked = {0};
        final TextView[] chips = new TextView[subs.length];
        final Runnable paint = new Runnable() {
            @Override public void run() {
                for (int i = 0; i < chips.length; i++) k.select(chips[i], i == picked[0]);
            }
        };
        for (int i = 0; i < subs.length; i++) {
            final int idx = i;
            chips[i] = k.chip(subs[i], new Runnable() {
                @Override public void run() {
                    picked[0] = idx;
                    paint.run();
                }
            });
        }
        paint.run();
        final EditText frontIn = field("Question or topic", false);
        final EditText backIn = field("Formula, trick, or step-by-step answer", true);
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Add flashcard", true, new Runnable() {
            @Override public void run() {
                String f = frontIn.getText().toString().trim();
                String b = backIn.getText().toString().trim();
                if (f.isEmpty() || b.isEmpty()) return;
                dg[0].dismiss();
                PlannerStore.addFlashcard(PlannerActivity.this, subs[picked[0]], f, b);
                cardIdx = 0;
                cardFlipped = false;
                renderCard(true);
            }
        });
        dg[0] = k.sheet("New flashcard", "Add to deck", k.row(chips), frontIn, backIn, ok);
        frontIn.requestFocus();
    }

    private void confirmDeleteBlock(final String planId, final PlannerStore.Block b) {
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Delete block", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                PlannerStore.deleteBlock(PlannerActivity.this, planId, b.id);
                refresh();
            }
        });
        dg[0] = k.sheet("Delete block?", b.dayLabel + " " + b.dateLabel, ok);
    }

    private void confirmDeletePlan(final PlannerStore.Plan p) {
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Delete plan", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                PlannerStore.deletePlan(PlannerActivity.this, p.id);
                expanded.clear();
                refresh();
            }
        });
        dg[0] = k.sheet("Delete plan?", p.name, ok);
    }

    private void confirmDeleteCard(final PlannerStore.Flashcard fc) {
        final Dialog[] dg = new Dialog[1];
        View ok = k.button("Delete flashcard", true, new Runnable() {
            @Override public void run() {
                dg[0].dismiss();
                PlannerStore.deleteFlashcard(PlannerActivity.this, fc.id);
                cardIdx = 0;
                cardFlipped = false;
                renderCard(false);
            }
        });
        dg[0] = k.sheet("Delete flashcard?", fc.front, ok);
    }
}
