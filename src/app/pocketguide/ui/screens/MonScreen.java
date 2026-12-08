package app.pocketguide.ui.screens;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Progress;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Sheet;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** A Pokédex entry: animated picture and cry, stats, moves, evolutions, locations and tips. Swipe for the next one. */
public final class MonScreen extends Screen {
    private final String game;
    private final List<Integer> order;
    private int no, tab;
    private FrameLayout root;
    private Page.Entry entry;
    private ScrollView scroll;
    private LinearLayout page, tabBox;
    private final List<Key> tabKeys = new ArrayList<Key>();
    private ImageView sprite;
    private boolean first = true, quiet;

    public MonScreen(String game, int no, List<Integer> order) {
        this.game = game;
        this.no = no;
        if (order == null || order.isEmpty()) {
            order = new ArrayList<Integer>();
            for (int i : Data.get().nos()) order.add(i);
        }
        this.order = order;
    }

    private static String[] tabs() {
        return new String[]{"Info", L.t("Attacken", "Moves"), L.t("Entwicklung", "Evolution"), L.t("Fundorte", "Locations"), L.t("Tipps", "Tips")};
    }

    /** Opens an entry; the picture flies from where it was tapped into the display. */
    public static void open(MainActivity a, String game, int no, ImageView from, List<Integer> order) {
        fly(a, from);
        a.push(new MonScreen(game, no, order), MainActivity.Anim.ZOOM);
    }

    /** The copy of the tapped picture on its way into an entry (see {@link #land}), or null. */
    private static ImageView flying;

