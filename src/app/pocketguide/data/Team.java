package app.pocketguide.data;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

/**
 * The team planner's team: up to six Pokémon per edition, kept in order (Prefs "team_<game>", "25,6,9"), and each
 * member's level ("teamlv_<game>", "25:12,6:14"). A new member starts at the team's highest level, Lv. 5 in an empty team.
 */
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
        int lv = defaultLevel(c, game, t);
        t.add(no);
        set(c, game, t);
        level(c, game, no, lv);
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
        int lv = i < t.size() ? level(c, game, t.get(i)) : defaultLevel(c, game, t);   // a swap keeps the slot's level
        if (i < t.size()) t.set(i, no); else if (t.size() < MAX) t.add(no);
        set(c, game, t);
        level(c, game, no, lv);
    }

    public static final int MIN_LEVEL = 1, MAX_LEVEL = 100;

    /** A member's level; Pokémon without one (teams from before levels) count as the team's default. */
    public static int level(Context c, String game, int no) {
        Integer lv = levels(c, game).get(no);
        return lv != null ? lv : defaultLevel(c, game, get(c, game));
    }

    public static void level(Context c, String game, int no, int lv) {
        java.util.Map<Integer, Integer> m = levels(c, game);
        m.put(no, Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, lv)));
        m.keySet().retainAll(new java.util.HashSet<Integer>(get(c, game)));   // levels of Pokémon no longer in the team go
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<Integer, Integer> e : m.entrySet()) sb.append(sb.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue());
        Prefs.of(c).edit().putString("teamlv_" + game, sb.toString()).apply();
    }

    private static java.util.Map<Integer, Integer> levels(Context c, String game) {
        java.util.Map<Integer, Integer> m = new java.util.LinkedHashMap<Integer, Integer>();
        for (String s : Prefs.of(c).getString("teamlv_" + game, "").split(",")) {
            int k = s.indexOf(':');
            try { if (k > 0) m.put(Integer.parseInt(s.substring(0, k)), Integer.parseInt(s.substring(k + 1))); } catch (NumberFormatException ignored) {}
        }
        return m;
    }

    /** The highest level of the given members that have one, else 5. */
    private static int defaultLevel(Context c, String game, List<Integer> team) {
        java.util.Map<Integer, Integer> m = levels(c, game);
        int best = 0;
        for (int no : team) if (m.containsKey(no)) best = Math.max(best, m.get(no));
        return best > 0 ? best : 5;
    }
}
