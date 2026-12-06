package app.pocketguide.data;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Everything in assets/data: the generations, the type charts of all eras, and the facts of a generation in the
 * current language (built by tools/gen1.py).
 */
public final class Data {
    private static Data instance;

    public final JSONArray generations;
    public final JSONObject gen1, types;
    private final JSONObject[] mons;
    private final Map<Integer, JSONObject> moves = new HashMap<Integer, JSONObject>();
    private final Map<String, JSONObject> typeInfo = new HashMap<String, JSONObject>();
    private final Map<String, Map<String, List<JSONObject>>> wild = new HashMap<String, Map<String, List<JSONObject>>>();

    public static synchronized Data load(Context c) throws IOException, JSONException {
        if (instance == null) instance = new Data(c);
        return instance;
    }

    public static Data get() { return instance; }

    /** Forget the loaded files (after a language switch). */
    public static synchronized void reset() { instance = null; }

    private Data(Context c) throws IOException, JSONException {
        generations = new JSONArray(read(c, "data/generations.json"));
        gen1 = new JSONObject(read(c, "data/gen1." + L.lang() + ".json"));
        types = new JSONObject(read(c, "data/types.json"));
        JSONArray p = gen1.getJSONArray("pokemon");
        mons = new JSONObject[p.length() + 1];
        for (int i = 0; i < p.length(); i++) mons[i + 1] = p.getJSONObject(i);
        JSONArray m = gen1.getJSONArray("moves");
        for (int i = 0; i < m.length(); i++) moves.put(m.getJSONObject(i).getInt("id"), m.getJSONObject(i));
        JSONArray t = types.getJSONArray("types");
        for (int i = 0; i < t.length(); i++) typeInfo.put(t.getJSONObject(i).getString("id"), t.getJSONObject(i));
    }

