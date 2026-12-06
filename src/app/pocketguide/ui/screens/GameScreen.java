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
    private TextView count;
    private int shownDone = -1;

    /** The progress bar follows the walkthrough when the page shows again, e.g. after a chapter was finished. */
    @Override protected void shown() { if (fill != null) progress(0); }

    private void progress(long delay) {
        int done = Prefs.chapter(a, game) + 1, total = Math.max(1, Data.get().guide().length());
        if (done == shownDone) return;
        shownDone = done;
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
        Page p = new Page(a, color);
        LinearLayout col = p.col;

        FrameLayout hero = new FrameLayout(a);
        hero.setBackground(Ui.panel(a, color));
        LinearLayout ht = Ui.col(a);
        ht.setPadding(dp(16), dp(14), dp(130), dp(16));
        ht.addView(Ui.label(a, "POKÉMON", 8, Ui.HI));
        ht.addView(Ui.heading(a, g.optString("short").toUpperCase(java.util.Locale.ROOT), 40), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, dp(4)));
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
        progress(Ui.ms(300));
        ht.addView(prog, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
        hero.addView(ht);
        ImageView mascot = new ImageView(a);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(mascot, g.optInt("mascot"), Sprites.Kind.THUMB);
        hero.addView(mascot, Ui.flp(dp(130), dp(130), Gravity.END | Gravity.CENTER_VERTICAL));
        Ui.hover(mascot, 2200);
        col.addView(hero);

        LinearLayout r1 = Ui.row(a), r2 = Ui.row(a);
        r1.addView(big(Glyph.DEX, "Pokédex/Items", 0xFF2A75FF, Section.DEX), Ui.margins(Ui.lp(0, dp(104), 1), 0, 0, dp(5), 0));
        r1.addView(big(Glyph.GUIDE, L.t("Lösung", "Walkthrough"), 0xFFFFCB05, Section.GUIDE), Ui.margins(Ui.lp(0, dp(104), 1), dp(5), 0, 0, 0));
        r2.addView(big(Glyph.MAP, L.t("Karte", "Map"), 0xFF3DDC84, Section.MAP), Ui.margins(Ui.lp(0, dp(104), 1), 0, 0, dp(5), 0));
        r2.addView(big(Glyph.BATTLE, L.t("Kampf", "Battle"), 0xFFFF7A1A, Section.BATTLE), Ui.margins(Ui.lp(0, dp(104), 1), dp(5), 0, 0, 0));
        col.addView(r1, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, dp(10)));
        col.addView(r2);

        // what this edition lacks, and where those Pokémon are instead
        col.addView(Page.section(a, L.t("Unterschiede", "Differences"), color));
        col.addView(Ui.text(a, L.t("Nicht in ", "Not in ") + g.optString("short"), 15, Ui.TEXT, Ui.BLACK), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(4)));
        col.addView(Ui.body(a, L.t("Diese Pokémon fängst du hier nicht. Die Ecke zeigt, in welchen Editionen es sie gibt; sonst hilft nur Tauschen.",
            "You can't catch these here. The corner shows which editions have them; otherwise only trading helps.")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(12)));
        List<View> tiles = new ArrayList<View>();
        for (int n : list(g.optJSONArray("missing"))) tiles.add(missing(n));
        Page.grid(a, col, tiles, Page.columns(a, 102), 8);
        JSONArray diffs = Data.get().pack(game).optJSONObject("games").optJSONArray("differences");
        for (int i = 0; diffs != null && i < diffs.length(); i++) {
            JSONObject x = diffs.optJSONObject(i);
            if (!x.optJSONArray("games").toString().contains("\"" + game + "\"")) continue;
            LinearLayout card = Ui.col(a);
            card.setBackground(Ui.panel(a));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.addView(Ui.text(a, x.optString("title"), 15, Ui.TEXT, Ui.BLACK));
            card.addView(Ui.body(a, x.optString("text")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(6), 0, 0));
            col.addView(card, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        }
        Ui.stagger(col, 80, 50);
        p.reveal();
        return p.scroll;
    }

    private static List<Integer> list(JSONArray a) {
        List<Integer> l = new ArrayList<Integer>();
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optInt(i));
        return l;
    }

    /** A Pokémon tile with small chips in the corner: the editions that have it, or "trade". */
    private View missing(int n) {
        FrameLayout f = new FrameLayout(a);
        View tile = Page.mon(a, n, game, 80, null);
        f.addView(tile, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));
        LinearLayout chips = Ui.col(a);
        chips.setGravity(Gravity.END);
        JSONArray gs = Data.get().games();
        for (int i = 0; i < gs.length(); i++) {
            JSONObject o = gs.optJSONObject(i);
            if (o.optString("id").equals(game) || !Data.get().has(o.optString("id"), n)) continue;
            chips.addView(chip(o.optString("short"), Data.color(o.optString("color"))), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(3)));
        }
        if (chips.getChildCount() == 0) chips.addView(chip(Data.get().event(n) ? "EVENT" : L.t("Tausch", "Trade"), Ui.FAINT));
        FrameLayout.LayoutParams lp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.END);
        lp.setMargins(0, dp(5), dp(5), 0);
        f.addView(chips, lp);
        return f;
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
