package app.pocketguide.ui.screens;

import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Progress;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Flow;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Sheet;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The Pokédex of one game: search, a type filter, and all Pokémon on a wheel. The entry in the middle of the wheel
 * is the big one; entries above and below shrink and tilt away as if on a drum, and the wheel settles on an entry.
 * A switch on top turns the dial to the game's items (filtered by category instead of type).
 * Without a game it is the national Pokédex: every Pokémon of all editions (from the overview), no items; an entry
 * there is a {@link NationalScreen}.
 */
public final class DexScreen extends Screen {
    private final String game;
    private final List<Integer> shown = new ArrayList<Integer>();
    private final List<JSONObject> shownItems = new ArrayList<JSONObject>();
    private String query = "", type = null, cat = null;
    /** Progress filter: ALL, or Progress.CAUGHT/SEEN, or MISSING (not caught; items: still to pick up). */
    private int have = ALL;
    private static final int ALL = -1, MISSING = 3;
    /** The dial shows the items instead of the Pokémon. */
    private boolean items;
    private Key monKey, itemKey;
    private EditText field;
    private ListView wheel;
    private TextView none;
    private Adapter adapter;
    private TextView count;
    private Key typeKey;
    private int centered = -1;
    private View halo, ring;

    public DexScreen(String game) { this.game = game; }

    /** The national Pokédex: all editions at once. */
    public static DexScreen national() { return new DexScreen(null); }

    private boolean isNational() { return game == null; }

    @Override protected String title() {
        if (isNational()) return L.t("Nationaler Pokédex", "National Pokédex");
        return (items ? "Items " : "Pokédex ") + Data.get().game(game).optString("short");
    }

    @Override protected String music() { return "Music_OaksLab"; }

