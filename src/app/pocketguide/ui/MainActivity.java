package app.pocketguide.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Pret;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Lens;
import app.pocketguide.ui.kit.Ui;
import app.pocketguide.ui.screens.BattleScreen;
import app.pocketguide.ui.screens.DexScreen;
import app.pocketguide.ui.screens.GameScreen;
import app.pocketguide.ui.screens.GuideScreen;
import app.pocketguide.ui.screens.HomeScreen;
import app.pocketguide.ui.screens.RegionScreen;
import app.pocketguide.ui.screens.SettingsScreen;
import app.pocketguide.ui.screens.SetupScreen;
import app.pocketguide.ui.screens.Splash;
import java.util.ArrayList;
import java.util.List;

/**
 * The only activity. It draws the Pokédex itself (red shell, lens, display, keys) and stacks {@link Screen}s on its
 * display, with transitions between them. In landscape (Retroid Pocket Duo) the shell sits left and right.
 */
public final class MainActivity extends Activity {
    public enum Anim { SLIDE, REVEAL, ZOOM, FADE, NONE }

    public static volatile boolean visible;
    public final Handler main = new Handler(Looper.getMainLooper());
    public FrameLayout root;
    /** The display: pages live here. */
    public FrameLayout stack;
    public int insetTop, insetBottom, insetLeft, insetRight;
    public Runnable sheetClose;

