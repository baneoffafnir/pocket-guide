package app.pocketguide.ui.screens;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Outline;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Cartridge;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** One generation: what it is about, and its games as cartridges with their box art. A cartridge opens the game. */
public final class GenScreen extends Screen {
    private final int gen;
    private JSONObject g;

    public GenScreen(int gen) { this.gen = gen; }

    @Override protected String title() { return "Gen " + HomeScreen.ROMAN[gen] + " · " + L.of(Data.get().generations.optJSONObject(gen - 1), "region"); }

    @Override protected View create() {
        g = Data.get().generations.optJSONObject(gen - 1);
        boolean ready = g.optBoolean("ready");
        int color = Data.color(g.optString("color"));
        Page p = new Page(a, color);
        LinearLayout col = p.col;

        LinearLayout hero = Ui.row(a);
        hero.setBackground(Ui.panel(a, color));
        hero.setPadding(dp(16), dp(14), dp(12), dp(14));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.label(a, "GEN " + HomeScreen.ROMAN[gen] + "  " + g.optString("years"), 8, Ui.HI));
        t.addView(Ui.heading(a, L.of(g, "region"), 34), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        t.addView(Ui.body(a, L.of(g, "blurb")));
        hero.addView(t, Ui.lp(0, Ui.WRAP, 1));
        if (ready) {
            LinearLayout stats = Ui.col(a);
            stats.addView(stat(Data.get().count(), "POKÉMON"));
            stats.addView(stat(Data.get().guide().length(), L.t("KAPITEL", "CHAPTERS")));
            hero.addView(stats);
        } else {
            ImageView art = new ImageView(a);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Sprites.into(art, g.optInt("mascot"), Sprites.Kind.ART);
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.2f);
            art.setColorFilter(new ColorMatrixColorFilter(cm));
            hero.addView(art, Ui.lp(dp(96), dp(96)));
        }
        col.addView(hero);

        col.addView(Page.section(a, ready ? L.t("Wähle dein Spiel", "Choose your game") : L.t("Bald verfügbar", "Coming soon"), color));
        List<View> carts = new ArrayList<View>();
        if (ready) {
            JSONArray gs = Data.get().games();
            for (int i = 0; i < gs.length(); i++) carts.add(gameCart(gs.optJSONObject(i)));
        } else {
            JSONArray gs = g.optJSONArray("games");
            for (int i = 0; i < gs.length(); i++) carts.add(teaserCart(gs.optJSONObject(i).optString(L.lang()), color));
        }
        Page.grid(a, col, carts, 3, 12);
        Ui.stagger(col, 60, 60);
        p.reveal();
        return p.scroll;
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

    /** A cartridge with the box art on its label; underneath the name and how far the walkthrough is. */
    private View gameCart(final JSONObject gm) {
        int c = Data.color(gm.optString("color")), dk = Data.color(gm.optString("dark"));
        LinearLayout box = Ui.col(a);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        Cartridge cart = new Cartridge(a, c, dk);
        cart.aspect(1.16f);
        int[] in = Cartridge.labelInsets(a);
        cart.setPadding(in[0], in[1], in[2], in[3]);
        FrameLayout label = new FrameLayout(a);
        TextView name = Ui.text(a, gm.optString("short").toUpperCase(java.util.Locale.ROOT), 18, Ui.ink(c), Ui.BLACK);
        label.addView(name, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        ImageView cover = new ImageView(a);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Sprites.cover(cover, gm.optString("cover"));
        label.addView(cover, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        final int r = dp(6);
        label.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        label.setClipToOutline(true);
        cart.addView(label, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        cart.onTap(new Runnable() {
            @Override public void run() {
                Sound.get().sfx("SFX_Start_Menu_1");
                a.push(new GameScreen(gm.optString("id")), MainActivity.Anim.REVEAL);
            }
        });
        box.addView(cart, Ui.lp(Ui.MATCH, Ui.WRAP));
        TextView n = Ui.text(a, gm.optString("short"), 15, Ui.TEXT, Ui.BLACK);
        box.addView(n, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, 0));
        int done = Prefs.chapter(a, gm.optString("id")) + 1;
        box.addView(Ui.label(a, done + "/" + Data.get().guide().length(), 6, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(5), 0, 0));
        return box;
    }

    private View teaserCart(String name, int color) {
        LinearLayout box = Ui.col(a);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        Cartridge cart = new Cartridge(a, color, Ui.darker(color, 0.5f));
        cart.active(false).aspect(1.16f);
        TextView t = Ui.text(a, name, 13, 0xFFFFFFFF, Ui.BLACK);
        t.setGravity(Gravity.CENTER);
        cart.addView(t, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
        cart.onTap(new Runnable() { @Override public void run() { a.toast(L.t("Kommt in einer späteren Version.", "Coming in a later version.")); } });
        box.addView(cart, Ui.lp(Ui.MATCH, Ui.WRAP));
        return box;
    }
}
