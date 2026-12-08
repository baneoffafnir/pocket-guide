package app.pocketguide.data;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

/** The team planner's team: up to six Pokémon per edition, kept in order (Prefs "team_<game>", "25,6,9"). */
public final class Team {
    public static final int MAX = 6;

    private Team() {}

    public static List<Integer> get(Context c, String game) {
        List<Integer> out = new ArrayList<Integer>();
        for (String s : Prefs.of(c).getString("team_" + game, "").split(",")) {
            try { if (!s.isEmpty() && out.size() < MAX) out.add(Integer.parseInt(s)); } catch (NumberFormatException ignored) {}
        }
        return out;
    }

    public static void set(Context c, String game, List<Integer> team) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < team.size() && i < MAX; i++) sb.append(i == 0 ? "" : ",").append(team.get(i));
        Prefs.of(c).edit().putString("team_" + game, sb.toString()).apply();
    }

    public static boolean has(Context c, String game, int no) { return get(c, game).contains(no); }

    /** Adds a Pokémon at the end; false when the team is full or has it already. */
    public static boolean add(Context c, String game, int no) {
        List<Integer> t = get(c, game);
        if (t.size() >= MAX || t.contains(no)) return false;
        t.add(no);
        set(c, game, t);
        return true;
    }

    public static void remove(Context c, String game, int no) {
        List<Integer> t = get(c, game);
        if (t.remove(Integer.valueOf(no))) set(c, game, t);
    }

    /** Puts a Pokémon into slot i (replacing the one there, or at the end when i is past it). */
    public static void put(Context c, String game, int i, int no) {
        List<Integer> t = get(c, game);
        if (t.contains(no)) return;
        if (i < t.size()) t.set(i, no); else if (t.size() < MAX) t.add(no);
        set(c, game, t);
    }
}
