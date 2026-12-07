package app.pocketguide.ui;

import android.view.KeyEvent;
import android.view.View;

/** One page shown on the Pokédex display. Pages are stacked by {@link MainActivity}, which animates between them. */
public abstract class Screen {
    public enum Section { DEX, GUIDE, MAP, BATTLE }

    protected MainActivity a;
    View view;

    /** Builds the page: when it is first shown, and again (through {@link #rebuild()}) when the device turns. */
    protected abstract View create();

    /**
     * The device was turned: the page is built again for the new shape of the display (its state lives in fields).
     * Pages override this to skip what only belongs to the first show, e.g. a cry.
     */
    protected View rebuild() { return create(); }

    /** The short title in the display bar of the Pokédex. */
    protected String title() { return ""; }

    /** Music for this page (a pret label), or null to keep what is playing. */
    protected String music() { return null; }

    /** The game this page belongs to: then the keys for Pokédex, guide, map and battle appear. */
    protected String game() { return null; }

    /** Which of those keys is lit. */
    protected Section section() { return null; }

    /** Accent color of the page (lens glow, display tint). 0 keeps the default. */
    protected int accent() { return 0; }

    /** The page is on top now (after it was pushed or the page above it was closed). */
    protected void shown() {}

    /** Another page covers this one, or it was closed. */
    protected void hidden() {}

    /** Controller and keyboard keys not handled by the focused view. Return true when used. */
    protected boolean key(KeyEvent e) { return false; }

    protected int dp(float v) { return app.pocketguide.ui.kit.Ui.dp(a, v); }

    public View view() { return view; }
}
