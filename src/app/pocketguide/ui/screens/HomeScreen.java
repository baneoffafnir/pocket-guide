package app.pocketguide.ui.screens;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;
import org.json.JSONArray;
import org.json.JSONObject;

/** The start page: only the generations, one tile each, top to bottom. A tile opens the games of its generation. */
public final class HomeScreen extends Screen {
    static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};

    @Override protected String title() { return L.t("Übersicht", "Overview"); }

    @Override protected String music() { return "Music_TitleScreen"; }

    @Override protected View create() {
        Page p = new Page(a, Ui.SHELL);
        LinearLayout col = p.col;
        col.addView(Ui.label(a, "POCKÉTGUIDE", 9, Ui.HI));
        col.addView(Ui.heading(a, L.t("Wo spielt dein Abenteuer?", "Where does your adventure take place?"), 26), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, dp(6)));
        col.addView(Ui.body(a, L.t("Pokédex, Komplettlösung, Karte und Kampf-Helfer für jede Edition.",
            "Pokédex, walkthrough, map and battle helper for every edition.")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(22)));
        col.addView(national(), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(14)));
        JSONArray gens = Data.get().generations;
        java.util.List<View> tiles = new java.util.ArrayList<View>();
        for (int i = 0; i < gens.length(); i++) tiles.add(tile(gens.optJSONObject(i)));
        Page.cards(a, col, tiles, 12);
        Ui.stagger(col, 60, 50);
        p.reveal();
        return p.scroll;
    }

    /** The generations whose games are set in this region, e.g. "GEN I · III · VII" for Kanto (remakes included). */
    static String gens(JSONObject g) {
        StringBuilder b = new StringBuilder("GEN ");
        java.util.TreeSet<Integer> seen = new java.util.TreeSet<Integer>();
        seen.add(g.optInt("gen"));
        JSONArray gs = g.optJSONArray("games");
        for (int i = 0; gs != null && i < gs.length(); i++) seen.add(gs.optJSONObject(i).optInt("gen", g.optInt("gen")));
        String sep = "";
        for (int n : seen) { b.append(sep).append(ROMAN[n]); sep = " · "; }
        return b.toString();
    }

    /** The national Pokédex: every Pokémon of all editions, and where each edition has it. */
    private View national() {
        Key k = new Key(a, Ui.KEY);
        k.radius(18).depth(6);
        k.setPadding(dp(14), dp(12), dp(14), dp(12) + dp(6));
        LinearLayout row = Ui.row(a);
        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(Ui.round(Ui.SHELL, dp(22)));
        badge.addView(new GlyphView(a, Glyph.DEX, Ui.ink(Ui.SHELL)), Ui.flp(dp(24), dp(24), Gravity.CENTER));
        row.addView(badge, Ui.lp(dp(44), dp(44)));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.text(a, L.t("Nationaler Pokédex", "National Pokédex"), 18, Ui.TEXT, Ui.BLACK));
        t.addView(Ui.text(a, L.t("Alle " + Data.get().allNos().length + " Pokémon: wo es sie in welcher Edition gibt",
            "All " + Data.get().allNos().length + " Pokémon: where each edition has them"), 13, Ui.DIM, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(2), 0, 0));
        row.addView(t, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(14), 0, dp(8), 0));
        row.addView(new GlyphView(a, Glyph.NEXT, Ui.FAINT), Ui.lp(dp(18), dp(18)));
        k.addView(row, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER_VERTICAL));
        k.setContentDescription(L.t("Nationaler Pokédex", "National Pokédex"));
        k.sound(null);
        k.onTap(new Runnable() {
            @Override public void run() {
                Sound.get().sfx("SFX_Start_Menu_1");
                a.push(DexScreen.national(), MainActivity.Anim.REVEAL);
            }
        });
        return k;
    }

    private View tile(final JSONObject g) {
        final int n = g.optInt("gen");
        boolean ready = g.optBoolean("ready");
        int c = Data.color(g.optString("color"));
        if (!ready) c = Ui.mix(c, 0xFF7D8692, 0.45f);
        int ink = Ui.ink(c);
        Key k = new Key(a, c);
        k.radius(18).depth(6);
        k.setPadding(dp(18), dp(14), dp(10), dp(14) + dp(6));
        LinearLayout row = Ui.row(a);
        LinearLayout t = Ui.col(a);
        t.addView(Ui.label(a, gens(g), 7, Ui.alpha(ink, 0.8f)));
        TextView region = Ui.heading(a, L.of(g, "region"), 28);
        region.setTextColor(ink);
        t.addView(region, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        // the editions the app covers stand out (bold, full ink); the others are still to come and stay faint
        android.text.SpannableStringBuilder games = new android.text.SpannableStringBuilder();
        JSONArray gs = g.optJSONArray("games");
        for (int i = 0; i < gs.length(); i++) {
            JSONObject gm = gs.optJSONObject(i);
            if (i > 0) {
                int s0 = games.length();
                games.append(" · ");
                games.setSpan(new android.text.style.ForegroundColorSpan(Ui.alpha(ink, 0.45f)), s0, games.length(), 0);
            }
            int st = games.length();
            games.append(gm.optString(L.lang()));
            boolean built = !gm.optString("id").isEmpty();
            games.setSpan(new android.text.style.ForegroundColorSpan(built ? ink : Ui.alpha(ink, 0.5f)), st, games.length(), 0);
            if (built) games.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), st, games.length(), 0);
        }
        TextView names = Ui.text(a, games, 13, Ui.alpha(ink, 0.85f), Ui.MEDIUM);
        names.setLineSpacing(0, 1.2f);
        t.addView(names);
        if (!ready) {
            TextView soon = Ui.label(a, L.t("BALD", "SOON"), 6, Ui.INK);
            soon.setPadding(dp(8), dp(5), dp(8), dp(5));
            soon.setBackground(Ui.round(Ui.GOLD, dp(5)));
            t.addView(soon, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, 0));
        }
        row.addView(t, Ui.lp(0, Ui.WRAP, 1));
        ImageView m = new ImageView(a);
        m.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(m, g.optInt("mascot"), Sprites.Kind.ART);
        if (!ready) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.15f);
            m.setColorFilter(new ColorMatrixColorFilter(cm));
            m.setImageAlpha(200);
        }
        row.addView(m, Ui.margins(Ui.lp(dp(104), dp(104)), dp(6), 0, 0, 0));
        k.addView(row, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER_VERTICAL));
        k.sound(null);
        k.onTap(new Runnable() {
            @Override public void run() {
                Sound.get().sfx("SFX_Start_Menu_1");
                a.push(new GenScreen(n), MainActivity.Anim.REVEAL);
            }
        });
        return k;
    }
}
