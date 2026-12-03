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
        c.addView(t, Ui.lp(Ui.dp(a, sizeDp + 4), Ui.WRAP));
        if (extra != null) {
            TextView x = Ui.label(a, extra, 7, Ui.GOLD);
            x.setGravity(android.view.Gravity.CENTER);
            c.addView(x, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, Ui.dp(a, 5), 0, 0));
        }
        c.setLayoutParams(Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, Ui.dp(a, 8), 0));
        c.setClickable(true);
        c.setFocusable(true);
        c.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), null, Ui.round(0xFFFFFFFF, Ui.dp(a, 14))));
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                app.pocketguide.data.Sound.get().sfx("SFX_Press_AB_1");
                MonScreen.open(a, game, no, i, null);
            }
        });
        return c;
    }

    /** A horizontal strip of Pokémon tiles. */
    static View strip(MainActivity a, java.util.List<Integer> mons, String game, int sizeDp) {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout r = Ui.row(a);
        for (int n : mons) r.addView(mon(a, n, game, sizeDp, null));
        hs.addView(r);
        return hs;
    }
}
