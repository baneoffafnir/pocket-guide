package app.pocketguide.ui.screens;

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
import app.pocketguide.ui.kit.Disc;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * An item's entry, like a Pokédex entry: the picture on a lit platform, what it does, its price, where to get it in
 * this edition (with the places only this edition has marked), and what differs in the other editions. TMs and HMs
 * show their move and the Pokémon that learn it, evolution stones the Pokémon they evolve. Swipe for the next one.
 */
public final class ItemScreen extends Screen {
    private final String game;
    private final List<JSONObject> order;
    private int at;
    private FrameLayout root;
    private Page.Entry entry;
    private ScrollView scroll;
    private LinearLayout page;
    private ImageView pic;
    private boolean first = true, quiet;

    public ItemScreen(String game, List<JSONObject> order, int at) {
        this.game = game;
        this.order = order;
        this.at = at;
    }

    /** Opens an entry; the picture flies from where it was tapped into the display. */
    public static void open(MainActivity a, String game, List<JSONObject> order, int at, ImageView from) {
        MonScreen.fly(a, from);
        a.push(new ItemScreen(game, order, at), MainActivity.Anim.ZOOM);
    }

    /** Shows an item's picture: TMs and HMs as a disc in their type's colour, the others as artwork or icon. */
    public static void picture(ImageView v, JSONObject it) {
        String cat = it.optString("cat");
        if (cat.equals("tm") || cat.equals("hm")) {
            v.setTag(null);
            v.setImageDrawable(new Disc(Data.get().itemColor(it), it.optString("tm").replaceAll("\\d", ""), cat.equals("hm")));
        } else Sprites.item(v, it.optString("img"), it.optBoolean("hd"));
    }

    /** A price the way the games write it: "1.500 ¥" in German, "¥1,500" in English. */
    static String money(int n) {
        String s = String.format(L.de() ? Locale.GERMAN : Locale.ENGLISH, "%,d", n);
        return L.t(s + " ¥", "¥" + s);
    }

    /** The label above the name: "TM24", "VM03", or the category. */
    static String label(JSONObject it) {
        String tm = it.optString("tm");
        return tm.isEmpty() ? Data.itemCat(it.optString("cat")).toUpperCase(Locale.ROOT) : tm;
    }

    private JSONObject it() { return order.get(at); }

