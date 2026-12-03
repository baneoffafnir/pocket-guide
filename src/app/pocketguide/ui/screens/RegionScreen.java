package app.pocketguide.ui.screens;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import app.pocketguide.data.Data;
import app.pocketguide.data.L;
import app.pocketguide.data.MapArt;
import app.pocketguide.data.Prefs;
import app.pocketguide.data.Pret;
import app.pocketguide.data.Sound;
import app.pocketguide.ui.MainActivity;
import app.pocketguide.ui.Screen;
import app.pocketguide.ui.kit.Glyph;
import app.pocketguide.ui.kit.GlyphView;
import app.pocketguide.ui.kit.Key;
import app.pocketguide.ui.kit.PanView;
import app.pocketguide.ui.kit.Sheet;
import app.pocketguide.ui.kit.TypeTag;
import app.pocketguide.ui.kit.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The region on the game's own Town Map: cities, routes and dungeons as markers, the eight gyms with their badges,
 * and where a Pokémon lives (type a name, or open the map from a Pokédex entry). Tap a place for details.
 */
public final class RegionScreen extends Screen {
    private static final int SCALE = 6;
    private final String game;
    private int mon;
    private PanView pan;
    private JSONArray places;
    private final Set<String> nests = new HashSet<String>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private TextView hint;

    public RegionScreen(String game, Integer mon) {
        this.game = game;
        this.mon = mon == null ? 0 : mon;
    }

    @Override protected String title() { return L.t("Karte ", "Map of ") + "Kanto"; }

    @Override protected String music() { return "Music_Routes4"; }

    @Override protected String game() { return game; }

    @Override protected Section section() { return Section.MAP; }

    private static float px(int tile) { return (tile * 8 + 20) * SCALE; }

    private static float py(int tile) { return (tile * 8 + 12) * SCALE; }

