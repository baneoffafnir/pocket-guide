package app.pocketguide.ui.screens;

import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.view.animation.GridLayoutAnimationController;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.Sound;
import app.pocketguide.data.Sprites;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Grid;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** The Pokédex of one game: search, filter by type, a grid of all Pokémon. */
public final class DexScreen extends Screen {
    private final String game;
    private final List<Integer> shown = new ArrayList<Integer>();
    private final List<Key> typeKeys = new ArrayList<Key>();
    private String query = "", type = null;
    private GridView grid;
    private Adapter adapter;
    private TextView count;

    public DexScreen(String game) { this.game = game; }

    @Override protected String title() { return "Pokédex " + Data.get().game(game).optString("short"); }

    @Override protected String music() { return "Music_OaksLab"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.DEX; }

    @Override protected View create() {
        int color = Data.get().gameColor(game);
        LinearLayout col = Ui.col(a);
        col.setBackground(new Grid(color, dp(18)));
        LinearLayout head = Ui.col(a);
        head.setPadding(dp(12), dp(12), dp(12), dp(4));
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
        head.addView(search);

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout chips = Ui.row(a);
        chips.setPadding(dp(12), dp(10), dp(12), dp(6));
        hs.addView(chips);
        head.addView(hs, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), -dp(12), 0, -dp(12), 0));
        chips.addView(typeKey(null));
        for (String t : Data.get().typeIds(Data.get().era("1"))) chips.addView(typeKey(t));
        paintKeys();

        grid = new GridView(a);
        grid.setColumnWidth(dp(100));
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(8));
        grid.setClipToPadding(false);
        grid.setPadding(dp(12), dp(6), dp(12), dp(20));
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
        grid.setVerticalScrollBarEnabled(false);
        adapter = new Adapter();
        grid.setAdapter(adapter);
        grid.setLayoutAnimation(new GridLayoutAnimationController(AnimationUtils.loadAnimation(a, android.R.anim.fade_in), 0.08f, 0.08f));
        col.addView(grid, Ui.lp(Ui.MATCH, 0, 1));
        filter();
        return col;
    }

    private View typeKey(final String t) {
        int c = t == null ? Ui.SHELL : Data.get().typeColor(t);
        Key k = Key.text(a, t == null ? L.t("Alle", "All") : Data.get().typeName(t), c, new Runnable() {
            @Override public void run() {
                type = t;
                paintKeys();
                filter();
                grid.scheduleLayoutAnimation();
            }
        });
        k.setTag(t == null ? "" : t);
        k.setPadding(dp(12), dp(7), dp(12), dp(12));
        ((TextView) k.getChildAt(0)).setTextSize(13);
        k.setLayoutParams(Ui.margins(Ui.lp(Ui.WRAP, dp(42)), 0, 0, dp(6), 0));
        typeKeys.add(k);
        return k;
    }

    private void paintKeys() {
        for (Key k : typeKeys) {
            String t = (String) k.getTag();
            k.selected(t.isEmpty() ? type == null : t.equals(type));
        }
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
        adapter.notifyDataSetChanged();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return shown.get(i); }

        @Override public View getView(int pos, View v, ViewGroup parent) {
            Cell c = v == null ? new Cell() : (Cell) v.getTag();
            c.bind(shown.get(pos));
            return c.root;
        }
    }

    private final class Cell {
        final FrameLayout root = new FrameLayout(a);
        final ImageView img = new ImageView(a);
        final TextView no = Ui.label(a, "", 7, Ui.FAINT), name = Ui.text(a, "", 13, Ui.TEXT, Ui.BLACK), badge = Ui.label(a, "", 6, Ui.INK);
        final LinearLayout dots = Ui.row(a);
        int mon;

        Cell() {
            root.setTag(this);
            root.setLayoutParams(new AbsListView.LayoutParams(AbsListView.LayoutParams.MATCH_PARENT, dp(128)));
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            root.addView(img, Ui.flp(dp(80), dp(80), Gravity.CENTER_HORIZONTAL | Gravity.TOP));
            ((FrameLayout.LayoutParams) img.getLayoutParams()).topMargin = dp(10);
            LinearLayout bottom = Ui.col(a);
            bottom.setGravity(Gravity.CENTER_HORIZONTAL);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            bottom.addView(name);
            bottom.addView(dots, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(5), 0, 0));
            root.addView(bottom, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
            ((FrameLayout.LayoutParams) bottom.getLayoutParams()).bottomMargin = dp(9);
            root.addView(no, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.START));
            ((FrameLayout.LayoutParams) no.getLayoutParams()).setMargins(dp(8), dp(8), 0, 0);
            badge.setPadding(dp(5), dp(3), dp(5), dp(3));
            badge.setBackground(Ui.round(Ui.GOLD, dp(4)));
            root.addView(badge, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.END));
            ((FrameLayout.LayoutParams) badge.getLayoutParams()).setMargins(0, dp(7), dp(7), 0);
            root.setClickable(true);
            root.setFocusable(true);
            root.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000), null, Ui.round(0xFFFFFFFF, dp(14))));
            root.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sound.get().sfx("SFX_Press_AB_1");
                    MonScreen.open(a, game, mon, img, new ArrayList<Integer>(shown));
                }
            });
        }

        void bind(int n) {
            mon = n;
            JSONObject m = Data.get().mon(n);
            root.setBackground(Ui.panel(a, Data.get().primaryColor(n)));
            no.setText(Ui.no(n));
            name.setText(m.optString("name"));
            dots.removeAllViews();
            JSONArray ts = m.optJSONArray("types");
            for (int i = 0; i < ts.length(); i++) {
                View d = new View(a);
                d.setBackground(Ui.round(Data.get().typeColor(ts.optString(i)), dp(3)));
                dots.addView(d, Ui.margins(Ui.lp(dp(20), dp(5)), dp(2), 0, dp(2), 0));
            }
            boolean has = Data.get().has(game, n);
            badge.setVisibility(has ? View.GONE : View.VISIBLE);
            badge.setText(n == 151 ? "EVENT" : L.t("TAUSCH", "TRADE"));
            Sprites.into(img, n, Sprites.Kind.STATIC);
        }
    }
}
