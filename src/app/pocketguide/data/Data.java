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
 * Everything in assets/data: the generations, the type charts of all eras, and one pack per group of games in the
 * current language: gen1 (Red, Blue, Yellow; built by tools/gen1.py), frlg (FireRed, LeafGreen; tools/frlg.py) and gen2
 * (Gold, Silver, Crystal; tools/gen2.py).
 * Both packs have the same shape. The pages of a game read the pack of that game: {@link #use(String)} picks it
 * (MainActivity calls it before a page of a game is built or shown again); methods without a game read that pack.
 */
public final class Data {
    private static Data instance;

    public final JSONArray generations;
    public final JSONObject types;
    private final Map<String, Pack> packs = new java.util.LinkedHashMap<String, Pack>();
    private final Map<String, Pack> byGame = new HashMap<String, Pack>();
    private Pack cur;
    private List<String> allGames;
    private final Map<String, JSONObject> typeInfo = new HashMap<String, JSONObject>();

    /** One data file: its Pokémon by number, its moves by id, and the wild Pokémon per game and map (built lazily). */
    private static final class Pack {
        final String id;
        final JSONObject json;
        final Map<Integer, JSONObject> mons = new java.util.TreeMap<Integer, JSONObject>();
        final int[] nos;
        final Map<Integer, JSONObject> moves = new HashMap<Integer, JSONObject>();
        final Map<String, Map<String, List<JSONObject>>> wild = new HashMap<String, Map<String, List<JSONObject>>>();

        Pack(String id, JSONObject json) throws JSONException {
            this.id = id;
            this.json = json;
            JSONArray p = json.getJSONArray("pokemon");
            nos = new int[p.length()];
            for (int i = 0; i < p.length(); i++) { mons.put(p.getJSONObject(i).getInt("no"), p.getJSONObject(i)); nos[i] = p.getJSONObject(i).getInt("no"); }
            JSONArray m = json.getJSONArray("moves");
            for (int i = 0; i < m.length(); i++) moves.put(m.getJSONObject(i).getInt("id"), m.getJSONObject(i));
        }
    }

    public static synchronized Data load(Context c) throws IOException, JSONException {
        if (instance == null) instance = new Data(c);
        return instance;
    }

    public static Data get() { return instance; }

    /** Forget the loaded files (after a language switch). */
    public static synchronized void reset() { instance = null; }

    private Data(Context c) throws IOException, JSONException {
        generations = new JSONArray(read(c, "data/generations.json"));
        types = new JSONObject(read(c, "data/types.json"));
        for (String id : new String[]{"gen1", "frlg", "gen2"}) {
            Pack p = new Pack(id, new JSONObject(read(c, "data/" + id + "." + L.lang() + ".json")));
            packs.put(id, p);
            JSONArray gs = p.json.optJSONObject("games").optJSONArray("games");
            for (int i = 0; i < gs.length(); i++) byGame.put(gs.getJSONObject(i).getString("id"), p);
        }
        cur = packs.get("gen1");
        JSONArray t = types.getJSONArray("types");
        for (int i = 0; i < t.length(); i++) typeInfo.put(t.getJSONObject(i).getString("id"), t.getJSONObject(i));
    }

    /** Selects the pack of a game for the methods without a game parameter. Unknown games keep the current one. */
    public void use(String game) {
        Pack p = game == null ? null : byGame.get(game);
        if (p != null) cur = p;
    }

    /** The data file of the current pack (gen1 or frlg). */
    public JSONObject pack() { return cur.json; }

    /** The data file a game belongs to. */
    public JSONObject pack(String game) { Pack p = byGame.get(game); return p == null ? cur.json : p.json; }

    /** The generation of the current pack: 1 (Red, Blue, Yellow) or 3 (FireRed, LeafGreen). */
    public int gen() { return cur.json.optInt("gen", 1); }

    /** The generation of a game's pack. */
    public int gen(String game) { return pack(game).optInt("gen", 1); }

    /** The type chart era of the current pack ("1", or "2" for Gen 2 to 5). */
    public String eraId() { return gen() >= 2 ? "2" : "1"; }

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

    /** How many Pokémon the current pack has. */
    public int count() { return cur.nos.length; }

    /** How many Pokémon a game's Pokédex holds (its pack's, whichever pack is in use). */
    public int count(String game) { Pack p = byGame.get(game); return (p == null ? cur : p).nos.length; }

    /** The national numbers of the current pack's Pokémon, in order (FireRed/LeafGreen skips Hoenn). */
    public int[] nos() { return cur.nos; }

    public JSONObject mon(int no) { return cur.mons.get(no); }

    /** The national numbers of a game's pack. */
    public int[] nos(String game) { Pack p = byGame.get(game); return (p == null ? cur : p).nos; }

    /** Every Pokémon number of all packs, in order: for downloading all pictures. */
    public int[] allNos() {
        java.util.TreeSet<Integer> s = new java.util.TreeSet<Integer>();
        for (Pack p : packs.values()) for (int n : p.nos) s.add(n);
        int[] out = new int[s.size()];
        int i = 0;
        for (int n : s) out[i++] = n;
        return out;
    }

    /** Every playable game, oldest generation first: Red, Blue, Yellow, Gold, Silver, Crystal, FireRed, LeafGreen. */
    public List<String> allGames() {
        if (allGames != null) return allGames;
        List<Pack> ps = new java.util.ArrayList<Pack>(packs.values());
        java.util.Collections.sort(ps, new java.util.Comparator<Pack>() {
            @Override public int compare(Pack x, Pack y) { return x.json.optInt("gen", 1) - y.json.optInt("gen", 1); }
        });
        List<String> out = new java.util.ArrayList<String>();
        for (Pack p : ps) {
            JSONArray gs = p.json.optJSONObject("games").optJSONArray("games");
            for (int i = 0; i < gs.length(); i++) out.add(gs.optJSONObject(i).optString("id"));
        }
        return allGames = java.util.Collections.unmodifiableList(out);
    }

    /** A Pokémon as a game's pack knows it, or null if that game has no such Pokémon. */
    public JSONObject mon(String game, int no) { Pack p = byGame.get(game); return p == null ? null : p.mons.get(no); }

    /**
     * A Pokémon for the all-games Pokédex: from Gold/Silver/Crystal if they know it (their types are the later ones,
     * Magnemite is Steel), else FireRed/LeafGreen (Deoxys), else Red/Blue.
     */
    public JSONObject anyMon(int no) {
        for (String id : new String[]{"gen2", "frlg", "gen1"}) {
            JSONObject m = packs.get(id).mons.get(no);
            if (m != null) return m;
        }
        return null;
    }

    /** Is a Pokémon obtainable without an event in any playable game? */
    public boolean anywhere(int no) {
        for (String g : allGames()) if (has(g, no)) return true;
        return false;
    }

    /** Only from official events (Mew; in FireRed/LeafGreen also Lugia, Ho-Oh, Deoxys)? */
    public boolean event(int no) { JSONObject m = mon(no); return m != null && (m.optBoolean("event") || gen() == 1 && no == 151); }

    /** Does the current pack know this Pokémon? */
    public boolean hasMon(int no) { return cur.mons.containsKey(no); }

    public String name(int no) { JSONObject m = mon(no); return m == null ? "?" : m.optString("name"); }

    public JSONArray monTypes(int no) { return mon(no).optJSONArray("types"); }

    public int primaryColor(int no) { return typeColor(monTypes(no).optString(0)); }

    public JSONObject move(int id) { return cur.moves.get(id); }

    public JSONObject moveByTm(String tm) {
        for (JSONObject m : cur.moves.values()) if (tm.equals(m.optString("tm"))) return m;
        return null;
    }

    /** The key of a game's own learnset where it differs from its twin's: "y" (Yellow), "lg" (LeafGreen), "c" (Crystal). */
    private static String own(String game) { return "yellow".equals(game) ? "y" : "leafgreen".equals(game) ? "lg" : "crystal".equals(game) ? "c" : ""; }

    /** The key of the shared learnset: "rb", "frlg" or "gs". */
    private static String base(String game) {
        return "firered".equals(game) || "leafgreen".equals(game) ? "frlg" : gen2(game) ? "gs" : "rb";
    }

    /** Gold, Silver or Crystal? */
    public static boolean gen2(String game) { return "gold".equals(game) || "silver".equals(game) || "crystal".equals(game); }

    /** Learnset of a Pokémon for a game: Yellow and LeafGreen have their own where they differ. */
    public JSONArray learn(int no, String game) {
        JSONObject l = mon(no).optJSONObject("learn");
        return l.has(own(game)) ? l.optJSONArray(own(game)) : l.optJSONArray(base(game));
    }

    public JSONArray tms(int no, String game) {
        JSONObject l = mon(no).optJSONObject("tm");
        return l.has(own(game)) ? l.optJSONArray(own(game)) : l.optJSONArray(base(game));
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

    /** The games of the current pack (Red, Blue, Yellow or FireRed, LeafGreen). */
    public JSONArray games() { return cur.json.optJSONObject("games").optJSONArray("games"); }

    /** The games of a region, all packs: the cartridges of the region page. */
    public List<JSONObject> games(String region) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (Pack p : packs.values()) {
            JSONObject g = p.json.optJSONObject("games");
            if (!g.optString("region").equals(region)) continue;
            JSONArray gs = g.optJSONArray("games");
            for (int i = 0; i < gs.length(); i++) out.add(gs.optJSONObject(i));
        }
        return out;
    }

    /** A game of any pack. */
    public JSONObject game(String id) {
        Pack p = byGame.get(id);
        if (p == null) return null;
        JSONArray g = p.json.optJSONObject("games").optJSONArray("games");
        for (int i = 0; i < g.length(); i++) if (g.optJSONObject(i).optString("id").equals(id)) return g.optJSONObject(i);
        return null;
    }

    public int gameColor(String id) { return color(game(id).optString("color")); }

    /** "rb", "y", "frlg", "gs" or "c": which disassembly (maps, trainers, sound) belongs to a game. */
    public static String side(String game) {
        if ("crystal".equals(game)) return "c";
        if ("gold".equals(game) || "silver".equals(game)) return "gs";
        return "yellow".equals(game) ? "y" : "firered".equals(game) || "leafgreen".equals(game) ? "frlg" : "rb";
    }

    /** Is the game on the Game Boy Advance (FireRed, LeafGreen)? */
    public static boolean gba(String game) { return "frlg".equals(side(game)); }

    public JSONObject trainers(String game) { return pack(game).optJSONObject("trainers").optJSONObject(side(game)); }

    public JSONObject maps(String game) { return pack(game).optJSONObject("maps").optJSONObject(side(game)); }

    public String mapName(String c) { return mapName(cur.json, c); }

    /** A map's name in a game's pack. */
    public String mapName(String game, String c) { return mapName(pack(game), c); }

    private static String mapName(JSONObject pack, String c) {
        if ("*".equals(c)) return L.t("Überall mit Wasser", "Anywhere with water");
        return pack.optJSONObject("mapNames").optString(c, c);
    }

    public JSONArray guide() { return cur.json.optJSONArray("guide"); }

    /** The walkthrough of a game's pack. */
    public JSONArray guide(String game) { return pack(game).optJSONArray("guide"); }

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

    /** The chapter that is most about a place: the one that covers most of the place's maps (the earliest on a tie), or -1. */
    public int chapterOf(String game, JSONArray maps) {
        int best = -1, bestN = 0;
        JSONArray g = guide();
        for (int i = 0; i < g.length(); i++) {
            JSONObject ch = g.optJSONObject(i);
            if (!ch.optString("games").contains(side(game))) continue;
            JSONArray ms = ch.optJSONArray("maps");
            int n = 0;
            for (int j = 0; j < ms.length(); j++)
                for (int k = 0; maps != null && k < maps.length(); k++) if (ms.optString(j).equals(maps.optString(k))) n++;
            if (n > bestN) { bestN = n; best = i; }
        }
        return best;
    }

    public JSONArray region(String game) { return pack(game).optJSONObject("region").optJSONArray(side(game)); }

    public JSONArray gyms() { return cur.json.optJSONObject("region").optJSONArray("gyms"); }

    public boolean has(String game, int no) {
        JSONArray h = game(game).optJSONArray("have");
        for (int i = 0; i < h.length(); i++) if (h.optInt(i) == no) return true;
        return false;
    }

    /** Wild Pokémon, fishing, gifts and trades on one map in one game; each entry carries "no". */
    public synchronized List<JSONObject> at(String game, String map) {
        Map<String, List<JSONObject>> idx = cur.wild.get(game);
        if (idx == null) {
            idx = new HashMap<String, List<JSONObject>>();
            for (int n : nos()) {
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
            cur.wild.put(game, idx);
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
            case "rock": return L.t("Zertrümmerer", "Rock Smash");
            case "egg": return L.t("Ei", "Egg");
            case "roam": return L.t("Wandert umher", "Roaming");
            case "headbutt": return L.t("Kopfnuss an Bäumen", "Headbutt trees");
            case "swarm": return L.t("Schwarm (nach einem Anruf)", "Swarm (after a phone call)");
            case "contest": return L.t("Käferturnier", "Bug-Catching Contest");
            case "event": return L.t("Event", "Event");
            default: return how;
        }
    }

    // ------------------------------------------------------------------------------------------------- items

    /** The item categories in the order the item dial lists them. */
    public static final String[] ITEM_CATS = {"ball", "med", "battle", "boost", "evo", "berry", "hold", "field", "mail", "key", "hm", "tm"};

    /** The categories the current pack uses, in dial order. */
    public List<String> itemCats() {
        java.util.Set<String> have = new java.util.HashSet<String>();
        JSONArray all = items();
        for (int i = 0; i < all.length(); i++) have.add(all.optJSONObject(i).optString("cat"));
        List<String> out = new ArrayList<String>();
        for (String c : ITEM_CATS) if (have.contains(c)) out.add(c);
        return out;
    }

    /** All items of the pack (every one a game hands out), sorted by category. */
    public JSONArray items() { return cur.json.optJSONArray("items"); }

    /** The items one game hands out (from that game's pack, whichever pack is in use). */
    public List<JSONObject> items(String game) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONArray all = pack(game).optJSONArray("items");
        for (int i = 0; i < all.length(); i++) if (all.optJSONObject(i).optJSONObject("where").has(game)) out.add(all.optJSONObject(i));
        return out;
    }

    public static String itemCat(String cat) {
        switch (cat) {
            case "ball": return L.t("Bälle", "Balls");
            case "med": return L.t("Medizin", "Medicine");
            case "battle": return L.t("Kampf-Items", "Battle items");
            case "boost": return L.t("Stärkung", "Boosters");
            case "evo": return Data.get().gen() >= 2 ? L.t("Entwicklung", "Evolution") : L.t("Entwicklungssteine", "Evolution stones");
            case "berry": return L.t("Beeren", "Berries");
            case "hold": return L.t("Getragene Items", "Held items");
            case "mail": return L.t("Briefe", "Mail");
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
            case "evo": return Data.get().gen() >= 2 ? L.t("Entwickl.", "Evolution") : L.t("Steine", "Stones");
            case "hold": return L.t("Tragen", "Held");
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
            case "berry": return 0xFFD6457A;
            case "hold": return 0xFF4A90C2;
            case "mail": return 0xFF8A8F99;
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
            case "tree": return L.t("Beerenbaum (täglich)", "Berry tree (daily)");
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
