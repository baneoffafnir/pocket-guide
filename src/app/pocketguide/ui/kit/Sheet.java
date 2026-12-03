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

/** A card that slides up over the display. Tap outside, or press back (B), to close it. */
public final class Sheet {
    private Sheet() {}

    public static void show(final MainActivity a, View content) {
        final FrameLayout dim = new FrameLayout(a);
        dim.setBackgroundColor(0xAA000000);
        dim.setClickable(true);
        final LinearLayout card = Ui.col(a);
        GradientDrawable g = Ui.gradient(Ui.PANEL2, Ui.SCREEN2, GradientDrawable.Orientation.TOP_BOTTOM, Ui.dp(a, 18));
        g.setStroke(Ui.dp(a, 2), Ui.CYAN & 0x66FFFFFF);
        card.setBackground(g);
        card.setPadding(Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 18), Ui.dp(a, 30));
        View grip = new View(a);
        grip.setBackground(Ui.round(0x55FFFFFF, Ui.dp(a, 3)));
        LinearLayout.LayoutParams gl = Ui.margins(Ui.lp(Ui.dp(a, 44), Ui.dp(a, 5)), 0, 0, 0, Ui.dp(a, 14));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(grip, gl);
        ScrollView sv = new ScrollView(a);
        sv.addView(content);
        card.addView(sv);
        FrameLayout.LayoutParams lp = Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM);
        lp.bottomMargin = -Ui.dp(a, 18);
        lp.topMargin = Ui.dp(a, 60);
        dim.addView(card, lp);
        a.stack.addView(dim);
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(Ui.ms(180)).start();
        card.setTranslationY(Ui.dp(a, 400));
        card.animate().translationY(0).setDuration(Ui.ms(340)).setInterpolator(Ui.DECEL).start();
        final Runnable close = new Runnable() {
            @Override public void run() {
                card.animate().translationY(card.getHeight()).setDuration(Ui.ms(220)).setInterpolator(Ui.ACCEL).start();
                dim.animate().alpha(0f).setDuration(Ui.ms(240)).withEndAction(new Runnable() { @Override public void run() { a.stack.removeView(dim); } }).start();
                a.sheetClose = null;
            }
        };
        a.sheetClose = close;
        dim.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { close.run(); } });
        card.setClickable(true);
    }

    /** Details of a move. */
    public static void move(MainActivity a, JSONObject mv) {
        LinearLayout c = Ui.col(a);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.heading(a, mv.optString("name"), 24), Ui.lp(0, Ui.WRAP, 1));
        head.addView(TypeTag.of(a, mv.optString("type"), false));
        c.addView(head);
        String sub = (L.de() ? "engl. " + mv.optString("en") : "") + (mv.optString("tm").isEmpty() ? "" : (L.de() ? "  ·  " : "") + mv.optString("tm"));
        if (!sub.isEmpty()) c.addView(Ui.label(a, sub.trim(), 8, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 8), 0, 0));
        LinearLayout r = Ui.row(a);
        int p = mv.optInt("power");
        r.addView(stat(a, p <= 1 ? "–" : String.valueOf(p), L.t("STÄRKE", "POWER")), Ui.lp(0, Ui.WRAP, 1));
        r.addView(stat(a, mv.optInt("acc") + "%", L.t("GENAU.", "ACC.")), Ui.lp(0, Ui.WRAP, 1));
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
        c.addView(Ui.label(a, label, 7, Ui.FAINT), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 6), 0, 0));
        ((LinearLayout.LayoutParams) Ui.lp(0, Ui.WRAP, 1)).setMargins(Ui.dp(a, 3), 0, Ui.dp(a, 3), 0);
        c.setLayoutParams(Ui.margins(Ui.lp(0, Ui.WRAP, 1), Ui.dp(a, 3), 0, Ui.dp(a, 3), 0));
        return c;
    }

    static Data d() { return Data.get(); }
}
