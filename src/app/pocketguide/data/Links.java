package app.pocketguide.data;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Addresses outside the app. */
public final class Links {
    /** Always the newest release on GitHub, with the APK to download. */
    public static final String LATEST_RELEASE = "https://github.com/baneoffafnir/pocket-guide/releases/latest";
    public static final String REPO = "https://github.com/baneoffafnir/pocket-guide";

    private Links() {}

    public static void open(Context c, String url) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) {
            // no browser installed
        }
    }
}
