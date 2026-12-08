package app.pocketguide.ui.kit;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.ui.MainActivity;
import org.json.JSONObject;

/** A card that slides up over the display. Swipe it down, tap outside, or press back (B), to close it. */
public final class Sheet {
    private Sheet() {}

    public static void show(final MainActivity a, View content) {
        if (a.sheetClose != null) return;   // one sheet at a time: a double tap must not stack a second one
        noExtract(content);
        final FrameLayout dim = new FrameLayout(a);
        dim.setBackgroundColor(0xAA000000);
        dim.setClickable(true);
        final Card card = new Card(a);
        GradientDrawable g = Ui.gradient(Ui.PANEL2, Ui.SCREEN2, GradientDrawable.Orientation.TOP_BOTTOM, Ui.dp(a, 18));
        g.setStroke(Ui.dp(a, 1.5f), Ui.LINE);
        card.setBackground(g);
        card.setPadding(Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 18), Ui.dp(a, 30));
        View grip = new View(a);
        grip.setBackground(Ui.round(0x33000000, Ui.dp(a, 3)));
        LinearLayout.LayoutParams gl = Ui.margins(Ui.lp(Ui.dp(a, 44), Ui.dp(a, 5)), 0, 0, 0, Ui.dp(a, 14));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(grip, gl);
        ScrollView sv = new ScrollView(a);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.addView(content);
        card.addView(sv);
        card.scroll = sv;
        card.dim = dim;
        FrameLayout.LayoutParams lp = Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM);
        lp.bottomMargin = -Ui.dp(a, 18);
        lp.topMargin = Ui.dp(a, 60);
        dim.addView(card, lp);
        // the app runs full screen, so the keyboard does not shrink the window: the sheet moves up over it itself
        // (a search field in the sheet would otherwise sit under the keyboard)
        dim.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets in) {
                int ime = in.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                int[] at = new int[2];
                v.getLocationInWindow(at);
                int below = v.getRootView().getHeight() - (at[1] + v.getHeight());
                int pad = Math.max(0, ime - below);
                if (pad != v.getPaddingBottom()) v.setPadding(0, 0, 0, pad);
                return in;
            }
        });
        a.stack.addView(dim);
        dim.requestApplyInsets();
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(Ui.ms(180)).start();
        card.setTranslationY(Ui.dp(a, 400));
        card.animate().translationY(0).setDuration(Ui.ms(340)).setInterpolator(Ui.DECEL).start();
        final Runnable close = new Runnable() {
            @Override public void run() {
                // a search field in the sheet may have opened the keyboard: it goes with the sheet
                android.view.WindowInsetsController ic = a.getWindow().getInsetsController();
                if (ic != null) ic.hide(android.view.WindowInsets.Type.ime());
                card.animate().translationY(card.getHeight()).setDuration(Ui.ms(220)).setInterpolator(Ui.ACCEL).start();
                dim.animate().alpha(0f).setDuration(Ui.ms(240)).withEndAction(new Runnable() { @Override public void run() { a.stack.removeView(dim); } }).start();
                a.sheetClose = null;
            }
        };
        a.sheetClose = close;
        card.close = close;
        dim.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { close.run(); } });
        card.setClickable(true);
    }

    /** Text fields in a sheet never open Android's fullscreen editor in landscape. */
    private static void noExtract(View v) {
        if (v instanceof android.widget.EditText) {
            ((android.widget.EditText) v).setImeOptions(((android.widget.EditText) v).getImeOptions()
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        } else if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) noExtract(g.getChildAt(i));
        }
    }

    /**
     * The sheet's card follows a finger that pulls it down: from the grip, or from anywhere once its content is
     * scrolled to the top. Let go past a third of its height, or with a quick flick, and it closes; otherwise it
     * springs back.
     */
    private static final class Card extends LinearLayout {
        ScrollView scroll;
        View dim;
        Runnable close;
        private float downX, downY, lastY, downLocal;
        private boolean dragging;
        private android.view.VelocityTracker vt;
        private final int slop;

        Card(MainActivity a) {
            super(a);
            setOrientation(VERTICAL);
            slop = android.view.ViewConfiguration.get(a).getScaledTouchSlop();
        }

        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = lastY = e.getRawY(); downLocal = e.getY(); dragging = false;
                    track(e);
                    break;
                case android.view.MotionEvent.ACTION_MOVE: {
                    track(e);
                    float dy = e.getRawY() - downY, dx = e.getRawX() - downX;
                    boolean onGrip = downLocal < Ui.dp(getContext(), 34);
                    boolean atTop = scroll == null || !scroll.canScrollVertically(-1);
                    if (dy > slop && dy > Math.abs(dx) && (onGrip || atTop)) {
                        dragging = true;
                        lastY = downY + slop;   // the way past the slop already counts: a quick flick may have no further moves
                        follow(e.getRawY());
                        return true;
                    }
                    break;
                }
                default:
            }
            return false;
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getRawX(); downY = lastY = e.getRawY();
                    track(e);
                    return true;   // the card itself (padding, grip) can start a drag
                case android.view.MotionEvent.ACTION_MOVE: {
                    track(e);
                    // raw coordinates: the card moves under the finger, its own coordinates would cancel the motion out
                    float y = e.getRawY();
                    if (!dragging && y - downY > slop) { dragging = true; lastY = y; }
                    if (dragging) follow(y);
                    return true;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    track(e);
                    float v = 0;
                    if (vt != null) { vt.computeCurrentVelocity(1000); v = vt.getYVelocity(); vt.recycle(); vt = null; }
                    if (dragging) {
                        if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) follow(e.getRawY());
                        dragging = false;
                        float t = getTranslationY();
                        if (t > getHeight() / 3f || v > Ui.dp(getContext(), 900)) { if (close != null) close.run(); }
                        else {
                            animate().translationY(0).setDuration(Ui.ms(220)).setInterpolator(Ui.DECEL).start();
                            if (dim != null) dim.animate().alpha(1f).setDuration(Ui.ms(220)).start();
                        }
                    }
                    return true;
                }
                default:
            }
            return true;
        }

        /** Moves the card with the finger (screen coordinates), never above where it rests; the dim fades with it. */
        private void follow(float y) {
            float t = Math.max(0f, getTranslationY() + (y - lastY));
            setTranslationY(t);
            if (dim != null) dim.setAlpha(1f - 0.6f * Math.min(1f, t / Math.max(1, getHeight())));
            lastY = y;
        }

        private void track(android.view.MotionEvent e) {
            if (vt == null) vt = android.view.VelocityTracker.obtain();
            android.view.MotionEvent r = android.view.MotionEvent.obtain(e);
            r.setLocation(e.getRawX(), e.getRawY());
            vt.addMovement(r);
            r.recycle();
        }
    }

    /** Details of a move. */
    public static void move(MainActivity a, JSONObject mv) {
        LinearLayout c = Ui.col(a);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.heading(a, mv.optString("name"), 24), Ui.lp(0, Ui.WRAP, 1));
        head.addView(TypeTag.of(a, mv.optString("type"), false));
        c.addView(head);
        String sub = (L.de() ? "engl. " + mv.optString("en") : "") + (mv.optString("tm").isEmpty() ? "" : (L.de() ? "  ·  " : "") + mv.optString("tm"));
        if (!sub.isEmpty()) c.addView(Ui.label(a, sub.trim(), Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 8), 0, 0));
        LinearLayout r = Ui.row(a);
        int p = mv.optInt("power");
        r.addView(stat(a, p <= 1 ? "–" : String.valueOf(p), L.t("STÄRKE", "POWER")), Ui.lp(0, Ui.WRAP, 1));
        r.addView(stat(a, mv.optInt("acc") > 0 ? mv.optInt("acc") + "%" : "–", L.t("GENAU.", "ACC.")), Ui.lp(0, Ui.WRAP, 1));
        r.addView(stat(a, String.valueOf(mv.optInt("pp")), L.t("AP", "PP")), Ui.lp(0, Ui.WRAP, 1));
        c.addView(r, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, Ui.dp(a, 16), 0, 0));
        boolean special = "fire water grass electric psychic ice dragon".contains(mv.optString("type"));
        c.addView(Ui.body(a, L.t("In Gen 1 entscheidet der Typ: ", "In Gen 1 the type decides: ")
            + (special ? L.t("speziell (Spezial-Wert).", "special (Special stat).") : L.t("physisch (Angriff).", "physical (Attack)."))),
            Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 14), 0, 0));
        if (!mv.optString("text").isEmpty()) {
            TextView t = Ui.body(a, mv.optString("text"));
            t.setTextColor(Ui.TEXT);
            c.addView(t, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, Ui.dp(a, 12), 0, 0));
        }
        show(a, c);
    }

    private static View stat(MainActivity a, String v, String label) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setBackground(Ui.panel(a));
        c.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        c.addView(Ui.heading(a, v, 22));
        c.addView(Ui.label(a, label, Ui.LABEL, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 6), 0, 0));
        ((LinearLayout.LayoutParams) Ui.lp(0, Ui.WRAP, 1)).setMargins(Ui.dp(a, 3), 0, Ui.dp(a, 3), 0);
        c.setLayoutParams(Ui.margins(Ui.lp(0, Ui.WRAP, 1), Ui.dp(a, 3), 0, Ui.dp(a, 3), 0));
        return c;
    }

    static Data d() { return Data.get(); }
}
