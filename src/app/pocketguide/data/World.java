package app.pocketguide.data;

import android.content.Context;
import android.graphics.Bitmap;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Inflater;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Kanto as it is in Red/Blue or Yellow: the outdoor maps stitched into one world by their connections
 * (assets/data/world.json, built by tools/kanto.py) and drawn from the pret archive the app already has: 32×32 blocks
 * (.blk) made of 4×4 tiles (.bst) from the 2-bit tileset pictures, coloured with the game's own Super Game Boy
 * palette for each map. Water and flowers animate like in the game. Positions and sizes are in steps (16×16 pixels,
 * a quarter of a block). FireRed/LeafGreen ("frlg") have their own world in their data pack (tools/frlg.py: maps
 * placed by their connections, the Sevii Islands where the Town Map shows them), drawn by {@link GbaMaps}.
 * Gold/Silver/Crystal ("gs", "c"): Johto and Kanto from the gen2 pack (tools/gen2.py), drawn by
 * {@link MapArt#gbcPixels} in the Game Boy Color colours.
 */
public final class World {
    public static final int BLOCK = 16;
    /** One animation step: the game moves its water and flower tiles every 20 or 21 frames. */
    public static final int TICK_MS = 350;
    /** Water swings in 8 steps, the flowers repeat every 4: after 8 steps everything repeats. */
    public static final int STEPS = 8;
    private static final int[] WATER_SHIFT = {0, 1, 2, 3, 2, 1, 0, -1};
    private static final Map<String, World> instances = new HashMap<String, World>();

    public final int w, h;
    public final List<Area> areas = new ArrayList<Area>();
    /** The dungeon floors (caves, towers, buildings): maps of their own, not placed in the world. */
    public final List<Area> dungeons = new ArrayList<Area>();
    private final Context c;
    private final String side;
    private final Map<String, int[]> pals = new HashMap<String, int[]>();
    private final Map<String, byte[][]> tilesets = new HashMap<String, byte[][]>();
    private final String[] flowerPaths;
    private byte[][] flowers;
    private final int waterTile, flowerTile;
    /** FireRed/LeafGreen: the map drawer, and the metatile behaviours of water and tall grass. */
    private final GbaMaps gba;
    /** Gold/Silver/Crystal: the map entries of the pack (tileset, blocks, environment, roof), drawn by MapArt. */
    private final JSONObject gen2;
    private final java.util.Set<Integer> gbaWater = new java.util.HashSet<Integer>(), gbaGrass = new java.util.HashSet<Integer>();
    /** Animated steps, one picture per look and animation step (only a few hundred: water and flowers). */
    private final android.util.LongSparseArray<Bitmap> animCache = new android.util.LongSparseArray<Bitmap>();
    /** Tileset + palette + animation of a map, as a small number for the cache key. */
    private final List<String> styles = new ArrayList<String>();

    /** One map: placed in the world (outdoor) or on its own (dungeon floor), in steps. */
    public static final class Area {
        public String id;
        public int x, y, w, h;
        String blk, tiles, blocks, pal;
        int anim;
        String layout, primary, secondary;   // FireRed/LeafGreen
        boolean town;
        byte[] blkData, bstData;
        /** Positions (step index, ascending) of steps that animate, and what each shows (see blockAt). */
        int[] animated, animKeys;
        int style = -1;
    }

    private World(Context c, String side) throws Exception {
        this.c = c;
        this.side = side;
        if (side.equals("gs") || side.equals("c")) {   // Gold/Silver/Crystal: Johto and Kanto from the gen2 pack
            gen2 = Data.get().pack("crystal").getJSONObject("maps").getJSONObject(side);
            JSONObject json = Data.get().pack("crystal").getJSONObject("world").getJSONObject(side);
            w = json.getInt("w");
            h = json.getInt("h");
            JSONArray ms = json.getJSONArray("maps");
            for (int i = 0; i < ms.length(); i++) areas.add(area(ms.getJSONObject(i)));
            JSONArray ds = json.getJSONArray("dungeons");
            for (int i = 0; i < ds.length(); i++) dungeons.add(area(ds.getJSONObject(i)));
            gba = null;
            flowerPaths = new String[0];
            waterTile = flowerTile = -1;
            return;
        }
        gen2 = null;
        if (side.equals("frlg")) {
            JSONObject json = Data.get().pack("firered").getJSONObject("world");
            w = json.getInt("w");
            h = json.getInt("h");
            JSONArray ms = json.getJSONArray("maps");
            for (int i = 0; i < ms.length(); i++) areas.add(area(ms.getJSONObject(i)));
            JSONArray ds = json.getJSONArray("dungeons");
            for (int i = 0; i < ds.length(); i++) dungeons.add(area(ds.getJSONObject(i)));
            JSONArray wa = json.getJSONArray("water"), gr = json.getJSONArray("grass");
            for (int i = 0; i < wa.length(); i++) gbaWater.add(wa.getInt(i));
            for (int i = 0; i < gr.length(); i++) gbaGrass.add(gr.getInt(i));
            gba = new GbaMaps(c, json.getJSONObject("tilesets"));
            flowerPaths = new String[0];
            waterTile = flowerTile = -1;
            return;
        }
        gba = null;
        JSONObject json = new JSONObject(Data.read(c, "data/world.json"));
        w = json.getInt("w");
        h = json.getInt("h");
        JSONObject ps = json.getJSONObject("pals").getJSONObject(side);
        for (java.util.Iterator<String> it = ps.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONArray p = ps.getJSONArray(k);
            pals.put(k, new int[]{p.getInt(0), p.getInt(1), p.getInt(2), p.getInt(3)});
        }
        JSONArray ms = json.getJSONArray("maps");
        for (int i = 0; i < ms.length(); i++) areas.add(area(ms.getJSONObject(i)));
        JSONArray ds = json.getJSONArray("dungeons");
        for (int i = 0; i < ds.length(); i++) dungeons.add(area(ds.getJSONObject(i)));
        JSONArray fl = json.getJSONArray("flowers");
        flowerPaths = new String[fl.length()];
        for (int i = 0; i < flowerPaths.length; i++) flowerPaths[i] = fl.getString(i);
        waterTile = json.getInt("water");
        flowerTile = json.getInt("flower");
    }

    private static Area area(JSONObject m) {
        Area a = new Area();
        a.id = m.optString("id");
        a.x = m.optInt("x");
        a.y = m.optInt("y");
        a.w = m.optInt("w");
        a.h = m.optInt("h");
        a.blk = m.optString("blk");
        a.tiles = m.optString("tiles");
        a.blocks = m.optString("blocks");
        a.pal = m.optString("pal");
        a.anim = m.optInt("anim");
        a.layout = m.optString("layout");
        a.primary = m.optString("primary");
        a.secondary = m.optString("secondary");
        a.town = m.optBoolean("town");
        return a;
    }

    /** The world of a game: Red/Blue and Yellow have their own map files and palettes. */
    public static synchronized World get(Context c, String game) {
        String side = Data.side(game);
        World w = instances.get(side);
        if (w == null) {
            try { w = new World(c.getApplicationContext(), side); } catch (Exception e) { throw new RuntimeException(e); }
            instances.put(side, w);
            final File old = new File(c.getFilesDir(), "frlg");   // the FireRed/LeafGreen graphics of 0.1.2 are no longer used
            if (old.exists()) new Thread(new Runnable() { @Override public void run() { Pret.deleteTree(old); } }).start();
        }
        return w;
    }

    /** The floor of a dungeon by its Gen 1 id (MT_MOON_1F), or null. */
    public Area dungeon(String id) {
        for (Area a : dungeons) if (a.id.equals(id)) return a;
        return null;
    }

    /** True once the game's pret archive is unpacked (the first start does that). */
    public boolean ready() { return Pret.ready(c, side); }

    // ------------------------------------------------------------------------------------------------- files

    private byte[] bytes(String path) throws IOException {
        File f = Pret.file(c, side, path);
        byte[] b = new byte[(int) f.length()];
        try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { in.readFully(b); }
        return b;
    }

    /** The shades (0 white to 3 black) of a 2-bit grey PNG from pret, cut into 8×8 tiles row by row. */
    static byte[][] tiles(byte[] png) throws IOException {
        int pos = 8, width = 0, height = 0, depth = 0;
        ByteArrayOutputStream idat = new ByteArrayOutputStream();
        while (pos + 8 <= png.length) {
            int len = ((png[pos] & 255) << 24) | ((png[pos + 1] & 255) << 16) | ((png[pos + 2] & 255) << 8) | (png[pos + 3] & 255);
            String type = new String(png, pos + 4, 4, "ISO-8859-1");
            if (type.equals("IHDR")) {
                width = ((png[pos + 8] & 255) << 24) | ((png[pos + 9] & 255) << 16) | ((png[pos + 10] & 255) << 8) | (png[pos + 11] & 255);
                height = ((png[pos + 12] & 255) << 24) | ((png[pos + 13] & 255) << 16) | ((png[pos + 14] & 255) << 8) | (png[pos + 15] & 255);
                depth = png[pos + 16] & 255;
            } else if (type.equals("IDAT")) {
                idat.write(png, pos + 8, len);
            }
            pos += 12 + len;
        }
        int stride = (width * depth + 7) / 8, max = (1 << depth) - 1;
        byte[] raw = new byte[(stride + 1) * height];
        Inflater inf = new Inflater();
        inf.setInput(idat.toByteArray());
        try { inf.inflate(raw); } catch (java.util.zip.DataFormatException e) { throw new IOException(e); } finally { inf.end(); }
        byte[] px = new byte[width * height];
        byte[] prev = new byte[stride], cur = new byte[stride];
        int bpp = Math.max(1, depth / 8);
        for (int y = 0; y < height; y++) {
            int filter = raw[y * (stride + 1)] & 255;
            System.arraycopy(raw, y * (stride + 1) + 1, cur, 0, stride);
            for (int i = 0; i < stride; i++) {
                int a = i >= bpp ? cur[i - bpp] & 255 : 0, b = prev[i] & 255, cc = i >= bpp ? prev[i - bpp] & 255 : 0, x = cur[i] & 255;
                switch (filter) {
                    case 1: x += a; break;
                    case 2: x += b; break;
                    case 3: x += (a + b) / 2; break;
                    case 4: {
                        int p = a + b - cc, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - cc);
                        x += pa <= pb && pa <= pc ? a : pb <= pc ? b : cc;
                        break;
                    }
                    default:
                }
                cur[i] = (byte) x;
            }
            for (int xx = 0; xx < width; xx++) {
                int bit = xx * depth;
                int v = ((cur[bit >> 3] & 255) >> (8 - depth - (bit & 7))) & max;
                px[y * width + xx] = (byte) (3 - v * 3 / max);   // grey: the brightest value is shade 0
            }
            byte[] t = prev; prev = cur; cur = t;
        }
        int tw = width / 8, th = height / 8;
        byte[][] out = new byte[tw * th][64];
        for (int ty = 0; ty < th; ty++)
            for (int tx = 0; tx < tw; tx++)
                for (int y = 0; y < 8; y++)
                    for (int x = 0; x < 8; x++) out[ty * tw + tx][y * 8 + x] = px[(ty * 8 + y) * width + tx * 8 + x];
        return out;
    }

    private synchronized byte[][] tileset(String path) throws IOException {
        byte[][] t = tilesets.get(path);
        if (t == null) {
            t = tiles(bytes(path));
            tilesets.put(path, t);
        }
        return t;
    }

    private synchronized void load(Area a) throws IOException {
        if (a.blkData == null) a.blkData = bytes(a.blk);
        if (a.bstData == null) a.bstData = bytes(a.blocks);
        if (flowers == null) {
            byte[][] f = new byte[flowerPaths.length][];
            for (int i = 0; i < f.length; i++) f[i] = tiles(bytes(flowerPaths[i]))[0];
            flowers = f;
        }
    }

    private int[] pal(Area a) {
        int[] p = pals.get(a.pal);
        return p != null ? p : pals.values().iterator().next();
    }

    // ------------------------------------------------------------------------------------------------- rendering

    /** The tile numbers of one step: the four tiles of one quarter of its block. */
    private int[] stepTiles(Area a, int sx, int sy) {
        int bw = a.w / 2, bi = (sy / 2) * bw + sx / 2;
        int block = bi < a.blkData.length ? a.blkData[bi] & 255 : 0;
        int r = (sy & 1) * 2, col = (sx & 1) * 2, base = block * 16;
        int[] t = new int[4];
        for (int q = 0; q < 4; q++) {
            int i = base + (r + q / 2) * 4 + col + (q & 1);
            t[q] = i < a.bstData.length ? a.bstData[i] & 255 : 0;
        }
        return t;
    }

    private boolean animates(Area a, int tile) {
        return a.anim > 0 && tile == waterTile || a.anim == 2 && tile == flowerTile;
    }

    /** Paints one 8×8 tile at an animation step (-1: as the map loads, before anything moved). */
    private void tile(int[] px, int stride, int ox, int oy, byte[][] set, int tile, int[] pal, Area a, int tick) {
        byte[] t = tile < set.length ? set[tile] : null;
        int shift = 0;
        if (tick >= 0 && a.anim > 0 && tile == waterTile) shift = WATER_SHIFT[tick % 8];
        if (tick >= 0 && a.anim == 2 && tile == flowerTile && flowers != null) {
            int k = tick & 3;
            t = flowers[k < 2 ? 0 : k == 2 ? 1 : 2];
        }
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int sx = ((x - shift) % 8 + 8) % 8;   // the game rotates the water tile's rows sideways
                px[(oy + y) * stride + ox + x] = pal[t == null ? 0 : t[y * 8 + sx]];
            }
        }
    }

    /** The whole map at 16 px per step, still. Also notes which steps animate. */
    public Bitmap render(Area a) throws IOException {
        if (gba != null) return gba.render(a.w, a.h, a.layout, a.primary, a.secondary);
        if (gen2 != null) {
            int[] px = MapArt.gbcPixels(c, side, gen2.optJSONObject(a.id), null);
            return px == null ? null : Bitmap.createBitmap(px, a.w * BLOCK, a.h * BLOCK, Bitmap.Config.ARGB_8888);
        }
        load(a);
        byte[][] set = tileset(a.tiles);
        int[] pal = pal(a);
        int W = a.w * BLOCK, H = a.h * BLOCK;
        int[] px = new int[W * H];
        List<Integer> anim = new ArrayList<Integer>(), keys = new ArrayList<Integer>();
        for (int sy = 0; sy < a.h; sy++) {
            for (int sx = 0; sx < a.w; sx++) {
                int[] t = stepTiles(a, sx, sy);
                boolean moves = false;
                for (int q = 0; q < 4; q++) {
                    tile(px, W, sx * 16 + (q & 1) * 8, sy * 16 + (q / 2) * 8, set, t[q], pal, a, -1);
                    moves |= animates(a, t[q]);
                }
                if (moves) {
                    anim.add(sy * a.w + sx);
                    keys.add(t[0] | t[1] << 8 | t[2] << 16 | t[3] << 24);
                }
            }
        }
        int[] an = new int[anim.size()], ks = new int[an.length];
        for (int i = 0; i < an.length; i++) { an[i] = anim.get(i); ks[i] = keys.get(i); }
        a.animKeys = ks;
        a.animated = an;
        synchronized (this) {
            String st = a.tiles + "|" + a.pal + "|" + a.anim;
            if (!styles.contains(st)) styles.add(st);
            a.style = styles.indexOf(st);
        }
        return Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
    }

    /** Positions (step index in the map) that animate; known after {@link #render}. */
    public int[] animated(Area a) { return a.animated == null ? new int[0] : a.animated; }

    /** What an animated step shows, as one number (its four tiles), so equal steps share their pictures. */
    public int blockAt(Area a, int index) {
        if (a.animated == null) return 0;
        int i = java.util.Arrays.binarySearch(a.animated, index);
        return i < 0 ? 0 : a.animKeys[i];
    }

    /** One animated step at an animation step. Called while drawing: no allocations once the picture exists. */
    public Bitmap animBlock(Area a, int key, int tick) {
        long k = ((long) a.style << 40) | ((key & 0xFFFFFFFFL) << 4) | (tick & 15);
        Bitmap b = animCache.get(k);
        if (b != null) return b;
        try {
            byte[][] set = tileset(a.tiles);
            int[] pal = pal(a), px = new int[256];
            for (int q = 0; q < 4; q++) tile(px, 16, (q & 1) * 8, (q / 2) * 8, set, (key >>> (q * 8)) & 255, pal, a, tick);
            b = Bitmap.createBitmap(px, 16, 16, Bitmap.Config.ARGB_8888);
            animCache.put(k, b);
            return b;
        } catch (IOException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------------- overview

    /** The flat colors of the overview: water, grass, forest and buildings, paths. Towns are tinted in their colour. */
    public static final int WATER = 0xFF7CC4EE, GRASS = 0xFFA6DB8A, FOREST = 0xFF5FB27A, PATH = 0xFFF3E6BF, CITY = 0xFFE4E7EE;

    /**
     * The world at one pixel per step, each step reduced to a flat class (water, path, grass, dense), smoothed by a
     * majority vote of its neighbours, plus a mask of the water. Cached until the map files are reloaded.
     */
    public Bitmap[] overview() throws IOException {
        File dir = new File(c.getCacheDir(), "maps");
        File img = new File(dir, "world_" + side + "_v4.png"), mask = new File(dir, "world_" + side + "_water_v4.png");
        if (img.exists() && mask.exists()) {
            Bitmap a = android.graphics.BitmapFactory.decodeFile(img.getPath()), b = android.graphics.BitmapFactory.decodeFile(mask.getPath());
            if (a != null && b != null) return new Bitmap[]{a, b};
        }
        int[] cls = new int[w * h], tint = new int[w * h], water = new int[w * h];
        java.util.Arrays.fill(cls, -1);
        if (gba != null) {   // FireRed/LeafGreen: water and grass by behaviour, blocked steps (trees, rocks, houses) are dense
            for (Area a : areas) {
                int[] steps = gba.layout(a.layout, a.w, a.h);
                int townColor = a.town ? townColor(a.id) : 0;
                for (int sy = 0; sy < a.h; sy++) {
                    for (int sx = 0; sx < a.w; sx++) {
                        int wx = a.x + sx, wy = a.y + sy;
                        if (wx < 0 || wy < 0 || wx >= w || wy >= h) continue;
                        int st = steps[sy * a.w + sx], b = gba.behavior(a.primary, a.secondary, st & 0x3FF);
                        int k = gbaWater.contains(b) ? 0 : gbaGrass.contains(b) ? 2 : (st & 0xC00) != 0 ? 3 : 1;
                        int i = wy * w + wx;
                        cls[i] = k;
                        tint[i] = townColor;
                        water[i] = k == 0 ? 0xFFFFFFFF : 0;
                    }
                }
            }
        }
        if (gen2 != null) {   // Gold/Silver/Crystal: each step's look from its tiles' palettes
            for (Area a : areas) {
                int[] k = new int[a.w * a.h];
                if (MapArt.gbcPixels(c, side, gen2.optJSONObject(a.id), k) == null) continue;
                int townColor = a.town ? townColor(a.id) : 0;
                for (int sy = 0; sy < a.h; sy++) {
                    for (int sx = 0; sx < a.w; sx++) {
                        int wx = a.x + sx, wy = a.y + sy;
                        if (wx < 0 || wy < 0 || wx >= w || wy >= h) continue;
                        int i = wy * w + wx;
                        cls[i] = k[sy * a.w + sx];
                        tint[i] = townColor;
                        water[i] = cls[i] == 0 ? 0xFFFFFFFF : 0;
                    }
                }
            }
        }
        for (Area a : gba != null || gen2 != null ? new ArrayList<Area>() : areas) {
            load(a);
            byte[][] set = tileset(a.tiles);
            boolean town = !a.pal.equals("PAL_ROUTE");
            int townColor = pal(a)[1];
            for (int sy = 0; sy < a.h; sy++) {
                for (int sx = 0; sx < a.w; sx++) {
                    int wx = a.x + sx, wy = a.y + sy;
                    if (wx < 0 || wy < 0 || wx >= w || wy >= h) continue;
                    int[] t = stepTiles(a, sx, sy);
                    int sum = 0, wet = 0;
                    for (int q = 0; q < 4; q++) {
                        if (t[q] == waterTile && a.anim > 0) wet++;
                        byte[] tile = t[q] < set.length ? set[t[q]] : null;
                        if (tile != null) for (byte v : tile) sum += v;
                    }
                    float mean = sum / 256f;   // 0 white .. 3 black
                    int k = wet >= 2 ? 0 : mean < 0.55f ? 1 : mean < 1.35f ? 2 : 3;
                    int i = wy * w + wx;
                    cls[i] = k;
                    tint[i] = town ? townColor : 0;
                    water[i] = k == 0 ? 0xFFFFFFFF : 0;
                }
            }
        }
        int[] out = new int[w * h], votes = new int[4];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (cls[i] < 0) continue;
                java.util.Arrays.fill(votes, 0);
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int xx = x + dx, yy = y + dy;
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue;
                    int k = cls[yy * w + xx];
                    if (k >= 0) votes[k] += dx == 0 && dy == 0 ? 2 : 1;
                }
                int best = cls[i];
                for (int k = 0; k < 4; k++) if (votes[k] > votes[best]) best = k;
                int t = tint[i];
                switch (best) {
                    case 0: out[i] = WATER; break;
                    case 1: out[i] = t != 0 ? mix(CITY, t, 0.3f) : PATH; break;
                    case 2: out[i] = GRASS; break;
                    default: out[i] = t != 0 ? mix(darker(t), FOREST, 0.15f) : FOREST;
                }
            }
        }
        Bitmap a = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888), b = Bitmap.createBitmap(water, w, h, Bitmap.Config.ARGB_8888);
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(img)) { a.compress(Bitmap.CompressFormat.PNG, 100, o); }
        try (FileOutputStream o = new FileOutputStream(mask)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        return new Bitmap[]{a, b};
    }

    /** The colour a town is tinted with in the overview (FireRed/LeafGreen; Red/Blue use their SGB palettes). */
    private static int townColor(String id) {
        if (id.startsWith("PALLET")) return 0xFFE8E4F0;
        if (id.startsWith("VIRIDIAN")) return 0xFF7CC47A;
        if (id.startsWith("PEWTER")) return 0xFFA9A39A;
        if (id.startsWith("CERULEAN")) return 0xFF6FA8E8;
        if (id.startsWith("LAVENDER")) return 0xFFB49AE0;
        if (id.startsWith("VERMILION")) return 0xFFF0A050;
        if (id.startsWith("CELADON")) return 0xFF8CD0A0;
        if (id.startsWith("FUCHSIA")) return 0xFFF08CC8;
        if (id.startsWith("SAFFRON")) return 0xFFF0D060;
        if (id.startsWith("CINNABAR")) return 0xFFF07060;
        if (id.startsWith("INDIGO")) return 0xFF8090D0;
        if (id.contains("ISLAND")) return 0xFF70C8C0;
        // Johto
        if (id.startsWith("NEW_BARK")) return 0xFFB8E0A0;
        if (id.startsWith("CHERRYGROVE")) return 0xFFF0A8C0;
        if (id.startsWith("VIOLET")) return 0xFFB49AE0;
        if (id.startsWith("AZALEA")) return 0xFFA8C878;
        if (id.startsWith("GOLDENROD")) return 0xFFF0D060;
        if (id.startsWith("ECRUTEAK")) return 0xFFE8A060;
        if (id.startsWith("OLIVINE")) return 0xFF80B8E8;
        if (id.startsWith("CIANWOOD")) return 0xFF70C8C0;
        if (id.startsWith("MAHOGANY")) return 0xFFC09070;
        if (id.startsWith("BLACKTHORN")) return 0xFF8090B8;
        return CITY;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static int darker(int c) { return mix(c, 0xFF000000, 0.25f); }
}
