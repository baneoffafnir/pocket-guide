package app.pocketguide.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import app.pocketguide.core.io.Png;
import app.pocketguide.ui.kit.Ui;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;

/**
 * Pokémon pictures. Animated and static ones (Black/White style) and the official artwork come from the PokeAPI
 * sprites repository (pinned commit) and are kept on disk; the original Game Boy sprites come from the pret archive.
 */
public final class Sprites {
    /**
     * HD: smooth 512 px renders (Pokémon HOME), the Pokédex entry; THUMB: the same render at 256 px for lists and
     * tiles, so every picture of a Pokémon looks alike; ANIM and STATIC: Black/White pixel sprites (fallbacks).
     */
    public enum Kind { HD, THUMB, ANIM, STATIC, ART, GB_RB, GB_Y, GBA, GBA_SHINY, GBC_GOLD, GBC_SILVER, GBC_CRYSTAL }

    private static final String BASE = "https://raw.githubusercontent.com/PokeAPI/sprites/0d6e185f8fae244c5b0defb4d0e5b9aca4db9ed1/sprites/pokemon/";
    /** Item pictures, same commit: smooth Dream World artwork where there is one, else the small bag icon. */
    private static final String ITEMS = "https://raw.githubusercontent.com/PokeAPI/sprites/0d6e185f8fae244c5b0defb4d0e5b9aca4db9ed1/sprites/items/";
    /** Box art of the editions: libretro-thumbnails (pinned commit), loaded at runtime like the sprites. */
    private static final String COVERS = "https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_Game_Boy/f033af49af2d9761d6821aff479bb0ba5feea5e3/Named_Boxarts/";
    /** The same for Game Boy Color games, named with a "gbc:" prefix in games.json. */
    private static final String COVERS_GBC = "https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_Game_Boy_Color/0931985ba8a3a9f38fb87f006611a13dc094260f/Named_Boxarts/";
    /** The same for Game Boy Advance games, named with a "gba:" prefix in games.json. */
    private static final String COVERS_GBA = "https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_Game_Boy_Advance/23b8665408e767fd3220bfb83fd5ad8dfe1a9aa1/Named_Boxarts/";
    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>((int) Math.min(64L << 20, Runtime.getRuntime().maxMemory() / 5)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final ExecutorService POOL = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() {
        @Override public boolean offer(Runnable r) { return super.offerFirst(r); }   // newest request first: what is on screen
    });
    private static final ExecutorService QUIET = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Context app;

    private Sprites() {}

    /** Forgets the pictures held in memory (after their files were deleted in Settings). */
    public static void forget() { MEM.evictAll(); }

    public static void init(Context c) { app = c.getApplicationContext(); }

    public static String url(Kind k, int no) {
        switch (k) {
            case HD: case THUMB: return BASE + "other/home/" + no + ".png";
            case ANIM: return BASE + "versions/generation-v/black-white/animated/" + no + ".gif";
            case STATIC: return BASE + "versions/generation-v/black-white/" + no + ".png";
            default: return BASE + "other/official-artwork/" + no + ".png";
        }
    }

    public static File file(Kind k, int no) {
        if (k == Kind.THUMB) k = Kind.HD;   // one file, two sizes in memory
        File d = new File(app.getFilesDir(), "sprites");
        d.mkdirs();
        return new File(d, k.name().toLowerCase(java.util.Locale.ROOT) + "_" + no + (k == Kind.ANIM ? ".gif" : ".png"));
    }

    /** Downloads one picture unless it is already on disk. Blocks. Returns null when offline. */
    public static File fetch(Kind k, int no) { return download(url(k, no), file(k, no)); }

