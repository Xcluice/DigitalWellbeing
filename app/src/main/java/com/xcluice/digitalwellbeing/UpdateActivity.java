package com.xcluice.digitalwellbeing;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Force-update gate styled in Gemini Neuro UI with a "What's new" changelog card from GitHub Releases.
 */
public class UpdateActivity extends Activity {
    private static final int IDLE = 0, DOWNLOADING = 1, INSTALLING = 2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private Ui k;
    private float d;
    private Glyph glyph;
    private TextView title, sub, status, button, notesTv;
    private LinearLayout notesCard;
    private int state = IDLE;
    private boolean sawPause;
    private String url, notes;
    private int build;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.window(this, Ui.BG);
        k = new Ui(this);
        d = getResources().getDisplayMetrics().density;

        build = getIntent().getIntExtra("build", Updater.forceBuild(this));
        url = getIntent().getStringExtra("url");
        notes = getIntent().getStringExtra("notes");
        if (url == null) url = Updater.forceUrl(this);
        if (notes == null) notes = Updater.forceNotes(this);
        if (build <= Updater.installed(this) && build > 0) {
            startActivity(new Intent(this, StudyActivity.class));
            finish();
            return;
        }

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.BG);
        frame.addView(new Ui.AuroraBg(this), new FrameLayout.LayoutParams(-1, -1));
        frame.addView(new Fx.Particles(this, Ui.BLUE, 20), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding((int) (26 * d), (int) (56 * d), (int) (26 * d), (int) (32 * d));

        glyph = new Glyph(this, Ui.BLUE, Ui.LINE);
        col.addView(glyph, new LinearLayout.LayoutParams((int) (186 * d), (int) (186 * d)));

        title = k.light("Update available", 28);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.topMargin = (int) (20 * d);
        col.addView(title, tp);

        sub = text("StudyWellbeing won't work until you update. "
                + (build > 0 ? "Build " + build + " is ready (you're on build " + Updater.installed(this) + ")."
                : "A newer build is ready."), 14, Ui.MUTED);
        sub.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.topMargin = (int) (10 * d);
        col.addView(sub, sp);

        // "What's new" changelog card.
        notesCard = k.glowCard(Ui.BLUE);
        LinearLayout nHead = k.line();
        nHead.addView(new Ui.Icon(this, Ui.SPARKLE, Ui.BLUE, 13),
                new LinearLayout.LayoutParams(k.dp(15), k.dp(15)));
        TextView nLabel = k.label("What's new");
        nLabel.setTextColor(Ui.BLUE);
        nLabel.setPadding(k.dp(6), 0, 0, 0);
        nHead.addView(nLabel);
        notesCard.addView(nHead);
        notesTv = k.text(notes != null && !notes.isEmpty() ? notes : "Performance, visual polish, and stability improvements.", 13, Ui.TEXT);
        notesTv.setLineSpacing(0, 1.3f);
        notesCard.addView(notesTv, k.margin(8));
        LinearLayout.LayoutParams ncp = new LinearLayout.LayoutParams(-1, -2);
        ncp.topMargin = k.dp(22);
        col.addView(notesCard, ncp);

        button = k.button("Update now", true, new Runnable() {
            @Override public void run() { start(); }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = (int) (24 * d);
        col.addView(button, bp);

        status = text("Your timers, goals, and settings stay as they are.", 13, Ui.MUTED);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-2, -2);
        stp.topMargin = (int) (16 * d);
        col.addView(status, stp);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(col);
        frame.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);

        glyph.setAlpha(0f);
        glyph.setScaleX(0.5f);
        glyph.setScaleY(0.5f);
        glyph.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(520)
                .setInterpolator(new OvershootInterpolator(2.1f)).start();
        View[] rise = {title, sub, notesCard, button, status};
        for (int i = 0; i < rise.length; i++) Fx.rise(rise[i], 22 * d, 180 + i * 95L, 380);

        if (url == null || notes == null || notes.isEmpty()) fetchInfo();
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void fetchInfo() {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final Updater.Info i = Updater.fetch();
                    if (i == null) return;
                    ui.post(new Runnable() {
                        @Override public void run() {
                            url = i.url;
                            build = i.build;
                            if (i.notes != null && !i.notes.isEmpty()) {
                                notes = i.notes;
                                notesTv.setText(notes);
                            }
                        }
                    });
                } catch (Exception ignored) {}
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (state == INSTALLING && sawPause) {
            sawPause = false;
            setState(IDLE);
            status.setText("The install was cancelled. Tap Update now to try again.");
        }
        if (Updater.installed(this) >= Updater.forceBuild(this)) {
            Updater.clearForce(this);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (state == INSTALLING) sawPause = true;
    }

    private void setState(int s) {
        state = s;
        glyph.setMode(s);
        button.setEnabled(s == IDLE);
        button.animate().alpha(s == IDLE ? 1f : 0.45f).setDuration(200).start();
        button.setText(s == IDLE ? "Update now" : s == DOWNLOADING ? "Downloading\u2026" : "Installing\u2026");
    }

    private void start() {
        if (state != IDLE) return;
        if (url == null) {
            status.setText("Checking for the update\u2026 try again in a moment.");
            fetchInfo();
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            status.setText("Turn on \"Allow from this source\", then come back and tap Update now.");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {}
            return;
        }
        setState(DOWNLOADING);
        status.setText("Starting download\u2026");
        final String u = url;
        new Thread(new Runnable() {
            @Override public void run() { download(u); }
        }).start();
    }

    private void download(String u) {
        PackageInstaller.Session session = null;
        try {
            PackageInstaller inst = getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            sp.setAppPackageName(getPackageName());
            int id = inst.createSession(sp);
            session = inst.openSession(id);
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(true);
            final long len = c.getContentLengthLong();
            InputStream in = c.getInputStream();
            OutputStream out = session.openWrite("update.apk", 0, len > 0 ? len : -1);
            byte[] buf = new byte[32768];
            long done = 0;
            int n, last = -1;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (len > 0) {
                    final int pct = (int) (done * 100 / len);
                    if (pct != last) {
                        last = pct;
                        ui.post(new Runnable() {
                            @Override public void run() {
                                glyph.setProgress(pct / 100f);
                                status.setText(pct + "%");
                            }
                        });
                    }
                }
            }
            session.fsync(out);
            out.close();
            in.close();
            ui.post(new Runnable() {
                @Override public void run() {
                    setState(INSTALLING);
                    status.setText("Almost there\u2026");
                }
            });
            PendingIntent pi = PendingIntent.getBroadcast(this, id,
                    new Intent(this, InstallReceiver.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            session.commit(pi.getIntentSender());
            session.close();
        } catch (Exception e) {
            try { if (session != null) session.abandon(); } catch (Exception ignored) {}
            ui.post(new Runnable() {
                @Override public void run() {
                    setState(IDLE);
                    button.setText("Try again");
                    status.setText("Couldn't download. Check your internet and try again.");
                }
            });
        }
    }

    @Override
    public void onBackPressed() { moveTaskToBack(true); }

    static class Glyph extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final Path arrow = new Path();
        private final int fg, track;
        private final float d;
        private float t, shown, target, bobAmp = 1f;
        private int mode = IDLE;
        private ValueAnimator a;

        Glyph(Context c, int fg, int track) {
            super(c);
            this.fg = fg;
            this.track = track;
            d = c.getResources().getDisplayMetrics().density;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        void setMode(int m) {
            mode = m;
            if (m == IDLE) { target = 0f; shown = 0f; }
        }

        void setProgress(float f) { target = Math.max(0f, Math.min(1f, f)); }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(2600);
            a.setRepeatCount(ValueAnimator.INFINITE);
            a.setInterpolator(new LinearInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator an) {
                    t = (float) an.getAnimatedValue();
                    shown += (target - shown) * 0.12f;
                    invalidate();
                }
            });
            a.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (a != null) a.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, s = Math.min(w, h);
            p.setStyle(Paint.Style.STROKE);

            p.setStrokeWidth(2f * d);
            for (int i = 0; i < 3; i++) {
                float ph = (t + i / 3f) % 1f;
                p.setColor(i % 2 == 0 ? Ui.BLUE : Ui.IRIS);
                p.setAlpha((int) ((1f - ph) * 90));
                cv.drawCircle(cx, cy, s * 0.30f + ph * s * 0.20f, p);
            }

            float r = s * 0.30f;
            rf.set(cx - r, cy - r, cx + r, cy + r);
            p.setStrokeWidth(5f * d);
            p.setColor(track);
            p.setAlpha(255);
            cv.drawCircle(cx, cy, r, p);
            p.setColor(fg);
            if (mode == DOWNLOADING && target > 0f) {
                cv.drawArc(rf, -90f, 360f * shown, false, p);
            } else {
                float speed = mode == INSTALLING ? 3f : 1f;
                float start = (t * 360f * speed) % 360f;
                cv.drawArc(rf, start, 95f, false, p);
            }

            float bob = (float) Math.sin(t * Math.PI * 2) * 4f * d * bobAmp;
            p.setStrokeWidth(4.5f * d);
            p.setColor(Ui.TEXT);
            arrow.reset();
            arrow.moveTo(cx, cy - s * 0.11f + bob);
            arrow.lineTo(cx, cy + s * 0.07f + bob);
            arrow.moveTo(cx - s * 0.075f, cy + s * 0.00f + bob);
            arrow.lineTo(cx, cy + s * 0.075f + bob);
            arrow.lineTo(cx + s * 0.075f, cy + s * 0.00f + bob);
            cv.drawPath(arrow, p);
            cv.drawLine(cx - s * 0.085f, cy + s * 0.125f, cx + s * 0.085f, cy + s * 0.125f, p);
        }
    }
}
