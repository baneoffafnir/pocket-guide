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
 * The team planner in the battle helper: six slots for the edition's Pokémon, a short verdict with the team's strengths,
 * how it fares against the edition's gym leaders, Elite Four and Champion, a matrix of how hard each attacking type
 * hits every member, and the types the team's own types hit super effectively. Only real problems are flagged (a type
 * several members are weak to and few resist, a type the whole team hits only weakly); a balanced team is a good team.
 * Type suggestions appear only for free slots or a real weak spot. The type chart is the era picked in the battle helper.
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
        box.addView(Ui.body(a, L.t("Bis zu sechs Pokémon dieser Edition. Darunter siehst du, was dein Team stark macht und wie es gegen die Arenaleiter und die Top Vier dasteht.",
            "Up to six Pokémon of this edition. Below you see what makes your team strong and how it does against the gym leaders and the Elite Four.")), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, dp(12)));
        Page.Tiles slots = new Page.Tiles(a, dp(98), dp(8), 3);
        for (int i = 0; i < Team.MAX; i++) slots.addView(i < team.size() ? member(i, team.get(i)) : empty(i));
        box.addView(slots);
        if (team.isEmpty()) return;
        Analysis an = new Analysis(team);
        summary(team, an);
        bosses(team);
        defence(team, an);
        offence(an);
        suggestions(team, an);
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
        // past the level it evolves at: a small arrow (it may stay, cancelled with B or holding an Everstone)
        TextView lv = Ui.label(a, "LV. " + Team.level(a, game, no) + (evolvesBy(no, Team.level(a, game, no)).isEmpty() ? "" : " ▲"), Ui.TAG, Ui.HI);
        lv.setGravity(Gravity.CENTER);
        c.addView(lv, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(2), 0, 0));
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
        s.addView(Ui.label(a, L.t("LEVEL", "LEVEL"), Ui.LABEL, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(8)));
        final LinearLayout evo = Ui.col(a);
        s.addView(levelRow(no, new Runnable() { @Override public void run() { evolution(evo, slot, no); } }), Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, 0, 0, dp(14)));
        s.addView(evo, Ui.lp(Ui.MATCH, Ui.WRAP));
        evolution(evo, slot, no);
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

    /**
     * The level evolutions a member is past at this level (Kakuna from Lv. 10): the ones whose target the edition knows.
     * Stones, trades and friendship have no level and never show.
     */
    private List<JSONObject> evolvesBy(int no, int lv) {
        Data d = Data.get();
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONObject m = d.mon(no);
        JSONArray ev = m == null ? null : m.optJSONArray("evo");
        for (int i = 0; ev != null && i < ev.length(); i++) {
            JSONObject e = ev.optJSONObject(i);
            if ("level".equals(e.optString("how")) && e.optInt("lv") > 0 && lv >= e.optInt("lv") && d.mon(e.optInt("to")) != null) out.add(e);
        }
        return out;
    }

    /**
     * Under the level in a member's sheet: past its evolution level, a note that it would have evolved (and how to stop
     * that in the game) and a key per evolution that puts the evolved Pokémon in its slot at the same level.
     */
    private void evolution(LinearLayout box, final int slot, final int no) {
        box.removeAllViews();
        Data d = Data.get();
        List<JSONObject> evs = evolvesBy(no, Team.level(a, game, no));
        if (evs.isEmpty()) return;
        StringBuilder t = new StringBuilder(d.name(no)).append(L.t(" entwickelt sich ab Lv. ", " evolves from Lv. ")).append(evs.get(0).optInt("lv"));
        for (int i = 0; i < evs.size(); i++) {
            JSONObject e = evs.get(i);
            t.append(i == 0 ? L.t(" zu ", " into ") : L.t(", zu ", ", into ")).append(d.name(e.optInt("to")));
            String c = e.optString("cond");
            if (!c.isEmpty()) t.append(" (").append(c.contains(">") ? L.t("Angriff höher als Verteidigung", "Attack higher than Defense")
                : c.contains("<") ? L.t("Angriff niedriger als Verteidigung", "Attack lower than Defense") : L.t("beide gleich", "both equal")).append(')');
        }
        t.append(". ").append(d.gen(game) >= 2
            ? L.t("Bleibt es so, hast du die Entwicklung mit B abgebrochen oder es trägt einen Ewigstein.", "If it stays, you cancelled the evolution with B or it holds an Everstone.")
            : L.t("Bleibt es so, hast du die Entwicklung mit B abgebrochen.", "If it stays, you cancelled the evolution with B."));
        TextView tv = Ui.text(a, t.toString(), 14, Ui.DIM, Ui.REGULAR);
        box.addView(tv, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
        for (final JSONObject e : evs) {
            final int to = e.optInt("to");
            Key k = Key.glyph(a, Glyph.NEXT, L.t("Zu ", "Evolve into ") + d.name(to) + L.t(" entwickeln", ""), Ui.GREEN, false, new Runnable() {
                @Override public void run() {
                    if (Team.has(a, game, to)) {   // one of each in the team
                        Sound.get().sfx("SFX_Denied_1");
                        a.toast(Data.get().name(to) + L.t(" ist schon im Team.", " is already in the team."));
                        return;
                    }
                    Sound.get().sfx("SFX_Get_Item1_1");
                    Sound.get().cry(to);
                    Team.put(a, game, slot, to);   // the slot keeps its level
                    close();
                    fill();
                }
            });
            k.sound(null);
            box.addView(k, Ui.margins(Ui.lp(Ui.MATCH, dp(52)), 0, 0, 0, dp(8)));
        }
        View gap = new View(a);
        box.addView(gap, Ui.lp(1, dp(6)));
    }

    /** −5, −1, the level, +1, +5: the planner below updates with every step. */
    private View levelRow(final int no, final Runnable changed) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        final TextView v = Ui.text(a, "Lv. " + Team.level(a, game, no), 22, Ui.TEXT, Ui.BLACK);
        v.setGravity(Gravity.CENTER);
        int[] steps = {-5, -1, 0, 1, 5};
        for (final int st : steps) {
            if (st == 0) { r.addView(v, Ui.lp(0, Ui.WRAP, 1.6f)); continue; }
            Key k = Key.text(a, (st > 0 ? "+" : "−") + Math.abs(st), Ui.KEY, new Runnable() {
                @Override public void run() {
                    Team.level(a, game, no, Team.level(a, game, no) + st);
                    v.setText("Lv. " + Team.level(a, game, no));
                    changed.run();
                    fill();
                }
            });
            k.setContentDescription(L.t("Level ", "Level ") + (st > 0 ? "+" : "−") + Math.abs(st));
            r.addView(k, Ui.margins(Ui.lp(0, dp(52), 1), dp(3), 0, dp(3), 0));
        }
        return r;
    }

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
     * What the analysis finds, computed once per change: per attacking type how many members are weak to it and how
     * many resist it, and which types the team's own types hit super effectively or only weakly.
     */
    private final class Analysis {
        final String[] types;
        final java.util.Map<String, int[]> rows = new java.util.LinkedHashMap<String, int[]>();   // type -> {weak, resist, immune}
        final List<String> danger = new ArrayList<String>(), hit = new ArrayList<String>(), gaps = new ArrayList<String>();
        int resisted, immune;

        Analysis(List<Integer> team) {
            Data d = Data.get();
            types = d.typeIds(era);
            for (String t : types) {
                int[] r = new int[3];
                for (int no : team) {
                    double e = d.eff(era, t, d.monTypes(no));
                    if (e > 1) r[0]++;
                    if (e < 1) r[1]++;
                    if (e == 0) r[2]++;
                }
                rows.put(t, r);
                if (r[1] > 0) resisted++;
                if (r[2] > 0) immune++;
                if (dangerous(r[0], r[1])) danger.add(t);
            }
            java.util.Set<String> own = new java.util.LinkedHashSet<String>();
            for (int no : team) {
                JSONArray t = d.monTypes(no);
                for (int i = 0; i < t.length(); i++) own.add(t.optString(i));
            }
            for (String def : types) {
                double best = 0;
                for (String atk : own) best = Math.max(best, d.eff(era, atk, def));
                if (best > 1) hit.add(def);
                else if (best < 1) gaps.add(def);   // even the best own type does only half: a real gap; neutral is fine
            }
        }

        int problems() { return danger.size() + gaps.size(); }
    }

    /**
     * A real weak spot: three or more members are weak to the type and fewer resist it, or two are weak and none
     * resists. Two weak members with one that holds is normal for a balanced team.
     */
    private static boolean dangerous(int weak, int resist) { return weak >= 3 && weak > resist || weak >= 2 && resist == 0; }

    /** The verdict on top: strong, balanced or with a weak spot, and the team's strengths in numbers. */
    private void summary(List<Integer> team, Analysis an) {
        int n = an.types.length, p = an.problems();
        String verdict;
        int color;
        if (p == 0 && an.hit.size() * 10 >= n * 6) { verdict = L.t("Starkes Team", "Strong team"); color = Ui.GREEN; }
        else if (p == 0) { verdict = L.t("Ausgewogenes Team", "Balanced team"); color = Ui.GREEN; }
        else if (p == 1) { verdict = L.t("Gut, mit einer Schwachstelle", "Good, with one weak spot"); color = Ui.GOLD; }
        else { verdict = L.t("Gut, mit ein paar Schwachstellen", "Good, with a few weak spots"); color = Ui.GOLD; }
        LinearLayout c = Ui.col(a);
        c.setBackground(Ui.panel(a, color));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.addView(Ui.text(a, verdict, 18, Ui.TEXT, Ui.BLACK));
        StringBuilder b = new StringBuilder();
        b.append(L.t("Trifft ", "Hits ")).append(an.hit.size()).append(L.t(" von ", " of ")).append(n).append(L.t(" Typen sehr effektiv", " types super effectively"));
        b.append(" · ").append(L.t("widersteht ", "resists ")).append(an.resisted).append(L.t(" Typen", " types"));
        if (an.immune > 0) b.append(" · ").append(an.immune).append(an.immune == 1 ? L.t(" Immunität", " immunity") : L.t(" Immunitäten", " immunities"));
        int free = Team.MAX - team.size();
        if (free > 0) b.append(" · ").append(free == 1 ? L.t("1 Platz frei", "1 slot free") : free + L.t(" Plätze frei", " slots free"));
        c.addView(Ui.text(a, b.toString(), 13, Ui.DIM, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(4), 0, 0));
        c.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, 0));
        box.addView(c);
    }

    // ------------------------------------------------------------------------------------------------ bosses

    /** Chapter bosses that are not gym leaders, Elite Four or Champion: rivals on the way, Team Rocket. */
    private static final java.util.Set<String> NOT_BOSS = new java.util.HashSet<String>(java.util.Arrays.asList(
        "RIVAL1", "RIVAL2", "RIVAL_EARLY", "RIVAL_LATE", "EXECUTIVEF", "EXECUTIVEM", "TEAM_ROCKET", "BOSS"));

    /**
     * Through the game: the gym leaders, Elite Four and Champion of the edition in the order you meet them, each with
     * a verdict (well set, doable, tough) and the members that fare best. Counts types and the bosses' moves, not levels.
     */
    private void bosses(List<Integer> team) {
        Data d = Data.get();
        JSONArray guide = d.guide(game);
        JSONObject trs = d.trainers(game);
        String side = Data.side(game);
        if (guide == null || trs == null) return;
        // the last fight of a name counts (Giovanni in Red/Blue: the gym); variants in one chapter depend on the starter
        List<String> order = new ArrayList<String>();
        java.util.Map<String, List<JSONObject>> fights = new java.util.HashMap<String, List<JSONObject>>();
        for (int i = 0; i < guide.length(); i++) {
            JSONObject bs = guide.optJSONObject(i).optJSONObject("bosses");
            JSONArray ids = bs == null ? null : bs.optJSONArray(side);
            java.util.Map<String, List<JSONObject>> here = new java.util.LinkedHashMap<String, List<JSONObject>>();
            for (int k = 0; ids != null && k < ids.length(); k++) {
                JSONObject t = trs.optJSONObject(ids.optString(k));
                if (t == null || !t.optBoolean("boss") || NOT_BOSS.contains(t.optString("cls"))) continue;
                List<JSONObject> l = here.get(t.optString("name"));
                if (l == null) here.put(t.optString("name"), l = new ArrayList<JSONObject>());
                l.add(t);
            }
            for (java.util.Map.Entry<String, List<JSONObject>> e : here.entrySet()) {
                order.remove(e.getKey());
                order.add(e.getKey());
                fights.put(e.getKey(), e.getValue());
            }
        }
        if (order.isEmpty()) return;
        List<View> rows = new ArrayList<View>();
        int good = 0;
        for (String name : order) {
            JSONObject t = pick(fights.get(name), team);
            int[] v = new int[1];
            rows.add(boss(name, t, team, v));
            if (v[0] == 2) good++;
        }
        box.addView(Page.section(a, L.t("Durch das Spiel", "Through the game"), Ui.GREEN));
        box.addView(note(L.t("Gut aufgestellt gegen " + good + " von " + order.size() + " Arenaleitern, Top Vier und Champ. Gezählt sind Typen, Level und die Attacken, die bis dahin gelernt werden (ohne TMs). Tippe ein Pokémon an, um sein Level zu ändern.",
            "Well set against " + good + " of " + order.size() + " gym leaders, Elite Four and Champion. This counts types, levels and the moves learned by level (not TMs). Tap a Pokémon to change its level.")));
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.panel(a));
        card.setPadding(dp(14), dp(4), dp(14), dp(4));
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) {
                View line = new View(a);
                line.setBackgroundColor(Ui.LINE);
                card.addView(line, Ui.lp(Ui.MATCH, Math.max(1, dp(1) / 2)));
            }
            card.addView(rows.get(i));
        }
        card.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
        box.addView(card);
    }

    /** Starter lines: Bulbasaur, Charmander, Squirtle, then Chikorita, Cyndaquil, Totodile. */
    private static final int[][] STARTERS = {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}, {152, 153, 154}, {155, 156, 157}, {158, 159, 160}};

    /** Of a boss's variants (the rival champion), the one you meet: the rival takes the starter strong against yours. */
    private static JSONObject pick(List<JSONObject> vs, List<Integer> team) {
        if (vs.size() == 1) return vs.get(0);
        for (int l = 0; l < STARTERS.length; l++) {
            if (!hasAny(team, STARTERS[l])) continue;
            int[] counter = STARTERS[l / 3 * 3 + (l % 3 + 1) % 3];   // grass -> fire, fire -> water, water -> grass
            for (JSONObject v : vs) {
                List<Integer> nos = new ArrayList<Integer>();
                JSONArray tm = v.optJSONArray("team");
                for (int i = 0; tm != null && i < tm.length(); i++) nos.add(tm.optJSONArray(i).optInt(0));
                if (hasAny(nos, counter)) return v;
            }
        }
        return vs.get(0);
    }

    private static boolean hasAny(List<Integer> l, int[] nos) {
        for (int n : nos) if (l.contains(n)) return true;
        return false;
    }

    /**
     * One boss: name, level and size of the team, a verdict and the members that fare best. Per boss Pokémon a member
     * has the edge or not by types and levels ({@link #edge}); it fares well with the edge on at least half of them and
     * the foe's edge on fewer than half, it holds with the foe's edge on fewer than half. {@code verdict[0]}: 2 well
     * set, 1 doable, 0 neither (too early when the team is far below the boss's level, open with free slots, else tough).
     */
    private View boss(String name, JSONObject t, List<Integer> team, int[] verdict) {
        Data d = Data.get();
        JSONArray bt = t.optJSONArray("team");
        int n = bt == null ? 0 : bt.length(), lv = 0;
        List<Integer> strong = new ArrayList<Integer>(), hold = new ArrayList<Integer>();
        for (int i = 0; i < n; i++) lv = Math.max(lv, bt.optJSONArray(i).optInt(1));
        int best = 0;
        for (int no : team) best = Math.max(best, Team.level(a, game, no));
        for (int no : team) {
            JSONArray mine = d.monTypes(no);
            int good = 0, bad = 0, mlv = Team.level(a, game, no);
            java.util.Map<String, Double> moves = moveTypes(no, mlv);
            for (int i = 0; i < n; i++) {
                JSONArray e = bt.optJSONArray(i);
                JSONObject foe = d.mon(e.optInt(0));
                if (foe == null) continue;
                JSONArray ft = foe.optJSONArray("types");
                double off = 0;   // the best of its moves; same-type moves hit 1.5 times as hard
                for (java.util.Map.Entry<String, Double> mv : moves.entrySet()) off = Math.max(off, d.eff(era, mv.getKey(), ft) * mv.getValue() / 1.5);
                double def = 0;
                for (String at : attacks(e, ft)) def = Math.max(def, d.eff(era, at, mine));
                double s = edge(off, def, mlv, e.optInt(1));
                if (s >= 2) good++;
                if (s <= 0.5) bad++;
            }
            if (bad * 2 < n) {
                hold.add(no);
                if (good * 2 >= n) strong.add(no);
            }
        }
        verdict[0] = !strong.isEmpty() ? 2 : !hold.isEmpty() ? 1 : 0;
        // the team is still far below the boss: not a matter of types yet
        boolean early = verdict[0] == 0 && best < lv - 3;
        LinearLayout r = Ui.col(a);
        r.setPadding(0, dp(10), 0, dp(10));
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout tx = Ui.col(a);
        tx.addView(Ui.text(a, name, 15, Ui.TEXT, Ui.BLACK));
        tx.addView(Ui.text(a, "Lv. " + lv + "  ·  " + n + " Pokémon", 12, Ui.DIM, Ui.MEDIUM));
        top.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        // nobody fares well yet: with free slots that is still open, not tough
        boolean open = verdict[0] == 0 && !early && team.size() < Team.MAX;
        int c = verdict[0] == 2 ? Ui.GREEN : verdict[0] == 1 ? Ui.GOLD : open || early ? Ui.KEY : TypeWheel.WEAK;
        TextView chip = Ui.label(a, verdict[0] == 2 ? L.t("GUT AUFGESTELLT", "WELL SET") : verdict[0] == 1 ? L.t("MACHBAR", "DOABLE")
            : early ? L.t("NOCH ZU FRÜH", "TOO EARLY") : open ? L.t("OFFEN", "OPEN") : L.t("SCHWER", "TOUGH"), Ui.TAG, Ui.ink(c));
        chip.setPadding(dp(8), dp(5), dp(8), dp(5));
        chip.setBackground(Ui.round(c, dp(6)));
        top.addView(chip);
        r.addView(top);
        List<Integer> show = verdict[0] == 2 ? strong : hold;
        String helps = either(helpers(bt, team));
        String lead = verdict[0] == 2 ? L.t("Am besten: ", "Best: ") : verdict[0] == 1 ? L.t("Halten gut mit: ", "Hold well: ")
            : early ? L.t("Trainiere bis etwa Lv. " + lv, "Train up to about Lv. " + lv)
                + (helps.isEmpty() ? "." : L.t(", am besten hilft ein Pokémon vom Typ " + helps + ".", "; a Pokémon of type " + helps + " helps most."))
            : helps.isEmpty() ? L.t("Level und Heilitems helfen hier.", "Levels and healing items help here.")
            : open ? L.t("Hier hilft ein Pokémon vom Typ ", "A Pokémon of type ") + helps + L.t(".", " helps here.")
            : L.t("Hier helfen Level, Heilitems und Attacken vom Typ ", "Levels, healing items and moves of type ") + helps + L.t(".", " help here.");
        LinearLayout who = Ui.row(a);
        who.setGravity(Gravity.CENTER_VERTICAL);
        for (int k = 0; k < Math.min(3, show.size()); k++) {
            ImageView i = new ImageView(a);
            i.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Sprites.into(i, show.get(k), Sprites.Kind.THUMB);
            who.addView(i, Ui.margins(Ui.lp(dp(30), dp(30)), 0, 0, dp(2), 0));
        }
        StringBuilder sb = new StringBuilder(lead);
        for (int k = 0; k < show.size(); k++) sb.append(k == 0 ? "" : ", ").append(d.name(show.get(k)));
        TextView wt = Ui.text(a, sb.toString(), 13, Ui.DIM, Ui.MEDIUM);
        who.addView(wt, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(show.isEmpty() ? 0 : 6), 0, 0, 0));
        r.addView(who, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(6), 0, 0));
        return r;
    }

    /**
     * Up to two types that hit most of a boss's Pokémon super effectively, joined with "or" by {@link #either}; types
     * the team already has are left out (they did not help here).
     */
    private List<String> helpers(JSONArray bt, List<Integer> team) {
        final Data d = Data.get();
        java.util.Set<String> own = new java.util.HashSet<String>();
        for (int no : team) {
            JSONArray t = d.monTypes(no);
            for (int i = 0; i < t.length(); i++) own.add(t.optString(i));
        }
        final java.util.Map<String, Integer> score = new java.util.HashMap<String, Integer>();
        List<String> out = new ArrayList<String>();
        for (String t : d.typeIds(era)) {
            if (own.contains(t)) continue;
            int n = 0;
            for (int i = 0; bt != null && i < bt.length(); i++) {
                JSONObject foe = d.mon(bt.optJSONArray(i).optInt(0));
                if (foe != null && d.eff(era, t, foe.optJSONArray("types")) > 1) n++;
            }
            if (n > 0) { score.put(t, n); out.add(t); }
        }
        java.util.Collections.sort(out, new java.util.Comparator<String>() {
            @Override public int compare(String x, String y) { return score.get(y) - score.get(x); }
        });
        return out.subList(0, Math.min(2, out.size()));
    }

    /**
     * The attacking types of the damaging moves a member learns by level up to its level, 1.5 for its own types
     * (same-type bonus), else 1. Moves from TMs are not counted: whether you teach them is up to you.
     */
    private java.util.Map<String, Double> moveTypes(int no, int lv) {
        Data d = Data.get();
        java.util.Map<String, Double> out = new java.util.HashMap<String, Double>();
        String mine = d.monTypes(no).toString();
        JSONArray l = d.learn(no, game);
        for (int i = 0; l != null && i < l.length(); i++) {
            JSONArray e = l.optJSONArray(i);
            if (e == null || e.optInt(0) > lv) continue;
            JSONObject m = d.move(e.optInt(1));
            if (m == null || m.optInt("power") <= 0) continue;
            String t = m.optString("type");
            double w = mine.contains("\"" + t + "\"") ? 1.5 : 1;
            if (!out.containsKey(t) || out.get(t) < w) out.put(t, w);
        }
        return out;
    }

    /**
     * How a member fares against one of a boss's Pokémon: its own types' hit over the hardest hit it takes, scaled by
     * the levels squared (damage and bulk both grow about linearly with the level). 1 is even; 2 or more is an edge
     * (super effective at the same level, or a clear level lead), 0.5 or less is the foe's edge.
     */
    private static double edge(double off, double def, int myLv, int foeLv) {
        double r = foeLv <= 0 ? 1 : (double) myLv / foeLv;
        return Math.max(off, 0.5) / Math.max(def, 0.25) * r * r;
    }

    /** The types a boss's Pokémon attacks with: its damaging moves if the data has them, else its own types. */
    private static List<String> attacks(JSONArray e, JSONArray ownTypes) {
        List<String> out = new ArrayList<String>();
        JSONObject x = e.optJSONObject(2);
        JSONArray mv = x == null ? null : x.optJSONArray("moves");
        for (int i = 0; mv != null && i < mv.length(); i++) {
            JSONObject m = Data.get().move(mv.optInt(i));
            if (m != null && m.optInt("power") > 0 && !out.contains(m.optString("type"))) out.add(m.optString("type"));
        }
        if (out.isEmpty()) for (int i = 0; i < ownTypes.length(); i++) out.add(ownTypes.optString(i));
        return out;
    }

    /**
     * Defence: one row per attacking type, one cell per member with how hard that type hits it (×4, ×2, ½, ¼, 0).
     * Only real weak spots are marked (see {@link #dangerous}).
     */
    private void defence(List<Integer> team, Analysis an) {
        Data d = Data.get();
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
        for (String t : an.types) {
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView tag = TypeTag.of(a, t, true);
            tag.setGravity(Gravity.CENTER);
            tag.setSingleLine(true);
            r.addView(tag, Ui.margins(Ui.lp(dp(TAG_DP - 6), Ui.WRAP), 0, 0, dp(6), 0));
            for (int no : team) r.addView(cell(d.eff(era, t, d.monTypes(no))), Ui.margins(Ui.lp(0, dp(26), 1), dp(2), 0, dp(2), 0));
            for (int k = team.size(); k < Team.MAX; k++) r.addView(new View(a), Ui.lp(0, dp(1), 1));
            if (an.danger.contains(t)) r.setBackground(Ui.round(Ui.alpha(TypeWheel.WEAK, 0.12f), dp(8)));
            r.setPadding(0, dp(3), 0, dp(3));
            card.addView(r);
        }
        box.addView(card);
        if (an.danger.isEmpty()) box.addView(note(L.t("Keine echte Schwachstelle: Gegen jeden Typ halten genug deiner Pokémon stand. Einzelne rote Felder sind normal.",
            "No real weak spot: enough of your Pokémon hold against every type. A few red cells are normal.")));
        else box.addView(note(L.t("Achte auf ", "Watch out for ") + names(an.danger) + L.t(": Mehrere deiner Pokémon sind anfällig, kaum eines widersteht.", ": several of your Pokémon are weak to it, hardly any resists it.")));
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
     * super effectively, and the real gaps, types even the best own type hits only weakly. Neutral is fine.
     */
    private void offence(Analysis an) {
        box.addView(Page.section(a, L.t("Angriff mit den eigenen Typen", "Attacking with their own types"), TypeWheel.STRONG));
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.panel(a));
        card.setPadding(dp(14), dp(12), dp(14), dp(10));
        card.addView(tags(L.t("Sehr effektiv gegen", "Super effective against"), an.hit, TypeWheel.STRONG));
        if (!an.gaps.isEmpty()) card.addView(tags(L.t("Nur schwach gegen", "Only weak against"), an.gaps, Ui.DIM));
        box.addView(card);
        box.addView(note((an.gaps.isEmpty() ? L.t("Alle übrigen Typen trifft dein Team mindestens normal. ", "Your team hits all other types at least normally. ") : "")
            + L.t("Gezählt sind nur die Typen der Pokémon selbst; ihre anderen Attacken decken meist noch mehr ab.",
            "This counts only the Pokémon's own types; their other moves usually cover more.")));
    }

    /**
     * Types that fit: only for free slots or a real weak spot. With weak spots, the types that resist them or hit
     * the gaps; with free slots and none, the types that add most super effective hits.
     */
    private void suggestions(List<Integer> team, Analysis an) {
        boolean free = team.size() < Team.MAX;
        if (an.problems() == 0 && !free) return;
        List<String> help;
        String title;
        if (an.problems() > 0) {
            help = best(an.types, an.danger, an.gaps);
            title = free ? L.t("Passt gut auf die freien Plätze", "Fits the free slots well") : L.t("Passt gut dazu, falls du tauschen willst", "Fits well, should you want to swap");
        } else {
            List<String> rest = new ArrayList<String>();
            for (String t : an.types) if (!an.hit.contains(t)) rest.add(t);
            help = best(an.types, new ArrayList<String>(), rest);
            title = L.t("Passt gut auf die freien Plätze", "Fits the free slots well");
        }
        if (!help.isEmpty()) box.addView(suggest(title, help));
    }

    /**
     * Up to four types that do the most: resisting the weak spots and hitting the given types super effectively.
     * Types that help with none are left out.
     */
    private List<String> best(String[] types, final List<String> resist, final List<String> hit) {
        final Data d = Data.get();
        final java.util.Map<String, Integer> score = new java.util.HashMap<String, Integer>();
        List<String> out = new ArrayList<String>();
        for (String t : types) {
            int n = 0;
            for (String o : resist) n += d.eff(era, o, t) < 1 ? 1 : 0;
            for (String o : hit) n += d.eff(era, t, o) > 1 ? 1 : 0;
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

    /** "Wasser oder Boden". */
    private static String either(List<String> types) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < types.size(); i++) sb.append(i == 0 ? "" : L.t(" oder ", " or ")).append(Data.get().typeName(types.get(i)));
        return sb.toString();
    }

    private static String names(List<String> types) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < types.size(); i++) sb.append(i == 0 ? "" : ", ").append(Data.get().typeName(types.get(i)));
        return sb.toString();
    }
}
