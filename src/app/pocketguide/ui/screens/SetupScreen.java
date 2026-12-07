package app.pocketguide.ui.screens;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Pret;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;

/**
 * First start: downloads the game's own graphics and sound sources (pret, about 2.5 MB), while a Poké Ball wobbles
 * like in a catch. Afterwards the Pokémon pictures load quietly in the background.
 */
public final class SetupScreen extends Screen {
    private TextView status;
    private Key retry, skip;
    private Ball ball;
    private volatile float progress;

    @Override protected String title() { return L.t("Einrichtung", "Setup"); }

    @Override protected View create() {
        FrameLayout f = new FrameLayout(a);
        f.setBackground(new Grid(Ui.SHELL, dp(18)));
        f.setClickable(true);
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ball = new Ball(a);
        c.addView(ball, Ui.lp(dp(150), dp(150)));
        TextView t = Ui.heading(a, L.t("Kanto wird vorbereitet", "Preparing Kanto"), 24);
        t.setGravity(Gravity.CENTER);
        c.addView(t, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(28), 0, dp(10)));
        status = Ui.body(a, "");
        status.setGravity(Gravity.CENTER);
        c.addView(status, Ui.margins(Ui.lp(dp(320), Ui.WRAP), 0, 0, 0, dp(24)));
        retry = Key.text(a, L.t("Nochmal versuchen", "Try again"), Ui.GOLD, new Runnable() { @Override public void run() { go(); } });
        retry.setVisibility(View.GONE);
        c.addView(retry, Ui.lp(dp(240), dp(54)));
        skip = Key.text(a, L.t("Ohne Musik und Karten weiter", "Continue without music and maps"), Ui.KEY, new Runnable() { @Override public void run() { a.dismiss(SetupScreen.this); } });
        skip.setVisibility(View.GONE);
        c.addView(skip, Ui.margins(Ui.lp(dp(240), dp(54)), 0, dp(10), 0, 0));
        f.addView(c, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
        go();
        return f;
    }

    private void go() {
        retry.setVisibility(View.GONE);
        skip.setVisibility(View.GONE);
        status.setText(L.t("Musik, Karten und Sprites aus den Original-Spieldaten werden geladen (einmalig etwa 16 MB).",
            "Loading music, maps and sprites from the original game data (about 16 MB, once)."));
        ball.wobble = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    // shares of the whole download by archive size: rb, y, frlg, gs, c (about 1.3, 1.3, 8.6, 1.9, 2.4 MB)
                    final float[] share = {0.08f, 0.08f, 0.55f, 0.13f, 0.16f};
                    float from = 0;
                    for (int i = 0; i < Pret.SIDES.length; i++) {
                        final float base = from, part = share[i];
                        Pret.fetch(a, Pret.SIDES[i], new Pret.Progress() { @Override public void update(String w, float d) { progress = base + d * part; } });
                        from += part;
                    }
                    Sound.get().load();
                    a.main.post(new Runnable() { @Override public void run() { caught(); } });
                } catch (final Exception e) {
                    a.main.post(new Runnable() {
                        @Override public void run() {
                            ball.wobble = false;
                            status.setText(L.t("Das hat nicht geklappt (", "That didn't work (") + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())
                                + L.t("). Bist du online?", "). Are you online?"));
                            retry.setVisibility(View.VISIBLE);
                            skip.setVisibility(View.VISIBLE);
                        }
                    });
                }
            }
        }).start();
    }

    private void caught() {
        ball.done = true;
        status.setText(L.t("Geschafft! Die Pokémon-Bilder laden jetzt im Hintergrund.", "Done! The Pokémon pictures now load in the background."));
        Sound.get().sfx("SFX_Caught_Mon");
        Sprites.prefetchAll(Data.get().allNos(), null);
        a.main.postDelayed(new Runnable() { @Override public void run() { a.dismiss(SetupScreen.this); } }, 1500);
    }

    /** A Poké Ball that wobbles while loading and shows its progress as a ring. */
    private final class Ball extends View {
        boolean wobble, done;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final long t0 = SystemClock.uptimeMillis();
        private float shown;

        Ball(Context c) { super(c); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, rad = w * 0.32f;
            float t = (SystemClock.uptimeMillis() - t0) / 1000f;
            shown += (progress - shown) * 0.08f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w * 0.03f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0x18000000);
            r.set(cx - rad * 1.38f, cy - rad * 1.38f, cx + rad * 1.38f, cy + rad * 1.38f);
            c.drawArc(r, 0, 360, false, p);
            p.setColor(done ? 0xFF4CD07A : Ui.GOLD);
            c.drawArc(r, -90, 360 * (done ? 1 : shown), false, p);
            float phase = t % 1.6f;
            float ang = wobble && !done && phase < 0.9f ? (float) Math.sin(phase / 0.9f * Math.PI * 3) * 18f : 0;
            c.save();
            c.rotate(ang, cx, cy + rad);
            p.setStyle(Paint.Style.FILL);
            r.set(cx - rad, cy - rad, cx + rad, cy + rad);
            p.setColor(Ui.SHELL);
            c.drawArc(r, 180, 180, true, p);
            p.setColor(0xFFF2F2F2);
            c.drawArc(r, 0, 180, true, p);
            p.setColor(0xFF15161C);
            c.drawRect(cx - rad, cy - rad * 0.08f, cx + rad, cy + rad * 0.08f, p);
            c.drawCircle(cx, cy, rad * 0.3f, p);
            p.setColor(done ? 0xFFFFF6B0 : 0xFFF2F2F2);
            c.drawCircle(cx, cy, rad * 0.18f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(rad * 0.08f);
            p.setColor(0xFF15161C);
            c.drawCircle(cx, cy, rad, p);
            c.restore();
            if (done) {
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 3; i++) {
                    double a = -Math.PI / 2 + (i - 1) * 0.7;
                    float d = rad * (1.5f + 0.1f * (float) Math.sin(t * 6 + i));
                    p.setColor(Ui.GOLD);
                    c.drawCircle(cx + (float) Math.cos(a) * d, cy + (float) Math.sin(a) * d, rad * 0.08f, p);
                }
            }
            postInvalidateOnAnimation();
        }
    }
}
