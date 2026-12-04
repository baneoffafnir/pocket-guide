package app.pocketguide.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.Inflater;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Kanto from FireRed/LeafGreen (pret/pokefirered, pinned commit): the outdoor maps stitched into one world
 * (assets/data/world.json, built by tools/frlg.py). The graphics are downloaded at runtime and rendered here:
 * 16×16 blocks made of 8×8 tiles with GBA palettes, including the animated water, shore and flower tiles.
 */
public final class World {
    public static final int BLOCK = 16;
    private static final int PRIMARY = 640, PRIMARY_PALS = 7;
    private static World instance;

    public final int w, h;
    public final List<Area> areas = new ArrayList<Area>();
    /** The dungeon floors (caves, towers, buildings): maps of their own, not placed in the world. */
    public final List<Area> dungeons = new ArrayList<Area>();
    private final JSONObject json;
    private final File dir;
    private final String raw;
    private final Map<String, Tileset> tilesets = new HashMap<String, Tileset>();
    private final List<Anim> anims = new ArrayList<Anim>();
    /** Animated blocks, one picture per animation step. */
    private final LruCache<String, Bitmap> animCache = new LruCache<String, Bitmap>(6 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    /** One outdoor map placed in the world, in blocks. */
    public static final class Area {
        public String id, frlg, type;
        public int x, y, w, h;
        String blocksPath, primary, secondary;
        short[] blocks;
        /** Positions (index into blocks) of blocks that animate. */
        int[] animated;
    }

    private static final class Tileset {
        byte[][] tiles;       // 64 palette indices per 8×8 tile
        short[] metatiles;    // 8 tile entries per block: 4 bottom, 4 top
    }

    private static final class Anim {
        int frames, tile, tiles, ticks;
        byte[][][] data;      // frame -> tile -> 64 indices
        String dir;
    }

    private World(Context c) throws Exception {
        json = new JSONObject(Data.read(c, "data/world.json"));
        w = json.getInt("w");
        h = json.getInt("h");
        String sha = json.getString("sha");
        raw = "https://raw.githubusercontent.com/pret/pokefirered/" + sha + "/";
        dir = new File(c.getFilesDir(), "frlg/" + sha.substring(0, 8));
        JSONArray ms = json.getJSONArray("maps");
        for (int i = 0; i < ms.length(); i++) {
            JSONObject m = ms.getJSONObject(i);
            Area a = new Area();
            a.id = m.getString("id");
            a.frlg = m.getString("frlg");
            a.type = m.getString("type");
            a.x = m.getInt("x");
            a.y = m.getInt("y");
            a.w = m.getInt("w");
            a.h = m.getInt("h");
            a.blocksPath = m.getString("blocks");
            a.primary = m.getString("primary");
            a.secondary = m.getString("secondary");
            areas.add(a);
        }
        JSONArray ds = json.optJSONArray("dungeons");
        for (int i = 0; ds != null && i < ds.length(); i++) {
            JSONObject m = ds.getJSONObject(i);
            Area a = new Area();
            a.id = m.getString("id");
            a.frlg = m.getString("frlg");
            a.type = "dungeon";
            a.w = m.getInt("w");
            a.h = m.getInt("h");
            a.blocksPath = m.getString("blocks");
            a.primary = m.getString("primary");
            a.secondary = m.getString("secondary");
            dungeons.add(a);
        }
        JSONArray an = json.getJSONArray("anims");
        for (int i = 0; i < an.length(); i++) {
            JSONObject o = an.getJSONObject(i);
            Anim a = new Anim();
            a.dir = o.getString("dir");
            a.frames = o.getInt("frames");
            a.tile = o.getInt("tile");
            a.tiles = o.getInt("tiles");
            a.ticks = o.getInt("ticks");
            anims.add(a);
        }
    }

    public static synchronized World get(Context c) {
        if (instance == null) {
            try { instance = new World(c.getApplicationContext()); } catch (Exception e) { throw new RuntimeException(e); }
        }
        return instance;
    }

    // ------------------------------------------------------------------------------------------------- files

    private List<String> files() {
        List<String> f = new ArrayList<String>();
        JSONArray ts = json.optJSONArray("tilesets");
        for (int i = 0; i < ts.length(); i++) {
            String t = ts.optString(i);
            boolean primary = t.contains("/primary/");
            f.add(t + "/tiles.png");
            f.add(t + "/metatiles.bin");
            for (int p = primary ? 0 : PRIMARY_PALS; p < (primary ? PRIMARY_PALS : 13); p++) f.add(t + String.format(java.util.Locale.ROOT, "/palettes/%02d.pal", p));
        }
        for (Area a : areas) if (!f.contains(a.blocksPath)) f.add(a.blocksPath);
        for (Anim a : anims) for (int i = 0; i < a.frames; i++) f.add(a.dir + "/" + i + ".png");
        return f;
    }

    /** The floor of a dungeon by its Gen 1 id (MT_MOON_1F), or null. */
    public Area dungeon(String id) {
        for (Area a : dungeons) if (a.id.equals(id)) return a;
        return null;
    }

    /** The files one dungeon floor needs: its block data, both tilesets and their palettes. */
    private List<String> files(Area a) {
        List<String> f = new ArrayList<String>();
        for (String t : new String[]{a.primary, a.secondary}) {
            boolean primary = t.contains("/primary/");
            f.add(t + "/tiles.png");
            f.add(t + "/metatiles.bin");
            for (int p = primary ? 0 : PRIMARY_PALS; p < (primary ? PRIMARY_PALS : 13); p++) f.add(t + String.format(java.util.Locale.ROOT, "/palettes/%02d.pal", p));
        }
        f.add(a.blocksPath);
        for (Anim an : anims) for (int i = 0; i < an.frames; i++) f.add(an.dir + "/" + i + ".png");
        return f;
    }

    /** Fetches what a dungeon floor still misses. Blocks; false when offline. */
    public boolean fetch(Area a) {
        boolean ok = true;
        for (String p : files(a)) if (!new File(dir, p).exists() && !fetch(p)) ok = false;
        return ok;
    }

    public boolean ready() {
        for (String p : files()) if (!new File(dir, p).exists()) return false;
        return true;
    }

    public interface Progress { void at(int done, int total); }

    /** Downloads what is missing, six at a time. Blocks; returns false when something could not be fetched. */
    public boolean download(final Progress progress) {
        final List<String> todo = new ArrayList<String>();
        for (String p : files()) if (!new File(dir, p).exists()) todo.add(p);
        final int total = todo.size();
        final AtomicInteger done = new AtomicInteger(), failed = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        for (final String p : todo) {
            pool.execute(new Runnable() {
                @Override public void run() {
                    if (!fetch(p)) failed.incrementAndGet();
                    if (progress != null) progress.at(done.incrementAndGet(), total);
                }
            });
        }
        pool.shutdown();
        try { pool.awaitTermination(5, TimeUnit.MINUTES); } catch (InterruptedException e) { return false; }
        return failed.get() == 0;
    }

    private boolean fetch(String path) {
        File f = new File(dir, path);
        f.getParentFile().mkdirs();
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(raw + path).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(20000);
            if (h.getResponseCode() != 200) return false;
            File tmp = new File(f.getPath() + ".part");
            try (InputStream in = h.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            }
            return tmp.renameTo(f);
        } catch (IOException e) {
            return false;
        }
    }

