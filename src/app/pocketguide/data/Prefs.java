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
}
