package app.pocketguide.data;

import android.content.Context;
import app.pocketguide.core.io.TarGz;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.JSONObject;

/**
 * The game's own graphics and sound sources, from the pret disassemblies on GitHub (pinned commits). They are not
 * part of the app: it downloads the source archive once (about 1 MB each for Red/Blue and Yellow, 8.6 MB for
 * FireRed/LeafGreen) and keeps only what it shows or plays.
 */
public final class Pret {
    public interface Progress { void update(String what, float done); }

    private Pret() {}

    public static File dir(Context c, String side) { return new File(c.getFilesDir(), "pret/" + side); }

    /** The pinned archive of a side ("rb", "y", "frlg", "gs", "c"), from whichever pack names it. */
    private static JSONObject info(String side) {
        for (String g : new String[]{"red", "firered", "gold"}) {
            JSONObject p = Data.get().pack(g).optJSONObject("pret").optJSONObject(side);
            if (p != null) return p;
        }
        throw new IllegalArgumentException(side);
    }

    private static String sha(String side) { return info(side).optString("sha"); }

    private static String repo(String side) { return info(side).optString("repo"); }

    public static boolean ready(Context c, String side) {
        File m = new File(dir(c, side), ".sha");
        try { return m.exists() && new String(Files.readAllBytes(m.toPath()), StandardCharsets.UTF_8).equals(sha(side)); }
        catch (IOException e) { return false; }
    }

    /** Every archive the app plays and draws from, in download order. */
    public static final String[] SIDES = {"rb", "y", "frlg", "gs", "c"};

    public static boolean allReady(Context c) {
        for (String s : SIDES) if (!ready(c, s)) return false;
        return true;
    }

    public static boolean want(String p) {
        return (p.startsWith("audio/") && p.endsWith(".asm"))
            || (p.startsWith("gfx/tilesets/") && p.endsWith(".png"))
            || (p.startsWith("gfx/blocksets/") && p.endsWith(".bst"))
            || (p.startsWith("maps/") && p.endsWith(".blk"))
            || (p.startsWith("gfx/sprites/") && p.endsWith(".png"))
            || (p.startsWith("gfx/pokemon/front/") && p.endsWith(".png"))
            || (p.startsWith("gfx/trainers/") && p.endsWith(".png"))
            || (p.startsWith("gfx/town_map/") && (p.endsWith(".png") || p.endsWith(".rle")))
            // FireRed/LeafGreen: music and cries, tilesets and map layouts, Pokémon, trainers, people, the town map
            || (p.startsWith("sound/") && (p.endsWith(".mid") || p.endsWith(".wav") || p.endsWith(".pcm") || p.endsWith(".inc") || p.endsWith(".cfg")))
            || (p.startsWith("data/tilesets/") && (p.endsWith(".png") || p.endsWith(".pal") || p.endsWith(".bin")))
            || (p.startsWith("data/layouts/") && p.endsWith(".bin"))
            || (p.startsWith("graphics/pokemon/") && (p.endsWith("/front.png") || p.endsWith("/front_def.png") || p.endsWith(".pal")))
            || (p.startsWith("graphics/trainers/") && (p.endsWith("_front_pic.png") || p.endsWith(".pal")))
            || (p.startsWith("graphics/object_events/") && (p.endsWith(".png") || p.endsWith(".pal")))
            || (p.startsWith("graphics/region_map/") && (p.endsWith(".png") || p.endsWith(".pal") || p.endsWith(".bin")))
            // Gold/Silver/Crystal: Pokémon pictures (Gold and Silver have their own), tileset colours, the Pokégear's map
            || (p.startsWith("gfx/pokemon/") && (p.endsWith("/front.png") || p.endsWith("/front_gold.png") || p.endsWith("/front_silver.png") || p.endsWith(".pal")))
            || (p.startsWith("gfx/tilesets/") && (p.endsWith(".pal") || p.endsWith("_palette_map.asm")))
            || (p.startsWith("gfx/pokegear/") && p.endsWith(".png"));
    }

    /** Downloads and unpacks one archive. Blocks. */
    public static void fetch(Context c, final String side, final Progress progress) throws IOException {
        if (ready(c, side)) return;
        final File tmp = new File(c.getFilesDir(), "pret/" + side + ".new");
        deleteTree(tmp);
        tmp.mkdirs();
        URL url = new URL("https://codeload.github.com/pret/" + repo(side) + "/tar.gz/" + sha(side));
        HttpURLConnection h = (HttpURLConnection) url.openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        h.setRequestProperty("User-Agent", "PocketGuide");
        final long total = Math.max(1, h.getContentLengthLong() > 0 ? h.getContentLengthLong()
            : "frlg".equals(side) ? 8_600_000 : "c".equals(side) ? 2_400_000 : "gs".equals(side) ? 1_900_000 : 1_300_000);
        final long[] got = {0};
        try (InputStream raw = h.getInputStream()) {
            InputStream counting = new java.io.FilterInputStream(raw) {
                @Override public int read(byte[] b, int off, int len) throws IOException {
                    int n = super.read(b, off, len);
                    if (n > 0) { got[0] += n; if (progress != null) progress.update(side, Math.min(1f, got[0] / (float) total)); }
                    return n;
                }
            };
            TarGz.read(counting, new TarGz.Visitor() {
                @Override public boolean want(String p) { return Pret.want(p); }
                @Override public void file(String p, byte[] d) throws IOException {
                    File f = new File(tmp, p);
                    f.getParentFile().mkdirs();
                    try (FileOutputStream o = new FileOutputStream(f)) { o.write(d); }
                }
            });
        } finally {
            h.disconnect();
        }
        try (FileOutputStream o = new FileOutputStream(new File(tmp, ".sha"))) { o.write(sha(side).getBytes(StandardCharsets.UTF_8)); }
        File d = dir(c, side);
        deleteTree(d);
        if (!tmp.renameTo(d)) throw new IOException("Konnte Dateien nicht ablegen");
    }

    public static void deleteTree(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File x : k) deleteTree(x);
        f.delete();
    }

    public static File file(Context c, String side, String path) {
        File f = new File(dir(c, side), path);
        if (f.exists()) return f;
        File o = new File(dir(c, "rb"), path);
        return o.exists() ? o : f;
    }
}