    private byte[] bytes(String path) throws IOException {
        File f = new File(dir, path);
        byte[] b = new byte[(int) f.length()];
        try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { in.readFully(b); }
        return b;
    }

    // ------------------------------------------------------------------------------------------------- decoding

    /** The palette indices of an indexed 4-bit PNG, cut into 8×8 tiles row by row. */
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
        int stride = (width * depth + 7) / 8;
        byte[] raw = new byte[(stride + 1) * height];
        Inflater inf = new Inflater();
        inf.setInput(idat.toByteArray());
        try { inf.inflate(raw); } catch (java.util.zip.DataFormatException e) { throw new IOException(e); } finally { inf.end(); }
        byte[] px = new byte[width * height];
        byte[] prev = new byte[stride], cur = new byte[stride];
        for (int y = 0; y < height; y++) {
            int filter = raw[y * (stride + 1)] & 255;
            System.arraycopy(raw, y * (stride + 1) + 1, cur, 0, stride);
            int bpp = Math.max(1, depth / 8);
            for (int i = 0; i < stride; i++) {
                int a = i >= bpp ? cur[i - bpp] & 255 : 0, b = prev[i] & 255, c = i >= bpp ? prev[i - bpp] & 255 : 0, x = cur[i] & 255;
                switch (filter) {
                    case 1: x += a; break;
                    case 2: x += b; break;
                    case 3: x += (a + b) / 2; break;
                    case 4: {
                        int p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
                        x += pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
                        break;
                    }
                    default:
                }
                cur[i] = (byte) x;
            }
            for (int xx = 0; xx < width; xx++) {
                int v;
                if (depth == 4) v = (cur[xx >> 1] >> ((xx & 1) == 0 ? 4 : 0)) & 15;
                else if (depth == 8) v = cur[xx] & 255;
                else v = 0;
                px[y * width + xx] = (byte) v;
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

    private int[] palette(String path) throws IOException {
        String[] l = new String(bytes(path), "ISO-8859-1").trim().split("\\s*\\n\\s*");
        int[] p = new int[16];
        for (int i = 0; i < 16 && i + 3 < l.length; i++) {
            String[] v = l[i + 3].trim().split("\\s+");
            p[i] = 0xFF000000 | (Integer.parseInt(v[0]) << 16) | (Integer.parseInt(v[1]) << 8) | Integer.parseInt(v[2]);
        }
        return p;
    }

    private synchronized Tileset tileset(String path) throws IOException {
        Tileset t = tilesets.get(path);
        if (t != null) return t;
        t = new Tileset();
        t.tiles = tiles(bytes(path + "/tiles.png"));
        byte[] m = bytes(path + "/metatiles.bin");
        t.metatiles = new short[m.length / 2];
        for (int i = 0; i < t.metatiles.length; i++) t.metatiles[i] = (short) ((m[i * 2] & 255) | ((m[i * 2 + 1] & 255) << 8));
        tilesets.put(path, t);
        return t;
    }

    private synchronized void loadAnims() throws IOException {
        for (Anim a : anims) {
            if (a.data != null) continue;
            a.data = new byte[a.frames][][];
            for (int i = 0; i < a.frames; i++) a.data[i] = tiles(bytes(a.dir + "/" + i + ".png"));
        }
    }

    /** Palettes 0-6 from the primary tileset, 7-12 from the secondary one. */
    private final Map<String, int[][]> palettes = new HashMap<String, int[][]>();

    private synchronized int[][] palettes(Area a) throws IOException {
        String k = a.primary + "|" + a.secondary;
        int[][] p = palettes.get(k);
        if (p != null) return p;
        p = new int[16][];
        for (int i = 0; i < 13; i++) p[i] = palette((i < PRIMARY_PALS ? a.primary : a.secondary) + String.format(java.util.Locale.ROOT, "/palettes/%02d.pal", i));
        for (int i = 13; i < 16; i++) p[i] = p[0];
        palettes.put(k, p);
        return p;
    }

    private synchronized short[] blocks(Area a) throws IOException {
        if (a.blocks != null) return a.blocks;
        byte[] b = bytes(a.blocksPath);
        short[] s = new short[b.length / 2];
        for (int i = 0; i < s.length; i++) s[i] = (short) ((b[i * 2] & 255) | ((b[i * 2 + 1] & 255) << 8));
        a.blocks = s;
        return s;
    }

    // ------------------------------------------------------------------------------------------------- rendering

    /** The tile data a tile index points to at an animation step (-1: the still picture). */
    private byte[] tile(Tileset prim, Tileset sec, int index, int tick) {
        if (tick >= 0) {
            for (Anim an : anims) {
                if (index >= an.tile && index < an.tile + an.tiles && an.data != null) {
                    byte[][] f = an.data[(tick / an.ticks) % an.frames];
                    int k = index - an.tile;
                    if (k < f.length) return f[k];
                }
            }
        }
        if (index < PRIMARY) return index < prim.tiles.length ? prim.tiles[index] : null;
        index -= PRIMARY;
        return index < sec.tiles.length ? sec.tiles[index] : null;
    }

    private boolean animates(Tileset prim, Tileset sec, int block) {
        short[] mt = block < PRIMARY ? prim.metatiles : sec.metatiles;
        int base = (block < PRIMARY ? block : block - PRIMARY) * 8;
        if (base + 8 > mt.length) return false;
        for (int i = 0; i < 8; i++) {
            int t = mt[base + i] & 0x3FF;
            for (Anim an : anims) if (t >= an.tile && t < an.tile + an.tiles) return true;
        }
        return false;
    }

    /** Paints one block (16×16) into px at (ox, oy) with the given row width. */
    private void block(int[] px, int stride, int ox, int oy, Tileset prim, Tileset sec, int[][] pal, int block, int tick) {
        short[] mt = block < PRIMARY ? prim.metatiles : sec.metatiles;
        int base = (block < PRIMARY ? block : block - PRIMARY) * 8;
        int back = pal[0][0];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) px[(oy + y) * stride + ox + x] = back;
        if (base + 8 > mt.length) return;
        for (int layer = 0; layer < 2; layer++) {
            for (int q = 0; q < 4; q++) {
                int e = mt[base + layer * 4 + q] & 0xFFFF;
                byte[] t = tile(prim, sec, e & 0x3FF, tick);
                if (t == null) continue;
                boolean hf = (e & 0x400) != 0, vf = (e & 0x800) != 0;
                int[] p = pal[(e >> 12) & 15];
                int tx = ox + (q & 1) * 8, ty = oy + (q >> 1) * 8;
                for (int y = 0; y < 8; y++) {
                    int sy = vf ? 7 - y : y;
                    for (int x = 0; x < 8; x++) {
                        int v = t[sy * 8 + (hf ? 7 - x : x)];
                        if (v != 0) px[(ty + y) * stride + tx + x] = p[v];
                    }
                }
            }
        }
    }

    /** The whole map at 16 px per block, still. Also notes which blocks animate. */
    public Bitmap render(Area a) throws IOException {
        loadAnims();
        Tileset prim = tileset(a.primary), sec = tileset(a.secondary);
        int[][] pal = palettes(a);
        short[] bl = blocks(a);
        int W = a.w * BLOCK, H = a.h * BLOCK;
        int[] px = new int[W * H];
        List<Integer> anim = new ArrayList<Integer>();
        for (int by = 0; by < a.h; by++) {
            for (int bx = 0; bx < a.w; bx++) {
                int i = by * a.w + bx;
                int b = i < bl.length ? bl[i] & 0x3FF : 0;
                block(px, W, bx * BLOCK, by * BLOCK, prim, sec, pal, b, -1);
                if (animates(prim, sec, b)) anim.add(i);
            }
        }
        int[] an = new int[anim.size()];
        for (int i = 0; i < an.length; i++) an[i] = anim.get(i);
        a.animated = an;
        return Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
    }

    /** Positions (block index in the map) that animate; known after {@link #render}. */
    public int[] animated(Area a) { return a.animated == null ? new int[0] : a.animated; }

    public int blockAt(Area a, int index) { return a.blocks == null || index >= a.blocks.length ? 0 : a.blocks[index] & 0x3FF; }

    /** One animated block at an animation step (a step is 1/7.5 s, like the game's 8-frame timer). */
    public Bitmap animBlock(Area a, int block, int tick) {
        String k = a.primary + a.secondary + block + ":" + tick;
        Bitmap b = animCache.get(k);
        if (b != null) return b;
        try {
            int[] px = new int[256];
            block(px, 16, 0, 0, tileset(a.primary), tileset(a.secondary), palettes(a), block, tick);
            b = Bitmap.createBitmap(px, 16, 16, Bitmap.Config.ARGB_8888);
            animCache.put(k, b);
            return b;
        } catch (IOException e) {
            return null;
        }
    }

    /** The number of animation steps before everything repeats (water 16, shore 8, flowers 10). */
    public static final int STEPS = 80;

    // ------------------------------------------------------------------------------------------------- overview

    /** The flat colors of the overview: water, grass, forest, paths and sand, roofs, rock. */
    public static final int WATER = 0xFF7CC4EE, GRASS = 0xFFA6DB8A, FOREST = 0xFF5FB27A, PATH = 0xFFF3E6BF, ROOF = 0xFFEC8F7E, ROCK = 0xFFC9B79C, CITY = 0xFFE4E7EE;

    private static int classify(int c, boolean water) {
        if (water) return 0;
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(c, hsv);
        float hue = hsv[0], sat = hsv[1], val = hsv[2];
        if (hue >= 70 && hue <= 170 && sat > 0.22f) return val < 0.55f ? 2 : 1;
        if (sat < 0.16f) return val > 0.62f ? 6 : 5;
        if (hue >= 30 && hue < 70 && val > 0.6f) return 3;
        if (hue < 30 || hue > 300) return sat > 0.35f ? 4 : 5;
        if (hue > 170 && hue <= 300) return 6;
        return 3;
    }

    /** Blocks become flat classes, smoothed by a majority vote of their neighbours, so the overview reads as areas. */
    private int[] stylize(int[] px, int[] water) {
        int[] colors = {WATER, GRASS, FOREST, PATH, ROOF, ROCK, CITY};
        int[] cls = new int[w * h];
        for (int i = 0; i < cls.length; i++) cls[i] = px[i] == 0 ? -1 : classify(px[i], water[i] != 0);
        int[] out = new int[w * h];
        int[] votes = new int[7];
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
                for (int k = 0; k < 7; k++) if (votes[k] > votes[best]) best = k;
                out[i] = colors[best];
            }
        }
        return out;
    }

    /**
     * The world at one pixel per block, each block reduced to its average color, plus a mask of the water.
     * Cached on disk after the first time.
     */
    public Bitmap[] overview() throws IOException {
        File img = new File(dir, "overview2.png"), mask = new File(dir, "water2.png");
        if (img.exists() && mask.exists()) {
            Bitmap a = android.graphics.BitmapFactory.decodeFile(img.getPath()), b = android.graphics.BitmapFactory.decodeFile(mask.getPath());
            if (a != null && b != null) return new Bitmap[]{a, b};
        }
        int[] px = new int[w * h], water = new int[w * h];
        for (Area a : areas) {
            Bitmap full = render(a);
            int W = full.getWidth();
            int[] src = new int[W * full.getHeight()];
            full.getPixels(src, 0, W, 0, 0, W, full.getHeight());
            full.recycle();
            for (int by = 0; by < a.h; by++) {
                for (int bx = 0; bx < a.w; bx++) {
                    long r = 0, g = 0, b = 0;
                    int blue = 0;
                    for (int y = 0; y < 16; y++) {
                        for (int x = 0; x < 16; x++) {
                            int c = src[(by * 16 + y) * W + bx * 16 + x];
                            int cr = (c >> 16) & 255, cg = (c >> 8) & 255, cb = c & 255;
                            r += cr; g += cg; b += cb;
                            if (cb > cr + 30 && cb > cg + 5) blue++;
                        }
                    }
                    int wx = a.x + bx, wy = a.y + by;
                    if (wx < 0 || wy < 0 || wx >= w || wy >= h) continue;
                    px[wy * w + wx] = 0xFF000000 | ((int) (r / 256) << 16) | ((int) (g / 256) << 8) | (int) (b / 256);
                    water[wy * w + wx] = blue > 150 ? 0xFFFFFFFF : 0;
                }
            }
        }
        int[] styled = stylize(px, water);
        Bitmap a = Bitmap.createBitmap(styled, w, h, Bitmap.Config.ARGB_8888), b = Bitmap.createBitmap(water, w, h, Bitmap.Config.ARGB_8888);
        try (FileOutputStream o = new FileOutputStream(img)) { a.compress(Bitmap.CompressFormat.PNG, 100, o); }
        try (FileOutputStream o = new FileOutputStream(mask)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        return new Bitmap[]{a, b};
    }
}
