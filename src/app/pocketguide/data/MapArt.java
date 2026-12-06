package app.pocketguide.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Draws a map of the game from its original data in the pret archive: the map's block numbers (maps/*.blk), the
 * blockset (gfx/blocksets/*.bst, 4×4 tiles per block) and the tileset picture. People, items and hidden items are
 * drawn on top; trainers get a red ring, items a yellow one. FireRed/LeafGreen maps come from {@link GbaMaps}
 * with the people in their overworld pictures and palettes.
 */
public final class MapArt {
    public static final int SCALE = 2;
    private static final int[] GREEN = {0xFFE6F6D2, 0xFF8CC07A, 0xFF346856, 0xFF0B1E1A};
    private static final int[] CAVE = {0xFFF6E8D2, 0xFFC9A274, 0xFF7A5634, 0xFF22150B};
    private static final int[] INDOOR = {0xFFF8F1E4, 0xFFD6BE9C, 0xFF85694F, 0xFF261E17};
    private static final int[] SPOOKY = {0xFFEAE2F8, 0xFFA393CC, 0xFF5A4A7C, 0xFF171026};
    private static final int[] SEA = {0xFFE2F2FA, 0xFF92BCDA, 0xFF41698E, 0xFF0C1A29};

    private MapArt() {}

    public static int[] palette(String tiles) {
        if (tiles.contains("overworld") || tiles.contains("forest") || tiles.contains("plateau")) return GREEN;
        if (tiles.contains("cavern")) return CAVE;
        if (tiles.contains("cemetery")) return SPOOKY;
        if (tiles.contains("ship")) return SEA;
        return INDOOR;
    }

    /** Renders (or loads from the cache) a map. Off the main thread. Null if the files are not downloaded yet. */
    public static Bitmap render(Context c, String game, String map) {
        String side = Data.side(game);
        JSONObject m = Data.get().maps(game).optJSONObject(map);
        if (m == null || !Pret.ready(c, side)) return null;
        File cache = new File(c.getCacheDir(), "maps/" + side + "_" + map + (side.equals("frlg") ? "_v3.png" : "_v2.png"));
        if (cache.exists()) {
            Bitmap b = BitmapFactory.decodeFile(cache.getPath());
            if (b != null) return b;
        }
        try {
            Bitmap b = side.equals("frlg") ? drawGba(c, m) : draw(c, side, m);
            if (b == null) return null;
            cache.getParentFile().mkdirs();
            try (FileOutputStream o = new FileOutputStream(cache)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            return b;
        } catch (IOException | RuntimeException e) {
            android.util.Log.w("dex", "Karte " + map, e);
            return null;
        }
    }

    private static GbaMaps gbaMaps;

    /** A FireRed/LeafGreen map: tiles from GbaMaps, then people, items (red and yellow rings) and hidden items. */
    private static Bitmap drawGba(Context c, JSONObject m) throws IOException {
        JSONObject world = Data.get().pack("firered").optJSONObject("world");
        synchronized (MapArt.class) { if (gbaMaps == null) gbaMaps = new GbaMaps(c, world.optJSONObject("tilesets")); }
        int w = m.optInt("w"), h = m.optInt("h");
        Bitmap base = gbaMaps.render(w, h, m.optString("layout"), m.optString("primary"), m.optString("secondary"));
        Bitmap out = Bitmap.createScaledBitmap(base, base.getWidth() * SCALE, base.getHeight() * SCALE, false);
        base.recycle();
        out = out.copy(Bitmap.Config.ARGB_8888, true);
        Canvas cv = new Canvas(out);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3f);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint pix = new Paint();
        pix.setFilterBitmap(false);
        JSONObject gfx = world.optJSONObject("objgfx");
        java.util.Map<String, Bitmap> pics = new java.util.HashMap<String, Bitmap>();
        JSONArray objs = m.optJSONArray("objs");
        for (int i = 0; objs != null && i < objs.length(); i++) {
            JSONObject ob = objs.optJSONObject(i);
            float x = ob.optInt("x") * 16 * SCALE, y = ob.optInt("y") * 16 * SCALE;
            float cx = x + 8 * SCALE, cy = y + 8 * SCALE;
            boolean trainer = ob.has("t"), item = ob.has("item");
            if (trainer || item) {
                fill.setColor(trainer ? 0x55E3350D : 0x55F5C518);
                cv.drawCircle(cx, cy, 13 * SCALE, fill);
                ring.setColor(trainer ? 0xFFE3350D : 0xFFF5C518);
                cv.drawCircle(cx, cy, 13 * SCALE, ring);
            }
            String g = ob.optString("g");
            if (!pics.containsKey(g)) pics.put(g, objectPicture(c, gfx == null ? null : gfx.optJSONArray(g)));
            Bitmap sp = pics.get(g);
            if (sp == null) continue;
            // the picture stands on its step: its feet on the step's bottom, centred
            float pw = sp.getWidth() * SCALE, ph = sp.getHeight() * SCALE;
            cv.drawBitmap(sp, null, new RectF(cx - pw / 2, y + 16 * SCALE - ph, cx + pw / 2, y + 16 * SCALE), pix);
        }
        JSONArray hid = m.optJSONArray("hidden");
        for (int i = 0; hid != null && i < hid.length(); i++) {
            JSONArray hi = hid.optJSONArray(i);
            float cx = hi.optInt(0) * 16 * SCALE + 8 * SCALE, cy = hi.optInt(1) * 16 * SCALE + 8 * SCALE;
            fill.setColor(0x66FFFFFF);
            cv.drawCircle(cx, cy, 9 * SCALE, fill);
            ring.setColor(0xCCF5C518);
            ring.setPathEffect(new android.graphics.DashPathEffect(new float[]{6, 5}, 0));
            cv.drawCircle(cx, cy, 9 * SCALE, ring);
            ring.setPathEffect(null);
            fill.setColor(0xFFF5C518);
            cv.drawCircle(cx, cy, 2.5f * SCALE, fill);
        }
        return out;
    }

    /** The first frame (facing down) of an overworld picture: [png, pal, width, height]. */
    private static Bitmap objectPicture(Context c, JSONArray g) {
        if (g == null) return null;
        try {
            app.pocketguide.core.io.Png png = app.pocketguide.core.io.Png.read(Files.readAllBytes(Pret.file(c, "frlg", g.optString(0)).toPath()));
            int[] pal = app.pocketguide.core.io.Png.pal(Files.readAllBytes(Pret.file(c, "frlg", g.optString(1)).toPath()));
            int fw = Math.min(g.optInt(2), png.w), fh = Math.min(g.optInt(3), png.h);
            int[] all = png.argb(pal, true), px = new int[fw * fh];
            for (int y = 0; y < fh; y++) System.arraycopy(all, y * png.w, px, y * fw, fw);
            return Bitmap.createBitmap(px, fw, fh, Bitmap.Config.ARGB_8888);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Bitmap draw(Context c, String side, JSONObject m) throws IOException {
        int w = m.optInt("w"), h = m.optInt("h");
        if (w <= 0 || h <= 0) return null;
        String tilesPath = m.optString("tiles");
        int[] pal = palette(tilesPath);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        Bitmap ts = BitmapFactory.decodeFile(Pret.file(c, side, tilesPath).getPath(), o);
        byte[] bst = Files.readAllBytes(Pret.file(c, side, m.optString("blocks")).toPath());
        byte[] blk = Files.readAllBytes(Pret.file(c, side, m.optString("blk")).toPath());
        if (ts == null) return null;
        int tw = ts.getWidth() / 8, tcount = tw * (ts.getHeight() / 8);
        int[] tpx = new int[ts.getWidth() * ts.getHeight()];
        ts.getPixels(tpx, 0, ts.getWidth(), 0, 0, ts.getWidth(), ts.getHeight());
        int W = w * 32, H = h * 32;
        int[] px = new int[W * H];
        for (int by = 0; by < h; by++) {
            for (int bx = 0; bx < w; bx++) {
                int bi = by * w + bx;
                int block = bi < blk.length ? blk[bi] & 0xFF : 0;
                for (int ty = 0; ty < 4; ty++) {
                    for (int tx = 0; tx < 4; tx++) {
                        int ti = block * 16 + ty * 4 + tx;
                        int tile = ti < bst.length ? bst[ti] & 0xFF : 0;
                        if (tile >= tcount) tile = 0;
                        int sx = (tile % tw) * 8, sy = (tile / tw) * 8;
                        for (int y = 0; y < 8; y++) {
                            for (int x = 0; x < 8; x++) {
                                int g = tpx[(sy + y) * ts.getWidth() + sx + x] & 0xFF;
                                int shade = g >= 0xC0 ? 0 : g >= 0x80 ? 1 : g >= 0x40 ? 2 : 3;
                                px[(by * 32 + ty * 8 + y) * W + bx * 32 + tx * 8 + x] = pal[shade];
                            }
                        }
                    }
                }
            }
        }
        Bitmap base = Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
        Bitmap out = Bitmap.createScaledBitmap(base, W * SCALE, H * SCALE, false);
        base.recycle();
        out = out.copy(Bitmap.Config.ARGB_8888, true);
        Canvas cv = new Canvas(out);
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3f);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint pix = new Paint();
        pix.setFilterBitmap(false);
        JSONArray objs = m.optJSONArray("objs");
        int[] spal = {0, 0xFFE8E0D0, 0xFF8A6A58, 0xFF181010};
        for (int i = 0; objs != null && i < objs.length(); i++) {
            JSONObject ob = objs.optJSONObject(i);
            float x = ob.optInt("x") * 16 * SCALE, y = ob.optInt("y") * 16 * SCALE;
            float cx = x + 8 * SCALE, cy = y + 8 * SCALE;
            boolean trainer = ob.has("t"), item = ob.has("item"), mon = ob.has("mon");
            if (trainer || item || mon) {
                fill.setColor(trainer ? 0x55E3350D : mon ? 0x553FA9F5 : 0x55F5C518);
                cv.drawCircle(cx, cy, 13 * SCALE, fill);
                ring.setColor(trainer ? 0xFFE3350D : mon ? 0xFF3FA9F5 : 0xFFF5C518);
                cv.drawCircle(cx, cy, 13 * SCALE, ring);
            }
            String s = ob.optString("s");
            if (s.isEmpty()) continue;
            Bitmap sp = Sprites.gb(Pret.file(c, side, s), spal, true, 1);
            if (sp == null) continue;
            int fh = Math.min(16, sp.getHeight());
            cv.drawBitmap(sp, new Rect(0, 0, Math.min(16, sp.getWidth()), fh), new RectF(x, y - 4 * SCALE, x + 16 * SCALE, y - 4 * SCALE + fh * SCALE), pix);
        }
        JSONArray hid = m.optJSONArray("hidden");
        for (int i = 0; hid != null && i < hid.length(); i++) {
            JSONArray hi = hid.optJSONArray(i);
            float cx = hi.optInt(0) * 16 * SCALE + 8 * SCALE, cy = hi.optInt(1) * 16 * SCALE + 8 * SCALE;
            fill.setColor(0x66FFFFFF);
            cv.drawCircle(cx, cy, 9 * SCALE, fill);
            ring.setColor(0xCCF5C518);
            ring.setPathEffect(new android.graphics.DashPathEffect(new float[]{6, 5}, 0));
            cv.drawCircle(cx, cy, 9 * SCALE, ring);
            ring.setPathEffect(null);
            fill.setColor(0xFFF5C518);
            cv.drawCircle(cx, cy, 2.5f * SCALE, fill);
        }
        return out;
    }
}
