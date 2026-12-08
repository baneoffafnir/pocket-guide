package app.pocketguide.ui.screens;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Progress;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** One game: four big keys into Pokédex, walkthrough, region map and battle helper, plus what is special here. */
public final class GameScreen extends Screen {
    private final String game;
    private JSONObject g;
    private int color;
    private View fill;
    private TextView count, stats;
    private int shownDone = -1;

    /** The progress bar follows the walkthrough when the page shows again, e.g. after a chapter was finished. */
    @Override protected void shown() { if (fill != null) progress(0); }

    private void progress(long delay) {
        int[] got = Progress.items(a, game, Data.get().items(game));
        stats.setText("POKÉDEX " + Progress.caught(a, game) + "/" + Data.get().count(game) + L.t("  ·  FUNDE ", "  ·  PICKUPS ") + got[0] + "/" + got[1]);
        int done = Prefs.chapter(a, game) + 1, total = Math.max(1, Data.get().guide().length());
        if (done == shownDone) return;
        shownDone = done;
        if (Data.get().guide().length() == 0) { count.setText(L.t("LÖSUNG FOLGT", "GUIDE SOON")); return; }
        fill.animate().scaleX(Math.max(0.02f, done / (float) total)).setStartDelay(delay).setDuration(Ui.ms(800)).setInterpolator(Ui.DECEL).start();
        count.setText(done + "/" + total);
    }

    public GameScreen(String game) { this.game = game; }

    @Override protected String title() { return "Pokémon " + Data.get().game(game).optString("short"); }

    @Override protected String music() { return "yellow".equals(game) ? "Music_Routes1" : "Music_PalletTown"; }

    @Override protected String game() { return game; }

    @Override protected View create() {
        g = Data.get().game(game);
        color = Data.color(g.optString("color"));
        shownDone = -1;   // built again after a turn: the new bar starts empty
        Page p = new Page(a, color);
        LinearLayout col = p.col;

        FrameLayout hero = new FrameLayout(a);
        hero.setBackground(Ui.panel(a, color));
        LinearLayout ht = Ui.col(a);
        ht.setPadding(dp(16), dp(14), dp(130), dp(16));
        ht.addView(Ui.label(a, "POKÉMON", 8, Ui.HI));
        // one line: long names (BLATTGRÜN, LEAFGREEN) and large system fonts shrink to fit beside the mascot
        TextView title = Ui.heading(a, g.optString("short").toUpperCase(java.util.Locale.ROOT), 40);
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(20, 40, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        ht.addView(title, Ui.margins(Ui.lp(Ui.MATCH, dp(50)), 0, dp(6), 0, dp(4)));   // auto-size needs a fixed box
        ht.addView(Ui.body(a, g.optString("tagline")));
        LinearLayout prog = Ui.row(a);
        FrameLayout track = new FrameLayout(a);
        track.setBackground(Ui.round(0x33000000, dp(4)));
        fill = new View(a);
        fill.setBackground(Ui.round(Ui.GOLD, dp(4)));
        fill.setPivotX(0);
        fill.setScaleX(0);
        track.addView(fill, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.START));
        prog.addView(track, Ui.lp(0, dp(8), 1));
        count = Ui.label(a, "", 7, Ui.DIM);
        prog.addView(count, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(10), 0, 0, 0));
        // what is caught and picked up in this edition (ticked in the Pokédex entries, item entries and chapters)
        stats = Ui.label(a, "", 7, Ui.DIM);
        progress(Ui.ms(300));
        ht.addView(prog, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
        ht.addView(stats, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
        hero.addView(ht);
        ImageView mascot = new ImageView(a);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(mascot, g.optInt("mascot"), Sprites.Kind.THUMB);
        hero.addView(mascot, Ui.flp(dp(130), dp(130), Gravity.END | Gravity.CENTER_VERTICAL));
        Ui.hover(mascot, 2200);
        col.addView(hero);

        // the four sections: two rows of two, or one row of four in landscape (the display is wide and low there)
        View[] keys = {big(Glyph.DEX, "Pokédex/Items", 0xFF2A75FF, Section.DEX), big(Glyph.GUIDE, L.t("Lösung", "Walkthrough"), 0xFFFFCB05, Section.GUIDE),
            big(Glyph.MAP, L.t("Karte", "Map"), 0xFF3DDC84, Section.MAP), big(Glyph.BATTLE, L.t("Kampf", "Battle"), 0xFFFF7A1A, Section.BATTLE)};
        int perRow = Ui.land(a) ? 4 : 2;
        for (int r = 0; r < keys.length / perRow; r++) {
            LinearLayout row = Ui.row(a);
            for (int i = 0; i < perRow; i++) row.addView(keys[r * perRow + i], Ui.margins(Ui.lp(0, dp(104), 1), i == 0 ? 0 : dp(5), 0, i == perRow - 1 ? 0 : dp(5), 0));
            col.addView(row, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(r == 0 ? 14 : 10), 0, 0));
        }

        // questions about this edition and how it differs, each one folds open
        JSONObject gamesJson = Data.get().pack(game).optJSONObject("games");
        JSONArray diffs = gamesJson == null ? null : gamesJson.optJSONArray("differences");
        boolean faq = false;
        for (int i = 0; diffs != null && i < diffs.length(); i++) {
            JSONObject x = diffs.optJSONObject(i);
            JSONArray for_ = x == null ? null : x.optJSONArray("games");
            if (for_ == null || !for_.toString().contains("\"" + game + "\"")) continue;
            if (!faq) { col.addView(Page.section(a, L.t("Unterschiede – FAQ", "Differences – FAQ"), color)); faq = true; }
            col.addView(question(x.optString("title"), x.optString("text")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
        }
        // what this edition lacks, and where those Pokémon are instead
        col.addView(Page.section(a, L.t("Nicht in ", "Not in ") + g.optString("short"), color));
        col.addView(Ui.body(a, L.t("Diese Pokémon fängst du hier nicht. Unter dem Namen steht, in welchen Editionen es sie gibt; sonst hilft nur Tauschen.",
            "You can't catch these here. Below the name you see which editions have them; otherwise only trading helps.")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(12)));
        List<View> tiles = new ArrayList<View>();
        for (int n : list(g.optJSONArray("missing"))) tiles.add(missing(n));
        Page.grid(a, col, tiles, Page.columns(a, 102), 8);
        Ui.stagger(col, 80, 50);
        p.reveal();
        return p.scroll;
    }

    /** A question of the FAQ: a key with the question and a chevron; a tap folds the answer open. */
    private View question(String q, String answer) {
        LinearLayout box = Ui.col(a);
        Key head = new Key(a, Ui.KEY);
        head.radius(12).depth(3);
        LinearLayout h = Ui.row(a);
        TextView t = Ui.text(a, q, 15, Ui.TEXT, Ui.BLACK);
        h.addView(t, Ui.lp(0, Ui.WRAP, 1));
        final app.pocketguide.ui.kit.GlyphView chev = new app.pocketguide.ui.kit.GlyphView(a, Glyph.NEXT, Ui.DIM);
        h.addView(chev, Ui.margins(Ui.lp(dp(20), dp(20)), dp(10), 0, 0, 0));
        head.addView(h, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER_VERTICAL));
        head.setPadding(dp(14), dp(12), dp(12), dp(12) + dp(3));
        box.addView(head, Ui.lp(Ui.MATCH, Ui.WRAP));
        final LinearLayout body = Ui.col(a);
        body.setPadding(dp(14), dp(8), dp(14), dp(4));
        TextView ans = Ui.body(a, "");
        ans.setText(Ui.prose(a, answer, Ui.darker(color, 0.25f)));   // bullet points in the game's colour
        ans.setLineSpacing(0, 1.25f);
        body.addView(ans, Ui.lp(Ui.MATCH, Ui.WRAP));
        body.setVisibility(View.GONE);
        box.addView(body, Ui.lp(Ui.MATCH, Ui.WRAP));
        head.onTap(new Runnable() { @Override public void run() { Page.fold(body, chev); } });
        return box;
    }

    private static List<Integer> list(JSONArray a) {
        List<Integer> l = new ArrayList<Integer>();
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optInt(i));
        return l;
    }

