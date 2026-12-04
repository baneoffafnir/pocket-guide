package app.pocketguide.data;

import android.content.Context;
import android.content.SharedPreferences;

/** The app's settings and progress (one SharedPreferences file). */
public final class Prefs {
    private Prefs() {}

    public static SharedPreferences of(Context c) { return c.getApplicationContext().getSharedPreferences("pocketguide", Context.MODE_PRIVATE); }

    /** Index of the last finished walkthrough chapter for a game, -1 if none. */
    public static int chapter(Context c, String game) { return of(c).getInt("chapter_" + game, -1); }

    public static void chapter(Context c, String game, int idx) { of(c).edit().putInt("chapter_" + game, idx).apply(); }

    /** High frame rate: ask the display for its fastest mode (90/120 Hz) instead of leaving it to the system. */
    public static boolean highFps(Context c) { return of(c).getBoolean("highFps", true); }

    public static void highFps(Context c, boolean on) { of(c).edit().putBoolean("highFps", on).apply(); }
}