    /** A copy of the tapped picture lifts off where it was tapped; the entry that opens lands it on its picture. */
    static void fly(MainActivity a, ImageView from) {
        if (flying != null && flying.getParent() != null) ((FrameLayout) flying.getParent()).removeView(flying);
        flying = null;
        Drawable d = from == null ? null : from.getDrawable();
        if (d == null || Ui.motion < 0.5f || !from.isAttachedToWindow() || from.getWidth() == 0) return;
        int[] at = new int[2], rt = new int[2];
        from.getLocationInWindow(at);
        a.root.getLocationInWindow(rt);
        float sc = scaleOf(from);
        ImageView fly = new ImageView(a);
        fly.setImageDrawable(d.getConstantState() == null ? d : d.getConstantState().newDrawable());
        fly.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(from.getWidth() * sc), Math.round(from.getHeight() * sc));
        lp.leftMargin = at[0] - rt[0];
        lp.topMargin = at[1] - rt[1];
        a.root.addView(fly, lp);
        fly.setElevation(Ui.dp(a, 30));
        flying = fly;
    }

    /** The size factor of a view on screen: its own scale times its parents' (an entry still zooms in). */
    private static float scaleOf(View v) {
        float s = 1f;
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) s *= ((View) p).getScaleX();
        return s;
    }

    /**
     * Lands the flying picture on target: every frame it heads for where target is right now (the page is still
     * zooming in), so it arrives exactly on it; then target shows and the copy is gone in the same frame. after runs
     * then (the hover starts). False if nothing is flying.
     */
    static boolean land(final MainActivity a, final View target, final Runnable after) {
        final ImageView fly = flying;
        flying = null;
        if (fly == null) return false;
        target.setAlpha(0f);
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fly.getLayoutParams();
        final float x0 = lp.leftMargin, y0 = lp.topMargin, w0 = Math.max(1, lp.width);
        final int[] at = new int[2], rt = new int[2];
        final float[] last = {x0, y0, 1f};
        fly.setPivotX(0);
        fly.setPivotY(0);
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f).setDuration(Ui.ms(420));
        va.setInterpolator(Ui.EMPHASIZED);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                if (target.isAttachedToWindow() && target.getWidth() > 0) {
                    target.getLocationInWindow(at);
                    a.root.getLocationInWindow(rt);
                    last[0] = at[0] - rt[0];
                    last[1] = at[1] - rt[1];
                    last[2] = target.getWidth() * scaleOf(target) / w0;
                }
                fly.setTranslationX((last[0] - x0) * t);
                fly.setTranslationY((last[1] - y0) * t);
                float s = 1f + (last[2] - 1f) * t;
                fly.setScaleX(s);
                fly.setScaleY(s);
            }
        });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator an) {
                target.setAlpha(1f);
                if (fly.getParent() != null) ((FrameLayout) fly.getParent()).removeView(fly);
                if (after != null) after.run();
            }
        });
        va.start();
        return true;
    }

    @Override protected String title() { return "Nr." + Ui.no(no) + " " + Data.get().name(no); }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.DEX; }

    @Override protected boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_R1) { step(1); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_L1) { step(-1); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_R2) { selectTab(Math.min(4, tab + 1)); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_L2) { selectTab(Math.max(0, tab - 1)); return true; }
        return false;
    }

    /** Turning the device builds the entry again: without the sound. */
    @Override protected View rebuild() {
        quiet = true;
        try { return create(); } finally { quiet = false; }
    }

    @Override protected View create() {
        final GestureDetector gd = new GestureDetector(a, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || Math.abs(vx) < Math.abs(vy) * 1.6f || Math.abs(e2.getX() - e1.getX()) < dp(70)) return false;
                step(vx < 0 ? 1 : -1);
                return true;
            }
        });
        entry = new Page.Entry(a, gd);
        root = entry.root;
        scroll = entry.scroll;
        page = entry.page;
        fill();
        return root;
    }

    private void step(int dir) {
        int i = order.indexOf(no), j = i + dir;
        if (i < 0 || j < 0 || j >= order.size()) { Sound.get().sfx("SFX_Denied_1"); return; }
        no = order.get(j);
        Sound.get().sfx("SFX_Swap_1");
        final int d = dir;
        if (Ui.motion >= 0.5f) {
            entry.moving.animate().translationX(-d * root.getWidth() * 0.2f).alpha(0f).setDuration(Ui.ms(120)).setInterpolator(Ui.ACCEL).withEndAction(new Runnable() {
                @Override public void run() {
                    fill();
                    entry.moving.setTranslationX(d * root.getWidth() * 0.2f);
                    entry.moving.animate().translationX(0).alpha(1f).setDuration(Ui.ms(240)).setInterpolator(Ui.DECEL).start();
                }
            }).start();
        } else fill();
        a.retitle();
    }

    private int dpx(float v) { return dp(v); }

    private void fill() {
        Data d = Data.get();
        JSONObject m = d.mon(no);
        int color = d.primaryColor(no);
        root.setBackground(new Grid(color, dp(18)));
        entry.clear();

        // the entry header: picture on a lit platform, number, name, types
        FrameLayout hero = new FrameLayout(a);
        hero.setPadding(dp(12), dp(10), entry.side != null ? 0 : dp(12), 0);
        LinearLayout center = Ui.col(a);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout stage = new FrameLayout(a);
        View glow = new View(a);
        GradientDrawable gl = new GradientDrawable();
        gl.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        gl.setColors(new int[]{Ui.alpha(Ui.lighter(color, 0.3f), 0.55f), 0});
        gl.setGradientRadius(dp(110));
        glow.setBackground(gl);
        stage.addView(glow, Ui.flp(dp(220), dp(200), Gravity.CENTER));
        View plat = new View(a);
        GradientDrawable pg = new GradientDrawable();
        pg.setShape(GradientDrawable.OVAL);
        pg.setColors(new int[]{Ui.alpha(Ui.lighter(color, 0.2f), 0.5f), Ui.alpha(color, 0.1f)});
        pg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        pg.setGradientRadius(dp(70));
        plat.setBackground(pg);
        stage.addView(plat, Ui.flp(dp(150), dp(30), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));
        ((FrameLayout.LayoutParams) plat.getLayoutParams()).bottomMargin = dp(8);
        sprite = new ImageView(a);
        sprite.setScaleType(ImageView.ScaleType.FIT_CENTER);
        boolean land = entry.side != null;
        int pic = land ? 120 : 170;   // landscape: the whole header fits the display's height
        stage.addView(sprite, Ui.flp(dp(pic), dp(pic), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        Sprites.into(sprite, no, Sprites.Kind.HD);
        final ImageView hovering = sprite;
        Runnable hover = new Runnable() { @Override public void run() { Ui.hover(hovering, 2200); } };
        if (!(first && land(a, sprite, hover))) hover.run();   // the picture tapped in the list lands here first
        center.addView(stage, Ui.lp(dp(240), dp(pic + 30)));
        center.addView(Ui.label(a, L.t("NR.", "NO.") + Ui.no(no), 9, Ui.HI), Ui.lp(Ui.WRAP, Ui.WRAP));
        center.addView(Ui.heading(a, m.optString("name"), land ? 28 : 32), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(land ? 6 : 8), 0, dp(4)));
        center.addView(Ui.text(a, m.optString("genus") + (L.de() && !m.optString("en").equals(m.optString("name")) ? "  ·  " + m.optString("en") : ""), 13, Ui.DIM, Ui.MEDIUM), Ui.lp(Ui.WRAP, Ui.WRAP));
        LinearLayout types = Ui.row(a);
        JSONArray ts = m.optJSONArray("types");
        for (int i = 0; i < ts.length(); i++) types.addView(TypeTag.of(a, ts.optString(i), false), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(3), 0, dp(3), 0));
        center.addView(types, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(land ? 8 : 12), 0, 0));
        LinearLayout marks = Ui.row(a);
        marks.addView(status(), Ui.lp(Ui.WRAP, dp(42)));
        // landscape: the column is narrow and the header must fit the display's height, so the team key shows its icon only
        marks.addView(teamKey(land), Ui.margins(Ui.lp(land ? dp(52) : Ui.WRAP, dp(42)), dp(8), 0, 0, 0));
        center.addView(marks, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(land ? 8 : 12), 0, 0));
        LinearLayout acts = Ui.row(a);
        Key prev = Key.glyph(a, Glyph.PREV, null, Ui.KEY, false, new Runnable() { @Override public void run() { step(-1); } });
        Key cry = Key.glyph(a, Glyph.SOUND, L.t("Ruf", "Cry"), Ui.BLUE, false, new Runnable() { @Override public void run() { cry(); } });
        cry.sound(null);
        Key fight = Key.glyph(a, Glyph.BATTLE, L.t("Konter", "Counter"), 0xFFFF7A1A, false, new Runnable() {
            @Override public void run() { Counters.show(a, game, no); }
        });
        Key next = Key.glyph(a, Glyph.NEXT, null, Ui.KEY, false, new Runnable() { @Override public void run() { step(1); } });
        if (entry.side != null) {   // landscape: the column is narrow, so the arrows flank the picture instead
            stage.addView(prev, Ui.flp(dp(46), dp(46), Gravity.START | Gravity.CENTER_VERTICAL));
            stage.addView(next, Ui.flp(dp(46), dp(46), Gravity.END | Gravity.CENTER_VERTICAL));
            stage.getLayoutParams().width = Ui.MATCH;
            acts.addView(cry, Ui.margins(Ui.lp(0, dp(50), 1), 0, 0, dp(4), 0));
            acts.addView(fight, Ui.margins(Ui.lp(0, dp(50), 1), dp(4), 0, 0, 0));
        } else {
            acts.addView(prev, Ui.lp(dp(52), dp(50)));
            acts.addView(cry, Ui.margins(Ui.lp(0, dp(50), 1), dp(8), 0, dp(4), 0));
            acts.addView(fight, Ui.margins(Ui.lp(0, dp(50), 1), dp(4), 0, dp(8), 0));
            acts.addView(next, Ui.lp(dp(52), dp(50)));
        }
        center.addView(acts, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(land ? 10 : 16), 0, 0));
        hero.addView(center, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));
        entry.header().addView(hero);

        // the tabs share one row: each key is as wide as its word needs ("Entwicklung" gets more room than "Info"),
        // and only if the row is still too narrow do the labels shrink; nothing is cut off, nothing scrolls sideways
        LinearLayout tr = Ui.row(a);
        tr.setPadding(dp(10), dp(8), dp(10), dp(4));
        tabKeys.clear();
        String[] names = tabs();
        android.graphics.Paint measure = new android.graphics.Paint();
        measure.setTypeface(Ui.BOLD);
        measure.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14, a.getResources().getDisplayMetrics()));
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            Key t = Key.text(a, names[i], Ui.KEY, new Runnable() { @Override public void run() { selectTab(k); } });
            t.setPadding(dp(4), dp(8), dp(4), dp(13));
            TextView l = (TextView) t.getChildAt(0);
            l.setMaxLines(1);   // not setSingleLine: that turns auto-size off and the word gets cut
            l.setGravity(Gravity.CENTER);
            l.setLayoutParams(Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
            l.setAutoSizeTextTypeUniformWithConfiguration(8, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            tabKeys.add(t);
            float w = measure.measureText(names[i]) + dp(16);
            tr.addView(t, Ui.margins(Ui.lp(0, dp(46), w), i == 0 ? 0 : dp(3), 0, i == names.length - 1 ? 0 : dp(3), 0));
        }
        page.addView(tr, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        tabBox = Ui.col(a);
        tabBox.setPadding(dp(12), dp(8), dp(12), dp(24));
        page.addView(tabBox);
        selectTab(tab);
        if (first) {
            first = false;
            a.main.postDelayed(new Runnable() { @Override public void run() { cry(); } }, Ui.ms(460));   // after the picture has landed
            Ui.enter(center, 80);
        } else if (!quiet) cry();
    }

    /**
     * Seen or caught in this edition: a key that steps through not seen, seen and caught, like ticking the entry off
     * in the game's Pokédex. The Pokédex dial and the game page count them.
     */
    private Key status() {
        final Key k = new Key(a, Ui.KEY);
        k.radius(12).depth(4);
        k.setPadding(dp(14), 0, dp(16), dp(4));
        final LinearLayout l = Ui.row(a);
        l.setGravity(Gravity.CENTER);
        k.addView(l, Ui.flp(Ui.WRAP, Ui.MATCH, Gravity.CENTER));
        final Runnable paint = new Runnable() {
            @Override public void run() {
                int st = Progress.mon(a, game, no);
                int c = st == Progress.CAUGHT ? Ui.SHELL : st == Progress.SEEN ? 0xFFCFE0FF : Ui.KEY;
                k.setColor(c);
                l.removeAllViews();
                l.addView(new GlyphView(a, st == Progress.CAUGHT ? Glyph.CHECK : st == Progress.SEEN ? Glyph.SEARCH : Glyph.ZOOM, Ui.ink(c)), Ui.lp(dp(18), dp(18)));
                String s = st == Progress.CAUGHT ? L.t("Gefangen", "Caught") : st == Progress.SEEN ? L.t("Gesehen", "Seen") : L.t("Als gesehen markieren", "Mark as seen");   // an action while nothing is ticked yet
                l.addView(Ui.text(a, s, 14, Ui.ink(c), Ui.BLACK), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(8), 0, 0, 0));
            }
        };
        paint.run();
        k.sound(null);
        k.onTap(new Runnable() {
            @Override public void run() {
                int next = (Progress.mon(a, game, no) + 1) % 3;
                Progress.mon(a, game, no, next);
                Sound.get().sfx(next == Progress.CAUGHT ? "SFX_Get_Item1_1" : "SFX_Press_AB_1");
                if (next == Progress.CAUGHT) a.pulse();
                paint.run();
            }
        });
        return k;
    }

    /** In the team planner's team of this edition or not: a tap adds or removes it (six at most). */
    private Key teamKey(final boolean iconOnly) {
        final Key k = new Key(a, Ui.KEY);
        k.radius(12).depth(4);
        k.setPadding(iconOnly ? 0 : dp(14), 0, iconOnly ? 0 : dp(16), dp(4));
        final LinearLayout l = Ui.row(a);
        l.setGravity(Gravity.CENTER);
        k.addView(l, Ui.flp(Ui.WRAP, Ui.MATCH, Gravity.CENTER));
        final Runnable paint = new Runnable() {
            @Override public void run() {
                boolean in = app.pocketguide.data.Team.has(a, game, no);
                k.setContentDescription(in ? L.t("Im Team", "In the team") : L.t("Ins Team", "Add to team"));
                int c = in ? 0xFFFF7A1A : Ui.KEY;
                k.setColor(c);
                k.selected(in);
                l.removeAllViews();
                l.addView(new GlyphView(a, Glyph.BALL, Ui.ink(c)), Ui.lp(dp(18), dp(18)));   // the same ball as the Team tab in the battle helper
                if (!iconOnly) l.addView(Ui.text(a, in ? L.t("Im Team", "In the team") : L.t("Ins Team", "Add to team"), 14, Ui.ink(c), Ui.BLACK), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(8), 0, 0, 0));
            }
        };
        paint.run();
        k.sound(null);
        k.onTap(new Runnable() {
            @Override public void run() {
                if (app.pocketguide.data.Team.has(a, game, no)) {
                    app.pocketguide.data.Team.remove(a, game, no);
                    Sound.get().sfx("SFX_Press_AB_1");
                } else if (app.pocketguide.data.Team.add(a, game, no)) {
                    Sound.get().sfx("SFX_Get_Item1_1");
                    a.pulse();
                    a.toast(L.t("Im Team · siehe Kampf → Team", "Added to your team · see Battle → Team"));
                } else {
                    Sound.get().sfx("SFX_Denied_1");
                    a.toast(L.t("Das Team ist voll (sechs Pokémon)", "The team is full (six Pokémon)"));
                }
                paint.run();
            }
        });
        return k;
    }

    private void cry() {
        if (Sound.get().criesOn()) Sound.get().holdMusic();
        Sound.get().cry(no);
        a.pulse();
        if (sprite != null && Ui.motion >= 0.5f) {
            sprite.animate().scaleX(1.12f).scaleY(0.92f).setDuration(90).withEndAction(new Runnable() {
                @Override public void run() { sprite.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(4f)).start(); }
            }).start();
        }
    }

    private void selectTab(int k) {
        boolean changed = k != tab;
        tab = k;
        for (int i = 0; i < tabKeys.size(); i++) {
            Key t = tabKeys.get(i);
            t.setColor(i == k ? Data.get().primaryColor(no) : Ui.KEY);
            t.selected(i == k);
            ((TextView) t.getChildAt(0)).setTextColor(Ui.ink(t.color()));
        }
        tabBox.removeAllViews();
        switch (k) {
            case 0: info(); break;
            case 1: moves(); break;
            case 2: evolutions(); break;
            case 3: locations(); break;
            default: tips();
        }
        Ui.stagger(tabBox, changed ? 0 : 150, 40);
    }

    // ------------------------------------------------------------------------------------------------- tabs

    private LinearLayout card(String title) {
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.panel(a));
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        c.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        if (title != null) c.addView(Ui.label(a, title.toUpperCase(Locale.ROOT), 8, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(12)));
        return c;
    }

    private void info() {
        Data d = Data.get();
        JSONObject m = d.mon(no);
        LinearLayout dex = card("Pokédex " + d.game(game).optString("short"));
        TextView txt = Ui.text(a, "", 16, Ui.TEXT, Ui.REGULAR);
        txt.setLineSpacing(0, 1.3f);
        dex.addView(txt);
        typewriter(txt, m.optJSONObject("dex").optString(game));
        tabBox.addView(dex);

        LinearLayout facts = card(L.t("Steckbrief", "Profile"));
        LinearLayout r1 = Ui.row(a);
        r1.addView(fact(String.format(L.de() ? Locale.GERMAN : Locale.ENGLISH, "%.1f m", m.optDouble("height")), L.t("GRÖSSE", "HEIGHT")), Ui.lp(0, Ui.WRAP, 1));
        r1.addView(fact(String.format(L.de() ? Locale.GERMAN : Locale.ENGLISH, "%.1f kg", m.optDouble("weight")), L.t("GEWICHT", "WEIGHT")), Ui.lp(0, Ui.WRAP, 1));
        r1.addView(fact(String.valueOf(m.optInt("catch")), L.t("FANGRATE", "CATCH")), Ui.lp(0, Ui.WRAP, 1));
        facts.addView(r1);
        LinearLayout r2 = Ui.row(a);
        r2.addView(fact(String.valueOf(m.optInt("exp")), L.t("BASIS-EP", "BASE EXP")), Ui.lp(0, Ui.WRAP, 1));
        r2.addView(fact(m.optString("growth"), L.t("WACHSTUM", "GROWTH")), Ui.lp(0, Ui.WRAP, 2));
        facts.addView(r2, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
        if (m.has("female")) {   // Gen 3: gender, eggs
            double f = m.optDouble("female");
            String g = f < 0 ? L.t("Keins", "None") : f == 0 ? "♂ 100 %" : f >= 100 ? "♀ 100 %"
                : "♂ " + pct(100 - f) + " % · ♀ " + pct(f) + " %";
            LinearLayout r3 = Ui.row(a);
            r3.addView(fact(g, L.t("GESCHLECHT", "GENDER")), Ui.lp(0, Ui.WRAP, 1));
            JSONArray eg = m.optJSONArray("eggGroups");
            StringBuilder e = new StringBuilder();
            for (int i = 0; eg != null && i < eg.length(); i++) e.append(i == 0 ? "" : ", ").append(eggGroup(eg.optString(i)));
            r3.addView(fact(e.toString(), eg != null && eg.length() > 1 ? L.t("EI-GRUPPEN", "EGG GROUPS") : L.t("EI-GRUPPE", "EGG GROUP")), Ui.lp(0, Ui.WRAP, 1));
            facts.addView(r3, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
            JSONArray held = m.optJSONArray("held");
            if (held != null && held.length() > 0) {
                StringBuilder h = new StringBuilder();
                for (int i = 0; i < held.length(); i++) h.append(i == 0 ? "" : ", ").append(held.optString(i));
                facts.addView(fact(h.toString(), L.t("TRÄGT MANCHMAL", "SOMETIMES HOLDS")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
            }
        }
        tabBox.addView(facts);

        JSONArray abil = m.optJSONArray("abilities");
        if (abil != null && abil.length() > 0) {
            LinearLayout ab = card(abil.length() > 1 ? L.t("Fähigkeiten", "Abilities") : L.t("Fähigkeit", "Ability"));
            for (int i = 0; i < abil.length(); i++) {
                JSONObject x = abil.optJSONObject(i);
                ab.addView(Ui.text(a, x.optString("name"), 16, Ui.TEXT, Ui.BLACK), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, i == 0 ? 0 : dp(12), 0, dp(3)));
                ab.addView(Ui.body(a, x.optString("text")));
            }
            if (abil.length() > 1)
                ab.addView(Ui.text(a, L.t("Welche es hat, entscheidet der Zufall beim Fangen.", "Which one it has is decided at random when you catch it."), 12, Ui.FAINT, Ui.REGULAR),
                    Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
            tabBox.addView(ab);
        }

        LinearLayout st = card(L.t("Basiswerte", "Base stats"));
        JSONObject stats = "yellow".equals(game) && m.has("yellow") ? m.optJSONObject("yellow").optJSONObject("stats") : m.optJSONObject("stats");
        boolean split = stats.has("spa");   // from Gen 2 on: Special Attack and Special Defense
        String[][] keys = split
            ? new String[][]{{"hp", L.t("KP", "HP")}, {"atk", L.t("ANG", "ATK")}, {"def", L.t("VER", "DEF")}, {"spa", L.t("SP.ANG", "SP.ATK")}, {"spd2", L.t("SP.VER", "SP.DEF")}, {"spd", L.t("INI", "SPD")}}
            : new String[][]{{"hp", L.t("KP", "HP")}, {"atk", L.t("ANG", "ATK")}, {"def", L.t("VER", "DEF")}, {"spd", L.t("INI", "SPD")}, {"spc", L.t("SPZ", "SPC")}};
        int total = 0;
        for (int i = 0; i < keys.length; i++) {
            int v = stats.optInt(keys[i][0]);
            total += v;
            st.addView(statBar(keys[i][1], v, i, split ? 58 : 40));
        }
        LinearLayout tr = Ui.row(a);
        tr.addView(Ui.label(a, L.t("SUMME", "TOTAL"), 7, Ui.DIM), Ui.lp(dp(64), Ui.WRAP));
        TextView tv = Ui.heading(a, "0", 18);
        Ui.countUp(tv, total, 150, "");
        tr.addView(tv);
        st.addView(tr, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        st.addView(Ui.text(a, split
            ? L.t("In Gen " + d.gen() + " entscheidet der Typ einer Attacke, ob sie physisch (Angriff) oder speziell (Sp. Ang.) ist.",
                "In Gen " + d.gen() + " a move's type decides whether it is physical (Attack) or special (Sp. Atk).")
            : L.t("Gen 1 kennt nur einen Spezial-Wert: für spezielle Angriffe und deren Abwehr.",
                "Gen 1 has a single Special stat: for special attacks and defending against them."), 12, Ui.FAINT, Ui.REGULAR), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        tabBox.addView(st);

        LinearLayout eff = card(L.t("Schwächen (Gen ", "Weaknesses (Gen ") + d.gen() + ")");
        JSONArray ts = m.optJSONArray("types");
        JSONObject era = d.era(d.eraId());
        addEff(eff, L.t("Sehr effektiv gegen ", "Super effective against ") + m.optString("name"), era, ts, 2, 99);
        addEff(eff, L.t("Nicht sehr effektiv", "Not very effective"), era, ts, 0.01, 0.99);
        addEff(eff, L.t("Keine Wirkung", "No effect"), era, ts, -1, 0.001);
        tabBox.addView(eff);

        LinearLayout orig = card(L.t("Original-Sprites", "Original sprites"));
        LinearLayout r = Ui.row(a);
        if (Data.gen2(game)) {   // Gold and Silver have their own pictures, Crystal its animated ones (first frame)
            r.addView(gbSprite("Gold", Sprites.Kind.GBC_GOLD), Ui.margins(Ui.lp(0, Ui.WRAP, 1), 0, 0, dp(4), 0));
            r.addView(gbSprite(L.t("Silber", "Silver"), Sprites.Kind.GBC_SILVER), Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(4), 0, dp(4), 0));
            r.addView(gbSprite(L.t("Kristall", "Crystal"), Sprites.Kind.GBC_CRYSTAL), Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(4), 0, 0, 0));
        } else if (Data.gba(game)) {
            r.addView(gbSprite(L.t("Normal", "Normal"), Sprites.Kind.GBA), Ui.lp(0, Ui.WRAP, 1));
            r.addView(gbSprite(L.t("Schillernd", "Shiny"), Sprites.Kind.GBA_SHINY), Ui.lp(0, Ui.WRAP, 1));
        } else {
            r.addView(gbSprite(L.t("Rot / Blau", "Red / Blue"), Sprites.Kind.GB_RB), Ui.lp(0, Ui.WRAP, 1));
            r.addView(gbSprite(L.t("Gelb", "Yellow"), Sprites.Kind.GB_Y), Ui.lp(0, Ui.WRAP, 1));
        }
        orig.addView(r);
        tabBox.addView(orig);
    }

    private static String pct(double v) { return v == Math.rint(v) ? String.valueOf((int) v) : String.format(L.de() ? Locale.GERMAN : Locale.ENGLISH, "%.1f", v); }

    /** The egg groups of Gen 3 in German and English. */
    private static String eggGroup(String g) {
        switch (g) {
            case "Monster": return "Monster";
            case "Water 1": return L.t("Wasser 1", "Water 1");
            case "Water 2": return L.t("Wasser 2", "Water 2");
            case "Water 3": return L.t("Wasser 3", "Water 3");
            case "Bug": return L.t("Käfer", "Bug");
            case "Flying": return L.t("Flug", "Flying");
            case "Field": return L.t("Feld", "Field");
            case "Fairy": return L.t("Fee", "Fairy");
            case "Grass": return L.t("Pflanze", "Grass");
            case "Human Like": return L.t("Humanotyp", "Human-Like");
            case "Mineral": return "Mineral";
            case "Amorphous": return L.t("Amorph", "Amorphous");
            case "Ditto": return "Ditto";
            case "Dragon": return L.t("Drache", "Dragon");
            case "Undiscovered": return L.t("Unbekannt", "Undiscovered");
            default: return g;
        }
    }

    private void typewriter(final TextView t, final String s) {
        if (Ui.motion < 0.5f || s.isEmpty()) { t.setText(s); return; }
        ValueAnimator va = ValueAnimator.ofInt(0, s.length());
        va.setDuration(Math.min(1400, s.length() * 11L));
        va.setStartDelay(200);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { t.setText(s.substring(0, (int) v.getAnimatedValue())); }
        });
        t.setText("");
        va.start();
    }

    private View fact(String v, String label) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, v, 17, Ui.TEXT, Ui.BLACK));
        c.addView(Ui.label(a, label, Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        return c;
    }

    /** A stat as a row of lit segments, like a level meter. */
    private View statBar(String label, int v, int i, int labelDp) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(5), 0, dp(5));
        r.addView(Ui.label(a, label, 7, Ui.DIM), Ui.lp(dp(labelDp), Ui.WRAP));
        TextView n = Ui.text(a, "0", 15, Ui.TEXT, Ui.BLACK);
        Ui.countUp(n, v, 120 + i * 50, "");
        r.addView(n, Ui.lp(dp(40), Ui.WRAP));
        final Meter meter = new Meter(v);
        r.addView(meter, Ui.lp(0, dp(14), 1));
        ValueAnimator va = ValueAnimator.ofFloat(0, 1);
        va.setStartDelay(Ui.ms(120 + i * 50));
        va.setDuration(Ui.ms(700));
        va.setInterpolator(Ui.DECEL);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator x) { meter.shown = (float) x.getAnimatedValue(); meter.invalidate(); }
        });
        va.start();
        return r;
    }

    private final class Meter extends View {
        final int value;
        float shown;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Meter(int v) { super(a); value = v; }

        @Override protected void onDraw(Canvas c) {
            int segs = 20;
            float gap = dp(2), w = (getWidth() - gap * (segs - 1)) / segs;
            int lit = Math.round(Math.min(1f, value / 160f) * segs * shown);
            int col = value < 50 ? 0xFFF06A4D : value < 80 ? 0xFFFFCB05 : value < 110 ? 0xFF3DDC84 : 0xFF5CE1E6;
            for (int i = 0; i < segs; i++) {
                p.setColor(i < lit ? Ui.mix(Ui.darker(col, 0.15f), Ui.lighter(col, 0.2f), i / (float) segs) : 0x14000000);
                float x = i * (w + gap);
                c.drawRoundRect(x, 0, x + w, getHeight(), dp(2), dp(2), p);
            }
        }
    }

    private void addEff(LinearLayout card, String title, JSONObject era, JSONArray ts, double min, double max) {
        Flow fl = new Flow(a, dp(6));
        Data d = Data.get();
        for (String t : d.typeIds(era)) {
            double f = d.eff(era, t, ts);
            if (f >= min && f <= max && !(min < 0 && f != 0)) {
                TextView c = TypeTag.of(a, t, true);
                if (f >= 4) c.setText(c.getText() + " ×4");
                fl.addView(c);
            }
        }
        if (fl.getChildCount() == 0) return;
        card.addView(Ui.text(a, title, 13, Ui.DIM, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(2), 0, dp(8)));
        card.addView(fl, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
    }

    private View gbSprite(String label, Sprites.Kind k) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView i = new ImageView(a);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        boolean color = k.name().startsWith("GBC_");   // Game Boy Color pictures have their colours: a neutral screen behind them
        GradientDrawable bg = color ? Ui.gradient(0xFFFBFBF7, 0xFFE8EAE2, GradientDrawable.Orientation.TOP_BOTTOM, dp(8))
            : Ui.gradient(0xFFE4EED8, 0xFFC9DBB8, GradientDrawable.Orientation.TOP_BOTTOM, dp(8));
        bg.setStroke(dp(3), 0xFF3A4A35);
        i.setBackground(bg);
        i.setPadding(dp(8), dp(8), dp(8), dp(8));
        Sprites.into(i, no, k);
        int size = color ? 96 : 120;   // three Game Boy Color pictures share the row
        c.addView(i, Ui.lp(dp(size), dp(size)));
        c.addView(Ui.label(a, label.toUpperCase(Locale.ROOT), Ui.LABEL, Ui.DIM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, 0));
        return c;
    }

    private void moves() {
        Data d = Data.get();
        LinearLayout lv = card(L.t("Level-Aufstieg · ", "Level up · ") + ("yellow".equals(game) ? L.t("Gelb", "Yellow")
            : Data.gen2(game) ? (d.mon(no).optJSONObject("learn").has("c") && "crystal".equals(game) ? L.t("Kristall", "Crystal") : L.t("Gold/Silber", "Gold/Silver"))
            : Data.gba(game) ? (d.mon(no).optJSONObject("learn").has("lg") ? d.game(game).optString("short") : L.t("Feuerrot/Blattgrün", "FireRed/LeafGreen"))
            : L.t("Rot/Blau", "Red/Blue")));
        JSONArray l = d.learn(no, game);
        for (int i = 0; i < l.length(); i++) {
            JSONArray e = l.optJSONArray(i);
            lv.addView(moveRow(e.optInt(0) <= 1 ? "START" : "LV" + e.optInt(0), d.move(e.optInt(1))));
        }
        tabBox.addView(lv);
        LinearLayout tm = card(L.t("TMs und VMs", "TMs and HMs"));
        JSONArray t = d.tms(no, game);
        for (int i = 0; i < t.length(); i++) {
            JSONObject mv = d.moveByTm(t.optString(i));
            if (mv != null) tm.addView(moveRow(t.optString(i), mv));
        }
        if (t.length() == 0) tm.addView(Ui.body(a, L.t("Kann keine TM oder VM lernen.", "Can't learn any TM or HM.")));
        tabBox.addView(tm);
        if (!Data.gen2(game) || "crystal".equals(game))   // Gold and Silver have no move tutor
            movesCard(L.t("Attacken-Lehrer", "Move tutors"), d.mon(no).optJSONArray("tutor"), L.t("LEHRER", "TUTOR"));
        movesCard(L.t("Ei-Attacken", "Egg moves"), d.mon(no).optJSONArray("egg"), L.t("EI", "EGG"));
    }

    /** A list of move ids as a card (tutor moves, egg moves); nothing if the list is empty. */
    private void movesCard(String title, JSONArray ids, String left) {
        if (ids == null || ids.length() == 0) return;
        LinearLayout c = card(title);
        for (int i = 0; i < ids.length(); i++) {
            JSONObject mv = Data.get().move(ids.optInt(i));
            if (mv != null) c.addView(moveRow(left, mv));
        }
        tabBox.addView(c);
    }

    private View moveRow(String left, final JSONObject mv) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(4), dp(9), dp(4), dp(9));
        r.addView(Ui.label(a, left, 7, Ui.HI), Ui.lp(dp(62), Ui.WRAP));
        View bar = new View(a);
        bar.setBackground(Ui.round(Data.get().typeColor(mv.optString("type")), dp(2)));
        r.addView(bar, Ui.margins(Ui.lp(dp(5), dp(28)), 0, 0, dp(10), 0));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, mv.optString("name"), 15, Ui.TEXT, Ui.BLACK));
        c.addView(Ui.text(a, Data.get().typeName(mv.optString("type")), 11, Ui.FAINT, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(2), 0, 0));
        r.addView(c, Ui.lp(0, Ui.WRAP, 1));
        int p = mv.optInt("power");
        r.addView(Ui.text(a, p <= 1 ? "–" : String.valueOf(p), 14, Ui.TEXT, Ui.BLACK), Ui.lp(dp(36), Ui.WRAP));
        r.addView(Ui.text(a, (mv.optInt("acc") > 0 ? mv.optInt("acc") + "%" : "–"), 13, Ui.DIM, Ui.MEDIUM), Ui.lp(dp(46), Ui.WRAP));
        r.addView(Ui.text(a, mv.optInt("pp") + L.t(" AP", " PP"), 13, Ui.DIM, Ui.MEDIUM), Ui.lp(dp(48), Ui.WRAP));
        r.setClickable(true);
        r.setFocusable(true);
        r.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x18000000), null, Ui.round(0xFFFFFFFF, dp(8))));
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sound.get().sfx("SFX_Press_AB_1"); Sheet.move(a, mv); }
        });
        return r;
    }

    private void evolutions() {
        Data d = Data.get();
        int root = no;
        while (d.mon(root).has("from")) root = d.mon(root).optInt("from");
        LinearLayout c = card(L.t("Entwicklungsreihe", "Evolution line"));
        chain(c, root, 0);
        if (d.mon(root).optJSONArray("evo").length() == 0)
            c.addView(Ui.body(a, d.name(no) + L.t(" entwickelt sich nicht.", " does not evolve.")), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, 0));
        tabBox.addView(c);
    }

    private void chain(LinearLayout into, int n, int depth) {
        Data d = Data.get();
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(depth * 22), 0, 0, 0);
        View t = Page.mon(a, n, game, 92, null);
        if (n == no) {
            GradientDrawable g = Ui.panel(a, d.primaryColor(n));
            g.setStroke(dp(2.5f), Ui.GOLD);
            t.setBackground(g);
        }
        r.addView(t);
        into.addView(r);
        JSONArray evo = d.mon(n).optJSONArray("evo");
        for (int i = 0; i < evo.length(); i++) {
            JSONObject e = evo.optJSONObject(i);
            String how = evoHow(e, game);
            TextView arrow = Ui.label(a, "▼ " + how.toUpperCase(Locale.ROOT), 7, Ui.HI);
            arrow.setPadding(dp(depth * 22 + 26), dp(8), 0, dp(8));
            into.addView(arrow);
            chain(into, e.optInt("to"), depth + (evo.length() > 1 ? 1 : 0));
        }
    }

    /** How an evolution happens, in a few words: "ab Level 16", "mit Feuerstein", "Tausch mit King-Stein". */
    private static String evoHow(JSONObject e, String game) {
        String cond = e.optString("cond");
        switch (e.optString("how")) {
            case "level": {
                String s = L.t("ab Level ", "at level ") + e.optInt("lv");
                if (cond.equals("atk>def")) s += L.t(", Angriff > Verteidigung", ", Attack > Defense");
                else if (cond.equals("atk<def")) s += L.t(", Angriff < Verteidigung", ", Attack < Defense");
                else if (cond.equals("atk=def")) s += L.t(", Angriff = Verteidigung", ", Attack = Defense");
                else if (cond.equals("random")) s += L.t(", per Zufall", ", at random");
                else if (cond.equals("shedinja")) s += L.t(", mit freiem Platz im Team", ", with a free party slot");
                return s;
            }
            case "item": return L.t("mit ", "with ") + e.optString("item");
            case "friend": {
                String w = e.optString("when");
                return L.t("bei großer Freundschaft", "with high friendship")
                    + (w.equals("day") ? (Data.gba(game) ? L.t(", tagsüber (nicht in Feuerrot/Blattgrün)", ", by day (not in FireRed/LeafGreen)") : L.t(", tagsüber", ", by day"))
                    : w.equals("night") ? (Data.gba(game) ? L.t(", nachts (nicht in Feuerrot/Blattgrün)", ", at night (not in FireRed/LeafGreen)") : L.t(", nachts", ", at night")) : "");
            }
            case "beauty": return L.t("bei hoher Schönheit", "with high Beauty");
            case "trade": return e.has("item") ? L.t("Tausch mit ", "trade holding ") + e.optString("item") : L.t("durch Tausch", "by trade");
            default: return e.optString("how");
        }
    }

    private void locations() {
        Data d = Data.get();
        JSONObject m = d.mon(no);
        LinearLayout av = card(L.t("Verfügbarkeit", "Availability"));
        LinearLayout r = Ui.row(a);
        JSONArray games = d.games();
        for (int i = 0; i < games.length(); i++) {
            JSONObject g = games.optJSONObject(i);
            boolean has = d.has(g.optString("id"), no);
            // event Pokémon: the game has a place for them, but only an event ticket or a distribution gets you there
            boolean event = !has && d.event(no);
            int c = Data.color(g.optString("color"));
            TextView t = Ui.text(a, (has ? "✓ " : event ? "★ " : "✗ ") + g.optString("short") + (event ? L.t(" · Event", " · event") : ""), 14,
                has ? Ui.ink(c) : event ? Ui.darker(c, 0.3f) : Ui.FAINT, Ui.BLACK);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(10), 0, dp(10));
            t.setBackground(has ? Ui.outline(c, Ui.darker(c, 0.5f), dp(2), dp(8))
                : event ? Ui.outline(Ui.alpha(c, 0.12f), Ui.alpha(c, 0.6f), dp(1.5f), dp(8)) : Ui.outline(0, 0x22000000, dp(1.5f), dp(8)));
            r.addView(t, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(3), 0, dp(3), 0));
        }
        av.addView(r);
        tabBox.addView(av);
        LinearLayout c = card(L.t("Fundorte in ", "Locations in ") + d.game(game).optString("short"));
        JSONArray list = m.optJSONObject("loc") == null ? null : m.optJSONObject("loc").optJSONArray(game);
        if (list == null || list.length() == 0) {
            JSONArray breed = m.optJSONArray("breed");
            String why = m.has("from") ? L.t("Entwickle ", "Evolve ") + d.name(m.optInt("from")) + L.t(" oder tausche mit einer anderen Edition.", " or trade with another edition.")
                : breed != null && breed.length() > 0 && d.has(game, no) ? L.t("Schlüpft aus einem Ei: Gib ", "Hatches from an Egg: leave ") + parents(breed)
                    + (Data.gen2(game) ? L.t(" mit einem passenden Partner (z. B. Ditto) in die Pension auf Route 34.", " with a fitting partner (e.g. Ditto) at the Day Care on Route 34.")
                    : L.t(" mit einem passenden Partner (z. B. Ditto) in die Pension auf Eiland Vier.", " with a fitting partner (e.g. Ditto) at the Day Care on Four Island."))
                : L.t("Nur per Tausch mit einer anderen Edition.", "Only by trading with another edition.");
            if (d.event(no)) why = d.name(no) + L.t(" gab es nur auf offiziellen Events.", " was only given out at official events.");
            c.addView(Ui.body(a, why));
        } else {
            for (int i = 0; i < list.length(); i++) c.addView(locRow(list.optJSONObject(i)));
            Key show = Key.glyph(a, Glyph.MAP, L.t("Auf der Karte zeigen", "Show on the map"), 0xFF3DDC84, false, new Runnable() {
                @Override public void run() { a.push(new RegionScreen(game, no), MainActivity.Anim.SLIDE); }
            });
            c.addView(show, Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, dp(12), 0, 0));
        }
        tabBox.addView(c);
    }

    /** "Kicklee oder Nockchan": the Pokémon of this edition that lay the egg. */
    private String parents(JSONArray nos) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < nos.length(); i++) {
            if (!Data.get().has(game, nos.optInt(i))) continue;
            if (b.length() > 0) b.append(L.t(" oder ", " or "));
            b.append(Data.get().name(nos.optInt(i)));
        }
        return b.toString();
    }

    private View locRow(JSONObject e) {
        Data d = Data.get();
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(8), 0, dp(8));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, d.mapName(e.optString("map")), 15, Ui.TEXT, Ui.BLACK));
        String sub = Data.method(e.optString("how"));
        JSONArray lv = e.optJSONArray("lv");
        if (lv != null && lv.optInt(0) > 0) sub += "  ·  Lv. " + lv.optInt(0) + (lv.optInt(1) != lv.optInt(0) ? "–" + lv.optInt(1) : "");
        if (e.has("coins")) sub += "  ·  " + e.optInt("coins") + L.t(" Münzen", " coins");
        if (e.has("t")) sub += "  ·  " + times(e.optString("t"));
        if (e.has("give")) sub += "  ·  " + L.t("gegen ", "for ") + d.name(e.optInt("give")) + " (" + e.optString("nick") + ")";
        if (e.has("note") && !e.optString("note").isEmpty()) sub += "\n" + e.optString("note");
        c.addView(Ui.body(a, sub), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
        r.addView(c, Ui.lp(0, Ui.WRAP, 1));
        if (e.has("p")) {
            double p = e.optDouble("p") * 100;
            TextView pc = Ui.label(a, p >= 10 ? Math.round(p) + "%" : String.format(Locale.ROOT, "%.1f%%", p), 8, Ui.INK);
            pc.setPadding(dp(8), dp(6), dp(8), dp(6));
            pc.setBackground(Ui.round(p >= 20 ? Ui.GREEN : p >= 5 ? Ui.GOLD : 0xFFF06A4D, dp(6)));
            r.addView(pc);
        }
        return r;
    }

    /** "mdn" letters of Gold/Silver/Crystal's clock: morning, day, night. */
    private static String times(String t) {
        StringBuilder b = new StringBuilder();
        for (char ch : t.toCharArray()) {
            String w = ch == 'm' ? L.t("morgens", "morning") : ch == 'd' ? L.t("tagsüber", "day") : ch == 'n' ? L.t("nachts", "night") : "";
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(t.length() == 2 ? L.t(" und ", " and ") : ", ");
            b.append(w);
        }
        return L.t("nur ", "") + b + L.t("", " only");
    }

    private void tips() {
        JSONArray t = Data.get().mon(no).optJSONArray("tips");
        for (int i = 0; t != null && i < t.length(); i++) {
            LinearLayout c = card(null);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.TOP);
            r.addView(new app.pocketguide.ui.kit.GlyphView(a, Glyph.STAR, Ui.HI), Ui.margins(Ui.lp(dp(20), dp(20)), 0, 0, dp(12), 0));
            TextView x = Ui.text(a, Ui.rich(t.optString(i)), 15, Ui.TEXT, Ui.REGULAR);
            x.setLineSpacing(0, 1.28f);
            r.addView(x, Ui.lp(0, Ui.WRAP, 1));
            c.addView(r);
            tabBox.addView(c);
        }
    }
}