    /**
     * A Pokémon tile with small chips under its name: the editions that have it, or "trade". Below the name, not on
     * the picture: a corner chip covered the Pokémon.
     */
    private View missing(int n) {
        LinearLayout tile = (LinearLayout) Page.mon(a, n, game, 80, null);
        LinearLayout chips = Ui.col(a);
        chips.setGravity(Gravity.CENTER_HORIZONTAL);
        JSONArray gs = Data.get().games();
        for (int i = 0; i < gs.length(); i++) {
            JSONObject o = gs.optJSONObject(i);
            if (o.optString("id").equals(game) || !Data.get().has(o.optString("id"), n)) continue;
            chips.addView(chip(o.optString("short"), Data.color(o.optString("color"))), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, 0));
        }
        if (chips.getChildCount() == 0) chips.addView(chip(Data.get().event(n) ? "EVENT" : L.t("Tausch", "Trade"), Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, 0));
        tile.addView(chips, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(2), 0, 0));
        return tile;
    }

    private View chip(String s, int c) {
        TextView t = Ui.label(a, s.toUpperCase(java.util.Locale.ROOT), 5, Ui.ink(c));
        t.setPadding(dp(4), dp(3), dp(4), dp(3));
        t.setBackground(Ui.round(c, dp(4)));
        return t;
    }

    private View big(Glyph gl, String label, int c, final Section s) {
        Key k = Key.glyph(a, gl, label, c, true, new Runnable() {
            @Override public void run() {
                if (s == Section.DEX) app.pocketguide.data.Sound.get().sfx("SFX_Turn_On_PC_1");
                a.push(MainActivity.section(game, s), s == Section.DEX ? MainActivity.Anim.REVEAL : MainActivity.Anim.SLIDE);
            }
        });
        k.radius(16).depth(7);
        return k;
    }
}
