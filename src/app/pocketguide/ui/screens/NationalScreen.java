package app.pocketguide.ui.screens;

import android.graphics.drawable.GradientDrawable;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Progress;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * An entry of the national Pokédex: the Pokémon across all editions. Picture, types and a Pokédex text, then one key
 * per edition that says how you get it there (where it lives, evolve, egg, trade, event). Where it lives, the key shows
 * the places on the edition's map and a small key beside it opens the edition's entry; otherwise the key opens the
 * entry. Swipe or L1/R1 for the next one.
 */
public final class NationalScreen extends Screen {
    private final List<Integer> order;
    private int no;
    private Page.Entry entry;
    private ImageView sprite;
    private boolean first = true, quiet;
    private String marks = "";

    private NationalScreen(int no, List<Integer> order) {
        this.no = no;
        this.order = order;
    }

    static void open(MainActivity a, int no, ImageView from, List<Integer> order) {
        MonScreen.fly(a, from);
        a.push(new NationalScreen(no, order), MainActivity.Anim.ZOOM);
    }

    @Override protected String title() { return Data.get().anyMon(no).optString("name"); }

    /** Back from an edition's entry: its seen/caught mark may have changed. */
    @Override protected void shown() {
        if (entry == null || marks().equals(marks)) return;
        quiet = true;
        try { fill(); } finally { quiet = false; }
    }

    /** The seen/caught marks of this Pokémon in every edition, to tell whether they changed. */
    private String marks() {
        StringBuilder b = new StringBuilder();
        for (String g : Data.get().allGames()) b.append(Progress.mon(a, g, no));
        return b.toString();
    }

