package app.pocketguide.ui.screens;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Cartridge;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** The overview: generations as cartridges, the games of the chosen one, and how its editions differ. */
public final class HomeScreen extends Screen {
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
    private LinearLayout content, genRow;
    private int gen = 1;
    private String diffGame = "red";
    private LinearLayout diffBox;
    private final List<Key> diffKeys = new ArrayList<Key>();

    @Override protected String title() { return L.t("Übersicht", "Overview"); }

    @Override protected String music() { return "Music_TitleScreen"; }

    @Override protected View create() {
        Page p = new Page(a, Ui.SHELL);
        LinearLayout col = p.col;
        LinearLayout top = Ui.row(a);
        top.addView(Ui.label(a, "POCKÉTGUIDE", 9, Ui.GOLD), Ui.lp(0, Ui.WRAP, 1));
        Key gh = Key.glyph(a, app.pocketguide.ui.kit.Glyph.DOWNLOAD, "GitHub", 0xFF24292F, false, new Runnable() {
            @Override public void run() { app.pocketguide.data.Links.open(a, app.pocketguide.data.Links.LATEST_RELEASE); }
        });
        gh.setPadding(dp(12), dp(6), dp(14), dp(11));
        ((TextView) ((LinearLayout) gh.getChildAt(0)).getChildAt(1)).setTextSize(13);
        top.addView(gh, Ui.lp(Ui.WRAP, dp(44)));
        col.addView(top);
        col.addView(Ui.heading(a, L.t("Wähle deine Generation", "Choose your generation"), 26), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, dp(6)));
        col.addView(Ui.body(a, L.t("Pokédex, Komplettlösung, Karte und Kampf-Helfer für jede Edition.",
            "Pokédex, walkthrough, map and battle helper for every edition.")));

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        genRow = Ui.row(a);
        genRow.setPadding(dp(14), dp(18), dp(14), dp(10));
        hs.addView(genRow);
        col.addView(hs, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), -dp(14), dp(8), -dp(14), 0));
        JSONArray gens = Data.get().generations;
        for (int i = 0; i < gens.length(); i++) genRow.addView(genCart(gens.optJSONObject(i)));

        content = Ui.col(a);
        col.addView(content);
        Ui.stagger(col, 60, 50);
        selectGen(1, false);
        return p.scroll;
    }

    private View genCart(final JSONObject g) {
        final int n = g.optInt("gen");
        int c = Data.color(g.optString("color"));
        Cartridge cart = new Cartridge(a, c, Ui.darker(c, 0.5f));
        cart.active(g.optBoolean("ready"));
        cart.setTag(n);
        LinearLayout l = Ui.col(a);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.addView(Ui.label(a, "GEN " + ROMAN[n], 8, 0xEEFFFFFF));
        ImageView m = new ImageView(a);
        m.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(m, g.optInt("mascot"), n == 1 ? Sprites.Kind.ANIM : Sprites.Kind.ART);
        if (!g.optBoolean("ready")) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.1f);
            m.setColorFilter(new ColorMatrixColorFilter(cm));
            m.setAlpha(0.7f);
        }
        l.addView(m, Ui.margins(Ui.lp(dp(64), dp(64)), 0, dp(6), 0, dp(6)));
        TextView r = Ui.text(a, L.of(g, "region"), 14, 0xFFFFFFFF, Ui.BLACK);
        r.setShadowLayer(dp(2), 0, dp(1), 0x99000000);
        l.addView(r);
        cart.addView(l);
        cart.setLayoutParams(Ui.margins(Ui.lp(dp(118), dp(168)), 0, 0, dp(12), 0));
        cart.onTap(new Runnable() { @Override public void run() { selectGen(n, true); } });
        return cart;
    }

    private void selectGen(int n, boolean animate) {
        gen = n;
        for (int i = 0; i < genRow.getChildCount(); i++) {
            Cartridge c = (Cartridge) genRow.getChildAt(i);
            c.chosen((Integer) c.getTag() == n);
        }
        content.removeAllViews();
        JSONObject g = Data.get().generations.optJSONObject(n - 1);
        if (g.optBoolean("ready")) buildReady(g); else buildTeaser(g);
        if (animate) Ui.stagger(content, 0, 55);
    }

    // ---------------------------------------------------------------------------------------------- Gen 1

    private void buildReady(JSONObject g) {
        int color = Data.color(g.optString("color"));
        LinearLayout hero = Ui.row(a);
        hero.setBackground(Ui.panel(a, color));
        hero.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.label(a, "GEN " + ROMAN[g.optInt("gen")] + "  " + g.optString("years"), 8, Ui.GOLD));
        t.addView(Ui.heading(a, L.of(g, "region"), 36), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        t.addView(Ui.body(a, L.of(g, "blurb")));
        hero.addView(t, Ui.lp(0, Ui.WRAP, 1));
        LinearLayout stats = Ui.col(a);
        stats.addView(stat(Data.get().count(), "POKÉMON"));
        stats.addView(stat(Data.get().guide().length(), L.t("KAPITEL", "CHAPTERS")));
        hero.addView(stats);
        content.addView(hero, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));

        content.addView(Page.section(a, L.t("Spiele", "Games"), Ui.SHELL));
        LinearLayout games = Ui.row(a);
        JSONArray gs = Data.get().games();
        for (int i = 0; i < gs.length(); i++) games.addView(gameCart(gs.optJSONObject(i)), Ui.margins(Ui.lp(0, dp(196), 1), i == 0 ? 0 : dp(5), 0, i == gs.length() - 1 ? 0 : dp(5), 0));
        content.addView(games);

        content.addView(Page.section(a, L.t("Unterschiede der Editionen", "How the editions differ"), Ui.GOLD));
        LinearLayout seg = Ui.row(a);
        diffKeys.clear();
        for (int i = 0; i < gs.length(); i++) {
            final JSONObject gm = gs.optJSONObject(i);
            final Key k = Key.text(a, gm.optString("short"), Data.color(gm.optString("color")), null);
            k.setTag(gm.optString("id"));
            k.onTap(new Runnable() { @Override public void run() { diffGame = gm.optString("id"); paintDiffKeys(); fillDiff(true); } });
            diffKeys.add(k);
            seg.addView(k, Ui.margins(Ui.lp(0, dp(50), 1), i == 0 ? 0 : dp(4), 0, i == gs.length() - 1 ? 0 : dp(4), 0));
        }
        content.addView(seg);
        paintDiffKeys();
        diffBox = Ui.col(a);
        content.addView(diffBox, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(12), 0, 0));
        fillDiff(false);
    }

    private View stat(int n, String label) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.END);
        TextView v = Ui.heading(a, "0", 24);
        Ui.countUp(v, n, 200, "");
        c.addView(v);
        c.addView(Ui.label(a, label, 6, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, dp(8)));
        return c;
    }

    private View gameCart(final JSONObject g) {
        int c = Data.color(g.optString("color")), dk = Data.color(g.optString("dark"));
        Cartridge cart = new Cartridge(a, c, dk);
        LinearLayout l = Ui.col(a);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        int ink = Ui.ink(c);
        l.addView(Ui.label(a, "POKÉMON", 6, Ui.alpha(ink, 0.8f)));
        TextView name = Ui.text(a, g.optString("short").toUpperCase(java.util.Locale.ROOT), 20, ink, Ui.BLACK);
        l.addView(name, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, 0));
        ImageView m = new ImageView(a);
        m.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(m, g.optInt("mascot"), Sprites.Kind.ANIM);
        l.addView(m, Ui.margins(Ui.lp(dp(84), dp(84)), 0, dp(4), 0, 0));
        Ui.hover(m, 1800 + g.optString("id").length() * 250L);
        int done = Prefs.chapter(a, g.optString("id")) + 1;
        if (done > 0) l.addView(Ui.label(a, done + "/" + Data.get().guide().length(), 6, Ui.alpha(ink, 0.8f)));
        cart.addView(l);
        cart.setPadding(dp(8), dp(32), dp(8), dp(18));
        cart.onTap(new Runnable() {
            @Override public void run() {
                app.pocketguide.data.Sound.get().sfx("SFX_Start_Menu_1");
                a.push(new GameScreen(g.optString("id")), MainActivity.Anim.REVEAL);
            }
        });
        return cart;
    }

    private void paintDiffKeys() {
        for (Key k : diffKeys) k.selected(k.getTag().equals(diffGame));
    }

    private void fillDiff(boolean animate) {
        diffBox.removeAllViews();
        Data d = Data.get();
        JSONArray games = d.games();
        JSONObject me = d.game(diffGame);
        int color = Data.color(me.optString("color"));
        for (int i = 0; i < games.length(); i++) {
            JSONObject o = games.optJSONObject(i);
            if (o.optString("id").equals(diffGame)) continue;
            List<Integer> only = new ArrayList<Integer>();
            for (int n = 1; n <= d.count(); n++) if (d.has(diffGame, n) && !d.has(o.optString("id"), n)) only.add(n);
            LinearLayout box = Ui.col(a);
            box.setBackground(Ui.panel(a, color));
            box.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout head = Ui.row(a);
            head.addView(Ui.text(a, L.t("In ", "In ") + me.optString("short") + L.t(", nicht in ", ", not in ") + o.optString("short"), 15, Ui.TEXT, Ui.BLACK), Ui.lp(0, Ui.WRAP, 1));
            head.addView(Ui.label(a, String.valueOf(only.size()), 10, Ui.GOLD));
            box.addView(head);
            if (only.isEmpty()) box.addView(Ui.body(a, L.t("Keine.", "None.")), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, 0));
            else box.addView(Page.strip(a, only, diffGame, 74), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
            diffBox.addView(box, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        }
        JSONArray diffs = d.gen1.optJSONObject("games").optJSONArray("differences");
        for (int i = 0; i < diffs.length(); i++) {
            JSONObject x = diffs.optJSONObject(i);
            if (!x.optJSONArray("games").toString().contains("\"" + diffGame + "\"")) continue;
            LinearLayout card = Ui.col(a);
            card.setBackground(Ui.panel(a));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.addView(Ui.text(a, x.optString("title"), 15, Ui.TEXT, Ui.BLACK));
            card.addView(Ui.body(a, x.optString("text")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(6), 0, 0));
            diffBox.addView(card, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        }
        if (animate) Ui.stagger(diffBox, 0, 45);
    }

    // ---------------------------------------------------------------------------------------------- later gens

    private void buildTeaser(JSONObject g) {
        int color = Data.color(g.optString("color"));
        LinearLayout card = Ui.col(a);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.panel(a, color));
        card.setPadding(dp(18), dp(20), dp(18), dp(22));
        ImageView art = new ImageView(a);
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(art, g.optInt("mascot"), Sprites.Kind.ART);
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0.2f);
        art.setColorFilter(new ColorMatrixColorFilter(cm));
        card.addView(art, Ui.lp(dp(150), dp(150)));
        Ui.hover(art, 2600);
        card.addView(Ui.label(a, "GEN " + ROMAN[g.optInt("gen")] + "  " + g.optString("years"), 8, Ui.GOLD), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(14), 0, 0));
        card.addView(Ui.heading(a, L.of(g, "region"), 34), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(6)));
        TextView b = Ui.body(a, L.of(g, "blurb"));
        b.setGravity(Gravity.CENTER);
        card.addView(b);
        Flow chips = new Flow(a, dp(6));
        JSONArray gs = g.optJSONArray("games");
        for (int i = 0; i < gs.length(); i++) {
            TextView c = Ui.text(a, gs.optJSONObject(i).optString(L.lang()), 13, Ui.TEXT, Ui.BOLD);
            c.setPadding(dp(10), dp(6), dp(10), dp(7));
            c.setBackground(Ui.outline(Ui.alpha(color, 0.25f), Ui.alpha(color, 0.8f), dp(1.5f), dp(6)));
            chips.addView(c);
        }
        card.addView(chips, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(16), 0, 0));
        TextView soon = Ui.label(a, L.t("BALD VERFÜGBAR", "COMING SOON"), 9, Ui.INK);
        soon.setPadding(dp(14), dp(10), dp(14), dp(10));
        soon.setBackground(Ui.round(Ui.GOLD, dp(6)));
        card.addView(soon, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(18), 0, 0));
        content.addView(card, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
    }
}
