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
                // MATCH: the tiles of a row are as tall as the tallest one
                row.addView(v, Ui.margins(Ui.lp(0, Ui.MATCH, 1), j == 0 ? 0 : gap / 2, 0, j == cols - 1 ? 0 : gap / 2, 0));
            }
            into.addView(row, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, i == 0 ? 0 : gap, 0, 0));
        }
    }

    /** How many tiles of about minDp fit next to each other on the display. */
    static int columns(MainActivity a, int minDp) {
        float w = a.stack.getWidth() > 0 ? a.stack.getWidth() : a.getResources().getDisplayMetrics().widthPixels;
        return Math.max(2, (int) (w / Ui.dp(a, minDp)));
    }

    /**
     * Big cards (regions, chapters) added straight to into, gapDp apart: two side by side in landscape,
     * else one under the other. Each card or row stays its own child, so stagger and reveal see them one by one.
     */
    static void cards(MainActivity a, android.view.ViewGroup into, java.util.List<View> cards, int gapDp) {
        int gap = Ui.dp(a, gapDp), from = into.getChildCount();
        if (Ui.land(a)) grid(a, into, cards, 2, gapDp);
        else for (View c : cards) into.addView(c, Ui.lp(Ui.MATCH, Ui.WRAP));
        for (int i = from + 1; i < into.getChildCount(); i++) ((android.view.ViewGroup.MarginLayoutParams) into.getChildAt(i).getLayoutParams()).topMargin = gap;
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
        Sprites.into(i, no, Sprites.Kind.THUMB);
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

    /** Tiles of about sizeDp in as many columns as fit, row after row (counted from the width they get, see Tiles). */
    static View rows(MainActivity a, java.util.List<View> tiles, int sizeDp) {
        Tiles box = new Tiles(a, Ui.dp(a, sizeDp + 22), Ui.dp(a, 8));
        for (View t : tiles) box.addView(t);
        return box;
    }

    /**
     * Equal tiles in rows: as many columns (at least two, or least) as fit the width the view really gets, so the same tiles
     * fill a whole page, a sheet, or the narrower column beside a header in landscape. Tiles of a row are equally tall.
     */
    static final class Tiles extends android.view.ViewGroup {
        private final int min, gap, least;
        private int cols = 2;

        Tiles(Context c, int min, int gap) { this(c, min, gap, 2); }

        /** least: the fewest columns, e.g. 1 for wide rows that go side by side only where there is room. */
        Tiles(Context c, int min, int gap, int least) { super(c); this.min = min; this.gap = gap; this.least = least; }

        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), n = getChildCount();
            cols = Math.max(least, (w + gap) / (min + gap));
            int cw = Math.max(1, (w - gap * (cols - 1)) / cols), h = 0;
            for (int i = 0; i < n; i += cols) {
                int rowH = 0;
                for (int j = i; j < Math.min(n, i + cols); j++) {
                    getChildAt(j).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                    rowH = Math.max(rowH, getChildAt(j).getMeasuredHeight());
                }
                for (int j = i; j < Math.min(n, i + cols); j++)
                    getChildAt(j).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(rowH, MeasureSpec.EXACTLY));
                h += (i == 0 ? 0 : gap) + rowH;
            }
            setMeasuredDimension(w, h);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int cw = Math.max(1, (getWidth() - gap * (cols - 1)) / cols), y = 0;
            for (int i = 0; i < getChildCount(); i += cols) {
                int rowH = 0;
                for (int j = i; j < Math.min(getChildCount(), i + cols); j++) {
                    View v = getChildAt(j);
                    int x = (j - i) * (cw + gap);
                    v.layout(x, y, x + cw, y + v.getMeasuredHeight());
                    rowH = Math.max(rowH, v.getMeasuredHeight());
                }
                y += rowH + gap;
            }
        }
    }

    /** Opens or closes a folding list with a short height animation; chev (a chevron) turns with it. */
    static void fold(final LinearLayout list, View chev) {
        final boolean opening = list.getVisibility() != View.VISIBLE;
        chev.animate().rotation(opening ? 90 : 0).setDuration(Ui.ms(220)).setInterpolator(Ui.DECEL).start();
        int w = View.MeasureSpec.makeMeasureSpec(((View) list.getParent()).getWidth(), View.MeasureSpec.EXACTLY);
        list.measure(w, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int full = list.getMeasuredHeight();
        if (Ui.motion < 0.3f) { list.setVisibility(opening ? View.VISIBLE : View.GONE); return; }
        list.getLayoutParams().height = opening ? 0 : full;
        list.setVisibility(View.VISIBLE);
        list.requestLayout();
        android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(Ui.ms(Math.min(420, 180 + full / 12)));
        v.setInterpolator(Ui.DECEL);
        v.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                list.getLayoutParams().height = Math.round(full * (opening ? t : 1f - t));
                list.setAlpha(opening ? t : 1f - t);
                list.requestLayout();
            }
        });
        v.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator an) {
                list.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                list.setAlpha(1f);
                list.setVisibility(opening ? View.VISIBLE : View.GONE);
                list.requestLayout();
            }
        });
        v.start();
    }

    /** Width of the fixed header column of an entry page in landscape. */
    static final int ENTRY_SIDE_DP = 290;

    /**
     * The frame of an entry page (Pokémon, item). Portrait: header and details scroll together. Landscape: the header
     * (picture, name, keys) stays in a column on the left, the details scroll on the right, so both are in view.
     */
    static final class Entry {
        final android.widget.FrameLayout root;
        final ScrollView scroll;
        /** The details; in portrait the header goes on top of them. */
        final LinearLayout page;
        /** The header column in landscape, else null. */
        final LinearLayout side;
        /** What slides when the entry changes. */
        final View moving;

        Entry(MainActivity a, final android.view.GestureDetector swipe) {
            root = new android.widget.FrameLayout(a);
            scroll = new ScrollView(a);
            scroll.setClipToPadding(false);
            scroll.setVerticalScrollBarEnabled(false);
            page = Ui.col(a);
            scroll.addView(page);
            View.OnTouchListener t = new View.OnTouchListener() {
                @Override public boolean onTouch(View v, android.view.MotionEvent e) { return swipe.onTouchEvent(e); }
            };
            scroll.setOnTouchListener(t);
            if (Ui.land(a)) {
                ScrollView sideScroll = new ScrollView(a);
                sideScroll.setFillViewport(true);
                sideScroll.setVerticalScrollBarEnabled(false);
                sideScroll.setOnTouchListener(t);
                side = Ui.col(a);
                side.setGravity(android.view.Gravity.CENTER);
                side.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 12));
                sideScroll.addView(side, new android.widget.FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
                LinearLayout two = new LinearLayout(a);
                two.addView(sideScroll, Ui.lp(Ui.dp(a, ENTRY_SIDE_DP), Ui.MATCH));
                two.addView(scroll, Ui.lp(0, Ui.MATCH, 1));
                root.addView(two);
                moving = two;
            } else {
                side = null;
                root.addView(scroll);
                moving = page;
            }
        }

        /** Where the header goes. */
        LinearLayout header() { return side != null ? side : page; }

        /** Empties the page for the next entry. */
        void clear() {
            page.removeAllViews();
            if (side != null) side.removeAllViews();
            scroll.scrollTo(0, 0);
        }
    }
}