    @Override protected String title() { return it().optString("name"); }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.DEX; }

    @Override protected boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_R1) { step(1); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_L1) { step(-1); return true; }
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
        int j = at + dir;
        if (j < 0 || j >= order.size()) { Sound.get().sfx("SFX_Denied_1"); return; }
        at = j;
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

    /** The jingle the games play when you receive it: key items and machines get their own. */
    private void jingle() {
        String cat = it().optString("cat");
        Sound.get().holdMusic();
        Sound.get().sfx(cat.equals("key") ? "SFX_Get_Key_Item_1" : cat.equals("tm") || cat.equals("hm") ? "SFX_Get_Item2_1" : "SFX_Get_Item1_1");
        a.pulse();
        if (pic != null && Ui.motion >= 0.5f) {
            pic.animate().translationY(-dp(18)).setDuration(Ui.ms(140)).setInterpolator(Ui.DECEL).withEndAction(new Runnable() {
                @Override public void run() { pic.animate().translationY(0).setDuration(Ui.ms(420)).setInterpolator(new android.view.animation.BounceInterpolator()).start(); }
            }).start();
        }
    }

    private void fill() {
        Data d = Data.get();
        JSONObject it = it();
        int color = d.itemColor(it);
        root.setBackground(new Grid(color, dp(18)));
        entry.clear();

        LinearLayout center = Ui.col(a);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(12), dp(10), entry.side != null ? 0 : dp(12), 0);
        FrameLayout stage = new FrameLayout(a);
        View glow = new View(a);
        GradientDrawable gl = new GradientDrawable();
        gl.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        gl.setColors(new int[]{Ui.alpha(Ui.lighter(color, 0.3f), 0.55f), 0});
        gl.setGradientRadius(dp(100));
        glow.setBackground(gl);
        stage.addView(glow, Ui.flp(dp(220), dp(190), Gravity.CENTER));
        View plat = new View(a);
        GradientDrawable pg = new GradientDrawable();
        pg.setShape(GradientDrawable.OVAL);
        pg.setColors(new int[]{Ui.alpha(Ui.lighter(color, 0.2f), 0.5f), Ui.alpha(color, 0.1f)});
        pg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        pg.setGradientRadius(dp(60));
        plat.setBackground(pg);
        stage.addView(plat, Ui.flp(dp(130), dp(26), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));
        ((FrameLayout.LayoutParams) plat.getLayoutParams()).bottomMargin = dp(10);
        pic = new ImageView(a);
        pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture(pic, it);
        stage.addView(pic, Ui.flp(dp(140), dp(140), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        ((FrameLayout.LayoutParams) pic.getLayoutParams()).topMargin = dp(16);
        final ImageView hovering = pic;
        Runnable hover = new Runnable() { @Override public void run() { Ui.hover(hovering, 2400); } };
        if (!(first && MonScreen.land(a, pic, hover))) hover.run();   // the picture tapped in the list lands here first
        center.addView(stage, Ui.lp(dp(240), dp(190)));
        center.addView(Ui.label(a, label(it), 9, Ui.HI), Ui.lp(Ui.WRAP, Ui.WRAP));
        center.addView(Ui.heading(a, it.optString("name"), 32), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        if (it.has("type")) center.addView(TypeTag.of(a, it.optString("type"), false), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, 0));
        LinearLayout acts = Ui.row(a);
        Key prev = Key.glyph(a, Glyph.PREV, null, Ui.KEY, false, new Runnable() { @Override public void run() { step(-1); } });
        Key play = Key.glyph(a, Glyph.SOUND, L.t("Fanfare", "Jingle"), Ui.BLUE, false, new Runnable() { @Override public void run() { jingle(); } });
        play.sound(null);
        Key next = Key.glyph(a, Glyph.NEXT, null, Ui.KEY, false, new Runnable() { @Override public void run() { step(1); } });
        acts.addView(prev, Ui.lp(dp(52), dp(50)));
        acts.addView(play, Ui.margins(Ui.lp(0, dp(50), 1), dp(8), 0, dp(8), 0));
        acts.addView(next, Ui.lp(dp(52), dp(50)));
        center.addView(acts, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(16), 0, 0));
        entry.header().addView(center);

        LinearLayout box = Ui.col(a);
        box.setPadding(dp(12), dp(16), dp(12), dp(24));
        page.addView(box);

        LinearLayout about = card(box, L.t("Beschreibung", "Description"));
        TextView txt = Ui.text(a, it.optString("text"), 16, Ui.TEXT, Ui.REGULAR);
        txt.setLineSpacing(0, 1.3f);
        about.addView(txt);

        LinearLayout facts = card(box, L.t("Steckbrief", "Profile"));
        LinearLayout r = Ui.row(a);
        JSONObject mv = it.has("move") ? d.move(it.optInt("move")) : null;
        if (mv != null) {
            r.addView(fact(mv.optInt("power") > 1 ? String.valueOf(mv.optInt("power")) : "–", L.t("STÄRKE", "POWER")), Ui.lp(0, Ui.WRAP, 1));
            r.addView(fact(mv.optInt("acc") > 0 ? mv.optInt("acc") + "%" : "–", L.t("GENAUIGK.", "ACCURACY")), Ui.lp(0, Ui.WRAP, 1));
            r.addView(fact(String.valueOf(mv.optInt("pp")), L.t("AP", "PP")), Ui.lp(0, Ui.WRAP, 1));
            facts.addView(r);
            r = Ui.row(a);
            r.setPadding(0, dp(14), 0, 0);
        }
        int price = it.optInt("price");
        r.addView(fact(price > 0 ? money(price) : "–", L.t("PREIS", "PRICE")), Ui.lp(0, Ui.WRAP, 1));
        r.addView(fact(price > 0 && !it.optString("cat").equals("key") ? money(price / 2) : "–", L.t("VERKAUF", "SELLS FOR")), Ui.lp(0, Ui.WRAP, 1));
        r.addView(fact(it.optString("cat").equals("hm") || it.optString("cat").equals("key") ? "∞" : "1×", L.t("NUTZUNG", "USES")), Ui.lp(0, Ui.WRAP, 1));
        facts.addView(r);

        // where to get it here; places the other editions do not have are marked
        List<String> differs = d.itemDiffers(game, it);
        LinearLayout here = card(box, L.t("Fundorte in ", "Where to get it in ") + d.game(game).optString("short"));
        JSONArray w = it.optJSONObject("where").optJSONArray(game);
        for (int i = 0; w != null && i < w.length(); i++) {
            View row = srcRow(w.optJSONObject(i), d.itemOnlyHere(it, w.optJSONObject(i), differs) ? names(differs, false) : null);
            if (Progress.pickup(w.optJSONObject(i))) tick((LinearLayout) row, it, w.optJSONObject(i));
            here.addView(row);
        }
        // what the editions that differ have instead
        boolean twins = differs.contains("red") && differs.contains("blue");   // Red and Blue hand out the same
        for (String g : differs) {
            if (twins && g.equals("blue")) continue;
            JSONArray o = it.optJSONObject("where").optJSONArray(g);
            List<String> mine = new ArrayList<String>();
            mine.add(game);
            List<View> rows = new ArrayList<View>();
            for (int i = 0; o != null && i < o.length(); i++)
                if (d.itemOnlyHere(it, o.optJSONObject(i), mine)) rows.add(srcRow(o.optJSONObject(i), null));
            if (rows.isEmpty() && o != null) continue;
            LinearLayout c = card(box, L.t("Nur in ", "Only in ") + (twins ? names(differs, true) : d.game(g).optString("short")));
            if (o == null) c.addView(Ui.body(a, L.t("Gibt es in dieser Edition nicht.", "Not in this edition.")));
            for (View v : rows) c.addView(v);
        }

        if (mv != null) {
            List<Integer> learn = new ArrayList<Integer>();
            String tm = it.optString("tm");
            for (int n : d.nos()) {
                JSONArray t = d.tms(n, game);
                for (int i = 0; t != null && i < t.length(); i++) if (tm.equals(t.optString(i))) { learn.add(n); break; }
            }
            LinearLayout c = card(box, L.t("Lernen können ", "Learned by ") + learn.size());
            c.addView(Page.strip(a, learn, game, 84));
        }
        if (it.optString("cat").equals("evo")) {
            List<Integer> evo = new ArrayList<Integer>();
            for (int n : d.nos()) {
                JSONArray e = d.mon(n).optJSONArray("evo");
                for (int i = 0; e != null && i < e.length(); i++)
                    if (it.optString("name").equals(e.optJSONObject(i).optString("item"))) { evo.add(n); break; }
            }
            if (!evo.isEmpty()) {
                LinearLayout c = card(box, L.t("Entwickelt", "Evolves"));
                c.addView(Page.strip(a, evo, game, 84));
            }
        }
        Ui.stagger(box, first ? 150 : 0, 40);
        if (first) {
            first = false;
            a.main.postDelayed(new Runnable() { @Override public void run() { jingle(); } }, Ui.ms(460));   // after the picture has landed
            Ui.enter(center, 80);
        } else if (!quiet) jingle();
    }

    /** "Gelb" or "Rot/Blau": the editions in games (in = true) or all the others (in = false), in the games' order. */
    private static String names(List<String> games, boolean in) {
        Data d = Data.get();
        StringBuilder b = new StringBuilder();
        JSONArray gs = d.games();
        for (int i = 0; i < gs.length(); i++) {
            String g = gs.optJSONObject(i).optString("id");
            if (games.contains(g) == in) b.append(b.length() == 0 ? "" : "/").append(gs.optJSONObject(i).optString("short"));
        }
        return b.toString();
    }

    private LinearLayout card(LinearLayout into, String title) {
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.panel(a));
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        c.addView(Ui.label(a, title.toUpperCase(Locale.ROOT), 8, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(10)));
        into.addView(c, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        return c;
    }

    private View fact(String v, String label) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, v, 17, Ui.TEXT, Ui.BLACK));
        c.addView(Ui.label(a, label, Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        return c;
    }

    /** A check key at the end of a place that hands the item out once: tap when you have picked it up. */
    private void tick(LinearLayout row, final JSONObject it, final JSONObject where) {
        final Key k = Key.glyph(a, Glyph.CHECK, null, Ui.KEY, false, null);
        k.radius(10).depth(3);
        k.sound(null);
        final Runnable paint = new Runnable() {
            @Override public void run() {
                boolean on = Progress.got(a, game, it, where);
                k.setColor(on ? Ui.GREEN : Ui.KEY);
                ((GlyphView) ((LinearLayout) k.getChildAt(0)).getChildAt(0)).set(Glyph.CHECK, on ? Ui.ink(Ui.GREEN) : Ui.FAINT);
                k.setContentDescription(on ? L.t("Eingesammelt", "Picked up") : L.t("Noch nicht eingesammelt", "Not picked up yet"));
            }
        };
        paint.run();
        k.onTap(new Runnable() {
            @Override public void run() {
                boolean on = !Progress.got(a, game, it, where);
                Progress.got(a, game, it, where, on);
                Sound.get().sfx(on ? "SFX_Get_Item1_1" : "SFX_Press_AB_1");
                paint.run();
            }
        });
        row.addView(k, Ui.margins(Ui.lp(dp(44), dp(44)), dp(10), 0, 0, 0));
    }

    /** One place: the map, how (shop, gift, hidden ...), the price or coins, and a tag if only these editions have it. */
    private View srcRow(JSONObject e, String only) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(8), 0, dp(8));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, Data.get().mapName(e.optString("map")), 15, Ui.TEXT, Ui.BLACK));
        String sub = Data.itemHow(e.optString("how"));
        if (e.has("price")) sub += "  ·  " + money(e.optInt("price"));
        if (e.has("coins")) sub += "  ·  " + e.optInt("coins") + L.t(" Münzen", " coins");
        c.addView(Ui.body(a, sub), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
        r.addView(c, Ui.lp(0, Ui.WRAP, 1));
        if (only != null) {
            TextView t = Ui.label(a, L.t("NUR ", "ONLY ") + only.toUpperCase(Locale.ROOT), 6, Ui.INK);
            t.setPadding(dp(7), dp(5), dp(7), dp(5));
            t.setBackground(Ui.round(Ui.GOLD, dp(5)));
            r.addView(t);
        }
        return r;
    }
}