    private static File download(String url, File f) {
        if (f.exists() && f.length() > 0) return f;
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(20000);
            if (h.getResponseCode() != 200) return null;
            File tmp = new File(f.getPath() + ".part");
            try (InputStream in = h.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            }
            return tmp.renameTo(f) ? f : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Shows a Pokémon in v. Animated pictures start playing; pixel sprites stay sharp. */
    public static void into(final ImageView v, final int no, final Kind kind) {
        final String key = kind + ":" + no;
        v.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null && kind != Kind.ANIM) { show(v, new BitmapDrawable(v.getResources(), hit), kind, false); return; }
        // the entry opens with the list's smaller copy of the same render: the switch to the full size is invisible
        Bitmap thumb = kind == Kind.HD ? MEM.get(Kind.THUMB + ":" + no) : null;
        final boolean quiet = thumb != null;
        if (thumb != null) show(v, new BitmapDrawable(v.getResources(), thumb), kind, false);
        else v.setImageDrawable(null);
        POOL.execute(new Runnable() {
            @Override public void run() {
                Drawable d = load(kind, no, v.getContext());
                if (d == null && (kind == Kind.HD || kind == Kind.THUMB)) d = load(Kind.ANIM, no, v.getContext());
                if (d == null && (kind == Kind.ANIM || kind == Kind.HD || kind == Kind.THUMB)) d = load(Kind.STATIC, no, v.getContext());
                final Drawable fd = d;
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (!key.equals(v.getTag()) || fd == null) return;
                        show(v, fd, kind, !quiet);
                    }
                });
            }
        });
    }

    private static void show(ImageView v, Drawable d, Kind kind, boolean fade) {
        if (d instanceof BitmapDrawable) ((BitmapDrawable) d).setFilterBitmap(kind == Kind.ART || kind == Kind.HD || kind == Kind.THUMB);
        v.setImageDrawable(d);
        if (d instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) d).start();
        if (fade) {
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(Ui.ms(260)).start();
        }
    }

    public static Drawable load(Kind kind, int no, Context c) {
        String key = kind + ":" + no;
        try {
            if (kind == Kind.GB_RB || kind == Kind.GB_Y) {
                Bitmap b = gb(Pret.file(c, kind == Kind.GB_Y ? "y" : "rb", "gfx/pokemon/front/" + stem(no) + ".png"),
                    palette(Data.get().primaryColor(no)), true, 4);
                if (b == null) return null;
                MEM.put(key, b);
                return new BitmapDrawable(c.getResources(), b);
            }
            if (kind == Kind.GBC_GOLD || kind == Kind.GBC_SILVER || kind == Kind.GBC_CRYSTAL) {
                String dir = "gfx/pokemon/" + Data.get().mon(no).optString("gfx") + "/";
                Bitmap b = gbc(kind == Kind.GBC_CRYSTAL ? Pret.file(c, "c", dir + "front.png")
                    : Pret.file(c, "gs", dir + (kind == Kind.GBC_GOLD ? "front_gold.png" : "front_silver.png")), 4);
                if (b == null) return null;
                MEM.put(key, b);
                return new BitmapDrawable(c.getResources(), b);
            }
            if (kind == Kind.GBA || kind == Kind.GBA_SHINY) {
                Bitmap b = gba(c, no, kind == Kind.GBA_SHINY, 3);
                if (b == null) return null;
                MEM.put(key, b);
                return new BitmapDrawable(c.getResources(), b);
            }
            File f = fetch(kind, no);
            if (f == null) return null;
            if (kind == Kind.ANIM) {
                Drawable d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(f), new ImageDecoder.OnHeaderDecodedListener() {
                    @Override public void onHeaderDecoded(ImageDecoder dec, ImageDecoder.ImageInfo info, ImageDecoder.Source s) {
                        dec.setTargetSize(info.getSize().getWidth() * 3, info.getSize().getHeight() * 3);
                    }
                });
                return d;
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            if (kind == Kind.THUMB) o.inSampleSize = 2;
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
            if (b == null) return null;
            if (kind == Kind.STATIC) b = Bitmap.createScaledBitmap(b, b.getWidth() * 2, b.getHeight() * 2, false);
            MEM.put(key, b);
            return new BitmapDrawable(c.getResources(), b);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** The name of a Pokémon's picture in pret: "nidoranf", "mrmime". */
    public static String stem(int no) {
        String en = Data.get().mon(no).optString("en").toLowerCase(java.util.Locale.ROOT).replace("♀", "f").replace("♂", "m");
        return en.replaceAll("[^a-z0-9]", "");
    }

    /** A FireRed/LeafGreen front sprite from the pret archive in its normal or shiny palette, scaled up crisply. */
    public static Bitmap gba(Context c, int no, boolean shiny, int scale) throws IOException {
        JSONArray g = Data.get().mon(no) == null ? null : Data.get().mon(no).optJSONArray("gfx");
        if (g == null) return null;
        File f = Pret.file(c, "frlg", g.optString(0)), p = Pret.file(c, "frlg", g.optString(shiny ? 2 : 1));
        if (!f.exists() || !p.exists()) return null;
        Png png = Png.read(java.nio.file.Files.readAllBytes(f.toPath()));
        int[] pal = Png.pal(java.nio.file.Files.readAllBytes(p.toPath()));
        int h = Math.min(png.h, png.w);   // Deoxys and others keep their animation frames below each other: the first one
        int[] px = png.argb(pal, true);
        Bitmap out = Bitmap.createBitmap(px, png.w, png.h, Bitmap.Config.ARGB_8888);
        if (h < png.h) out = Bitmap.createBitmap(out, 0, 0, png.w, h);
        return scale > 1 ? Bitmap.createScaledBitmap(out, out.getWidth() * scale, out.getHeight() * scale, false) : out;
    }

    /** Four shades of a color: light background, two tones, near-black ink. */
    public static int[] palette(int color) {
        return new int[]{0xFFF8F8F0, Ui.mix(color, 0xFFFFFFFF, 0.35f), Ui.darker(color, 0.25f), 0xFF101018};
    }

    /**
     * A Gold/Silver/Crystal picture: the PNG carries the Game Boy Color palette; Crystal's is a strip of animation
     * frames (the first one is the picture). The white background becomes transparent, the pixels stay sharp.
     */
    public static Bitmap gbc(File f, int scale) {
        if (!f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        Bitmap src = BitmapFactory.decodeFile(f.getPath(), o);
        if (src == null) return null;
        int w = src.getWidth(), h = Math.min(src.getHeight(), w);
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) if ((px[i] & 0xFFFFFF) == 0xFFFFFF) px[i] = 0;
        Bitmap out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        return Bitmap.createScaledBitmap(out, w * scale, h * scale, false);
    }

    /** Decodes a 2-bit Game Boy picture from pret, maps its four grays to a palette and scales it up crisply. */
    public static Bitmap gb(File f, int[] pal, boolean clearWhite, int scale) {
        if (!f.exists()) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        Bitmap src = BitmapFactory.decodeFile(f.getPath(), o);
        if (src == null) return null;
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) {
            int g = px[i] & 0xFF;
            int shade = g >= 0xC0 ? 0 : g >= 0x80 ? 1 : g >= 0x40 ? 2 : 3;
            px[i] = clearWhite && shade == 0 ? 0 : pal[shade];
        }
        Bitmap out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        return scale > 1 ? Bitmap.createScaledBitmap(out, w * scale, h * scale, false) : out;
    }

    /**
     * An item's picture by its PokeAPI name ("poke-ball"). hd: the smooth Dream World artwork (90 px); otherwise, or
     * when that fails, the bag icon (30 px), scaled up without blurring.
     */
    public static void item(final ImageView v, final String slug, final boolean hd) {
        final String key = "I:" + slug;
        v.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null) { showItem(v, hit, PIXEL.contains(key), false); return; }
        v.setImageDrawable(null);
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Bitmap b = itemBitmap(slug, hd, key);
                if (b != null) MEM.put(key, b);
                MAIN.post(new Runnable() {
                    @Override public void run() { if (b != null && key.equals(v.getTag())) showItem(v, b, PIXEL.contains(key), true); }
                });
            }
        });
    }

    /** Keys of item pictures that are pixel icons: drawn without smoothing. */
    private static final java.util.Set<String> PIXEL = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    private static Bitmap itemBitmap(String slug, boolean hd, String key) {
        File f = itemFile(slug, hd);
        Bitmap b = f == null ? null : BitmapFactory.decodeFile(f.getPath());
        if (b == null) return null;
        if (f.getName().startsWith("hd_")) return b;
        // no artwork: the small bag icon, smoothed with Scale2x twice (round edges instead of stairs), then shown
        // filtered like the artwork, so it does not stand out as a block of pixels
        return scale2x(scale2x(b));
    }

    /** The item's picture file: the Dream World artwork if there is one, else the bag icon. Downloads once. */
    private static File itemFile(String slug, boolean hd) {
        File d = new File(app.getFilesDir(), "items");
        d.mkdirs();
        File f = hd ? download(ITEMS + "dream-world/" + slug + ".png", new File(d, "hd_" + slug + ".png")) : null;
        if (f != null) return f;
        return download(ITEMS + slug + ".png", new File(d, slug + ".png"));
    }

    /** Loads the pictures of these items in the background, so the item dial shows them at once. */
    public static void prefetchItems(final java.util.List<org.json.JSONObject> items) {
        QUIET.execute(new Runnable() {
            @Override public void run() {
                for (org.json.JSONObject it : items) {
                    String slug = it.optString("img");
                    if (!slug.isEmpty() && !it.optString("cat").equals("tm") && !it.optString("cat").equals("hm")) itemFile(slug, it.optBoolean("hd"));
                }
            }
        });
    }

    /** Scale2x (EPX): doubles a pixel picture and rounds its diagonal edges. */
    static Bitmap scale2x(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight();
        int[] p = new int[w * h], o = new int[w * h * 4];
        src.getPixels(p, 0, w, 0, 0, w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int e = p[y * w + x];
                int b = y > 0 ? p[(y - 1) * w + x] : e, hh = y < h - 1 ? p[(y + 1) * w + x] : e;
                int d = x > 0 ? p[y * w + x - 1] : e, f = x < w - 1 ? p[y * w + x + 1] : e;
                int e0 = e, e1 = e, e2 = e, e3 = e;
                if (b != hh && d != f) {
                    if (d == b) e0 = d;
                    if (b == f) e1 = f;
                    if (d == hh) e2 = d;
                    if (hh == f) e3 = f;
                }
                int i = (2 * y) * (2 * w) + 2 * x;
                o[i] = e0; o[i + 1] = e1; o[i + 2 * w] = e2; o[i + 2 * w + 1] = e3;
            }
        }
        return Bitmap.createBitmap(o, 2 * w, 2 * h, Bitmap.Config.ARGB_8888);
    }

    private static void showItem(ImageView v, Bitmap b, boolean pixel, boolean fade) {
        BitmapDrawable d = new BitmapDrawable(v.getResources(), b);
        d.setFilterBitmap(!pixel);
        v.setImageDrawable(d);
        if (fade) {
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(Ui.ms(220)).start();
        }
    }

    /** The box art of an edition, by its libretro name ("Pokemon - Rote Edition (Germany) (SGB Enhanced)", "gbc:...", "gba:..."). */
    public static void cover(final ImageView v, final String name) {
        final String key = "C:" + name;
        v.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null) { v.setImageBitmap(hit); return; }
        v.setImageDrawable(null);
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    File d = new File(app.getFilesDir(), "covers");
                    d.mkdirs();
                    boolean gba = name.startsWith("gba:"), gbc = name.startsWith("gbc:");
                    String n = gba || gbc ? name.substring(4) : name;
                    File f = download((gba ? COVERS_GBA : gbc ? COVERS_GBC : COVERS) + java.net.URLEncoder.encode(n + ".png", "UTF-8").replace("+", "%20"),
                        new File(d, name.replaceAll("[^A-Za-z0-9]+", "_") + ".png"));
                    if (f != null) b = BitmapFactory.decodeFile(f.getPath());
                } catch (IOException | RuntimeException ignored) {
                    // offline: the cartridge keeps its plain label
                }
                final Bitmap fb = b;
                if (fb != null) MEM.put(key, fb);
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (fb == null || !key.equals(v.getTag())) return;
                        v.setImageBitmap(fb);
                        v.setAlpha(0f);
                        v.animate().alpha(1f).setDuration(Ui.ms(260)).start();
                    }
                });
            }
        });
    }

    /** A FireRed/LeafGreen trainer's picture: [png, pal] in the pret archive, scaled up crisply. */
    public static void trainerGba(final ImageView v, final JSONArray pic) {
        final String key = "TG:" + pic.optString(0);
        v.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null) { v.setImageBitmap(hit); return; }
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    Png png = Png.read(java.nio.file.Files.readAllBytes(Pret.file(v.getContext(), "frlg", pic.optString(0)).toPath()));
                    int[] pal = Png.pal(java.nio.file.Files.readAllBytes(Pret.file(v.getContext(), "frlg", pic.optString(1)).toPath()));
                    int h = Math.min(png.w, png.h);
                    Bitmap full = Bitmap.createBitmap(png.argb(pal, true), png.w, png.h, Bitmap.Config.ARGB_8888);
                    b = Bitmap.createScaledBitmap(Bitmap.createBitmap(full, 0, 0, png.w, h), png.w * 2, h * 2, false);
                } catch (IOException | RuntimeException ignored) {}
                final Bitmap fb = b;
                if (fb != null) MEM.put(key, fb);
                MAIN.post(new Runnable() {
                    @Override public void run() { if (key.equals(v.getTag()) && fb != null) { v.setImageBitmap(fb); v.setAlpha(0f); v.animate().alpha(1f).setDuration(Ui.ms(240)).start(); } }
                });
            }
        });
    }

    /** A trainer's Game Boy picture. */
    public static void trainer(final ImageView v, final String side, final String cls, final int color) {
        final String key = "T:" + side + cls;
        v.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null) { v.setImageBitmap(hit); return; }
        POOL.execute(new Runnable() {
            @Override public void run() {
                String name = cls.toLowerCase(java.util.Locale.ROOT).replace("_", "");
                String[] tries = {name, name.replace("jrtrainer", "jr.trainer"), name.replace("ltsurge", "lt.surge"),
                    name.replace("profoak", "prof.oak"), name.replace("psychictr", "psychic"), name.replace("unusedjuggler", "juggler")};
                Bitmap b = null;
                for (String t : tries) {
                    b = gb(Pret.file(v.getContext(), side, "gfx/trainers/" + t + ".png"), palette(color), true, 3);
                    if (b != null) break;
                }
                final Bitmap fb = b;
                if (fb != null) MEM.put(key, fb);
                MAIN.post(new Runnable() {
                    @Override public void run() { if (key.equals(v.getTag()) && fb != null) { v.setImageBitmap(fb); v.setAlpha(0f); v.animate().alpha(1f).setDuration(Ui.ms(240)).start(); } }
                });
            }
        });
    }

    /** A Gold/Silver/Crystal trainer picture in its own Game Boy Color colours (path in the pret archive). */
    public static void trainerGbc(final ImageView v, final String side, final String path) {
        final String key = "TC:" + side + path;
        v.setTag(key);
        Bitmap hit = MEM.get(key);
        if (hit != null) { v.setImageBitmap(hit); return; }
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Bitmap b = gbc(Pret.file(v.getContext(), side, path), 3);
                if (b != null) MEM.put(key, b);
                MAIN.post(new Runnable() {
                    @Override public void run() { if (key.equals(v.getTag()) && b != null) { v.setImageBitmap(b); v.setAlpha(0f); v.animate().alpha(1f).setDuration(Ui.ms(240)).start(); } }
                });
            }
        });
    }

    /** Fills the disk cache with every picture in the background, so the Pokédex also works offline. */
    public static void prefetchAll(final int[] nos, final Runnable done) {
        QUIET.execute(new Runnable() {
            @Override public void run() {
                for (int i : nos) { fetch(Kind.STATIC, i); fetch(Kind.ANIM, i); fetch(Kind.HD, i); }
                for (String g : new String[]{"red", "firered", "gold"}) {   // and every item picture of every pack
                    org.json.JSONArray all = Data.get().pack(g).optJSONArray("items");
                    for (int k = 0; all != null && k < all.length(); k++) {
                        org.json.JSONObject it = all.optJSONObject(k);
                        if (!it.optString("cat").equals("tm") && !it.optString("cat").equals("hm")) itemFile(it.optString("img"), it.optBoolean("hd"));
                    }
                }
                if (done != null) MAIN.post(done);
            }
        });
    }

    public static int cached(int[] nos) {
        int n = 0;
        for (int i : nos) if (file(Kind.ANIM, i).exists()) n++;
        return n;
    }
}
