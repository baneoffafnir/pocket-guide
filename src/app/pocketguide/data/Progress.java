package app.pocketguide.data;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * What the player has done in each edition, kept apart per game: Pokémon seen and caught, and the items picked up
 * (every item ball, hidden item and gift is ticked on its own). Badges follow the walkthrough (Prefs.chapter).
 */
public final class Progress {
    public static final int NONE = 0, SEEN = 1, CAUGHT = 2;

    private Progress() {}

    private static SharedPreferences p(Context c) { return Prefs.of(c); }

    private static Set<String> set(Context c, String key) { return p(c).getStringSet(key, java.util.Collections.<String>emptySet()); }

    /** Changes a set; SharedPreferences hands out its own copy, which must not be changed in place. */
    private static void put(Context c, String key, String v, boolean in) {
        Set<String> s = new HashSet<String>(set(c, key));
        if (in ? s.add(v) : s.remove(v)) p(c).edit().putStringSet(key, s).apply();
    }

    // ------------------------------------------------------------------------------------------------ Pokémon

    /** NONE, SEEN or CAUGHT. */
    public static int mon(Context c, String game, int no) {
        String n = String.valueOf(no);
        return set(c, "caught_" + game).contains(n) ? CAUGHT : set(c, "seen_" + game).contains(n) ? SEEN : NONE;
    }

    /** The best mark of a Pokémon over all games: CAUGHT in any of them, else SEEN in any, else NONE. */
    public static int best(Context c, int no) {
        int best = NONE;
        for (String g : Data.get().allGames()) best = Math.max(best, mon(c, g, no));
        return best;
    }

    public static void mon(Context c, String game, int no, int state) {
        String n = String.valueOf(no);
        put(c, "seen_" + game, n, state == SEEN);
        put(c, "caught_" + game, n, state == CAUGHT);
    }

    /** Caught Pokémon of this edition. */
    public static int caught(Context c, String game) { return set(c, "caught_" + game).size(); }

    /** Seen Pokémon, the caught ones included (as in the games' Pokédex). */
    public static int seen(Context c, String game) { return caught(c, game) + set(c, "seen_" + game).size(); }

    // ------------------------------------------------------------------------------------------------ items

    /** Places that hand an item out once and can be ticked off: item balls, hidden items, gifts. */
    public static boolean pickup(JSONObject where) {
        String how = where.optString("how");
        return how.equals("ball") || how.equals("hidden") || how.equals("gift");
    }

    private static String key(JSONObject item, JSONObject where) { return item.optString("c") + "|" + where.optString("how") + "|" + where.optString("map"); }

    public static boolean got(Context c, String game, JSONObject item, JSONObject where) { return got(c, game, item, where, 0); }

    public static void got(Context c, String game, JSONObject item, JSONObject where, boolean on) { got(c, game, item, where, 0, on); }

    /** The same item lying twice on one map (two Potions on a route): copy 1, 2 ... is ticked on its own. */
    public static boolean got(Context c, String game, JSONObject item, JSONObject where, int copy) {
        return set(c, "got_" + game).contains(key(item, where) + (copy > 0 ? "#" + copy : ""));
    }

    public static void got(Context c, String game, JSONObject item, JSONObject where, int copy, boolean on) {
        put(c, "got_" + game, key(item, where) + (copy > 0 ? "#" + copy : ""), on);
    }

    /** {picked up, pickups} of one item in this edition. */
    public static int[] item(Context c, String game, JSONObject item) {
        Set<String> got = set(c, "got_" + game);
        JSONArray w = item.optJSONObject("where") == null ? null : item.optJSONObject("where").optJSONArray(game);
        int have = 0, all = 0;
        for (int i = 0; w != null && i < w.length(); i++) {
            if (!pickup(w.optJSONObject(i))) continue;
            all++;
            if (got.contains(key(item, w.optJSONObject(i)))) have++;
        }
        return new int[]{have, all};
    }

    /** {picked up, pickups} of all items in this edition. */
    public static int[] items(Context c, String game, List<JSONObject> items) {
        int have = 0, all = 0;
        for (JSONObject it : items) {
            int[] n = item(c, game, it);
            have += n[0];
            all += n[1];
        }
        return new int[]{have, all};
    }

    /**
     * A map's item ball or hidden item, found by the item's name (in the current language) or TM number among the places of this
     * edition: {item, place}, or null when the item data does not list it.
     */
    public static JSONObject[] find(List<JSONObject> items, String game, String name, String how, String map) {
        for (JSONObject it : items) {
            String tm = it.optString("tm");   // machines are named "TM12 Aquaknarre" (Red/Blue) or just "TM09" (FireRed) on the map
            if (!it.optString("name").equals(name) && !(tm.length() > 0 && (tm.equals(name) || (tm + " " + it.optString("name")).equals(name)))) continue;
            JSONArray w = it.optJSONObject("where") == null ? null : it.optJSONObject("where").optJSONArray(game);
            for (int i = 0; w != null && i < w.length(); i++) {
                JSONObject e = w.optJSONObject(i);
                if (e.optString("how").equals(how) && e.optString("map").equals(map)) return new JSONObject[]{it, e};
            }
        }
        return null;
    }

    /** Forgets everything done in an edition: Pokémon, items and the walkthrough. */
    public static void reset(Context c, String game) {
        p(c).edit().remove("seen_" + game).remove("caught_" + game).remove("got_" + game).remove("chapter_" + game).apply();
    }
}
