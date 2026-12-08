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
import app.pocketguide.data.Progress;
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
    /** Brings the progress on this page up to date when it shows again, e.g. after a chapter was finished. */
    private final java.util.List<Runnable> progress = new java.util.ArrayList<Runnable>();

    @Override protected void shown() { for (Runnable r : progress) r.run(); }
    private JSONObject g;

    public GenScreen(int gen) { this.gen = gen; }

    @Override protected String title() { return "Gen " + HomeScreen.ROMAN[gen] + " · " + L.of(Data.get().generations.optJSONObject(gen - 1), "region"); }

    @Override protected View create() {
        g = Data.get().generations.optJSONObject(gen - 1);
        progress.clear();   // built again after a turn: only the new views follow the progress
        boolean ready = g.optBoolean("ready");
        int color = Data.color(g.optString("color"));
        Page p = new Page(a, color);
        LinearLayout col = p.col;

        LinearLayout hero = Ui.row(a);
        hero.setBackground(Ui.panel(a, color));
        hero.setPadding(dp(16), dp(14), dp(12), dp(14));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.label(a, HomeScreen.gens(g), 8, Ui.HI));
        t.addView(Ui.heading(a, L.of(g, "region"), 34), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        t.addView(Ui.body(a, L.of(g, "blurb")));
        hero.addView(t, Ui.lp(0, Ui.WRAP, 1));
        if (ready) {
            LinearLayout stats = Ui.col(a);
            int chapters = 0;
            for (JSONObject gm : playable()) chapters = Math.max(chapters, Data.get().guide(gm.optString("id")).length());
            java.util.Set<Integer> mons = new java.util.HashSet<Integer>();   // the Pokémon of this region's games
            for (JSONObject gm : playable()) for (int n : Data.get().nos(gm.optString("id"))) mons.add(n);
            stats.addView(stat(mons.size(), "POKÉMON"));
            stats.addView(stat(chapters, L.t("KAPITEL", "CHAPTERS")));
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

        if (ready) {
            col.addView(Page.section(a, L.t("Wähle dein Spiel", "Choose your game"), color));
            List<View> carts = new ArrayList<View>(), gba = new ArrayList<View>();
            for (JSONObject gm : playable()) (Data.gba(gm.optString("id")) ? gba : carts).add(gameCart(gm));
            if (Ui.land(a)) {   // landscape: all cartridges in one row, so they fit the display's height and fill its width
                List<View> all = new ArrayList<View>(carts);
                all.addAll(gba);
                Page.grid(a, col, all, Math.max(5, all.size()), 12);
            } else {
                if (!carts.isEmpty()) Page.grid(a, col, carts, 3, 12);
                if (!gba.isEmpty()) {   // the Game Boy Advance modules in a row of their own
                    if (!carts.isEmpty()) col.addView(new View(a), Ui.lp(1, dp(14)));
                    Page.grid(a, col, gba, 3, 12);
                }
            }
            col.addView(Page.section(a, L.t("Deine Abenteuer", "Your adventures"), color));
            List<View> adv = new ArrayList<View>();
            for (JSONObject gm : playable()) adv.add(adventure(gm));
            Page.cards(a, col, adv, 10);
        }
        // Games set in this region that the app does not cover yet, remakes of later generations included.
        List<View> soon = new ArrayList<View>();
        JSONArray all = g.optJSONArray("games");
        for (int i = 0; i < all.length(); i++) {
            JSONObject gm = all.optJSONObject(i);
            if (!ready || gm.optString("id").isEmpty()) soon.add(teaserCart(gm.optString(L.lang()), gm.optInt("gen", gen), color));
        }
        if (!soon.isEmpty()) {
            col.addView(Page.section(a, L.t("Bald verfügbar", "Coming soon"), color));
            Page.grid(a, col, soon, Ui.land(a) ? 5 : 3, 12);
        }
        Ui.stagger(col, 60, 60);
        p.reveal();
        return p.scroll;
    }

    /** The games of this region the app covers, in the order of generations.json (Red, Blue, Yellow, FireRed, ...). */
    private List<JSONObject> playable() {
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONArray all = g.optJSONArray("games");
        for (int i = 0; i < all.length(); i++) {
            JSONObject gm = Data.get().game(all.optJSONObject(i).optString("id"));
            if (gm != null) out.add(gm);
        }
        return out;
    }

    private View stat(int n, String label) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.END);
        TextView v = Ui.heading(a, "0", 24);
        v.setSingleLine(true);
        v.setGravity(Gravity.END);
        v.setMinWidth((int) Math.ceil(v.getPaint().measureText(String.valueOf(n))) + dp(2));   // room for the final number while it counts up
        Ui.countUp(v, n, 200, "");
        c.addView(v);
        c.addView(Ui.label(a, label, Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, dp(8)));
        return c;
    }

    /** A cartridge with the box art on its label; underneath the name and how far the walkthrough is. */
    private View gameCart(final JSONObject gm) {
        int c = Data.color(gm.optString("color")), dk = Data.color(gm.optString("dark"));
        LinearLayout box = Ui.col(a);
        box.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);   // GB and GBA in one row: the names line up
        Cartridge cart = new Cartridge(a, c, dk);
        boolean gba = Data.gba(gm.optString("id"));
        cart.gba(gba).squareLabel();
        int[] in = gba ? Cartridge.gbaInsets(a) : Cartridge.labelInsets(a);
        cart.setPadding(in[0], in[1], in[2], in[3]);
        FrameLayout label = new FrameLayout(a);
        TextView name = Ui.text(a, gm.optString("short").toUpperCase(java.util.Locale.ROOT), 18, Ui.ink(c), Ui.BLACK);
        label.addView(name, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        ImageView cover = new ImageView(a);
        cover.setScaleType(ImageView.ScaleType.FIT_XY);   // the label is as square as the box art: all of it shows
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
        final TextView count = Ui.label(a, "", Ui.LABEL, Ui.FAINT);
        box.addView(count, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(5), 0, 0));
        Runnable paint = new Runnable() {
            @Override public void run() {
                int total = Data.get().guide(gm.optString("id")).length();
                count.setText(total == 0 ? L.t("LÖSUNG FOLGT", "GUIDE SOON") : (Prefs.chapter(a, gm.optString("id")) + 1) + "/" + total);
            }
        };
        paint.run();
        progress.add(paint);
        return box;
    }

    /** One edition: its mascot (hops and cries when tapped), how far the walkthrough is and the badges. A tap opens it. */
    private View adventure(final JSONObject gm) {
        final int c = Data.color(gm.optString("color"));
        LinearLayout card = Ui.row(a);
        card.setBackground(Ui.panel(a, c));
        card.setPadding(dp(8), dp(8), dp(16), dp(8));
        final Buddy b = new Buddy(a, 84);
        b.show(gm.optInt("mascot"), false);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { b.hop(); } });
        card.addView(b, Ui.lp(dp(112), dp(104)));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.label(a, L.t("POKÉMON ", "POKÉMON ") + gm.optString("short").toUpperCase(java.util.Locale.ROOT), 7, Ui.HI));
        final TextView st = Ui.text(a, "", 15, Ui.TEXT, Ui.BLACK);
        st.setMaxLines(2);
        st.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(st, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(6), 0, dp(8)));
        FrameLayout track = new FrameLayout(a);
        track.setBackground(Ui.round(Ui.alpha(c, 0.18f), dp(4)));
        final View fill = new View(a);
        fill.setBackground(Ui.round(c, dp(4)));
        fill.setPivotX(0);
        fill.setScaleX(0);
        track.addView(fill, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.START));
        t.addView(track, Ui.lp(Ui.MATCH, dp(8)));
        final TextView sum = Ui.label(a, "", Ui.LABEL, Ui.FAINT), dex = Ui.label(a, "", Ui.LABEL, Ui.FAINT);
        for (TextView tv : new TextView[]{sum, dex}) {   // one line each: the text shrinks (to the smallest label size) instead of wrapping
            tv.setMaxLines(1);
            tv.setAutoSizeTextTypeUniformWithConfiguration((int) Ui.TAG, (int) Ui.LABEL, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        t.addView(sum, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(6), 0, 0));
        t.addView(dex, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(4), 0, 0));
        Runnable r = new Runnable() {
            private int shown = -1;

            @Override public void run() {
                String id = gm.optString("id");
                int[] got = Progress.items(a, id, Data.get().items(id));
                dex.setText("POKÉDEX " + Progress.caught(a, id) + "/" + Data.get().count(id) + L.t(" · FUNDE ", " · PICKUPS ") + got[0] + "/" + got[1]);
                JSONArray guide = Data.get().guide(id);
                int total = guide.length(), done = Prefs.chapter(a, id) + 1, badges = 0;
                if (done == shown) return;
                long delay = shown < 0 ? Ui.ms(300) : 0;
                shown = done;
                for (int i = 0; i < done && i < total; i++) if (!guide.optJSONObject(i).optString("badge").isEmpty()) badges++;
                st.setText(done == 0 ? L.t("Noch nicht begonnen", "Not started yet") : done >= total ? L.t("Durchgespielt!", "Finished!")
                    : L.t("Kapitel ", "Chapter ") + Math.min(total, done + 1) + ": " + guide.optJSONObject(Math.min(total - 1, done)).optString("title"));
                fill.animate().scaleX(Math.max(0.02f, done / (float) Math.max(1, total))).setStartDelay(delay).setDuration(Ui.ms(800)).setInterpolator(Ui.DECEL).start();
                int all = Data.gen2(id) ? 16 : 8;   // Gold/Silver/Crystal: Johto's eight and Kanto's eight
                sum.setText((total == 0 ? L.t("LÖSUNG FOLGT", "GUIDE SOON") : done + "/" + total + L.t(" KAPITEL", " CHAPTERS")) + "  ·  " + badges + "/" + all + L.t(" ORDEN", " BADGES"));
            }
        };
        r.run();
        progress.add(r);
        card.addView(t, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(6), 0, 0, 0));
        card.setClickable(true);
        card.setFocusable(true);
        card.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, dp(14))));
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Sound.get().sfx("SFX_Start_Menu_1");
                a.push(new GameScreen(gm.optString("id")), MainActivity.Anim.REVEAL);
            }
        });
        return card;
    }

    private View teaserCart(String name, int gn, int color) {
        LinearLayout box = Ui.col(a);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        Cartridge cart = new Cartridge(a, color, Ui.darker(color, 0.5f));
        cart.active(false).aspect(1.16f);
        TextView t = Ui.text(a, name, 13, 0xFFFFFFFF, Ui.BLACK);
        t.setGravity(Gravity.CENTER);
        cart.addView(t, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
        cart.onTap(new Runnable() { @Override public void run() { a.toast(L.t("Kommt in einer späteren Version.", "Coming in a later version.")); } });
        box.addView(cart, Ui.lp(Ui.MATCH, Ui.WRAP));
        box.addView(Ui.label(a, "GEN " + HomeScreen.ROMAN[gn], Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, 0));
        return box;
    }
}
