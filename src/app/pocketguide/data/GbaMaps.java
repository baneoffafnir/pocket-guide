package app.pocketguide.data;

import android.content.Context;
import android.graphics.Bitmap;
import app.pocketguide.core.io.Png;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONObject;

/**
 * Draws FireRed/LeafGreen maps from the pokefirered archive: a layout's map.bin (one 16-bit entry per step: metatile
 * number and collision), each metatile two layers of 2×2 tiles (metatiles.bin), the tiles from the tileset's indexed
 * tiles.png in its own palettes (palettes/NN.pal; 0-6 from the primary tileset, 7-12 from the secondary one).
 * 16 pixels per step, like the Game Boy maps. Also sorts each step into water, grass, blocked or open for the
 * region map's overview, from the metatile behaviours.
 */
public final class GbaMaps {
    static final int PRIMARY = 640, PALS_PRIMARY = 7;

    private static final class Tileset {
        byte[][] tiles;   // 8×8 colour indices
        int[][] pals = new int[16][];
        short[] metatiles;
        int[] attrs;
    }

    private final Context c;
    private final JSONObject sets;
    private final Map<String, Tileset> cache = new HashMap<String, Tileset>();

    public GbaMaps(Context c, JSONObject tilesets) {
        this.c = c.getApplicationContext();
        this.sets = tilesets;
    }

    private byte[] bytes(String path) throws IOException {
        File f = Pret.file(c, "frlg", path);
        return Files.readAllBytes(f.toPath());
    }

    private synchronized Tileset tileset(String id) throws IOException {
        Tileset t = cache.get(id);
        if (t != null) return t;
        JSONObject s = sets.optJSONObject(id);
        if (s == null) throw new IOException("Tileset " + id);
        String dir = s.optString("dir");
        t = new Tileset();
        Png png = Png.read(bytes(dir + "/tiles.png"));
        int tw = png.w / 8, th = png.h / 8;
        t.tiles = new byte[tw * th][64];
        for (int ty = 0; ty < th; ty++)
            for (int tx = 0; tx < tw; tx++)
                for (int y = 0; y < 8; y++)
                    System.arraycopy(png.px, (ty * 8 + y) * png.w + tx * 8, t.tiles[ty * tw + tx], y * 8, 8);
        for (int i = 0; i < 16; i++) {
            File f = Pret.file(c, "frlg", String.format(java.util.Locale.ROOT, "%s/palettes/%02d.pal", dir, i));
            t.pals[i] = f.exists() ? Png.pal(Files.readAllBytes(f.toPath())) : null;
        }
        byte[] m = bytes(dir + "/metatiles.bin");
        t.metatiles = new short[m.length / 2];
        for (int i = 0; i < t.metatiles.length; i++) t.metatiles[i] = (short) ((m[i * 2] & 0xFF) | (m[i * 2 + 1] & 0xFF) << 8);
        File af = Pret.file(c, "frlg", dir + "/metatile_attributes.bin");
        if (af.exists()) {
            byte[] a = Files.readAllBytes(af.toPath());
            t.attrs = new int[a.length / 4];
            for (int i = 0; i < t.attrs.length; i++) t.attrs[i] = (a[i * 4] & 0xFF) | (a[i * 4 + 1] & 0xFF) << 8 | (a[i * 4 + 2] & 0xFF) << 16 | (a[i * 4 + 3] & 0xFF) << 24;
        } else t.attrs = new int[0];
        cache.put(id, t);
        return t;
    }

    /** A layout's steps: metatile number (bits 0-9) and collision (bits 10-11) per step. */
    public int[] layout(String path, int w, int h) throws IOException {
        byte[] b = bytes(path);
        int[] out = new int[w * h];
        for (int i = 0; i < out.length && i * 2 + 1 < b.length; i++) out[i] = (b[i * 2] & 0xFF) | (b[i * 2 + 1] & 0xFF) << 8;
        return out;
    }

    /** The map at 16 px per step. */
    public Bitmap render(int w, int h, String layoutPath, String primary, String secondary) throws IOException {
        Tileset p = tileset(primary), s = tileset(secondary);
        int[][] pals = new int[16][];
        for (int i = 0; i < 16; i++) pals[i] = i < PALS_PRIMARY ? p.pals[i] : s.pals[i];
        int back = p.pals[0] != null ? p.pals[0][0] : 0xFF000000;
        int[] steps = layout(layoutPath, w, h);
        int W = w * 16, H = h * 16;
        int[] px = new int[W * H];
        java.util.Arrays.fill(px, back);
        for (int sy = 0; sy < h; sy++) {
            for (int sx = 0; sx < w; sx++) {
                int id = steps[sy * w + sx] & 0x3FF;
                short[] mt = id < PRIMARY ? p.metatiles : s.metatiles;
                int base = (id < PRIMARY ? id : id - PRIMARY) * 8;
                if (base + 8 > mt.length) continue;
                for (int layer = 0; layer < 2; layer++) {
                    for (int q = 0; q < 4; q++) {
                        int e = mt[base + layer * 4 + q] & 0xFFFF;
                        int tile = e & 0x3FF, pal = e >> 12;
                        boolean hf = (e & 0x400) != 0, vf = (e & 0x800) != 0;
                        byte[] t = tile < PRIMARY ? (tile < p.tiles.length ? p.tiles[tile] : null) : (tile - PRIMARY < s.tiles.length ? s.tiles[tile - PRIMARY] : null);
                        int[] cp = pals[pal];
                        if (t == null || cp == null) continue;
                        int ox = sx * 16 + (q & 1) * 8, oy = sy * 16 + (q >> 1) * 8;
                        for (int y = 0; y < 8; y++) {
                            int row = (oy + y) * W + ox, srcY = (vf ? 7 - y : y) * 8;
                            for (int x = 0; x < 8; x++) {
                                int v = t[srcY + (hf ? 7 - x : x)];
                                if (v != 0) px[row + x] = cp[v];
                            }
                        }
                    }
                }
            }
        }
        return Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
    }

    /** The behaviour (bits 0-8 of its attributes) of a metatile. */
    public int behavior(String primary, String secondary, int id) throws IOException {
        Tileset t = tileset(id < PRIMARY ? primary : secondary);
        int i = id < PRIMARY ? id : id - PRIMARY;
        return i < t.attrs.length ? t.attrs[i] & 0x1FF : 0;
    }
}
