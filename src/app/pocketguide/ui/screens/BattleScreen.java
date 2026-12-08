package app.pocketguide.ui.screens;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.TypeWheel;
import app.pocketguide.ui.kit.Ui;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The battle helper: a mind map of the types. Pick a type and see what it hits hard, what hits it hard and where
 * nothing happens. The chart follows the generation: Gen 1, Gen 2 to 5 (Dark and Steel) or Gen 6 onwards (Fairy).
 * The map takes the room; no notes below it.
 * Counters for a single Pokémon live in its Pokédex entry.
 */
public final class BattleScreen extends Screen {
    private final String game;
    private final int mon;
    private String eraId, teamEraId;   // the Team tab counts with its own chart, the game's by default
    private LinearLayout eraRow, detail;
    private TypeWheel wheel;
    private Buddy buddy;
    private View buddyBox;
    private TextView buddyName;
    private String buddyType;
    /** Team planner instead of the type map (the "Team" key; L1/R1 switch). */
    private boolean team;
    private android.widget.FrameLayout host;
    private Key typesKey, teamKey;

    public BattleScreen(String game, int mon) {
        this.game = game;
        this.mon = mon;
    }

    @Override protected String title() { return team ? "Team" : L.t("Typen", "Types"); }

    @Override protected String music() { return "Music_TrainerBattle"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.BATTLE; }

    private JSONObject era() { return Data.get().era(team ? teamEraId : eraId); }

    @Override protected View create() {
        if (eraId == null) eraId = teamEraId = Data.get().eraId();   // the chart of the game's generation first
        host = new android.widget.FrameLayout(a);
        build();
        return host;
    }