    static String read(Context c, String path) throws IOException {
        try (InputStream in = c.getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static int color(String hex) { return (int) Long.parseLong(hex.substring(1), 16) | 0xFF000000; }

    // ------------------------------------------------------------------------------------------------- Pokémon

    public int count() { return mons.length - 1; }

    public JSONObject mon(int no) { return no > 0 && no < mons.length ? mons[no] : null; }

    public String name(int no) { JSONObject m = mon(no); return m == null ? "?" : m.optString("name"); }

    public JSONArray monTypes(int no) { return mon(no).optJSONArray("types"); }

    public int primaryColor(int no) { return typeColor(monTypes(no).optString(0)); }

    public JSONObject move(int id) { return moves.get(id); }

    public JSONObject moveByTm(String tm) {
        for (JSONObject m : moves.values()) if (tm.equals(m.optString("tm"))) return m;
        return null;
    }

    /** Learnset of a Pokémon for a game: Yellow has its own where it differs. */
    public JSONArray learn(int no, String game) {
        JSONObject l = mon(no).optJSONObject("learn");
        return "yellow".equals(game) && l.has("y") ? l.optJSONArray("y") : l.optJSONArray("rb");
    }

    public JSONArray tms(int no, String game) {
        JSONObject l = mon(no).optJSONObject("tm");
        return "yellow".equals(game) && l.has("y") ? l.optJSONArray("y") : l.optJSONArray("rb");
    }

    // ------------------------------------------------------------------------------------------------- types

    public String typeName(String id) { JSONObject t = typeInfo.get(id); return t == null ? id : t.optString(L.lang()); }

    public int typeColor(String id) { JSONObject t = typeInfo.get(id); return t == null ? 0xFF888888 : color(t.optString("color")); }

    /** The type chart era of a generation: "1", "2" (Gen 2-5) or "6" (Gen 6+). */
    public JSONObject era(String id) {
        JSONArray e = types.optJSONArray("eras");
        for (int i = 0; i < e.length(); i++) if (e.optJSONObject(i).optString("id").equals(id)) return e.optJSONObject(i);
        return e.optJSONObject(0);
    }

    public JSONArray eras() { return types.optJSONArray("eras"); }

    public String[] typeIds(JSONObject era) {
        JSONArray t = era.optJSONArray("types");
        String[] out = new String[t.length()];
        for (int i = 0; i < out.length; i++) out[i] = t.optString(i);
        return out;
    }

    /** Damage factor of an attack type against a list of defending types, in one era. */
    public double eff(JSONObject era, String atk, JSONArray def) {
        double f = 1;
        JSONObject row = era.optJSONObject("chart").optJSONObject(atk);
        for (int i = 0; i < def.length(); i++) if (row != null && row.has(def.optString(i))) f *= row.optDouble(def.optString(i));
        return f;
    }

    public double eff(JSONObject era, String atk, String... def) {
        JSONArray a = new JSONArray();
        for (String d : def) a.put(d);
        return eff(era, atk, a);
    }

    // ------------------------------------------------------------------------------------------------- games

    public JSONArray games() { return gen1.optJSONObject("games").optJSONArray("games"); }

    public JSONObject game(String id) {
        JSONArray g = games();
        for (int i = 0; i < g.length(); i++) if (g.optJSONObject(i).optString("id").equals(id)) return g.optJSONObject(i);
        return null;
    }

    public int gameColor(String id) { return color(game(id).optString("color")); }

    /** "rb" or "y": which disassembly (maps, trainers) belongs to a game. */
    public static String side(String game) { return "yellow".equals(game) ? "y" : "rb"; }

    public JSONObject trainers(String game) { return gen1.optJSONObject("trainers").optJSONObject(side(game)); }

    public JSONObject maps(String game) { return gen1.optJSONObject("maps").optJSONObject(side(game)); }

    public String mapName(String c) {
        if ("*".equals(c)) return L.t("Überall mit Wasser", "Anywhere with water");
        return gen1.optJSONObject("mapNames").optString(c, c);
    }

    public JSONArray guide() { return gen1.optJSONArray("guide"); }

    /** Chapter indices that show a map, for links from the map to the walkthrough. */
    public int chapterOf(String game, String map) {
        JSONArray g = guide();
        for (int i = 0; i < g.length(); i++) {
            JSONObject ch = g.optJSONObject(i);
            if (!ch.optString("games").contains(side(game))) continue;
            JSONArray ms = ch.optJSONArray("maps");
            for (int j = 0; j < ms.length(); j++) if (ms.optString(j).equals(map)) return i;
        }
        return -1;
    }

    public JSONArray region(String game) { return gen1.optJSONObject("region").optJSONArray(side(game)); }

    public JSONArray gyms() { return gen1.optJSONObject("region").optJSONArray("gyms"); }

    public boolean has(String game, int no) {
        JSONArray h = game(game).optJSONArray("have");
        for (int i = 0; i < h.length(); i++) if (h.optInt(i) == no) return true;
        return false;
    }

    /** Wild Pokémon, fishing, gifts and trades on one map in one game; each entry carries "no". */
    public synchronized List<JSONObject> at(String game, String map) {
        Map<String, List<JSONObject>> idx = wild.get(game);
        if (idx == null) {
            idx = new HashMap<String, List<JSONObject>>();
            for (int n = 1; n <= count(); n++) {
                JSONObject loc = mon(n).optJSONObject("loc");
                JSONArray l = loc == null ? null : loc.optJSONArray(game);
                for (int i = 0; l != null && i < l.length(); i++) {
                    JSONObject e = l.optJSONObject(i);
                    try {
                        JSONObject c = new JSONObject(e.toString());
                        c.put("no", n);
                        List<JSONObject> list = idx.get(e.optString("map"));
                        if (list == null) idx.put(e.optString("map"), list = new ArrayList<JSONObject>());
                        list.add(c);
                    } catch (JSONException ignored) {}
                }
            }
            wild.put(game, idx);
        }
        List<JSONObject> r = idx.get(map);
        return r == null ? new ArrayList<JSONObject>() : r;
    }

    /** How a Pokémon is found ("grass", "super", ...) as a short label. */
    public static String method(String how) {
        switch (how) {
            case "grass": return L.t("Gras / Höhle", "Grass / cave");
            case "water": return L.t("Surfen", "Surfing");
            case "old": return L.t("Angel", "Old Rod");
            case "good": return L.t("Profiangel", "Good Rod");
            case "super": return L.t("Superangel", "Super Rod");
            case "static": return L.t("Begegnung", "Encounter");
            case "gift": return L.t("Geschenk", "Gift");
            case "trade": return L.t("Tausch", "Trade");
            case "prize": return L.t("Spielhalle", "Game Corner");
            default: return how;
        }
    }

    // ------------------------------------------------------------------------------------------------- items

    /** The item categories in the order the item dial lists them. */
    public static final String[] ITEM_CATS = {"ball", "med", "battle", "boost", "evo", "field", "key", "hm", "tm"};

    /** All items of the generation (every one a game hands out), sorted by category. */
    public JSONArray items() { return gen1.optJSONArray("items"); }

    /** The items one game hands out. */
    public List<JSONObject> items(String game) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONArray all = items();
        for (int i = 0; i < all.length(); i++) if (all.optJSONObject(i).optJSONObject("where").has(game)) out.add(all.optJSONObject(i));
        return out;
    }

    public static String itemCat(String cat) {
        switch (cat) {
            case "ball": return L.t("Bälle", "Balls");
            case "med": return L.t("Medizin", "Medicine");
            case "battle": return L.t("Kampf-Items", "Battle items");
            case "boost": return L.t("Stärkung", "Boosters");
            case "evo": return L.t("Entwicklungssteine", "Evolution stones");
            case "field": return L.t("Nützliches", "Useful");
            case "key": return L.t("Basis-Items", "Key items");
            case "hm": return L.t("Versteckmaschinen", "Hidden Machines");
            case "tm": return L.t("Technische Maschinen", "Technical Machines");
            default: return cat;
        }
    }

    /** A category in a few letters, for the filter key: "TM", "VM", "Steine". */
    public static String itemCatShort(String cat) {
        switch (cat) {
            case "tm": return "TM";
            case "hm": return L.t("VM", "HM");
            case "evo": return L.t("Steine", "Stones");
            case "battle": return L.t("Kampf", "Battle");
            case "key": return L.t("Basis", "Key items");
            default: return itemCat(cat);
        }
    }

    /** TMs and HMs in the colour of their move's type, the others in the colour of their category. */
    public int itemColor(JSONObject it) {
        String cat = it.optString("cat");
        if (cat.equals("tm") || cat.equals("hm")) return typeColor(it.optString("type"));
        return catColor(cat);
    }

    /** The colour of an item category (TMs and HMs in the grey-blue of the machines). */
    public static int catColor(String cat) {
        switch (cat) {
            case "tm": case "hm": return 0xFF5A7BB5;
            case "ball": return 0xFFE3350D;
            case "med": return 0xFF3DBE6A;
            case "battle": return 0xFFF08A24;
            case "boost": return 0xFF9B59D0;
            case "evo": return 0xFF2BA3A3;
            case "field": return 0xFFB07A3C;
            default: return 0xFFC9A227;
        }
    }

    /** How an item is obtained ("ball", "mart", ...) as a short label. */
    public static String itemHow(String how) {
        switch (how) {
            case "ball": return L.t("Fundstück", "Found");
            case "hidden": return L.t("Versteckt", "Hidden");
            case "mart": return L.t("Laden", "Shop");
            case "gift": return L.t("Geschenk", "Gift");
            case "prize": return L.t("Spielhalle", "Game Corner");
            case "vending": return L.t("Automat", "Vending machine");
            case "safari": return L.t("Safari-Zone", "Safari Zone");
            default: return how;
        }
    }

    /** One way of getting an item, as a comparable key: "mart:PEWTER_MART". */
    private static String src(JSONObject e) { return e.optString("how") + ":" + e.optString("map"); }

    /**
     * The games (other than game) in which the item is missing or comes from other places; empty if it is the same
     * everywhere. Red and Blue hand out the same items, Yellow moved some of them.
     */
    public List<String> itemDiffers(String game, JSONObject it) {
        List<String> out = new ArrayList<String>();
        JSONObject w = it.optJSONObject("where");
        String mine = srcSet(w.optJSONArray(game));
        JSONArray gs = games();
        for (int i = 0; i < gs.length(); i++) {
            String g = gs.optJSONObject(i).optString("id");
            if (!g.equals(game) && !srcSet(w.optJSONArray(g)).equals(mine)) out.add(g);
        }
        return out;
    }

    private static String srcSet(JSONArray l) {
        java.util.TreeSet<String> s = new java.util.TreeSet<String>();
        for (int i = 0; l != null && i < l.length(); i++) s.add(src(l.optJSONObject(i)));
        return s.toString();
    }

    /** True if this way of getting the item exists only in game (and its twin), not in the games listed in others. */
    public boolean itemOnlyHere(JSONObject it, JSONObject e, List<String> others) {
        JSONObject w = it.optJSONObject("where");
        String k = src(e);
        for (String g : others) {
            JSONArray l = w.optJSONArray(g);
            for (int i = 0; l != null && i < l.length(); i++) if (src(l.optJSONObject(i)).equals(k)) return false;
        }
        return !others.isEmpty();
    }
}
