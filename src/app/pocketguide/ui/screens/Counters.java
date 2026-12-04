package app.pocketguide.ui.screens;

import android.widget.LinearLayout;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Sheet;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** A sheet for one Pokémon of the Pokédex: which types hit it hard and good counters from this edition (Gen 1 chart). */
final class Counters {
    private Counters() {}

    static void show(MainActivity a, String game, int mon) {
        Data d = Data.get();
        JSONObject era = d.era("1");
        JSONArray def = d.monTypes(mon);
        LinearLayout c = Ui.col(a);
        c.addView(Ui.label(a, L.t("KONTER", "COUNTERS"), 8, Ui.HI));
        c.addView(Ui.heading(a, L.t("Gegen ", "Against ") + d.name(mon), 24), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 8), 0, Ui.dp(a, 12)));
        group(a, c, L.t("Vierfach effektiv", "Four times effective"), era, def, 4, 99, Ui.GREEN);
        group(a, c, L.t("Sehr effektiv", "Super effective"), era, def, 2, 3.9, Ui.GREEN);
        group(a, c, L.t("Nicht sehr effektiv", "Not very effective"), era, def, 0.01, 0.99, 0xFFF06A4D);
        group(a, c, L.t("Keine Wirkung", "No effect"), era, def, -1, 0.001, 0xFF888888);

        List<int[]> scored = new ArrayList<int[]>();
        for (int n = 1; n <= d.count(); n++) {
            if (!d.has(game, n) || n == mon) continue;
            JSONArray mt = d.monTypes(n);
            double off = 0;
            for (int i = 0; i < mt.length(); i++) off = Math.max(off, d.eff(era, mt.optString(i), def));
            double take = 0;
            for (int i = 0; i < def.length(); i++) take = Math.max(take, d.eff(era, def.optString(i), mt));
            if (off < 2 || take > 1) continue;
            JSONObject s = d.mon(n).optJSONObject("stats");
            int total = s.optInt("hp") + s.optInt("atk") + s.optInt("def") + s.optInt("spd") + s.optInt("spc");
            scored.add(new int[]{n, (int) (off * 100 + (1 - take) * 60 + total / 4)});
        }
        Collections.sort(scored, new Comparator<int[]>() { @Override public int compare(int[] x, int[] y) { return y[1] - x[1]; } });
        if (!scored.isEmpty()) {
            c.addView(Page.section(a, L.t("Gute Konter in ", "Good counters in ") + d.game(game).optString("short"), Ui.BLUE));
            List<Integer> top = new ArrayList<Integer>();
            for (int i = 0; i < Math.min(9, scored.size()); i++) top.add(scored.get(i)[0]);
            c.addView(Page.strip(a, top, game, 78));
            c.addView(Ui.text(a, L.t("Ihre Typen sind sehr effektiv und sie halten die Typ-Attacken des Gegners gut aus.",
                "Their types are super effective, and they take the opponent's type moves well."), 12, Ui.FAINT, Ui.REGULAR), Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, Ui.dp(a, 8), 0, 0));
        }
        Sheet.show(a, c);
    }

    private static void group(MainActivity a, LinearLayout into, String title, JSONObject era, JSONArray def, double min, double max, int color) {
        Data d = Data.get();
        Flow f = new Flow(a, Ui.dp(a, 5));
        for (String t : d.typeIds(era)) {
            double e = d.eff(era, t, def);
            if (e >= min && e <= max && !(min < 0 && e != 0)) f.addView(TypeTag.of(a, t, false));
        }
        if (f.getChildCount() == 0) return;
        LinearLayout box = Ui.col(a);
        box.setBackground(Ui.panel(a, color));
        box.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 12));
        box.addView(Ui.label(a, title.toUpperCase(Locale.ROOT), 7, Ui.darker(color, 0.35f)), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, Ui.dp(a, 10)));
        box.addView(f);
        into.addView(box, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, 0, 0, Ui.dp(a, 8)));
    }

}