    @Override protected View create() {
        places = Data.get().region(game);
        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(0xFF16303F);
        pan = new PanView(a);
        f.addView(pan);

        LinearLayout top = Ui.col(a);
        top.setPadding(dp(10), dp(10), dp(10), 0);
        LinearLayout search = Ui.row(a);
        GradientDrawable sb = Ui.gradient(0xFF9BD7A6, 0xFF7CC08B, GradientDrawable.Orientation.TOP_BOTTOM, dp(8));
        sb.setStroke(dp(2), 0xFF2B3A2F);
        search.setBackground(sb);
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setElevation(dp(4));
        search.addView(new GlyphView(a, Glyph.SEARCH, 0xFF1D3A26), Ui.lp(dp(18), dp(18)));
        final EditText field = new EditText(a);
        field.setHint(L.t("Wo lebt …? (Pokémon-Name)", "Where does … live? (Pokémon name)"));
        field.setHintTextColor(0x991D3A26);
        field.setTextColor(0xFF0E2A1A);
        field.setTypeface(Ui.BOLD);
        field.setTextSize(15);
        field.setSingleLine(true);
        field.setBackground(null);
        field.setPadding(dp(10), dp(10), dp(4), dp(10));
        if (mon > 0) field.setText(Data.get().name(mon));
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { find(e.toString()); }
        });
        search.addView(field, Ui.lp(0, Ui.WRAP, 1));
        top.addView(search);
        hint = Ui.label(a, "", 7, Ui.TEXT);
        hint.setPadding(dp(10), dp(7), dp(10), dp(7));
        hint.setBackground(Ui.round(0xCC0C1724, dp(6)));
        hint.setVisibility(View.GONE);
        top.addView(hint, Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(6), 0, 0));
        f.addView(top, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout gyms = Ui.row(a);
        gyms.setPadding(dp(10), dp(6), dp(10), dp(10));
        JSONArray gs = Data.get().gyms();
        int done = Prefs.chapter(a, game);
        for (int i = 0; i < gs.length(); i++) {
            final JSONObject g = gs.optJSONObject(i);
            final int n = g.optInt("n");
            boolean have = badgeChapter(g.optString("badge")) <= done && badgeChapter(g.optString("badge")) >= 0;
            Key k = new Key(a, have ? GuideScreen.BADGE_COLORS[n - 1] : 0xFF2B3E57);
            LinearLayout l = Ui.row(a);
            View b = GuideScreen.badge(a, n, have);
            l.addView(b, Ui.lp(dp(24), dp(24)));
            l.addView(Ui.label(a, String.valueOf(n), 8, Ui.ink(k.color())), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), dp(6), 0, 0, 0));
            k.addView(l, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
            k.setPadding(dp(10), dp(6), dp(12), dp(11));
            k.onTap(new Runnable() { @Override public void run() { openPlace(placeOfMap(g.optString("city")), true); } });
            gyms.addView(k, Ui.margins(Ui.lp(Ui.WRAP, dp(46)), 0, 0, dp(6), 0));
        }
        hs.addView(gyms);
        f.addView(hs, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));

        pan.overlay(new PanView.Overlay() {
            @Override public void draw(Canvas c, Matrix m) { markers(c, m); }
            @Override public boolean animating() { return !nests.isEmpty() && Ui.motion >= 0.5f; }
        });
        pan.onTap(new PanView.Tap() { @Override public void at(float x, float y) { tapped(x, y); } });
        if (!Pret.ready(a, Data.side(game))) {
            TextView t = Ui.label(a, L.t("DIE KARTE ERSCHEINT, SOBALD DIE SPIELDATEN GELADEN SIND.", "THE MAP APPEARS ONCE THE GAME DATA IS LOADED."), 7, Ui.DIM);
            t.setGravity(Gravity.CENTER);
            f.addView(t, Ui.flp(dp(260), Ui.WRAP, Gravity.CENTER));
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap b = MapArt.townMap(a, Data.side(game), SCALE);
                a.main.post(new Runnable() {
                    @Override public void run() {
                        pan.set(b);
                        if (mon > 0) find(Data.get().name(mon));
                    }
                });
            }
        }).start();
        return f;
    }

    /** The chapter index where a badge is earned. */
    private int badgeChapter(String badge) {
        JSONArray g = Data.get().guide();
        for (int i = 0; i < g.length(); i++) if (badge.equals(g.optJSONObject(i).optString("badge"))) return i;
        return -1;
    }

    private JSONObject placeOfMap(String map) {
        for (int i = 0; i < places.length(); i++) {
            JSONArray ms = places.optJSONObject(i).optJSONArray("maps");
            for (int j = 0; j < ms.length(); j++) if (ms.optString(j).equals(map)) return places.optJSONObject(i);
        }
        return null;
    }

    private JSONObject gymIn(JSONObject place) {
        JSONArray gs = Data.get().gyms();
        JSONArray ms = place.optJSONArray("maps");
        for (int i = 0; i < gs.length(); i++)
            for (int j = 0; j < ms.length(); j++) if (ms.optString(j).equals(gs.optJSONObject(i).optString("city"))) return gs.optJSONObject(i);
        return null;
    }

    /** Lights up the places where a Pokémon is found. */
    private void find(String q) {
        q = q.trim().toLowerCase(Locale.ROOT);
        nests.clear();
        mon = 0;
        Data d = Data.get();
        if (q.length() >= 2) {
            for (int n = 1; n <= d.count(); n++) {
                String name = d.name(n).toLowerCase(Locale.ROOT), en = d.mon(n).optString("en").toLowerCase(Locale.ROOT);
                if (name.equals(q) || en.equals(q) || (mon == 0 && (name.startsWith(q) || en.startsWith(q)))) mon = n;
                if (name.equals(q) || en.equals(q)) break;
            }
        }
        if (mon > 0) {
            JSONArray loc = d.mon(mon).optJSONObject("loc") == null ? null : d.mon(mon).optJSONObject("loc").optJSONArray(game);
            for (int i = 0; loc != null && i < loc.length(); i++) {
                JSONObject pl = placeOfMap(loc.optJSONObject(i).optString("map"));
                if (pl != null) nests.add(pl.optString("id"));
            }
            hint.setVisibility(View.VISIBLE);
            hint.setText(nests.isEmpty() ? (d.name(mon) + L.t(": NICHT IN DIESER EDITION", ": NOT IN THIS EDITION")).toUpperCase(Locale.ROOT)
                : (d.name(mon) + ": " + nests.size() + L.t(" ORTE", " PLACES")).toUpperCase(Locale.ROOT));
        } else hint.setVisibility(View.GONE);
        pan.invalidate();
    }

    private void markers(Canvas c, Matrix m) {
        float[] pt = new float[2];
        float s = Math.max(0.6f, Math.min(1.6f, pan.scale() * SCALE / 4f));
        float t = (SystemClock.uptimeMillis() % 1400) / 1400f;
        JSONArray gs = Data.get().gyms();
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            pt[0] = px(pl.optInt("x"));
            pt[1] = py(pl.optInt("y"));
            m.mapPoints(pt);
            String kind = pl.optString("kind");
            boolean nest = nests.contains(pl.optString("id"));
            if (nest) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.alpha(0xFFFF3B3B, 0.45f * (1 - t)));
                c.drawCircle(pt[0], pt[1], (12 + 22 * t) * s * a.getResources().getDisplayMetrics().density / 2.5f, p);
            }
            JSONObject gym = gymIn(pl);
            float r = (gym != null ? 9 : "city".equals(kind) ? 7 : "route".equals(kind) ? 4 : 6) * s * a.getResources().getDisplayMetrics().density / 2.5f * 2;
            p.setStyle(Paint.Style.FILL);
            if (gym != null) {
                int col = GuideScreen.BADGE_COLORS[gym.optInt("n") - 1];
                p.setColor(0xFF10161E);
                c.drawCircle(pt[0], pt[1], r + 3, p);
                p.setColor(col);
                c.drawCircle(pt[0], pt[1], r, p);
                p.setColor(0xFF10161E);
                p.setTextSize(r * 1.1f);
                p.setTypeface(Ui.pixel(a));
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText(String.valueOf(gym.optInt("n")), pt[0], pt[1] + r * 0.4f, p);
            } else if ("city".equals(kind)) {
                p.setColor(0xFF10161E);
                c.drawRect(pt[0] - r - 2, pt[1] - r - 2, pt[0] + r + 2, pt[1] + r + 2, p);
                p.setColor(0xFFF4F6F8);
                c.drawRect(pt[0] - r, pt[1] - r, pt[0] + r, pt[1] + r, p);
            } else if ("route".equals(kind)) {
                p.setColor(nest ? 0xFFFF3B3B : Ui.alpha(0xFF10161E, 0.75f));
                c.drawCircle(pt[0], pt[1], r, p);
            } else {
                p.setColor(0xFF10161E);
                c.save();
                c.rotate(45, pt[0], pt[1]);
                c.drawRect(pt[0] - r - 2, pt[1] - r - 2, pt[0] + r + 2, pt[1] + r + 2, p);
                p.setColor(nest ? 0xFFFF3B3B : Ui.GOLD);
                c.drawRect(pt[0] - r, pt[1] - r, pt[0] + r, pt[1] + r, p);
                c.restore();
            }
            if (nest && !"route".equals(kind)) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3);
                p.setColor(0xFFFF3B3B);
                c.drawCircle(pt[0], pt[1], r + 6, p);
            }
        }
    }

    private void tapped(float x, float y) {
        JSONObject best = null;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            double d = Math.hypot(px(pl.optInt("x")) - x, py(pl.optInt("y")) - y);
            if (d < bd) { bd = d; best = pl; }
        }
        if (best != null && bd < 9 * SCALE) openPlace(best, false);
    }

    /** Details of a place: gym and badge, wild Pokémon, link to the walkthrough. */
    private void openPlace(final JSONObject pl, boolean focus) {
        if (pl == null) return;
        Sound.get().sfx("SFX_Press_AB_1");
        if (focus) pan.focus(px(pl.optInt("x")), py(pl.optInt("y")), 2.2f);
        Data d = Data.get();
        LinearLayout c = Ui.col(a);
        c.addView(Ui.label(a, ("city".equals(pl.optString("kind")) ? L.t("STADT", "TOWN") : "route".equals(pl.optString("kind")) ? "ROUTE" : L.t("ORT", "PLACE")), 7, Ui.GOLD));
        c.addView(Ui.heading(a, pl.optString("name"), 24), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(8), 0, dp(4)));
        JSONObject gym = gymIn(pl);
        if (gym != null) {
            JSONObject leader = d.trainers(game).optJSONObject(gym.optString("leader"));
            LinearLayout g = Ui.row(a);
            g.setBackground(Ui.panel(a, GuideScreen.BADGE_COLORS[gym.optInt("n") - 1]));
            g.setPadding(dp(12), dp(10), dp(12), dp(10));
            g.addView(GuideScreen.badge(a, gym.optInt("n"), true), Ui.lp(dp(36), dp(36)));
            LinearLayout gt = Ui.col(a);
            gt.addView(Ui.text(a, L.t("Arena ", "Gym ") + gym.optInt("n") + ": " + (leader == null ? "" : leader.optString("name")), 15, Ui.TEXT, Ui.BLACK));
            gt.addView(Ui.text(a, gym.optString("badge"), 13, Ui.DIM, Ui.MEDIUM), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(3), 0, 0));
            g.addView(gt, Ui.margins(Ui.lp(0, Ui.WRAP, 1), dp(12), 0, dp(8), 0));
            g.addView(TypeTag.of(a, gym.optString("type"), true));
            c.addView(g, Ui.margins(Ui.lp(Ui.MATCH, Ui.WRAP), 0, dp(10), 0, 0));
        }
        Map<String, List<JSONObject>> by = new LinkedHashMap<String, List<JSONObject>>();
        Set<String> seen = new HashSet<String>();
        JSONArray ms = pl.optJSONArray("maps");
        for (int i = 0; i < ms.length(); i++) {
            for (JSONObject e : d.at(game, ms.optString(i))) {
                String k = e.optString("how") + ":" + e.optInt("no");
                if (!seen.add(k)) continue;
                List<JSONObject> l = by.get(e.optString("how"));
                if (l == null) by.put(e.optString("how"), l = new ArrayList<JSONObject>());
                l.add(e);
            }
        }
        if (by.isEmpty()) c.addView(Ui.body(a, L.t("Hier gibt es keine wilden Pokémon.", "No wild Pokémon here.")), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(12), 0, 0));
        for (Map.Entry<String, List<JSONObject>> en : by.entrySet()) {
            c.addView(Ui.label(a, Data.method(en.getKey()).toUpperCase(Locale.ROOT), 7, Ui.CYAN), Ui.margins(Ui.lp(Ui.WRAP, Ui.WRAP), 0, dp(14), 0, dp(8)));
            List<Integer> nos = new ArrayList<Integer>();
            for (JSONObject e : en.getValue()) nos.add(e.optInt("no"));
            c.addView(Page.strip(a, nos, game, 70));
        }
        int chapter = -1;
        for (int i = 0; i < ms.length() && chapter < 0; i++) chapter = d.chapterOf(game, ms.optString(i));
        if (chapter >= 0) {
            final int ch = chapter;
            c.addView(Key.glyph(a, Glyph.GUIDE, L.t("Kapitel ", "Chapter ") + (ch + 1) + ": " + d.guide().optJSONObject(ch).optString("title"), Ui.GOLD, false, new Runnable() {
                @Override public void run() {
                    if (a.sheetClose != null) a.sheetClose.run();
                    a.push(new ChapterScreen(game, ch), MainActivity.Anim.SLIDE);
                }
            }), Ui.margins(Ui.lp(Ui.MATCH, dp(54)), 0, dp(18), 0, 0));
        }
        Sheet.show(a, c);
    }

}
