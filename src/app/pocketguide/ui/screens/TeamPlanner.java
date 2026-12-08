package app.pocketguide.ui.screens;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.data.Team;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Sheet;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.TypeWheel;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The team planner in the battle helper: six slots for the edition's Pokémon, a matrix of how hard each attacking type
 * hits every member, the types the team's own types hit super effectively, and which types would close the gaps.
 * The type chart is the era picked in the battle helper.
 */
final class TeamPlanner {
    private final MainActivity a;
    private final String game;
    private final JSONObject era;
    private final LinearLayout box;

    TeamPlanner(MainActivity a, String game, JSONObject era) {
        this.a = a;
        this.game = game;
        this.era = era;
        box = Ui.col(a);
    }

    /** The planner's content: built now and again after every change of the team. */
    View view() {
        fill();
        return box;
    }

    private int dp(float v) { return Ui.dp(a, v); }

    private void fill() {
        box.removeAllViews();
        final List<Integer> team = Team.get(a, game);
        box.addView(Ui.body(a, L.t("Bis zu sechs Pokémon dieser Edition. Darunter siehst du, wo dein Team anfällig ist und welche Typen es gut trifft.",
            "Up to six Pokémon of this edition. Below you see where your team is weak and which types it hits hard.")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, dp(12)));
        Page.Tiles slots = new Page.Tiles(a, dp(98), dp(8), 3);
        for (int i = 0; i < Team.MAX; i++) slots.addView(i < team.size() ? member(i, team.get(i)) : empty(i));
        box.addView(slots);
        if (team.isEmpty()) return;
        defence(team);
        offence(team);
    }

    // ------------------------------------------------------------------------------------------------ slots