    @Override protected boolean key(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_L1 && team) { mode(false); return true; }
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_R1 && !team) { mode(true); return true; }
        return false;
    }

    /** Switches between the type map and the team planner: the page is built again for the other mode. */
    private void mode(boolean toTeam) {
        if (toTeam == team) return;
        team = toTeam;
        app.pocketguide.data.Sound.get().sfx("SFX_Swap_1");
        a.retitle();
        build();
        Ui.enter(host.getChildAt(0), 0);
    }

    private void build() {
        host.removeAllViews();
        host.addView(team ? teamPage() : typesPage());
    }

    /** Types or Team: two equal keys at the top of both pages, the active one in the battle helper's orange. */
    private View modes() {
        LinearLayout r = Ui.row(a);
        typesKey = Key.glyph(a, app.pocketguide.ui.kit.Glyph.TYPES, L.t("Typen", "Types"), team ? Ui.KEY : 0xFFFF7A1A, false, new Runnable() { @Override public void run() { mode(false); } });
        teamKey = Key.glyph(a, app.pocketguide.ui.kit.Glyph.BALL, "Team", team ? 0xFFFF7A1A : Ui.KEY, false, new Runnable() { @Override public void run() { mode(true); } });
        typesKey.selected(!team);
        teamKey.selected(team);
        typesKey.sound(null);
        teamKey.sound(null);
        r.addView(typesKey, Ui.margins(Ui.lp(0, dp(48), 1), 0, 0, dp(4), 0));
        r.addView(teamKey, Ui.margins(Ui.lp(0, dp(48), 1), dp(4), 0, 0, 0));
        r.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(14)));
        return r;
    }

    /** The team planner: era keys (the chart it counts with) and the planner. */
    private View teamPage() {
        Page p = new Page(a, 0xFFFF7A1A);
        LinearLayout col = p.col;
        col.addView(modes());
        col.addView(Ui.heading(a, L.t("Dein Team", "Your team"), 22));
        col.addView(Ui.label(a, L.t("TYPENTABELLE (GENERATION)", "TYPE CHART (GENERATION)"), Ui.LABEL, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(12), 0, dp(6)));
        eraRow = Ui.row(a);
        col.addView(eraRow, Ui.lp(Ui.MATCH, Ui.WRAP));
        detail = Ui.col(a);
        col.addView(detail);
        eras();
        Ui.stagger(col, 60, 50);
        return p.scroll;
    }

    private View typesPage() {
        Page p = new Page(a, 0xFFFF7A1A);
        LinearLayout col = p.col;
        col.addView(modes());
        col.addView(Ui.heading(a, L.t("Welcher Typ schlägt welchen?", "Which type beats which?"), 22));
        eraRow = Ui.row(a);
        col.addView(eraRow, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(12), 0, 0));
        wheel = new TypeWheel(a).onPick(new TypeWheel.Pick() { @Override public void picked(String t) { fill(true); } });
        boolean land = Ui.land(a);
        if (!land) col.addView(wheel, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), -dp(8), dp(10), -dp(8), dp(4)));
        // landscape: the column beside the wheel is narrow, the legend wraps between its entries (never inside a word)
        LinearLayout legend = land ? new app.pocketguide.ui.kit.Flow(a, dp(8)) : Ui.row(a);
        if (!land) legend.setGravity(android.view.Gravity.CENTER);
        legend.addView(key(TypeWheel.STRONG, L.t("stark gegen", "strong against"), false));
        legend.addView(key(TypeWheel.WEAK, L.t("anfällig für", "weak to"), false));
        legend.addView(key(TypeWheel.NONE, L.t("keine Wirkung", "no effect"), true));
        col.addView(legend, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, land ? dp(14) : 0, 0, 0));
        // a Pokémon of the chosen type from this edition hops in; a tap opens its entry
        LinearLayout bb = Ui.col(a);
        bb.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        buddy = new Buddy(a, 120);
        buddy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (buddy.mon() <= 0) return;
                buddy.hop();
                v.postDelayed(new Runnable() { @Override public void run() { MonScreen.open(a, game, buddy.mon(), buddy.picture(), null); } }, Ui.ms(380));
            }
        });
        bb.addView(buddy, Ui.lp(dp(180), dp(150)));
        buddyName = Ui.label(a, "", 7, Ui.HI);
        bb.addView(buddyName, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, 0));
        buddyBox = bb;
        bb.setVisibility(View.GONE);
        col.addView(bb, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, -dp(32), 0, dp(4)));   // up under the legend: the box keeps room for a hop above
        detail = Ui.col(a);
        col.addView(detail);
        if (mon > 0) wheel.select(Data.get().monTypes(mon).optString(0));
        eras();
        Ui.stagger(col, 60, 50);
        if (!land) return p.scroll;
        // landscape: the wheel fills the display's height on the left, the matchups scroll beside it
        LinearLayout two = new LinearLayout(a);
        two.setBackground(p.scroll.getBackground());
        p.scroll.setBackground(null);
        two.addView(wheel, Ui.margins(Ui.lp(0, Ui.MATCH, 1.1f), dp(4), dp(6), 0, dp(6)));
        two.addView(p.scroll, Ui.lp(0, Ui.MATCH, 1));
        return two;
    }

    private void eras() {
        eraRow.removeAllViews();
        JSONArray eras = Data.get().eras();
        for (int i = 0; i < eras.length(); i++) {
            final JSONObject e = eras.optJSONObject(i);
            String id = e.optString("id");
            String label = id.equals("1") ? "Gen 1" : id.equals("2") ? "Gen 2–5" : "Gen 6+";
            String cur = team ? teamEraId : eraId;
            Key k = Key.text(a, label, id.equals(cur) ? 0xFFFF7A1A : Ui.KEY, new Runnable() {
                @Override public void run() { if (team) teamEraId = e.optString("id"); else eraId = e.optString("id"); eras(); }
            });
            k.selected(id.equals(cur));
            ((TextView) k.getChildAt(0)).setTextSize(14);
            eraRow.addView(k, Ui.margins(Ui.lp(0, dp(44), 1), i == 0 ? 0 : dp(4), 0, i == eras.length() - 1 ? 0 : dp(4), 0));
        }
        if (team) {   // the planner counts with the picked chart
            detail.removeAllViews();
            detail.addView(new TeamPlanner(a, game, era()).view());
            return;
        }
        wheel.era(era());
        fill(false);
    }

    /** Below the map: the chosen type's matchups as rows of type keys; a key picks that type. */
    private void fill(boolean animate) {
        detail.removeAllViews();
        String t = wheel.selected();
        partner(t);
        if (t == null) return;
        Data d = Data.get();
        JSONObject era = era();
        int c = d.typeColor(t);
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.panel(a, c));
        card.setPadding(dp(14), dp(12), dp(14), dp(10));
        card.addView(Ui.label(a, L.t("ANGRIFF", "ATTACKING"), 7, Ui.darker(c, 0.35f)), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(6)));
        row(card, L.t("Sehr effektiv gegen", "Super effective against"), t, true, 2, 99, TypeWheel.STRONG);
        row(card, L.t("Nicht sehr effektiv gegen", "Not very effective against"), t, true, 0.01, 0.99, Ui.FAINT);
        row(card, L.t("Keine Wirkung auf", "No effect on"), t, true, -1, 0.001, TypeWheel.NONE);
        card.addView(Ui.label(a, L.t("VERTEIDIGUNG", "DEFENDING"), 7, Ui.darker(c, 0.35f)), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(10), 0, dp(6)));
        row(card, L.t("Anfällig für", "Weak to"), t, false, 2, 99, TypeWheel.WEAK);
        row(card, L.t("Hält gut aus", "Resists"), t, false, 0.01, 0.99, Ui.FAINT);
        row(card, L.t("Immun gegen", "Immune to"), t, false, -1, 0.001, TypeWheel.NONE);
        detail.addView(card, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        if (animate) Ui.enter(card, 0);
        all(t);
    }

    /** Every Pokémon of the type in this edition as a grid of tiles; a tile opens its entry. */
    private void all(String t) {
        Data d = Data.get();
        java.util.List<Integer> mons = new java.util.ArrayList<Integer>();
        for (int n : d.nos()) {
            JSONArray ts = d.monTypes(n);
            for (int i = 0; i < ts.length(); i++) if (ts.optString(i).equals(t)) { mons.add(n); break; }
        }
        if (mons.isEmpty()) return;
        detail.addView(Page.section(a, L.t("Alle Pokémon vom Typ ", "All Pokémon of type ") + d.typeName(t) + " (" + mons.size() + ")", d.typeColor(t)));
        detail.addView(Page.strip(a, mons, game, 86));
    }

    /** A random Pokémon of type t that this edition has; the box hides for types Gen 1 does not know. */
    private void partner(String t) {
        if (t == null) { buddyBox.setVisibility(View.GONE); buddyType = null; return; }
        if (t.equals(buddyType)) return;
        buddyType = t;
        Data d = Data.get();
        java.util.List<Integer> pool = new java.util.ArrayList<Integer>();
        for (int n : d.nos()) {
            if (!d.has(game, n)) continue;
            JSONArray ts = d.monTypes(n);
            for (int i = 0; i < ts.length(); i++) if (ts.optString(i).equals(t)) pool.add(n);
        }
        if (pool.isEmpty()) { buddyBox.setVisibility(View.GONE); return; }
        int n = pool.get(new java.util.Random().nextInt(pool.size()));
        buddyBox.setVisibility(View.VISIBLE);
        buddyName.setText(L.t("ANKLICKEN FÜR POKÉDEX", "TAP FOR THE POKÉDEX"));
        buddy.show(n, true);
    }

    private void row(LinearLayout into, String title, String t, boolean attacking, double min, double max, int color) {
        Data d = Data.get();
        JSONObject era = era();
        Flow f = new Flow(a, dp(6));
        for (final String o : d.typeIds(era)) {
            double e = attacking ? d.eff(era, t, o) : d.eff(era, o, t);
            if (e < min || e > max || (min < 0 && e != 0)) continue;
            Key k = Key.text(a, d.typeName(o), d.typeColor(o), new Runnable() {
                @Override public void run() { wheel.select(o); fill(true); }
            });
            k.setPadding(dp(11), dp(6), dp(11), dp(11));
            ((TextView) k.getChildAt(0)).setTextSize(12);
            f.addView(k);
        }
        if (f.getChildCount() == 0) return;
        LinearLayout r = Ui.col(a);
        TextView h = Ui.text(a, title, 13, color == Ui.FAINT ? Ui.DIM : Ui.darker(color, 0.15f), Ui.BOLD);
        r.addView(h, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(6)));
        r.addView(f);
        into.addView(r, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
    }

    /** Back from an entry: its "Team" key may have changed the team. */
    @Override protected void shown() { if (team && detail != null) eras(); }

    private View key(int c, String s, boolean dashed) {
        LinearLayout r = Ui.row(a);
        View d = new View(a);
        d.setBackground(Ui.round(dashed ? Ui.alpha(c, 0.6f) : c, dp(2)));
        r.addView(d, Ui.margins(Ui.lp(dp(16), dp(4)), 0, 0, dp(6), 0));
        r.addView(Ui.text(a, s.toUpperCase(Locale.ROOT), 11, Ui.DIM, Ui.BOLD));
        r.setPadding(dp(8), 0, dp(8), 0);
        return r;
    }
}
