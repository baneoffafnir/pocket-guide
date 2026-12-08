package app.pocketguide.data;

import android.content.Context;
import java.io.File;

/**
 * What the app keeps on the device, by part: the pret archives (music, maps, original sprites), Pokémon pictures,
 * item pictures, box art and the rendered map cache. Sizes are counted on a background thread; every part but the
 * pret archives can be deleted and comes back on demand.
 */
public final class Storage {
    public enum Part { PRET, SPRITES, ITEMS, COVERS, MAPS }

    private Storage() {}

    /** The folders of a part. */
    public static File[] dirs(Context c, Part p) {
        switch (p) {
            case PRET: return new File[] {new File(c.getFilesDir(), "pret")};
            case SPRITES: return new File[] {new File(c.getFilesDir(), "sprites")};
            case ITEMS: return new File[] {new File(c.getFilesDir(), "items")};
            case COVERS: return new File[] {new File(c.getFilesDir(), "covers")};
            default: return new File[] {new File(c.getCacheDir(), "maps")};
        }
    }

    /** Bytes a part takes. Call off the main thread. */
    public static long size(Context c, Part p) {
        long n = 0;
        for (File d : dirs(c, p)) n += size(d);
        return n;
    }

    private static long size(File f) {
        File[] k = f.listFiles();
        if (k == null) return f.isFile() ? f.length() : 0;
        long n = 0;
        for (File x : k) n += size(x);
        return n;
    }

    /** Deletes a part's files (not the pret archives: SetupScreen downloads those again). Call off the main thread. */
    public static void clear(Context c, Part p) {
        for (File d : dirs(c, p)) Pret.deleteTree(d);
        if (p == Part.SPRITES || p == Part.ITEMS || p == Part.COVERS) Sprites.forget();
    }

    /** "12.3 MB", "640 KB". */
    public static String format(long bytes) {
        if (bytes < 1024 * 1024) return Math.max(bytes > 0 ? 1 : 0, Math.round(bytes / 1024f)) + " KB";
        return String.format(L.lang().equals("de") ? java.util.Locale.GERMANY : java.util.Locale.ROOT, bytes < 100L * 1024 * 1024 ? "%.1f MB" : "%.0f MB", bytes / (1024f * 1024f));
    }
}