    @Override protected boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_R1) { step(1); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_L1) { step(-1); return true; }
        return false;
    }

    @Override protected View rebuild() {
        quiet = true;
        try { return create(); } finally { quiet = false; }
    }

    @Override protected View create() {
        GestureDetector gd = new GestureDetector(a, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || Math.abs(vx) < Math.abs(vy) * 1.6f || Math.abs(e2.getX() - e1.getX()) < dp(70)) return false;
                step(vx < 0 ? 1 : -1);
                return true;
            }
        });
        entry = new Page.Entry(a, gd);
        fill();
        return entry.root;
    }

    private void step(int dir) {
        int i = order.indexOf(no), j = i + dir;
        if (i < 0 || j < 0 || j >= order.size()) { Sound.get().sfx("SFX_Denied_1"); return; }
        no = order.get(j);
        Sound.get().sfx("SFX_Swap_1");
        final int d = dir;
        final View root = entry.root;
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

    private void fill() {
        Data d = Data.get();
        JSONObject m = d.anyMon(no);
        JSONArray ts = m.optJSONArray("types");
        int color = d.typeColor(ts.optString(0));
        entry.root.setBackground(new Grid(color, dp(18)));
        entry.clear();
        marks = marks();
        boolean land = entry.side != null;

        // the header: picture on a lit platform, number, name, types, the arrows and the cry
        LinearLayout center = Ui.col(a);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(12), dp(10), land ? 0 : dp(12), 0);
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
        FrameLayout.LayoutParams pl = Ui.flp(dp(150), dp(30), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        pl.bottomMargin = dp(8);
        stage.addView(plat, pl);
        sprite = new ImageView(a);
        sprite.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pic = land ? 120 : 170;
        stage.addView(sprite, Ui.flp(dp(pic), dp(pic), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        Sprites.into(sprite, no, Sprites.Kind.HD);
        final ImageView hovering = sprite;
        Runnable hover = new Runnable() { @Override public void run() { Ui.hover(hovering, 2200); } };
        if (!(first && MonScreen.land(a, sprite, hover))) hover.run();
        center.addView(stage, Ui.lp(land ? Ui.MATCH : dp(240), dp(pic + 30)));
        center.addView(Ui.label(a, L.t("NR.", "NO.") + Ui.no(no), 9, Ui.HI), Ui.lp(Ui.WRAP, Ui.WRAP));
        center.addView(Ui.heading(a, m.optString("name"), land ? 28 : 32), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(land ? 6 : 8), 0, dp(4)));
        center.addView(Ui.text(a, m.optString("genus") + (L.de() && !m.optString("en").equals(m.optString("name")) ? "  ·  " + m.optString("en") : ""), 13, Ui.DIM, Ui.MEDIUM), Ui.lp(Ui.WRAP, Ui.WRAP));
        LinearLayout types = Ui.row(a);
        for (int i = 0; i < ts.length(); i++) types.addView(TypeTag.of(a, ts.optString(i), false), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(3), 0, dp(3), 0));
        center.addView(types, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(land ? 8 : 12), 0, 0));
        LinearLayout acts = Ui.row(a);
        Key prev = Key.glyph(a, Glyph.PREV, null, Ui.KEY, false, new Runnable() { @Override public void run() { step(-1); } });
        Key cry = Key.glyph(a, Glyph.SOUND, L.t("Ruf", "Cry"), Ui.BLUE, false, new Runnable() { @Override public void run() { cry(); } });
        cry.sound(null);
        Key next = Key.glyph(a, Glyph.NEXT, null, Ui.KEY, false, new Runnable() { @Override public void run() { step(1); } });
        acts.addView(prev, Ui.lp(dp(52), dp(50)));
        acts.addView(cry, Ui.margins(Ui.lp(0, dp(50), 1), dp(8), 0, dp(8), 0));
        acts.addView(next, Ui.lp(dp(52), dp(50)));
        center.addView(acts, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(land ? 10 : 16), 0, 0));
        entry.header().addView(center);

        LinearLayout box = Ui.col(a);
        box.setPadding(dp(12), dp(land ? 10 : 18), dp(12), dp(24));
        entry.page.addView(box);
        editions(box);
        text(box, m);

        if (first) {
            first = false;
            a.main.postDelayed(new Runnable() { @Override public void run() { cry(); } }, Ui.ms(460));
            Ui.enter(center, 80);
            Ui.stagger(box, 120, 40);
        } else if (!quiet) cry();
    }

    private LinearLayout card(LinearLayout into, String title) {
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.panel(a));
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        c.addView(Ui.label(a, title.toUpperCase(Locale.ROOT), 8, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(12)));
        into.addView(c, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        return c;
    }

    /** One key per edition: how to get the Pokémon there; it opens that edition's entry. */
    private void editions(LinearLayout box) {
        LinearLayout c = card(box, L.t("In den Editionen", "In the editions"));
        Data d = Data.get();
        for (final String g : d.allGames()) {
            JSONObject gm = d.game(g);
            int gc = Data.color(gm.optString("color"));
            JSONObject m = d.mon(g, no);
            String[] how = how(g, m);
            boolean known = m != null;
            LinearLayout row = Ui.row(a);
            TextView chip = Ui.label(a, gm.optString("short").toUpperCase(Locale.ROOT), 8, m != null ? Ui.ink(gc) : Ui.FAINT);
            chip.setGravity(Gravity.CENTER);
            chip.setMaxLines(1);
            chip.setAutoSizeTextTypeUniformWithConfiguration(7, 8, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            chip.setPadding(dp(4), dp(8), dp(4), dp(8));
            chip.setBackground(known ? Ui.round(gc, dp(6)) : Ui.outline(Ui.alpha(gc, 0.12f), Ui.alpha(gc, 0.5f), dp(1.5f), dp(6)));
            row.addView(chip, Ui.lp(dp(86), Ui.WRAP));
            LinearLayout t = Ui.col(a);
            t.addView(Ui.text(a, how[0], 15, known ? Ui.TEXT : Ui.FAINT, Ui.BLACK));
            if (how[1] != null) t.addView(Ui.body(a, how[1]), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(2), 0, 0));
            if (!known) {   // Red, Blue and Yellow have no Gold/Silver Pokémon: nothing to open
                row.addView(t, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(12), 0, dp(6), 0));
                row.setPadding(dp(6), dp(8), dp(6), dp(8));
                c.addView(row, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(6)));
                continue;
            }
            // the edition's chip and the marks on top, how to get it below at full width
            row.addView(new View(a), Ui.lp(0, 1, 1));
            int st = Progress.mon(a, g, no);
            if (st != Progress.NONE) row.addView(new GlyphView(a, Glyph.BALL, st == Progress.CAUGHT ? Ui.SHELL : Ui.FAINT), Ui.margins(Ui.lp(dp(16), dp(16)), 0, 0, dp(6), 0));
            // places: the key shows them on the edition's map; the small key beside it opens the edition's entry
            JSONArray loc = m.optJSONObject("loc") == null ? null : m.optJSONObject("loc").optJSONArray(g);
            final boolean places = loc != null && loc.length() > 0;
            row.addView(new GlyphView(a, places ? Glyph.MAP : Glyph.NEXT, Ui.FAINT), Ui.lp(dp(places ? 20 : 16), dp(places ? 20 : 16)));
            Key k = new Key(a, Ui.KEY);
            k.radius(12).depth(4);
            k.setPadding(dp(8), dp(8), dp(10), dp(8) + dp(4));
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout body = Ui.col(a);
            body.addView(row, Ui.lp(Ui.MATCH, Ui.WRAP));
            body.addView(t, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), dp(2), dp(8), 0, 0));
            k.addView(body, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER_VERTICAL));
            k.setContentDescription(gm.optString("short") + ": " + how[0] + (how[1] == null ? "" : ", " + how[1])
                + (places ? L.t(", auf der Karte zeigen", ", show on the map") : ""));
            k.onTap(new Runnable() {
                @Override public void run() {
                    Data.get().use(g);   // the map, the entry and its order belong to the edition's pack
                    if (places) a.push(new RegionScreen(g, no), MainActivity.Anim.SLIDE);
                    else MonScreen.open(a, g, no, sprite, null);
                }
            });
            if (!places) {
                c.addView(k, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(6)));
                continue;
            }
            LinearLayout line = Ui.row(a);
            line.addView(k, Ui.lp(0, Ui.WRAP, 1));
            Key entry = Key.glyph(a, Glyph.DEX, null, Ui.KEY, false, new Runnable() {
                @Override public void run() {
                    Data.get().use(g);
                    MonScreen.open(a, g, no, sprite, null);
                }
            });
            entry.setContentDescription(L.t("Pokédex-Eintrag in ", "Pokédex entry in ") + gm.optString("short"));
            line.addView(entry, Ui.margins(Ui.lp(dp(52), Ui.MATCH), dp(6), 0, 0, 0));
            c.addView(line, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(6)));
        }
    }

    /** How to get the Pokémon in one edition: a headline and the details (the first places), or null details. */
    private String[] how(String g, JSONObject m) {
        Data d = Data.get();
        if (m == null) return new String[]{L.t("Gibt es hier nicht", "Not in this edition"), null};
        JSONArray loc = m.optJSONObject("loc") == null ? null : m.optJSONObject("loc").optJSONArray(g);
        if (loc != null && loc.length() > 0) {
            LinkedHashSet<String> hows = new LinkedHashSet<String>(), maps = new LinkedHashSet<String>();
            for (int i = 0; i < loc.length(); i++) {
                JSONObject e = loc.optJSONObject(i);
                hows.add(Data.method(e.optString("how")));
                maps.add(d.mapName(g, e.optString("map")));
            }
            List<String> first = new ArrayList<String>(maps);
            String places = android.text.TextUtils.join(" · ", first.subList(0, Math.min(3, first.size())));
            if (first.size() > 3) places += L.t(" und " + (first.size() - 3) + " weitere", " and " + (first.size() - 3) + " more");
            List<String> hl = new ArrayList<String>(hows);
            return new String[]{android.text.TextUtils.join(" · ", hl.subList(0, Math.min(3, hl.size()))), places};
        }
        if (d.has(g, no)) {
            if (m.has("from")) {
                JSONObject f = d.mon(g, m.optInt("from"));
                return new String[]{L.t("Entwicklung", "Evolve"), L.t("aus ", "from ") + (f == null ? "?" : f.optString("name"))};
            }
            JSONArray breed = m.optJSONArray("breed");
            if (breed != null && breed.length() > 0) return new String[]{L.t("Aus einem Ei", "From an Egg"), null};
            return new String[]{L.t("Zu bekommen", "Obtainable"), null};
        }
        if (m.optBoolean("event") || no == 151) return new String[]{L.t("Nur auf Events", "Events only"), null};
        return new String[]{L.t("Nur per Tausch", "Trade only"), L.t("aus einer anderen Edition", "from another edition")};
    }

    /** The Pokédex text of the newest edition that has one. */
    private void text(LinearLayout box, JSONObject any) {
        Data d = Data.get();
        List<String> games = d.allGames();
        for (int i = games.size() - 1; i >= 0; i--) {
            String g = games.get(i);
            JSONObject m = d.mon(g, no);
            JSONObject dex = m == null ? null : m.optJSONObject("dex");
            String t = dex == null ? "" : dex.optString(g);
            if (t.isEmpty()) continue;
            LinearLayout c = card(box, L.t("Pokédex · ", "Pokédex · ") + d.game(g).optString("short"));
            TextView tv = Ui.text(a, t, 16, Ui.TEXT, Ui.REGULAR);
            tv.setLineSpacing(0, 1.25f);
            c.addView(tv);
            return;
        }
    }

    private void cry() {
        if (Sound.get().criesOn()) Sound.get().holdMusic();
        // Gold/Silver/Crystal's cry if their sound is there, else Red/Blue's, else FireRed's (Deoxys)
        Data d = Data.get();
        JSONObject m = Sound.get().gen2Ready() ? d.mon("gold", no) : null;
        if (m == null) m = d.mon("red", no);
        if (m == null) m = d.mon("firered", no);
        Sound.get().cry(m);
        a.pulse();
        if (sprite != null && Ui.motion >= 0.5f) {
            final ImageView s = sprite;
            s.animate().scaleX(1.12f).scaleY(0.92f).setDuration(90).withEndAction(new Runnable() {
                @Override public void run() { s.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(4f)).start(); }
            }).start();
        }
    }
}
