package app.pocketguide.ui.screens;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Ui;

/** Building blocks shared by the pages: a scrolling display page, section titles, Pokémon tiles. */
final class Page {
    final ScrollView scroll;
    final LinearLayout col;

    /** A scrolling page on the display grid, tinted with color. */
    Page(Context c, int tint) {
        scroll = new ScrollView(c);
        scroll.setBackground(new Grid(tint, Ui.dp(c, 18)));
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        col = Ui.col(c);
        col.setPadding(Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 14), Ui.dp(c, 28));
        scroll.addView(col);
    }

    /** Children of col that are still below the screen fade and slide in once they are scrolled into view. */
    void reveal() { reveal(scroll, col); }

    static void reveal(final ScrollView sv, final android.view.ViewGroup col) {
        if (Ui.motion < 0.3f) return;
        final java.util.Set<View> known = new java.util.HashSet<View>(), waiting = new java.util.HashSet<View>();
        final Runnable check = new Runnable() {
            @Override public void run() {
                int bottom = sv.getScrollY() + sv.getHeight() - col.getTop();
                long delay = 0;
                for (int i = 0; i < col.getChildCount(); i++) {
                    View c = col.getChildAt(i);
                    if (known.add(c) && c.getTop() >= bottom) {   // new and below the fold: hide until it comes in
                        c.animate().cancel();
                        c.setAlpha(0f);
                        c.setTranslationY(Ui.dp(sv.getContext(), 36));
                        c.setScaleX(0.96f);
                        c.setScaleY(0.96f);
                        waiting.add(c);
                    }
                    if (waiting.contains(c) && c.getTop() < bottom - Ui.dp(sv.getContext(), 12)) {
                        waiting.remove(c);
                        c.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f).setStartDelay(Ui.ms(delay))
                            .setDuration(Ui.ms(420)).setInterpolator(Ui.DECEL).start();
                        delay += 60;
                    }
                }
            }
        };
        sv.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() { check.run(); }
        });
        sv.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int ox, int oy) { check.run(); }
        });
    }

    /** Lays views out in rows of cols equal columns (no sideways scrolling); each row is added to into. */
    static void grid(Context c, android.view.ViewGroup into, java.util.List<View> items, int cols, int gapDp) {
        int gap = Ui.dp(c, gapDp);
        for (int i = 0; i < items.size(); i += cols) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < cols; j++) {
                View v = i + j < items.size() ? items.get(i + j) : new View(c);
                row.addView(v, Ui.margins(Ui.lp(0, Ui.WRAP, 1), j == 0 ? 0 : gap / 2, 0, j == cols - 1 ? 0 : gap / 2, 0));
            }
            into.addView(row, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, i == 0 ? 0 : gap, 0, 0));
        }
    }

    /** How many tiles of about minDp fit next to each other on the display. */
    static int columns(MainActivity a, int minDp) {
        float w = a.stack.getWidth() > 0 ? a.stack.getWidth() : a.getResources().getDisplayMetrics().widthPixels;
        return Math.max(2, (int) (w / Ui.dp(a, minDp)));
    }

    /** A section title: a pixel label with a short colored bar. */
    static View section(Context c, String s, int color) {
        LinearLayout r = Ui.row(c);
        View bar = new View(c);
        bar.setBackground(Ui.round(color, Ui.dp(c, 2)));
        r.addView(bar, Ui.margins(Ui.lp(Ui.dp(c, 4), Ui.dp(c, 16)), 0, 0, Ui.dp(c, 10), 0));
        TextView t = Ui.label(c, s.toUpperCase(java.util.Locale.ROOT), 10, Ui.TEXT);
        r.addView(t, Ui.lp(0, Ui.WRAP, 1));
        r.setLayoutParams(Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, Ui.dp(c, 22), 0, Ui.dp(c, 12)));
        return r;
    }

    /** A small Pokémon picture with its name; tapping opens its Pokédex entry. */
    static View mon(final MainActivity a, final int no, final String game, int sizeDp, String extra) {
        LinearLayout c = Ui.col(a);
        c.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        c.setPadding(Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4), Ui.dp(a, 8));
        c.setBackground(Ui.panel(a, Data.get().primaryColor(no)));
        final ImageView i = new ImageView(a);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Sprites.into(i, no, Sprites.Kind.STATIC);
        c.addView(i, Ui.lp(Ui.dp(a, sizeDp - 10), Ui.dp(a, sizeDp - 10)));
        TextView t = Ui.text(a, Data.get().name(no), 12, Ui.TEXT, Ui.BOLD);
        t.setGravity(android.view.Gravity.CENTER);
        t.setSingleLine(true);
        c.addView(t, Ui.lp(Ui.MATCH, Ui.WRAP));
        if (extra != null) {
            TextView x = Ui.label(a, extra, 7, Ui.HI);
            x.setGravity(android.view.Gravity.CENTER);
            c.addView(x, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 5), 0, 0));
        }
        c.setLayoutParams(Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, Ui.dp(a, 8), 0));
        c.setClickable(true);
        c.setFocusable(true);
        c.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, Ui.dp(a, 14))));
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                app.pocketguide.data.Sound.get().sfx("SFX_Press_AB_1");
                MonScreen.open(a, game, no, i, null);
            }
        });
        return c;
    }

    /** Pokémon tiles in rows that fit the display: nothing scrolls sideways. */
    static View strip(MainActivity a, java.util.List<Integer> mons, String game, int sizeDp) {
        java.util.List<View> tiles = new java.util.ArrayList<View>();
        for (int n : mons) tiles.add(mon(a, n, game, sizeDp, null));
        return rows(a, tiles, sizeDp);
    }

    /** Tiles of about sizeDp in as many columns as fit, row after row. */
    static View rows(MainActivity a, java.util.List<View> tiles, int sizeDp) {
        LinearLayout box = Ui.col(a);
        grid(a, box, tiles, columns(a, sizeDp + 22), 8);
        return box;
    }
}