    private LinearLayout body, lid, deck, gameKeys;
    private FrameLayout bezel;
    private Lens lens;
    private Lens.Led[] leds;
    private TextView lcd;
    private Key backKey, homeKey, setKey;
    private final Key[] sectionKeys = new Key[4];
    private final List<Screen> screens = new ArrayList<Screen>();
    private final List<Runnable> insetListeners = new ArrayList<Runnable>();
    private boolean busy, laidOut;
    private int orientation;
    private TextView toast;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float scale = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        Ui.motion = scale <= 0 ? 0.01f : Math.min(1f, scale);
        getWindow().setDecorFitsSystemWindows(false);
        L.init(this);
        Sound.get().init(this);
        Sprites.init(this);
        root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Ui.SHELL_LIGHT, Ui.SHELL, Ui.SHELL_DARK}));
        orientation = getResources().getConfiguration().orientation;
        buildFrame();
        setContentView(root);
        immersive();
        frameRate();
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                android.graphics.Insets i = in.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout());
                // the keyboard changes the insets too: only a changed cutout re-arranges the shell. Rebuilding it
                // takes the focused search field out of the window, and the keyboard then types into nothing.
                if (i.top == insetTop && i.bottom == insetBottom && i.left == insetLeft && i.right == insetRight && laidOut) return in;
                insetTop = i.top; insetBottom = i.bottom; insetLeft = i.left; insetRight = i.right;
                laidOut = true;
                layoutFrame();
                for (Runnable r : new ArrayList<Runnable>(insetListeners)) r.run();
                return in;
            }
        });
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, new android.window.OnBackInvokedCallback() {
                @Override public void onBackInvoked() { back(); }
            });
        }
        final boolean splash = b == null && !getIntent().getBooleanExtra("noSplash", false);
        final Splash sp = splash ? new Splash(this) : null;
        if (sp != null) root.addView(sp);
        new Thread(new Runnable() {
            @Override public void run() {
                try { Data.load(MainActivity.this); } catch (Exception e) { throw new RuntimeException(e); }
                if (Pret.allReady(MainActivity.this)) Sound.get().load();
                main.post(new Runnable() { @Override public void run() { started(sp); } });
            }
        }).start();
    }

    private void started(Splash sp) {
        Runnable home = new Runnable() { @Override public void run() { push(new HomeScreen(), Anim.NONE); } };
        Runnable after = new Runnable() {
            @Override public void run() {
                if (!Pret.allReady(MainActivity.this)) push(new SetupScreen(), Anim.FADE);
            }
        };
        if (sp != null) sp.open(home, after);
        else { home.run(); after.run(); }
    }

    // ------------------------------------------------------------------------------------------------- frame

    private int dp(float v) { return Ui.dp(this, v); }

    private void buildFrame() {
        body = new LinearLayout(this);
        root.addView(body, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        lid = new LinearLayout(this);
        lid.setGravity(Gravity.CENTER_VERTICAL);
        lens = new Lens(this);
        lid.addView(lens);
        LinearLayout ledBox = new LinearLayout(this);
        ledBox.setGravity(Gravity.CENTER);
        leds = new Lens.Led[]{new Lens.Led(this, 0xFFFF3B3B), new Lens.Led(this, 0xFFFFD43B), new Lens.Led(this, 0xFF4CE07A)};
        for (Lens.Led l : leds) ledBox.addView(l, Ui.margins(Ui.lp(dp(10), dp(10)), dp(3), dp(3), dp(3), dp(3)));
        lid.addView(ledBox);
        lcd = Ui.label(this, "", 9, 0xFF0E2A1A);
        lcd.setGravity(Gravity.CENTER_VERTICAL);
        lcd.setSingleLine(true);
        lcd.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lcd.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable lcdBg = Ui.gradient(0xFF9BD7A6, 0xFF7CC08B, GradientDrawable.Orientation.TOP_BOTTOM, dp(6));
        lcdBg.setStroke(dp(2), 0xFF2B3A2F);
        lcd.setBackground(lcdBg);
        lid.addView(lcd);
        setKey = (Key) Key.glyph(this, Glyph.SETTINGS, null, 0xFF2B2F38, false, new Runnable() {
            @Override public void run() { if (!(top() instanceof SettingsScreen)) push(new SettingsScreen(), Anim.SLIDE); }
        }).circle().depth(4);
        setKey.setPadding(dp(8), dp(8), dp(8), dp(11));
        lid.addView(setKey);

        bezel = new FrameLayout(this);
        GradientDrawable bz = Ui.round(0xFFFFFFFF, dp(16));
        bz.setStroke(dp(2), Ui.SHELL_DARK);
        bezel.setBackground(bz);
        bezel.setPadding(dp(2), dp(2), dp(2), dp(2));
        bezel.setElevation(dp(3));
        stack = new FrameLayout(this);
        GradientDrawable scr = Ui.gradient(Ui.SCREEN2, Ui.SCREEN, GradientDrawable.Orientation.TOP_BOTTOM, dp(14));
        stack.setBackground(scr);
        stack.setClipToOutline(true);
        bezel.addView(stack, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        deck = new LinearLayout(this);
        deck.setGravity(Gravity.CENTER);
        backKey = (Key) Key.glyph(this, Glyph.BACK, null, 0xFFF6F7F9, false, new Runnable() { @Override public void run() { back(); } }).circle();
        backKey.sound(null);
        backKey.glyphSize(24);
        gameKeys = new LinearLayout(this);
        gameKeys.setGravity(Gravity.CENTER);
        Glyph[] gs = {Glyph.DEX, Glyph.GUIDE, Glyph.MAP, Glyph.BATTLE};
        final Screen.Section[] ss = Screen.Section.values();
        int[] colors = {0xFF2A75FF, 0xFFFFCB05, 0xFF3DDC84, 0xFFFF7A1A};
        for (int i = 0; i < 4; i++) {
            final Screen.Section s = ss[i];
            sectionKeys[i] = Key.glyph(this, gs[i], null, colors[i], false, new Runnable() { @Override public void run() { goSection(s); } });
            sectionKeys[i].radius(14).glyphSize(27);
            gameKeys.addView(sectionKeys[i]);
        }
        homeKey = ((Key) Key.glyph(this, Glyph.HOME, null, 0xFFF6F7F9, false, new Runnable() { @Override public void run() { home(); } }).circle()).glyphSize(32);
        deck.addView(backKey);
        deck.addView(gameKeys);
        deck.addView(homeKey);
        layoutFrame();
    }

    /** Width of each side column of the shell in landscape: lid left, keys right, the same so the display sits centred. */
    private static final int SIDE_DP = 112;

    /** Arranges the shell for portrait (lid on top, keys below) or landscape (lid left, keys right). */
    private void layoutFrame() {
        if (body == null) return;
        boolean land = Ui.land(this);
        body.removeAllViews();
        body.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        lid.setOrientation(land ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        lid.setGravity(land ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        deck.setOrientation(land ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        gameKeys.setOrientation(land ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        int lensSize = dp(land ? 56 : 40);
        lens.setLayoutParams(Ui.margins(Ui.lp(lensSize, lensSize), 0, 0, land ? 0 : dp(10), 0));
        // the LEDs stay a row under the lens in landscape too: a column of dots beside nothing looked lost
        View ledBox = (View) leds[0].getParent();
        ledBox.setLayoutParams(Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, land ? dp(10) : 0, 0, 0));
        int side = dp(SIDE_DP);
        lcd.setLayoutParams(land ? Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(14), 0, dp(14)) : Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(10), 0, dp(10), 0));
        lcd.setPadding(dp(land ? 6 : 10), dp(6), dp(land ? 6 : 10), dp(6));
        lcd.setSingleLine(!land);
        lcd.setMaxLines(land ? 3 : 1);
        lcd.setGravity(land ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        fitLcd();
        for (Key k : sectionKeys) k.setLayoutParams(land ? Ui.margins(Ui.lp(dp(64), dp(46)), 0, dp(5), 0, dp(5)) : Ui.margins(Ui.lp(0, dp(44), 1), dp(4), 0, dp(4), 0));
        int round = dp(46);
        backKey.setLayoutParams(Ui.lp(round, round));
        homeKey.setLayoutParams(Ui.lp(round, round));
        gameKeys.setLayoutParams(land ? Ui.margins(Ui.lp(Ui.WRAP, 0, 1), 0, dp(10), 0, dp(10)) : Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(10), 0, dp(10), 0));
        if (land) {
            lid.setPadding(insetLeft + dp(12), insetTop + dp(12), dp(12), insetBottom + dp(12));
            deck.setPadding(dp(12), insetTop + dp(12), insetRight + dp(12), insetBottom + dp(12));
            body.addView(lid, Ui.lp(side + insetLeft, Ui.MATCH));
            body.addView(bezel, Ui.margins(Ui.lp(0, Ui.MATCH, 1), 0, insetTop + dp(8), 0, insetBottom + dp(8)));
            body.addView(deck, Ui.lp(side + insetRight, Ui.MATCH));
        } else {
            lid.setPadding(insetLeft + dp(10), insetTop + dp(6), insetRight + dp(8), dp(6));
            deck.setPadding(insetLeft + dp(8), dp(6), insetRight + dp(8), insetBottom + dp(8));
            body.addView(lid, Ui.lp(Ui.MATCH, Ui.WRAP));
            body.addView(bezel, Ui.margins(Ui.lp(Ui.MATCH, 0, 1), insetLeft + dp(6), 0, insetRight + dp(6), 0));
            body.addView(deck, Ui.lp(Ui.MATCH, Ui.WRAP));
        }
    }

    /**
     * In landscape the LCD is a narrow column: the title wraps between words, and the font shrinks (down to Ui.TAG) until
     * the longest word fits, so "ÜBERSICHT" never breaks into "ÜBERSI / CHT". Portrait keeps one line at 9 sp.
     */
    private void fitLcd() {
        float sp = 9;
        if (Ui.land(this)) {
            // measured at the full size (the pixel font is hinted, tiny sizes measure wrong), with a little slack
            float room = (dp(SIDE_DP - 24) - lcd.getPaddingLeft() - lcd.getPaddingRight()) * 0.96f;
            android.graphics.Paint p = new android.graphics.Paint(lcd.getPaint());
            p.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 9, getResources().getDisplayMetrics()));
            float longest = 0;
            for (String w : lcd.getText().toString().split("\\s+")) longest = Math.max(longest, p.measureText(w));
            if (longest > room) sp = Math.max(Ui.TAG, (float) Math.floor(9 * room / longest * 4) / 4);
        }
        lcd.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
        // a word too long even at the smallest size (EINSTELLUNGEN) is split at a syllable, with a hyphen
        lcd.setTextLocale(L.de() ? java.util.Locale.GERMAN : java.util.Locale.ENGLISH);
        lcd.setHyphenationFrequency(Ui.land(this) ? android.text.Layout.HYPHENATION_FREQUENCY_FULL : android.text.Layout.HYPHENATION_FREQUENCY_NONE);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        layoutFrame();
        if (c.orientation != orientation) {
            orientation = c.orientation;
            turned();
        }
    }

    /**
     * The device was turned: every page is built again for the new shape (landscape pages put things side by side),
     * in place and without a transition. An open sheet closes first; each page's data pack is in use while it builds.
     */
    private void turned() {
        if (sheetClose != null) sheetClose.run();
        for (Screen s : screens) {
            View old = s.view;
            int at = stack.indexOfChild(old);
            if (at < 0) continue;
            Data.get().use(s.game());
            boolean front = s == top();
            if (front) s.hidden();   // stops what runs on the old views (animations, timers)
            View v = s.rebuild();
            v.setVisibility(old.getVisibility());
            v.setAlpha(old.getAlpha());
            old.animate().cancel();
            stack.removeViewAt(at);
            stack.addView(v, at);
            s.view = v;
            if (front) s.shown();
        }
        busy = false;
        Screen t = top();
        if (t != null) { focus(t); chrome(); }
    }

    /** Shows the top page's title again, e.g. after an entry swiped to the next one. */
    public void retitle() { chrome(); }

    /** Updates lid and keys for the page on top. */
    private void chrome() {
        Screen s = top();
        if (s == null) return;
        String t = s.title();
        if (!t.equals(lcd.getText().toString())) {
            lcd.animate().cancel();
            lcd.setAlpha(0.2f);
            lcd.setText(t.toUpperCase(java.util.Locale.ROOT));
            fitLcd();
            lcd.animate().alpha(1f).setDuration(Ui.ms(220)).start();
        }
        boolean inGame = s.game() != null;
        gameKeys.animate().alpha(inGame ? 1f : 0f).setDuration(Ui.ms(200)).start();
        for (int i = 0; i < 4; i++) {
            sectionKeys[i].setEnabled(inGame);
            sectionKeys[i].selected(inGame && s.section() == Screen.Section.values()[i]);
        }
        backKey.setEnabled(screens.size() > 1);
        homeKey.setEnabled(screens.size() > 1);
        lens.flash();
        for (int i = 0; i < leds.length; i++) leds[i].blink(i * 70L);
    }

    /** The lens flashes, e.g. when a cry plays. */
    public void pulse() { lens.flash(); }

    // ------------------------------------------------------------------------------------------------- pages

    /** Runs r now and whenever the system bars change size. */
    public void onInsets(Runnable r) { insetListeners.add(r); r.run(); }

    public Screen top() { return screens.isEmpty() ? null : screens.get(screens.size() - 1); }

    public void push(final Screen s, Anim anim) {
        if (busy && anim != Anim.FADE && anim != Anim.NONE) return;
        s.a = this;
        focus(s);
        hideKeyboard();   // e.g. an entry opened from the Pokédex search: the keyboard has nothing to do on the new page
        s.view = s.create();
        final Screen below = top();
        screens.add(s);
        stack.addView(s.view);
        final View v = s.view;
        String m = s.music();
        if (m != null) Sound.get().music(m);
        chrome();
        busy = anim != Anim.NONE;
        final Runnable done = new Runnable() {
            @Override public void run() {
                busy = false;
                if (below != null && screens.contains(s)) { below.view.setVisibility(View.INVISIBLE); below.hidden(); }
            }
        };
        switch (anim) {
            case REVEAL: {
                final int[] at = new int[2];
                stack.getLocationInWindow(at);
                v.post(new Runnable() {
                    @Override public void run() {
                        int x = Math.max(0, Math.min(v.getWidth(), Ui.lastX - at[0])), y = Math.max(0, Math.min(v.getHeight(), Ui.lastY - at[1]));
                        float r = (float) Math.hypot(Math.max(x, v.getWidth() - x), Math.max(y, v.getHeight() - y));
                        if (!v.isAttachedToWindow()) { done.run(); return; }
                        Animator a = ViewAnimationUtils.createCircularReveal(v, x, y, 0, r);
                        a.setDuration(Ui.ms(420));
                        a.setInterpolator(Ui.EMPHASIZED);
                        a.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator x2) { done.run(); } });
                        a.start();
                    }
                });
                break;
            }
            case ZOOM:
                v.setAlpha(0f);
                v.setScaleX(0.94f);
                v.setScaleY(0.94f);
                v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Ui.ms(300)).setInterpolator(Ui.DECEL).withEndAction(done).start();
                break;
            case SLIDE:
                v.setTranslationX(stack.getWidth() * 0.3f);
                v.setAlpha(0f);
                v.animate().translationX(0).alpha(1f).setDuration(Ui.ms(280)).setInterpolator(Ui.DECEL).withEndAction(done).start();
                if (below != null) below.view.animate().translationX(-stack.getWidth() * 0.1f).alpha(0f).setDuration(Ui.ms(240)).setInterpolator(Ui.DECEL).start();
                break;
            case FADE:
                v.setAlpha(0f);
                v.animate().alpha(1f).setDuration(Ui.ms(260)).withEndAction(done).start();
                break;
            default:
                done.run();
        }
        s.shown();
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null && stack != null) im.hideSoftInputFromWindow(stack.getWindowToken(), 0);
    }

    /** A page comes to the front: its game's data pack, and FireRed/LeafGreen sound on their pages. */
    private void focus(Screen s) {
        Data.get().use(s.game());
        Sound.get().gba(s.game() != null && Data.gba(s.game()));
        Sound.get().gen2(s.game() != null && Data.gen2(s.game()));
    }

    /** Closes the top page. */
    public boolean back() {
        if (sheetClose != null) { sheetClose.run(); return true; }
        if (busy) return false;
        if (screens.size() <= 1) { finish(); return false; }
        final Screen s = screens.remove(screens.size() - 1);
        final Screen below = top();
        busy = true;
        Sound.get().sfx("SFX_Press_AB_1");
        below.view.setVisibility(View.VISIBLE);
        below.view.animate().translationX(0).alpha(1f).scaleX(1f).scaleY(1f).setDuration(Ui.ms(260)).setInterpolator(Ui.DECEL).start();
        s.view.animate().translationX(stack.getWidth() * 0.25f).alpha(0f).setDuration(Ui.ms(200)).setInterpolator(Ui.ACCEL)
            .withEndAction(new Runnable() {
                @Override public void run() {
                    stack.removeView(s.view);
                    s.hidden();
                    busy = false;
                }
            }).start();
        focus(below);
        resumeMusic();
        chrome();
        below.shown();
        return true;
    }

    private void resumeMusic() {
        for (int i = screens.size() - 1; i >= 0; i--) {
            String m = screens.get(i).music();
            if (m != null) { Sound.get().music(m); break; }
        }
    }

    /** Back to the overview. */
    public void home() {
        if (busy || screens.size() <= 1) return;
        while (screens.size() > 2) {
            Screen s = screens.remove(screens.size() - 2);
            stack.removeView(s.view);
            s.hidden();
        }
        back();
    }

    /** The section keys: Pokédex, guide, map, battle of the current game. */
    private void goSection(Screen.Section sec) {
        Screen t = top();
        if (t == null || t.game() == null || busy) return;
        if (t.section() == sec) return;
        String game = t.game();
        // keep the pages up to the game itself, drop the others
        while (screens.size() > 1 && !(top() instanceof GameScreen)) {
            Screen s = screens.remove(screens.size() - 1);
            stack.removeView(s.view);
            s.hidden();
        }
        Screen g = top();
        if (g != null) { g.view.setVisibility(View.VISIBLE); g.view.setAlpha(1f); g.view.setTranslationX(0); }
        // an entry opened from the national Pokédex has no game page below: put it there, back leads to the game
        if (!(g instanceof GameScreen)) push(new GameScreen(game), Anim.NONE);
        push(section(game, sec), Anim.FADE);
    }

    public static Screen section(String game, Screen.Section sec) {
        // Gold/Silver/Crystal: walkthrough and map are still being built
        switch (sec) {
            case DEX: return new DexScreen(game);
            case GUIDE: return new GuideScreen(game);
            case MAP: return new RegionScreen(game, null);
            default: return new BattleScreen(game, 0);
        }
    }

    /** Removes an overlay page (setup) and shows the page below. */
    public void dismiss(final Screen s) {
        screens.remove(s);
        Screen below = top();
        if (below != null) { focus(below); below.view.setVisibility(View.VISIBLE); below.view.setAlpha(1f); below.view.setTranslationX(0); below.shown(); }
        s.view.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(Ui.ms(320)).withEndAction(new Runnable() {
            @Override public void run() { stack.removeView(s.view); }
        }).start();
        resumeMusic();
        chrome();
    }

    /**
     * Switches the language: rebuilds everything without the start animation. recreate() keeps the task; starting a
     * new copy of this singleTask activity and finishing the old one closed the app instead.
     */
    public void relaunch() {
        Data.reset();
        recreate();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { back(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_A && e.getRepeatCount() == 0) {   // the A button confirms like Enter
            View f = getCurrentFocus();
            if (e.getAction() == KeyEvent.ACTION_UP && f != null) f.performClick();
            return true;
        }
        if (k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_ESCAPE) {
            if (e.getAction() == KeyEvent.ACTION_UP) back();
            return true;
        }
        if (k == KeyEvent.KEYCODE_BUTTON_START && e.getAction() == KeyEvent.ACTION_UP) { home(); return true; }
        Screen s = top();
        if (s != null && e.getAction() == KeyEvent.ACTION_DOWN && s.key(e)) return true;
        return super.dispatchKeyEvent(e);
    }

    /** A short message in the display. */
    public void toast(String msg) {
        if (toast == null) {
            toast = Ui.text(this, "", 14, 0xFF0E2A1A, Ui.BOLD);
            toast.setPadding(dp(16), dp(11), dp(16), dp(11));
            GradientDrawable g = Ui.gradient(0xFFB4EDBD, 0xFF8ACF98, GradientDrawable.Orientation.TOP_BOTTOM, dp(10));
            g.setStroke(dp(2), 0xFF2B3A2F);
            toast.setBackground(g);
            toast.setElevation(dp(8));
            stack.addView(toast, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            ((FrameLayout.LayoutParams) toast.getLayoutParams()).bottomMargin = dp(16);
        }
        toast.setText(msg);
        toast.bringToFront();
        toast.animate().cancel();
        toast.setAlpha(0f);
        toast.setTranslationY(dp(16));
        toast.animate().alpha(1f).translationY(0).setDuration(Ui.ms(200)).setInterpolator(Ui.DECEL).withEndAction(new Runnable() {
            @Override public void run() { toast.animate().alpha(0f).setStartDelay(2400).setDuration(Ui.ms(300)).start(); }
        }).start();
    }

    /**
     * With "high frame rate" on, the window asks for the display mode with the highest refresh rate at the current
     * resolution (120 Hz on the Nothing Phone 3); off, the system decides and may drop to 60 Hz to save power.
     */
    public void frameRate() {
        android.view.Display d = getDisplay();
        if (d == null) return;
        android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
        int id = 0;
        float rate = 0;
        if (app.pocketguide.data.Prefs.highFps(this)) {
            android.view.Display.Mode cur = d.getMode();
            for (android.view.Display.Mode m : d.getSupportedModes()) {
                if (m.getPhysicalWidth() != cur.getPhysicalWidth() || m.getPhysicalHeight() != cur.getPhysicalHeight()) continue;
                if (m.getRefreshRate() > rate) { rate = m.getRefreshRate(); id = m.getModeId(); }
            }
        }
        lp.preferredDisplayModeId = id;
        lp.preferredRefreshRate = rate;
        getWindow().setAttributes(lp);
    }

    /** Fullscreen: status and navigation bars stay hidden; a swipe from the edge shows them briefly. */
    private void immersive() {
        android.view.WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsets.Type.systemBars());
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        Sound.visible = true;
        Sound.get().start();
    }

    @Override protected void onPause() {
        visible = false;
        Sound.visible = false;
        Sound.get().stop();
        super.onPause();
    }
}
