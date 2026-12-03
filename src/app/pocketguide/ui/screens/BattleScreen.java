package app.pocketguide.ui.screens;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.Editable;
import android.text.TextWatcher;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The battle helper: pick the opponent (a Pokémon or one or two types) and see which attacks hit it hard, what its
 * own attacks are strong against, and good counters from this edition. The type chart follows the generation:
 * Gen 1, Gen 2 to 5 (Dark and Steel) or Gen 6 onwards (Fairy). A second tab shows the whole chart.
 */
public final class BattleScreen extends Screen {
    private final String game;
    private int mon;
    private final List<String> picked = new ArrayList<String>();
    private String eraId = "1";
    private boolean chartTab;
    private LinearLayout body, eraRow, typeRow, tabRow;
    private TextView monLabel;
    private ImageView monImg;

    public BattleScreen(String game, int mon) {
        this.game = game;
        this.mon = mon;
    }

    @Override protected String title() { return L.t("Kampf-Helfer", "Battle helper"); }

    @Override protected String music() { return "Music_TrainerBattle"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.BATTLE; }

    private JSONObject era() { return Data.get().era(eraId); }

    @Override protected View create() {
        Page p = new Page(a, 0xFFFF7A1A);
        LinearLayout col = p.col;
        tabRow = Ui.row(a);
        col.addView(tabRow);
        body = Ui.col(a);
        col.addView(body, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(12), 0, 0));
        if (mon > 0) for (int i = 0; i < Data.get().monTypes(mon).length(); i++) picked.add(Data.get().monTypes(mon).optString(i));
        tabs();
        rebuild();
        return p.scroll;
    }

    private void tabs() {
        tabRow.removeAllViews();
        Key helper = Key.glyph(a, Glyph.BATTLE, L.t("Helfer", "Helper"), chartTab ? 0xFF2B3E57 : 0xFFFF7A1A, false, new Runnable() { @Override public void run() { chartTab = false; tabs(); rebuild(); } });
        Key chart = Key.glyph(a, Glyph.TYPES, L.t("Tabelle", "Chart"), chartTab ? 0xFFFF7A1A : 0xFF2B3E57, false, new Runnable() { @Override public void run() { chartTab = true; tabs(); rebuild(); } });
        helper.selected(!chartTab);
        chart.selected(chartTab);
        tabRow.addView(helper, Ui.margins(Ui.lp(0, dp(50), 1), 0, 0, dp(5), 0));
        tabRow.addView(chart, Ui.margins(Ui.lp(0, dp(50), 1), dp(5), 0, 0, 0));
    }

    private void rebuild() {
        body.removeAllViews();
        body.addView(Page.section(a, L.t("Typentabelle der Generation", "Type chart of the generation"), Ui.CYAN));
        eraRow = Ui.row(a);
        JSONArray eras = Data.get().eras();
        for (int i = 0; i < eras.length(); i++) {
            final JSONObject e = eras.optJSONObject(i);
            String label = e.optString("id").equals("1") ? "Gen 1" : e.optString("id").equals("2") ? "Gen 2–5" : "Gen 6+";
            Key k = Key.text(a, label, e.optString("id").equals(eraId) ? Ui.CYAN : 0xFF2B3E57, new Runnable() {
                @Override public void run() {
                    eraId = e.optString("id");
                    List<String> valid = java.util.Arrays.asList(Data.get().typeIds(era()));
                    picked.retainAll(valid);
                    rebuild();
                }
            });
            k.selected(e.optString("id").equals(eraId));
            eraRow.addView(k, Ui.margins(Ui.lp(0, dp(46), 1), i == 0 ? 0 : dp(4), 0, i == eras.length() - 1 ? 0 : dp(4), 0));
        }
        body.addView(eraRow);
        if (chartTab) { chart(); return; }

        body.addView(Page.section(a, L.t("Gegner", "Opponent"), 0xFFFF7A1A));
        LinearLayout who = Ui.row(a);
        who.setBackground(Ui.panel(a, picked.isEmpty() ? 0 : Data.get().typeColor(picked.get(0))));
        who.setPadding(dp(10), dp(8), dp(12), dp(8));
        monImg = new ImageView(a);
        monImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (mon > 0) Sprites.into(monImg, mon, Sprites.Kind.ANIM);
        who.addView(monImg, Ui.lp(dp(72), dp(72)));
        LinearLayout wc = Ui.col(a);
        monLabel = Ui.text(a, mon > 0 ? Data.get().name(mon) : L.t("Typen wählen oder Pokémon suchen", "Pick types or search a Pokémon"), 16, Ui.TEXT, Ui.BLACK);
        wc.addView(monLabel);
        Flow tags = new Flow(a, dp(5));
        for (String t : picked) tags.addView(TypeTag.of(a, t, true));
        wc.addView(tags, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
        who.addView(wc, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(10), 0, 0, 0));
        body.addView(who);

        LinearLayout search = Ui.row(a);
        GradientDrawable sb = Ui.gradient(0xFF9BD7A6, 0xFF7CC08B, GradientDrawable.Orientation.TOP_BOTTOM, dp(8));
        sb.setStroke(dp(2), 0xFF2B3A2F);
        search.setBackground(sb);
        search.setPadding(dp(12), 0, dp(12), 0);
        search.addView(new GlyphView(a, Glyph.SEARCH, 0xFF1D3A26), Ui.lp(dp(18), dp(18)));
        final EditText field = new EditText(a);
        field.setHint(L.t("Pokémon suchen", "Search Pokémon"));
        field.setHintTextColor(0x991D3A26);
        field.setTextColor(0xFF0E2A1A);
        field.setTypeface(Ui.BOLD);
        field.setTextSize(15);
        field.setSingleLine(true);
        field.setBackground(null);
        field.setPadding(dp(10), dp(10), dp(4), dp(10));
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                String q = e.toString().trim().toLowerCase(Locale.ROOT);
                if (q.length() < 3) return;
                Data d = Data.get();
                for (int n = 1; n <= d.count(); n++) {
                    if (d.name(n).toLowerCase(Locale.ROOT).startsWith(q) || d.mon(n).optString("en").toLowerCase(Locale.ROOT).startsWith(q)) {
                        if (n == mon) return;
                        mon = n;
                        picked.clear();
                        for (int i = 0; i < d.monTypes(n).length(); i++) picked.add(d.monTypes(n).optString(i));
                        Sound.get().cry(n);
                        rebuild();
                        return;
                    }
                }
            }
        });
        search.addView(field, Ui.lp(0, Ui.WRAP, 1));
        body.addView(search, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));

        body.addView(Ui.label(a, L.t("ODER TYPEN WÄHLEN (BIS ZU ZWEI)", "OR PICK TYPES (UP TO TWO)"), 6, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(14), 0, dp(8)));
        Flow types = new Flow(a, dp(6));
        for (final String t : Data.get().typeIds(era())) {
            Key k = Key.text(a, Data.get().typeName(t), Data.get().typeColor(t), new Runnable() {
                @Override public void run() {
                    mon = 0;
                    if (picked.contains(t)) picked.remove(t);
                    else { if (picked.size() == 2) picked.remove(0); picked.add(t); }
                    rebuild();
                }
            });
            k.selected(picked.contains(t));
            k.setPadding(dp(11), dp(6), dp(11), dp(11));
            ((TextView) k.getChildAt(0)).setTextSize(12);
            types.addView(k);
        }
        body.addView(types);
        if (picked.isEmpty()) return;
        results();
    }

    private void results() {
        Data d = Data.get();
        JSONObject era = era();
        JSONArray def = new JSONArray(picked);
        body.addView(Page.section(a, L.t("Damit greifst du an", "Attack it with"), Ui.GREEN));
        group(L.t("Vierfach effektiv", "Four times effective"), def, 4, 99, Ui.GREEN);
        group(L.t("Sehr effektiv", "Super effective"), def, 2, 3.9, Ui.GREEN);
        group(L.t("Nicht sehr effektiv", "Not very effective"), def, 0.01, 0.99, 0xFFF06A4D);
        group(L.t("Keine Wirkung", "No effect"), def, -1, 0.001, 0xFF888888);

        body.addView(Page.section(a, L.t("Seine Attacken sind stark gegen", "Its attacks are strong against"), 0xFFF06A4D));
        for (String atk : picked) {
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.TOP);
            r.addView(TypeTag.of(a, atk, true), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, dp(10), 0));
            Flow f = new Flow(a, dp(5));
            for (String t : d.typeIds(era)) if (d.eff(era, atk, t) >= 2) f.addView(TypeTag.of(a, t, true));
            if (f.getChildCount() == 0) f.addView(Ui.text(a, L.t("gegen nichts", "nothing"), 13, Ui.FAINT, Ui.MEDIUM));
            r.addView(f, Ui.lp(0, Ui.WRAP, 1));
            body.addView(r, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(10)));
        }
        Flow res = new Flow(a, dp(5));
        for (String t : d.typeIds(era)) {
            boolean resists = true;
            for (String atk : picked) if (d.eff(era, atk, t) >= 1) resists = false;
            if (resists) res.addView(TypeTag.of(a, t, true));
        }
        if (res.getChildCount() > 0) {
            body.addView(Ui.text(a, L.t("Halten seine Typ-Attacken gut aus:", "Take its type moves well:"), 13, Ui.DIM, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(4), 0, dp(8)));
            body.addView(res);
        }

        if ("1".equals(eraId)) counters(era, def);
        JSONArray notes = era.optJSONObject("notes").optJSONArray(L.lang());
        body.addView(Page.section(a, L.t("Gut zu wissen", "Good to know"), Ui.GOLD));
        for (int i = 0; notes != null && i < notes.length(); i++) body.addView(Ui.body(a, "•  " + notes.optString(i)), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(6)));
        Ui.stagger(body, 0, 25);
    }

    private void group(String title, JSONArray def, double min, double max, int color) {
        Data d = Data.get();
        JSONObject era = era();
        Flow f = new Flow(a, dp(5));
        for (String t : d.typeIds(era)) {
            double e = d.eff(era, t, def);
            if (e >= min && e <= max && !(min < 0 && e != 0)) f.addView(TypeTag.of(a, t, false));
        }
        if (f.getChildCount() == 0) return;
        LinearLayout box = Ui.col(a);
        box.setBackground(Ui.panel(a, color));
        box.setPadding(dp(12), dp(10), dp(12), dp(12));
        box.addView(Ui.label(a, title.toUpperCase(Locale.ROOT), 7, Ui.lighter(color, 0.3f)), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(10)));
        box.addView(f);
        body.addView(box, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, dp(8)));
    }

    /** Pokémon of this edition whose own types hit the opponent hard and who take its type moves well. */
    private void counters(JSONObject era, JSONArray def) {
        final Data d = Data.get();
        List<int[]> scored = new ArrayList<int[]>();
        for (int n = 1; n <= d.count(); n++) {
            if (!d.has(game, n) || n == mon) continue;
            JSONArray mt = d.monTypes(n);
            double off = 0;
            for (int i = 0; i < mt.length(); i++) off = Math.max(off, d.eff(era, mt.optString(i), def));
            double take = 0;
            for (String atk : picked) take = Math.max(take, d.eff(era, atk, mt));
            if (off < 2 || take > 1) continue;
            JSONObject s = d.mon(n).optJSONObject("stats");
            int total = s.optInt("hp") + s.optInt("atk") + s.optInt("def") + s.optInt("spd") + s.optInt("spc");
            scored.add(new int[]{n, (int) (off * 100 + (1 - take) * 60 + total / 4)});
        }
        Collections.sort(scored, new Comparator<int[]>() { @Override public int compare(int[] x, int[] y) { return y[1] - x[1]; } });
        if (scored.isEmpty()) return;
        body.addView(Page.section(a, L.t("Gute Konter in ", "Good counters in ") + d.game(game).optString("short"), 0xFF2A75FF));
        List<Integer> top = new ArrayList<Integer>();
        for (int i = 0; i < Math.min(10, scored.size()); i++) top.add(scored.get(i)[0]);
        body.addView(Page.strip(a, top, game, 78));
        body.addView(Ui.text(a, L.t("Ihre eigenen Typen sind sehr effektiv und sie halten die Typ-Attacken des Gegners gut aus.",
            "Their own types are super effective, and they take the opponent's type moves well."), 12, Ui.FAINT, Ui.REGULAR), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(8), 0, 0));
    }

    // ------------------------------------------------------------------------------------------------- chart

    private void chart() {
        final TextView explain = Ui.body(a, L.t("Tippe auf ein Feld oder einen Typ.", "Tap a field or a type."));
        Chart c = new Chart(a, era(), explain);
        body.addView(Ui.label(a, L.t("ZEILEN GREIFEN AN, SPALTEN VERTEIDIGEN", "ROWS ATTACK, COLUMNS DEFEND"), 6, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(16), 0, dp(10)));
        body.addView(c, Ui.lp(Ui.MATCH, Ui.WRAP));
        explain.setBackground(Ui.panel(a));
        explain.setPadding(dp(12), dp(10), dp(12), dp(10));
        explain.setTextColor(Ui.TEXT);
        body.addView(explain, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(12), 0, 0));
        LinearLayout legend = Ui.row(a);
        legend.addView(key(0xFF3DDC84, "×2"));
        legend.addView(key(0xFFF06A4D, "×½"));
        legend.addView(key(0xFF05080C, "×0"));
        body.addView(legend, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        JSONArray notes = era().optJSONObject("notes").optJSONArray(L.lang());
        for (int i = 0; notes != null && i < notes.length(); i++) body.addView(Ui.body(a, "•  " + notes.optString(i)), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, i == 0 ? dp(14) : dp(4), 0, 0));
    }

    private View key(int c, String s) {
        LinearLayout r = Ui.row(a);
        View d = new View(a);
        d.setBackground(Ui.outline(c, 0x44FFFFFF, dp(1), dp(3)));
        r.addView(d, Ui.margins(Ui.lp(dp(16), dp(16)), 0, 0, dp(6), 0));
        r.addView(Ui.label(a, s, 8, Ui.DIM));
        r.setLayoutParams(Ui.lp(0, Ui.WRAP, 1));
        return r;
    }

    /** The whole chart of one era; tap a field or a type to light up its row and column. */
    private final class Chart extends View {
        private final String[] types;
        private final JSONObject era;
        private final TextView explain;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private int selRow = -1, selCol = -1;

        Chart(Context c, JSONObject era, TextView explain) {
            super(c);
            this.era = era;
            this.explain = explain;
            types = Data.get().typeIds(era);
            t.setTypeface(Ui.CONDENSED);
        }

        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws);
            setMeasuredDimension(w, (int) (label() + cell(w) * types.length));
        }

        private float label() { return dp(56); }

        private float cell(float w) { return (w - label()) / types.length; }

        @Override protected void onDraw(Canvas c) {
            float L0 = label(), s = cell(getWidth());
            Data d = Data.get();
            t.setTextSize(Math.min(s * 0.45f, dp(11)));
            for (int j = 0; j < types.length; j++) {
                c.save();
                float x = L0 + j * s + s / 2;
                c.rotate(-60, x, L0 - dp(4));
                t.setColor(j == selCol ? Ui.GOLD : Ui.DIM);
                c.drawText(d.typeName(types[j]), x, L0 - dp(4), t);
                c.restore();
            }
            for (int i = 0; i < types.length; i++) {
                float y = L0 + i * s;
                p.setColor(d.typeColor(types[i]));
                r.set(0, y + 1, L0 - dp(4), y + s - 1);
                c.drawRoundRect(r, dp(3), dp(3), p);
                t.setColor(0xFFFFFFFF);
                c.drawText(d.typeName(types[i]), dp(4), y + s / 2 + t.getTextSize() / 3, t);
                for (int j = 0; j < types.length; j++) {
                    double f = d.eff(era, types[i], types[j]);
                    int col = f >= 2 ? 0xFF3DDC84 : f == 0 ? 0xFF05080C : f < 1 ? 0xFFF06A4D : 0x14FFFFFF;
                    boolean lit = i == selRow || j == selCol;
                    if ((selRow >= 0 || selCol >= 0) && !lit) col = Ui.alpha(col, (col >>> 24) / 255f * 0.35f);
                    p.setColor(col);
                    r.set(L0 + j * s + 1, y + 1, L0 + (j + 1) * s - 1, y + s - 1);
                    c.drawRoundRect(r, dp(2), dp(2), p);
                    if (i == selRow && j == selCol) {
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(dp(2));
                        p.setColor(Ui.GOLD);
                        c.drawRoundRect(r, dp(2), dp(2), p);
                        p.setStyle(Paint.Style.FILL);
                    }
                }
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
            if (e.getAction() != MotionEvent.ACTION_UP) return false;
            float L0 = label(), s = cell(getWidth());
            int j = e.getX() < L0 ? -1 : (int) ((e.getX() - L0) / s), i = e.getY() < L0 ? -1 : (int) ((e.getY() - L0) / s);
            if (i >= types.length || j >= types.length) return true;
            selRow = i;
            selCol = j;
            Sound.get().sfx("SFX_Press_AB_1");
            Data d = Data.get();
            if (i >= 0 && j >= 0) {
                double f = d.eff(era, types[i], types[j]);
                String w = f >= 2 ? L.t("sehr effektiv (×2)", "super effective (×2)") : f == 0 ? L.t("wirkungslos (×0)", "no effect (×0)")
                    : f < 1 ? L.t("nicht sehr effektiv (×½)", "not very effective (×½)") : L.t("normal (×1)", "neutral (×1)");
                explain.setText(d.typeName(types[i]) + " → " + d.typeName(types[j]) + ": " + w);
            } else if (i >= 0) {
                StringBuilder sb = new StringBuilder();
                for (String x : types) if (d.eff(era, types[i], x) >= 2) sb.append(sb.length() > 0 ? ", " : "").append(d.typeName(x));
                explain.setText(d.typeName(types[i]) + L.t(" ist sehr effektiv gegen: ", " is super effective against: ") + (sb.length() > 0 ? sb : "–"));
            } else if (j >= 0) {
                StringBuilder sb = new StringBuilder();
                for (String x : types) if (d.eff(era, x, types[j]) >= 2) sb.append(sb.length() > 0 ? ", " : "").append(d.typeName(x));
                explain.setText(d.typeName(types[j]) + L.t(" ist anfällig für: ", " is weak to: ") + (sb.length() > 0 ? sb : "–"));
            }
            invalidate();
            return true;
        }
    }
}