    /** Back from an entry: its seen/caught mark or picked-up items may have changed. */
    @Override protected void shown() { if (adapter != null) adapter.notifyDataSetChanged(); }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.DEX; }

    /** Turning the device: the dial comes back on the same entry. */
    @Override protected View rebuild() {
        final int keep = centered;
        View v = create();
        if (keep > 0) wheel.post(new Runnable() {
            @Override public void run() {
                wheel.setSelectionFromTop(keep + wheel.getHeaderViewsCount(), wheel.getHeight() / 2 - dp(ROW) / 2);
                wheel.post(new Runnable() { @Override public void run() { bend(); } });
            }
        });
        return v;
    }

    @Override protected View create() {
        int color = isNational() ? Ui.SHELL : Data.get().gameColor(game);
        LinearLayout col = Ui.col(a);
        col.setBackground(new Grid(color, dp(18)));
        // Pokémon or items: two equal keys, the active one in the game's colour
        LinearLayout modes = Ui.row(a);
        modes.setPadding(dp(12), dp(12), dp(12), 0);
        monKey = Key.glyph(a, Glyph.DEX, "Pokémon", Ui.KEY, false, new Runnable() { @Override public void run() { mode(false); } });
        itemKey = Key.glyph(a, Glyph.BAG, "Items", Ui.KEY, false, new Runnable() { @Override public void run() { mode(true); } });
        monKey.sound(null);
        itemKey.sound(null);
        LinearLayout head = Ui.row(a);
        if (isNational()) head.setPadding(dp(12), dp(12), dp(12), dp(6));   // Pokémon only: no mode keys
        else if (Ui.land(a)) {   // landscape: the display is low, modes, search and type share one row
            head.setPadding(dp(12), dp(10), dp(12), dp(4));
            head.addView(monKey, Ui.margins(Ui.lp(dp(136), dp(48)), 0, 0, dp(4), 0));
            head.addView(itemKey, Ui.margins(Ui.lp(dp(136), dp(48)), dp(4), 0, dp(10), 0));
        } else {
            modes.addView(monKey, Ui.margins(Ui.lp(0, dp(48), 1), 0, 0, dp(4), 0));
            modes.addView(itemKey, Ui.margins(Ui.lp(0, dp(48), 1), dp(4), 0, 0, 0));
            col.addView(modes);
            head.setPadding(dp(12), dp(10), dp(12), dp(6));
        }
        col.addView(head);

        LinearLayout search = Ui.row(a);
        search.setBackground(Ui.field(a));
        search.setElevation(dp(3));
        search.setPadding(dp(12), 0, dp(12), 0);
        search.addView(new GlyphView(a, Glyph.SEARCH, Ui.FAINT), Ui.lp(dp(20), dp(20)));
        field = new EditText(a);
        field.setHint(L.t("Name oder Nummer", "Name or number"));
        field.setHintTextColor(Ui.FAINT);
        field.setTextColor(Ui.TEXT);
        field.setTypeface(Ui.BOLD);
        field.setTextSize(16);
        field.setSingleLine(true);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        field.setBackground(null);
        field.setPadding(dp(10), dp(12), dp(4), dp(12));
        field.setText(query);   // built again after a turn: the search stays
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(Locale.ROOT); filter(); }
        });
        search.addView(field, Ui.lp(0, Ui.WRAP, 1));
        count = Ui.label(a, "", 8, Ui.FAINT);
        search.addView(count);
        head.addView(search, Ui.lp(0, Ui.WRAP, 1));
        typeKey = Key.glyph(a, Glyph.TYPES, L.t("Typ", "Type"), Ui.SHELL, false, new Runnable() { @Override public void run() { if (items) pickCat(); else pickType(); } });
        head.addView(typeKey, Ui.margins(Ui.lp(Ui.WRAP, dp(50)), dp(8), 0, 0, 0));
        paintTypeKey();

        wheel = new ListView(a);
        wheel.setDivider(null);
        wheel.setDividerHeight(0);
        wheel.setClipToPadding(false);
        wheel.setVerticalScrollBarEnabled(false);
        wheel.setSelector(new android.graphics.drawable.ColorDrawable(0));
        wheel.setOverScrollMode(View.OVER_SCROLL_NEVER);
        adapter = new Adapter();
        wheel.setAdapter(adapter);
        wheel.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int state) { if (state == SCROLL_STATE_IDLE) settle(); }
            @Override public void onScroll(AbsListView v, int first, int visible, int total) { bend(); }
        });
        // spacers above and below, half a wheel high: the first and last entry can reach the middle
        wheel.addHeaderView(new Spacer(), null, false);
        wheel.addFooterView(new Spacer(), null, false);
        wheel.setPadding(dp(34), 0, dp(14), 0);
        wheel.setFriction(android.view.ViewConfiguration.getScrollFriction() * 2.2f);   // short flings: the dial stops where you aim
        FrameLayout dial = new FrameLayout(a) {
            /** The picture in the middle sits on the display's centre line: the rows start half a picture left of it. */
            @Override protected void onMeasure(int ws, int hs) {
                int pad = Math.max(dp(34), MeasureSpec.getSize(ws) / 2 - dp(MID));
                if (pad != wheel.getPaddingLeft()) {
                    wheel.setPadding(pad, 0, dp(14), 0);
                    FrameLayout.LayoutParams hp = (FrameLayout.LayoutParams) halo.getLayoutParams();
                    hp.leftMargin = pad + dp(MID - BEZEL);
                }
                super.onMeasure(ws, hs);
            }
        };
        halo = new View(a);
        GradientDrawable hg = new GradientDrawable();
        hg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        hg.setGradientRadius(dp(BEZEL));
        hg.setColors(new int[]{0, 0});
        halo.setBackground(hg);
        FrameLayout.LayoutParams hl = Ui.flp(dp(2 * BEZEL), dp(2 * BEZEL), Gravity.START | Gravity.CENTER_VERTICAL);
        hl.leftMargin = dp(34 + MID - BEZEL);
        ring = new Ring(color);
        dial.addView(ring, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        dial.addView(halo, hl);
        dial.addView(wheel, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        none = Ui.label(a, L.t("Nichts gefunden", "Nothing found"), Ui.LABEL, Ui.FAINT);
        none.setVisibility(View.GONE);
        dial.addView(none, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        col.addView(dial, Ui.lp(Ui.MATCH, 0, 1));
        paintModes();
        filter();
        if (!isNational()) Sprites.prefetchItems(Data.get().items(game));   // the item pictures load in the background, ready when you switch
        return col;
    }

    @Override protected boolean key(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        if (isNational()) return false;
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_L1 && items) { mode(false); return true; }
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_R1 && !items) { mode(true); return true; }
        return false;
    }

    /** Turns the dial to the Pokémon or to the items: the rows fade out, the dial refills and they fade back in. */
    private void mode(final boolean toItems) {
        if (toItems == items) return;
        items = toItems;
        have = ALL;   // the progress filters of Pokémon and items differ
        Sound.get().sfx("SFX_Swap_1");
        a.retitle();
        paintModes();
        paintTypeKey();
        field.setHint(items ? L.t("Name oder TM", "Name or TM") : L.t("Name oder Nummer", "Name or number"));
        field.setText("");   // clears the query and filters
        wheel.animate().cancel();
        wheel.animate().alpha(0f).translationX(-dp(24)).setDuration(Ui.ms(110)).setInterpolator(Ui.ACCEL).withEndAction(new Runnable() {
            @Override public void run() {
                filter();
                wheel.setTranslationX(dp(24));
                wheel.animate().alpha(1f).translationX(0).setDuration(Ui.ms(260)).setInterpolator(Ui.DECEL).start();
            }
        }).start();
    }

    private void paintModes() {
        if (isNational()) return;
        int c = Data.get().gameColor(game);
        for (Key k : new Key[]{monKey, itemKey}) {
            boolean on = (k == itemKey) == items;
            int col = on ? c : Ui.KEY;
            k.setColor(col);
            k.selected(on);
            LinearLayout l = (LinearLayout) k.getChildAt(0);
            ((GlyphView) l.getChildAt(0)).set(k == itemKey ? Glyph.BAG : Glyph.DEX, Ui.ink(col));
            TextView t = (TextView) l.getChildAt(1);
            t.setTextColor(Ui.ink(col));
            t.setTextSize(14);
        }
    }

    private static final int ROW = 112;

    /** Measured while the wheel lays out its rows, when the wheel's own height is already known. */
    private final class Spacer extends View {
        Spacer() {
            super(a);
            setLayoutParams(new AbsListView.LayoutParams(1, 0));
        }

        @Override protected void onMeasure(int ws, int hs) {
            setMeasuredDimension(1, Math.max(0, wheel.getHeight() / 2 - dp(ROW) / 2));
        }
    }

    /**
     * Turns the rows around a dial like a list on a round watch: the row in the middle sits furthest out and is the
     * big one; rows above and below run along a half circle whose centre lies left of the display, turn with it,
     * shrink and fade. Every row that reaches the middle clicks.
     */
    private void bend() {
        int h = wheel.getHeight(), mid = h / 2;
        if (mid == 0) return;
        float r = dialRadius();
        int best = -1, bestD = Integer.MAX_VALUE;
        for (int i = 0; i < wheel.getChildCount(); i++) {
            View c = wheel.getChildAt(i);
            float dy = c.getTop() + c.getHeight() / 2f - mid;
            float ady = Math.min(Math.abs(dy), r * 0.98f);
            float k = Math.min(1f, Math.abs(dy) / mid);   // 0 in the middle, 1 at the top or bottom edge
            // the picture sits on a true circle: the rows keep their height and slide along the ring, text stays level
            c.setPivotX(dp(MID));
            c.setPivotY(c.getHeight() / 2f);
            c.setTranslationY(0);
            c.setTranslationX((float) (Math.sqrt(r * r - ady * ady) - r));
            c.setRotation(0);
            float sc = 1f - 0.3f * k;
            c.setScaleX(sc);
            c.setScaleY(sc);
            c.setAlpha(Math.max(0f, 1f - 0.85f * k * k));
            Object tag = c.getTag();
            if (!(tag instanceof Cell)) continue;
            int dd = (int) Math.abs(dy);
            if (dd < bestD) { bestD = dd; best = ((Cell) tag).pos; }
            ((Cell) tag).focus(1f - Math.min(1f, Math.abs(dy) / dp(ROW) * 1.1f));
        }
        if (best != centered) {
            if (centered >= 0 && best >= 0) tick();
            centered = best;
            if (best >= 0 && best < size()) halo(items ? Data.get().itemColor(shownItems.get(best)) : monColor(shown.get(best)));
        }
    }

    /** A Pokémon's first type colour; the national Pokédex looks it up across all packs. */
    private int monColor(int n) {
        Data d = Data.get();
        JSONObject m = isNational() ? d.anyMon(n) : d.mon(n);
        return d.typeColor(m.optJSONArray("types").optString(0));
    }

    /** The dial's radius: a real circle whose centre lies left of the display, so its right half runs along the list. */
    private float dialRadius() { return wheel.getHeight() * 0.62f; }

    /** Half the width of the bezel: the band of the dial the pictures sit in, centred on the circle through them. */
    private static final int BEZEL = 54;

    /** The pictures in the dial, and the distance from a row's left edge to the middle of its picture. */
    private static final int PIC = 100, MID = PIC / 2 + 6;

    /**
     * The bezel the pictures run in, like the ring of a watch: a softly tinted band between two circles, centred on
     * the circle the pictures' centres follow, with ticks on its outer edge between the entries. Drawn behind the list.
     */
    private final class Ring extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int tint;

        Ring(int tint) { super(a); this.tint = tint; }

        @Override protected void onDraw(android.graphics.Canvas c) {
            if (wheel == null || wheel.getHeight() == 0) return;
            float r = dialRadius(), cx = wheel.getPaddingLeft() + dp(MID) - r, cy = getHeight() / 2f, b = dp(BEZEL);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(2 * b);
            p.setColor(Ui.alpha(Ui.mix(Ui.LINE, tint, 0.18f), 0.32f));
            c.drawCircle(cx, cy, r, p);   // the band
            p.setStrokeWidth(dp(2));
            p.setColor(Ui.alpha(Ui.LINE, 0.95f));
            c.drawCircle(cx, cy, r + b, p);
            p.setStrokeWidth(dp(1));
            p.setColor(Ui.alpha(Ui.LINE, 0.7f));
            c.drawCircle(cx, cy, r - b, p);
            // ticks between the entries on the outer edge, like the bezel of a watch
            p.setStrokeWidth(dp(2));
            p.setColor(Ui.alpha(Ui.FAINT, 0.35f));
            for (int i = -8; i <= 8; i++) {
                float y = i * dp(ROW) + dp(ROW) / 2f;
                if (Math.abs(y) >= r) continue;
                double th = Math.asin(y / r);
                float x0 = cx + (float) Math.cos(th) * (r + b - dp(9)), y0 = cy + (float) Math.sin(th) * (r + b - dp(9));
                float x1 = cx + (float) Math.cos(th) * (r + b), y1 = cy + (float) Math.sin(th) * (r + b);
                c.drawLine(x0, y0, x1, y1, p);
            }
        }
    }

    private long lastTick;

    /** A dry click and a haptic tick for each row that passes the middle; a fast fling does not rattle. */
    private void tick() {
        long now = android.os.SystemClock.uptimeMillis();
        wheel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (now - lastTick < 45) return;
        lastTick = now;
        Sound.get().sfx("SFX_Noise_Instrument01_1");
    }

    private int haloColor;

    /** The soft disc behind the picture in the middle takes the colour of the Pokémon on it. */
    private void halo(final int color) {
        if (halo == null || color == haloColor) return;
        final int from = haloColor == 0 ? color : haloColor;
        haloColor = color;
        android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(Ui.ms(180));
        v.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator an) {
                int c = Ui.mix(from, color, (Float) an.getAnimatedValue());
                ((GradientDrawable) halo.getBackground()).setColors(new int[]{Ui.alpha(Ui.lighter(c, 0.25f), 0.55f), Ui.alpha(c, 0f)});
            }
        });
        v.start();
    }

    /** Turns the dial until row pos sits in the middle. */
    private void scrollTo(int pos) {
        for (int i = 0; i < wheel.getChildCount(); i++) {
            View c = wheel.getChildAt(i);
            Object tag = c.getTag();
            if (tag instanceof Cell && ((Cell) tag).pos == pos) {
                wheel.smoothScrollBy(c.getTop() + c.getHeight() / 2 - wheel.getHeight() / 2, (int) Ui.ms(220));
                return;
            }
        }
    }

    /** After a fling, the wheel snaps quickly onto the row nearest the middle. */
    private void settle() {
        if (centered < 0 || centered >= size()) return;
        View c = null;
        for (int i = 0; i < wheel.getChildCount(); i++) {
            Object tag = wheel.getChildAt(i).getTag();
            if (tag instanceof Cell && ((Cell) tag).pos == centered) c = wheel.getChildAt(i);
        }
        if (c == null) return;
        int off = c.getTop() + c.getHeight() / 2 - wheel.getHeight() / 2;
        if (Math.abs(off) > dp(1)) wheel.smoothScrollBy(off, (int) Ui.ms(140));
    }

    private void pickType() {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.heading(a, L.t("Filtern", "Filter"), 22), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(14)));
        progressChoices(c);
        c.addView(Ui.label(a, L.t("TYP", "TYPE"), Ui.LABEL, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(16), 0, dp(10)));
        Flow f = new Flow(a, dp(8));
        f.addView(typeChoice(null));
        for (String t : Data.get().typeIds(Data.get().era(isNational() ? "2" : Data.get().eraId()))) f.addView(typeChoice(t));
        c.addView(f);
        Sheet.show(a, c);
    }

    private void pickCat() {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.heading(a, L.t("Filtern", "Filter"), 22), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(14)));
        progressChoices(c);
        c.addView(Ui.label(a, L.t("KATEGORIE", "CATEGORY"), Ui.LABEL, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(16), 0, dp(10)));
        Flow f = new Flow(a, dp(8));
        f.addView(catChoice(null));
        for (String k : Data.get().itemCats()) f.addView(catChoice(k));
        c.addView(f);
        Sheet.show(a, c);
    }

    /** The progress filter on top of the filter sheet: Pokémon caught, seen or missing; items picked up or not. */
    private void progressChoices(LinearLayout c) {
        c.addView(Ui.label(a, L.t("FORTSCHRITT", "PROGRESS"), Ui.LABEL, Ui.TEAL), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(10)));
        Flow f = new Flow(a, dp(8));
        int[] ids = items ? new int[]{ALL, Progress.CAUGHT, MISSING} : new int[]{ALL, Progress.CAUGHT, Progress.SEEN, MISSING};
        for (final int id : ids) {
            Key k = Key.text(a, haveName(id), id == ALL ? Ui.SHELL : id == MISSING ? Ui.KEY : id == Progress.SEEN ? 0xFFCFE0FF : Ui.GREEN, new Runnable() {
                @Override public void run() {
                    have = id;
                    paintTypeKey();
                    filter();
                    if (a.sheetClose != null) a.sheetClose.run();
                }
            });
            k.setPadding(dp(14), dp(8), dp(14), dp(13));
            ((TextView) k.getChildAt(0)).setTextSize(14);
            k.setLayoutParams(Ui.lp(Ui.WRAP, dp(46)));
            k.selected(id == have);
            f.addView(k);
        }
        c.addView(f);
    }

    private String haveName(int id) {
        if (id == ALL) return L.t("Alle", "All");
        if (id == MISSING) return items ? L.t("Noch offen", "Still to get") : L.t("Nicht gefangen", "Not caught");
        if (id == Progress.SEEN) return L.t("Nur gesehen", "Seen only");
        return items ? L.t("Eingesammelt", "Picked up") : L.t("Gefangen", "Caught");
    }

    private View catChoice(final String k) {
        int c = k == null ? Ui.SHELL : Data.catColor(k);
        Key key = Key.text(a, k == null ? L.t("Alle", "All") : Data.itemCat(k), c, new Runnable() {
            @Override public void run() {
                cat = k;
                paintTypeKey();
                filter();
                if (a.sheetClose != null) a.sheetClose.run();
            }
        });
        key.setPadding(dp(14), dp(8), dp(14), dp(13));
        ((TextView) key.getChildAt(0)).setTextSize(14);
        key.setLayoutParams(Ui.lp(Ui.WRAP, dp(46)));
        key.selected(k == null ? cat == null : k.equals(cat));
        return key;
    }

    private View typeChoice(final String t) {
        int c = t == null ? Ui.SHELL : Data.get().typeColor(t);
        Key k = Key.text(a, t == null ? L.t("Alle", "All") : Data.get().typeName(t), c, new Runnable() {
            @Override public void run() {
                type = t;
                paintTypeKey();
                filter();
                if (a.sheetClose != null) a.sheetClose.run();
            }
        });
        k.setPadding(dp(14), dp(8), dp(14), dp(13));
        ((TextView) k.getChildAt(0)).setTextSize(14);
        k.setLayoutParams(Ui.lp(Ui.WRAP, dp(46)));
        k.selected(t == null ? type == null : t.equals(type));
        return k;
    }

    private void paintTypeKey() {
        String f = items ? cat : type;
        int c = f == null ? (have == ALL ? Ui.SHELL : Ui.TEAL) : items ? Data.catColor(cat) : Data.get().typeColor(type);
        typeKey.setColor(c);
        LinearLayout l = (LinearLayout) typeKey.getChildAt(0);
        ((GlyphView) l.getChildAt(0)).set(items ? Glyph.BAG : Glyph.TYPES, Ui.ink(c));
        TextView t = (TextView) l.getChildAt(1);
        String label = f == null ? null : items ? Data.itemCatShort(cat) : Data.get().typeName(type);
        if (have != ALL) label = label == null ? haveName(have) : label + " · " + haveName(have);
        t.setText(label == null ? (items ? L.t("Kategorie", "Category") : L.t("Typ", "Type")) : label);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setMaxWidth(dp(110));
        t.setTextColor(Ui.ink(c));
        t.setTextSize(14);
    }

    private int size() { return items ? shownItems.size() : shown.size(); }

    private void filter() {
        shown.clear();
        shownItems.clear();
        Data d = Data.get();
        if (items) {
            List<JSONObject> all = d.items(game);
            for (JSONObject it : all) {
                if (cat != null && !cat.equals(it.optString("cat"))) continue;
                if (!query.isEmpty() && !(it.optString("name") + " " + it.optString("tm")).toLowerCase(Locale.ROOT).contains(query)) continue;
                if (have != ALL) {   // only items with places to pick up count here
                    int[] n = Progress.item(a, game, it);
                    if (n[1] == 0 || (have == MISSING) == (n[0] == n[1])) continue;
                }
                shownItems.add(it);
            }
            count.setText(shownItems.size() + "/" + all.size());
            none.setVisibility(shownItems.isEmpty() ? View.VISIBLE : View.GONE);
            centered = -1;
            adapter.notifyDataSetChanged();
            wheel.setSelection(0);
            wheel.post(new Runnable() { @Override public void run() { bend(); } });
            return;
        }
        int[] nos = isNational() ? d.allNos() : d.nos();
        for (int n : nos) {
            JSONObject m = isNational() ? d.anyMon(n) : d.mon(n);
            if (type != null && !m.optJSONArray("types").toString().contains("\"" + type + "\"")) continue;
            if (have != ALL) {
                int st = isNational() ? Progress.best(a, n) : Progress.mon(a, game, n);
                if (have == MISSING ? st == Progress.CAUGHT : st != have) continue;
            }
            if (!query.isEmpty()) {
                String hay = (m.optString("name") + " " + m.optString("en") + " " + n + " " + Ui.no(n)).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            shown.add(n);
        }
        count.setText(shown.size() + "/" + nos.length);
        none.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        centered = -1;
        adapter.notifyDataSetChanged();
        wheel.setSelection(0);
        wheel.post(new Runnable() { @Override public void run() { bend(); } });
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return size(); }
        @Override public Object getItem(int i) { return items ? shownItems.get(i) : shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int pos, View v, ViewGroup parent) {
            Cell c = v == null ? new Cell() : (Cell) v.getTag();
            c.pos = pos;
            if (items) c.bind(shownItems.get(pos));
            else c.bind(shown.get(pos));
            return c.root;
        }
    }

    /** One entry, without a card: picture, number, name and the types as coloured words. */
    private final class Cell {
        final FrameLayout root = new FrameLayout(a);
        final LinearLayout card = Ui.row(a);
        final ImageView img = new ImageView(a);
        final TextView no = Ui.label(a, "", 8, Ui.FAINT), name = Ui.text(a, "", 21, Ui.TEXT, Ui.BLACK), badge = Ui.label(a, "", 5, Ui.INK);
        final TextView types = Ui.text(a, "", 12, Ui.DIM, Ui.CONDENSED);
        /** Caught or seen (a ball), all of an item picked up (a check). */
        final GlyphView mark = new GlyphView(a, Glyph.BALL, Ui.SHELL);
        int mon, color, pos;
        JSONObject item;
        float lit = -1;

        Cell() {
            root.setTag(this);
            root.setLayoutParams(new AbsListView.LayoutParams(AbsListView.LayoutParams.MATCH_PARENT, dp(ROW)));
            card.setPadding(dp(6), 0, dp(10), 0);
            root.addView(card, Ui.flp(Ui.MATCH, dp(ROW - 6), Gravity.CENTER_VERTICAL));
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(img, Ui.lp(dp(PIC), dp(PIC)));
            LinearLayout t = Ui.col(a);
            LinearLayout line = Ui.row(a);   // progress mark, number, and the trade or event tag right after it
            line.addView(mark, Ui.margins(Ui.lp(dp(14), dp(14)), 0, 0, dp(6), 0));
            line.addView(no);
            badge.setPadding(dp(5), dp(3), dp(5), dp(3));
            badge.setBackground(Ui.round(Ui.GOLD, dp(4)));
            line.addView(badge, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(8), 0, 0, 0));
            t.addView(line);
            name.setMaxLines(1);   // long item names shrink to fit (not setSingleLine: that turns auto-size off)
            name.setAutoSizeTextTypeUniformWithConfiguration(14, 21, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            t.addView(name, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(3), 0, dp(3)));
            types.setLetterSpacing(0.06f);
            types.setMaxLines(1);   // two long type names shrink to fit instead of truncating
            types.setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            badge.setSingleLine(true);
            t.addView(types, Ui.lp(Ui.MATCH, Ui.WRAP));
            card.addView(t, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(22), 0, 0, 0));
            root.setClickable(true);
            root.setFocusable(true);
            root.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (pos != centered) { scrollTo(pos); return; }   // a row off the middle first turns to the middle
                    Sound.get().sfx("SFX_Press_AB_1");
                    if (item != null) ItemScreen.open(a, game, new ArrayList<JSONObject>(shownItems), pos, img);
                    else if (isNational()) NationalScreen.open(a, mon, img, new ArrayList<Integer>(shown));
                    else MonScreen.open(a, game, mon, img, new ArrayList<Integer>(shown));
                }
            });
        }

        /** An item: picture, TM number or category, name, and how to get it; a tag if other editions differ. */
        void bind(JSONObject it) {
            item = it;
            mon = 0;
            lit = -1;
            Data d = Data.get();
            color = d.itemColor(it);
            no.setText(ItemScreen.label(it));
            name.setText(it.optString("name"));
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("● ");
            sb.setSpan(new android.text.style.ForegroundColorSpan(Ui.darker(color, 0.1f)), 0, 1, 0);
            if (it.has("type")) sb.append(d.typeName(it.optString("type")).toUpperCase(Locale.ROOT)).append("   ");
            java.util.LinkedHashSet<String> hows = new java.util.LinkedHashSet<String>();
            JSONArray w = it.optJSONObject("where").optJSONArray(game);
            for (int i = 0; w != null && i < w.length(); i++) hows.add(Data.itemHow(w.optJSONObject(i).optString("how")).toUpperCase(Locale.ROOT));
            sb.append(android.text.TextUtils.join(" · ", hows));
            types.setText(sb);
            List<String> differs = d.itemDiffers(game, it);
            badge.setVisibility(differs.isEmpty() ? View.GONE : View.VISIBLE);
            // the middle row is narrow: with the tag the category label steps aside (the dot keeps its colour)
            no.setVisibility(differs.isEmpty() ? View.VISIBLE : View.GONE);
            if (!differs.isEmpty()) {
                StringBuilder g = new StringBuilder();
                JSONArray gs = d.games();
                // the middle row is narrow: one edition by name ("≠ GELB"), several by their initials ("≠ G/S")
                for (int i = 0; i < gs.length(); i++)
                    if (differs.contains(gs.optJSONObject(i).optString("id"))) {
                        String sh = gs.optJSONObject(i).optString("short");
                        g.append(g.length() == 0 ? "" : "/").append(differs.size() > 1 ? sh.substring(0, 1) : sh);
                    }
                badge.setText(("≠ " + g).toUpperCase(Locale.ROOT));   // "≠ GELB": Yellow hands it out elsewhere
            }
            int[] got = Progress.item(a, game, it);
            mark.setVisibility(got[0] > 0 ? View.VISIBLE : View.GONE);
            mark.set(Glyph.CHECK, got[0] == got[1] ? Ui.GREEN : Ui.FAINT);
            ItemScreen.picture(img, it);
            focus(0f);
        }

        void bind(int n) {
            mon = n;
            item = null;
            lit = -1;
            Data d = Data.get();
            JSONObject m = isNational() ? d.anyMon(n) : d.mon(n);
            color = monColor(n);
            no.setVisibility(View.VISIBLE);
            no.setText(L.t("NR.", "NO.") + Ui.no(n));
            name.setText(m.optString("name"));
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
            JSONArray ts = m.optJSONArray("types");
            for (int i = 0; i < ts.length(); i++) {
                String t = ts.optString(i);
                if (i > 0) sb.append("  ");
                int st = sb.length();
                sb.append("● ").append(Data.get().typeName(t).toUpperCase(Locale.ROOT));
                sb.setSpan(new android.text.style.ForegroundColorSpan(Ui.darker(Data.get().typeColor(t), 0.1f)), st, st + 1, 0);
            }
            types.setText(sb);
            // national: only Pokémon no edition hands out without an event carry a tag
            boolean has = isNational() ? d.anywhere(n) : d.has(game, n);
            badge.setVisibility(has ? View.GONE : View.VISIBLE);
            if (!has) no.setText(Ui.no(n));   // with the trade tag "NR." would push it off the narrow middle row
            badge.setText(isNational() || d.event(n) ? "EVENT" : L.t("TAUSCH", "TRADE"));
            int st = isNational() ? Progress.best(a, n) : Progress.mon(a, game, n);
            mark.setVisibility(st == Progress.NONE ? View.GONE : View.VISIBLE);
            mark.set(Glyph.BALL, st == Progress.CAUGHT ? Ui.SHELL : Ui.FAINT);
            Sprites.into(img, n, Sprites.Kind.THUMB);
            focus(0f);
        }

        /** 1 = in the middle of the dial: full ink, a bigger picture. */
        void focus(float f) {
            if (Math.abs(f - lit) < 0.02f) return;
            lit = f;
            name.setTextColor(Ui.mix(Ui.DIM, Ui.TEXT, f));
            no.setTextColor(Ui.mix(Ui.FAINT, Ui.HI, f));
            float s = 0.86f + 0.14f * f;
            img.setScaleX(s);
            img.setScaleY(s);
        }
    }
}
