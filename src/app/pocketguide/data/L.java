package app.pocketguide.data;

import android.content.Context;
import org.json.JSONObject;

/**
 * The app language (German or English). UI texts are written as {@code L.t("Deutsch", "English")} right where they
 * are used; data files exist once per language (gen1.de.json, gen1.en.json).
 */
public final class L {
    private static String lang = "en";

    private L() {}

    /**
     * A fresh install starts in English; the language picked in Settings is stored and kept across updates.
     * Installs from before 0.1.5 never stored one: they keep the language they showed (the system's) by storing it now.
     */
    public static void init(Context c) {
        android.content.SharedPreferences p = Prefs.of(c);
        String saved = p.getString("lang", null);
        if (saved == null) {
            boolean used = !p.getAll().isEmpty();
            saved = used && java.util.Locale.getDefault().getLanguage().equals("de") ? "de" : "en";
            p.edit().putString("lang", saved).apply();
        }
        lang = saved;
    }

    public static String lang() { return lang; }

    public static boolean de() { return "de".equals(lang); }

    public static void set(Context c, String l) {
        lang = l;
        Prefs.of(c).edit().putString("lang", l).apply();
    }

    /** The text in the current language. */
    public static String t(String de, String en) { return de() ? de : en; }

    /** A {"de": .., "en": ..} object or a plain string from a data file. */
    public static String of(JSONObject o, String key) {
        Object v = o.opt(key);
        if (v instanceof JSONObject) return ((JSONObject) v).optString(lang, ((JSONObject) v).optString("de"));
        return v == null ? "" : String.valueOf(v);
    }
}