    private View member(final int slot, final int no) {
        Data d = Data.get();
        final LinearLayout c = tile(d.primaryColor(no));
        final ImageView i = new ImageView(a);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(i, no, Sprites.Kind.THUMB);
        c.addView(i, Ui.lp(dp(68), dp(68)));
        TextView n = Ui.text(a, d.name(no), 13, Ui.TEXT, Ui.BOLD);
        n.setSingleLine(true);
        n.setGravity(Gravity.CENTER);
        c.addView(n, Ui.lp(Ui.MATCH, Ui.WRAP));
        LinearLayout ts = Ui.row(a);
        ts.setGravity(Gravity.CENTER);
        JSONArray t = d.monTypes(no);
        for (int k = 0; k < t.length(); k++) {
            View dot = new View(a);
            dot.setBackground(Ui.round(d.typeColor(t.optString(k)), dp(3)));
            ts.addView(dot, Ui.margins(Ui.lp(dp(22), dp(6)), dp(2), dp(5), dp(2), 0));
        }
        c.addView(ts, Ui.lp(Ui.MATCH, Ui.WRAP));
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sound.get().sfx("SFX_Press_AB_1"); options(slot, no, i); }
        });
        return c;
    }

    private View empty(final int slot) {
        LinearLayout c = tile(0);
        c.setGravity(Gravity.CENTER);
        TextView plus = Ui.text(a, "+", 34, Ui.FAINT, Ui.BLACK);
        plus.setGravity(Gravity.CENTER);
        c.addView(plus, Ui.lp(Ui.MATCH, dp(68)));
        TextView t = Ui.label(a, L.t("FREI", "EMPTY"), Ui.TAG, Ui.FAINT);
        t.setGravity(Gravity.CENTER);
        c.addView(t, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(4), 0, dp(10)));
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sound.get().sfx("SFX_Press_AB_1"); pick(slot); }
        });
        return c;
    }

    /** A slot's card: tinted by the Pokémon's type, plain for a free slot; tappable with a ripple and the focus ring. */
    private LinearLayout tile(int tint) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(4), dp(6), dp(4), dp(8));
        c.setBackground(tint == 0 ? Ui.panel(a) : Ui.panel(a, tint));
        c.setClickable(true);
        c.setFocusable(true);
        c.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, dp(14))));
        return c;
    }

    /** A member's sheet: open its entry, swap it for another, or take it out of the team. */
    private void options(final int slot, final int no, final ImageView pic) {
        LinearLayout s = Ui.col(a);
        s.addView(Ui.heading(a, Data.get().name(no), 24));
        LinearLayout ts = Ui.row(a);
        JSONArray t = Data.get().monTypes(no);
        for (int k = 0; k < t.length(); k++) ts.addView(TypeTag.of(a, t.optString(k), true), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, dp(6), 0));
        s.addView(ts, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(14)));
        s.addView(Key.glyph(a, Glyph.DEX, L.t("Pokédex-Eintrag", "Pokédex entry"), Ui.KEY, false, new Runnable() {
            @Override public void run() { close(); MonScreen.open(a, game, no, pic, null); }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, 0, 0, dp(8)));
        s.addView(Key.glyph(a, Glyph.SEARCH, L.t("Austauschen", "Swap"), Ui.KEY, false, new Runnable() {
            @Override public void run() { close(); pick(slot); }
        }), Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, 0, 0, dp(8)));
        s.addView(Key.glyph(a, Glyph.CLOSE, L.t("Aus dem Team nehmen", "Remove from the team"), Ui.SHELL, false, new Runnable() {
            @Override public void run() { close(); Team.remove(a, game, no); fill(); }
        }), Ui.lp(Ui.MATCH, dp(52)));
        Sheet.show(a, s);
    }

    private void close() { if (a.sheetClose != null) a.sheetClose.run(); }

    /** Picks a Pokémon of this edition for a slot: a search field and the Pokémon as tiles; a tap puts it in. */
    private void pick(final int slot) {
        final Data d = Data.get();
        final List<Integer> team = Team.get(a, game);
        final List<Integer> pool = new ArrayList<Integer>();
        for (int n : d.nos()) if (d.has(game, n) && !team.contains(n)) pool.add(n);
        LinearLayout s = Ui.col(a);
        s.addView(Ui.heading(a, L.t("Wer kommt ins Team?", "Who joins the team?"), 22), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(10)));
        LinearLayout search = Ui.row(a);
        search.setBackground(Ui.field(a));
        search.setPadding(dp(12), 0, dp(12), 0);
        search.addView(new GlyphView(a, Glyph.SEARCH, Ui.FAINT), Ui.lp(dp(20), dp(20)));
        final EditText field = new EditText(a);
        field.setHint(L.t("Name, Nummer oder Typ", "Name, number or type"));
        field.setHintTextColor(Ui.FAINT);
        field.setTextColor(Ui.TEXT);
        field.setTypeface(Ui.BOLD);
        field.setTextSize(16);
        field.setSingleLine(true);
        field.setBackground(null);
        field.setPadding(dp(10), dp(12), dp(4), dp(12));
        search.addView(field, Ui.lp(0, Ui.WRAP, 1));
        s.addView(search, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(12)));
        final Page.Tiles grid = new Page.Tiles(a, dp(92), dp(8), 3);
        final List<View> tiles = new ArrayList<View>();
        for (final int n : pool) {
            LinearLayout c = tile(d.primaryColor(n));
            ImageView i = new ImageView(a);
            i.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Sprites.into(i, n, Sprites.Kind.THUMB);
            c.addView(i, Ui.lp(dp(60), dp(60)));
            TextView nm = Ui.text(a, d.name(n), 12, Ui.TEXT, Ui.BOLD);
            nm.setSingleLine(true);
            nm.setGravity(Gravity.CENTER);
            c.addView(nm, Ui.lp(Ui.MATCH, Ui.WRAP));
            c.setTag(n);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sound.get().sfx("SFX_Get_Item1_1");
                    Sound.get().cry(n);
                    Team.put(a, game, slot, n);
                    close();
                    fill();
                }
            });
            tiles.add(c);
            grid.addView(c);
        }
        s.addView(grid);
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence q, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence q, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                String q = e.toString().trim().toLowerCase(Locale.ROOT);
                grid.removeAllViews();   // Tiles lays out every child, so the misses leave instead of hiding
                for (View t : tiles) if (q.isEmpty() || matches((Integer) t.getTag(), q)) grid.addView(t);
            }
        });
        Sheet.show(a, s);
    }

    private static boolean matches(int no, String q) {
        Data d = Data.get();
        if (d.name(no).toLowerCase(Locale.ROOT).contains(q) || String.valueOf(no).equals(q) || Ui.no(no).equals(q)) return true;
        JSONArray t = d.monTypes(no);
        for (int i = 0; i < t.length(); i++) if (d.typeName(t.optString(i)).toLowerCase(Locale.ROOT).startsWith(q)) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ analysis

    /**
     * Defence: one row per attacking type, one cell per member with how hard that type hits it (×4, ×2, ½, ¼, 0).
     * Rows where two or more members are weak and more are weak than resist are marked as a danger.
     */
    private void defence(List<Integer> team) {
        Data d = Data.get();
        String[] types = d.typeIds(era);
        box.addView(Page.section(a, L.t("Verteidigung: wer trifft dein Team?", "Defence: what hits your team?"), TypeWheel.WEAK));
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.panel(a));
        card.setPadding(dp(10), dp(10), dp(10), dp(8));
        // the members' pictures over their columns
        LinearLayout head = Ui.row(a);
        head.addView(new View(a), Ui.lp(dp(TAG_DP), dp(1)));
        for (int no : team) {
            ImageView i = new ImageView(a);
            i.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Sprites.into(i, no, Sprites.Kind.THUMB);
            head.addView(i, Ui.lp(0, dp(34), 1));
        }
        for (int k = team.size(); k < Team.MAX; k++) head.addView(new View(a), Ui.lp(0, dp(1), 1));
        card.addView(head, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(6)));
        List<String> danger = new ArrayList<String>();
        for (String t : types) {
            int weak = 0, resist = 0;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView tag = TypeTag.of(a, t, true);
            tag.setGravity(Gravity.CENTER);
            tag.setSingleLine(true);
            r.addView(tag, Ui.margins(Ui.lp(dp(TAG_DP - 6), Ui.WRAP), 0, 0, dp(6), 0));
            for (int no : team) {
                double e = d.eff(era, t, d.monTypes(no));
                if (e > 1) weak++;
                if (e < 1) resist++;
                r.addView(cell(e), Ui.margins(Ui.lp(0, dp(26), 1), dp(2), 0, dp(2), 0));
            }
            for (int k = team.size(); k < Team.MAX; k++) r.addView(new View(a), Ui.lp(0, dp(1), 1));
            boolean bad = weak >= 2 && weak > resist;
            if (bad) {
                danger.add(t);
                r.setBackground(Ui.round(Ui.alpha(TypeWheel.WEAK, 0.12f), dp(8)));
            }
            r.setPadding(0, dp(3), 0, dp(3));
            card.addView(r);
        }
        box.addView(card);
        if (danger.isEmpty()) {
            box.addView(note(L.t("Kein Typ trifft mehrere deiner Pokémon hart, ohne dass genug andere ihm widerstehen.",
                "No type hits several of your Pokémon hard without enough others resisting it.")));
            return;
        }
        box.addView(note(L.t("Gefährlich: ", "Danger: ") + names(danger) + L.t(". Mehr deiner Pokémon sind anfällig, als widerstehen.", ". More of your Pokémon are weak to it than resist it.")));
        // the types that resist most of the dangers (best first)
        List<String> help = best(types, danger, false);
        if (!help.isEmpty()) box.addView(suggest(L.t("Hilft dagegen", "Helps against it"), help));
    }

    private static final int TAG_DP = 84;

    /** A matrix cell: ×4 and ×2 red, ½ and ¼ green, 0 grey, neutral empty. */
    private View cell(double e) {
        String s = e == 0 ? "0" : e >= 4 ? "×4" : e > 1 ? "×2" : e <= 0.25 ? "¼" : e < 1 ? "½" : "";
        int c = e == 0 ? TypeWheel.NONE : e > 1 ? TypeWheel.WEAK : e < 1 ? Ui.GREEN : 0;
        TextView t = Ui.text(a, s, 12, c == 0 ? Ui.FAINT : Ui.ink(c), Ui.BLACK);
        t.setGravity(Gravity.CENTER);
        if (c != 0) t.setBackground(Ui.round(e >= 4 || e <= 0.25 && e > 0 ? Ui.darker(c, 0.15f) : c, dp(6)));
        return t;
    }

    /**
     * Offence with the members' own types (moves of their type are stronger): which types at least one of them hits
     * super effectively, and which none does.
     */
    private void offence(List<Integer> team) {
        Data d = Data.get();
        String[] types = d.typeIds(era);
        java.util.Set<String> own = new java.util.LinkedHashSet<String>();
        for (int no : team) {
            JSONArray t = d.monTypes(no);
            for (int i = 0; i < t.length(); i++) own.add(t.optString(i));
        }
        List<String> hit = new ArrayList<String>(), miss = new ArrayList<String>();
        for (String def : types) {
            boolean any = false;
            for (String atk : own) if (d.eff(era, atk, def) > 1) { any = true; break; }
            (any ? hit : miss).add(def);
        }
        box.addView(Page.section(a, L.t("Angriff mit den eigenen Typen", "Attacking with their own types"), TypeWheel.STRONG));
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.panel(a));
        card.setPadding(dp(14), dp(12), dp(14), dp(10));
        card.addView(tags(L.t("Sehr effektiv gegen", "Super effective against"), hit, TypeWheel.STRONG));
        if (!miss.isEmpty()) card.addView(tags(L.t("Kein Treffer sehr effektiv gegen", "Nothing super effective against"), miss, Ui.DIM));
        box.addView(card);
        box.addView(note(L.t("Gezählt sind die Typen der Pokémon selbst: Attacken ihres Typs sind stärker. Andere Attacken können mehr abdecken.",
            "This counts the Pokémon's own types: moves of their type are stronger. Other moves can cover more.")));
        if (miss.isEmpty()) return;
        List<String> help = best(types, miss, true);
        if (!help.isEmpty()) box.addView(suggest(L.t("Trifft die Lücken", "Covers the gaps"), help));
    }

    /**
     * Up to four types that do the most against the given ones: resisting them (defence) or hitting them super
     * effectively (offence). Types that help with none are left out.
     */
    private List<String> best(String[] types, final List<String> against, final boolean attack) {
        final Data d = Data.get();
        final java.util.Map<String, Integer> score = new java.util.HashMap<String, Integer>();
        List<String> out = new ArrayList<String>();
        for (String t : types) {
            int n = 0;
            for (String o : against) n += attack ? (d.eff(era, t, o) > 1 ? 1 : 0) : (d.eff(era, o, t) < 1 ? 1 : 0);
            if (n > 0) { score.put(t, n); out.add(t); }
        }
        java.util.Collections.sort(out, new java.util.Comparator<String>() {
            @Override public int compare(String x, String y) { return score.get(y) - score.get(x); }
        });
        return out.subList(0, Math.min(4, out.size()));
    }

    private View tags(String title, List<String> types, int color) {
        LinearLayout r = Ui.col(a);
        r.addView(Ui.text(a, title, 13, color == Ui.DIM ? Ui.DIM : Ui.darker(color, 0.15f), Ui.BOLD), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(6)));
        Flow f = new Flow(a, dp(6));
        for (String t : types) f.addView(TypeTag.of(a, t, true));
        r.addView(f);
        r.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
        return r;
    }

    private View suggest(String title, List<String> types) {
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.panel(a, 0xFFFF7A1A));
        c.setPadding(dp(14), dp(10), dp(14), dp(4));
        c.addView(tags(title, types, 0xFFFF7A1A));
        c.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
        return c;
    }

    private View note(String s) {
        TextView t = Ui.text(a, s, 13, Ui.DIM, Ui.REGULAR);
        t.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), dp(2), dp(8), dp(2), 0));
        return t;
    }

    private static String names(List<String> types) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < types.size(); i++) sb.append(i == 0 ? "" : ", ").append(Data.get().typeName(types.get(i)));
        return sb.toString();
    }
}
