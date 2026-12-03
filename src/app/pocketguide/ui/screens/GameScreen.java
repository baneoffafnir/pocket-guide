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
        ht.addView(Ui.label(a, "POKÉMON", 8, Ui.GOLD));
        ht.addView(Ui.heading(a, g.optString("short").toUpperCase(java.util.Locale.ROOT), 40), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, dp(4)));
        ht.addView(Ui.body(a, g.optString("tagline")));
        int done = Prefs.chapter(a, game) + 1, total = Data.get().guide().length();
        LinearLayout prog = Ui.row(a);
        FrameLayout track = new FrameLayout(a);
        track.setBackground(Ui.round(0x33000000, dp(4)));
        View fill = new View(a);
        fill.setBackground(Ui.round(Ui.GOLD, dp(4)));
        fill.setPivotX(0);
        fill.setScaleX(0);
        track.addView(fill, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.START));
        fill.animate().scaleX(Math.max(0.02f, done / (float) total)).setStartDelay(Ui.ms(300)).setDuration(Ui.ms(800)).setInterpolator(Ui.DECEL).start();
        prog.addView(track, Ui.lp(0, dp(8), 1));
        prog.addView(Ui.label(a, done + "/" + total, 7, Ui.DIM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(10), 0, 0, 0));
        ht.addView(prog, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
        hero.addView(ht);
        ImageView mascot = new ImageView(a);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(mascot, g.optInt("mascot"), Sprites.Kind.ANIM);
        hero.addView(mascot, Ui.flp(dp(130), dp(130), Gravity.END | Gravity.CENTER_VERTICAL));
        Ui.hover(mascot, 2200);
        col.addView(hero);

        LinearLayout r1 = Ui.row(a), r2 = Ui.row(a);
        r1.addView(big(Glyph.DEX, "Pokédex", 0xFF2A75FF, Section.DEX), Ui.margins(Ui.lp(0, dp(104), 1), 0, 0, dp(5), 0));
        r1.addView(big(Glyph.GUIDE, L.t("Lösung", "Walkthrough"), 0xFFFFCB05, Section.GUIDE), Ui.margins(Ui.lp(0, dp(104), 1), dp(5), 0, 0, 0));
        r2.addView(big(Glyph.MAP, L.t("Karte", "Map"), 0xFF3DDC84, Section.MAP), Ui.margins(Ui.lp(0, dp(104), 1), 0, 0, dp(5), 0));
        r2.addView(big(Glyph.BATTLE, L.t("Kampf", "Battle"), 0xFFFF7A1A, Section.BATTLE), Ui.margins(Ui.lp(0, dp(104), 1), dp(5), 0, 0, 0));
        col.addView(r1, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, dp(10)));
        col.addView(r2);

        JSONArray only = g.optJSONArray("only");
        col.addView(Page.section(a, L.t("Nur in dieser Edition", "Only in this edition"), color));
        if (only.length() == 0) col.addView(Ui.body(a, L.t("Keine Pokémon, die es nirgends sonst gibt.", "No Pokémon you can't find elsewhere.")));
        else col.addView(Page.strip(a, list(only), game, 80));
        col.addView(Page.section(a, L.t("Nur per Tausch", "Trade only"), Ui.FAINT));
        col.addView(Page.strip(a, list(g.optJSONArray("missing")), game, 80));
        JSONArray notes = g.optJSONArray("notes");
        for (int i = 0; notes != null && i < notes.length(); i++) {
            TextView n = Ui.body(a, "•  " + notes.optString(i));
            col.addView(n, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, i == 0 ? dp(18) : dp(6), 0, 0));
        }
        Ui.stagger(col, 80, 50);
        return p.scroll;
    }

    private static List<Integer> list(JSONArray a) {
        List<Integer> l = new ArrayList<Integer>();
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optInt(i));
        return l;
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
