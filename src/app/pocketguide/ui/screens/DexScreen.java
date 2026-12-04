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
 */
public final class DexScreen extends Screen {
    private final String game;
    private final List<Integer> shown = new ArrayList<Integer>();
    private String query = "", type = null;
    private ListView wheel;
    private Adapter adapter;
    private TextView count;
    private Key typeKey;
    private int centered = -1;

    public DexScreen(String game) { this.game = game; }

    @Override protected String title() { return "Pokédex " + Data.get().game(game).optString("short"); }

    @Override protected String music() { return "Music_OaksLab"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.DEX; }

    @Override protected View create() {
        int color = Data.get().gameColor(game);
        LinearLayout col = Ui.col(a);
        col.setBackground(new Grid(color, dp(18)));
        LinearLayout head = Ui.row(a);
        head.setPadding(dp(12), dp(12), dp(12), dp(6));
        col.addView(head);

        LinearLayout search = Ui.row(a);
        GradientDrawable sb = Ui.gradient(0xFF9BD7A6, 0xFF7CC08B, GradientDrawable.Orientation.TOP_BOTTOM, dp(8));
        sb.setStroke(dp(2), 0xFF2B3A2F);
        search.setBackground(sb);
        search.setPadding(dp(12), 0, dp(12), 0);
        search.addView(new GlyphView(a, Glyph.SEARCH, 0xFF1D3A26), Ui.lp(dp(20), dp(20)));
        final EditText field = new EditText(a);
        field.setHint(L.t("Name oder Nummer", "Name or number"));
        field.setHintTextColor(0x991D3A26);
        field.setTextColor(0xFF0E2A1A);
        field.setTypeface(Ui.BOLD);
        field.setTextSize(16);
        field.setSingleLine(true);
        field.setBackground(null);
        field.setPadding(dp(10), dp(12), dp(4), dp(12));
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(Locale.ROOT); filter(); }
        });
        search.addView(field, Ui.lp(0, Ui.WRAP, 1));
        count = Ui.label(a, "", 8, 0xFF1D3A26);
        search.addView(count);
        head.addView(search, Ui.lp(0, Ui.WRAP, 1));
        typeKey = Key.glyph(a, Glyph.TYPES, L.t("Typ", "Type"), Ui.SHELL, false, new Runnable() { @Override public void run() { pickType(); } });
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
        wheel.setPadding(dp(14), 0, dp(14), 0);
        col.addView(wheel, Ui.lp(Ui.MATCH, 0, 1));
        filter();
        return col;
    }

    private static final int ROW = 92;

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

    /** Shapes the rows like a drum: full size in the middle, smaller, fainter and tilted further away. */
    private void bend() {
        int mid = wheel.getHeight() / 2;
        if (mid == 0) return;
        int best = -1, bestD = Integer.MAX_VALUE;
        for (int i = 0; i < wheel.getChildCount(); i++) {
            View c = wheel.getChildAt(i);
            float center = c.getTop() + c.getHeight() / 2f;
            float d = Math.max(-1f, Math.min(1f, (center - mid) / (float) mid));
            float ad = Math.abs(d);
            c.setScaleX(1f - 0.14f * ad * ad - 0.04f * ad);
            c.setScaleY(1f - 0.12f * ad);
            c.setAlpha(1f - 0.6f * ad * ad);
            c.setRotationX(-d * 24f);
            c.setCameraDistance(dp(900));
            Object tag = c.getTag();
            if (!(tag instanceof Cell)) continue;
            int dd = (int) Math.abs(center - mid);
            if (dd < bestD) { bestD = dd; best = ((Cell) tag).pos; }
            ((Cell) tag).focus(1f - Math.min(1f, ad * 3f));
        }
        if (best != centered) {
            if (centered >= 0) wheel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            centered = best;
        }
    }

    /** After a fling, the wheel comes to rest with an entry in the middle. */
    private void settle() {
        if (centered < 0 || centered >= shown.size()) return;
        View c = null;
        for (int i = 0; i < wheel.getChildCount(); i++) {
            Object tag = wheel.getChildAt(i).getTag();
            if (tag instanceof Cell && ((Cell) tag).pos == centered) c = wheel.getChildAt(i);
        }
        if (c == null) return;
        int off = c.getTop() + c.getHeight() / 2 - wheel.getHeight() / 2;
        if (Math.abs(off) > dp(2)) wheel.smoothScrollBy(off, (int) Ui.ms(220));
    }

    private void pickType() {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.heading(a, L.t("Nach Typ filtern", "Filter by type"), 22), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, 0, dp(14)));
        Flow f = new Flow(a, dp(8));
        f.addView(typeChoice(null));
        for (String t : Data.get().typeIds(Data.get().era("1"))) f.addView(typeChoice(t));
        c.addView(f);
        Sheet.show(a, c);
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
        int c = type == null ? Ui.SHELL : Data.get().typeColor(type);
        typeKey.setColor(c);
        LinearLayout l = (LinearLayout) typeKey.getChildAt(0);
        ((GlyphView) l.getChildAt(0)).set(Glyph.TYPES, Ui.ink(c));
        TextView t = (TextView) l.getChildAt(1);
        t.setText(type == null ? L.t("Typ", "Type") : Data.get().typeName(type));
        t.setTextColor(Ui.ink(c));
        t.setTextSize(14);
    }

    private void filter() {
        shown.clear();
        Data d = Data.get();
        for (int n = 1; n <= d.count(); n++) {
            JSONObject m = d.mon(n);
            if (type != null && !m.optJSONArray("types").toString().contains("\"" + type + "\"")) continue;
            if (!query.isEmpty()) {
                String hay = (m.optString("name") + " " + m.optString("en") + " " + n + " " + Ui.no(n)).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            shown.add(n);
        }
        count.setText(shown.size() + "/" + d.count());
        centered = -1;
        adapter.notifyDataSetChanged();
        wheel.setSelection(0);
        wheel.post(new Runnable() { @Override public void run() { bend(); } });
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return shown.get(i); }

        @Override public View getView(int pos, View v, ViewGroup parent) {
            Cell c = v == null ? new Cell() : (Cell) v.getTag();
            c.pos = pos;
            c.bind(shown.get(pos));
            return c.root;
        }
    }

    /** One entry: picture, number, name, types, and a badge when it is only available by trade. */
    private final class Cell {
        final FrameLayout root = new FrameLayout(a);
        final LinearLayout card = Ui.row(a);
        final ImageView img = new ImageView(a);
        final TextView no = Ui.label(a, "", 8, Ui.FAINT), name = Ui.text(a, "", 19, Ui.TEXT, Ui.BLACK), badge = Ui.label(a, "", 6, Ui.INK);
        final LinearLayout types = Ui.row(a);
        int mon, color, pos;
        float lit = -1;

        Cell() {
            root.setTag(this);
            root.setLayoutParams(new AbsListView.LayoutParams(AbsListView.LayoutParams.MATCH_PARENT, dp(ROW)));
            card.setPadding(dp(10), 0, dp(14), 0);
            root.addView(card, Ui.flp(Ui.MATCH, dp(ROW - 10), Gravity.CENTER_VERTICAL));
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(img, Ui.lp(dp(72), dp(72)));
            LinearLayout t = Ui.col(a);
            t.addView(no);
            name.setSingleLine(true);
            t.addView(name, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(5), 0, dp(6)));
            t.addView(types);
            card.addView(t, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(12), 0, 0, 0));
            badge.setPadding(dp(6), dp(4), dp(6), dp(4));
            badge.setBackground(Ui.round(Ui.GOLD, dp(4)));
            card.addView(badge);
            root.setClickable(true);
            root.setFocusable(true);
            card.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, dp(16))));
            root.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sound.get().sfx("SFX_Press_AB_1");
                    MonScreen.open(a, game, mon, img, new ArrayList<Integer>(shown));
                }
            });
        }

        void bind(int n) {
            mon = n;
            lit = -1;
            JSONObject m = Data.get().mon(n);
            color = Data.get().primaryColor(n);
            no.setText("NR." + Ui.no(n));
            name.setText(m.optString("name"));
            types.removeAllViews();
            JSONArray ts = m.optJSONArray("types");
            for (int i = 0; i < ts.length(); i++) types.addView(TypeTag.of(a, ts.optString(i), true), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, 0, dp(5), 0));
            boolean has = Data.get().has(game, n);
            badge.setVisibility(has ? View.GONE : View.VISIBLE);
            badge.setText(n == 151 ? "EVENT" : L.t("TAUSCH", "TRADE"));
            Sprites.into(img, n, Sprites.Kind.STATIC);
            focus(0f);
        }

        /** 1 = in the middle of the wheel: tinted card with a strong rim. */
        void focus(float f) {
            if (Math.abs(f - lit) < 0.02f) return;
            lit = f;
            GradientDrawable g = Ui.gradient(Ui.mix(Ui.PANEL, color, 0.08f + 0.22f * f), Ui.mix(Ui.SCREEN2, color, 0.03f + 0.08f * f), GradientDrawable.Orientation.LEFT_RIGHT, dp(16));
            g.setStroke(dp(1.5f + 1.5f * f), Ui.mix(Ui.LINE, color, 0.35f + 0.5f * f));
            card.setBackground(g);
            card.setElevation(dp(1 + 5 * f));
        }
    }
}
